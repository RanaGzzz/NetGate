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

fail() {
  echo "ERROR: $*" >&2
  exit 1
}

command -v adb >/dev/null 2>&1 || fail "adb was not found"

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

package_pids() {
  local pid_output pid_status
  pid_output="$(adb shell pidof "$PACKAGE" 2>/dev/null)"
  pid_status=$?
  if (( pid_status != 0 )); then
    adb shell true >/dev/null 2>&1 || fail "adb command failed while checking package process"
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
  output="$(adb shell run-as "$PACKAGE" sh -c 'parent="${1%/*}"; if [ "$parent" = "$1" ]; then echo PARENT_MISSING; exit 0; fi; if test -L "$parent"; then echo PARENT_UNEXPECTED_TYPE; exit 0; fi; if ! test -e "$parent"; then echo PARENT_MISSING; exit 0; fi; if ! test -d "$parent"; then echo PARENT_UNEXPECTED_TYPE; exit 0; fi; if ! test -r "$parent" || ! test -x "$parent"; then echo PARENT_INACCESSIBLE; exit 0; fi; if test -L "$1"; then echo SYMLINK; exit 0; fi; if test -e "$1"; then if test -'"$kind"' "$1"; then echo EXISTS; else echo UNEXPECTED_TYPE; fi; else echo ABSENT; fi' sh "$path" 2>&1)"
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
    local quarantine="$REMOTE_ROOT.quarantine-${RUN_ID}-$(date +%s)"
    adb shell run-as "$PACKAGE" mv "$REMOTE_ROOT" "$quarantine" >/dev/null 2>&1 || \
      fail "unable to quarantine stale test root"
  fi
}

cleanup_verified_root() {
  if ! adb shell run-as "$PACKAGE" test -d "$REMOTE_ROOT" >/dev/null 2>&1; then
    return 0
  fi
  if [[ "${SUCCESS:-false}" != "true" ]]; then
    quarantine_root_if_present
    return 0
  fi
  if ! adb shell run-as "$PACKAGE" test -f "$REMOTE_SENTINEL_FILE" >/dev/null 2>&1; then
    quarantine_root_if_present
    return 0
  fi
  local sentinel_content
  sentinel_content="$(adb shell run-as "$PACKAGE" cat "$REMOTE_SENTINEL_FILE" 2>/dev/null | tr -d '\r\n')"
  if [[ "$sentinel_content" == "process-death-recovery:${RUN_ID}:${READY_PID:-}" ]]; then
    adb shell run-as "$PACKAGE" rm -rf "$REMOTE_ROOT" >/dev/null 2>&1 || \
      fail "unable to remove verified test root"
  else
    quarantine_root_if_present
  fi
}

final_success_cleanup() {
  adb shell run-as "$PACKAGE" test -d "$REMOTE_ROOT" >/dev/null 2>&1 || \
    fail "test root is missing before final cleanup"
  adb shell run-as "$PACKAGE" test -f "$REMOTE_SENTINEL_FILE" >/dev/null 2>&1 || \
    fail "test sentinel is missing before final cleanup"
  local sentinel_content
  sentinel_content="$(adb shell run-as "$PACKAGE" cat "$REMOTE_SENTINEL_FILE" 2>/dev/null | tr -d '\r\n')"
  [[ "$sentinel_content" == "process-death-recovery:${RUN_ID}:${READY_PID}" ]] || \
    fail "final sentinel verification failed"
  adb shell run-as "$PACKAGE" rm -rf "$REMOTE_ROOT" >/dev/null 2>&1 || \
    fail "unable to remove verified test root"
}

terminate_background_command() {
  if [[ -n "${INSTRUMENT_PID:-}" ]]; then
    if kill -0 "$INSTRUMENT_PID" 2>/dev/null; then
      kill "$INSTRUMENT_PID" 2>/dev/null || true
      wait "$INSTRUMENT_PID" 2>/dev/null || true
    fi
    INSTRUMENT_PID=""
  fi
}

cleanup_on_exit() {
  if [[ "${CLEANUP_RUNNING:-false}" == "true" ]]; then
    return 0
  fi
  CLEANUP_RUNNING=true
  terminate_background_command
  if [[ "${SUCCESS:-false}" != "true" ]]; then
    adb shell am force-stop "$PACKAGE" >/dev/null 2>&1 || true
    quarantine_root_if_present
    return 0
  fi
  cleanup_verified_root
}

trap cleanup_on_exit EXIT

READY_PID=""
READY_RUN_ID=""

force_stop_package
quarantine_root_if_present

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
run_test "seedAndHoldProcessWithBlockedMarker" >/dev/null 2>&1 &
INSTRUMENT_PID=$!

READY_PID=""
READY_RUN_ID=""
for _ in $(seq 1 60); do
  if adb shell run-as "$PACKAGE" test -f "$REMOTE_READY_FILE" >/dev/null 2>&1; then
    READY_PID="$(adb shell run-as "$PACKAGE" sed -n '1p' "$REMOTE_READY_FILE" 2>/dev/null | tr -d '\r\n')"
    READY_RUN_ID="$(adb shell run-as "$PACKAGE" sed -n '2p' "$REMOTE_READY_FILE" 2>/dev/null | tr -d '\r\n')"
    if [[ "$READY_PID" =~ ^[0-9]+$ && "$READY_RUN_ID" == "$RUN_ID" ]]; then
      break
    fi
  fi
  sleep 1
done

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
wait "$INSTRUMENT_PID" >/dev/null 2>&1 || true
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

if adb shell run-as "$PACKAGE" test -e "$REMOTE_ROOT" >/dev/null 2>&1; then
  fail "test root still exists after cleanup"
fi

SUCCESS=true

echo "Physical process-death recovery test completed successfully"
