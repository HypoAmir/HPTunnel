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

printf '\nAmneziaWG source ready: %s (%s)\n' "$DEST" "$TAG"
printf 'Next: ./gradlew :app:assembleDebug\n'
