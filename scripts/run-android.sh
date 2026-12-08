#!/usr/bin/env bash
# Builds Mosaic (fast "preview" build), installs it on every connected phone and opens it.
set -euo pipefail
cd "$(dirname "$0")/.."
phones=$(adb devices | awk 'NR > 1 && $2 == "device" { print $1 }')
if [ -z "$phones" ]; then
  echo "No phone ready. Plug it in with USB debugging on, tap Allow, then run again." >&2
  exit 1
fi
./gradlew :androidApp:assemblePreview --console=plain -q
for phone in $phones; do
  adb -s "$phone" install -r androidApp/build/outputs/apk/preview/androidApp-preview.apk >/dev/null
  adb -s "$phone" shell am start -n app.mosaic.tracker/app.mosaic.android.MainActivity >/dev/null
  echo "Mosaic is open on $(adb -s "$phone" shell getprop ro.product.model | tr -d '\r')."
done
