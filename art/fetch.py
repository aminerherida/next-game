# Gets the free source files (CC0 from Poly Haven, CC BY 4.0 from vinish.dev). Runs on GitHub only.
import json,os,sys,urllib.request as u
H={'User-Agent':'asset-fetch/1.0'}
def get(url): return u.urlopen(u.Request(url,headers=H),timeout=120).read()
def save(url,p):
    os.makedirs(os.path.dirname(p),exist_ok=True)
    if not os.path.exists(p): open(p,'wb').write(get(url))
    return p
def car(n): return save(f'https://vinish-models.pages.dev/offroad-4x4s/{n}.glb',f'src/{n}.glb')
def files(a): return json.loads(get('https://api.polyhaven.com/files/'+a))
def texture(a,res='2k'):
    f=files(a);return {m:save(f[m][res]['jpg']['url'],f'src/{a}/{m}.jpg') for m in('Diffuse','nor_gl','Rough','Displacement','AO') if m in f and res in f[m] and 'jpg' in f[m][res]}
def sky(a,res='2k'): return save(files(a)['hdri'][res]['hdr']['url'],f'src/{a}.hdr')
def model(a,res='1k'):
    g=files(a)['gltf'][res]['gltf']
    for k,v in g['include'].items(): save(v['url'],f'src/{a}/{k}')
    return save(g['url'],f'src/{a}/{a}.gltf')
