#!/bin/bash
# Opens every screen on an emulator, plays every kind of level, takes pictures and looks for crashes. The visit is cut in seven parts that run on seven emulators: play.sh 1 ... play.sh 7.
P=game.next.app; O=out/shots; mkdir -p $O
# Two levels of the adventure with one-way squares, and the first levels of the road, wherever they are today.
ARROWS=$(python3 -c "
r={l.split('|')[0]:l.split('|') for l in open('app/src/main/assets/levels.txt',encoding='utf8')}
print(*[i for i in open('app/src/main/assets/adventure.txt').read().split() if any(int(c)>=30 for c in r[i][6].split(','))][:60:20])"); read ARROW1 ARROW2 ARROW3 <<< "$ARROWS"; ROAD=$(sed -n '2p;13p;23p;25p;33p;35p;37p;43p;54p;55p;60p;63p;84p;170p' app/src/main/assets/adventure.txt | tr '\n' ' ')
# A machine that has just started is busy with itself for a while: judging the game then would judge the machine.
for i in $(seq 1 30); do L=$(adb shell cat /proc/loadavg | cut -d. -f1); [ "${L:-9}" -lt 4 ] && break; sleep 5; done; echo "quiet after $((i * 5)) s, load $L"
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
# The slow launcher of the emulator puts its complaint over our pages: it is closed. A complaint about our own game is a fault and is written down.
quiet() { local w=$(adb shell dumpsys window windows | grep -o "Application Not Responding: [a-zA-Z0-9._]*" | sort -u); case "$w" in *$P*) echo "ANR in $P" >> out/ours.log;; ?*) adb shell am force-stop com.google.android.apps.nexuslauncher; sleep 1;; esac; }
shot() { quiet; adb exec-out screencap -p > $O/$1.png; }
# Levels thrown out leave gaps in the numbers: the next one of the same difficulty is opened instead.
real() { python3 - "$1" <<'PY'
import re,sys
h=[l.split('|')[0] for f in ('levels.txt','multi.txt') for l in open('app/src/main/assets/'+f,encoding='utf8')]; s=set(h); num=lambda i:int(i.split('-')[2])
def fix(m):
    i=m[0]; p=i.rsplit('-',1)[0]+'-'; return i if i in s else min((j for j in h if j.startswith(p)),key=lambda j:(num(j)<num(i),num(j)))
print(re.sub(r'(?:team|multi)-\d-\d+',fix,sys.argv[1]))
PY
}
open() { adb shell am force-stop $P; adb shell "am start -W -n $P/.MainActivity $(real "$1")" >/dev/null; sleep ${2:-5}; }
# Writes down what is on the page. A page that moves too much is asked again, and an old answer is never used.
look() { local t; rm -f out/ui.xml; for t in 1 2 3 4 5; do adb shell "rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml" >/dev/null 2>&1; adb exec-out cat /sdcard/ui.xml 2>/dev/null > out/ui.xml; if grep -q "responding" out/ui.xml; then adb shell input tap $(python3 -c "import re;t=open('out/ui.xml',encoding='utf8').read();n=[n for n in re.findall(r'<node [^>]*>',t) if 'text=\"Wait\"' in n];a=list(map(int,re.findall(r'\d+',re.search(r'bounds=\"([^\"]*)\"',n[0])[1]))) if n else [0,0,2,2];print((a[0]+a[2])//2,(a[1]+a[3])//2)"); echo "SYSTEM POPUP" >> out/taps.log; sleep 2; continue; fi; grep -q "<node" out/ui.xml && return; sleep 1; done; echo "NO PAGE" >> out/taps.log; }
# Taps the thing that carries this name (its text or its spoken label), wherever the page puts it.
tapon() {
  look; local at=$(python3 - "$1" <<'PY'
import re,sys
t=open('out/ui.xml',encoding='utf8',errors='ignore').read(); w=sys.argv[1]
for n in re.findall(r'<node [^>]*>',t):
    if f'text="{w}"' in n or f'content-desc="{w}"' in n:
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1]))); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
)
  if [ -n "$at" ]; then adb shell input tap $at; else echo "NOT FOUND $1" | tee -a out/taps.log; fi
}
adb logcat -G 16M; adb logcat -c
cat > /tmp/cells.py <<'PY'
import re
t=open('out/ui.xml',encoding='utf8',errors='ignore').read()
for n in re.findall(r'<node [^>]*>',t):
    if 'Board. Drag' in n: print(*re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1])); break
PY
# Whole levels won by real fingers: every tap or drag is computed from the answer, and the stars must appear.
cat > /tmp/win.py <<'PY'
import re,sys
A='app/src/main/assets/'; t=open('out/ui.xml',encoding='utf8',errors='ignore').read(); want=sys.argv[1]
l=[l.rstrip('\n').split('|') for f in ('levels.txt','thread.txt','multi.txt') for l in open(A+f,encoding='utf8') if l.startswith(want+'|')][0]; w=int(l[4]); m=[int(a.split(':')[0]) for a in l[8].split(',')]
box=lambda n:list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1]))); nodes=re.findall(r'<node [^>]*>',t)
if l[1]=='FLOW':
    p=sorted((box(n) for n in nodes if 'content-desc="Pipe"' in n),key=lambda b:(b[1]//20,b[0]))
    for i in m: print('tap',(p[i][0]+p[i][2])//2,(p[i][1]+p[i][3])//2)
elif l[1]=='SLIDE':
    # Blocks: x, y, length, standing. Every step is one square along the block.
    b=box([n for n in nodes if 'Drag the blocks' in n][0]); c=(b[2]-b[0])/6; x=list(map(int,l[7].split(','))); at=[x[i*4+(1 if x[i*4+3] else 0)] for i in range(len(x)//4)]
    for q in l[8].split(','):
        i,d=map(int,q.split(':')); up=x[i*4+3]; X=(x[i*4]+.5)*c if up else (at[i]+.5)*c; Y=(at[i]+.5)*c if up else (x[i*4+1]+.5)*c; at[i]+=d; print('swipe',int(b[0]+X),int(b[1]+Y),int(b[0]+X+(0 if up else d*c)),int(b[1]+Y+(d*c if up else 0)),300)
elif l[1] in ('TEAM','TWINS','MAZE'):
    # One drag for every step, starting on the hero who has to move.
    b=box([n for n in nodes if 'Drag Huh or Aha' in n][0]); c=(b[2]-b[0])/w; at=[int(a) for a in l[7].split(',')][:2]; G=[int(a) for a in l[6].split(',')]; P=lambda i:(int(b[0]+(i%w+.5)*c),int(b[1]+(i//w+.5)*c))
    for q in l[8].split(','):
        who,d=map(int,q.split(':')); n=at[who]+(-w,1,w,-1)[d]; print('swipe',*P(at[who]),*P(n),300); at[who]=next((c for c in range(len(G)) if G[c]==9 and c!=n),n) if G[n]==9 else n
else:
    b=box([n for n in nodes if 'Drag from number 1' in n][0]); c=(b[2]-b[0])/w; at=lambda i:(int(b[0]+(i%w+.5)*c),int(b[1]+(i//w+.5)*c)); p=[int(l[7].split(',')[0])]+m; a=0
    for i in range(1,len(p)):
        if i==len(p)-1 or p[i+1]-p[i]!=p[i]-p[i-1]: print('swipe',*at(p[a]),*at(p[i]),150); a=i
PY
# Every part but the first starts with a player who has already chosen a language and a world.
[ $1 = 1 ] || { adb shell pm clear $P >/dev/null; open "--es lang en --es theme clay --es route home" 6; }
F="--es lang fr --es theme clay"
case $1 in
1)
# The emulator speaks English: the first name in the list is the language of the phone.
open "" 6; shot 00-language; tapon English; sleep 4; shot 00-style; tapon Candy; sleep 3; shot 00-style-candy; tapon Clay; sleep 2; tapon "This one!"; sleep 3; shot 00-hello
tapon "Say hello"; sleep 3; shot 01-learn
# The nickname with the keyboard open, on this screen then on a small one.
adb shell settings put secure show_ime_with_hard_keyboard 1
tapon Skip; sleep 3; shot 05-name; adb shell input tap 540 1467; sleep 4; shot 06-name-keyboard; adb shell input text Mina; sleep 2; shot 07-name-typed
adb shell wm size 1080x1920; adb shell wm density 480; sleep 6; shot 08-name-small; adb shell input tap 540 1239; sleep 4; shot 09-name-small-keyboard
adb shell wm size reset; adb shell wm density reset; adb shell settings put secure show_ime_with_hard_keyboard 0; sleep 3
for r in home duo me settings; do open "--es route $r"; shot 02-$r; done
open "--es route home" 3; adb shell input swipe 540 1900 540 500 400; sleep 2; shot 03-home-down
adb logcat -d | grep "Displayed $P" > out/start.log
open "--es route world/FLOW"; shot 04-world
for k in twins tilt slide flow prism echo vault balance spot pour fit clock thread maze team; do
  open "--es route play/$k-3-1/solo" 8; shot 10-$k
  open "--es route play/$k-2-1/duo" 5; shot 11-$k-duo
  open "--es route play/$k-1-1/solo --ez auto true" 9; shot 12-$k-won
done
open "--es route home" 3; shot 20-home-after
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 7 2500 > out/monkey.log 2>&1; tail -3 out/monkey.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky|percentile" > out/frames.log
# The guided lessons, then the hand on a new game.
for n in 2 5 13; do open "--es route trip/team/$n --ez teach true" 5; shot 21-lesson-$n; tapon Skip; sleep 3; shot 22-lesson-$n-b; done
for k in tilt slide flow prism pour fit clock thread; do open "--es route play/$k-1-1/solo --ez teach true" 5; shot 23-hand-$k; done
# The other theme, on the same screens.
for r in home me journey duo play/team-2-1/duo play/maze-2-1/duo play/tilt-2-1/solo play/slide-2-1/solo play/pour-2-1/solo play/fit-2-1/solo; do open "--es theme candy --es route $r" 6; shot 24-candy-${r//\//_}; done
open "--es theme candy --es route play/team-1-1/duo --ez auto true" 9; shot 24-candy-won; open "--es theme clay --es route home" 4
# Real fingers: solve the crate lesson by dragging, exactly as the hand shows it. The board is 5 x 3 squares.
adb shell pm clear $P; open "--es lang en --es theme clay --es route trip/team/2 --ez teach true" 6; tapon Skip; sleep 3; shot 39-crate-lesson
look; read x0 y0 x1 y1 <<< "$(python3 /tmp/cells.py)"
if [ -n "$y1" ]; then c=$(( (x1 - x0) / 5 )); X() { echo $(( x0 + c * $1 + c / 2 )); }; Y() { echo $(( y0 + c * $1 + c / 2 )); }
  drag() { adb shell input swipe $(X $1) $(Y $2) $(X $3) $(Y $4) 700; sleep 1; }
  drag 0 2 2 2; shot 40-crate-pushed; drag 2 2 1 2; drag 1 2 1 0; shot 41-crate-won; sleep 3; shot 42-next-lesson
else echo "NO BOARD" >> out/taps.log; fi
# One step that spoils a level of the beginning: three seconds later the hero shows the free button.
read n cw ch steps <<< "$(node scripts/team/stuck.js)"; if [ -n "$n" ]; then open "--es lang fr --es route trip/team/$n" 6; look; read x0 y0 x1 y1 <<< "$(sed 's/Plateau. Fais glisser/Board. Drag/' out/ui.xml > out/ui2.xml; sed 's#out/ui.xml#out/ui2.xml#' /tmp/cells.py | python3)"; c=$(( (x1 - x0) / cw ))
  set -- $steps; while [ $# -ge 4 ]; do adb shell input swipe $((x0 + c * $1 + c / 2)) $((y0 + c * $2 + c / 2)) $((x0 + c * $3 + c / 2)) $((y0 + c * $4 + c / 2)) 500; sleep 1; shift 4; done; sleep 5; shot 44-fr-stuck; tapon Recommencer; sleep 2; shot 44-fr-stuck-again; tapon Annuler; sleep 2; shot 44-fr-stuck-back; fi; open "--es lang en --es route home" 3
# Fingers on the new boards: thread, pieces, glasses.
open "--es route play/thread-1-1/solo" 6; adb shell input swipe 648 850 648 1490 700; sleep 1; shot 43-touch-thread
open "--es route play/fit-1-1/solo" 6; adb shell input swipe 180 1700 400 900 700; sleep 1; shot 45-touch-fit
open "--es route play/pour-1-1/solo" 6; adb shell input tap 200 1000; sleep 1; shot 46-touch-pour
;;
2)
for id in flow-2-1 flow-3-1 thread-2-1 fil-1-1 fil-2-90 fil-5-400 slide-2-1 $ARROW1 $ARROW2 $ARROW3 multi-3-5; do id=$(real $id); open "--es lang en --es theme clay --es route play/$id/solo" 5; look
  python3 /tmp/win.py $id > /tmp/do.txt; while read -r line; do adb shell input $line </dev/null; sleep .4; done < /tmp/do.txt; sleep 7; shot 47-fingers-$id
  look; if grep -q "Next?!" out/ui.xml; then echo "WON BY FINGERS $id" >> out/fingers.log; else echo "NOT WON $id" >> out/fingers.log; fi; done
for d in 1 2 4 5; do open "--es route play/maze-$d-1/duo" 5; shot 60-maze-$d; done
# Two presses on the bulb: a tip, then the way to walk.
open "--es route play/maze-3-1/solo" 5; tapon Hint; sleep 2; shot 61-maze-tip; tapon Hint; sleep 3; shot 62-maze-trail
for i in 1 2 3 4 5 6 7 8; do open "--es route play/tilt-1-$(( i % 3 + 1 ))/solo" 4; tapon Hint; sleep 1; done; shot 63-no-bulbs
# The journey: the road, a win that moves the hero one stop, the question before a level for two, and far away places.
open "--es route journey" 5; shot 70-journey
open "--es route trip/team/1 --ez auto true" 9; shot 71-trip-won; tapon "Next?!"; sleep 3; shot 72-journey-after-next
open "--es route journey" 5; shot 73-journey-one-done
open "--es route settings" 5; shot 74-settings-test
for n in 5 10 337 500; do open "--es route trip/team/$n" 6; shot 75-trip-$n; done
open "--es route trip/mix/1 --ez auto true" 9; shot 76-mix-won
open "--es lang en --es route home" 4; shot 78-home
# Helping Hand at every difficulty, a pass used on the level one is stuck on, and the button that takes a push back.
for d in 1 2 3 4 5; do open "--es route play/team-$d-2/duo" 5; shot 80-team-$d; done
adb shell pm clear $P >/dev/null; open "--es lang en --es theme clay --es route trip/team/1" 6; shot 81-trip-current; tapon "Skip this level"; sleep 2; shot 82-pass-question
tapon "Use a pass (3 left)"; sleep 3; shot 83-after-pass; open "--es route home" 5; shot 84-home-after-pass
open "--es lang fr --es route trip/team/2" 5; tapon "Passer ce niveau"; sleep 2; shot 85-fr-pass
adb shell monkey -p $P --pct-syskeys 0 --throttle 50 -s 23 1500 > out/monkey4.log 2>&1; tail -2 out/monkey4.log
open "--es route home" 5; adb shell input swipe 540 2000 540 400 300; adb shell input swipe 540 2000 540 900 600; sleep 3; shot 47-home-middle
;;
3)
# The whole game in French, the language of its owner, with longer words; then the menus in Spanish.
for r in language style hello home duo me settings journey; do open "$F --es route $r" 5; shot 50-fr-$r; done
open "$F --es route daily" 5; shot 50-fr-daily; adb shell input swipe 540 2000 540 500 500; sleep 2; shot 50-fr-daily-2
# Every garment is worn once, on both heroes, in both worlds.
i=0; for d in 0,0,1,1,1,1 1,1,5,2,2,2 0,2,9,3,3,3 1,3,14,4,4,4 0,4,17,5,5,5 1,5,20,6,6,6 0,6,22,7,7,7 1,0,12,0,3,7; do i=$((i+1)); open "--es lang fr --es theme $([ $((i%2)) = 0 ] && echo candy || echo clay) --es look $d --es route me" 5; shot 57-fr-look-$i; done
# The styles of the wardrobe in the middle of a game, on the hero one has chosen: hero, color, hat, glasses, extra, shoes, hair, top, jacket, bottoms, eyes.
i=0; for d in 0,0,0,0,0,8,11,1,0,1,1 1,1,0,0,0,11,9,9,0,0,5 0,0,0,0,0,2,8,1,4,1,2 1,1,0,1,0,11,13,7,0,6,3 0,0,1,0,0,10,9,5,5,1,0 1,1,0,2,0,9,14,11,2,2,0 0,0,0,0,2,12,11,7,6,2,4 1,1,0,5,0,9,8,6,8,9,5 1,1,0,8,1,10,10,6,3,3,0 0,0,0,4,0,13,15,1,7,1,1; do i=$((i+1)); T=$([ $((i%2)) = 0 ] && echo candy || echo clay)
  open "--es lang fr --es theme $T --es look $d --es route trip/team/$((i*3+4))" 5; shot 60-fr-dressed-$i; [ $i -gt 7 ] || { open "--es lang fr --es theme $T --es look $d --es route me" 4; shot 60-fr-me-$i; }; done
open "$F --es look 1,2,0,0,0,9,8,6,8,9,5 --es route play/team-1-1/solo --ez auto true" 9; shot 60-fr-dressed-won; open "$F --es look 1,1,0,0,0,13,8,1,1,2,1 --es route me" 8
for t in "Tenues entières" "Couleur du ?" Badges Cheveux Chapeau Yeux Lunettes Hauts Vestes Pantalons Chaussures Accessoires; do tapon "$t"; sleep 2; shot "57-fr-tab-${t%% *}"; done
# Something closed says why, right under the hero, and the hero stays in sight when the drawer moves.
tapon Vestes; sleep 1; tapon "21 étoiles"; sleep 2; shot 57-fr-closed; tapon "Tenues entières"; adb shell input swipe 540 2100 540 1500 500; sleep 2; shot 57-fr-moved; tapon Cheveux; sleep 1; tapon "Tenues entières"; sleep 1; tapon "Sans habits"; sleep 2; shot 57-fr-bare
open "$F --es look 0,0,0,0,0,0 --es route settings" 4; for i in 1 2 3; do adb shell input swipe 540 1900 540 700 500; sleep 2; shot 51-fr-settings-$i; done
open "$F --es route duo" 4; adb shell input swipe 540 2000 540 500 500; sleep 2; shot 51-fr-duo-2
open "$F --es route home" 4; for i in 1 2 3 4 5; do adb shell input swipe 540 2000 540 500 500; sleep 2; shot 51-fr-home-$i; done
open "$F --es route settings" 4; adb shell input swipe 540 2000 540 500 500; sleep 2; shot 51-fr-settings-2
open "$F --es route me" 4; adb shell input swipe 540 2000 540 500 500; sleep 2; shot 51-fr-me-2
for k in twins tilt slide flow prism echo vault balance spot pour fit clock thread maze team; do
  open "$F --es route play/$k-1-1/solo" 5; shot 52-fr-$k; open "$F --es route play/$k-2-1/duo" 5; shot 53-fr-$k-duo; open "$F --es route world/${k^^}" 4; shot 54-fr-$k-list
done
for n in 1 2 3 4 5 13 21 340; do open "$F --es route trip/team/$n --ez teach true" 5; shot 55-fr-teach-$n; done
open "$F --es route play/team-1-1/duo --ez auto true" 9; shot 56-fr-won
# Every lesson, one after the other, in French.
adb shell pm clear $P >/dev/null; for n in 243 13 21 46; do open "$F --es route trip/team/$n --ez teach true" 5; for i in 1 2 3 4 5; do look; grep -q "Passer" out/ui.xml || break; grep -q "Portes et plaques" out/ui.xml || shot 55-fr-lesson-$n-$i; tapon Passer; sleep 2; done; done
# The chosen colors, one for each hero, are the same on every screen: number 2 is the color of the hero with the clothes, the last one the color of the other.
L="$F --es look 0,3,3,0,0,1,14,1,0,1,0,6"; for r in home duo me journey style daily friends; do open "$L --es route $r" 5; shot 64-fr-color-$r; done
open "$L --es route me" 5; tapon "Couleur du ?"; sleep 2; shot 64-fr-color-tab-0; tapon "Couleur du !"; sleep 2; shot 64-fr-color-tab-1
for n in 1 2 9 70 140; do open "$L --es route trip/team/$n" 5; shot 64-fr-color-road-$n; done; open "$L --es theme candy --es route trip/team/116" 5; shot 64-fr-color-pass
open "$L --es route play/team-2-17/duo" 5; shot 64-fr-color-duo-board; open "$L --es route play/team-2-17/duo --ez auto true" 9; shot 64-fr-color-won
# A prize is put on, taken off, put on again, and worn on the very next board.
adb shell pm clear $P >/dev/null; for n in 1 2 3; do open "$F --es route trip/team/$n --ez auto true" 9; shot 65-fr-prize-$n; look; grep -q "Je le mets" out/ui.xml && break; done
tapon "Je le mets"; sleep 2; shot 65-fr-prize-on; tapon "Je l'enlève"; sleep 2; shot 65-fr-prize-off; tapon "Je le mets"; sleep 2; tapon "Suivant ?!"; sleep 5; shot 65-fr-prize-next
;;
4)
# The ball rolls: pictures taken one after the other while it travels.
open "$F --es route play/tilt-1-1/solo" 9; quiet; sleep 2; adb shell "input swipe 540 1500 540 900 120; for i in 1 2 3 4; do screencap /sdcard/r\$i.png; done"; for i in 1 2 3 4; do adb pull /sdcard/r$i.png $O/58-roll-$i.png >/dev/null; done
adb shell pm clear $P >/dev/null; open "$F --es route trip/mix/1 --ez teach true" 0; for i in 1 2 3 4 5; do shot 59-new-game-$i; done
for n in 1 30 90 170 400; do open "$F --es route trip/thread/$n" 5; shot 97-fr-thread-$n; done; open "$F --es route threads" 5; shot 98-fr-threads
open "$F --es route trip/thread/60 --ez auto true" 9; shot 99-fr-thread-won
# For two: random levels, then one left alone until it changes, twice.
for n in 3-1 3-150 4-100 5-200; do open "$F --es route multi/multi-$n/0" 5; shot 90-fr-multi-$n; done
open "$F --es route multi/multi-3-5/0 --ez auto true" 11; shot 91-fr-multi-won; tapon "Suivant ?!"; sleep 5; shot 92-fr-multi-next
open "$F --es route multi/multi-4-9/1" 1; shot 93-fr-change-hello; sleep 6; shot 94-fr-change-start; sleep 80; for i in 1 2 3 4 5 6 7 8; do shot 95-fr-change-$i; sleep 2; done
open "$F --es route home" 4; tapon "À deux"; sleep 3; tapon "Inviter un ami"; sleep 5; shot 96-fr-invite; look 2>/dev/null; adb logcat -d -s NEXT:I | grep -q "ROOM" && { echo "A GAME FOR TWO WITHOUT A FRIEND"; exit 1; }
open "$F --es route play/tilt-2-1/solo" 16; tapon Astuce; sleep 2; shot 56-fr-tip
open "$F --es route play/team-2-17/duo" 16; tapon Astuce; sleep 2; shot 56-fr-tip-team
;;
5)
# A bulb is only offered when none is left: spend them all first.
for i in 1 2 3 4 5 6 7 8 9; do open "$F --es route play/tilt-2-$(( i % 3 + 1 ))/solo" 4; tapon Indice; sleep 1; done
open "$F --es route play/team-2-17/duo" 6; tapon Indice; sleep 2; shot 56-fr-no-bulb; sleep 122; shot 56-fr-gift; tapon Indice; sleep 3; shot 56-fr-gift-used
# The one-way squares: the lesson, then real levels.
open "$F --es route play/$ARROW1/solo --ez teach true" 6; for i in 1 2 3 4 5 6 7 8; do look; grep -q "Sens unique" out/ui.xml && break; tapon Passer; sleep 2; done; shot 61-fr-arrow-lesson
for i in $ARROW1 $ARROW2; do open "$F --es route play/$i/solo" 5; shot 61-fr-arrow-$i; done; open "--es theme candy --es route play/$ARROW2/solo" 5; shot 61-candy-arrow
for n in 1 2 5 6 7 8 11 12 13 16 21 24 30 37 46 57 63 84 112 170 600; do open "$F --es route trip/team/$n" 5; shot 62-fr-road-$n; done
# The lessons of the new squares, shown by the hand.
adb shell pm clear $P >/dev/null; for w in "21 Les téléporteurs portal" "46 La glace ice"; do n=${w%% *}; id=${w##* }; t=${w#* }; t=${t% *}; open "$F --es route trip/team/$n --ez teach true" 6; for i in 1 2 3 4 5 6 7 8; do look; grep -q "$t" out/ui.xml && break; tapon Passer; sleep 2; done; shot 63-fr-lesson-$id; done
open "--es theme candy --es route trip/team/47" 5; shot 63-candy-ice; open "--es theme candy --es route trip/team/23" 5; shot 63-candy-portal
for r in language style hello home duo me settings journey; do open "--es lang es --es theme candy --es route $r" 5; shot 57-es-$r; done
;;
6)
# The optimised build is the one people install. Its very first start comes before anything else has touched the device.
adb uninstall $P; adb install next-test.apk; open "" 8; shot 30-release-language; tapon English; sleep 4; tapon "This one!"; sleep 4; shot 30-release-hello; tapon "Say hello"; sleep 3; shot 31-release-learn
grep -E "NOT FOUND (English|This one|Say hello)" out/taps.log && { echo "THE FIRST START WAS NOT SEEN"; exit 1; }
adb uninstall $P; adb install debug.apk
# Change the language by hand in the settings, then restart: it must be remembered.
open "--es lang en --es route settings" 5; tapon Français; sleep 6; shot 53-settings-tapped
open "--es route settings" 5; shot 54-settings-restarted
open "--es lang en --es theme clay" 2
# The game opened one way, then again from its icon, is still one game: two copies would work at the same time.
open "--es route play/twins-2-2/solo" 4; adb shell am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n $P/.MainActivity >/dev/null; sleep 3
N=$(adb shell dumpsys activity activities | grep -E "^ *\* Hist .*$P/" | sort -u | wc -l); echo "copies of the game: $N" | tee out/copies.log; [ "$N" = 1 ] || exit 1
# Random fingers on every kind of board.
for k in twins tilt slide flow prism echo vault balance spot pour fit clock thread maze team; do
  open "--es route play/$k-2-2/$([ $((RANDOM % 2)) = 0 ] && echo duo || echo solo)" 4
  adb shell monkey -p $P --pct-syskeys 0 --pct-appswitch 0 --pct-touch 45 --pct-motion 45 --throttle 40 -s $RANDOM 500 >> out/monkey3.log 2>&1
done
grep -c "Events injected: 500" out/monkey3.log
# The optimised build again: random fingers, smoothness, and the time it takes to start.
adb logcat -d -b crash > out/crash0.log; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash0.log; adb uninstall $P; adb install next-test.apk; open "" 6
adb shell monkey -p $P --pct-syskeys 0 --throttle 60 -s 11 2500 > out/monkey2.log 2>&1; tail -2 out/monkey2.log
adb shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th percentile" >> out/frames.log
shot 32-release-after
for i in 1 2 3; do adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity | grep TotalTime; sleep 3; done >> out/start.log
;;
7)
# The road, played by fingers from the first step to the last.
for id in $ROAD; do id=$(real $id); open "--es lang en --es theme clay --es route play/$id/solo" 5; look
  python3 /tmp/win.py $id > /tmp/do.txt; while read -r line; do adb shell input $line </dev/null; sleep .4; done < /tmp/do.txt; sleep 7; shot 47-fingers-$id
  look; if grep -q "Next?!" out/ui.xml; then echo "WON BY FINGERS $id" >> out/fingers.log; else echo "NOT WON $id" >> out/fingers.log; fi; done
;;
esac
adb logcat -d | grep -o "CUT .*" | sort -u > out/cut.log
cat out/ours.log 2>/dev/null; adb logcat -d -b crash > out/crash.log; cat out/ours.log >> out/crash.log 2>/dev/null; adb logcat -d | grep -E "FATAL|ANR in $P" >> out/crash.log
if cat out/crash0.log out/crash.log 2>/dev/null | grep -qE "FATAL|ANR in"; then
  # A frozen screen says nothing by itself: keep what the phone was doing at that moment.
  adb logcat -d | grep -A45 "ANR in $P" | cut -c1-220 > out/anr.log; adb shell dumpsys activity lastanr >> out/anr.log 2>&1; adb shell dumpsys activity exit-info $P >> out/anr.log 2>&1; adb root > /dev/null 2>&1; sleep 3; adb shell "cat /data/anr/anr_* 2>/dev/null" > out/traces.txt; grep -A60 '"main" prio' out/traces.txt | head -150 >> out/anr.log; head -60 out/anr.log
  touch out/crash0.log; if python3 scripts/freeze.py out/traces.txt out/crash0.log out/crash.log; then echo "THE EMULATOR FROZE, NOT THE GAME" | tee out/froze.log; else echo CRASH; exit 1; fi; fi
