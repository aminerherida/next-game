#!/bin/bash
# Two emulators, two separate games: one invites, the other joins, and they solve levels together with real fingers.
R=${1:-near}; W=$R; [ $R = real ] && W=far; P=game.next.app; O=out/shots; mkdir -p $O; A=emulator-5554; B=emulator-5556; F=0
say() { echo "$*" | tee -a out/two.log; }; bad() { say "WRONG: $*"; F=1; }
export PATH=$PATH:$ANDROID_HOME/emulator:$ANDROID_HOME/cmdline-tools/latest/bin
echo no | avdmanager create avd -f -n two -k "system-images;android-35;google_apis;x86_64" --device pixel_6 >/dev/null
nohup emulator -avd two -port 5556 -no-window -gpu swiftshader_indirect -noaudio -no-boot-anim -camera-back none >/dev/null 2>&1 &
timeout 300 adb -s $B wait-for-device; for i in $(seq 1 90); do [ "$(adb -s $B shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
for d in $A $B; do adb -s $d install -r debug.apk >/dev/null || bad "install $d"; adb -s $d shell settings put global hide_error_dialogs 1; adb -s $d logcat -G 8M; adb -s $d logcat -c; done
quiet() { local w=$(adb -s $1 shell dumpsys window windows | grep -o "Application Not Responding: [a-zA-Z0-9._]*" | sort -u); case "$w" in *$P*) echo "ANR in $P" >> out/crash.log;; ?*) adb -s $1 shell am force-stop com.google.android.apps.nexuslauncher; sleep 1;; esac; }
shot() { quiet $1; adb -s $1 exec-out screencap -p > $O/$2.png; }
start() { local d=$1; shift; adb -s $d shell am force-stop $P; adb -s $d shell "am start -W -n $P/.MainActivity $*" >/dev/null; }
look() { quiet $1; mkdir -p out/ui; for t in 1 2 3 4 5 6; do adb -s $1 shell "rm -f /sdcard/ui.xml; uiautomator dump /sdcard/ui.xml" > ui-said.txt 2>&1; adb -s $1 exec-out cat /sdcard/ui.xml > ui-$1.xml 2>/dev/null; grep -q "<node" ui-$1.xml && grep -q "$P" ui-$1.xml && break; echo "$1 page not read: $(tr -d '\r\n' < ui-said.txt | cut -c1-200)" >> out/ui.log; sleep 1; done; PAGE=$((${PAGE:-0}+1)); cp ui-$1.xml out/ui/$PAGE-$1.xml; }
# Waits until a page shows these words.
page() { for t in $(seq 1 12); do look $1; grep -q "$2" ui-$1.xml && return; sleep 2; done; bad "$1 never showed: $2"; return 1; }
where() { python3 - "$1" "$2" <<'PY'
import re,sys
t=open(f'ui-{sys.argv[1]}.xml',encoding='utf8',errors='ignore').read().replace('\u202f',' ').replace('\xa0',' ').replace('&#8239;',' ').replace('&#160;',' ')
for n in re.findall(r'<node [^>]*>',t):
    if f'text="{sys.argv[2]}"' in n or f'content-desc="{sys.argv[2]}"' in n:
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1]))); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
}
tapon() { look $1; local at=$(where "$1" "$2"); if [ -n "$at" ]; then adb -s $1 shell input tap $at; else bad "$1 has no button $2"; fi; }
# Types like a person: the keyboard is there first, and the words are read on the page before they are sent.
type_in() { # phone, field, words, picture
  tapon $1 "$2"; local t; for t in $(seq 1 20); do adb -s $1 shell dumpsys input_method | grep -q "mInputShown=true" && break; sleep 1; done; [ $t = 20 ] && echo "$1 no keyboard" >> out/ui.log; sleep 2
  # One letter after the other, as a finger does; a burst of letters is thrown away by Android itself when the emulator is slow.
  adb -s $1 shell "for l in $(echo $3 | sed 's/./& /g'); do input text \$l; sleep 0.5; done"; for t in 1 2 3 4 5 6; do look $1; grep -q "text=\"$3\"" ui-$1.xml && break; sleep 1; done; shot $1 "$4"; grep -q "text=\"$3\"" ui-$1.xml || bad "typed $3 on $1, the page shows: $(grep -oE '<node [^>]*EditText[^>]*>' ui-$1.xml | grep -o ' text="[^"]*"' | tr '\n' ' ')"; }
# Writes down what Android did with our letters, and how fast the page is drawn.
judge() { { echo "== $2"; adb -s $1 logcat -d | grep -iE "InputDispatcher|stale|ImeInputEvent|input event|ViewRootImpl|Choreographer|InputMethodManager|dropp" | tail -40 | cut -c1-260; adb -s $1 shell dumpsys gfxinfo $P | grep -E "Total frames|Janky frames:|50th|90th"; } >> out/judge.txt; }
# What a phone believes now: round, level, on or off, hints, board.
room() { adb -s $1 logcat -d -s NEXT:I | grep -o "ROOM .*" | tail -1 | tr -d '\r' | cut -d' ' -f3-; }
wait_for() { for i in $(seq 1 $(($1*2))); do sleep .5; eval "$2" && return 0; done; return 1; }
if [ $W = far ]; then
  # Through the server: the pretend Firebase of this machine, with the true rules.
  # "real" is the same game on the true server, with a build that knows it.
  C="--es cloud 10.0.2.2"; [ $R = real ] && C=""; start $A "--es lang fr --es theme clay --es name Mina --es look 0,0,0,1,0,11,13,7,0,6,1 --es route room/host/- $C"; page $A "Ton code"; shot $A 85-two-invite
  K=$(grep -oE 'text="[A-HJ-NP-Z2-9]{3} [A-HJ-NP-Z2-9]{3}"' ui-$A.xml | head -1 | tr -d ' "' | cut -c6-); say "CODE $K"
  start $B "--es lang fr --es theme candy --es name Sam --es look 0,3,0,2,0,9,14,11,2,2,0 --es route room/join/ZZZZZZ $C"; page $B "Personne n"; shot $B 85-two-wrong-code
  start $B "--es lang fr --es theme candy --es name Sam --es look 0,3,0,2,0,9,14,11,2,2,0 --es route room/join/$K $C"
else
  start $A "--es lang fr --es theme clay --es name Mina --es look 0,0,0,1,0,11,13,7,0,6,1 --es route room/host/-"; page $A "Ton code"; shot $A 85-two-invite
  adb -s $A forward tcp:47620 tcp:47620
  start $B "--es lang fr --es theme candy --es name Sam --es look 0,3,0,2,0,9,14,11,2,2,0 --es route room/join/-"; page $B "Tape le code"; shot $B 85-two-join
  start $B "--es lang fr --es theme candy --es name Sam --es look 0,3,0,2,0,9,14,11,2,2,0 --es route room/join/10.0.2.2:47620"
fi
page $B "tu y es"; page $A "est là"; shot $B 86-two-in; shot $A 86-two-friend-here
tapon $A "On joue"; wait_for 30 '[ -n "$(room $A)" ] && [ "$(room $A)" = "$(room $B)" ]'; sleep 3; shot $A 87-two-host-level; shot $B 87-two-guest-level
[ "$(room $A)" = "$(room $B)" ] && [ -n "$(room $A)" ] && say "SAME BOARD at the start: $(room $A)" || bad "start $(room $A) / $(room $B)"
cat > steps.py <<'PY'
import re,sys
A='app/src/main/assets/multi.txt'; lid=sys.argv[1]; l=[x.rstrip('\n').split('|') for x in open(A,encoding='utf8') if x.startswith(lid+'|')][0]; w=int(l[4]); G=list(map(int,l[6].split(','))); at=list(map(int,l[7].split(',')))[:2]
def box(d):
    t=open(f'ui-{d}.xml',encoding='utf8',errors='ignore').read(); n=[n for n in re.findall(r'<node [^>]*>',t) if 'Tire Huh ou Aha' in n or 'Drag Huh or Aha' in n or 'Huh' in n and 'Aha' in n and 'Plateau' in n][0]; return list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n)[1])))
bx=[box('emulator-5554'),box('emulator-5556')]
for q in l[8].split(','):
    who,d=map(int,q.split(':')); n=at[who]+(-w,1,w,-1)[d]; b=bx[who]; c=(b[2]-b[0])/w; P=lambda i:(int(b[0]+(i%w+.5)*c),int(b[1]+(i//w+.5)*c)); print(who,*P(at[who]),*P(n)); at[who]=next((c for c in range(len(G)) if G[c]==9 and c!=n),n) if G[n]==9 else n
PY
D=($A $B)
play() { # level, first step, last step
  look $A; look $B; python3 steps.py $1 > steps.txt || bad "no board on the screen"; sed -n "$2,$3p" steps.txt > now.txt
  # One step at a time, as two friends who talk: the next finger waits until both phones have seen the last move.
  local n=$(($2-1)) s t ok; while read -r who x0 y0 x1 y1; do n=$((n+1)); s=$(room $A </dev/null); ok=
    for t in 1 2; do adb -s ${D[$who]} shell input swipe $x0 $y0 $x1 $y1 250 </dev/null; wait_for 8 '[ "$(room $A </dev/null)" != "$s" ] && [ "$(room $A </dev/null)" = "$(room $B </dev/null)" ]' && { ok=1; break; }; echo "step $n tried again: $s / $(room $A </dev/null) / $(room $B </dev/null)" >> out/ui.log; [ "$(room $A </dev/null)" = "$s" ] || break; done
    [ -n "$ok" ] || { bad "step $n of hero $who did nothing: $s / $(room $A </dev/null) / $(room $B </dev/null)"; return; }; done < now.txt; sleep 1; }
L=$(room $A | cut -d' ' -f2); N=$(python3 -c "print([x for x in open('app/src/main/assets/multi.txt',encoding='utf8') if x.startswith('$L|')][0].split('|')[8].count(':'))"); say "LEVEL $L, $N steps"
# Nobody can move the friend's hero: the first step is tried on the wrong phone.
S0=$(room $A); look $A; look $B; python3 steps.py $L > steps.txt; read -r who x0 y0 x1 y1 < steps.txt; adb -s ${D[$((1-who))]} shell input swipe $x0 $y0 $x1 $y1 250; sleep 2; shot ${D[$((1-who))]} 88-two-not-yours
[ "$S0" = "$(room $A)" ] && [ "$S0" = "$(room $B)" ] && say "THE OTHER HERO DOES NOT MOVE" || bad "a phone moved the friend's hero"
if [ $W = quick ]; then
  # Only the written words: once in a burst, to see what Android does with it, then like a finger.
  adb -s $B shell dumpsys gfxinfo $P reset >/dev/null; sleep 4; judge $B "board alone"; tapon $B "Dire un mot"; sleep 3; tapon $B "Écris un message"; sleep 8; adb -s $B shell dumpsys gfxinfo $P reset >/dev/null; adb -s $B logcat -c
  date +%T.%N; adb -s $B shell "time input text Bonjour" 2>&1 | tee -a out/two.log; sleep 8; look $B; say "BURST Bonjour: $(grep -oE '<node [^>]*EditText[^>]*>' ui-$B.xml | grep -o ' text="[^"]*"')"; shot $B 88-burst; judge $B burst
  for k in 1 2 3 4 5 6 7 8; do adb -s $B shell input keyevent 67; done; H=0
else H=$((N/2)); fi
[ $H = 0 ] || play $L 1 $H; shot $A 88-two-half-host; shot $B 88-two-half-guest
[ "$(room $A)" = "$(room $B)" ] && say "SAME BOARD at half: $(room $A)" || bad "half $(room $A) / $(room $B)"
tapon $B "Dire un mot"; sleep 2; shot $B 88-two-words; tapon $B "Attends !"; sleep 1; shot $A 88-two-heard; sleep 5
# Real written words, both ways: typed on one phone, read on the other.
heard() { adb -s $1 logcat -d -s NEXT:I | grep -q "HEARD $2"; }
for w in "$B $A Coucou" "$A $B Pousse"; do set -- $w; tapon $1 "Dire un mot"; sleep 2; type_in $1 "Écris un message" $3 88-two-typing-$1; tapon $1 Envoyer; wait_for 10 "heard $2 $3" && say "WRITTEN AND READ: $3" || bad "$3 was not read"; shot $2 88-two-read-$2
  adb -s $1 shell input keyevent 4; sleep 2; shot $1 88-two-chat-$1; [ $W = quick ] && judge $1 "letter by letter"
  # Back to the board: the keyboard, then the sheet. One step too many asks whether to leave: then we stay.
  for t in 1 2 3 4 5; do look $1; if grep -q "Quitter la partie" ui-$1.xml; then tapon $1 "Continuer à jouer"; sleep 2; elif grep -q "Écris un message\|Messages écrits" ui-$1.xml; then adb -s $1 shell input keyevent 4; sleep 2; else break; fi; done; done; sleep 5
[ $W = quick ] && { adb -s $B emu kill; [ $F = 0 ] && say "WORDS: ALL GOOD"; exit $F; }
# The friend loses the network, then finds it again.
K=$(room $A | cut -d' ' -f4-); adb -s $B shell cmd connectivity airplane-mode enable; wait_for 25 '[ "$(room $B | cut -d" " -f3)" = off ]' && say "CUT SEEN by the friend" || bad "the friend did not see the cut"; wait_for 25 '[ "$(room $A | cut -d" " -f3)" = off ]' && say "CUT SEEN by the host" || bad "the host did not see the cut"
shot $B 89-two-cut-guest; shot $A 89-two-cut-host
adb -s $B shell cmd connectivity airplane-mode disable; wait_for 60 '[ "$(room $B | cut -d" " -f3)" = on ]' && say "BACK" || bad "never came back"; sleep 2
[ "$(room $A)" = "$(room $B)" ] && [ "$(room $A | cut -d' ' -f4-)" = "$K" ] && say "SAME BOARD after the cut" || bad "after the cut $(room $A) / $(room $B)"
play $L $((H+1)) $N; shot $A 89-two-fireworks-host; shot $B 89-two-fireworks-guest; sleep 6; shot $A 89-two-won-host; shot $B 89-two-won-guest
for d in $A $B; do page $d "Suivant" && say "WON on $d"; done
# Both press next together: one new level, the same for both.
PB=$(where $B "Suivant ?!"); PA=$(where $A "Suivant ?!"); adb -s $B shell input tap $PB & adb -s $A shell input tap $PA; sleep 6; shot $A 89-two-next-host; shot $B 89-two-next-guest
[ "$(room $A)" = "$(room $B)" ] && [ "$(room $A | cut -d' ' -f1)" = 1 ] && say "SAME NEW LEVEL: $(room $A)" || bad "next $(room $A) / $(room $B)"
adb -s $A shell input keyevent 4; sleep 2; shot $A 89-two-leave; tapon $A Quitter; sleep 3; shot $B 89-two-left; shot $A 89-two-host-back
if [ $W = near ]; then
  # The changing level: chosen when the friend is here, 90 seconds, then the same other level on both phones.
  adb -s $A logcat -c; adb -s $B logcat -c; start $A "--es lang fr --es theme clay --es name Mina --es look 0,0,0,1,0,11,13,7,0,6,1 --es route room/host/-"; page $A "Ton code"; start $B "--es lang fr --es theme candy --es name Sam --es look 0,3,0,2,0,9,14,11,2,2,0 --es route room/join/10.0.2.2:47620"
  page $A "est là"; shot $A 87-change-choice; tapon $A "Le niveau qui change"; wait_for 30 '[ -n "$(room $A)" ] && [ "$(room $A)" = "$(room $B)" ]' || bad "no changing game"; shot $A 87-change-host; shot $B 87-change-guest; C0=$(room $A); sleep 20; shot $B 87-change-clock
  wait_for 240 '[ "$(room $A | cut -d" " -f1)" = 1 ] && [ "$(room $A)" = "$(room $B)" ]' && say "CHANGED ON BOTH: $C0 / $(room $A)" || bad "the level did not change: $(room $A) / $(room $B)"; shot $A 87-changed-host; shot $B 87-changed-guest; sleep 4; shot $B 87-changed-after
fi
if [ $W = far ]; then
  # Friends: a code, a yes, private messages, and an invitation that opens a game.
  noted() { adb -s $1 logcat -d -s NEXT:I | grep -q "NOTE theirs $2"; }
  for w in "$A clay Mina" "$B candy Sam"; do set -- $w; start $1 "--es lang fr --es theme $2 --es name $3 --es route friends $C"; page $1 "Avant de commencer"; shot $1 80-friends-rules-$3; tapon $1 "D'accord"; page $1 "Pas encore d'amis"; shot $1 80-friends-empty-$3; done
  look $A; K=$(grep -oE 'text="[A-HJ-NP-Z2-9]{4} [A-HJ-NP-Z2-9]{4}"' ui-$A.xml | head -1 | tr -d ' "' | cut -c6-); say "FRIEND CODE $K"
  type_in $B "Code de ton ami" "$K" 81-friends-typing; adb -s $B shell input keyevent 66; page $B "demandé"; shot $B 81-friends-asked
  page $A "veut devenir ton ami"; shot $A 81-friends-wish; tapon $A Accepter; page $A "inviter à jouer"; page $B "inviter à jouer"; shot $A 82-friends-list; shot $B 82-friends-list-b; say "FRIENDS ON BOTH PHONES"
  tapon $A Sam; page $A "Dis bonjour"; shot $A 83-talk-empty; type_in $A "Écris un message" Coucou 83-talk-typing; tapon $A Envoyer; page $B "Nouveau message"; shot $B 83-friends-news; tapon $B Mina; page $B Coucou; type_in $B "Écris un message" Salut 83-talk-b; tapon $B Envoyer; wait_for 10 "noted $A Salut" && noted $B Coucou && say "PRIVATE MESSAGES BOTH WAYS" || bad "private messages"
  adb -s $A shell input keyevent 4; adb -s $B shell input keyevent 4; sleep 2; shot $A 84-talk; tapon $A "Inviter à jouer"; page $A "Ton code"; page $B "invite à jouer"; shot $B 84-talk-invited; tapon $B Rejoindre; page $B "tu y es"; page $A "est là"; shot $A 84-invite-worked && say "THE INVITATION OPENS A GAME"
  start $B "--es lang fr --es theme candy --es name Sam --es route friends $C"; page $B "Mina"; tapon $B Mina; page $B Coucou; tapon $B "Cet ami"; page $B Bloquer; shot $B 84-friendship; tapon $B Bloquer; page $B "ne pourra plus"; shot $B 84-block; tapon $B Oui; page $B "Pas encore d'amis"; start $A "--es lang fr --es theme clay --es name Mina --es route friends $C"; page $A "Pas encore d'amis" && say "BLOCKED: GONE ON BOTH PHONES"
fi
for d in $A $B; do adb -s $d logcat -d -b crash >> out/crash.log; adb -s $d logcat -d | grep -E "FATAL|ANR in $P" >> out/crash.log; adb -s $d logcat -d | grep -o "CUT .*" | sort -u >> out/cut.log; done
if grep -qE "FATAL|ANR in" out/crash.log; then bad "crash"
  # Why it stopped answering: the reason, the load of the machine, and what the thread of the screen was doing.
  for d in $A $B; do adb -s $d logcat -d | grep -A30 "ANR in $P" | cut -c1-240; timeout 20 adb -s $d root; sleep 3; timeout 30 adb -s $d shell "cat /data/anr/anr_*" | grep -A45 '^"main"' | head -140; done > out/anr.txt 2>&1; fi
adb -s $B emu kill; [ $F = 0 ] && say "TWO PHONES: ALL GOOD"; exit $F
