#!/bin/bash
# Opens every screen on an emulator, plays every kind of level, takes pictures and looks for crashes.
P=game.next.app; O=out/shots; mkdir -p $O
adb install -r next-test.apk
shot() { adb exec-out screencap -p > $O/$1.png; convert $O/$1.png -resize 38% -quality 80 $O/$1.jpg 2>/dev/null && rm $O/$1.png; }
open() { adb shell am force-stop $P; adb shell "am start -W -n $P/.MainActivity $1" >/dev/null; sleep ${2:-4}; }
adb logcat -c
open "" 6; shot 00-hello
adb shell input tap 540 1900; sleep 2; shot 01-learn
for r in home duo me settings; do open "--es route $r"; shot 02-$r; done
open "--es route home" 3; adb shell input swipe 540 1900 540 500 400; sleep 2; shot 03-home-down
open "--es route world/FLOW"; shot 04-world
for k in twins tilt slide pulse flow prism echo vault balance spot; do
  open "--es route play/$k-3-1/solo" 3; shot 10-$k
  open "--es route play/$k-2-1/duo" 3; shot 11-$k-duo
  open "--es route play/$k-1-1/solo --ez auto true" 9; shot 12-$k-won
done
open "--es route home" 3; shot 20-home-after
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 7 2500 > out/monkey.log 2>&1; tail -3 out/monkey.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile" > out/frames.log
adb logcat -d -b crash > out/crash.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash.log
if grep -qE "FATAL|ANR" out/crash.log; then echo CRASH; exit 1; fi
