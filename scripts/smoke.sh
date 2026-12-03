#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")/.."
apk=build/TimeMark-Photo-Prep-1.0-debug.apk
adb install -r "$apk"
adb shell am start -W -n dev.timemark.tools/.MainActivity | tee build/launch.txt
grep -qx 'Status: ok' <(tr -d '\r' < build/launch.txt)
adb shell uiautomator dump /sdcard/photo-prep-window.xml
adb exec-out cat /sdcard/photo-prep-window.xml > build/window.xml
python3 - <<'PY'
import xml.etree.ElementTree as ET

nodes = {n.get("text"): n for n in ET.parse("build/window.xml").iter("node")}
for label, enabled in (("Chọn ảnh", "true"), ("Mở TimeMark", "true"),
                       ("Xoay 90°", "false"), ("Lưu bản sao", "false")):
    assert nodes[label].get("enabled") == enabled, (label, nodes[label].attrib)
print("Launcher and 4 initial button states verified")
PY
adb install -r build/photo-prep-instrumentation.apk
adb shell am instrument -w dev.timemark.tools.tests/dev.timemark.tools.PhotoPipelineTest \
    | tee build/photo-pipeline.txt
grep -qx 'PHOTO_PIPELINE_OK' <(tr -d '\r' < build/photo-pipeline.txt)
