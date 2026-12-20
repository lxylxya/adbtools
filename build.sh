#!/bin/bash
# 从零构建原创 ADB 工具箱 APK
# arm64 环境：系统 aapt (v0.2) + java d8.jar + apksigner
set -e
cd "$(dirname "$0")"

AJAR=/opt/android-sdk/platforms/android-28/android.jar
D8JAR=/opt/android-sdk/build-tools/36.0.0/lib/d8.jar

rm -rf build out/*.apk
mkdir -p build/gen build/classes build/dex out

echo "[1/5] 生成 R.java + 资源包 (aapt package)..."
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I "$AJAR" -F build/res.apk

echo "[2/5] 编译 Java (javac)..."
find src build/gen -name '*.java' > build/sources.txt
javac -source 8 -target 8 -classpath "$AJAR" -d build/classes @build/sources.txt 2>&1 \
  | grep -v 'bootstrap class path' || true

echo "[3/5] 生成 dex (d8 via java)..."
find build/classes -name '*.class' > build/classes.txt
java -cp "$D8JAR" com.android.tools.r8.D8 --lib "$AJAR" --min-api 21 --output build/dex @build/classes.txt >/dev/null 2>&1 \
  || { echo "d8 FAILED"; java -cp "$D8JAR" com.android.tools.r8.D8 --lib "$AJAR" --min-api 21 --output build/dex @build/classes.txt; exit 1; }

echo "[4/5] 打包未签名 APK..."
cp build/res.apk build/unsigned.apk
(cd build/dex && zip -q -r ../unsigned.apk classes.dex)
(cd . && zip -q -r build/unsigned.apk assets/adb assets/fastboot)

echo "[5/5] zipalign + 签名..."
zipalign -f 4 build/unsigned.apk out/adbtools_unsigned.apk >/dev/null 2>&1
if [ ! -f keystore/debug.jks ]; then
  keytool -genkeypair -keystore keystore/debug.jks -alias adbtools \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass android -keypass android \
    -dname "CN=ADBTools, OU=DSH, O=Original, L=NA, ST=NA, C=CN" >/dev/null 2>&1
fi
apksigner sign --ks keystore/debug.jks --ks-pass pass:android \
  --key-pass pass:android --v1-signing-enabled true --v2-signing-enabled true \
  --out out/adbtools.apk out/adbtools_unsigned.apk >/dev/null 2>&1

echo "=== 结果 ==="
ls -la out/adbtools.apk
apksigner verify --print-certs out/adbtools.apk | head -6
aapt dump badging out/adbtools.apk 2>/dev/null | head -4
