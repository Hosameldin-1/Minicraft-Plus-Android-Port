#!/bin/bash
# Builds Minicraft+ for Android from the pinned upstream source and produces out/Minicraft-Plus-Android.apk
#
# Needs Ubuntu/Debian (or Windows WSL2 with Ubuntu) and:
#   sudo apt-get install openjdk-21-jdk-headless libasm-java aapt dalvik-exchange zipalign apksigner \
#                        libandroid-23-java libjetbrains-annotations-java python3 git
#
# Signing: put your keystore at keys/minicraft.jks (password "minicraft", alias "minicraft") to keep the same app
# signature across builds (needed so a new APK installs over an old one). If it does not exist a new one is created.
set -euo pipefail
cd "$(dirname "$0")"
AJ=/usr/share/java/com.android.android-23.jar                  # Android API 23 class stubs (compile-time only)
ANN=/usr/share/java/org.jetbrains.annotations-java8.jar
ASM=/usr/share/java/asm-all.jar
BT=/usr/lib/android-sdk/build-tools/debian                      # dx, aapt, zipalign, apksigner
UP=work/upstream
JSON_TAG=20231013
OUT=out; mkdir -p "$OUT" work

for f in "$AJ" "$ANN" "$ASM" "$BT/dx" "$BT/aapt"; do
  [ -e "$f" ] || { echo "Missing build tool: $f  (see the apt-get line at the top of this file)"; exit 1; }
done

echo "== 1/7 fetching sources"
COMMIT=$(cat UPSTREAM_COMMIT)
[ -d "$UP/.git" ] || git clone -q https://github.com/MinicraftPlus/minicraft-plus-revived.git "$UP"
git -C "$UP" fetch -q origin "$COMMIT" 2>/dev/null || true
git -C "$UP" checkout -q "$COMMIT"
[ -d work/json-java/.git ] || git clone -q --depth 1 --branch "$JSON_TAG" https://github.com/stleary/JSON-java.git work/json-java

echo "== 2/7 preparing sources (desktop API stand-ins + patches)"
python3 scripts/prepare.py "$UP"

echo "== 3/7 compiling"
rm -rf work/classes && mkdir -p work/classes
javac --release 8 -Xlint:-options -nowarn -proc:none -encoding UTF-8 -cp "$ANN:$AJ" -d work/classes \
  $(find work/src -name '*.java') $(find app/java -name '*.java')

echo "== 4/7 converting lambdas to plain classes (Android cannot run LambdaMetafactory)"
mkdir -p work/tools
javac -nowarn -cp "$ASM" -d work/tools scripts/Desugar.java
java -cp "work/tools:$ASM" Desugar work/classes

echo "== 5/7 converting to Android bytecode (dex)"
rm -rf work/dex && mkdir -p work/dex
"$BT/dx" --dex --min-sdk-version=26 --output=work/dex/classes.dex work/classes
python3 scripts/check_dex.py work/dex/classes.dex "$AJ"

echo "== 6/7 packaging"
rm -rf work/apk && mkdir -p work/apk
"$BT/aapt" package -f -M app/AndroidManifest.xml -S app/res -I "$AJ" \
  --min-sdk-version 26 --target-sdk-version 30 -F work/apk/base.apk
python3 - <<PY
import zipfile, os
res = "$UP/src/client/resources"
# aapt (API 23 stubs) cannot name the newer 'density'/'layoutDirection' configChanges flags: widen the compiled value.
src = zipfile.ZipFile("work/apk/base.apk")
entries = [(i, src.read(i.filename)) for i in src.infolist()]
src.close()
with zipfile.ZipFile("work/apk/base.apk", "w", zipfile.ZIP_DEFLATED) as z:
    for info, data in entries:
        if info.filename == "AndroidManifest.xml":
            pat = bytes([0x08, 0x00, 0x00, 0x11, 0xf0, 0x0f, 0x00, 0x00])
            assert data.count(pat) == 1, "configChanges pattern not found exactly once"
            data = data.replace(pat, bytes([0x08, 0x00, 0x00, 0x11, 0xf0, 0x3f, 0x00, 0x00]))
        z.writestr(info.filename, data, zipfile.ZIP_STORED if info.filename == "resources.arsc" else zipfile.ZIP_DEFLATED)
with zipfile.ZipFile("work/apk/base.apk", "a", zipfile.ZIP_DEFLATED) as z:
    z.write("work/dex/classes.dex", "classes.dex")
    for d, _, fs in os.walk(res):                      # the game's own assets, copied to the APK root
        for f in fs:
            full = os.path.join(d, f)
            z.write(full, os.path.relpath(full, res).replace(os.sep, "/"))
PY

echo "== 7/7 aligning + signing"
"$BT/zipalign" -f -p 4 work/apk/base.apk work/apk/aligned.apk
mkdir -p keys
if [ ! -f keys/minicraft.jks ]; then
  echo "   (creating a new signing key in keys/minicraft.jks - back it up if you want future builds to update this one)"
  keytool -genkeypair -keystore keys/minicraft.jks -storepass minicraft -keypass minicraft -alias minicraft \
    -keyalg RSA -keysize 2048 -validity 36500 -dname "CN=Minicraft Android Port" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks keys/minicraft.jks --ks-pass pass:minicraft --key-pass pass:minicraft \
  --out "$OUT/Minicraft-Plus-Android.apk" work/apk/aligned.apk
"$BT/apksigner" verify "$OUT/Minicraft-Plus-Android.apk" && echo "signature OK"
ls -la "$OUT/Minicraft-Plus-Android.apk"
