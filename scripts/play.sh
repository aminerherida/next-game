#!/bin/bash
# Opens every screen on an emulator, plays every kind of level, takes pictures and looks for crashes.
P=game.next.app; O=out/shots; mkdir -p $O
adb install -r debug.apk
# The launcher of the emulator is slow to start; its complaints must not cover our screens.
adb shell settings put global hide_error_dialogs 1; adb shell settings put secure anr_show_background 0
# Nothing may wait for ever: a silent device is written down with its last messages, then the visit goes on, or stops when it is dead.
adb() {
  timeout 300 adb "$@"; local r=$?
  if [ $r = 124 ]; then
    echo "STALL adb $*" | tee -a out/stall.log >&2
    timeout 30 adb logcat -d -t 400 >> out/stall.log 2>&1
    timeout 30 adb shell true || { echo "DEVICE DEAD" | tee -a out/stall.log >&2; exit 1; }
  fi
  return $r
}
shot() { adb exec-out screencap -p > $O/$1.png; }
open() { adb shell am force-stop $P; adb shell "am start -W -n $P/.MainActivity $1" >/dev/null; sleep ${2:-5}; }
adb logcat -c
open "" 6; shot 00-language
adb shell input tap 540 1700; sleep 3; shot 00-hello
adb shell input tap 540 1790; sleep 3; shot 01-learn
# The nickname with the keyboard open, on this screen then on a small one.
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell input tap 540 2190; sleep 3; shot 05-name; adb shell input tap 540 1467; sleep 4; shot 06-name-keyboard; adb shell input text Mina; sleep 2; shot 07-name-typed
adb shell wm size 1080x1920; adb shell wm density 480; sleep 6; shot 08-name-small; adb shell input tap 540 1239; sleep 4; shot 09-name-small-keyboard
adb shell wm size reset; adb shell wm density reset; adb shell settings put secure show_ime_with_hard_keyboard 0; sleep 3
for r in home duo me settings; do open "--es route $r"; shot 02-$r; done
open "--es route home" 3; adb shell input swipe 540 1900 540 500 400; sleep 2; shot 03-home-down
adb logcat -d | grep "Displayed $P" > out/start.log
open "--es route world/FLOW"; shot 04-world
for k in twins tilt slide pulse flow prism echo vault balance spot pour fit clock hide thread maze team; do
  open "--es route play/$k-3-1/solo" 8; shot 10-$k
  open "--es route play/$k-2-1/duo" 5; shot 11-$k-duo
  open "--es route play/$k-1-1/solo --ez auto true" 9; shot 12-$k-won
done
open "--es route home" 3; shot 20-home-after
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 7 2500 > out/monkey.log 2>&1; tail -3 out/monkey.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile" > out/frames.log
# Real fingers: solve the first lesson by dragging, on the screen a new player sees.
adb shell pm clear $P; open "" 6; adb shell input tap 540 1700; sleep 3; adb shell input tap 540 1790; sleep 3
# Board cells measured on the 1080 x 2400 screen: 4 columns, 3 rows.
X=(195 420 645 870); Y=(1055 1280 1500)
drag() { adb shell input swipe ${X[$1]} ${Y[$2]} ${X[$3]} ${Y[$4]} 600; sleep 1; }
drag 0 2 0 1; shot 40-touch-plate
drag 0 0 3 0; shot 41-touch-huh-home
drag 0 1 0 2; drag 0 2 3 2; shot 42-touch-won
# Fingers on the new boards: thread, picture, pieces, glasses.
open "--es route play/thread-1-1/solo" 6; adb shell input swipe 648 850 648 1490 700; sleep 1; shot 43-touch-thread
open "--es route play/hide-1-1/solo" 6; adb shell input swipe 450 1200 950 1200 500; adb shell input tap 700 1400; shot 44-touch-hide
open "--es route play/fit-1-1/solo" 6; adb shell input swipe 180 1700 400 900 700; sleep 1; shot 45-touch-fit
open "--es route play/pour-1-1/solo" 6; adb shell input tap 200 1000; sleep 1; shot 46-touch-pour
open "--es route play/hide-2-1/solo --ez auto true" 0; for i in 1 2 3 4 5 6 7 8; do shot 49-reveal-$i; done
for d in 1 2 4 5; do open "--es route play/maze-$d-1/duo" 5; shot 60-maze-$d; done
# Two presses on the bulb: a tip, then the way to walk.
open "--es route play/maze-3-1/solo" 5; adb shell input tap 975 170; sleep 2; shot 61-maze-tip; adb shell input tap 975 170; sleep 3; shot 62-maze-trail
for i in 1 2 3 4 5 6 7 8; do open "--es route play/tilt-1-$(( i % 3 + 1 ))/solo" 4; adb shell input tap 975 170; sleep 1; done; shot 63-no-bulbs
# The journey: the road, a win that moves the hero one stop, the question before a level for two, and far away places.
open "--es route journey" 5; shot 70-journey
open "--es route trip/1/solo --ez auto true" 9; shot 71-trip-won; adb shell input tap 540 1740; sleep 3; shot 72-journey-after-next
open "--es route journey" 5; shot 73-journey-one-done
open "--es route settings" 5; shot 74-settings-test
for n in 5 10 337 1000; do open "--es route trip/$n/duo" 6; shot 75-trip-$n; done
open "--es route trip/5/duo --ez auto true" 9; shot 76-trip-duo-won
for g in fr es; do open "--es lang $g --es route journey" 5; shot 77-$g-journey; done; open "--es lang en --es route home" 4; shot 78-home
# Helping Hand at every difficulty, a pass used on the level one is stuck on, and the button that takes a push back.
for d in 1 2 3 4 5; do open "--es route play/team-$d-2/duo" 5; shot 80-team-$d; done
open "--es route trip/2/solo" 5; shot 81-trip-current; adb shell input tap 850 1980; sleep 2; shot 82-pass-question
adb shell input tap 540 2050; sleep 3; shot 83-after-pass; open "--es route home" 5; shot 84-home-after-pass
open "--es lang fr --es route trip/3/solo" 5; adb shell input tap 850 1980; sleep 2; shot 85-fr-pass; open "--es lang en --es route next" 5; shot 86-next
adb shell monkey -p $P --pct-syskeys 0 --throttle 50 -s 23 1500 > out/monkey4.log 2>&1; tail -2 out/monkey4.log
open "--es route home" 5; adb shell input swipe 540 2000 540 400 300; adb shell input swipe 540 2000 540 900 600; sleep 3; shot 47-home-middle
open "--es route world/HIDE" 6; shot 48-world-hide
# Every screen in French and Spanish: longer words must still fit.
for g in fr es; do
  for r in language hello home duo me settings world/SLIDE world/SPOT play/hide-2-1/duo play/echo-1-1/duo play/vault-2-1/duo play/clock-1-1/solo; do open "--es lang $g --es route $r" 5; shot 50-$g-${r//\//_}; done
  open "--es lang $g --es route home" 4; for i in 1 2 3; do adb shell input swipe 540 2000 540 500 500; sleep 2; shot 51-$g-home-$i; done
  open "--es lang $g --es route play/twins-1-2/duo --ez auto true" 9; shot 52-$g-won
done
# Change the language by hand in the settings, then restart: it must be remembered.
open "--es lang en --es route settings" 5; adb shell input tap 540 500; sleep 6; shot 53-settings-tapped
open "--es route settings" 5; shot 54-settings-restarted
adb shell "am start -W -n $P/.MainActivity --es lang en" >/dev/null; sleep 2
# Random fingers on every kind of board.
for k in twins tilt slide pulse flow prism echo vault balance spot pour fit clock hide thread maze team; do
  open "--es route play/$k-2-2/$([ $((RANDOM % 2)) = 0 ] && echo duo || echo solo)" 4
  adb shell monkey -p $P --pct-syskeys 0 --pct-appswitch 0 --pct-touch 45 --pct-motion 45 --throttle 40 -s $RANDOM 500 >> out/monkey3.log 2>&1
done
grep -c "Events injected: 500" out/monkey3.log
# The optimised build is the one people install: make sure it starts, plays and stays smooth.
adb logcat -d -b crash > out/crash0.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash0.log; adb uninstall $P; adb install next-test.apk; open "" 6; shot 30-release-language; adb shell input tap 540 1937; sleep 3; shot 30-release-hello
adb shell input tap 540 1790; sleep 3; shot 31-release-learn
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 11 2500 > out/monkey2.log 2>&1; tail -2 out/monkey2.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th percentile" >> out/frames.log
shot 32-release-after
for i in 1 2 3; do adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity | grep TotalTime; sleep 3; done >> out/start.log
adb logcat -d -b crash > out/crash.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash.log
if cat out/crash0.log out/crash.log | grep -qE "FATAL|ANR in"; then echo CRASH; exit 1; fi
