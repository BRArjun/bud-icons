#!/usr/bin/env bash
# Builds dist/BudIcons.apk. Needs a JDK (17 or later), Python 3 and bash.
#   ANDROID_JAR   android.jar used for resources (any platform from 23 up)
#   FRAMEWORK_JAR classes to compile against (android.jar of platform 33 or later, or Google's layoutlib jar)
#   TOOLS         folder with aapt2, r8*.jar and apksig*.jar, all from Google's Maven repository
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_JAR:?}" "${FRAMEWORK_JAR:?}" "${TOOLS:?}"
OUT=${OUT:-build}; KEY=${KEY:-signing/debug.keystore}
rm -rf "$OUT/gen" "$OUT/cls" "$OUT/stub" "$OUT/dex" ; mkdir -p "$OUT"/{gen,cls,stub,dex} dist signing
export JAVA_TOOL_OPTIONS=
"$TOOLS/aapt2" compile --dir src/main/res -o "$OUT/res.zip"
"$TOOLS/aapt2" link -I "$ANDROID_JAR" --manifest src/main/AndroidManifest.xml -A src/main/assets \
  --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"
javac -nowarn --release 17 -cp "$FRAMEWORK_JAR" -d "$OUT/stub" $(find stubs -name '*.java')
javac -Xlint:-options --release 17 -cp "$OUT/stub:$FRAMEWORK_JAR" -d "$OUT/cls" $(find src/main/java "$OUT/gen" -name '*.java')
(cd "$OUT/cls" && jar cf ../cls.jar .)
java -cp "$(ls "$TOOLS"/r8*.jar)" com.android.tools.r8.D8 --release --min-api 33 \
  --lib "$ANDROID_JAR" --classpath "$FRAMEWORK_JAR" --classpath "$OUT/stub" --output "$OUT/dex" "$OUT/cls.jar"
cp "$OUT/base.apk" "$OUT/unsigned.apk"
# Python rather than jar: Android refuses an app whose resources.arsc got compressed.
python3 -I -c 'import sys,zipfile; zipfile.ZipFile(sys.argv[1],"a",zipfile.ZIP_DEFLATED).write(sys.argv[2],"classes.dex")' \
  "$OUT/unsigned.apk" "$OUT/dex/classes.dex"
[ -f "$KEY" ] || keytool -genkeypair -keystore "$KEY" -storepass android -keypass android -alias key \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Bud Icons" 2>/dev/null
javac -nowarn -cp "$(ls "$TOOLS"/apksig*.jar)" -d "$OUT" tools/Sign.java
java -cp "$OUT:$(ls "$TOOLS"/apksig*.jar)" Sign "$KEY" "$OUT/unsigned.apk" dist/BudIcons.apk
ls -l dist/BudIcons.apk
