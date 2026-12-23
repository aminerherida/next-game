# The 4x4: "Ranger 4x4" by vinish.dev (https://vinish.dev/free-3d-models/), CC BY 4.0, changed: lighter, repainted, loaded roof, shaded hollows.
from forge import *;import fetch,collections
s=clear();bpy.ops.import_scene.gltf(filepath=fetch.car('ranger-4x4'))
DROP={'Caliper_Grey','Caliper_Red','Pad','Spring','Damper','Pedal','Speaker','Screens','Screen_Edge','Belt','Belt_Red','Disc_Hat','Bolt','Stripe_Decal','Beacon_Amber'}
EASE={'Gap':.35,'Plastic':.4,'Seal':.4,'Frit':.5,'Chrome':.45,'Trim':.5,'Skin':.25,'Headliner':.3,'Seat_Tan':.45,'Seat_Insert_Tan':.35,'Lamp_Chrome':.5,'LED':.5,'Tube_Black':.6,'Exhaust':.3,'Chassis':.5,'Under':.4,'Tyre_Block':.8,'Tyre':.6,'Sidewall':.6}
for m in bpy.data.materials:
    b=m.node_tree and m.node_tree.nodes.get('Principled BSDF')
    if not b:continue
    c=list(b.inputs['Base Color'].default_value)[:3];r=b.inputs['Roughness'].default_value;me=b.inputs['Metallic'].default_value;n=m.name
    if b.inputs['Base Color'].is_linked:
        im=next((x.image for x in m.node_tree.nodes if x.type=='TEX_IMAGE' and x.image and 'normal' not in x.image.name),None)
        if im:px=np.array(im.pixels[:]).reshape(-1,4)[:,:3];c=list(np.where(px<=.04045,px/12.92,((px+.055)/1.055)**2.4).mean(0))
    k='metal' if me>=.5 else 'matte'
    if n=='Glass':k='glass'
    elif n in('Lens_Red','LED_Red'):k='red';c=(.5,.012,.012)
    elif n in('Lens','Lens_Dim','LED','Projector'):k='lens'
    elif n.startswith('Paint') or n=='Stripe_Green':k='paint';c=lin('#c9c5b8');r=.36
    if n in('Plate',):c=(.7,.68,.6)
    c=[max(x,.012) for x in c];MATS[n]=(tuple(c),r,k)
O={o.name:o for o in bpy.data.objects if o.type=='MESH'};cnt=collections.Counter()
def split(o):
    bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o
    if o.data.users>1:o.data=o.data.copy()
    bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM');bpy.ops.object.transform_apply(location=True,rotation=True,scale=True)
    bpy.ops.object.mode_set(mode='EDIT');bpy.ops.mesh.select_all(action='SELECT');bpy.ops.mesh.separate(type='MATERIAL');bpy.ops.object.mode_set(mode='OBJECT');return list(bpy.context.selected_objects)
def lighten(L):
    keep=[]
    for o in L:
        n=o.data.materials[0].name if o.data.materials else 'Dark';o.data.calc_loop_triangles();cnt[n]+=len(o.data.loop_triangles)
        if n in DROP:bpy.data.objects.remove(o);continue
        q=EASE.get(n,1)
        if q<1 and len(o.data.polygons)>200:
            bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o
            w=o.modifiers.new('w','WELD');w.merge_threshold=.0004;bpy.ops.object.modifier_apply(modifier='w');d=o.modifiers.new('d','DECIMATE');d.ratio=q;bpy.ops.object.modifier_apply(modifier='d')
            if o.data.has_custom_normals:bpy.ops.mesh.customdata_custom_splitnormals_clear()
            bpy.ops.object.shade_smooth_by_angle(angle=.65)
        keep.append(o)
    return keep
body=lighten(split(O['Body'])+split(O['Spare_Wheel'])+split(O['Steering_Wheel']));print('INFO counts',dict(cnt.most_common(60)),flush=True)
for n in('Wheel_FR','Wheel_RL','Wheel_RR'):bpy.data.objects.remove(O[n])
wheel=lighten(split(O['Wheel_FL']))
glass=[o for o in body if o.data.materials[0].name=='Glass'];solid=[o for o in body if o not in glass]
B=join(solid,'body')
# luggage: soft bags, a rolled tent, boxes, straps, laid where the rack really is
bpy.context.view_layer.update();dg=bpy.context.evaluated_depsgraph_get()
def top(x,y):
    h=[]
    for dx in(-.12,-.06,0,.06,.12):
        for dy in(-.12,-.06,0,.06,.12):
            r=B.ray_cast(Vector((x+dx,y+dy,5)),Vector((0,0,-1)))
            if r[0]:h.append(r[1].z)
    return max(h)
print('INFO roof',[(y,[round(top(x,y),2) for x in(-.5,-.25,0,.25,.5)]) for y in(-.6,-.3,0,.3,.6,.9,1.2,1.5,1.8,2.1)],flush=True)
random.seed(4);extra=[]
def bag(col,size,at,yaw=0,puff=.55,name=None):
    m=mat(name or 'bag'+col,col,.88);sx,sy,sz=[q/2 for q in size];z=top(at[0],at[1])+sz*.96;pts=[]
    bpy.ops.mesh.primitive_cube_add(size=2);o=bpy.context.object;d=o.modifiers.new('s','SUBSURF');d.levels=d.render_levels=4;d.subdivision_type='SIMPLE';bpy.ops.object.modifier_apply(modifier='s');ph=random.random()*9
    for v in o.data.vertices:
        c=v.co.copy();k=max(abs(c.x),abs(c.y),abs(c.z));sp=c.normalized()*k*1.18;c=c.lerp(sp,puff*.55);w=.035*math.sin(c.x*5+ph+c.z*3)*math.sin(c.y*6+ph*2)+.02*math.sin(c.x*13+c.y*11+ph)
        c*=1+w;v.co=(c.x*sx,c.y*sy,c.z*sz)
    for p in o.data.polygons:p.use_smooth=True
    o.data.materials.append(m)
    if not o.data.uv_layers:o.data.uv_layers.new(name='uv')
    o.location=(at[0],at[1],z);o.rotation_euler=(0,0,yaw);extra.append(o)
    for t in(-.45,.45):
        st=mat('strap','#26231f',.8);r=[]
        for i in range(17):
            g=i/16*math.tau;cx=math.copysign(abs(math.cos(g))**.55,math.cos(g));cz=math.copysign(abs(math.sin(g))**.55,math.sin(g));r.append(Vector((t*sx*1.1,cx*sy*1.03,cz*sz*1.03)))
        q=tube(st,[Matrix.Rotation(yaw,3,'Z')@p+Vector((at[0],at[1],z)) for p in r],.012,5,False);extra.append(q)
bag('#a88a5c',(.92,.46,.26),(-.04,-.3));bag('#6d6a4b',(.62,.5,.3),(-.3,.25),.08);bag('#b79a6c',(.5,.52,.25),(.33,.24),-.06);bag('#8c6b45',(.5,.62,.24),(.32,.85),.03,.2);bag('#c7b48c',(.56,.42,.22),(-.32,.78),-.05,.3)
B=join([B]+extra,'body')
G=join(glass,'glass') if glass else None
G.hide_render=True
for o in wheel:o.hide_render=True
# finer triangles on wide flat panels so the soft shading has somewhere to live
bm=bmesh.new();bm.from_mesh(B.data)
if not B.data.has_custom_normals:
    e=[x for x in bm.edges if x.calc_length()>.35];bmesh.ops.subdivide_edges(bm,edges=e,cuts=1,use_grid_fill=True);bmesh.ops.triangulate(bm,faces=[f for f in bm.faces if len(f.verts)>4]);bm.to_mesh(B.data)
bm.free();shade(B,0,.9,96)
W=join(wheel,'wheel');W.hide_render=False;c=O['Wheel_FL'].matrix_world.translation if 'Wheel_FL' in bpy.data.objects else Vector((.79,-1.44,.44))
xs=[v.co for v in W.data.vertices];lo=[min(v[i] for v in xs) for i in range(3)];hi=[max(v[i] for v in xs) for i in range(3)];mid=[(a+b)/2 for a,b in zip(lo,hi)];print('INFO wheel box',[round(v,3) for v in lo+hi],flush=True)
B.hide_render=True;shade(W,None,.35,96);B.hide_render=False
dump(B,'body',(0,0,-.75),.12);G.data.color_attributes.new('AO','FLOAT_COLOR','CORNER')
for d in G.data.color_attributes['AO'].data:d.color=(1,1,1,1)
dump(G,'glass',(0,0,-.75));dump(W,'wheel',(-.79,-mid[1],-mid[2]),.15)
# a very light copy that only casts the shadow
S=B.copy();S.data=B.data.copy();s.collection.objects.link(S);bpy.ops.object.select_all(action='DESELECT');S.select_set(True);bpy.context.view_layer.objects.active=S;w=S.modifiers.new('r','REMESH');w.mode='VOXEL';w.voxel_size=.05;bpy.ops.object.modifier_apply(modifier='r');d=S.modifiers.new('d','DECIMATE');d.ratio=min(1,5000/len(S.data.polygons)/2);bpy.ops.object.modifier_apply(modifier='d');S.data.materials.clear();S.data.materials.append(mat('sh','#808080'))
for a in list(S.data.color_attributes):S.data.color_attributes.remove(a)
dump(S,'shadow',(0,0,-.75));bpy.data.objects.remove(S);write('car')
G.hide_render=False
for i,(k,cam) in enumerate({'avant':(4.3,-5.2,2.6),'arriere':(-3.6,5.8,3),'dessus':(.4,-1.2,10)}.items()):photo([B,G,W],f'out/voiture-{k}.jpg',cam,(0,0,1.),40)
sys.stdout.flush();os._exit(0)
