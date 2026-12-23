"""look_test.py : the whole way of a picture on the pretend Firebase with our true rules. The judge here only knows colours: it proves the way, not the detector."""
import base64, io, json, time, urllib.error, urllib.request
from PIL import Image
import look

NS = 'demo-next-default-rtdb'; DB = 'http://127.0.0.1:9000'; NOW = {'.sv': 'timestamp'}
admin = look.Base(DB, 'owner', NS)
def http(url, how, body=None):
    with urllib.request.urlopen(urllib.request.Request(url, None if body is None else json.dumps(body).encode(), {'Content-Type': 'application/json'}, method=how), timeout=20) as a: return json.loads(a.read() or b'null')
class One:
    def __init__(self):
        a = http('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=test', 'POST', {'returnSecureToken': True}); self.id, self.token = a['localId'], a['idToken']
        self.do('PATCH', '', {f'people/{self.id}': {'n': 'Mina', 'k': 'MA', 'c': 'x', 'g': 'a', 't': NOW}, f'grown/{self.id}': True})
    def do(self, how, path, body=None): return http(f'{DB}/{path}.json?ns={NS}&auth={self.token}', how, body)
    def send(self, small, big):
        admin.ask('DELETE', f'pace/{self.id}'); self.do('PATCH', '', {f'faces/{self.id}': {'s': small, 'b': big, 't': NOW}, f'wait/{self.id}': NOW, f'pace/{self.id}/f': NOW})
    def sees(self, other):
        try: return self.do('GET', f'faces/{other.id}/b')
        except urllib.error.HTTPError as e: assert e.code == 401, e.code; return 'hidden'
def jpeg(colour, size=(96, 96), kind='JPEG'):
    b = io.BytesIO(); Image.new('RGB', size, colour).save(b, kind); return base64.b64encode(b.getvalue()).decode()
def judge(i): return 0.9 if i.getpixel((5, 5))[0] > 200 else 0.01
def broken(i): raise RuntimeError('no detector')
def is_(a, b, what): assert a == b, f'{what}: {a!r} instead of {b!r}'; print('ok:', what)

fine, bad = jpeg('green'), jpeg('red'); a, b = One(), One()
a.send(fine, fine); is_(b.sees(a), 'hidden', 'hidden before the look')
is_(look.run(admin, broken), (0, 0, 1), 'a broken detector accepts nothing'); is_(b.sees(a), 'hidden', 'still hidden')
is_(look.run(admin, judge), (1, 0, 0), 'accepted'); is_(b.sees(a), fine, 'seen'); is_(look.run(admin, judge), (0, 0, 0), 'nothing waits any more')
a.send(fine, bad); is_(b.sees(a), 'hidden', 'a new picture hides again'); is_(look.run(admin, judge), (0, 1, 0), 'a bad big one is refused'); is_(a.sees(a), None, 'and leaves the server')
for name, s, g in (('a bad small one', bad, fine), ('a PNG', fine, jpeg('green', kind='PNG')), ('no picture at all', fine, 'QUJD'), ('a huge one', fine, jpeg('green', (1100, 1100))), ('a wide one', fine, jpeg('green', (200, 96))), ('a small one that is no copy', jpeg('blue'), fine)):
    a.send(s, g); is_(look.run(admin, judge), (0, 1, 0), name + ' is refused'); is_(a.sees(a), None, 'and is gone')
# The picture is exchanged while the detector looks at the first one.
a.send(fine, fine); other = jpeg('blue'); done = []
def swap(i):
    if not done: done.append(1); time.sleep(.01); a.send(other, other)
    return .01
look.run(admin, swap); is_(b.sees(a), 'hidden', 'an exchanged picture is not accepted with the first one'); is_(look.run(admin, judge), (1, 0, 0), 'it has its own turn'); is_(b.sees(a), other, 'and is seen')
a.send(bad, bad); done.clear()
def swap_bad(i):
    if not done: done.append(1); time.sleep(.01); a.send(fine, fine)
    return .9
look.run(admin, swap_bad); is_(a.sees(a), fine, 'refusing the first one does not take the second one away'); is_(look.run(admin, judge), (1, 0, 0), 'the second one is accepted')
if 'true' in __import__('sys').argv:
    import os, subprocess, sys
    a.send(fine, fine); out = subprocess.run([sys.executable, 'scripts/look.py'], env={**os.environ, 'NEXT_DB': DB, 'NEXT_ADMIN': 'owner', 'NEXT_NS': NS}, capture_output=True, text=True, check=True).stdout
    is_(out.strip(), 'accepted 1, refused 0, still waiting 0', 'the true detector accepts a plain green picture'); is_(b.sees(a), fine, 'which is then seen')
print('LOOK TEST DONE')
