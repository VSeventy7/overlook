#!/bin/sh
# Build the standalone grid without changing the installed Couch TV signing identity.
set -eu
cd "$(dirname "$0")"
sdk=${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK}
bt=$(ls -d "$sdk"/build-tools/* | sort -V | tail -1)
jar=$sdk/platforms/android-34/android.jar
out=../out/grid
mkdir -p "$out/classes" "$out/dex" "$out/assets"
rm -rf "$out/assets"
mkdir -p "$out/assets"
cp ../assets/fonts/OpenMonoKinky-Regular.ttf ../assets/fonts/OpenMonoKinky-Italic.ttf \
    ../assets/fonts/OpenMonoKinky-Bold.ttf ../assets/fonts/OpenMono-OFL.txt \
    assets/apps.txt "$out/assets/"
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml -A "$out/assets" -o "$out/base.apk"
javac --release 8 -classpath "$jar" -d "$out/classes" GridHome.java ../src/com/ansub/tvhome/LineIcon.java
"$bt/d8" --release --min-api 21 --lib "$jar" --output "$out/dex" "$out"/classes/com/ansub/tvhome/grid/*.class "$out/classes/com/ansub/tvhome/LineIcon.class"
cp "$out/base.apk" "$out/unsigned.apk"
(cd "$out/dex" && zip -q ../unsigned.apk classes.dex)
"$bt/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key=${KEYSTORE:-../key.jks}
pass=${KEYSTORE_PASS:-tvhome123}
if [ ! -f "$key" ]; then
    (umask 077; keytool -genkeypair -keystore "$key" -storepass "$pass" -keypass "$pass" \
        -alias tvhome -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Overlook Grid")
fi
"$bt/apksigner" sign --ks "$key" --ks-pass "pass:$pass" --out "$out/overlook-grid.apk" "$out/aligned.apk"
"$bt/apksigner" verify "$out/overlook-grid.apk"
