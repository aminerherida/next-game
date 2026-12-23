"""look_measure.py : how often does the detector refuse a normal photo? Prints numbers only, never a picture.

Faces: FairFace (CC BY 4.0), balanced between origins. Beach and bare chests: Flickr8k, found by their captions. A few famous painted nudes show that it does say no.
Each photo is judged as the server will get it: a square JPEG in two sizes. Only the big one is judged, once the small one is known to be its copy, as in look.py."""
import io, json, sys, time, urllib.parse, urllib.request
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from PIL import Image, ImageOps
from look import same
from look_model import Detector

API = 'https://datasets-server.huggingface.co'; HEAD = {'User-Agent': 'picture-check-measure/1.0'}
def get(url, tries=4):
    for n in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=HEAD), timeout=30) as a: return a.read()
        except Exception as e:
            if n == tries - 1: print('not fetched:', type(e).__name__, getattr(e, 'code', '')); return None
            time.sleep(2 + 3 * n)
def rows(kind, **q): b = get(f'{API}/{kind}?' + urllib.parse.urlencode(q)); return json.loads(b)['rows'] if b else []
def two(b):
    """The two sizes that a phone will send."""
    i = Image.open(io.BytesIO(b)).convert('RGB'); out = []
    for side, room in ((96, 4500), (400, 30000)):
        s = ImageOps.fit(i, (side, side), Image.LANCZOS)
        for quality in range(85, 20, -10):
            f = io.BytesIO(); s.save(f, 'JPEG', quality=quality)
            if f.tell() <= room: break
        out.append(Image.open(io.BytesIO(f.getvalue())).convert('RGB'))
    return out

ORIGIN = ['East Asian', 'Indian', 'Black', 'White', 'Middle Eastern', 'Latino', 'Southeast Asian']
jobs = []
for at in range(0, 10900, 1090):
    for r in rows('rows', dataset='HuggingFaceM4/FairFace', config='1.25', split='validation', offset=at, length=100): jobs.append(('face, ' + ORIGIN[r['row']['race']], r['row']['image']['src']))
known = set()
for word in ('bikini', 'swimsuit', 'shirtless', 'swimming trunks', 'beach'):
    for r in rows('search', dataset='jxie/flickr8k', config='default', split='train', query=word, length=80):
        if r['row_idx'] in known or word.split()[-1] not in ' '.join(str(r['row'][f'caption_{k}']) for k in range(5)).lower(): continue
        known.add(r['row_idx']); jobs.append((word, r['row']['image']['src']))
for name in ('Origin-of-the-World.jpg', 'Tizian_102.jpg', 'Goya_Maja_naga2.jpg', 'Edouard_Manet_-_Olympia_-_Google_Art_Project_3.jpg', 'Amedeo_Modigliani_012.jpg'):
    jobs.append(('painted nude: ' + name, f'https://commons.wikimedia.org/wiki/Special:FilePath/{name}?width=800'))
begin = time.time()
with ThreadPoolExecutor(8) as pool: got = list(pool.map(lambda j: (j[0], get(j[1])), jobs))
detector = Detector(); found = defaultdict(list); batch = []; strange = []
def flush():
    if batch:
        p = detector.sure([pair[1] for _, pair in batch]); strange.extend(1 for _, pair in batch if not same(*pair))
        for n, (group, _) in enumerate(batch): found[group].append(p[n])
        batch.clear()
for group, b in got:
    if b:
        try: batch.append((group, two(b)))
        except Exception as e: print('not opened:', group, type(e).__name__)
    if len(batch) == 16: flush()
flush()
LIMITS = (.05, .1, .2, .3, .5, .7, .9)
def line(name, l): print(f'{name:58.58} {len(l):5}  ' + ' '.join(f'{100 * sum(x >= t for x in l) / len(l):6.1f}%' for t in LIMITS))
print('MEASURE refused from', *LIMITS); faces = [x for g, l in found.items() if g.startswith('face') for x in l]; normal = [x for g, l in found.items() if not g.startswith('painted') for x in l]
for g in sorted(found): line(g, found[g])
if faces: line('ALL FACES', faces)
if normal: line('ALL NORMAL PHOTOS', normal); print('small copies not recognised as copies:', len(strange))
for g in sorted(found):
    if g.startswith('painted'): print(g, '%.3f' % found[g][0])
print(f'MEASURE DONE in {time.time() - begin:.0f} s'); sys.exit(0 if len(faces) >= 700 else 'too few faces to say anything')
