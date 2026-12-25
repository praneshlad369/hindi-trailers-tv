#!/bin/bash
# Builds build/HindiTrailers.apk with the Android SDK command-line tools. No Gradle needed.
# Needs: JDK 17, and ANDROID_HOME with build-tools 34.0.0 and platforms/android-34.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME to your Android SDK folder}"
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"
BT="$ANDROID_HOME/build-tools/34.0.0"; JAR="$ANDROID_HOME/platforms/android-34/android.jar"; OUT=build
rm -rf "$OUT"; mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"
"$BT/aapt2" compile --dir app/res -o "$OUT/res.zip"
"$BT/aapt2" link -o "$OUT/unsigned.apk" -I "$JAR" --manifest app/AndroidManifest.xml \
  -A app/assets --java "$OUT/gen" --min-sdk-version 26 --target-sdk-version 34 "$OUT/res.zip"
javac -nowarn -Xlint:-options -source 11 -target 11 -classpath "$JAR" -d "$OUT/classes" \
  $(find app/src "$OUT/gen" -name '*.java')
"$BT/d8" --min-api 26 --lib "$JAR" --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
(cd "$OUT/dex" && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
# Your own signing key, made on the first build and ignored by git. Keep it: updates need the same key.
KS="${KEYSTORE:-my-key.jks}"; PASS="${KEYSTORE_PASS:-android}"
[ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass "$PASS" -keypass "$PASS" -alias key \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Hindi Trailers" 2>/dev/null
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$PASS" --out "$OUT/HindiTrailers.apk" "$OUT/aligned.apk"
echo "Built $OUT/HindiTrailers.apk"
