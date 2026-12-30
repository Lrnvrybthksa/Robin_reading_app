#!/bin/sh
# Builds robin.apk with the Android tools from Ubuntu's packages:
#   sudo apt install default-jdk-headless android-sdk-platform-23 aapt apksigner zipalign dalvik-exchange
# Signing: set KEYSTORE (default ~/.rapido/key.jks). Never commit the key.
set -e; cd "$(dirname "$0")"; JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}; KEY=${KEYSTORE:-$HOME/.rapido/key.jks}; O=build; rm -rf $O; mkdir -p $O/gen $O/cls $O/t
javac -nowarn --release 8 -encoding UTF-8 -d $O/t src/app/rapido/reader/Core.java test/CoreTest.java 2>/dev/null; java -cp $O/t app.rapido.reader.CoreTest
aapt package -f -m -J $O/gen -M AndroidManifest.xml -S res -I "$JAR" -F $O/base.apk
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath "$JAR" -d $O/cls $(find src $O/gen -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=$O/classes.dex $O/cls
(cd $O && aapt add base.apk classes.dex >/dev/null); zipalign -f 4 $O/base.apk $O/aligned.apk
[ -f "$KEY" ] || { mkdir -p "$(dirname "$KEY")"; keytool -genkeypair -keystore "$KEY" -storepass rapido -keypass rapido -alias rapido -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Robin; }
apksigner sign --ks "$KEY" --ks-pass pass:rapido --min-sdk-version 26 --out $O/robin.apk $O/aligned.apk; apksigner verify --min-sdk-version 26 $O/robin.apk; ls -l $O/robin.apk
