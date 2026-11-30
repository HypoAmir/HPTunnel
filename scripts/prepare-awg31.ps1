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


# Apply the same parser validation and corrected syntax fixture used by CI.
$PeerFile = Join-Path $Dest 'tunnel/src/main/java/org/amnezia/awg/config/Peer.java'
$PeerSource = [System.IO.File]::ReadAllText($PeerFile)
$OldParser = @'
            final String trimmed = persistentKeepalive.trim();
            if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("off")) {
                this.persistentKeepalive = Optional.empty();
            } else {
                this.persistentKeepalive = Optional.of(trimmed);
            }
            return this;
'@
$NewParser = @'
            final String trimmed = persistentKeepalive.trim();
            if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("off")) {
                this.persistentKeepalive = Optional.empty();
            } else {
                try {
                    final String[] bounds = trimmed.split("-", -1);
                    if (bounds.length > 2)
                        throw new NumberFormatException("Invalid keepalive range");
                    for (final String bound : bounds) {
                        final int value = Integer.parseInt(bound);
                        if (value < 0)
                            throw new NumberFormatException("Negative keepalive value");
                    }
                    if (bounds.length == 2 &&
                            Integer.parseInt(bounds[0]) > Integer.parseInt(bounds[1]))
                        throw new BadConfigException(Section.PEER, Location.PERSISTENT_KEEPALIVE,
                                Reason.INVALID_VALUE, trimmed);
                } catch (final NumberFormatException e) {
                    throw new BadConfigException(Section.PEER, Location.PERSISTENT_KEEPALIVE,
                            trimmed, e);
                }
                this.persistentKeepalive = Optional.of(trimmed);
            }
            return this;
'@
if (-not $PeerSource.Contains($OldParser)) {
    throw 'Expected PersistentKeepalive parser block was not found; refusing to patch unknown upstream source.'
}
$PeerSource = $PeerSource.Replace($OldParser, $NewParser)
[System.IO.File]::WriteAllText($PeerFile, $PeerSource)

$SyntaxFixture = Join-Path $Dest 'tunnel/src/test/resources/syntax-error.conf'
$SyntaxText = [System.IO.File]::ReadAllText($SyntaxFixture)
if (-not $SyntaxText.Contains('Endpoint = ')) {
    throw 'Expected syntax-error fixture content was not found.'
}
$SyntaxText = $SyntaxText.Replace('Endpoint = ', 'this is not a valid attribute')
[System.IO.File]::WriteAllText($SyntaxFixture, $SyntaxText)

Write-Host "`nOfficial AmneziaWG source ready at: $Dest" -ForegroundColor Green
Write-Host "Version: $Tag"
Write-Host 'Next: .\gradlew.bat :app:assembleDebug'
