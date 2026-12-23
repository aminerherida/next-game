# People and animals of the beach, by vinish.dev, CC BY 4.0, changed: lighter, colours on the points, one simple skeleton format.
from forge import *
T=[('homme1','casual-people/man-in-shorts-and-cap',4200),('femme1','casual-people/woman-in-summer-dress',4200),('homme2','*people/casual-man',4200),('femme2','*people/runner-woman',4200),('homme3','casual-people/man-in-polo-shirt',4200),('femme3','casual-people/woman-in-tracksuit',4200),('chien','dogs/labrador-retriever',4200),('flamant','birds/flamingo',3400)]
s=clear();shots=[]
for name,url,tris in T:
    keep=set(shots)
    for o in list(bpy.data.objects):
        if o not in keep:bpy.data.objects.remove(o)
    MATS.clear()
    for m in list(bpy.data.materials):m.name='old_'+m.name
    O=[o for o in bring(url) if o not in keep and o.parent and o.parent.type=='ARMATURE' or o not in keep and any(m.type=='ARMATURE' for m in o.modifiers)];o=O[0];A=next(m.object for m in o.modifiers if m.type=='ARMATURE');A.data.pose_position='REST';bpy.context.view_layer.update();PIX=surfaces();PIX={k:v for k,v in PIX.items() if not k.startswith('old_')}
    J=[(b.name,b.parent.name if b.parent else None,A.matrix_world@b.head_local) for b in A.data.bones];names=[j[0] for j in J]
    M=o.matrix_world.copy();o.parent=None;o.matrix_world=M
    for m in list(o.modifiers):o.modifiers.remove(m)
    bpy.ops.object.select_all(action='DESELECT');o.select_set(True);bpy.context.view_layer.objects.active=o;bpy.ops.object.transform_apply(location=True,rotation=True,scale=True);paintpix(o,PIX,0)
    o.data.calc_loop_triangles();n=len(o.data.loop_triangles);w=o.modifiers.new('w','WELD');w.merge_threshold=.0003;bpy.ops.object.modifier_apply(modifier='w');d=o.modifiers.new('d','DECIMATE');d.ratio=min(1,tris/n);bpy.ops.object.modifier_apply(modifier='d')
    if o.data.has_custom_normals:bpy.ops.mesh.customdata_custom_splitnormals_clear()
    bpy.ops.object.shade_smooth_by_angle(angle=1.1)
    for q in shots:q.hide_render=True
    shade(o,0,.4,64);G={g.index:names.index(g.name) for g in o.vertex_groups if g.name in names};BW=np.zeros((len(o.data.vertices),8),'u1')
    for v in o.data.vertices:
        L=sorted(((g.weight,G[g.group]) for g in v.groups if g.group in G and g.weight>.004),reverse=True)[:4];t=sum(x[0] for x in L) or 1;k=[round(x[0]/t*255) for x in L]
        if k:k[0]+=255-sum(k)
        else:L=[(1,0)];k=[255]
        for i,(x,b) in enumerate(L):BW[v.index,i]=b;BW[v.index,4+i]=k[i]
    zs=[v.co.z for v in o.data.vertices];print('INFO bones',name,round(min(zs),2),round(max(zs),2),[(a,b and names.index(b),[round(c,2) for c in p]) for a,b,p in J],flush=True)
    dump(o,name,(0,0,0),.35,{'tall':round(max(zs),3),'bones':[[a,names.index(b) if b else -1,round(p.x,4),round(p.z,4),round(-p.y,4)] for a,b,p in J]},BW);shots.append(o)
write('people')
for i,o in enumerate(shots):o.hide_render=False;o.location=(i*1.1,0,0)
photo([],'out/people.jpg',(3.9,-8.5,1.9),(3.9,0,.85),45,(1200,420));sys.stdout.flush();os._exit(0)
