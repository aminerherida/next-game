# Shared tools: build in Blender (z up), shade the hollows, write compact files the game reads (y up).
import bpy,bmesh,os,sys,json,math,random,re;import numpy as np;from mathutils import Vector,Matrix,Euler
sys.path.insert(0,'art');os.makedirs('out',exist_ok=True)
MATS={}   # name -> (rgb linear, roughness, class)
def lin(h): return tuple(((int(h[i:i+2],16)/255+.055)/1.055)**2.4 if int(h[i:i+2],16)>10 else int(h[i:i+2],16)/255/12.92 for i in(1,3,5))
def mat(n,c,r=.8,k='matte'):
    if n not in MATS: MATS[n]=(lin(c) if isinstance(c,str) else tuple(c),r,k)
    return bpy.data.materials.get(n) or bpy.data.materials.new(n)
def clear(): bpy.ops.wm.read_factory_settings(use_empty=True);s=bpy.context.scene;s.world=bpy.data.worlds.new('w');MATS.clear();return s
def add(name,V,F,m,uv=None,smooth=False):
    me=bpy.data.meshes.new(name);me.from_pydata([tuple(v) for v in V],[],[tuple(f) for f in F]);me.update();o=bpy.data.objects.new(name,me);bpy.context.scene.collection.objects.link(o);me.materials.append(m)
    l=me.uv_layers.new(name='uv')
    if uv is not None:
        for lp in me.loops:l.data[lp.index].uv=uv[lp.vertex_index]
    if smooth:
        for p in me.polygons:p.use_smooth=True
    return o
def box(m,size,at=(0,0,0),rot=(0,0,0),warp=0,seed=0):
    x,y,z=[s/2 for s in size];V=[];F=[];U=[];ax=max(range(3),key=lambda i:size[i]);M=Matrix.Translation(at)@Euler(rot).to_matrix().to_4x4();off=(seed*1.37)%7
    for a in range(3):
        for s in(-1,1):
            b,c=[i for i in range(3) if i!=a];q=[]
            for i,j in((-1,-1),(1,-1),(1,1),(-1,1)):
                p=[0,0,0];h=(x,y,z);p[a]=s*h[a];p[b]=i*h[b];p[c]=j*h[c];q.append(p)
            if (s>0)!=(a!=1): q.reverse()
            n=len(V)
            for p in q:
                other=[p[i] for i in range(3) if i!=ax];U.append((p[ax]+off,other[0]+other[1]*1.3+off*.31));V.append(M@Vector(p))
            F.append((n,n+1,n+2,n+3))
    return add('b',V,F,m,U)
def tube(m,pts,rad,n=8,cap=True,uvs=1):
    P=[Vector(p) for p in pts];R=rad if hasattr(rad,'__len__') else [rad]*len(P);V=[];F=[];U=[];up=Vector((.13,.21,1)).normalized();L=0
    for i,p in enumerate(P):
        t=(P[min(i+1,len(P)-1)]-P[max(i-1,0)]).normalized();a=t.cross(up);a=a.normalized() if a.length>.05 else t.cross(Vector((1,0,0))).normalized();b=t.cross(a)
        if i:L+=(p-P[i-1]).length
        for k in range(n+1):
            g=k/n*math.tau;V.append(p+(a*math.cos(g)+b*math.sin(g))*R[i]);U.append((L*uvs,g*R[i]))
    w=n+1
    for i in range(len(P)-1):
        for k in range(n):F.append((i*w+k,i*w+k+1,(i+1)*w+k+1,(i+1)*w+k))
    if cap:F.append(tuple(range(n))[::-1]);F.append(tuple((len(P)-1)*w+k for k in range(n)))
    o=add('t',V,F,m,U,True)
    if cap:
        for p in o.data.polygons[-2:]:p.use_smooth=False
    return o
def grid(m,f,nu,nv,uv=None,smooth=True):
    V=[];U=[]
    for j in range(nv+1):
        for i in range(nu+1):V.append(f(i/nu,j/nv));U.append(uv(i/nu,j/nv) if uv else (i/nu,j/nv))
    return add('g',V,[(j*(nu+1)+i,j*(nu+1)+i+1,(j+1)*(nu+1)+i+1,(j+1)*(nu+1)+i) for j in range(nv) for i in range(nu)],m,U,smooth)
def join(L,name):
    bpy.ops.object.select_all(action='DESELECT')
    for o in L:o.select_set(True)
    bpy.context.view_layer.objects.active=L[0]
    if len(L)>1:bpy.ops.object.join()
    o=bpy.context.object;o.name=name;bpy.ops.object.transform_apply(location=True,rotation=True,scale=True);return o
def shade(o,ground=None,reach=1.,samples=64):
    s=bpy.context.scene;s.render.engine='CYCLES';s.cycles.samples=samples;s.world.light_settings.distance=reach;me=o.data
    a=me.color_attributes.get('AO') or me.color_attributes.new('AO','FLOAT_COLOR','CORNER');me.color_attributes.active_color=a;g=None
    for m in me.materials:
        m.use_nodes=True
    if ground is not None:
        bpy.ops.mesh.primitive_plane_add(size=40,location=(0,0,ground));g=bpy.context.object
    bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o
    bpy.ops.object.bake(type='AO',target='VERTEX_COLORS')
    if g:bpy.data.objects.remove(g)
STORE={'items':{}};BLOB=bytearray()
def put(arr):
    while len(BLOB)%4:BLOB.append(0)
    o=len(BLOB);BLOB.extend(arr.tobytes());return o
def dump(o,name,shift=(0,0,0),floor=.0,more=None,bones=None):
    me=o.data;me.calc_loop_triangles();n=len(me.loops);P=np.empty(len(me.vertices)*3,'f4');me.vertices.foreach_get('co',P);P=P.reshape(-1,3);li=np.empty(n,'i4');me.loops.foreach_get('vertex_index',li);P=P[li]+np.array(shift,'f4')
    N=np.empty(n*3,'f4');me.corner_normals.foreach_get('vector',N);N=N.reshape(-1,3);A=np.ones(n*4,'f4');c=me.color_attributes.get('AO')
    if c:c.data.foreach_get('color',A)
    A=A.reshape(-1,4)[:,0];U=np.zeros(n*2,'f4')
    if me.uv_layers.active:me.uv_layers.active.data.foreach_get('uv',U)
    U=U.reshape(-1,2);T=np.empty(len(me.loop_triangles)*3,'i4');me.loop_triangles.foreach_get('loops',T);T=T.reshape(-1,3);MI=np.empty(len(T),'i4');me.loop_triangles.foreach_get('material_index',MI)
    C=np.zeros((n,4),'f4');cls=[];lm=np.zeros(n,'i4');lm[T.ravel()]=np.repeat(MI,3)
    for i,m in enumerate(me.materials):
        rgb,r,k=MATS[m.name];q=lm==i;C[q]=(*rgb,r);cls.append(k)
    if c is not None and me.color_attributes.get('TINT'):
        t=np.empty(n*4,'f4');me.color_attributes['TINT'].data.foreach_get('color',t);C[:,:3]*=t.reshape(-1,4)[:,:3]
    fl=np.full(n,floor,'f4')
    for i,k in enumerate(cls):
        if k=='paint':fl[lm==i]=.72
    ao=np.clip(A,0,1);ao=fl+(1-fl)*ao;C[:,:3]*=ao[:,None]
    G=np.stack([P[:,0],P[:,2],-P[:,1]],1);GN=np.stack([N[:,0],N[:,2],-N[:,1]],1);sc=float(np.abs(G).max())/32000
    p=np.zeros((n,4),'i2');p[:,:3]=np.round(G/sc);nn=np.zeros((n,4),'i1');nn[:,:3]=np.round(np.clip(GN,-1,1)*127);cc=np.round(np.sqrt(np.clip(C,0,1))*255).astype('u1');cc[:,3]=np.round(np.clip(C[:,3],0,1)*255);us=max(1e-6,float(np.abs(U).max()))/32000;uu=np.round(U/us).astype('i2');BW=np.zeros((n,8),'u1') if bones is None else bones[li]
    it={'scale':sc,'uv':us,'tris':len(T),'groups':[]}
    for k in sorted(set(cls)):
        t=T[np.isin(MI,[i for i,x in enumerate(cls) if x==k])]
        if not len(t):continue
        f=t.ravel();rows=np.concatenate([p[f].astype('i4'),nn[f].astype('i4'),cc[f].astype('i4'),uu[f].astype('i4'),BW[f].astype('i4')],1);u,inv=np.unique(rows,axis=0,return_inverse=True);inv=inv.ravel()
        big=len(u)>65535;it['groups'].append({'k':k,'n':len(u),'i':len(inv),'big':big,'p':put(u[:,:4].astype('i2')),'nr':put(u[:,4:8].astype('i1')),'c':put(u[:,8:12].astype('u1')),'t':put(u[:,12:14].astype('i2')),**({} if bones is None else {'b':put(u[:,14:18].astype('u1')),'w':put(u[:,18:22].astype('u1'))}),'x':put(inv.astype('u4' if big else 'u2'))})
    it.update(more or {});STORE['items'][name]=it;print('INFO',name,it['tris'],'tris',[(g['k'],g['i']//3) for g in it['groups']],flush=True)
def write(f):
    global BLOB,STORE
    open(f'out/{f}.bin','wb').write(BLOB);STORE['bytes']=len(BLOB);json.dump(STORE,open(f'out/{f}.json','w'),separators=(',',':'));print('INFO file',f,round(len(BLOB)/1e6,2),'MB',flush=True);BLOB=bytearray();STORE={'items':{}}
def photo(objs,path,cam,look,lens=45,res=(760,500),sky=None,samples=28):
    s=bpy.context.scene;s.render.engine='CYCLES';s.cycles.samples=samples;s.cycles.use_denoising=True;s.render.resolution_x,s.render.resolution_y=res;s.view_settings.view_transform='AgX';w=s.world;w.use_nodes=True;nt=w.node_tree
    if not nt.nodes.get('sky'):
        e=nt.nodes.new('ShaderNodeTexSky');e.name='sky';e.sun_elevation=.8;e.sun_rotation=2.4;nt.links.new(e.outputs[0],nt.nodes['Background'].inputs[0]);nt.nodes['Background'].inputs[1].default_value=.22
        bpy.ops.mesh.primitive_plane_add(size=80);g=bpy.context.object;g.name='sol';m=bpy.data.materials.new('sol');m.use_nodes=True;m.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value=(.6,.37,.16,1);g.data.materials.append(m)
    for o in objs:
        for m in o.data.materials:
            if m.name in MATS:
                m.use_nodes=True;b=m.node_tree.nodes['Principled BSDF'];rgb,r,k=MATS[m.name];b.inputs['Roughness'].default_value=r;b.inputs['Metallic'].default_value=1 if k=='metal' else 0
                if k=='glass':b.inputs['Alpha'].default_value=.45
                if not m.node_tree.nodes.get('ao'):
                    a=m.node_tree.nodes.new('ShaderNodeVertexColor');a.name='ao';a.layer_name='TINT' if o.data.color_attributes.get('TINT') else 'AO';x=m.node_tree.nodes.new('ShaderNodeMix');x.data_type='RGBA';x.blend_type='MULTIPLY';x.inputs[0].default_value=1;x.inputs[6].default_value=(*rgb,1);m.node_tree.links.new(a.outputs[0],x.inputs[7]);m.node_tree.links.new(x.outputs[2],b.inputs['Base Color'])
    c=bpy.data.objects.get('cam')
    if not c:c=bpy.data.objects.new('cam',bpy.data.cameras.new('cam'));s.collection.objects.link(c)
    s.camera=c;c.data.lens=lens;c.location=cam;c.rotation_euler=(Vector(look)-Vector(cam)).to_track_quat('-Z','Y').to_euler();s.render.image_settings.file_format='JPEG';s.render.filepath=os.path.abspath(path);bpy.ops.render.render(write_still=True)
def tint(o,f):
    me=o.data;a=me.color_attributes.new('TINT','FLOAT_COLOR','CORNER')
    for lp in me.loops:
        v=f(me.vertices[lp.vertex_index].co,lp.index);a.data[lp.index].color=(*(v if hasattr(v,'__len__') else (v,v,v)),1)

def pixels(im,cap=256):
    w,h=im.size;a=np.array(im.pixels[:],'f4').reshape(h,w,4)[:,:,:3]
    if im.colorspace_settings.name!='Non-Color':a=np.where(a<=.04045,a/12.92,((a+.055)/1.055)**2.4)
    return a
def surfaces(recolor=False,wood=False):
    """Turns the materials of an imported model into the game's own kinds of surface."""
    PIX={};cnt={}
    for o in bpy.data.objects:
        if o.type=='MESH':
            mi=np.empty(len(o.data.polygons),'i4');o.data.polygons.foreach_get('material_index',mi)
            for i,m in enumerate(o.data.materials):
                if m:cnt[m.name]=cnt.get(m.name,0)+int((mi==i).sum())
    body=None
    if recolor:
        c={k:v for k,v in cnt.items() if k.startswith('Paint')} or cnt;body=max(c,key=c.get)
    for m in bpy.data.materials:
        b=m.node_tree and next((x for x in m.node_tree.nodes if x.type=='BSDF_PRINCIPLED'),None)
        if not b:MATS.setdefault(m.name,((.5,.5,.5),.8,'matte'));continue
        n=m.name;low=n.lower();c=list(b.inputs['Base Color'].default_value)[:3];r=b.inputs['Roughness'].default_value;me=b.inputs['Metallic'].default_value;k='metal' if me>=.5 else 'matte'
        if b.inputs['Base Color'].is_linked:
            st=[b.inputs['Base Color'].links[0].from_node];im=None;seen=set();fac=np.ones(3)
            while st:
                x=st.pop()
                if x.name in seen:continue
                seen.add(x.name)
                if x.type=='TEX_IMAGE' and x.image:im=im or x.image;continue
                if x.type in('MIX','MIX_RGB'):
                    for i in x.inputs:
                        if i.type=='RGBA' and i.enabled and not i.is_linked:fac=fac*np.array(i.default_value[:3])
                if x.type in('RGB','VERTEX_COLOR','ATTRIBUTE'):print('INFO node',n,x.type)
                st+=[l.from_node for i in x.inputs for l in i.links]
            if im:
                px=pixels(im)*fac;f3=px.reshape(-1,3);mean=f3.mean(0);c=list(mean);grey=(f3/np.maximum(mean,1e-4)).std(1).mean()
                if f3.std(0).max()>.05 and grey>.06:PIX[n]=px
        if b.inputs['Roughness'].is_linked:r=.7
        if 'glass' in low or 'window' in low:k='glass' if recolor else 'matte';r=.05;c=c if not recolor else (.01,.012,.012)
        elif n in('Lens_Red','LED_Red'):k='red';c=(.5,.012,.012)
        elif n in('Lens','Lens_Dim','LED','Projector'):k='lens'
        elif n==body:k='paint';c=(1,1,1);r=.34;PIX.pop(n,None)
        elif wood and re.search('wood|plank|deck|board|timber|thatch|bamboo',low):k='wood';PIX.pop(n,None);c=[x*1.1 for x in c]
        elif wood and re.search('canvas|fabric|cloth|umbrella|parasol|flag|awning|cushion',low):k='cloth'
        if k!='paint':c=[max(x,.012) for x in c]
        MATS[n]=(tuple(c),r,k)
    print('INFO surfaces',body,[(k,v,MATS[k][2],[round(x,2) for x in MATS[k][0]]) for k,v in sorted(cnt.items(),key=lambda q:-q[1])][:14],flush=True);return PIX
def paintpix(o,PIX,cut=.0):
    """Writes the pictures' colours onto the corners, after cutting patterned faces small enough to keep the pattern."""
    me=o.data;ids=[i for i,m in enumerate(me.materials) if m and m.name in PIX]
    if not ids:return
    if cut:
        bm=bmesh.new();bm.from_mesh(me)
        for _ in range(6):
            e=[x for x in bm.edges if x.calc_length()>cut and any(f.material_index in ids for f in x.link_faces)]
            if not e or len(bm.faces)>26000:break
            bmesh.ops.subdivide_edges(bm,edges=e,cuts=1,use_grid_fill=True);bmesh.ops.triangulate(bm,faces=[f for f in bm.faces if len(f.verts)>3])
        bm.to_mesh(me);bm.free()
    a=me.color_attributes.get('TINT') or me.color_attributes.new('TINT','FLOAT_COLOR','CORNER');uv=me.uv_layers[0].data;nl=len(me.loops);U=np.empty(nl*2,'f4');uv.foreach_get('uv',U);U=U.reshape(-1,2);col=np.ones((nl,4),'f4')
    for p in me.polygons:
        if p.material_index in ids:
            n=me.materials[p.material_index].name;px=PIX[n];h,w=px.shape[:2];L=list(p.loop_indices);mid=U[L].mean(0);mean=np.array(MATS[n][0])
            for l in L:
                u=U[l]*.8+mid*.2;col[l,:3]=px[int(u[1]*h)%h,int(u[0]*w)%w]/mean
    a.data.foreach_set('color',col.ravel())
def bring(url):
    M='https://models.vinish.dev/' if url[0]=='*' else 'https://vinish-models.pages.dev/';import fetch
    bpy.ops.import_scene.gltf(filepath=fetch.save(M+url.lstrip('*')+'.glb','src/'+url.split('/')[-1]+'.glb'));return [o for o in bpy.data.objects if o.type=='MESH' and not o.name.startswith('Icosphere')]
