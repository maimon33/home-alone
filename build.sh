#!/bin/bash
# Builds out/HomeAlone.apk without the Android SDK.
# Needs JDK 17+ and, from Ubuntu: aapt apksigner zipalign dalvik-exchange.
# Updates only install over a version signed with the same key, so keep home-alone.keystore safe and out of git.
set -euo pipefail
cd "$(dirname "$0")"
KEY=${KEYSTORE:-home-alone.keystore}
PASS=${KEYSTORE_PASS:-homealone}
JAR=lib/android-28.jar
SHA=92c6ca3712d7a06f76f70655ec81162ff372fb19
mkdir -p lib
[ -f $JAR ] || curl -fsSL -o $JAR https://repo1.maven.org/maven2/org/robolectric/android-all/9-robolectric-4913185-2/android-all-9-robolectric-4913185-2.jar
echo "$SHA  $JAR" | sha1sum -c --quiet
rm -rf out && mkdir -p out/classes out/test
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storetype PKCS12 -storepass "$PASS" -alias home-alone -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Home Alone"
javac --release 8 -Xlint:-options -cp $JAR -d out/classes src/dev/homealone/kiosk/*.java
javac --release 8 -Xlint:-options -cp out/classes:$JAR -d out/test test/dev/homealone/kiosk/*.java
java -cp out/test:out/classes:$JAR dev.homealone.kiosk.LogicTest
aapt package -f -M AndroidManifest.xml -S res -I $JAR -F out/unaligned.apk
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/classes
(cd out && aapt add unaligned.apk classes.dex >/dev/null)
zipalign -f 4 out/unaligned.apk out/aligned.apk
apksigner sign --ks "$KEY" --ks-pass "pass:$PASS" --out out/HomeAlone.apk out/aligned.apk
apksigner verify out/HomeAlone.apk
aapt dump badging out/HomeAlone.apk | grep -E '^(package|sdk|target|launchable|uses-permission)'
ls -l out/HomeAlone.apk
