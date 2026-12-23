from forge import *;import fetch
R=random.Random(7);n3=lambda x,y,z:__import__('mathutils').noise.noise(Vector((x,y,z)))
s=clear();ALL=[]
def wood(c,i): 
    r,g,b=lin(c);k=.72+.5*((i*7919)%97)/97;return mat(f'{c}{i%5}',(r*k,g*k,b*k),.86,'wood')
def done(L,name,ground=None,reach=.7,floor=.1,wear=.25,spread=True):
    o=join(L,name);ph=R.random()*50
    if wear:tint(o,lambda c,i:1-wear*.5+wear*n3(c.x*3+ph,c.y*3,c.z*3)+wear*.6*n3(c.x*11,c.y*11+ph,c.z*11))
    for q in ALL:q.hide_render=True
    shade(o,ground,reach);dump(o,name,(0,0,0),floor);ALL.append(o);return o
WH='#efece2';BL='#2f6fb2'
def canopy(dz=0):
    L=[];N=64;Rr=7;white=mat('toile',WH,.85,'cloth');blue=mat('toile2',BL,.85,'cloth')
    def pt(a,r):sag=abs(math.sin(a*4))**1.0;h=.31-.44*(r/1.27)**1.45-.075*r*r*sag;q=r*(1-.035*sag*r);return(math.cos(a)*q,math.sin(a)*q,h+dz)
    for p in range(8):
        a0=p*math.tau/8;L.append(grid(blue if p%2 else white,lambda u,v,a0=a0:pt(a0+u*math.tau/8,.03+v*1.24),8,Rr,lambda u,v:(u*.9,v*1.2)))
        def val(u,v,a0=a0):x,y,z=pt(a0+u*math.tau/8,1.27);w=1+.035*math.sin(u*math.tau*2+p)*v+.02*v;return(x*w,y*w,z-.17*v-.018*v*abs(math.sin(u*math.pi*3)))
        L.append(grid(blue if p%2 else white,val,12,2))
        rib=[Vector(pt(a0,r))-Vector((0,0,.018)) for r in(.05,.45,.85,1.25)];L.append(tube(mat('baleine','#d8d2c4',.5),rib,.009,4,False));L.append(tube(mat('baleine','#d8d2c4',.5),[(0,0,-.32+dz),Vector(pt(a0,.7))-Vector((0,0,.02))],.008,4,False))
    L.append(tube(mat('bois1','#b98f5e',.6,'wood'),[(0,0,.29+dz),(0,0,.36+dz),(0,0,.4+dz)],[.03,.035,.012],8));L.append(tube(mat('metal','#c9ccce',.35,'metal'),[(0,0,-.37+dz),(0,0,-.29+dz)],.035,10));return L
def pole(dz=0):return[tube(mat('mat','#e9e4d8',.5),[(0,0,-1.15+dz),(0,0,0+dz),(0,0,1.16+dz)],.024,10),tube(mat('metal','#c9ccce',.35,'metal'),[(0,0,-.1+dz),(0,0,.02+dz)],.031,10)]
done(canopy(),'canopy',None,.6,.35,.1);done(pole(),'pole',None,.3,.3,.1);done(canopy(.95)+pole(-.1),'parasol',-1.2,1.4,.3,.1)
FR='#b8885a'
def slats(n,w,l,y0=0,z=0,k=0):return[box(wood(FR,i+k),(w,l/n*.76,.022),(0,y0-l/2+(i+.5)*l/n,z+R.random()*.003),(0,R.uniform(-.01,.01),R.uniform(-.008,.008)),seed=i+k) for i in range(n)]+[box(wood(FR,i+k+3),(.035,l,.03),(x,y0,z-.025),seed=i) for i,x in enumerate((-w*.4,w*.4))]
def cushion(w,l,h,at=(0,0,0),rot=0):
    M=Matrix.Translation(at)@Matrix.Rotation(rot,4,'X');m=mat('coussin','#f1eee6',.92,'cloth');L=[]
    for sg in(1,-1):
        def f(u,v,sg=sg):
            x,y=(u-.5)*2,(v-.5)*2;e=(1-abs(x)**7)*(1-abs(y)**9);seam=min(1,abs(math.sin((v*3)*math.pi))**.35+.25);z=h*.5*(e**.45)*(.72+.28*seam)+.004*n3(u*6,v*9,sg);return M@Vector((x*w/2,y*l/2,sg*z))
        g=grid(m,f,10,20)
        if sg<0:g.data.flip_normals()
        L.append(g)
    return L
done(slats(9,.62,1.15),'bedseat',None,.3);done(slats(6,.62,.72),'bedback',None,.3);done([box(wood(FR,1),(.055,1.1,.055))],'slat',None,.2);done(cushion(.58,1.15,.11),'cushion',None,.3,.3,.08)
bed=slats(9,.62,1.2,-.32,.03);b2=slats(6,.62,.72)
for o in b2:o.matrix_world=Matrix.Translation((0,.56,.2))@Matrix.Rotation(-.0+.55,4,'X')
bed+=b2+cushion(.58,1.16,.1,(0,-.32,.095))+cushion(.58,.74,.1,(0,.53,.265),.55)
for x in(-.3,.3):
    bed.append(box(wood(FR,2),(.045,1.85,.06),(x,-.02,-.02),seed=3))
    for y in(.75,-.75):bed.append(box(wood(FR,4),(.05,.05,.24),(x,y,-.13)))
    bed.append(box(wood(FR,3),(.03,.03,.32),(x*.9,.75,.13),(.35,0,0)))
done(bed,'bed',-.25,.6)
def boat(y0,y1,full=True):
    L=[];ST=7;NS=16;half=2.1
    def sect(y):f=y/half;w=.78*max(0,1-abs(f)**(2.3 if f<0 else 4.5))**.75+.012;keel=-.33+.3*abs(f)**3.2;top=.27+.2*f*f;return w,keel,top
    def pt(y,k,out=0.):w,ke,to=sect(y);a=k*math.pi/2;return Vector(((w*math.sin(a)**.8 if a>0 else 0)*(1+out)+(.0 if a else 0),y,ke+(to-ke)*(1-math.cos(a))**.92))
    for sd in(-1,1):
        for st in range(ST):
            k0,k1=st/ST,(st+1)/ST;m=wood('#8d7a62' if st<ST-1 else '#7a8b8e',st+3)
            for part in range(3):
                def f(u,v,sd=sd,k0=k0,k1=k1,part=part):
                    y=y0+(y1-y0)*u;th=.02+.022*(1-0)
                    if part==0:p=pt(y,k0+(k1-k0+.02)*v);q=Vector((p.x+.022*(1-v),p.y,p.z-.008*(1-v)))
                    elif part==1:p=pt(y,k0);q=Vector((p.x+.022*(1-v),p.y,p.z-.008*(1-v)))
                    else:p=pt(y,k0+(k1-k0)*v);q=Vector((max(0,p.x-.02),p.y,p.z+.012))
                    return Vector((q.x*sd,q.y,q.z))
                if part==1 and st==0:continue
                g=grid(m,f,NS,1,lambda u,v,st=st:(u*(y1-y0)+st*1.7,v*.13+st*.21),True);me=g.data
                want=1 if part<2 else -1;c=me.polygons[NS//2];nx=c.normal.x*sd-(.4 if False else 0)
                if (nx*want if abs(c.normal.x)>.15 else -c.normal.z*want)<0:me.flip_normals()
                L.append(g)
        L.append(tube(wood('#6d5a43',2),[Vector((pt(y0+(y1-y0)*i/14,1).x*sd,y0+(y1-y0)*i/14,pt(y0+(y1-y0)*i/14,1).z+.012)) for i in range(15)],.028,6))
    for i in range(10):
        y=-1.75+i*.39
        if y0<y<y1:L.append(tube(wood('#75624a',i),[Vector((max(0,abs(pt(y,abs(k)).x)-.035)*(1 if k>=0 else -1),y,pt(y,abs(k)).z+.03)) for k in[-.98+j*.196 for j in range(11)]],.018,5))
    for i,y in enumerate((-1.05,-.05,.95)):
        if y0<y<y1:w=sect(y)[0];L.append(box(wood('#9c8159',i),(w*1.86,.24,.035),(0,y,.13),seed=i))
    if full:
        for sd,r in((-1,.1),(1,-.06)):L.append(tube(wood('#a88c62',1),[(sd*.28,-1.3,.17),(sd*.3+r,.7,.18)],.02,6));L.append(box(wood('#a88c62',2),(.13,.55,.018),(sd*.3+r*1.2,.95,.18),(0,0,-r*.5)))
    return L
done(boat(-2.1,2.1),'boat',-.36,.8,.08,.35);h=boat(0,2.1,False)
for o in h:o.matrix_world=Matrix.Translation((0,-1.05,0))@o.matrix_world
for o in h:o.matrix_world=Matrix.Rotation(math.pi,4,'Z')@o.matrix_world
done(h,'hull',None,.6,.1,.35)
done([box(wood('#8d7a62',3),(.14,1.9,.032))],'plank',None,.1,.4,.4);done([box(wood('#9c8159',3),(1.2,.25,.035))],'slab',None,.1,.4,.4)
def side(M,k):
    L=[box(wood('#a07c50',i+k),(.8,.022,.15),(0,0,-.31+i*.155),(0,R.uniform(-.01,.01),0),seed=i+k) for i in range(5)]+[box(wood('#8a683f',i+k),(.09,.03,.78),(x,-.024,0),seed=i+9) for i,x in enumerate((-.35,.35))]
    for o in L:o.matrix_world=M@o.matrix_world
    return L
S0=Matrix.Rotation(math.pi,4,'Z');done(side(S0,0),'side',None,.2)
cr=[]
for i in range(4):cr+=side(Matrix.Rotation(i*math.pi/2,4,'Z')@Matrix.Translation((0,-.39,0)),i*5)
cr+=side(Matrix.Translation((0,0,.39))@Matrix.Rotation(-math.pi/2,4,'X'),21);done(cr,'crate',-.42,.6)
def drum():
    m=mat('tole','#3d7690',.5);N=28;prof=[(.0,.41),(.27,.41),(.285,.44),(.3,.44),(.3,.17),(.314,.155),(.314,.13),(.3,.115),(.3,-.115),(.314,-.13),(.314,-.155),(.3,-.17),(.3,-.44),(.0,-.44)]
    return[grid(m,lambda u,v:(lambda r,z,a:(r*math.cos(a)*(1+.03*n3(math.cos(a)*2,math.sin(a)*2,z*3)),r*math.sin(a)*(1+.03*n3(math.sin(a)*2,5,z*3)),z))(*prof[round(v*(len(prof)-1))],u*math.tau),N,len(prof)-1),tube(m,[(.15,0,.41),(.15,0,.43)],.035,8)]
o=drum();d=join(o,'barrel');bpy.context.view_layer.objects.active=d;d.select_set(True);bpy.ops.object.shade_smooth_by_angle(angle=.6)
bm=bmesh.new();bm.from_mesh(d.data);bmesh.ops.subdivide_edges(bm,edges=[e for e in bm.edges if e.calc_length()>.2],cuts=2,use_grid_fill=True);bmesh.ops.recalc_face_normals(bm,faces=bm.faces);bm.to_mesh(d.data);bm.free()
rust=lin('#8a4a22');base=lin('#3d7690');tint(d,lambda c,i:(lambda k:tuple(1+(r/b-1)*k for r,b in zip(rust,base)))(max(0,min(1,(n3(c.x*5+3,c.y*5,c.z*5)+.5*n3(c.x*14,c.y*14,c.z*14)+(.35 if abs(c.z)>.38 else 0)-.12)*3))))
for q in ALL:q.hide_render=True
shade(d,-.44,.6);dump(d,'barrel',(0,0,0),.1);ALL.append(d)
lp=[(-1.1+i*.2,.05*math.sin(i*.9),.05*math.cos(i*.7)) for i in range(12)]
def bark(m,path,rad,nu,nv,deep,uvk=1):
    def f(u,v):
        c,t=path(v);a=u*math.tau;s1=t.cross(Vector((0,1,.01))).normalized() if abs(t.y)<.9 else t.cross(Vector((1,0,0))).normalized();s2=t.cross(s1);d=s1*math.cos(a)+s2*math.sin(a)
        rid=abs(n3(math.cos(a)*3.1,math.sin(a)*3.1,v*2.2))+.5*abs(n3(math.cos(a)*7,math.sin(a)*7,v*3.7));return c+d*rad(v)*(1-deep*rid+.16*n3(math.cos(a)*.8,math.sin(a)*.8,v*3))
    return grid(m,f,nu,nv,lambda u,v:(v*uvk,u*.9))
lpath=lambda v:(Vector((-1.1+2.2*v,.07*math.sin(v*7),.05*math.cos(v*6))),Vector((1,.07*7/2.2*math.cos(v*7),0)).normalized());lrad=lambda v:(.2-.05*v)*(1 if .012<v<.988 else .0)
done([bark(wood('#a7947b',1),lpath,lrad,26,46,.42,2.2),tube(wood('#a7947b',3),[(.3,0,.1),(.42,.14,.3),(.62,.2,.46)],[.07,.05,.02],7),tube(wood('#a7947b',2),[(-.5,0,0),(-.62,-.24,.12),(-.8,-.36,.3)],[.06,.045,.015],7)],'log',-.2,.5,.1,.5)
done([tube(wood('#75593c',1),[(.012*math.sin(i*2),.012*math.cos(i*3),-1.35+i*.3) for i in range(10)],[.092-.002*i for i in range(10)],9)],'post',-1.2,.4,.2,.4)
done([box(wood('#a08562',2),(2.1,.035,.255))],'wall',None,.1,.6,.45);done([box(wood('#a88f6c',3),(.54,2.42,.035)),box(wood('#a88f6c',1),(.2,2.46,.03),(.14,0,.03)),box(wood('#a88f6c',4),(.05,2.4,.05),(-.22,0,-.035))],'rafter',None,.2,.3,.45)
roof=[]
for i in range(12):roof.append(box(wood('#a88f6c',i),(.335,2.46+R.uniform(-.06,.06),.028),(-1.6+i*.291,R.uniform(-.02,.02),.018*(i%2)),(R.uniform(-.006,.006),R.uniform(-.03,.03),R.uniform(-.008,.008)),seed=i))
for y in(-.9,0,.9):roof.append(box(wood('#7d6344',2),(3.45,.07,.06),(0,y,-.045)))
done(roof,'roof',None,.4,.15,.45)
def palm():
    L=[];P=[];x=0;z=-3.4;a=.02;rad=[];N=34
    for i in range(N+1):t=i/N;P.append((x,0,z));rad.append((.135+.12*(1-t)**2+(.13*(1-t*6) if t<.16 else 0))*(1+.07*(i%2)));x+=math.sin(a)*.2;z+=math.cos(a)*.2;a+=.0095
    PV=[Vector(p) for p in P]
    def ppath(v):q=v*N;i=min(N-1,int(q));return PV[i].lerp(PV[i+1],q-i),(PV[i+1]-PV[i]).normalized()
    def prad(v):q=v*N;i=min(N-1,int(q));b=(.13+.11*(1-v)**2+(.13*(1-v*6) if v<.16 else 0));return b*(1.13-.2*((q*1.6)%1))
    L.append(bark(wood('#8b7356',1),ppath,prad,14,110,.16,7));top=Vector(P[-1]);c1=lambda k:mat('palme%d'%(k%4),['#4f7a30','#5f8a38','#74963f','#466e2c'][k%4],.62,'leaf');dead=mat('palmeseche','#a68a4e',.85,'leaf')
    for k in range(24):
        az=k*2.39996;lvl=k/24;el=1.25-1.75*lvl;old=k>=21
        if old:el=-1.05
        ln=2.75-.5*abs(lvl-.45);pts=[];p=top.copy();e=el;seg=9
        for i in range(seg+1):pts.append(p.copy());p=p+Vector((math.cos(az)*math.cos(e),math.sin(az)*math.cos(e),math.sin(e)))*ln/seg;e-=(.2+.12*lvl)*(1.15 if not old else .3)
        m=dead if old else c1(k);L.append(tube(mat('tige','#8c9a4d',.6,'leaf'),pts[::2]+[pts[-1]],[.026,.02,.015,.011,.007,.003],4,False));V=[];F=[];side0=Vector((-math.sin(az),math.cos(az),0));NL=25
        for j in range(NL):
            u=.1+.9*j/(NL-1);q=u*seg;i=min(seg-1,int(q));b=pts[i].lerp(pts[i+1],q-i);t=(pts[i+1]-pts[i]).normalized();ll=.62*math.sin(math.pi*min(1,u*.86+.13))**.7+.06
            for sd in(-1,1):
                dr=(side0*sd*(.95-.35*u)+t*(.55+.4*u)+Vector((0,0,.12))).normalized();dn=Vector((0,0,-1));w=t*.021;m1=b+dr*ll*.5+dn*ll*.07;tp=b+dr*ll*.88+dn*ll*(.42+.2*R.random());n=len(V);V+=[b-w,b+w,m1-w*.9,m1+w*.9,tp];F+=[(n,n+1,n+3,n+2),(n+2,n+3,n+4)]
        L.append(add('f',V,F,m))
    for k in range(6):bpy.ops.mesh.primitive_uv_sphere_add(segments=10,ring_count=7,radius=.12,location=top+Vector((math.cos(k*1.05)*.2,math.sin(k*1.05)*.2,-.18)));o=bpy.context.object;o.data.materials.append(mat('coco','#7a5a30',.7));bpy.ops.object.shade_smooth();L.append(o)
    return L
done(palm(),'palm',-3.4,1.6,.25,.2)
def agave():
    L=[]
    for k in range(30):
        az=k*2.39996;t=k/30;el=1.35-1.2*t;ln=.34+.22*math.sin(math.pi*min(1,t+.25));m=mat('agave%d'%(k%3),['#51694a','#5f7755','#48603f'][k%3],.55,'leaf');d=Vector((math.cos(az),math.sin(az),0));sd=Vector((-math.sin(az),math.cos(az),0))
        def f(u,v,az=az,el=el,ln=ln,d=d,sd=sd):e=el-.35*v;c=d*math.cos(e)*ln*v+Vector((0,0,math.sin(e)*ln*v));w=.048*(1-v**2.2)*(.55+1.1*v*(1-v)*2)+.001;x=(u-.5)*2;up=d*-math.sin(e)+Vector((0,0,math.cos(e)));return c+sd*x*w+up*(.03*x*x*(1-v))
        L.append(grid(m,f,2,5))
    return L
done(agave(),'agave',0,.5,.12,.15)
bpy.ops.import_scene.gltf(filepath=fetch.model('boulder_01'));o=[x for x in bpy.context.selected_objects if x.type=='MESH'];o=join(o,'rock');im=next(m.image for m in o.data.materials[0].node_tree.nodes if m.type=='TEX_IMAGE' and 'diff' in m.image.name.lower());w=o.modifiers.new('w','WELD');w.merge_threshold=.002;bpy.ops.object.modifier_apply(modifier='w');o.data.calc_loop_triangles();o.modifiers.new('d','DECIMATE').ratio=min(1,3200/len(o.data.loop_triangles));bpy.ops.object.modifier_apply(modifier='d')
if o.data.has_custom_normals:bpy.ops.mesh.customdata_custom_splitnormals_clear()
bpy.ops.object.shade_smooth_by_angle(angle=.9);cs=[v.co for v in o.data.vertices];lo=Vector([min(c[i] for c in cs) for i in range(3)]);hi=Vector([max(c[i] for c in cs) for i in range(3)]);k=1.9/max(hi-lo);mid=(lo+hi)/2
for v in o.data.vertices:v.co=(v.co-mid)*k
w,h=im.size;px=np.array(im.pixels[:],'f4').reshape(h,w,4)[:,:,:3];px=np.where(px<=.04045,px/12.92,((px+.055)/1.055)**2.4);uv=o.data.uv_layers.active.data;a=o.data.color_attributes.new('TINT','FLOAT_COLOR','CORNER')
for l in o.data.loops:u=uv[l.index].uv;y,x=int(u[1]*h)%h,int(u[0]*w)%w;c=px[max(0,y-3):y+4,max(0,x-3):x+4].reshape(-1,3).mean(0);a.data[l.index].color=(*c,1)
o.data.materials.clear();o.data.materials.append(mat('roche',(1.25,1.12,.95),.9))
for q in ALL:q.hide_render=True
shade(o,-.45,1);dump(o,'rock',(0,0,0),.1);ALL.append(o);write('props')
at={'parasol':(-3,1,1.2),'bed':(-1.9,.2,.25),'boat':(1.6,1.2,.36),'crate':(4.3,.6,.42),'barrel':(4.4,-.6,.44),'log':(2.6,-1.5,.2),'palm':(6.2,5,3.4),'agave':(-.3,-1.2,0),'rock':(-4.7,-.4,.4),'hull':(-.2,3.6,.33),'roof':(-6,4.5,2)}
for q in ALL:
    q.hide_render=q.name not in at
    if q.name in at:q.location=at[q.name]
V=[q for q in ALL if q.name in at]
photo(V,'out/objets.jpg',(.4,-9.5,4),(.2,1,.7),34,(1200,680));photo(V,'out/objets-haut.jpg',(0,-3,15),(.2,1,0),34,(1200,680));photo(V,'out/objets-pres.jpg',(-.4,-3.4,1.9),(-.6,1.2,.4),32,(1200,680))
sys.stdout.flush();os._exit(0)
