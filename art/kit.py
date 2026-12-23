# Big things of the beach, by vinish.dev, CC BY 4.0, changed: ground pads removed, shaded hollows, cut into the pieces they break into.
# python art/kit.py <part>
from forge import *
# name: source, scale, materials to drop, triangles kept, cuts (x,y,z), kg
T={'a':{'tour':('beach-kit/lifeguard-tower',1.15,'sand|ground',9000,(3,4,3),1400),'cabine':('beach-kit/beach-hut',1,'sand|ground',9000,(2,2,3),700),'resto':('diners-and-restaurants/seafood-shack',1.25,'sand|ground',9000,(4,3,3),5200)},
 'b':{'paillote':('tiki-and-polynesia/tiki-bar',1.1,'sand|ground',9000,(3,2,3),1100),'jus':('kiosks-and-newsstands/juice-bar-kiosk',1,'sand|ground',7000,(2,2,2),480),'table':('outdoor-furniture/patio-dining-set',1,'',4200,(2,2,1),75),'chariot':('*street/food-cart',1,'sand|ground',3500,(2,2,2),160),'planches':('beach-kit/surfboard-rack',1,'sand|ground',3800,(2,1,2),85)},
 'c':{'benne':('*street/dumpster',1.15,'',2400,None,420),'filet':('beach-kit/beach-volleyball-net',1,'sand|ground|line|rope_line',4500,(4,1,1),45),'jetski':('surfboards-and-water-sports/personal-watercraft',1,'',5200,None,290),'chateau':('beach-kit/sandcastle',1,'water',5000,(2,2,1),60),'terrasse':('diners-and-restaurants/restaurant-patio',1,'pav|tile|slab|stone|concrete|ground|floor',0,None,0)}}
P=sys.argv[1];s=clear();shots=[]
for name,(url,sc,drop,tris,cuts,kg) in T[P].items():
    for o in list(bpy.data.objects):
        if o not in shots:bpy.data.objects.remove(o)
    MATS.clear()
    for m in list(bpy.data.materials):m.name='old_'+m.name
    old=set(bpy.data.objects);O=[o for o in bring(url) if o not in old];PIX=surfaces(False,True);PIX={k:v for k,v in PIX.items() if not k.startswith('old_')}
    if not tris:continue
    for o in O:
        if o.data.users>1:o.data=o.data.copy()
        M=o.matrix_world.copy();o.parent=None;o.matrix_world=M
    o=join(O,name)
    bm=bmesh.new();bm.from_mesh(o.data)
    if drop:
        ids=[i for i,m in enumerate(o.data.materials) if m and re.search(drop,m.name.lower())];print('INFO drop',name,[o.data.materials[i].name for i in ids]);bmesh.ops.delete(bm,geom=[f for f in bm.faces if f.material_index in ids],context='FACES')
    for v in bm.verts:v.co*=sc
    # wood grain follows the long side of each board
    bm.verts.ensure_lookup_table();uv2=bm.loops.layers.uv.new('grain');seen=set()
    for f0 in bm.faces:
        if f0 in seen:continue
        st=[f0];isl=[];seen.add(f0)
        while st:
            f=st.pop();isl.append(f)
            for e in f.edges:
                for g in e.link_faces:
                    if g not in seen:seen.add(g);st.append(g)
        cs=[v.co for f in isl for v in f.verts];ext=[max(c[i] for c in cs)-min(c[i] for c in cs) for i in range(3)];ax=ext.index(max(ext));q=[i for i in range(3) if i!=ax];k=(len(seen)*.37)%5
        for f in isl:
            for l in f.loops:c=l.vert.co;l[uv2].uv=(c[ax]+k,c[q[0]]+c[q[1]]*1.3+k*.31)
    bm.to_mesh(o.data);bm.free();o.data.calc_loop_triangles();n=len(o.data.loop_triangles)
    if n>tris*1.15:
        bpy.context.view_layer.objects.active=o;o.select_set(True);w=o.modifiers.new('w','WELD');w.merge_threshold=.0005;bpy.ops.object.modifier_apply(modifier='w');d=o.modifiers.new('d','DECIMATE');d.ratio=tris/n;bpy.ops.object.modifier_apply(modifier='d')
        if o.data.has_custom_normals:bpy.ops.mesh.customdata_custom_splitnormals_clear()
        bpy.ops.object.shade_smooth_by_angle(angle=.6)
    paintpix(o,PIX,.13 if n<8000 and name!='chateau' else 0);o.data.uv_layers.active=o.data.uv_layers['grain']
    for q in shots:q.hide_render=True
    lo=min(v.co.z for v in o.data.vertices);shade(o,lo+.002,1.1,64)
    co=np.array([v.co for v in o.data.vertices]);a,b=co.min(0),co.max(0);c=(a+b)/2;half=(b-a)/2;g=lambda v:[round(float(v[0]),3),round(float(v[2]),3),round(float(-v[1]),3)]
    PC=[]
    if cuts:
        bm=bmesh.new();bm.from_mesh(o.data);R=random.Random(3);E=[]
        for i in range(3):
            e=[a[i]+(b[i]-a[i])*(k+R.uniform(-.13,.13))/cuts[i] for k in range(1,cuts[i])];E.append(e)
            for x in e:
                no=[0,0,0];no[i]=1;pt=[0,0,0];pt[i]=x;bmesh.ops.bisect_plane(bm,geom=bm.verts[:]+bm.edges[:]+bm.faces[:],plane_co=pt,plane_no=no)
        cell={};area=0
        for f in bm.faces:m=f.calc_center_median();k=tuple(sum(m[i]>x for x in E[i]) for i in range(3));cell.setdefault(k,[]).append(f.index);area+=f.calc_area()
        bm.faces.index_update();cell={}
        for f in bm.faces:m=f.calc_center_median();k=tuple(sum(m[i]>x for x in E[i]) for i in range(3));cell.setdefault(k,[]).append(f.index)
        me=bpy.data.meshes.new('cut');bm.to_mesh(me);bm.free()
        for m in o.data.materials:me.materials.append(m)
        for j,(k,F) in enumerate(sorted(cell.items())):
            if len(F)<4:continue
            b2=bmesh.new();b2.from_mesh(me);keep=set(F);b2.faces.ensure_lookup_table();ar=sum(b2.faces[i].calc_area() for i in F);bmesh.ops.delete(b2,geom=[f for f in b2.faces if f.index not in keep],context='FACES');m2=bpy.data.meshes.new('p');b2.to_mesh(m2);b2.free()
            for m in o.data.materials:m2.materials.append(m)
            p=bpy.data.objects.new('p',m2);s.collection.objects.link(p);cc=np.array([v.co for v in m2.vertices]);u,v=cc.min(0),cc.max(0);q=(u+v)/2;h=np.maximum((v-u)/2,.03);h2=[float(h[0]),float(h[2]),float(h[1])];m2.uv_layers.active=m2.uv_layers['grain'];dump(p,f'{name}_{j}',tuple(-q),.12,{'half':[round(x,3) for x in h2],'kg':round(kg*ar/area,1)});PC.append([f'{name}_{j}']+[round(float(x),3) for x in g(q-c)]);bpy.data.objects.remove(p)
    dump(o,name,tuple(-c),.12,{'half':[round(float(half[0]),3),round(float(half[2]),3),round(float(half[1]),3)],'kg':kg,'into':PC});shots.append(o)
if P=='a':
    # the bull bar, made here: width 1 m each side of the middle, stretched to each car
    k=mat('acier','#22252a',.35,'metal');MATS['acier']=(lin('#2a2d32'),.38,'metal');L=[]
    for z in(.0,.24,.5):L.append(tube(k,[(-.95,.22,z),(-.86,.05,z),(-.6,0,z),(.6,0,z),(.86,.05,z),(.95,.22,z)],.038,10))
    for x in(-.6,-.22,.22,.6):L.append(tube(k,[(x,.05,-.2),(x,0,-.05),(x,0,.5)],.034,10))
    L.append(box(k,(1.3,.03,.13),(0,.02,-.1)));o=join(L,'buffle')
    for q in shots:q.hide_render=True
    shade(o,None,.3,48);dump(o,'buffle',(0,0,0),.2);shots.append(o)
write('kit-'+P);x=0
for o in shots:
    w=max(v.co.x for v in o.data.vertices)-min(v.co.x for v in o.data.vertices);o.hide_render=False;o.location=(x+w/2,0,0);x+=w+1
bpy.ops.object.select_all(action='DESELECT')
for o in shots:
    for m in o.data.materials:
        if m and m.name.startswith('old_'):pass
photo([],f'out/kit-{P}.jpg',(x/2,-x*1.0,x*.4),(x/2,0,1.2),40,(1100,560));sys.stdout.flush();os._exit(0)
