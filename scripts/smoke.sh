#!/usr/bin/env bash
# Install the APK on the running emulator, launch it, and collect crash logs.
set -x
APK=$(ls android/app/build/outputs/apk/release/*.apk | head -1)
mkdir -p smoke
adb install -r "$APK" > smoke/install.txt 2>&1
adb logcat -c
adb shell am start -W -n com.haberfinans.app/.MainActivity > smoke/start.txt 2>&1
sleep 40
adb shell pidof com.haberfinans.app > smoke/pid.txt 2>&1 || echo "APP NOT RUNNING" > smoke/pid.txt
adb exec-out screencap -p > smoke/screen.png || true
adb logcat -d -v time > smoke/logcat-all.txt 2>&1
grep -E "AndroidRuntime|FATAL|ReactNativeJS|ReactNative|Expo|haberfinans|libc  |DEBUG   :|Exception|Error" smoke/logcat-all.txt | head -400 > smoke/logcat-errors.txt
cat smoke/pid.txt
cat smoke/logcat-errors.txt | head -120
if grep -q "APP NOT RUNNING" smoke/pid.txt; then echo "::error::App is not running after launch"; exit 1; fi
exit 0
