#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
DEST="$ROOT/vendor/amneziawg-android"
TAG="v3.1.20260814"

if [[ -d "$DEST/.git" ]]; then
  git -C "$DEST" fetch --tags --depth 1 origin "$TAG"
  git -C "$DEST" checkout --detach "$TAG"
  git -C "$DEST" submodule update --init --recursive --depth 1
else
  mkdir -p "$ROOT/vendor"
  git clone --depth 1 --branch "$TAG" --recurse-submodules \
    https://github.com/amnezia-vpn/amneziawg-android.git "$DEST"
fi

# Validate PersistentKeepalive values while retaining single values and ranges.
PEER_FILE="$DEST/tunnel/src/main/java/org/amnezia/awg/config/Peer.java"
python3 - "$PEER_FILE" <<'PY'
from pathlib import Path
import sys
p = Path(sys.argv[1])
s = p.read_text()
old = """            final String trimmed = persistentKeepalive.trim();
            if (trimmed.isEmpty() || trimmed.equalsIgnoreCase("off")) {
                this.persistentKeepalive = Optional.empty();
            } else {
                this.persistentKeepalive = Optional.of(trimmed);
            }
            return this;"""
new = """            final String trimmed = persistentKeepalive.trim();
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
            return this;"""
if old not in s:
    raise SystemExit("Expected PersistentKeepalive method not found")
p.write_text(s.replace(old, new, 1))
PY

# Replace the empty Endpoint fixture with a genuinely malformed syntax line.
SYNTAX_FIXTURE="$DEST/tunnel/src/test/resources/syntax-error.conf"
python3 - "$SYNTAX_FIXTURE" <<'PY'
from pathlib import Path
import sys
p = Path(sys.argv[1])
s = p.read_text()
old = "Endpoint = "
if old not in s:
    raise SystemExit("Expected syntax-error fixture content not found")
p.write_text(s.replace(old, "this is not a valid attribute", 1))
PY

printf '\nAmneziaWG source ready: %s (%s)\n' "$DEST" "$TAG"
printf 'Next: ./gradlew :app:assembleDebug\n'
