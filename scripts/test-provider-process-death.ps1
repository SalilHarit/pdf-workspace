$ErrorActionPreference = 'Stop'
$packageName = 'org.codeforgelabs.pdfworkspace'
$testRunner = 'org.codeforgelabs.pdfworkspace.test/androidx.test.runner.AndroidJUnitRunner'
$cleanupTest = 'org.codeforgelabs.pdfworkspace.ExternalProviderGrantTest#persistableProviderGrantIsRetainedByTheApp'
$fixtureUri = 'content://org.codeforgelabs.pdfworkspace.test.pdfprovider/provider-fixture.pdf'
$providerUri = 'content://org.codeforgelabs.pdfworkspace.test.pdfprovider'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$remoteDump = "/sdcard/pdf-workspace-process-death-$([guid]::NewGuid().ToString('N')).xml"
$localDump = Join-Path $env:TEMP "pdf-workspace-process-death-$([guid]::NewGuid().ToString('N')).xml"
$testApksInstalled = $false
$grantPrepared = $false
$uiMayBeActive = $false
$resultMessage = $null

function Invoke-Adb {
  param([Parameter(Mandatory = $true)][string[]]$Arguments)

  $previousErrorActionPreference = $ErrorActionPreference
  try {
    $ErrorActionPreference = 'Continue'
    $output = & adb @Arguments 2>&1
    $exitCode = $LASTEXITCODE
  } finally {
    $ErrorActionPreference = $previousErrorActionPreference
  }
  if ($exitCode -ne 0) {
    throw "adb $($Arguments -join ' ') failed: $($output -join "`n")"
  }
  return ($output -join "`n")
}

function Get-UiDocument {
  Invoke-Adb @('shell', 'uiautomator', 'dump', $remoteDump) | Out-Null
  Invoke-Adb @('pull', $remoteDump, $localDump) | Out-Null
  [xml](Get-Content -LiteralPath $localDump -Raw)
}

function Get-UiNodes {
  param([xml]$Document)
  @($Document.SelectNodes('//node'))
}

function Wait-ForUiText {
  param(
    [Parameter(Mandatory = $true)][string]$Text,
    [int]$TimeoutSeconds = 30
  )

  $timer = [Diagnostics.Stopwatch]::StartNew()
  while ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
    $document = Get-UiDocument
    foreach ($node in (Get-UiNodes $document)) {
      if ($node.GetAttribute('text') -ceq $Text) { return $node }
    }
    Start-Sleep -Milliseconds 400
  }
  throw "Timed out waiting for UI text '$Text'."
}

function Wait-ForUiDescription {
  param(
    [Parameter(Mandatory = $true)][string]$Description,
    [int]$TimeoutSeconds = 30
  )

  $timer = [Diagnostics.Stopwatch]::StartNew()
  while ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
    $document = Get-UiDocument
    foreach ($node in (Get-UiNodes $document)) {
      if ($node.GetAttribute('content-desc') -ceq $Description) { return $node }
    }
    Start-Sleep -Milliseconds 400
  }
  throw "Timed out waiting for UI content description '$Description'."
}

function Get-UiNodeByTextPattern {
  param([Parameter(Mandatory = $true)][string]$Pattern)

  $document = Get-UiDocument
  foreach ($node in (Get-UiNodes $document)) {
    if ($node.GetAttribute('text') -match $Pattern) { return $node }
  }
  throw "Could not find a UI text node matching '$Pattern'."
}

function Get-UiNodeByDescription {
  param([Parameter(Mandatory = $true)][string]$Description)

  $document = Get-UiDocument
  foreach ($node in (Get-UiNodes $document)) {
    if ($node.GetAttribute('content-desc') -ceq $Description) { return $node }
  }
  return $null
}

function Tap-UiNode {
  param([Parameter(Mandatory = $true)]$Node)

  if ($Node.GetAttribute('bounds') -notmatch '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
    throw "UI node has invalid bounds: $($Node.GetAttribute('bounds'))"
  }
  $left = [int]$Matches[1]
  $top = [int]$Matches[2]
  $right = [int]$Matches[3]
  $bottom = [int]$Matches[4]
  $x = [int](($left + $right) / 2)
  $y = [int](($top + $bottom) / 2)
  Invoke-Adb @('shell', 'input', 'tap', "$x", "$y") | Out-Null
}

function Tap-UiText {
  param([Parameter(Mandatory = $true)][string]$Text)
  Tap-UiNode (Wait-ForUiText $Text)
}

function Set-ReaderPage {
  param([Parameter(Mandatory = $true)][int]$Page)

  Tap-UiText 'Go'
  Wait-ForUiText 'Go to page' | Out-Null
  $document = Get-UiDocument
  $field = $null
  foreach ($node in (Get-UiNodes $document)) {
    if ($node.GetAttribute('class') -ceq 'android.widget.EditText') {
      $field = $node
      break
    }
  }
  if ($null -eq $field) { throw 'Go-to-page field was not exposed in the UI hierarchy.' }
  Tap-UiNode $field
  Invoke-Adb @('shell', 'input', 'keyevent', '123') | Out-Null
  Invoke-Adb @('shell', 'input', 'keyevent', '67') | Out-Null
  Invoke-Adb @('shell', 'input', 'text', "$Page") | Out-Null
  Invoke-Adb @('shell', 'input', 'keyevent', '4') | Out-Null
  Tap-UiText 'Go'
  Wait-ForUiText "Page $Page of 3" | Out-Null
}

function Get-AppProcessIds {
  $output = & adb shell pidof $packageName 2>$null
  $exitCode = $LASTEXITCODE
  if ($exitCode -eq 1) { return @() }
  if ($exitCode -ne 0) { throw "Could not query the app PID (adb exit $exitCode)." }
  @($output -join ' ' -split '\s+' | Where-Object { $_ -match '^\d+$' })
}

function Wait-ForAppExit {
  param(
    [Parameter(Mandatory = $true)][string]$ExpectedPid,
    [int]$TimeoutSeconds = 20
  )
  $timer = [Diagnostics.Stopwatch]::StartNew()
  while ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
    if (@(Get-AppProcessIds) -notcontains $ExpectedPid) { return }
    Start-Sleep -Milliseconds 400
  }
  throw "The original app process (PID $ExpectedPid) did not exit after adb shell am kill."
}

function Wait-ForAppBackground {
  param([int]$TimeoutSeconds = 15)
  $timer = [Diagnostics.Stopwatch]::StartNew()
  while ($timer.Elapsed.TotalSeconds -lt $TimeoutSeconds) {
    $activities = Invoke-Adb @('shell', 'dumpsys', 'activity', 'activities')
    if (
      $timer.Elapsed.TotalSeconds -ge 2 -and
      $activities -notmatch "topResumedActivity=.*$packageName/"
    ) { return }
    Start-Sleep -Milliseconds 400
  }
  throw 'The app did not leave the foreground after sending Home.'
}

$cleanupErrors = @()
try {
  if (!(Test-Path (Join-Path $repoRoot 'gradlew.bat'))) { throw 'Gradle wrapper missing.' }
  if (!(Get-Command adb -ErrorAction SilentlyContinue)) { throw 'adb is missing from PATH.' }
  $deviceState = (Invoke-Adb @('get-state')).Trim()
  if ($deviceState -ne 'device') {
    throw 'No online Android device or emulator found. Start one before running this test.'
  }
  $sdkRoot = $env:ANDROID_HOME
  if (-not $sdkRoot) { $sdkRoot = $env:ANDROID_SDK_ROOT }
  if (-not $sdkRoot) {
    $adbDirectory = Split-Path (Get-Command adb).Source -Parent
    $sdkRoot = (Resolve-Path (Join-Path $adbDirectory '..')).Path
  }
  if (-not (Test-Path (Join-Path $sdkRoot 'platform-tools\adb.exe'))) {
    throw "Android SDK root could not be resolved from adb: $sdkRoot"
  }
  $env:ANDROID_HOME = $sdkRoot
  $env:ANDROID_SDK_ROOT = $sdkRoot

  Push-Location $repoRoot
  try {
    & .\gradlew.bat --no-daemon :app:installDebug :app:installDebugAndroidTest --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle install failed with exit code $LASTEXITCODE." }
    $testApksInstalled = $true
  } finally {
    Pop-Location
  }

  $grantPrepared = $true
  Invoke-Adb @(
    'shell', 'content', 'call', '--uri', $fixtureUri,
    '--method', 'grant-read-to-sender', '--arg', 'com.android.shell',
    '--extra', 'persistable:b:true'
  ) | Out-Null

  $uiMayBeActive = $true
  Invoke-Adb @(
    'shell', 'am', 'start', '-W', '-n', "$packageName/.MainActivity",
    '-a', 'android.intent.action.VIEW', '-d', $fixtureUri,
    '-t', 'application/pdf', '-f', '0x41'
  ) | Out-Null
  Wait-ForUiText 'Page 1 of 3' | Out-Null
  Set-ReaderPage 2
  Tap-UiNode (Get-UiNodeByTextPattern '^\d+%$')
  Wait-ForUiText '100%' | Out-Null
  Tap-UiText '+'
  Wait-ForUiText '125%' | Out-Null
  Tap-UiText '+'
  Wait-ForUiText '150%' | Out-Null

  $originalPids = @(Get-AppProcessIds)
  if ($originalPids.Count -eq 0) { throw 'Could not confirm the app process before termination.' }
  $originalPid = $originalPids[0]
  Invoke-Adb @('shell', 'input', 'keyevent', '3') | Out-Null
  Wait-ForAppBackground
  Invoke-Adb @('shell', 'am', 'kill', $packageName) | Out-Null
  Wait-ForAppExit -ExpectedPid $originalPid

  Invoke-Adb @('shell', 'input', 'keyevent', '187') | Out-Null
  Tap-UiNode (Wait-ForUiDescription 'PDF Workspace')
  Wait-ForUiText 'Page 2 of 3' | Out-Null
  Wait-ForUiText '150%' | Out-Null
  $restoredPids = @(Get-AppProcessIds)
  if ($restoredPids.Count -eq 0) { throw 'The app did not start when its retained Recents task was reopened.' }
  if ($restoredPids -contains $originalPid) {
    throw "Process ID did not change; expected a process-death restore (PID $originalPid)."
  }
  $restoredPid = $restoredPids -join ','

  $resultMessage = "PASS: provider-backed page 2 and 150% zoom restored after process death (PID $originalPid -> $restoredPid)."
} catch {
  $testFailure = $_
} finally {
  if ($uiMayBeActive) {
    try {
      $closeNode = Get-UiNodeByDescription 'Close provider-fixture.pdf'
      if ($null -ne $closeNode) { Tap-UiNode $closeNode }
    } catch {
      $cleanupErrors += "Could not close the synthetic fixture tab: $($_.Exception.Message)"
    }
  }

  if ($testApksInstalled) {
    $cleanupOutput = & adb shell am instrument -w -e class $cleanupTest $testRunner 2>&1
    if ($LASTEXITCODE -ne 0) {
      $cleanupErrors += "Persistable-grant cleanup test failed: $($cleanupOutput -join "`n")"
    }
  }

  if ($grantPrepared) {
    $revokeOutput = & adb shell content call --uri $providerUri --method revoke-read-grant --arg $fixtureUri 2>&1
    if ($LASTEXITCODE -ne 0) {
      $cleanupErrors += "Synthetic provider grant revocation failed: $($revokeOutput -join "`n")"
    }
  }

  if (Get-Command adb -ErrorAction SilentlyContinue) {
    $removeOutput = & adb shell rm -f $remoteDump 2>&1
    if ($LASTEXITCODE -ne 0) {
      $cleanupErrors += "Could not remove the device UI dump: $($removeOutput -join "`n")"
    }
  }
  if (Test-Path -LiteralPath $localDump) {
    Remove-Item -LiteralPath $localDump -Force
  }
  if ($cleanupErrors.Count -gt 0 -or $null -ne $testFailure) {
    $failureMessages = @()
    if ($null -ne $testFailure) { $failureMessages += "Test failed: $($testFailure.Exception.Message)" }
    if ($cleanupErrors.Count -gt 0) { $failureMessages += "Cleanup failed:`n- $($cleanupErrors -join "`n- ")" }
    throw ($failureMessages -join "`n")
  }
}

Write-Output $resultMessage
