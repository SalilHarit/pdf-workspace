$ErrorActionPreference = 'Stop'
Push-Location "$PSScriptRoot/.."
try {
  if (!(Test-Path './gradlew.bat')) { throw 'Gradle wrapper missing.' }
  if (!(Get-Command adb -ErrorAction SilentlyContinue)) { throw 'adb is missing from PATH.' }
  $deviceState = & adb get-state 2>$null
  if ($LASTEXITCODE -ne 0 -or $deviceState -ne 'device') {
    throw 'No online Android device or emulator found. Start one before running device tests.'
  }
  & ./gradlew.bat --no-daemon `
    :app:connectedDebugAndroidTest `
    :core:database:connectedDebugAndroidTest `
    :core:pdf:connectedDebugAndroidTest `
    :feature:workspace:connectedDebugAndroidTest @args
  if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally { Pop-Location }
