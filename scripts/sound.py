"""Makes the music and the fireworks of the game from nothing but numbers: no samples, nobody else's work.
python scripts/sound.py <out folder>  -> music.ogg (about four minutes, loops without a seam), rise.ogg, boom0..2.ogg, crackle.ogg"""
import sys, subprocess, numpy as np
from scipy.signal import butter, sosfilt, fftconvolve
SR = 44100; out = sys.argv[1]; rng = np.random.default_rng(7)
def lp(x, f, n=2): return sosfilt(butter(n, f, 'low', fs=SR, output='sos'), x)
def hp(x, f, n=2): return sosfilt(butter(n, f, 'high', fs=SR, output='sos'), x)
def bp(x, a, b): return sosfilt(butter(2, (a, b), 'band', fs=SR, output='sos'), x)
def save(name, x, q):
    x = np.atleast_2d(x.T).T.astype('<f4')
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', str(x.shape[1]), '-i', '-', '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', str(q), f'{out}/{name}.ogg'], input=x.tobytes(), check=True)
hz = lambda m: 440 * 2 ** ((m - 69) / 12)

# ---- music: 88 bars, eleven parts of eight bars, no two alike
BEAT = 60 / 80; BARS = 88; N = int(BARS * 4 * BEAT * SR); mix = np.zeros((N, 2)); wet = np.zeros((N, 2))
def put(x, t, pan=0., send=.35):
    i = int(t * SR) % N; k = (i + np.arange(len(x))) % N  # what rings past the end rings over the beginning
    s = x[:, None] * np.array([np.cos((pan + 1) * np.pi / 4), np.sin((pan + 1) * np.pi / 4)]); np.add.at(mix, k, s); np.add.at(wet, k, s * send)
def T(d): return np.arange(int(d * SR)) / SR
def kalimba(m, v): t = T(2.2); f = hz(m); return v * np.minimum(1, t / .004) * (np.sin(2*np.pi*f*t) * np.exp(-t*2.6) + .25*np.sin(2*np.pi*2*f*t) * np.exp(-t*5) + .1*np.sin(2*np.pi*5.4*f*t) * np.exp(-t*22))
def bell(m, v): t = T(3); f = hz(m); return v * .6 * np.minimum(1, t / .003) * (np.sin(2*np.pi*f*t) * np.exp(-t*1.9) + .3*np.sin(2*np.pi*2.76*f*t) * np.exp(-t*5))
def flute(m, v, d=1.): t = T(d + .35); f = hz(m); e = np.minimum(1, t / .09) * np.clip((d + .35 - t) / .35, 0, 1); p = 2*np.pi*f*t + .05*f/60*np.sin(2*np.pi*4.8*t) * np.minimum(1, t/.5); return v * .55 * e * (np.sin(p) + .12*np.sin(2*p) + .05*np.sin(3*p))
def pluck(m, v):
    f = hz(m); n = int(SR / f); x = np.zeros(int(1.8 * SR)); b = lp(rng.uniform(-1, 1, n + 400), 2600)[400:]; b -= b.mean(); buf = b.copy()
    for i in range(0, len(x) - n, n): x[i:i+n] = buf; buf = .992 * .5 * (buf + np.roll(buf, 1))
    return v * 1.1 * x * np.exp(-T(1.8) * 1.1)
def pad(ms, d, v):
    t = T(d + 2.5); e = np.minimum(1, t / 1.8) * np.clip((d + 2.5 - t) / 2.5, 0, 1); x = 0
    for m in ms:
        for c in (-.05, .06): f = hz(m + c); x = x + np.sin(2*np.pi*f*t + rng.uniform(0, 6)) + .22*np.sin(4*np.pi*f*t)
    return v * e * x / len(ms) * (1 + .1 * np.sin(2*np.pi*.17*t))
def bass(m, v): t = T(1.7); f = hz(m); return v * np.minimum(1, t / .015) * np.exp(-t * 1.6) * (np.sin(2*np.pi*f*t) + .2*np.sin(4*np.pi*f*t))
def shaker(v): t = T(.09); return v * hp(rng.normal(size=len(t)), 5500) * np.minimum(1, t / .02) * np.exp(-t * 45)
C = {'C': (48, 0, 4, 7), 'F': (53, 5, 9, 0), 'G': (55, 7, 11, 2), 'Am': (57, 9, 0, 4), 'Dm': (50, 2, 5, 9), 'Em': (52, 4, 7, 11), 'Bb': (58, 10, 2, 5), 'E7': (52, 4, 8, 11)}
PARTS = [('C Am F G C Em F G', kalimba, 1), ('C Am F G Am F Dm G', kalimba, 2), ('F G Em Am F G C C', flute, 1), ('Am F C G Am F G G', pluck, 2), ('C Em F G C Am Dm G', bell, 1),
         ('F C Dm Am F C G G', flute, 2), ('Am Em F C Dm Am G G', kalimba, 1), ('C Bb F C C Bb F G', pluck, 2), ('Am E7 F C Dm Am G G', bell, 0), ('F G Em Am Dm G C C', kalimba, 2), ('C Am F G F G C G', flute, 1)]
SCALE = [m for m in range(67, 89) if m % 12 in (0, 2, 4, 7, 9)]
BEATS = [(0, 1.5, 2, 3), (0, 1, 2.5), (.5, 1, 2, 3.5), (0, 2, 3), (0, .5, 1.5, 3), (1, 2, 2.5, 3), (0, 3), ()]
for p, (names, lead, busy) in enumerate(PARTS):
    at = int(rng.integers(4, 7)); idea = [BEATS[i] for i in rng.permutation(6)[:3]]; steps = rng.integers(-2, 3, 12)
    for b, c in enumerate(names.split()):
        root, *tones = C[c]; t0 = (p * 8 + b) * 4 * BEAT; near = [60 + x for x in tones]
        put(pad(near, 4 * BEAT, .05), t0, 0, .6); put(bass(root - 12 if root > 52 else root, .16), t0, 0, .1)
        if busy: put(bass((root - 12 if root > 52 else root) + (7 if b % 2 else 0), .09), t0 + 2.5 * BEAT, 0, .1)
        for k in range(8 if busy == 2 else 4 if busy else 2):  # a quiet accompaniment that never plays the same broken chord twice in a row
            q = k * (4 / (8 if busy == 2 else 4 if busy else 2)); m = near[(k * (1 + (b + p) % 2) + b) % 3] + (12 if (k + b) % 4 == 3 else 0)
            if rng.random() < .86: put((pluck if lead is not pluck else kalimba)(m, .045 + .015 * rng.random()), t0 + q * BEAT + rng.normal(0, .006), .35 * (-1) ** k)
        beat = idea[(0, 1, 0, 2, 0, 1, 2, 9)[b] % 3] if b < 7 else (0,)
        if b in (3, 6) and p % 2: beat = ()  # it breathes
        for k, q in enumerate(beat):
            at = int(np.clip(at + steps[(b * 3 + k + (b > 3)) % 12], 0, len(SCALE) - 1)); m = SCALE[at]
            if q == int(q) and q % 2 == 0: m = min((x for x in range(64, 90) if x % 12 in tones), key=lambda x: abs(x - m))
            v = .15 * (.85 + .3 * rng.random()); put(lead(m, v), t0 + q * BEAT + rng.normal(0, .008), .12 * np.sin(b), .5)
        if busy == 2:
            for q in range(8): put(shaker(.012 if q % 2 else .02), t0 + q * BEAT / 2, .4, .1)
        if b == 7 and p % 3 == 1:
            for k, m in enumerate((79, 84, 88, 91)): put(bell(m, .05), t0 + (2 + k * .5) * BEAT, -.3, .7)
t = T(2.6); room = np.stack([lp(rng.normal(size=len(t)), 4200) * np.exp(-t * 2.4) for _ in range(2)], 1); room /= np.sqrt((room ** 2).sum(0))
for c in (0, 1): mix[:, c] += np.fft.irfft(np.fft.rfft(wet[:, c]) * np.fft.rfft(room[:, c], N), N)  # circular, so the echo loops too
mix = mix / np.abs(mix).max() * .8; save('music', mix, 2)
rms = [20 * np.log10(np.sqrt((x ** 2).mean())) for x in np.array_split(mix, 22)]; print('music', round(N / SR), 's, loudness by part', [round(float(r)) for r in rms], 'jump at the seam', round(float(np.abs(mix[0] - mix[-1]).max()), 4))

# ---- fireworks: the bang arrives as a thump, then rolls away; sparks crackle after it
def norm(x, a): return x / np.abs(x).max() * a
t = T(.9); f = 700 + 1500 * (t / .9) ** .6; e = np.minimum(1, t / .15) * np.clip((.9 - t) / .25, 0, 1)
save('rise', norm(e * (.5 * np.sin(2*np.pi*np.cumsum(f * (1 + .012*np.sin(2*np.pi*23*t))) / SR) + .5 * bp(rng.normal(size=len(t)), 900, 5000)), .35), 3)
def sparks(d, n, a, b):
    x = np.zeros(int(d * SR)); click = hp(rng.normal(size=500) * np.exp(-np.arange(500) / 60), 1800)
    for s in rng.beta(1.6, 2.6, n) * (d - .1): i = int(s * SR); x[i:i+500] += click * rng.uniform(a, b) * rng.choice((-1, 1))
    return x
for i, (low, tail) in enumerate(((95, 1.9), (70, 2.3), (120, 1.6))):
    t = T(tail); n = rng.normal(size=len(t)); x = 2.2 * np.sin(2*np.pi*(low*t - 18*t*t*np.exp(-t*3))) * np.exp(-t * 9) + 3.2 * lp(n, 420) * np.exp(-t * 4.2) + .8 * bp(n, 400, 2600) * np.exp(-t * 13) + .9 * lp(rng.normal(size=len(t)), 160) * np.exp(-t * 1.9)
    e = int(.33 * SR); x[e:] += .22 * lp(x, 700)[:-e]  # it bounces off the hills
    save(f'boom{i}', norm(np.tanh(1.3 * x) * np.minimum(1, t / .002) * np.clip((tail - t) / .3, 0, 1), .85), 3)
save('crackle', norm(sparks(1.8, 90, .15, 1) + .05 * hp(rng.normal(size=int(1.8 * SR)), 4000) * np.exp(-T(1.8) * 2), .5), 3)
