#!/usr/bin/env python3
"""The latex creatures: their block shapes, pixel-art textures and the generated Java model code.

Used by gen_assets.py (run that, not this). Every creature is built on the player model: an 8x8x8 head, an
8x12x4 body and 4- or 3-wide arms, with a block snout, flat ears, tails, fins, wings and horns added on, and
either straight legs or bent animal legs with a big clawed foot. Nearly all the detail is painted on a 64x64
texture like a player skin. The faces' expressions (blinking, angry, hurt) are transparent plates laid over the
eyes that the model switches between. The part names are fixed because the Java side animates them by name
(AnthroBeastModel, BeastAnimator) and hybrids swap them.

Units are model pixels (16 = one block), y points DOWN and the model faces -z. Sizes are whole pixels, one texel per pixel.
"""
import math
import random
from PIL import Image

PX = 1  # texels per model pixel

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
    def __init__(self, x, y, z, w, h, d, role, mirror=False, share=None, grow=0.0):
        for v in (w, h, d):  # whole-pixel sizes keep every face edge on a whole texel
            assert abs(v - round(v)) < 1e-6, f"{role}: size {v} is not a whole pixel"
        self.x, self.y, self.z, self.w, self.h, self.d = x, y, z, w, h, d
        self.role, self.mirror, self.share = role, mirror, share
        self.grow = grow  # Minecraft's CubeDeformation: pushes every face out (or in) without changing the texture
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
    return [c, Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c, grow=c.grow)]


def mirror_parts(parts):
    """Left-side copies of right_* parts, sharing their texture space (like the arms of a classic skin)."""
    out = []
    for p in parts:
        cubes = [Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c.share or c, grow=c.grow)
                 for c in p.cubes]
        out.append(Part(p.name.replace("right_", "left_"), p.parent.replace("right_", "left_"),
                        (-p.pivot[0], p.pivot[1], p.pivot[2]), (p.rot[0], -p.rot[1], -p.rot[2]), cubes))
    return out


def sym(*parts):
    return list(parts) + mirror_parts(parts)


# ---- head --------------------------------------------------------------------------------------

# Muzzles on the front of the 8x8x8 head: width, height, length, and how much shorter the lower jaw is.
# The top part is fixed to the head; the bottom pixel row is a hinged jaw. They sit on the chin, under the eyes.
SNOUTS = {
    "canine":  (4, 3, 4, 1),
    "fox":     (4, 2, 5, 1),
    "feline":  (4, 2, 2, 0),
    "tiger":   (6, 3, 2, 0),
    "pug":     (4, 2, 1, 0),
    "otter":   (4, 2, 2, 0),
    "reptile": (4, 3, 5, 0),
    "shark":   (6, 3, 4, 1),
    "snake":   (6, 2, 3, 0),
    "deer":    (4, 3, 4, 1),
    "beak":    (2, 2, 1, None),  # no jaw
}

EYES = [(1, 3, 2, 2), (5, 3, 2, 2)]  # x, y, w, h on the 8x8 face
# Painted faces laid over the eyes, a quarter pixel in front of the head; the model shows one at a time.
EXPRESSIONS = ("lids", "face_angry", "face_hurt")


HEAD_GROW = 0.5  # the head is drawn half a pixel bigger all round than its 8x8x8 texture box


def head(muzzle="canine"):
    cranium = Cube(-4, -8, -4, 8, 8, 8, "head", grow=HEAD_GROW)
    cranium.eyes = EYES
    parts = [Part("head", "root", cubes=[cranium]), Part("hat", "root")]
    w, h, L, under = SNOUTS[muzzle]
    if under is None:
        parts.append(Part("snout", "head", cubes=[box(-w / 2, -h, -4 - L, w / 2, 0, -4, "muzzle")]))
    else:
        parts.append(Part("snout", "head", cubes=[box(-w / 2, -h, -4 - L, w / 2, -1, -4, "muzzle")]))
        # hinged at the back of the mouth, so it swings down when the animations open it
        parts.append(Part("jaw", "snout", (0, -1, -4), cubes=[box(-w / 2, 0, -(L - under), w / 2, 1, 0, "jaw")]))
    for name in EXPRESSIONS:
        parts.append(Part(name, "head", cubes=[Cube(-4, -8, -4.25, 8, 8, 0, name, grow=(HEAD_GROW, HEAD_GROW, 0))]))
    return parts


def fit_head(parts):
    """Moves everything attached to the head out to the surface of the enlarged head: whatever sits on a face of
    the 8x8x8 box (an ear on top, a cheek on the side, the snout in front) shifts with that face."""
    lo, hi = (-4, -8, -4), (4, 0, 4)

    def shift(a, b):  # the span a..b on each axis
        out = [0.0, 0.0, 0.0]
        for i in range(3):
            if b[i] <= lo[i]:
                out[i] = -HEAD_GROW
            elif a[i] >= hi[i]:
                out[i] = HEAD_GROW
        return out

    for p in parts:
        if p.parent != "head":
            continue
        if any(abs(v) > 1e-9 for v in p.pivot):
            d = shift(p.pivot, p.pivot)
            p.pivot = tuple(p.pivot[i] + d[i] for i in range(3))
        else:
            for c in p.cubes:
                if c.role in EXPRESSIONS:
                    c.z -= HEAD_GROW
                    continue
                d = shift((c.x, c.y, c.z), (c.x + c.w, c.y + c.h, c.z + c.d))
                c.x, c.y, c.z = c.x + d[0], c.y + d[1], c.z + d[2]
    return parts


def ears(shape, pivot, roll, pitch=0.0, role="ear"):
    """Block ears two pixels deep at the base, stepping in to a point: the front face shows the inner ear."""
    def stack(rows):  # rows of (width, height, depth) from the base up
        y, out = 0, []
        for w, h, d in rows:
            out.append(cbox(0, y - h, 0, w, h, d, role))
            y -= h
        return out
    if shape == "pointed":      # canine
        cubes = stack([(4, 2, 2), (3, 2, 2), (2, 1, 1), (1, 1, 1)])
    elif shape == "tall":       # fox
        cubes = stack([(4, 3, 2), (3, 3, 2), (2, 2, 1), (1, 1, 1)])
    elif shape == "huge":       # bat: wide sails
        cubes = stack([(4, 3, 2), (5, 3, 1), (4, 2, 1), (2, 2, 1), (1, 1, 1)])
    elif shape == "cat":
        cubes = stack([(4, 2, 2), (3, 1, 2), (2, 1, 1), (1, 1, 1)])
    elif shape == "round":      # tiger
        cubes = stack([(4, 3, 2), (2, 1, 2)])
    elif shape == "button":     # otter
        cubes = stack([(3, 2, 2)])
    elif shape == "leaf":       # deer: sticks out sideways
        cubes = [box(-5, -1, -1, 0, 2, 0, role), box(-7, 0, -1, -5, 1, 0, role)]
    else:
        raise ValueError(shape)
    if role == "ear_tipped":  # dark tips on the top two boxes
        for i, c in enumerate(cubes):
            c.role = "ear_tip" if i >= len(cubes) - 2 else "ear"
    return sym(Part("right_ear", "head", pivot, (pitch, 0, -roll), cubes))


def cheeks(kind):
    """Fur standing out from the sides of the face: the biggest change to the head's outline."""
    if kind == "shaggy":      # canine: two ragged steps
        cubes = [box(-5, -4, -3, -4, 0, 1, "cheek"), box(-6, -3, -2, -5, -1, 0, "cheek")]
    elif kind == "pointed":   # fox: long white points sweeping back
        cubes = [box(-5, -5, -3, -4, 0, 2, "cheek"), box(-6, -4, -2, -5, -1, 1, "cheek"), box(-7, -3, -1, -6, -2, 0, "cheek")]
    elif kind == "ruff":      # tiger: a broad jowl
        cubes = [box(-5, -5, -3, -4, 0, 2, "cheek"), box(-6, -3, -2, -5, 0, 1, "cheek")]
    elif kind == "soft":      # cats and other round faces
        cubes = [box(-5, -3, -3, -4, 0, 0, "cheek")]
    elif kind == "gills":     # sharks: three plates behind the jaw
        cubes = [box(-5, -5, -1, -4, -1, 0, "gill"), box(-5, -5, 1, -4, -1, 2, "gill")]
    elif kind == "frill":     # dragons: a row of spines along the jaw line
        cubes = [box(-5, -3, 0, -4, -1, 3, "frill"), box(-6, -3, 2, -5, -2, 5, "frill")]
    else:
        raise ValueError(kind)
    return sym(Part("right_cheek", "head", cubes=cubes))


def tuft(kind):
    """Hair on top of the head."""
    if kind == "scruff":      # a forelock falling over the brow
        cubes = [box(-2, -9, -4, 2, -8, 1, "tuft"), box(-1, -10, -3, 1, -9, 0, "tuft"), box(-1, -8, -5, 1, -6, -4, "tuft")]
    elif kind == "crest":     # a ridge running back over the skull
        cubes = [box(-1, -9, -3, 1, -8, 4, "tuft"), box(-1, -10, -1, 1, -9, 3, "tuft"), box(-1, -8, 4, 1, -5, 5, "tuft")]
    elif kind == "fluff":     # a soft tuft between the ears
        cubes = [box(-2, -9, -3, 2, -8, 0, "tuft"), box(-1, -10, -2, 1, -9, -1, "tuft")]
    elif kind == "spikes":    # a row of bony spikes
        cubes = [box(-0.5, -10, -2, 0.5, -8, -1, "bone"), box(-0.5, -10, 0, 0.5, -8, 1, "bone"), box(-0.5, -9, 2, 0.5, -8, 3, "bone")]
    else:
        raise ValueError(kind)
    return [Part("tuft", "head", cubes=cubes)]


# ---- body --------------------------------------------------------------------------------------

def body(build="normal"):
    """A chest, a narrower waist and hips, in place of the player's single slab."""
    if build == "heavy":
        cubes = [Cube(-4, 0, -2.5, 8, 6, 5, "chest"), Cube(-3.5, 6, -2, 7, 3, 4, "waist"), Cube(-4, 9, -2, 8, 3, 4, "hips")]
    elif build == "slim":
        cubes = [Cube(-4, 0, -2, 8, 5, 4, "chest"), Cube(-3, 5, -1.5, 6, 4, 3, "waist"), Cube(-4, 9, -2, 8, 3, 4, "hips")]
    else:
        cubes = [Cube(-4, 0, -2, 8, 6, 4, "chest"), Cube(-3, 6, -1.5, 6, 3, 3, "waist"), Cube(-4, 9, -2, 8, 3, 4, "hips")]
    return Part("body", "root", cubes=cubes)


def chest_fluff(kind, front=-2):
    """A bib of fur on the chest. front: where the chest's front face is."""
    f = front
    if kind == "bib":
        cubes = [box(-3, 0, f - 1, 3, 2, f, "fluff"), box(-2, 2, f - 1, 2, 4, f, "fluff"), box(-1, 4, f - 1, 1, 5, f, "fluff")]
    elif kind == "big":       # two layers deep
        cubes = [box(-3, 0, f - 1, 3, 3, f, "fluff"), box(-2, 0, f - 2, 2, 2, f - 1, "fluff"),
                 box(-2, 3, f - 1, 2, 5, f, "fluff"), box(-1, 5, f - 1, 1, 6, f, "fluff")]
    elif kind == "ruff":      # a collar all the way round
        cubes = [box(-4, 0, f - 1, 4, 2, f, "fluff"), box(-3, 2, f - 1, 3, 3, f, "fluff"), box(-1, 3, f - 1, 1, 4, f, "fluff"),
                 box(-4, 0, 2, 4, 2, 3, "fluff"), box(-2, 2, 2, 2, 3, 3, "fluff")]
    elif kind == "small":
        cubes = [box(-2, 0, f - 1, 2, 2, f, "fluff"), box(-1, 2, f - 1, 1, 3, f, "fluff")]
    else:
        raise ValueError(kind)
    return [Part("chest_fluff", "body", cubes=cubes)]


def arms(build="normal", fluffy=True, claws=True):
    """A narrow upper arm widening into a big forearm and paw, with claws below. They hang two pixels lower
    than a player's arms."""
    if build == "heavy":
        cubes = [Cube(-3, -2, -2, 4, 6, 4, "arm"), Cube(-4, -3, -2.5, 5, 3, 5, "shoulder"),
                 Cube(-4, 4, -2.5, 5, 7, 5, "forearm")]
        fingers = [box(x, 11, -2.5, x + 1, 12, -0.5, "claw") for x in (-4, -2, 0)]
    elif build == "slim":
        cubes = [Cube(-2, -2, -1.5, 3, 6, 3, "arm"), Cube(-2, 4, -1.5, 3, 4, 3, "arm_low"), Cube(-3, 8, -2, 4, 3, 4, "hand")]
        fingers = [box(x, 11, -2, x + 1, 12, -1, "claw") for x in (-3, -1.5, 0)]
    else:
        cubes = [Cube(-2, -2, -1.5, 3, 6, 3, "arm"), Cube(-3, 4, -2, 4, 7, 4, "forearm")]
        fingers = [box(x, 11, -2, x + 1, 12, -1, "claw") for x in (-3, -1.5, 0)]
    if fluffy and build != "slim":  # a tuft at the elbow
        back = cubes[-1].z + cubes[-1].d
        cubes.append(box(-2, 4, back, 0, 6, back + 1, "fluff"))
    if claws:
        cubes += fingers
    return sym(Part("right_arm", "root", (-5, 2, 0), cubes=cubes))


def legs(kind, heavy=False):
    """Bent animal legs with a big clawed paw or a hoof, flat-footed legs with a long foot, or none."""
    if kind == "none":  # snakes and squids replace their legs with a tail or tentacles
        return [Part("right_leg", "root", (-1.9, 12, 0)), Part("left_leg", "root", (1.9, 12, 0))]
    if kind == "flat":
        foot = [Cube(-2, 0, -2, 4, 10, 4, "leg"), box(-2, 10, -5, 2, 12, 2, "paw")]
        foot += [box(x, 11, -6, x + 1, 12, -5, "toe") for x in (-2, -0.5, 1)]
        return sym(Part("right_leg", "root", (-1.9, 12, 0), cubes=foot))
    if kind == "hooves":
        foot = [box(-1.5, 0, -3, 1.5, 2, 1, "hoof")]
    else:
        foot = [box(-2, 0, -5, 2, 2, 1, "paw")]
        foot += [box(x, 1, -7, x + 1, 2, -5, "toe") for x in (-2, -0.5, 1)]
    # the thigh starts a pixel above the hip so its tilted top stays tucked inside the body
    thigh = [cbox(0, -1, 0, 4, 7, 5 if kind != "hooves" else 4, "thigh")]
    if kind != "hooves":
        thigh.append(box(-3, 0, -2, -2, 5 if heavy else 4, 2, "thigh"))  # the haunch, on the outside
    return sym(
        Part("right_leg", "root", (-1.9, 12, 0), cubes=thigh),
        Part("right_shin", "right_leg", (0, 5.5, 0), (1.05, 0, 0), [cbox(0, 0, 0, 3, 7, 3, "shin")]),
        Part("right_foot", "right_shin", (0, 6.5, 0), (-0.65, 0, 0), foot),  # lengths put the sole on the ground
    )


def tail(segments, pivot=(0, 10.5, 2), first_pitch=1.0):
    """segments: (w, h, d, pitch, role). A chain tail_1 -> tail_2 -> ... hanging from the lower back."""
    parts, parent, piv = [], "body", pivot
    for i, (w, h, d, pitch, role) in enumerate(segments):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (first_pitch if i == 0 else pitch, 0, 0), [cbox(0, 0, 0, w, h, d, role)]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def wings(inner, outer, fold_yaw, fingers=3, pivot_y=3):
    """Membrane wings on the upper back: a thick arm bone, finger bones, and a membrane whose lower edge steps
    up towards the tip. (length, height) of the inner and outer halves."""
    (il, ih), (ol, oh) = inner, outer
    inner_c = [box(-il, -2, 0, 0, 0, 2, "wing_bone"), box(-il, 0, 1, 0, ih, 1, "membrane")]
    outer_c = [box(-ol, -1, 0, 0, 0, 1, "wing_bone")]
    step = ol / fingers
    for i in range(fingers):  # one panel per finger, each a pixel shorter than the last
        x0, x1 = round(-step * (i + 1)), round(-step * i)
        outer_c.append(box(x0, 0, 0.5, x1, oh - i, 0.5, "membrane"))
        if i:
            outer_c.append(box(x1 - 1, 0, 0, x1, oh - i, 1, "wing_bone"))
    outer_c.append(box(-ol - 1, -2, 0, -ol, 0, 1, "claw"))
    inner_c.append(box(-il - 1, -4, 0, -il, -2, 1, "claw"))  # the thumb claw at the wrist
    return sym(
        Part("right_wing", "body", (-1, pivot_y, 2), (0, fold_yaw, 0), inner_c),
        Part("right_wing_tip", "right_wing", (-il + 0.5, 0, 0), (0, 0.5, 0), outer_c),
    )


def anthro(muzzle, ear=None, legs_kind="digi", build="normal", fluffy=True, claws=True):
    parts = head(muzzle) + [body(build)] + arms(build, fluffy, claws) + legs(legs_kind, build == "heavy")
    if ear:
        parts += ears(*ear)
    return parts


# ---------------------------------------------------------------------------------------------
# The creatures
# ---------------------------------------------------------------------------------------------

def dark():
    """A shaggy goo wolf: ragged cheeks, a crest over the skull, a mane down the back and a heavy brush."""
    parts = anthro("canine", ("pointed", (-2.5, -8, 0.5), 0.2))
    parts += cheeks("shaggy") + tuft("crest") + chest_fluff("bib")
    body_part = next(p for p in parts if p.name == "body")
    body_part.cubes += [box(-2, 0, 2, 2, 4, 3, "fluff"), box(-1, 4, 2, 1, 6, 3, "fluff")]  # the mane
    parts += tail([(3, 3, 3, 0, "tail"), (5, 4, 5, -0.15, "tail"), (5, 4, 5, -0.15, "tail"), (4, 4, 4, -0.12, "tail"),
                   (3, 3, 3, -0.1, "tail_tip")], first_pitch=1.0)
    return parts


def white():
    """A sleek goo cat: soft cheeks, a slender build and a long tail with a tufted end."""
    parts = anthro("feline", ("cat", (-2.5, -8, 0.5), 0.25), build="slim")
    parts += cheeks("soft") + tuft("fluff") + chest_fluff("small")
    parts += tail([(2, 4, 2, 0, "tail"), (2, 4, 2, -0.3, "tail"), (2, 4, 2, -0.3, "tail"), (2, 4, 2, -0.3, "tail"),
                   (3, 3, 3, -0.3, "tail_tip")], first_pitch=1.15)
    return parts


def shark():
    """Smooth and finned: gill plates, a tall dorsal fin, fins on the forearms and calves and a crescent tail."""
    parts = anthro("shark", None, "flat", fluffy=False)
    parts += cheeks("gills")
    parts.append(Part("dorsal_fin", "body", (0, 3, 2), (-0.5, 0, 0),
                      [cbox(0, -3, 2, 1, 3, 4, "fin"), cbox(0, -5, 2.5, 1, 2, 3, "fin"), cbox(0, -7, 3, 1, 2, 2, "fin"),
                       cbox(0, -8, 3.5, 1, 1, 1, "fin")]))
    parts += sym(Part("right_arm_fin", "right_arm", (-3, 4, 1), (0.5, 0, 0),
                      [box(-1, 0, 0, 0, 5, 3, "fin"), box(-1, 1, 3, 0, 5, 5, "fin"), box(-1, 5, 1, 0, 6, 4, "fin")]))
    parts += sym(Part("right_leg_fin", "right_leg", (0, 4, 2), (0.3, 0, 0),
                      [box(-0.5, 0, 0, 0.5, 4, 2, "fin"), box(-0.5, 1, 2, 0.5, 3, 3, "fin")]))
    tl = tail([(5, 4, 5, 0, "tail"), (4, 4, 4, 0.05, "tail"), (3, 4, 3, 0.1, "tail"), (3, 4, 3, 0.1, "tail"),
               (2, 3, 2, 0.1, "tail")], first_pitch=1.2)
    # a crescent: the upper lobe sweeps up and back, the shorter lower lobe down
    tl.append(Part("tail_fin", "tail_5", (0, 2.5, 0), (0, 0, 0),
                   [box(-0.5, -1, -1, 0.5, 4, 1, "fin"), box(-0.5, 1, 1, 0.5, 6, 3, "fin"), box(-0.5, 3, 3, 0.5, 8, 5, "fin"),
                    box(-0.5, 6, 5, 0.5, 9, 6, "fin"),
                    box(-0.5, 0, -3, 0.5, 4, -1, "fin"), box(-0.5, 2, -5, 0.5, 5, -3, "fin")]))
    return parts + tl


def fox():
    """All points and fluff: tall black-tipped ears, long white cheeks, a deep chest ruff and an enormous brush."""
    parts = anthro("fox", ("tall", (-2.5, -8, 0.5), 0.25, 0, "ear_tipped"), build="slim")
    parts += cheeks("pointed") + tuft("fluff") + chest_fluff("big")
    parts += tail([(3, 3, 3, 0, "tail"), (5, 4, 5, -0.2, "tail"), (6, 5, 6, -0.15, "tail"), (6, 4, 6, -0.12, "tail"),
                   (5, 4, 5, -0.1, "tail_tip"), (3, 3, 3, -0.1, "tail_tip")], first_pitch=1.1)
    return parts


def tiger():
    """The heavyweight: a deep chest, big shoulders and forearms, a broad muzzle and a jowl ruff."""
    parts = anthro("tiger", ("round", (-3, -8, 0.5), 0.2), build="heavy")
    parts += cheeks("ruff") + chest_fluff("bib", front=-2.5)
    parts += tail([(3, 4, 3, 0, "tail"), (3, 4, 3, -0.2, "tail"), (3, 4, 3, -0.2, "tail"), (3, 4, 3, -0.2, "tail"),
                   (2, 4, 2, -0.2, "tail"), (3, 3, 3, -0.2, "tail_tip")], first_pitch=1.1)
    return parts


def dragon():
    """Horned and plated: swept double horns, jaw frills, back spines, big wings and a spaded tail."""
    parts = anthro("reptile", None, build="heavy", fluffy=False)
    parts += cheeks("frill")
    parts.append(Part("spines", "body", cubes=[cbox(0, y, 3, 1, 2, 2, "bone") for y in (1.5, 4.5, 7.5)]))
    parts += sym(
        Part("right_horn", "head", (-2.5, -8, 1.5), (-0.75, 0, -0.2), [cbox(0, -4, 0, 2, 4, 2, "bone")]),
        Part("right_horn_tip", "right_horn", (0, -4, 0), (-0.45, 0, 0), [cbox(0, -4, 0, 1, 4, 1, "bone")]),
        Part("right_brow", "head", (-3, -6, -4), (0.5, 0, -0.3), [cbox(0, -2, 0, 1, 2, 1, "bone")]),
    )
    parts += sym(Part("right_ear", "head", (-4, -5, 1), (0, 0.4, -0.3),
                      [box(-1, -2, 0, 0, 1, 4, "membrane_ear"), box(-1, -3, 0, 0, -2, 3, "bone"),
                       box(-1, 1, 1, 0, 2, 3, "membrane_ear")]))
    parts += wings((9, 9), (10, 8), 0.85)
    parts += tail([(5, 4, 5, 0, "tail"), (4, 4, 4, -0.08, "tail"), (4, 4, 4, -0.08, "tail"), (3, 4, 3, -0.08, "tail"),
                   (3, 4, 3, -0.08, "tail"), (2, 4, 2, -0.05, "tail")], first_pitch=1.15)
    for i in (1, 2, 3, 4):  # spines carrying on down the tail
        parts.append(Part(f"tail_spine_{i}", f"tail_{i}", cubes=[box(-0.5, 1, 1 + (3 if i < 4 else 2) / 2, 0.5, 3,
                                                                   2 + (3 if i < 4 else 2) / 2, "bone")]))
    parts.append(Part("tail_spade", "tail_6", (0, 2, 0), cubes=[box(-2, 0, -0.5, 2, 2, 0.5, "bone"),
                                                                box(-3, 1, -0.5, 3, 3, 0.5, "bone"),
                                                                box(-1, 3, -0.5, 1, 5, 0.5, "bone")]))
    return parts


def bat():
    """Small-bodied with huge sail ears, a thick fur collar and wings with long finger bones."""
    parts = anthro("pug", ("huge", (-2.5, -8, 0.5), 0.4), build="slim")
    parts += cheeks("soft") + tuft("fluff") + chest_fluff("ruff")
    parts += wings((7, 8), (8, 7), 0.85, fingers=4)
    parts += tail([(2, 2, 2, 0, "tail"), (1, 2, 1, -0.2, "tail_tip")], first_pitch=0.8)
    return parts


def snake():
    """A cobra: a flat wide head with a broad hood, slim arms, and a body that runs into a long tail on the ground."""
    parts = anthro("snake", None, "none", build="slim", fluffy=False)
    parts.append(Part("hood", "head", (0, -1, 4), (0.15, 0, 0),
                      [box(-7, -6, 0, 7, 1, 1, "hood"), box(-6, -8, 0, 6, -6, 1, "hood"), box(-4, -9, 0, 4, -8, 1, "hood"),
                       box(-5, 1, 0, 5, 3, 1, "hood"), box(-3, 3, 0, 3, 5, 1, "hood")]))
    # The upright torso flows into a long tail lying along the ground behind the snake.
    segs = [(6, 9, 4, 0.0), (6, 6, 4, 1.2), (5, 5, 4, 0.37), (5, 5, 3, 0.0), (4, 5, 3, 0.0),
            (3, 5, 2, 0.0), (2, 4, 2, 0.0), (1, 3, 1, 0.0)]
    parent, piv = "body", (0, 11.5, 0)
    for i, (w, h, d, pitch) in enumerate(segs):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (pitch, 0, 0),
                          [cbox(0, 0, 0, w, h, d, "tail_tip" if i == len(segs) - 1 else "tail")]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def squid():
    """A tall finned mantle for a head, tentacle hair, and six two-jointed tentacles instead of legs."""
    parts = anthro("beak", None, "none", fluffy=False, claws=False)
    parts.append(Part("mantle", "head", cubes=[cbox(0, -10, 0.5, 8, 2, 7, "mantle"), cbox(0, -12, 1, 6, 2, 6, "mantle"),
                                               cbox(0, -14, 1.5, 4, 2, 4, "mantle"), cbox(0, -15, 2, 2, 1, 2, "mantle"),
                                               *pair(box(4, -12, 0, 6, -8, 4, "fin")), *pair(box(6, -11, 1, 7, -9, 3, "fin"))]))
    for i, x in enumerate((-3, -1, 1, 3)):
        parts.append(Part(f"hair_{i}", "head", (x, -5, 4.5), (0.35, 0, 0),
                          [cbox(0, 0, 0, 2, 5, 2, "tentacle"), cbox(0, 5, 0, 1, 3, 1, "tentacle")]))
    spots = [(-2.5, -1), (0, -1.2), (2.5, -1), (-2.5, 1), (0, 1.2), (2.5, 1)]
    for i, (x, z) in enumerate(spots):
        roll = 0.18 if x < 0 else (-0.18 if x > 0 else 0)
        pitch = 0.15 if z > 0 else -0.15
        parts.append(Part(f"tentacle_{i}", "body", (x, 11, z), (pitch, 0, roll),
                          [cbox(0, 0, 0, 2, 7, 2, "tentacle")]))
        parts.append(Part(f"tentacle_{i}_low", f"tentacle_{i}", (0, 6.5, 0), (-pitch * 0.6, 0, -roll * 0.6),
                          [cbox(0, 0, 0, 2, 4, 2, "tentacle"), cbox(0, 4, -0.5, 1, 2, 1, "tail_tip")]))
    return parts


def deer():
    """Long-legged on cloven hooves, with branching antlers, big leaf ears and a white scut."""
    parts = anthro("deer", ("leaf", (-4, -6, 0.5), 0.3), "hooves", build="slim", claws=False)
    parts += cheeks("soft") + chest_fluff("bib")
    parts += sym(
        Part("right_antler", "head", (-2, -8, 0.5), (0, 0, -0.35),
             [cbox(0, -1, 0, 2, 1, 2, "bone"), cbox(0, -6, 0, 1, 5, 1, "bone")]),
        Part("right_antler_branch", "right_antler", (0, -5.5, 0), (0, 0, -0.7), [cbox(0, -5, 0, 1, 5, 1, "bone")]),
        Part("right_antler_tine", "right_antler", (0, -3, 0), (-0.6, 0, 0.5), [cbox(0, -4, 0, 1, 4, 1, "bone")]),
        Part("right_antler_tine2", "right_antler_branch", (0, -2, 0), (0.6, 0, 0.6), [cbox(0, -3, 0, 1, 3, 1, "bone")]),
        Part("right_antler_tine3", "right_antler_branch", (0, -4, 0), (-0.5, 0, 0.9), [cbox(0, -2, 0, 1, 2, 1, "bone")]),
    )
    parts += tail([(3, 3, 2, 0, "tail_tip"), (2, 2, 2, -0.2, "tail_tip")], first_pitch=0.4)
    return parts


def otter():
    """Small, round and soft: a stubby muzzle, button ears, round cheeks, webbed feet and a thick rudder tail."""
    parts = anthro("otter", ("button", (-3.5, -8, 0.5), 0.7), "flat", build="slim", fluffy=False)
    parts += cheeks("soft") + chest_fluff("small")
    parts += tail([(5, 4, 4, 0, "tail"), (5, 4, 3, -0.15, "tail"), (4, 4, 3, -0.15, "tail"), (3, 4, 2, -0.1, "tail"),
                   (2, 3, 1, -0.1, "tail_tip")], first_pitch=1.25)
    return parts


def fitted(build):
    return lambda: fit_head(build())


CREATURES = {name: fitted(fn) for name, fn in dict(dark=dark, white=white, shark=shark, fox=fox, tiger=tiger, dragon=dragon,
                                                    bat=bat, snake=snake, squid=squid, deer=deer).items()}
# Models that aren't strains: written as their own Java methods (not in the Strain switch).
# name -> (texture name, builder); the palette is looked up by name.
EXTRA_CREATURES = dict(otter=("lumen_otter", fitted(otter)))

# Things about each species the painter needs.
SPECIES = {
    "dark":   dict(pupil="glow", brow="angry", belly="center", muzzle_light=False, teeth="fangs", fluff="mark", cheek="mark",
                   tuft="mark"),
    "white":  dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="fangs", fluff="accent", cheek="base",
                   tuft="accent"),
    "shark":  dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="row"),
    "fox":    dict(pupil="slit", brow=None, belly="center", muzzle_light=True, teeth="fangs", fluff="tip", cheek="tip",
                   tuft="base"),
    "tiger":  dict(pupil="slit", brow="angry", belly="center", muzzle_light=True, teeth="fangs", fluff="accent",
                   cheek="accent", tuft="base"),
    "dragon": dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="row"),
    "bat":    dict(pupil="round", brow="angry", belly="center", muzzle_light=False, teeth="fangs", fluff="accent",
                   cheek="base", tuft="shadow"),
    "snake":  dict(pupil="slit", brow="angry", belly="full", muzzle_light=False, teeth="snake"),
    "squid":  dict(pupil="round", brow=None, belly="full", muzzle_light=False, teeth="beak"),
    "deer":   dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="small", fluff="accent",
                   cheek="base", tuft="base"),
    "otter":  dict(pupil="round", brow=None, belly="center", muzzle_light=True, teeth="small", fluff="accent",
                   cheek="accent", tuft="base"),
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
# Painting: flat pixel art like a player skin. Minecraft shades each face itself, so colours stay flat
# with a little texel noise; all the detail (bellies, stripes, paws, faces) is drawn in.
# ---------------------------------------------------------------------------------------------

def clamp(c):
    return tuple(max(0, min(255, int(round(v)))) for v in c[:3])


def mix(a, b, t):
    return tuple(a[i] * (1 - t) + b[i] * t for i in range(3))


def shade(c, f):
    return tuple(v * f for v in c[:3])


def lum(c):
    return 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2]


FUR = {"head", "chest", "waist", "hips", "arm", "arm_low", "forearm", "hand", "shoulder", "leg", "thigh", "shin", "tail",
       "ear", "mantle", "hood", "tentacle", "fin", "muzzle", "jaw", "cheek", "tuft", "fluff"}
TORSO = ("chest", "waist", "hips")
SIDES = ("front", "back", "left", "right")


class Painter:
    def __init__(self, strain, size):
        self.strain = strain
        self.pal = PALETTES[strain]
        self.sp = SPECIES[strain]
        self.img = Image.new("RGBA", (size[0] * PX, size[1] * PX), (0, 0, 0, 0))
        self.glow = set()
        self.rng = random.Random(sum(map(ord, strain)) * 31)
        self.glow_marks = strain in ("otter", "squid")

    # -- low level --
    def put(self, r, x, y, col, a=255, glow=False):
        x0, y0, w, h = r
        if 0 <= x < w and 0 <= y < h:
            self.img.putpixel((x0 + x, y0 + y), (*clamp(col), a))
            if glow:
                self.glow.add((x0 + x, y0 + y))
            else:
                self.glow.discard((x0 + x, y0 + y))

    def get(self, r, x, y):
        x0, y0, w, h = r
        return self.img.getpixel((x0 + x, y0 + y))[:3]

    def flat(self, r, col, noise=4):
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                n = self.rng.randint(-noise, noise)
                self.put(r, x, y, [v + n for v in col])

    def fur(self, r, face, col, c):
        """A face of fur or goo with the strain's markings. Rows are counted in model space (gy), so stripes and
        patches line up from one box to the next."""
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                n = self.rng.randint(-4, 4)
                px, glow = [v + n for v in col], False
                m = self.marking(c.role, face, x, y, w, h, int(math.floor(c.y)) + y)
                if m is not None:
                    px, glow = m, self.glow_marks
                self.put(r, x, y, px, glow=glow)

    def marking(self, role, face, x, y, w, h, gy):
        """Strain patterns: stripes, spots, scales... Returns a colour or None."""
        s, pal = self.strain, self.pal
        if role not in FUR or role in ("muzzle", "jaw", "fluff"):
            return None
        if s == "tiger" and face in SIDES and role not in ("ear", "tuft"):
            if role == "head" and face == "front":
                return None
            if gy % 4 == 1 and w >= 3:  # dashes reaching in from both edges, like painted stripes
                n = max(1, w // 4) + (gy // 4) % 2
                if x < n or x >= w - n:
                    return pal["mark"]
        if s == "tiger" and role == "head" and face == "top" and x % 3 == 1 and 1 <= y < h - 2:
            return pal["mark"]
        if s == "deer" and role in TORSO + ("thigh",) and face in ("back", "left", "right", "top"):
            if x % 3 == 1 and gy % 3 == 1 and (x // 3 + gy // 3) % 2 == 0:
                return pal["mark"]
        if s == "snake" and face in ("back", "top") and role in TORSO + ("tail", "hood", "head"):
            p = max(4, min(8, w))
            cx, yy = (w - 1) / 2, y % p
            if abs(abs(x - cx) + abs(yy - (p - 1) / 2) - p / 2.6) < 0.6:
                return pal["mark"]
        if s in ("snake", "dragon") and face != "bottom" and x % 2 == 0 and y % 2 == (x // 2) % 2:
            return shade(pal["base"], 0.88)
        if s == "squid" and self.rng.random() < 0.05:
            return pal["mark"]
        if s == "otter" and face in ("back", "left", "right", "top") and (x * 7 + gy * 13) % 17 == 0:
            return pal["mark"]
        if s == "shark" and face in ("left", "right") and role in ("tail", "head", "leg") and y > h * 0.6:
            return pal["accent"]
        if s == "dark" and self.rng.random() < 0.015:  # glints in the goo
            return pal["hi"]
        if s == "fox" and role in ("arm_low", "hand", "shin"):  # black gloves and stockings
            if role != "arm_low" or y >= 1:
                return pal["mark"]
        return None

    def ticks(self, f, col):
        """Fur clumps: darker notches along the lower edge of a tuft."""
        for n in SIDES:
            r = f[n]
            for x in range(r[2]):
                if (x + r[3]) % 2 == 0:
                    self.put(r, x, r[3] - 1, col)

    # -- cubes --
    def cube(self, c):
        f = faces(c)
        pal, s, sp, role = self.pal, self.strain, self.sp, c.role
        base = pal["base"]
        if role in EXPRESSIONS:
            self.expression(f["front"], role)
            return
        if role in ("claw", "bone"):
            for n, r in f.items():
                self.flat(r, pal["bone"])
                if role == "bone" and n in SIDES:  # growth rings
                    for y in range(1, r[3], 3):
                        for x in range(r[2]):
                            self.put(r, x, y, shade(self.get(r, x, y), 0.85))
            return
        if role in ("membrane", "membrane_ear", "frill"):
            for n, r in f.items():
                self.flat(r, pal["membrane"])
                if n in ("front", "back", "left", "right"):
                    for x in range(0, r[2], 3):
                        for y in range(r[3]):
                            self.put(r, x, y, shade(pal["membrane"], 0.8))
                    for x in range(r[2]):  # a darker hem
                        self.put(r, x, r[3] - 1, shade(pal["membrane"], 0.7))
            return
        if role == "wing_bone":
            for r in f.values():
                self.flat(r, pal["shadow"])
            return
        if role == "gill":
            for n, r in f.items():
                self.flat(r, shade(base, 0.82))
            for n in ("left", "right"):
                r = f[n]
                for y in range(1, r[3], 2):
                    for x in range(r[2]):
                        self.put(r, x, y, shade(base, 0.5))
            return
        if role in ("paw", "toe", "hand", "hoof"):
            col = pal["paw"] if role != "hoof" else shade(pal["paw"], 0.8)
            for n, r in f.items():
                self.flat(r, col)
            if role == "toe":  # a claw on the tip of each toe
                self.flat(f["front"], pal["bone"])
                self.put(f["top"], 0, 0, pal["bone"])
            elif role == "hoof":
                for n in ("front", "bottom"):
                    r = f[n]
                    for y in range(r[3]):
                        self.put(r, r[2] // 2, y, shade(pal["paw"], 0.45))
                r = f["front"]
                for x in range(r[2]):  # the pale band above the hoof
                    self.put(r, x, 0, pal["accent"])
            else:
                self.pads(f["bottom"])
                if role == "hand" and s == "fox":
                    for n, r in f.items():
                        self.flat(r, pal["mark"])
                    self.pads(f["bottom"])
            return
        if role in ("tail_tip", "ear_tip"):
            for n, r in f.items():
                self.flat(r, pal["tip"] if role == "tail_tip" else pal["mark"])
            if role == "tail_tip":
                self.ticks(f, shade(pal["tip"], 0.86))
            return
        if role in ("fluff", "cheek", "tuft"):
            col = pal[sp.get(role, "base")]
            for n, r in f.items():
                self.fur(r, n, col, c)
            self.ticks(f, shade(col, 0.82) if lum(col) > 60 else mix(col, pal["hi"], 0.25))
            return

        col = pal["accent"] if role in ("muzzle", "jaw") and sp["muzzle_light"] else base
        if role == "fin" and s == "squid":
            col = pal["accent"]
        if role == "jaw" and s == "shark":
            col = pal["accent"]
        for n, r in f.items():
            self.fur(r, n, col, c)

        fr = f["front"]
        if role in TORSO:
            self.belly(c, fr)
            if role == "hips":  # a soft shadow under the hips, between the legs
                r = f["bottom"]
                for y in range(r[3]):
                    for x in range(r[2]):
                        self.put(r, x, y, shade(self.get(r, x, y), 0.8))
        elif role == "tail" and sp["belly"] == "full":
            self.underside(fr)
        elif role == "forearm":
            self.paws(f, 3, claws=False)
            if s == "fox":
                for n in SIDES:
                    r = f[n]
                    for y in range(2, r[3]):
                        for x in range(r[2]):
                            self.put(r, x, y, [v + self.rng.randint(-3, 3) for v in pal["mark"]])
        elif role == "leg":
            for n in SIDES:  # a cuff above the foot
                r = f[n]
                for x in range(r[2]):
                    self.put(r, x, r[3] - 1, shade(self.get(r, x, r[3] - 1), 0.85))
        elif role == "ear":
            x0, y0, w, h = fr
            inner = mix(pal["accent"], pal["nose"], 0.25)
            for y in range(h):
                for x in range(1, w - 1):
                    self.put(fr, x, y, inner)
            if w <= 2 and h >= 1 and c.d == 1:  # the narrow top boxes: inner ear up to the last pixel
                for y in range(1, h):
                    self.put(fr, 0, y, inner)
        elif role == "fin":
            for n in ("left", "right"):  # rays
                r = f[n]
                for x in range(1, r[2], 2):
                    for y in range(r[3]):
                        self.put(r, x, y, shade(self.get(r, x, y), 0.9))
        elif role == "tentacle":
            x0, y0, w, h = fr
            for y in range(1, h, 2):
                self.put(fr, w // 2, y, pal["accent"])
        elif role == "hood":
            x0, y0, w, h = fr
            for y in range(h):
                for x in range(1, w - 1):
                    eye = (x - w * 0.22) ** 2 + (y - h * 0.5) ** 2 < 3 or (x - w * 0.78) ** 2 + (y - h * 0.5) ** 2 < 3
                    self.put(fr, x, y, pal["mark"] if eye and h >= 6 else pal["accent"])
        elif role == "head" and c.eyes:
            self.face(c, f)
        elif role == "muzzle":
            self.muzzle(f)
        elif role == "jaw":
            self.jaw(f)

    def pads(self, r):
        pad = mix(self.pal["nose"], self.pal["mouth"], 0.4)
        w, h = r[2], r[3]
        if h >= 5:  # a foot: a big pad at the heel end and one under each toe
            for y in range(h - 3, h - 1):
                for x in range(1, w - 1):
                    self.put(r, x, y, pad)
            for x in range(0, w, 2 if w > 3 else 1):
                self.put(r, x, 1, pad)
            return
        for y in range(1, h - 1, 2):
            for x in range(1, w - 1, 2):
                self.put(r, x, y, pad)

    def paws(self, f, rows, claws=False, col=None):
        """Hands: the bottom rows of a limb in the paw colour, pads underneath."""
        col = col or self.pal["paw"]
        for n in SIDES:
            r = f[n]
            for y in range(r[3] - rows, r[3]):
                for x in range(r[2]):
                    self.put(r, x, y, [v + self.rng.randint(-3, 3) for v in col])
        self.flat(f["bottom"], col)
        if col is self.pal["paw"]:
            self.pads(f["bottom"])
        if claws:
            fr = f["front"]
            for x in range(0, fr[2], 2):
                self.put(fr, x, fr[3] - 1, self.pal["bone"])

    def underside(self, r):
        pal = self.pal
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                if 1 <= x < w - 1 or w <= 4:
                    col = pal["accent"]
                    if y % 2 == 1:
                        col = mix(col, pal["shadow"], 0.25)
                    self.put(r, x, y, [v + self.rng.randint(-3, 3) for v in col])

    def belly(self, c, r):
        """The pale front, painted across the chest, waist and hips as one shape: a chest and belly patch, or the
        whole front as plates for scaly and finned strains."""
        pal, s = self.pal, self.strain
        full = self.sp["belly"] == "full"
        x0, y0, w, h = r
        for y in range(h):
            gy = int(math.floor(c.y)) + y
            for x in range(w):
                gx = c.x + x + 0.5  # the middle of this texel across the body
                if full:
                    inside = abs(gx) < 3 and gy < 11
                else:
                    half = 3 if gy < 5 else 2 if gy < 9 else 1
                    inside = abs(gx) < half and 1 <= gy < 10
                if not inside:
                    continue
                col = pal["accent"]
                if full and gy % 2 == 1:
                    col = mix(col, pal["shadow"], 0.25)
                self.put(r, x, y, [v + self.rng.randint(-3, 3) for v in col])
                if not full and gy == 5 and s != "bat":  # the line under the chest
                    self.put(r, x, y, mix(pal["accent"], pal["shadow"], 0.35))
                if s == "dark" and c.role == "chest" and (int(gx + 4), gy) in ((2, 1), (2, 2), (2, 3), (5, 1), (5, 2), (5, 3),
                                                                                (5, 4), (5, 5), (3, 1)):
                    self.put(r, x, y, pal["mark"])  # goo running down the chest

    def face(self, c, f):
        """Two-by-two eyes with pupils and a highlight, plus cheek and forehead markings."""
        fr = f["front"]
        pal, sp, s = self.pal, self.sp, self.strain
        for i, (ex, ey, ew, eh) in enumerate(c.eyes):
            inner = ex + ew - 1 if i == 0 else ex  # the pixel column towards the middle of the face
            for y in range(eh):
                for x in range(ex, ex + ew):
                    col, glow = pal["eye"], True
                    if sp["pupil"] == "slit" and x == inner:
                        col, glow = (16, 14, 18), False
                    elif sp["pupil"] == "round" and x == inner and y == eh - 1:
                        col, glow = (16, 14, 18), False
                    elif sp["pupil"] == "round" and x == inner and y == 0:
                        col = (255, 255, 255)
                    self.put(fr, x, ey + y, col, glow=glow)
        x0, y0, w, h = fr
        if s == "tiger":  # cheek stripes and forehead marks
            for y in (5, 7):
                self.put(fr, 0, y, pal["mark"])
                self.put(fr, w - 1, y, pal["mark"])
            for x in (3, 4):
                self.put(fr, x, 0, pal["mark"])
                self.put(fr, x, 1, pal["mark"])
            self.put(fr, 2, 0, pal["mark"])
            self.put(fr, 5, 0, pal["mark"])
        if s == "fox":  # white cheeks under the eyes
            for y in range(5, 8):
                for x in (0, 1):
                    self.put(fr, x, y, pal["tip"])
                    self.put(fr, w - 1 - x, y, pal["tip"])
        if s == "white":  # soft blush
            for x in (1, 6):
                self.put(fr, x, 5, mix(pal["base"], pal["nose"], 0.45))
        if s == "dark":  # a pale mask around the eyes
            for (x, y) in ((0, 3), (7, 3), (0, 4), (7, 4), (3, 4), (4, 4)):
                self.put(fr, x, y, pal["accent"])
        if s in ("deer", "otter"):  # a pale chin and eye rings
            for x in range(1, 7):
                self.put(fr, x, 7, pal["accent"])
        # the chin behind the muzzle is in shadow
        r = f["bottom"]
        for y in range(r[3]):
            for x in range(r[2]):
                self.put(r, x, y, shade(self.get(r, x, y), 0.85))

    def brow_colour(self):
        b = self.pal["base"]
        return mix(b, self.pal["hi"], 0.55) if lum(b) < 70 else shade(b, 0.4)

    def expression(self, r, kind):
        """A transparent 8x8 plate laid over the face: only the pixels that change are painted."""
        pal = self.pal
        base, dark = pal["base"], self.brow_colour()
        if self.strain == "dark":
            base = pal["accent"]  # the mask colour around the eyes
        if kind == "lids":  # closed eyes: lid colour with a lash line underneath
            for (ex, ey, ew, eh) in EYES:
                for x in range(ex, ex + ew):
                    self.put(r, x, ey, base)
                    self.put(r, x, ey + 1, dark)
        elif kind == "face_angry":  # brows slanting down to the middle
            for (x, y) in ((0, 2), (1, 2), (2, 3), (7, 2), (6, 2), (5, 3)):
                self.put(r, x, y, dark)
        elif kind == "face_hurt":  # eyes squeezed shut: > <
            for (ex, ey, ew, eh) in EYES:
                for x in range(ex, ex + ew):
                    for y in range(ey, ey + eh):
                        self.put(r, x, y, base)
            for (x, y) in ((1, 2), (2, 3), (1, 4), (6, 2), (5, 3), (6, 4)):
                self.put(r, x, y, dark)

    def muzzle(self, f):
        """The fixed top of the snout: nose or nostrils, whisker spots, and the upper teeth along its lower edge."""
        pal, sp, s = self.pal, self.sp, self.strain
        teeth = sp["teeth"]
        fr, tp = f["front"], f["top"]
        w, h = fr[2], fr[3]
        if teeth == "beak":
            beak = mix(pal["nose"], pal["bone"], 0.55)
            for r in f.values():
                self.flat(r, beak)
            for x in range(w):
                self.put(fr, x, h // 2, shade(beak, 0.6))
            return
        if s in ("dragon", "shark", "snake"):  # nostrils
            self.put(fr, 0, 0, shade(pal["base"], 0.45))
            self.put(fr, w - 1, 0, shade(pal["base"], 0.45))
            if s == "dragon":  # a ridge of plates along the top
                for y in range(0, tp[3], 2):
                    for x in range(w // 2 - 1, w // 2 + 1):
                        self.put(tp, x, y, shade(pal["base"], 0.75))
        else:  # a nose on the tip, showing on top too
            for x in range(w // 2 - 1, w // 2 + 1):
                self.put(fr, x, 0, pal["nose"])
                self.put(tp, x, tp[3] - 1, pal["nose"])
            if s == "deer":  # a big wet nose
                for x in range(w):
                    self.put(fr, x, 0, pal["nose"])
        # the roof of the mouth, seen when the jaw drops
        self.flat(f["bottom"], shade(pal["mouth"], 0.7))
        bt = f["bottom"]
        for x in range(bt[2]):
            for y in range(bt[3]):
                edge = x in (0, bt[2] - 1) or y == 0
                if edge and (teeth == "row" or teeth in ("fangs", "snake") and y == 0 and x in (0, bt[2] - 1)):
                    self.put(bt, x, y, pal["bone"])
        # upper teeth showing over the lip
        for x in range(w):
            if teeth == "row" and x % 2 == 0 or teeth == "fangs" and x in (0, w - 1) and s in ("dark", "tiger", "bat") \
                    or teeth == "snake" and x in (0, w - 1):
                if h >= 2:
                    self.put(fr, x, h - 1, pal["bone"])
        if teeth == "row":
            for n in ("left", "right"):
                r = f[n]
                for x in range(0, r[2], 2):
                    self.put(r, x, r[3] - 1, pal["bone"])
        if s in ("white", "tiger", "otter", "fox") and h >= 1:  # whisker spots
            for n in ("left", "right"):
                r = f[n]
                for x in range(0, min(3, r[2]), 2):
                    self.put(r, x, r[3] - 1, shade(self.get(r, x, r[3] - 1), 0.7))

    def jaw(self, f):
        """The hinged lower jaw: a darker lip, and inside it a tongue and the lower teeth."""
        pal, teeth = self.pal, self.sp["teeth"]
        for n in SIDES:
            r = f[n]
            for x in range(r[2]):
                self.put(r, x, 0, shade(self.get(r, x, 0), 0.82))
        tp = f["top"]
        self.flat(tp, shade(pal["mouth"], 0.7))
        for y in range(1, tp[3]):  # the tongue
            for x in range(1, tp[2] - 1):
                self.put(tp, x, y, pal["mouth"])
        for x in range(tp[2]):
            for y in range(tp[3]):
                edge = x in (0, tp[2] - 1) or y == 0
                if edge and (teeth == "row" and (x + y) % 2 == 0 or teeth == "fangs" and y == 0 and x in (0, tp[2] - 1)):
                    self.put(tp, x, y, pal["bone"])


def paint_creature(strain, parts, size):
    p = Painter(strain, size)
    for part in parts:
        for c in part.cubes:
            if c.share is None:
                p.cube(c)
    glow = Image.new("RGBA", p.img.size, (0, 0, 0, 0))
    for (x, y) in p.glow:
        glow.putpixel((x, y), p.img.getpixel((x, y)))
    return p.img, glow


def face_crop(strain, parts, img):
    """The head's front face with the snout drawn on, for the mod icon."""
    head = parts[0].cubes[0]
    fx, fy, w, h = faces(head)["front"]
    face = img.crop((fx, fy, fx + w, fy + h))
    snout = next(p for p in parts if p.name == "snout").cubes[0]
    jaw = next((p.cubes[0] for p in parts if p.name == "jaw"), None)
    sx, sy, sw, sh = faces(snout)["front"]
    face.paste(img.crop((sx, sy, sx + sw, sy + sh)), ((w - sw) // 2, h - sh - (1 if jaw else 0)))
    if jaw:
        jx, jy, jw, jh = faces(jaw)["front"]
        face.paste(img.crop((jx, jy, jx + jw, jy + jh)), ((w - jw) // 2, h - jh))
    return face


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
            grow = ""
            if c.grow:
                g = c.grow if isinstance(c.grow, tuple) else (c.grow,)
                grow = ", new CubeDeformation(" + ", ".join(f(v) for v in g) + ")"
            builder += f".texOffs({c.u}, {c.v}).mirror({str(c.mirror).lower()})" \
                       f".addBox({f(c.x)}, {f(c.y)}, {f(c.z)}, {f(c.w)}, {f(c.h)}, {f(c.d)}{grow})"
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
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * GENERATED by tools/gen_assets.py (shapes in tools/creatures.py): do not edit by hand. Change the creature
 * shapes there and re-run it. Textures are pixel art at one texel per model pixel, like a player skin.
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


# ---------------------------------------------------------------------------------------------
# Fitted armour for transformed players
# ---------------------------------------------------------------------------------------------
# A transformed player's armour is rebuilt around the creature's own boxes, so it follows the tapered torso,
# the big forearms and the bent legs instead of floating around them as a human-shaped shell. Every plate
# wears a slice of the standard 64x32 armour texture, so any armour (vanilla, trimmed, dyed, modded) works.

# The standard armour texture: piece -> (u, v, width, height, depth) of its box layout.
ARMOR_TEX = dict(head=(0, 0, 8, 8, 8), hat=(32, 0, 8, 8, 8), body=(16, 16, 8, 12, 4), arm=(40, 16, 4, 12, 4),
                 leg=(0, 16, 4, 12, 4))
ARMOR_SLOTS = ("head", "chest", "legs", "feet")
P_TOP, P_BOTTOM, P_SIDES = 1, 2, 4  # which faces of a plate cube are drawn


class Plate:
    """A plate filling the box lo..hi (in its part's space): rows r0..r1 of a texture piece's sides, stretched to fit.
    top / bottom: "own" (the piece's own cap), "front:<row>" (a patch of its front face starting at that row,
    for caps the texture leaves empty) or None (open)."""

    def __init__(self, lo, hi, piece, rows, mirror=False, top="own", bottom="own"):
        self.lo, self.hi, self.piece, self.rows = lo, hi, piece, rows
        self.mirror, self.top, self.bottom = mirror, top, bottom

    def cubes(self):
        """(u, v, origin, dims, grow, mirror, faces): Minecraft takes the texture from dims and the shape from
        dims plus grow, so a slice of the texture can be stretched over a box of another size."""
        u, v, tw, th, td = ARMOR_TEX[self.piece]
        r0, r1 = self.rows
        dims = (tw, r1 - r0, td)
        origin = tuple((self.lo[i] + self.hi[i]) / 2 - dims[i] / 2 for i in range(3))
        grow = tuple((self.hi[i] - self.lo[i] - dims[i]) / 2 for i in range(3))
        out, faces = [], P_SIDES
        caps = []
        for cap, flag in ((self.top, P_TOP), (self.bottom, P_BOTTOM)):
            if cap == "own" and r0 == 0:
                faces |= flag                      # shares the side cube's texture origin
            elif cap == "own":
                caps.append((u, v, flag))
            elif cap:
                row = int(cap.split(":")[1])
                assert 0 <= row <= th - td, f"{self.piece}: cap rows {row}..{row + td} are off the front face"
                cu = u if flag == P_TOP else u - tw  # the bottom cap reads one box-width further along
                assert cu >= 0, f"{self.piece}: no room for a bottom cap taken from the front"
                caps.append((cu, v + td + row, flag))
        out.append((u, v + r0, origin, dims, grow, self.mirror, faces))
        out += [(cu, cv, origin, dims, grow, self.mirror, flag) for cu, cv, flag in caps]
        return out


def cube_bounds(c):
    g = c.grow if isinstance(c.grow, tuple) else (c.grow,) * 3
    return (c.x - g[0], c.y - g[1], c.z - g[2]), (c.x + c.w + g[0], c.y + c.h + g[1], c.z + c.d + g[2])


def union(cubes):
    b = [cube_bounds(c) for c in cubes]
    return tuple(min(lo[i] for lo, _ in b) for i in range(3)), tuple(max(hi[i] for _, hi in b) for i in range(3))


def cut_y(bounds, y0, y1):
    (x0, _, z0), (x1, _, z1) = bounds
    return (x0, y0, z0), (x1, y1, z1)


def grown(bounds, side, top=None, bottom=None):
    """The box pushed out by side all round, and by top and bottom at its ends (the same as side if not given)."""
    (x0, y0, z0), (x1, y1, z1) = bounds
    top = side if top is None else top
    bottom = side if bottom is None else bottom
    return (x0 - side, y0 - top, z0 - side), (x1 + side, y1 + bottom, z1 + side)


def armour(parts):
    """slot -> {part name: [Plate]} for one creature. Ears, horns, muzzles, tails, wings and claws are left
    bare and poke out of the armour."""
    by = {p.name: p for p in parts}
    out = {slot: {} for slot in ARMOR_SLOTS}

    def add(slot, part, *plates):
        out[slot].setdefault(part, []).extend(plates)

    def role(part, *roles):
        return [c for c in by[part].cubes if c.role in roles]

    # Helmet: the skull (which is drawn bigger than a player's), plus the texture's overlay layer.
    skull = cube_bounds(by["head"].cubes[0])
    add("head", "head", Plate(*grown(skull, 0.75), "head", (0, 8)), Plate(*grown(skull, 1.25), "hat", (0, 8)))

    # Chestplate and the belt of the leggings: one plate each for the chest, the waist and the hips. They meet
    # edge to edge, so the armour steps in at the waist the way the body does.
    torso = role("body", *TORSO)
    for c in torso:
        rows = (int(c.y), int(c.y + c.h))
        first, last = c is torso[0], c is torso[-1]
        # An armour texture has no top to its body, so the shoulders borrow its front. The steps between the
        # plates stay open: a cap there would float wherever the texture leaves the plate below it empty.
        add("chest", "body", Plate(*grown(cube_bounds(c), 1.1, 1.1 if first else 0, 1.1 if last else 0), "body", rows,
                                   top="front:0" if first else None, bottom=None))
        if not first:
            add("legs", "body", Plate(*grown(cube_bounds(c), 0.5, 0, 0.5 if last else 0), "body", rows, top=None, bottom=None))

    for side in ("right", "left"):
        m = side == "left"
        arm, leg = f"{side}_arm", f"{side}_leg"
        # Sleeves: the upper arm takes the shoulder half of the texture, the forearm the lower half. The paw
        # and claws stay free.
        upper = cube_bounds(role(arm, "arm")[0])
        if role(arm, "shoulder"):
            add("chest", arm, Plate(*grown(cube_bounds(role(arm, "shoulder")[0]), 1.0, 1.0, 0), "arm", (0, 3), m, bottom=None),
                Plate(*grown(cut_y(upper, 0, 4), 1.0, 0, 0), "arm", (3, 6), m, top=None, bottom=None))
        else:
            add("chest", arm, Plate(*grown(upper, 1.0, 1.0, 0), "arm", (0, 6), m, bottom=None))
        for c in role(arm, "forearm", "arm_low"):
            lo, hi = cube_bounds(c)
            n = min(6, int(c.h))
            add("chest", arm, Plate(*grown(cut_y((lo, hi), lo[1], lo[1] + n), 1.1 if c.role == "forearm" else 0.9, 0, 0),
                                    "arm", (6, 6 + n), m, top=None, bottom=None))

        shin, foot = f"{side}_shin", f"{side}_foot"
        if shin in by:  # bent legs: thigh plates, a guard over the haunch, a greave on the shin, a boot round the paw
            thigh = role(leg, "thigh")
            add("legs", leg, Plate(*grown(cube_bounds(thigh[0]), 0.5), "leg", (0, 6), m, bottom=None))
            for haunch in thigh[1:]:
                add("legs", leg, Plate(*grown(cube_bounds(haunch), 0.5), "leg", (0, int(haunch.h)), m, bottom=None))
            sb = cube_bounds(by[shin].cubes[0])
            add("legs", shin, Plate(*grown(sb, 0.45), "leg", (6, 12), m, top=None, bottom=None))
            add("feet", shin, Plate(*grown(cut_y(sb, sb[1][1] - 4, sb[1][1]), 0.75), "leg", (6, 10), m, top=None, bottom=None))
            sole = union([c for c in by[foot].cubes if c.role in ("paw", "hoof")])
            add("feet", foot, Plate(*grown(sole, 0.6), "leg", (10, 12), m, top="front:8"))
        elif role(leg, "leg"):  # flat-footed legs
            lb = cube_bounds(role(leg, "leg")[0])
            add("legs", leg, Plate(*grown(lb, 0.5), "leg", (0, 10), m, bottom=None))
            add("feet", leg, Plate(*grown(cut_y(lb, 6, 10), 0.75), "leg", (6, 10), m, top=None, bottom=None),
                Plate(*grown(union(role(leg, "paw")), 0.6), "leg", (10, 12), m, top="front:8"))
        elif "tail_1" in by and by["tail_1"].cubes[0].w >= 6:
            # a serpent: the leggings become a skirt of plates round the top of the tail, one leg's worth a side
            (x0, y0, z0), (x1, y1, z1) = cube_bounds(by["tail_1"].cubes[0])
            half = ((x0 - 0.5, y0, z0 - 0.5), (0, y1, z1 + 0.5)) if side == "right" else ((0, y0, z0 - 0.5), (x1 + 0.5, y1, z1 + 0.5))
            add("legs", "tail_1", Plate(*half, "leg", (0, int(y1 - y0)), m, bottom=None))
    return out


def java_armour(strain, parts):
    by = {p.name: p for p in parts}

    def path(name):
        chain = []
        while name != "root":
            chain.append(name)
            name = by[name].parent
        return list(reversed(chain))

    faces = {P_TOP: "TOP", P_BOTTOM: "BOTTOM", P_SIDES: "SIDES", P_TOP | P_SIDES: "TOP_SIDES",
             P_BOTTOM | P_SIDES: "BOTTOM_SIDES", P_TOP | P_BOTTOM | P_SIDES: "ALL"}
    lines = [f"    private static void {strain}(Builder b, EquipmentSlot slot) {{", "        switch (slot) {"]
    for slot, plated in armour(parts).items():
        lines.append(f"            case {slot.upper()} -> {{")
        needed = []  # every plated part and the parts it hangs from, parents first
        for name in plated:
            chain = path(name)
            for i in range(1, len(chain) + 1):
                if chain[:i] not in needed:
                    needed.append(chain[:i])
        for chain in sorted(needed, key=len):
            p = by[chain[-1]]
            lines.append(f"                b.part(\"{'/'.join(chain)}\", " + ", ".join(f(v) for v in (*p.pivot, *p.rot)) + ");")
            for plate in plated.get(p.name, ()):
                for u, v, origin, dims, grow, mirror, fc in plate.cubes():
                    lines.append(f"                b.cube({u}, {v}, " + ", ".join(f(x) for x in origin) + ", "
                                 + ", ".join(str(d) for d in dims) + ", " + ", ".join(f(x) for x in grow)
                                 + f", {str(mirror).lower()}, {faces[fc]});")
        lines.append("            }")
    lines += ["            default -> { }", "        }", "    }"]
    return "\n".join(lines)


def write_armour_java(path):
    blocks = [java_armour(strain, build()) for strain, build in CREATURES.items()]
    cases = "\n".join(f"            case {s.upper()} -> {s}(b, slot);" for s in CREATURES)
    nl = "\n"
    src = f"""package com.latexoutbreak.client.model;

import com.latexoutbreak.infection.Strain;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * GENERATED by tools/gen_assets.py (see "Fitted armour" in tools/creatures.py): do not edit by hand.
 *
 * Armour for transformed players, rebuilt around each creature's own boxes. Every cube wears a slice of the
 * standard 64x32 armour texture, stretched to fit, so any armour texture works. The parts carry the same names
 * as the creature's ({{@link BeastModels}}), so the body's pose can be copied on part by part.
 */
public final class BeastArmorModels {{
    /** One armour piece: its part tree, and the paths of its parts ("right_leg/right_shin"), parents first. */
    public record Fit(ModelPart root, String[] paths) {{ }}

    // The model's y axis points down: the face Minecraft calls DOWN is the one on top.
    private static final Set<Direction> TOP = EnumSet.of(Direction.DOWN);
    private static final Set<Direction> BOTTOM = EnumSet.of(Direction.UP);
    private static final Set<Direction> SIDES = EnumSet.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST);
    private static final Set<Direction> TOP_SIDES = EnumSet.complementOf(EnumSet.of(Direction.UP));
    private static final Set<Direction> BOTTOM_SIDES = EnumSet.complementOf(EnumSet.of(Direction.DOWN));
    private static final Set<Direction> ALL = EnumSet.allOf(Direction.class);

    /** The piece a form wears in an armour slot. Empty (no parts) if that form has nowhere to wear it. */
    public static Fit create(Strain strain, EquipmentSlot slot) {{
        Builder b = new Builder();
        switch (strain) {{
{cases}
            default -> {{ }}
        }}
        return b.build();
    }}

{nl.join(blocks)}

    private static final class Builder {{
        private final List<String> paths = new ArrayList<>();
        private final Map<String, PartPose> poses = new HashMap<>();
        private final Map<String, List<ModelPart.Cube>> cubes = new HashMap<>();
        private String current;

        void part(String path, float x, float y, float z, float xRot, float yRot, float zRot) {{
            paths.add(path);
            poses.put(path, PartPose.offsetAndRotation(x, y, z, xRot, yRot, zRot));
            cubes.put(path, new ArrayList<>());
            current = path;
        }}

        /** A box whose texture comes from (w, h, d) at (u, v) and whose shape is that box pushed out by grow. */
        void cube(int u, int v, float x, float y, float z, int w, int h, int d, float growX, float growY, float growZ,
                  boolean mirror, Set<Direction> faces) {{
            cubes.get(current).add(new ModelPart.Cube(u, v, x, y, z, w, h, d, growX, growY, growZ, mirror, 64, 32, faces));
        }}

        Fit build() {{
            return new Fit(node(""), paths.toArray(String[]::new));
        }}

        private ModelPart node(String path) {{
            String prefix = path.isEmpty() ? "" : path + "/";
            Map<String, ModelPart> children = new HashMap<>();
            for (String p : paths) {{
                if (p.startsWith(prefix) && p.indexOf('/', prefix.length()) < 0) children.put(p.substring(prefix.length()), node(p));
            }}
            ModelPart part = new ModelPart(path.isEmpty() ? List.of() : cubes.get(path), children);
            if (!path.isEmpty()) {{
                part.setInitialPose(poses.get(path));
                part.loadPose(poses.get(path));
            }}
            return part;
        }}
    }}

    private BeastArmorModels() {{ }}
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
