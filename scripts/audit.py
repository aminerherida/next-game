"""Plays every thread and teamwork level again with rules written a second time, apart from the engine. Fails on the first doubt."""
import sys
A = 'app/src/main/assets/'; bad = []; n = {}
def rows(f):
    for l in open(A + f, encoding='utf8'):
        i, k, d, t, w, h, g, x, m = l.rstrip('\n').split('|'); yield i, k, int(w), int(h), [int(a) for a in g.split(',')] if g else [], [int(a) for a in x.split(',')], [tuple(map(int, a.split(':'))) for a in m.split(',')]
def thread(f):
    for i, k, w, h, g, x, m in rows(f):
        if k != 'THREAD': continue
        n[f] = n.get(f, 0) + 1; p = [x[0]] + [a for a, _ in m]; free = {c for c in range(w * h) if not g or g[c] == 0}
        ok = set(p) == free and len(p) == len(free) and all(abs(a % w - b % w) + abs(a // w - b // w) == 1 for a, b in zip(p, p[1:])) and [c for c in p if c in x] == x and p[-1] == x[-1]
        if not ok: bad.append(i)
def team(f):
    D = [(0, -1), (1, 0), (0, 1), (-1, 0)]
    for i, k, w, h, g, x, m in rows(f):
        if k != 'TEAM': continue
        n[f + ' team'] = n.get(f + ' team', 0) + 1; at = x[:2]; box = x[2:]; hole = {c for c in range(w * h) if g[c] == 7}; thin = {c for c in range(w * h) if g[c] == 6}; pushed = set(); loved = 8 in g or 9 in g; ok = len(box) > (0 if loved else 1) or not f.startswith('multi')
        def go(c, d): a, b = c % w + D[d][0], c // w + D[d][1]; return b * w + a if 0 <= a < w and 0 <= b < h else None
        for who, d in m:
            def opened(c, *no): return any(g[q] == 10 + c for q in [at[z] for z in (0, 1) if z not in no] + [b for j, b in enumerate(box) if b is not None and j + 2 not in no])
            a = at[who]; t = go(a, d)
            if t is None or 30 + (d + 2) % 4 in (g[t], g[a]) or t == at[1 - who] or g[t] == 1 or g[t] == 4 + (1 - who) or t in hole: ok = False; break
            if t in box:
                j = box.index(t); u = go(t, d)
                if u is None or u in box or u == at[1 - who] or 1 <= g[u] <= 5 or g[u] == 9 or 30 <= g[u] == 30 + (d + 2) % 4 or 20 <= g[u] < 30 and not opened(g[u] - 20, who, j + 2) or t in thin: ok = False; break
                while g[u] == 8:
                    v = go(u, d)
                    if v is None or v in box and v != t or v in at or 1 <= g[v] <= 5 or g[v] == 9 or g[v] == 30 + (d + 2) % 4 or 20 <= g[v] < 30 and not opened(g[v] - 20, who, j + 2): break
                    u = v
                pushed.add(j); box[j] = u
                if u in hole: hole.discard(u); box[j] = None
            elif 20 <= g[t] < 30 and not opened(g[t] - 20, who): ok = False; break
            if a in thin: thin.discard(a); hole.add(a)
            if g[t] == 9: t = next(c for c in range(w * h) if g[c] == 9 and c != t); ok = ok and t != at[1 - who]
            at[who] = t
        if not ok or [g[c] for c in at] != [2, 3] or {q for q, _ in m} != {0, 1} or f.startswith('multi') and len(pushed) < (1 if loved else 2): bad.append(i)
thread('levels.txt'); thread('thread.txt'); team('levels.txt')
if 'nomulti' not in sys.argv: team('multi.txt')
print(n, 'played again,', len(bad), 'wrong', bad[:10]); sys.exit(bool(bad))
