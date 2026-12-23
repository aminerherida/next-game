#!/bin/bash
# Rough hands on the game until a screen freezes, then the whole story of the freeze: freeze.sh <part>
P=game.next.app; mkdir -p out; adb install debug.apk; adb logcat -G 8M
adb root; sleep 4; adb wait-for-device
# A machine that has just started is busy with itself for a while: judging the game then would judge the machine.
for i in $(seq 1 30); do L=$(adb shell cat /proc/loadavg | cut -d. -f1); [ "${L:-9}" -lt 4 ] && break; sleep 5; done; echo "quiet after $((i * 5)) s, load $L"
for i in 1 2 3; do adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity | grep -E "Time|State"; sleep 3; done
for i in 1 2 3 4 5; do
  # Exactly what froze: a game just installed, opened on a board, then opened again from its icon by rough hands.
  adb uninstall $P >/dev/null; adb install debug.apk >/dev/null; adb shell am start -W -n $P/.MainActivity --es lang en --es theme clay --es route play/twins-2-2/solo > /dev/null; sleep 4
  adb shell monkey -p $P --pct-syskeys 0 --pct-appswitch 0 --pct-touch 45 --pct-motion 45 --throttle 40 -s $(( $1 * 10 + i )) 500 > out/monkey-$i.log 2>&1
  echo "round $i copies $(adb shell dumpsys activity activities | grep -E "^ *\* Hist .*$P/" | sort -u | wc -l) load $(adb shell cat /proc/loadavg)"
  if adb logcat -d | grep -q "ANR in $P"; then echo "FROZEN with seed $(( $1 * 10 + i ))"; break; fi
done
adb logcat -d | grep -A45 "ANR in $P" | cut -c1-220 > out/anr.log; adb shell "cat /data/anr/anr_* 2>/dev/null" > out/traces.txt
grep -A50 '"main" prio' out/traces.txt | head -120 >> out/anr.log; head -110 out/anr.log; adb logcat -d -b crash > out/crash.log; echo done
