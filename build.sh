#!/bin/bash
set -e

DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BUILD_TOOLS="/root/android-build-tools"
ANDROID_JAR="$BUILD_TOOLS/android.jar"
R8_JAR="$BUILD_TOOLS/r8.jar"
KEYSTORE="$BUILD_TOOLS/debug.keystore"

echo "=== Building GBrowser APK ==="

mkdir -p "$DIR/bin/classes"

echo "[1/5] Generating R.java with aapt..."
aapt package -f -m -J "$DIR/src/" -M "$DIR/AndroidManifest.xml" -S "$DIR/res/" -I "$ANDROID_JAR"

echo "[2/5] Compiling Java source files with javac..."
javac -encoding UTF-8 -d "$DIR/bin/classes" -cp "$ANDROID_JAR" "$DIR"/src/com/mobilescreenshare/browser/*.java

echo "[3/5] Converting classes to classes.dex using D8..."
java -cp "$R8_JAR" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --min-api 29 --output "$DIR/bin/" "$DIR"/bin/classes/com/mobilescreenshare/browser/*.class

echo "[4/5] Packaging APK with aapt..."
aapt package -f -M "$DIR/AndroidManifest.xml" -S "$DIR/res/" -A "$DIR/assets/" -I "$ANDROID_JAR" -F "$DIR/bin/GBrowser.unsigned.apk"
cd "$DIR/bin" && aapt add GBrowser.unsigned.apk classes.dex

echo "[5/5] Signing APK with apksigner..."
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkey -v -keystore "$KEYSTORE" -alias androiddebugkey -storepass android -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
fi
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --key-pass pass:android --out "$DIR/bin/GBrowser.apk" "$DIR/bin/GBrowser.unsigned.apk"

cp "$DIR/bin/GBrowser.apk" /root/GBrowser.apk
cp "$DIR/bin/GBrowser.apk" /sdcard/GBrowser.apk 2>/dev/null || true
cp "$DIR/bin/GBrowser.apk" /root/MobileExamBrowser.apk
cp "$DIR/bin/GBrowser.apk" /sdcard/MobileExamBrowser.apk 2>/dev/null || true

echo "=== Build Complete! ==="
echo "GBrowser APK location: /root/GBrowser.apk"
echo "GBrowser SDCard location: /sdcard/GBrowser.apk"
apksigner verify --verbose --min-sdk-version 29 "$DIR/bin/GBrowser.apk"
