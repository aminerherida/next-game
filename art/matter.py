# Surfaces: sand from real photographs (Poly Haven, CC0), foam, dust and spray, wood grain, real sky.
import sys,os;sys.path.insert(0,'art');import fetch,numpy as np
from PIL import Image,ImageFilter
from scipy.spatial import cKDTree;from scipy.ndimage import gaussian_filter as G,map_coordinates
os.makedirs('out',exist_ok=True);N=1024;rng=np.random.default_rng(3)
def img(p,n=N):return np.asarray(Image.open(p).convert('RGB').resize((n,n),Image.LANCZOS),'f4')/255
def flat(l,s):m=G(l,s,mode='wrap');return l/m
def save(a,name,q=90):Image.fromarray(np.uint8(np.clip(a,0,1)*255+.5)).save('out/'+name,quality=q,method=6);print('INFO',name,os.path.getsize('out/'+name)//1024,'KB',flush=True)
# far: wind ripples + natural streaks (20-30 m); near: grains and small dents (2 m)
a=fetch.texture('aerial_beach_01');b=fetch.texture('aerial_beach_02');c=fetch.texture('sand_03');d=fetch.texture('damp_sand')
def pack(n1,l1,n2=None,k=.5,gain=.5):
    n=img(n1);l=flat(img(l1).mean(2),90)
    if n2:m=img(n2);n[:,:,:2]+=(m[:,:,:2]-.5)*k
    return np.dstack([n[:,:,0],n[:,:,1],np.clip((l-1)*gain/.25+.5,0,1)])
save(pack(a['nor_gl'],a['Diffuse'],gain=1),'sand_ripple.webp');save(pack(b['nor_gl'],b['Diffuse'],gain=.6),'sand_worn.webp');save(pack(c['nor_gl'],d['Diffuse'],d['nor_gl'],.6,.5),'sand_near.webp')
def noise(n,o,seed,sx=1,sy=1):
    r=np.random.default_rng(seed);t=np.zeros((n,n),'f4');w=0
    for i in range(o):
        f=4*2**i;g=G(r.standard_normal((n,n)),(n/f/3*sy,n/f/3*sx),mode='wrap');g/=g.std();t+=g*.55**i;w+=.55**i
    t=(t-t.min())/(t.max()-t.min());return t
# foam: thousands of bubbles of every size, joined by thin white walls; dark = opens first
k=2600;P=rng.random((k,2));r=np.exp(rng.normal(-4.35,.62,k));keep=noise(256,4,9)
Q=np.concatenate([P+[i,j] for i in(-1,0,1) for j in(-1,0,1)]);RR=np.tile(r,9);t=cKDTree(Q);y,x=np.mgrid[0:N,0:N]/N;w1=(noise(N,5,1)-.5)*.045;w2=(noise(N,5,2)-.5)*.045
D,I=t.query(np.stack([(x+w1).ravel(),(y+w2).ravel()],1),k=9,workers=-1);S=np.sort(D-RR[I]*.75,1);wall=(S[:,1]-S[:,0]).reshape(N,N);foam=np.exp(-wall/.0042);thick=noise(N,4,5);fine=noise(N,6,6)
F=np.clip(foam*.8+(thick-.42)*.75+(fine-.5)*.3,0,1);save(np.dstack([F,noise(N,6,12),noise(N,3,15)]),'foam.webp',88)
# four puffs: how dense, and how lit from above
A=np.zeros((512,512,3),'f4')
for i in range(4):
    n=256;yy,xx=np.mgrid[-1:1:n*1j,-1:1:n*1j];z=noise(n,5,40+i);z2=noise(n,5,50+i);rr=np.hypot(xx+(z-.5)*.55,yy+(z2-.5)*.55)
    if i<3:q=np.clip(1.02-rr*1.25,0,1)**.8*np.clip(z*1.7-.2,0,1);q=G(q,1.5)
    else:
        q=np.zeros((n,n),'f4');
        for _ in range(1100):
            e=rng.normal(0,.3,2);cx,cy=(e*.5+.5)*n;ra=max(.45,rng.exponential(.75));Y,X=np.ogrid[:n,:n];q=np.maximum(q,np.clip(ra+.6-np.hypot(X-cx,Y-cy),0,1)*np.clip(1.1-np.hypot(*e)*1.1,0,1))
        q=np.maximum(q,np.clip(.75-rr*1.5,0,1)*np.clip(z*1.5-.3,0,1)*.7)
    edge=np.clip(1-np.maximum(abs(xx),abs(yy))**6*1.02,0,1);q=np.clip(q*edge,0,1);lit=np.clip(.62+(np.roll(G(q,6),6,0)-np.roll(G(q,6),-6,0))*-1.7-(yy*.16),0,1);oy,ox=(i//2)*256,(i%2)*256;A[oy:oy+256,ox:ox+256]=np.dstack([q,lit,q])
save(A,'puffs.webp',92)
# wood fibres run along u
g=noise(N,6,21,6,.22);kn=noise(N,3,22,3,.6);fib=np.sin((kn*9+g*2.2)*6.28)*.5+.5;save(np.dstack([np.clip(.5+(g-.5)*1.5-(fib**6)*.28,0,1)]*3),'wood.webp',80)
# grass card: many dry blades drawn from the foot
H=512;im=np.zeros((H,H,4),'f4');sh=np.zeros((H,H),'f4')
from PIL import ImageDraw
big=Image.new('RGBA',(1024,1024),(214,184,128,0));dr=ImageDraw.Draw(big)
for i in range(95):
    x0=512+rng.normal(0,95);lean=rng.normal(0,.5)+(x0-512)/420;h=rng.uniform(.5,1)*930;w=rng.uniform(3.2,7);tone=rng.uniform(.8,1.12);warm=rng.uniform(-10,14);pts=[]
    for s in np.linspace(0,1,14):pts.append((x0+lean*h*(s*.55+s*s*.55),1015-h*s*(1-.16*abs(lean)*s)))
    for s in range(13):
        u=s/13;q=tone*(.62+.42*u);ww=w*(1-u)**.7+.8;col=(int(min(255,(232+warm)*q)),int(min(255,(202+warm*.6)*q)),int(min(255,142*q)),255);dr.line([pts[s],pts[s+1]],fill=col,width=int(max(1,ww)))
A8=np.asarray(big,'f4')/255;al=A8[:,:,3:];blur=lambda a,s:np.dstack([G(a[:,:,i],s) for i in range(a.shape[2])]);w=blur(al,14)+1e-4;fill=(blur(A8[:,:,:3]*al,14)+np.array([214,184,128])/255*1e-4)/w;rgb=A8[:,:,:3]*al+fill*(1-al);half=lambda a:a.reshape(H,2,H,2,-1).mean((1,3));c=np.dstack([half(rgb),half(al)]);al=c[:,:,3:];Image.fromarray(np.uint8(np.dstack([c[:,:,:3],al])*255)).save('out/grass.webp',quality=90,method=6,exact=True);print('INFO grass.webp',os.path.getsize('out/grass.webp')//1024,'KB cover',round(float((al>.5).mean()),2))
# real sky (upper half), kept with its brightness; tells where its sun is
import imageio.v3 as iio
os.environ['OPENCV_IO_ENABLE_OPENEXR']='1';import cv2
f=fetch.sky('kloofendal_48d_partly_cloudy_puresky','4k');h=cv2.imread(f,cv2.IMREAD_UNCHANGED)[:,:,::-1].astype('f4');hh,ww=h.shape[:2];l=h.mean(2);sy,sx=np.unravel_index(np.argmax(G(l,3)),l.shape);print('INFO sun u',sx/ww,'v',sy/hh,'elev',90-sy/hh*180,'max',float(l.max()),'mean',h[:hh//2].mean((0,1)),'horizon',h[int(hh*.49)].mean(0),flush=True)
up=h[:hh//2+16];t=np.clip(up,0,None);e=.9;enc=np.sqrt(np.clip(t*e/4,0,1));save(cv2.resize(enc,(4096,1024),interpolation=cv2.INTER_AREA),'sky.webp',88)
small=cv2.resize(h,(256,128),interpolation=cv2.INTER_AREA);small=np.minimum(small,60);cv2.imwrite('out/light.hdr',small[:,:,::-1]);print('INFO light.hdr',os.path.getsize('out/light.hdr')//1024,'KB')
W=[Image.open('out/'+x).convert('RGB').resize((400,400)) for x in('sand_ripple.webp','sand_worn.webp','sand_near.webp','foam.webp','puffs.webp','wood.webp')];M=Image.new('RGB',(1200,1200));[M.paste(w,(i%3*400,i//3*400)) for i,w in enumerate(W)]
bg=Image.new('RGB',(400,400),(200,140,70));gg=Image.open('out/grass.webp').resize((400,400));bg.paste(gg,(0,0),gg);M.paste(bg,(0,800));M.paste(Image.open('out/sky.webp').resize((800,200)),(400,800));Fm=Image.fromarray(np.uint8(np.clip((F-.45)*3,0,1)*255)).resize((400,200));M.paste(Fm,(400,1000));M.save('out/matieres.jpg',quality=88)
