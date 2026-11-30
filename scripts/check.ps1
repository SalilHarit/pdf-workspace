$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/.."
try {
  if (!(Test-Path './gradlew.bat')) { throw 'Run Phase 0: Gradle wrapper missing.' }
  $tasks = @(
    ':app:assembleDebug',
    ':app:testDebugUnitTest',
    ':core:model:testDebugUnitTest',
    ':core:database:testDebugUnitTest',
    ':core:filesystem:testDebugUnitTest',
    ':core:pdf:testDebugUnitTest',
    ':core:jobs:testDebugUnitTest',
    ':core:observability:testDebugUnitTest',
    ':feature:workspace:testDebugUnitTest',
    ':app:lintDebug',
    ':core:model:lintDebug',
    ':core:database:lintDebug',
    ':core:filesystem:lintDebug',
    ':core:pdf:lintDebug',
    ':core:jobs:lintDebug',
    ':core:observability:lintDebug',
    ':feature:workspace:lintDebug'
  )
  & ./gradlew.bat --no-daemon @tasks @args
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally { Pop-Location }
