"""Solves teamwork boards from nothing but the board, with rules written a second time, apart from the game.
python scripts/team_audit.py           : every teamwork level that has a road; prints those with no answer.
python scripts/team_audit.py <id> show : one level, move by move."""
import sys
D = [(0, -1), (1, 0), (0, 1), (-1, 0)]; N = ['haut', 'droite', 'bas', 'gauche']
def step(w, h, g, s, who, d):
    at, box, thin, hole = s; a = at[who]; x, y = a % w + D[d][0], a // w + D[d][1]
    if not (0 <= x < w and 0 <= y < h): return None
    t = y * w + x; o = at[1 - who]
    def opened(c, skip): return any(g[q] == 10 + c for z, q in enumerate((at[0], at[1])) if z != who) or any(g[b] == 10 + c for b in box if b != skip)
    if g[t] == 30 + (d + 2) % 4 or g[a] == 30 + (d + 2) % 4: return None
    if t == o or g[t] == 1 or g[t] == 5 - who or t in hole: return None
    if 20 <= g[t] < 30 and t not in box and not opened(g[t] - 20, None): return None
    if t in box:
        X, Y = x + D[d][0], y + D[d][1]
        if not (0 <= X < w and 0 <= Y < h) or t in thin: return None
        u = Y * w + X
        if u in box or u == o or 1 <= g[u] <= 5 or g[u] == 9 or g[u] == 30 + (d + 2) % 4 or 20 <= g[u] < 30 and not opened(g[u] - 20, t): return None
        while g[u] == 8:
            X, Y = u % w + D[d][0], u // w + D[d][1]; v = Y * w + X
            if not (0 <= X < w and 0 <= Y < h) or v in box or v in at or 1 <= g[v] <= 5 or g[v] == 9 or g[v] == 30 + (d + 2) % 4 or 20 <= g[v] < 30 and not opened(g[v] - 20, t): break
            u = v
        box = box - {t}
        if u in hole: hole = hole - {u}
        else: box = box | {u}
    if a in thin: thin = thin - {a}; hole = hole | {a}
    if g[t] == 9:
        t = [c for c in range(w * h) if g[c] == 9 and c != t][0]
        if t == o: return None
    return ((t, o) if who == 0 else (o, t), box, thin, hole)
def start(w, h, g, x): return (x[0], x[1]), frozenset(x[2:]), frozenset(i for i, v in enumerate(g) if v == 6), frozenset(i for i, v in enumerate(g) if v == 7)
def solve(w, h, g, s, most=3000000):
    seen = {s: None}; line = [s]; i = 0
    while i < len(line):
        c = line[i]; i += 1
        if g[c[0][0]] == 2 and g[c[0][1]] == 3:
            way = []
            while seen[c]: c, m = seen[c]; way.append(m)
            return way[::-1], len(line)
        for who in (0, 1):
            for d in range(4):
                n = step(w, h, g, c, who, d)
                if n and n not in seen: seen[n] = (c, (who, d)); line.append(n)
        if len(line) > most: return 'too big', len(line)
    return None, len(line)
def rows(f):
    for l in open('app/src/main/assets/' + f, encoding='utf8'):
        i, k, d, t, w, h, g, x, m = l.rstrip('\n').split('|')
        if k == 'TEAM': yield i, int(w), int(h), [int(a) for a in g.split(',')], [int(a) for a in x.split(',')]
def draw(w, h, g, s):
    for y in range(h):
        r = ''
        for c in range(y * w, y * w + w):
            v = g[c]; r += ' ' + ('?' if c == s[0][0] else '!' if c == s[0][1] else 'C' if c in s[1] else '#' if v == 1 else 'q' if v == 2 else 'e' if v == 3 else 'x' if v in (4, 5) else '=' if v == 8 else '@' if v == 9 else '~' if c in s[2] else 'O' if c in s[3] else 'abcd'[v - 10] if 10 <= v < 20 else '^>v<'[v - 30] if v >= 30 else 'ABCD'[v - 20] if v >= 20 else '.')
        print(r)
def one(q):
    way, _ = solve(*q[1:4], start(*q[1:])); return None if way and way != 'too big' else (q[0], way or 'none')
if __name__ == '__main__':
    if len(sys.argv) > 2:
        for i, w, h, g, x in rows('levels.txt'):
            if i == sys.argv[1]:
                s = start(w, h, g, x); draw(w, h, g, s); way, n = solve(w, h, g, s); print(n, 'boards', way and len(way), 'moves')
                for who, d in way or []:
                    b = s[1]; s = step(w, h, g, s, who, d); print('?!'[who], N[d], '(pousse la caisse)' if s[1] != b else '')
                draw(w, h, g, s)
        sys.exit()
    from multiprocessing import Pool
    todo = [(i, w, h, g, x) for f in ('levels.txt', 'multi.txt') for i, w, h, g, x in rows(f)]
    with Pool(3) as p: bad = [r for r in p.imap_unordered(one, todo, 20) if r]
    print(len(todo), 'teamwork levels solved again from the bare board; without answer:', bad); sys.exit(bool(bad))
