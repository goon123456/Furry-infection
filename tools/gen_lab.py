#!/usr/bin/env python3
"""Builds the GeckoLib models, animations and textures for the lab equipment.

    python3 tools/gen_lab.py

Writes, under src/main/resources/assets/latexoutbreak/:
  geo/<kind>/<name>.geo.json                 bone and cube geometry
  animations/<kind>/<name>.animation.json    keyframe animations
  textures/<kind>/<name>.png (+ _glowmask)   box-UV textures painted per material

Every cube names a material (metal, glass, glow, ...). Textures are packed automatically, so the geometry can be
changed freely and the script re-run. Requires Pillow.
"""
import json
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "latexoutbreak")

# ---- materials ----------------------------------------------------------------------------------
# (base RGBA, style). Styles: metal, panel, glass, glow, frost, liquid, rubber, plastic, screen, wood
MATERIALS = {
    "steel":      ((150, 158, 168, 255), "metal"),
    "steel_dark": ((70, 76, 86, 255), "metal"),
    "steel_light": ((200, 206, 214, 255), "metal"),
    "lab_white":  ((222, 226, 230, 255), "panel"),
    "hazard":     ((230, 180, 40, 255), "hazard"),
    "glass":      ((190, 230, 245, 70), "glass"),
    "glass_dark": ((40, 60, 70, 170), "glass"),
    "frost":      ((215, 238, 255, 95), "frost"),
    "glow_cyan":  ((90, 240, 255, 255), "glow"),
    "glow_green": ((110, 255, 140, 255), "glow"),
    "glow_red":   ((255, 80, 70, 255), "glow"),
    "glow_amber": ((255, 190, 60, 255), "glow"),
    "coolant":    ((80, 200, 230, 255), "glow"),
    "liquid":     ((235, 235, 235, 230), "liquid"),
    "rubber":     ((40, 40, 46, 255), "rubber"),
    "grip":       ((50, 54, 60, 255), "rubber"),
    "plastic_orange": ((235, 120, 40, 255), "plastic"),
    "plastic_white": ((236, 238, 240, 255), "plastic"),
    "screen":     ((20, 40, 30, 255), "screen"),
    "wood":       ((150, 108, 64, 255), "wood"),
    "wood_dark":  ((112, 78, 44, 255), "wood"),
    "dart_fletch": ((220, 50, 60, 255), "plastic"),
}


class Cube:
    def __init__(self, origin, size, mat):
        self.origin, self.size, self.mat = origin, size, mat
        self.uv = None


class Bone:
    def __init__(self, name, parent=None, pivot=(0, 0, 0), rotation=None):
        self.name, self.parent, self.pivot, self.rotation = name, parent, pivot, rotation
        self.cubes = []

    def cube(self, origin, size, mat):
        assert all(float(s).is_integer() for s in size), (self.name, size)
        self.cubes.append(Cube(origin, tuple(int(s) for s in size), mat))
        return self


class Model:
    def __init__(self, name, kind):
        self.name, self.kind = name, kind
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


# ---- texture packing and painting -------------------------------------------------------------

def footprint(c):
    w, h, d = c.size
    return max(1, 2 * d + 2 * w), max(1, d + h)


def pack(model):
    cubes = sorted((c for b in model.bones for c in b.cubes), key=lambda c: -footprint(c)[1])
    for tw in (64, 128, 256, 512):
        x = y = row = 0
        ok = True
        for c in cubes:
            fw, fh = footprint(c)
            if x + fw > tw:
                x, y, row = 0, y + row, 0
            if fw > tw:
                ok = False
                break
            c.uv = (x, y)
            x += fw
            row = max(row, fh)
        th = y + row
        if ok and th <= tw:
            th = 1 << (th - 1).bit_length()
            return tw, max(th, 16)
    raise ValueError("model too big to pack: " + model.name)


def clamp(v):
    return max(0, min(255, int(v)))


def shade(rgba, k, a=None):
    r, g, b, al = rgba
    return clamp(r * k), clamp(g * k), clamp(b * k), al if a is None else a


def paint_face(img, glow, x0, y0, w, h, mat, face, rng):
    if w <= 0 or h <= 0:
        return
    base, style = MATERIALS[mat]
    light = {"up": 1.12, "down": 0.72, "north": 1.0, "south": 0.9, "east": 0.84, "west": 0.94}[face]
    for y in range(h):
        for x in range(w):
            edge = x == 0 or y == 0 or x == w - 1 or y == h - 1
            n = rng.uniform(-1, 1)
            if style == "metal":
                k = light * (1 + 0.05 * n) * (0.82 if edge else 1.0)
                if (x + y) % 7 == 0 and not edge:
                    k *= 1.04
                px = shade(base, k)
            elif style == "panel":
                k = light * (1 + 0.025 * n) * (0.8 if edge else 1.0)
                px = shade(base, k)
            elif style == "hazard":
                stripe = ((x + y) // 2) % 2 == 0
                px = shade(base if stripe else (30, 30, 30, 255), light * (0.85 if edge else 1.0))
            elif style == "glass":
                diag = (x - y) % max(4, w) in (1, 2)
                a = base[3] + (60 if edge else 0) + (40 if diag else 0)
                px = shade(base, light * (1.15 if diag else 1.0), clamp(a))
            elif style == "frost":
                crystal = rng.random() < 0.18
                a = base[3] + (50 if crystal else 0) - (30 if not edge and rng.random() < 0.2 else 0)
                px = shade(base, 1.08 if crystal else 1.0, clamp(a))
            elif style == "glow":
                k = 1.0 if not edge else 0.85
                px = shade(base, k)
                glow.putpixel((x0 + x, y0 + y), px)
            elif style == "liquid":
                hi = x == 1 and 0 < y < h - 1
                px = shade(base, 1.12 if hi else (0.9 if edge else 1.0))
            elif style == "rubber":
                px = shade(base, light * (1 + 0.08 * n))
            elif style == "plastic":
                px = shade(base, light * (0.85 if edge else 1.0) * (1 + 0.02 * n))
            elif style == "screen":
                line = y % 2 == 0
                px = shade(base, 1.4 if line else 1.0)
                if not edge and rng.random() < 0.08:
                    px = (80, 230, 120, 255)
                    glow.putpixel((x0 + x, y0 + y), px)
            elif style == "wood":
                grain = (y * 3 + int(2 * n)) % 5 == 0
                px = shade(base, light * (0.85 if grain else 1.0) * (0.85 if edge else 1.0))
            else:
                px = base
            img.putpixel((x0 + x, y0 + y), px)


def paint(model, tw, th, seed):
    img = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    glow = Image.new("RGBA", (tw, th), (0, 0, 0, 0))
    rng = random.Random(seed)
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
                paint_face(img, glow, x, y, fw, fh, c.mat, face, rng)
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
            jb["cubes"] = [{"origin": [num(o) for o in c.origin], "size": list(c.size), "uv": list(c.uv)} for c in b.cubes]
        bones.append(jb)
    geo = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry." + model.name, "texture_width": tw, "texture_height": th,
                        "visible_bounds_width": 4, "visible_bounds_height": 4, "visible_bounds_offset": [0, 1.5, 0]},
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
    if glow.getbbox():
        glow.save(os.path.join(tdir, model.name + "_glowmask.png"))
    print(f"{model.kind}/{model.name}: {sum(len(b.cubes) for b in model.bones)} cubes, {tw}x{th} texture")


def kf(**frames):
    """kf(t0=[...], t0_6=[...]) -> {"0.0": [...], "0.6": [...]} ; values may be (vector, easing)."""
    out = {}
    for k, v in frames.items():
        t = k[1:].replace("_", ".")
        if "." not in t:
            t += ".0"
        if isinstance(v, tuple):
            out[t] = {"vector": v[0], "easing": v[1]}
        else:
            out[t] = v
    return out


# ---- models -------------------------------------------------------------------------------------

def cryo_chamber():
    """Two blocks tall. The front (door side) faces -z."""
    m = Model("cryo_chamber", "block")
    m.bone("root")
    base = m.bone("base")
    base.cube((-8, 0, -8), (16, 3, 16), "steel_dark")
    base.cube((-6, 3, -6), (12, 1, 11), "steel")                       # floor plate
    base.cube((-5, 1, -8.5), (10, 1, 1), "glow_cyan")                  # floor light strip
    base.cube((-8, 0, -9), (16, 1, 1), "hazard")                       # hazard step edge
    top = m.bone("top")
    top.cube((-8, 29, -8), (16, 3, 16), "steel_dark")
    top.cube((-5, 32, -5), (10, 1, 10), "steel")                       # vent housing
    top.cube((-6, 32, 2), (3, 2, 3), "steel_light")                    # coolant pipes
    top.cube((3, 32, 2), (3, 2, 3), "steel_light")
    top.cube((-4, 30, -8.5), (8, 1, 1), "glow_cyan")
    frame = m.bone("frame")
    frame.cube((-8, 3, 5), (16, 26, 3), "steel")                       # back wall
    frame.cube((-6, 3, 4), (12, 26, 1), "lab_white")                   # padded inner back
    frame.cube((-8, 3, -8), (2, 26, 2), "steel_dark")                  # front pillars
    frame.cube((6, 3, -8), (2, 26, 2), "steel_dark")
    frame.cube((-8, 3, -6), (1, 26, 11), "glass")                      # side windows
    frame.cube((7, 3, -6), (1, 26, 11), "glass")
    frame.cube((-7, 3, -6), (1, 1, 11), "steel")                       # window sills
    frame.cube((6, 3, -6), (1, 1, 11), "steel")
    tubes = m.bone("tubes")
    tubes.cube((-6, 4, 3), (1, 24, 1), "coolant")
    tubes.cube((5, 4, 3), (1, 24, 1), "coolant")
    panel = m.bone("panel")
    panel.cube((6, 13, -9), (2, 7, 1), "steel_light")
    panel.cube((6.5, 17, -9.5), (1, 1, 1), "glow_green")
    panel.cube((6.5, 15, -9.5), (1, 1, 1), "glow_amber")
    door = m.bone("door", pivot=(-6, 3, -8))
    door.cube((-6, 3, -8), (12, 1, 1), "steel_light")
    door.cube((-6, 28, -8), (12, 1, 1), "steel_light")
    door.cube((-6, 4, -8), (1, 24, 1), "steel_light")
    door.cube((5, 4, -8), (1, 24, 1), "steel_light")
    door.cube((-5, 4, -8), (10, 24, 1), "glass")
    door.cube((3, 14, -9), (1, 5, 1), "steel")                         # handle
    frost = m.bone("frost", parent="door", pivot=(-6, 3, -8))
    frost.cube((-5, 4, -7), (10, 24, 1), "frost")

    swing = -110
    m.anim("open", 0.7, "hold_on_last_frame", {"door": {"rotation": kf(t0=[0, 0, 0], t0_7=([0, swing, 0], "easeOutBack"))}})
    m.anim("opened", None, True, {"door": {"rotation": [0, swing, 0]}})
    m.anim("close", 0.6, "hold_on_last_frame", {"door": {"rotation": kf(t0=[0, swing, 0], t0_6=([0, 0, 0], "easeInQuad"))}})
    m.anim("closed", None, True, {"door": {"rotation": [0, 0, 0]}})
    m.anim("hum", 2.0, True, {
        "panel": {"scale": kf(t0=[1, 1, 1], t1=[1, 1.04, 1], t2=[1, 1, 1])},
        "tubes": {"scale": kf(t0=[1, 1, 1], t0_5=[1.25, 1, 1.25], t1=[1, 1, 1], t1_5=[1.25, 1, 1.25], t2=[1, 1, 1])},
    })
    return m


def centrifuge():
    m = Model("centrifuge", "block")
    m.bone("root")
    body = m.bone("body")
    body.cube((-7, 0, -7), (14, 7, 14), "lab_white")
    body.cube((-7, 0, -7.5), (14, 1, 1), "steel_dark")                 # kick plate
    body.cube((-5, 2, -7.5), (10, 4, 1), "steel_dark")                 # control panel
    body.cube((-4, 3, -8), (5, 2, 1), "screen")
    body.cube((2, 4, -8), (1, 1, 1), "glow_green")                     # start button
    body.cube((2, 2.5, -8), (1, 1, 1), "glow_red")                     # stop button
    body.cube((-7, 7, -7), (14, 2, 1), "lab_white")                    # well rim
    body.cube((-7, 7, 6), (14, 2, 1), "lab_white")
    body.cube((-7, 7, -6), (1, 2, 12), "lab_white")
    body.cube((6, 7, -6), (1, 2, 12), "lab_white")
    body.cube((-6, 6.5, -6), (12, 1, 12), "steel_dark")                # well floor
    rotor = m.bone("rotor", pivot=(0, 7, 0))
    rotor.cube((-1, 7, -1), (2, 2, 2), "steel_light")
    rotor.cube((-5, 7, -1), (4, 1, 2), "steel")
    rotor.cube((1, 7, -1), (4, 1, 2), "steel")
    rotor.cube((-1, 7, -5), (2, 1, 4), "steel")
    rotor.cube((-1, 7, 1), (2, 1, 4), "steel")
    lid = m.bone("lid", pivot=(0, 9, 7))
    lid.cube((-7, 9, -7), (14, 1, 14), "lab_white")
    lid.cube((-3, 9.5, -3), (6, 1, 6), "glass_dark")                   # viewing window
    lid.cube((-2, 9, -8), (4, 1, 1), "steel")                          # handle
    status = m.bone("status")
    status.cube((5, 9, -6), (1, 1, 1), "glow_amber")

    m.anim("lid_open", 0.4, "hold_on_last_frame", {"lid": {"rotation": kf(t0=[0, 0, 0], t0_4=([-75, 0, 0], "easeOutQuad"))}})
    m.anim("lid_opened", None, True, {"lid": {"rotation": [-75, 0, 0]}})
    m.anim("lid_close", 0.4, "hold_on_last_frame", {"lid": {"rotation": kf(t0=[-75, 0, 0], t0_4=([0, 0, 0], "easeInQuad"))}})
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
    """A drag-able cage on skids, 20 x 36 px. The door faces -z."""
    m = Model("cage", "entity")
    m.bone("root")
    base = m.bone("base")
    base.cube((-9, 0, -10), (2, 1, 20), "steel_dark")                  # skids
    base.cube((7, 0, -10), (2, 1, 20), "steel_dark")
    base.cube((-10, 1, -10), (20, 2, 20), "steel")
    base.cube((-10, 1, -11), (20, 1, 1), "hazard")
    roof = m.bone("roof")
    roof.cube((-10, 34, -10), (20, 2, 20), "steel")
    roof.cube((-2, 36, -0.5), (1, 2, 1), "steel_light")                # carry ring
    roof.cube((1, 36, -0.5), (1, 2, 1), "steel_light")
    roof.cube((-2, 38, -0.5), (4, 1, 1), "steel_light")
    bars = m.bone("bars")
    for x in (-9, -5, -1, 3, 7):                                       # back
        bars.cube((x, 3, 8), (1, 31, 1), "steel_dark")
    for z in (-6, -2, 2, 6):                                           # sides
        bars.cube((-10, 3, z), (1, 31, 1), "steel_dark")
        bars.cube((9, 3, z), (1, 31, 1), "steel_dark")
    bars.cube((-10, 3, -10), (1, 31, 1), "steel")                      # corner posts
    bars.cube((9, 3, -10), (1, 31, 1), "steel")
    bars.cube((-10, 3, 9), (1, 31, 1), "steel")
    bars.cube((9, 3, 9), (1, 31, 1), "steel")
    bars.cube((-10, 18, 9), (20, 1, 1), "steel")                       # middle bands
    bars.cube((-10, 18, -9), (1, 1, 18), "steel")
    bars.cube((9, 18, -9), (1, 1, 18), "steel")
    door = m.bone("door", pivot=(-9, 3, -10))
    for x in (-6, -2, 2, 6):
        door.cube((x, 3, -10), (1, 31, 1), "steel_dark")
    door.cube((-9, 3, -10), (18, 1, 1), "steel")
    door.cube((-9, 33, -10), (18, 1, 1), "steel")
    door.cube((-9, 18, -10), (18, 1, 1), "steel")
    door.cube((6, 16, -11), (3, 4, 1), "steel_light")                  # padlock
    door.cube((7, 17, -11.5), (1, 1, 1), "glow_red")

    m.anim("idle", None, True, {"root": {"rotation": [0, 0, 0]}})
    m.anim("rattle", 2.0, True, {"root": {"rotation": kf(t0=[0, 0, 0], t0_1=[0, 0, 2], t0_2=[0, 0, -2], t0_3=[1, 0, 1.5],
                                                         t0_4=[0, 0, -1], t0_5=[0, 0, 0], t2=[0, 0, 0])},
                                 "door": {"rotation": kf(t0=[0, 0, 0], t0_15=[0, -3, 0], t0_3=[0, 2, 0], t0_45=[0, 0, 0])}})
    m.anim("open", 0.5, "hold_on_last_frame", {"door": {"rotation": kf(t0=[0, 0, 0], t0_5=([0, -110, 0], "easeOutBack"))}})
    return m


def dart_pistol():
    """Points along -z. Origin is the grip."""
    m = Model("dart_pistol", "item")
    m.bone("root")
    frame = m.bone("frame")
    frame.cube((-1, 4, -4), (2, 3, 9), "steel_dark")
    frame.cube((-1, 4.5, -9), (2, 2, 5), "steel")                      # barrel
    frame.cube((-1.5, 4, -10), (3, 3, 1), "steel_light")               # muzzle
    frame.cube((-1, 2, -7), (2, 2, 6), "steel")                        # gas canister mount
    frame.cube((-0.5, 2.5, -8), (1, 1, 1), "glow_cyan")                # pressure light
    frame.cube((-1, 1, 0), (2, 1, 3), "steel_dark")                    # trigger guard
    frame.cube((-0.5, 2, 1), (1, 2, 1), "steel_light")                 # trigger
    grip = m.bone("grip", pivot=(0, 4, 3), rotation=(-15, 0, 0))
    grip.cube((-1, -2, 2), (2, 6, 3), "grip")
    grip.cube((-1.5, -3, 2), (3, 1, 3), "steel_dark")
    slide = m.bone("slide", pivot=(0, 7, 0))
    slide.cube((-1, 7, -7), (2, 1, 11), "steel_light")
    slide.cube((-0.5, 8, 3), (1, 1, 1), "steel_dark")                  # rear sight
    slide.cube((-0.5, 8, -7), (1, 1, 1), "glow_green")                 # front sight
    dart = m.bone("dart", parent="frame")
    dart.cube((-0.5, 5, -6), (1, 1, 2), "dart_fletch")                 # visible dart in the chamber window

    m.anim("idle", None, True, {"slide": {"position": [0, 0, 0]}})
    m.anim("shoot", 0.3, False, {
        "slide": {"position": kf(t0=[0, 0, 0], t0_04=[0, 0, 2.5], t0_2=([0, 0, 0], "easeOutQuad"))},
        "root": {"rotation": kf(t0=[0, 0, 0], t0_05=[14, 0, 0], t0_3=([0, 0, 0], "easeOutQuad")),
                 "position": kf(t0=[0, 0, 0], t0_05=[0, 0, 1.5], t0_3=[0, 0, 0])},
        "dart": {"scale": kf(t0=[0, 0, 0], t0_25=[0, 0, 0], t0_3=[1, 1, 1])},
    })
    return m


def syringe():
    """Needle points along -z."""
    m = Model("syringe", "item")
    m.bone("root")
    barrel = m.bone("barrel")
    barrel.cube((-1.5, 3.5, -4), (3, 3, 8), "glass")
    barrel.cube((-1, 4, -5), (2, 2, 1), "steel_light")                 # hub
    barrel.cube((-0.5, 4.5, -11), (1, 1, 6), "steel_light")            # needle
    barrel.cube((-3, 3.5, 4), (6, 3, 1), "plastic_white")              # finger flange
    for z in (-3, -1, 1):
        barrel.cube((1.5, 6, z), (1, 1, 1), "steel_dark")              # dose marks (rendered as ticks)
    liquid = m.bone("liquid", pivot=(0, 5, -4))
    liquid.cube((-1, 4, -4), (2, 2, 7), "liquid")
    plunger = m.bone("plunger", pivot=(0, 5, 3))
    plunger.cube((-1, 4, 3), (2, 2, 1), "rubber")
    plunger.cube((-0.5, 4.5, 4), (1, 1, 6), "plastic_white")
    plunger.cube((-1.5, 3.5, 10), (3, 3, 1), "plastic_white")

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


def flat_texture(name, rgba, size=16, style="metal"):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    MATERIALS["_tmp"] = (rgba, style)
    paint_face(img, glow, 0, 0, size, size, "_tmp", "north", random.Random(sum(map(ord, name))))
    del MATERIALS["_tmp"]
    out = os.path.join(ASSETS, "textures", name + ".png")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)


def el(frm, to, tex, tint=None, faces=("north", "south", "east", "west", "up", "down")):
    face = {"texture": tex}
    if tint is not None:
        face["tintindex"] = tint
    return {"from": frm, "to": to, "faces": {f: dict(face, uv=[0, 0, 4, 4]) for f in faces}}


def vials():
    flat_texture("item/vial_glass", (200, 235, 245, 110), 16, "glass")
    flat_texture("item/vial_liquid", (240, 240, 240, 235), 16, "liquid")
    flat_texture("item/vial_cork", (150, 110, 70, 255), 16, "wood")
    glass = [el([7, 1, 7], [9, 10, 9], "#glass"), el([6.5, 0, 6.5], [9.5, 1, 9.5], "#glass")]
    cork = [el([6.75, 10, 6.75], [9.25, 12, 9.25], "#cork")]
    liquid = [el([7.25, 1, 7.25], [8.75, 8, 8.75], "#liquid", tint=0)]
    display = {
        "gui": {"rotation": [20, -30, 0], "translation": [0, 1.5, 0], "scale": [1.3, 1.3, 1.3]},
        "ground": {"translation": [0, 2, 0], "scale": [0.6, 0.6, 0.6]},
        "fixed": {"scale": [1.2, 1.2, 1.2]},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2, 1], "scale": [0.6, 0.6, 0.6]},
        "firstperson_righthand": {"rotation": [0, -20, 10], "translation": [1, 3, 0], "scale": [0.7, 0.7, 0.7]},
    }
    tex = {"glass": "latexoutbreak:item/vial_glass", "cork": "latexoutbreak:item/vial_cork",
           "liquid": "latexoutbreak:item/vial_liquid", "particle": "latexoutbreak:item/vial_glass"}
    write_json("models/item/empty_vial.json", {"textures": tex, "elements": glass + cork, "display": display})
    write_json("models/item/serum_vial.json", {"textures": tex, "elements": liquid + glass + cork, "display": display})

    flat_texture("block/vial_rack_wood", (150, 108, 64, 255), 16, "wood")
    flat_texture("block/vial_rack_metal", (160, 168, 178, 255), 16, "metal")
    rack = [
        el([2, 0, 4], [14, 1, 12], "#wood"),                           # base board
        el([2, 4, 4], [14, 5, 12], "#wood"),                           # holder board (holes are drawn by vials)
        el([2, 1, 4], [3, 4, 12], "#metal"),                           # legs
        el([13, 1, 4], [14, 4, 12], "#metal"),
        el([2, 5, 11], [14, 9, 12], "#wood"),                          # back board
    ]
    write_json("models/block/vial_rack.json", {"parent": "minecraft:block/block", "textures": {
        "wood": "latexoutbreak:block/vial_rack_wood", "metal": "latexoutbreak:block/vial_rack_metal",
        "particle": "latexoutbreak:block/vial_rack_wood"}, "elements": rack})
    write_json("models/item/vial_rack.json", {"parent": "latexoutbreak:block/vial_rack"})
    write_json("blockstates/vial_rack.json", {"variants": {
        f"facing={d}": {"model": "latexoutbreak:block/vial_rack", "y": y}
        for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})


def geo_items():
    """Item models that hand GeckoLib items and blocks to their renderer, with display transforms."""
    block_display = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -2.5, 0], "scale": [0.42, 0.42, 0.42]},
        "ground": {"translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -3, 0], "scale": [0.45, 0.45, 0.45]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    }
    chamber_display = json.loads(json.dumps(block_display))
    for k in chamber_display.values():
        k["scale"] = [s * 0.55 for s in k["scale"]]
    write_json("models/item/cryo_chamber.json", {"parent": "builtin/entity", "display": chamber_display})
    write_json("models/item/centrifuge.json", {"parent": "builtin/entity", "display": block_display})
    hand_display = {
        "gui": {"rotation": [20, 135, -20], "translation": [0, 0, 0], "scale": [1.2, 1.2, 1.2]},
        "ground": {"translation": [0, 3, 0], "scale": [0.6, 0.6, 0.6]},
        "fixed": {"rotation": [0, 90, 0], "scale": [1.2, 1.2, 1.2]},
        "thirdperson_righthand": {"rotation": [0, 180, 0], "translation": [0, 3, -1], "scale": [0.55, 0.55, 0.55]},
        "thirdperson_lefthand": {"rotation": [0, 180, 0], "translation": [0, 3, -1], "scale": [0.55, 0.55, 0.55]},
        "firstperson_righthand": {"rotation": [0, 175, 0], "translation": [1, 3, 0], "scale": [0.55, 0.55, 0.55]},
        "firstperson_lefthand": {"rotation": [0, 185, 0], "translation": [1, 3, 0], "scale": [0.55, 0.55, 0.55]},
    }
    write_json("models/item/dart_pistol.json", {"parent": "builtin/entity", "display": hand_display})
    write_json("models/item/syringe.json", {"parent": "builtin/entity", "display": hand_display})
    # Static block models only provide the break-particle texture; GeckoLib draws the block itself.
    flat_texture("block/lab_steel", (150, 158, 168, 255), 16, "metal")
    flat_texture("block/lab_white", (222, 226, 230, 255), 16, "panel")
    write_json("models/block/cryo_chamber.json", {"textures": {"particle": "latexoutbreak:block/lab_steel"}})
    write_json("models/block/centrifuge.json", {"textures": {"particle": "latexoutbreak:block/lab_white"}})
    write_json("blockstates/cryo_chamber.json", {"variants": {"": {"model": "latexoutbreak:block/cryo_chamber"}}})
    write_json("blockstates/centrifuge.json", {"variants": {"": {"model": "latexoutbreak:block/centrifuge"}}})


def small_items():
    """Flat item textures for darts, cage and antiserum bases."""
    def icon(name, draw):
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        draw(img)
        img.save(os.path.join(ASSETS, "textures", "item", name + ".png"))

    def put(img, x, y, c):
        if 0 <= x < 16 and 0 <= y < 16:
            img.putpixel((x, y), c)

    def dart(img):
        for i in range(9):                                             # diagonal shaft
            put(img, 3 + i, 12 - i, (170, 176, 186, 255))
        for i in range(3):
            put(img, 12 + i, 3 - i, (220, 226, 232, 255))              # needle
        for (x, y) in ((2, 13), (3, 13), (2, 12), (1, 14), (2, 14), (3, 14), (4, 13), (1, 12)):
            put(img, x, y, (220, 50, 60, 255))                         # fletching
        put(img, 7, 8, (90, 240, 255, 255))                            # sedative chamber
        put(img, 8, 7, (90, 240, 255, 255))

    def cage(img):
        for x in range(2, 14):
            put(img, x, 2, (110, 116, 126, 255)); put(img, x, 14, (110, 116, 126, 255))
            put(img, x, 13, (230, 180, 40, 255) if x % 2 else (30, 30, 30, 255))
        for x in (2, 5, 8, 11, 13):
            for y in range(3, 13):
                put(img, x, y, (70, 76, 86, 255))
        put(img, 7, 1, (200, 206, 214, 255)); put(img, 8, 1, (200, 206, 214, 255))

    def base(color):
        def draw(img):
            for y in range(4, 15):
                for x in range(5, 11):
                    edge = x in (5, 10) or y == 14
                    put(img, x, y, (190, 220, 235, 200) if edge else color)
            for x in range(6, 10):
                put(img, x, 3, (150, 110, 70, 255)); put(img, x, 2, (150, 110, 70, 255))
            put(img, 7, 7, (255, 255, 255, 200))
        return draw

    icon("trap_dart", dart)
    icon("cage", cage)
    icon("antiserum_base", base((150, 200, 120, 230)))
    icon("purified_antiserum_base", base((210, 230, 255, 230)))
    for name in ("trap_dart", "cage", "antiserum_base", "purified_antiserum_base"):
        write_json("models/item/%s.json" % name, {"parent": "minecraft:item/generated",
                                                  "textures": {"layer0": "latexoutbreak:item/" + name}})


if __name__ == "__main__":
    for model in (cryo_chamber(), centrifuge(), cage(), dart_pistol(), syringe()):
        write(model)
    vials()
    geo_items()
    small_items()
