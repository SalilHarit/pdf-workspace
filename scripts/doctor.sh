#!/usr/bin/env bash
set -u
failed=0
for tool in git java adb; do
  if command -v "$tool" >/dev/null; then "$tool" --version 2>/dev/null || "$tool" -version; else echo "Missing from PATH: $tool"; failed=1; fi
done
printf 'ANDROID_HOME=%s\nANDROID_SDK_ROOT=%s\nJAVA_HOME=%s\n' "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" "${JAVA_HOME:-}"
if command -v adb >/dev/null; then adb devices -l; fi
if [[ -f ./gradlew ]]; then bash ./gradlew --version || failed=1; else echo 'Gradle wrapper not yet created'; fi
exit "$failed"
