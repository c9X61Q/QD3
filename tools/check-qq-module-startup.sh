#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
qa="${1:?Pass the original QQ QA emulator serial}"
out="${2:-build/qd3-coverage/qq-module-startup}"
[[ "$qa" =~ ^emulator-[0-9]+$ ]]
[[ "$(adb -s "$qa" shell getprop ro.kernel.qemu | tr -d '\r')" == 1 ]]
adb -s "$qa" emu avd name | grep -q '^codroidex-upgrade-qa'
mkdir -p "$out"

package=com.tencent.mobileqq
adb -s "$qa" shell dumpsys package "$package" | awk '/versionCode=17600 / { found=1 } END { exit !found }'
adb -s "$qa" shell am force-stop "$package"
adb -s "$qa" shell am start -W -n "$package/.activity.SplashActivity" > "$out/launch.log"
pid="$(adb -s "$qa" shell pidof "$package" | tr -d '\r' | cut -d' ' -f1)"
[[ -n "$pid" ]]

for attempt in {1..32}; do
    adb -s "$qa" logcat --pid="$pid" -d -s QD3:I LSPosed-Bridge:I AndroidRuntime:E |
        awk '/QD3|dev\.qd3|FATAL EXCEPTION/' > "$out/hooks.log"
    if grep -Fq 'UI classes 8/8' "$out/hooks.log" || grep -Fq 'FATAL EXCEPTION' "$out/hooks.log"; then break; fi
    sleep .5
done

adb -s "$qa" shell dumpsys activity activities |
    awk '/topResumedActivity=/ && /com\.tencent\.mobileqq/ { print }' > "$out/foreground.log"
# Checking the foreground Activity never requires opening a chat or accepting an agreement.
grep -Fq 'Loading legacy module dev.qd3' "$out/hooks.log"
for feature in 'QQ NT text bubbles' 'QQ NT grouped message rows' 'QQ NT quoted messages' 'Avatar drawer menu' 'Account and security page' 'Home adaptive navigation' 'Guild recommendation banner cards'; do
    grep -Fq "$feature hook installed" "$out/hooks.log"
    printf 'PASS registered %s\n' "$feature"
done
if grep -Fq 'FATAL EXCEPTION' "$out/hooks.log"; then exit 1; fi
cat "$out/foreground.log"
