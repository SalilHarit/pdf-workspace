#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ ! -f gradlew ]]; then echo 'Gradle wrapper missing.' >&2; exit 2; fi
if ! command -v adb >/dev/null || ! adb get-state >/dev/null 2>&1; then
  echo 'No online Android device or emulator found. Start one before running device tests.' >&2
  exit 2
fi
bash ./gradlew --no-daemon \
  :app:connectedDebugAndroidTest \
  :core:database:connectedDebugAndroidTest \
  :core:pdf:connectedDebugAndroidTest \
  :feature:workspace:connectedDebugAndroidTest \
  "$@"
