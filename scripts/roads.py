"""Writes the solo roads: adventure.txt (Huh and Aha), mix.txt (all the other games). `check` only looks at them.
The adventure goes by chapters: every new thing is taught alone and simple, then blended with the older ones, and every ten levels have two very hard ones and two or three to breathe.
The mix comes in waves of ten in the same spirit. How hard a level is was measured, not guessed:
content/effort.txt (teamwork, scripts/team/hard.js) and content/luck.txt (other games, `luck` of the content module)."""
import math, sys
from collections import Counter
A = 'app/src/main/assets/'; read = lambda f: [l.split()[0] for l in open(A + f, encoding='utf8') if l.strip()]
rows = {l.split('|')[0]: l.rstrip('\n').split('|') for l in open(A + 'levels.txt', encoding='utf8') if l.strip()}; kind = lambda s: s.split('-')[0]; HEROES = ('team', 'twins', 'maze'); GAMES = ('tilt', 'slide', 'pour', 'flow', 'prism', 'thread', 'fit')
hard = {}; steps = {}; turns = {}; trap = {}
for l in open('content/effort.txt'): i, e, m, t, *d = l.split(); hard[i] = float(e); steps[i] = int(m); turns[i] = int(t); trap[i] = float(d[0]) if d and float(d[0]) >= 0 else .4  # -1: too big to count
luck = {i: int(n) for i, n in (l.split() for l in open('content/luck.txt'))}; own = {}
# Games are not alike: a level of the mix is placed by its rank inside its own game, 0 the easiest and 1 the hardest.
for k in GAMES:
    c = [i for i in rows if kind(i) == k]; n = len(c); c.sort(key=lambda i: (luck.get(i, 0) if k in ('tilt', 'slide', 'pour', 'prism', 'fit') else 0, int(i.split('-')[1]), int(i.split('-')[2])))
    for a, i in enumerate(c): own[i] = a / (n - 1)
WAVE = (0, .15, -.45, .1, .55, -.4, .1, .3, -.3, .6)  # ten levels: two that hurt, three to breathe
def climb(n, pts):
    for (a, p), (b, q) in zip(pts, pts[1:]):
        if n <= b: return p + (q - p) * (n - a) / (b - a)
    return pts[-1][1]
def parts(i):
    g = [int(a) for a in rows[i][6].split(',')]; tests = {'door': range(20, 30), 'two': range(21, 30), 'crack': (6,), 'hole': (7,), 'pass': (4, 5), 'arrow': range(30, 34), 'ice': (8,), 'portal': (9,)}
    return frozenset({k for k, v in tests.items() if any(a in v for a in g)} | ({'crate'} if kind(i) == 'team' and rows[i][7].count(',') > 1 else set()))
# What is new, and how many levels later the next new thing comes: quickly at first, then after longer and longer stretches of blends.
NEW = [('door', 1), ('crate', 3), ('hole', 8), ('arrow', 8), ('portal', 10), ('', 15), ('ice', 10), ('', 22), ('crack', 10), ('', 22), ('pass', 10), ('', 34), ('two', 10)]
DOORS = 3  # at the beginning, never more levels with a door in a row: the same red door nineteen times felt like the same level nineteen times
BLEND = ('e', 'm', 'h', 'm', 'v', 'e', 'm', 'h', 'm', 'v')  # rest, medium, hard, medium, summit
EASY = 2.75  # below this one can breathe
def hides(i):
    """A hero who starts just below a home stands in front of it."""
    w = int(rows[i][4]); g = [int(a) for a in rows[i][6].split(',')]; return any(s >= w and g[s - w] in (2, 3) for s in map(int, rows[i][7].split(',')[:2]))
def check():
    bad = 0
    for f, ok, of in (('adventure.txt', HEROES, hard), ('mix.txt', GAMES, own)):
        t = read(f); wrong = [i for i in t if i not in of or kind(i) not in ok]; twice = len(t) - len(set(t)); near = sum(kind(a) == kind(b) for a, b in zip(t, t[1:])); n = len(t); v = [of.get(i, 0) for i in t]; up = [sum(v[a:a + n // 10]) / (n // 10) for a in range(0, n - n // 10 + 1, n // 10)]
        print(f, n, 'levels,', len(wrong), 'wrong,', twice, 'twice,', near, 'same game in a row, how hard', ' '.join(f'{x:.2f}' for x in up), '| first 24:', ' '.join(f'{x:.1f}' for x in v[:24]), dict(Counter(map(kind, t))))
        bad += len(wrong) + twice + (near if f == 'mix.txt' else 0) + (n < 500) + sum(b < a - .12 for a, b in zip(up, up[1:]))
    t = read('adventure.txt'); known = set(); n = 0
    for new, size in NEW: # Nothing shows up before its lesson, and its first two levels are simple and free of the other special things.
        known |= {new} - {''}; part = t[n:n + size]; n += size
        early = [i for i in part if parts(i) - known]; first = [i for i in part[:2] if new and (hard[i] > 2.7 or new not in parts(i) or parts(i) - {new, 'door', 'crate'})]; calm = sum(hard[i] < EASY + .3 for i in part)
        print(f'{new or "blend":7}', ' '.join(f'{hard[i]:.1f}' for i in part), '| too early', early, '| not simple', first); bad += len(early) + len(first) + (size >= 8 and calm < 2)
    row = most = 0
    for i in t[:40]: row = row + 1 if 'door' in parts(i) else 0; most = max(most, row)
    under = [a + 1 for a, i in enumerate(t[:30]) if hides(i)]; print('doors in a row in the first 40:', most, '; heroes that start in front of a home:', under); bad += most > DOORS + 2  # the very first five are the lessons of the door and the crate
    tens = [t[a:a + 10] for a in range(n, len(t) - 9, 10)]; calm = [sum(hard[i] < 3.5 for i in c) for c in tens]; same = sum(parts(a) == parts(b) for a, b in zip(t[n:], t[n + 1:])); print('after the lessons:', len(tens), 'tens, easy ones in each:', min(calm), 'to', max(calm), '; same blend twice in a row:', same, dict(Counter('+'.join(sorted(parts(i) - {'door', 'crate'})) for i in t[n:]).most_common(12))); bad += min(calm) < 2
    late = [i for i in t[200:] if hard[i] < 2.4]; top = [steps[i] for a in range(200, len(t)) for i in [t[a]] if hard[i] > 4.3]; print('too easy after 200:', len(late), '; summits after 200:', len(top), 'steps', min(top), 'to', max(top), 'mean', sum(top) // len(top)); bad += len(late)
    kinds = {k: [i for a, i in enumerate(t[163:]) if BLEND[a % 10] == k] for k in 'emhv'}; print('in the blends:', '; '.join(f'{k} {sum(steps[i] for i in c) / len(c):.0f} steps {sum(trap[i] for i in c) / len(c):.0%} dead ends' for k, c in kinds.items()))
    outdone = sum(max(steps[i] for a, i in enumerate(t[b:b + 10]) if BLEND[a] != 'v') >= max(steps[t[b + 4]], steps[t[b + 9]]) for b in range(163, len(t) - 9, 10)); print('rests without a trap', sum(trap[i] < .1 for i in kinds['e']), '; rests under 12 steps', sum(steps[i] < 12 for i in kinds['e']), '; tens whose summit is not the longest', outdone)
    sys.exit(bool(bad))
if 'check' in sys.argv: check()
# Adventure.
left = {i for i in rows if kind(i) in HEROES and i in hard}; road = []; known = set()
P = {i: parts(i) for i in left}; SPECIAL = {'arrow', 'hole', 'portal', 'ice', 'crack', 'pass', 'two'}
def longest(n): return climb(n, [(1, 16), (4, 26), (14, 32), (44, 36), (100, 38), (200, 48)])
def shape(i, n, calm, summit=False, mark=''):
    """What the judges asked for: traps that grow with the road (almost none in a level to breathe), no level too short for its place, and both heroes always busy."""
    if n < 3 or kind(i) != 'team': return 0
    few = climb(n, [(43, 0), (44, .15), (150, .18)]) if calm else climb(n, [(4, 0), (7, .12), (14, .2), (26, .24), (41, .28), (61, .33)]); many = min(climb(n, [(3, .2), (6, .4), (15, .5), (60, .65)]), .3 if calm else 1); d = trap[i]; soft = calm and n > 43
    if mark == 'm': many = min(many, .48)  # a medium one never bites harder than the hard one of its ten
    if mark == 'h': few = max(few, .42)
    return (max(0, few - d) * (4 if soft else 3 if P[i] & {'crate', 'crack'} else 1.2) + max(0, d - many) * 3 + max(0, (4 if n > 8 else 3) - turns[i]) * .6
        + max(0, climb(n, [(3, 10), (6, 13), (14, 15), (26, 16), (41, 17), (61, 18)]) * (.65 if calm else 1) - steps[i]) * .12
        + (max(0, climb(n, [(44, 10), (150, 14), (400, 16)]) - steps[i]) * .16 if soft else 0) + (max(0, hard[i] - climb(n, [(4, 3.3), (13, 3.7), (43, 4.2)])) * 4 if n < 44 else 0)
        # A summit is long: one thinks, tries again, and is proud. No other level of its ten is longer.
        + (max(0, steps[i] - climb(n, [(44, 24), (100, 27), (200, 30), (500, 32)])) * .15 if n > 43 and not summit else 0)
        + (max(0, climb(n, [(44, 26), (100, 30), (200, 33), (500, 36)]) - steps[i]) * .12 + max(0, 6 - turns[i]) * .3 if summit else 0))
def take(want, ok, n, fresh=None, rich=False, calm=False, mark=''):
    summit = mark == 'v'; last = [P[r] & SPECIAL for r in road[-4:]]
    def cost(i):
        s = P[i] & SPECIAL; c = abs(hard[i] - want) * (2.6 if calm else 1) + max(0, steps[i] - longest(n)) * .12 + (.3 if kind(i) != 'team' and n > 3 else 0) + shape(i, n, calm or bool(fresh), summit, mark) + (2 if n <= 30 and hides(i) else 0)
        if rich and len(s) < 2: c += .7  # a blend is made of several things
        for k, q in enumerate(reversed(last)): c += (.6, .3, .15, .1)[k] * (len(s & q) / len(s | q) if s | q else 1) if not fresh else 0
        return c, i
    can = [i for i in left if ok(P[i], kind(i))]
    if not can: return None
    i = min(can, key=cost); return i if len(road) < 200 or cost(i)[0] < 2.2 else None
def put(i):
    if not i: sys.exit(f'nothing left for level {len(road) + 1}, new thing: {new or "blend"}')
    left.remove(i); road.append(i)
# Ten levels of a chapter: (how hard, how many older special things may join).
CHAPTER = [(2.3, 0), (2.6, 0), (3.0, 0), (3.3, 0), (3.6, 1), (2.8, 1), (3.5, 1), (3.8, 1), (2.9, 1), (4.0, 2)]
# Further on people know how to play: one gentle look at the new thing, and it bites from the third level on.
LATER = [(2.3, 0), (2.5, 0), (3.2, 0), (3.5, 1), (3.8, 1), (2.8, 1), (3.6, 1), (3.9, 1), (2.9, 1), (4.2, 2)]
# Two summits in every ten, and after each one a level to breathe, that still asks for a little thought: the further on, the less it is given away.
start = 0
def level(k, n): b = climb(n, [(44, 3.6), (100, 3.8), (200, 4.0), (500, 4.6), (900, 5.0)]); return {'e': min(b - .9, climb(n, [(44, 2.7), (150, 2.9), (400, 3.0), (900, 3.15)])), 'm': b - .5, 'h': b, 'v': b + .7}[k]
stage = 0
for new, size in NEW:
    known |= {new} - {''}
    for a in range(size):
        n = len(road) + 1; row = next((k for k, r in enumerate(reversed(road)) if 'door' not in P[r]), len(road))
        if new == 'door': i = take(1.7, lambda p, k: k == 'twins' and p == {'door'}, n, True)
        elif new == 'crate': i = take((1.8, 2.5, 3.0)[a], lambda p, k: p - {'door'} == {'crate'} if k == 'team' else False, n, True)
        elif n <= 40 and a > 1 and (row >= DOORS or row and a == size - 1): # A level without any door, whatever else it is made of.
            i = take(min(CHAPTER[a % 10][0], 3.8), lambda p, k: k == 'team' and 'door' not in p and p <= known, n, True, calm=a in (5, 8))
        elif new:
            late = stage > 3; w, more = (LATER if late else CHAPTER)[a]; w = min(w, 3.8) if n <= 25 else w; alone = new in ('arrow', 'portal', 'crack', 'pass')
            i = take(w + (.12 * stage if a > 3 and a not in (5, 8) else 0), lambda p, k: k == 'team' and new in p and p <= known and ('crate' in p) == (not alone or a > 1) and len(p & SPECIAL) - 1 <= more and (a not in (6, 7) or len(p & SPECIAL) > 1 or len(known & SPECIAL) == 1), n, a < (2 if late else 4), calm=a in (5, 8))
        else: i = take(level(BLEND[a % 10], n), lambda p, k: p <= known and (k != 'team' or p & SPECIAL), n, rich=BLEND[a % 10] != 'e', calm=BLEND[a % 10] == 'e', mark=BLEND[a % 10])
        put(i)
    stage += bool(new)
while len(road) < 1013: # Everything is known now: blends for ever, never the same one twice in a row while there is a choice.
    n = len(road) + 1; i = take(level(BLEND[(n - 1 - 163) % 10], n), lambda p, k: k != 'team' or p & SPECIAL, n, rich=BLEND[(n - 1 - 163) % 10] != 'e', calm=BLEND[(n - 1 - 163) % 10] == 'e', mark=BLEND[(n - 1 - 163) % 10])
    if not i: break
    put(i)
road = road[:3 + (len(road) - 3) // 10 * 10]
def waves(t, far): return [i for _, i in sorted((k - WAVE[k % 10] * far, i) for k, i in enumerate(t))]
# Mix: one first level of every game, already past the simplest ones; then waves, never the same game as just before.
free = {i for i in rows if kind(i) in GAMES and own[i] > .06 and not (kind(i) in ('prism', 'tilt') and luck[i] < {'prism': 60, 'tilt': 150}[kind(i)])}; mix = []
for n in range(1, 61):
    want = .1 if n <= 7 else climb(n, [(8, .2), (16, .33), (60, .36)]) + WAVE[(n - 1) % 10] * .4; near = {kind(m) for m in mix[-6 if n <= 7 else -2:]}
    i = min((i for i in free if kind(i) not in near), key=lambda i: (abs(own[i] - want), i)); free.remove(i); mix.append(i)
line = waves(sorted((i for i in free if own[i] > .3), key=lambda i: (own[i], i)), 60)
while line:
    i = next((i for i in line if kind(i) not in {kind(m) for m in mix[-2:]}), None)
    if not i: break
    line.remove(i); mix.append(i)
for f, t in (('adventure.txt', road), ('mix.txt', mix)): open(A + f, 'w', encoding='utf8', newline='\n').write('\n'.join(t) + '\n')
if 'trim' in sys.argv: # Teamwork levels that found no place on the road do not travel with the game.
    for f, cut in ((A + 'levels.txt', '|'), ('content/team.txt', '|'), ('content/effort.txt', ' ')):
        t = [l for l in open(f, encoding='utf8') if not l.startswith('team-') or l.split(cut)[0] in road]; open(f, 'w', encoding='utf8', newline='\n').write(''.join(t))
check()
