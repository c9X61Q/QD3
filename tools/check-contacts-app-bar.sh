#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
device="${1:?Pass the serial of the isolated Probe emulator}"
out="${2:-build/qd3-coverage/contacts-app-bar}"
case "$device" in emulator-[0-9]*) ;; *) echo "Isolated emulator required" >&2; exit 2 ;; esac
[[ $(adb -s "$device" shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
avd="$(adb -s "$device" emu avd name | head -1 | tr -d '\r')"
[[ "$avd" == qd3-coverage-fixture ]]
mkdir -p "$out"
font="$(adb -s "$device" shell settings get system font_scale | tr -d '\r')"
night="$(adb -s "$device" shell cmd uimode night | tr -d '\r' | sed 's/^Night mode: //')"
size="$(adb -s "$device" shell wm size | tr -d '\r' | awk '/Override size:/ {print $3}')"
xml="/sdcard/qd3-probe-contacts.xml"
restore() {
    adb -s "$device" shell wm size "${size:-reset}" >/dev/null
    adb -s "$device" shell cmd uimode night "$night" >/dev/null
    if [[ "$font" == null ]]; then adb -s "$device" shell settings delete system font_scale >/dev/null
    else adb -s "$device" shell settings put system font_scale "$font" >/dev/null; fi
    adb -s "$device" shell rm -f "$xml"
}
trap restore EXIT
adb -s "$device" install -r probe/build/outputs/apk/debug/probe-debug.apk

open() {
    adb -s "$device" shell am force-stop dev.qd3.probe
    adb -s "$device" logcat -c
    adb -s "$device" shell am start -W -n dev.qd3.probe/dev.qd3.Probe --es section contacts "$@" >/dev/null
}

capture() {
    local case="$1" expected="$2"
    for attempt in {1..25}; do
        adb -s "$device" logcat -d -s QD3Probe:I AndroidRuntime:E > "$out/$case.log"
        if grep -Eq 'PASS contacts home|FATAL EXCEPTION' "$out/$case.log"; then break; fi
        sleep .4
    done
    if ! grep -Fq "PASS contacts flexible app bar and return-to-search shortcut night=$expected" "$out/$case.log" ||
        grep -Fq 'FATAL EXCEPTION' "$out/$case.log"; then
        cat "$out/$case.log"
        return 1
    fi
    sleep .8
    adb -s "$device" exec-out screencap -p > "$out/$case.png"
    printf 'PASS contacts app bar %s\n' "$case"
}

for theme in light dark; do
    if [[ "$theme" == light ]]; then mode=no; expected=false; else mode=yes; expected=true; fi
    adb -s "$device" shell cmd uimode night "$mode" >/dev/null
    for scale in 1.0 2.0; do
        adb -s "$device" shell settings put system font_scale "$scale"
        open --ez collapsedAppBar true
        capture "collapsed-$theme-$scale" "$expected"
    done
    open --ez rtlAppBar true --ez collapsedAppBar true
    capture "rtl-$theme-2.0" "$expected"
done

adb -s "$device" shell cmd uimode night no >/dev/null
adb -s "$device" shell settings put system font_scale 1.0
adb -s "$device" shell wm size 1080x1100 >/dev/null
open
capture "short-window-light" false
adb -s "$device" shell wm size "${size:-reset}" >/dev/null

open
capture "before-touch-light" false
read -r width height < <(adb -s "$device" shell wm size | tr -d '\r' | awk '/size:/ {size=$NF} END {split(size, a, "x"); print a[1], a[2]}')
adb -s "$device" shell input swipe "$((width / 2))" "$((height * 3 / 5))" "$((width / 2))" "$((height / 4))" 400
adb -s "$device" shell uiautomator dump "$xml" >/dev/null
adb -s "$device" exec-out cat "$xml" > "$out/touch-collapsed.xml"
read -r x y < <(python3 - "$out/touch-collapsed.xml" <<'PY'
import re
import sys
from xml.etree import ElementTree

nodes = ElementTree.parse(sys.argv[1]).iter("node")
button = next(n for n in nodes if n.get("content-desc") in ("Go to contacts search", "返回联系人搜索框"))
assert button.get("clickable") == "true"
x1, y1, x2, y2 = map(int, re.findall(r"\d+", button.get("bounds", "")))
print((x1 + x2) // 2, (y1 + y2) // 2)
PY
)
adb -s "$device" exec-out screencap -p > "$out/touch-collapsed.png"
adb -s "$device" shell input tap "$x" "$y"
adb -s "$device" shell uiautomator dump "$xml" >/dev/null
adb -s "$device" exec-out cat "$xml" > "$out/touch-returned.xml"
python3 - "$out/touch-returned.xml" <<'PY'
import sys
from xml.etree import ElementTree

nodes = list(ElementTree.parse(sys.argv[1]).iter("node"))
assert any(n.get("text") == "⌕  搜索" for n in nodes)
assert all(n.get("content-desc") not in ("Go to contacts search", "返回联系人搜索框") for n in nodes)
PY
adb -s "$device" exec-out screencap -p > "$out/touch-returned.png"
printf 'PASS contacts app bar with actual ADB swipe and tap on the Probe\n'
