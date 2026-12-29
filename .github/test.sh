#!/bin/bash
# Installs the real signed app and checks the alarm and the lock end to end.
P=io.github.bdoggzz.lockin; O=/tmp/out; mkdir -p $O; fail=0
say() { echo "$1" | tee -a $O/log.txt; }
has() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | tee $O/last.xml | grep -q "$1"; }
want() { for i in 1 2 3 4 5 6 7 8; do if has "$2"; then say "PASS $1"; return; fi; sleep 2; done; say "FAIL $1"; cp $O/last.xml "$O/fail-$1.xml" 2>/dev/null; fail=1; }
tap() { has "$1"; b=$(tr '>' '\n' < $O/last.xml | grep -m1 "$1" | grep -oE 'bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' | grep -oE '[0-9]+' | xargs); set -- $b; [ -n "$4" ] && adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); }
cover() { adb shell dumpsys window windows | grep -A30 "io.github.bdoggzz.lockin" | grep -q "APPLICATION_OVERLAY"; }
yes() { for i in 1 2 3 4 5; do if cover; then say "PASS $1"; return; fi; sleep 2; done; say "FAIL $1"; fail=1; }
no() { for i in 1 2 3; do if ! cover; then say "PASS $1"; return; fi; sleep 2; done; say "FAIL $1"; fail=1; }
prefs() { adb shell cat /data/user_de/0/$P/shared_prefs/lockin.xml; }
clock() { adb shell "date $1" ; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; sleep 4; }
shot() { adb exec-out screencap -p > $O/$1.png; }
# the emulator's own launcher sometimes stops responding and its pop up covers the app; our own hangs are still caught below
adb shell settings put global hide_error_dialogs 1
sleep 15; for i in 1 2 3; do has "responding" || break; say "NOTE closed a launcher pop up"; tap 'text="Close app"'; sleep 4; done
adb install -r /tmp/lock-in.apk; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
adb shell appops set $P GET_USAGE_STATS allow; adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell settings put system time_12_24 12; adb shell am start -W -n $P/.Main; sleep 8; shot 1-welcome; want welcome "Turn on my alarm"
tap "Turn on my alarm"; sleep 3; shot 2-setup; want setup "Morning alarm"
adb shell dumpsys alarm | grep -A3 "$P" | head -40 > $O/alarms.txt; adb shell dumpsys alarm | grep -q "Next alarm clock" ; adb shell dumpsys alarm | grep -iA4 "next wake from idle\|Next alarm clock information" | head -12 >> $O/alarms.txt
# homework lock
tap 'text="Today"'; sleep 2; shot 3-today
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
adb shell "am start -W -n $P/.Main"; sleep 3; for i in 1 2 3; do adb shell input swipe 500 1700 500 600 300; sleep 1; done; shot 4-list; tap 'text="1 hr"'; sleep 3; shot 5-homework; want homework "Homework hour"
adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; shot 6-blocked; yes blocks-browser
adb shell input tap 540 1449; sleep 4; shot 7-home; no go-home
adb shell am start -a android.intent.action.DIAL -d tel:5551234; sleep 5; shot 8-phone; no phone-allowed
adb shell am start -a android.settings.SETTINGS; sleep 5; no settings-allowed
# lock runs out by itself, then the real 6 a.m. alarm with the screen off
adb shell settings put global auto_time 0; T=$(adb shell date +%Y-%m-%d | tr -d '\r')
N=$(adb shell "date -d '$T 12:00' +%s" | tr -d '\r'); D=$(date -u -d "@$((N+86400))" +%Y-%m-%d); IFS=- read y m d <<< "$D"
adb shell input keyevent HOME; adb shell "date ${m}${d}0559${y}.40"; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; sleep 4; adb shell input keyevent SLEEP; adb shell cmd media_session volume --stream 4 --set 1 >/dev/null
say "clock is $(adb shell date)"; sleep 30; shot 9-alarm; want alarm-rings "I'm up"; adb shell dumpsys audio | grep -iE "usage=USAGE_ALARM" | head -3 > $O/audio.txt; adb shell dumpsys vibrator_manager 2>/dev/null | head -30 >> $O/audio.txt
V=$(adb shell cmd media_session volume --stream 4 --get | grep -oE 'is [0-9]+' | grep -oE '[0-9]+'); say "alarm volume while ringing: $V (was 1)"; [ "${V:-0}" -ge 4 ] && say "PASS turns-itself-up" || { say "FAIL turns-itself-up"; fail=1; }
tap "I'm up"; sleep 3; shot 10-awake; want first-steps "Pray, meditate or journal"; tap "Put the phone down"; sleep 3
adb shell wm dismiss-keyguard; sleep 2; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; shot 11-morning; yes morning-lock
# emergency way out
adb shell input tap 540 1683; sleep 5; adb shell input tap 540 1683; sleep 2; yes unlock-waits-a-minute; sleep 58; shot 12-unlock; adb shell input tap 540 1683; sleep 4; no unlock-after-a-minute
prefs | grep -q "morning.*broken" && say "PASS broken-recorded" || { say "FAIL broken-recorded"; fail=1; }
# the hour before bed starts on its own, survives a crash and a restart, and ends at the next alarm
clock "${m}${d}2029${y}.45"; sleep 25; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; shot 14-night; yes night-lock
adb shell "kill -9 \$(pidof $P)"; sleep 3; adb shell am broadcast -a android.intent.action.BOOT_COMPLETED -n $P/.Rx >/dev/null; sleep 6; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 5; yes night-lock-after-restart
D2=$(date -u -d "$D +1 day" +%Y-%m-%d); IFS=- read y2 m2 d2 <<< "$D2"; clock "${m2}${d2}0559${y2}.40"; sleep 32; want second-alarm "I'm up"; tap "I'm up"; sleep 2
prefs | tee $O/prefs.txt | grep -q "night.*done" && say "PASS night-recorded" || { say "FAIL night-recorded"; fail=1; }
clock "${m2}${d2}0701${y2}.00"; sleep 8; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; no morning-lock-ends
adb shell am start -W -n $P/.Main; sleep 5; shot 13-after
# a lock the person plans starts and ends by itself
seek() { for i in 1 2 3 4 5 6 7 8 9; do has "$1"; y=$(tr '>' '\n' < $O/last.xml | grep -m1 "$1" | grep -oE '\]\[[0-9]+,[0-9]+\]' | grep -oE '[0-9]+' | tail -1); [ -n "$y" ] && [ "$y" -gt 400 ] && [ "$y" -lt 2000 ] && { tap "$1"; return; }; adb shell input swipe 500 1500 500 900 400; sleep 1; done; }
for i in 1 2 3 4; do tap 'text="Setup"'; sleep 3; has "Phone lock" && break; adb shell input tap 930 2249; sleep 3; has "Phone lock" && break; done; seek 'text="Plan a lock"'; sleep 3; shot 15-plan; tap 'text="Save"'; sleep 3; shot 16-planned; want lock-planned "Phone away"; adb shell input keyevent HOME
clock "${m2}${d2}1759${y2}.45"; sleep 22; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; shot 17-planned-on; yes planned-lock-starts
clock "${m2}${d2}1846${y2}.00"; sleep 8; adb shell am start -a android.intent.action.VIEW -d https://example.com; sleep 6; no planned-lock-ends
adb shell am start -W -n $P/.Main; sleep 4; tap 'text="Log"'; sleep 3; shot 18-log; want log "Goals this week"
adb logcat -d -t 4000 | grep -E "FATAL|AndroidRuntime: |E .*lockin|chromium" | tail -60 > $O/logcat.txt; grep -q "FATAL EXCEPTION" $O/logcat.txt && grep -q "$P" $O/logcat.txt && { say "FAIL crash"; fail=1; }
# restart overnight with a PIN set: the next alarm must be planned before anyone unlocks the phone
adb shell locksettings set-pin 1234 >/dev/null 2>&1; adb shell sync; adb reboot; sleep 25; adb wait-for-device; for i in $(seq 1 40); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 20
say "user state after restart: $(adb shell dumpsys user | grep -m1 -oE 'RUNNING_[A-Z]+')"; adb shell dumpsys alarm | grep -q "walarm\*:lockin.1" && say "PASS alarm-planned-after-restart" || { say "FAIL alarm-planned-after-restart"; fail=1; }
adb logcat -d -b system,main,crash | grep -q "ANR in $P" && { say "FAIL app-stopped-responding"; fail=1; }
exit $fail
