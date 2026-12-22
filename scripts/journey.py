"""Writes the order of the journey (app/src/main/assets/journey.txt), or checks it with `check`.
One line is one level: the id of a puzzle, then "duo" when it is made for two. Lines can be moved by hand."""
import math, random, sys
F = 'app/src/main/assets/journey.txt'; N = 1000; PER = 13
if 'check' in sys.argv:
    ids = {l.split('|')[0] for l in open('app/src/main/assets/levels.txt', encoding='utf8')}
    trip = [l.split() for l in open(F, encoding='utf8') if l.strip()]
    bad = [t for t in trip if t[0] not in ids]; twice = len(trip) - len({t[0] for t in trip})
    near = sum(a[0].split('-')[0] == b[0].split('-')[0] for a, b in zip(trip, trip[1:]))
    print(len(trip), 'levels in the journey,', len(bad), 'unknown,', twice, 'twice,', near, 'same kind in a row,', sum(len(t) > 1 for t in trip), 'for two')
    sys.exit(bool(bad or twice or len(trip) < N))
R = random.Random(2026)
# Every new kind of puzzle arrives as a surprise; the last one at level 57.
arrive = ['twins', 'tilt', 'pour', 'slide', 'maze', 'pulse', 'spot', 'flow', 'fit', 'echo', 'thread', 'prism', 'hide', 'clock', 'vault', 'balance']
since = {k: 1 + 4 * i if i else 1 for i, k in enumerate(arrive)}; since.update(tilt=2, pour=3, slide=4, maze=10, echo=15)
# It gets harder in waves: a rise, a boss for two at every tenth level, then a rest.
hard = lambda n: n / N * 5 + (n % 10 or 10) * .09 + (.35 if n % 10 == 0 else 0) + R.random() * .35 - (.5 if n % 10 in (1, 2) else 0)
order = sorted(range(1, N + 1), key=hard); want = {n: 1 + i * 5 // N for i, n in enumerate(order)}
left = {(k, d): list(range(1, PER + 1)) for k in arrive for d in range(1, 6)}
two = ['vault', 'balance', 'hide', 'spot', 'echo', 'thread', 'clock', 'slide', 'fit', 'pour']
out = []; past = []
for n in range(1, N + 1):
    boss = n % 10 == 0; duo = n % 5 == 0
    pools = [['maze'], ['twins'], two] if boss else [two, arrive] if duo else [[k for k in arrive if k != 'maze'], arrive]
    pick = None
    for d in sorted(range(1, 6), key=lambda d: (abs(d - want[n]), d)):
        for pool in pools:
            for gap in (5, 3, 1):
                c = [k for k in pool if since[k] <= n and left[k, d] and k not in past[-gap:]]
                if c: pick = (max(c, key=lambda k: (since[k] == n, len(left[k, d]) + R.random() * 3)), d); break
            if pick: break
        if pick: break
    k, d = pick; out.append(f'{k}-{d}-{left[k, d].pop(0)}' + (' duo' if duo else '')); past.append(k)
# The very last level is a great maze for two, taken from an earlier boss.
kind = lambda i: out[i].split('-')[0]
if kind(N - 1) != 'maze':
    i = max(i for i in range(9, N - 1, 10) if out[i].startswith('maze-5') and kind(N - 1) not in (kind(i - 1), kind(i + 1))); out[i], out[-1] = out[-1], out[i]
open(F, 'w', encoding='utf8', newline='\n').write('\n'.join(out) + '\n')
from collections import Counter
print(out[:20]); print([sum(int(x.split('-')[1]) for x in out[i:i + 100]) / 100 for i in range(0, N, 100)]); print(Counter(x.split('-')[0] for x in out))
print('boss:', Counter(x.split('-')[0] for x in out[9::10]))
