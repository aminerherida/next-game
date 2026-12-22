"""Writes the two solo roads (adventure.txt with Huh and Aha, mix.txt with all the other games), or checks them with `check`.
journey.txt is the old single road: the app still reads it once, to move the stars of old players."""
import random, sys
from collections import Counter
A = 'app/src/main/assets/'; read = lambda f: [l.split()[0] for l in open(A + f, encoding='utf8') if l.strip()]
ids = [l.split('|')[0] for l in open(A + 'levels.txt', encoding='utf8') if l.strip()]; kind = lambda s: s.split('-')[0]; HEROES = ('team', 'twins', 'maze')
cell = Counter(i.rsplit('-', 1)[0] for i in ids); rate = {i: int(i.split('-')[1]) + (int(i.split('-')[2]) - 1) / cell[i.rsplit('-', 1)[0]] for i in ids}
def check():
    bad = 0
    for f, ok in (('adventure.txt', lambda k: k in HEROES), ('mix.txt', lambda k: k not in HEROES)):
        t = read(f); wrong = [i for i in t if i not in rate or not ok(kind(i))]; twice = len(t) - len(set(t)); near = sum(kind(a) == kind(b) for a, b in zip(t, t[1:])); n = len(t)
        print(f, n, 'levels,', len(wrong), 'wrong,', twice, 'twice,', near, 'same game in a row, difficulty', ' '.join(f'{sum(rate[i] for i in t[a:a + n // 10]) / (n // 10):.1f}' for a in range(0, n - n // 10 + 1, n // 10)), dict(Counter(map(kind, t))))
        bad += len(wrong) + twice + (near if f == 'mix.txt' else 0) + (n < 500)
    sys.exit(bool(bad))
if 'check' in sys.argv: check()
old = [l.split() for l in open(A + 'journey.txt', encoding='utf8') if l.strip()]; R = random.Random(7)
mix = [t[0] for t in old if len(t) == 1]
# Only a few very easy levels, one new idea after the other; then it climbs and never falls back.
easy = [i for i in ids if i.startswith('team-1-')][::4]; easy[1:1] = ['twins-1-1']; easy[5:5] = ['maze-1-1']; easy[8:8] = ['twins-1-3']
rest = sorted((i for i in ids if kind(i) in HEROES and rate[i] >= 2), key=lambda i: rate[i] + R.random() * .3)
for i in range(1, len(mix) - 1):
    if kind(mix[i]) == kind(mix[i - 1]):
        j = next((j for j in range(i + 1, len(mix) - 1) if kind(mix[j]) not in (kind(mix[i - 1]), kind(mix[i + 1])) and kind(mix[i]) not in (kind(mix[j - 1]), kind(mix[j + 1]))), None)
        if j: mix[i], mix[j] = mix[j], mix[i]
for f, t in (('adventure.txt', easy + rest), ('mix.txt', mix)): open(A + f, 'w', encoding='utf8', newline='\n').write('\n'.join(t) + '\n')
check()
