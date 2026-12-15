#!/bin/bash
# Builds and signs build/Adhkari.apk. Needs: aapt apksigner dalvik-exchange android-sdk-platform-23 zipalign
# and the KEYSTORE_PASSWORD environment variable.
set -e
cd "$(dirname "$0")"
: "${KEYSTORE_PASSWORD:?Set KEYSTORE_PASSWORD}"
SDK=/usr/lib/android-sdk; JAR=$SDK/platforms/android-23/android.jar
rm -rf build && mkdir -p build/gen build/obj
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -I $JAR
javac -source 8 -target 8 -bootclasspath $JAR -Xlint:-options -d build/obj build/gen/com/gasim/wird/R.java src/com/gasim/wird/MainActivity.java
dalvik-exchange --dex --output=build/classes.dex build/obj
aapt package -f -0 webp -M AndroidManifest.xml -S res -A assets -I $JAR -F build/unaligned.apk
(cd build && aapt add unaligned.apk classes.dex >/dev/null)
zipalign -f -p 4 build/unaligned.apk build/aligned.apk
apksigner sign --ks wird.jks --ks-pass env:KEYSTORE_PASSWORD --out build/Adhkari.apk build/aligned.apk
apksigner verify build/Adhkari.apk
echo "Built build/Adhkari.apk"
