#!/usr/bin/env bash
set -u

EXPECTED_PACKAGE="com.aistudio.netgate.xkqmpt"
EXPECTED_RUNNER="androidx.test.runner.AndroidJUnitRunner"
EXPECTED_TEST_CLASS="com.aistudio.netgate.service.backup.PhysicalProcessDeathRecoveryTest"

PACKAGE="${PACKAGE:-$EXPECTED_PACKAGE}"
TEST_CLASS="${TEST_CLASS:-$EXPECTED_TEST_CLASS}"
RUNNER="${RUNNER:-$EXPECTED_RUNNER}"

TEST_ROOT="cache/netgate-process-death-recovery"
REMOTE_ROOT="/data/data/$PACKAGE/$TEST_ROOT"
REMOTE_READY_FILE="$REMOTE_ROOT/ready.txt"
REMOTE_SENTINEL_FILE="$REMOTE_ROOT/sentinel.txt"

SUCCESS=false
CLEANUP_RUNNING=false
INSTRUMENT_PID=""
PREFLIGHT_COMPLETE=false

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

command -v adb >/dev/null 2>&1 || fail "adb was not found"

# Git Bash can rewrite arguments that begin with "/" when it invokes the native
# Windows adb.exe. Keep every ADB argument unchanged.
adb() {
  MSYS2_ARG_CONV_EXCL='*' command adb "$@"
}

# Exact allowlists. Reject anything else, including values with spaces or path metacharacters.
[[ "$PACKAGE" == "$EXPECTED_PACKAGE" ]] || fail "PACKAGE must be exactly $EXPECTED_PACKAGE"
[[ "$RUNNER" == "$EXPECTED_RUNNER" ]] || fail "RUNNER must be exactly $EXPECTED_RUNNER"
[[ "$TEST_CLASS" == "$EXPECTED_TEST_CLASS" ]] || fail "TEST_CLASS must be exactly $EXPECTED_TEST_CLASS"

case "$PACKAGE" in
  *[!A-Za-z0-9.]*) fail "PACKAGE contains unsafe characters" ;;
esac
case "$RUNNER" in
  *[!A-Za-z0-9.]*) fail "RUNNER contains unsafe characters" ;;
esac
case "$TEST_CLASS" in
  *[!A-Za-z0-9.]*) fail "TEST_CLASS contains unsafe characters" ;;
esac

RUN_ID="run-$(date +%s)-$$-$RANDOM"
case "$RUN_ID" in
  *[!A-Za-z0-9-]*) fail "generated run ID is unsafe" ;;
esac

adb_device_ready() {
  local state
  state="$(adb get-state 2>/dev/null)" || fail "adb command failed"
  [[ "$state" == "device" ]] || fail "adb device is not ready: ${state:-unknown}"
}

remote_path_state() {
  local kind="$1"
  local path="$2"
  case "$kind" in
    d|f|e) ;;
    *) fail "invalid remote path check kind: $kind" ;;
  esac
  adb_device_ready
  local parent output status
  parent="${path%/*}"
  if [[ "$parent" == "$path" ]]; then
    fail "remote path has no parent: $path"
  fi
  remote_script='path="'"$path"'"; kind="'"$kind"'"; parent="${path%/*}"; if [ "$parent" = "$path" ]; then echo PARENT_MISSING; exit 0; fi; if test -L "$parent"; then echo PARENT_UNEXPECTED_TYPE; exit 0; fi; if ! test -e "$parent"; then echo PARENT_MISSING; exit 0; fi; if ! test -d "$parent"; then echo PARENT_UNEXPECTED_TYPE; exit 0; fi; if ! test -r "$parent" || ! test -x "$parent"; then echo PARENT_INACCESSIBLE; exit 0; fi; if test -L "$path"; then echo SYMLINK; exit 0; fi; if test -e "$path"; then if test -"$kind" "$path"; then echo EXISTS; else echo UNEXPECTED_TYPE; fi; else echo ABSENT; fi'
  output="$(adb shell "run-as \"$PACKAGE\" sh -c '$remote_script'" 2>&1)"
  status=$?
  output="$(printf '%s' "$output" | tr -d '\r')"
  if (( status != 0 )); then
    fail "adb or run-as failed while checking $path: ${output:-status $status}"
  fi
  case "$output" in
    EXISTS|ABSENT|UNEXPECTED_TYPE|SYMLINK|PARENT_MISSING|PARENT_UNEXPECTED_TYPE|PARENT_INACCESSIBLE) ;;
    *) fail "invalid remote path state for $path: ${output:-<empty>}" ;;
  esac
  if [[ "$output" == "UNEXPECTED_TYPE" ]]; then
    fail "remote path has unexpected type: $path"
  fi
  if [[ "$output" == "SYMLINK" ]]; then
    fail "remote path is a symlink: $path"
  fi
  if [[ "$output" == "PARENT_MISSING" ]]; then
    fail "remote parent is missing: $path"
  fi
  if [[ "$output" == "PARENT_UNEXPECTED_TYPE" ]]; then
    fail "remote parent has unexpected type: $path"
  fi
  if [[ "$output" == "PARENT_INACCESSIBLE" ]]; then
    fail "remote parent is inaccessible: $path"
  fi
  printf '%s' "$output"
}

read_remote_sentinel() {
  adb_device_ready
  local output status
  output="$(adb shell run-as "$PACKAGE" cat "$REMOTE_SENTINEL_FILE" 2>&1)"
  status=$?
  if (( status != 0 )); then
    fail "unable to read sentinel: ${output:-status $status}"
  fi
  printf '%s' "$output" | tr -d '\r\n'
}

package_pids() {
  adb_device_ready
  local pid_output pid_status
  pid_output="$(adb shell pidof "$PACKAGE" 2>/dev/null)"
  pid_status=$?
  if (( pid_status != 0 )); then
    adb shell true >/dev/null 2>&1 || fail "adb command failed while checking package process"
  fi
  printf '%s' "$pid_output" | tr -d '\r\n'
}

force_stop_package() {
  adb shell am force-stop "$PACKAGE" >/dev/null 2>&1 || true
  local pid_output
  for _ in $(seq 1 30); do
    pid_output="$(package_pids)"
    if [[ -z "$pid_output" ]]; then
      return 0
    fi
    sleep 1
  done
  pid_output="$(package_pids)"
  if [[ -n "$pid_output" ]]; then
    fail "package process did not stop"
  fi
}

verify_sentinel() {
  local expected_run_id="$1"
  local expected_pid="$2"
  local sentinel_content
  sentinel_content="$(read_remote_sentinel)"
  [[ "$sentinel_content" == "process-death-recovery:${expected_run_id}:${expected_pid}" ]] || \
    fail "sentinel verification failed"
}

quarantine_root_if_present() {
  if [[ "$(remote_path_state d "$REMOTE_ROOT")" == "EXISTS" ]]; then
    local quarantine="$REMOTE_ROOT.quarantine-${RUN_ID}-$(date +%s)"
    adb shell run-as "$PACKAGE" mv "$REMOTE_ROOT" "$quarantine" >/dev/null 2>&1 ||       fail "unable to quarantine stale test root"
  fi
}

cleanup_verified_root() {
  if [[ "$(remote_path_state d "$REMOTE_ROOT")" == "ABSENT" ]]; then
    return 0
  fi
  if [[ "${SUCCESS:-false}" != "true" ]]; then
    quarantine_root_if_present
    return 0
  fi
  if [[ "$(remote_path_state f "$REMOTE_SENTINEL_FILE")" == "ABSENT" ]]; then
    quarantine_root_if_present
    return 0
  fi
  local sentinel_content sentinel_status
  sentinel_content="$(adb shell run-as "$PACKAGE" cat "$REMOTE_SENTINEL_FILE" 2>&1)"
  sentinel_status=$?
  if (( sentinel_status != 0 )) || [[ "$sentinel_content" != "process-death-recovery:${RUN_ID}:${READY_PID:-}" ]]; then
    quarantine_root_if_present
    return 0
  fi
  adb shell run-as "$PACKAGE" rm -rf "$REMOTE_ROOT" >/dev/null 2>&1 ||     fail "unable to remove verified test root"
}

final_success_cleanup() {
  [[ "$(remote_path_state d "$REMOTE_ROOT")" == "EXISTS" ]] ||     fail "test root is missing before final cleanup"
  [[ "$(remote_path_state f "$REMOTE_SENTINEL_FILE")" == "EXISTS" ]] ||     fail "test sentinel is missing before final cleanup"
  local sentinel_content
  sentinel_content="$(read_remote_sentinel)"
  [[ "$sentinel_content" == "process-death-recovery:${RUN_ID}:${READY_PID}" ]] ||     fail "final sentinel verification failed"
  adb shell run-as "$PACKAGE" rm -rf "$REMOTE_ROOT" >/dev/null 2>&1 ||     fail "unable to remove verified test root"
}

terminate_background_command() {
  if [[ -n "${INSTRUMENT_PID:-}" ]]; then
    if kill -0 "$INSTRUMENT_PID" 2>/dev/null; then
      kill -9 "$INSTRUMENT_PID" 2>/dev/null || true
    fi
    wait "$INSTRUMENT_PID" 2>/dev/null || true
    INSTRUMENT_PID=""
  fi
}

cleanup_on_exit() {
  if [[ "${CLEANUP_RUNNING:-false}" == "true" ]]; then
    return 0
  fi
  CLEANUP_RUNNING=true
  terminate_background_command
  if [[ "${PREFLIGHT_COMPLETE:-false}" != "true" ]]; then
    return 0
  fi
  if [[ "${SUCCESS:-false}" != "true" ]]; then
    echo "EXIT TRAP: will force-stop app package: $PACKAGE" >&2
    echo "EXIT TRAP: will quarantine test root if present: $REMOTE_ROOT" >&2
    adb shell am force-stop "$PACKAGE" >/dev/null 2>&1 || true
    quarantine_root_if_present
    return 0
  fi
  cleanup_verified_root
}

trap cleanup_on_exit EXIT

READY_PID=""
READY_RUN_ID=""

adb_device_ready
remote_path_state d "$REMOTE_ROOT" >/dev/null
force_stop_package
quarantine_root_if_present
PREFLIGHT_COMPLETE=true

INSTRUMENT_LOG="/tmp/netgate-process-death-recovery-${RUN_ID}.log"
READY_CHECK_STDOUT_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-check.stdout"
READY_CHECK_STDERR_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-check.stderr"
READY_PID_STDOUT_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-pid.stdout"
READY_PID_STDERR_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-pid.stderr"
READY_RUN_ID_STDOUT_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-run-id.stdout"
READY_RUN_ID_STDERR_FILE="/tmp/netgate-process-death-recovery-${RUN_ID}-ready-run-id.stderr"
: > "$INSTRUMENT_LOG"
: > "$READY_CHECK_STDOUT_FILE"
: > "$READY_CHECK_STDERR_FILE"
: > "$READY_PID_STDOUT_FILE"
: > "$READY_PID_STDERR_FILE"
: > "$READY_RUN_ID_STDOUT_FILE"
: > "$READY_RUN_ID_STDERR_FILE"
INSTRUMENT_EXIT_STATUS=""
LAST_READY_CHECK_ERROR=""
READINESS_OBTAINED=false
READY_FAILURE_REASON=""

run_test() {
  local method="$1"
  adb shell am instrument -w \
    -e processDeathRunId "$RUN_ID" \
    -e class "$TEST_CLASS#$method" \
    "$PACKAGE.test/$RUNNER"
}

run_test_with_seed_pid() {
  local method="$1"
  adb shell am instrument -w \
    -e processDeathRunId "$RUN_ID" \
    -e processDeathSeedPid "${READY_PID:-}" \
    -e class "$TEST_CLASS#$method" \
    "$PACKAGE.test/$RUNNER"
}

echo "Phase 1: seed and hold process"
MSYS2_ARG_CONV_EXCL='*' command adb shell am instrument -w   -e processDeathRunId "$RUN_ID"   -e class "$TEST_CLASS#seedAndHoldProcessWithBlockedMarker"   "$PACKAGE.test/$RUNNER" >"$INSTRUMENT_LOG" 2>&1 &
INSTRUMENT_PID=$!

READY_PID=""
READY_RUN_ID=""
for _ in $(seq 1 60); do
  if [[ -n "${INSTRUMENT_PID:-}" ]] && ! kill -0 "$INSTRUMENT_PID" 2>/dev/null; then
    wait "$INSTRUMENT_PID"; INSTRUMENT_EXIT_STATUS=$? || true
    INSTRUMENT_PID=""
    LAST_READY_CHECK_ERROR="instrumentation process exited before readiness with status ${INSTRUMENT_EXIT_STATUS}"
    READY_FAILURE_REASON="early_exit"
    break
  fi

  : > "$READY_CHECK_STDOUT_FILE"
  : > "$READY_CHECK_STDERR_FILE"
  adb shell "run-as \"$PACKAGE\" sh -c 'if test -f \"$REMOTE_READY_FILE\"; then echo PRESENT; else echo ABSENT; fi'" >"$READY_CHECK_STDOUT_FILE" 2>"$READY_CHECK_STDERR_FILE"
  READY_CHECK_STATUS=$?
  READY_CHECK_STDOUT="$(cat "$READY_CHECK_STDOUT_FILE" 2>/dev/null || true)"
  READY_CHECK_STDERR="$(cat "$READY_CHECK_STDERR_FILE" 2>/dev/null || true)"
  READY_CHECK_OUTPUT="$(printf '%s' "$READY_CHECK_STDOUT" | tr -d '\r\n')"

  if (( READY_CHECK_STATUS != 0 )); then
    READY_FAILURE_REASON="command_failure"
    LAST_READY_CHECK_ERROR="ADB or run-as failed while checking readiness file (exit status ${READY_CHECK_STATUS}): ${READY_CHECK_STDERR:-<no stderr>}"
    break
  fi
  case "$READY_CHECK_OUTPUT" in
    PRESENT)
      ;;
    ABSENT)
      READY_FAILURE_REASON="absent"
      LAST_READY_CHECK_ERROR="readiness file is absent: ${REMOTE_READY_FILE}"
      sleep 1
      continue
      ;;
    *)
      READY_FAILURE_REASON="unexpected_output"
      LAST_READY_CHECK_ERROR="unexpected readiness check output: ${READY_CHECK_OUTPUT:-<empty>}"
      break
      ;;
  esac

  : > "$READY_PID_STDOUT_FILE"
  : > "$READY_PID_STDERR_FILE"
  adb shell run-as "$PACKAGE" sed -n '1p' "$REMOTE_READY_FILE" >"$READY_PID_STDOUT_FILE" 2>"$READY_PID_STDERR_FILE"
  READY_PID_READ_STATUS=$?
  READY_PID_READ_STDOUT="$(cat "$READY_PID_STDOUT_FILE" 2>/dev/null || true)"
  READY_PID_READ_STDERR="$(cat "$READY_PID_STDERR_FILE" 2>/dev/null || true)"
  READY_PID_VALUE="$(printf '%s' "$READY_PID_READ_STDOUT" | tr -d '\r\n')"

  if (( READY_PID_READ_STATUS != 0 )); then
    READY_FAILURE_REASON="command_failure"
    LAST_READY_CHECK_ERROR="ADB or run-as failed while reading readiness PID (exit status ${READY_PID_READ_STATUS}): ${READY_PID_READ_STDERR:-<no stderr>}"
    break
  fi
  if [[ -z "$READY_PID_VALUE" ]]; then
    READY_FAILURE_REASON="empty_pid"
    LAST_READY_CHECK_ERROR="readiness file exists but PID is empty"
    break
  fi
  if [[ ! "$READY_PID_VALUE" =~ ^[0-9]+$ ]]; then
    READY_FAILURE_REASON="malformed_pid"
    LAST_READY_CHECK_ERROR="readiness file exists but PID is malformed: ${READY_PID_VALUE}"
    break
  fi

  : > "$READY_RUN_ID_STDOUT_FILE"
  : > "$READY_RUN_ID_STDERR_FILE"
  adb shell run-as "$PACKAGE" sed -n '2p' "$REMOTE_READY_FILE" >"$READY_RUN_ID_STDOUT_FILE" 2>"$READY_RUN_ID_STDERR_FILE"
  READY_RUN_ID_READ_STATUS=$?
  READY_RUN_ID_READ_STDOUT="$(cat "$READY_RUN_ID_STDOUT_FILE" 2>/dev/null || true)"
  READY_RUN_ID_READ_STDERR="$(cat "$READY_RUN_ID_STDERR_FILE" 2>/dev/null || true)"
  READY_RUN_ID_VALUE="$(printf '%s' "$READY_RUN_ID_READ_STDOUT" | tr -d '\r\n')"

  if (( READY_RUN_ID_READ_STATUS != 0 )); then
    READY_FAILURE_REASON="command_failure"
    LAST_READY_CHECK_ERROR="ADB or run-as failed while reading readiness run ID (exit status ${READY_RUN_ID_READ_STATUS}): ${READY_RUN_ID_READ_STDERR:-<no stderr>}"
    break
  fi
  if [[ -z "$READY_RUN_ID_VALUE" ]]; then
    READY_FAILURE_REASON="empty_run_id"
    LAST_READY_CHECK_ERROR="readiness file exists but run ID is empty"
    break
  fi
  if [[ "$READY_RUN_ID_VALUE" != "$RUN_ID" ]]; then
    READY_FAILURE_REASON="wrong_run_id"
    LAST_READY_CHECK_ERROR="readiness file exists but run ID is wrong: expected ${RUN_ID}, got ${READY_RUN_ID_VALUE}"
    break
  fi

  READY_PID="$READY_PID_VALUE"
  READY_RUN_ID="$READY_RUN_ID_VALUE"
  READINESS_OBTAINED=true
  break
done

if [[ "${READINESS_OBTAINED}" != "true" ]]; then
  case "${READY_FAILURE_REASON}" in
    early_exit)
      echo "ERROR: readiness not obtained: instrumentation process exited early with status ${INSTRUMENT_EXIT_STATUS}" >&2
      ;;
    command_failure)
      echo "ERROR: readiness not obtained: ADB or run-as command failed: ${LAST_READY_CHECK_ERROR}" >&2
      ;;
    unexpected_output)
      echo "ERROR: readiness not obtained: unexpected readiness check output: ${LAST_READY_CHECK_ERROR}" >&2
      ;;
    malformed_pid)
      echo "ERROR: readiness not obtained: readiness PID is malformed: ${LAST_READY_CHECK_ERROR#*malformed: }" >&2
      ;;
    empty_pid)
      echo "ERROR: readiness not obtained: readiness PID is empty" >&2
      ;;
    wrong_run_id)
      echo "ERROR: readiness not obtained: readiness run ID is wrong: ${LAST_READY_CHECK_ERROR#*wrong: }" >&2
      ;;
    empty_run_id)
      echo "ERROR: readiness not obtained: readiness run ID is empty" >&2
      ;;
    *)
      echo "ERROR: readiness timed out after 60 seconds" >&2
      ;;
  esac
  if [[ -n "${LAST_READY_CHECK_ERROR}" ]]; then
    echo "ERROR: ${LAST_READY_CHECK_ERROR}" >&2
  fi
  echo "--- instrumentation log: ${INSTRUMENT_LOG} ---" >&2
  cat "$INSTRUMENT_LOG" >&2 || true
  echo "--- end instrumentation log ---" >&2
  if [[ -n "${INSTRUMENT_PID:-}" ]] && kill -0 "$INSTRUMENT_PID" 2>/dev/null; then
    echo "Instrumentation process is still running (PID ${INSTRUMENT_PID})" >&2
  elif [[ -n "${INSTRUMENT_PID:-}" ]]; then
    wait "$INSTRUMENT_PID"; INSTRUMENT_EXIT_STATUS=$? || true
    INSTRUMENT_PID=""
    echo "Instrumentation process exited with status ${INSTRUMENT_EXIT_STATUS}" >&2
  else
    echo "Instrumentation process is not running; last exit status ${INSTRUMENT_EXIT_STATUS:-unknown}" >&2
  fi
  fail "readiness was not obtained"
fi

[[ "$READY_PID" =~ ^[0-9]+$ ]] || fail "readiness PID was not found through run-as"
[[ "$READY_RUN_ID" == "$RUN_ID" ]] || fail "readiness run ID mismatch"

PIDOF_OUTPUT="$(package_pids)"
[[ "$PIDOF_OUTPUT" == "$READY_PID" ]] || \
  fail "PID mismatch: readiness=$READY_PID, pidof=$PIDOF_OUTPUT"

PID_COUNT="$(printf '%s\n' "$PIDOF_OUTPUT" | wc -w | tr -d ' ')"
[[ "$PID_COUNT" == "1" ]] || fail "expected exactly one package process, found $PID_COUNT"

CMDLINE="$(adb shell run-as "$PACKAGE" cat "/proc/$READY_PID/cmdline" 2>/dev/null | tr '\0' ' ' | tr -d '\r\n')"
if [[ -n "$CMDLINE" ]]; then
  case "$CMDLINE" in
    *"$EXPECTED_TEST_CLASS"*|*"$EXPECTED_RUNNER"*|*"$EXPECTED_PACKAGE"*)
      ;;
    *)
      fail "refusing to kill a process with unexpected identity: $CMDLINE"
      ;;
  esac
else
  echo "WARNING: process command line was not readable; relying on PID and run ID match"
fi

verify_sentinel "$RUN_ID" "$READY_PID"

echo "Killing verified test PID $READY_PID"
adb shell run-as "$PACKAGE" kill -9 "$READY_PID"
wait "$INSTRUMENT_PID"; INSTRUMENT_EXIT_STATUS=$? || true
INSTRUMENT_PID=""

for _ in $(seq 1 30); do
  if [[ -z "$(package_pids)" ]]; then
    break
  fi
  sleep 1
done
if [[ -n "$(package_pids)" ]]; then
  fail "the application process did not exit"
fi

force_stop_package

echo "Phase 2: verify marker survives process death"
run_test_with_seed_pid "markerSurvivesProcessDeath" || fail "markerSurvivesProcessDeath failed"

force_stop_package

echo "Phase 3: verify recovery resumes after restart"
run_test_with_seed_pid "recoveryResumesAfterProcessRestart" || fail "recoveryResumesAfterProcessRestart failed"

force_stop_package

echo "Phase 4: verify controlled failure keeps marker active"
run_test_with_seed_pid "failedRecoveryKeepsMarkerActive" || fail "failedRecoveryKeepsMarkerActive failed"

force_stop_package

echo "Phase 5: cleanup"
verify_sentinel "$RUN_ID" "$READY_PID"
run_test_with_seed_pid "cleanupProcessDeathRecoveryState" || fail "cleanupProcessDeathRecoveryState failed"

force_stop_package

final_success_cleanup

if [[ "$(remote_path_state e "$REMOTE_ROOT")" == "EXISTS" ]]; then
  fail "test root still exists after cleanup"
fi

SUCCESS=true

echo "Physical process-death recovery test completed successfully"
