"""
Idle Data Center - procedural 3D icon builder.

Builds every icon model from bpy/bmesh primitives (no external assets) and renders
512x512 transparent PNGs with one shared camera + light rig, then assembles a
contact sheet with Pillow.

Usage (from the art/ folder):
    blender -b --factory-startup -P build_icons.py                  # all icons + contact sheet
    blender -b --factory-startup -P build_icons.py -- gen0_laptop   # just one (or several) icons
    blender -b --factory-startup -P build_icons.py -- --list        # list icon names
Options after "--":
    --out DIR        output folder (default: <this folder>/renders)
    --samples N      EEVEE render samples (default 64)
    --res N          output resolution (default 512)
    --no-sheet       skip the contact sheet step
Contact sheet / app drawables (system Python with Pillow, no Blender):
    python build_icons.py --sheet [--out DIR]
    python build_icons.py --webp DIR [names]   # 256x256 WebP drawables art_<name>.webp (gen icons: art_genN)
"""
import math
import os
import subprocess
import sys
import time

HERE = os.path.dirname(os.path.abspath(__file__))

ICONS = [
    "gen0_laptop", "gen1_workstation", "gen2_rack", "gen3_cluster", "gen4_datahall",
    "gen5_campus", "gen6_fab", "gen7_fusion", "gen8_orbital", "gen9_dyson",
    "citation", "research", "viral", "trophy",
    "perk_peer_review", "perk_head_start", "perk_alumni", "perk_grants", "perk_press", "perk_night_shift",
    "perk_retention", "perk_procurement", "boost_hype", "boost_overclock", "boost_grant", "rocket",
]

CARD_BG = (0x12, 0x18, 0x29)


# ---------------------------------------------------------------------------
# Contact sheet (runs under the system Python with Pillow)
# ---------------------------------------------------------------------------
def make_contact_sheet(out_dir):
    from PIL import Image, ImageDraw, ImageFont

    names = [n for n in ICONS if os.path.exists(os.path.join(out_dir, n + ".png"))]
    cols, cell, pad, label_h = 5, 240, 16, 30
    rows = max(1, math.ceil(len(names) / cols))
    W = cols * cell + (cols + 1) * pad
    H = rows * (cell + label_h) + (rows + 1) * pad + 56
    sheet = Image.new("RGBA", (W, H), (0x0A, 0x0E, 0x1A, 255))
    draw = ImageDraw.Draw(sheet)
    font = None
    for f in ("segoeui.ttf", "arial.ttf", "Roboto-Regular.ttf", "DejaVuSans.ttf"):
        try:
            font = ImageFont.truetype(f, 18)
            title_font = ImageFont.truetype(f, 22)
            break
        except OSError:
            continue
    if font is None:
        font = title_font = ImageFont.load_default()
    draw.text((pad, 16), "Idle Data Center - icon set (512px renders shown at 240px, on card #121829)",
              fill=(200, 210, 230, 255), font=title_font)
    for i, n in enumerate(names):
        r, c = divmod(i, cols)
        x = pad + c * (cell + pad)
        y = 56 + pad + r * (cell + label_h + pad)
        card = Image.new("RGBA", (cell, cell + label_h), CARD_BG + (255,))
        mask = Image.new("L", card.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, card.size[0] - 1, card.size[1] - 1), 18, fill=255)
        sheet.paste(card, (x, y), mask)
        icon = Image.open(os.path.join(out_dir, n + ".png")).convert("RGBA")
        icon = icon.resize((cell, cell), Image.LANCZOS)
        sheet.alpha_composite(icon, (x, y))
        tw = draw.textlength(n, font=font)
        draw.text((x + (cell - tw) / 2, y + cell + 2), n, fill=(180, 190, 210, 255), font=font)
    path = os.path.join(out_dir, "contact_sheet.png")
    sheet.convert("RGB").save(path)
    print("contact sheet ->", path)
    return path


def _arg_value(argv, flag, default=None):
    if flag in argv:
        i = argv.index(flag)
        if i + 1 < len(argv):
            return argv[i + 1]
    return default


try:
    import bpy  # noqa: F401
    import bmesh
    from mathutils import Euler, Matrix, Vector
    IN_BLENDER = True
except ImportError:
    IN_BLENDER = False

def webp_name(n):
    """App drawable name: gen icons drop their suffix (gen0_laptop -> art_gen0), the rest keep it (art_trophy)."""
    head = n.split("_")[0]
    return "art_" + (head if head.startswith("gen") and head[3:].isdigit() else n)


def export_webp(out_dir, dst_dir, names, size=256):
    """Downscale renders to the app's 256x256 RGBA WebP drawables (drawable-nodpi/art_<name>.webp)."""
    from PIL import Image
    os.makedirs(dst_dir, exist_ok=True)
    for n in names:
        dst = os.path.join(dst_dir, webp_name(n) + ".webp")
        im = Image.open(os.path.join(out_dir, n + ".png")).convert("RGBA")
        im.resize((size, size), Image.LANCZOS).save(dst, "WEBP", quality=90, method=6)
        print("webp -> %s (%d bytes)" % (dst, os.path.getsize(dst)))


if not IN_BLENDER:
    if __name__ == "__main__":
        args = sys.argv[1:]
        out = os.path.abspath(_arg_value(args, "--out", os.path.join(HERE, "renders")))
        webp_dir = _arg_value(args, "--webp")
        if webp_dir:
            vals = {_arg_value(args, f) for f in ("--out", "--webp")}
            names = [a for a in args if not a.startswith("--") and a not in vals] or ICONS
            bad = [n for n in names if n not in ICONS]
            if bad:
                raise SystemExit("unknown icon(s) %s. Known: %s" % (", ".join(bad), ", ".join(ICONS)))
            export_webp(out, os.path.abspath(webp_dir), names)
        if "--sheet" in args or not webp_dir:
            make_contact_sheet(out)
    sys.exit(0)


# ---------------------------------------------------------------------------
# Palette (sRGB hex -> linear)
# ---------------------------------------------------------------------------
def lin(h):
    h = h.lstrip("#")
    out = []
    for i in (0, 2, 4):
        c = int(h[i:i + 2], 16) / 255.0
        out.append(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4)
    return tuple(out)


TEAL, AMBER, VIOLET, ORANGE = "#4FE3C1", "#FFC857", "#B69CFF", "#FF8A3D"
OFFWHITE, BONE, SLATE, STEEL = "#E4E2DC", "#CFCBC2", "#5E6C86", "#8C98AE"
NAVY, GRAPHITE, INK = "#2C3856", "#3A404E", "#232836"
AMBER_CLAY = "#F0A63A"   # lit clay reads lighter than its base colour; this lands near AMBER on screen
RIM_COLOR = "#9FC8FF"

# camera / style constants shared by every icon
CAM_AZ = math.radians(36.0)   # rotation around Z from the front (-Y) towards +X
CAM_EL = math.radians(29.0)   # elevation above the horizon
FILL = 0.80                   # fraction of the frame the object's larger extent fills


# ---------------------------------------------------------------------------
# Materials
# ---------------------------------------------------------------------------
_MATS = {}


def _new_mat(name):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    nt = m.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    out.location = (600, 0)
    return m, nt, out


def _glow_aov(nt, color_socket_or_value, gain):
    aov = nt.nodes.new("ShaderNodeOutputAOV")
    aov.aov_name = "glow"
    aov.location = (600, -200)
    if isinstance(color_socket_or_value, tuple):
        aov.inputs["Color"].default_value = tuple(c * gain for c in color_socket_or_value) + (1.0,)
    else:
        mul = nt.nodes.new("ShaderNodeMix")
        mul.data_type = "RGBA"
        mul.blend_type = "MULTIPLY"
        mul.inputs[0].default_value = 1.0
        nt.links.new(color_socket_or_value, mul.inputs[6])
        mul.inputs[7].default_value = (gain, gain, gain, 1.0)
        nt.links.new(mul.outputs[2], aov.inputs["Color"])
    return aov


def _rim(nt, bsdf, strength):
    if strength <= 0:
        return
    lw = nt.nodes.new("ShaderNodeLayerWeight")
    lw.inputs["Blend"].default_value = 0.5
    pw = nt.nodes.new("ShaderNodeMath")
    pw.operation = "POWER"
    pw.inputs[1].default_value = 3.0
    nt.links.new(lw.outputs["Facing"], pw.inputs[0])
    ml = nt.nodes.new("ShaderNodeMath")
    ml.operation = "MULTIPLY"
    ml.inputs[1].default_value = strength
    nt.links.new(pw.outputs[0], ml.inputs[0])
    bsdf.inputs["Emission Color"].default_value = lin(RIM_COLOR) + (1.0,)
    nt.links.new(ml.outputs[0], bsdf.inputs["Emission Strength"])


def mat_clay(hexcol, rough=0.55, metal=0.0, rim=0.35, spec=0.35, coat=0.0, key=None):
    key = key or ("clay", hexcol, rough, metal, rim, spec, coat)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("clay_" + hexcol.strip("#"))
    b = nt.nodes.new("ShaderNodeBsdfPrincipled")
    b.inputs["Base Color"].default_value = lin(hexcol) + (1.0,)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    b.inputs["Specular IOR Level"].default_value = spec
    if coat:
        b.inputs["Coat Weight"].default_value = coat
        b.inputs["Coat Roughness"].default_value = 0.15
    _rim(nt, b, rim)
    nt.links.new(b.outputs[0], out.inputs["Surface"])
    m.diffuse_color = lin(hexcol) + (1.0,)
    _MATS[key] = m
    return m


def mat_emit(hexcol, strength=1.0, glow=1.0):
    key = ("emit", hexcol, strength, glow)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("emit_" + hexcol.strip("#"))
    e = nt.nodes.new("ShaderNodeEmission")
    e.inputs["Color"].default_value = lin(hexcol) + (1.0,)
    e.inputs["Strength"].default_value = strength
    nt.links.new(e.outputs[0], out.inputs["Surface"])
    _glow_aov(nt, lin(hexcol), glow * strength)
    _MATS[key] = m
    return m


def _ramp(cr, stops):
    """Fill a ColorRamp node with [(pos, hex), ...] (sorted by pos)."""
    stops = sorted(stops)
    els = cr.color_ramp.elements
    els[0].position = stops[0][0]
    els[1].position = stops[-1][0]
    for pos, _ in stops[1:-1]:
        els.new(pos)
    for el, (pos, hx) in zip(els, stops):
        el.color = lin(hx) + (1.0,)


def mat_emit_ramp(stops, axis="X", strength=1.0, glow=1.0, name="ramp", coords="Generated"):
    """Emissive gradient. stops = [(pos, hex), ...] along a Generated-coordinate axis."""
    key = ("ramp", tuple(stops), axis, strength, glow, coords)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("emitramp_" + name)
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    nt.links.new(tc.outputs[coords], sep.inputs[0])
    cr = nt.nodes.new("ShaderNodeValToRGB")
    _ramp(cr, stops)
    nt.links.new(sep.outputs[axis], cr.inputs[0])
    e = nt.nodes.new("ShaderNodeEmission")
    e.inputs["Strength"].default_value = strength
    nt.links.new(cr.outputs[0], e.inputs["Color"])
    nt.links.new(e.outputs[0], out.inputs["Surface"])
    _glow_aov(nt, cr.outputs[0], glow * strength)
    _MATS[key] = m
    return m


def mat_glowclay(hexcol, emission=0.5, glow=0.6, rough=0.45, metal=0.0, rim=0.25, emit_hex=None):
    """Clay surface that also glows a bit (for hero shapes like the sparkle and plasma)."""
    key = ("glowclay", hexcol, emission, glow, rough, metal, rim, emit_hex)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("glowclay_" + hexcol.strip("#"))
    b = nt.nodes.new("ShaderNodeBsdfPrincipled")
    b.inputs["Base Color"].default_value = lin(hexcol) + (1.0,)
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    ec = lin(emit_hex or hexcol)
    b.inputs["Emission Color"].default_value = ec + (1.0,)
    b.inputs["Emission Strength"].default_value = emission
    nt.links.new(b.outputs[0], out.inputs["Surface"])
    _glow_aov(nt, ec, glow)
    _MATS[key] = m
    return m


def mat_fresnel_emit(stops, strength=1.0, glow=1.0, name="fres"):
    """Emission coloured by view angle (centre -> edge). Used for the star."""
    key = ("fres", tuple(stops), strength, glow)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("fresnel_" + name)
    lw = nt.nodes.new("ShaderNodeLayerWeight")
    lw.inputs["Blend"].default_value = 0.5
    cr = nt.nodes.new("ShaderNodeValToRGB")
    _ramp(cr, stops)
    nt.links.new(lw.outputs["Facing"], cr.inputs[0])
    e = nt.nodes.new("ShaderNodeEmission")
    e.inputs["Strength"].default_value = strength
    nt.links.new(cr.outputs[0], e.inputs["Color"])
    nt.links.new(e.outputs[0], out.inputs["Surface"])
    _glow_aov(nt, cr.outputs[0], glow * strength)
    _MATS[key] = m
    return m


def mat_planet():
    key = ("planet",)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("planet")
    tc = nt.nodes.new("ShaderNodeTexCoord")
    nz = nt.nodes.new("ShaderNodeTexNoise")
    nz.inputs["Scale"].default_value = 1.15
    nz.inputs["Detail"].default_value = 1.5
    nz.inputs["Roughness"].default_value = 0.45
    nt.links.new(tc.outputs["Object"], nz.inputs["Vector"])
    cr = nt.nodes.new("ShaderNodeValToRGB")
    cr.color_ramp.interpolation = "CONSTANT"
    cr.color_ramp.elements[0].color = lin("#2F4F86") + (1,)
    cr.color_ramp.elements[1].position = 0.53
    cr.color_ramp.elements[1].color = lin("#4F9C8C") + (1,)
    e = cr.color_ramp.elements.new(0.62)
    e.color = lin("#7DBF9E") + (1,)
    nt.links.new(nz.outputs["Fac"], cr.inputs[0])
    b = nt.nodes.new("ShaderNodeBsdfPrincipled")
    b.inputs["Roughness"].default_value = 0.6
    b.inputs["Specular IOR Level"].default_value = 0.3
    nt.links.new(cr.outputs[0], b.inputs["Base Color"])
    lw = nt.nodes.new("ShaderNodeLayerWeight")
    lw.inputs["Blend"].default_value = 0.5
    pw = nt.nodes.new("ShaderNodeMath"); pw.operation = "POWER"; pw.inputs[1].default_value = 2.5
    nt.links.new(lw.outputs["Facing"], pw.inputs[0])
    ml = nt.nodes.new("ShaderNodeMath"); ml.operation = "MULTIPLY"; ml.inputs[1].default_value = 1.4
    nt.links.new(pw.outputs[0], ml.inputs[0])
    b.inputs["Emission Color"].default_value = lin(TEAL) + (1,)
    nt.links.new(ml.outputs[0], b.inputs["Emission Strength"])
    nt.links.new(b.outputs[0], out.inputs["Surface"])
    # atmosphere rim also feeds the bloom
    aov = nt.nodes.new("ShaderNodeOutputAOV")
    aov.aov_name = "glow"
    mix = nt.nodes.new("ShaderNodeMix"); mix.data_type = "RGBA"; mix.blend_type = "MIX"
    mix.inputs[6].default_value = (0, 0, 0, 1)
    mix.inputs[7].default_value = tuple(c * 0.8 for c in lin(TEAL)) + (1,)
    pw2 = nt.nodes.new("ShaderNodeMath"); pw2.operation = "POWER"; pw2.inputs[1].default_value = 4.0
    nt.links.new(lw.outputs["Facing"], pw2.inputs[0])
    nt.links.new(pw2.outputs[0], mix.inputs[0])
    nt.links.new(mix.outputs[2], aov.inputs["Color"])
    _MATS[key] = m
    return m


def mat_glass(hexcol="#9FC8FF", alpha=0.18, rim=0.6, spec=0.8):
    key = ("glass", hexcol, alpha, rim, spec)
    if key in _MATS:
        return _MATS[key]
    m, nt, out = _new_mat("glass")
    b = nt.nodes.new("ShaderNodeBsdfPrincipled")
    b.inputs["Base Color"].default_value = lin(hexcol) + (1.0,)
    b.inputs["Roughness"].default_value = 0.08
    b.inputs["Alpha"].default_value = alpha
    b.inputs["Specular IOR Level"].default_value = spec
    _rim(nt, b, rim)
    nt.links.new(b.outputs[0], out.inputs["Surface"])
    m.surface_render_method = "BLENDED"
    m.use_transparent_shadow = True
    _MATS[key] = m
    return m


# ---------------------------------------------------------------------------
# Mesh builder: accumulate primitives into one bmesh, one object per call to obj()
# ---------------------------------------------------------------------------
def _mtx(loc=(0, 0, 0), rot=(0, 0, 0), scale=(1, 1, 1)):
    R = rot.to_matrix().to_4x4() if hasattr(rot, "to_matrix") else Euler(rot).to_matrix().to_4x4()
    if isinstance(scale, (int, float)):
        scale = (scale, scale, scale)
    return (Matrix.Translation(Vector(loc)) @ R
            @ Matrix.Diagonal((scale[0], scale[1], scale[2], 1.0)))


class MB:
    def __init__(self):
        self.bm = bmesh.new()
        self.mats = []

    def _mi(self, mat):
        if mat not in self.mats:
            self.mats.append(mat)
        return self.mats.index(mat)

    def _assign(self, verts, mat):
        idx = self._mi(mat)
        faces = set()
        for v in verts:
            faces.update(v.link_faces)
        for f in faces:
            f.material_index = idx
        return faces

    def box(self, size, loc=(0, 0, 0), mat=None, rot=(0, 0, 0)):
        r = bmesh.ops.create_cube(self.bm, size=1.0, matrix=_mtx(loc, rot, size))
        self._assign(r["verts"], mat)
        return self

    def cyl(self, r, depth, loc=(0, 0, 0), mat=None, rot=(0, 0, 0), segs=32, r2=None, scale=(1, 1, 1)):
        res = bmesh.ops.create_cone(self.bm, cap_ends=True, cap_tris=False, segments=segs,
                                    radius1=r, radius2=r if r2 is None else r2, depth=depth,
                                    matrix=_mtx(loc, rot, scale))
        self._assign(res["verts"], mat)
        return self

    def sphere(self, r, loc=(0, 0, 0), mat=None, scale=(1, 1, 1), rot=(0, 0, 0), segs=32, rings=16):
        res = bmesh.ops.create_uvsphere(self.bm, u_segments=segs, v_segments=rings, radius=r,
                                        matrix=_mtx(loc, rot, scale))
        self._assign(res["verts"], mat)
        return self

    def ico(self, r, loc=(0, 0, 0), mat=None, scale=(1, 1, 1), subdiv=2):
        res = bmesh.ops.create_icosphere(self.bm, subdivisions=subdiv, radius=r, matrix=_mtx(loc, (0, 0, 0), scale))
        self._assign(res["verts"], mat)
        return self

    def torus(self, R, r, loc=(0, 0, 0), mat=None, rot=(0, 0, 0), segs=48, tsegs=12,
              arc=2 * math.pi, start=0.0, scale=(1, 1, 1), rscale=(1.0, 1.0)):
        """Torus around local Z. rscale stretches the tube cross-section (radial, vertical)."""
        M = _mtx(loc, rot, scale)
        full = abs(arc - 2 * math.pi) < 1e-6
        n_i = segs if full else segs + 1
        rings = []
        for i in range(n_i):
            a = start + arc * i / segs
            ring = []
            for j in range(tsegs):
                b = 2 * math.pi * j / tsegs
                rr = R + r * rscale[0] * math.cos(b)
                p = Vector((rr * math.cos(a), rr * math.sin(a), r * rscale[1] * math.sin(b)))
                ring.append(self.bm.verts.new(M @ p))
            rings.append(ring)
        allv = [v for ring in rings for v in ring]
        for i in range(n_i if full else n_i - 1):
            r0, r1 = rings[i], rings[(i + 1) % n_i]
            for j in range(tsegs):
                self.bm.faces.new((r0[j], r1[j], r1[(j + 1) % tsegs], r0[(j + 1) % tsegs]))
        if not full:
            self.bm.faces.new(list(reversed(rings[0])))
            self.bm.faces.new(rings[-1])
        self._assign(allv, mat)
        return self

    def prism(self, pts, depth, loc=(0, 0, 0), mat=None, rot=(0, 0, 0), scale=(1, 1, 1)):
        """Extrude a CCW 2D polygon (XY) along Z, centred on z=0."""
        M = _mtx(loc, rot, scale)
        bot = [self.bm.verts.new(M @ Vector((x, y, -depth / 2))) for x, y in pts]
        top = [self.bm.verts.new(M @ Vector((x, y, depth / 2))) for x, y in pts]
        self.bm.faces.new(list(reversed(bot)))
        self.bm.faces.new(top)
        n = len(pts)
        for i in range(n):
            self.bm.faces.new((bot[i], bot[(i + 1) % n], top[(i + 1) % n], top[i]))
        self._assign(bot + top, mat)
        return self

    def puff(self, pts, depth, loc=(0, 0, 0), mat=None, rot=(0, 0, 0), scale=(1, 1, 1), rings=7, power=0.45):
        """Inflated 'pillow' version of a star-shaped 2D outline (XY), thickness `depth` along Z."""
        M = _mtx(loc, rot, scale)
        n = len(pts)
        layers = []
        for k in range(-rings, rings + 1):
            if abs(k) == rings:
                layers.append([self.bm.verts.new(M @ Vector((0, 0, math.copysign(depth / 2, k))))])
                continue
            t = (math.pi / 2) * k / rings
            s = math.cos(t) ** power
            z = depth / 2 * math.sin(t)
            layers.append([self.bm.verts.new(M @ Vector((x * s, y * s, z))) for x, y in pts])
        for a, b in zip(layers[:-1], layers[1:]):
            if len(a) == 1:
                for i in range(n):
                    self.bm.faces.new((a[0], b[(i + 1) % n], b[i]))
            elif len(b) == 1:
                for i in range(n):
                    self.bm.faces.new((a[i], a[(i + 1) % n], b[0]))
            else:
                for i in range(n):
                    self.bm.faces.new((a[i], a[(i + 1) % n], b[(i + 1) % n], b[i]))
        self._assign([v for l in layers for v in l], mat)
        return self

    def lathe(self, profile, loc=(0, 0, 0), mat=None, rot=(0, 0, 0), segs=48, scale=(1, 1, 1)):
        """Spin a (radius, z) profile around local Z. r == 0 points become poles."""
        M = _mtx(loc, rot, scale)
        rings = []
        for (rad, z) in profile:
            if rad <= 1e-6:
                rings.append([self.bm.verts.new(M @ Vector((0, 0, z)))])
            else:
                rings.append([self.bm.verts.new(M @ Vector((rad * math.cos(2 * math.pi * i / segs),
                                                             rad * math.sin(2 * math.pi * i / segs), z)))
                              for i in range(segs)])
        for a, b in zip(rings[:-1], rings[1:]):
            if len(a) == 1 and len(b) == 1:
                continue
            if len(a) == 1:
                for i in range(segs):
                    self.bm.faces.new((a[0], b[i], b[(i + 1) % segs]))
            elif len(b) == 1:
                for i in range(segs):
                    self.bm.faces.new((a[(i + 1) % segs], a[i], b[0]))
            else:
                for i in range(segs):
                    self.bm.faces.new((a[i], a[(i + 1) % segs], b[(i + 1) % segs], b[i]))
        self._assign([v for r in rings for v in r], mat)
        return self

    def obj(self, name, bevel=0.02, seg=3, angle=40.0, smooth=True, shadow=True, parent=None):
        me = bpy.data.meshes.new(name)
        bmesh.ops.recalc_face_normals(self.bm, faces=self.bm.faces[:])
        self.bm.to_mesh(me)
        self.bm.free()
        for m in self.mats:
            me.materials.append(m)
        if smooth:
            for p in me.polygons:
                p.use_smooth = True
        ob = bpy.data.objects.new(name, me)
        bpy.context.scene.collection.objects.link(ob)
        if bevel > 0:
            mod = ob.modifiers.new("bevel", "BEVEL")
            mod.width = bevel
            mod.segments = seg
            mod.limit_method = "ANGLE"
            mod.angle_limit = math.radians(angle)
            mod.harden_normals = smooth
            mod.use_clamp_overlap = True
        ob.visible_shadow = shadow
        if parent is not None:
            ob.parent = parent
        ob["icon_part"] = True
        return ob


# ---------------------------------------------------------------------------
# Scene / render rig
# ---------------------------------------------------------------------------
def _sun(name, az_deg, el_deg, strength, hexcol, angle_deg=8.0, shadow=True):
    ld = bpy.data.lights.new(name, "SUN")
    ld.energy = strength
    ld.color = lin(hexcol)
    ld.angle = math.radians(angle_deg)
    ld.use_shadow = shadow
    ob = bpy.data.objects.new(name, ld)
    bpy.context.scene.collection.objects.link(ob)
    az = CAM_AZ + math.radians(az_deg)
    el = math.radians(el_deg)
    to_light = Vector((math.sin(az) * math.cos(el), -math.cos(az) * math.cos(el), math.sin(el)))
    ob.rotation_euler = (-to_light).to_track_quat("-Z", "Y").to_euler()
    return ob, to_light


LIGHTS = [
    # name, azimuth relative to camera, elevation, strength (W/m^2), colour, soft angle, shadow
    ("key", -48, 52, 3.2, "#FFF4E6", 10.0, True),
    ("fill", 75, 18, 0.9, "#C9D8FF", 30.0, False),
    ("rim", 165, 28, 4.0, "#8FC2FF", 6.0, False),
    ("top", 0, 89, 0.6, "#E8F0FF", 30.0, False),
]
WORLD_TOP, WORLD_HORIZON, WORLD_BOTTOM = "#3A4766", "#232B40", "#0F1320"


def setup_scene(res, samples):
    sc = bpy.context.scene
    for ob in list(bpy.data.objects):
        bpy.data.objects.remove(ob, do_unlink=True)
    sc.render.engine = "BLENDER_EEVEE"
    sc.render.resolution_x = sc.render.resolution_y = res
    sc.render.resolution_percentage = 100
    sc.render.film_transparent = True
    sc.render.image_settings.file_format = "PNG"
    sc.render.image_settings.color_mode = "RGBA"
    sc.render.image_settings.color_depth = "8"
    sc.render.image_settings.compression = 15
    sc.eevee.taa_render_samples = samples
    sc.eevee.use_raytracing = True
    sc.eevee.use_shadows = True
    sc.eevee.fast_gi_method = "GLOBAL_ILLUMINATION"
    sc.view_settings.view_transform = "Standard"
    sc.view_settings.look = "None"
    sc.view_settings.exposure = 0.0
    sc.view_settings.gamma = 1.0
    sc.display_settings.display_device = "sRGB"

    # world: soft gradient dome (top-lit), acts as ambient fill
    w = bpy.data.worlds.new("IconWorld")
    sc.world = w
    w.use_nodes = True
    nt = w.node_tree
    for n in list(nt.nodes):
        nt.nodes.remove(n)
    tc = nt.nodes.new("ShaderNodeTexCoord")
    sep = nt.nodes.new("ShaderNodeSeparateXYZ")
    nt.links.new(tc.outputs["Generated"], sep.inputs[0])
    cr = nt.nodes.new("ShaderNodeValToRGB")
    cr.color_ramp.elements[0].position = 0.0
    cr.color_ramp.elements[0].color = lin(WORLD_BOTTOM) + (1,)
    cr.color_ramp.elements[1].position = 1.0
    cr.color_ramp.elements[1].color = lin(WORLD_TOP) + (1,)
    e = cr.color_ramp.elements.new(0.5)
    e.color = lin(WORLD_HORIZON) + (1,)
    mr = nt.nodes.new("ShaderNodeMapRange")
    mr.inputs["From Min"].default_value = -1.0
    mr.inputs["From Max"].default_value = 1.0
    nt.links.new(sep.outputs["Z"], mr.inputs["Value"])
    nt.links.new(mr.outputs[0], cr.inputs[0])
    bg = nt.nodes.new("ShaderNodeBackground")
    bg.inputs["Strength"].default_value = 1.0
    nt.links.new(cr.outputs[0], bg.inputs["Color"])
    wo = nt.nodes.new("ShaderNodeOutputWorld")
    nt.links.new(bg.outputs[0], wo.inputs["Surface"])

    # AOV used as the bloom source (only emissive materials write to it)
    vl = sc.view_layers[0]
    if "glow" not in [a.name for a in vl.aovs]:
        a = vl.aovs.add()
        a.name = "glow"
        a.type = "COLOR"

    _setup_compositor(sc)


def _setup_compositor(sc):
    ng = bpy.data.node_groups.new("IconComp", "CompositorNodeTree")
    ng.interface.new_socket("Image", in_out="OUTPUT", socket_type="NodeSocketColor")
    sc.compositing_node_group = ng
    N, L = ng.nodes, ng.links
    rl = N.new("CompositorNodeRLayers")
    glare = N.new("CompositorNodeGlare")
    glare.inputs["Type"].default_value = "Bloom"
    glare.inputs["Quality"].default_value = "High"
    glare.inputs["Threshold"].default_value = 0.0
    glare.inputs["Smoothness"].default_value = 0.0
    glare.inputs["Strength"].default_value = 1.15
    glare.inputs["Size"].default_value = 0.55
    L.new(rl.outputs["glow"], glare.inputs["Image"])
    gain = N.new("ShaderNodeMix")
    gain.data_type = "RGBA"
    gain.blend_type = "ADD"
    gain.inputs[0].default_value = 1.0
    L.new(rl.outputs["Image"], gain.inputs[6])
    L.new(glare.outputs["Glare"], gain.inputs[7])
    # alpha: screen-combine the object alpha with the glow's brightest channel
    sep = N.new("CompositorNodeSeparateColor")
    L.new(glare.outputs["Glare"], sep.inputs[0])
    m1 = N.new("ShaderNodeMath"); m1.operation = "MAXIMUM"
    L.new(sep.outputs["Red"], m1.inputs[0]); L.new(sep.outputs["Green"], m1.inputs[1])
    m2 = N.new("ShaderNodeMath"); m2.operation = "MAXIMUM"
    L.new(m1.outputs[0], m2.inputs[0]); L.new(sep.outputs["Blue"], m2.inputs[1])
    m2.use_clamp = True
    # drop the faint bloom tail so the frame edges stay fully transparent
    floor = N.new("ShaderNodeMapRange")
    floor.inputs["From Min"].default_value = 0.015
    floor.inputs["From Max"].default_value = 1.0
    floor.clamp = True
    L.new(m2.outputs[0], floor.inputs["Value"])
    g_a = floor.outputs[0]
    # a' = a + g - a*g
    mul = N.new("ShaderNodeMath"); mul.operation = "MULTIPLY"
    L.new(rl.outputs["Alpha"], mul.inputs[0]); L.new(g_a, mul.inputs[1])
    add = N.new("ShaderNodeMath"); add.operation = "ADD"
    L.new(rl.outputs["Alpha"], add.inputs[0]); L.new(g_a, add.inputs[1])
    sub = N.new("ShaderNodeMath"); sub.operation = "SUBTRACT"; sub.use_clamp = True
    L.new(add.outputs[0], sub.inputs[0]); L.new(mul.outputs[0], sub.inputs[1])
    sa = N.new("CompositorNodeSetAlpha")
    sa.inputs["Type"].default_value = "Replace Alpha"
    L.new(gain.outputs[2], sa.inputs["Image"])
    L.new(sub.outputs[0], sa.inputs["Alpha"])
    go = N.new("NodeGroupOutput")
    L.new(sa.outputs[0], go.inputs[0])


def setup_camera_and_lights():
    sc = bpy.context.scene
    cd = bpy.data.cameras.new("IconCam")
    cd.type = "ORTHO"
    cd.clip_start = 0.1
    cd.clip_end = 500
    cam = bpy.data.objects.new("IconCam", cd)
    sc.collection.objects.link(cam)
    sc.camera = cam
    D = 60.0
    cam.location = (D * math.sin(CAM_AZ) * math.cos(CAM_EL), -D * math.cos(CAM_AZ) * math.cos(CAM_EL),
                    D * math.sin(CAM_EL))
    cam.rotation_euler = (math.pi / 2 - CAM_EL, 0.0, CAM_AZ)
    lights = {}
    for (n, az, el, s, col, ang, sh) in LIGHTS:
        lights[n] = _sun(n, az, el, s, col, ang, sh)
    return cam, lights


def _lum(c):
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2]


def shadow_catcher(lights, radius, center=(0, 0), strength=0.85):
    """A ground plane that only shows the darkening caused by the icon (EEVEE 'Shader to RGB' trick)."""
    # expected brightness of an unshadowed white diffuse floor
    lref = _lum(lin(WORLD_TOP)) * 0.75 + _lum(lin(WORLD_HORIZON)) * 0.25
    for (ob, to_l) in lights.values():
        lref += ob.data.energy * max(0.0, to_l.z) * _lum(ob.data.color) / math.pi
    m, nt, out = _new_mat("shadow_catcher")
    d = nt.nodes.new("ShaderNodeBsdfDiffuse")
    d.inputs["Color"].default_value = (1, 1, 1, 1)
    s2r = nt.nodes.new("ShaderNodeShaderToRGB")
    nt.links.new(d.outputs[0], s2r.inputs[0])
    bw = nt.nodes.new("ShaderNodeRGBToBW")
    nt.links.new(s2r.outputs["Color"], bw.inputs[0])
    mr = nt.nodes.new("ShaderNodeMapRange")  # lum: lref*0.97 -> 0 alpha, 0 -> strength
    mr.inputs["From Min"].default_value = lref * 0.97
    mr.inputs["From Max"].default_value = 0.0
    mr.inputs["To Min"].default_value = 0.0
    mr.inputs["To Max"].default_value = strength
    mr.clamp = True
    nt.links.new(bw.outputs[0], mr.inputs["Value"])
    # radial fade
    tc = nt.nodes.new("ShaderNodeTexCoord")
    vl = nt.nodes.new("ShaderNodeVectorMath"); vl.operation = "LENGTH"
    nt.links.new(tc.outputs["Object"], vl.inputs[0])
    fade = nt.nodes.new("ShaderNodeMapRange")
    fade.interpolation_type = "SMOOTHSTEP"
    fade.inputs["From Min"].default_value = radius
    fade.inputs["From Max"].default_value = radius * 0.55
    nt.links.new(vl.outputs["Value"], fade.inputs["Value"])
    mul = nt.nodes.new("ShaderNodeMath"); mul.operation = "MULTIPLY"
    nt.links.new(mr.outputs[0], mul.inputs[0]); nt.links.new(fade.outputs[0], mul.inputs[1])
    tr = nt.nodes.new("ShaderNodeBsdfTransparent")
    em = nt.nodes.new("ShaderNodeEmission")
    em.inputs["Color"].default_value = lin("#05070D") + (1,)
    mix = nt.nodes.new("ShaderNodeMixShader")
    nt.links.new(mul.outputs[0], mix.inputs[0])
    nt.links.new(tr.outputs[0], mix.inputs[1])
    nt.links.new(em.outputs[0], mix.inputs[2])
    nt.links.new(mix.outputs[0], out.inputs["Surface"])
    m.surface_render_method = "BLENDED"
    me = bpy.data.meshes.new("shadow_plane")
    bm = bmesh.new()
    bmesh.ops.create_grid(bm, x_segments=1, y_segments=1, size=radius * 1.2)
    bm.to_mesh(me)
    bm.free()
    me.materials.append(m)
    ob = bpy.data.objects.new("shadow_plane", me)
    ob.location = (center[0], center[1], center[2] if len(center) > 2 else 0.0)
    ob.visible_shadow = False
    ob.visible_diffuse = False
    ob.visible_glossy = False
    bpy.context.scene.collection.objects.link(ob)
    return ob


def fit_camera(cam):
    """Centre the ortho camera on the icon parts and scale so the larger extent fills FILL of the frame."""
    bpy.context.view_layer.update()
    dg = bpy.context.evaluated_depsgraph_get()
    inv = cam.matrix_world.inverted()
    xs, ys = [], []
    for ob in bpy.context.scene.objects:
        if ob.type not in ("MESH", "CURVE") or not ob.get("icon_part") or ob.get("no_fit"):
            continue
        ev = ob.evaluated_get(dg)
        me = ev.to_mesh()
        mw = ob.matrix_world
        for v in me.vertices:
            p = inv @ (mw @ v.co)
            xs.append(p.x)
            ys.append(p.y)
        ev.to_mesh_clear()
    cx, cy = (min(xs) + max(xs)) / 2, (min(ys) + max(ys)) / 2
    w, h = max(xs) - min(xs), max(ys) - min(ys)
    cam.location = cam.matrix_world @ Vector((cx, cy, 0.0))
    cam.data.ortho_scale = max(w, h) / FILL


def clear_icon():
    for ob in list(bpy.data.objects):
        if ob.get("icon_part") or ob.name.startswith("shadow_plane"):
            bpy.data.objects.remove(ob, do_unlink=True)
    for coll in (bpy.data.meshes, bpy.data.curves, bpy.data.lights, bpy.data.textures):
        for d in list(coll):
            if d.users == 0:
                coll.remove(d)
    for m in list(bpy.data.materials):
        if m.name.startswith("shadow_catcher") and m.users == 0:
            bpy.data.materials.remove(m)


def root(name="root", loc=(0, 0, 0), rot=(0, 0, 0), scale=1.0):
    """Empty used to pose / scale a whole model."""
    e = bpy.data.objects.new(name, None)
    bpy.context.scene.collection.objects.link(e)
    e.location = loc
    e.rotation_euler = rot
    e.scale = (scale, scale, scale) if isinstance(scale, (int, float)) else scale
    e["icon_part"] = True
    return e


def tube(name, pts, radius, mat, parent=None, res=10, bevel_res=4, shadow=True, radii=None):
    """Smooth bezier tube through pts (auto handles). radii: optional per-point scale of `radius` (tapering)."""
    cu = bpy.data.curves.new(name, "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = radius
    cu.bevel_resolution = bevel_res
    cu.resolution_u = res
    cu.use_fill_caps = True
    sp = cu.splines.new("BEZIER")
    sp.bezier_points.add(len(pts) - 1)
    for i, (bp, p) in enumerate(zip(sp.bezier_points, pts)):
        bp.co = p
        bp.handle_left_type = bp.handle_right_type = "AUTO"
        if radii is not None:
            bp.radius = radii[i]
    sp.use_smooth = True
    cu.materials.append(mat)
    ob = bpy.data.objects.new(name, cu)
    bpy.context.scene.collection.objects.link(ob)
    ob.visible_shadow = shadow
    if parent is not None:
        ob.parent = parent
    ob["icon_part"] = True
    return ob


def point_light(name, loc, energy, hexcol, radius=0.2, parent=None):
    ld = bpy.data.lights.new(name, "POINT")
    ld.energy = energy
    ld.color = lin(hexcol)
    ld.shadow_soft_size = radius
    ob = bpy.data.objects.new(name, ld)
    bpy.context.scene.collection.objects.link(ob)
    ob.location = loc
    if parent is not None:
        ob.parent = parent
    ob["icon_part"] = True
    return ob


def star_pts(n, r_out, r_in, phase=math.pi / 2):
    pts = []
    for i in range(2 * n):
        r = r_out if i % 2 == 0 else r_in
        a = phase + math.pi * i / n
        pts.append((r * math.cos(a), r * math.sin(a)))
    return pts


def sparkle_pts(r, p=2.6, n=72, squash=1.0):
    """Four-point 'sparkle' (astroid-like, concave sides)."""
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        c, s = math.cos(t), math.sin(t)
        pts.append((r * math.copysign(abs(c) ** p, c), r * squash * math.copysign(abs(s) ** p, s)))
    return pts


def ngon_pts(n, r, phase=0.0):
    return [(r * math.cos(phase + 2 * math.pi * i / n), r * math.sin(phase + 2 * math.pi * i / n)) for i in range(n)]


def rr_pts(w, h, rad, seg=6):
    """Rounded rectangle outline (CCW)."""
    pts = []
    for cx, cy, a0 in ((w / 2 - rad, h / 2 - rad, 0), (-w / 2 + rad, h / 2 - rad, 90),
                       (-w / 2 + rad, -h / 2 + rad, 180), (w / 2 - rad, -h / 2 + rad, 270)):
        for k in range(seg + 1):
            a = math.radians(a0 + 90 * k / seg)
            pts.append((cx + rad * math.cos(a), cy + rad * math.sin(a)))
    return pts


# ---------------------------------------------------------------------------
# Models. Convention: front faces -Y, ground at z = 0, roughly 3 units across.
# Each returns (shadow_radius or None, shadow_center).
# ---------------------------------------------------------------------------
def build_gen0_laptop():
    body = mat_clay(GRAPHITE, rough=0.5)
    deck = mat_clay(INK, rough=0.6, rim=0.2)
    key = mat_clay("#2A3040", rough=0.45, rim=0.15)
    rgb = mat_emit_ramp([(0.0, TEAL), (0.35, "#6FB8FF"), (0.65, VIOLET), (1.0, ORANGE)], axis="X",
                        strength=1.0, glow=0.6, name="kbd")
    W, D, T = 3.0, 2.0, 0.16
    mb = MB()
    mb.box((W, D, T), (0, 0, T / 2), body)
    mb.obj("laptop_base", bevel=0.06)
    # keyboard: emissive under-plate with dark keycaps on top
    kb = MB()
    kb.box((2.5, 0.98, 0.02), (0, 0.32, T + 0.005), rgb)
    kb.obj("kbd_glow", bevel=0.0)
    keys = MB()
    cols, rows = 12, 4
    kw, gap = 0.17, 0.035
    x0 = -(cols * kw + (cols - 1) * gap) / 2 + kw / 2
    for r in range(rows):
        for c in range(cols):
            keys.box((kw, kw * 0.92, 0.05), (x0 + c * (kw + gap), 0.32 - 0.36 + r * (kw + gap) + 0.0, T + 0.03), key)
    keys.obj("keys", bevel=0.015, seg=2)
    tp = MB()
    tp.box((0.9, 0.5, 0.01), (0, -0.56, T + 0.002), deck)
    tp.obj("touchpad", bevel=0.0)
    strip = MB()
    strip.box((2.2, 0.02, 0.025), (0, -D / 2 - 0.005, T * 0.5), rgb)
    strip.obj("front_strip", bevel=0.0)
    # hinge + lid
    hinge_y, hinge_z = D / 2 - 0.08, T + 0.02
    tilt = math.radians(14)
    LH = 1.95
    lid = MB()
    lid.box((W, 0.12, LH), (0, 0.06, LH / 2), body)
    lid_ob = lid.obj("lid", bevel=0.06)
    piv = bpy.data.objects.new("lid_pivot", None)
    bpy.context.scene.collection.objects.link(piv)
    piv.location = (0, hinge_y, hinge_z)
    piv.rotation_euler = (-tilt, 0, 0)
    piv["icon_part"] = True
    lid_ob.parent = piv
    bez = MB()
    bez.box((W - 0.12, 0.02, LH - 0.12), (0, -0.005, LH / 2 + 0.01), deck)
    bez.obj("bezel", bevel=0.0, parent=piv)
    scr = mat_emit_ramp([(0.0, "#1B2A6B"), (0.55, "#2A4FA0"), (1.0, "#3FA9C9")], axis="Z",
                        strength=1.0, glow=0.35, name="screen")
    s = MB()
    s.box((W - 0.36, 0.01, LH - 0.42), (0, -0.02, LH / 2 + 0.07), scr)
    s.obj("screen", bevel=0.0, parent=piv)
    # screen content: rising bar chart
    bars = MB()
    tealm = mat_emit(TEAL, 1.0, 1.0)
    amb = mat_emit(AMBER, 1.0, 1.2)
    n = 5
    for i in range(n):
        h = 0.22 + i * 0.22
        x = -0.9 + i * 0.45
        bars.box((0.26, 0.012, h), (x, -0.03, 0.32 + h / 2), tealm if i < n - 1 else amb)
    bars.obj("bars", bevel=0.0, parent=piv)
    hinge = MB()
    hinge.cyl(0.07, 2.2, (0, hinge_y, hinge_z), key, rot=(0, math.pi / 2, 0), segs=24)
    hinge.obj("hinge", bevel=0.01)
    return 2.6, (0.2, 0.3)


def _fan(mb, mbe, center, r, axis, ring_mat, disc_mat, hub_mat, blades=7):
    """Case fan facing along +/-axis ('-Y' or '+X'): dark disc, blades, hub and a glowing ring."""
    if axis == "-Y":
        rot = (math.pi / 2, 0, 0)
        out = Vector((0, -1, 0))
    else:
        rot = (0, math.pi / 2, 0)
        out = Vector((1, 0, 0))
    c = Vector(center)
    mb.cyl(r, 0.04, c, disc_mat, rot=rot, segs=40)
    mb.cyl(r * 0.28, 0.08, c + out * 0.02, hub_mat, rot=rot, segs=24)
    for k in range(blades):
        a = 2 * math.pi * k / blades
        # blade: thin slab radiating from the hub, slightly twisted
        if axis == "-Y":
            p = c + Vector((math.cos(a) * r * 0.6, 0, math.sin(a) * r * 0.6)) + out * 0.025
            mb.box((r * 0.62, 0.015, r * 0.26), p, hub_mat, rot=(0, -a, 0))
        else:
            p = c + Vector((0, math.cos(a) * r * 0.6, math.sin(a) * r * 0.6)) + out * 0.025
            mb.box((0.015, r * 0.62, r * 0.26), p, hub_mat, rot=(a, 0, 0))
    mbe.torus(r * 0.98, r * 0.09, c + out * 0.03, ring_mat, rot=rot, segs=48, tsegs=10)


def build_gen1_workstation():
    shell = mat_clay(OFFWHITE, rough=0.5)
    inner = mat_clay(NAVY, rough=0.6, rim=0.1)
    dark = mat_clay(INK, rough=0.5, rim=0.1)
    gpu_m = mat_clay(GRAPHITE, rough=0.45, rim=0.2)
    fanblade = mat_clay("#4A5266", rough=0.5, rim=0.1)
    teal = mat_emit(TEAL, 1.0, 1.0)
    violet = mat_emit(VIOLET, 1.0, 1.0)
    amber = mat_emit(AMBER, 1.0, 0.9)
    L, W, H, t, fz = 2.3, 1.15, 2.55, 0.1, 0.09
    z0 = fz
    mb = MB()
    mb.box((L, t, H), (0, W / 2 - t / 2, z0 + H / 2), shell)            # far side (+Y)
    mb.box((L, W, t), (0, 0, z0 + H - t / 2), shell)                     # top
    mb.box((L, W, t), (0, 0, z0 + t / 2), shell)                         # bottom
    mb.box((t * 1.6, W, H), (L / 2 - t * 0.8, 0, z0 + H / 2), shell)     # front (+X)
    mb.box((t, W, H), (-L / 2 + t / 2, 0, z0 + H / 2), shell)            # rear (-X)
    mb.obj("case", bevel=0.05)
    feet = MB()
    for sx in (-1, 1):
        for sy in (-1, 1):
            feet.cyl(0.09, fz, (sx * (L / 2 - 0.25), sy * (W / 2 - 0.2), fz / 2), dark, segs=20)
    feet.obj("feet", bevel=0.02)
    # interior (kept below the band hidden by the top panel from this camera angle)
    xi0, xi1 = -L / 2 + t, L / 2 - 1.6 * t
    xc, Li = (xi0 + xi1) / 2, xi1 - xi0
    yb = W / 2 - t
    inn = MB()
    inn.box((Li, 0.04, H - 2 * t), (xc, yb - 0.02, z0 + H / 2), inner)                     # motherboard
    inn.box((Li, W - t - 0.08, 0.36), (xc, -t / 2 + 0.04, z0 + t + 0.18), dark)             # PSU shroud
    inn.box((0.46, 0.14, 0.46), (xc - 0.35, yb - 0.1, z0 + 1.72), gpu_m)                   # CPU block
    for i in range(4):
        inn.box((0.06, 0.16, 0.5), (xc + 0.12 + i * 0.1, yb - 0.1, z0 + 1.72), gpu_m)      # RAM
    inn.obj("interior", bevel=0.02)
    glow = MB()
    for i in range(4):
        glow.box((0.065, 0.17, 0.08), (xc + 0.12 + i * 0.1, yb - 0.1, z0 + 2.0), violet)
    glow.box((Li * 0.8, 0.02, 0.04), (xc, -W / 2 + 0.11, z0 + t + 0.27), teal)              # shroud strip
    glow.torus(0.16, 0.03, (xc - 0.35, yb - 0.18, z0 + 1.72), violet, rot=(math.pi / 2, 0, 0), segs=36)
    glow.obj("interior_glow", bevel=0.0)
    point_light("case_rgb", (xc, -0.05, z0 + 1.45), 60.0, VIOLET, radius=0.3)
    point_light("case_rgb2", (xc + 0.4, -0.2, z0 + 0.65), 25.0, TEAL, radius=0.3)
    # big vertical-mount GPU facing the glass
    gy = -W / 2 + 0.36
    gz = z0 + 0.98
    g = MB()
    g.box((Li - 0.1, 0.22, 0.78), (xc, gy, gz), gpu_m)
    g.obj("gpu", bevel=0.05)
    fans, fan_glow = MB(), MB()
    for i in range(3):
        _fan(fans, fan_glow, (xc - 0.62 + i * 0.62, gy - 0.12, gz - 0.04), 0.27, "-Y", teal, dark, fanblade)
    fans.obj("gpu_fans", bevel=0.008, seg=2)
    fan_glow.box((Li - 0.3, 0.02, 0.04), (xc, gy - 0.12, gz + 0.33), amber)                    # accent strip
    fan_glow.obj("gpu_glow", bevel=0.0)
    # front intake fans on the +X face
    ff, ffg = MB(), MB()
    for i in range(3):
        _fan(ff, ffg, (L / 2 + 0.005, 0, z0 + 0.55 + i * 0.72), 0.3, "+X", teal, dark, fanblade)
    ff.obj("front_fans", bevel=0.008, seg=2)
    ffg.obj("front_fan_glow", bevel=0.0)
    # tempered glass side panel with a soft reflection streak
    gl = MB()
    gl.box((L - 0.12, 0.02, H - 0.12), (0, -W / 2 + 0.015, z0 + H / 2), mat_glass("#B8D4FF", alpha=0.06, rim=0.15, spec=0.5))
    gl.obj("glass", bevel=0.02, shadow=False)
    sk = MB()
    streak = mat_glass("#FFFFFF", alpha=0.16, rim=0.0, spec=0.2)
    for (dx, w) in ((-0.35, 0.32), (0.12, 0.1)):
        sk.box((w, 0.005, H * 1.05), (dx, -W / 2 + 0.002, z0 + H / 2), streak, rot=(0, math.radians(-32), 0))
    sk_ob = sk.obj("glass_streak", bevel=0.0, shadow=False)
    sk_ob["no_fit"] = True
    # clip streaks to the glass with a boolean
    bmod = sk_ob.modifiers.new("clip", "BOOLEAN")
    bmod.operation = "INTERSECT"
    clip = MB()
    clip.box((L - 0.16, 0.2, H - 0.16), (0, -W / 2, z0 + H / 2), streak)
    clip_ob = clip.obj("glass_clip", bevel=0.0, shadow=False)
    clip_ob.hide_render = True
    clip_ob["no_fit"] = True
    bmod.object = clip_ob
    return 2.4, (0.1, 0.3)


def _rack(mb, mbd, mbe, x, y, W, D, H, units, seed, led_count=3, top_glow=True):
    body = mat_clay("#3A4766", rough=0.55)
    post = mat_clay(GRAPHITE, rough=0.5)
    face = mat_clay(STEEL, rough=0.5, rim=0.2)
    dark = mat_clay(INK, rough=0.5, rim=0.1)
    leds = [mat_emit(TEAL, 1.2, 1.0), mat_emit(TEAL, 1.2, 1.0), mat_emit(AMBER, 1.1, 1.0),
            mat_emit(TEAL, 1.2, 1.0), mat_emit(VIOLET, 1.2, 1.1)]
    zb = 0.08
    mb.box((W, D - 0.06, H - zb), (x, y + 0.03, zb + (H - zb) / 2), body)
    mb.box((W - 0.12, D - 0.12, zb), (x, y, zb / 2), dark)
    fy = y - D / 2 + 0.05
    for sx in (-1, 1):
        mb.box((0.11, 0.1, H - zb), (x + sx * (W / 2 - 0.055), fy, zb + (H - zb) / 2), post)
    mb.box((W, 0.1, 0.16), (x, fy, H - 0.08), post)
    mb.box((W, 0.1, 0.14), (x, fy, zb + 0.07), post)
    z_lo, z_hi = zb + 0.16, H - 0.18
    pitch = (z_hi - z_lo) / units
    uy = y - D / 2 + 0.06
    k = seed
    for u in range(units):
        zc = z_lo + pitch * (u + 0.5)
        mbd.box((W - 0.26, 0.08, pitch * 0.8), (x, uy, zc), face)
        # vent / drive slot
        mbd.box((W * 0.36, 0.02, pitch * 0.22), (x - W * 0.12, uy - 0.045, zc - pitch * 0.12), dark)
        # status LEDs on the right, an activity bar on the left
        for j in range(led_count):
            k = (k * 7 + 3) % 11
            m = leds[k % len(leds)]
            mbe.box((0.075, 0.02, 0.075), (x + W / 2 - 0.24 - j * 0.12, uy - 0.05, zc + pitch * 0.12), m)
        bar = leds[(seed + u) % 2]
        mbe.box((W * 0.3, 0.02, 0.045), (x - W * 0.12, uy - 0.05, zc + pitch * 0.17), bar)
    if top_glow:
        mbe.box((W * 0.55, 0.02, 0.04), (x, fy - 0.051, H - 0.08), mat_emit(TEAL, 1.2, 1.0))
    # side panel grooves (+X)
    for gz in (0.35, 0.65):
        mbd.box((0.02, D * 0.75, 0.035), (x + W / 2 + 0.002, y + 0.05, H * gz), dark)


def build_gen2_rack():
    mb, mbd, mbe = MB(), MB(), MB()
    _rack(mb, mbd, mbe, 0, 0, 1.35, 1.35, 3.0, 7, seed=2)
    mb.obj("rack", bevel=0.05)
    mbd.obj("rack_detail", bevel=0.015, seg=2)
    mbe.obj("rack_leds", bevel=0.008, seg=1)
    return 1.9, (0.2, 0.3)


def build_gen3_cluster():
    mb, mbd, mbe = MB(), MB(), MB()
    W, D, H = 1.0, 1.25, 2.4
    n = 4
    gap = 0.06
    xs = [(i - (n - 1) / 2) * (W + gap) for i in range(n)]
    floor = MB()
    fw = n * (W + gap) + 0.5
    floor.box((fw, D + 0.7, 0.14), (0, 0.05, 0.07), mat_clay(SLATE, rough=0.6))
    # raised floor tile seams
    for i in range(1, int(fw / 0.5)):
        floor.box((0.015, D + 0.7, 0.01), (-fw / 2 + i * 0.5, 0.05, 0.142), mat_clay("#4E5A72", rough=0.6, rim=0.0))
    floor.obj("floor", bevel=0.04)
    for i, x in enumerate(xs):
        _rack(mb, mbd, mbe, x, 0, W, D, H + 0.14, 6, seed=i * 3 + 1, led_count=2, top_glow=False)
    mb.obj("racks", bevel=0.04)
    mbd.obj("racks_detail", bevel=0.012, seg=2)
    mbe.obj("racks_leds", bevel=0.006, seg=1)
    # overhead cable tray on two posts
    tray = MB()
    tz = H + 0.14 + 0.55
    tm = mat_clay(STEEL, rough=0.45)
    tw = fw - 0.2
    tray.box((tw, 0.5, 0.05), (0, 0.15, tz), tm)
    for sy in (-1, 1):
        tray.box((tw, 0.04, 0.16), (0, 0.15 + sy * 0.25, tz + 0.06), tm)
    for sx in (-1, 1):
        tray.box((0.09, 0.09, tz), (sx * (tw / 2 - 0.05), 0.15 + 0.3, tz / 2), mat_clay(GRAPHITE))
    tray.obj("tray", bevel=0.015)
    cm = [mat_emit(TEAL, 1.2, 1.1), mat_emit(VIOLET, 1.2, 1.2)]
    # cable bundle in the tray
    for j, yy in enumerate((0.02, 0.15, 0.28)):
        tube("bundle%d" % j, [(-tw / 2 + 0.1, yy, tz + 0.07), (tw / 2 - 0.1, yy, tz + 0.07)], 0.045,
             cm[j % 2])
    # drops from tray into each rack top
    for i, x in enumerate(xs):
        for j, dx in enumerate((-0.18, 0.18)):
            m = cm[(i + j) % 2]
            top = H + 0.14
            tube("drop%d_%d" % (i, j), [(x + dx, -0.02, tz + 0.05),
                                        (x + dx, -0.16, tz - 0.12),
                                        (x + dx, -0.24, tz - 0.36),
                                        (x + dx, -0.26, top - 0.02)], 0.04, m)
    return 3.2, (0.1, 0.3)


def _datahall(mb, mbd, mbe, ox, oy, sx, sy, h, roof=(3, 2), z0=0.0, door=True, band=TEAL):
    wall = mat_clay(OFFWHITE, rough=0.55)
    roofm = mat_clay(BONE, rough=0.6, rim=0.15)
    base = mat_clay(GRAPHITE, rough=0.6)
    unit = mat_clay(STEEL, rough=0.5)
    dark = mat_clay(INK, rough=0.5, rim=0.1)
    seam = mat_clay("#C4C0B8", rough=0.6, rim=0.1)
    glow = mat_emit(band, 1.15, 1.0)
    fan = mat_emit(TEAL, 0.9, 0.5)
    mb.box((sx + 0.08, sy + 0.08, 0.06), (ox, oy, z0 + 0.03), base)
    zt = z0 + 0.06 + h
    mb.box((sx, sy, h), (ox, oy, z0 + 0.06 + h / 2), wall)
    # parapet
    pt = 0.07
    mb.box((sx, pt, 0.1), (ox, oy - sy / 2 + pt / 2, zt + 0.05), wall)
    mb.box((sx, pt, 0.1), (ox, oy + sy / 2 - pt / 2, zt + 0.05), wall)
    mb.box((pt, sy, 0.1), (ox - sx / 2 + pt / 2, oy, zt + 0.05), wall)
    mb.box((pt, sy, 0.1), (ox + sx / 2 - pt / 2, oy, zt + 0.05), wall)
    mbd.box((sx - 2 * pt, sy - 2 * pt, 0.02), (ox, oy, zt + 0.01), roofm)
    # light band on the two visible facades
    bz = z0 + 0.06 + h * 0.72
    mbe.box((sx * 0.86, 0.02, 0.11), (ox, oy - sy / 2 - 0.006, bz), glow)
    mbe.box((0.02, sy * 0.8, 0.11), (ox + sx / 2 + 0.006, oy, bz), glow)
    # facade pilasters
    npil = max(2, int(sx / 0.45))
    for i in range(npil + 1):
        px = ox - sx / 2 + 0.12 + i * (sx - 0.24) / npil
        mbd.box((0.04, 0.03, h * 0.55), (px, oy - sy / 2 - 0.01, z0 + 0.06 + h * 0.3), seam)
    if door:
        mbd.box((0.3, 0.03, 0.36), (ox - sx * 0.3, oy - sy / 2 - 0.012, z0 + 0.06 + 0.18), dark)
        mbe.box((0.12, 0.03, 0.03), (ox - sx * 0.3, oy - sy / 2 - 0.015, z0 + 0.06 + 0.42),
                mat_emit(AMBER, 1.1, 1.0))
    # rooftop chillers with fans
    nx, ny = roof
    uw = (sx - 0.35) / nx
    ud = (sy - 0.35) / ny
    for i in range(nx):
        for j in range(ny):
            cx = ox - sx / 2 + 0.175 + uw * (i + 0.5)
            cy = oy - sy / 2 + 0.175 + ud * (j + 0.5)
            mbd.box((uw * 0.82, ud * 0.8, 0.2), (cx, cy, zt + 0.1 + 0.02), unit)
            r = min(uw, ud) * 0.3
            mbd.cyl(r, 0.03, (cx, cy, zt + 0.235), dark, segs=24)
            mbd.cyl(r * 0.3, 0.05, (cx, cy, zt + 0.24), unit, segs=16)
            mbe.torus(r, r * 0.12, (cx, cy, zt + 0.25), fan, segs=32, tsegs=8)


def build_gen4_datahall():
    mb, mbd, mbe = MB(), MB(), MB()
    _datahall(mb, mbd, mbe, 0, 0, 3.4, 2.2, 0.95, roof=(4, 2))
    # side annex: generator + transformer
    mbd.box((0.6, 0.9, 0.5), (-2.05, -0.3, 0.25), mat_clay(STEEL, rough=0.5))
    mbd.box((0.6, 0.06, 0.05), (-2.05, -0.3 - 0.46, 0.38), mat_emit(AMBER, 1.0, 0.8))
    mb.obj("hall", bevel=0.04)
    mbd.obj("hall_detail", bevel=0.015, seg=2)
    mbe.obj("hall_glow", bevel=0.005, seg=1)
    return 3.0, (0.0, 0.2)


def build_gen5_campus():
    g = 0.32  # ground tile thickness; buildings sit on top
    tile = MB()
    tile.prism(rr_pts(4.6, 4.6, 0.45), g - 0.06, (0, 0, (g - 0.06) / 2), mat_clay("#3B4358", rough=0.7))
    tile.prism(rr_pts(4.6, 4.6, 0.45), 0.08, (0, 0, g - 0.04), mat_clay("#4E7468", rough=0.75, rim=0.2))
    tile.obj("tile", bevel=0.05)
    road = mat_clay("#7D8597", rough=0.7, rim=0.1)
    mark = mat_clay("#C9C6BE", rough=0.7, rim=0.0)
    rd = MB()
    rd.box((4.3, 0.34, 0.02), (0, 0.02, g + 0.005), road)
    rd.box((0.34, 2.1, 0.02), (0.32, -1.18, g + 0.005), road)
    for i in range(8):
        rd.box((0.2, 0.03, 0.01), (-1.9 + i * 0.55, 0.02, g + 0.017), mark)
    rd.obj("roads", bevel=0.0)
    mb, mbd, mbe = MB(), MB(), MB()
    _datahall(mb, mbd, mbe, -0.75, 1.05, 2.5, 1.45, 0.62, roof=(4, 2), z0=g)
    _datahall(mb, mbd, mbe, 1.38, 1.05, 1.25, 1.45, 0.62, roof=(2, 2), z0=g, door=False)
    _datahall(mb, mbd, mbe, -1.12, -1.05, 1.75, 1.35, 0.55, roof=(2, 2), z0=g, band=VIOLET)
    # substation: pad, transformers, gantry
    pad = mat_clay("#9AA1AE", rough=0.7, rim=0.1)
    tr = mat_clay(STEEL, rough=0.5)
    fin = mat_clay("#6F7B92", rough=0.5)
    sxc, syc = 1.42, -1.1
    mbd.box((1.35, 1.15, 0.05), (sxc, syc, g + 0.025), pad)
    for k, dx in enumerate((-0.3, 0.3)):
        x = sxc + dx
        mbd.box((0.38, 0.5, 0.42), (x, syc + 0.05, g + 0.05 + 0.21), tr)
        for f in range(4):  # radiator fins on the front
            mbd.box((0.04, 0.08, 0.32), (x - 0.13 + f * 0.087, syc - 0.22, g + 0.05 + 0.2), fin)
        for b in (-0.1, 0.1):
            mbd.cyl(0.035, 0.2, (x + b, syc + 0.05, g + 0.47 + 0.1), mat_clay(OFFWHITE), segs=12)
        mbe.box((0.2, 0.02, 0.04), (x, syc + 0.05 - 0.26, g + 0.38), mat_emit(AMBER, 1.0, 0.9))
    # gantry poles + crossbar
    for dx in (-0.55, 0.55):
        mbd.box((0.06, 0.06, 0.95), (sxc + dx, syc + 0.45, g + 0.475), mat_clay(GRAPHITE))
    mbd.box((1.2, 0.06, 0.06), (sxc, syc + 0.45, g + 0.9), mat_clay(GRAPHITE))
    mb.obj("halls", bevel=0.035)
    mbd.obj("campus_detail", bevel=0.012, seg=2)
    mbe.obj("campus_glow", bevel=0.004, seg=1)
    # power lines from the gantry to the big hall
    lm = mat_emit(TEAL, 1.0, 0.8)
    for dx in (-0.35, 0.35):
        tube("line%d" % (dx > 0), [(sxc + dx, syc + 0.45, g + 0.9), (sxc + dx * 0.6, syc + 1.2, g + 0.8),
                                   (1.38 + dx * 0.5, 0.33, g + 0.55)], 0.018, lm)
    # a few trees
    tr_m = mat_clay("#5F9C7E", rough=0.7)
    trunk = mat_clay("#6B5A4C", rough=0.7, rim=0.0)
    trees = MB()
    for (x, y, s) in ((-2.0, -0.2, 1.0), (2.0, -0.25, 0.9), (-0.05, -1.95, 0.85), (-2.0, 1.95, 0.8),
                      (0.55, -0.45, 0.7)):
        trees.cyl(0.04 * s, 0.18 * s, (x, y, g + 0.09 * s), trunk, segs=8)
        trees.ico(0.2 * s, (x, y, g + 0.3 * s), tr_m, scale=(1, 1, 1.15), subdiv=1)
    trees.obj("trees", bevel=0.0, smooth=False)
    return 3.6, (0.0, 0.0)


def build_gen6_fab():
    mb, mbd, mbe = MB(), MB(), MB()
    wall = mat_clay(OFFWHITE, rough=0.55)
    roofm = mat_clay(BONE, rough=0.6, rim=0.15)
    steel = mat_clay(STEEL, rough=0.45)
    dark = mat_clay(INK, rough=0.5, rim=0.1)
    vio = mat_emit(VIOLET, 1.2, 1.1)
    teal = mat_emit(TEAL, 1.2, 1.0)
    bx, by, bw, bd, bh = 0.55, 0.55, 2.7, 1.8, 1.0
    mb.box((bw + 0.08, bd + 0.08, 0.06), (bx, by, 0.03), mat_clay(GRAPHITE))
    mb.box((bw, bd, bh), (bx, by, 0.06 + bh / 2), wall)
    mb.box((bw * 0.55, bd * 0.6, 0.42), (bx - bw * 0.18, by + bd * 0.1, 0.06 + bh + 0.21), wall)   # cleanroom block
    mbd.box((bw - 0.1, bd - 0.1, 0.02), (bx, by, 0.06 + bh + 0.005), roofm)
    # facade bands
    mbe.box((bw * 0.88, 0.02, 0.075), (bx, by - bd / 2 - 0.006, 0.06 + bh * 0.7), vio)
    mbe.box((0.02, bd * 0.8, 0.075), (bx + bw / 2 + 0.006, by, 0.06 + bh * 0.7), vio)
    mbe.box((bw * 0.45, 0.02, 0.06), (bx - bw * 0.18, by + bd * 0.1 - bd * 0.3 - 0.006, 0.06 + bh + 0.28), teal)
    # exhaust stacks
    for i, (dx, dy, hh) in enumerate(((0.55, 0.45, 1.05), (0.95, 0.45, 0.85), (0.75, 0.05, 0.7))):
        x, y = bx + dx, by + dy
        mbd.cyl(0.14, hh, (x, y, 0.06 + bh + hh / 2), steel, segs=28)
        mbd.cyl(0.155, 0.06, (x, y, 0.06 + bh + hh * 0.45), dark, segs=28)
        mbe.torus(0.135, 0.025, (x, y, 0.06 + bh + hh), teal, segs=32, tsegs=8)
    # roof HVAC
    for dx in (-0.95, -0.35):
        mbd.box((0.45, 0.4, 0.18), (bx + dx, by - 0.5, 0.06 + bh + 0.09), steel)
        mbd.cyl(0.13, 0.03, (bx + dx, by - 0.5, 0.06 + bh + 0.19), dark, segs=20)
    mb.obj("fab", bevel=0.04)
    mbd.obj("fab_detail", bevel=0.015, seg=2)
    mbe.obj("fab_glow", bevel=0.005, seg=1)
    # the hero: a big glowing wafer on a cradle, turned towards the camera
    wr = root("wafer_root", loc=(-0.95, -1.1, 0.0), rot=(0, 0, CAM_AZ * 0.8))
    R, th = 1.2, 0.07
    zc = R + 0.16
    disc = MB()
    disc.cyl(R, th, (0, 0, 0), mat_clay("#B9C3D6", rough=0.28, metal=0.6, rim=0.4), rot=(math.pi / 2, 0, 0), segs=96)
    disc_ob = disc.obj("wafer", bevel=0.02, seg=2)
    tilt = root("wafer_tilt", loc=(0, 0, zc), rot=(math.radians(-10), 0, 0))
    tilt.parent = wr
    disc_ob.parent = tilt
    dies = MB()
    dm = mat_emit_ramp([(0.0, VIOLET), (0.5, "#7FA8FF"), (1.0, TEAL)], axis="X", strength=1.05, glow=1.0,
                       name="dies")
    s, gap = 0.19, 0.03
    n = int(2 * R / (s + gap)) + 1
    for i in range(n):
        for j in range(n):
            u = (i - (n - 1) / 2) * (s + gap)
            v = (j - (n - 1) / 2) * (s + gap)
            corner = max(math.hypot(u + a * s / 2, v + b * s / 2) for a in (-1, 1) for b in (-1, 1))
            if corner < R - 0.07:
                dies.box((s, 0.02, s), (u, -th / 2 - 0.008, v), dm)
    dies.obj("dies", bevel=0.004, seg=1, parent=tilt)
    cr = MB()
    cm = mat_clay(GRAPHITE, rough=0.5)
    cr.box((1.0, 0.5, 0.14), (0, 0.0, 0.07), cm)
    for sx in (-1, 1):
        cr.box((0.12, 0.22, 0.34), (sx * 0.42, 0.0, 0.2), cm)
    cr.obj("cradle", bevel=0.04, parent=wr)
    return 3.2, (0.0, 0.0)


def build_gen7_fusion():
    plinth = MB()
    plinth.cyl(1.95, 0.2, (0, 0, 0.1), mat_clay(SLATE, rough=0.6), segs=64)
    plinth.cyl(1.7, 0.14, (0, 0, 0.27), mat_clay("#3A4766", rough=0.6), segs=64)
    plinth.obj("plinth", bevel=0.04)
    pe = MB()
    pe.torus(1.82, 0.025, (0, 0, 0.2), mat_emit(TEAL, 1.0, 0.8), segs=96, tsegs=8)
    pe.obj("plinth_glow", bevel=0.0)
    cz = 1.25
    Rm = 1.08
    legs = MB()
    for k in range(8):
        a = 2 * math.pi * k / 8 + math.pi / 8
        legs.cyl(0.075, cz - 0.55, (Rm * math.cos(a), Rm * math.sin(a), 0.34 + (cz - 0.55) / 2),
                 mat_clay(GRAPHITE), segs=16)
    legs.cyl(0.36, 1.5, (0, 0, 0.34 + 0.75), mat_clay(SLATE, rough=0.5), segs=40)          # central solenoid
    legs.obj("supports", bevel=0.03)
    se = MB()
    for zz in (0.65, 1.25, 1.85):
        se.torus(0.37, 0.03, (0, 0, zz), mat_emit(TEAL, 1.2, 1.0), segs=40, tsegs=8)
    se.obj("solenoid_glow", bevel=0.0)
    # plasma: violet tube with a hot inner core
    pl = MB()
    plasma = mat_fresnel_emit([(0.0, "#E6DCFF"), (0.12, VIOLET), (0.5, "#9474FF"), (1.0, "#6A4BE8")],
                              strength=1.0, glow=1.5, name="plasma")
    pl.torus(Rm, 0.22, (0, 0, cz), plasma, segs=96, tsegs=24, rscale=(1.0, 1.2))
    pl.obj("plasma", bevel=0.0, shadow=False)
    # toroidal field coils (D-shaped), 12 around the ring
    coils = MB()
    cm = mat_clay("#5C6884", rough=0.45, rim=0.4)
    for k in range(12):
        a = 2 * math.pi * k / 12
        coils.torus(0.42, 0.075, (Rm * math.cos(a), Rm * math.sin(a), cz), cm,
                    rot=(math.pi / 2, 0, a), segs=28, tsegs=10, scale=(1.0, 1.3, 1.0),
                    rscale=(1.0, 1.6))
    coils.obj("tf_coils", bevel=0.0)
    pf = MB()
    pfm = mat_clay(GRAPHITE, rough=0.5)
    pf.torus(Rm + 0.05, 0.05, (0, 0, cz - 0.62), pfm, segs=96, tsegs=10)       # lower poloidal ring
    pf.obj("pf_coils", bevel=0.0)
    return 2.6, (0.0, 0.0)


def build_gen8_orbital():
    pr = root("planet_root", rot=(0, 0, 0.4))
    p = MB()
    p.sphere(1.3, (0, 0, 0), mat_planet(), segs=64, rings=32)
    p.obj("planet", bevel=0.0, parent=pr)
    ring = root("ring_root", rot=(math.radians(16), math.radians(-14), 0))
    R = 2.15
    st = MB()
    hull = mat_clay(OFFWHITE, rough=0.5)
    modm = mat_clay(STEEL, rough=0.45)
    st.torus(R, 0.13, (0, 0, 0), hull, segs=128, tsegs=14)
    nmod = 10
    for k in range(nmod):
        a = 2 * math.pi * k / nmod
        c = (R * math.cos(a), R * math.sin(a), 0)
        big = k % 2 == 0
        st.cyl(0.2 if big else 0.15, 0.5 if big else 0.36, c, hull if big else modm,
               rot=(math.pi / 2, 0, a), segs=24)
    st.obj("station", bevel=0.03, parent=ring)
    em = MB()
    em.torus(R + 0.125, 0.03, (0, 0, 0), mat_emit(TEAL, 1.2, 1.0), segs=128, tsegs=8)
    for k in range(nmod):
        a = 2 * math.pi * k / nmod
        rr = R + (0.2 if k % 2 == 0 else 0.15)
        em.box((0.04, 0.3 if k % 2 == 0 else 0.2, 0.07), (rr * math.cos(a), rr * math.sin(a), 0),
               mat_emit(AMBER, 1.2, 1.0), rot=(0, 0, a))
    em.obj("station_glow", bevel=0.0, parent=ring)
    # solar wings at 4 points
    sp = MB()
    panel = mat_clay("#33468C", rough=0.35, rim=0.35, coat=0.6)
    strut = mat_clay(GRAPHITE)
    for k in range(4):
        a = 2 * math.pi * (k + 0.5) / 4
        c, s_ = math.cos(a), math.sin(a)
        sp.box((0.62, 0.06, 0.06), ((R + 0.38) * c, (R + 0.38) * s_, 0), strut, rot=(0, 0, a))
        for side in (-1, 1):  # wings lie in the ring plane, either side of the strut
            off = side * 0.23
            sp.box((0.46, 0.36, 0.03), ((R + 0.46) * c - s_ * off, (R + 0.46) * s_ + c * off, 0), panel,
                   rot=(0, 0, a))
    sp.obj("solar", bevel=0.012, seg=2, parent=ring)
    return None


def build_gen9_dyson():
    star = MB()
    star.sphere(0.95, (0, 0, 0), mat_fresnel_emit([(0.0, "#FFE9AE"), (0.06, AMBER), (0.3, "#FFA54A"),
                                                    (0.65, ORANGE), (1.0, "#E8502A")],
                                                   strength=1.0, glow=1.0, name="star"), segs=64, rings=32)
    star.obj("star", bevel=0.0, shadow=False)
    point_light("star_light", (0, 0, 0), 900.0, AMBER, radius=0.95)
    frame = mat_clay(STEEL, rough=0.4, rim=0.3)
    cell = mat_glowclay("#2C3F95", emission=0.25, glow=0.0, rough=0.3, emit_hex=VIOLET)
    orbit = mat_emit(TEAL, 0.7, 0.4)
    rings = [  # radius, inclination, node, count, phase
        (1.7, 72, 25, 9, 0.0),
        (2.0, 18, 120, 11, 0.2),
        (1.85, 48, -55, 10, 0.5),
    ]
    pan, cel, orb = MB(), MB(), MB()
    for (r, inc, node, n, ph) in rings:
        Rot = Euler((math.radians(inc), 0, math.radians(node))).to_matrix()
        orb.torus(r, 0.008, (0, 0, 0), orbit, rot=Euler((math.radians(inc), 0, math.radians(node))), segs=128,
                  tsegs=6)
        for k in range(n):
            a = 2 * math.pi * (k + ph) / n
            p = Rot @ Vector((r * math.cos(a), r * math.sin(a), 0))
            q = p.normalized().to_track_quat("Z", "Y")
            pan.prism(ngon_pts(6, 0.26, math.pi / 6), 0.045, p, frame, rot=q)
            for sgn in (-1, 1):
                cel.prism(ngon_pts(6, 0.205, math.pi / 6), 0.012,
                          p + (q.to_matrix() @ Vector((0, 0, sgn * 0.025))), cell, rot=q)
    pan.obj("panels", bevel=0.012, seg=2)
    cel.obj("cells", bevel=0.0)
    orb.obj("orbits", bevel=0.0, shadow=False)
    return None


def build_citation():
    rt = root("cite_root", rot=(math.radians(-8), 0, CAM_AZ * 0.55))
    paper = mat_clay("#ECE8DF", rough=0.6, rim=0.25)
    roll = mat_clay("#D8D2C4", rough=0.6, rim=0.25)
    gold = mat_clay(AMBER, rough=0.32, metal=0.55, rim=0.3)
    ink = mat_clay("#98A1B4", rough=0.6, rim=0.0)
    title = mat_clay("#6E5BC9", rough=0.5, rim=0.0)
    W, H = 1.75, 2.0
    mb = MB()
    mb.box((W, 0.05, H), (0, 0, 0.3 + H / 2), paper)
    mb.obj("paper", bevel=0.02, parent=rt)
    rl = MB()
    for z in (0.3, 0.3 + H):
        rl.cyl(0.14, W + 0.12, (0, 0.06, z), roll, rot=(0, math.pi / 2, 0), segs=32)
        for sx in (-1, 1):
            rl.cyl(0.17, 0.09, (sx * (W / 2 + 0.1), 0.06, z), gold, rot=(0, math.pi / 2, 0), segs=32)
            rl.sphere(0.1, (sx * (W / 2 + 0.2), 0.06, z), gold, segs=20, rings=10)
    rl.obj("rolls", bevel=0.02, parent=rt)
    tx = MB()
    tx.box((1.05, 0.02, 0.14), (-0.22, -0.03, 2.0), title)
    for i, w in enumerate((1.35, 1.2, 1.35, 0.85)):
        tx.box((w, 0.02, 0.07), (-W / 2 + 0.2 + w / 2, -0.03, 1.72 - i * 0.18), ink)
    # small figure: three glowing bars
    tx.box((0.62, 0.02, 0.5), (-0.42, -0.03, 0.75), mat_clay("#DCD6C9", rough=0.6, rim=0.0))
    tx.obj("text", bevel=0.008, seg=1, parent=rt)
    fb = MB()
    for i, h in enumerate((0.15, 0.26, 0.38)):
        fb.box((0.12, 0.02, h), (-0.6 + i * 0.18, -0.045, 0.55 + h / 2), mat_emit(TEAL, 1.0, 0.8))
    fb.obj("figure", bevel=0.0, parent=rt)
    # seal with ribbon tails
    sl = MB()
    sc = (0.45, -0.17, 0.62)
    rib = mat_clay(VIOLET, rough=0.5, rim=0.3)
    for sgn in (-1, 1):
        pts = [(-0.1, 0.0), (0.1, 0.0), (0.1, -0.62), (0.0, -0.5), (-0.1, -0.62)]
        sl.prism(pts, 0.04, (sc[0] + sgn * 0.1, sc[1] + 0.06, sc[2] - 0.05), rib,
                 rot=(math.pi / 2, sgn * math.radians(18), 0))
    sl.prism(star_pts(16, 0.43, 0.37, 0.0), 0.08, sc, gold, rot=(math.pi / 2, 0, 0))
    sl.cyl(0.31, 0.11, (sc[0], sc[1] - 0.02, sc[2]), mat_clay("#FFD27A", rough=0.3, metal=0.5, rim=0.3),
           rot=(math.pi / 2, 0, 0), segs=48)
    sl.obj("seal", bevel=0.02, seg=2, parent=rt)
    st = MB()
    st.puff(star_pts(5, 0.23, 0.1), 0.1, (sc[0], sc[1] - 0.08, sc[2]), mat_glowclay("#FFF1C9", emission=0.6, glow=0.8),
            rot=(math.pi / 2, 0, 0))
    st.obj("seal_star", bevel=0.0, parent=rt)
    return 2.0, (0.0, 0.2)


def build_research():
    chip_z = 0.12
    body = mat_clay(INK, rough=0.5, rim=0.25)
    lid = mat_clay(NAVY, rough=0.45, rim=0.2)
    pinm = mat_clay("#B7BFCD", rough=0.35, metal=0.5, rim=0.2)
    S = 2.0
    c = MB()
    c.box((S, S, 0.22), (0, 0, chip_z + 0.11), body)
    c.box((S * 0.78, S * 0.78, 0.04), (0, 0, chip_z + 0.24), lid)
    c.obj("chip", bevel=0.05)
    pins = MB()
    npins = 6
    for side in range(4):
        a = side * math.pi / 2
        ca, sa = math.cos(a), math.sin(a)
        for i in range(npins):
            u = (i - (npins - 1) / 2) * 0.29
            # horizontal part sticking out, vertical foot
            px, py = ca * (S / 2 + 0.1) - sa * u, sa * (S / 2 + 0.1) + ca * u
            pins.box((0.26, 0.1, 0.05), (px, py, chip_z + 0.08), pinm, rot=(0, 0, a))
            fx, fy = ca * (S / 2 + 0.2) - sa * u, sa * (S / 2 + 0.2) + ca * u
            pins.box((0.06, 0.1, 0.14), (fx, fy, chip_z + 0.01), pinm, rot=(0, 0, a))
    pins.obj("pins", bevel=0.015, seg=2)
    # circuit traces on the lid
    tr = MB()
    tm = mat_emit(TEAL, 1.1, 0.9)
    top = chip_z + 0.265
    for side in range(4):
        a = side * math.pi / 2
        R = Matrix.Rotation(a, 3, "Z")
        for i, (u, l0, l1, jog) in enumerate(((-0.45, 0.6, 0.82, 0.0), (-0.15, 0.62, 0.84, 0.12),
                                              (0.15, 0.62, 0.84, -0.12), (0.45, 0.6, 0.82, 0.0))):
            p0 = R @ Vector((l0, u, top))
            p1 = R @ Vector((l1, u + jog, top))
            mid = (p0 + p1) / 2
            d = (p1 - p0)
            ang = math.atan2(d.y, d.x)
            tr.box((d.length, 0.04, 0.012), (mid.x, mid.y, top), tm, rot=(0, 0, ang))
            tr.cyl(0.05, 0.014, (p1.x, p1.y, top), tm, segs=16)
    tr.obj("traces", bevel=0.0)
    # socket ring + brain
    rg = MB()
    rg.torus(0.62, 0.035, (0, 0, top + 0.02), mat_emit(VIOLET, 1.2, 1.0), segs=64, tsegs=8, scale=(1.25, 1.35, 1))
    rg.obj("socket_glow", bevel=0.0)
    _brain((0, 0, top + 0.6))
    return 2.2, (0.0, 0.0)


def _brain(center, rx=0.42, ry=0.8, rz=0.6, gap=0.31, tube_r=0.085):
    """Stylised brain: two glowing core ellipsoids wrapped in wavy violet 'gyri' tubes (sulci glow teal)."""
    cx, cy, cz = center
    core = MB()
    for sx in (-1, 1):
        core.sphere(1.0, (cx + sx * gap, cy, cz), mat_emit(TEAL, 0.7, 0.6),
                    scale=(rx * 0.9, ry * 0.84, rz * 0.9), segs=48, rings=24)
    core.obj("brain_core", bevel=0.0)
    gyri = mat_clay("#9A84F2", rough=0.38, rim=0.35, coat=0.35)
    b_lo, b_hi, n_lines = -105.0, 165.0, 20
    for sx in (-1, 1):
        for i in range(n_lines):
            b0 = math.radians(b_lo + i * (b_hi - b_lo) / (n_lines - 1))
            phase = i * 2.3 + (1.3 if sx > 0 else 0.0)
            freq = 2.6 + 0.45 * (i % 3)
            amp = math.radians(9.0 + 2.0 * (i % 2))
            t0 = 0.0 if i % 3 else 0.04
            pts = []
            n = 34
            for k in range(n):
                t = t0 + (1 - 2 * t0) * k / (n - 1)
                yy = (2 * t - 1) * 0.985
                s = math.sqrt(max(0.0, 1 - yy * yy)) ** 0.8
                b = b0 + amp * math.sin(2 * math.pi * freq * t + phase)
                pts.append((cx + sx * (gap + rx * s * math.sin(b)), cy + ry * yy, cz + rz * s * math.cos(b)))
            tube("gyrus_%d_%d" % (sx > 0, i), pts, tube_r, gyri, res=5, bevel_res=3)
    caps = MB()  # plug the poles where the gyri converge
    for sx in (-1, 1):
        for sy in (-1, 1):
            caps.sphere(1.0, (cx + sx * gap, cy + sy * ry * 0.86, cz), gyri, scale=(rx * 0.42, ry * 0.16, rz * 0.42),
                        segs=24, rings=12)
    caps.obj("brain_caps", bevel=0.0)


def build_viral():
    rt = root("viral_root", loc=(0, 0, 0), rot=(-CAM_EL * 0.8, 0, CAM_AZ * 0.85))
    sparkle = MB()
    sparkle.puff(sparkle_pts(1.25, p=2.4), 0.55, (0, 0, 0),
                 mat_glowclay(AMBER_CLAY, emission=0.15, glow=0.7, rough=0.35, emit_hex=AMBER),
                 rot=(math.pi / 2, 0, 0))
    sparkle.obj("sparkle", bevel=0.0, parent=rt)
    small = MB()
    small.puff(sparkle_pts(0.5, p=2.4), 0.26, (1.15, 0.1, 1.05), mat_glowclay(TEAL, emission=0.25, glow=0.7, rough=0.35),
               rot=(math.pi / 2, 0, 0))
    small.puff(sparkle_pts(0.38, p=2.4), 0.2, (-1.1, 0.1, -0.95), mat_glowclay(VIOLET, emission=0.3, glow=0.7),
               rot=(math.pi / 2, 0, 0))
    small.obj("sparkles_small", bevel=0.0, parent=rt)
    conf = MB()
    om = mat_glowclay(ORANGE, emission=0.6, glow=0.6)
    tm = mat_glowclay(TEAL, emission=0.5, glow=0.5)
    vm = mat_glowclay(VIOLET, emission=0.6, glow=0.5)
    for (x, z, r, m) in ((-1.15, 0.85, 0.11, om), (1.2, -0.75, 0.13, vm), (0.95, -1.2, 0.08, tm),
                         (-0.6, -1.3, 0.08, om), (0.15, 1.45, 0.07, tm), (1.55, 0.25, 0.07, om),
                         (-1.5, -0.2, 0.075, tm)):
        conf.sphere(r, (x, 0.05, z), m, segs=20, rings=10)
    conf.obj("confetti", bevel=0.0, parent=rt)
    return None


def build_trophy():
    rt = root("trophy_root", rot=(0, 0, CAM_AZ * 0.7))
    gold = mat_clay(AMBER, rough=0.3, metal=0.65, rim=0.35)
    base = mat_clay(NAVY, rough=0.5, rim=0.3)
    pb = MB()
    pb.box((1.5, 1.5, 0.36), (0, 0, 0.18), base)
    pb.box((1.2, 1.2, 0.26), (0, 0, 0.36 + 0.13), base)
    pb.obj("plinth", bevel=0.05, parent=rt)
    be = MB()
    be.box((1.21, 1.21, 0.04), (0, 0, 0.42), mat_emit(TEAL, 1.0, 0.8))
    be.obj("plinth_glow", bevel=0.0, parent=rt)
    z0 = 0.62
    prof = [(0.0, 0.0), (0.5, 0.0), (0.5, 0.1), (0.42, 0.16), (0.17, 0.24), (0.12, 0.42), (0.12, 0.56),
            (0.22, 0.62), (0.22, 0.7), (0.12, 0.76), (0.14, 0.9), (0.38, 1.0), (0.62, 1.18), (0.78, 1.45),
            (0.86, 1.78), (0.88, 2.02), (0.8, 2.04), (0.76, 1.8), (0.68, 1.5), (0.5, 1.3), (0.0, 1.24)]
    cup = MB()
    cup.lathe(prof, (0, 0, z0), gold, segs=64)
    cup.obj("cup", bevel=0.02, seg=2, angle=35, parent=rt)
    hd = MB()
    for sx in (-1, 1):
        hd.torus(0.36, 0.075, (sx * 0.78, 0, z0 + 1.52), gold, rot=(math.pi / 2, 0, 0 if sx > 0 else math.pi),
                 segs=32, tsegs=12, arc=math.radians(220), start=math.radians(-110), scale=(1.0, 1.25, 1.0))
    hd.obj("handles", bevel=0.0, parent=rt)
    st = MB()
    st.puff(star_pts(5, 0.32, 0.15), 0.16, (0, -0.8, z0 + 1.52), mat_glowclay("#FFF1C9", emission=0.6, glow=0.8),
            rot=(math.pi / 2 - 0.12, 0, 0))
    st.obj("star", bevel=0.0, parent=rt)
    return 1.9, (0.0, 0.0)


# ---------------------------------------------------------------------------
# Perks (permanent citation upgrades), viral boosts and the rocket
# ---------------------------------------------------------------------------
def _child_root(name, parent, loc=(0, 0, 0), rot=(0, 0, 0)):
    e = root(name, loc=loc, rot=rot)
    e.parent = parent
    return e


def _bar_xz(mb, p, q, thick, depth, y, mat):
    """Capsule-ended bar from p to q in the XZ plane (p, q = (x, z)) at depth y; for check marks and strokes."""
    dx, dz = q[0] - p[0], q[1] - p[1]
    mb.box((math.hypot(dx, dz), depth, thick), ((p[0] + q[0]) / 2, y, (p[1] + q[1]) / 2), mat,
           rot=(0, -math.atan2(dz, dx), 0))
    for c in (p, q):
        mb.cyl(thick / 2, depth, (c[0], y, c[1]), mat, rot=(math.pi / 2, 0, 0), segs=24)


def _paper_mats():
    return (mat_clay("#ECE8DF", rough=0.6, rim=0.25), mat_clay("#98A1B4", rough=0.6, rim=0.0),
            mat_clay("#6E5BC9", rough=0.5, rim=0.0))


def flame_pts(w, h, bend=0.0, m=1.3, n=72, cy=0.0):
    """Teardrop flame outline (tip up, round bottom), tip bent sideways by `bend`, shifted down by cy."""
    pts = []
    for i in range(n):
        t = 2 * math.pi * i / n
        y = math.cos(t)
        x = -math.sin(t) * abs(math.sin(t / 2)) ** m
        pts.append((w * x + bend * ((y + 1) / 2) ** 3, h * y - cy))
    return pts


def build_perk_peer_review():
    rt = root("review_root", rot=(0, 0, CAM_AZ * 0.55))
    pt = _child_root("review_paper", rt, rot=(math.radians(-10), 0, 0))
    paper, ink, title = _paper_mats()
    fold = mat_clay("#D2CCBF", rough=0.6, rim=0.25)
    W, H, T, d = 1.8, 2.4, 0.06, 0.45
    x0 = -0.35
    mb = MB()
    mb.prism([(-W / 2, 0), (W / 2, 0), (W / 2, H - d), (W / 2 - d, H), (-W / 2, H)], T, (x0, 0, 0), paper,
             rot=(math.pi / 2, 0, 0))
    mb.obj("paper", bevel=0.02, parent=pt)
    fl = MB()
    fl.prism([(W / 2 - d, H - d), (W / 2, H - d), (W / 2 - d, H)], 0.03, (x0, -T / 2 - 0.015, 0), fold,
             rot=(math.pi / 2, 0, 0))
    fl.obj("dog_ear", bevel=0.01, seg=2, parent=pt)
    yf = -T / 2 - 0.01
    tx = MB()
    tx.box((0.9, 0.02, 0.16), (x0 - W / 2 + 0.2 + 0.45, yf, H - 0.32), title)
    for i, w in enumerate((1.4, 1.1)):
        tx.box((w, 0.02, 0.08), (x0 - W / 2 + 0.2 + w / 2, yf, H - 0.62 - i * 0.2), ink)
    tx.obj("text", bevel=0.008, seg=1, parent=pt)
    # big teal check under the lens
    cx, cz = x0 + 0.02, 1.0
    ck = MB()
    tealm = mat_emit(TEAL, 1.0, 0.9)
    A, B, C = (cx - 0.38, cz - 0.02), (cx - 0.14, cz - 0.26), (cx + 0.28, cz + 0.2)
    _bar_xz(ck, A, B, 0.17, 0.03, yf - 0.012, tealm)
    _bar_xz(ck, B, C, 0.17, 0.03, yf - 0.012, tealm)
    ck.obj("check", bevel=0.0, parent=pt)
    # magnifying glass in front of the sheet, handle down-right
    L = Vector((cx, -0.32, cz))
    R, r = 0.6, 0.1
    frame = mat_clay("#B7BFCD", rough=0.3, metal=0.55, rim=0.35)
    hand = mat_clay("#7E68DB", rough=0.45, rim=0.4, coat=0.3)
    u = Vector((math.cos(math.radians(-32)), 0, math.sin(math.radians(-32))))
    q = u.to_track_quat("Z", "Y")
    mg = MB()
    mg.torus(R, r, tuple(L), frame, rot=(math.pi / 2, 0, 0), segs=64, tsegs=14)
    mg.cyl(0.11, 0.24, tuple(L + u * (R + r + 0.08)), frame, rot=q, segs=24)
    mg.obj("magnifier_frame", bevel=0.0, parent=pt)
    hd = MB()
    hl = 0.78
    hd.cyl(0.13, hl, tuple(L + u * (R + r + 0.2 + hl / 2)), hand, rot=q, segs=32, r2=0.16)
    hd.sphere(0.16, tuple(L + u * (R + r + 0.2 + hl)), hand, segs=32, rings=16)
    hd.obj("magnifier_handle", bevel=0.0, parent=pt)
    gl = MB()
    gl.cyl(R, 0.03, tuple(L), mat_glass("#CFE6FF", alpha=0.1, rim=0.5, spec=0.3), rot=(math.pi / 2, 0, 0), segs=64)
    gl.obj("lens", bevel=0.0, shadow=False, parent=pt)
    hi = MB()
    hi.torus(R * 0.7, 0.04, tuple(L + Vector((0, -0.03, 0))), mat_emit("#FFFFFF", 0.85, 0.25),
             rot=(math.pi / 2, 0, 0), segs=24, tsegs=8, arc=math.radians(50), start=math.radians(105))
    hi.obj("lens_glint", bevel=0.0, shadow=False, parent=pt)
    return 2.3, (0.1, -0.1)


def build_perk_head_start():
    rt = root("flag_root", rot=(0, 0, CAM_AZ * 0.6))
    base = mat_clay(NAVY, rough=0.5, rim=0.35)
    pole_m = mat_clay("#B7BFCD", rough=0.35, metal=0.5, rim=0.3)
    light = mat_clay(OFFWHITE, rough=0.6, rim=0.3)
    dark = mat_clay(INK, rough=0.55, rim=0.5)
    px = -1.1
    b = MB()
    b.cyl(0.62, 0.22, (px, 0, 0.11), base, segs=48)
    b.cyl(0.42, 0.16, (px, 0, 0.3), base, segs=48)
    b.obj("flag_base", bevel=0.04, parent=rt)
    g = MB()
    g.torus(0.6, 0.03, (px, 0, 0.225), mat_emit(TEAL, 1.0, 0.8), segs=64, tsegs=8)
    g.obj("base_glow", bevel=0.0, parent=rt)
    p = MB()
    p.cyl(0.085, 3.05, (px, 0, 0.38 + 1.525), pole_m, segs=24)
    p.obj("pole", bevel=0.02, parent=rt)
    cp = MB()
    cp.sphere(0.19, (px, 0, 3.5), mat_glowclay(AMBER_CLAY, emission=0.35, glow=0.8, rough=0.35, emit_hex=AMBER),
              segs=32, rings=16)
    cp.obj("pole_cap", bevel=0.0, parent=rt)
    # waving checkered cloth: one grid, material per checker cell, solidified
    W, H, ztop = 2.3, 1.7, 3.28
    cols, rows, sub = 5, 4, 4
    nu, nv = cols * sub, rows * sub
    fm = MB()
    mi = (fm._mi(light), fm._mi(dark))

    def P(u, v):
        x = px + 0.07 + u * W
        y = 0.2 * math.sin(2 * math.pi * 1.05 * u - 0.5) * (0.25 + 0.75 * u) + 0.05 * v * u
        z = ztop - v * H - 0.16 * u ** 2
        return Vector((x, y, z))

    vs = [[fm.bm.verts.new(P(i / nu, j / nv)) for j in range(nv + 1)] for i in range(nu + 1)]
    for i in range(nu):
        for j in range(nv):
            f = fm.bm.faces.new((vs[i][j], vs[i][j + 1], vs[i + 1][j + 1], vs[i + 1][j]))
            f.material_index = mi[(i // sub + j // sub) % 2]
    fob = fm.obj("flag", bevel=0.0, parent=rt)
    so = fob.modifiers.new("solid", "SOLIDIFY")
    so.thickness = 0.06
    so.offset = 0.0
    rg = MB()
    for z in (ztop - 0.12, ztop - H + 0.12):
        rg.torus(0.11, 0.035, (px, 0, z), pole_m, segs=24, tsegs=8)
    rg.obj("flag_rings", bevel=0.0, parent=rt)
    return 2.0, (0.0, 0.0)


def build_perk_alumni():
    # tossed cap: tipped towards the camera so the board's top reads as a diamond, tassel hangs straight down
    loc, rot = Vector((0, 0, 0.3)), Euler((math.radians(9), math.radians(-5), CAM_AZ))
    rt = root("cap_root", loc=tuple(loc), rot=rot)
    M = Matrix.Translation(loc) @ rot.to_matrix().to_4x4()
    capm = mat_clay("#323C5C", rough=0.5, rim=0.6)
    boardm = mat_clay("#3A4766", rough=0.45, rim=0.5)
    gold = mat_glowclay(AMBER_CLAY, emission=0.3, glow=0.7, rough=0.4, emit_hex=AMBER)
    sk = MB()
    sk.lathe([(0, 0.0), (0.86, 0.0), (0.91, 0.07), (0.9, 1.12), (0, 1.12)], (0, 0, 0), capm, segs=64)
    sk.obj("skullcap", bevel=0.0, parent=rt)
    S, bz, bt = 2.6, 1.18, 0.14
    bd = MB()
    bd.box((S, S, bt), (0, 0, bz), boardm, rot=(0, 0, math.pi / 4))
    bd.obj("board", bevel=0.03, parent=rt)
    ed = MB()
    tm = mat_emit(TEAL, 1.0, 0.8)
    for k in range(4):
        a = math.pi / 4 + k * math.pi / 2
        c, s = math.cos(a), math.sin(a)
        ed.box((S + 0.03, 0.03, 0.045), ((S / 2 + 0.005) * c, (S / 2 + 0.005) * s, bz), tm,
               rot=(0, 0, a + math.pi / 2))
    ed.obj("board_glow", bevel=0.0, parent=rt)
    top = bz + bt / 2
    bt_ = MB()
    bt_.cyl(0.13, 0.07, (0, 0, top + 0.03), gold, segs=32)
    bt_.obj("button", bevel=0.02, parent=rt)
    # cord across the board to the front-right edge (cap space), then straight down (world space)
    ex, ey = 1.84 * 0.62, -1.84 * 0.38
    on_board = [M @ Vector(p) for p in ((0, 0, top + 0.05), (ex * 0.5, ey * 0.5, top + 0.04),
                                         (ex * 0.95, ey * 0.95, top + 0.03), (ex * 1.03, ey * 1.03, top - 0.06))]
    hang = on_board[-1] + Vector((0.02, -0.02, -0.22))
    tube("tassel_cord", [tuple(p) for p in on_board] + [tuple(hang)], 0.045, gold)
    ts = MB()
    tz = hang.z
    ts.lathe([(0, tz + 0.02), (0.09, tz), (0.1, tz - 0.1), (0.07, tz - 0.16), (0.12, tz - 0.22), (0.19, tz - 0.62),
              (0.2, tz - 0.7), (0, tz - 0.7)], (hang.x, hang.y, 0), gold, segs=32)
    ts.obj("tassel", bevel=0.0)
    return 2.0, (0.0, 0.0)


def build_perk_grants():
    rt = root("grant_root", rot=(0, 0, CAM_AZ * 0.5))
    pt = _child_root("grant_paper", rt, rot=(math.radians(-14), 0, 0))
    paper, ink, title = _paper_mats()
    W, H, T = 1.9, 2.4, 0.06
    mb = MB()
    mb.box((W, T, H), (0, 0, H / 2), paper)
    mb.obj("document", bevel=0.02, parent=pt)
    yf = -T / 2 - 0.01
    tx = MB()
    tx.box((1.0, 0.02, 0.16), (-W / 2 + 0.22 + 0.5, yf, H - 0.3), title)
    for i, w in enumerate((1.45, 1.25, 1.45, 0.9)):
        tx.box((w, 0.02, 0.07), (-W / 2 + 0.22 + w / 2, yf, H - 0.6 - i * 0.19), ink)
    tx.box((1.0, 0.02, 0.04), (-W / 2 + 0.22 + 0.5, yf, 0.5), mat_clay(GRAPHITE, rough=0.6, rim=0.0))
    tx.obj("text", bevel=0.008, seg=1, parent=pt)
    # glowing signature the pen has just written
    sig = [(-W / 2 + 0.25 + 0.8 * k / 7, yf - 0.02, 0.66 + 0.1 * math.sin(k * 1.9) + 0.02 * k) for k in range(8)]
    tube("signature", sig, 0.035, mat_emit(TEAL, 1.0, 0.8), parent=pt, res=8)
    # amber wax seal, bottom right
    sc = Vector((0.55, yf - 0.06, 0.52))
    seal_pts = [((0.4 + 0.035 * math.sin(7 * a)) * math.cos(a), (0.4 + 0.035 * math.sin(7 * a)) * math.sin(a))
                for a in (2 * math.pi * i / 70 for i in range(70))]
    sl = MB()
    sl.puff(seal_pts, 0.18, tuple(sc), mat_clay(AMBER_CLAY, rough=0.35, rim=0.3), rot=(math.pi / 2, 0, 0), power=0.3)
    sl.torus(0.25, 0.035, tuple(sc + Vector((0, -0.07, 0))), mat_clay("#FFD27A", rough=0.35, rim=0.3),
             rot=(math.pi / 2, 0, 0), segs=40, tsegs=8)
    sl.obj("seal", bevel=0.0, parent=pt)
    se = MB()
    se.puff(star_pts(5, 0.17, 0.075), 0.07, tuple(sc + Vector((0, -0.08, 0))),
            mat_glowclay("#FFF1C9", emission=0.6, glow=0.8), rot=(math.pi / 2, 0, 0))
    se.obj("seal_star", bevel=0.0, parent=pt)
    # fountain pen: nib touching the end of the signature, body up and to the right, tilted towards us
    nib = Vector((sig[-1][0] + 0.06, yf - 0.03, sig[-1][2] - 0.02))
    a, tilt = math.radians(52), math.radians(22)
    u = Vector((math.cos(a) * math.cos(tilt), -math.sin(tilt), math.sin(a) * math.cos(tilt)))
    pr = _child_root("pen", pt, loc=tuple(nib), rot=u.to_track_quat("Z", "Y").to_euler())
    goldm = mat_clay(AMBER, rough=0.3, metal=0.6, rim=0.35)
    body = mat_clay("#5B4BB8", rough=0.35, rim=0.45, coat=0.5)
    nb = MB()
    nb.lathe([(0, 0.0), (0.03, 0.05), (0.1, 0.3), (0.12, 0.42), (0, 0.42)], (0, 0, 0), goldm, segs=32,
             scale=(1.0, 0.55, 1.0))
    nb.torus(0.13, 0.04, (0, 0, 0.72), goldm, segs=32, tsegs=8)
    nb.torus(0.16, 0.04, (0, 0, 1.62), goldm, segs=32, tsegs=8)
    nb.box((0.07, 0.08, 0.7), (0, 0.17, 1.95), goldm)
    nb.obj("pen_gold", bevel=0.0, parent=pr)
    pb = MB()
    pb.lathe([(0, 0.4), (0.11, 0.4), (0.12, 0.7), (0.15, 0.76), (0.155, 2.2), (0.13, 2.32), (0.07, 2.37), (0, 2.38)],
             (0, 0, 0), body, segs=40)
    pb.obj("pen_body", bevel=0.0, parent=pr)
    return 2.2, (0.0, 0.0)


def build_perk_press():
    # megaphone axis: horizontal toward world +X (36 deg off screen-right, towards the camera), tilted up
    d = Vector((math.cos(math.radians(18)), 0.0, math.sin(math.radians(18))))
    rt = root("press_root", loc=(-0.6, 0, 1.05), rot=d.to_track_quat("Z", "Y").to_euler())
    shell = mat_clay(OFFWHITE, rough=0.5, rim=0.35)
    inner = mat_clay(INK, rough=0.6, rim=0.0)
    dark = mat_clay(GRAPHITE, rough=0.5, rim=0.4)
    vio = mat_clay("#8F78F0", rough=0.4, rim=0.35)
    hm = MB()
    hm.lathe([(0, -0.05), (0.3, -0.05), (0.36, 0.02), (0.36, 0.5), (0.33, 0.58), (0.36, 0.64), (0.96, 1.78),
              (1.03, 1.86), (1.02, 1.94), (0.94, 1.96)], (0, 0, 0), shell, segs=64)
    hm.lathe([(0.94, 1.96), (0.3, 0.8), (0, 0.8)], (0, 0, 0), inner, segs=64)
    hm.obj("horn", bevel=0.0, parent=rt)
    bd = MB()
    bd.torus(1.0, 0.075, (0, 0, 1.84), vio, segs=64, tsegs=12)
    bd.torus(0.37, 0.05, (0, 0, 0.0), vio, segs=40, tsegs=8)
    bd.obj("bands", bevel=0.0, parent=rt)
    hd = MB()
    hd.box((0.24, 0.72, 0.3), (0, -0.52, 0.28), dark, rot=(math.radians(-12), 0, 0))
    hd.box((0.12, 0.2, 0.14), (0, -0.3, 0.55), dark)
    hd.obj("grip", bevel=0.06, parent=rt)
    # sound waves: arcs in the vertical plane through the axis, in front of the mouth
    wv = MB()
    wm = mat_emit(VIOLET, 1.1, 0.7)
    span = math.radians(76)
    for k, Rw in enumerate((0.75, 1.17, 1.6)):
        sp = span * (1.0 - 0.08 * k)
        wv.torus(Rw, 0.075, (0, 0, 1.55), wm, rot=(0, math.pi / 2, 0), segs=40, tsegs=10,
                 arc=sp, start=math.pi - sp / 2)
        for sgn in (-1, 1):
            ang = math.pi + sgn * sp / 2
            wv.sphere(0.075, (0, Rw * math.sin(ang), 1.55 - Rw * math.cos(ang)), wm, segs=16, rings=8)
    wv.obj("waves", bevel=0.0, shadow=False, parent=rt)
    return 2.2, (0.4, 0.0)


def build_perk_night_shift():
    rt = root("mug_root", rot=(0, 0, CAM_AZ * 0.6))
    mug = mat_clay(OFFWHITE, rough=0.5, rim=0.3)
    band = mat_clay("#3A4766", rough=0.5, rim=0.35)
    m = MB()
    m.lathe([(0, 0.0), (0.74, 0.0), (0.82, 0.06), (0.86, 1.48), (0.83, 1.55), (0.77, 1.55), (0.74, 1.48),
             (0.73, 1.3), (0, 1.3)], (0, 0, 0), mug, segs=64)
    m.obj("mug", bevel=0.0, parent=rt)
    hb = MB()
    hb.torus(0.37, 0.12, (0.86 + 0.08, 0, 0.78), mug, rot=(math.pi / 2, 0, 0), segs=40, tsegs=14,
             arc=math.radians(200), start=math.radians(-100), scale=(1.0, 1.2, 1.0))
    hb.obj("mug_handle", bevel=0.0, parent=rt)
    bb = MB()
    bb.lathe([(0.835, 0.42), (0.855, 0.44), (0.87, 0.74), (0.85, 0.76), (0.835, 0.76)], (0, 0, 0), band, segs=64)
    bb.obj("mug_band", bevel=0.0, parent=rt)
    cf = MB()
    cf.cyl(0.735, 0.03, (0, 0, 1.33), mat_clay("#4A2F22", rough=0.25, rim=0.1, spec=0.6), segs=64)
    cf.obj("coffee", bevel=0.0, parent=rt)
    steam = mat_glowclay("#DCE6F7", emission=0.2, glow=0.15, rough=0.6)
    for k, (x0, ph, top) in enumerate(((-0.32, 0.0, 2.55), (0.05, 2.2, 2.85), (0.38, 4.0, 2.5))):
        n = 7
        pts = [(x0 + 0.13 * math.sin(ph + 2.4 * math.pi * i / (n - 1)), 0.0, 1.38 + (top - 1.38) * i / (n - 1))
               for i in range(n)]
        rad = [0.55, 0.95, 1.0, 0.9, 0.75, 0.55, 0.3]
        tube("steam_%d" % k, pts, 0.11, steam, parent=rt, res=10, radii=rad, shadow=False)
    # glowing crescent moon + small star, upper right
    mc = Vector((1.3, -0.1, 2.55))
    Rm, n = 0.42, 15
    moon = []
    rads = []
    for i in range(n):
        t = i / (n - 1)
        ang = math.radians(60 + 240 * t)
        moon.append(tuple(mc + Vector((Rm * math.cos(ang), 0, Rm * math.sin(ang)))))
        rads.append(0.12 + 0.88 * math.sin(math.pi * t) ** 0.8)
    moonm = mat_glowclay(AMBER_CLAY, emission=0.45, glow=1.0, rough=0.4, emit_hex=AMBER)
    tube("moon", moon, 0.2, moonm, parent=rt, res=8, bevel_res=6, radii=rads, shadow=False)
    st = MB()
    st.puff(star_pts(4, 0.2, 0.07), 0.08, (1.85, -0.1, 1.85), moonm, rot=(math.pi / 2, 0, 0))
    st.obj("star", bevel=0.0, shadow=False, parent=rt)
    return 1.6, (0.0, 0.0)


def build_perk_retention():
    rt = root("gift_root", rot=(0, 0, CAM_AZ * 0.45))
    boxm = mat_clay(OFFWHITE, rough=0.55, rim=0.3)
    rib = mat_glowclay("#8F78F0", emission=0.12, glow=0.2, rough=0.45, emit_hex=VIOLET)
    S, Hb, Ls, Lh, w = 1.9, 1.3, 2.06, 0.42, 0.36
    b = MB()
    b.box((S, S, Hb), (0, 0, Hb / 2), boxm)
    b.box((Ls, Ls, Lh), (0, 0, Hb + Lh / 2 - 0.02), boxm)
    b.obj("gift_box", bevel=0.05, parent=rt)
    rb = MB()
    rb.box((w, S + 0.03, Hb - 0.04), (0, 0, Hb / 2 - 0.02), rib)
    rb.box((S + 0.03, w, Hb - 0.04), (0, 0, Hb / 2 - 0.02), rib)
    rb.box((w + 0.02, Ls + 0.03, Lh + 0.02), (0, 0, Hb + Lh / 2 - 0.02), rib)
    rb.box((Ls + 0.03, w + 0.02, Lh + 0.02), (0, 0, Hb + Lh / 2 - 0.02), rib)
    rb.obj("ribbon", bevel=0.02, parent=rt)
    top = Hb + Lh - 0.01
    bow = MB()
    for sx in (-1, 1):
        bow.torus(0.36, 0.09, (sx * 0.4, 0, top + 0.3), rib, rot=(math.pi / 2, -sx * math.radians(28), 0),
                  segs=40, tsegs=12, rscale=(0.55, 1.9), scale=(1.3, 1.0, 1.0))
        pts = [(0, -0.15), (0.8, -0.15), (0.66, 0.0), (0.8, 0.15), (0, 0.15)]
        bow.prism(pts, 0.05, (0, 0, top + 0.03), rib, rot=(0, 0, math.radians(-90 + sx * 38)))
    bow.sphere(0.2, (0, 0, top + 0.14), rib, scale=(1.0, 1.0, 0.85), segs=32, rings=16)
    bow.obj("bow", bevel=0.0, parent=rt)
    return 2.1, (0.0, 0.0)


def build_perk_procurement():
    rt = root("robot_root", rot=(0, 0, CAM_AZ * 0.55))
    shell = mat_clay(OFFWHITE, rough=0.5, rim=0.35)
    dark = mat_clay(GRAPHITE, rough=0.5, rim=0.4)
    screen = mat_clay(INK, rough=0.35, rim=0.2, coat=0.4)
    steel = mat_clay(STEEL, rough=0.4, metal=0.3, rim=0.35)
    vio = mat_clay("#8F78F0", rough=0.4, rim=0.35)
    tealm = mat_emit(TEAL, 1.1, 1.0)
    lg = MB()
    for sx in (-1, 1):
        lg.box((0.38, 0.52, 0.42), (sx * 0.33, 0, 0.21), dark)
    lg.cyl(0.22, 0.16, (0, 0, 1.43), dark, segs=24)
    lg.obj("legs_neck", bevel=0.06, parent=rt)
    bd = MB()
    bd.box((1.35, 1.0, 1.0), (0, 0, 0.42 + 0.5), shell)
    bd.obj("body", bevel=0.14, seg=4, parent=rt)
    ch = MB()
    ch.box((0.72, 0.04, 0.42), (0, -0.5, 0.95), screen)
    ch.obj("chest", bevel=0.08, seg=3, parent=rt)
    ar = MB()
    for sx in (-1, 1):
        ar.cyl(0.13, 0.62, (sx * 0.8, -0.05, 0.9), steel, rot=(0, sx * math.radians(12), 0), segs=24)
        ar.sphere(0.2, (sx * 0.87, -0.08, 0.55), steel, segs=24, rings=12)
    ar.obj("arms", bevel=0.0, parent=rt)
    hz = 1.5 + 0.63
    hd = MB()
    hd.box((1.8, 1.3, 1.26), (0, 0, hz), shell)
    hd.obj("head", bevel=0.22, seg=5, parent=rt)
    fc = MB()
    fc.box((1.4, 0.06, 0.84), (0, -0.66, hz), screen)
    fc.obj("face", bevel=0.14, seg=4, parent=rt)
    ey = MB()
    for sx in (-1, 1):
        ey.cyl(0.15, 0.04, (sx * 0.33, -0.7, hz + 0.08), tealm, rot=(math.pi / 2, 0, 0), segs=32, scale=(1, 1.3, 1))
    ey.torus(0.2, 0.04, (0, -0.7, hz - 0.08), tealm, rot=(math.pi / 2, 0, 0), segs=24, tsegs=8,
             arc=math.radians(130), start=math.radians(205))
    ey.box((0.3, 0.02, 0.06), (0, -0.53, 1.02), mat_emit(AMBER, 1.0, 0.9))
    ey.obj("eyes", bevel=0.0, parent=rt)
    ea = MB()
    for sx in (-1, 1):
        ea.cyl(0.25, 0.16, (sx * 0.96, 0, hz), vio, rot=(0, math.pi / 2, 0), segs=32)
    ea.cyl(0.045, 0.5, (0, 0, hz + 0.63 + 0.25), steel, segs=16)
    ea.obj("ears_antenna", bevel=0.03, parent=rt)
    bl = MB()
    bl.sphere(0.18, (0, 0, hz + 0.63 + 0.58), mat_glowclay(AMBER_CLAY, emission=0.5, glow=1.0, rough=0.35,
                                                           emit_hex=AMBER), segs=32, rings=16)
    bl.obj("bulb", bevel=0.0, parent=rt)
    return 1.8, (0.0, 0.0)


def smooth_outline(ctrl, corners=(), n_per=8):
    """Closed Catmull-Rom outline through ctrl points; the indices in `corners` stay pointed (cusps)."""
    cp = []
    for i, p in enumerate(ctrl):
        cp.append(p)
        if i in corners:
            cp.append(p)
    N = len(cp)
    out = []
    for i in range(N):
        p0, p1, p2, p3 = cp[i - 1], cp[i], cp[(i + 1) % N], cp[(i + 2) % N]
        if p1 == p2:
            continue
        for k in range(n_per):
            t = k / n_per
            out.append(tuple(0.5 * (2 * p1[j] + (p2[j] - p0[j]) * t + (2 * p0[j] - 5 * p1[j] + 4 * p2[j] - p3[j]) * t * t
                                    + (3 * p1[j] - p0[j] - 3 * p2[j] + p3[j]) * t ** 3) for j in (0, 1)))
    return out


FLAME_CTRL = [(0.0, -1.45), (0.72, -1.28), (1.06, -0.72), (1.06, -0.05), (0.86, 0.42), (1.0, 0.98), (0.56, 0.62),
              (0.42, 1.12), (0.12, 1.85), (-0.22, 1.12), (-0.46, 0.45), (-0.98, 0.72), (-1.06, 0.02), (-1.0, -0.74),
              (-0.68, -1.3)]


def build_boost_hype():
    rt = root("flame_root", rot=(-CAM_EL * 0.6, 0, CAM_AZ))
    outer = mat_glowclay("#FF7A33", emission=0.3, glow=0.4, rough=0.4, emit_hex=ORANGE)
    mid = mat_glowclay(AMBER_CLAY, emission=0.45, glow=0.55, rough=0.4, emit_hex=AMBER)
    core = mat_glowclay("#FFF1C9", emission=0.6, glow=0.6, rough=0.4)
    cy = 0.3   # puff centre sits low in the body so the tongues stay star-shaped around it
    fl = MB()
    fl.puff([(x, y + cy) for x, y in smooth_outline(FLAME_CTRL, corners=(5, 8, 11))], 0.95, (0, 0, -cy), outer,
            rot=(math.pi / 2, 0, 0), power=0.4)
    fl.obj("flame_outer", bevel=0.0, parent=rt)
    fm = MB()
    fm.puff(flame_pts(0.64, 0.92, bend=-0.1, cy=-0.25), 0.72, (0.02, -0.2, -0.38), mid, rot=(math.pi / 2, 0, 0),
            power=0.4)
    fm.obj("flame_mid", bevel=0.0, parent=rt)
    fc = MB()
    fc.puff(flame_pts(0.34, 0.5, bend=0.06, cy=-0.2), 0.52, (0.03, -0.38, -0.8), core, rot=(math.pi / 2, 0, 0),
            power=0.4)
    fc.obj("flame_core", bevel=0.0, parent=rt)
    return None


def build_boost_overclock():
    rt = root("bolt_root", rot=(-CAM_EL * 0.55, math.radians(-8), CAM_AZ * 0.8))
    bolt = [(-0.15, 1.45), (-0.65, -0.15), (-0.05, -0.15), (-0.45, -1.45), (0.75, 0.3), (0.15, 0.3), (0.65, 1.45)]
    bm = MB()
    bm.prism(bolt, 0.5, (0, 0, 0), mat_glowclay(AMBER_CLAY, emission=0.35, glow=0.6, rough=0.4, emit_hex=AMBER),
             rot=(math.pi / 2, 0, 0))
    bm.obj("bolt", bevel=0.09, seg=4, angle=30, parent=rt)
    return None


def build_boost_grant():
    rt = root("coins_root", rot=(0, 0, CAM_AZ * 0.5))
    gold = mat_clay(AMBER, rough=0.3, metal=0.65, rim=0.35)
    R, T = 0.78, 0.22
    sx, sy = -0.45, 0.25
    offs = [(0.0, 0.0), (0.05, -0.03), (-0.04, 0.03), (0.04, 0.04), (-0.02, -0.03)]
    st = MB()
    for i, (dx, dy) in enumerate(offs):
        st.cyl(R, T, (sx + dx, sy + dy, T / 2 + i * T), gold, segs=56)
    tx, ty = sx + offs[-1][0], sy + offs[-1][1]
    ztop = T * len(offs)
    st.torus(R * 0.8, 0.035, (tx, ty, ztop), gold, segs=56, tsegs=8)
    st.obj("stack", bevel=0.045, seg=3, parent=rt)
    em = MB()
    em.puff(star_pts(5, 0.36, 0.16), 0.07, (tx, ty, ztop + 0.03), mat_glowclay("#2FB89A", emission=0.7, glow=0.9, rough=0.4, emit_hex=TEAL))
    em.obj("emblem", bevel=0.0, parent=rt)
    # one coin standing on its edge, leaning back against the stack, facing the camera
    lc = _child_root("lean_coin", rt, loc=(0.55, -0.45, 0.0), rot=(math.radians(-18), 0, CAM_AZ * 0.5))
    co = MB()
    co.cyl(R, T, (0, 0, R), gold, rot=(math.pi / 2, 0, 0), segs=56)
    co.torus(R * 0.8, 0.035, (0, -T / 2, R), gold, rot=(math.pi / 2, 0, 0), segs=56, tsegs=8)
    co.puff(star_pts(5, 0.34, 0.15), 0.08, (0, -T / 2 - 0.02, R), mat_clay("#FFD27A", rough=0.3, metal=0.5, rim=0.3),
            rot=(math.pi / 2, 0, 0))
    co.obj("lean_coin", bevel=0.045, seg=3, parent=lc)
    return 1.8, (-0.15, 0.1)


def build_rocket():
    rt = root("rocket_root", rot=(0, 0, CAM_AZ))
    hull = mat_clay(OFFWHITE, rough=0.45, rim=0.4)
    vio = mat_clay("#8F78F0", rough=0.4, rim=0.4)
    dark = mat_clay(GRAPHITE, rough=0.45, rim=0.4)
    frame = mat_clay("#B7BFCD", rough=0.3, metal=0.55, rim=0.35)
    k = 1.15  # body girth
    bd = MB()
    bd.lathe([(0, 0.32), (0.42, 0.32), (0.5, 0.46), (0.57, 0.9), (0.59, 1.4), (0.56, 1.9), (0.5, 2.2), (0, 2.2)],
             (0, 0, 0), hull, segs=64, scale=(k, k, 1))
    bd.obj("hull", bevel=0.0, parent=rt)
    nc = MB()
    nc.lathe([(0, 2.19), (0.5, 2.19), (0.5, 2.21), (0.42, 2.5), (0.3, 2.76), (0.15, 2.94), (0, 3.0)],
             (0, 0, 0), vio, segs=64, scale=(k, k, 1))
    nc.obj("nose", bevel=0.0, parent=rt)
    nz = MB()
    nz.lathe([(0, 0.34), (0.3, 0.34), (0.26, 0.26), (0.34, 0.04), (0.38, 0.0), (0.0, 0.0)], (0, 0, 0), dark, segs=48,
             scale=(k, k, 1))
    nz.obj("nozzle", bevel=0.0, parent=rt)
    # three fins: two swept out to the sides (slightly behind the hull), one straight back (mostly hidden)
    fin = [(0.42, 1.28), (0.42, 0.4), (1.12, -0.1), (1.27, 0.2), (1.1, 0.62)]
    fn = MB()
    for phi in (25, 155, 90):
        fn.prism(fin, 0.2, (0, 0, 0), vio, rot=(math.pi / 2, 0, math.radians(phi)))
    fn.obj("fins", bevel=0.06, seg=3, parent=rt)
    # porthole facing the camera
    wz, wr = 1.55, 0.3
    wy = -0.59 * k
    wn = MB()
    wn.torus(wr, 0.075, (0, wy - 0.02, wz), frame, rot=(math.pi / 2, 0, 0), segs=48, tsegs=12)
    wn.obj("window_frame", bevel=0.0, parent=rt)
    gl = MB()
    gl.cyl(wr, 0.05, (0, wy - 0.005, wz), mat_emit_ramp([(0.0, "#2FB89A"), (0.6, TEAL), (1.0, "#BFFFF0")], axis="Z",
                                                         strength=1.0, glow=0.9, name="porthole"),
           rot=(math.pi / 2, 0, 0), segs=48)
    gl.obj("window", bevel=0.0, parent=rt)
    return None


BUILDERS = {
    "gen0_laptop": build_gen0_laptop,
    "gen1_workstation": build_gen1_workstation,
    "gen2_rack": build_gen2_rack,
    "gen3_cluster": build_gen3_cluster,
    "gen4_datahall": build_gen4_datahall,
    "gen5_campus": build_gen5_campus,
    "gen6_fab": build_gen6_fab,
    "gen7_fusion": build_gen7_fusion,
    "gen8_orbital": build_gen8_orbital,
    "gen9_dyson": build_gen9_dyson,
    "citation": build_citation,
    "research": build_research,
    "viral": build_viral,
    "trophy": build_trophy,
    "perk_peer_review": build_perk_peer_review,
    "perk_head_start": build_perk_head_start,
    "perk_alumni": build_perk_alumni,
    "perk_grants": build_perk_grants,
    "perk_press": build_perk_press,
    "perk_night_shift": build_perk_night_shift,
    "perk_retention": build_perk_retention,
    "perk_procurement": build_perk_procurement,
    "boost_hype": build_boost_hype,
    "boost_overclock": build_boost_overclock,
    "boost_grant": build_boost_grant,
    "rocket": build_rocket,
}


# ---------------------------------------------------------------------------
def main():
    argv = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    if "--list" in argv:
        print("\n".join(ICONS))
        return
    out_dir = os.path.abspath(_arg_value(argv, "--out", os.path.join(HERE, "renders")))
    samples = int(_arg_value(argv, "--samples", 64))
    res = int(_arg_value(argv, "--res", 512))
    skip = {_arg_value(argv, f) for f in ("--out", "--samples", "--res")}
    names = [a for a in argv if not a.startswith("--") and a not in skip]
    for n in names:
        if n not in ICONS:
            raise SystemExit("unknown icon '%s'. Known: %s" % (n, ", ".join(ICONS)))
    names = names or [n for n in ICONS if n in BUILDERS]
    os.makedirs(out_dir, exist_ok=True)

    setup_scene(res, samples)
    cam, lights = setup_camera_and_lights()
    t_all = time.time()
    for name in names:
        t0 = time.time()
        clear_icon()
        shadow = BUILDERS[name]()
        fit_camera(cam)
        if shadow:
            r, c = shadow
            shadow_catcher(lights, r, c)
        sc = bpy.context.scene
        sc.render.filepath = os.path.join(out_dir, name + ".png")
        bpy.ops.render.render(write_still=True)
        print("[icon] %-18s %.1fs" % (name, time.time() - t0))
    print("[icons] %d rendered in %.1fs" % (len(names), time.time() - t_all))

    if "--no-sheet" not in argv:
        # Pillow lives in the system Python, not Blender's bundled one
        for exe in ("python", "py", "python3"):
            try:
                subprocess.run([exe, os.path.abspath(__file__), "--sheet", "--out", out_dir], check=True)
                break
            except Exception as e:
                err = e
        else:
            print("contact sheet skipped (run: python build_icons.py --sheet):", err)


main()
