import bpy, math, sys, random
from mathutils import Vector
STYLE, SCENE, OUT = sys.argv[1:4]
random.seed(4)
bpy.ops.wm.read_factory_settings(use_empty=True)
sc = bpy.context.scene; col = sc.collection
def rgb(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c) + (1,)
P = dict(
 candy=dict(ground='8FD3FF', slab='FFFFFF', tile='FFF3E4', tile2='FFE3CC', wall='7C5CFF', wall2='9B7BFF', huh='FF6B1A', aha='1F5BFF', a='FF2E63', b='00C896', c='FFB800', wood='FFB65C', wood2='E8862E', deco=['FF8FC7', 'FFFFFF', '7CF0C8', 'FFD94D'], text='FFFFFF', sky='DDF1FF'),
 clay=dict(ground='A9CF86', slab='E9C79B', tile='F6E3C5', tile2='EDD3AE', wall='5E9E63', wall2='78B774', huh='F97C2E', aha='3F72D8', a='E0504F', b='3FA796', c='F0B23C', wood='C98B53', wood2='9A6236', deco=['5E9E63', '7DBB6E', 'F2A65A', 'E98A8A'], text='FFF1D9', sky='FFE9CF'),
 night=dict(ground='2A1F7A', slab='4335A8', tile='5C4DC9', tile2='5042B5', wall='7A5CFF', wall2='8E72FF', huh='FF8A2B', aha='36A3FF', a='FF3D7F', b='1FE5B0', c='FFC93D', wood='FFB563', wood2='D9822F', deco=['6A4DFF', '4B3CC0', '36A3FF', 'FF3D7F'], text='FFE8B0', sky='5B4BD6'))[STYLE]
def mat(h, glow=0., rough=None, coat=None, sss=None, glass=0.):
    m = bpy.data.materials.new('m'); m.use_nodes = True; n = m.node_tree.nodes; b = next(x for x in n if x.type == 'BSDF_PRINCIPLED'); l = m.node_tree.links
    i = b.inputs; i['Base Color'].default_value = rgb(h)
    i['Roughness'].default_value = rough if rough is not None else dict(candy=.22, clay=.72, night=.28)[STYLE]
    i['Coat Weight'].default_value = coat if coat is not None else dict(candy=.8, clay=0, night=.5)[STYLE]; i['Coat Roughness'].default_value = .08
    i['Subsurface Weight'].default_value = sss if sss is not None else dict(candy=.25, clay=.12, night=.1)[STYLE]; i['Subsurface Radius'].default_value = (.12, .06, .05)
    if glass: i['Transmission Weight'].default_value = glass; i['IOR'].default_value = 1.3
    if glow: i['Emission Color'].default_value = rgb(h); i['Emission Strength'].default_value = glow
    if STYLE == 'clay' and not glow:
        t = n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value = 5; t.inputs['Detail'].default_value = 5
        u = n.new('ShaderNodeBump'); u.inputs['Strength'].default_value = .28; u.inputs['Distance'].default_value = .06
        g = n.new('ShaderNodeNewGeometry'); l.new(g.outputs['Position'], t.inputs['Vector'])
        l.new(t.outputs[0], u.inputs['Height']); l.new(u.outputs['Normal'], b.inputs['Normal'])
    return m
cache = {}
def M(h, **k):
    q = (h, tuple(sorted(k.items())))
    if q not in cache: cache[q] = mat(h, **k)
    return cache[q]
def add(me, m, at, par=None, name='o'):
    o = bpy.data.objects.new(name, me); col.objects.link(o); o.location = at
    if m: me.materials.append(m)
    if par: o.parent = par
    return o
def smooth(o):
    for p in o.data.polygons: p.use_smooth = True
def box(at, s, r, m, par=None, rot=0):
    import bmesh
    b = bmesh.new(); bmesh.ops.create_cube(b, size=1)
    for v in b.verts: v.co = Vector((v.co.x * s[0], v.co.y * s[1], v.co.z * s[2]))
    bmesh.ops.bevel(b, geom=b.edges[:], offset=min(r, min(s) * .49), segments=7, profile=.5, affect='EDGES')
    me = bpy.data.meshes.new('b'); b.to_mesh(me); b.free(); o = add(me, m, at, par); smooth(o); o.rotation_euler.z = rot
    return o
def ball(at, r, m, par=None, s=(1, 1, 1)):
    import bmesh
    b = bmesh.new(); bmesh.ops.create_uvsphere(b, u_segments=40, v_segments=24, radius=r)
    me = bpy.data.meshes.new('s'); b.to_mesh(me); b.free(); o = add(me, m, at, par); smooth(o); o.scale = s
    return o
def cyl(at, r, h, bev, m, par=None):
    import bmesh
    b = bmesh.new(); bmesh.ops.create_cone(b, cap_ends=True, segments=64, radius1=r, radius2=r, depth=h)
    bmesh.ops.bevel(b, geom=[e for e in b.edges if abs(e.verts[0].co.z - e.verts[1].co.z) < 1e-4], offset=bev, segments=5, profile=.5, affect='EDGES')
    me = bpy.data.meshes.new('c'); b.to_mesh(me); b.free(); o = add(me, m, at, par); smooth(o); return o
def tube(pts, rad, m, par=None, at=(0, 0, 0), closed=False, n=14):
    """A rounded string through the points; rad may be one number for each point."""
    rs = rad if isinstance(rad, (list, tuple)) else [rad] * len(pts); q = []; N = len(pts)
    for i in range(N if closed else N - 1):
        g = lambda j: j % N if closed else max(0, min(N - 1, j))
        a, b, c, d = (Vector(pts[g(i + k)]) for k in (-1, 0, 1, 2))
        for s in range(n):
            t = s / n; v = .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3); q.append((v, rs[g(i)] * (1 - t) + rs[g(i + 1)] * t))
    if not closed: q.append((Vector(pts[-1]), rs[-1]))
    cu = bpy.data.curves.new('t', 'CURVE'); cu.dimensions = '3D'; cu.bevel_depth = 1; cu.bevel_resolution = 10; sp = cu.splines.new('POLY'); sp.points.add(len(q) - 1); sp.use_cyclic_u = closed; sp.use_smooth = True
    for p, (v, r) in zip(sp.points, q): p.co = (*v, 1); p.radius = r
    o = add(cu, m, at, par)
    if not closed:
        for v, r in (q[0], q[-1]): ball(v, r, m, o)
    return o
def ring(at, r, t, m, par=None): return tube([(math.cos(a * math.pi / 8) * r, math.sin(a * math.pi / 8) * r, 0) for a in range(16)], t, m, par, at, True, 5)
White = lambda: M('FFFFFF', rough=.12, coat=1., sss=0.); Black = lambda: M('140F24', rough=.08, coat=1., sss=0.)
def eyes(par, places, look=(0, 0), r=.15):
    for x, y, z in places:
        ball((x, y, z), r, White(), par); d = Vector((look[0], -1, look[1])).normalized()
        ball(Vector((x, y, z)) + d * r * .62, r * .56, Black(), par); ball(Vector((x, y, z)) + d * r * 1.08 + Vector((r * .2, 0, r * .24)), r * .15, M('FFFFFF', glow=3.), par)
def root(at, s, lean, turn=0.):
    e = bpy.data.objects.new('e', None); col.objects.link(e); e.location = at; e.scale = (s,) * 3; e.rotation_euler = (math.radians(lean), 0, math.radians(turn)); return e
def huh(at, s=1., lean=-24, turn=0, look=(.25, .05)):
    e = root(at, s, lean, turn); m = M(P['huh'])
    tube([(-.33, 0, .98), (-.31, 0, 1.2), (-.13, 0, 1.38), (.12, 0, 1.38), (.33, 0, 1.22), (.34, 0, 1.0), (.2, 0, .82), (.03, 0, .7), (0, 0, .53)], [.16, .175, .185, .185, .18, .17, .16, .15, .14], m, e)
    ball((0, 0, .2), .19, m, e); eyes(e, [(-.13, -.17, 1.33), (.17, -.17, 1.33)], look)
    tube([(-.26, -.2, 1.62), (-.14, -.22, 1.68), (-.03, -.2, 1.66)], .035, Black(), e); tube([(.1, -.2, 1.68), (.2, -.22, 1.74), (.31, -.2, 1.7)], .035, Black(), e); return e
def aha(at, s=1., lean=-24, turn=0, look=(-.25, .05)):
    e = root(at, s, lean, turn); m = M(P['aha'])
    tube([(0, 0, .56), (0, 0, .8), (0, 0, 1.1), (0, 0, 1.36)], [.13, .17, .225, .25], m, e); ball((0, 0, .2), .19, m, e)
    eyes(e, [(-.13, -.19, 1.33), (.15, -.19, 1.33)], look); tube([(-.1, -.235, 1.08), (0, -.245, 1.03), (.1, -.235, 1.08)], .024, Black(), e); return e
def crate(x, y, z=0.):
    m, k = M(P['wood']), M(P['wood2']); box((x, y, z + .37), (.74, .74, .7), .08, m)
    for dx in (-.33, .33): box((x + dx, y, z + .37), (.13, .8, .76), .05, k)
    for dy in (-.33, .33): box((x, y + dy, z + .37), (.8, .13, .76), .05, k)
    for t in (45,): o = box((x, y, z + .7), (.8, .12, .07), .03, k); o.rotation_euler.z = math.radians(t)
def star(at, r, h, m, rot=(0, 0, 0)):
    c = bpy.data.curves.new('s', 'CURVE'); c.dimensions = '2D'; c.fill_mode = 'BOTH'; c.extrude = h; c.bevel_depth = r * .14; c.bevel_resolution = 5; sp = c.splines.new('POLY'); sp.points.add(9); sp.use_cyclic_u = True
    for i, p in enumerate(sp.points): a = math.pi / 2 + i * math.pi / 5; q = r * (.8 if i % 2 == 0 else .42); p.co = (math.cos(a) * q, math.sin(a) * q, 0, 1)
    o = add(c, m, at); o.rotation_euler = rot; return o
def plate(x, y, k, down=False):
    box((x, y, .05), (.82, .82, .1), .05, M('FFFFFF' if STYLE == 'candy' else P['slab']))
    cyl((x, y, .07 if down else .13), .3, .16, .05, M(P[k], glow=2.2 if STYLE == 'night' else .12))
def door(x, y, k, up=True):
    m = M(P[k], glow=.9 if STYLE == 'night' else 0.)
    for d in (-.24, .24): box((x + (d if up else d * 1.8), y, .36), (.45 if up else .14, .5, .72), .11, m)
    if up: ball((x, y - .24, .42), .1, White())
def wall(x, y):
    h = .62 + random.random() * .1; m = M(P['wall'] if random.random() < .6 else P['wall2'])
    box((x, y, h / 2), (.95, .95, h), .2 if STYLE != 'night' else .1, m)
    if STYLE == 'clay':
        for _ in range(3): ball((x + random.uniform(-.25, .25), y + random.uniform(-.25, .25), h), random.uniform(.13, .22), M(P['wall2']))
    if STYLE == 'night' and random.random() < .5: box((x, y, h + .01), (.5, .5, .03), .012, M('8C7BFF', glow=1.6))
def tile(x, y, i): box((x, y, -.09), (.96, .96, .18), .07, M(P['tile'] if i % 2 else P['tile2']))
def home(x, y, k):
    ring((x, y, .04), .33, .06, M(P[k], glow=3. if STYLE == 'night' else .3)); cyl((x, y, .0), .27, .05, .02, M(P[k], glow=.5 if STYLE == 'night' else 0.))
def light(kind, at, energy, size, h, to=(0, 0, 0)):
    l = bpy.data.lights.new('l', kind); l.energy = energy; l.color = rgb(h)[:3]
    if kind == 'AREA': l.size = size
    if kind == 'SUN': l.angle = size
    o = bpy.data.objects.new('l', l); col.objects.link(o); o.location = at; o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
def tree(x, y, s):
    if STYLE == 'clay':
        cyl((x, y, .3 * s), .1 * s, .7 * s, .03, M(P['wood2']))
        for dx, dy, z, r in ((0, 0, .95, .42), (.25, -.08, .75, .3), (-.25, .05, .78, .3)): ball((x + dx * s, y + dy * s, z * s), r * s, M(P['deco'][0]))
    elif STYLE == 'candy':
        cyl((x, y, .4 * s), .05 * s, .9 * s, .02, White()); ball((x, y, 1. * s), .4 * s, M(random.choice(P['deco'])))
    else:
        h = random.uniform(.5, 1.6) * s; o = box((x, y, h / 2), (.35 * s, .35 * s, h), .08, M(random.choice(P['deco']), glow=random.choice([0., 0., 1.6]))); o.rotation_euler.z = random.random()
def scenery(yr):
    for y0, y1, n in yr:
        for _ in range(n): tree(random.uniform(-4.2, 4.2), random.uniform(y0, y1), random.uniform(.7, 1.5))
W, H = 720, 1560
if SCENE == 'level':
    G = ['#.a..#', '.X#.#h', '.#oA.#', 'H..#Xb', '#c#.#.', '..#~.C', '#.!#.#']
    w, h = 6, 7; box((0, 0, -.42), (w + .55, h + .55, .55), .26, M(P['slab']))
    for r, line in enumerate(G):
        for c, t in enumerate(line):
            x, y = c - (w - 1) / 2, (h - 1) / 2 - r
            if t not in '#o': tile(x, y, r + c)
            if t == '#': wall(x, y)
            if t == 'X': crate(x, y)
            if t in 'abc': plate(x, y, t)
            if t in 'AC': door(x, y, t.lower())
            if t == 'h': home(x, y, 'huh')
            if t == '!': home(x, y, 'aha')
            if t == 'o': box((x, y, -.15), (.9, .9, .02), .008, M('1A1030' if STYLE != 'night' else '06041A', rough=.9, coat=0.))
            if t == '~':
                for pts in ([(-.35, .1), (-.1, .02), (.02, .18), (.32, .1)], [(-.1, .02), (-.02, -.18), (.12, -.36)]): tube([(x + a, y + b, .005) for a, b in pts], .018, M(P['wood2'], coat=0.))
            if t == 'H': huh((x, y, 0), .82)
    aha((-1.5, -2.0 + .02, 0), .82)
    scenery([(4.6, 8.2, 11), (-8.2, -5.2, 9)])
    ground = -.7; target = Vector((0, -.2, 0)); dist = 14.9; el = 60
else:
    ground = 0; target = Vector((0, 0, 1.75)); dist = 12.3; el = 12
    f = bpy.data.fonts.load('black.ttf')
    for i, ch in enumerate('NEXT'):
        c = bpy.data.curves.new('n', 'FONT'); c.body = ch; c.font = f; c.size = 1.62; c.extrude = .2; c.bevel_depth = .06; c.bevel_resolution = 6; c.align_x = 'CENTER'
        o = add(c, M(P['text'] if STYLE != 'clay' else P['c'], glow=.5 if STYLE == 'night' else 0.), (-2.1 + i * 1.4, .9, 4.0 + (.12 if i % 2 else 0))); o.rotation_euler = (math.radians(90), math.radians((-5, 4, -3, 6)[i]), 0)
    cyl((0, 0, .12), 2.6, .5, .16, M(P['slab'])); cyl((0, 0, .42), 2.05, .3, .12, M(P['tile']))
    huh((-.85, -.1, .56), 1.55, -4, 8, (.35, 0)); aha((.95, -.1, .56), 1.55, -4, -8, (-.35, 0))
    crate(-2.35, 1.5, 0); star((2.2, -.6, .95), .45, .08, M(P['c']), (math.radians(80), .2, 0)); 
    for _ in range(26):
        x = random.uniform(-5, 5); y = random.uniform(2.2, 7)
        tree(x, y, random.uniform(1., 2.4))
gr = add(bpy.data.meshes.new('g'), None, (0, 0, ground)); s = 60; gr.data.from_pydata([(-s, -s, 0), (s, -s, 0), (s, s, 0), (-s, s, 0)], [], [(0, 1, 2, 3)]); gr.data.materials.append(M(P['ground'], rough=.6, coat=0.))
wo = bpy.data.worlds.new('w'); sc.world = wo; wo.use_nodes = True; bg = next(n for n in wo.node_tree.nodes if n.type == 'BACKGROUND'); bg.inputs[0].default_value = rgb(P['sky']); bg.inputs[1].default_value = dict(candy=.75, clay=.6, night=.7)[STYLE]
if STYLE == 'night':
    light('AREA', (-5, -4, 9), 1700, 4, 'D8CFFF'); light('AREA', (6, 5, 6), 1200, 3, 'FF5FA8'); light('AREA', (0, -9, 5), 800, 5, '9CCBFF')
else:
    light('SUN', (-6, -5, 11), 3.1 if STYLE == 'candy' else 3.4, .12, 'FFF3DD' if STYLE == 'candy' else 'FFDDB0'); light('AREA', (6, -6, 7), 260, 6, 'BFD8FF')
cam = bpy.data.cameras.new('c'); co = bpy.data.objects.new('c', cam); col.objects.link(co); sc.camera = co; e = math.radians(el)
co.location = target + Vector((0, -math.cos(e), math.sin(e))) * dist; co.rotation_euler = (target - co.location).to_track_quat('-Z', 'Y').to_euler(); cam.sensor_fit = 'HORIZONTAL'; cam.sensor_width = 36; cam.lens = 70
# A sky with two colors, seen behind everything.
wn, wl = wo.node_tree.nodes, wo.node_tree.links; tc = wn.new('ShaderNodeTexCoord'); sx = wn.new('ShaderNodeSeparateXYZ'); ra = wn.new('ShaderNodeValToRGB')
wl.new(tc.outputs['Window'], sx.inputs[0]); wl.new(sx.outputs[1], ra.inputs[0]); lo, hi = dict(candy=('FFD3EE', '6FC3FF'), clay=('FFE9C4', '8CCBE8'), night=('FF5FA8', '2B1D8F'))[STYLE]
ra.color_ramp.elements[0].position = .52; ra.color_ramp.elements[0].color = rgb(lo); ra.color_ramp.elements[1].position = .85; ra.color_ramp.elements[1].color = rgb(hi)
b2 = wn.new('ShaderNodeBackground'); b2.inputs[1].default_value = 1.; wl.new(ra.outputs[0], b2.inputs[0]); mx = wn.new('ShaderNodeMixShader'); lp = wn.new('ShaderNodeLightPath'); wl.new(lp.outputs['Is Camera Ray'], mx.inputs[0]); wl.new(bg.outputs[0], mx.inputs[1]); wl.new(b2.outputs[0], mx.inputs[2])
wl.new(mx.outputs[0], next(n for n in wn if n.type == 'OUTPUT_WORLD').inputs[0])
sc.render.engine = 'CYCLES'; cy = sc.cycles; cy.device = 'CPU'; cy.samples = 96; cy.use_denoising = True; cy.max_bounces = 6
sc.render.resolution_x, sc.render.resolution_y = W, H; sc.view_settings.view_transform = 'Khronos PBR Neutral'; sc.render.image_settings.file_format = 'PNG'; sc.render.filepath = OUT
bpy.ops.render.render(write_still=True)
