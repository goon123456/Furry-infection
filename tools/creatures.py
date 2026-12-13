#!/usr/bin/env python3
"""The latex creatures: their 3D shapes, HD textures and the generated Java model code.

Used by gen_assets.py (run that, not this). Each creature is built from many small boxes on one shared rig:
head, a snout with a hinged jaw, eyelids, a shaped torso (chest, waist, hips), arms with hands and claws,
bent animal legs with toes, tails, ears and whatever extras the species has. The part names are fixed
because the Java side animates them by name (AnthroBeastModel, BeastAnimator) and hybrids swap them.

Units are model pixels (16 = one block), y points DOWN and the model faces -z. Every size and offset is a
multiple of half a pixel: the textures are painted at two texels per model pixel (HD), so every face edge
lands on a whole texel.
"""
import math
import random
from PIL import Image

PX = 2  # texels per model pixel

# ---------------------------------------------------------------------------------------------
# Palettes. base fur/goo, shadow, hi (gloss), accent (belly/muzzle), paw, eye, nose, bone (claws/horns),
# membrane (wings), mark (stripes/spots), tip (tail/ear tips), mouth (inside of the mouth)
# ---------------------------------------------------------------------------------------------
PALETTES = {
    "dark":   dict(base=(40, 36, 54), shadow=(16, 14, 24), hi=(140, 118, 200), accent=(70, 60, 98), paw=(20, 18, 28),
                   eye=(232, 220, 255), nose=(10, 9, 14), bone=(92, 84, 120), membrane=(40, 34, 60), mark=(62, 52, 92),
                   tip=(52, 45, 74), mouth=(96, 40, 110)),
    "white":  dict(base=(238, 237, 244), shadow=(188, 184, 210), hi=(255, 255, 255), accent=(222, 212, 242),
                   paw=(206, 200, 226), eye=(96, 222, 168), nose=(232, 150, 176), bone=(250, 248, 255),
                   membrane=(220, 214, 236), mark=(214, 202, 238), tip=(214, 202, 238), mouth=(214, 120, 150)),
    "shark":  dict(base=(78, 110, 144), shadow=(46, 68, 96), hi=(170, 206, 232), accent=(230, 238, 244), paw=(58, 84, 112),
                   eye=(255, 210, 84), nose=(26, 36, 48), bone=(246, 246, 238), membrane=(70, 100, 130), mark=(58, 86, 116),
                   tip=(58, 86, 116), mouth=(150, 60, 70)),
    "fox":    dict(base=(228, 116, 40), shadow=(170, 76, 22), hi=(255, 196, 132), accent=(250, 236, 216), paw=(48, 32, 28),
                   eye=(140, 232, 110), nose=(28, 20, 18), bone=(242, 238, 222), membrane=(200, 100, 40), mark=(48, 32, 28),
                   tip=(252, 250, 244), mouth=(170, 60, 64)),
    "tiger":  dict(base=(238, 140, 48), shadow=(184, 94, 26), hi=(255, 210, 150), accent=(250, 244, 232), paw=(240, 234, 224),
                   eye=(130, 230, 100), nose=(206, 112, 112), bone=(246, 242, 230), membrane=(230, 140, 50), mark=(28, 22, 24),
                   tip=(28, 22, 24), mouth=(170, 60, 64)),
    "dragon": dict(base=(50, 130, 94), shadow=(28, 84, 60), hi=(150, 226, 180), accent=(228, 212, 150), paw=(34, 86, 60),
                   eye=(255, 128, 56), nose=(18, 46, 34), bone=(236, 226, 194), membrane=(104, 176, 136), mark=(38, 104, 74),
                   tip=(236, 226, 194), mouth=(160, 56, 60)),
    "bat":    dict(base=(90, 72, 86), shadow=(54, 42, 54), hi=(168, 146, 166), accent=(164, 138, 122), paw=(46, 34, 44),
                   eye=(255, 82, 92), nose=(40, 26, 36), bone=(70, 54, 66), membrane=(118, 68, 86), mark=(66, 52, 64),
                   tip=(60, 46, 58), mouth=(170, 70, 90)),
    "snake":  dict(base=(80, 154, 60), shadow=(46, 104, 36), hi=(184, 236, 150), accent=(232, 218, 122), paw=(58, 118, 44),
                   eye=(252, 226, 56), nose=(28, 58, 22), bone=(250, 248, 238), membrane=(200, 80, 90), mark=(34, 78, 28),
                   tip=(46, 104, 36), mouth=(196, 84, 110)),
    "squid":  dict(base=(206, 90, 150), shadow=(146, 52, 104), hi=(255, 184, 220), accent=(248, 208, 226), paw=(176, 68, 124),
                   eye=(84, 236, 236), nose=(66, 22, 50), bone=(248, 208, 226), membrane=(206, 90, 150), mark=(146, 52, 104),
                   tip=(248, 208, 226), mouth=(110, 30, 70)),
    "deer":   dict(base=(170, 118, 70), shadow=(124, 82, 44), hi=(230, 186, 140), accent=(246, 234, 212), paw=(52, 38, 28),
                   eye=(255, 188, 86), nose=(28, 20, 16), bone=(238, 224, 192), membrane=(170, 118, 70), mark=(250, 244, 230),
                   tip=(252, 248, 240), mouth=(160, 70, 70)),
    # The lumen otter is not a strain: a shy glowing goo critter that can be tamed. Its spots glow in the dark.
    "otter":  dict(base=(44, 126, 134), shadow=(24, 80, 90), hi=(160, 240, 230), accent=(198, 244, 232), paw=(28, 90, 98),
                   eye=(255, 236, 130), nose=(16, 42, 48), bone=(232, 250, 244), membrane=(44, 126, 134), mark=(120, 255, 220),
                   tip=(120, 255, 220), mouth=(150, 70, 90)),
}

# ---------------------------------------------------------------------------------------------
# Geometry
# ---------------------------------------------------------------------------------------------


class Cube:
    def __init__(self, x, y, z, w, h, d, role, mirror=False, share=None):
        for v in (w, h, d):  # sizes on the half pixel keep every face edge on a whole texel
            assert abs(v * 2 - round(v * 2)) < 1e-6, f"{role}: size {v} is not a multiple of 0.5"
        self.x, self.y, self.z, self.w, self.h, self.d = x, y, z, w, h, d
        self.role, self.mirror, self.share = role, mirror, share
        self.u = self.v = None
        self.eyes = None  # on a head: the eye boxes painted on its front face


class Part:
    def __init__(self, name, parent, pivot=(0, 0, 0), rot=(0, 0, 0), cubes=()):
        self.name, self.parent, self.pivot, self.rot, self.cubes = name, parent, pivot, rot, list(cubes)


def box(x0, y0, z0, x1, y1, z1, role):
    """A cube from two corners."""
    return Cube(min(x0, x1), min(y0, y1), min(z0, z1), abs(x1 - x0), abs(y1 - y0), abs(z1 - z0), role)


def cbox(cx, y0, cz, w, h, d, role):
    """A cube centred on x=cx, z=cz, hanging down from y0."""
    return Cube(cx - w / 2, y0, cz - d / 2, w, h, d, role)


def pair(c):
    """The cube and its mirror image across x=0, sharing texture space."""
    return [c, Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c)]


def mirror_parts(parts):
    """Left-side copies of right_* parts, sharing their texture space."""
    out = []
    for p in parts:
        cubes = [Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c.share or c)
                 for c in p.cubes]
        out.append(Part(p.name.replace("right_", "left_"), p.parent.replace("right_", "left_"),
                        (-p.pivot[0], p.pivot[1], p.pivot[2]), (p.rot[0], -p.rot[1], -p.rot[2]), cubes))
    return out


def sym(*parts):
    return list(parts) + mirror_parts(parts)


def h2(v):
    """Round to the nearest half pixel."""
    return round(v * 2) / 2


# ---- head --------------------------------------------------------------------------------------

MUZZLES = {
    #            bridge w,h   lip w,h   jaw w,h   length  nose   teeth
    "canine":  (3, 1.5,  4, 1.5,  3, 1.5,  4.5, True, "fangs"),
    "fox":     (2.5, 1.5, 3, 1.5, 2.5, 1, 5, True, "fangs"),
    "feline":  (3, 1,    4, 1.5,  3, 1,    2.5, True, "fangs"),
    "tiger":   (4, 1.5,  5, 1.5,  4, 1.5,  3, True, "fangs"),
    "pug":     (3, 1,    4, 1.5,  3, 1,    2, True, "fangs"),
    "otter":   (3.5, 1.5, 4.5, 1.5, 3.5, 1, 2.5, True, "small"),
    "reptile": (4, 2,    4.5, 1.5, 4, 1.5,  6, False, "row"),
    "shark":   (5, 2,    6, 1.5,  5, 1.5,  5, False, "row"),
    "snake":   (5, 1.5,  6, 1,    5, 1,    3.5, False, "snake"),
    "deer":    (3, 2,    3.5, 1.5, 3, 1,   4.5, True, "small"),
    "beak":    (2, 1,    2.5, 1,  2, 1,    1.5, False, "beak"),
}


def head(hw=7, hh=6, hd=6, muzzle="canine", eye_h=2, cheeks=True, crown=True, drip=True):
    """Cranium, cheek fluff, snout with nose and a hinged jaw, and eyelids. Returns (parts, eye boxes)."""
    W, H = int(hw * PX), int(hh * PX)
    ex = 2  # eye boxes: 4 texels wide, starting 2 in from each side
    r0 = 2 * round(H * 0.3 / 2)
    eyes = [(ex, r0, 4, eye_h), (W - ex - 4, r0, 4, eye_h)]
    cranium = Cube(-hw / 2, -hh, -hd / 2, hw, hh, hd, "head")
    cranium.eyes = eyes
    cubes = [cranium]
    if crown:  # rounds off the top and back of the skull
        cubes.append(cbox(0, -hh - 0.5, 0.5, hw - 2, 0.5, hd - 2, "head"))
        cubes.append(box(-hw / 2 + 1, -hh + 1, hd / 2, hw / 2 - 1, -0.5, hd / 2 + 0.5, "head"))
    if cheeks:
        cubes += pair(box(hw / 2 - 0.5, -2.5, -1.5, hw / 2 + 1, 0, 1.5, "cheek"))
    parts = [Part("head", "root", cubes=cubes), Part("hat", "root")]

    bw, bh, lw, lh, jw, jh, L, nose, teeth = MUZZLES[muzzle]
    front = -hd / 2 - L
    top = h2(-hh + (r0 + eye_h) / PX + 0.5)
    snout = [box(-bw / 2, top, front, bw / 2, top + bh, -hd / 2 + 0.5, "muzzle"),
             box(-lw / 2, top + bh, front + 0.5, lw / 2, top + bh + lh, -hd / 2 + 0.5, "lip")]
    if nose:
        nw = max(1, h2(bw * 0.45))
        snout.append(box(-nw / 2, top - 0.5, front - 0.5, nw / 2, top + 0.5, front + 0.5, "nose"))
    if teeth == "snake":  # two fangs hanging from the upper jaw
        for x in (-lw / 2 + 0.5, lw / 2 - 1):
            snout.append(box(x, top + bh + lh, front + 0.5, x + 0.5, top + bh + lh + 1, front + 1, "claw"))
    parts.append(Part("snout", "head", cubes=snout))
    jaw_y = top + bh + lh - 0.5
    jaw = [box(-jw / 2, 0, -(L - 0.5), jw / 2, jh, 0, "jaw")]
    if drip:
        jaw.append(box(0.5, jh, -(L - 0.5) + 0.5, 1, jh + 1.5, -(L - 0.5) + 1, "drip"))
    parts.append(Part("jaw", "snout", (0, jaw_y, -hd / 2 + 0.5), cubes=jaw))
    lids = []
    for (x, y, w, h) in eyes:
        lids.append(box(-hw / 2 + x / PX, -hh + y / PX, -hd / 2 - 0.25, -hw / 2 + (x + w) / PX, -hh + (y + h) / PX,
                        -hd / 2 + 0.25, "lid"))
    lids[1] = Cube(lids[1].x, lids[1].y, lids[1].z, lids[1].w, lids[1].h, lids[1].d, "lid", mirror=True, share=lids[0])
    parts.append(Part("lids", "head", cubes=lids))
    return parts, teeth


def ears(shape, pivot, roll, pitch=0.0, role="ear"):
    """Ears built from stacked boxes that narrow towards the tip."""
    if shape == "pointed":      # canine
        cubes = [cbox(0, -2, 0, 3, 2, 1, role), cbox(0, -3.5, 0, 2, 1.5, 1, role), cbox(0, -4.5, 0, 1, 1, 1, role)]
    elif shape == "tall":       # fox, bat
        cubes = [cbox(0, -2.5, 0, 3.5, 2.5, 1, role), cbox(0, -4.5, 0, 2.5, 2, 1, role), cbox(0, -6, 0, 1.5, 1.5, 1, role),
                 cbox(0, -6.5, 0, 0.5, 0.5, 1, role)]
    elif shape == "cat":
        cubes = [cbox(0, -2, 0, 3.5, 2, 1, role), cbox(0, -3, 0, 2, 1, 1, role), cbox(0, -3.5, 0, 1, 0.5, 1, role)]
    elif shape == "round":      # tiger
        cubes = [cbox(0, -2, 0, 3, 2, 1, role), cbox(0, -2.5, 0, 2, 0.5, 1, role)]
    elif shape == "button":     # otter
        cubes = [cbox(0, -1.5, 0, 2, 1.5, 1, role)]
    elif shape == "leaf":       # deer: sticks out sideways
        cubes = [box(-4.5, -1, -0.5, 0, 1, 0.5, role), box(-5.5, -0.5, -0.5, -4.5, 0.5, 0.5, role)]
    else:
        raise ValueError(shape)
    if role == "ear_tipped":  # dark tips on the top two boxes only
        for c in cubes:
            c.role = "ear"
        for c in cubes[-2:]:
            c.role = "ear_tip"
    return sym(Part("right_ear", "head", pivot, (pitch, 0, -roll), cubes))


# ---- body --------------------------------------------------------------------------------------

BUILDS = {
    #          chest w,h,d   waist w,d  hips w,d   arm  forearm hand
    "bulky":  (8, 5, 5,      7, 4,      7.5, 4.5,  3.5, 3.5, 3.5),
    "normal": (8, 5, 4.5,    6.5, 3.5,  7, 4,      3, 3, 3),
    "slim":   (7.5, 5, 4,    6, 3,      6.5, 3.5,  2.5, 2.5, 3),
}


def torso(build, drip=True, belly_bulge=False):
    cw, ch, cd, ww, wd, hw, hd, aw, fw, hw_ = BUILDS[build]
    cz = -0.5  # chest pushed forward a little
    cubes = [cbox(0, 0, cz, cw, ch, cd, "chest"),
             cbox(0, ch, 0, ww, 3.5, wd, "waist"),
             cbox(0, ch + 3.5, 0, hw, 12 - ch - 3.5, hd, "hips"),
             cbox(0, -0.5, 0, cw - 2, 0.5, cd - 1.5, "chest")]  # shoulder line
    cubes.append(cbox(0, -1.5, 0, 3.5, 1.5, 3, "neck"))
    if belly_bulge:
        cubes.append(cbox(0, ch + 0.5, -wd / 2 - 0.25, ww - 2, 3, 0.5, "waist"))
    if drip:
        cubes.append(box(1.5, ch, cz - cd / 2, 2, ch + 1.5, cz - cd / 2 + 0.5, "drip"))
    return cubes


def arms(build, claws=True, drip=True):
    _, _, _, _, _, _, _, aw, fw, hw = BUILDS[build]
    cx = -1
    cubes = [cbox(cx, -2.5, 0, aw - 1, 0.5, aw - 1, "shoulder"),
             cbox(cx, -2, 0, aw, 6.5, aw, "upper_arm"),
             cbox(cx, 4.5, 0, max(2, fw - 0.5), 4, max(2, fw - 0.5), "forearm"),
             cbox(cx, 8.5, 0, hw, 2.5, hw, "hand")]
    if claws:
        for i in range(3):
            x = cx - hw / 2 + 0.5 + i * (hw - 1.5) / 2
            x = h2(x)
            cubes.append(box(x, 11, -hw / 2, x + 0.5, 12, -hw / 2 + 0.5, "claw"))
    if drip:
        cubes.append(box(cx, 11, 0, cx + 0.5, 12.5, 0.5, "drip"))
    return sym(Part("right_arm", "root", (-5, 2, 0), cubes=cubes))


def legs(kind, build, rim=True):
    """Bent animal legs (thigh, shin, foot) with toes and claws, or hooves. Lengths match the walk cycle."""
    tw = {"bulky": 4.5, "normal": 4, "slim": 3.5}[build]
    if kind == "none":  # snakes and squids replace their legs with a tail or tentacles
        return [Part("right_leg", "root", (-1.9, 12, 0)), Part("left_leg", "root", (1.9, 12, 0))]
    thigh = [cbox(0, 0, 0, tw, 6, tw + 0.5, "thigh"), cbox(0, -0.5, 0.5, tw - 1, 0.5, tw - 0.5, "thigh")]
    if kind == "hooves":
        shin = [cbox(0, 0, 0, 2, 6, 2, "shin")]
        foot = [cbox(0, 0, -0.5, 2.5, 1, 2.5, "fetlock"), cbox(0, 1, -0.5, 3, 1, 3, "hoof")]
    else:
        sw = h2(tw * 0.7)
        pw = tw
        shin = [cbox(0, 0, 0, sw, 6, sw, "shin")]
        foot = [box(-pw / 2, 0, -4, pw / 2, 2, 1, "paw")]
        for i in range(3):
            x = h2(-pw / 2 + 0.25 + i * (pw - 1.5) / 2)
            foot.append(box(x, 0.5, -5, x + 1, 2, -4, "toe"))
            foot.append(box(x + 0.25, 1.5, -5.5, x + 0.75, 2, -5, "claw"))
        if rim:
            foot.append(box(-pw / 2 - 0.5, 1.5, -4.5, pw / 2 + 0.5, 2, 1.5, "rim"))
    return sym(
        Part("right_leg", "root", (-1.9, 12, 0), cubes=thigh),
        Part("right_shin", "right_leg", (0, 5.5, 0), (1.05, 0, 0), shin),
        Part("right_foot", "right_shin", (0, 5.5, 0), (-0.65, 0, 0), foot),
    )


def tail(segments, pivot=(0, 10.5, 2), first_pitch=1.0, drip=False):
    """segments: (w, h, d, pitch, role). A chain tail_1 -> tail_2 -> ... hanging from the lower back."""
    parts, parent, piv = [], "body", pivot
    for i, (w, h, d, pitch, role) in enumerate(segments):
        name = f"tail_{i + 1}"
        cubes = [cbox(0, 0, 0, w, h, d, role)]
        if drip and i == len(segments) - 1:
            cubes.append(box(0, h, 0, 0.5, h + 1.5, 0.5, "drip"))
        parts.append(Part(name, parent, piv, (first_pitch if i == 0 else pitch, 0, 0), cubes))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def taper(n, w0, w1, h, d0=None, d1=None, bend=-0.12, role="tail", tip_role="tail_tip", tip_len=None):
    """A smoothly narrowing tail of n segments."""
    d0 = w0 if d0 is None else d0
    d1 = w1 if d1 is None else d1
    segs = []
    for i in range(n):
        t = i / max(1, n - 1)
        w = max(0.5, h2(w0 + (w1 - w0) * t))
        d = max(0.5, h2(d0 + (d1 - d0) * t))
        last = i == n - 1
        segs.append((w, tip_len if last and tip_len else h, d, 0 if i == 0 else bend, tip_role if last else role))
    return segs


def wings(inner, outer, fold_yaw, fingers=3):
    """Membrane wings on the upper back with finger bones: (length, height) of the inner and outer halves."""
    (il, ih), (ol, oh) = inner, outer
    inner_c = [box(-il, -1, 0, 0, 0, 1, "wing_bone"), box(-il, 0, 0.25, 0, ih, 0.75, "membrane")]
    outer_c = [box(-ol, -1, 0, 0, 0, 1, "wing_bone"), box(-ol, 0, 0.25, 0, oh, 0.75, "membrane")]
    for i in range(1, fingers):
        x = h2(-ol * i / fingers)
        outer_c.append(box(x - 0.5, 0, 0, x, oh, 1, "wing_bone"))
    outer_c.append(box(-ol - 1, -1.5, 0, -ol, -0.5, 1, "claw"))
    return sym(
        Part("right_wing", "body", (-2, 2, 2), (0, fold_yaw, 0), inner_c),
        Part("right_wing_tip", "right_wing", (-il + 0.5, 0, 0), (0, 0.5, 0), outer_c),
    )


def chest_fluff(w=6, h=4, tuft=True):
    cubes = [box(-w / 2, 0.5, -3.75, w / 2, 0.5 + h, -2.25, "fluff")]
    if tuft:
        cubes.append(box(-w / 2 + 1.5, 0.5 + h, -3.5, w / 2 - 1.5, 2 + h, -2.5, "fluff"))
    return Part("chest_fluff", "body", cubes=cubes)


def anthro(build="normal", head_kw=None, ear=None, legs_kind="digi", rim=True, claws=True):
    hparts, teeth = head(**(head_kw or {}))
    parts = hparts + [Part("body", "root", cubes=torso(build))] + arms(build, claws) + legs(legs_kind, build, rim)
    if ear:
        parts += ears(*ear)
    return parts, teeth


# ---------------------------------------------------------------------------------------------
# The creatures
# ---------------------------------------------------------------------------------------------

def dark():
    parts, teeth = anthro("bulky", dict(muzzle="canine"), ("pointed", (-2.5, -6, 0.5), 0.15))
    parts += [chest_fluff(7, 4.5)]
    parts[0].cubes.append(box(-1, -7, -1.5, 1, -6, 2.5, "fluff"))  # crest of goo along the skull
    parts += tail([(3, 3.5, 3, 0, "tail"), (4, 4, 4, -0.15, "tail"), (4.5, 4, 4.5, -0.15, "tail"),
                   (3.5, 3.5, 3.5, -0.12, "tail"), (2, 2.5, 2, -0.1, "tail_tip")],
                  first_pitch=1.0, drip=True)
    return parts


def white():
    parts, teeth = anthro("slim", dict(muzzle="feline", eye_h=3, cheeks=True),
                          ("cat", (-2.5, -6, 0.5), 0.25))
    parts += [chest_fluff(5, 3, tuft=False)]
    parts += tail(taper(6, 2, 1.5, 3.5, bend=-0.3), first_pitch=1.15, drip=True)
    return parts


def shark():
    parts, teeth = anthro("bulky", dict(hw=7, hh=6, hd=7, muzzle="shark", cheeks=False), None)
    parts.append(Part("dorsal_fin", "body", (0, 2.5, 2), (-0.6, 0, 0),
                      [cbox(0, -2.5, 1, 1, 2.5, 4, "fin"), cbox(0, -4.5, 1.5, 1, 2, 3, "fin"),
                       cbox(0, -6, 2, 1, 1.5, 2, "fin"), cbox(0, -7, 2.5, 1, 1, 1, "fin")]))
    parts += sym(Part("right_arm_fin", "right_arm", (-2.5, 4, 1), (0.5, 0, 0),
                      [box(-1, 0, 0, 0, 4, 3, "fin"), box(-1, 4, 1, 0, 5.5, 3, "fin")]))
    tl = tail([(4.5, 4, 4.5, 0, "tail"), (4, 4, 4, 0.05, "tail"), (3, 4, 3, 0.1, "tail"), (2, 3, 2, 0.1, "tail")],
              first_pitch=1.2)
    tl.append(Part("tail_fin", "tail_4", (0, 2.5, 0), (0, 0, 0),
                   [box(-0.5, -1, -1, 0.5, 4, 1, "fin"), box(-0.5, -0.5, 1, 0.5, 2.5, 3, "fin"),
                    box(-0.5, -2, -2, 0.5, 0, 0, "fin")]))
    return parts + tl


def fox():
    parts, teeth = anthro("slim", dict(muzzle="fox"), ("tall", (-2.5, -6, 0.5), 0.2, 0, "ear_tipped"))
    parts += [chest_fluff(6, 4.5)]
    parts += tail([(3, 3, 3, 0, "tail"), (4.5, 4, 4.5, -0.2, "tail"), (5.5, 4.5, 5.5, -0.15, "tail"),
                   (5, 4, 5, -0.12, "tail"), (3.5, 3, 3.5, -0.1, "tail_tip"), (1.5, 1.5, 1.5, -0.1, "tail_tip")],
                  first_pitch=1.1)
    return parts


def tiger():
    parts, teeth = anthro("bulky", dict(hw=7.5, hh=6, hd=6.5, muzzle="tiger"), ("round", (-3, -6, 0.5), 0.15))
    parts[0].cubes += pair(box(4.5, -3.5, -1, 5.5, 0, 1.5, "cheek"))  # ruff
    parts += tail(taper(6, 2.5, 2, 3.5, bend=-0.2), first_pitch=1.1)
    return parts


def dragon():
    parts, teeth = anthro("bulky", dict(hw=7, hh=6, hd=6.5, muzzle="reptile", cheeks=False), None)
    parts.append(Part("spines", "body", cubes=[cbox(0, y, 2.75, 1, 1.5, 1.5, "bone") for y in (0.5, 3.5, 6.5, 9.5)]))
    parts += sym(
        Part("right_horn", "head", (-2.5, -6.5, 1.5), (-0.75, 0, -0.2),
             [cbox(0, -3, 0, 2, 3, 2, "bone"), cbox(0, -3.5, 0, 1, 0.5, 1, "bone")]),
        Part("right_horn_tip", "right_horn", (0, -3, 0), (-0.45, 0, 0),
             [cbox(0, -2.5, 0, 1.5, 2.5, 1.5, "bone"), cbox(0, -4, 0, 1, 1.5, 1, "bone")]),
    )
    parts += sym(Part("right_ear", "head", (-3.5, -4, 1), (0, 0.4, -0.3),
                      [box(-1, -1, 0, 0, 1, 3, "membrane"), box(-0.5, -1.5, 0, 0, -1, 2.5, "bone")]))
    parts += wings((8, 10), (9, 9), 0.6)
    tl = taper(6, 4.5, 2, 4, bend=-0.08)
    tl[-1] = (2, 3, 2, -0.05, "tail")
    parts += tail(tl, first_pitch=1.15)
    parts.append(Part("tail_spade", "tail_6", (0, 2, 0), cubes=[box(-2, 0, -0.5, 2, 2, 0.5, "bone"),
                                                                box(-1, 2, -0.5, 1, 3, 0.5, "bone")]))
    return parts


def bat():
    parts, teeth = anthro("slim", dict(muzzle="pug", eye_h=3), ("tall", (-2.5, -6, 0.5), 0.35))
    parts += [chest_fluff(7, 4)]
    parts[0].cubes.append(box(-1.5, -7, -1, 1.5, -6, 2, "fluff"))
    parts += wings((6, 9), (6, 8), 0.5, fingers=4)
    parts += tail([(2, 2.5, 2, 0, "tail"), (1, 1.5, 1, -0.2, "tail_tip")], first_pitch=0.8)
    return parts


def snake():
    parts, teeth = anthro("slim", dict(hw=7, hh=5, hd=6.5, muzzle="snake", cheeks=False, crown=True), None, "none")
    parts.append(Part("hood", "head", (0, -1, 2), (0.15, 0, 0),
                      [box(-6, -7, 0, 6, 1, 1, "hood"), box(-5, -8, 0, 5, -7, 1, "hood"), box(-4.5, 1, 0, 4.5, 3, 1, "hood")]))
    # The upright torso flows into a long tail lying along the ground behind the snake.
    segs = [(6.5, 9, 4, 0.0), (6, 6, 4, 1.2), (5.5, 5, 3.5, 0.37), (5, 5, 3, 0.0), (4, 5, 2.5, 0.0),
            (3, 5, 2, 0.0), (2, 4, 1.5, 0.0), (1, 3, 1, 0.0)]
    parent, piv = "body", (0, 12, 0)
    for i, (w, h, d, pitch) in enumerate(segs):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (pitch, 0, 0),
                          [cbox(0, 0, 0, w, h, d, "tail_tip" if i == len(segs) - 1 else "tail")]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def squid():
    parts, teeth = anthro("normal", dict(hw=8, hh=7, hd=7, muzzle="beak", eye_h=3, cheeks=False, crown=False),
                          None, "none")
    parts.append(Part("mantle", "head", cubes=[cbox(0, -8.5, 0.5, 7, 1.5, 6, "mantle"), cbox(0, -10, 1, 5, 1.5, 4.5, "mantle"),
                                               cbox(0, -11, 1.5, 3, 1, 3, "mantle"),
                                               *pair(box(3.5, -9, 0, 5.5, -7, 2.5, "fin"))]))
    for i, x in enumerate((-3, -1, 1, 3)):
        parts.append(Part(f"hair_{i}", "head", (x, -2, 3.5), (0.35, 0, 0),
                          [cbox(0, 0, 0, 2, 4, 2, "tentacle"), cbox(0, 4, 0, 1.5, 3, 1.5, "tentacle"),
                           cbox(0, 7, 0, 1, 1.5, 1, "tail_tip")]))
    spots = [(-2.5, -1), (0, -1.2), (2.5, -1), (-2.5, 1), (0, 1.2), (2.5, 1)]
    for i, (x, z) in enumerate(spots):
        roll = 0.18 if x < 0 else (-0.18 if x > 0 else 0)
        pitch = 0.15 if z > 0 else -0.15
        parts.append(Part(f"tentacle_{i}", "body", (x, 11, z), (pitch, 0, roll),
                          [cbox(0, 0, 0, 2.5, 7, 2.5, "tentacle")]))
        parts.append(Part(f"tentacle_{i}_low", f"tentacle_{i}", (0, 6.5, 0), (-pitch * 0.6, 0, -roll * 0.6),
                          [cbox(0, 0, 0, 2, 4, 2, "tentacle"), cbox(0, 4, -0.25, 1.5, 2, 1.5, "tentacle"),
                           cbox(0, 6, -0.5, 1, 1, 1, "tail_tip")]))
    return parts


def deer():
    parts, teeth = anthro("slim", dict(muzzle="deer", eye_h=3), ("leaf", (-3, -5, 0), 0.3), "hooves", rim=False, claws=False)
    parts += [chest_fluff(5.5, 4)]
    parts += sym(
        Part("right_antler", "head", (-2, -6.5, 0.5), (0, 0, -0.35),
             [cbox(0, -5, 0, 1, 5, 1, "bone"), cbox(0, -1, 0, 1.5, 1, 1.5, "bone")]),
        Part("right_antler_branch", "right_antler", (0, -4.5, 0), (0, 0, -0.7),
             [cbox(0, -3.5, 0, 1, 3.5, 1, "bone"), cbox(0, -4.5, 0, 0.5, 1, 0.5, "bone")]),
        Part("right_antler_tine", "right_antler", (0, -2, 0), (-0.6, 0, 0.5), [cbox(0, -3, 0, 1, 3, 1, "bone")]),
        Part("right_antler_tine2", "right_antler_branch", (0, -2, 0), (0.6, 0, 0.6), [cbox(0, -2.5, 0, 0.5, 2.5, 0.5, "bone")]),
    )
    parts += tail([(3, 2.5, 2, 0, "tail_tip"), (2, 1.5, 1.5, -0.2, "tail_tip")], first_pitch=0.4)
    return parts


def otter():
    """Small, round and soft: a stubby muzzle, button ears, whisker tufts and a thick tapering rudder tail."""
    parts, teeth = anthro("slim", dict(hw=8, hh=7, hd=7, muzzle="otter", eye_h=3), ("button", (-3, -7, 0.5), 0.4))
    parts.append(Part("whiskers", "head", cubes=pair(box(2.5, -2, -6.5, 4.5, -1.5, -6, "claw"))))
    parts += [chest_fluff(6, 6, tuft=False)]
    parts += tail([(4.5, 4, 3.5, 0, "tail"), (4.5, 4, 2.5, -0.15, "tail"), (3.5, 4, 2, -0.15, "tail"),
                   (2.5, 3, 1.5, -0.1, "tail_tip")], first_pitch=1.25)
    return parts


CREATURES = dict(dark=dark, white=white, shark=shark, fox=fox, tiger=tiger, dragon=dragon,
                 bat=bat, snake=snake, squid=squid, deer=deer)
# Models that aren't strains: written as their own Java methods (not in the Strain switch).
# name -> (texture name, builder); the palette is looked up by name.
EXTRA_CREATURES = dict(otter=("lumen_otter", otter))

# Things about each species the painter needs.
SPECIES = {
    "dark":   dict(pupil="glow", brow="angry", belly="center", muzzle_light=False, teeth="fangs"),
    "white":  dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="fangs"),
    "shark":  dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="row"),
    "fox":    dict(pupil="slit", brow=None, belly="center", muzzle_light=True, teeth="fangs"),
    "tiger":  dict(pupil="slit", brow="angry", belly="center", muzzle_light=True, teeth="fangs"),
    "dragon": dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="row"),
    "bat":    dict(pupil="round", brow="angry", belly="center", muzzle_light=False, teeth="fangs"),
    "snake":  dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="snake"),
    "squid":  dict(pupil="round", brow=None, belly="full", muzzle_light=False, teeth="beak"),
    "deer":   dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="small"),
    "otter":  dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="small"),
}

# ---------------------------------------------------------------------------------------------
# UV packing (in model pixels; the image is PX times bigger)
# ---------------------------------------------------------------------------------------------


def uv_size(c):
    return math.ceil(2 * c.d + 2 * c.w), math.ceil(c.d + c.h)


def pack(parts):
    cubes = [c for p in parts for c in p.cubes if c.share is None]
    for tw, th in ((64, 64), (128, 64), (128, 128), (256, 128), (256, 256)):
        order = sorted(cubes, key=lambda c: (-uv_size(c)[1], -uv_size(c)[0]))
        x = y = row = 0
        ok = True
        for c in order:
            w, h = uv_size(c)
            if x + w > tw:
                x, y, row = 0, y + row, 0
            if y + h > th:
                ok = False
                break
            c.u, c.v = x, y
            x += w
            row = max(row, h)
        if ok:
            for p in parts:
                for c in p.cubes:
                    if c.share is not None:
                        c.u, c.v = c.share.u, c.share.v
            return tw, th
    raise SystemExit("textures too big")


def faces(c):
    """Each face's texel rectangle (x, y, w, h) in the HD image."""
    u, v = c.u * PX, c.v * PX
    w, h, d = round(c.w * PX), round(c.h * PX), round(c.d * PX)
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


# ---------------------------------------------------------------------------------------------
# Painting
# ---------------------------------------------------------------------------------------------

def clamp(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c[:3])


def mix(a, b, t):
    return tuple(a[i] * (1 - t) + b[i] * t for i in range(3))


def shade(c, f):
    return tuple(v * f for v in c[:3])


FUR = {"head", "chest", "waist", "hips", "neck", "shoulder", "upper_arm", "forearm", "thigh", "shin", "tail", "ear",
       "ear_tipped", "mantle", "hood", "tentacle", "fin", "cheek", "muzzle", "lip", "jaw", "fetlock"}


class Painter:
    def __init__(self, strain, size):
        self.strain = strain
        self.pal = PALETTES[strain]
        self.sp = SPECIES[strain]
        self.img = Image.new("RGBA", (size[0] * PX, size[1] * PX), (0, 0, 0, 0))
        self.glow = []
        self.rng = random.Random(sum(map(ord, strain)) * 31)

    # -- low level --
    def put(self, r, x, y, col, a=255):
        x0, y0, w, h = r
        if 0 <= x < w and 0 <= y < h:
            self.img.putpixel((x0 + x, y0 + y), (*clamp(col), a))

    def get(self, r, x, y):
        x0, y0, w, h = r
        return self.img.getpixel((x0 + x, y0 + y))[:3]

    def fill(self, r, face, base, role, gloss=True, pattern=True):
        """A face of goo: lit from above, darker at the edges and underneath, with glossy streaks."""
        x0, y0, w, h = r
        pal = self.pal
        light = {"top": 1.10, "bottom": 0.70, "front": 1.0, "back": 0.92, "left": 0.95, "right": 0.95}[face]
        for y in range(h):
            for x in range(w):
                t = y / max(1, h - 1)
                col = shade(base, light * (1.06 - 0.16 * t) if face not in ("top", "bottom") else light)
                if x in (0, w - 1) or y in (0, h - 1):  # soft ambient occlusion at the edges
                    col = shade(col, 0.9)
                n = self.rng.randint(-3, 3)
                col = [v + n for v in col]
                if pattern:
                    m = self.marking(role, face, x, y, w, h)
                    if m is not None:
                        col = shade(m, light * (1.04 - 0.1 * t))
                self.put(r, x, y, col)
        if gloss and face in ("front", "back", "left", "right") and h >= 4 and w >= 2:
            # A highlight streak running down the upper part of the face, like light on latex.
            gx = max(0, min(w - 1, int(w * 0.28)))
            for y in range(int(h * 0.12), max(int(h * 0.12) + 1, int(h * 0.5))):
                self.put(r, gx, y, mix(self.get(r, gx, y), pal["hi"], 0.55))
                if w >= 5:
                    self.put(r, gx + 1, y, mix(self.get(r, gx + 1, y), pal["hi"], 0.25))
        if gloss and face == "top" and w >= 3 and h >= 3:
            self.put(r, 1, 1, mix(self.get(r, 1, 1), pal["hi"], 0.6))

    def marking(self, role, face, x, y, w, h):
        """Strain patterns: stripes, spots, scales... Returns a colour or None."""
        s, pal = self.strain, self.pal
        if role not in FUR:
            return None
        if s == "tiger" and role not in ("ear", "muzzle", "lip", "jaw", "cheek") and face not in ("bottom",):
            if role in ("chest", "waist") and face == "front":
                return None
            k = (y + x // 2) // 7
            ph = (y + x // 2) % 7
            if ph < 2 and (k * 7919 + hash(face)) % 3 != 0:
                edge = min(x, w - 1 - x)
                if face in ("left", "right") or edge < w * 0.38 or role in ("tail", "upper_arm", "forearm", "thigh", "shin"):
                    return pal["mark"]
        if s == "tiger" and role == "head" and face == "top" and x % 4 == 1 and y < h - 2:
            return pal["mark"]
        if s == "deer" and role in ("chest", "waist", "hips", "thigh") and face in ("back", "left", "right", "top"):
            if (x // 3 + y // 3) % 4 == 0 and (x % 3) == 1 and (y % 3) == 1 and self.rng.random() < 0.8:
                return pal["mark"]
        if s == "snake" and face in ("back", "top") and role in ("chest", "waist", "hips", "tail", "hood", "head", "neck"):
            p = max(4, min(10, w))
            cx, yy = (w - 1) / 2, y % p
            dist = abs(x - cx) + abs(yy - (p - 1) / 2)
            if abs(dist - p / 2.6) < 0.8:
                return pal["mark"]
        if s in ("snake", "dragon") and face not in ("bottom",):
            if (y % 3 == 0) or ((x + (y // 3 % 2) * 2) % 4 == 0):
                return shade(pal["base"] if role != "fin" else pal["base"], 0.86)
        if s == "squid" and self.rng.random() < 0.04:
            return pal["mark"]
        if s == "otter" and face in ("back", "left", "right", "top") and role in ("chest", "hips", "tail", "head", "thigh") \
                and (x * 7 + y * 13) % 23 == 0:
            return pal["mark"]
        if s == "shark" and face in ("left", "right") and role in ("chest", "waist", "hips", "tail", "upper_arm", "forearm",
                                                                    "head", "thigh") and y > h * 0.62:
            return pal["accent"]
        if s == "dark" and self.rng.random() < 0.012:
            return pal["hi"]
        return None

    def zigzag(self, r, face):
        """Furry fringe: every other texel along the bottom edge cut away."""
        if face in ("top", "bottom"):
            return
        x0, y0, w, h = r
        for x in range(w):
            if x % 2 == 1:
                self.put(r, x, h - 1, (0, 0, 0), 0)

    # -- cubes --
    def cube(self, c):
        f = faces(c)
        pal, s, role = self.pal, self.strain, c.role
        base = pal["base"]
        if role in ("claw", "bone"):
            for n, r in f.items():
                self.fill(r, n, pal["bone"], role, pattern=False)
                if role == "bone" and n in ("front", "back", "left", "right"):  # growth rings
                    for y in range(1, r[3], 3):
                        for x in range(r[2]):
                            self.put(r, x, y, shade(self.get(r, x, y), 0.88))
            return
        if role == "nose":
            for n, r in f.items():
                self.fill(r, n, pal["nose"], role, pattern=False)
            fr = f["front"]
            self.put(fr, 0, fr[3] - 1, shade(pal["nose"], 0.5))
            self.put(fr, fr[2] - 1, fr[3] - 1, shade(pal["nose"], 0.5))
            return
        if role == "lid":
            for n, r in f.items():
                self.fill(r, n, base, role, gloss=False, pattern=False)
            fr = f["front"]
            for x in range(fr[2]):
                self.put(fr, x, fr[3] - 1, shade(base, 0.55))
            return
        if role == "drip":
            col = mix(base, pal["hi"], 0.15) if s != "dark" else mix(base, pal["mark"], 0.5)
            for n, r in f.items():
                self.fill(r, n, col, role, pattern=False)
                if n not in ("top", "bottom"):
                    self.put(r, 0, 0, mix(col, pal["hi"], 0.7))
            return
        if role == "rim":
            for n, r in f.items():
                goo = shade(base, 0.8)
                self.fill(r, n, goo, role, pattern=False)
                if n in ("front", "left", "right", "back"):
                    for x in range(0, r[2], 3):
                        self.put(r, x, 0, mix(goo, pal["hi"], 0.5))
            return
        if role == "membrane":
            for n, r in f.items():
                self.fill(r, n, pal["membrane"], role, gloss=False, pattern=False)
                if n in ("front", "back"):
                    for x in range(0, r[2], 4):
                        for y in range(r[3]):
                            self.put(r, x, y, shade(pal["membrane"], 0.8))
            return
        if role == "wing_bone":
            for n, r in f.items():
                self.fill(r, n, pal["shadow"], role, pattern=False)
            return
        if role in ("paw", "toe", "hoof", "hand", "fetlock"):
            col = pal["paw"] if role != "fetlock" else mix(pal["paw"], base, 0.5)
            if role == "hoof":
                col = shade(pal["paw"], 0.8)
            for n, r in f.items():
                self.fill(r, n, col, role, pattern=False)
            if role in ("paw", "hand"):  # pads underneath
                bt = f["bottom"]
                pad = mix(pal["nose"], pal["mouth"], 0.4)
                for y in range(1, bt[3] - 1, 2):
                    for x in range(1, bt[2] - 1, 2):
                        self.put(bt, x, y, pad)
            return
        if role == "fluff":
            col = pal["tip"] if s == "fox" else pal["accent"]
            for n, r in f.items():
                self.fill(r, n, col, role, pattern=False)
            return
        if role == "tail_tip":
            for n, r in f.items():
                self.fill(r, n, pal["tip"], role, pattern=False)
            return
        if role == "ear_tip":
            for n, r in f.items():
                self.fill(r, n, pal["mark"], role, pattern=False)
            return

        # fur roles
        socks = s == "fox" and role in ("forearm", "shin")
        for n, r in f.items():
            col = pal["mark"] if socks else base
            if role == "cheek":
                col = pal["accent"] if self.sp["muzzle_light"] or s in ("tiger", "dark") else base
            self.fill(r, n, col, role, pattern=not socks)
            if role == "cheek" and n in ("left", "right"):
                self.zigzag(r, n)

        fr = f["front"]
        if role in ("chest", "waist", "hips") and self.sp["belly"]:
            self.belly(c, f)
        elif role == "tail" and self.sp["belly"] == "full":
            self.paint_strip(fr, pal["accent"], ridged=s in ("snake", "dragon"))
        elif role == "neck" and self.sp["belly"] == "full":
            self.paint_strip(fr, pal["accent"], ridged=s in ("snake", "dragon"))
        elif role in ("ear", "ear_tipped"):
            x0, y0, w, h = fr
            for y in range(1, h):
                for x in range(1, w - 1):
                    self.put(fr, x, y, mix(pal["accent"], pal["nose"], 0.15 if y > h / 2 else 0))
            if role == "ear_tipped":
                for n in ("front", "back", "left", "right"):
                    rr = f[n]
                    for y in range(min(rr[3], 3)):
                        for x in range(rr[2]):
                            self.put(rr, x, y, pal["mark"])
        elif role == "tentacle":
            x0, y0, w, h = fr
            for y in range(1, h - 1, 3):
                self.put(fr, w // 2, y, pal["accent"])
                if w >= 4:
                    self.put(fr, w // 2 - 1, y, mix(pal["accent"], base, 0.4))
        elif role == "hood":
            x0, y0, w, h = fr
            for y in range(1, h - 1):
                for x in range(2, w - 2):
                    eye = (x - w * 0.3) ** 2 + (y - h * 0.4) ** 2 < 4 or (x - w * 0.7) ** 2 + (y - h * 0.4) ** 2 < 4
                    col = pal["mark"] if eye else mix(pal["accent"], base, 0.25 if (x + y) % 4 else 0.0)
                    self.put(fr, x, y, col)
        elif role == "head" and c.eyes:
            self.face(c, f)
        elif role in ("muzzle", "lip", "jaw"):
            self.muzzle(c, f)
        elif role == "fin" and s == "shark":
            pass

    def paint_strip(self, r, col, ridged=False):
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                cc = mix(col, self.pal["shadow"], 0.12 + 0.1 * y / max(1, h))
                if ridged and y % 3 == 2:
                    cc = mix(cc, self.pal["shadow"], 0.3)
                self.put(r, x, y, cc)

    def belly(self, c, f):
        fr = f["front"]
        x0, y0, w, h = fr
        full = self.sp["belly"] == "full"
        pal = self.pal
        for y in range(h):
            for x in range(w):
                inset = 0 if full else max(2, w // 5)
                if c.role == "chest" and not full:  # a rounded chest patch
                    inset = max(2, w // 5) + (1 if y < 2 else 0)
                if c.role == "hips" and not full and y > h * 0.6:
                    continue
                if inset <= x < w - inset:
                    col = mix(pal["accent"], pal["shadow"], 0.08 + 0.18 * y / max(1, h))
                    if self.strain in ("snake", "dragon", "shark") and y % 3 == 2:
                        col = mix(col, pal["shadow"], 0.25)
                    if x in (inset, w - inset - 1):
                        col = mix(col, pal["base"], 0.35)
                    self.put(fr, x, y, col)
        if c.role == "chest" and not full:  # pecs
            for x in range(max(2, w // 5), w - max(2, w // 5)):
                self.put(fr, x, h - 1, mix(self.get(fr, x, h - 1), pal["shadow"], 0.3))

    def face(self, c, f):
        """Eyes with irises, pupils, highlights and brows on the head's front face."""
        fr = f["front"]
        pal, sp = self.pal, self.sp
        for i, (ex, ey, ew, eh) in enumerate(c.eyes):
            inner_right = i == 0  # the first eye's inner side is towards the face centre at +x
            for y in range(eh):
                for x in range(ew):
                    xx = x if inner_right else ew - 1 - x  # 0 = outer edge, ew-1 = inner edge
                    # tapered almond: cut the outer bottom and inner top corners
                    if (xx == 0 and y == eh - 1 and eh >= 3) or (xx == ew - 1 and y == 0 and eh >= 3):
                        continue
                    col = pal["eye"]
                    if y == eh - 1:
                        col = shade(col, 0.8)
                    glow = True
                    if sp["pupil"] == "slit" and xx == 2:
                        col, glow = shade(pal["nose"], 0.6), False
                    elif sp["pupil"] == "round" and xx in (1, 2) and y >= (1 if eh >= 3 else 0) and y < eh - (1 if eh >= 3 else 0):
                        col, glow = (14, 12, 18), False
                    if xx == 1 and y == 0 and sp["pupil"] != "glow":
                        col, glow = (255, 255, 255), True
                    self.put(fr, ex + x, ey + y, col)
                    if glow:
                        self.glow.append((fr[0] + ex + x, fr[1] + ey + y))
            # brow
            if sp["brow"] == "angry":
                for x in range(ew):
                    xx = x if inner_right else ew - 1 - x
                    yb = ey - 1 if xx < ew - 1 else ey
                    self.put(fr, ex + x, yb, shade(pal["shadow"], 0.7))
                    if yb == ey and (fr[0] + ex + x, fr[1] + ey) in self.glow:
                        self.glow.remove((fr[0] + ex + x, fr[1] + ey))
            else:
                for x in range(1, ew - 1):
                    self.put(fr, ex + x, ey - 2, mix(pal["base"], pal["shadow"], 0.5))
        x0, y0, w, h = fr
        if self.strain == "tiger":  # cheek stripes and forehead marks
            for y in (h - 4, h - 2):
                for x in (0, 1):
                    self.put(fr, x, y, pal["mark"])
                    self.put(fr, w - 1 - x, y, pal["mark"])
            for x in (w // 2 - 1, w // 2):
                self.put(fr, x, 1, pal["mark"])
                self.put(fr, x, 2, pal["mark"])
        if self.strain == "shark":  # gills on the sides of the head
            for n in ("left", "right"):
                r = f[n]
                for gx in (r[2] - 3, r[2] - 5, r[2] - 7):
                    for y in range(r[3] // 2, r[3] - 2):
                        self.put(r, gx, y, shade(pal["base"], 0.55))
        if self.strain == "fox":  # white cheeks under the eyes
            for y in range(h - 4, h):
                for x in range(0, 3):
                    self.put(fr, x, y, pal["tip"])
                    self.put(fr, w - 1 - x, y, pal["tip"])
        if self.strain == "squid":
            for n in ("left", "right", "back", "top"):
                r = f[n]
                for i in range(4):
                    self.put(r, self.rng.randrange(r[2]), self.rng.randrange(r[3]), pal["mark"])
        if self.strain == "white":  # soft blush
            for x in (1, 2, w - 3, w - 2):
                self.put(fr, x, h - 2, mix(self.get(fr, x, h - 2), pal["nose"], 0.35))

    def muzzle(self, c, f):
        pal, sp, s = self.pal, self.sp, self.strain
        light = sp["muzzle_light"]
        role = c.role
        acc = pal["accent"]
        if light or role == "jaw":
            sides = ("front", "left", "right", "bottom") if role != "muzzle" else ("front",)
            for n in sides:
                self.fill(f[n], n, acc, role, pattern=False)
            if role == "muzzle" and light:
                for n in ("left", "right"):  # the pale fur creeps up the sides of the muzzle
                    r = f[n]
                    for y in range(r[3] // 2, r[3]):
                        for x in range(r[2]):
                            self.put(r, x, y, mix(acc, pal["base"], 0.25))
        if s == "shark" and role in ("lip", "muzzle"):  # only the underside is pale
            self.fill(f["bottom"], "bottom", acc, role, pattern=False)
        mouth = pal["mouth"]
        teeth = sp["teeth"]
        if role == "muzzle" and s in ("dragon", "shark", "snake"):  # nostrils
            fr = f["front"]
            self.put(fr, 1, 1, shade(pal["base"], 0.4))
            self.put(fr, fr[2] - 2, 1, shade(pal["base"], 0.4))
        if role == "muzzle" and teeth != "beak":  # a darker bridge line between the eyes
            tp = f["top"]
            for y in range(tp[3]):
                self.put(tp, tp[2] // 2, y, mix(self.get(tp, tp[2] // 2, y), pal["shadow"], 0.18))
        if role == "lip":
            bt = f["bottom"]
            x0, y0, w, h = bt
            for y in range(h):
                for x in range(w):
                    self.put(bt, x, y, mix(mouth, (0, 0, 0), 0.25 + 0.3 * y / max(1, h)))
            # teeth along the edge of the upper jaw (front of the bottom face = its last rows... v grows towards +z)
            for x in range(w):
                if teeth == "row" or (teeth == "fangs" and x in (1, w - 2)) or (teeth == "small" and x in (w // 2 - 1, w // 2)):
                    self.put(bt, x, 0, pal["bone"])
            if teeth == "row":
                for y in range(h):
                    self.put(bt, 0, y, pal["bone"])
                    self.put(bt, w - 1, y, pal["bone"])
            fr = f["front"]
            if teeth == "row":  # teeth show even with the mouth shut
                for x in range(fr[2]):
                    if x % 2 == 0:
                        self.put(fr, x, fr[3] - 1, pal["bone"])
            elif teeth == "fangs" and s in ("dark", "tiger", "bat"):
                self.put(fr, 1, fr[3] - 1, pal["bone"])
                self.put(fr, fr[2] - 2, fr[3] - 1, pal["bone"])
            if s in ("white", "tiger", "otter", "fox"):  # whisker spots
                for (x, y) in ((1, 1), (2, 2), (fr[2] - 2, 1), (fr[2] - 3, 2)):
                    self.put(fr, x, y, shade(self.get(fr, x, y), 0.7))
            if teeth != "beak":  # a mouth line down the middle
                self.put(fr, fr[2] // 2, fr[3] - 2, shade(self.get(fr, fr[2] // 2, fr[3] - 2), 0.75))
                self.put(fr, fr[2] // 2, fr[3] - 1, shade(self.get(fr, fr[2] // 2, fr[3] - 1), 0.75))
        if role == "jaw":
            tp = f["top"]
            x0, y0, w, h = tp
            for y in range(h):
                for x in range(w):
                    col = mix(mouth, (0, 0, 0), 0.15)
                    if 1 <= x < w - 1 and y < h - 1 and teeth != "beak":
                        col = mix(mouth, (255, 160, 170), 0.25)  # tongue
                    self.put(tp, x, y, col)
            for x in range(w):
                if teeth == "row" or (teeth == "fangs" and x in (1, w - 2)):
                    self.put(tp, x, 0, pal["bone"])
            if teeth == "row":
                for y in range(h):
                    self.put(tp, 0, y, pal["bone"])
                    self.put(tp, w - 1, y, pal["bone"])
            if teeth == "beak":
                for n, r in f.items():
                    self.fill(r, n, mix(pal["nose"], pal["bone"], 0.55), role, pattern=False)
        if role in ("muzzle", "lip") and teeth == "beak":
            for n, r in f.items():
                self.fill(r, n, mix(pal["nose"], pal["bone"], 0.55), role, pattern=False)


def paint_creature(strain, parts, size):
    p = Painter(strain, size)
    for part in parts:
        for c in part.cubes:
            if c.share is None:
                p.cube(c)
    glow = Image.new("RGBA", p.img.size, (0, 0, 0, 0))
    for (x, y) in p.glow:
        glow.putpixel((x, y), p.img.getpixel((x, y)))
    if strain == "otter":  # bioluminescent spots and tail tip
        mark = p.pal["mark"]
        for y in range(p.img.size[1]):
            for x in range(p.img.size[0]):
                px = p.img.getpixel((x, y))
                if px[3] and max(abs(px[i] - mark[i]) for i in range(3)) < 30:
                    glow.putpixel((x, y), px)
    return p.img, glow


def face_crop(strain, parts, img):
    """The head's front face, for the mod icon."""
    head = parts[0].cubes[0]
    fx, fy, w, h = faces(head)["front"]
    return img.crop((fx, fy, fx + w, fy + h))


# ---------------------------------------------------------------------------------------------
# Java output
# ---------------------------------------------------------------------------------------------


def f(v):
    s = f"{float(v):.4f}".rstrip("0")
    return (s + "0" if s.endswith(".") else s) + "f"


def java_creature(strain, parts, size):
    lines = [f"    public static LayerDefinition {strain}() {{",
             "        MeshDefinition data = new MeshDefinition();",
             "        PartDefinition root = data.getRoot();"]
    var = {"root": "root"}
    for p in parts:
        builder = "CubeListBuilder.create()"
        for c in p.cubes:
            builder += f".texOffs({c.u}, {c.v}).mirror({str(c.mirror).lower()})" \
                       f".addBox({f(c.x)}, {f(c.y)}, {f(c.z)}, {f(c.w)}, {f(c.h)}, {f(c.d)})"
        v = "p_" + p.name
        var[p.name] = v
        px, py, pz = p.pivot
        rx, ry, rz = p.rot
        lines.append(f"        PartDefinition {v} = {var[p.parent]}.addOrReplaceChild(\"{p.name}\", {builder}, "
                     f"PartPose.offsetAndRotation({f(px)}, {f(py)}, {f(pz)}, {f(rx)}, {f(ry)}, {f(rz)}));")
    lines.append(f"        return LayerDefinition.create(data, {size[0]}, {size[1]});")
    lines.append("    }")
    return "\n".join(lines)


def write_java(path, blocks):
    cases = "\n".join(f"            case {s.upper()} -> {s}();" for s in CREATURES)
    nl = "\n"
    src = f"""package com.latexoutbreak.client.model;

import com.latexoutbreak.infection.Strain;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * GENERATED by tools/gen_assets.py (shapes in tools/creatures.py): do not edit by hand. Change the creature
 * shapes there and re-run it. Textures are painted at {PX} texels per model pixel, so each image is {PX}x the
 * size given to LayerDefinition.create.
 */
@SuppressWarnings("unused")
public final class BeastModels {{
    public static LayerDefinition create(Strain strain) {{
        return switch (strain) {{
{cases}
            case NONE -> throw new IllegalArgumentException("no model for NONE");
        }};
    }}

{nl.join(blocks)}

    private BeastModels() {{ }}
}}
"""
    with open(path, "w") as fh:
        fh.write(src)


def build_all(save):
    """Builds every creature: saves textures with save(img, name) and returns the Java blocks."""
    blocks = []
    for strain, build in CREATURES.items():
        parts = build()
        size = pack(parts)
        tex, glow = paint_creature(strain, parts, size)
        save(tex, strain)
        save(glow, strain + "_eyes")
        blocks.append(java_creature(strain, parts, size))
    for name, (texture, build) in EXTRA_CREATURES.items():
        parts = build()
        size = pack(parts)
        tex, glow = paint_creature(name, parts, size)
        save(tex, texture)
        save(glow, texture + "_eyes")
        blocks.append(java_creature(name, parts, size))
    return blocks
