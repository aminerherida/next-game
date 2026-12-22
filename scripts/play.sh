#!/bin/bash
# Opens every screen on an emulator, plays every kind of level, takes pictures and looks for crashes.
P=game.next.app; O=out/shots; mkdir -p $O
adb install -r debug.apk
shot() { adb exec-out screencap -p > $O/$1.png; }
open() { adb shell am force-stop $P; adb shell "am start -W -n $P/.MainActivity $1" >/dev/null; sleep ${2:-5}; }
adb logcat -c
open "" 6; shot 00-hello
adb shell input tap 540 1790; sleep 3; shot 01-learn
for r in home duo me settings; do open "--es route $r"; shot 02-$r; done
open "--es route home" 3; adb shell input swipe 540 1900 540 500 400; sleep 2; shot 03-home-down
adb logcat -d | grep "Displayed $P" > out/start.log
open "--es route world/FLOW"; shot 04-world
for k in twins tilt slide pulse flow prism echo vault balance spot pour fit clock hide thread; do
  open "--es route play/$k-3-1/solo" 8; shot 10-$k
  open "--es route play/$k-2-1/duo" 5; shot 11-$k-duo
  open "--es route play/$k-1-1/solo --ez auto true" 9; shot 12-$k-won
done
open "--es route home" 3; shot 20-home-after
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 7 2500 > out/monkey.log 2>&1; tail -3 out/monkey.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile" > out/frames.log
# The optimised build is the one people install: make sure it starts, plays and stays smooth.
adb logcat -d -b crash > out/crash0.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash0.log; adb uninstall $P; adb install next-test.apk; open "" 6; shot 30-release-hello
adb shell input tap 540 1790; sleep 3; shot 31-release-learn
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 11 2500 > out/monkey2.log 2>&1; tail -2 out/monkey2.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th percentile" >> out/frames.log
shot 32-release-after
for i in 1 2 3; do adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity | grep TotalTime; sleep 3; done >> out/start.log
adb logcat -d -b crash > out/crash.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash.log
if cat out/crash0.log out/crash.log | grep -qE "FATAL|ANR in"; then echo CRASH; exit 1; fi
