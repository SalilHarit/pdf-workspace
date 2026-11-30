$ErrorActionPreference = 'Continue'
$missing = $false
foreach ($tool in @('git','java','adb')) {
  if (Get-Command $tool -ErrorAction SilentlyContinue) {
    switch ($tool) { 'java' { & java -version }; 'adb' { & adb version }; default { & git --version } }
  } else { Write-Warning "Missing from PATH: $tool"; $missing = $true }
}
Write-Output "ANDROID_HOME=$env:ANDROID_HOME"
Write-Output "ANDROID_SDK_ROOT=$env:ANDROID_SDK_ROOT"
Write-Output "JAVA_HOME=$env:JAVA_HOME"
if (Get-Command adb -ErrorAction SilentlyContinue) { & adb devices -l }
if (Test-Path "$PSScriptRoot/../gradlew.bat") { & "$PSScriptRoot/../gradlew.bat" --version; if ($LASTEXITCODE -ne 0) { $missing = $true } } else { Write-Output 'Gradle wrapper not yet created' }
if ($missing) { exit 1 }; exit 0
