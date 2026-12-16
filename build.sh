#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
: "${SDK:?Android SDK required}"
P="$SDK/platforms/android-35/android.jar"; BT="$SDK/build-tools/35.0.0"
mkdir -p build/classes build/dex
javac --release 8 -cp "$P" -d build/classes $(find src -name '*.java')
jar cf build/classes.jar -C build/classes .
"$BT/d8" --release --min-api 26 --lib "$P" --output build/dex build/classes.jar
"$BT/aapt2" compile --dir res -o build/resources.zip
"$BT/aapt2" link -I "$P" --manifest AndroidManifest.xml -A assets -o build/unsigned.apk build/resources.zip
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
cp "$BT/lib/apksigner.jar" build/apksigner.jar
