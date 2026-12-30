#!/usr/bin/env bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"

if [[ -f "$REPO_ROOT/local.properties" ]]; then
  CONFIGURED_SDK="$(sed -n 's/^sdk\.dir=//p' "$REPO_ROOT/local.properties" | head -n 1)"
  if [[ -n "$CONFIGURED_SDK" ]]; then
    SDK_ROOT="$CONFIGURED_SDK"
  fi
fi

export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_HOME="$SDK_ROOT"

cd "$REPO_ROOT"

./gradlew testDebugUnitTest assembleDebug

if [[ "${1:-}" == "--instrumented" ]]; then
  if [[ ! -x "$SDK_ROOT/platform-tools/adb" ]]; then
    echo "ADB was not found. Run ./scripts/setup_test_env.sh first." >&2
    exit 1
  fi

  DEVICES="$("$SDK_ROOT/platform-tools/adb" devices | awk 'NR > 1 && $2 == "device" { print $1 }')"
  if [[ -z "$DEVICES" ]]; then
    echo "No online Android device or emulator found." >&2
    exit 1
  fi

  ./gradlew connectedDebugAndroidTest
fi
