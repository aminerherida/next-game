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

def around(r, z, n=16, dx=0.): return [(dx + math.cos(a * 2 * math.pi / n) * r, math.sin(a * 2 * math.pi / n) * r, z) for a in range(n)]
def flower(at, r, k, c='FFD23F'):
    for a in range(5): ball((at[0] + math.cos(a * 1.2566 + .3) * r * .85, at[1] - .01, at[2] + math.sin(a * 1.2566 + .3) * r * .85), r * .62, M(k), s=(1, .6, 1))
    ball((at[0], at[1] - r * .4, at[2]), r * .5, M(c))
def hat2(i):
    R, W_, S_, B_, T_, L_ = M('F0304E'), M('FFF3E0'), M('FFC21F'), M('2147D9'), M('2A2444'), M('A8652E')
    if i == 8:  # cowboy
        cyl((0, 0, 1.55), .36, .06, .025, L_, None).scale = (1.5, 1, 1); [tube([(x * .4, .2, 1.57), (x * .5, 0, 1.62), (x * .4, -.2, 1.57)], [.03, .055, .03], L_) for x in (-1, 1)]
        ball((-.09, 0, 1.7), .21, L_, s=(1, 1, 1.05)); ball((.09, 0, 1.7), .21, L_, s=(1, 1, 1.05)); cyl((0, 0, 1.61), .27, .08, .02, R)
    if i == 9:  # chef
        cyl((0, 0, 1.6), .27, .24, .03, M('FFFFFF')); [ball((math.cos(a) * .2, math.sin(a) * .2, 1.82), .17, M('FFFFFF')) for a in [k * math.pi / 3 for k in range(6)]]; ball((0, 0, 1.9), .2, M('FFFFFF'))
    if i == 10:  # wizard
        V = M('6A3FD0'); cyl((0, 0, 1.54), .44, .06, .025, V); tube([(0, 0, 1.56), (0, 0, 1.76), (.05, 0, 1.92), (.16, 0, 2.04)], [.27, .19, .1, .03], V); ring((0, 0, 1.6), .27, .04, S_)
        star((-.08, -.24, 1.72), .075, .03, M('FFD23F', glow=.4)).rotation_euler = (math.radians(75), 0, 0); star((.09, -.16, 1.84), .05, .03, M('FFD23F', glow=.4)).rotation_euler = (math.radians(75), 0, 0)
    if i == 11:  # bunny ears
        for x in (-1, 1):
            tube([(x * .13, 0, 1.52), (x * .17, 0, 1.75), (x * .24, 0, 2.0)], [.07, .1, .055], M('FFFFFF')); tube([(x * .135, -.07, 1.62), (x * .175, -.085, 1.77), (x * .225, -.05, 1.94)], [.03, .05, .025], M('FF9CC4'))
        tube([(math.cos(a * math.pi / 8) * .3, 0, 1.36 + math.sin(a * math.pi / 8) * .23) for a in range(9)], .035, M('FF7DC0'))
    if i == 12:  # headphones
        tube([(math.cos(a * math.pi / 8) * .4, 0, 1.33 + math.sin(a * math.pi / 8) * .37) for a in range(9)], .045, T_)
        for x in (-1, 1): ball((x * .42, 0, 1.3), .15, M('12C98A'), s=(.55, 1, 1.1)); ball((x * .37, 0, 1.3), .14, T_, s=(.5, 1, 1.1))
    if i == 13:  # flower crown
        tube(around(.29, 1.53), .035, M('3FA776'), closed=True, n=4)
        for a, k in zip((200, 235, 270, 305, 340), ('FF7DC0', 'FFFFFF', 'FF6B1A', 'FFFFFF', '9A5BFF')): flower((math.cos(math.radians(a)) * .33, math.sin(math.radians(a)) * .33, 1.55), .085, k)
    if i == 14:  # viking
        ball((0, 0, 1.5), .34, M('B9C2D6'), s=(1, 1, .85)); tube(around(.33, 1.5), .055, L_, closed=True, n=4); tube([(0, -.33, 1.52), (0, -.2, 1.74), (0, 0, 1.81)], .035, L_)
        for x in (-1, 1): tube([(x * .33, 0, 1.6), (x * .47, 0, 1.66), (x * .52, 0, 1.88)], [.085, .07, .02], M('FFF3E0'))
    if i == 15:  # graduate
        cyl((0, 0, 1.55), .27, .16, .03, T_); box((0, 0, 1.66), (.6, .6, .05), .02, T_, rot=math.radians(45)); ball((0, 0, 1.7), .035, S_); tube([(0, 0, 1.7), (.27, -.22, 1.69), (.3, -.25, 1.5)], .018, S_); ball((.3, -.25, 1.47), .05, S_)
def hair(i):
    K, Y, G_, O = M('4A2A1C'), M('FFC93D'), M('12C98A'), M('E8622A')
    if i == 16:  # mohawk
        for a in range(7): t = math.radians(150 - a * 20); tube([(math.cos(t) * .26, 0, 1.36 + math.sin(t) * .2), (math.cos(t) * .42, 0, 1.36 + math.sin(t) * (.42 + .1 * math.sin(a / 6 * math.pi)))], [.1, .035], M('FF4FA0'))
    if i == 17:  # curls
        for x, y, z, r in ((-.3, 0, 1.5, .13), (-.18, -.08, 1.62, .15), (0, -.1, 1.68, .16), (.18, -.08, 1.62, .15), (.3, 0, 1.5, .13), (-.1, .05, 1.78, .14), (.1, .05, 1.78, .14), (-.36, 0, 1.36, .1), (.36, 0, 1.36, .1)): ball((x, y, z), r, K)
    if i == 18:  # pigtails
        ball((0, .03, 1.5), .33, Y, s=(1, .9, .72)); tube([(-.26, -.2, 1.55), (-.08, -.3, 1.6), (.12, -.29, 1.57), (.27, -.18, 1.5)], [.04, .07, .07, .04], Y)
        for x in (-1, 1): ball((x * .38, 0, 1.58), .07, M('F0304E')); tube([(x * .42, 0, 1.58), (x * .54, 0, 1.46), (x * .52, 0, 1.24)], [.08, .1, .03], Y)
    if i == 19:  # bun
        ball((0, .03, 1.5), .33, O, s=(1, .9, .75)); ball((0, 0, 1.84), .16, O); ring((0, 0, 1.72), .09, .035, M('12C98A')); tube([(-.27, -.18, 1.5), (-.1, -.3, 1.6), (.1, -.3, 1.6), (.27, -.18, 1.5)], [.04, .065, .065, .04], O)
    if i == 20:  # spikes
        for a in range(6): t = math.radians(160 - a * 28); tube([(math.cos(t) * .24, -.05, 1.38 + math.sin(t) * .17), (math.cos(t) * .5, -.03, 1.4 + math.sin(t) * .48)], [.14, .02], G_)
    if i == 21:  # long hair, seen beside the face
        ball((0, .06, 1.5), .35, K, s=(1, .9, .75))
        for x in (-1, 1): tube([(x * .27, .02, 1.58), (x * .43, .02, 1.36), (x * .42, .02, 1.08), (x * .5, .02, .84)], [.12, .13, .12, .05], K)
        tube([(-.28, -.17, 1.5), (-.02, -.28, 1.64), (.28, -.17, 1.5)], [.05, .075, .05], K)
    if i == 22:  # quiff
        tube([(.28, 0, 1.52), (.1, -.08, 1.62), (-.12, -.12, 1.72), (-.26, -.12, 1.88), (-.1, -.1, 1.96)], [.13, .18, .17, .12, .05], M('2147D9'))
def wear(i):
    R, W_, S_, B_, T_ = M('F0304E'), M('FFF3E0'), M('FFC21F'), M('2147D9'), M('2A2444')
    if i == 1:  # scarf
        tube(around(.17, .68, dx=.02), .078, R, closed=True, n=4); tube([(.1, -.2, .68), (.15, -.25, .52), (.14, -.24, .36)], [.06, .075, .085], R); tube([(.1, -.265, .47), (.2, -.265, .47)], .04, W_); tube([(.085, -.255, .37), (.2, -.255, .37)], .04, W_)
    if i == 2:  # bow tie
        for x in (-1, 1): ball((.03 + x * .13, -.2, .7), .12, M('9A5BFF'), s=(1.05, .5, .95))
        ball((.03, -.24, .7), .06, M('FFC21F'))
    if i == 3:  # cape, behind the hero
        import bmesh
        b = bmesh.new(); rows = []
        for r in range(17):
            v = r / 16; z = .98 - v * .78; w = .2 + .36 * v ** .8; rows.append([b.verts.new((x / 20 * w, .16 + .1 * v + .035 * v * math.cos(x / 20 * 14), z - .03 * v * math.cos(x / 20 * 14))) for x in range(-20, 21)])
        for p, q in zip(rows, rows[1:]):
            for k in range(40): b.faces.new((p[k], p[k + 1], q[k + 1], q[k]))
        me = bpy.data.meshes.new('cape'); b.to_mesh(me); b.free(); o = add(me, R, (0, 0, 0)); smooth(o); s = o.modifiers.new('s', 'SOLIDIFY'); s.thickness = .04
    if i == 13: tube(around(.17, .76, dx=.04), .045, S_, closed=True, n=4); ball((.03, -.22, .73), .07, S_)
    if i == 4:  # tutu
        for z, r, k in ((.5, .27, 'FF9CCB'), (.45, .36, 'FF7DC0'), (.52, .19, 'FFB9DA')): tube([(math.cos(a * math.pi / 24) * r, math.sin(a * math.pi / 24) * r, z + .035 * (-1) ** a) for a in range(48)], .055, M(k), closed=True, n=3)
    if i == 5:  # medal
        for x in (-1, 1): tube([(.03 + x * .15, -.12, .86), (.03 + x * .07, -.22, .7), (.03, -.24, .56)], .038, M('2147D9' if x < 0 else 'F0304E'))
        o = cyl((.03, -.27, .48), .13, .05, .02, S_); o.rotation_euler = (math.radians(90), 0, 0); star((.03, -.31, .48), .08, .02, W_).rotation_euler = (math.radians(90), 0, 0)
    if i == 6:  # swimming ring
        for a in range(8): tube([(math.cos((a + k / 6) * math.pi / 4) * .3, math.sin((a + k / 6) * math.pi / 4) * .3, .5) for k in range(7)], .115, R if a % 2 else M('FFFFFF'), n=3)
    if i == 7:  # flower necklace
        for a in range(9): t = math.radians(180 + a * 22.5); flower((.03 + math.cos(t) * .22, math.sin(t) * .22, .74 - .1 * math.sin(a / 8 * math.pi)), .062, ('FF7DC0', 'FFC21F', 'FFFFFF', '9A5BFF', 'FF6B1A')[a % 5], 'FFF3E0')
def shoes(i):
    W_, T_ = M('FFFFFF'), M('2A2444')
    for x in (0,):
        X = x * .19
        if i == 1: box((X, -.13, .04), (.23, .42, .08), .035, W_); ball((X, -.2, .12), .115, M('F0304E'), s=(1, 1.15, .8)); ball((X, -.02, .15), .105, M('F0304E'), s=(1, 1.1, 1.1)); [tube([(X - .05, -.28 + k * .08, .175 + k * .02), (X + .05, -.28 + k * .08, .175 + k * .02)], .014, W_) for k in range(2)]
        if i == 2: tube([(X, 0, .1), (X, 0, .34)], [.105, .115], M('FFC21F')); ball((X, -.13, .1), .13, M('FFC21F'), s=(1, 1.3, .8)); box((X, -.1, .025), (.26, .42, .05), .02, M('B97A10')); ring((X, 0, .37), .105, .03, M('FFE08A'))
        if i == 3:
            ball((X, -.12, .1), .14, M('FFB3D4'), s=(1, 1.35, .75)); [tube([(X + e * .05, -.1, .18), (X + e * .07, -.08, .33)], [.03, .035], M('FFB3D4')) for e in (-1, 1)]; [ball((X + e * .045, -.27, .15), .016, T_) for e in (-1, 1)]; ball((X, -.31, .115), .022, M('F0304E'))
        if i == 4: box((X * 1.25, -.24, .035), (.3, .5, .05), .02, M('16B4DC')); ball((X, -.02, .1), .11, M('16B4DC'), s=(1, 1.2, .9)); [tube([(X * 1.25 + k * .08, -.12, .065), (X * 1.25 + k * .11, -.46, .06)], .016, M('0E7F9E')) for k in (-1, 0, 1)]
        if i == 5:
            ball((X, -.12, .2), .12, M('9A5BFF'), s=(1, 1.35, .75)); tube([(X, .02, .2), (X, .02, .36)], .1, M('9A5BFF')); box((X, -.1, .115), (.2, .42, .04), .015, W_)
            for y in (-.25, .05): o = cyl((X, y, .055), .055, .15, .015, M('FFC21F')); o.rotation_euler = (0, math.radians(90), 0)
        if i == 6: ball((X * 1.15, -.2, .11), .165, M('F0304E'), s=(1, 1.35, .72)); ball((X, .02, .12), .105, M('FFC21F')); box((X * 1.1, -.14, .02), (.3, .5, .04), .015, T_)
        if i == 7: tube([(X, 0, .14), (X, 0, .36)], [.115, .1], M('C9CCE0')); ball((X, -.12, .15), .125, M('C9CCE0'), s=(1, 1.25, .75)); ring((X, 0, .3), .11, .025, M('F0304E')); tube([(X, 0, .08), (X, 0, -.03)], [.07, .01], M('FF8A1F', glow=2.))

# ---- The wardrobe of 0.12: real clothes, cut for the toy bodies. x to the side, -y to the player, z up.
Ink_, Snow, Navy, Denim, DenimL, Camel, Cream, Grey, Red, Pink, Gold, Brown, Leaf, Sky = ('2A2838', 'FFFFFF', '27386B', '3E6796', '7FA8D2', 'C48A4E', 'F7E9CF', '9AA3B5', 'D8374A', 'F29BB8', 'F4B62E', '7A4A2B', '4C8C5E', '9CC9EC')
def C(h): return M(h, rough=.85 if CLAY else .5, coat=0. if CLAY else .15, sss=.05)
def shell(rows, mats, at=(0, 0, 0), gap=0., pick=None, wave=0., waves=0, flare=0., thick=.035, n=96):
    """A piece of cloth around the body: rows of (z, half width, half depth) from the top down; gap opens the front (degrees)."""
    import bmesh
    b = bmesh.new(); fine = []
    for (p, q) in zip(rows, rows[1:]):
        for s in range(8): t = s / 8; fine.append(tuple(p[i] * (1 - t) + q[i] * t for i in range(3)))
    fine.append(rows[-1]); g = math.radians(gap) / 2; full = 2 * math.pi - 2 * g; vs = []
    for j, (z, rx, ry) in enumerate(fine):
        v = j / (len(fine) - 1); line = []; gg = g * (1 + flare * v)
        for i in range(n + (1 if gap else 0)):
            a = -math.pi / 2 + gg + (2 * math.pi - 2 * gg) * i / n; w = 1 + wave * v * math.cos(a * waves)
            line.append(b.verts.new((math.cos(a) * rx * w, math.sin(a) * ry * w, z)))
        vs.append(line)
    for j in range(len(vs) - 1):
        for i in range(n):
            f = b.faces.new((vs[j][i], vs[j][(i + 1) % len(vs[j])], vs[j + 1][(i + 1) % len(vs[j])], vs[j + 1][i])); f.material_index = pick(j / (len(vs) - 1), i / n) if pick else 0
    bmesh.ops.recalc_face_normals(b, faces=b.faces); me = bpy.data.meshes.new('cloth'); b.to_mesh(me); b.free(); o = add(me, None, at)
    for m in mats: me.materials.append(m)
    smooth(o); s = o.modifiers.new('s', 'SOLIDIFY'); s.thickness = thick; s.offset = 0; return o
def edge(z, rx, ry, r, m, gap=0.):
    g = gap / 2; pts = [(math.cos(math.radians(-90 + g + (360 - 2 * g) * i / 32)) * rx, math.sin(math.radians(-90 + g + (360 - 2 * g) * i / 32)) * ry, z) for i in range(33 if gap else 32)]
    return tube(pts, r, m, closed=not gap, n=3)
def dot(x, z, y, r, m): return ball((x, y, z), r, m, s=(1, .5, 1))
# The clothes follow the sign itself: the bar of the ! that gets thinner, the stem of the ?, and the round dot, always apart.
# For each hero: height, radius of the cloth, how far the stem has bent.
Cut = ([(.5, .172, .0), (.58, .172, .0), (.66, .176, .015), (.72, .18, .04), (.77, .183, .075)], [(.5, .17, 0.), (.6, .184, 0.), (.7, .204, 0.), (.8, .226, 0.), (.92, .25, 0.)])
who = 0
def at(v, more=0.):
    """v goes from 0 (hem) to 1 (collar): height, radius, bend."""
    c = Cut[who]; z = c[0][0] + (c[-1][0] - c[0][0]) * v
    for p, q in zip(c, c[1:]):
        if z <= q[0] + 1e-6: t = max(0, (z - p[0]) / (q[0] - p[0])); return z, (p[1] + (q[1] - p[1]) * t) + more, p[2] + (q[2] - p[2]) * t
def cloth(mats, more=0., lo=0., hi=1., gap=0., pick=None, flare=0., wave=0., waves=0, n=96):
    import bmesh
    b = bmesh.new(); vs = []; g = math.radians(gap) / 2; N = 40
    for j in range(N + 1):
        v = hi + (lo - hi) * j / N; z, r, dx = at(max(v, 0), more); r += flare * max(0, (.45 - v) / .45) ** 1.3; z += min(v, 0) * .3; k = j / N
        vs.append([b.verts.new((dx + math.cos(a) * r * (1 + wave * k * math.cos(a * waves)), math.sin(a) * r * .95 * (1 + wave * k * math.cos(a * waves)), z)) for a in [-math.pi / 2 + g + (2 * math.pi - 2 * g) * i / n for i in range(n + (1 if gap else 0))]])
    for j in range(N):
        for i in range(n): L = len(vs[j]); f = b.faces.new((vs[j][i], vs[j][(i + 1) % L], vs[j + 1][(i + 1) % L], vs[j + 1][i])); f.material_index = pick(j / N, i / n) if pick else 0
    bmesh.ops.recalc_face_normals(b, faces=b.faces); me = bpy.data.meshes.new('cloth'); b.to_mesh(me); b.free(); o = add(me, None, (0, 0, 0))
    for m in mats: me.materials.append(m)
    smooth(o); q = o.modifiers.new('s', 'SOLIDIFY'); q.thickness = .03; q.offset = 0; return o
def hoop(v, r, m, more=0., gap=0.):
    z, R, dx = at(max(v, 0), more); g = gap / 2
    return tube([(dx + math.cos(math.radians(-90 + g + (360 - 2 * g) * i / 32)) * R, math.sin(math.radians(-90 + g + (360 - 2 * g) * i / 32)) * R * .95, z + min(v, 0) * .3) for i in range(33 if gap else 32)], r, m, closed=not gap, n=3)
def on(x, v, more=.02):
    """A place on the front of the cloth: x from -1 to 1 across it."""
    z, R, dx = at(v, more); return (dx + x * R, -R * .95 * math.sqrt(max(.02, 1 - x * x)), z)
def line(pts, r, m, more=.02): return tube([on(x, v, more) for x, v in pts], r, m, n=6)
def pin(x, v, r, m, more=.02): return ball(on(x, v, more), r, m, s=(1, .5, 1))
def sew(x, v, r, m, more=.03): o = star(on(x, v, more), r, .01, m); o.rotation_euler = (math.radians(90), 0, math.asin(max(-1, min(1, x))) * .8); return o
def top(i):
    if i == 1: cloth([C(Snow)]); hoop(1, .02, C('DDE3EE')); hoop(0, .014, C('DDE3EE'))
    if i == 2: cloth([C(Snow), C(Navy)], pick=lambda v, u: int(v * 9) % 2); hoop(1, .02, C(Navy))
    if i == 3: cloth([C(Gold)]); hoop(1, .02, C('D9971A')); sew(0, .5, .075, C(Snow))
    if i == 4:  # hoodie
        cloth([C(Grey)], .012); hoop(1, .05, C('8790A3'), .0); hoop(0, .028, C('8790A3'), .01); line([(-.45, .18), (-.35, .42), (.35, .42), (.45, .18)], .014, C('7A8397'), .03)
        [line([(x * .22, .95), (x * .25, .62)], .012, C(Snow), .045) for x in (-1, 1)]
    if i == 5:  # knitted jumper
        cloth([C(Red)], .01, wave=.02, waves=26); hoop(1, .034, C('B92A3C'), .0); hoop(0, .03, C('B92A3C'), .008); line([(-.9 + k * .15, .5 + (.1 if k % 2 else 0)) for k in range(13)], .012, C(Cream), .025)
    if i == 6: cloth([C(Cream)], .008, wave=.02, waves=30); hoop(1, .036, C('EFDCB9')); hoop(.88, .03, C('EFDCB9'), .006); hoop(0, .028, C('EFDCB9'), .006)
    if i == 7:  # shirt
        cloth([C(Sky)]); line([(0, .92), (0, 0)], .014, C('7FB2DB'), .015); [pin(0, v, .018, C(Snow), .03) for v in (.72, .46, .2)]
        for x in (-1, 1): line([(x * .95, 1), (x * .6, .98), (x * .12, .84)], .032, C('C2E1F7'), .01)
    if i == 8:  # blouse
        cloth([C(Pink)]); hoop(1, .03, C('FBD3DF')); hoop(0, .02, C('FBD3DF')); [tube([on(x * .08, .8, .03), on(x * .5, .9, .04), on(x * .5, .68, .04), on(x * .08, .76, .03)], .018, C('D96F93'), closed=True, n=4) for x in (-1, 1)]; pin(0, .78, .026, C('D96F93'), .05)
    if i in (9, 10):  # dresses: a short bell that opens above the gap
        k = 'FBD04A' if i == 9 else 'B4213F'; cloth([C(k)], hi=1 if i == 9 else .86); cloth([C(k)], .0, lo=-.12, hi=.46, flare=.15, wave=.06, waves=12); hoop(.46, .022, C(Snow if i == 9 else Gold), .008)
        if i == 9: [flower(on(x, v, m), .032, Snow, 'F0703A') for x, v, m in ((-.5, .75, .02), (.35, .8, .02), (-.62, .12, .12), (-.12, .16, .11), (.4, .1, .12), (.05, .62, .02))]
        else: [line([(x * .62, .86), (x * .66, 1.)], .018, C(k), .01) for x in (-1, 1)]; [pin(x, .66 - abs(x) * .1, .016, M(Gold, rough=.3)) for x in (-.4, -.2, 0, .2, .4)]
    if i == 11: cloth([C(Ink_)]); hoop(1, .02, C('45425A')); line([(.2, .78), (-.28, .5), (.18, .5), (-.18, .2)], .017, C(Gold), .022)
def top6(i):
    if i == 12:  # gothic dress
        k = '2B2735'; cloth([C(k)]); cloth([C(k)], .0, lo=-.12, hi=.46, flare=.15, wave=.07, waves=14); hoop(1, .032, C('7A4FB0')); hoop(.46, .02, C('7A4FB0'), .008); [line([(-.22, v), (.22, v - .1)], .01, C('B48BE6'), .024) for v in (.88, .76, .64)]; [line([(.22, v), (-.22, v - .1)], .01, C('B48BE6'), .024) for v in (.88, .76, .64)]; hoop(-.1, .02, C('7A4FB0'), .15)
    if i == 13: cloth([C('C8364A'), C('6E1D2E'), C('2A2838')], pick=lambda v, u: (int(v * 8) % 2) + (int(u * 24) % 2)); hoop(1, .03, C('6E1D2E')); line([(0, .95), (0, 0)], .014, C('2A2838'), .02); [pin(0, v, .017, C(Snow), .035) for v in (.72, .46, .2)]
    if i == 14: cloth([C(h) for h in ('F2705B', 'F7B733', '63BF8A', '4E9BD8', '9B6BD3')], pick=lambda v, u: int(abs(((u - .0 + .5) % 1 - .5) * 9) ** 1 + v * 5 + .5) % 5); hoop(1, .02, C('F7B733'))
    if i == 15: cloth([C('2F9E63')]); hoop(1, .028, C(Snow)); hoop(0, .016, C(Snow)); line([(-.18, .66), (-.1, .72), (-.1, .22)], .022, C(Snow), .02); line([(.1, .7), (.26, .7), (.26, .24), (.1, .24), (.1, .7)], .022, C(Snow), .02)
    if i == 16: cloth([C(Ink_)], .008); hoop(1, .036, C('3A3750')); hoop(.88, .03, C('3A3750'), .006); hoop(0, .024, C('3A3750'), .006)
    if i == 17: cloth([C('29A6A0')]); [flower(on(x, v, .022), .03, h, 'F4B62E') for x, v, h in ((-.55, .7, Snow), (.45, .55, 'FF8FA8'), (-.2, .3, 'FF8FA8'), (.6, .15, Snow), (-.7, .18, 'FFD26B'), (.1, .78, 'FFD26B'))]; [line([(x * .9, 1), (x * .55, .96), (x * .1, .8)], .028, C('1E857F'), .01) for x in (-1, 1)]
def jacket6(i):
    if i == 9: K = C('26232F'); cloth([K], .035, lo=-.12, gap=64, flare=.09); lapels(C('7A4FB0'), .04, .35); hoop(1, .04, K, .02, 60); [pin(x * .72, v, .018, M('D5D9E6', rough=.25), .06) for x in (-1, 1) for v in (.45, .28, .11)]
    if i == 10: cloth([C('2F62C9')], .03, gap=16); hoop(1, .04, C(Snow), .01, 30); hoop(0, .028, C(Snow), .03, 16); [line([(x * .82, .95), (x * .84, .05)], .014, C(Snow), .05) for x in (-1, 1)]; line([(0, .9), (0, .05)], .01, M('D5D9E6', rough=.3), .04)
    if i == 11: K = C('1E1C28'); cloth([K], .035, gap=54); lapels(M('4A465C', rough=.2, coat=.6), .036, .3); pin(.5, .2, .02, M('D5D9E6', rough=.3), .055); line([(.6, .68), (.78, .7)], .02, C(Red), .05)
    if i == 12: cloth([C(Snow)], .035, lo=-.12, gap=50, flare=.05); lapels(C('E3E9F2'), .034, .5); line([(.55, .5), (.85, .5)], .014, C('C6D0DF'), .05); line([(.66, .62), (.66, .48)], .012, C('3F74DE'), .06); line([(.74, .62), (.74, .48)], .012, C(Red), .06)
def bottom6(i):
    if i == 10: [shell([(.35, .13, .125), (.27, .21 + k * .012, .2), (.15 + k * .03, .3 - k * .02, .27 - k * .02)], [C(h)], wave=.09, waves=15 + 2 * k) for k, h in enumerate(('4A3A66', '26232F'))]; belt(.35, .024, C('7A4FB0'), .012)
    def hem(k, c): tube([(0, 0, .12), (0, 0, .03)], [.17, .155], C(k)); edge(.05, .165, .165, .032, C(c))
    if i == 11: wrap(C('6F7F4A'), .345, .04); belt(.33, .022, C('4D5A32')); hem('6F7F4A', '4D5A32'); [box((x * .165, -.12, .2), (.09, .06, .1), .02, C('5E6D3D')) for x in (-1, 1)]
    if i == 12: wrap(C('2F62C9'), .345, .04); belt(.33, .026, C(Snow)); hem('2F62C9', '244E a3'.replace(' ', '')); [tube([(x * dotted(z, .022) * .9, -dotted(z, .022) * .43, z) for z in (.31, .23, .15, .09)], .013, C(Snow), n=5) for x in (-1, 1)]
    if i == 13: wrap(C('3A3848'), .345, .04); belt(.33, .024, C('16151C')); hem('3A3848', '2A2838'); [ball((math.sin(t) * .215, -math.cos(t) * .215, .33), .013, M('D5D9E6', rough=.25)) for t in [k * .3 for k in range(-4, 5)]]; [tube([(-.09, -.19, z), (.03, -.205, z + .012)], .009, C('C9CCE0'), n=4) for z in (.19, .22, .25)]
SleeveTop = {12: ('2B2735', 1, '7A4FB0'), 13: ('C8364A', 1, '6E1D2E'), 14: ('63BF8A', 0, 'F7B733'), 15: ('2F9E63', 0, Snow), 16: (Ink_, 1, '3A3750'), 17: ('29A6A0', 0, '1E857F'), 1: (Snow, 0, 'DDE3EE'), 2: (Snow, 0, Navy), 3: (Gold, 0, 'D9971A'), 4: (Grey, 1, '8790A3'), 5: (Red, 1, 'B92A3C'), 6: (Cream, 1, 'EFDCB9'), 7: (Sky, 1, 'C2E1F7'), 8: (Pink, 0, 'FBD3DF'), 9: ('FBD04A', 0, Snow), 11: (Ink_, 0, '45425A')}
def sleeve(k, long, cuff, fat=1.):
    """Hangs from the shoulder, which is at the origin; the app turns it."""
    end = -.265 if long else -.13
    tube([(0, 0, 0), (0, 0, end / 2), (0, 0, end)], [.078 * fat, .078 * fat, (.07 if long else .084) * fat], C(k)); ring((0, 0, end - .03), .054 * fat, .028 * fat, C(cuff))
def armtop(i): sleeve(*SleeveTop[i], fat=1.1 if i in (4, 5) else 1.)
def lapels(m, r=.03, low=.55): [line([(x * .95, 1), (x * .72, .95), (x * .42, low)], r, m, .045) for x in (-1, 1)]
def jacket(i):
    if i == 1:
        cloth([C(Denim)], .035, gap=66); hoop(0, .026, C('335780'), .035, 66); lapels(C(DenimL), .03, .75)
        for x in (-1, 1): line([(x * .62, .6), (x * .85, .6)], .02, C('335780'), .05); pin(x * .74, .56, .014, C(Gold), .07)
    if i == 2: L = M('353142', rough=.5, coat=.1); cloth([L], .035, gap=70); hoop(0, .024, L, .035, 60); lapels(L, .038, .5); [line([(x * .55, .8), (x * .52, .06)], .011, M('D5D9E6', rough=.25), .06) for x in (-1, 1)]
    if i == 3: cloth([C(Camel)], .035, lo=-.1, gap=60, flare=.05); lapels(C('AD7439'), .038, .5); [pin(x * .68, v, .021, C(Brown), .055) for x in (-1, 1) for v in (.36, .12)]
    if i == 4: Y = M('F8C21C', rough=.3, coat=.4); cloth([Y], .035, lo=-.1, gap=22, flare=.07); hoop(1, .05, Y, .01); [pin(.0, v, .022, C(Snow), .06) for v in (.7, .42, .14)]; [line([(x * .5, .2), (x * .8, .2)], .016, M('E0A50E', rough=.3), .065) for x in (-1, 1)]
    if i == 5: [hoop(v, .056, M('E2493B', rough=.4, coat=.3), .025, 60) for v in (.86, .62, .38, .14)]; hoop(1.0, .042, M('C63A2E', rough=.4), .0, 70)
    if i == 6: cloth([C(Navy)], .035, gap=56); lapels(C('1C294F'), .035, .36); [pin(.52, v, .018, C(Gold), .055) for v in (.24, .06)]; line([(.62, .66), (.8, .66)], .016, C(Snow), .05)
    if i == 7: cloth([C('B4283B')], .035, gap=58); hoop(0, .032, C(Navy), .03, 56); hoop(0, .011, C(Snow), .062, 56); hoop(1, .03, C(Navy), .01, 66); sew(-.72, .6, .05, C(Snow), .06); [pin(.54, v, .015, C(Snow), .055) for v in (.76, .5, .24)]
    if i == 8:
        cloth([C('EFA3B8')], .035, lo=-.1, gap=20, flare=.09); hoop(.42, .022, C('CF6F8C'), .04); [pin(x * .24, v, .019, C(Snow), .06) for x in (-1, 1) for v in (.72, .56)]
        z, R, dx = at(1, .0); [ball((dx + math.cos(a) * R, math.sin(a) * R * .95, z), .058, C('FFF4F0')) for a in [k * math.pi / 7 for k in range(14)]]
SleeveJacket = {9: ('26232F', '7A4FB0'), 10: ('2F62C9', Snow), 11: ('1E1C28', '3A3750'), 12: (Snow, 'E3E9F2'), 1: (Denim, DenimL), 2: ('353142', '4A4558'), 3: (Camel, 'AD7439'), 4: ('F8C21C', 'E0A50E'), 6: (Navy, '1C294F'), 7: ('F6EBD8', Navy), 8: ('EFA3B8', 'FFF4F0')}
def armjacket(i):
    if i == 5: [ball((0, 0, z), .09, M('E2493B', rough=.4, coat=.3), s=(1, 1, .72)) for z in (-.02, -.1, -.18, -.26)]; ring((0, 0, -.31), .054, .028, M('C63A2E', rough=.4))
    else: k, c = SleeveJacket[i]; sleeve(k, 1, c, fat=1.12)
# The dot of the sign wears the bottoms: a ball of radius .19 whose middle is at .19.
def dotted(z, more=.014): return math.sqrt(max(.0001, .19 ** 2 - (z - .19) ** 2)) + more
def wrap(m, hi, lo, more=.014, pick=None, mats=None): return shell([(hi + (lo - hi) * k / 6, dotted(hi + (lo - hi) * k / 6, more), dotted(hi + (lo - hi) * k / 6, more)) for k in range(7)], mats or [m], thick=.02, pick=pick)
def belt(z, r, m, more=.018): return edge(z, dotted(z, more), dotted(z, more), r, m)
def bottom(i):
    def pockets(k): [tube([(x * .15, -.09, .28), (x * .12, -.135, .245), (x * .06, -.165, .27)], .008, C(k), n=4) for x in (-1, 1)]
    def cuffs(k, c): tube([(0, 0, .12), (0, 0, .03)], [.17, .155], C(k)); edge(.05, .165, .165, .032, C(c))
    def buckle(k): box((0, -dotted(.325, .035), .325), (.06, .03, .05), .012, M(k, rough=.3))
    if i == 1: wrap(C('35598C'), .345, .04); belt(.33, .02, C('2B4870')); pockets(Gold); cuffs('35598C', DenimL)
    if i == 2: wrap(C('2B2A38'), .345, .04); belt(.33, .02, C('45425A')); buckle('D5D9E6'); cuffs('2B2A38', '45425A')
    if i == 3: wrap(C('D3B07C'), .345, .04); belt(.33, .022, C(Brown)); buckle(Gold); cuffs('D3B07C', 'BC9660')
    if i == 4: wrap(C('5F8CC0'), .345, .16, .02); belt(.33, .02, C('4A75A8')); belt(.155, .02, C('BFD8EE')); pockets('3E6796')
    if i == 5: wrap(C(Red), .345, .15, .02); belt(.33, .024, C(Snow)); [tube([(x * dotted(z, .022) * .9, -dotted(z, .022) * .43, z) for z in (.31, .23, .15)], .013, C(Snow), n=5) for x in (-1, 1)]
    if i == 6: shell([(.35, .13, .125), (.28, .2, .19), (.15, .285, .255)], [C(Navy)], wave=.07, waves=18); belt(.35, .02, C('1C294F'), .012)
    if i == 7: shell([(.35, .13, .125), (.28, .21, .2), (.145, .31, .275)], [C('F08DB0')], wave=.06, waves=11); belt(.35, .022, C(Snow), .012)
    if i == 8: wrap(C('7E879B'), .345, .04, .018); belt(.33, .026, C('656D80')); [tube([(x * .02, -.175, .32), (x * .045, -.215, .22)], .01, C(Snow)) for x in (-1, 1)]; cuffs('7E879B', '656D80')
    if i == 9: shell([(.35, .13, .125), (.28, .2, .19), (.15, .28, .25)], [C('B4283B'), C('7E1B2B'), C('F0D9A8')], pick=lambda v, u: 2 if (int(u * 60) % 10 == 5 or .44 < v < .53) else 1 if (int(u * 60) % 10 in (0, 1, 2) or .6 < v < .85) else 0, n=120, wave=.03, waves=12); belt(.35, .02, C('7E1B2B'), .012)
def mine(w, f):
    def g():
        global who; who = w; f()
    return g
def cut(f, top=1.3):
    """Nothing behind the middle of the body is kept: the neck and the t-shirt are drawn there by the app."""
    def g(): f(); box((0, .06, top / 2 - .05), (1.2, .02, top), .004, M('000000')).is_holdout = True
    return g
def boot(X, k, h, sole, lace=None, r=.105):
    tube([(X, 0, .1), (X, 0, h)], [r, r * 1.05], C(k)); ball((X, -.12, .1), .118, C(k), s=(1, 1.3, .8)); box((X, -.1, .025), (.24, .42, .05), .02, C(sole))
    if lace: [tube([(X - .045, -.105 - (.05 if z < .2 else 0), z), (X + .045, -.105 - (.05 if z < .2 else 0), z)], .012, C(lace)) for z in (.17, .22, .27) if z < h + .02]
def shoes4(i):
    for x in (0,):
        X = x * .175
        if i == 8: box((X, -.12, .04), (.225, .42, .08), .035, C(Snow)); ball((X, -.18, .12), .112, C(Snow), s=(1, 1.2, .78)); ball((X, -.01, .14), .1, C(Snow), s=(1, 1.1, 1.05)); [tube([(X - .05, -.27 + k * .08, .175 + k * .02), (X + .05, -.27 + k * .08, .175 + k * .02)], .012, C('B9C4D6')) for k in range(2)]; ball((X, .06, .17), .05, C(Leaf))
        if i == 9: boot(X, '2A2833', .24, '16151C', 'D5D9E6')
        if i == 10: boot(X, '8A5530', .3, '4A2C18', 'F0D9A8')
        if i == 11: ball((X, -.12, .075), .12, C(Red), s=(.95, 1.55, .6)); [tube([(X, -.24, .125), (X + e * .04, -.24, .145)], .015, C(Snow)) for e in (-1, 1)]
        if i == 12: box((X, -.12, .025), (.21, .42, .045), .018, C('16151C')); ball((X, -.15, .09), .108, M('2A2028', rough=.2, coat=.8), s=(1, 1.4, .72)); ball((X, .01, .11), .092, M('2A2028', rough=.2, coat=.8), s=(1, 1, .95))
        if i == 13: boot(X, 'D8374A', .26, Snow, Snow, .1); ball((X, -.2, .075), .1, C(Snow), s=(1.05, 1, .62))
def H(h): return M(h, rough=.95, coat=0., sss=.02)
def cap(k, z=1.42, r=.335, h=.27, m=None):
    """A head of hair: a dome that stops above the eyes."""
    m = m or H(k); shell([(z + h * math.cos(a) , r * math.sin(a) + .001, r * .92 * math.sin(a) + .001) for a in [j * math.pi / 2 / 8 for j in range(9)]] , [m], thick=.06); return m
def side(x, end, r, tip):
    X = .53 if who == 0 else .345
    return [(x * .3, -.06, 1.53), (x * (X - .06), -.05, 1.4), (x * X, -.05, 1.24), (x * X, -.05, (1.24 + end) / 2), (x * (X + .01), -.05, end)], [r, r, r, r, tip]
def strands(pts, m):
    for p, r in pts: tube(p, r, m)
def hair4(i):
    if i == 8:  # bob with a fringe
        m = cap('6B3F26'); strands([([(x * .06, -.3, 1.62), (x * .07, -.325, 1.5), (x * .075, -.32, 1.44)], [.05, .05, .03]) for x in range(-3, 4)] + [side(x, 1.12, .075, .05) for x in (-1, 1)], m)
    if i == 9:  # long and blond
        m = cap('F2C45A'); strands([([(-.04, -.24, 1.67), (x * .2, -.27, 1.6), (x * .33, -.15, 1.44)], [.05, .075, .05]) for x in (-1, 1)] + [side(x, .9, .065, .03) for x in (-1, 1)], m)
    if i == 10:  # ponytail
        m = cap('C9562A'); strands([([(-.27, -.17, 1.5), (-.1, -.29, 1.6), (.12, -.28, 1.61), (.28, -.16, 1.52)], [.04, .06, .06, .04]), ([(.16, .05, 1.72), (.36, .02, 1.74), (.5, 0, 1.52), (.46, 0, 1.24)], [.07, .1, .1, .025])], m); ball((.2, .03, 1.74), .075, H(Leaf))
    if i == 11:  # short, side parting
        m = cap('4A2D1E', h=.29); strands([([(-.2, -.2, 1.62), (.0, -.3, 1.66), (.2, -.27, 1.6), (.31, -.14, 1.48)], [.05, .09, .08, .04]), ([(-.2, -.2, 1.62), (-.3, -.13, 1.5)], [.05, .04])], m)
    if i == 12:  # afro
        m = H('35231D'); ball((0, .06, 1.56), .36, m, s=(1.12, .7, .95))
        for r_, n_ in ((.4, 19), (.3, 14), (.19, 9), (.07, 4)):
            for a in range(n_):
                t = math.radians(-22 + 224 * a / (n_ - 1)); x, z = math.cos(t) * r_, 1.55 + math.sin(t) * r_ * .92
                if not (abs(x) < .3 and z < 1.52): ball((x, -.2 + r_ * .35, z), .078, m)
        for x in range(-3, 4): ball((x * .088, -.28, 1.545 + .012 * (3 - abs(x))), .066, m)
    if i == 13:  # two braids
        m = cap('3A2319'); strands([([(0, -.27, 1.66), (x * .18, -.27, 1.58), (x * .31, -.14, 1.45)], [.045, .06, .045]) for x in (-1, 1)], m)
        for x in (-1, 1): X = .52 if who == 0 else .36; [ball((x * (X + .015 * (k % 2)), -.06, 1.34 - k * .075), .06, m, s=(1, 1, .85)) for k in range(5)]; ball((x * X, -.06, .965), .04, H(Red)); ball((x * X, -.06, .915), .045, m)
    if i == 14:  # long, black, straight
        m = H('2A2540'); cap('', m=m); strands([([(x * .062, -.3, 1.62), (x * .068, -.325, 1.5), (x * .07, -.32, 1.45)], [.045, .045, .035]) for x in range(-4, 5)] + [side(x, .92, .062, .055) for x in (-1, 1)], m)
    if i == 15:  # short and messy
        m = cap('E9B949', h=.25); random.seed(8); strands([([(math.cos(t) * .2, -.14, 1.5 + math.sin(t) * .13), (math.cos(t) * .33, -.17, 1.5 + math.sin(t) * .24), (math.cos(t) * .4 + .04, -.17, 1.5 + math.sin(t) * .33)], [.08, .065, .018]) for t in [math.radians(a) for a in range(8, 180, 21)]] + [([(x * .09, -.28, 1.63), (x * .1 + .03, -.33, 1.5)], [.055, .018]) for x in (-2, -1, 0, 1, 2)], m)
def hair6(i):
    if i == 16:  # long, black, with violet ends
        m = cap('241F30'); strands([([(x * .062, -.3, 1.62), (x * .068, -.325, 1.5), (x * .07, -.32, 1.44)], [.045, .045, .035]) for x in range(-4, 5)] + [side(x, .98, .065, .06) for x in (-1, 1)], m); X = .54 if who == 0 else .355; [tube([(x * X, -.05, 1.02), (x * X, -.05, .84)], [.066, .03], H('8A5BD0')) for x in (-1, 1)]
    if i == 17: m = cap('F58FB8'); strands([([(x * .06, -.3, 1.62), (x * .07, -.325, 1.5), (x * .075, -.32, 1.44)], [.05, .05, .03]) for x in range(-3, 4)] + [side(x, 1.1, .08, .06) for x in (-1, 1)], m)
    if i == 18:  # dreadlocks and beads
        m = cap('4A3021'); X = .5 if who == 0 else .33; strands([([(x * (.05 + k * .06), -.26 + k * .04, 1.66), (x * (X * .75 + k * .02), -.12, 1.5), (x * (X + k * .045 - .04), -.06, 1.25), (x * (X + k * .05 - .04), -.06, 1.0 + k * .05)], [.045, .042, .038, .03]) for x in (-1, 1) for k in range(3)], m); [ball((x * (X + k * .05 - .04), -.09, 1.06 + k * .05), .042, C(h), s=(1, 1, .7)) for x in (-1, 1) for k, h in enumerate(('F4B62E', 'E8384F', '3FA9C4'))]; line_ = edge(1.56, .33, .31, .035, C('E8384F'))
def behind(i):
    if i == 9: shell([(1.6, .24, .1), (1.4, .38, .13), (1.1, .4, .13), (.86, .42, .12), (.76, .36, .1)], [H('DDAA3E')], wave=.05, waves=16)
    if i == 14: shell([(1.6, .24, .1), (1.4, .37, .13), (1.1, .4, .13), (.78, .41, .12)], [M('1D1930', rough=.7, coat=0.)])
    if i == 8: shell([(1.6, .24, .1), (1.4, .36, .13), (1.1, .37, .12), (1.0, .3, .1)], [H('55301C')])
# One shoe under one dot. The dot is the trousers: it stands on the opening of the shoe and touches it, nothing more. How high each shoe lifts it (the app has the same list):
Lift = {1: .125, 2: .18, 3: .14, 4: .125, 5: .18, 6: .125, 7: .18, 8: .125, 9: .18, 10: .18, 11: .056, 12: .115, 13: .18, 14: .195, 15: .095}
def spline(rows, v):
    for k in range(len(rows) - 1):
        if v <= rows[k + 1][0] or k == len(rows) - 2:
            a, b, c, d = rows[max(0, k - 1)], rows[k], rows[k + 1], rows[min(len(rows) - 1, k + 2)]; t = max(0, min(1, (v - b[0]) / (c[0] - b[0])))
            return [max(.004, .5 * (2 * b[q] + (c[q] - a[q]) * t + (2 * a[q] - 5 * b[q] + 4 * c[q] - d[q]) * t * t + (3 * b[q] - a[q] - 3 * c[q] + d[q]) * t ** 3)) for q in (1, 2)]
def last(rows, m, low=.045, grow=0., flat=None, p=.8, a=None, b=None):
    """The body of a shoe: rows of (how far to the toe, half width, height), heel first. grow makes it wider, flat gives it one height (a sole)."""
    import bmesh
    B = bmesh.new(); vs = []; N, n = 60, 40; v0, v1 = rows[0][0], rows[-1][0]; A = v0 if a is None else a; Z = v1 if b is None else b; pw = lambda x, e: math.copysign(abs(x) ** e, x)
    for k in range(N + 1):
        t = .5 - .5 * math.cos(math.pi * k / N); v = A + (Z - A) * t; w, h = spline(rows, v); w += grow; top_ = flat if flat else h + grow; mid = low + (top_ - low) * .4; v = v + (grow if v > (v0 + v1) / 2 else -grow) * abs(2 * t - 1) ** 3
        vs.append([B.verts.new((w * pw(math.cos(q), p), -v, mid + (top_ - mid) * pw(math.sin(q), .85 if not flat else .5) if math.sin(q) >= 0 else mid + (mid - low) * pw(math.sin(q), .4))) for q in [2 * math.pi * z / n for z in range(n)]])
    for k in range(N):
        for z in range(n): B.faces.new((vs[k][z], vs[k][(z + 1) % n], vs[k + 1][(z + 1) % n], vs[k + 1][z]))
    B.faces.new(vs[0]); B.faces.new(vs[-1]); bmesh.ops.recalc_face_normals(B, faces=B.faces); me = bpy.data.meshes.new('shoe'); B.to_mesh(me); B.free(); o = add(me, m, (0, 0, 0)); smooth(o); return o
def shaft(h, m, r=.205, rim=None, low=.1):
    shell([(h, r + .004, r + .004), (.24, r, r), (low, r - .02, r - .02)], [m], thick=.03); edge(h, r + .004, r + .004, .024, rim or m)
def up(rows, x, v, more=.006):
    """A place on the top of the shoe: x from -1 to 1 across."""
    w, h = spline(rows, v); mid = .045 + (h - .045) * .4; return (x * w, -v, mid + (h - mid) * (1 - abs(x) ** 2.5) ** .4 + more)
def flank(rows, v, z, more=.006): w, h = spline(rows, v); return (-w - more, -v, z)
def laces(rows, m, vs=(.17, .225, .28), r=.011, x=.42): [tube([up(rows, -x, v, .008), up(rows, 0, v, .012), up(rows, x, v, .008)], r, m, n=5) for v in vs]
Low = [(-.245, .03, .1), (-.235, .11, .17), (-.17, .175, .215), (-.05, .205, .23), (.08, .205, .23), (.17, .188, .2), (.27, .172, .165), (.35, .14, .14), (.405, .085, .11), (.42, .02, .08)]
Flat_ = [(-.245, .03, .08), (-.235, .11, .125), (-.17, .17, .145), (-.05, .195, .145), (.08, .195, .145), (.17, .18, .14), (.27, .155, .13), (.36, .115, .115), (.41, .07, .095), (.425, .02, .07)]
Slim = [(-.24, .03, .1), (-.23, .105, .17), (-.17, .17, .205), (-.05, .198, .215), (.08, .198, .215), (.17, .178, .185), (.27, .15, .15), (.37, .11, .125), (.44, .065, .1), (.46, .02, .075)]
Big = [(-.245, .03, .1), (-.235, .11, .17), (-.17, .175, .215), (-.05, .205, .23), (.08, .2, .23), (.17, .2, .225), (.28, .245, .26), (.38, .245, .265), (.47, .18, .21), (.51, .04, .13)]
def foot(i):
    W = C(Snow)
    if i == 1: last(Low, C('E8384F')); last(Low, W, 0, .018, .075, .75); last(Low, W, .04, .006, a=.33); laces(Low, W); tube([flank(Low, v, z) for v, z in ((-.12, .1), (.0, .15), (.12, .1))], .014, W)
    if i == 2: Y = M('FFC21F', rough=.35, coat=.4); last(Low, Y); shaft(.28, Y, rim=M('FFE08A', rough=.4)); last(Low, M('D99A12', rough=.5), 0, .016, .06, .75)
    if i == 3:
        P = C('FFB3D4'); last(Big, P, .0); edge(.225, .2, .2, .045, W); [tube([up(Big, e * .5, .3), (e * .15, -.27, .4), (e * .17, -.24, .5)], [.035, .045, .035], P) for e in (-1, 1)]; [ball(up(Big, e * .45, .43, .004), .021, M('2A2444')) for e in (-1, 1)]; ball((0, -.51, .15), .03, M('F0304E'))
    if i == 4: T = M('16B4DC', rough=.35, coat=.4); last(Low, T); box((0, -.36, .03), (.42, .42, .04), .02, T); [tube([(k * .09, -.3, .07), (k * .15, -.57, .055)], .016, M('0E7F9E')) for k in (-1, 0, 1)]; edge(.21, .2, .2, .022, M('0E7F9E'))
    if i == 5:
        V = M('9A5BFF', rough=.45); g = last(Low, V, .1); shaft(.28, V, rim=W, low=.12); box((0, -.09, .095), (.26, .56, .03), .013, W); laces(Low, W); z = [cyl((x, y, .045), .045, .07, .012, M('FFC21F')) for x in (-.1, .1) for y in (.1, -.28)]
        for o in z: o.rotation_euler = (0, math.radians(90), 0)
    if i == 6: last(Big, M('F0304E', rough=.4, coat=.3)); last(Big, M('FFC21F'), .04, .006, b=.02); last(Big, M('2A2444'), 0, .014, .055, .75); [ball(up(Big, x, v), .024, W, s=(1, 1, .5)) for x, v in ((-.5, .32), (0, .4), (.45, .3), (-.1, .27))]
    if i == 7:
        S = M('C9CCE0', rough=.25, coat=.6); last(Low, S, .075); shaft(.28, S, rim=M('F0304E')); [tube([(x * .2, .1, .3), (x * .3, .16, .12)], [.03, .02], M('F0304E')) for x in (-1, 1)]; edge(.14, .19, .2, .016, M('F0304E')); [tube([(0, y, .08), (0, y, .0)], [.06, .012], M('FF8A1F', glow=2.)) for y in (.1, -.24)]
    if i == 8: last(Low, W); last(Low, C('DCE3EE'), 0, .018, .075, .75); laces(Low, C('A9B6CB')); [tube([flank(Low, v, .19), flank(Low, v + .05, .09)], .013, C('5B8FD6'), n=4) for v in (-.02, .05, .12)]; edge(.225, .198, .198, .02, C('DCE3EE'))
    if i == 9: K = M('2A2833', rough=.5, coat=.15); last(Low, K); shaft(.28, K, rim=C('45425A')); last(Low, C('16151C'), 0, .022, .08, .7); laces(Low, C('D5D9E6'))
    if i == 10: B = C('8A5530'); last(Low, B); shaft(.28, B, rim=C('F0E2C4')); last(Low, C('4A2C18'), 0, .02, .075, .7); laces(Low, C('F0D9A8')); last(Low, C('6E4022'), .04, .006, a=.33)
    if i == 11: last(Flat_, C(Red), .0); q = up(Flat_, 0, .25, .02); [ball((q[0] + e * .045, q[1], q[2]), .04, W, s=(1.1, .7, .6)) for e in (-1, 1)]; ball(q, .02, C('F4B62E'))
    if i == 12: K = M('2A2028', rough=.18, coat=.9); last(Slim, K); last(Slim, C('5B3A28'), 0, .01, .045, .75); box((0, .16, .025), (.24, .14, .05), .015, C('2A1C16')); laces(Slim, C('6B6376'), (.17, .215), .008, .35); tube([up(Slim, x / 5, .33) for x in range(-4, 5)], .007, C('6B6376'), n=4)
    if i == 13: R = C('D8374A'); last(Low, R); shaft(.28, R, rim=W); last(Low, W, 0, .018, .08, .75); last(Low, W, .04, .007, a=.31); laces(Low, W); o = ball((-.205, .0, .2), .05, W, s=(.35, 1, 1))
    if i == 14:  # platforms with buckles
        K = M('242230', rough=.45, coat=.25); g = [(v, w, h + .05) for v, w, h in Low]; last(g, K, .1); shaft(.3, K, low=.12); last(Low, C('16151C'), 0, .02, .125, .7)
        for z in (.19, .255): edge(z, .214, .214, .016, C('5A3F86')); [box((math.sin(t) * -.222, -math.cos(t) * .222, z), (.05, .05, .045), .01, M('D5D9E6', rough=.25)) for t in (.9,)]
    if i == 15:  # sandals
        S = C('C48A4E'); last(Low, S, 0, .012, .06, .75); last(Low, C('E3BD86'), .05, -.01, .072, .75)
        for v in (.13, .29): w = spline(Low, v)[0]; tube([(math.cos(t) * w, -v, .055 + math.sin(t) * .12) for t in [math.pi * k / 8 for k in range(9)]], .026, C('8A5530'), n=5)
        edge(.17, .2, .2, .022, C('8A5530')); q = (0, -.29, .185); flower(q, .03, Snow, 'F4B62E')
def one(i):
    foot(i); e = bpy.data.objects.new('foot', None); col.objects.link(e)
    for o in list(col.objects):
        if o != e and not o.parent: o.parent = e
    e.scale = (.74, .84, .8); e.rotation_euler = (0, 0, math.radians(56)); ball((0, 0, .19 + Lift[i]), .191, M('000000')).is_holdout = True
def loose(i):
    """One of two small shoes that float under the dot; the app mirrors it for the other side and makes them walk."""
    rim = {3: .225, 11: .14, 12: .21, 15: .07, 14: .3}.get(i, .28 if i in (2, 5, 7, 9, 10, 13) else .228); foot(i)
    if i != 15: ball((0, 0, rim + .004), .175, M('1B1730', rough=.9), s=(1, 1, .12))
    e = bpy.data.objects.new('foot', None); col.objects.link(e)
    for o in list(col.objects):
        if o != e and not o.parent: o.parent = e
    e.scale = (.62, .6, .62); e.rotation_euler = (0, 0, math.radians(34))
W4 = (1.3, 2.2, 2.15, 200); A4 = (.5, .6, .14, 200)
for i in range(1, 16): J(front, f'shoe_{i}', (lambda i=i: one(i)), *W4)
for i in range(1, 16): J(front, f'foot_{i}', (lambda i=i: loose(i)), .6, .44, .36, 300)
for i in range(12, 18):
    for w in (0, 1): J(front, f'top_{w}_{i}', cut(mine(w, lambda i=i: top6(i))), *W4)
    J(front, f'armt_{i}', (lambda i=i: armtop(i)), *A4)
for i in range(9, 13):
    for w in (0, 1): J(front, f'coat_{w}_{i}', cut(mine(w, lambda i=i: jacket6(i))), *W4)
    J(front, f'armc_{i}', (lambda i=i: armjacket(i)), *A4)
for i in range(10, 14): J(front, f'low_{i}', cut(lambda i=i: bottom6(i)), *W4)
for i in range(16, 19):
    for w in (0, 1): J(front, f'hair_{w}_{i}', mine(w, lambda i=i: hair6(i)), *W4)
for i, (f, a) in enumerate(jobs):
    if i % PARTS == PART:
        try: f(*a)
        except Exception as x: print('FAILED', a[0], repr(x), flush=True)
print(len(jobs), 'jobs')
