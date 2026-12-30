#!/usr/bin/env bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
SDK_ROOT="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
CMDLINE_TOOLS="$SDK_ROOT/cmdline-tools/latest"
CMDLINE_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

if [[ "$(uname -s)" != "Linux" && "$(uname -s)" != "Darwin" ]]; then
  echo "This setup script supports Linux and macOS." >&2
  exit 1
fi

if ! command -v java >/dev/null 2>&1; then
  echo "Java 17 is required but java was not found." >&2
  exit 1
fi

JAVA_VERSION="$(java -version 2>&1 | head -n 1)"
if [[ "$JAVA_VERSION" != *'"17.'* ]]; then
  echo "Java 17 is required. Current runtime: $JAVA_VERSION" >&2
  exit 1
fi

if [[ ! -x "$CMDLINE_TOOLS/bin/sdkmanager" ]]; then
  mkdir -p "$SDK_ROOT/cmdline-tools"
  TMP_ZIP="$(mktemp)"
  TMP_DIR="$(mktemp -d)"
  trap 'rm -f "$TMP_ZIP"; rm -rf "$TMP_DIR"' EXIT

  echo "Downloading Android command-line tools..."
  curl -fL "$CMDLINE_URL" -o "$TMP_ZIP"
  unzip -q "$TMP_ZIP" -d "$TMP_DIR"
  rm -rf "$CMDLINE_TOOLS"
  mv "$TMP_DIR/cmdline-tools" "$CMDLINE_TOOLS"
fi

export ANDROID_SDK_ROOT="$SDK_ROOT"
export ANDROID_HOME="$SDK_ROOT"

yes | "$CMDLINE_TOOLS/bin/sdkmanager" --sdk_root="$SDK_ROOT" --licenses >/dev/null
"$CMDLINE_TOOLS/bin/sdkmanager" --sdk_root="$SDK_ROOT" \
  "platform-tools" \
  "platforms;android-35" \
  "build-tools;35.0.0"

printf 'sdk.dir=%s\n' "$SDK_ROOT" > "$REPO_ROOT/local.properties"
echo "Android test environment ready at $SDK_ROOT"
