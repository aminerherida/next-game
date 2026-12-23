"""Cuts the recordings of the voice (ten sentences each, a silence between them) and turns them into the little elf.
python scripts/voice.py <folder with raw-fr0.mp3 ... raw-en2.mp3> <out folder>"""
import subprocess, sys, re, numpy as np
src, out = sys.argv[1:]; SR = 44100
def pcm(f): return np.frombuffer(subprocess.run(['ffmpeg', '-v', 'error', '-i', f, '-ac', '1', '-ar', str(SR), '-f', 'f32le', '-'], capture_output=True, check=True).stdout, np.float32)
for lang in ('fr', 'en'):
    for part in range(3):
        f = f'{src}/raw-{lang}{part}.mp3'; x = pcm(f)
        log = subprocess.run(['ffmpeg', '-hide_banner', '-i', f, '-af', 'silencedetect=n=-38dB:d=0.7', '-f', 'null', '-'], capture_output=True, text=True).stderr
        a = [float(v) for v in re.findall(r'silence_start: ([\d.]+)', log)]; b = [float(v) for v in re.findall(r'silence_end: ([\d.]+)', log)]
        if len(a) == 10: a = a[:9]; b = b[:9]
        assert len(a) == len(b) == 9, (f, a, b)
        for k, (s, e) in enumerate(zip([0] + b, a + [len(x) / SR])):
            y = x[max(0, int((s - .06) * SR)):int((e + .12) * SR)].copy(); n = int(.02 * SR); y[:n] *= np.linspace(0, 1, n); y[-n:] *= np.linspace(1, 0, n); name = f'say_{lang}_{part * 10 + k:02d}'
            # higher and smaller at once, like in cartoons, then back to an easy pace; every sentence ends up equally loud
            fx = f'asetrate={SR}*1.38,aresample={SR},atempo=0.80,highpass=f=120,loudnorm=I=-15:TP=-1.5:LRA=11,aresample={SR}'
            subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(SR), '-ac', '1', '-i', '-', '-af', fx, '-map_metadata', '-1', '-c:a', 'libvorbis', '-q:a', '3', f'{out}/{name}.ogg'], input=y.tobytes(), check=True)
            z = pcm(f'{out}/{name}.ogg'); print(name, round(len(z) / SR, 2), 's', round(float(20 * np.log10(np.sqrt((z ** 2).mean()))), 1), 'dB', end=' | ')
        print()
