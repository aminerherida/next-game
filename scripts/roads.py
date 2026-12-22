"""Writes the solo roads: adventure.txt (Huh and Aha), mix.txt (all the other games). `check` only looks at them.
A road comes in waves: it climbs, then a level that makes one doubt, then one to breathe. How hard a level is was measured, not guessed:
content/effort.txt (teamwork, scripts/team/hard.js) and content/luck.txt (other games, `luck` of the content module)."""
import math, sys
from collections import Counter
A = 'app/src/main/assets/'; read = lambda f: [l.split()[0] for l in open(A + f, encoding='utf8') if l.strip()]
rows = {l.split('|')[0]: l.rstrip('\n').split('|') for l in open(A + 'levels.txt', encoding='utf8') if l.strip()}; kind = lambda s: s.split('-')[0]; HEROES = ('team', 'twins', 'maze'); GAMES = ('tilt', 'slide', 'pour', 'flow', 'prism', 'thread', 'fit')
hard = {}; steps = {}
for l in open('content/effort.txt'): i, e, m, _ = l.split(); hard[i] = float(e); steps[i] = int(m)
luck = {i: int(n) for i, n in (l.split() for l in open('content/luck.txt'))}; own = {}
# Games are not alike: a level of the mix is placed by its rank inside its own game, 0 the easiest and 1 the hardest.
for k in GAMES:
    c = [i for i in rows if kind(i) == k]; n = len(c); c.sort(key=lambda i: (luck.get(i, 0) if k in ('tilt', 'slide', 'pour', 'prism', 'fit') else 0, int(i.split('-')[1]), int(i.split('-')[2])))
    for a, i in enumerate(c): own[i] = a / (n - 1)
WAVE = (0, .15, -.1, .55, -.5, .1, .3)  # the fourth of seven is the one that hurts, the fifth lets one breathe
def climb(n, pts):
    for (a, p), (b, q) in zip(pts, pts[1:]):
        if n <= b: return p + (q - p) * (n - a) / (b - a)
    return pts[-1][1]
def parts(i): g = [int(a) for a in rows[i][6].split(',')]; return {'door' for a in g if 20 <= a < 30} | {'crack' for a in g if a == 6} | {'hole' for a in g if a == 7} | {'pass' for a in g if a in (4, 5)} | {'arrow' for a in g if a >= 30} | ({'crate'} if kind(i) == 'team' and rows[i][7].count(',') > 1 else set())
def check():
    bad = 0
    for f, ok, of in (('adventure.txt', HEROES, hard), ('mix.txt', GAMES, own)):
        t = read(f); wrong = [i for i in t if i not in of or kind(i) not in ok]; twice = len(t) - len(set(t)); near = sum(kind(a) == kind(b) for a, b in zip(t, t[1:])); n = len(t); v = [of.get(i, 0) for i in t]; up = [sum(v[a:a + n // 10]) / (n // 10) for a in range(0, n - n // 10 + 1, n // 10)]
        print(f, n, 'levels,', len(wrong), 'wrong,', twice, 'twice,', near, 'same game in a row, how hard', ' '.join(f'{x:.2f}' for x in up), '| first 24:', ' '.join(f'{x:.1f}' for x in v[:24]), dict(Counter(map(kind, t))))
        bad += len(wrong) + twice + (near if f == 'mix.txt' else 0) + (n < 500) + sum(b < a - .12 for a, b in zip(up, up[1:]))
    t = read('adventure.txt'); print('levels luck alone would win quickly after the first four:', sum(hard[i] < 2 for i in t[4:])); bad += any(hard[i] < 2 for i in t[4:])
    sys.exit(bool(bad))
if 'check' in sys.argv: check()
# Adventure. The first hundred are chosen one by one: short, and never more than one new thing at a time.
left = {i for i in rows if kind(i) in HEROES and i in hard and hard[i] >= 1.6}; road = []; known = {'crate', 'door'}
def early(n): return climb(n, [(1, 14), (4, 18), (16, 22), (60, 30), (100, 40)])
for n in range(1, 101):
    want = climb(n, [(1, 1.7), (3, 2.1), (8, 2.5), (16, 2.8), (40, 3.2), (100, 3.6)]) + WAVE[(n - 1) % 7] * (n > 3)
    def cost(i):
        new = parts(i) - known
        return abs(hard[i] - want) + max(0, steps[i] - early(n)) * .15 + (9 if len(new) > (n % 3 == 0) and n < 40 else 0) + (9 if n < 3 and kind(i) != 'team' or n == 1 and 'crate' not in parts(i) else 0) + (.35 if kind(i) != 'team' and any(kind(r) == kind(i) for r in road[-6:]) else 0) + (9 if n > 4 and hard[i] < 2.05 else 0) - (1.5 if n == 9 and new == {'arrow'} else 0) - (.12 if n > 9 and 'arrow' in parts(i) and 'arrow' not in parts(road[-1]) else 0), i
    i = min(left, key=cost); left.remove(i); road.append(i); known |= parts(i)
# Then everything that is left and not too easy, from the easiest to the hardest: some come earlier than their turn, some later.
def waves(t, far): return [i for _, i in sorted((k - WAVE[k % 7] * far, i) for k, i in enumerate(t))]
road += waves(sorted((i for i in left if hard[i] >= 3), key=lambda i: (hard[i], i)), 60)
# Mix: one first level of every game, already past the simplest ones; then waves, never the same game as just before.
free = {i for i in rows if kind(i) in GAMES and own[i] > .06 and not (kind(i) in ('prism', 'tilt') and luck[i] < {'prism': 60, 'tilt': 150}[kind(i)])}; mix = []
for n in range(1, 61):
    want = .1 if n <= 7 else climb(n, [(8, .2), (16, .33), (60, .36)]) + WAVE[(n - 1) % 7] * .4; near = {kind(m) for m in mix[-6 if n <= 7 else -2:]}
    i = min((i for i in free if kind(i) not in near), key=lambda i: (abs(own[i] - want), i)); free.remove(i); mix.append(i)
line = waves(sorted((i for i in free if own[i] > .3), key=lambda i: (own[i], i)), 60)
while line:
    i = next((i for i in line if kind(i) not in {kind(m) for m in mix[-2:]}), None)
    if not i: break
    line.remove(i); mix.append(i)
for f, t in (('adventure.txt', road), ('mix.txt', mix)): open(A + f, 'w', encoding='utf8', newline='\n').write('\n'.join(t) + '\n')
check()
