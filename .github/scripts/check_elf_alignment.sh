#!/bin/bash
# Vendored from Android Open Source Project (AOSP)
# Repository: https://android.googlesource.com/platform/system/extras
# File: tools/check_elf_alignment.sh
# Upstream commit: 0f8316892f57713ab5f7970aaeb74d386b0191de
# License: Apache License, Version 2.0 (AOSP repository license)
# Vendored and hardened for deterministic, offline ELF alignment verification.
# Hardening changes: fail closed on misalignment, missing tools, extraction or
# inspection failures; cover every configured ABI; enforce zipalign -P 16.
# Do not edit without recording provenance and updating the expected SHA-256 in
# .github/workflows/release-apk.yml.

set -euo pipefail

progname="${0##*/}"
progname="${progname%.sh}"

SUPPORTED_ABIS=("armeabi-v7a" "arm64-v8a" "x86" "x86_64")

tmp=""
cleanup() {
  if [[ -n "${tmp:-}" && -d "${tmp:-}" ]]; then
    rm -rf -- "$tmp"
  fi
}
trap cleanup EXIT

usage() {
  echo "Host side script to check ELF and ZIP alignment of shared libraries."
  echo "Shared libraries are reported ALIGNED when their ELF regions are"
  echo "16 KB or 64 KB aligned. Otherwise they are reported as UNALIGNED."
  echo
  echo "Usage: ${progname} [input-path|input-APK]"
}

if [[ $# -ne 1 ]]; then
  usage
  exit 2
fi

target="$1"

if [[ ! -e "$target" ]]; then
  echo "::error::Invalid path: $target" >&2
  exit 1
fi

for required_tool in objdump unzip zipalign; do
  if ! command -v "$required_tool" >/dev/null 2>&1; then
    echo "::error::Required tool not found: $required_tool" >&2
    exit 1
  fi
done

tmp="$(mktemp -d -t check_elf_alignment_XXXXXX)"
mkdir -p "$tmp/extracted"

unaligned=()
inspected=0

is_supported_abi() {
  local abi="$1"
  local supported
  for supported in "${SUPPORTED_ABIS[@]}"; do
    if [[ "$abi" == "$supported" ]]; then
      return 0
    fi
  done
  return 1
}

check_so() {
  local so="$1"
  local abi
  abi="$(basename "$(dirname "$so")")"

  if ! is_supported_abi "$abi"; then
    echo "UNEXPECTED ABI: $abi ($(basename "$so"))" >&2
  fi

  local objdump_output
  if ! objdump_output="$(objdump -p "$so" 2>&1)"; then
    echo "::error::objdump failed for $so" >&2
    echo "$objdump_output" >&2
    exit 1
  fi

  printf '%s\n' "$objdump_output" >"$tmp/objdump.out"

  local alignments
  alignments="$(awk '$1 == "LOAD" { print $NF }' "$tmp/objdump.out")" || true

  if [[ -z "$alignments" ]]; then
    echo "$so: UNALIGNED (no LOAD segments)"
    unaligned+=("$so")
    inspected=$((inspected + 1))
    return 0
  fi

  local bad_alignment=0
  local alignment
  while IFS= read -r alignment; do
    [[ -z "$alignment" ]] && continue
    case "$alignment" in
      "2**14"|"2**16")
        ;;
      "2**12")
        # 32-bit ABIs (armeabi-v7a, x86) run on 4 KB pages and do not
        # require 16 KB ELF alignment; only 64-bit ABIs do.
        case "$abi" in
          armeabi-v7a|x86)
            ;;
          *)
            bad_alignment=1
            echo "$so: UNALIGNED LOAD segment ($alignment)"
            ;;
        esac
        ;;
      *)
        bad_alignment=1
        echo "$so: UNALIGNED LOAD segment ($alignment)"
        ;;
    esac
  done <<< "$alignments"

  if [[ $bad_alignment -eq 1 ]]; then
    unaligned+=("$so")
  else
    echo "$so: ALIGNED ($alignments)"
  fi

  inspected=$((inspected + 1))
}

if [[ -d "$target" ]]; then
  if ! find "$target" -type f -name '*.so' -print0 >"$tmp/so_list.txt"; then
    echo "::error::Failed to enumerate native libraries in $target" >&2
    exit 1
  fi
  while IFS= read -r -d '' so; do
    check_so "$so"
  done < "$tmp/so_list.txt"

  if [[ $inspected -eq 0 ]]; then
    echo "No native libraries found; ELF verification not applicable."
    exit 0
  fi
else
  if [[ ! -f "$target" ]]; then
    echo "::error::Not a regular file: $target" >&2
    exit 1
  fi

  # Require a Build Tools release that supports 16 KB ZIP alignment.
  # Some build-tools releases reject "--help" (for example
  # "zipalign: invalid option -- '-'"), so probe with a bare invocation
  # instead and treat a non-empty usage/help output as success. Tool
  # presence was already verified above with command -v.
  zipalign >"$tmp/zipalign_help.txt" 2>&1 || true
  if [[ ! -s "$tmp/zipalign_help.txt" ]]; then
    echo "::error::zipalign could not be executed" >&2
    exit 1
  fi
  if ! grep -q -- '-P <pagesize_kb>' "$tmp/zipalign_help.txt"; then
    echo "::error::Installed zipalign does not support -P 16" >&2
    cat "$tmp/zipalign_help.txt" >&2
    exit 1
  fi

  set +e
  zipalign -v -c -P 16 4 "$target" >"$tmp/zipalign.out" 2>&1
  zipalign_rc=$?
  set -e
  if [[ $zipalign_rc -ne 0 ]]; then
    echo "::error::ZIP alignment validation failed for $target" >&2
    cat "$tmp/zipalign.out" >&2
    exit "$zipalign_rc"
  fi
  cat "$tmp/zipalign.out"

  # Determine whether the APK contains native libraries without treating a
  # library-free APK as an extraction failure.
  set +e
  unzip -Z1 "$target" 'lib/*/*.so' >"$tmp/entries.txt" 2>"$tmp/entries.err"
  list_rc=$?
  set -e

  if [[ $list_rc -eq 11 ]]; then
    echo "No native libraries found; ELF verification not applicable."
    exit 0
  fi
  if [[ $list_rc -ne 0 ]]; then
    echo "::error::Could not inspect APK contents: $target" >&2
    cat "$tmp/entries.err" >&2
    exit "$list_rc"
  fi

  if ! unzip -q "$target" 'lib/*/*.so' -d "$tmp/extracted" >"$tmp/unzip.out" 2>&1; then
    echo "::error::Failed to extract native libraries from $target" >&2
    cat "$tmp/unzip.out" >&2
    exit 1
  fi

  if ! find "$tmp/extracted" -type f -name '*.so' -print0 >"$tmp/so_list.txt"; then
    echo "::error::Failed to enumerate extracted native libraries" >&2
    exit 1
  fi
  while IFS= read -r -d '' so; do
    check_so "$so"
  done < "$tmp/so_list.txt"

  if [[ $inspected -eq 0 ]]; then
    echo "::error::APK declared native libraries but none were inspected" >&2
    exit 1
  fi
fi

if [[ ${#unaligned[@]} -gt 0 ]]; then
  echo "Found ${#unaligned[@]} unaligned libs" >&2
  exit 1
fi

echo "ELF Verification Successful ($inspected libraries inspected)"
