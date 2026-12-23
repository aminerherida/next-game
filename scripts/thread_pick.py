"""python scripts/thread_pick.py <raw file> : 400 thread levels, from the easiest to the hardest, into app/src/main/assets/thread.txt.
How hard a level is = how many squares a careful search has to try before it knows the only answer."""
import math, sys
N = 400; T = 'First Stitch,Shoelace,Yarn,Needlework,Zigzag Stitch,Loose End,Spool,Sweater,Tangle,Long Yarn,Hem,Embroidery,Ball of Wool,Cat and Yarn,Last Stitch'.split(',')
rows = []; seen = set()
for l in open(sys.argv[1]):
    t, w, h, o, b, p = l.strip().split('|'); w = int(w); h = int(h); b = [int(x) for x in b.split(',')]; p = [int(x) for x in p.split(',')]
    key = min(tuple((h - 1 - q // w if m & 2 else q // w) * w + (w - 1 - q % w if m & 1 else q % w) for q in p) for m in range(4)); key = (w, h, min(key, key[::-1]))
    if key in seen: continue
    seen.add(key); rows.append((math.log2(int(t)) + w * h * .04 - len(b) * .1, w, h, b, p))
rows.sort(key=lambda r: r[0]); out = []; used = set(); past = []
for n in range(N):
    # The road starts past the simplest boards, and comes in waves: of ten, two make one doubt and three let one breathe.
    PTS = [(0, .06), (3, .18), (15, .4), (60, .56), (200, .75), (N - 1, .985)]; (a, p), (b, q) = next((u, v) for u, v in zip(PTS, PTS[1:]) if n <= v[0])
    want = rows[int(len(rows) * min(.995, p + (q - p) * (n - a) / (b - a) + (n > 3) * (0, .05, -.13, .02, .14, -.12, .02, .06, -.1, .15)[n % 10]))][0]
    # Close to the wanted difficulty, and rarely the same board size twice in a row.
    i = min((i for i in range(len(rows)) if i not in used), key=lambda i: abs(rows[i][0] - want) + (.25 if rows[i][1:3] in past[-2:] else 0) + (.12 if len(rows[i][4]) == rows[i][1] * rows[i][2] else 0))
    used.add(i); out.append(rows[i]); past.append(rows[i][1:3])
with open('app/src/main/assets/thread.txt', 'w', encoding='utf8', newline='\n') as f:
    for n, (r, w, h, b, p) in enumerate(out):
        d = 1 + n * 5 // N; f.write('|'.join([f'fil-{d}-{n + 1}', 'THREAD', str(d), T[n % len(T)], str(w), str(h), ','.join('0' if i in p else '1' for i in range(w * h)), ','.join(map(str, b)), ','.join(f'{i}:0' for i in p[1:])]) + '\n')
for a in range(0, N, 40): print(a + 1, *(f'{r[1]}x{r[2]}/{r[1] * r[2] - len(r[4])}' for r in out[a:a + 5]), f'{sum(r[0] for r in out[a:a + 40]) / 40:.1f}')
