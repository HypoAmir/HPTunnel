@echo off
setlocal
set "APP_HOME=%~dp0"
set "GRADLE_HOME_DIR=%USERPROFILE%\.gradle\hptunnel-bootstrap\gradle-8.9"
set "GRADLE_BIN=%GRADLE_HOME_DIR%\bin\gradle.bat"
if not exist "%GRADLE_BIN%" (
  echo Downloading and verifying Gradle 8.9...
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $url='https://services.gradle.org/distributions/gradle-8.9-bin.zip'; $zip=Join-Path $env:TEMP 'hptunnel-gradle-8.9.zip'; $tmp=Join-Path $env:TEMP 'hptunnel-gradle-unpack'; $expected='d725d707bfabd4dfdc958c624003b3c80accc03f7037b5122c4b1d0ef15cecab'; Invoke-WebRequest -UseBasicParsing $url -OutFile $zip; $actual=(Get-FileHash $zip -Algorithm SHA256).Hash.ToLowerInvariant(); if($actual -ne $expected){Remove-Item -Force $zip; throw 'Gradle distribution SHA-256 mismatch'}; if(Test-Path $tmp){Remove-Item -Recurse -Force $tmp}; Expand-Archive -Force $zip $tmp; New-Item -ItemType Directory -Force (Split-Path '%GRADLE_HOME_DIR%') | Out-Null; Move-Item -Force (Join-Path $tmp 'gradle-8.9') '%GRADLE_HOME_DIR%'; Remove-Item -Force $zip; Remove-Item -Recurse -Force $tmp"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_BIN%" -p "%APP_HOME%" %*
exit /b %ERRORLEVEL%
