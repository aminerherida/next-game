"""Writes the order of the journey (app/src/main/assets/journey.txt), or checks it with `check`.
One line is one level: the id of a puzzle, then "duo" when it is made for two. Lines can be moved by hand."""
import random, sys
from collections import Counter, defaultdict
F = 'app/src/main/assets/journey.txt'; L = 'app/src/main/assets/levels.txt'; N = 1000
ids = [l.split('|')[0] for l in open(L, encoding='utf8') if l.strip()]
kind = lambda s: s.split('-')[0]
cell = Counter(i.rsplit('-', 1)[0] for i in ids)
# 2.5 is the middle of difficulty 2, counted inside its own game.
rate = {i: int(i.split('-')[1]) + (int(i.split('-')[2]) - 1) / cell[i.rsplit('-', 1)[0]] for i in ids}
def check():
    trip = [l.split() for l in open(F, encoding='utf8') if l.strip()]; have = set(ids)
    bad = [t for t in trip if t[0] not in have]; twice = len(trip) - len({t[0] for t in trip}); near = sum(kind(a[0]) == kind(b[0]) for a, b in zip(trip, trip[1:]))
    print(len(trip), 'levels in the journey,', len(bad), 'unknown,', twice, 'twice,', near, 'same kind in a row,', sum(len(t) > 1 for t in trip), 'for two')
    r = [rate.get(t[0], 0) for t in trip]; cut = [0, 10, 20, 40, 70, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000]
    print('difficulty:', ' '.join(f'{a + 1}-{b}:{sum(r[a:b]) / (b - a):.1f}' for a, b in zip(cut, cut[1:])))
    print(dict(Counter(kind(t[0]) for t in trip)))
    sys.exit(bool(bad or twice or near or len(trip) < N))
if 'check' in sys.argv: check()
R = random.Random(2026)
# One new rule at a time, further and further apart. The weaker games (spot, echo, clock, balance) are left out.
since = dict(tilt=1, pour=2, slide=3, team=4, pulse=6, twins=7, flow=9, prism=12, thread=16, maze=20, fit=25, hide=33, vault=43)
curve = [(1, 1.0), (8, 1.9), (40, 3.0), (170, 4.0), (520, 5.0), (N, 6.0)]
def goal(n):
    for (a, x), (b, y) in zip(curve, curve[1:]):
        if n <= b: return x + (y - x) * (n - a) / (b - a) + (.3 if n % 10 == 0 else -.25 if n % 10 in (1, 2) and n > 10 else 0)
left = defaultdict(list)
for i in sorted(ids, key=rate.get): left[kind(i)].append(i)
size = {k: len(v) for k, v in left.items()}; used = Counter(); out = []; past = []
for n in range(1, N + 1):
    duo = n % 10 in (4, 7, 0) and any(left[k] and since[k] <= n for k in ('team', 'twins', 'maze')); two = ['team', 'team', 'team', 'twins', 'maze']; best = None
    for gap in ((1, 0) if duo else (4, 2, 1)):
        for k in sorted(set(two)) if duo else [k for k in since if k not in two]:
            if since[k] > n or not left[k] or k in past[-gap:] and gap: continue
            # The first levels of a game teach it, whatever the number of the level.
            want = min(goal(n), 1 + used[k] * (.3 if k == 'team' else .45)); i = min(left[k], key=lambda i: abs(rate[i] - want))
            cost = abs(rate[i] - want) * 3 + (1 - len(left[k]) / size[k]) * 6 + R.random() * .5 - (9 if since[k] == n else 0) - (1.5 if duo and k == 'team' else 0)
            if best is None or cost < best[0]: best = (cost, i)
        if best: break
    i = best[1]; k = kind(i); left[k].remove(i); used[k] += 1; past.append(k); out.append(i + (' duo' if duo else ''))
open(F, 'w', encoding='utf8', newline='\n').write('\n'.join(out) + '\n')
print(out[:30]); check()
