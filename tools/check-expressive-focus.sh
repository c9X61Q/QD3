#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
device="${1:?Pass the serial of the isolated Android emulator}"
out="${2:-build/qd3-coverage/expressive-focus}"
case "$device" in emulator-[0-9]*) ;; *) echo "Isolated emulator required" >&2; exit 2 ;; esac
[[ $(adb -s "$device" shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
component=dev.qd3.probe/dev.qd3.Probe
mkdir -p "$out"
font_before="$(adb -s "$device" shell settings get system font_scale | tr -d '\r')"
night_before="$(adb -s "$device" shell cmd uimode night | tr -d '\r' | sed 's/^Night mode: //')"
animation_before="$(adb -s "$device" shell settings get global animator_duration_scale | tr -d '\r')"
restore_settings() {
    if [[ "$font_before" == null ]]; then adb -s "$device" shell settings delete system font_scale >/dev/null
    else adb -s "$device" shell settings put system font_scale "$font_before"
    fi
    if [[ "$animation_before" == null ]]; then adb -s "$device" shell settings delete global animator_duration_scale >/dev/null
    else adb -s "$device" shell settings put global animator_duration_scale "$animation_before"
    fi
    adb -s "$device" shell cmd uimode night "$night_before" >/dev/null
}
trap restore_settings EXIT
adb -s "$device" install -r probe/build/outputs/apk/debug/probe-debug.apk
: > "$out/verify.log"
run_case() {
    local name="$1" theme="$2" night="$3" scale="$4" marker
    local -a arguments
    case "$name" in
        contacts) arguments=(--es section contacts); marker="PASS contacts home night=$night" ;;
        contacts-expanded|contacts-reduced-motion)
            arguments=(--es section contacts --ez expandedPreview true); marker="PASS contacts home night=$night" ;;
        chat) arguments=(--ez chat true); marker="PASS keys and bubbles night=$night" ;;
        *) return 2 ;;
    esac
    adb -s "$device" shell am force-stop dev.qd3.probe
    adb -s "$device" logcat -c
    adb -s "$device" shell am start -W -n "$component" "${arguments[@]}" >/dev/null
    local log="$out/$name-$theme-$scale.log"
    for attempt in {1..24}; do
        adb -s "$device" logcat -d -s QD3Probe:I AndroidRuntime:E > "$log"
        if grep -Fq "$marker" "$log" || grep -Fq 'FATAL EXCEPTION' "$log"; then break; fi
        sleep 0.4
    done
    {
        printf '\n== %s %s font=%s ==\n' "$name" "$theme" "$scale"
        cat "$log"
    } >> "$out/verify.log"
    grep -Fq "$marker" "$log"
    if grep -Fq 'FATAL EXCEPTION' "$log"; then return 1; fi
    sleep .8
    adb -s "$device" exec-out screencap -p > "$out/$name-$theme-$scale.png"
    printf 'PASS %s %s font=%s\n' "$name" "$theme" "$scale"
}
for theme in light dark; do
    case "$theme" in light) mode=no; night=false ;; dark) mode=yes; night=true ;; esac
    adb -s "$device" shell cmd uimode night "$mode" >/dev/null
    for scale in 1.0 1.5 2.0; do
        adb -s "$device" shell settings put system font_scale "$scale"
        for name in contacts contacts-expanded chat; do run_case "$name" "$theme" "$night" "$scale"; done
    done
done
adb -s "$device" shell cmd uimode night no >/dev/null
adb -s "$device" shell settings put system font_scale 1.0
adb -s "$device" shell settings put global animator_duration_scale 0
run_case contacts-reduced-motion light false 1.0
