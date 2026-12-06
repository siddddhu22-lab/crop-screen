#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:?Set ANDROID_HOME}}"
bt="$sdk/build-tools/35.0.0"
api="$sdk/platforms/android-35/android.jar"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
mkdir -p "$tmp/classes" "$tmp/dex" build
"$bt/aapt2" link -I "$api" --manifest AndroidManifest.xml -o "$tmp/base.apk"
javac --release 8 -classpath "$api" -d "$tmp/classes" CropScreenActivity.java
jar cf "$tmp/classes.jar" -C "$tmp/classes" .
"$bt/d8" --lib "$api" --min-api 24 --output "$tmp/dex" "$tmp/classes.jar"
(cd "$tmp/dex" && zip -q "$tmp/base.apk" classes.dex)
"$bt/zipalign" -f 4 "$tmp/base.apk" "$tmp/aligned.apk"
key="${HOME}/.android/cropscreen-debug.keystore"
mkdir -p "$(dirname "$key")"
if [[ ! -f "$key" ]]; then
    keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias demo -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=CropScreen Debug"
fi
"$bt/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out build/CropScreen.apk "$tmp/aligned.apk"
"$bt/apksigner" verify --verbose build/CropScreen.apk
"$bt/aapt" dump badging build/CropScreen.apk | grep launchable-activity
