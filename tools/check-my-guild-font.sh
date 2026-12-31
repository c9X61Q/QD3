#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
dev="${1:?Pass the serial of the isolated Android emulator}"
out="${2:-build/qd3-coverage/my-guild-font}"
scale="${3:-1.5}"
case "$scale" in
    1.5) percentage=150; states=(empty compact offline recommend recommend-narrow guild-special guild-special-narrow guild-recommend-page guild-recommend-page-narrow guild-recommend-status-error guild-recommend-status-offline guild-recommend-cards guild-recommend-cards-narrow guild-recommend-paging guild-recommend-empty guild-recommend-empty-narrow) ;;
    2.0) percentage=200; states=(recommend recommend-narrow guild-special guild-special-narrow guild-recommend-page guild-recommend-page-narrow guild-recommend-status-error guild-recommend-status-offline guild-recommend-cards guild-recommend-cards-narrow guild-recommend-paging guild-recommend-empty guild-recommend-empty-narrow) ;;
    *) echo "Use font scale 1.5 or 2.0." >&2; exit 2 ;;
esac
case "$dev" in emulator-[0-9]*) ;; *) echo "This script only runs against an emulator." >&2; exit 2 ;; esac
[[ $(adb -s "$dev" shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
original_font=$(adb -s "$dev" shell settings get system font_scale | tr -d '\r')
restore_emulator() {
    if [[ "$original_font" == null ]]; then
        adb -s "$dev" shell settings delete system font_scale >/dev/null
    else
        adb -s "$dev" shell settings put system font_scale "$original_font"
    fi
    adb -s "$dev" shell cmd uimode night no >/dev/null
}
trap restore_emulator EXIT
mkdir -p "$out"
adb -s "$dev" shell settings put system font_scale "$scale"
: >"$out/font-$percentage.log"
for theme in light dark; do
    if [[ "$theme" == light ]]; then night=false; theme_mode=no; else night=true; theme_mode=yes; fi
    adb -s "$dev" shell cmd uimode night "$theme_mode" >/dev/null
    for mode in "${states[@]}"; do
        section="my-guild-$mode"
        case "$mode" in
            recommend) marker="PASS My Guild recommendations narrow=false night=$night font=$scale" ;;
            recommend-narrow) marker="PASS My Guild recommendations narrow=true night=$night font=$scale" ;;
            guild-special|guild-special-narrow)
                section="$mode"
                if [[ "$mode" == *-narrow ]]; then narrow=true; else narrow=false; fi
                marker="PASS Guild special activities narrow=$narrow night=$night font=$scale" ;;
            guild-recommend-page|guild-recommend-page-narrow)
                section="$mode"
                if [[ "$mode" == *-narrow ]]; then narrow=true; else narrow=false; fi
                marker="PASS Guild recommendation page narrow=$narrow night=$night font=$scale" ;;
            guild-recommend-status-*)
                section="$mode"
                marker="PASS Guild recommendation state=${mode#guild-recommend-status-} night=$night font=$scale" ;;
            guild-recommend-cards|guild-recommend-cards-narrow)
                section="$mode"
                if [[ "$mode" == *-narrow ]]; then narrow=true; else narrow=false; fi
                marker="PASS Guild recommendation cards narrow=$narrow night=$night font=$scale" ;;
            guild-recommend-paging)
                section="$mode"
                marker="PASS Guild recommendation paging night=$night font=$scale" ;;
            guild-recommend-empty|guild-recommend-empty-narrow)
                section="$mode"
                if [[ "$mode" == *-narrow ]]; then narrow=true; else narrow=false; fi
                marker="PASS Guild recommendation empty narrow=$narrow night=$night font=$scale" ;;
            *) marker="PASS My Guild state=$mode night=$night font=$scale" ;;
        esac
        adb -s "$dev" shell am force-stop dev.qd3.probe
        adb -s "$dev" logcat -c
        adb -s "$dev" shell am start -W -n dev.qd3.probe/dev.qd3.Probe --es section "$section" >/dev/null
        for attempt in {1..12}; do
            adb -s "$dev" logcat -d -s QD3Probe:I AndroidRuntime:E >"$out/font-current.log"
            if grep -Fq "$marker" "$out/font-current.log" || grep -Fq 'FATAL EXCEPTION' "$out/font-current.log"; then
                break
            fi
            sleep 0.4
        done
        cat "$out/font-current.log" | tee -a "$out/font-$percentage.log"
        grep -Fq "$marker" "$out/font-current.log"
        if grep -Fq 'FATAL EXCEPTION' "$out/font-current.log"; then exit 1; fi
        sleep 1
        adb -s "$dev" exec-out screencap -p >"$out/$section-$theme-font$percentage.png"
    done
done
rm "$out/font-current.log"
