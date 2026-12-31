#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
device="${1:?Pass the QD3 fixture emulator serial}"
out="${2:-build/qd3-coverage/guild-banner}"
[[ "$device" =~ ^emulator-[0-9]+$ ]]
adb -s "$device" emu avd name | grep -q '^qd3-coverage-fixture'
mkdir -p "$out"
adb -s "$device" install -r probe/build/outputs/apk/debug/probe-debug.apk
font_before="$(adb -s "$device" shell settings get system font_scale | tr -d '\r')"
night_before="$(adb -s "$device" shell cmd uimode night | tr -d '\r' | sed 's/^Night mode: //')"
restore() {
    if [[ "$font_before" == null ]]; then
        adb -s "$device" shell settings delete system font_scale >/dev/null
    else
        adb -s "$device" shell settings put system font_scale "$font_before"
    fi
    adb -s "$device" shell cmd uimode night "$night_before" >/dev/null
}
trap restore EXIT
: > "$out/verify.log"
for theme in light dark; do
    if [[ "$theme" == light ]]; then mode=no; night=false; else mode=yes; night=true; fi
    adb -s "$device" shell cmd uimode night "$mode" >/dev/null
    for font in 1.0 2.0; do
        adb -s "$device" shell settings put system font_scale "$font"
        for section in guild-banner guild-banner-narrow; do
            if [[ "$section" == *-narrow ]]; then narrow=true; else narrow=false; fi
            base="$out/$section-$theme-$font"
            adb -s "$device" shell am force-stop dev.qd3.probe
            adb -s "$device" logcat -c
            adb -s "$device" shell am start -W -n dev.qd3.probe/dev.qd3.Probe --es section "$section" > "$base.launch"
            marker="PASS Guild banner narrow=$narrow night=$night font=$font"
            for attempt in {1..18}; do
                adb -s "$device" logcat -d -s QD3Probe:I AndroidRuntime:E > "$base.log"
                if grep -Eq 'PASS Guild banner narrow=|FATAL EXCEPTION' "$base.log"; then break; fi
                sleep .35
            done
            if ! grep -Fq "$marker" "$base.log" || grep -Fq 'FATAL EXCEPTION' "$base.log"; then
                cat "$base.log"
                exit 1
            fi
            sleep .5
            adb -s "$device" exec-out screencap -p > "$base.png"
            printf '%s\n' "$marker" | tee -a "$out/verify.log"
        done
    done
done
