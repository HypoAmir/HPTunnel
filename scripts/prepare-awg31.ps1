$ErrorActionPreference = 'Stop'

$Root = Split-Path -Parent $PSScriptRoot
$Dest = Join-Path $Root 'vendor/amneziawg-android'
$Tag = 'v3.1.20260814'
$Repo = 'https://github.com/amnezia-vpn/amneziawg-android.git'

if (-not (Get-Command git -ErrorAction SilentlyContinue)) {
    throw 'Git was not found. Install Git for Windows, reopen PowerShell, and run this script again.'
}

New-Item -ItemType Directory -Force -Path (Split-Path -Parent $Dest) | Out-Null

if (Test-Path (Join-Path $Dest '.git')) {
    git -C $Dest fetch --tags --depth 1 origin $Tag
    if ($LASTEXITCODE -ne 0) { throw 'Could not fetch the official AmneziaWG tag.' }
    git -C $Dest checkout --detach $Tag
    if ($LASTEXITCODE -ne 0) { throw 'Could not check out the official AmneziaWG tag.' }
    git -C $Dest submodule update --init --recursive --depth 1
    if ($LASTEXITCODE -ne 0) { throw 'Could not download AmneziaWG submodules.' }
} else {
    if (Test-Path $Dest) { Remove-Item -Recurse -Force $Dest }
    git clone --depth 1 --branch $Tag --recurse-submodules $Repo $Dest
    if ($LASTEXITCODE -ne 0) { throw 'Could not clone the official AmneziaWG source. Check internet access and GitHub availability.' }
}

$TunnelBuild = Join-Path $Dest 'tunnel/build.gradle.kts'
if (-not (Test-Path $TunnelBuild)) {
    throw "The upstream checkout is incomplete: $TunnelBuild was not found. Delete vendor/amneziawg-android and run this script again."
}

Write-Host "`nOfficial AmneziaWG source ready at: $Dest" -ForegroundColor Green
Write-Host "Version: $Tag"
Write-Host 'Next: .\gradlew.bat :app:assembleDebug'
