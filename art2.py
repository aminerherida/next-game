import bpy, math, sys, random
from mathutils import Vector
STYLE = sys.argv[1]; PART, PARTS, DIR = int(sys.argv[2]), int(sys.argv[3]), sys.argv[4]; CLAY = STYLE == 'clay'
random.seed(4)
sc = col = None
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

SPR = (1.6, 2.0); PX = 160; EL = math.radians(58)
def fresh(samples=72):
    global sc, col
    cache.clear(); bpy.ops.wm.read_factory_settings(use_empty=True); sc = bpy.context.scene; col = sc.collection; random.seed(4)
    sc.render.engine = 'CYCLES'; sc.cycles.samples = samples; sc.cycles.use_denoising = True; sc.cycles.max_bounces = 6; sc.view_settings.view_transform = 'Khronos PBR Neutral'
def world(color, power, sky=None):
    wo = bpy.data.worlds.new('w'); sc.world = wo; wo.use_nodes = True; n, l = wo.node_tree.nodes, wo.node_tree.links; bg = next(x for x in n if x.type == 'BACKGROUND'); bg.inputs[0].default_value = rgb(color); bg.inputs[1].default_value = power
    if sky:
        tc = n.new('ShaderNodeTexCoord'); sx = n.new('ShaderNodeSeparateXYZ'); ra = n.new('ShaderNodeValToRGB'); l.new(tc.outputs['Window'], sx.inputs[0]); l.new(sx.outputs[1], ra.inputs[0])
        e = ra.color_ramp.elements; e[0].position = .6; e[0].color = rgb(sky[0]); e[1].position = .97; e[1].color = rgb(sky[1])
        b2 = n.new('ShaderNodeBackground'); l.new(ra.outputs[0], b2.inputs[0]); mx = n.new('ShaderNodeMixShader'); lp = n.new('ShaderNodeLightPath'); l.new(lp.outputs['Is Camera Ray'], mx.inputs[0]); l.new(bg.outputs[0], mx.inputs[1]); l.new(b2.outputs[0], mx.inputs[2]); l.new(mx.outputs[0], next(x for x in n if x.type == 'OUTPUT_WORLD').inputs[0])
def light(kind, at, energy, size, h, to=(0, 0, 0)):
    l = bpy.data.lights.new('l', kind); l.energy = energy; l.color = rgb(h)[:3]
    if kind == 'AREA': l.size = size
    if kind == 'SUN': l.angle = size
    o = bpy.data.objects.new('l', l); col.objects.link(o); o.location = at; o.rotation_euler = (Vector(to) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
def camera(at, target, ortho=None, lens=50):
    c = bpy.data.cameras.new('c'); o = bpy.data.objects.new('c', c); col.objects.link(o); sc.camera = o; o.location = at; o.rotation_euler = (Vector(target) - Vector(at)).to_track_quat('-Z', 'Y').to_euler()
    if ortho: c.type = 'ORTHO'; c.sensor_fit = 'VERTICAL'; c.ortho_scale = ortho
    else: c.sensor_fit = 'HORIZONTAL'; c.sensor_width = 36; c.lens = lens
    return c
def render(name, w, h, clear=True):
    r = sc.render; r.resolution_x, r.resolution_y = w, h; r.film_transparent = clear; r.image_settings.file_format = 'PNG'; r.image_settings.color_mode = 'RGBA' if clear else 'RGB'; r.filepath = DIR + '/' + name + '.png'; bpy.ops.render.render(write_still=True)
def catcher(z=0.):
    me = bpy.data.meshes.new('g'); me.from_pydata([(-9, -9, 0), (9, -9, 0), (9, 9, 0), (-9, 9, 0)], [], [(0, 1, 2, 3)]); o = add(me, None, (0, 0, z)); o.is_shadow_catcher = True; return o
def cell(name, build, shadow=True):
    """One thing on one square of a board, seen from above. The depth is stretched so that a square stays square on the screen."""
    fresh(); build()
    e = bpy.data.objects.new('root', None); col.objects.link(e)
    for o in list(col.objects):
        if o != e and not o.parent: o.parent = e
    e.scale = (1, 1 / math.sin(EL), 1)
    if shadow: catcher()
    world('EAF3FF', .8); light('SUN', (-2.6, 1.6, 9), 2.9, .3, 'FFF6E8'); light('AREA', (3, -6, 5), 130, 5, 'DCE8FF')
    d = Vector((0, -math.cos(EL), math.sin(EL))); up = Vector((0, math.sin(EL), math.cos(EL))); t = up * (.65 - .5) * SPR[1]
    camera(t + d * 20, t, SPR[1]); render(name, int(SPR[0] * PX), int(SPR[1] * PX))
def front(name, build, w, h, top, px, shadow=False):
    """Something standing in front of the player: w x h units, with its highest point at z = top."""
    fresh(96); build()
    world('EEF4FF', .85); light('SUN', (-4, -5, 8), 2.7, .2, 'FFF3E2'); light('AREA', (4, -4, 2), 90, 3, 'FFD9EC'); light('AREA', (0, 4, 4), 160, 2, 'FFFFFF')
    if shadow: catcher()
    e = math.radians(8); d = Vector((0, -math.cos(e), math.sin(e))); up = Vector((0, math.sin(e), math.cos(e))); t = up * (top - h / 2); camera(t + d * 20, t, h); render(name, int(w * px), int(h * px))
Gate = ['E2504C', '3FA776', '8E6FD0', 'EE8FB0', 'F2B436'] if CLAY else ['FF2E57', '12C98A', '9A5BFF', 'FF7DC0', 'FFBE1A']
Skin = ['F47A34', '3F74DE', '3FA776', 'EE8FB0', '8E6FD0', 'DB4648', '3FA9C4', '5A5170'] if CLAY else ['FF6B1A', '2A5CFF', '12C98A', 'FF7DC0', '9A5BFF', 'F0304E', '16B4DC', '4A4468']
Pale = 'FBE9CB' if CLAY else 'FFFFFF'
def crate():
    m, k = (M('D79A5E'), M('A86B3A')) if CLAY else (M('FFB866'), M('E98A2E')); box((0, 0, .36), (.72, .72, .68), .08, m)
    for dx in (-.32, .32): box((dx, 0, .36), (.14, .78, .74), .05, k)
    for dy in (-.32, .32): box((0, dy, .36), (.78, .14, .74), .05, k)
    o = box((0, 0, .69), (.8, .13, .07), .03, k); o.rotation_euler.z = math.radians(45)
def wall(c, c2, hedge=False):
    def f():
        box((0, 0, .27), (.95, .95, .56), .17, M(c))
        if hedge:
            for x, y, r in ((-.24, .2, .2), (.2, .24, .22), (.05, -.02, .24), (-.26, -.22, .19), (.25, -.2, .2)): ball((x, y, .5), r, M(c2, rough=.5, coat=.2))
        else: box((0, 0, .53), (.66, .66, .07), .03, M(c2))
    return f
def plate(k, down):
    def f(): box((0, 0, .05), (.84, .84, .12), .05, M(Pale)); cyl((0, 0, .08 if down else .16), .32, .16, .06, M(k, glow=.7 if down else .06))
    return f
def door(k, shut):
    def f():
        for d in (-1, 1):
            box((d * .43, 0, .36), (.12, .5, .76), .05, M(Pale))
            if shut: box((d * .185, 0, .32), (.36, .36, .6), .09, M(k))
            else: box((d * .36, 0, .32), (.07, .36, .6), .03, M(k))
        if not shut: box((0, 0, .015), (.66, .7, .03), .012, M(k, glow=.25))
    return f
def home(k):
    def f(): cyl((0, 0, .03), .4, .07, .03, M(Pale)); ring((0, 0, .08), .34, .055, M(k, glow=.35)); cyl((0, 0, .06), .27, .05, .02, M(k, glow=.2))
    return f
def gate(k):
    def f(): box((0, 0, .02), (.9, .9, .05), .02, M(k, glow=.15)); ring((0, 0, .06), .3, .035, M(Pale))
    return f
def hole():
    box((0, 0, -.02), (.92, .92, .05), .02, M('2A1B52', rough=.8, coat=0.)); box((0, 0, .0), (.74, .74, .03), .012, M('120A2B', rough=.9, coat=0.))
def filled():
    for i in (-1, 0, 1): box((0, i * .28, .02), (.88, .25, .08), .03, M(('D79A5E' if i else 'C58648') if CLAY else ('FFB866' if i else 'F2A04A')))
def crack():
    m = M('8A5A36', coat=0., rough=.8)
    for pts in ([(-.38, .1), (-.12, .02), (.02, .18), (.36, .1)], [(-.12, .02), (-.02, -.16), (.14, -.38)], [(-.02, -.16), (-.24, -.3)]): tube([(a, b, .0) for a, b in pts], .034, m)
def stone(c, c2): return lambda: (cyl((0, 0, .13), .46, .3, .11, M(c)), cyl((0, 0, .29), .35, .05, .02, M(c2)))
def marble(k): return lambda: ball((0, 0, .34), .34, M(k))
def body(who, k):
    P['huh'] = P['aha'] = k
    m = M(k)
    if who == 0: tube([(-.33, 0, .98), (-.31, 0, 1.2), (-.13, 0, 1.38), (.12, 0, 1.38), (.33, 0, 1.22), (.34, 0, 1.0), (.2, 0, .82), (.03, 0, .7), (0, 0, .53)], [.16, .175, .185, .185, .18, .17, .16, .15, .14], m)
    else: tube([(0, 0, .56), (0, 0, .8), (0, 0, 1.1), (0, 0, 1.3)], [.14, .19, .27, .3], m)
    ball((0, 0, .19), .19, m)
def hat(i):
    R, W_, S_, B_, T_ = M('F0304E'), M('FFF3E0'), M('FFC21F'), M('2147D9'), M('2A2444')
    if i == 1: ball((0, 0, 1.5), .36, R, s=(1, 1, .8)); tube([(math.cos(a * math.pi / 8) * .33, math.sin(a * math.pi / 8) * .33, 1.5) for a in range(16)], .075, W_, closed=True, n=5); ball((0, 0, 1.82), .1, W_)
    if i == 2:
        cyl((0, 0, 1.55), .3, .16, .03, S_)
        for a in range(8): x, y = math.cos(a * math.pi / 4) * .27, math.sin(a * math.pi / 4) * .27; tube([(x, y, 1.6), (x * 1.15, y * 1.15, 1.84)], [.07, .03], S_); ball((x * 1.17, y * 1.17, 1.87), .05, R)
    if i == 3:
        tube([(0, 0, 1.52), (.02, 0, 1.75), (.05, 0, 2.02)], [.24, .13, .02], M('12C98A')); ball((.05, 0, 2.05), .08, S_); ring((0, 0, 1.53), .24, .04, W_)
    if i == 4: ball((0, 0, 1.5), .34, B_, s=(1, 1, .75)); box((0, -.36, 1.43), (.66, .5, .11), .05, B_); ball((0, 0, 1.76), .04, W_)
    if i == 5: tube([(math.cos(a * math.pi / 8) * .28, math.sin(a * math.pi / 8) * .28, 1.86) for a in range(16)], .05, M('FFD23F', glow=1.), closed=True, n=5)
    if i == 6: tube([(0, 0, 1.55), (.04, 0, 1.75), (.1, 0, 1.88)], .03, T_); ball((.1, 0, 1.95), .1, M('FF7DC0', glow=.5))
    if i == 7: cyl((0, 0, 1.53), .4, .06, .025, T_); cyl((0, 0, 1.75), .25, .42, .04, T_); cyl((0, 0, 1.6), .26, .09, .02, R)
def star3(k): return lambda: setattr(star((0, 0, 1), .82, .1, M(k)), 'rotation_euler', (math.radians(90), 0, 0))
def star(at, r, h, m):
    c = bpy.data.curves.new('s', 'CURVE'); c.dimensions = '2D'; c.fill_mode = 'BOTH'; c.extrude = h; c.bevel_depth = r * .16; c.bevel_resolution = 6; sp = c.splines.new('POLY'); sp.points.add(9); sp.use_cyclic_u = True
    for i, p in enumerate(sp.points): a = math.pi / 2 + i * math.pi / 5; q = r * (.88 if i % 2 == 0 else .47); p.co = (math.cos(a) * q, math.sin(a) * q, 0, 1)
    return add(c, m, at)
def bulb(): ball((0, 0, 1.15), .52, M('FFD23F', glow=.45)); tube([(0, 0, .75), (0, 0, .5)], [.3, .22], M('FFD23F', glow=.3)); [ring((0, 0, z), .2, .065, M('C9CCE0')) for z in (.42, .3)]; ball((0, 0, .2), .13, M('7A7E9C'))
def chest():
    m, g = M('9A5BFF'), M('FFC21F'); box((0, 0, .45), (1.5, .95, .8), .12, m); o = tube([(-.66, 0, .92), (.66, 0, .92)], .42, m); 
    for x in (-.55, .55): box((x, 0, .45), (.16, 1.02, .86), .05, g); tube([(x - .07, 0, .92), (x + .07, 0, .92)], .455, g)
    box((0, -.02, .88), (1.56, 1.0, .1), .04, g); box((0, -.5, .8), (.32, .14, .36), .06, g); ball((0, -.57, .8), .06, M('5A2BB8'))
def logo():
    f = bpy.data.fonts.load('black.ttf')
    for i, (ch, k) in enumerate(zip('NEXT', (Skin[0], Gate[4], Skin[3], Skin[2]))):
        x = (-1.98, -.72, .6, 1.88)[i]; z = .36 + (.1 if i % 2 else 0); lean = math.radians((-6, 4, -4, 7)[i])
        for grow, dy, kk, ex in ((.075, .1, Pale, .1), (0, 0, k, .2)):
            if ch == 'E':
                # The font closes this letter too much: it is built from four bars instead.
                c = bpy.data.curves.new('e', 'CURVE'); c.dimensions = '2D'; c.fill_mode = 'BOTH'; c.extrude = ex; c.offset = grow; c.bevel_depth = .05; c.bevel_resolution = 6
                q = [(-.45, .05), (.45, .05), (.45, .25), (-.1, .25), (-.1, .43), (.38, .43), (.38, .61), (-.1, .61), (-.1, .79), (.45, .79), (.45, .99), (-.45, .99)]
                sp = c.splines.new('POLY'); sp.points.add(11); sp.use_cyclic_u = True
                for w, v in zip(sp.points, q): w.co = (*v, 0, 1)
                o = add(c, M(kk), (x, dy, z)); o.rotation_euler = (math.radians(88), lean, 0)
                continue
            c = bpy.data.curves.new('n', 'FONT'); c.body = ch; c.font = f; c.size = 1.86; c.extrude = ex; c.offset = grow; c.bevel_depth = .05; c.bevel_resolution = 6; c.align_x = 'CENTER'
            o = add(c, M(kk), (x, dy, z)); o.rotation_euler = (math.radians(88), lean, 0)
# Six lands. sky low, sky high, ground, hills, decor, what grows there.
Lands = dict(
 candy=('FFE1F3', '58B9FF', '8FDCFF', ('B7E8FF', 'FFC7E6', 'C9F5DF'), ('FF7DC0', 'FFFFFF', '4FE0B0', 'FFD23F', '9A7BFF'), 'lolly'),
 meadow=('FFF3C9', '4FB8F0', '8FD35A', ('7CC94C', 'A5DE6B', '5DB65A'), ('4CB45A', '6BCB5C', 'FF8FB0', 'FFC94D'), 'tree'),
 crystal=('FFC9F2', '7A5CFF', 'A98BFF', ('C0A6FF', '8E72FF', 'D9B8FF'), ('5FE3FF', 'FF7DE0', 'FFFFFF', '7A5CFF'), 'crystal'),
 dune=('FFE7A8', 'FF8A5C', 'FFC36B', ('FFB04F', 'FFD58A', 'F79A4B'), ('3DBE8B', 'E8663C', '58D09A', 'FF7D6B'), 'cactus'),
 reef=('B9FFF2', '1590D8', '2FC4C9', ('49D8CC', '1FAFC4', '7FE9D6'), ('FF7D6B', 'FFC94D', 'FF6FB5', 'B07BFF'), 'coral'),
 night=('FF6FB5', '2A1C8C', '4B38B8', ('5E48D6', '3E2C9F', '7A5CFF'), ('5FD6FF', 'FF5FA8', 'FFD23F', '8E72FF'), 'city'))
def grow(kind, deco, x, y, z, s):
    k = random.choice(deco)
    if kind == 'lolly': cyl((x, y, z + .45 * s), .05 * s, .95 * s, .02, M('FFFFFF')); ball((x, y, z + 1.2 * s), .42 * s, M(k)); ring((x, y, z + 1.2 * s), .43 * s, .035 * s, M('FFFFFF')) if random.random() < .4 else 0
    if kind == 'tree':
        if random.random() < .3: cyl((x, y, z + .2 * s), .03 * s, .5 * s, .01, M('4CB45A')); [ball((x + math.cos(a) * .13 * s, y - .02, z + (.5 + math.sin(a) * .13) * s), .085 * s, M(random.choice(deco[2:]) if a == 0 else 'FF8FB0')) for a in [i * 1.2566 for i in range(5)]]; ball((x, y - .07 * s, z + .5 * s), .08 * s, M('FFD23F')); return
        cyl((x, y, z + .3 * s), .1 * s, .7 * s, .03, M('B06A3A')); c = M(random.choice(deco[:2])); [ball((x + a * s, y + b * s, z + h * s), r * s, c) for a, b, h, r in ((0, 0, 1.0, .45), (.28, -.1, .78, .32), (-.28, .05, .8, .32))]
    if kind == 'crystal':
        for a, h, t in ((0, 1.5, 0), (.24, .95, 16), (-.22, 1.1, -14)): o = cyl((x + a * s, y + abs(a) * -.3, z + h * s * .45), .17 * s, h * s, .05 * s, M(k, glow=.12)); o.rotation_euler.y = math.radians(t)
    if kind == 'cactus':
        if random.random() < .35: ball((x, y, z + .1 * s), .4 * s, M('E8663C'), s=(1.2, 1, .8)); return
        c = M(random.choice(('3DBE8B', '58D09A'))); tube([(x, y, z), (x, y, z + 1.2 * s)], .17 * s, c); tube([(x, y, z + .5 * s), (x + .34 * s, y, z + .55 * s), (x + .36 * s, y, z + .95 * s)], .1 * s, c); tube([(x, y, z + .7 * s), (x - .32 * s, y, z + .74 * s), (x - .33 * s, y, z + 1.05 * s)], .09 * s, c); ball((x, y, z + 1.36 * s), .1 * s, M('FF7DC0'))
    if kind == 'coral':
        c = M(k); tube([(x, y, z), (x, y, z + .8 * s)], .12 * s, c)
        for d in (-1, 1): tube([(x, y, z + .35 * s), (x + d * .3 * s, y, z + .6 * s), (x + d * .32 * s, y, z + 1.0 * s)], .09 * s, c); tube([(x, y, z + .75 * s), (x + d * .14 * s, y, z + 1.0 * s), (x + d * .13 * s, y, z + 1.3 * s)], .08 * s, c)
    if kind == 'city': h = random.uniform(.8, 2.2) * s; box((x, y, z + h / 2), (.55 * s, .55 * s, h), .1 * s, M(k, glow=.15)); [box((x + a * s, y - .28 * s, z + h * b), (.12 * s, .03, .12 * s), .01, M('FFF3B0', glow=2.5)) for a in (-.13, .13) for b in (.35, .6, .82)]
def cloud(x, y, z, s, k='FFFFFF'): [ball((x + a * s, y, z + b * s), r * s, M(k, glow=.25)) for a, b, r in ((-.55, 0, .34), (0, .12, .5), (.55, 0, .36), (.2, -.08, .4))]
def land(name, stage):
    lo, hi, gr, hills, deco, kind = Lands[name]; fresh(64); random.seed(len(name) * 7 + 3); night = name == 'night'
    world('DDEBFF' if not night else '9C8CFF', .75 if not night else .6, (lo, hi)); light('SUN', (-6, -5, 9), 2.8 if not night else 1.5, .2, 'FFF1DA' if not night else 'FFC4E8')
    me = bpy.data.meshes.new('g'); me.from_pydata([(-60, -30, 0), (60, -30, 0), (60, 40, 0), (-60, 40, 0)], [], [(0, 1, 2, 3)]); add(me, M(gr, rough=.6, coat=0.), (0, 0, 0))
    for i in range(9): x = -11 + i * 2.8 + random.uniform(-.6, .6); ball((x, 17 + (i % 3) * 3, -1.2), random.uniform(3.2, 4.8), M(hills[i % 3], rough=.55, coat=.1), s=(1.2, .8, .75 + .25 * (i % 2)))
    for x, y in [(random.uniform(-7.5, 7.5), random.uniform(8, 14)) for _ in range(16)]: grow(kind, deco, x, y, 0, random.uniform(1., 1.7))
    # The middle stays calm: that is where the board goes.
    for i in range(10): d = -1 if i % 2 else 1; y = -4.5 + i * 1.25; grow(kind, deco, d * (2.55 + (y + 5) * .13 + random.uniform(0, .5)), y, 0, random.uniform(.75, 1.15))
    for x, z, s in ((-3.4, 9.6, 1.1), (3.2, 11.2, .9), (.4, 12.8, .7)): cloud(x, 16, z, s * 1.5, 'FFFFFF' if not night else 'B49CFF')
    if stage: cyl((0, 1.2, .14), 2.35, .5, .16, M(Pale)); cyl((0, 1.2, .44), 1.9, .3, .12, M('FFE9CF'))
    e = math.radians(20); t = Vector((0, 1, 2.0)); c = camera(t + Vector((0, -math.cos(e), math.sin(e))) * 15, t, lens=62); c.dof.use_dof = True; c.dof.focus_distance = 15; c.dof.aperture_fstop = .22
    render('stage' if stage else f'land_{Mine.index(name)}', 720, 1600, False)
jobs = []
def J(f, *a): jobs.append((f, a))
Mine = ('meadow', 'dune', 'reef') if CLAY else ('candy', 'crystal', 'night')
for n in Mine: J(land, n, False)
J(land, Mine[0], True); J(front, 'logo', logo, 5.9, 2.0, 2.0, 170); J(front, 'chest', chest, 2.5, 1.9, 1.62, 150); J(front, 'bulb', bulb, 1.4, 2.0, 1.8, 130)
for n, k in (('star', 'FFC21F'), ('star_off', '8C86A8')): J(front, n, star3(k), 2.1, 2.1, 2.05, 140)
for w in (0, 1):
    for i, k in enumerate(Skin): J(front, f'body_{w}_{i}', (lambda w=w, k=k: body(w, k)), 1.3, 2.2, 2.15, 200)
for i in range(1, 8): J(front, f'hat_{i}', (lambda i=i: hat(i)), 1.3, 2.2, 2.15, 200)
for n, a in (('twins', ('5FA060', '7DBB74', True)), ('team', ('4E9C94', '73BBB0', True)), ('pink', ('C9799C', 'DD9AB6')), ('wood', ('C98B53', 'DDA873'))) if CLAY else (('twins', ('7A5CFF', '9C84FF')), ('team', ('12AFC0', '4FD6DE')), ('pink', ('FF5FA8', 'FF93C8')), ('wood', ('F0A04B', 'FFC27A'))): J(cell, 'wall_' + n, wall(*a))
J(cell, 'wall_hedge', wall(*(('4C8C4C', '66A85C') if CLAY else ('3FAE55', '62CC62')), True)); J(cell, 'crate', crate); J(cell, 'hole', hole, False); J(cell, 'filled', filled); J(cell, 'crack', crack, False)
for i, k in enumerate(Gate): J(cell, f'plate_{i}_up', plate(k, False)); J(cell, f'plate_{i}_down', plate(k, True)); J(cell, f'door_{i}_shut', door(k, True)); J(cell, f'door_{i}_open', door(k, False))
for i, k in enumerate(Skin[:2]): J(cell, f'home_{i}', home(k)); J(cell, f'pass_{i}', gate(k), False); J(cell, f'marble_{i}', marble(k))
for n, a in (('now', (Skin[0], 'FFB070')), ('done', (Pale, 'FFF6E4')), ('todo', ('C9B79C', 'DDCFB8') if CLAY else ('B9B4D6', 'CFCBE6')), ('duo', (Skin[1], '7FA4F0'))): J(cell, 'stone_' + n, stone(*a))
for i, (f, a) in enumerate(jobs):
    if i % PARTS == PART:
        try: f(*a)
        except Exception as x: print('FAILED', a[0], repr(x), flush=True)
print(len(jobs), 'jobs')
