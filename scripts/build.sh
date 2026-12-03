#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")/.."

sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
tools="$sdk/build-tools/35.0.0"
platform="$sdk/platforms/android-36/android.jar"
jdk="${JAVA_HOME:+$JAVA_HOME/bin/}"
app=app/src/main
output=build
if [[ -z "$sdk" || ! -f "$platform" || ! -x "$tools/aapt2" ]]; then
    echo 'Install Android SDK platforms;android-36 and build-tools;35.0.0, then set ANDROID_SDK_ROOT.' >&2
    exit 1
fi

mkdir -p "$output"
work=$(mktemp -d "$output/work.XXXXXXXX")
trap 'rm -rf -- "$work"' EXIT
mkdir -p "$work/classes" "$work/tests" "$work/dex"
"${jdk}javac" --release 17 -d "$work/tests" \
    "$app/java/dev/timemark/tools/PhotoGeometry.java" tests/PhotoGeometryTest.java
"${jdk}java" -cp "$work/tests" dev.timemark.tools.PhotoGeometryTest

"$tools/aapt2" compile --dir "$app/res" -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$app/AndroidManifest.xml" \
    --version-code 1 --version-name 1.0 -o "$work/unsigned.apk" "$work/resources.zip"
"${jdk}javac" --release 17 -classpath "$platform" -d "$work/classes" \
    "$app"/java/dev/timemark/tools/*.java
"${jdk}jar" --create --file "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --lib "$platform" --min-api 29 --output "$work/dex" "$work/classes.jar"
python3 - "$work" <<'PY'
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED

work = Path(sys.argv[1])
with ZipFile(work / "unsigned.apk", "a", ZIP_DEFLATED) as apk:
    for dex in sorted((work / "dex").glob("classes*.dex")):
        apk.write(dex, dex.name)
PY
"$tools/zipalign" -f 4 "$work/unsigned.apk" "$work/aligned.apk"

keystore="${PHOTO_PREP_TEST_KEYSTORE:-$output/photo-prep-test.keystore}"
if [[ ! -f "$keystore" ]]; then
    "${jdk}keytool" -genkeypair -noprompt -keystore "$keystore" -storepass android \
        -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
        -dname 'CN=Photo Prep Test'
fi
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias androiddebugkey \
    --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false \
    --out "$work/TimeMark-Photo-Prep-1.0-debug.apk" "$work/aligned.apk"
"$tools/zipalign" -c 4 "$work/TimeMark-Photo-Prep-1.0-debug.apk"
"$tools/apksigner" verify --verbose "$work/TimeMark-Photo-Prep-1.0-debug.apk"
mv -- "$work/TimeMark-Photo-Prep-1.0-debug.apk" "$output/"
