"""Solves every pipe level from nothing but the pieces, without looking at the stored answer. Prints the levels with none."""
import sys
def turns(m): return sorted({((m << k) | (m >> (4 - k))) & 15 for k in range(4)})
def solve(w, h, g, src, most=50):
    n = w * h; out = []; at = [0] * n; steps = 0
    def whole():
        seen = {src}; q = [src]
        while q:
            p = q.pop()
            for d, (a, b) in enumerate(((0, -1), (1, 0), (0, 1), (-1, 0))):
                if at[p] >> d & 1:
                    t = (p // w + b) * w + p % w + a
                    if t not in seen: seen.add(t); q.append(t)
        return len(seen) == n
    def go(i):
        nonlocal steps
        steps += 1
        if len(out) >= most or steps > 400000: return
        if i == n:
            if whole(): out.append(at[:])
            return
        x, y = i % w, i // w
        for m in turns(g[i]):
            if (m & 1 != 0) != (y > 0 and at[i - w] & 4 != 0) or (m & 8 != 0) != (x > 0 and at[i - 1] & 2 != 0) or m & 2 and x == w - 1 or m & 4 and y == h - 1: continue
            at[i] = m; go(i + 1)
    go(0); return out, steps
if __name__ == '__main__':
    none = []; many = {}; k = 0
    for l in open('app/src/main/assets/levels.txt', encoding='utf8'):
        i, kind, d, t, w, h, g, x, m = l.rstrip('\n').split('|')
        if kind != 'FLOW': continue
        k += 1; s, steps = solve(int(w), int(h), [int(a) for a in g.split(',')], int(x.split(',')[0]))
        if not s: none.append((i, steps))
        many[min(len(s), 5)] = many.get(min(len(s), 5), 0) + 1
    print(k, 'pipe levels solved again; no answer:', none, '; how many answers:', dict(sorted(many.items()))); sys.exit(bool(none))
