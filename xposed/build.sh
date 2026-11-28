#!/usr/bin/env sh
set -eu
ROOT=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$ROOT"

ANDROID_RES="${ANDROID_RES:-$(find ~ /data/data/com.termux/files/usr -maxdepth 5 -name "android.jar" 2>/dev/null | head -n1 || true)}"
[ -z "$ANDROID_RES" ] && ANDROID_RES="/system/framework/framework-res.apk"
KS="${KEYSTORE:-$ROOT/build/debug.jks}"
KS_PASS="${KEYSTORE_PASS:-android}"

rm -rf build/stubs build/app build/dex build/res/res.zip build/unsigned.apk build/aligned.apk build/signed.apk build/signed.apk.idsig
mkdir -p build/stubs build/app build/dex build/res

javac -source 11 -target 11 -d build/stubs $(find stubs -name "*.java")
javac -source 11 -target 11 -cp build/stubs -d build/app $(find src -name "*.java")
d8 --output build/dex $(find build/app -name "*.class")

aapt2 compile --dir res -o build/res/res.zip
aapt2 link -o build/unsigned.apk -I "$ANDROID_RES" --manifest AndroidManifest.xml -A assets build/res/res.zip
zip -qj build/unsigned.apk build/dex/classes.dex

APK_IN=build/unsigned.apk
if command -v zipalign >/dev/null 2>&1; then
  zipalign -f 4 build/unsigned.apk build/aligned.apk
  APK_IN=build/aligned.apk
fi

apksigner sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" --out build/signed.apk "$APK_IN" 2>/dev/null \
  || apksigner sign --ks "$KS" --ks-pass pass:123456 --key-pass pass:123456 --out build/signed.apk "$APK_IN"

echo "Built: $ROOT/build/signed.apk"
aapt2 dump badging build/signed.apk | grep -E "package:|application-label"
