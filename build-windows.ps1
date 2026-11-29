$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $Root

# Resolve Android SDK from environment or the standard Windows location.
$Sdk = $env:ANDROID_SDK_ROOT
if (-not $Sdk) { $Sdk = $env:ANDROID_HOME }
if (-not $Sdk) { $Sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
if (-not (Test-Path $Sdk)) { throw "Android SDK not found at $Sdk. Install Android Studio SDK first." }
$env:ANDROID_HOME = $Sdk
$env:ANDROID_SDK_ROOT = $Sdk

# Use Android Studio's bundled Java if JAVA_HOME is not already configured.
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
  $Candidates = @(
    (Join-Path $env:ProgramFiles 'Android\Android Studio\jbr'),
    (Join-Path $env:LOCALAPPDATA 'Programs\Android Studio\jbr')
  )
  foreach ($Candidate in $Candidates) {
    if (Test-Path (Join-Path $Candidate 'bin\java.exe')) { $env:JAVA_HOME = $Candidate; break }
  }
}
if (-not $env:JAVA_HOME -or -not (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
  throw 'Java 17+ was not found. Install/open Android Studio or set JAVA_HOME.'
}
$env:Path = (Join-Path $env:JAVA_HOME 'bin') + ';' + $env:Path

# Install the exact NDK required by this project when sdkmanager is available.
$SdkManager = Join-Path $Sdk 'cmdline-tools\latest\bin\sdkmanager.bat'
if (Test-Path $SdkManager) {
  & $SdkManager --sdk_root=$Sdk 'ndk;27.0.12077973'
  if ($LASTEXITCODE -ne 0) { throw 'NDK installation failed. Open Android Studio > SDK Manager > SDK Tools and install NDK 27.0.12077973.' }
} elseif (-not (Test-Path (Join-Path $Sdk 'ndk\27.0.12077973'))) {
  throw 'SDK Manager command-line tools not found. Install NDK 27.0.12077973 from Android Studio > Tools > SDK Manager > SDK Tools > Show Package Details.'
}

& .\gradlew.bat :app:assembleDebug
if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed. Send the complete final error output.' }
Write-Host "`nBUILD SUCCESS: app\build\outputs\apk\debug\app-debug.apk" -ForegroundColor Green
