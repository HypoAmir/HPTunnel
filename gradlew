#!/usr/bin/env sh
# HPTunnel bootstrap launcher. It downloads the pinned Gradle distribution and
# verifies its official SHA-256 before extraction. It intentionally does not
# pretend to be the canonical Gradle Wrapper JAR launcher.
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
PROPS="$APP_HOME/gradle/wrapper/gradle-wrapper.properties"
DIST_URL=$(sed -n 's/^distributionUrl=//p' "$PROPS" | sed 's/\\:/:/g' | sed 's/\\\\/\\/g')
EXPECTED=$(sed -n 's/^distributionSha256Sum=//p' "$PROPS")
[ -n "$DIST_URL" ] || { echo "Missing distributionUrl in $PROPS" >&2; exit 1; }
[ -n "$EXPECTED" ] || { echo "Missing distributionSha256Sum in $PROPS" >&2; exit 1; }
VERSION=$(printf '%s' "$DIST_URL" | sed -E 's#.*gradle-([0-9.]+)-(bin|all)\.zip#\1#')
GRADLE_HOME_DIR="${GRADLE_USER_HOME:-$HOME/.gradle}/hptunnel-bootstrap/gradle-$VERSION"
GRADLE_BIN="$GRADLE_HOME_DIR/bin/gradle"
if [ ! -x "$GRADLE_BIN" ]; then
  mkdir -p "$(dirname "$GRADLE_HOME_DIR")"
  TMP_ZIP="${TMPDIR:-/tmp}/hptunnel-gradle-$VERSION.zip"
  TMP_DIR="${TMPDIR:-/tmp}/hptunnel-gradle-unpack-$$"
  echo "Downloading pinned Gradle $VERSION..."
  if command -v curl >/dev/null 2>&1; then curl -fL "$DIST_URL" -o "$TMP_ZIP"
  elif command -v wget >/dev/null 2>&1; then wget -O "$TMP_ZIP" "$DIST_URL"
  else echo "Install curl or wget to download Gradle." >&2; exit 1; fi
  if command -v sha256sum >/dev/null 2>&1; then ACTUAL=$(sha256sum "$TMP_ZIP" | awk '{print $1}')
  elif command -v shasum >/dev/null 2>&1; then ACTUAL=$(shasum -a 256 "$TMP_ZIP" | awk '{print $1}')
  else echo "Install sha256sum or shasum to verify Gradle." >&2; exit 1; fi
  [ "$ACTUAL" = "$EXPECTED" ] || { echo "Gradle checksum mismatch: expected $EXPECTED, got $ACTUAL" >&2; rm -f "$TMP_ZIP"; exit 1; }
  mkdir -p "$TMP_DIR"
  unzip -q "$TMP_ZIP" -d "$TMP_DIR"
  mv "$TMP_DIR/gradle-$VERSION" "$GRADLE_HOME_DIR"
  rm -rf "$TMP_DIR" "$TMP_ZIP"
fi
exec "$GRADLE_BIN" -p "$APP_HOME" "$@"
