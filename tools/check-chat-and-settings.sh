#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
device="${1:?Pass the QD3 fixture emulator serial}"
out="${2:-build/qd3-coverage/chat-and-settings}"
[[ "$device" =~ ^emulator-[0-9]+$ ]]
[[ "$(adb -s "$device" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
adb -s "$device" emu avd name | grep -q '^qd3-coverage-fixture'
mkdir -p "$out"

font_before="$(adb -s "$device" shell settings get system font_scale | tr -d '\r')"
night_before="$(adb -s "$device" shell cmd uimode night | tr -d '\r' | sed 's/^Night mode: //')"
restore_settings() {
    if [[ "$font_before" == null ]]; then adb -s "$device" shell settings delete system font_scale >/dev/null
    else adb -s "$device" shell settings put system font_scale "$font_before"
    fi
    adb -s "$device" shell cmd uimode night "$night_before" >/dev/null
}
trap restore_settings EXIT
adb -s "$device" install -r probe/build/outputs/apk/debug/probe-debug.apk
: > "$out/verify.log"
for theme in light dark; do
    if [[ "$theme" == light ]]; then mode=no; night=false; else mode=yes; night=true; fi
    adb -s "$device" shell cmd uimode night "$mode" >/dev/null
    for scale in 1.0 2.0; do
        adb -s "$device" shell settings put system font_scale "$scale"
        for rtl in false true; do
            for section in chat-grouping avatar-menu account-security; do
                item="$out/$section-$theme-font-$scale-rtl-$rtl"
                adb -s "$device" shell am force-stop dev.qd3.probe
                adb -s "$device" logcat -c
                adb -s "$device" shell am start -W -n dev.qd3.probe/dev.qd3.Probe \
                    --es section "$section" --ez rtl "$rtl" > "$item.launch.log"
                marker="PASS $section rtl=$rtl night=$night font=$scale"
                for attempt in {1..20}; do
                    adb -s "$device" logcat -d -s QD3Probe:I AndroidRuntime:E > "$item.log"
                    if grep -Fq "$marker" "$item.log" || grep -Fq 'FATAL EXCEPTION' "$item.log"; then break; fi
                    sleep .35
                done
                grep -Fq "$marker" "$item.log"
                if grep -Fq 'FATAL EXCEPTION' "$item.log"; then exit 1; fi
                sleep .5
                adb -s "$device" exec-out screencap -p > "$item.png"
                printf '%s\n' "$marker" | tee -a "$out/verify.log"
            done
        done
    done
done
