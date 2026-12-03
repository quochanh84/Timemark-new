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
mkdir -p "$work/classes" "$work/tests" "$work/device-classes"
"${jdk}javac" --release 17 -d "$work/tests" \
    "$app/java/dev/timemark/tools/PhotoGeometry.java" tests/PhotoGeometryTest.java
"${jdk}java" -cp "$work/tests" dev.timemark.tools.PhotoGeometryTest

"$tools/aapt2" compile --dir "$app/res" -o "$work/resources.zip"
"$tools/aapt2" link -I "$platform" --manifest "$app/AndroidManifest.xml" \
    --version-code 1 --version-name 1.0 -o "$work/unsigned.apk" "$work/resources.zip"
"${jdk}javac" --release 17 -classpath "$platform" -d "$work/classes" \
    "$app"/java/dev/timemark/tools/*.java
"${jdk}jar" --create --file "$work/classes.jar" -C "$work/classes" .
"${jdk}javac" --release 17 -classpath "$platform:$work/classes.jar" \
    -d "$work/device-classes" tests/device/PhotoPipelineTest.java
"${jdk}jar" --create --file "$work/device.jar" -C "$work/device-classes" .
"$tools/aapt2" link -I "$platform" --manifest tests/device/AndroidManifest.xml \
    -o "$work/device-unsigned.apk"

package_apk() {
    local name=$1
    shift
    mkdir "$work/$name-dex"
    "$tools/d8" --lib "$platform" --min-api 29 --output "$work/$name-dex" "$@"
    python3 - "$work" "$name" <<'PYCODE'
from pathlib import Path
import sys
from zipfile import ZipFile, ZIP_DEFLATED

work = Path(sys.argv[1])
name = sys.argv[2]
with ZipFile(work / f"{name}-unsigned.apk", "a", ZIP_DEFLATED) as apk:
    for dex in sorted((work / f"{name}-dex").glob("classes*.dex")):
        apk.write(dex, dex.name)
PYCODE
    "$tools/zipalign" -f 4 "$work/$name-unsigned.apk" "$work/$name-aligned.apk"
}

mv -- "$work/unsigned.apk" "$work/app-unsigned.apk"
package_apk app "$work/classes.jar"
package_apk device --classpath "$work/classes.jar" "$work/device.jar"

keystore="${PHOTO_PREP_TEST_KEYSTORE:-$output/photo-prep-test.keystore}"
if [[ ! -f "$keystore" ]]; then
    "${jdk}keytool" -genkeypair -noprompt -keystore "$keystore" -storepass android \
        -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 \
        -dname 'CN=Photo Prep Test'
fi
sign_apk() {
    local name=$1
    local filename=$2
    "$tools/apksigner" sign --ks "$keystore" --ks-key-alias androiddebugkey \
        --ks-pass pass:android --key-pass pass:android --v4-signing-enabled false \
        --out "$work/$filename" "$work/$name-aligned.apk"
    "$tools/zipalign" -c 4 "$work/$filename"
    "$tools/apksigner" verify --verbose "$work/$filename"
}

sign_apk app TimeMark-Photo-Prep-1.0-debug.apk
sign_apk device photo-prep-instrumentation.apk
mv -- "$work/TimeMark-Photo-Prep-1.0-debug.apk" "$work/photo-prep-instrumentation.apk" "$output/"
