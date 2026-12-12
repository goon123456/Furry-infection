#!/usr/bin/env python3
"""Builds the GeckoLib models, animations and textures for the lab equipment.

    python3 tools/gen_lab.py

Writes, under src/main/resources/assets/latexoutbreak/:
  geo/<kind>/<name>.geo.json                 bone and cube geometry
  animations/<kind>/<name>.animation.json    keyframe animations
  textures/<kind>/<name>.png (+ _glowmask)   box-UV textures painted per material

Every cube names a material (shell, glass, glow, ...). Textures are packed automatically and painted at DENSITY
pixels per model unit, so the geometry can be changed freely and the script re-run. The style is a clean sci-fi lab:
white bevelled shells, graphite trim, teal light strips and hazard markings. Requires Pillow.
"""
import json
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "latexoutbreak")
DENSITY = 2        # texture pixels per model unit (1/16 block); 2 gives crisp bevels, seams and screen detail

# ---- materials ----------------------------------------------------------------------------------
# name -> (base RGBA, style)
MATERIALS = {
    "shell":       ((234, 237, 241, 255), "shell"),
    "shell_seam":  ((234, 237, 241, 255), "seam"),
    "shell_grey":  ((184, 191, 200, 255), "shell"),
    "trim":        ((58, 63, 72, 255), "shell"),
    "trim_light":  ((100, 107, 118, 255), "shell"),
    "steel":       ((165, 172, 182, 255), "brushed"),
    "chrome":      ((205, 212, 222, 255), "chrome"),
    "pipe":        ((150, 158, 168, 255), "pipe"),
    "teal":        ((36, 166, 176, 255), "shell"),
    "hazard":      ((236, 188, 40, 255), "hazard"),
    "vent":        ((62, 67, 76, 255), "vent"),
    "grate":       ((84, 90, 100, 255), "grate"),
    "pad":         ((150, 162, 176, 255), "pad"),
    "rubber":      ((40, 42, 48, 255), "rubber"),
    "glass":       ((190, 232, 248, 52), "glass"),
    "glass_marked": ((200, 236, 250, 70), "glass_marked"),
    "glass_tint":  ((60, 112, 132, 150), "glass"),
    "frost":       ((222, 242, 255, 34), "frost"),
    "liquid":      ((244, 244, 244, 228), "liquid"),
    "coolant":     ((80, 220, 238, 205), "coolant"),
    "glow_teal":   ((110, 250, 236, 255), "glow"),
    "glow_white":  ((226, 250, 255, 255), "glow"),
    "glow_green":  ((120, 255, 150, 255), "glow"),
    "glow_red":    ((255, 74, 66, 255), "glow"),
    "glow_amber":  ((255, 192, 64, 255), "glow"),
    "screen":      ((12, 30, 34, 255), "screen"),
    "label":       ((242, 244, 246, 255), "label"),
    "fletch":      ((222, 56, 64, 255), "shell"),
}

LIGHT = {"up": 1.03, "down": 0.9, "north": 1.0, "south": 0.97, "east": 0.97, "west": 1.0}


class Cube:
    def __init__(self, origin, size, mat, pivot=None, rotation=None, inflate=None):
        self.origin, self.size, self.mat = origin, size, mat
        self.pivot, self.rotation, self.inflate = pivot, rotation, inflate
        self.uv = None


class Bone:
    def __init__(self, name, parent=None, pivot=(0, 0, 0), rotation=None):
        self.name, self.parent, self.pivot, self.rotation = name, parent, pivot, rotation
        self.cubes = []

    def cube(self, origin, size, mat, pivot=None, rotation=None, inflate=None):
        assert all(float(s).is_integer() and s > 0 for s in size), (self.name, size)
        self.cubes.append(Cube(origin, tuple(int(s) for s in size), mat, pivot, rotation, inflate))
        return self

    # -- shape helpers --------------------------------------------------------------------------

    def rounded(self, origin, size, mat, axis="y", r=1):
        """A box whose edges along `axis` are rounded off in r one-unit steps."""
        x, y, z = origin
        w, h, d = size
        for k in range(r + 1):
            a, b = r - k, k          # inset on the two cross axes
            if axis == "y":
                if w - 2 * a > 0 and d - 2 * b > 0:
                    self.cube((x + a, y, z + b), (w - 2 * a, h, d - 2 * b), mat)
            elif axis == "z":
                if w - 2 * a > 0 and h - 2 * b > 0:
                    self.cube((x + a, y + b, z), (w - 2 * a, h - 2 * b, d), mat)
            else:
                if d - 2 * a > 0 and h - 2 * b > 0:
                    self.cube((x, y + b, z + a), (w, h - 2 * b, d - 2 * a), mat)
        return self

    def cylinder(self, start, diameter, length, mat, axis="y", inflate=None):
        """A round bar from `start` (centre of its first end) along `axis`: overlapping boxes approximating a circle."""
        d = diameter
        if d <= 3:
            profile = [(d, d)]
        elif d <= 5:
            profile = [(d, d - 2), (d - 2, d)]
        else:
            s = max(1, round(d * 0.3))
            profile = [(d, d - 2 * s), (d - 2, d - 2), (d - 2 * s, d)]
        cx, cy, cz = start
        for a, b in profile:
            if axis == "y":
                self.cube((cx - a / 2, cy, cz - b / 2), (a, length, b), mat, inflate=inflate)
            elif axis == "z":
                self.cube((cx - a / 2, cy - b / 2, cz), (a, b, length), mat, inflate=inflate)
            else:
                self.cube((cx, cy - b / 2, cz - a / 2), (length, b, a), mat, inflate=inflate)
        return self


class Model:
    def __init__(self, name, kind, bounds=(4, 4, 1.5)):
        self.name, self.kind, self.bounds = name, kind, bounds
        self.bones = []
        self.animations = {}

    def bone(self, name, parent="root", pivot=(0, 0, 0), rotation=None):
        b = Bone(name, parent if name != "root" else None, pivot, rotation)
        self.bones.append(b)
        return b

    def anim(self, name, length=None, loop=False, bones=None):
        a = {"bones": bones or {}}
        if loop is True:
            a["loop"] = True
        elif loop:
            a["loop"] = loop
        if length is not None:
            a["animation_length"] = length
        self.animations[name] = a


# ---- texture packing ----------------------------------------------------------------------------

def footprint(c):
    w, h, d = c.size
    return max(1, 2 * d + 2 * w), max(1, d + h)


def pack(model):
    """Shelf-pack every cube's box-UV strip. Works in model units; the image is DENSITY times larger."""
    cubes = sorted((c for b in model.bones for c in b.cubes), key=lambda c: (-footprint(c)[1], -footprint(c)[0]))
    for tw in (32, 64, 128, 256, 512):
        x = y = row = 0
        ok = True
        for c in cubes:
            fw, fh = footprint(c)
            if fw > tw:
                ok = False
                break
            if x + fw > tw:
                x, y, row = 0, y + row, 0
            c.uv = (x, y)
            x += fw
            row = max(row, fh)
        th = y + row
        if ok and th <= tw:
            th = 1 << max(0, (th - 1)).bit_length()
            return tw, max(th, 16)
    raise ValueError("model too big to pack: " + model.name)


# ---- texture painting ---------------------------------------------------------------------------

def clamp(v):
    return max(0, min(255, int(round(v))))


def shade(rgba, k, a=None):
    r, g, b, al = rgba
    return clamp(r * k), clamp(g * k), clamp(b * k), clamp(al if a is None else a)


def bevel(x, y, w, h, t=1):
    """Light from the top-left: highlight the top/left rim, darken the bottom/right rim."""
    if y >= h - t or x >= w - t:
        return 0.8
    if y < t or x < t:
        return 1.09
    return 1.0


class Painter:
    def __init__(self, img, glow, seed):
        self.img, self.glow = img, glow
        self.rng = random.Random(seed)

    def put(self, x, y, px, glowing=False):
        self.img.putpixel((x, y), px)
        if glowing:
            self.glow.putpixel((x, y), px)

    def face(self, x0, y0, w, h, mat, face):
        if w <= 0 or h <= 0:
            return
        base, style = MATERIALS[mat]
        light = LIGHT[face]
        rng = self.rng
        D = DENSITY
        big = w >= 12 * D and h >= 12 * D
        for y in range(h):
            grad = 1.025 - 0.05 * (y / max(1, h - 1))           # slightly lighter at the top of each face
            for x in range(w):
                n = rng.uniform(-1, 1)
                bv = bevel(x, y, w, h)
                glowing = False
                a = None
                if style == "shell":
                    k = light * grad * bv * (1 + 0.012 * n)
                elif style == "seam":
                    k = light * grad * bv * (1 + 0.012 * n)
                    if big and 2 < x < w - 3 and 2 < y < h - 3:
                        step = 8 * D
                        sx, sy = x % step, y % step
                        if sx == 0 or sy == 0:
                            k *= 0.74                                 # panel seam
                        elif sx == 1 or sy == 1:
                            k *= 1.05                                 # its lit edge
                        elif sx in (3, 4) and sy in (3, 4) and x + 6 < w and y + 6 < h:
                            k *= 0.7 if (sx, sy) == (4, 4) else 0.85  # screw head
                elif style == "brushed":
                    k = light * bv * (0.96 + 0.08 * ((y * 7919) % 13) / 13) * (1 + 0.02 * n)
                elif style == "chrome":
                    t = y / max(1, h - 1)
                    k = light * bv * (1.18 if 0.2 < t < 0.38 else (0.82 if 0.62 < t < 0.78 else 1.0)) * (1 + 0.015 * n)
                elif style == "pipe":
                    pos = x if w >= h else y
                    ring = max(w, h) > 8 * D and pos % (8 * D) in (0, 1)
                    k = light * bv * (0.78 if ring else 1.0) * (1 + 0.03 * n)
                elif style == "hazard":
                    stripe = ((x + y) // (2 * D)) % 2 == 0
                    col = base if stripe else (34, 34, 38, 255)
                    self.put(x0 + x, y0 + y, shade(col, light * bv * (1 + 0.02 * n)))
                    continue
                elif style == "vent":
                    if 1 <= x < w - 1 and 1 <= y < h - 1:
                        k = light * (0.45 if (y - 1) % 3 < 2 else 1.25) * (1 + 0.03 * n)
                    else:
                        k = light * bv * 1.1
                elif style == "grate":
                    hole = x % 3 != 0 and y % 3 != 0
                    k = light * (0.45 if hole else 1.15) * (1 + 0.03 * n)
                elif style == "pad":
                    cell = 6
                    u, v = (x + y) % cell, (x - y) % cell
                    seam = u == 0 or v == 0
                    k = light * bv * (0.8 if seam else (1.06 if 1 < u < cell - 1 and 1 < v < cell - 1 else 0.96)) * (1 + 0.02 * n)
                elif style == "rubber":
                    k = light * (0.85 if bv < 1 else 1.0) * (1 + 0.07 * n)
                elif style in ("glass", "glass_marked"):
                    rim = x == 0 or y == 0 or x == w - 1 or y == h - 1
                    diag = (x - y + w) % max(6, w // 2) in (1, 2, 4)
                    a = base[3] + (80 if rim else 0) + (40 if diag else 0) + 20 * (y / max(1, h))
                    k = (1.18 if diag else 1.0) * (1.1 if rim else 1.0)
                    if style == "glass_marked" and w > h and x % (2 * D) == 0 and y < h // 2:
                        self.put(x0 + x, y0 + y, (40, 70, 80, 210))   # graduation ticks
                        continue
                elif style == "frost":
                    edge = min(x, y, w - 1 - x, h - 1 - y)
                    a = base[3] + max(0, 60 - 15 * edge) + (45 if rng.random() < 0.1 else 0) + 12 * n
                    k = 1.06 if rng.random() < 0.2 else 1.0
                elif style == "liquid":
                    hi = x in (1, 2) and 0 < y < h - 1
                    k = 1.15 if hi or rng.random() < 0.03 else (0.88 if bv < 1 else 1.0)
                elif style == "coolant":
                    k = 1.25 if rng.random() < 0.05 else (0.85 if bv < 1 else 1.0)
                    glowing = True
                elif style == "glow":
                    edge = min(x, y, w - 1 - x, h - 1 - y)
                    k = 0.82 if edge == 0 and w > 2 and h > 2 else (1.08 if edge >= 2 else 1.0)
                    glowing = True
                elif style == "screen":
                    self.screen_pixel(x0, y0, x, y, w, h)
                    continue
                elif style == "label":
                    k = light * bv
                    if y < max(1, h // 4):
                        self.put(x0 + x, y0 + y, shade((36, 166, 176, 255), light * bv))
                        continue
                    if 2 <= x < w - 2 and y > h // 4 + 1 and (y - h // 4) % 3 == 0 and (x * 31 + y * 7) % 9 > 2:
                        self.put(x0 + x, y0 + y, (70, 76, 86, 255))   # printed text
                        continue
                else:
                    k = light
                self.put(x0 + x, y0 + y, shade(base, k, a), glowing)

    def screen_pixel(self, x0, y0, x, y, w, h):
        """A dark display with a bezel, glowing text lines and a little bar graph."""
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            self.put(x0 + x, y0 + y, (44, 50, 58, 255))
            return
        bg = (10, 26 + (y % 2) * 4, 30, 255)
        ix, iy, iw, ih = x - 1, y - 1, w - 2, h - 2
        lit = None
        if iw >= 6 and ih >= 4:
            graph = max(3, iw // 3)
            if ix >= iw - graph:                                       # bar graph on the right
                col = (ix - (iw - graph)) // 2
                level = (col * 37 + 11) % max(2, ih - 1) + 1
                if ix % 2 == 0 and iy >= ih - level:
                    lit = (110, 250, 236, 255) if level < ih - 1 else (255, 192, 64, 255)
            elif iy % 3 == 1 and ix >= 1 and (ix * 13 + iy * 5) % 7 > 1:
                lit = (120, 255, 150, 255) if iy < 3 else (110, 250, 236, 255)
        elif (ix + iy) % 3 == 0:
            lit = (110, 250, 236, 255)
        if lit:
            self.put(x0 + x, y0 + y, lit, True)
        else:
            self.put(x0 + x, y0 + y, bg)


def paint(model, tw, th, seed):
    D = DENSITY
    img = Image.new("RGBA", (tw * D, th * D), (0, 0, 0, 0))
    glow = Image.new("RGBA", (tw * D, th * D), (0, 0, 0, 0))
    p = Painter(img, glow, seed)
    for b in model.bones:
        for c in b.cubes:
            u, v = c.uv
            w, h, d = c.size
            faces = [
                ("up", u + d, v, w, d), ("down", u + d + w, v, w, d),
                ("east", u, v + d, d, h), ("north", u + d, v + d, w, h),
                ("west", u + d + w, v + d, d, h), ("south", u + 2 * d + w, v + d, w, h),
            ]
            for face, x, y, fw, fh in faces:
                p.face(x * D, y * D, fw * D, fh * D, c.mat, face)
    return img, glow


# ---- writing ------------------------------------------------------------------------------------

def num(v):
    v = round(float(v), 4)
    return int(v) if v.is_integer() else v


def write(model):
    tw, th = pack(model)
    bones = []
    for b in model.bones:
        jb = {"name": b.name, "pivot": [num(p) for p in b.pivot]}
        if b.parent:
            jb["parent"] = b.parent
        if b.rotation:
            jb["rotation"] = [num(r) for r in b.rotation]
        if b.cubes:
            cubes = []
            for c in b.cubes:
                jc = {"origin": [num(o) for o in c.origin], "size": list(c.size), "uv": list(c.uv)}
                if c.rotation:
                    jc["pivot"] = [num(p) for p in c.pivot]
                    jc["rotation"] = [num(r) for r in c.rotation]
                if c.inflate:
                    jc["inflate"] = num(c.inflate)
                cubes.append(jc)
            jb["cubes"] = cubes
        bones.append(jb)
    bw, bh, by = model.bounds
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + model.name, "texture_width": tw, "texture_height": th,
                        "visible_bounds_width": bw, "visible_bounds_height": bh, "visible_bounds_offset": [0, by, 0]},
        "bones": bones}]}
    for sub, data in (("geo", geo), ("animations", {"format_version": "1.8.0", "animations": model.animations})):
        ext = ".geo.json" if sub == "geo" else ".animation.json"
        path = os.path.join(ASSETS, sub, model.kind, model.name + ext)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as fh:
            json.dump(data, fh, indent=1)
    img, glow = paint(model, tw, th, sum(map(ord, model.name)))
    tdir = os.path.join(ASSETS, "textures", model.kind)
    os.makedirs(tdir, exist_ok=True)
    img.save(os.path.join(tdir, model.name + ".png"))
    gpath = os.path.join(tdir, model.name + "_glowmask.png")
    if glow.getbbox():
        glow.save(gpath)
    elif os.path.exists(gpath):
        os.remove(gpath)
    print(f"{model.kind}/{model.name}: {sum(len(b.cubes) for b in model.bones)} cubes, "
          f"{tw * DENSITY}x{th * DENSITY} texture")


def kf(**frames):
    """kf(t0=[...], t0_6=[...]) -> {"0.0": [...], "0.6": [...]} ; values may be (vector, easing)."""
    out = {}
    for k, v in frames.items():
        t = k[1:].replace("_", ".")
        if "." not in t:
            t += ".0"
        out[t] = {"vector": v[0], "easing": v[1]} if isinstance(v, tuple) else v
    return out


def keys(pairs, easing=None):
    """keys([(0, [..]), (0.5, [..])]) with an optional easing on every key after the first."""
    out = {}
    for i, (t, v) in enumerate(pairs):
        out[str(round(float(t), 3))] = {"vector": v, "easing": easing} if easing and i else v
    return out


# ---- models -------------------------------------------------------------------------------------

# The pod's telescoping glass: four panels, each one layer further in, that slide up into the top housing.
POD_GLASS = [(4, 8), (12, 9), (21, 8), (29, 9)]     # (bottom y, height)
POD_HOUSING_Y = 38


def cryo_chamber():
    """A 2x2x3 cryo pod centred on its footprint. The glass front faces -z."""
    m = Model("cryo_chamber", "block", bounds=(3.5, 3.5, 1.5))
    m.bone("root")

    base = m.bone("base")
    base.cube((-16, 0, -16), (32, 2, 32), "trim")
    base.cube((-15, 2, -15), (30, 2, 30), "shell_grey")
    base.cube((-12, 2, -16), (24, 2, 1), "hazard")                     # front step edge
    base.cube((-13, 0.5, -16.5), (26, 1, 1), "glow_teal")             # light strip along the floor
    base.cylinder((0, 4, -1.5), 24, 1, "glow_teal")                    # glowing ring around the floor disc
    base.cylinder((0, 4, -1.5), 22, 2, "grate")                        # floor disc
    base.cube((-3, 5.5, -12), (6, 1, 2), "hazard")                     # "stand here" marker
    for x in (-16.5, 15.5):                                            # side kick plates
        base.cube((x, 0, -12), (1, 3, 24), "trim_light")

    frame = m.bone("frame")
    # back wall with a padded interior and a restraint bar
    frame.cube((-16, 4, 10), (32, 34, 6), "shell_seam")
    frame.rounded((-10, 7, 9), (20, 28, 1), "pad", axis="z", r=2)
    frame.cube((-9, 22, 7), (18, 2, 2), "chrome")
    frame.cube((-10, 21, 7.5), (2, 4, 2), "trim")
    frame.cube((8, 21, 7.5), (2, 4, 2), "trim")
    frame.cube((-2, 30, 8), (4, 2, 1), "glow_teal")                    # head-rest light
    # side walls, three units thick, each with a window
    for wx, inner in ((-16, -13), (13, 12)):
        outer = wx - 0.5 if wx < 0 else wx + 2.5
        rim = wx + 3 if wx < 0 else wx - 1
        frame.cube((wx, 4, 4), (3, 34, 6), "shell_seam")               # rear part
        frame.cube((wx, 4, -10), (3, 34, 2), "shell")                  # front post
        frame.cube((wx, 4, -8), (3, 6, 12), "shell")                   # below the window
        frame.cube((wx, 32, -8), (3, 6, 12), "shell")                  # above the window
        frame.cube((wx + 1, 10, -8), (1, 22, 12), "glass")             # window
        frame.cube((rim, 10, -8.5), (1, 22, 1), "trim")                # window frame strips
        frame.cube((rim, 10, 3.5), (1, 22, 1), "trim")
        frame.cube((inner, 8, 5), (1, 26, 1), "glow_teal")             # inner light strip
        frame.cube((outer, 12, 5.5), (1, 18, 2), "teal")               # outer accent
    # front pillars, rounded, with light strips and glass rails
    for px in (-16, 12):
        frame.rounded((px, 4, -16), (4, 34, 6), "trim", axis="y", r=1)
        frame.cube((px + 1.5, 7, -16.5), (1, 28, 1), "glow_teal")
        frame.cube((px + (3.5 if px < 0 else -0.5), 4, -16), (1, 34, 5), "chrome")
    frame.cube((-11, 37, -11), (22, 1, 20), "glow_white")              # interior ceiling light
    for x in (-11, 9):                                                 # coolant lines down the back
        frame.cylinder((x + 1, 5, 16.5), 2, 39, "pipe")
        frame.cube((x, 8, 16), (2, 2, 1), "trim")
        frame.cube((x, 30, 16), (2, 2, 1), "trim")
    frame.cube((-6, 8, 16), (12, 10, 1), "trim_light")                 # rear service hatch
    frame.cube((-5, 9, 16.5), (10, 8, 1), "vent")

    top = m.bone("top")
    top.cube((-16, POD_HOUSING_Y, -16), (32, 8, 32), "shell_seam")
    top.cube((-16, 46, -16), (32, 2, 32), "shell_grey")
    top.cube((-13, 39, -17), (26, 6, 1), "trim")                       # front fascia
    top.cube((-12, POD_HOUSING_Y, -16.5), (24, 1, 1), "glow_teal")     # light under the fascia
    top.cube((-16.5, 40, -8), (1, 4, 14), "vent")                      # side vents
    top.cube((15.5, 40, -8), (1, 4, 14), "vent")
    top.cube((-16, 44, -16.5), (32, 1, 1), "hazard")
    for x in (-10, 10):                                                # coolant tanks on the roof
        top.cylinder((x, 48, 9), 7, 1, "trim")
        top.cylinder((x, 49, 9), 6, 3, "glass")
        top.cylinder((x, 52, 9), 7, 1, "chrome")
    top.cube((-7, 48, -12), (14, 1, 14), "trim")                       # fan housing
    top.cube((-6, 48.5, -11), (12, 1, 12), "vent")
    screen = m.bone("screen", parent="top", pivot=(-2, 42, -17))
    screen.cube((-8, 40, -17.5), (12, 4, 1), "screen")
    lights = m.bone("lights", parent="top")
    lights.cube((6, 42, -17.5), (1, 1, 1), "glow_green")
    lights.cube((8, 42, -17.5), (1, 1, 1), "glow_amber")
    lights.cube((10, 42, -17.5), (1, 1, 1), "glow_teal")
    blink = m.bone("blink", parent="top", pivot=(9.5, 40.5, -17))
    blink.cube((8, 40, -17.5), (3, 1, 1), "glow_red")
    coolant = m.bone("coolant", parent="top", pivot=(0, 49, 9))
    for x in (-10, 10):
        coolant.cylinder((x, 49, 9), 4, 2, "coolant")
    fan = m.bone("fan", parent="top", pivot=(0, 49.5, -5))
    fan.cube((-5, 49.5, -5.5), (10, 1, 1), "chrome")
    fan.cube((-0.5, 49.5, -10), (1, 1, 10), "chrome")
    fan.cylinder((0, 49.5, -5), 3, 1, "trim")

    # telescoping glass door
    for i, (y, h) in enumerate(POD_GLASS):
        z = -15.5 + i
        g = m.bone(f"glass{i}", pivot=(0, y, z))
        g.cube((-12, y, z), (24, h, 1), "glass")
        g.cube((-12, y, z - 0.25), (24, 1, 1), "chrome")               # bottom rim
        if i == 0:
            g.cube((-4, y + 2, z - 1), (8, 1, 1), "chrome")            # handle
            g.cube((-4, y + 1, z - 1), (1, 1, 1), "chrome")
            g.cube((3, y + 1, z - 1), (1, 1, 1), "chrome")
    frost = m.bone("frost")
    frost.cube((-12, 4, -11.5), (24, 34, 1), "frost")
    frost.cube((-13.5, 10, -8), (1, 22, 12), "frost")
    frost.cube((12.5, 10, -8), (1, 22, 12), "frost")

    rise = [POD_HOUSING_Y - y for (y, _h) in POD_GLASS]

    def door(opening):
        bones = {}
        for i, d in enumerate(rise):
            a, b = ([0, 0, 0], [0, d, 0]) if opening else ([0, d, 0], [0, 0, 0])
            bones[f"glass{i}"] = {"position": keys([(0, a), (1.2, b)], "easeInOutSine")}
        return bones
    m.anim("open", 1.2, "hold_on_last_frame", door(True))
    m.anim("opened", None, True, {f"glass{i}": {"position": [0, d, 0]} for i, d in enumerate(rise)})
    m.anim("close", 1.2, "hold_on_last_frame", door(False))
    m.anim("closed", None, True, {f"glass{i}": {"position": [0, 0, 0]} for i in range(len(rise))})
    m.anim("hum", 3.0, True, {
        "fan": {"rotation": kf(t0=[0, 0, 0], t3=[0, 1080, 0])},
        "coolant": {"position": kf(t0=[0, 0, 0], t1_5=[0, 0.4, 0], t3=[0, 0, 0])},
        "blink": {"scale": kf(t0=[1, 1, 1], t0_4=[1, 1, 1], t0_5=[0, 0, 0], t1_4=[0, 0, 0], t1_5=[1, 1, 1], t3=[1, 1, 1])},
        "screen": {"scale": kf(t0=[1, 1, 1], t2_9=[1, 1, 1], t2_95=[1, 0.9, 1], t3=[1, 1, 1])},
    })
    return m


def centrifuge():
    """A rounded bench-top centrifuge. The control panel faces -z."""
    m = Model("centrifuge", "block", bounds=(1.5, 1.5, 0.5))
    m.bone("root")
    body = m.bone("body")
    for x, z in ((-7, -7), (5, -7), (-7, 5), (5, 5)):
        body.cube((x, 0, z), (2, 1, 2), "rubber")
    body.rounded((-7, 1, -7), (14, 1, 14), "trim", axis="y", r=2)
    body.rounded((-7, 2, -7), (14, 5, 14), "shell", axis="y", r=2)
    body.cube((-7.25, 4.5, -5), (1, 1, 10), "teal")                    # band around the waist
    body.cube((6.25, 4.5, -5), (1, 1, 10), "teal")
    body.cube((-5, 4.5, 6.25), (10, 1, 1), "teal")
    for x in (-7.5, 6.5):
        body.cube((x, 2.5, -3), (1, 2, 6), "vent")
    body.cube((-6, 7, -7), (12, 3, 2), "shell")                        # well walls
    body.cube((-6, 7, 5), (12, 3, 2), "shell")
    body.cube((-7, 7, -6), (2, 3, 12), "shell")
    body.cube((5, 7, -6), (2, 3, 12), "shell")
    body.cylinder((0, 6.5, 0), 10, 1, "trim")                          # well floor
    panel_rot = dict(pivot=(0, 2, -7), rotation=(-22, 0, 0))           # slanted control panel
    body.cube((-5, 2, -8), (10, 5, 1), "trim", **panel_rot)
    body.cube((-4, 3, -8.5), (5, 3, 1), "screen", **panel_rot)
    body.cube((2, 4.5, -8.5), (2, 1, 1), "glow_green", **panel_rot)
    body.cube((2, 3, -8.5), (2, 1, 1), "glow_red", **panel_rot)
    body.cube((-5.5, 7.5, -7.5), (11, 1, 1), "hazard")
    body.cube((-2, 1.5, 6.5), (4, 3, 1), "label")                      # rating plate at the back

    rotor = m.bone("rotor", pivot=(0, 7.5, 0))
    rotor.cylinder((0, 7.5, 0), 4, 2, "chrome")
    rotor.cylinder((0, 9.5, 0), 2, 1, "glow_teal")
    rotor.cube((-4.5, 8, -0.5), (9, 1, 1), "steel")
    rotor.cube((-0.5, 8, -4.5), (1, 1, 9), "steel")
    for dx, dz, rot in ((4, 0, (0, 0, -30)), (-4, 0, (0, 0, 30)), (0, 4, (30, 0, 0)), (0, -4, (-30, 0, 0))):
        piv = (dx, 8, dz)
        rotor.cube((dx - 1, 8, dz - 1), (2, 3, 2), "chrome", pivot=piv, rotation=rot)       # tube holder
        rotor.cube((dx - 0.5, 9, dz - 0.5), (1, 3, 1), "coolant", pivot=piv, rotation=rot)  # sample tube

    lid = m.bone("lid", pivot=(0, 10, 6))
    lid.rounded((-6, 10, -6), (12, 1, 12), "shell", axis="y", r=2)
    lid.rounded((-4.5, 11, -4.5), (9, 1, 9), "shell_grey", axis="y", r=1)
    lid.cylinder((0, 11.2, 0), 6, 1, "glass_tint")
    lid.cube((-2, 10, -7), (4, 1, 1), "chrome")                        # handle
    lid.cube((-3, 10, 5.5), (6, 1, 1), "trim")                         # hinge
    status = m.bone("status")
    status.cube((-6, 9.5, -7.2), (2, 1, 1), "glow_amber")
    status.cube((4, 9.5, -7.2), (2, 1, 1), "glow_teal")

    m.anim("lid_open", 0.4, "hold_on_last_frame", {"lid": {"rotation": kf(t0=[0, 0, 0], t0_4=([-80, 0, 0], "easeOutBack"))}})
    m.anim("lid_opened", None, True, {"lid": {"rotation": [-80, 0, 0]}})
    m.anim("lid_close", 0.4, "hold_on_last_frame", {"lid": {"rotation": kf(t0=[-80, 0, 0], t0_4=([0, 0, 0], "easeInQuad"))}})
    m.anim("lid_closed", None, True, {"lid": {"rotation": [0, 0, 0]}})
    m.anim("spin_up", 1.5, False, {"rotor": {"rotation": kf(t0=[0, 0, 0], t1_5=([0, 900, 0], "easeInQuad"))},
                                   "body": {"position": kf(t0=[0, 0, 0], t1=[0.05, 0, 0], t1_25=[-0.05, 0, 0.05], t1_5=[0, 0, 0])}})
    m.anim("spin", 0.2, True, {"rotor": {"rotation": kf(t0=[0, 0, 0], t0_2=[0, 360, 0])},
                               "body": {"position": kf(t0=[0.08, 0, 0], t0_05=[-0.06, 0, 0.07], t0_1=[0.05, 0, -0.08],
                                                       t0_15=[-0.07, 0, 0.04], t0_2=[0.08, 0, 0])},
                               "status": {"scale": kf(t0=[1, 1, 1], t0_1=[1.3, 1.3, 1.3], t0_2=[1, 1, 1])}})
    m.anim("spin_down", 1.5, False, {"rotor": {"rotation": kf(t0=[0, 0, 0], t1_5=([0, 720, 0], "easeOutQuad"))}})
    m.anim("idle", None, True, {"rotor": {"rotation": [0, 0, 0]}})
    return m


def cage():
    """A rolling capture cage, 20 x 38 units. The door faces -z."""
    m = Model("cage", "entity", bounds=(2, 3, 1.2))
    m.bone("root")
    base = m.bone("base")
    for x, z in ((-8, -8), (8, -8), (-8, 8), (8, 8)):                  # caster wheels
        base.cube((x - 1, 1.5, z - 1), (2, 1, 2), "trim")
        base.cylinder((x - 1, 1.5, z), 3, 2, "rubber", axis="x")
    base.rounded((-10, 2.5, -10), (20, 2, 20), "trim", axis="y", r=1)
    base.cube((-10, 3, -10.5), (20, 1, 1), "hazard")
    base.cube((-10.5, 3, -9), (1, 1, 18), "hazard")
    base.cube((9.5, 3, -9), (1, 1, 18), "hazard")
    base.cube((-9, 4.5, -9), (18, 1, 18), "grate")
    base.cube((-1.5, 3, -12), (3, 1, 2), "chrome")                     # tow ring
    base.cube((-0.5, 3, -12.5), (1, 1, 1), "trim")

    bars = m.bone("bars")
    for x, z in ((-10, -10), (8, -10), (-10, 8), (8, 8)):              # corner posts
        bars.cube((x, 4.5, z), (2, 32, 2), "trim_light")
    for x in (-7, -4, -1, 2, 5):                                       # back bars
        bars.cube((x, 9, 8.5), (1, 27, 1), "chrome")
    for z in (-7, -4, -1, 2, 5):                                       # side bars
        bars.cube((-9.5, 9, z), (1, 27, 1), "chrome")
        bars.cube((8.5, 9, z), (1, 27, 1), "chrome")
    bars.cube((-8, 5, 8.5), (16, 4, 1), "shell")                       # kick panels
    bars.cube((-9.5, 5, -8), (1, 4, 16), "shell")
    bars.cube((8.5, 5, -8), (1, 4, 16), "shell")
    bars.cube((-8, 6, 9), (16, 1, 1), "teal")
    bars.cube((-8, 21, 8.5), (16, 1, 1), "trim")                       # middle bands
    bars.cube((-9.5, 21, -8), (1, 1, 16), "trim")
    bars.cube((8.5, 21, -8), (1, 1, 16), "trim")

    roof = m.bone("roof")
    roof.rounded((-10, 36.5, -10), (20, 2, 20), "trim", axis="y", r=1)
    roof.cube((-9, 38.5, -9), (18, 1, 18), "shell")
    roof.cube((-6, 39, -9.5), (12, 1, 1), "hazard")
    for x in (-6, 5):                                                  # carry handles
        roof.cube((x, 39.5, -4), (1, 2, 1), "chrome")
        roof.cube((x, 39.5, 3), (1, 2, 1), "chrome")
        roof.cube((x, 41.5, -4), (1, 1, 8), "chrome")
    light = m.bone("light", parent="roof", pivot=(0, 40, 0))
    light.cylinder((0, 39.5, 0), 4, 1, "trim")
    light.cylinder((0, 40.5, 0), 3, 2, "glow_red")

    door = m.bone("door", pivot=(-9, 4.5, -10))
    door.cube((-8, 4.5, -10), (1, 32, 1), "trim_light")
    door.cube((7, 4.5, -10), (1, 32, 1), "trim_light")
    door.cube((-7, 5, -10), (14, 4, 1), "shell")
    door.cube((-7, 35, -10), (14, 1, 1), "trim_light")
    door.cube((-7, 21, -10), (14, 1, 1), "trim_light")
    for x in (-5, -2, 1, 4):
        door.cube((x, 9, -10), (1, 26, 1), "chrome")
    door.cube((-9.5, 10, -10.5), (2, 2, 1), "chrome")                  # hinges
    door.cube((-9.5, 30, -10.5), (2, 2, 1), "chrome")
    lock = m.bone("lock", parent="door", pivot=(5, 20, -10.5))
    lock.cube((3, 18, -11), (4, 5, 1), "trim")
    lock.cube((3.5, 19, -11.5), (3, 2, 1), "screen")
    lock.cube((4.5, 21.5, -11.5), (1, 1, 1), "glow_red")

    m.anim("idle", None, True, {"root": {"rotation": [0, 0, 0]},
                                "light": {"scale": kf(t0=[1, 1, 1], t1=[1, 1, 1], t1_1=[0.6, 0.6, 0.6], t1_3=[1, 1, 1], t2=[1, 1, 1])}})
    m.anim("rattle", 2.0, True, {
        "root": {"rotation": kf(t0=[0, 0, 0], t0_1=[0, 0, 2], t0_2=[0, 0, -2], t0_3=[1, 0, 1.5], t0_4=[0, 0, -1], t0_5=[0, 0, 0], t2=[0, 0, 0])},
        "door": {"rotation": kf(t0=[0, 0, 0], t0_15=[0, -3, 0], t0_3=[0, 2, 0], t0_45=[0, 0, 0])},
        "light": {"scale": kf(t0=[1, 1, 1], t0_25=[0, 0, 0], t0_5=[1, 1, 1], t0_75=[0, 0, 0], t1=[1, 1, 1],
                              t1_25=[0, 0, 0], t1_5=[1, 1, 1], t2=[1, 1, 1])},
    })
    m.anim("open", 0.5, "hold_on_last_frame", {"door": {"rotation": kf(t0=[0, 0, 0], t0_5=([0, -110, 0], "easeOutBack"))},
                                                "lock": {"position": kf(t0=[0, 0, 0], t0_15=[0, 0, -0.5], t0_3=[0, -1, -0.5])}})
    return m


def dart_pistol():
    """A white tranquilliser pistol with a glowing sedative canister. Points along -z."""
    m = Model("dart_pistol", "item", bounds=(1.5, 1.5, 0.3))
    m.bone("root")
    frame = m.bone("frame")
    frame.rounded((-1.5, 4, -5), (3, 4, 10), "shell", axis="z", r=1)
    frame.cylinder((0, 6, -12), 2, 7, "chrome", axis="z")              # barrel
    frame.cylinder((0, 6, -13.5), 3, 2, "trim", axis="z")              # muzzle
    frame.cylinder((0, 6, -11.5), 3, 1, "glow_teal", axis="z")
    frame.cube((-1, 3, -10), (2, 2, 6), "trim")                        # under-barrel
    frame.cube((-1.75, 6, -4.5), (1, 1, 8), "teal")                    # side accents
    frame.cube((0.75, 6, -4.5), (1, 1, 8), "teal")
    frame.cube((-0.5, 1, -1), (1, 1, 4), "trim")                       # trigger guard
    frame.cube((-0.5, 1, -1), (1, 3, 1), "trim")
    frame.cube((-0.5, 2, 0.5), (1, 2, 1), "chrome")                    # trigger
    frame.cube((-1, 4.5, 4), (2, 3, 2), "trim")                        # rear block
    grip = m.bone("grip", pivot=(0, 4, 2), rotation=(-15, 0, 0))
    grip.cube((-1.5, -3, 1), (3, 7, 3), "rubber")
    grip.cube((-1.5, -4, 1), (3, 1, 3), "trim")
    grip.cube((-1.75, -1.5, 1.5), (1, 4, 2), "teal")
    grip.cube((0.75, -1.5, 1.5), (1, 4, 2), "teal")
    canister = m.bone("canister", pivot=(0, 10, 0))
    canister.cylinder((0, 10, -3), 3, 6, "glass", axis="z")
    canister.cylinder((0, 10, -2.5), 2, 5, "coolant", axis="z")
    canister.cylinder((0, 10, -4), 3, 1, "chrome", axis="z")
    canister.cylinder((0, 10, 3), 3, 1, "chrome", axis="z")
    canister.cube((-0.5, 8, -1), (1, 1, 2), "trim")
    slide = m.bone("slide", pivot=(0, 8, 0))
    slide.cube((-1, 8, 3), (2, 2, 2), "trim")                          # rear sight
    slide.cube((-0.5, 8, -5), (1, 2, 1), "trim")
    slide.cube((-0.5, 10, -5), (1, 1, 1), "glow_green")                # front sight dot
    dart = m.bone("dart", parent="frame")
    dart.cube((-0.5, 5.5, -7), (1, 1, 2), "fletch")
    dart.cube((-0.5, 5.5, -9), (1, 1, 2), "chrome", inflate=-0.25)

    m.anim("idle", None, True, {"slide": {"position": [0, 0, 0]},
                                "canister": {"scale": kf(t0=[1, 1, 1], t1=[1.03, 1.03, 1], t2=[1, 1, 1])}})
    m.anim("shoot", 0.3, False, {
        "slide": {"position": kf(t0=[0, 0, 0], t0_04=[0, 0, 2.5], t0_2=([0, 0, 0], "easeOutQuad"))},
        "root": {"rotation": kf(t0=[0, 0, 0], t0_05=[14, 0, 0], t0_3=([0, 0, 0], "easeOutQuad")),
                 "position": kf(t0=[0, 0, 0], t0_05=[0, 0, 1.5], t0_3=[0, 0, 0])},
        "dart": {"scale": kf(t0=[0, 0, 0], t0_25=[0, 0, 0], t0_3=[1, 1, 1])},
        "canister": {"scale": kf(t0=[1, 1, 1], t0_05=[0.9, 0.9, 1], t0_3=[1, 1, 1])},
    })
    return m


def syringe():
    """A glass syringe with a graduated barrel. The needle points along -z."""
    m = Model("syringe", "item", bounds=(1.5, 1.5, 0.3))
    m.bone("root")
    barrel = m.bone("barrel")
    barrel.cylinder((0, 5, -5), 4, 10, "glass_marked", axis="z")
    barrel.cylinder((0, 5, -6), 4, 1, "chrome", axis="z")              # hub
    barrel.cylinder((0, 5, -8), 2, 2, "chrome", axis="z")
    barrel.cube((-0.5, 4.5, -15), (1, 1, 7), "steel", inflate=-0.3)    # needle
    barrel.rounded((-4, 3, 5), (8, 4, 1), "shell", axis="z", r=1)      # finger flange
    barrel.cube((-4, 4.5, 5.5), (1, 1, 1), "teal")
    barrel.cube((3, 4.5, 5.5), (1, 1, 1), "teal")
    liquid = m.bone("liquid", pivot=(0, 5, -5))
    liquid.cylinder((0, 5, -5), 3, 9, "liquid", axis="z")
    plunger = m.bone("plunger", pivot=(0, 5, 4))
    plunger.cylinder((0, 5, 4), 3, 1, "rubber", axis="z")
    plunger.cube((-1.5, 4.5, 5), (3, 1, 7), "shell")                   # ribbed rod
    plunger.cube((-0.5, 3.5, 5), (1, 3, 7), "shell")
    plunger.cylinder((0, 5, 12), 5, 1, "shell", axis="z")              # thumb pad
    plunger.cylinder((0, 5, 12.5), 3, 1, "teal", axis="z")

    m.anim("full", None, True, {"plunger": {"position": [0, 0, 0]}, "liquid": {"scale": [1, 1, 1]}})
    m.anim("empty", None, True, {"plunger": {"position": [0, 0, -6]}, "liquid": {"scale": [0, 0, 0]}})
    m.anim("inject", 0.6, "hold_on_last_frame", {
        "plunger": {"position": kf(t0=[0, 0, 0], t0_6=([0, 0, -6], "easeInOutQuad"))},
        "liquid": {"scale": kf(t0=[1, 1, 1], t0_6=([1, 1, 0.05], "easeInOutQuad"))},
        "root": {"position": kf(t0=[0, 0, 0], t0_1=[0, 0, -2], t0_5=[0, 0, -2], t0_6=[0, 0, 0])},
    })
    m.anim("fill", 0.7, "hold_on_last_frame", {
        "plunger": {"position": kf(t0=[0, 0, -6], t0_7=([0, 0, 0], "easeOutQuad"))},
        "liquid": {"scale": kf(t0=[1, 1, 0.05], t0_7=([1, 1, 1], "easeOutQuad"))},
    })
    return m


# ---- plain JSON models: vials and vial rack -------------------------------------------------------

def write_json(path, data):
    path = os.path.join(ASSETS, path)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as fh:
        json.dump(data, fh, indent=2)


def flat_texture(name, mat, size=16, draw=None):
    """A square texture painted with one material, optionally drawn on afterwards."""
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    Painter(img, glow, sum(map(ord, name))).face(0, 0, size, size, mat, "north")
    if draw:
        draw(img)
    out = os.path.join(ASSETS, "textures", name + ".png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)


def el(frm, to, tex, tint=None, faces=("north", "south", "east", "west", "up", "down")):
    face = {"texture": tex}
    if tint is not None:
        face["tintindex"] = tint
    return {"from": frm, "to": to, "faces": {f: dict(face) for f in faces}}


def vials():
    flat_texture("item/vial_glass", "glass")
    flat_texture("item/vial_liquid", "liquid")
    flat_texture("item/vial_cap", "trim", draw=lambda img: [img.putpixel((x, y), (36, 166, 176, 255))
                                                               for x in range(16) for y in (10, 11, 12)])
    flat_texture("item/vial_label", "label")
    # a rounded vial: crossing boxes for the glass and the liquid
    glass = [el([7, 1, 6.5], [9, 10, 9.5], "#glass"), el([6.5, 1, 7], [9.5, 10, 9], "#glass"),
             el([7, 0, 7], [9, 1, 9], "#glass")]
    cap = [el([6.75, 10, 6.75], [9.25, 11.5, 9.25], "#cap"), el([7.25, 11.5, 7.25], [8.75, 12, 8.75], "#cap")]
    liquid = [el([7.25, 1, 6.9], [8.75, 8, 9.1], "#liquid", tint=0), el([6.9, 1, 7.25], [9.1, 8, 8.75], "#liquid", tint=0)]
    label = [el([6.4, 3.5, 6.95], [9.6, 6.5, 9.05], "#label", faces=("north", "south", "east", "west"))]
    display = {
        "gui": {"rotation": [20, -30, 0], "translation": [0, 1.5, 0], "scale": [1.3, 1.3, 1.3]},
        "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
        "fixed": {"scale": [1.2, 1.2, 1.2]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 1], "scale": [0.6, 0.6, 0.6]},
        "firstperson_righthand": {"rotation": [0, -20, 10], "translation": [1, 3, 0], "scale": [0.7, 0.7, 0.7]},
    }
    tex = {"glass": "latexoutbreak:item/vial_glass", "cap": "latexoutbreak:item/vial_cap",
           "liquid": "latexoutbreak:item/vial_liquid", "label": "latexoutbreak:item/vial_label",
           "particle": "latexoutbreak:item/vial_glass"}
    write_json("models/item/empty_vial.json", {"textures": tex, "elements": glass + cap, "display": display})
    write_json("models/item/serum_vial.json", {"textures": tex, "elements": liquid + glass + label + cap, "display": display})

    # white lab rack; the vials stand on the base plate through holes in the top plate
    def holes(img):
        for cx in (4, 8, 12):
            for cz in (6, 8):
                for dx in (-1, 0):
                    for dz in (0, 1):
                        img.putpixel((cx + dx, cz + dz), (30, 34, 40, 255))
    flat_texture("block/vial_rack_top", "shell", draw=holes)
    flat_texture("block/vial_rack_white", "shell")
    flat_texture("block/vial_rack_teal", "teal")
    rack = [
        el([2, 0, 4], [14, 1, 12], "#white"),                          # base plate
        el([2, 1, 4], [3, 3, 12], "#white"), el([13, 1, 4], [14, 3, 12], "#white"),   # side stands
        el([2, 3, 4], [14, 4, 12], "#top"),                            # top plate with holes
        el([3, 1, 11.5], [13, 3, 12], "#white"),                       # back brace
        el([3, 3.2, 3.6], [13, 3.8, 4], "#teal", faces=("north", "up")),  # front label strip
    ]
    write_json("models/block/vial_rack.json", {"parent": "minecraft:block/block", "textures": {
        "white": "latexoutbreak:block/vial_rack_white", "top": "latexoutbreak:block/vial_rack_top",
        "teal": "latexoutbreak:block/vial_rack_teal", "particle": "latexoutbreak:block/vial_rack_white"},
        "elements": rack})
    write_json("models/item/vial_rack.json", {"parent": "latexoutbreak:block/vial_rack"})
    write_json("blockstates/vial_rack.json", {"variants": {
        f"facing={d}": {"model": "latexoutbreak:block/vial_rack", "y": y}
        for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    for old in ("block/vial_rack_wood", "block/vial_rack_metal", "item/vial_cork"):
        path = os.path.join(ASSETS, "textures", old + ".png")
        if os.path.exists(path):
            os.remove(path)


def geo_items():
    """Item models that hand GeckoLib items and blocks to their renderer, with display transforms."""
    block_display = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -2.5, 0], "scale": [0.5, 0.5, 0.5]},
        "ground": {"translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -3, 0], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    }
    pod_display = {
        "gui": {"rotation": [25, 215, 0], "translation": [0, -5, 0], "scale": [0.21, 0.21, 0.21]},
        "ground": {"translation": [0, 1, 0], "scale": [0.12, 0.12, 0.12]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -6, 0], "scale": [0.24, 0.24, 0.24]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1, 0], "scale": [0.1, 0.1, 0.1]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.085, 0.085, 0.085]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.085, 0.085, 0.085]},
    }
    write_json("models/item/cryo_chamber.json", {"parent": "builtin/entity", "display": pod_display})
    write_json("models/item/centrifuge.json", {"parent": "builtin/entity", "display": block_display})
    hand_display = {
        "gui": {"rotation": [20, 135, -20], "translation": [0, -2, 0], "scale": [0.82, 0.82, 0.82]},
        "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 90, 0], "scale": [1.0, 1.0, 1.0]},
        "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 3, -1], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_lefthand": {"rotation": [0, 180, 0], "translation": [0, 3, -1], "scale": [0.5, 0.5, 0.5]},
        "firstperson_righthand": {"rotation": [0, 175, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
        "firstperson_lefthand": {"rotation": [0, 185, 0], "translation": [1, 3, 0], "scale": [0.5, 0.5, 0.5]},
    }
    write_json("models/item/dart_pistol.json", {"parent": "builtin/entity", "display": hand_display})
    write_json("models/item/syringe.json", {"parent": "builtin/entity", "display": hand_display})
    # Static block models only provide the break-particle texture; GeckoLib draws the block itself.
    flat_texture("block/lab_steel", "trim")
    flat_texture("block/lab_white", "shell")
    write_json("models/block/cryo_chamber.json", {"textures": {"particle": "latexoutbreak:block/lab_white"}})
    write_json("models/block/centrifuge.json", {"textures": {"particle": "latexoutbreak:block/lab_white"}})
    write_json("blockstates/cryo_chamber.json", {"variants": {"": {"model": "latexoutbreak:block/cryo_chamber"}}})
    write_json("blockstates/centrifuge.json", {"variants": {"": {"model": "latexoutbreak:block/centrifuge"}}})


def small_items():
    """Flat item icons for darts, cage and antiserum bases."""
    def icon(name, draw):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        draw(img)
        img.save(os.path.join(ASSETS, "textures", "item", name + ".png"))

    def put(img, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), c)

    OUT = (40, 44, 52, 255)
    WHITE, GREY, TEAL, GLOW = (236, 239, 243, 255), (170, 178, 188, 255), (36, 166, 176, 255), (130, 252, 240, 255)

    def dart(img):
        # diagonal dart from the fletching (bottom left) to the needle (top right)
        for i in range(7):
            x, y = 6 + i, 9 - i
            put(img, x - 1, y + 1, OUT)
            put(img, x + 2, y, OUT)
            for dx, dy in ((0, 0), (1, 0), (0, 1)):
                put(img, x + dx, y + dy, WHITE if i % 3 else GREY)
        for i in range(3):
            put(img, 13 + i, 2 - i, (215, 222, 230, 255))               # needle
        for x, y in ((8, 7), (9, 6), (9, 7), (10, 6)):
            put(img, x, y, GLOW)                                       # sedative window
        put(img, 12, 3, TEAL); put(img, 12, 4, TEAL)
        for x, y in ((2, 13), (3, 12), (4, 11), (1, 12), (2, 11), (3, 10), (3, 14), (4, 13), (5, 12),
                     (1, 14), (2, 14), (5, 10), (2, 12), (3, 13), (4, 12)):
            put(img, x, y, (222, 56, 64, 255))                         # fletching
        for x, y in ((1, 11), (2, 10), (0, 13), (4, 14), (5, 13), (6, 11)):
            put(img, x, y, (150, 30, 40, 255))

    def cage(img):
        for x in range(1, 15):
            put(img, x, 1, OUT); put(img, x, 2, (100, 107, 118, 255))
            put(img, x, 13, (236, 188, 40, 255) if (x // 2) % 2 else (34, 34, 38, 255))
            put(img, x, 14, OUT)
        for y in range(3, 13):
            put(img, 1, y, OUT); put(img, 14, y, OUT)
            put(img, 2, y, (100, 107, 118, 255)); put(img, 13, y, (100, 107, 118, 255))
            for x in (4, 7, 10):
                put(img, x, y, (205, 212, 222, 255))
                put(img, x + 1, y, (120, 128, 140, 255))
        for x in range(3, 13):
            put(img, x, 8, (100, 107, 118, 255))
        put(img, 11, 7, (255, 74, 66, 255)); put(img, 7, 0, (255, 74, 66, 255)); put(img, 8, 0, (255, 74, 66, 255))
        put(img, 3, 15, OUT); put(img, 12, 15, OUT)

    def flask(color):
        def draw(img):
            for y in range(7, 15):                                      # round flask body
                half = 4 if 8 <= y <= 13 else 3
                for x in range(8 - half, 8 + half):
                    edge = x in (8 - half, 8 + half - 1) or y == 14
                    put(img, x, y, OUT if edge else (color if y >= 9 else (200, 232, 245, 140)))
            for y in range(2, 7):                                       # neck
                put(img, 6, y, OUT); put(img, 9, y, OUT)
                put(img, 7, y, (200, 232, 245, 160)); put(img, 8, y, (220, 240, 250, 160))
            for x in range(5, 11):
                put(img, x, 1, (58, 63, 72, 255)); put(img, x, 2, TEAL)
            put(img, 6, 10, (255, 255, 255, 220)); put(img, 6, 11, (255, 255, 255, 180))
        return draw

    icon("trap_dart", dart)
    icon("cage", cage)
    icon("antiserum_base", flask((150, 210, 120, 235)))
    icon("purified_antiserum_base", flask((205, 230, 255, 235)))
    for name in ("trap_dart", "cage", "antiserum_base", "purified_antiserum_base"):
        write_json("models/item/%s.json" % name, {"parent": "minecraft:item/generated",
                                                  "textures": {"layer0": "latexoutbreak:item/" + name}})


if __name__ == "__main__":
    for model in (cryo_chamber(), centrifuge(), cage(), dart_pistol(), syringe()):
        write(model)
    vials()
    geo_items()
    small_items()
