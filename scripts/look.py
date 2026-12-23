"""look.py : looks at every profile picture that waits, and says yes or no. Until it says yes, cloud/rules.json hides the picture from everybody else.

Anything doubtful is a no: not a JPEG, broken, too large. If the detector itself fails, the picture keeps waiting, hidden.
It never prints a picture, a name or a number of a player: the log of a public repository is public.
NEXT_DB: address of the database. NEXT_ADMIN: an access token of the makers of the game, never kept in the repository.
"""
import base64, io, json, os, urllib.error, urllib.request
from PIL import Image, ImageChops

LIMIT = 0.3  # Refused from this probability on. Measured on 1200 normal photos: 5.2 % refused wrongly (scripts/look_measure.py).
LARGEST = 1024

class Base:
    def __init__(self, db, token, ns=None): self.db, self.token, self.ns = db.rstrip('/'), token, ns
    def ask(self, how, path, body=None, tag=None):
        """The answer and its tag. With a [tag], nothing happens if somebody changed the place meanwhile."""
        r = urllib.request.Request(f'{self.db}/{path}.json' + (f'?ns={self.ns}' if self.ns else ''), None if body is None else json.dumps(body).encode(), {'Authorization': f'Bearer {self.token}', 'Content-Type': 'application/json', **({'X-Firebase-ETag': 'true'} if how == 'GET' else {}), **({'if-match': tag} if tag else {})}, method=how)
        try:
            with urllib.request.urlopen(r, timeout=20) as a: return json.loads(a.read() or b'null'), a.headers.get('ETag')
        except urllib.error.HTTPError as e:
            if e.code == 412: return None, None
            raise

def opened(text):
    """The picture, or None when it is not a plain JPEG of a decent size."""
    try:
        i = Image.open(io.BytesIO(base64.b64decode(text, validate=True)), formats=['JPEG'])
        # Square, because the detector only looks at the middle square: the sides of a wide picture would escape it.
        if i.format != 'JPEG' or i.width != i.height or not 16 <= i.width <= LARGEST: return None
        return i.convert('RGB')
    except Exception: return None

def same(small, big):
    """Is the small one a copy of the big one? Then judging the big one is enough: small pictures are blurred and are often refused wrongly."""
    d = ImageChops.difference(small, big.resize(small.size, Image.LANCZOS)).resize((12, 12), Image.BOX)
    return max(high for _, high in d.getextrema()) <= 40

def run(base, judge):
    """[judge] gives the probability that a picture is sexual. Returns how many were accepted, refused, and left waiting."""
    yes = no = left = 0
    for who, since in (base.ask('GET', 'wait')[0] or {}).items():
        face, tag = base.ask('GET', f'faces/{who}')
        if not face or face.get('t') != since:
            # Taken away or changed: the new one has its own turn.
            now, mark = base.ask('GET', f'wait/{who}')
            if not face and now == since: base.ask('DELETE', f'wait/{who}', tag=mark)
            continue
        both = [opened(face.get(k, '')) for k in ('s', 'b')]
        try: good = all(both) and same(*both) and judge(both[1]) < LIMIT
        except Exception as e: left += 1; print('the detector failed:', type(e).__name__); continue
        base.ask('PUT', f'looked/{who}', {'t': since, 'ok': good})
        if not good: base.ask('DELETE', f'faces/{who}', tag=tag)
        now, mark = base.ask('GET', f'wait/{who}')
        if now == since: base.ask('DELETE', f'wait/{who}', tag=mark)
        if good: yes += 1
        else: no += 1
    return yes, no, left

if __name__ == '__main__':
    from look_model import Detector
    print('accepted %d, refused %d, still waiting %d' % run(Base(os.environ['NEXT_DB'], os.environ['NEXT_ADMIN'], os.environ.get('NEXT_NS')), Detector()))
