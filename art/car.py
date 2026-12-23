# Every vehicle, by vinish.dev (https://vinish.dev/free-3d-models/), CC BY 4.0, changed: lighter, repaintable, shaded hollows; the 4x4 also gets luggage.
# python art/car.py <id>
from forge import *;import collections
ID=sys.argv[1]
# source; half width, wheels (side, front, rear, radius), nose, tail, height, cabin (half width, rear, front); numbers in metres, front positive
T={'citadine':('*realistic-cars/retro-city-car',.80,(.71,1.14,-1.15,.29),1.79,-1.80,1.52,(.6,-1.5,.5)),'buggy':('offroad-4x4s/sand-buggy',1.0,(.98,1.45,-1.45,.42),2.0,-2.05,1.62,(.55,-.8,.5)),
 'pickup':('pickups-and-suvs/work-pickup',.92,(.79,1.44,-2.16,.41),2.4,-3.3,1.78,(.68,-1.,.6)),'car':('offroad-4x4s/ranger-4x4',.9,(.79,1.44,-1.42,.44),2.25,-2.2,2.13,(.68,-1.95,.5)),
 'camion':('garbage-and-street-cleaning/skip-loader-truck',1.2,(1.,2.53,-1.35,.42),3.75,-3.1,2.8,(1.1,-2.6,3.5)),'pompiers':('emergency/fire-engine',1.27,(1.1,2.95,-2.35,.52),4.8,-4.75,2.95,(1.2,-4.6,4.5)),
 'char':('tanks/modern-main-battle-tank',1.85,(1.5,2.4,-2.4,.45),3.7,-3.8,2.4,(1.3,-1.6,1.6))}
url,hx,(wx,wf,wr,rad),nose,back,H,(cx,cb,cf)=T[ID];s=clear();O=bring(url);bpy.context.view_layer.update();surfaces(True)
mid=(wf+wr)/2;up=rad+.328;frame=dict(x=hx,low=.57*rad/.42-up,mid=.57*rad/.42+(H-.57*rad/.42)*.34-up,back=back-mid,nose=nose-mid,cab=[cx,H*.98-up,cb-mid,cf-mid],wx=wx,wf=wf-mid,wr=wr-mid,rad=rad);print('INFO frame',ID,frame)
DROP={'Caliper_Grey','Caliper_Red','Pad','Spring','Damper','Pedal','Speaker','Screens','Screen_Edge','Belt','Belt_Red','Disc_Hat','Bolt','Stripe_Decal','Beacon_Amber'};KEEP={'Gap','Seal','Frit','Glass','Alu'}
cnt=collections.Counter()
def split(o):
    bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o
    if o.data.users>1:o.data=o.data.copy()
    bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM');bpy.ops.object.transform_apply(location=True,rotation=True,scale=True);bpy.ops.object.mode_set(mode='EDIT');bpy.ops.mesh.select_all(action='SELECT');bpy.ops.mesh.separate(type='MATERIAL');bpy.ops.object.mode_set(mode='OBJECT');return list(bpy.context.selected_objects)
def lighten(L,aim=2600):
    out=[]
    for o in L:
        n=o.data.materials[0].name if o.data.materials else 'Dark';o.data.calc_loop_triangles();t=len(o.data.loop_triangles);cnt[n]+=t
        if n in DROP or not t:bpy.data.objects.remove(o);continue
        q=1 if n in KEEP or MATS[n][2]=='paint' or ID=='char' else min(1,(aim/t)**.7)
        if q<.95 and t>300:
            bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o;w=o.modifiers.new('w','WELD');w.merge_threshold=.0004;bpy.ops.object.modifier_apply(modifier='w');d=o.modifiers.new('d','DECIMATE');d.ratio=q;bpy.ops.object.modifier_apply(modifier='d')
            if o.data.has_custom_normals:bpy.ops.mesh.customdata_custom_splitnormals_clear()
            bpy.ops.object.shade_smooth_by_angle(angle=.65)
        out.append(o)
    return out
W0=[o for o in O if re.match('Wheel_(FL|1_Left|Front_L)$',o.name)];others=[o for o in O if o.name.startswith('Wheel_') and o not in W0]
WR=[o for o in O if re.match('Wheel_(RL|2_Left)$',o.name)] if ID in('camion','pompiers') else [];others=[o for o in others if o not in WR]
body=[]
for o in O:
    if not o.name.startswith('Wheel_'):body+=lighten(split(o))
for o in others:bpy.data.objects.remove(o)
wheel=lighten(split(W0[0]),900) if W0 else [];rear=lighten(split(WR[0]),900) if WR else []
glass=[o for o in body if MATS[o.data.materials[0].name][2]=='glass'];B=join([o for o in body if o not in glass],'body');print('INFO counts',ID,dict(cnt.most_common(24)),flush=True)
if ID=='car':
    random.seed(4);extra=[];bpy.context.view_layer.update()
    def top(x,y):
        h=[r[1].z for dx in(-.12,-.06,0,.06,.12) for dy in(-.12,-.06,0,.06,.12) for r in[B.ray_cast(Vector((x+dx,y+dy,5)),Vector((0,0,-1)))] if r[0]];return max(h)
    def bag(col,size,at,yaw=0,puff=.55):
        m=mat('bag'+col,col,.88);sx,sy,sz=[q/2 for q in size];z=top(at[0],at[1])+sz*.96
        bpy.ops.mesh.primitive_cube_add(size=2);o=bpy.context.object;d=o.modifiers.new('s','SUBSURF');d.levels=d.render_levels=4;d.subdivision_type='SIMPLE';bpy.ops.object.modifier_apply(modifier='s');ph=random.random()*9
        for v in o.data.vertices:
            c=v.co.copy();k=max(abs(c.x),abs(c.y),abs(c.z));c=c.lerp(c.normalized()*k*1.18,puff*.55);c*=1+.035*math.sin(c.x*5+ph+c.z*3)*math.sin(c.y*6+ph*2)+.02*math.sin(c.x*13+c.y*11+ph);v.co=(c.x*sx,c.y*sy,c.z*sz)
        for p in o.data.polygons:p.use_smooth=True
        o.data.materials.append(m);o.location=(at[0],at[1],z);o.rotation_euler=(0,0,yaw);extra.append(o)
        for t in(-.45,.45):
            r=[]
            for i in range(17):g=i/16*math.tau;r.append(Vector((t*sx*1.1,math.copysign(abs(math.cos(g))**.55,math.cos(g))*sy*1.03,math.copysign(abs(math.sin(g))**.55,math.sin(g))*sz*1.03)))
            extra.append(tube(mat('strap','#26231f',.8),[Matrix.Rotation(yaw,3,'Z')@p+Vector((at[0],at[1],z)) for p in r],.012,5,False))
    bag('#a88a5c',(.92,.46,.26),(-.04,-.3));bag('#6d6a4b',(.62,.5,.3),(-.3,.25),.08);bag('#b79a6c',(.5,.52,.25),(.33,.24),-.06);bag('#8c6b45',(.5,.62,.24),(.32,.85),.03,.2);bag('#c7b48c',(.56,.42,.22),(-.32,.78),-.05,.3);B=join([B]+extra,'body')
G=join(glass,'glass') if glass else None
for o in[G]+wheel+rear:
    if o:o.hide_render=True
shade(B,0,.9,80);shift=(0,mid,-up);dump(B,'body',shift,.12,{'frame':frame})
if G:
    a=G.data.color_attributes.new('AO','FLOAT_COLOR','CORNER');a.data.foreach_set('color',np.ones(len(a.data)*4,'f4'));dump(G,'glass',shift)
def wh(L,name):
    B.hide_render=True;W=join(L,name);W.hide_render=False;shade(W,None,.35,80);xs=np.array([v.co for v in W.data.vertices]);m=(xs.min(0)+xs.max(0))/2;dump(W,name,(-wx,-m[1],-m[2]),.15);W.hide_render=False;B.hide_render=False;return W
WW=[wh(wheel,'wheel')] if wheel else []
if rear:WW+=[wh(rear,'rear')]
S=B.copy();S.data=B.data.copy();s.collection.objects.link(S);bpy.ops.object.select_all(action='DESELECT');S.select_set(True);bpy.context.view_layer.objects.active=S;w=S.modifiers.new('r','REMESH');w.mode='VOXEL';w.voxel_size=.05 if ID!='pompiers' else .08;bpy.ops.object.modifier_apply(modifier='r');d=S.modifiers.new('d','DECIMATE');d.ratio=min(1,2500/len(S.data.polygons));bpy.ops.object.modifier_apply(modifier='d');S.data.materials.clear();S.data.materials.append(mat('sh','#808080'))
for a in list(S.data.color_attributes):S.data.color_attributes.remove(a)
dump(S,'shadow',shift);bpy.data.objects.remove(S);write(ID)
if G:G.hide_render=False
r=nose-back;m=next((k for k in MATS if MATS[k][2]=='paint'),None);photo([B]+([G] if G else [])+WW,f'out/v-{ID}.jpg',(r*.85,-r*1.05,r*.5),(0,-mid*0,H*.42),38)
sys.stdout.flush();os._exit(0)
