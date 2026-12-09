#!/usr/bin/env bash
# Install the APK on the emulator, launch it, let it refresh feeds, poke the UI, and fail on crashes.
set -x
PKG=com.haberfinans.app
APK=$(ls dist/*.apk | head -1)
mkdir -p smoke
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml | grep -o 'text="[^"]\+"' | head -60 > smoke/$1.txt; echo "== UI $1"; cat smoke/$1.txt; }
adb install -r "$APK" > smoke/install.txt 2>&1
cat smoke/install.txt
adb logcat -c
adb shell date
adb shell getprop net.dns1; adb shell ping -c 1 -W 3 8.8.8.8 || true; adb shell ping -c 1 -W 3 www.aa.com.tr || true
adb shell am start -W -n $PKG/.MainActivity > smoke/start.txt 2>&1
sleep 45
adb exec-out screencap -p > smoke/home.png || true
dump home
# Open the first article (list item below the tab row).
# Tap the first headline, found by its bounds in the UI dump.
B=$(adb shell cat /sdcard/ui.xml | grep -o 'text="[^"]\{30,\}"[^>]*bounds="\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]"' | head -1 | grep -o 'bounds=.*' | grep -o '[0-9]\+' | tr '\n' ' ')
set -- $B
echo "first headline bounds: $B"
adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
sleep 15
adb exec-out screencap -p > smoke/article.png || true
dump article
adb shell input keyevent KEYCODE_BACK
sleep 2
# Random UI exercise inside the app only.
adb shell monkey -p $PKG --pct-syskeys 0 --pct-appswitch 0 --throttle 250 -s 42 300 > smoke/monkey.txt 2>&1
sleep 3
adb shell am start -n $PKG/.MainActivity > /dev/null 2>&1
sleep 5
adb shell pidof $PKG > smoke/pid.txt 2>&1 || echo "APP NOT RUNNING" > smoke/pid.txt
adb exec-out screencap -p > smoke/end.png || true
adb logcat -d -v time > smoke/logcat-all.txt 2>&1
grep -E "AndroidRuntime|FATAL|haberfinans|Exception" smoke/logcat-all.txt | head -400 > smoke/logcat-errors.txt
cat smoke/pid.txt
grep -E 'HaberNews|System.err' smoke/logcat-all.txt | head -60
head -150 smoke/logcat-errors.txt
grep -A30 "FATAL EXCEPTION" smoke/logcat-all.txt | head -80
if grep -q "FATAL EXCEPTION" smoke/logcat-all.txt && grep -A3 "FATAL EXCEPTION" smoke/logcat-all.txt | grep -q "$PKG"; then echo "::error::App crashed"; exit 1; fi
if grep -q "APP NOT RUNNING" smoke/pid.txt; then echo "::error::App is not running after launch"; exit 1; fi
exit 0
