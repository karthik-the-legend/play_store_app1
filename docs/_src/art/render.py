"""FormKit's 3D illustrations, all built here from simple shapes. Nothing is downloaded.
Run: blender -b -P docs/_src/art/render.py -- <output folder> [name ...]"""
import bpy, math, sys, os

args = sys.argv[sys.argv.index('--') + 1:]
OUT, ONLY = args[0], args[1:]
SIZE = 480

def lin(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c] + [1]

MATS = {}
def mat(h, rough=.55, glow=0):
    k = (h, rough, glow)
    if k not in MATS:
        m = bpy.data.materials.new(h); m.use_nodes = True
        b = m.node_tree.nodes['Principled BSDF']
        b.inputs['Base Color'].default_value = lin(h); b.inputs['Roughness'].default_value = rough
        if glow:
            b.inputs['Emission Color'].default_value = lin(h); b.inputs['Emission Strength'].default_value = glow
        MATS[k] = m
    return MATS[k]

PAPER, INK, SOFT, PALE, VIOLET, AMBER, BLUE, GREEN, SLATE = 'FBFBFF', '4F46E5', 'B9B5F7', 'DEDCFB', '7C3AED', 'E08A2E', '2F8FCB', '16A06F', 'AAB2C8'

class Rig:
    """Shapes are laid on a table, seen from above; z is how high something sits."""
    def __init__(s): s.parent = None
    def add(s, o, m):
        bpy.context.collection.objects.link(o); o.data.materials.append(mat(m) if isinstance(m, str) else m)
        if s.parent: o.parent = s.parent
        return o
    def group(s, x=0, y=0, z=0, turn=0, tilt=0, lean=0):
        e = bpy.data.objects.new('g', None); bpy.context.collection.objects.link(e)
        e.location = (x, y, z); e.rotation_euler = (math.radians(tilt), math.radians(lean), math.radians(turn)); s.parent = e
    def shape(s, pts, z, d, m, edge=.025):
        c = bpy.data.curves.new('s', 'CURVE'); c.dimensions = '2D'; c.fill_mode = 'BOTH'
        sp = c.splines.new('POLY'); sp.points.add(len(pts) - 1); sp.use_cyclic_u = True
        for p, q in zip(sp.points, pts): p.co = (q[0], q[1], 0, 1)
        edge = min(edge, d * .45); c.extrude = d / 2 - edge; c.bevel_depth = edge; c.bevel_resolution = 4; c.offset = -edge
        o = bpy.data.objects.new('s', c); o.location.z = z + d / 2
        return s.add(o, m)
    def box(s, x, y, w, h, z, d, m, r=.12, edge=.025):
        r = min(r, w / 2, h / 2); pts = []
        for cx, cy, a in ((x + w / 2 - r, y + h / 2 - r, 0), (x - w / 2 + r, y + h / 2 - r, 90), (x - w / 2 + r, y - h / 2 + r, 180), (x + w / 2 - r, y - h / 2 + r, 270)):
            pts += [(cx + r * math.cos(math.radians(a + i * 9)), cy + r * math.sin(math.radians(a + i * 9))) for i in range(11)]
        return s.shape(pts, z, d, m, edge)
    def disc(s, x, y, r, z, d, m, ry=None, edge=.03, a0=0, a1=360):
        n = 56; ry = ry or r
        return s.shape([(x + r * math.cos(math.radians(a0 + (a1 - a0) * i / n)), y + ry * math.sin(math.radians(a0 + (a1 - a0) * i / n))) for i in range(n + (a1 - a0 < 360))], z, d, m, edge)
    def line(s, pts, z, r, m, smooth=True):
        c = bpy.data.curves.new('l', 'CURVE'); c.dimensions = '3D'; c.bevel_depth = r; c.bevel_resolution = 5; c.use_fill_caps = True; c.resolution_u = 14
        sp = c.splines.new('NURBS' if smooth else 'POLY'); sp.points.add(len(pts) - 1)
        for p, q in zip(sp.points, pts): p.co = (q[0], q[1], z, 1)
        if smooth: sp.use_endpoint_u = True; sp.order_u = 4
        s.add(bpy.data.objects.new('l', c), m)
        for q in (pts[0], pts[-1]):
            bpy.ops.mesh.primitive_uv_sphere_add(radius=r, segments=20, ring_count=12); o = bpy.context.object; o.location = (q[0], q[1], z)
            o.data.materials.append(mat(m) if isinstance(m, str) else m); o.data.polygons.foreach_set('use_smooth', [True] * len(o.data.polygons))
            if s.parent: o.parent = s.parent
    def words(s, text, x, y, size, z, m):
        c = bpy.data.curves.new('t', 'FONT'); c.body = text; c.size = size; c.align_x = 'CENTER'; c.align_y = 'CENTER'; c.extrude = .03; c.bevel_depth = .008; c.offset = .012
        if os.path.exists(FONT): c.font = bpy.data.fonts.load(FONT, check_existing=True)
        o = bpy.data.objects.new('t', c); o.location = (x, y, z + .03); return s.add(o, m)
    # Things made of those
    def page(s, w=2.0, h=2.6, z=0, lines=5, m=PAPER, head=INK, top=.42):
        s.box(0, 0, w, h, z, .11, m, r=.2, edge=.04)
        if head: s.box(-w * .16, h / 2 - top, w * .42, .15, z + .1, .05, head, r=.07)
        for i in range(lines): s.box(-w * .02 if i < lines - 1 else -w * .17, h / 2 - top - .36 - i * .31, w * (.72 if i < lines - 1 else .42), .1, z + .1, .035, PALE, r=.05)
    def person(s, w, h, z, back=SOFT, body=INK):
        s.box(0, 0, w, h, z, .06, back, r=.12)
        s.disc(0, h * .13, w * .19, z + .06, .13, PAPER, edge=.05)
        s.disc(0, -h * .5 + .05, w * .36, z + .06, .13, body, ry=h * .34, edge=.05, a0=0, a1=180)
    def tick(s, x, y, r, z, m=GREEN):
        s.disc(x, y, r, z, .16, m, edge=.06)
        s.line([(x - r * .42, y - r * .02), (x - r * .1, y - r * .34), (x + r * .45, y + r * .32)], z + .19, r * .11, PAPER, smooth=False)
    def sign(s, x, y, k, z, r, m=INK):
        p = [(-1, -.1), (-.75, .75), (-.5, .7), (-.7, -.35), (-.45, .15), (-.25, .2), (-.3, -.25), (-.02, .2), (.1, .1), (.05, -.25), (.35, .2), (.45, -.1), (.6, -.2), (1, .05)]
        s.line([(x + a * k, y + b * k) for a, b in p], z, r, m)

def photo(g):
    g.group(-.32, .12, 0, 10); g.box(0, 0, 2.1, 2.5, 0, .1, PALE, r=.2)
    g.group(.18, -.05, .14, -7); g.box(0, 0, 2.2, 2.6, 0, .12, PAPER, r=.2, edge=.04)
    g.box(0, .12, 1.86, 2.0, .11, .05, SOFT, r=.12); g.disc(.5, .7, .22, .15, .1, AMBER)
    g.shape([(-.9, -.84), (-.35, .25), (-.12, .02), (.12, .28), (.9, -.84)], .15, .12, INK, edge=.05)
def passport(g):
    g.group(-.05, 0, 0, -8); g.box(0, 0, 2.15, 2.7, 0, .12, PAPER, r=.2, edge=.04); g.person(1.82, 2.34, .11)
    for sx, sy in ((-1, 1), (1, 1), (-1, -1), (1, -1)):
        x, y = sx * 1.3, sy * 1.55; g.line([(x - sx * .5, y), (x, y), (x, y - sy * .5)], .2, .05, INK, smooth=False)
def signature(g):
    g.group(0, 0, 0, -6); g.box(0, 0, 3.0, 1.9, 0, .11, PAPER, r=.2, edge=.04)
    g.line([(-1.15, -.55), (1.15, -.55)], .13, .025, SLATE, smooth=False); g.sign(-.12, .02, 1.0, .16, .055)
    g.group(1.12, .62, .55, -38, 0, 0); g.line([(0, 1.05), (0, -.35)], 0, .13, AMBER, smooth=False); g.line([(0, -.42), (0, -.62)], 0, .07, PAPER, smooth=False)
def pdf(g):
    g.group(-.3, .14, 0, 9); g.box(0, 0, 2, 2.6, 0, .1, PALE, r=.2)
    g.group(.15, 0, .14, -6); g.page(lines=5, head=None, top=.05); g.box(-.28, -.88, 1.3, .52, .12, .1, BLUE, r=.12); g.words('PDF', -.28, -.89, .4, .21, PAPER)
def certificate(g):
    g.group(0, 0, 0, -7); g.box(0, 0, 3.0, 2.2, 0, .11, PAPER, r=.18, edge=.04); g.box(0, 0, 2.72, 1.92, .1, .03, SOFT, r=.1); g.box(0, 0, 2.62, 1.82, .115, .03, PAPER, r=.08)
    g.box(0, .52, 1.3, .16, .14, .05, INK, r=.08)
    for i, w in enumerate((1.9, 1.9, 1.1)): g.box(-(1.9 - w) / 2, .16 - i * .27, w, .09, .14, .03, PALE, r=.045)
    g.shape([(.62, -.55), (.52, -1.35), (.82, -1.16), (1.12, -1.35), (1.02, -.55)], .14, .07, VIOLET); g.disc(.82, -.52, .36, .2, .13, AMBER, edge=.05); g.disc(.82, -.52, .2, .32, .05, PAPER)
def folder(g):
    g.group(0, 0, 0, -6); g.box(-.75, 1.0, 1.3, .6, .02, .11, INK, r=.16, edge=.04); g.box(0, 0, 3.0, 2.1, 0, .16, INK, r=.2, edge=.05)
    g.group(-.42, .42, .2, 4); g.page(1.5, 1.9, lines=3, top=.3); g.group(.52, .34, .3, -13); g.box(0, 0, 1.4, 1.75, 0, .1, PAPER, r=.16); g.person(1.16, 1.48, .09)
    g.group(0, -.42, .5, -6, 7); g.box(0, 0, 3.05, 1.5, 0, .14, '6F67F0', r=.2, edge=.05); g.box(-.95, -.36, .7, .16, .13, .05, PALE, r=.08)
def checklist(g):
    g.group(0, 0, 0, -7); g.box(0, 0, 2.3, 2.85, 0, .14, INK, r=.24, edge=.05); g.box(0, -.08, 2.02, 2.42, .13, .07, PAPER, r=.14); g.box(0, 1.32, .9, .34, .14, .2, SOFT, r=.14, edge=.05)
    for i in range(3):
        y = .62 - i * .68; g.tick(-.62, y, .23, .19, GREEN if i < 2 else SLATE); g.box(.28, y + .08, 1.1, .12, .19, .04, SOFT, r=.06); g.box(.12, y - .13, .78, .09, .19, .03, PALE, r=.045)
def filesize(g):
    g.group(-.62, .1, 0, 8); g.page(1.95, 2.55, lines=5, head=SOFT)
    g.group(.98, -.55, .32, -8); g.box(0, 0, 1.35, 1.6, 0, .13, INK, r=.2, edge=.05); g.words('50', 0, .2, .62, .12, PAPER); g.words('KB', 0, -.36, .4, .12, SOFT)
def scanner(g):
    g.group(0, 0, 0, -6); g.page(2.1, 2.75, lines=6)
    for sx, sy in ((-1, 1), (1, 1), (-1, -1), (1, -1)):
        x, y = sx * 1.38, sy * 1.66; g.line([(x - sx * .5, y), (x, y), (x, y - sy * .5)], .24, .06, VIOLET, smooth=False)
    g.box(0, -.1, 2.95, .1, .3, .07, mat('8B5CF6', .4, 1.6), r=.05); g.box(0, .22, 2.3, .55, .17, .012, SOFT, r=.02, edge=.002)
def shield(g):
    def p(k):
        half = [(0, 1.45), (.55, 1.2), (1.18, 1.08), (1.2, .2), (1.02, -.52), (.6, -1.08), (0, -1.45)]
        pts = [(half[0])];
        for (a, b), (c, d) in zip(half, half[1:]): pts += [(a + (c - a) * t / 6, b + (d - b) * t / 6) for t in range(1, 7)]
        pts = pts + [(-x, y) for x, y in reversed(pts[1:-1])]; return [(x * k, y * k) for x, y in pts]
    g.group(0, .05, 0, -7); g.shape(p(1.06), 0, .24, INK, edge=.1); g.shape(p(.8), .22, .1, '6F67F0', edge=.05)
    g.box(0, -.12, .86, .68, .3, .22, PAPER, r=.14, edge=.06); g.line([(-.26, .2), (-.26, .52), (-.13, .7), (.13, .7), (.26, .52), (.26, .2)], .42, .07, PAPER); g.disc(0, -.1, .1, .5, .05, INK)
def download(g):
    g.group(0, 0, 0, -6); g.shape([(-1.45, -.2), (-1.45, -1.3), (1.45, -1.3), (1.45, -.2), (1.1, -.2), (.88, -.72), (-.88, -.72), (-1.1, -.2)], 0, .34, INK, edge=.09)
    g.group(0, .5, .4, -6, 0); g.page(1.5, 1.9, lines=2, head=None, top=.02); g.line([(0, .35), (0, -.52)], .24, .11, GREEN, smooth=False); g.line([(-.38, -.18), (0, -.56), (.38, -.18)], .24, .11, GREEN, smooth=False)
def success(g):
    g.group(-.2, .1, 0, 6); g.page(2.05, 2.65, lines=5); g.group(.78, -.72, .22, -6); g.tick(0, 0, .74, 0)
def empty(g):
    g.group(0, 0, 0, -6); g.box(-.75, 1.0, 1.3, .6, .02, .11, SOFT, r=.16, edge=.04); g.box(0, 0, 3.0, 2.1, 0, .16, SOFT, r=.2, edge=.05)
    g.group(-.1, .5, .2, 6); g.box(0, 0, 1.9, 1.3, 0, .09, PAPER, r=.14); g.group(0, -.42, .42, -6, 7); g.box(0, 0, 3.05, 1.5, 0, .14, PALE, r=.2, edge=.05); g.line([(-.32, -.02), (0, -.16), (.32, -.02)], .17, .05, INK)
def merge(g):
    for i, (x, m) in enumerate(((-.5, PALE), (-.12, 'EDECFD'), (.28, PAPER))):
        g.group(x, .28 - i * .2, i * .16, 8 - i * 7)
        if i < 2: g.box(0, 0, 1.9, 2.4, 0, .1, m, r=.2)
        else: g.page(1.9, 2.4, lines=4, head=BLUE)
    g.group(1.0, -1.0, .46, -6); g.disc(0, 0, .48, 0, .16, BLUE, edge=.06); g.line([(-.2, 0), (.2, 0)], .2, .055, PAPER, smooth=False); g.line([(0, -.2), (0, .2)], .2, .055, PAPER, smooth=False)
def split(g):
    g.group(-.86, .1, 0, 9); g.page(1.5, 2.2, lines=4, head=BLUE); g.group(.92, -.06, .06, -11); g.page(1.5, 2.2, lines=4, head=SOFT)
    g.group(.02, 0, .3, -2)
    for i in range(5): g.line([(0, 1.35 - i * .62), (0, 1.1 - i * .62)], 0, .045, INK, smooth=False)
def compress(g):
    g.group(-.62, .12, 0, 8); g.box(0, 0, 2.05, 2.6, 0, .1, PALE, r=.2); g.group(.5, -.28, .16, -7); g.page(1.45, 1.85, lines=3, head=BLUE, top=.3)
    g.group(1.15, 1.0, .3, -7); g.line([(.42, .42), (0, 0)], 0, .075, INK, smooth=False); g.line([(0, .36), (0, 0), (.36, 0)], 0, .075, INK, smooth=False)
def images(g):
    g.group(-.45, .15, 0, 9); g.page(1.9, 2.4, lines=5, head=BLUE); g.group(.55, -.35, .25, -8); g.box(0, 0, 1.75, 1.5, 0, .11, PAPER, r=.16, edge=.04); g.box(0, 0, 1.5, 1.24, .1, .04, SOFT, r=.1)
    g.disc(.4, .28, .15, .14, .08, AMBER); g.shape([(-.7, -.58), (-.28, .18), (-.06, -.04), (.14, .14), (.7, -.58)], .14, .09, INK, edge=.04)
def topdf(g):
    g.group(-.5, .25, 0, 9); g.box(0, 0, 1.75, 1.5, 0, .11, PAPER, r=.16, edge=.04); g.box(0, 0, 1.5, 1.24, .1, .04, SOFT, r=.1); g.disc(.4, .28, .15, .14, .08, AMBER); g.shape([(-.7, -.58), (-.28, .18), (-.06, -.04), (.14, .14), (.7, -.58)], .14, .09, INK, edge=.04)
    g.group(.62, -.25, .25, -8); g.page(1.7, 2.2, lines=3, head=None, top=.05); g.box(-.12, -.72, 1.15, .46, .12, .1, BLUE, r=.12); g.words('PDF', -.12, -.73, .35, .21, PAPER)
def sheet(g):
    g.group(0, 0, 0, -7); g.box(0, 0, 3.2, 2.2, 0, .11, PAPER, r=.16, edge=.04); keep = g.parent
    for r in range(2):
        for c in range(4):
            e = bpy.data.objects.new('g', None); bpy.context.collection.objects.link(e); e.parent = keep; e.location = (-1.11 + c * .74, .48 - r * .96, .1); g.parent = e; g.person(.64, .84, 0, back=SOFT if (r + c) % 2 else PALE)
def camera(g):
    g.group(0, 0, 0, -7); g.box(-.55, .95, .9, .5, 0, .4, INK, r=.14, edge=.08); g.box(0, 0, 2.9, 2.0, 0, .5, INK, r=.32, edge=.12)
    g.disc(0, -.05, .72, .48, .16, PAPER, edge=.06); g.disc(0, -.05, .52, .62, .1, '1E1B4B', edge=.04); g.disc(-.16, .12, .13, .71, .03, SOFT); g.disc(1.05, .62, .13, .48, .08, AMBER)

ALL = dict(photo=photo, passport=passport, signature=signature, pdf=pdf, certificate=certificate, folder=folder, checklist=checklist, filesize=filesize, scanner=scanner, shield=shield, download=download, success=success, empty=empty, merge=merge, split=split, compress=compress, images=images, topdf=topdf, sheet=sheet, camera=camera)
FONT = os.path.join(OUT, '..', 'fonts', 'jakarta-xb.ttf')

for name in ONLY or ALL:
    bpy.ops.wm.read_factory_settings(use_empty=True); MATS.clear()
    s = bpy.context.scene; s.render.engine = 'CYCLES'; s.cycles.samples = 40; s.cycles.use_denoising = True; s.cycles.max_bounces = 5
    s.render.film_transparent = True; s.render.resolution_x = s.render.resolution_y = SIZE; s.view_settings.view_transform = 'Standard'
    s.render.image_settings.file_format = 'PNG'; s.render.image_settings.color_mode = 'RGBA'; s.render.threads_mode = 'FIXED'; s.render.threads = 3
    w = bpy.data.worlds.new('w'); s.world = w; w.use_nodes = True; w.node_tree.nodes['Background'].inputs[0].default_value = lin('E9E8FF'); w.node_tree.nodes['Background'].inputs[1].default_value = .62
    bpy.ops.mesh.primitive_plane_add(size=30, location=(0, 0, -.02)); bpy.context.object.is_shadow_catcher = True
    for loc, power, size, col in (((-4, 3.5, 7), 330, 4, 'FFFFFF'), ((5, -2, 5), 90, 5, 'D9D5FF')):
        l = bpy.data.lights.new('k', 'AREA'); l.energy = power; l.size = size; l.color = lin(col)[:3]; o = bpy.data.objects.new('k', l); o.location = loc; bpy.context.collection.objects.link(o)
        t = o.constraints.new('TRACK_TO'); e = bpy.data.objects.get('aim') or bpy.data.objects.new('aim', None); t.target = e
        if e.name not in bpy.context.collection.objects: bpy.context.collection.objects.link(e)
    cam = bpy.data.cameras.new('c'); cam.lens = 92; co = bpy.data.objects.new('c', cam); co.location = (0, -5.4, 8.6); bpy.context.collection.objects.link(co); t = co.constraints.new('TRACK_TO'); t.target = bpy.data.objects['aim']; s.camera = co
    ALL[name](Rig()); s.render.filepath = os.path.join(OUT, name + '.png'); bpy.ops.render.render(write_still=True); print('MADE', name, flush=True)
