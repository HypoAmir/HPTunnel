$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$Project = Join-Path $Root 'HPTunnel.Desktop\HPTunnel.Desktop.csproj'
$Out = Join-Path $Root 'artifacts'
if (-not (Get-Command dotnet -ErrorAction SilentlyContinue)) { throw '.NET SDK 10 or later is required.' }
dotnet restore $Project
if ($LASTEXITCODE -ne 0) { throw 'Restore failed.' }
dotnet publish $Project -c Release -r win-x64 --self-contained false -p:Platform=x64 -o (Join-Path $Out 'framework-dependent')
if ($LASTEXITCODE -ne 0) { throw 'Framework-dependent publish failed.' }
dotnet publish $Project -c Release -r win-x64 --self-contained true -p:Platform=x64 -p:WindowsAppSDKSelfContained=true -o (Join-Path $Out 'self-contained')
if ($LASTEXITCODE -ne 0) { throw 'Self-contained publish failed.' }
Write-Host "Both x64 builds completed in $Out" -ForegroundColor Green
