#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C.UTF-8
dev="${1:?Pass the serial of the isolated Android emulator}"
out="${2:-build/qd3-coverage/probe-run}"
case "$dev" in emulator-[0-9]*) ;; *) echo "This script only runs against an emulator." >&2; exit 2 ;; esac
if [[ $(adb -s "$dev" shell getprop ro.kernel.qemu | tr -d '\r') != 1 ]]; then
    echo "ADB target did not identify as an emulator." >&2
    exit 2
fi
component=dev.qd3.probe/dev.qd3.Probe
mkdir -p "$out"
adb -s "$dev" install -r probe/build/outputs/apk/debug/probe-debug.apk
: >"$out/verify.log"
trap 'adb -s "$dev" shell cmd uimode night no >/dev/null' EXIT
for theme in light dark; do
    if [[ "$theme" == light ]]; then mode=no; night=false; else mode=yes; night=true; fi
    adb -s "$dev" shell cmd uimode night "$mode" >/dev/null
    for name in guild-categories guild-categories-reveal guild-discovery guild-special guild-special-narrow guild-recommend-page guild-recommend-page-narrow guild-recommend-status-loading guild-recommend-status-error guild-recommend-status-offline guild-recommend-cards guild-recommend-cards-narrow guild-banner guild-banner-narrow guild-recommend-paging guild-recommend-empty guild-recommend-empty-narrow my-guild-loading my-guild-empty my-guild-updates my-guild-compact my-guild-offline my-guild-footer my-guild-recommend my-guild-recommend-narrow media chat-ark chat-reply chat-reply-states chat-keyboard troops new-friend new-friend-empty new-friend-filtered new-friend-blocked new-friend-blocked-empty new-friend-history new-friend-history-empty guild-search qzone-comments qzone-comment-rows qzone-comment-loading qzone-album-tabs guild-settings guild-confirm search settings profile contacts guild qzone dynamic chat; do
        adb -s "$dev" shell am force-stop dev.qd3.probe
        adb -s "$dev" logcat -c
        if [[ "$name" == chat ]]; then
            adb -s "$dev" shell am start -W -n "$component" --ez chat true >/dev/null
            marker="PASS keys and bubbles night=$night"
        else
            adb -s "$dev" shell am start -W -n "$component" --es section "$name" >/dev/null
            case "$name" in
                media) marker="PASS media images video voice files night=$night" ;;
                guild-discovery) marker="PASS Guild discovery controls night=$night" ;;
                guild-special) marker="PASS Guild special activities narrow=false night=$night" ;;
                guild-special-narrow) marker="PASS Guild special activities narrow=true night=$night" ;;
                guild-recommend-page) marker="PASS Guild recommendation page narrow=false night=$night" ;;
                guild-recommend-page-narrow) marker="PASS Guild recommendation page narrow=true night=$night" ;;
                guild-recommend-status-*) marker="PASS Guild recommendation state=${name#guild-recommend-status-} night=$night" ;;
                guild-recommend-cards) marker="PASS Guild recommendation cards narrow=false night=$night" ;;
                guild-recommend-cards-narrow) marker="PASS Guild recommendation cards narrow=true night=$night" ;;
                guild-banner) marker="PASS Guild banner narrow=false night=$night" ;;
                guild-banner-narrow) marker="PASS Guild banner narrow=true night=$night" ;;
                guild-recommend-paging) marker="PASS Guild recommendation paging night=$night" ;;
                guild-recommend-empty) marker="PASS Guild recommendation empty narrow=false night=$night" ;;
                guild-recommend-empty-narrow) marker="PASS Guild recommendation empty narrow=true night=$night" ;;
                guild-categories) marker="PASS Guild discovery categories immersive=false night=$night" ;;
                guild-categories-reveal) marker="PASS Guild discovery categories immersive=true night=$night" ;;
                my-guild-recommend) marker="PASS My Guild recommendations narrow=false night=$night" ;;
                my-guild-recommend-narrow) marker="PASS My Guild recommendations narrow=true night=$night" ;;
                my-guild-*) marker="PASS My Guild state=${name#my-guild-} night=$night" ;;
                chat-ark) marker="PASS NT Ark states night=$night" ;;
                chat-keyboard) marker="PASS chat keyboard drag-only preserves draft caret and focus night=$night" ;;
                chat-reply) marker="PASS chat reply alternate=false night=$night" ;;
                chat-reply-states) marker="PASS chat reply alternate=true night=$night" ;;
                new-friend) marker="PASS new friend filtered=false empty=false night=$night" ;;
                new-friend-empty) marker="PASS new friend filtered=false empty=true night=$night" ;;
                new-friend-filtered) marker="PASS new friend filtered=true empty=false night=$night" ;;
                new-friend-blocked) marker="PASS request details history=false empty=false night=$night" ;;
                new-friend-blocked-empty) marker="PASS request details history=false empty=true night=$night" ;;
                new-friend-history) marker="PASS request details history=true empty=false night=$night" ;;
                new-friend-history-empty) marker="PASS request details history=true empty=true night=$night" ;;
                troops) marker="PASS contacts group rows and states night=$night" ;;
                contacts) marker="PASS contacts home night=$night" ;;
                guild-search|qzone-comments) marker="PASS section details $name night=$night" ;;
                qzone-comment-rows) marker="PASS FeedPro comments loading=false night=$night" ;;
                qzone-comment-loading) marker="PASS FeedPro comments loading=true night=$night" ;;
                qzone-album-tabs) marker="PASS Qzone album tabs keep checked state and original callbacks night=$night" ;;
                guild-settings) marker="PASS Guild channel settings confirmation=false night=$night" ;;
                guild-confirm) marker="PASS Guild channel settings confirmation=true night=$night" ;;
                search|settings|profile) marker="PASS secondary $name night=$night" ;;
                *) marker="PASS section $name night=$night" ;;
            esac
        fi
        for attempt in {1..25}; do
            adb -s "$dev" logcat -d -s QD3Probe:I AndroidRuntime:E >"$out/current.log"
            if grep -Fq "$marker" "$out/current.log" || grep -Fq 'FATAL EXCEPTION' "$out/current.log"; then
                break
            fi
            sleep 0.4
        done
        cat "$out/current.log" | tee -a "$out/verify.log"
        grep -Fq "$marker" "$out/current.log"
        if grep -Fq 'FATAL EXCEPTION' "$out/current.log"; then exit 1; fi
        # Wait for the system splash exit after fixture assertions have run.
        sleep 1
        adb -s "$dev" exec-out screencap -p >"$out/$name-$theme.png"
    done
done
rm "$out/current.log"
