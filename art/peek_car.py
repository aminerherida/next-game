import bpy,sys,math,collections;sys.path.insert(0,'art');import fetch
from mathutils import Vector
n=sys.argv[-1];bpy.ops.wm.read_factory_settings(use_empty=True);bpy.ops.import_scene.gltf(filepath=fetch.car(n))
M=[o for o in bpy.data.objects if o.type=='MESH'];lo=Vector((9,9,9));hi=-lo
for o in M:
    for c in o.bound_box:
        w=o.matrix_world@Vector(c);lo=Vector(map(min,lo,w));hi=Vector(map(max,hi,w))
print('INFO',n,'box',[round(v,2) for v in lo],[round(v,2) for v in hi],'meshes',len(M),'images',[(i.name,tuple(i.size)) for i in bpy.data.images][:12])
t=collections.Counter()
for o in M:
    o.data.calc_loop_triangles()
    for tr in o.data.loop_triangles: t[o.data.materials[tr.material_index].name if o.data.materials else '-']+=1
print('INFO',n,'tris',sum(t.values()),dict(t))
for m in bpy.data.materials:
    b=m.node_tree and m.node_tree.nodes.get('Principled BSDF')
    if b: print('MAT',m.name,[round(x,2) for x in b.inputs['Base Color'].default_value][:3],round(b.inputs['Metallic'].default_value,2),round(b.inputs['Roughness'].default_value,2),'tex' if b.inputs['Base Color'].is_linked else '')
for o in bpy.data.objects: print('NODE',o.name,o.type,o.parent and o.parent.name,[round(v,2) for v in o.matrix_world.translation])
s=bpy.context.scene;s.render.engine='CYCLES';s.cycles.samples=24;s.cycles.use_denoising=True;s.render.resolution_x=760;s.render.resolution_y=480;s.view_settings.view_transform='AgX'
w=bpy.data.worlds.new('w');s.world=w;w.use_nodes=True;e=w.node_tree.nodes.new('ShaderNodeTexEnvironment');e.image=bpy.data.images.load(bpy.path.abspath('//')+fetch.sky('spiaggia_di_mondello') if False else __import__('os').path.abspath(fetch.sky('spiaggia_di_mondello')));w.node_tree.links.new(e.outputs[0],w.node_tree.nodes['Background'].inputs[0])
bpy.ops.mesh.primitive_plane_add(size=60,location=(0,0,lo.z));g=bpy.data.materials.new('g');g.use_nodes=True;g.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value=(.6,.4,.2,1);bpy.context.object.data.materials.append(g)
c=bpy.data.cameras.new('c');co=bpy.data.objects.new('c',c);s.collection.objects.link(co);s.camera=co;c.lens=42;mid=(lo+hi)/2
import os;os.makedirs('out',exist_ok=True)
for k,d in{'avant':(4.6,-5.6,2.2),'arriere':(-3.8,6.4,3),'dessus':(.01,-.6,11)}.items():
    co.location=mid+Vector(d);co.rotation_euler=(mid-co.location).to_track_quat('-Z','Y').to_euler();s.render.filepath=os.path.abspath(f'out/{n}-{k}.jpg');s.render.image_settings.file_format='JPEG';bpy.ops.render.render(write_still=True)
