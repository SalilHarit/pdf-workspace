#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ ! -f gradlew ]]; then echo 'Run Phase 0: Gradle wrapper missing.' >&2; exit 2; fi
bash ./gradlew --no-daemon \
  :app:assembleDebug \
  :app:testDebugUnitTest \
  :core:model:testDebugUnitTest \
  :core:database:testDebugUnitTest \
  :core:filesystem:testDebugUnitTest \
  :core:pdf:testDebugUnitTest \
  :core:jobs:testDebugUnitTest \
  :core:observability:testDebugUnitTest \
  :feature:workspace:testDebugUnitTest \
  :app:lintDebug \
  :core:model:lintDebug \
  :core:database:lintDebug \
  :core:filesystem:lintDebug \
  :core:pdf:lintDebug \
  :core:jobs:lintDebug \
  :core:observability:lintDebug \
  :feature:workspace:lintDebug \
  "$@"
