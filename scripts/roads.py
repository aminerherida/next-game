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
R = random.Random(7)
# A road starts with a few levels that teach, already with something to think about; then it climbs and never falls back.
easy = ['team-1-10', 'twins-1-4', 'team-1-20', 'team-1-30', 'team-1-40']
rest = sorted((i for i in ids if kind(i) in HEROES and rate[i] >= 2), key=lambda i: rate[i] + R.random() * .3)
GAMES = ['tilt', 'slide', 'pour', 'flow', 'prism', 'thread', 'fit']  # The weaker games (spot, echo, clock, balance, vault) stay out.
mix = [k + '-1-4' for k in GAMES]; left = sorted((i for i in ids if kind(i) in GAMES and rate[i] >= 2), key=lambda i: rate[i] + R.random() * .2)
while left: # The easiest one left whose game was not played just before.
    i = next((i for i in left if kind(i) not in [kind(m) for m in mix[-3:]]), None) or next((i for i in left if kind(i) != kind(mix[-1])), None)
    if not i: break
    left.remove(i); mix.append(i)
for f, t in (('adventure.txt', easy + rest), ('mix.txt', mix)): open(A + f, 'w', encoding='utf8', newline='\n').write('\n'.join(t) + '\n')
check()
