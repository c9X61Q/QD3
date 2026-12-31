#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
dev="${1:?Pass the QD3 fixture emulator serial}"
out="${2:-build/qd3-coverage/home-rail}"
adb_fixture() { adb -s "$dev" "$@"; }
if [[ "$dev" != emulator-* || $(adb_fixture shell getprop ro.boot.qemu.avd_name | tr -d '\r') != qd3-coverage-fixture ]]; then
    echo "This check can change settings only on the isolated QD3 fixture AVD." >&2
    exit 2
fi
mkdir -p "$out"
prior_density=$(adb_fixture shell wm density | sed -n 's/^Override density: \([0-9]*\).*/\1/p')
prior_font=$(adb_fixture shell settings get system font_scale | tr -d '\r')
prior_motion=$(adb_fixture shell settings get global animator_duration_scale | tr -d '\r')
prior_night=$(adb_fixture shell cmd uimode night | sed -n 's/^Night mode: \([a-z_]*\).*/\1/p')
restore_setting() {
    if [[ "$3" == null ]]; then adb_fixture shell settings delete "$1" "$2"
    else adb_fixture shell settings put "$1" "$2" "$3"
    fi
}
restore() {
    adb_fixture shell wm density "${prior_density:-reset}"
    restore_setting system font_scale "$prior_font"
    restore_setting global animator_duration_scale "$prior_motion"
    if [[ -n "$prior_night" ]]; then adb_fixture shell cmd uimode night "$prior_night"; fi
}
trap restore EXIT
adb_fixture install -r probe/build/outputs/apk/debug/probe-debug.apk
adb_fixture shell wm density 180
: >"$out/verify.log"
for entry in 'no false false 1.0 1 true' 'no false true 1.0 1 true' \
    'yes true false 1.0 1 true' 'yes true true 1.0 1 true' \
    'no false false 2.0 1 true' 'yes true true 2.0 1 true' \
    'no false false 1.0 0 false' 'yes true true 1.0 0 false'; do
    read -r mode night rtl font scale motion <<< "$entry"
    adb_fixture shell cmd uimode night "$mode" >/dev/null
    adb_fixture shell settings put system font_scale "$font"
    adb_fixture shell settings put global animator_duration_scale "$scale"
    adb_fixture shell am force-stop dev.qd3.probe
    adb_fixture logcat -c
    adb_fixture shell am start -W -n dev.qd3.probe/dev.qd3.Probe --es section home-rail --ez rtl "$rtl" >/dev/null
    marker="PASS adaptive home rail rtl=$rtl night=$night motion=$motion font=$font"
    for _ in {1..30}; do
        adb_fixture logcat -d -s QD3Probe:I AndroidRuntime:E >"$out/current.log"
        if grep -Fq "$marker" "$out/current.log" || grep -Fq 'FATAL EXCEPTION' "$out/current.log"; then break; fi
        sleep 0.35
    done
    tee -a "$out/verify.log" <"$out/current.log"
    grep -Fq "$marker" "$out/current.log"
    if grep -Fq 'FATAL EXCEPTION' "$out/current.log"; then exit 1; fi
    adb_fixture exec-out screencap -p >"$out/rail-night-$night-rtl-$rtl-font-$font-motion-$motion.png"
done
rm "$out/current.log"
