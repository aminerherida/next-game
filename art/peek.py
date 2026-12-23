# Looks inside the candidate models: size, triangles, separate parts, skeleton; and photographs them.
from forge import *;import fetch
B='https://vinish-models.pages.dev/';M='https://models.vinish.dev/'
L=json.loads(os.environ['LIST'])
for u in L:
    n=u.split('/')[-1]
    try:
        s=clear();p=fetch.save((M if u[0]=='*' else B)+u.lstrip('*')+'.glb',f'src/{n}.glb');bpy.ops.import_scene.gltf(filepath=p);O=[o for o in bpy.data.objects if o.type=='MESH'];bpy.context.view_layer.update()
        P=[o.matrix_world@Vector(c) for o in O for c in o.bound_box];lo=[round(min(q[i] for q in P),2) for i in range(3)];hi=[round(max(q[i] for q in P),2) for i in range(3)];t=0
        for o in O:o.data.calc_loop_triangles();t+=len(o.data.loop_triangles)
        print('INFO',n,round(os.path.getsize(p)/1e6,1),'MB',t,'tris',lo,hi,'arm',[len(a.data.bones) for a in bpy.data.objects if a.type=='ARMATURE'],'mats',len(bpy.data.materials),[(o.name,len(o.data.loop_triangles),[round(v,2) for v in o.matrix_world.translation]) for o in O][:12],flush=True)
        r=max(hi[i]-lo[i] for i in range(3));c=[(a+b)/2 for a,b in zip(lo,hi)];photo([],f'out/{n}.jpg',(c[0]+r*1.0,c[1]-r*1.25,c[2]+r*.65),c,42,(480,320),samples=12)
    except Exception as e:print('INFO',n,'ECHEC',repr(e)[:200],flush=True)
sys.stdout.flush();os._exit(0)
