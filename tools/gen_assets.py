#!/usr/bin/env python3
"""Generates every Latex Outbreak model and texture from one place.

The 3D creature shapes live in this file. Running it writes:
  * src/main/java/com/latexoutbreak/client/model/BeastModels.java  (the Java model geometry)
  * every creature, item, block and icon texture, laid out to match the geometry

    python3 tools/gen_assets.py

Tweak a palette or a creature's parts below and re-run. Hand-drawn PNGs can replace the generated ones
as long as the model geometry (and therefore the texture layout) isn't changed afterwards.
"""
import math
import os
import random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "latexoutbreak")
TEX = os.path.join(ASSETS, "textures")
JAVA_OUT = os.path.join(HERE, "..", "src", "main", "java", "com", "latexoutbreak", "client", "model", "BeastModels.java")

# ---------------------------------------------------------------------------------------------
# Palettes. Colors: base fur/goo, shadow, gloss highlight, accent (belly/muzzle), paw, eye, nose,
# bone (horns/antlers/claws), membrane (wings), mark (stripes/spots), tip (tail/ear tips)
# ---------------------------------------------------------------------------------------------
PALETTES = {
    "dark":   dict(base=(26, 24, 34), shadow=(12, 11, 18), hi=(84, 70, 128), accent=(46, 40, 66), paw=(14, 13, 20),
                   eye=(196, 156, 255), nose=(8, 8, 12), bone=(70, 64, 92), membrane=(40, 34, 60), mark=(46, 40, 66), tip=(46, 40, 66)),
    "white":  dict(base=(234, 233, 240), shadow=(196, 192, 214), hi=(255, 255, 255), accent=(216, 204, 238), paw=(206, 200, 222),
                   eye=(110, 226, 172), nose=(232, 160, 182), bone=(250, 248, 255), membrane=(220, 214, 236), mark=(216, 204, 238), tip=(216, 204, 238)),
    "shark":  dict(base=(80, 112, 144), shadow=(52, 76, 102), hi=(152, 188, 216), accent=(228, 236, 242), paw=(60, 86, 112),
                   eye=(255, 212, 92), nose=(28, 38, 50), bone=(240, 240, 232), membrane=(70, 100, 130), mark=(64, 92, 120), tip=(64, 92, 120)),
    "fox":    dict(base=(226, 118, 44), shadow=(176, 82, 26), hi=(255, 186, 120), accent=(248, 232, 210), paw=(52, 34, 28),
                   eye=(150, 236, 120), nose=(30, 22, 20), bone=(240, 236, 220), membrane=(200, 100, 40), mark=(52, 34, 28), tip=(250, 248, 242)),
    "tiger":  dict(base=(236, 142, 52), shadow=(190, 100, 30), hi=(255, 204, 140), accent=(250, 244, 232), paw=(236, 230, 220),
                   eye=(120, 230, 110), nose=(200, 110, 110), bone=(244, 240, 228), membrane=(230, 140, 50), mark=(26, 20, 22), tip=(26, 20, 22)),
    "dragon": dict(base=(54, 132, 96), shadow=(32, 90, 64), hi=(140, 216, 170), accent=(226, 210, 150), paw=(36, 88, 62),
                   eye=(255, 120, 60), nose=(20, 50, 36), bone=(232, 222, 190), membrane=(110, 180, 140), mark=(40, 108, 78), tip=(232, 222, 190)),
    "bat":    dict(base=(92, 74, 86), shadow=(60, 46, 58), hi=(150, 128, 146), accent=(160, 136, 120), paw=(48, 36, 46),
                   eye=(255, 80, 90), nose=(40, 28, 36), bone=(70, 54, 66), membrane=(120, 70, 86), mark=(70, 54, 66), tip=(60, 46, 58)),
    "snake":  dict(base=(84, 156, 64), shadow=(52, 110, 40), hi=(170, 226, 140), accent=(230, 216, 120), paw=(60, 120, 46),
                   eye=(250, 226, 60), nose=(30, 60, 24), bone=(248, 246, 236), membrane=(200, 80, 90), mark=(36, 80, 30), tip=(52, 110, 40)),
    "squid":  dict(base=(204, 92, 150), shadow=(150, 56, 108), hi=(250, 170, 210), accent=(246, 206, 224), paw=(176, 70, 126),
                   eye=(90, 236, 236), nose=(70, 24, 52), bone=(246, 206, 224), membrane=(204, 92, 150), mark=(150, 56, 108), tip=(246, 206, 224)),
    "deer":   dict(base=(172, 120, 72), shadow=(130, 86, 48), hi=(222, 176, 128), accent=(244, 232, 210), paw=(56, 40, 30),
                   eye=(255, 190, 90), nose=(30, 22, 18), bone=(236, 222, 190), membrane=(172, 120, 72), mark=(250, 244, 230), tip=(250, 246, 238)),
    # The lumen otter is not a strain: a shy glowing goo critter that can be tamed. Its spots glow in the dark.
    "otter":  dict(base=(46, 128, 136), shadow=(26, 84, 94), hi=(150, 236, 226), accent=(196, 244, 232), paw=(30, 92, 100),
                   eye=(255, 236, 130), nose=(18, 44, 50), bone=(230, 250, 244), membrane=(46, 128, 136), mark=(120, 255, 220), tip=(120, 255, 220)),
}

# ---------------------------------------------------------------------------------------------
# Geometry helpers. Units are model pixels (16 = one block), y points DOWN, the model faces -z.
# ---------------------------------------------------------------------------------------------


class Cube:
    def __init__(self, x, y, z, w, h, d, role, mirror=False, share=None):
        self.x, self.y, self.z, self.w, self.h, self.d = x, y, z, w, h, d
        self.role, self.mirror, self.share = role, mirror, share
        self.u = self.v = None


class Part:
    def __init__(self, name, parent, pivot=(0, 0, 0), rot=(0, 0, 0), cubes=()):
        self.name, self.parent, self.pivot, self.rot, self.cubes = name, parent, pivot, rot, list(cubes)


def mirror_parts(parts):
    """Makes left-side copies of right_* parts, sharing their texture space."""
    out = []
    for p in parts:
        cubes = [Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c) for c in p.cubes]
        parent = p.parent.replace("right_", "left_")
        out.append(Part(p.name.replace("right_", "left_"), parent, (-p.pivot[0], p.pivot[1], p.pivot[2]),
                        (p.rot[0], -p.rot[1], -p.rot[2]), cubes))
    return out


def sym(*parts):
    """A right-side part chain plus its mirrored left-side copy."""
    return list(parts) + mirror_parts(parts)


def base_body(slim=False, legs="digitigrade", head=(8, 8, 8)):
    hw, hh, hd = head
    parts = [
        Part("head", "root", cubes=[Cube(-hw / 2, -hh, -hd / 2, hw, hh, hd, "head")]),
        Part("hat", "root"),
        Part("body", "root", cubes=[Cube(-4, 0, -2, 8, 12, 4, "torso")]),
    ]
    arm = Cube(-2, -2, -2, 3, 12, 4, "limb") if slim else Cube(-3, -2, -2, 4, 12, 4, "limb")
    parts += sym(Part("right_arm", "root", (-5, 2, 0), cubes=[arm]))
    if legs == "digitigrade":
        parts += sym(
            Part("right_leg", "root", (-1.9, 12, 0), cubes=[Cube(-2, 0, -2, 4, 6, 4, "thigh")]),
            Part("right_shin", "right_leg", (0, 5.5, 0), (1.05, 0, 0), [Cube(-1.5, 0, -1.5, 3, 6, 3, "shin")]),
            Part("right_foot", "right_shin", (0, 5.5, 0), (-0.65, 0, 0), [Cube(-2, 0, -4, 4, 2, 5, "paw")]),
        )
    elif legs == "hooves":
        parts += sym(
            Part("right_leg", "root", (-1.9, 12, 0), cubes=[Cube(-2, 0, -2, 4, 6, 4, "thigh")]),
            Part("right_shin", "right_leg", (0, 5.5, 0), (1.05, 0, 0), [Cube(-1, 0, -1, 2, 6, 2, "shin")]),
            Part("right_foot", "right_shin", (0, 5.5, 0), (-0.65, 0, 0), [Cube(-1.5, 0, -2, 3, 2, 3, "hoof")]),
        )
    else:  # no legs: snakes and squids replace them with something else
        parts += [Part("right_leg", "root", (-1.9, 12, 0)), Part("left_leg", "root", (1.9, 12, 0))]
    return parts


def tail(segments, pivot=(0, 10, 2), first_pitch=1.0):
    """segments: list of (w, h, d, pitch, role). Builds tail_1 -> tail_2 -> ... hanging from the lower back."""
    parts, parent, piv = [], "body", pivot
    for i, (w, h, d, pitch, role) in enumerate(segments):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (first_pitch if i == 0 else pitch, 0, 0), [Cube(-w / 2, 0, -d / 2, w, h, d, role)]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def ears(w, h, pivot, roll, role="ear"):
    return sym(Part("right_ear", "head", pivot, (0, 0, -roll), [Cube(-w / 2, -h, -0.5, w, h, 1, role)]))


def wings(inner, outer, fold_yaw):
    """Membrane wings on the upper back: (length, height) of the inner and outer halves."""
    (il, ih), (ol, oh) = inner, outer
    return sym(
        Part("right_wing", "body", (-2, 2, 2), (0, fold_yaw, 0),
             [Cube(-il, -1, 0, il, 1, 1, "wing_bone"), Cube(-il, 0, 0, il, ih, 1, "membrane")]),
        Part("right_wing_tip", "right_wing", (-il + 0.5, 0, 0), (0, 0.5, 0),
             [Cube(-ol, -1, 0, ol, 1, 1, "wing_bone"), Cube(-ol, 0, 0, ol, oh, 1, "membrane")]),
    )


def snout(x, y, z, w, h, d, role="snout"):
    return Part("snout", "head", cubes=[Cube(x, y, z, w, h, d, role)])


# ---------------------------------------------------------------------------------------------
# The creatures
# ---------------------------------------------------------------------------------------------

def dark():
    return base_body() + [
        snout(-2, -4, -8, 4, 3, 4),
        Part("chest_fluff", "body", cubes=[Cube(-3, 1, -3, 6, 4, 1, "fluff")]),
    ] + ears(3, 3, (-2.5, -7.5, -0.5), 0.2) + tail([
        (3, 5, 3, 0, "tail"), (4, 5, 4, -0.2, "tail"), (3, 3, 3, -0.1, "tail_tip")], first_pitch=1.0)


def white():
    return base_body(slim=True) + [snout(-1.5, -3, -6, 3, 2, 2, "snout_light")] \
        + ears(3, 3, (-2.5, -7.5, -0.5), 0.3) + tail([
            (2, 6, 2, 0, "tail"), (2, 6, 2, -0.35, "tail"), (2, 4, 2, -0.35, "tail_tip")], first_pitch=1.15)


def shark():
    return base_body() + [
        snout(-3, -4, -8, 6, 3, 4, "snout_teeth"),
        Part("dorsal_fin", "body", (0, 3, 2), (-0.7, 0, 0), [Cube(-0.5, -6, 0, 1, 6, 4, "fin")]),
    ] + sym(Part("right_arm_fin", "right_arm", (-3, 4, 1), (0.5, 0, 0), [Cube(-1, 0, 0, 1, 4, 3, "fin")])) + tail([
        (4, 5, 4, 0, "tail"), (3, 5, 3, 0.1, "tail"), (1, 5, 4, 0.2, "fin")], first_pitch=1.2)


def fox():
    return base_body(slim=True) + [
        snout(-1.5, -4, -8, 3, 3, 4, "snout_light"),
        Part("chest_fluff", "body", cubes=[Cube(-3, 1, -3, 6, 5, 1, "fluff")]),
    ] + ears(4, 4, (-2.5, -7.5, -0.5), 0.25, "ear_tipped") + tail([
        (4, 5, 4, 0, "tail"), (5, 6, 5, -0.2, "tail"), (4, 3, 4, -0.15, "tail_tip")], first_pitch=1.1)


def tiger():
    return base_body() + [snout(-2.5, -4, -7, 5, 3, 3, "snout_light")] \
        + ears(3, 2, (-3, -7.5, -0.5), 0.15) + tail([
            (2, 6, 2, 0, "tail"), (2, 6, 2, -0.25, "tail"), (2, 5, 2, -0.25, "tail"), (2, 3, 2, -0.2, "tail_tip")], first_pitch=1.1)


def dragon():
    return base_body() + [
        snout(-2, -4, -9, 4, 3, 5, "snout_teeth"),
        Part("spines", "body", cubes=[Cube(-0.5, y, 2, 1, 2, 1, "bone") for y in (1, 5, 9)]),
    ] + sym(
        Part("right_horn", "head", (-2.5, -8, 1), (-0.7, 0, -0.15), [Cube(-1, -5, -1, 2, 5, 2, "bone")]),
        Part("right_horn_tip", "right_horn", (0, -4.5, 0), (-0.4, 0, 0), [Cube(-0.5, -3, -0.5, 1, 3, 1, "bone")]),
    ) + wings((8, 10), (8, 8), 0.6) + tail([
        (4, 6, 4, 0, "tail"), (3, 6, 3, -0.1, "tail"), (2, 6, 2, -0.1, "tail"), (4, 3, 1, 0, "bone")], first_pitch=1.15)


def bat():
    return base_body(slim=True) + [
        snout(-1.5, -3, -6, 3, 2, 2, "snout_light"),
        Part("chest_fluff", "body", cubes=[Cube(-3, 0, -3, 6, 4, 1, "fluff")]),
    ] + ears(4, 5, (-2.5, -7.5, -0.5), 0.35) + wings((6, 9), (5, 7), 0.5) + tail([(2, 3, 2, 0, "tail")], first_pitch=0.8)


def snake():
    parts = base_body(slim=True, legs="none") + [
        snout(-3, -3, -7, 6, 2, 3, "snout_fangs"),
        Part("hood", "head", (0, -1, 2), (0.15, 0, 0), [Cube(-6, -7, 0, 12, 8, 1, "hood")]),
    ]
    # Upright torso flows into a long tail lying along the ground behind the snake.
    segs = [(7, 9, 4, 0.0), (6, 6, 4, 1.2), (5, 6, 3, 0.37), (4, 6, 2, 0.0), (2, 5, 2, 0.0)]
    parent, piv = "body", (0, 12, 0)
    for i, (w, h, d, pitch) in enumerate(segs):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (pitch, 0, 0),
                          [Cube(-w / 2, 0, -d / 2, w, h, d, "tail_tip" if i == len(segs) - 1 else "tail")]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def squid():
    parts = base_body(legs="none", head=(8, 9, 8)) + [
        Part("mantle", "head", cubes=[Cube(-3, -12, -3, 6, 3, 6, "mantle")]),
    ]
    for i, x in enumerate((-3, -1, 1, 3)):
        parts.append(Part(f"hair_{i}", "head", (x, -2, 3.5), (0.35, 0, 0), [Cube(-1, 0, -1, 2, 7, 2, "tentacle")]))
    spots = [(-2.5, -1), (0, -1.2), (2.5, -1), (-2.5, 1), (0, 1.2), (2.5, 1)]
    for i, (x, z) in enumerate(spots):
        roll = 0.18 if x < 0 else (-0.18 if x > 0 else 0)
        pitch = 0.15 if z > 0 else -0.15
        parts.append(Part(f"tentacle_{i}", "body", (x, 11, z), (pitch, 0, roll), [Cube(-1, 0, -1, 2, 7, 2, "tentacle")]))
        parts.append(Part(f"tentacle_{i}_low", f"tentacle_{i}", (0, 6.5, 0), (-pitch * 0.6, 0, -roll * 0.6),
                          [Cube(-1, 0, -1, 2, 6, 2, "tentacle")]))
    return parts


def deer():
    return base_body(legs="hooves") + [snout(-2, -4, -7, 4, 3, 3, "snout_light")] + sym(
        Part("right_ear", "head", (-3.5, -6.5, 0), (0, 0, -0.3), [Cube(-4, -1, -0.5, 4, 2, 1, "ear")]),
        Part("right_antler", "head", (-2, -8, 0), (0, 0, -0.35), [Cube(-0.5, -5, -0.5, 1, 5, 1, "bone")]),
        Part("right_antler_branch", "right_antler", (0, -4.5, 0), (0, 0, -0.7), [Cube(-0.5, -3, -0.5, 1, 3, 1, "bone")]),
        Part("right_antler_tine", "right_antler", (0, -2, 0), (-0.6, 0, 0.5), [Cube(-0.5, -3, -0.5, 1, 3, 1, "bone")]),
    ) + tail([(3, 3, 2, 0, "tail_tip")], first_pitch=0.4)


def otter():
    """Small, round and soft: a stubby muzzle, button ears, whisker tufts and a thick tapering rudder tail."""
    return base_body(slim=True, head=(8, 7, 7)) + [
        snout(-2, -3, -5.5, 4, 3, 2, "snout_light"),
        Part("whiskers", "head", cubes=[Cube(-4.5, -2.5, -4, 1, 2, 1, "fluff"), Cube(3.5, -2.5, -4, 1, 2, 1, "fluff")]),
        Part("chest_fluff", "body", cubes=[Cube(-3, 0.5, -2.5, 6, 6, 1, "fluff")]),
    ] + ears(2, 2, (-3, -6.5, 0), 0.4) + tail([
        (4, 4, 3, 0, "tail"), (4, 4, 2, -0.15, "tail"), (3, 4, 2, -0.15, "tail"), (2, 3, 1, -0.1, "tail_tip")], first_pitch=1.25)


CREATURES = dict(dark=dark, white=white, shark=shark, fox=fox, tiger=tiger, dragon=dragon,
                 bat=bat, snake=snake, squid=squid, deer=deer)
# Models that aren't strains: written as their own Java methods (not in the Strain switch).
# name -> (texture name, builder); the palette is looked up by name.
EXTRA_CREATURES = dict(otter=("lumen_otter", otter))

# ---------------------------------------------------------------------------------------------
# UV packing
# ---------------------------------------------------------------------------------------------


def uv_size(c):
    w, h, d = math.ceil(c.w), math.ceil(c.h), math.ceil(c.d)
    return 2 * d + 2 * w, d + h


def pack(parts):
    cubes = [c for p in parts for c in p.cubes if c.share is None]
    for tw, th in ((64, 64), (128, 64), (128, 128)):
        order = sorted(cubes, key=lambda c: -uv_size(c)[1])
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


# ---------------------------------------------------------------------------------------------
# Painting
# ---------------------------------------------------------------------------------------------


def faces(c):
    u, v = c.u, c.v
    w, h, d = math.ceil(c.w), math.ceil(c.h), math.ceil(c.d)
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def mix(a, b, t):
    return tuple(a[i] * (1 - t) + b[i] * t for i in range(3))


FURRY_ROLES = {"head", "torso", "limb", "thigh", "shin", "tail", "ear", "ear_tipped", "fin", "mantle", "hood", "tentacle"}


def marking(strain, role, face, x, y, w, h, rng):
    """Strain patterns: stripes, spots, scales..."""
    if role not in FURRY_ROLES or face in ("top", "bottom") and role not in ("torso", "head"):
        return None
    if strain == "tiger" and role not in ("ear", "fin") and face != "front":
        if (y + (x * 3) // max(1, w)) % 4 == 0:
            return "mark"
    if strain == "tiger" and face == "front" and role in ("limb", "thigh", "shin", "tail") and y % 4 == 0:
        return "mark"
    if strain == "deer" and role in ("torso", "thigh") and face in ("back", "left", "right", "top") and y < h * 0.6:
        if rng.random() < 0.10:
            return "mark"
    if strain == "snake" and face == "back" and role in ("torso", "tail", "hood"):
        cx, yy = (w - 1) / 2, y % max(2, w)
        dist = abs(x - cx) + abs(yy - (max(2, w) - 1) / 2)
        if abs(dist - w / 2.5) < 0.8:
            return "mark"
    if strain == "dragon" and (x // 2 + y // 2) % 2 == 0:
        return "scale"
    if strain == "squid" and rng.random() < 0.05:
        return "mark"
    if strain == "otter" and face in ("back", "left", "right", "top") and role in ("torso", "tail", "head", "thigh") \
            and rng.random() < 0.08:
        return "mark"
    return None


def paint_goo(img, rect, pal, rng, strain, role, face, base=None):
    x0, y0, w, h = rect
    base = base or pal["base"]
    for y in range(h):
        for x in range(w):
            t = y / max(1, h - 1)
            col = mix(base, pal["shadow"], 0.3 * t) if base == pal["base"] else base
            n = rng.randint(-5, 5)
            col = [col[i] + n for i in range(3)]
            m = marking(strain, role, face, x, y, w, h, rng) if base == pal["base"] else None
            if m == "mark":
                col = pal["mark"]
            elif m == "scale":
                col = [v - 14 for v in col]
            img.putpixel((x0 + x, y0 + y), (*clamp(col), 255))
    for _ in range(max(1, w * h // 45)):  # glossy latex highlights
        sx, sy = rng.randrange(w), rng.randrange(h)
        img.putpixel((x0 + sx, y0 + sy), (*pal["hi"], 255))


def put(img, rect, x, y, color):
    x0, y0, w, h = rect
    if 0 <= x < w and 0 <= y < h:
        color = clamp(color[:3]) + ((color[3],) if len(color) == 4 else (255,))
        img.putpixel((x0 + x, y0 + y), color)


BELLY_FULL = {"shark", "snake", "dragon", "squid"}


def paint_cube(img, c, pal, rng, strain, eyes_out):
    f = faces(c)
    role = c.role
    if role in ("bone",):
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["bone"])
        return
    if role == "membrane":
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["membrane"])
            x0, y0, w, h = r
            if name in ("front", "back"):
                for x in range(0, w, 3):
                    for y in range(h):
                        put(img, r, x, y, clamp([v - 25 for v in pal["membrane"]]))
        return
    if role == "wing_bone":
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["shadow"])
        return
    if role in ("paw", "hoof"):
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["paw"])
        if role == "paw":
            fr = f["front"]
            for x in range(0, fr[2], 2):
                put(img, fr, x, fr[3] - 1, pal["bone"])
        return
    if role == "fluff":
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["accent"])
        return
    if role == "tail_tip":
        for name, r in f.items():
            paint_goo(img, r, pal, rng, strain, role, name, base=pal["tip"])
        return

    for name, r in f.items():
        paint_goo(img, r, pal, rng, strain, role, name)

    fr = f["front"]
    _, _, w, h = fr
    if role == "torso":
        x1, x2 = (0, w) if strain in BELLY_FULL else (2, w - 2)
        acc = mix(pal["accent"], pal["shadow"], 0.0)
        for y in range(1 if strain not in BELLY_FULL else 0, h):
            for x in range(x1, x2):
                col = mix(acc, pal["shadow"], 0.2 * y / h)
                if strain in ("snake", "dragon") and y % 3 == 2:
                    col = mix(col, pal["shadow"], 0.35)
                put(img, fr, x, y, clamp([col[i] + rng.randint(-4, 4) for i in range(3)]))
    elif role == "tail" and strain in BELLY_FULL:
        for y in range(h):
            for x in range(w):
                put(img, fr, x, y, clamp(mix(pal["accent"], pal["shadow"], 0.15 + (0.25 if y % 3 == 2 else 0))))
    elif role in ("limb",):
        for name in ("front", "back", "left", "right"):
            r = f[name]
            for x in range(r[2]):
                for y in (r[3] - 2, r[3] - 1):
                    put(img, r, x, y, pal["paw"])
        put(img, fr, 0, h - 1, pal["bone"])
        put(img, fr, w - 1, h - 1, pal["bone"])
        paint_goo(img, f["bottom"], pal, rng, strain, role, "bottom", base=pal["paw"])
    elif role in ("ear", "ear_tipped"):
        for y in range(1, h):
            for x in range(1, w - 1):
                put(img, fr, x, y, pal["accent"])
        if role == "ear_tipped":
            for name in ("front", "back", "left", "right"):
                r = f[name]
                for x in range(r[2]):
                    put(img, r, x, 0, pal["mark"])
                    put(img, r, x, 1, pal["mark"])
    elif role == "tentacle":
        for y in range(1, h, 2):
            put(img, fr, w // 2, y, pal["accent"])
    elif role == "hood":
        for y in range(1, h - 1):
            for x in range(2, w - 2):
                put(img, fr, x, y, mix(pal["accent"], pal["base"], 0.3 if (x + y) % 4 else 0.0))
    elif role == "head":
        paint_face(img, fr, pal, strain, eyes_out)
        if strain == "shark":
            paint_goo(img, f["bottom"], pal, rng, strain, role, "bottom", base=pal["accent"])
    elif role.startswith("snout"):
        light = role == "snout_light" or strain in ("shark", "snake")
        if light:
            for name in ("front", "left", "right", "bottom"):
                paint_goo(img, f[name], pal, rng, strain, role, name, base=pal["accent"])
            if strain == "shark":  # shark snouts are only pale underneath
                for name in ("front", "left", "right"):
                    r = f[name]
                    for y in range(max(1, r[3] - 1)):
                        for x in range(r[2]):
                            put(img, r, x, y, pal["base"])
        cx = w // 2
        put(img, fr, cx - 1, 0, pal["nose"])
        put(img, fr, cx, 0, pal["nose"])
        if role == "snout_teeth":
            for x in range(w):
                put(img, fr, x, h - 1, pal["bone"] if x % 2 == 0 else pal["nose"])
            for name in ("left", "right"):
                r = f[name]
                for x in range(r[2]):
                    put(img, r, x, r[3] - 1, pal["bone"] if x % 2 == 0 else pal["nose"])
        elif role == "snout_fangs":
            for x in range(w):
                put(img, fr, x, h - 1, pal["nose"])
            put(img, fr, 1, h - 1, pal["bone"])
            put(img, fr, w - 2, h - 1, pal["bone"])
        else:
            put(img, fr, cx - 1, h - 1, pal["shadow"])
            put(img, fr, cx, h - 1, pal["shadow"])


def paint_face(img, fr, pal, strain, eyes_out):
    x0, y0, w, h = fr
    row = 3 if h >= 8 else 2
    if strain == "squid":
        row = 4
    if strain == "snake":
        eye_px = [(1, row), (1, row + 1), (w - 2, row), (w - 2, row + 1)]
    elif strain == "bat":
        eye_px = [(1, row), (2, row), (w - 3, row), (w - 2, row), (1, row + 1), (w - 2, row + 1)]
    else:
        eye_px = [(1, row), (2, row), (w - 3, row), (w - 2, row)]
    if strain in ("dark", "tiger", "shark", "dragon", "snake", "bat"):
        put(img, fr, 1, row - 1, pal["shadow"])
        put(img, fr, w - 2, row - 1, pal["shadow"])
    for (x, y) in eye_px:
        put(img, fr, x, y, pal["eye"])
        eyes_out.append((x0 + x, y0 + y))
    # pupils
    if strain in ("white", "fox", "tiger", "dragon"):
        put(img, fr, 2, row, pal["nose"])
        put(img, fr, w - 3, row, pal["nose"])
        eyes_out.remove((x0 + 2, y0 + row))
        eyes_out.remove((x0 + w - 3, y0 + row))
    if strain == "squid":  # beak
        put(img, fr, w // 2 - 1, h - 2, pal["nose"])
        put(img, fr, w // 2, h - 2, pal["nose"])
    if strain in ("tiger",):  # cheek marks
        for y in (row + 2, row + 4):
            put(img, fr, 0, y, pal["mark"])
            put(img, fr, w - 1, y, pal["mark"])


def paint_creature(strain, parts, size):
    pal = PALETTES[strain]
    rng = random.Random(sum(map(ord, strain)) * 31)
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    eyes = []
    for p in parts:
        for c in p.cubes:
            if c.share is None:
                paint_cube(img, c, pal, rng, strain, eyes)
    glow = Image.new("RGBA", size, (0, 0, 0, 0))
    for (x, y) in eyes:
        glow.putpixel((x, y), img.getpixel((x, y)))
    if strain == "otter":  # bioluminescent spots and tail tip
        mark = (*pal["mark"], 255)
        for y in range(size[1]):
            for x in range(size[0]):
                if img.getpixel((x, y)) == mark:
                    glow.putpixel((x, y), mark)
    return img, glow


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


def write_java(blocks):
    cases = "\n".join(f"            case {s.upper()} -> {s}();" for s in CREATURES)
    src = f"""package com.latexoutbreak.client.model;

import com.latexoutbreak.infection.Strain;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * GENERATED by tools/gen_assets.py: do not edit by hand. Change the creature shapes in that script and re-run it.
 */
@SuppressWarnings("unused")
public final class BeastModels {{
    public static LayerDefinition create(Strain strain) {{
        return switch (strain) {{
{cases}
            case NONE -> throw new IllegalArgumentException("no model for NONE");
        }};
    }}

{chr(10).join(blocks)}

    private BeastModels() {{ }}
}}
"""
    os.makedirs(os.path.dirname(JAVA_OUT), exist_ok=True)
    with open(JAVA_OUT, "w") as fh:
        fh.write(src)


# ---------------------------------------------------------------------------------------------
# Items, blocks, icon
# ---------------------------------------------------------------------------------------------

SPRITES = {
    "bottle": [
        "................", "......kkkk......", "......kwwk......", ".......kk.......",
        "......kggk......", ".....kg..gk.....", "....kg....gk....", "...kgLLLLLLgk...",
        "...kLLLLhLLLk...", "...kLLLLLhLLk...", "...kLLLLLLLLk...", "...kLLLLLLLLk...",
        "....kLLLLLLk....", ".....kkkkkk.....", "................", "................"],
    "blob": [
        "................", "................", "................", "......bbbb......",
        "....bbbbbbbb....", "...bbhhbbbbbb...", "..bbbhbbbbbbbb..", "..bbbbbbbbbbbb..",
        ".bbbbbbbbbbbbbb.", ".bbbbbbbbbbbsbb.", "..bbbbbbbbbssb..", "...bbbbbbbsbb...",
        ".....bbb..bb....", "......b.........", "................", "................"],
    "tooth": [
        "................", "................", "....kkkkkkkk....", "....kwwwwwwk....",
        ".....kwwwwk.....", ".....kwwwwk.....", ".....kwwwsk.....", "......kwwk......",
        "......kwsk......", "......kwwk......", ".......kk.......", ".......kk.......",
        "................", "................", "................", "................"],
    "claw": [
        "................", "................", "..........kk....", ".........kwwk...",
        "........kwwwk...", ".......kwwwk....", "......kwwwk.....", ".....kwwwsk.....",
        "....kwwwsk......", "...kwwssk.......", "..kwwsk.........", "..kssk..........",
        "..kkk...........", "................", "................", "................"],
    "scale": [
        "................", "................", "......kkkk......", ".....kbbbbk.....",
        "....kbhhbbbk....", "...kbhbbbbbbk...", "...kbbbbbbbbk...", "...kbbbbbbbbk...",
        "...kbbbbbbbsk...", "....kbbbbbsk....", ".....kbbbsk.....", "......kbsk......",
        ".......kk.......", "................", "................", "................"],
    "tuft": [
        "................", "................", "........ww......", ".......wwww.....",
        "......bbbwww....", ".....bbbbbw.....", "....bbhbbbb.....", "...bbhbbbbb.....",
        "...bbbbbbb......", "..bbbbbbbb......", "..bbbbbbs.......", "..bbbbss........",
        "...bss..........", "................", "................", "................"],
    "membrane": [
        "................", "................", "..k.....k.....k.", "..kb...kbb...kb.",
        "..kbb.kbbbb.kbb.", "..kbbbbbsbbbbbb.", "..kbbbbbsbbbbbb.", "..kbbbbbsbbbbb..",
        "..kbbbbbsbbbbb..", "..kbbbbsbbbbb...", "..kbbbbsbbbb....", "..kbbbsbbb......",
        "..kbbsbb........", "..kbb...........", "................", "................"],
    "antler": [
        "................", "..k.......k.....", "..k...k...k...k.", "..kk..k...kk..k.",
        "...k.kk....k.kk.", "...kkk.....kkk..", "....k........k..", "....kk......kk..",
        ".....k.....k....", ".....kk...kk....", "......k...k.....", "......kkkkk.....",
        ".......kkk......", "................", "................", "................"],
}


def sprite(name, pattern, palette):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(SPRITES[pattern]):
        for x, ch in enumerate(row):
            if ch in palette:
                img.putpixel((x, y), palette[ch])
    save(img, "item", name)


def rgba(c, a=255):
    return (*c, a)


def items():
    k = (40, 40, 52, 255)
    sprite("antiserum", "bottle", {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                                   "L": (90, 220, 190, 255), "h": (200, 255, 240, 255)})
    sprite("purified_antiserum", "bottle", {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                                            "L": (255, 220, 110, 255), "h": (255, 255, 230, 255)})

    def goo(strain):
        p = PALETTES[strain]
        return {"b": rgba(p["base"]), "h": rgba(p["hi"]), "s": rgba(p["shadow"]), "k": rgba(p["shadow"]),
                "w": rgba(p["tip"])}

    sprite("dark_goo", "blob", goo("dark"))
    sprite("white_goo", "blob", goo("white"))
    sprite("shark_tooth", "tooth", {"k": (70, 70, 80, 255), "w": (245, 243, 230, 255), "s": (200, 196, 180, 255)})
    sprite("fox_tail_tuft", "tuft", goo("fox"))
    sprite("tiger_claw", "claw", {"k": (60, 50, 50, 255), "w": (246, 240, 226, 255), "s": (200, 190, 170, 255)})
    sprite("dragon_scale", "scale", goo("dragon"))
    sprite("bat_wing_membrane", "membrane", {"k": rgba(PALETTES["bat"]["shadow"]), "b": rgba(PALETTES["bat"]["membrane"]),
                                             "s": rgba(PALETTES["bat"]["shadow"])})
    sprite("snake_fang", "tooth", {"k": (50, 80, 40, 255), "w": (248, 246, 236, 255), "s": (150, 220, 110, 255)})
    sprite("goo_ink_sac", "blob", goo("squid"))
    sprite("deer_antler", "antler", {"k": rgba(PALETTES["deer"]["bone"])})
    sprite("goo_spit", "blob", {"b": (110, 200, 150, 255), "h": (210, 255, 230, 255), "s": (40, 110, 70, 255)})


def puddle(strain):
    pal = PALETTES[strain]
    rng = random.Random(99 + len(strain))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            n = rng.randint(-8, 8)
            img.putpixel((x, y), (*clamp([pal["base"][i] + n for i in range(3)]), 225))
    for _ in range(6):
        x, y = rng.randrange(15), rng.randrange(15)
        img.putpixel((x, y), (*pal["hi"], 240))
        img.putpixel((x + 1, y), (*pal["hi"], 200))
    return img



CRYSTAL_COLORS = {
    "dark": dict(edge=(18, 12, 30), body=(58, 38, 104), light=(140, 100, 226), core=(214, 186, 255)),
    "white": dict(edge=(132, 150, 162), body=(214, 226, 234), light=(250, 252, 255), core=(150, 255, 214)),
}


def crystal(strain, age):
    """A cross-model crystal cluster texture: three shards that grow taller with age."""
    col = CRYSTAL_COLORS[strain]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    full = (5, 8, 11, 15)[age]
    for cx, w, ratio in ((3.5, 3, 0.65), (8, 4, 1.0), (12.5, 3, 0.55)):
        h = max(3, round(full * ratio))
        for y in range(16 - h, 16):
            t = (y - (16 - h)) / max(1, h - 1)          # 0 at the tip, 1 at the base
            half = max(0.5, min(w / 2, (t * h) / 2.2))  # pointed tip
            x0, x1 = math.floor(cx - half), math.ceil(cx + half) - 1
            for x in range(x0, x1 + 1):
                if not 0 <= x < 16:
                    continue
                if x in (x0, x1) or y == 16 - h:
                    c = col["edge"]
                else:
                    u = (x - x0) / max(1, x1 - x0)
                    c = mix(col["body"], col["light"], u)
                    if x == x1 - 1 and t < 0.85:
                        c = col["core"]
                img.putpixel((x, y), (*clamp(c), 255))
    return img


def write_json(rel, data):
    import json
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


FACING_ROT = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
              "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}


def crystals():
    for strain in CRYSTAL_COLORS:
        name = f"{strain}_goo_crystal"
        variants = {}
        for age in range(4):
            save(crystal(strain, age), "block", f"{name}_{age}")
            write_json(f"models/block/{name}_{age}.json", {
                "parent": "minecraft:block/cross", "textures": {"cross": f"latexoutbreak:block/{name}_{age}"},
                "render_type": "minecraft:cutout"})
            for facing, rot in FACING_ROT.items():
                variants[f"age={age},facing={facing}"] = {"model": f"latexoutbreak:block/{name}_{age}", **rot}
        write_json(f"blockstates/{name}.json", {"variants": variants})
        write_json(f"models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": f"latexoutbreak:block/{name}_3"}})


def save(img, folder, name):
    path = os.path.join(TEX, folder, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def main():
    blocks = []
    for strain, build in CREATURES.items():
        parts = build()
        size = pack(parts)
        tex, glow = paint_creature(strain, parts, size)
        save(tex, "entity", strain)
        save(glow, "entity", strain + "_eyes")
        blocks.append(java_creature(strain, parts, size))
    for name, (texture, build) in EXTRA_CREATURES.items():
        parts = build()
        size = pack(parts)
        tex, glow = paint_creature(name, parts, size)
        save(tex, "entity", texture)
        save(glow, "entity", texture + "_eyes")
        blocks.append(java_creature(name, parts, size))
    write_java(blocks)

    items()
    save(puddle("dark"), "block", "dark_goo_puddle")
    save(puddle("white"), "block", "white_goo_puddle")
    crystals()

    # Mod icon: the dark wolf's face, scaled up
    parts = dark()
    pack(parts)
    tex, _ = paint_creature("dark", parts, (64, 64))
    head = parts[0].cubes[0]
    fx, fy, w, h = faces(head)["front"]
    tex.crop((fx, fy, fx + w, fy + h)).resize((128, 128), Image.NEAREST).save(os.path.join(ASSETS, "icon.png"))
    print("generated", len(CREATURES), "creatures")


if __name__ == "__main__":
    main()
