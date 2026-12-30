#!/bin/bash
# Build manual tanpa Gradle/jaringan: aapt2 + javac + d8 + zipalign + apksigner.
# Butuh JDK 17 dan Android SDK (build-tools 34.0.0, platform android-34).
# Atur ANDROID_SDK bila SDK tidak di lokasi bawaan, dan KEYSTORE_PASS
# untuk kata sandi keystore lokalmu (keystore dibuat otomatis bila belum ada;
# jangan pernah mengunggah file .keystore ke repositori).
set -euo pipefail
cd "$(dirname "$0")"
: "${KEYSTORE_PASS:?Atur KEYSTORE_PASS dulu, mis. KEYSTORE_PASS=rahasia ./build-manual.sh}"
SDK="${ANDROID_SDK:-$HOME/workspace/tools/android-sdk}"
if [ -d "$HOME/workspace/tools/jdk17" ]; then
  export JAVA_HOME="${JAVA_HOME:-$HOME/workspace/tools/jdk17}"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
BT="$SDK/build-tools/34.0.0"
PLAT="$SDK/platforms/android-34/android.jar"
OUT="build/manual"
rm -rf "$OUT"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

"$BT/aapt2" compile --dir app/src/main/res -o "$OUT/compiled.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$PLAT" \
  --manifest app/src/main/AndroidManifest.xml --rename-manifest-package com.fatkhur.bozz \
  --java "$OUT/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 13 --version-name 1.12 \
  "$OUT/compiled.zip"

find app/src/main/java "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -cp "$PLAT" \
  -d "$OUT/classes" @"$OUT/sources.txt"

"$BT/d8" --min-api 26 --lib "$PLAT" --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class')

python3 - "$OUT/unsigned.apk" "$OUT/dex/classes.dex" "$OUT/with-dex.apk" <<'PY'
import shutil, sys, zipfile
shutil.copy(sys.argv[1], sys.argv[3])
with zipfile.ZipFile(sys.argv[3], 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(sys.argv[2], 'classes.dex')
PY

"$BT/zipalign" -f -p 4 "$OUT/with-dex.apk" "$OUT/aligned.apk"

if [ ! -f pingmeteor.keystore ]; then
  keytool -genkeypair -keystore pingmeteor.keystore -alias pingmeteor \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KEYSTORE_PASS" -keypass "$KEYSTORE_PASS" \
    -dname "CN=PingMeteor, O=Fatkhur, C=ID"
fi
"$BT/apksigner" sign --ks pingmeteor.keystore --ks-pass "pass:$KEYSTORE_PASS" \
  --key-pass "pass:$KEYSTORE_PASS" --out "$OUT/PingMeteor.apk" "$OUT/aligned.apk"
mkdir -p release
cp "$OUT/PingMeteor.apk" release/PingMeteor.apk
echo "APK: release/PingMeteor.apk"
