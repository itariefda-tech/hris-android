#!/usr/bin/env sh
set -eu

artifact="app/build/outputs/apk/debug/app-debug.apk"
if [ ! -f "$artifact" ]; then
  echo "Debug APK not found: $artifact" >&2
  exit 1
fi

shasum -a 256 "$artifact"

