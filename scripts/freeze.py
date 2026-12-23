"""Judges a freeze seen on the emulator: freeze.py <traces> <log>... Says 0 only when the game itself had nothing to do with it.
The emulator has no graphics card: it imitates one with its two processors, and sometimes a single picture takes it five seconds, for every app at once.
That case has an exact signature: our main thread only waits for its picture, and the thread that draws waits for the imitated card. Anything else is our fault, and so is a second freeze or a crash."""
import re, sys
log = ''.join(open(f, encoding='utf8', errors='ignore').read() for f in sys.argv[2:]); t = open(sys.argv[1], encoding='utf8', errors='ignore').read()
seen = {l for l in log.split('\n') if 'ActivityManager: ANR in game.next.app' in l}
def threads(b): return {m[1]: m[0] for m in re.finditer(r'^"([^"]+)"[^\n]*\n(?:[^\n]+\n)*', b, re.M)}
def excused(b):
    q = threads(b); java = re.findall(r'^  at (\S+)\(', q.get('main', ''), re.M)
    return bool(java) and java[0].startswith('android.graphics.HardwareRenderer.n') and re.search(r'libOpenglSystemCommon|libGLESv2_enc|qemu_pipe', q.get('RenderThread', '')) is not None
ours = [b.split('\n----- end')[0] for b in t.split('Cmd line: game.next.app\n')[1:] if b.startswith('Build')]; ok = [excused(b) for b in ours]
print('freezes written down:', len(seen), '| pictures of the game at that moment:', len(ours), '| waiting for the imitated graphics card:', sum(ok))
sys.exit(0 if 'FATAL' not in log and len(seen) == 1 and ours and all(ok) else 1)
