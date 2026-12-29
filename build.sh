#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK directory}
export PATH="${BUILD_TOOLS:-$sdk/build-tools/34.0.0}:$PATH"
jar="$sdk/platforms/android-34/android.jar"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
mkdir -p build "$out/classes"
javac -source 8 -target 8 -bootclasspath "$jar" -d "$out/classes" src/Hold.java
d8 --min-api 28 --lib "$jar" --output "$out" "$out"/classes/local/tcl/hdmi/*.class
aapt package -f -M AndroidManifest.xml -S res -I "$jar" -F "$out/unsigned.apk"
(cd "$out" && zip -q unsigned.apk classes.dex)
zipalign -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key=${KEYSTORE:-build/debug.keystore}
if [[ ! -f "$key" ]]; then
  [[ "$key" == build/debug.keystore ]] || { echo "Missing keystore: $key" >&2; exit 1; }
  (umask 077; keytool -genkeypair -keystore "$key" -storepass android -alias debug -keyalg RSA -validity 4000 -dname CN=Debug)
fi
export STOREPASS=${STOREPASS:-android}
apksigner sign --ks "$key" --ks-pass env:STOREPASS --out build/hold.apk "$out/aligned.apk"
apksigner verify --verbose build/hold.apk
