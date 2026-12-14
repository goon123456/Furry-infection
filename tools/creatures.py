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
    def __init__(self, x, y, z, w, h, d, role, mirror=False, share=None):
        for v in (w, h, d):  # whole-pixel sizes keep every face edge on a whole texel
            assert abs(v - round(v)) < 1e-6, f"{role}: size {v} is not a whole pixel"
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
    """Left-side copies of right_* parts, sharing their texture space (like the arms of a classic skin)."""
    out = []
    for p in parts:
        cubes = [Cube(-(c.x + c.w), c.y, c.z, c.w, c.h, c.d, c.role, mirror=not c.mirror, share=c.share or c)
                 for c in p.cubes]
        out.append(Part(p.name.replace("right_", "left_"), p.parent.replace("right_", "left_"),
                        (-p.pivot[0], p.pivot[1], p.pivot[2]), (p.rot[0], -p.rot[1], -p.rot[2]), cubes))
    return out


def sym(*parts):
    return list(parts) + mirror_parts(parts)


# ---- head --------------------------------------------------------------------------------------

# Short block snouts on the front of the 8x8x8 head: width, height, length. They sit on the chin, under the eyes.
SNOUTS = {
    "canine":  (4, 3, 3),
    "fox":     (4, 2, 4),
    "feline":  (4, 2, 1),
    "tiger":   (4, 2, 2),
    "pug":     (4, 2, 1),
    "otter":   (4, 2, 2),
    "reptile": (4, 3, 4),
    "shark":   (6, 3, 3),
    "snake":   (4, 2, 3),
    "deer":    (4, 3, 3),
    "beak":    (2, 2, 1),
}

EYES = [(1, 3, 2, 2), (5, 3, 2, 2)]  # x, y, w, h on the 8x8 face
# Painted faces laid over the eyes, a quarter pixel in front of the head; the model shows one at a time.
EXPRESSIONS = ("lids", "face_angry", "face_hurt")


def head(muzzle="canine"):
    cranium = Cube(-4, -8, -4, 8, 8, 8, "head")
    cranium.eyes = EYES
    parts = [Part("head", "root", cubes=[cranium]), Part("hat", "root")]
    w, h, L = SNOUTS[muzzle]
    parts.append(Part("snout", "head", cubes=[box(-w / 2, -h, -4 - L, w / 2, 0, -4, "muzzle")]))
    for name in EXPRESSIONS:
        parts.append(Part(name, "head", cubes=[Cube(-4, -8, -4.25, 8, 8, 0, name)]))
    return parts


def ears(shape, pivot, roll, pitch=0.0, role="ear"):
    """Flat block ears, one pixel thick."""
    if shape == "pointed":      # canine
        cubes = [cbox(0, -2, 0, 3, 2, 1, role), cbox(0, -3, 0, 2, 1, 1, role), cbox(0, -4, 0, 1, 1, 1, role)]
    elif shape == "tall":       # fox, bat
        cubes = [cbox(0, -3, 0, 3, 3, 1, role), cbox(0, -5, 0, 2, 2, 1, role), cbox(0, -6, 0, 1, 1, 1, role)]
    elif shape == "cat":
        cubes = [cbox(0, -2, 0, 3, 2, 1, role), cbox(0, -3, 0, 1, 1, 1, role)]
    elif shape == "round":      # tiger
        cubes = [cbox(0, -2, 0, 3, 2, 1, role)]
    elif shape == "button":     # otter
        cubes = [cbox(0, -2, 0, 2, 2, 1, role)]
    elif shape == "leaf":       # deer: sticks out sideways
        cubes = [box(-4, -1, -0.5, 0, 1, 0.5, role), box(-5, -0.5, -0.5, -4, 0.5, 0.5, role)]
    else:
        raise ValueError(shape)
    if role == "ear_tipped":  # dark tips on the top two boxes
        for i, c in enumerate(cubes):
            c.role = "ear_tip" if i >= len(cubes) - 2 else "ear"
    return sym(Part("right_ear", "head", pivot, (pitch, 0, -roll), cubes))


# ---- body --------------------------------------------------------------------------------------

def body():
    return Part("body", "root", cubes=[Cube(-4, 0, -2, 8, 12, 4, "torso")])


def arms(slim=False):
    w = 3 if slim else 4
    return sym(Part("right_arm", "root", (-5, 2, 0), cubes=[Cube(-w + 1, -2, -2, w, 12, 4, "arm")]))


def legs(kind):
    """Straight player legs with painted paws or hooves, bent animal legs with a big clawed foot, or none."""
    if kind == "none":  # snakes and squids replace their legs with a tail or tentacles
        return [Part("right_leg", "root", (-1.9, 12, 0)), Part("left_leg", "root", (1.9, 12, 0))]
    if kind in ("straight", "hooves"):
        role = "leg" if kind == "straight" else "hoof_leg"
        return sym(Part("right_leg", "root", (-1.9, 12, 0), cubes=[Cube(-2, 0, -2, 4, 12, 4, role)]))
    foot = [box(-2, 0, -4, 2, 2, 1, "paw")]
    for x in (-2, -0.5, 1):
        foot.append(box(x, 1, -5, x + 1, 2, -4, "toe"))
    return sym(
        # the thigh starts a pixel above the hip so its tilted top stays tucked inside the body
        Part("right_leg", "root", (-1.9, 12, 0), cubes=[cbox(0, -1, 0, 4, 7, 4, "thigh")]),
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
    """Flat membrane wings on the upper back with finger bones: (length, height) of the inner and outer halves."""
    (il, ih), (ol, oh) = inner, outer
    inner_c = [box(-il, -1, 0, 0, 0, 1, "wing_bone"), box(-il, 0, 0.5, 0, ih, 0.5, "membrane")]
    outer_c = [box(-ol, -1, 0, 0, 0, 1, "wing_bone"), box(-ol, 0, 0.5, 0, oh, 0.5, "membrane")]
    for i in range(1, fingers):
        x = round(-ol * i / fingers)
        outer_c.append(box(x - 1, 0, 0, x, oh - 1, 1, "wing_bone"))
    outer_c.append(box(-ol - 1, -2, 0, -ol, -1, 1, "claw"))
    return sym(
        Part("right_wing", "body", (-1, pivot_y, 2), (0, fold_yaw, 0), inner_c),
        Part("right_wing_tip", "right_wing", (-il + 0.5, 0, 0), (0, 0.5, 0), outer_c),
    )


def anthro(muzzle, ear=None, legs_kind="digi", slim=False):
    parts = head(muzzle) + [body()] + arms(slim) + legs(legs_kind)
    if ear:
        parts += ears(*ear)
    return parts


# ---------------------------------------------------------------------------------------------
# The creatures
# ---------------------------------------------------------------------------------------------

def dark():
    parts = anthro("canine", ("pointed", (-2.5, -8, 0.5), 0.15))
    parts[0].cubes.append(box(-1, -9, -2, 1, -8, 3, "head"))  # a crest of goo along the skull
    parts += tail([(3, 4, 3, 0, "tail"), (4, 4, 4, -0.15, "tail"), (3, 4, 3, -0.15, "tail"),
                   (2, 3, 2, -0.12, "tail_tip")], first_pitch=1.0)
    return parts


def white():
    parts = anthro("feline", ("cat", (-2.5, -8, 0.5), 0.25), slim=True)
    parts += tail([(2, 4, 2, 0, "tail"), (2, 4, 2, -0.3, "tail"), (2, 4, 2, -0.3, "tail"), (2, 3, 2, -0.3, "tail_tip")],
                  first_pitch=1.15)
    return parts


def shark():
    parts = anthro("shark", None, "straight")
    parts.append(Part("dorsal_fin", "body", (0, 4, 2), (-0.6, 0, 0),
                      [cbox(0, -2, 1.5, 1, 2, 3, "fin"), cbox(0, -4, 2, 1, 2, 2, "fin"), cbox(0, -5, 2.5, 1, 1, 1, "fin")]))
    parts += sym(Part("right_arm_fin", "right_arm", (-3, 4, 1), (0.5, 0, 0),
                      [box(-1, 0, 0, 0, 4, 3, "fin"), box(-1, 4, 1, 0, 5, 3, "fin")]))
    tl = tail([(4, 4, 4, 0, "tail"), (3, 4, 3, 0.05, "tail"), (3, 4, 3, 0.1, "tail"), (2, 3, 2, 0.1, "tail")],
              first_pitch=1.2)
    tl.append(Part("tail_fin", "tail_4", (0, 2.5, 0), (0, 0, 0),
                   [box(-0.5, -1, -1, 0.5, 4, 1, "fin"), box(-0.5, -1, 1, 0.5, 2, 3, "fin"),
                    box(-0.5, -2, -2, 0.5, 0, 0, "fin")]))
    return parts + tl


def fox():
    parts = anthro("fox", ("tall", (-2.5, -8, 0.5), 0.2, 0, "ear_tipped"), slim=True)
    parts += tail([(3, 3, 3, 0, "tail"), (4, 4, 4, -0.2, "tail"), (5, 4, 5, -0.15, "tail"),
                   (4, 4, 4, -0.12, "tail_tip"), (2, 2, 2, -0.1, "tail_tip")], first_pitch=1.1)
    return parts


def tiger():
    parts = anthro("tiger", ("round", (-3, -8, 0.5), 0.15))
    parts += tail([(2, 4, 2, 0, "tail"), (2, 4, 2, -0.2, "tail"), (2, 4, 2, -0.2, "tail"), (2, 4, 2, -0.2, "tail"),
                   (2, 3, 2, -0.2, "tail_tip")], first_pitch=1.1)
    return parts


def dragon():
    parts = anthro("reptile", None)
    parts.append(Part("spines", "body", cubes=[cbox(0, y, 2.5, 1, 2, 1, "bone") for y in (2.5, 5.5, 8.5)]))
    parts += sym(
        Part("right_horn", "head", (-2.5, -8, 1.5), (-0.75, 0, -0.2), [cbox(0, -3, 0, 2, 3, 2, "bone")]),
        Part("right_horn_tip", "right_horn", (0, -3, 0), (-0.45, 0, 0), [cbox(0, -3, 0, 1, 3, 1, "bone")]),
    )
    parts += sym(Part("right_ear", "head", (-4, -5, 1), (0, 0.4, -0.3),
                      [box(-1, -1, 0, 0, 1, 3, "membrane_ear"), box(-1, -2, 0, 0, -1, 2, "bone")]))
    parts += wings((8, 8), (9, 7), 0.85)
    parts += tail([(4, 4, 4, 0, "tail"), (4, 4, 4, -0.08, "tail"), (3, 4, 3, -0.08, "tail"), (3, 4, 3, -0.08, "tail"),
                   (2, 4, 2, -0.08, "tail"), (2, 3, 2, -0.05, "tail")], first_pitch=1.15)
    parts.append(Part("tail_spade", "tail_6", (0, 2, 0), cubes=[box(-2, 0, -0.5, 2, 2, 0.5, "bone"),
                                                                box(-1, 2, -0.5, 1, 3, 0.5, "bone")]))
    return parts


def bat():
    parts = anthro("pug", ("tall", (-2.5, -8, 0.5), 0.35), slim=True)
    parts[0].cubes.append(box(-1.5, -9, -1, 1.5, -8, 2, "head"))  # a tuft of fur
    parts += wings((6, 7), (6, 6), 0.85, fingers=4)
    parts += tail([(2, 2, 2, 0, "tail"), (1, 2, 1, -0.2, "tail_tip")], first_pitch=0.8)
    return parts


def snake():
    parts = anthro("snake", None, "none", slim=True)
    parts.append(Part("hood", "head", (0, -1, 4), (0.15, 0, 0),
                      [box(-6, -7, 0, 6, 0, 1, "hood"), box(-5, -8, 0, 5, -7, 1, "hood"), box(-4, 0, 0, 4, 3, 1, "hood")]))
    # The upright torso flows into a long tail lying along the ground behind the snake.
    segs = [(6, 9, 4, 0.0), (6, 6, 4, 1.2), (5, 5, 3, 0.37), (5, 5, 3, 0.0), (4, 5, 2, 0.0),
            (3, 5, 2, 0.0), (2, 4, 1, 0.0), (1, 3, 1, 0.0)]
    parent, piv = "body", (0, 11.5, 0)
    for i, (w, h, d, pitch) in enumerate(segs):
        name = f"tail_{i + 1}"
        parts.append(Part(name, parent, piv, (pitch, 0, 0),
                          [cbox(0, 0, 0, w, h, d, "tail_tip" if i == len(segs) - 1 else "tail")]))
        parent, piv = name, (0, h - 0.5, 0)
    return parts


def squid():
    parts = anthro("beak", None, "none")
    parts.append(Part("mantle", "head", cubes=[cbox(0, -10, 0.5, 8, 2, 7, "mantle"), cbox(0, -12, 1, 6, 2, 5, "mantle"),
                                               cbox(0, -13, 1.5, 4, 1, 3, "mantle"),
                                               *pair(box(4, -11, 0, 6, -8, 3, "fin"))]))
    for i, x in enumerate((-3, -1, 1, 3)):
        parts.append(Part(f"hair_{i}", "head", (x, -5, 4.5), (0.35, 0, 0),
                          [cbox(0, 0, 0, 2, 4, 2, "tentacle"), cbox(0, 4, 0, 1, 2, 1, "tentacle")]))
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
    parts = anthro("deer", ("leaf", (-4, -6, 0), 0.3), "hooves", slim=True)
    parts += sym(
        Part("right_antler", "head", (-2, -8, 0.5), (0, 0, -0.35), [cbox(0, -5, 0, 1, 5, 1, "bone")]),
        Part("right_antler_branch", "right_antler", (0, -4.5, 0), (0, 0, -0.7), [cbox(0, -4, 0, 1, 4, 1, "bone")]),
        Part("right_antler_tine", "right_antler", (0, -2, 0), (-0.6, 0, 0.5), [cbox(0, -3, 0, 1, 3, 1, "bone")]),
        Part("right_antler_tine2", "right_antler_branch", (0, -2, 0), (0.6, 0, 0.6), [cbox(0, -2, 0, 1, 2, 1, "bone")]),
    )
    parts += tail([(3, 2, 2, 0, "tail_tip"), (2, 2, 1, -0.2, "tail_tip")], first_pitch=0.4)
    return parts


def otter():
    """Small, round and soft: a stubby muzzle, button ears and a thick tapering rudder tail."""
    parts = anthro("otter", ("button", (-3, -8, 0.5), 0.4), "straight", slim=True)
    parts += tail([(4, 4, 3, 0, "tail"), (4, 4, 2, -0.15, "tail"), (3, 4, 2, -0.15, "tail"),
                   (2, 3, 1, -0.1, "tail_tip")], first_pitch=1.25)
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


FUR = {"head", "torso", "arm", "leg", "hoof_leg", "thigh", "shin", "tail", "ear", "mantle", "hood", "tentacle", "fin",
       "muzzle"}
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

    def fur(self, r, face, col, role):
        """A face of fur or goo with the strain's markings."""
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                n = self.rng.randint(-4, 4)
                c, glow = [v + n for v in col], False
                m = self.marking(role, face, x, y, w, h)
                if m is not None:
                    c, glow = m, self.glow_marks
                self.put(r, x, y, c, glow=glow)

    def marking(self, role, face, x, y, w, h):
        """Strain patterns: stripes, spots, scales... Returns a colour or None."""
        s, pal = self.strain, self.pal
        if role not in FUR or role == "muzzle":
            return None
        if s == "tiger" and face in SIDES and role not in ("ear",):
            if role == "head" and face == "front":
                return None
            if y % 4 == 1:  # dashes reaching in from both edges, like painted stripes
                n = max(1, w // 4) + (y // 4) % 2
                if x < n or x >= w - n:
                    return pal["mark"]
        if s == "tiger" and role == "head" and face == "top" and x % 3 == 1 and 1 <= y < h - 2:
            return pal["mark"]
        if s == "deer" and role in ("torso", "thigh", "leg", "hoof_leg") and face in ("back", "left", "right", "top"):
            if x % 3 == 1 and y % 3 == 1 and (x // 3 + y // 3) % 2 == 0 and y < h - 3:
                return pal["mark"]
        if s == "snake" and face in ("back", "top") and role in ("torso", "tail", "hood", "head"):
            p = max(4, min(8, w))
            cx, yy = (w - 1) / 2, y % p
            if abs(abs(x - cx) + abs(yy - (p - 1) / 2) - p / 2.6) < 0.6:
                return pal["mark"]
        if s in ("snake", "dragon") and face != "bottom" and x % 2 == 0 and y % 2 == (x // 2) % 2:
            return shade(pal["base"], 0.88)
        if s == "squid" and self.rng.random() < 0.05:
            return pal["mark"]
        if s == "otter" and face in ("back", "left", "right", "top") and (x * 7 + y * 13) % 17 == 0:
            return pal["mark"]
        if s == "shark" and face in ("left", "right") and role in ("torso", "tail", "head", "arm", "leg") and y > h * 0.6:
            return pal["accent"]
        if s == "dark" and self.rng.random() < 0.015:  # glints in the goo
            return pal["hi"]
        if s == "fox" and role in ("arm", "shin", "leg") and y >= h // 2:  # black socks
            return pal["mark"]
        return None

    # -- cubes --
    def cube(self, c):
        f = faces(c)
        pal, s, role = self.pal, self.strain, c.role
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
        if role in ("membrane", "membrane_ear"):
            for n, r in f.items():
                self.flat(r, pal["membrane"])
                if n in ("front", "back"):
                    for x in range(0, r[2], 3):
                        for y in range(r[3]):
                            self.put(r, x, y, shade(pal["membrane"], 0.8))
            return
        if role == "wing_bone":
            for r in f.values():
                self.flat(r, pal["shadow"])
            return
        if role in ("paw", "toe"):
            for n, r in f.items():
                self.flat(r, pal["paw"])
            if role == "toe":  # a claw on the tip of each toe
                self.put(f["front"], 0, 0, pal["bone"])
            else:
                self.pads(f["bottom"])
            return
        if role in ("tail_tip", "ear_tip"):
            for n, r in f.items():
                self.flat(r, pal["tip"] if role == "tail_tip" else pal["mark"])
            return

        col = pal["accent"] if role == "muzzle" and self.sp["muzzle_light"] else base
        if role == "fin" and s == "squid":
            col = pal["accent"]
        for n, r in f.items():
            self.fur(r, n, col, role)

        fr = f["front"]
        if role == "torso":
            self.belly(fr)
            if s == "shark":
                self.belly(f["bottom"], full=True)
        elif role == "tail" and self.sp["belly"] == "full":
            self.belly(fr, full=True)
        elif role == "arm":
            self.paws(f, 3, claws=True)
        elif role == "leg":
            self.paws(f, 2, claws=True)
        elif role == "hoof_leg":
            self.paws(f, 2, col=shade(pal["paw"], 0.8))
            for y in range(fr[3] - 2, fr[3]):
                self.put(fr, fr[2] // 2, y, shade(pal["paw"], 0.5))
        elif role == "shin" and s == "fox":
            pass
        elif role == "ear":
            x0, y0, w, h = fr
            for y in range(1, h):
                for x in range(1, w - 1):
                    self.put(fr, x, y, mix(pal["accent"], pal["nose"], 0.25))
        elif role == "tentacle":
            x0, y0, w, h = fr
            for y in range(1, h, 2):
                self.put(fr, w // 2, y, pal["accent"])
        elif role == "hood":
            x0, y0, w, h = fr
            for y in range(1, h - 1):
                for x in range(2, w - 2):
                    eye = (x - w * 0.3) ** 2 + (y - h * 0.4) ** 2 < 3 or (x - w * 0.7) ** 2 + (y - h * 0.4) ** 2 < 3
                    self.put(fr, x, y, pal["mark"] if eye else pal["accent"])
        elif role == "head" and c.eyes:
            self.face(c, f)
        elif role == "muzzle":
            self.muzzle(f)

    def pads(self, r):
        pad = mix(self.pal["nose"], self.pal["mouth"], 0.4)
        for y in range(1, r[3] - 1, 2):
            for x in range(1, r[2] - 1, 2):
                self.put(r, x, y, pad)

    def paws(self, f, rows, claws=False, col=None):
        """Hands and feet: the bottom rows of a limb in the paw colour, pads underneath, claws on the front."""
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

    def belly(self, r, full=None):
        """The pale front: a chest and belly patch, or the full front for scaly and finned strains."""
        pal, s = self.pal, self.strain
        full = self.sp["belly"] == "full" if full is None else full
        x0, y0, w, h = r
        for y in range(h):
            for x in range(w):
                if full:
                    inside = 1 <= x < w - 1 or w <= 4
                else:
                    inset = 1 if y < 5 else 2  # a broad chest narrowing to the belly
                    inside = inset <= x < w - inset and 1 <= y < h - 2
                if not inside:
                    continue
                col = pal["accent"]
                if full and s in ("snake", "dragon", "shark") and y % 2 == 1:
                    col = mix(col, pal["shadow"], 0.25)
                self.put(r, x, y, [v + self.rng.randint(-3, 3) for v in col])
        if not full and w >= 8 and s != "bat":  # the line under the chest
            for x in (2, 3, 4, 5):
                self.put(r, x, 5, mix(self.get(r, x, 5), pal["shadow"], 0.35))
        if s == "bat":  # a fluffy ruff with a ragged edge
            for x in range(1, w - 1):
                self.put(r, x, 5, pal["accent"] if x % 2 else pal["base"])
        if s == "dark":  # goo running down the chest
            for x, n in ((2, 4), (5, 6), (3, 2)):
                for y in range(n):
                    self.put(r, x, y, pal["mark"])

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
        if s == "shark":  # gills on the sides of the head
            for n in ("left", "right"):
                r = f[n]
                for gx in (r[2] - 2, r[2] - 4):
                    for y in (4, 5, 6):
                        self.put(r, gx, y, shade(pal["base"], 0.6))
        if s == "dark":  # a pale mask around the eyes
            for (x, y) in ((0, 3), (7, 3), (0, 4), (7, 4), (3, 4), (4, 4)):
                self.put(fr, x, y, pal["accent"])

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
        else:  # a nose on the tip, showing on top too
            for x in range(w // 2 - 1, w // 2 + 1):
                self.put(fr, x, 0, pal["nose"])
                self.put(tp, x, tp[3] - 1, pal["nose"])
        if s == "shark":  # only the underside is pale
            self.flat(f["bottom"], pal["accent"])
        # the mouth: a dark line along the bottom row, front and sides, with teeth showing
        mouth = shade(pal["mouth"], 0.6)
        if h >= 2:
            for x in range(w):
                tooth = teeth == "row" and x % 2 == 0 or teeth == "fangs" and x in (0, w - 1) and s in ("dark", "tiger", "bat") \
                        or teeth == "snake" and x in (0, w - 1)
                self.put(fr, x, h - 1, pal["bone"] if tooth else mouth)
            for n in ("left", "right"):
                r = f[n]
                for x in range(r[2]):
                    self.put(r, x, r[3] - 1, pal["bone"] if teeth == "row" and x % 2 == 0 else mouth)
        if s in ("white", "tiger", "otter", "fox") and h >= 2:  # whisker spots
            for x in (0, w - 1):
                self.put(fr, x, h - 2, shade(self.get(fr, x, h - 2), 0.7))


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
    sx, sy, sw, sh = faces(snout)["front"]
    face.paste(img.crop((sx, sy, sx + sw, sy + sh)), ((w - sw) // 2, h - sh))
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
