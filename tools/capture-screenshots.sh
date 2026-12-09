#!/usr/bin/env bash
# Use a dedicated English-language emulator. This installs the debug APK and taps only local screens.
set -euo pipefail

if [[ $# != 2 ]]; then
    echo 'Usage: tools/capture-screenshots.sh <app-debug.apk> <output-directory>' >&2
    exit 2
fi
apk=$1
out=$2
pkg=com.mirrorstore.debug
activity="$pkg/com.mirrorstore.MainActivity"
remote_layout=/sdcard/mirrorstore-screenshot-layout.xml
local_layout=$(mktemp)
trap 'rm -f "$local_layout"' EXIT

adb wait-for-device
adb install -r "$apk"
adb shell wm dismiss-keyguard
adb shell cmd uimode night no
mkdir -p "$out"

locate() {
    local label=$1 point
    for ((attempt=1; attempt<=14; attempt++)); do
        if adb shell uiautomator dump "$remote_layout" >&2 && adb exec-out cat "$remote_layout" >"$local_layout"; then
            if point=$(python3 - "$local_layout" "$pkg" "$label" <<'PY'
import re
import sys
import xml.etree.ElementTree as ET

path, pkg, label = sys.argv[1:]
try:
    root = ET.parse(path).getroot()
except ET.ParseError:
    sys.exit(1)

for node in root.iter('node'):
    if node.get('package') != pkg:
        continue
    labels = [node.get(key, '') for key in ('text', 'content-desc')]
    if not any(label == line.strip() for value in labels for line in re.split(r'\n|,\s*', value)):
        continue
    box = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    if box:
        x1, y1, x2, y2 = map(int, box.groups())
        if x2 > x1 and y2 > y1:
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
sys.exit(1)
PY
            ); then
                printf '%s\n' "$point"
                return 0
            fi
        fi
        sleep 1
    done
    echo "Could not find MirrorStore element: $label" >&2
    adb logcat -d -s AndroidRuntime:E | tail -n 100 >&2 || true
    return 1
}

tap() {
    local point x y
    point=$(locate "$1")
    read -r x y <<< "$point"
    adb shell input tap "$x" "$y"
}

capture() {
    local label=$1 file=$2
    locate "$label" >/dev/null
    # Allow the navigation animation to settle even if emulator animations are enabled.
    sleep 1
    adb exec-out screencap -p >"$out/$file"
    python3 - "$out/$file" <<'PY'
import struct
import sys
with open(sys.argv[1], 'rb') as image:
    signature, _, header, width, height = struct.unpack('>8sI4sII', image.read(24))
assert signature == b'\x89PNG\r\n\x1a\n' and header == b'IHDR' and min(width, height) > 100
print(f'Captured {sys.argv[1]}: {width}×{height}')
PY
}

adb shell am start -W -S -n "$activity"
capture 'Firefox' app-home.png
tap 'Firefox'
capture 'App details' app-detail.png
adb shell input keyevent KEYCODE_BACK
tap 'Library'
tap 'Downloads'
capture 'Install queue' app-downloads.png
tap 'Settings'
capture 'Appearance' app-settings.png
