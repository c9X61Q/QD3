#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
device="${1:?Pass the LSPosed-enabled QA emulator serial}"
out="${2:-build/qd3-coverage/qq-privacy-overview}"
case "$device" in emulator-[0-9]*) ;; *) echo "QA emulator required" >&2; exit 2 ;; esac
[[ $(adb -s "$device" shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
adb -s "$device" emu avd name | grep -q '^codroidex-upgrade-qa'
mkdir -p "$out"
font="$(adb -s "$device" shell settings get system font_scale | tr -d '\r')"
night="$(adb -s "$device" shell cmd uimode night | tr -d '\r' | sed 's/^Night mode: //')"
tmp="/sdcard/qd3-privacy-inspection.xml"
cleanup() {
    if [[ "$font" == null ]]; then adb -s "$device" shell settings delete system font_scale >/dev/null
    else adb -s "$device" shell settings put system font_scale "$font"
    fi
    adb -s "$device" shell cmd uimode night "$night" >/dev/null
    adb -s "$device" shell rm -f "$tmp"
}
trap cleanup EXIT

inspect() {
    adb -s "$device" shell uiautomator dump "$tmp" >/dev/null
    adb -s "$device" exec-out cat "$tmp" > "$1"
}
density="$(adb -s "$device" shell wm density | tr -d '\r' | awk '/density:/ {n=$NF} END {print n}')"

for case in light-100 dark-100 dark-200; do
    dir="$out/$case"
    mkdir -p "$dir"
    case "$case" in
        light-100) mode=no; scale=1.0 ;;
        dark-100) mode=yes; scale=1.0 ;;
        dark-200) mode=yes; scale=2.0 ;;
    esac
    adb -s "$device" shell am force-stop com.tencent.mobileqq
    adb -s "$device" shell cmd uimode night "$mode" >/dev/null
    adb -s "$device" shell settings put system font_scale "$scale"
    adb -s "$device" shell am start -W -n com.tencent.mobileqq/.activity.SplashActivity > "$dir/launch.log"
    # This script exercises only the leaf dialog. It never taps either choice.
    for attempt in {1..8}; do
        inspect "$dir/initial.xml"
        if grep -Fq 'class="android.widget.ScrollView"' "$dir/initial.xml"; then break; fi
        sleep .5
    done
    pid="$(adb -s "$device" shell pidof com.tencent.mobileqq | tr -d '\r' | cut -d' ' -f1)"
    adb -s "$device" logcat --pid="$pid" -d -s QD3:I LSPosed-Bridge:I AndroidRuntime:E |
        grep -E 'QD3|dev\.qd3|FATAL EXCEPTION' > "$dir/runtime.log"
    grep -Fq 'QQ privacy overview layout applied' "$dir/runtime.log"
    if grep -Fq 'FATAL EXCEPTION' "$dir/runtime.log"; then exit 1; fi

    python3 - "$dir/initial.xml" "$density" "$case" "$out" <<'PY' > "$dir/viewport.txt"
import re
import sys
from pathlib import Path
from xml.etree import ElementTree

tree = ElementTree.parse(sys.argv[1])
dp = int(sys.argv[2]) / 160
nodes = list(tree.iter("node"))
def named(name):
    return next(node for node in nodes if node.attrib.get("resource-id") == f"com.tencent.mobileqq:id/{name}")
def bounds(node):
    return tuple(map(int, re.findall(r"\d+", node.attrib["bounds"])))

scroll = next(n for n in nodes if n.get("class") == "android.widget.ScrollView" and n.get("scrollable") == "true")
panel = bounds(named("bja"))
title = bounds(named("dialogTitle"))
body = bounds(scroll)
assert named("dialogText") in list(scroll.iter("node"))
assert title[1] >= panel[1] and title[3] <= body[1]
height_file = Path(sys.argv[4]) / "title-height-100.txt"
height = title[3] - title[1]
if sys.argv[3] == "light-100":
    height_file.write_text(str(height))
elif sys.argv[3] == "dark-200":
    assert height >= 1.25 * int(height_file.read_text()), "QQ did not apply the larger system font"
for name in ["dialogLeftBtn", "dialogRightBtn"]:
    button = named(name)
    x1, y1, x2, y2 = bounds(button)
    assert button.get("clickable") == "true" and button.get("enabled") == "true"
    assert y1 >= body[3] and y2 <= panel[3] and x1 >= panel[0] and x2 <= panel[2]
    assert x2 - x1 >= round(dp * 48) and y2 - y1 >= round(dp * 48)
x1, y1, x2, y2 = body
print(x1, y1, x2, y2, (x1+x2)//2, (y1+y2)//2)
PY
    adb -s "$device" exec-out screencap -p > "$dir/initial.png"
    python3 - "$dir/initial.xml" "$dir/initial.png" <<'PY'
import re
import sys
from xml.etree import ElementTree
from PIL import Image

nodes = ElementTree.parse(sys.argv[1]).iter("node")
message = next(n for n in nodes if n.get("resource-id") == "com.tencent.mobileqq:id/dialogText")
x1, y1, x2, y2 = map(int, re.findall(r"\d+", message.get("bounds", "")))
image = Image.open(sys.argv[2]).convert("RGB")
edge = image.getpixel((x2 - 1, y1))
assert all(max(abs(channel - reference) for channel, reference in zip(image.getpixel((x2 - 1, y)), edge)) <= 10
           for y in range(y1, y2)), "Body ink reaches the right edge of the visible text column"
PY
    read -r x1 y1 x2 y2 x y < "$dir/viewport.txt"
    step="$(( (y2 - y1) / 4 ))"
    for swipe in {1..7}; do adb -s "$device" shell input swipe "$x" "$(( y + step ))" "$x" "$(( y - step ))" 430; done
    sleep .5
    adb -s "$device" exec-out screencap -p > "$dir/scrolled.png"
    inspect "$dir/scrolled.xml"
    grep -q 'resource-id="com.tencent.mobileqq:id/dialogRightBtn"' "$dir/scrolled.xml"
    crop="$((x2-x1))x$((y2-y1))+$x1+$y1"
    first="$(magick "$dir/initial.png" -crop "$crop" -format '%#' info:)"
    last="$(magick "$dir/scrolled.png" -crop "$crop" -format '%#' info:)"
    [[ "$first" != "$last" ]]
    printf 'PASS original QQ privacy overview access, scrolling and two reachable choices %s\n' "$case"
done
