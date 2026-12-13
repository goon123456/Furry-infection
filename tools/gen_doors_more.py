#!/usr/bin/env python3
"""Builds the textures, models and data for the second batch of doors.

    python3 tools/gen_doors_more.py

Covers the iris, jaw, vault, containment cell, airlock and elevator doors (big doors drawn by BigDoorRenderer), the
floor hatch (HatchRenderer) and the revolving door (RevolvingDoorRenderer). Same conventions as gen_doors.py: models
face north with the side the door was placed from at +z, +x to the right, 16 model pixels per block. Pictures are HD
canvases (hd.py, 64 texels per block, anti-aliased) drawn in model-pixel coordinates (y down); model coordinates have
y up. Round parts are flat faces with the circle cut out of the picture, joined by 16-sided walls (tube()), so their
outlines stay smooth. Run it after gen_facility.py and gen_doors.py. Needs Pillow and numpy.
"""
import math

import numpy as np

from gen_doors import (CUTOUT_MIPPED, box, boxed, door_states, edge_tex, plain, save_icon, slab_faces, tube, write_model)
from gen_facility import BLACK, HAZARD, HORIZONTAL, RED, STEEL_HI, STEEL_LO, el, loot_self, shaped, shapeless, states, t
from hd import HD, tint

CHROME = (186, 192, 200)
GUNMETAL = (58, 62, 70)
DEEP_RED = (170, 34, 30)
AMBER = (255, 170, 40)
GREEN = (46, 170, 84)

CUTOUT = "minecraft:cutout"
TRANSLUCENT = "minecraft:translucent"


def model_with(name, textures, elements, render_type=CUTOUT, parent="minecraft:block/block"):
    write_model(name, textures, elements, parent, render_type)


def quad(frm, to, tex, tw, th, ox=0, oy=0, shift=(0, 0), both=True):
    """A thin plate showing its part of a tw x th picture on the front (south) and, mirrored, on the back (north)."""
    return box(frm, to, tex, tex, tex, tw, th, ox, oy, faces="sn" if both else "s", shift=shift)


def face(frm, to, tex, tw, th, side, ox=0, oy=0, shift=(0, 0)):
    """A single flat face (side "s" or "n") at one depth, showing its part of a tw x th picture."""
    return box(frm, to, tex, tex, tex, tw, th, ox, oy, faces=side, shift=shift)


def accent(secure):
    return DEEP_RED if secure else HAZARD


def metal(name, base, seed, horizontal=False, amp=0.08):
    c = HD(seed=seed)
    c.brushed(0, 0, 16, 16, base, horizontal=horizontal, amp=amp)
    c.grime(0.06)
    c.save(f"block/{name}")
    return t(f"block/{name}")


def chrome_tex(name, seed, base=CHROME):
    """Polished metal for round parts: bright bands that read as a curved surface."""
    c = HD(seed=seed)
    c.brushed(0, 0, 16, 16, base, horizontal=False, amp=0.06)
    c.shade(1, 1 + 0.22 * np.cos(c.X / 16 * math.pi * 2 + 0.8))
    c.save(f"block/{name}")
    return t(f"block/{name}")


def trim_tex(name, secure, seed):
    c = HD(seed=seed)
    c.stripes(0, 0, 16, 16, accent(secure), (34, 34, 38), 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO, 0.6)
    c.grime(0.12)
    c.save(f"block/{name}")
    return t(f"block/{name}")


def trims(c, r, z_front, z_back, depth=1, side=2, top=2):
    """Frame strips in front of and behind a 2x2 door's panels: left and right jambs and a header."""
    els = []
    for z0 in (z_front, z_back - depth):
        if c == 0:
            els.append(boxed([0, 0, z0], [side, 16, z0 + depth], "#trim"))
        if c == 1:
            els.append(boxed([16 - side, 0, z0], [16, 16, z0 + depth], "#trim"))
        if r == 1:
            els.append(boxed([0, 16 - top, z0], [16, 16, z0 + depth], "#trim"))
    return els


def holed_frame(name, textures, size, cx, cy, radius, z0, z1, extra=None):
    """Block models for a square slab of size x size blocks with a round hole: front and back faces (the hole is cut
    out of the picture), outer side faces and a 16-sided wall lining the hole, put in the block holding the centre."""
    n = size
    for c in range(n):
        for r in range(n):
            ox, oy = c * 16, r * 16
            els = [face([ox, oy, z1], [ox + 16, oy + 16, z1], "#front", 16 * n, 16 * n, "s", ox, oy),
                   face([ox, oy, z0], [ox + 16, oy + 16, z0], "#front", 16 * n, 16 * n, "n", ox, oy)]
            els += slab_faces(c, r, n, n, z0, z1, "#edge")
            if ox <= cx < ox + 16 and oy <= cy < oy + 16:
                els += tube(cx - ox, cy - oy, radius + 0.5, z0, z1, "#edge")
            if extra:
                els += extra(c, r)
            model_with(f"{name}_frame_{c}_{r}", textures, els, CUTOUT_MIPPED)
    door_states(name, n, n, lambda c, r, w, o: f"{name}_frame_{c}_{r}")


# ---- iris door (3x3) -----------------------------------------------------------------------------------------

IRIS_R = 17          # hole radius
BLADE_R = 19         # blade reach (overlaps the plate)
BLADE_HALF = 25      # degrees either side of straight up


def iris_frame_tex(secure):
    c = HD(48, 48, seed=500 + secure)
    base = (96, 102, 112) if not secure else (80, 82, 92)
    c.panel(0, 0, 48, 48, base, r=1.0)
    acc = accent(secure)
    ang = c.angle(24, 24)
    c.fill(c.ring(24, 24, IRIS_R + 4, IRIS_R + 5.4), tint(base, 1.3))
    c.fill(c.ring(24, 24, IRIS_R + 4.6, IRIS_R + 5.4), tint(base, 0.7), 0.6)
    band = c.ring(24, 24, IRIS_R + 0.8, IRIS_R + 4)
    c.fill(band, (36, 36, 40))
    c.fill(band * ((np.floor(ang / 15) % 2) == 0), acc)
    c.shade(band, 1 + 0.2 * np.cos(np.radians(ang + 135)))
    c.fill(c.ring(24, 24, IRIS_R, IRIS_R + 0.8), (26, 28, 32))
    for k in range(12):
        a = math.radians(k * 30 + 15)
        c.rivet(24 + math.cos(a) * 23.2, 24 + math.sin(a) * 23.2, 0.6)
    for x, y in ((3.5, 3.5), (44.5, 3.5), (3.5, 44.5), (44.5, 44.5)):
        c.bolt_hex(x, y, 1.3)
    c.grime(0.12, cell=6)
    c.scratches(10)
    c.erase(c.disc(24, 24, IRIS_R))
    return c


def iris_blade_tex(secure):
    """32x32 picture of blade 0 (pointing up from the centre), u across x -8.1..8.1, v down from y 19 to 0."""
    c = HD(32, 32, seed=510 + secure)
    base = (128, 136, 148) if not secure else (112, 104, 108)
    x = -8.1 + c.X / 32 * 16.2
    y = 19 - c.Y / 32 * 19
    r = np.hypot(x, y)
    a = np.degrees(np.arctan2(y, x))
    blade = ((r <= BLADE_R) & (np.abs(a - 90) <= BLADE_HALF)).astype(np.float32)
    k = 0.8 + 0.35 * (r / BLADE_R)
    col = np.clip(np.asarray(base, np.float32)[None, None] * k[..., None], 0, 255)
    c.fill(blade, col)
    c.fill(blade * (a - 90 > BLADE_HALF - 3), tint(base, 0.5))       # the edge that tucks under the next blade
    c.fill(blade * (90 - a > BLADE_HALF - 1.6), tint(base, 1.4))     # the leading edge catches the light
    c.fill(blade * (np.abs(r - 12) < 0.35), tint(base, 0.65))
    c.fill(blade * (np.abs(r - 12.6) < 0.25), tint(base, 1.3), 0.7)
    if secure:
        c.fill(blade * (np.abs(r - 15) < 0.9), DEEP_RED)
    c.shade(blade, 1 + 0.04 * c.vnoise(2, 3))
    return c


def iris_doors():
    edge = edge_tex("iris_edge", (84, 88, 98), 520)
    for secure in (0, 1):
        name = "secure_iris_door" if secure else "iris_door"
        frame = iris_frame_tex(secure)
        frame.save(f"block/{name}_frame")
        fr = t(f"block/{name}_frame")
        blade = iris_blade_tex(secure)
        blade.save(f"block/{name}_blade")
        bl = t(f"block/{name}_blade")
        model_with(f"{name}_blade", {"blade": bl, "particle": bl},
                   [el([-8.1, 0, 6.2], [8.1, 19, 6.5], {"south": {"texture": "#blade", "uv": [0, 0, 16, 16]},
                                                         "north": {"texture": "#blade", "uv": [16, 0, 0, 16]}})], CUTOUT, None)
        holed_frame(name, {"front": fr, "edge": edge, "particle": fr}, 3, 24, 24, IRIS_R, 5, 11)
        icon = frame.copy()
        d, a = icon.dist(24, 24), icon.angle(24, 24)
        sw = (np.floor((a + d * 4) / 45) % 2)
        icon.fill(icon.disc(24, 24, IRIS_R + 0.2), (96, 104, 116))
        icon.fill(icon.disc(24, 24, IRIS_R + 0.2) * sw, (136, 144, 156))
        save_icon(icon, name)
        loot_self(name)
    shaped("iris_door", ["PIP", "ICI", "PIP"], {"P": t("metal_panel"), "I": "iron_ingot", "C": "clock"}, t("iris_door"), 1, "redstone")
    shapeless("secure_iris_door", [t("iris_door"), "redstone", "iron_ingot"], t("secure_iris_door"), 1, "redstone")


# ---- jaw door (2x2) ------------------------------------------------------------------------------------------

def zig(v):
    """The toothed seam: a triangle wave 3 px either side of the middle, 8 px long (works on arrays)."""
    return (np.abs((v % 8) - 4) - 2) * 1.5


def jaw_masks(c):
    """Anti-aliased masks of the four panels on a 32x32 canvas, keyed tl/tr/bl/br."""
    x, y = c.X, 32 - c.Y
    left = x < 16 + zig(y)
    bottom = y < 16 + zig(x)
    return {"tl": (left & ~bottom), "tr": (~left & ~bottom), "bl": (left & bottom), "br": (~left & bottom)}


def jaw_picture(secure):
    c = HD(32, 32, seed=530 + secure)
    base = (70, 78, 92) if not secure else (66, 64, 72)
    acc = accent(secure)
    c.panel(0, 0, 32, 32, base, r=0.8)
    dx, dy = np.abs(c.X - 16), np.abs(c.Y - 16)
    c.fill(((dx + dy > 8.4) & (dx + dy < 10.8)).astype(np.float32), acc)
    c.fill(((dx + dy > 19.4) & (dx + dy < 20.6)).astype(np.float32), tint(base, 1.35))
    c.fill(((dx + dy > 20.6) & (dx + dy < 21.2)).astype(np.float32), tint(base, 0.65))
    # bright lips along the teeth
    x, y = c.X, 32 - c.Y
    lip = (np.abs(x - (16 + zig(y))) < 0.55) | (np.abs(y - (16 + zig(x))) < 0.55)
    c.fill(lip.astype(np.float32), (220, 224, 230) if not secure else (230, 170, 160))
    # a ring round the middle, split four ways when it opens
    c.fill(c.ring(16, 16, 4, 5.6), RED if not secure else (255, 220, 120))
    c.fill(c.ring(16, 16, 4, 4.5), (20, 20, 24), 0.5)
    for x0, y0 in ((3.5, 3.5), (28.5, 3.5), (3.5, 28.5), (28.5, 28.5)):
        c.bolt_hex(x0, y0, 1.0)
    c.grime(0.1)
    c.scratches(8)
    return c


def jaw_doors():
    for secure in (0, 1):
        name = "secure_jaw_door" if secure else "jaw_door"
        pic = jaw_picture(secure)
        masks = jaw_masks(pic)
        trim = trim_tex(f"{name}_trim", secure, 540 + secure)
        for q in ("tl", "tr", "bl", "br"):
            part = pic.copy()
            part.erase(1 - masks[q].astype(np.float32))
            part.save(f"block/{name}_panel_{q}")
            tex = t(f"block/{name}_panel_{q}")
            model_with(f"{name}_panel_{q}", {"panel": tex, "particle": tex},
                       [quad([0, 0, 10], [32, 32, 10], "#panel", 32, 32), quad([0, 0, 6], [32, 32, 6], "#panel", 32, 32)], CUTOUT, None)
        for c in range(2):
            for r in range(2):
                model_with(f"{name}_frame_{c}_{r}", {"trim": trim, "particle": trim}, trims(c, r, 10, 6))
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = pic.copy()
        icon.stripes(0, 0, 2, 32, accent(secure), BLACK, 3)
        icon.stripes(30, 0, 2, 32, accent(secure), BLACK, 3)
        icon.stripes(0, 0, 32, 2, accent(secure), BLACK, 3)
        save_icon(icon, name)
        loot_self(name)
    shaped("jaw_door", ["IPI", "SRS", "IPI"], {"I": "iron_ingot", "P": t("metal_panel"), "S": "piston", "R": "redstone"},
           t("jaw_door"), 1, "redstone")
    shapeless("secure_jaw_door", [t("jaw_door"), "redstone", "iron_ingot"], t("secure_jaw_door"), 1, "redstone")


# ---- vault door (3x3) ----------------------------------------------------------------------------------------

VAULT_R = 20


def vault_frame_tex(secure):
    c = HD(48, 48, seed=550 + secure)
    base = (110, 112, 116) if not secure else (90, 90, 98)
    # brushed diagonally
    k = 1 + 0.05 * np.sin((c.X + c.Y) * 2.1) * (1 + 0.5 * c.vnoise(3, 1))
    col = np.clip(np.asarray(base, np.float32)[None, None] * k[..., None], 0, 255)
    c.fill(c.box(0, 0, 48, 48, 1.0), col)
    c.bevel(0, 0, 48, 48, tint(base, 1.3), tint(base, 0.55), 0.7, 1.0)
    a = c.angle(24, 24)
    c.fill(c.ring(24, 24, VAULT_R, VAULT_R + 3), tint(base, 0.6))
    sock = np.minimum((a - 22.5) % 45, 45 - ((a - 22.5) % 45)) < 4
    c.fill(c.ring(24, 24, VAULT_R, VAULT_R + 2.6) * sock, (24, 24, 28))
    c.fill(c.ring(24, 24, VAULT_R + 3, VAULT_R + 4), DEEP_RED if secure else tint(base, 1.3))
    for x, y in ((2.5, 2.5), (45.5, 2.5), (2.5, 45.5), (45.5, 45.5), (24, 1.6), (1.6, 24), (46.4, 24), (24, 46.4)):
        c.rivet(x, y, 0.75)
    c.grime(0.1, cell=6)
    c.erase(c.disc(24, 24, VAULT_R))
    return c


def vault_door_tex(secure):
    c = HD(48, 48, seed=560 + secure)
    base = (150, 154, 160) if not secure else (124, 120, 126)
    d, a = c.dist(24, 24), c.angle(24, 24)
    disc = c.disc(24, 24, VAULT_R)
    # radial brushing: streaks that change with the angle
    rng = np.random.RandomState(565 + secure)
    line = rng.uniform(-1, 1, 721).astype(np.float32)
    line = (line[:-2] + 2 * line[1:-1] + line[2:]) / 4
    k = 1 + 0.07 * line[(a * 2).astype(int) % 719]
    lit = 1 + 0.12 * np.clip(((24 - c.X) + (24 - c.Y)) / VAULT_R, -1, 1)
    col = np.clip(np.asarray(base, np.float32)[None, None] * (k * lit)[..., None], 0, 255)
    c.fill(disc, col)
    c.fill(c.ring(24, 24, VAULT_R - 2, VAULT_R), tint(base, 1.28))
    c.shade(c.ring(24, 24, VAULT_R - 2, VAULT_R), 1 + 0.2 * np.cos(np.radians(a + 135)))
    c.fill(c.ring(24, 24, VAULT_R - 2.8, VAULT_R - 2), tint(base, 0.68))
    c.fill(c.ring(24, 24, 13.4, 14.6), DEEP_RED if secure else tint(base, 0.66))
    c.fill(c.ring(24, 24, 8, 9), tint(base, 0.58))
    hub = c.disc(24, 24, 8)
    c.fill(hub, np.clip(np.asarray(base, np.float32)[None, None] * (1.15 - d * 0.03)[..., None], 0, 255))
    # dial ticks round the hub
    for kk in range(16):
        an = math.radians(kk * 22.5)
        L = 1.4 if kk % 4 == 0 else 0.8
        c.fill(c.capsule(24 + math.cos(an) * 10, 24 + math.sin(an) * 10, 24 + math.cos(an) * (10 + L), 24 + math.sin(an) * (10 + L), 0.35),
               (30, 30, 34))
    c.scratches(14, (6, 6, 42, 42), seed=1)
    c.erase(1 - disc)
    return c


def vault_doors():
    edge = edge_tex("vault_edge", (100, 104, 110), 570)
    chrome = chrome_tex("vault_chrome", 571)
    steel = metal("vault_steel", (70, 74, 80), 572)
    write_model("vault_handle", {"chrome": chrome, "particle": chrome}, [
        plain([-9, -1, 13], [9, 1, 15], "#chrome", [0, 0, 16, 2]),
        plain([-1, -9, 13], [1, 9, 15], "#chrome", [0, 0, 2, 16]),
        *tube(0, 0, 3, 13, 16, "#chrome", thick=3),
        *tube(-9, 0, 1.5, 13, 17, "#chrome", thick=1.5), *tube(9, 0, 1.5, 13, 17, "#chrome", thick=1.5),
        *tube(0, -9, 1.5, 13, 17, "#chrome", thick=1.5), *tube(0, 9, 1.5, 13, 17, "#chrome", thick=1.5)], None)
    write_model("vault_bolt", {"chrome": chrome, "particle": chrome}, [plain([16, -1.5, 6], [23, 1.5, 10], "#chrome", [0, 0, 7, 3])], None)
    write_model("vault_arm", {"steel": steel, "particle": steel}, [plain([3, 21, 13], [9, 27, 14], "#steel", [0, 0, 6, 6])], None)
    for secure in (0, 1):
        name = "secure_vault_door" if secure else "vault_door"
        ftex = vault_frame_tex(secure)
        ftex.save(f"block/{name}_frame")
        dtex = vault_door_tex(secure)
        dtex.save(f"block/{name}_front")
        fr, dr = t(f"block/{name}_frame"), t(f"block/{name}_front")
        # the door: round front and back faces and a 16-sided wall, centred on (8, 8) (models must stay within
        # -16..32; the renderer moves it to the middle of the frame)
        els = [face([-12, -12, 13], [28, 28, 13], "#front", 48, 48, "s", shift=(16, 16)),
               face([-12, -12, 3], [28, 28, 3], "#front", 48, 48, "n", shift=(16, 16))]
        els += tube(8, 8, VAULT_R - 0.05, 3, 13, "#edge")
        model_with(f"{name}_body", {"front": dr, "edge": edge, "particle": dr}, els, CUTOUT_MIPPED, None)
        holed_frame(name, {"front": fr, "edge": edge, "steel": steel, "particle": fr}, 3, 24, 24, VAULT_R, 3, 13,
                    lambda c, r: [plain([2, 4, 13], [10, 12, 14], "#steel", [0, 0, 8, 8])] if (c, r) == (0, 1) else [])
        icon = ftex.copy()
        icon.paste(dtex)
        icon.fill(icon.capsule(17, 24, 31, 24, 1.6) + icon.capsule(24, 17, 24, 31, 1.6), CHROME)
        icon.fill(icon.disc(24, 24, 2.6), CHROME)
        save_icon(icon, name)
        loot_self(name)
    shaped("vault_door", ["BOB", "OCO", "BOB"], {"B": "iron_block", "O": "obsidian", "C": "clock"}, t("vault_door"), 1, "redstone")
    shapeless("secure_vault_door", [t("vault_door"), "redstone", "iron_ingot"], t("secure_vault_door"), 1, "redstone")


# ---- containment cell door (2x2) -----------------------------------------------------------------------------

def cell_panel_tex(secure):
    """32x32 picture of the lifting panel (x 1..31, y 0..29 of the door): barred glass over a kick plate."""
    c = HD(32, 32, seed=580 + secure)
    steel = (110, 116, 126)
    top = 32 - 29          # canvas y of the panel's top edge
    c.panel(1, top, 30, 29, steel, r=1.0, amp=2)
    # the glass pane, cut into the steel
    gx0, gy0, gx1, gy1 = 3.2, top + 2.2, 28.8, 32 - 5.2
    pane = c.box(gx0, gy0, gx1, gy1, 0.8)
    c.fill(c.box(gx0 - 0.5, gy0 - 0.5, gx1 + 0.5, gy1 + 0.5, 1.2), (60, 64, 72))
    c.erase(pane)
    glass = (150, 220, 230) if not secure else (220, 170, 170)
    c.fill(pane, glass, 0.28)
    k = c.X + c.Y * 0.8
    c.fill(pane * (((k % 14) > 4) & ((k % 14) < 5.6)), (235, 250, 255), 0.4)
    c.fill(pane * (((k % 14) > 6.4) & ((k % 14) < 6.9)), (235, 250, 255), 0.35)
    # round bars, shaded across their width, and a cross brace
    for x0 in range(5, 28, 5):
        u = (c.X - x0) / 0.7
        bar = c.box(x0 - 0.7, gy0, x0 + 0.7, gy1) * pane
        col = np.clip(np.asarray(steel, np.float32)[None, None] * (1.25 - 0.45 * np.abs(u + 0.3))[..., None], 0, 255)
        c.fill(bar, col)
    brace = c.box(gx0, 16.4, gx1, 17.6)
    c.fill(brace, tint(steel, 1.05))
    c.fill(c.box(gx0, 17.2, gx1, 17.6), tint(steel, 0.7))
    # kick plate stripes
    c.stripes(2.2, 32 - 4, 27.6, 2.6, DEEP_RED if secure else HAZARD, (230, 230, 236) if secure else BLACK, 3, r=0.6)
    for x0, y0 in ((2.2, top + 1.1), (29.8, top + 1.1), (2.2, 30.6), (29.8, 30.6)):
        c.rivet(x0, y0, 0.55)
    return c


def cell_doors():
    edge = edge_tex("cell_edge", (88, 92, 100), 590)
    steel = metal("cell_steel", (80, 84, 92), 591)
    chrome = chrome_tex("cell_chrome", 592)
    chrome_tex("cell_cylinder", 593, (64, 68, 76))
    hz = HD(seed=594)
    hz.stripes(0, 0, 16, 16, HAZARD, BLACK, 3)
    hz.bevel(0, 0, 16, 16, (255, 230, 140), (20, 20, 24), 0.6)
    hz.save("block/cell_clamp")
    write_model("cell_rod", {"chrome": chrome, "particle": chrome}, tube(1, 11.5, 0.75, 0, 1, "#chrome", thick=0.75, axis="y"), None)
    write_model("cell_clamp", {"clamp": t("block/cell_clamp"), "particle": t("block/cell_clamp")},
                [plain([0, 0, 9], [2, 4, 10.5], "#clamp", [0, 0, 2, 4])], None)
    for secure in (0, 1):
        name = "secure_containment_cell_door" if secure else "containment_cell_door"
        pic = cell_panel_tex(secure)
        pic.save(f"block/{name}_panel")
        pt = t(f"block/{name}_panel")
        els = [quad([1, 0, 8.5], [31, 29, 8.5], "#panel", 32, 32), quad([1, 0, 7.5], [31, 29, 7.5], "#panel", 32, 32)]
        for x0 in (1, 29):
            els.append(plain([x0, 22, 8.5], [x0 + 2, 26, 10.5], "#steel", [0, 0, 2, 4]))     # lugs for the piston rods
        model_with(f"{name}_panel", {"panel": pt, "steel": steel, "particle": pt}, els, TRANSLUCENT, None)
        trim = trim_tex(f"{name}_trim", secure, 595 + secure)
        for c in range(2):
            for r in range(2):
                els = []
                x_side = (0, 1) if c == 0 else (15, 16)
                x_flange = (1, 3) if c == 0 else (13, 15)
                els.append(plain([x_side[0], 0, 4], [x_side[1], 16, 12], "#edge"))
                els.append(plain([x_flange[0], 0, 4], [x_flange[1], 16, 6.5], "#steel"))
                if r == 0:
                    cx = 1.5 if c == 0 else 14.5
                    els += tube(cx, 11.5, 1.1, 1, 12, "#cyl", thick=1.1, axis="y")             # hydraulic cylinder
                    els.append(plain([0, 0, 4], [16, 0.5, 12], "#edge"))                          # sill
                if r == 1:
                    els.append(plain([0, 13, 4], [16, 16, 6.5], "#steel"))                        # header, behind the slot
                    els.append(plain([0, 13, 9.5], [16, 16, 12], "#trim"))                        # header, in front
                model_with(f"{name}_frame_{c}_{r}", {"edge": edge, "steel": steel, "cyl": t("block/cell_cylinder"), "trim": trim,
                                                    "particle": steel}, els)
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = HD(32, 32, seed=1)
        icon.panel(0, 0, 32, 32, (70, 74, 82), r=0.8)
        icon.fill(icon.box(3, 5, 29, 27), (40, 50, 60))
        icon.paste(pic)
        icon.stripes(0, 0, 32, 3, accent(secure), BLACK, 3)
        save_icon(icon, name)
        loot_self(name)
    shaped("containment_cell_door", ["IBI", "GPG", "IBI"], {"I": "iron_ingot", "B": "iron_bars", "G": t("reinforced_glass"), "P": "piston"},
           t("containment_cell_door"), 1, "redstone")
    shapeless("secure_containment_cell_door", [t("containment_cell_door"), "redstone", "iron_ingot"], t("secure_containment_cell_door"), 1,
              "redstone")


# ---- airlock door (2x2) --------------------------------------------------------------------------------------

def airlock_tex(secure):
    c = HD(32, 32, seed=600 + secure)
    base = (196, 202, 210) if not secure else (150, 154, 164)
    acc = accent(secure)
    c.stripes(0, 0, 32, 32, acc, BLACK, 3)
    c.panel(3, 3, 26, 26, base, r=1.6, amp=2)
    # porthole: a bolted ring round dark glass
    c.fill(c.disc(16.5, 11, 7.2), tint(base, 0.6))
    c.fill(c.disc(16, 10.5, 7.0), tint(base, 1.15))
    c.fill(c.disc(16, 10.5, 6.0), (90, 96, 106))
    for k in range(8):
        a = math.radians(k * 45 + 22.5)
        c.rivet(16 + math.cos(a) * 5.3, 10.5 + math.sin(a) * 5.3, 0.45)
    port = c.disc(16, 10.5, 4.4)
    c.fill(port, (34, 52, 64))
    c.shade(port, 1 + 0.5 * np.clip((c.Y - 6) / 9, 0, 1))
    k = (c.X - 16) + (c.Y - 10.5) * 0.8
    c.fill(port * ((k > -2.4) & (k < -1.2)), (190, 220, 235), 0.6)
    c.fill(port * ((k > -0.4) & (k < 0.1)), (190, 220, 235), 0.45)
    # ribs and a handle recess
    for y in (19.5, 24):
        c.groove(5, y, 27, y, base, 0.6)
    c.fill(c.box(5, 13, 8.2, 19, 1.2), (52, 56, 64))
    c.fill(c.capsule(6.6, 14.2, 6.6, 17.8, 0.9), CHROME)
    # warning triangle
    c.fill(c.poly([(24, 13.2), (27.6, 19.2), (20.4, 19.2)]), BLACK)
    c.fill(c.poly([(24, 14.2), (26.8, 18.7), (21.2, 18.7)]), acc)
    c.fill(c.capsule(24, 15.4, 24, 17.0, 0.6), BLACK)
    c.fill(c.disc(24, 17.9, 0.35), BLACK)
    c.bevel(0, 0, 32, 32, tint(base, 1.2), tint(base, 0.6), 0.6)
    c.grime(0.1)
    c.scratches(8, (3, 3, 29, 29), col=(120, 124, 130))
    return c


def airlock_doors():
    edge = edge_tex("airlock_edge", (120, 126, 134), 610)
    chrome = chrome_tex("airlock_chrome", 611)
    write_model("airlock_latch", {"chrome": chrome, "particle": chrome}, [plain([22, 0, 11], [32, 2, 11.6], "#chrome", [0, 0, 10, 2])], None)
    for secure in (0, 1):
        name = "secure_airlock_door" if secure else "airlock_door"
        pic = airlock_tex(secure)
        pic.save(f"block/{name}_panel")
        pt = t(f"block/{name}_panel")
        model_with(f"{name}_panel", {"panel": pt, "edge": edge, "particle": pt},
                   [box([0, 0, 5], [32, 32, 11], "#panel", "#panel", "#edge", 32, 32)], None, None)
        trim = trim_tex(f"{name}_trim", secure, 620 + secure)
        for c in range(2):
            for r in range(2):
                model_with(f"{name}_frame_{c}_{r}", {"trim": trim, "particle": trim}, trims(c, r, 11, 5, 1, 3, 3))
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        save_icon(pic, name)
        loot_self(name)
    shaped("airlock_door", ["IPI", "PGP", "IPI"], {"I": "iron_ingot", "P": t("metal_panel"), "G": t("reinforced_glass_pane")},
           t("airlock_door"), 1, "redstone")
    shapeless("secure_airlock_door", [t("airlock_door"), "redstone", "iron_ingot"], t("secure_airlock_door"), 1, "redstone")


# ---- elevator door (2x2) -------------------------------------------------------------------------------------

def brushed(seed, base, w=16, h=16):
    c = HD(w, h, seed=seed, grain=0.015)
    c.brushed(0, 0, w, h, base, horizontal=False, amp=0.07)
    c.shade(1, 1 + 0.06 * np.clip(1 - c.Y / h, 0, 1))
    return c


def elevator_doors():
    fast = brushed(630, (176, 182, 190))
    fast.rect(15.3, 0, 0.7, 16, (40, 40, 44))
    fast.rect(14.9, 0, 0.4, 16, (220, 224, 230), op=0.6)
    fast.save("block/elevator_fast")
    slow = brushed(631, (150, 156, 164))
    slow.save("block/elevator_slow")
    edge = edge_tex("elevator_edge", (120, 124, 132), 632)
    for side in ("left", "right"):
        for kind, z0, z1 in (("fast", 8, 10), ("slow", 6, 8)):
            x0, x1 = (2, 16) if side == "left" else (16, 30)
            tex = t(f"block/elevator_{kind}")
            front = [16, 0, 0, 16] if side == "right" else [0, 0, 16, 16]
            back = [0, 0, 16, 16] if side == "right" else [16, 0, 0, 16]
            faces = {"south": {"texture": "#p", "uv": front}, "north": {"texture": "#p", "uv": back},
                     "east": {"texture": "#e"}, "west": {"texture": "#e"}, "up": {"texture": "#e"}}
            model_with(f"elevator_door_{kind}_{side}", {"p": tex, "e": edge, "particle": tex}, [el([x0, 0, z0], [x1, 26, z1], faces)], None, None)
    # frame: brushed jambs and a dark header with the display window and call button
    jamb = brushed(633, (140, 146, 154))
    jamb.bevel(0, 0, 16, 16, (180, 186, 194), (90, 94, 102), 0.5)
    jamb.save("block/elevator_jamb")
    header = HD(32, 16, seed=634)
    header.brushed(0, 0, 32, 16, (52, 54, 60))
    header.bevel(0, 10, 32, 6, (90, 94, 102), (30, 32, 36), 0.5)
    header.fill(header.box(9, 10.4, 23, 15.6, 0.9), (110, 114, 122))
    header.rect(9.5, 10.9, 13, 4.2, (20, 6, 4), r=0.7)                  # display window (the renderer writes in it)
    header.fill(header.box(9.8, 11.1, 22.2, 11.8, 0.3), (255, 255, 255), 0.08)
    header.fill(header.disc(26, 13, 1.9), (90, 94, 102))
    header.lamp(26, 13, 1.2, AMBER)                                     # call button
    header.save("block/elevator_header")
    for c in range(2):
        for r in range(2):
            els = []
            for z0 in (10, 5):
                if c == 0:
                    els.append(plain([0, 0, z0], [2, 16, z0 + 1], "#jamb", [0, 0, 2, 16]))
                if c == 1:
                    els.append(plain([14, 0, z0], [16, 16, z0 + 1], "#jamb", [14, 0, 16, 16]))
                if r == 1:
                    u0, u1 = (0, 8) if c == 0 else (8, 16)
                    f = {"south": {"texture": "#header", "uv": [u0, 10, u1, 16]}, "north": {"texture": "#header", "uv": [u1, 10, u0, 16]},
                         "up": {"texture": "#jamb"}, "down": {"texture": "#jamb"}, "east": {"texture": "#jamb"}, "west": {"texture": "#jamb"}}
                    els.append(el([0, 10, z0], [16, 16, z0 + 1], f))
            model_with(f"elevator_door_frame_{c}_{r}", {"jamb": t("block/elevator_jamb"), "header": t("block/elevator_header"),
                                                       "particle": t("block/elevator_jamb")}, els)
    door_states("elevator_door", 2, 2, lambda c, r, w, o: f"elevator_door_frame_{c}_{r}")
    icon = brushed(635, (176, 182, 190), 32, 32)
    icon.rect(15.2, 6, 1.6, 26, (40, 40, 44))
    icon.rect(0, 0, 32, 6, (52, 54, 60))
    icon.rect(9.5, 1, 13, 4, (20, 6, 4), r=0.7)
    icon.rect(0, 6, 2, 26, (140, 146, 154))
    icon.rect(30, 6, 2, 26, (140, 146, 154))
    save_icon(icon, "elevator_door")
    loot_self("elevator_door")
    shaped("elevator_door", ["IGI", "PBP", "IGI"], {"I": "iron_ingot", "G": "gold_ingot", "P": t("metal_panel"), "B": "bell"},
           t("elevator_door"), 1, "redstone")


# ---- floor hatch ---------------------------------------------------------------------------------------------

def floor_hatch():
    lid = HD(seed=640)
    base = (104, 108, 114)
    lid.brushed(0, 0, 16, 16, base, amp=0.04)
    # diamond tread plate: little raised lozenges in alternating directions
    for j in range(5):
        for i in range(5):
            x, y = 2.2 + i * 2.9, 2.2 + j * 2.9
            dx = 0.8 if (i + j) % 2 else -0.8
            lid.fill(lid.capsule(x - dx + 0.25, y - 0.8 + 0.25, x + dx + 0.25, y + 0.8 + 0.25, 0.75), (40, 42, 46), 0.4)
            lid.fill(lid.capsule(x - dx, y - 0.8, x + dx, y + 0.8, 0.7), (156, 160, 166))
            lid.fill(lid.capsule(x - dx * 0.8, y - 0.65, x, y, 0.3), (210, 214, 220), 0.7)
    band = lid.box(0.6, 0.6, 15.4, 15.4, 1.4) * (1 - lid.box(1.6, 1.6, 14.4, 14.4, 0.6))
    lid.fill(band, HAZARD)
    lid.bevel(0.6, 0.6, 14.8, 14.8, (255, 230, 140), (120, 90, 20), 0.35, 1.4)
    lid.grime(0.14)
    lid.save("block/floor_hatch_lid")
    under = HD(seed=641)
    under.brushed(0, 0, 16, 16, (70, 74, 80))
    for j in (4, 11):
        under.panel(1, j - 0.6, 14, 1.4, (60, 62, 68), r=0.6, amp=1)
    under.save("block/floor_hatch_under")
    rim = HD(seed=642)
    rim.stripes(0, 0, 16, 16, HAZARD, BLACK, 2)
    rim.grime(0.15)
    rim.save("block/floor_hatch_rim")
    edge = edge_tex("floor_hatch_edge", (84, 88, 96), 643)
    wheel = HD(seed=644)
    wheel.noisy(0, 0, 16, 16, (180, 44, 38), 3)
    wheel.shade(1, 1 + 0.2 * np.cos(wheel.Y / 16 * math.pi * 2))
    wheel.save("block/floor_hatch_wheel")
    chrome = chrome_tex("floor_hatch_chrome", 645)
    lidf = {"up": {"texture": "#lid", "uv": [1, 1, 15, 15]}, "down": {"texture": "#under", "uv": [1, 1, 15, 15]},
            "north": {"texture": "#edge"}, "south": {"texture": "#edge"}, "east": {"texture": "#edge"}, "west": {"texture": "#edge"}}
    write_model("floor_hatch_lid", {"lid": t("block/floor_hatch_lid"), "under": t("block/floor_hatch_under"), "edge": edge,
                                    "particle": t("block/floor_hatch_lid")},
                [el([1, 13, 1], [15, 16, 15], lidf),
                 plain([3, 14, 14.5], [6, 16.5, 16], "#edge"), plain([10, 14, 14.5], [13, 16.5, 16], "#edge")], None)
    write_model("floor_hatch_wheel", {"wheel": t("block/floor_hatch_wheel"), "chrome": chrome, "particle": t("block/floor_hatch_wheel")}, [
        *tube(8, 8, 4, 16.5, 17.5, "#wheel", thick=0.9, axis="y"),
        plain([7.5, 16.2, 4.5], [8.5, 16.8, 11.5], "#chrome"), plain([4.5, 16.2, 7.5], [11.5, 16.8, 8.5], "#chrome"),
        *tube(8, 8, 1.5, 16, 17.6, "#chrome", thick=1.5, axis="y")], None)
    write_model("floor_hatch_latch", {"chrome": chrome, "particle": chrome}, [boxed([7, 13.5, -0.5], [9, 15, 2.5], "#chrome")], None)
    for half, y0 in (("top", 13), ("bottom", 0)):
        els = [plain([0, y0, 0], [16, y0 + 3, 1], "#rim"), plain([0, y0, 15], [16, y0 + 3, 16], "#rim"),
               plain([0, y0, 1], [1, y0 + 3, 15], "#rim"), plain([15, y0, 1], [16, y0 + 3, 15], "#rim")]
        model_with(f"floor_hatch_rim_{half}", {"rim": t("block/floor_hatch_rim"), "particle": t("block/floor_hatch_lid")}, els)
    v = {}
    for d, rot in HORIZONTAL.items():
        for half in ("top", "bottom"):
            m = {"model": t(f"block/floor_hatch_rim_{half}")}
            if rot:
                m["y"] = rot
            v[f"facing={d},half={half}"] = m
    states("floor_hatch", v)
    icon = lid.copy()
    icon.fill(icon.ring(8, 8, 3.3, 4.2), (200, 50, 44))
    icon.fill(icon.capsule(8, 4.5, 8, 11.5, 0.7) + icon.capsule(4.5, 8, 11.5, 8, 0.7), CHROME)
    icon.fill(icon.disc(8, 8, 1.3), CHROME)
    save_icon(icon, "floor_hatch")
    loot_self("floor_hatch")
    shapeless("floor_hatch", ["iron_trapdoor", "iron_ingot", "iron_ingot", "redstone"], t("floor_hatch"), 1, "redstone")


# ---- revolving door ------------------------------------------------------------------------------------------

DRUM_R = 23.25


def revolving_door():
    glass = HD(seed=650, grain=0)
    g = glass.box(0, 0, 16, 16)
    glass.fill(g, (170, 220, 230), 0.22)
    k = glass.X + glass.Y * 0.5
    glass.fill(g * (((k % 16) > 3) & ((k % 16) < 4.6)), (240, 252, 255), 0.45)
    glass.fill(g * (((k % 16) > 5.4) & ((k % 16) < 5.9)), (240, 252, 255), 0.35)
    glass.save("block/revolving_glass")
    frame = metal("revolving_metal", (54, 58, 66), 651)
    bright = chrome_tex("revolving_chrome", 652)
    # round floor and roof pictures (48 px across: the drum is three blocks wide)
    floor = HD(48, 48, seed=653)
    d = floor.dist(24, 24)
    disc = floor.disc(24, 24, 24)
    floor.fill(disc, (40, 42, 46))
    floor.fill(disc * ((d % 2.4) < 0.9), (58, 60, 66))                  # rubber mat rings
    floor.fill(floor.ring(24, 24, 22.6, 24), (150, 156, 166))
    floor.fill(floor.ring(24, 24, 22.6, 23.1), (210, 216, 224), 0.7)
    floor.grime(0.12, cell=8)
    floor.save("block/revolving_floor")
    roof = HD(48, 48, seed=654)
    roof.brushed(0, 0, 48, 48, (54, 58, 66))
    roof.fill(roof.ring(24, 24, 21, 21.6), (30, 32, 36))
    roof.fill(roof.ring(24, 24, 21.6, 22.1), (110, 116, 126), 0.7)
    for k2 in range(16):
        a = math.radians(k2 * 22.5)
        roof.rivet(24 + math.cos(a) * 22.8, 24 + math.sin(a) * 22.8, 0.45)
    roof.fill(roof.disc(24, 24, 2.4), (170, 176, 186))
    roof.erase(1 - disc)
    roof.save("block/revolving_roof")
    tex = {"metal": frame, "chrome": bright, "floor": t("block/revolving_floor"), "roof": t("block/revolving_roof"),
           "glass": t("block/revolving_glass")}

    def flat(y, side, texname):
        f = {side: {"texture": texname, "uv": [0, 0, 16, 16]}}
        return el([-16, y, -16], [32, y, 32], f)

    def segments(y0, y1, thick, texname):
        """Short straight pieces along the two closed arcs of the drum (walls on the +x and -x sides)."""
        out = []
        length = 2 * DRUM_R * math.sin(math.radians(11.25)) + 0.4
        for side in (0, 180):
            for a in (-45, -22.5, 0, 22.5, 45):
                ang = math.radians(a + side)
                cx, cz = 8 + math.cos(ang) * DRUM_R, 8 + math.sin(ang) * DRUM_R
                e = boxed([cx - thick / 2, y0, cz - length / 2], [cx + thick / 2, y1, cz + length / 2], texname)
                if a:
                    e["rotation"] = {"origin": [cx, y0, cz], "axis": "y", "angle": -a}
                out.append(e)
        return out

    frame_els = [flat(0.25, "up", "#floor"), flat(32, "up", "#roof"), flat(30, "down", "#roof")]
    frame_els += tube(8, 8, 24, 30, 32, "#metal", thick=0.6, axis="y")
    frame_els += tube(8, 8, 1.5, 0, 30, "#chrome", thick=1.5, axis="y")
    frame_els += segments(0.25, 1.5, 1.0, "#metal") + segments(28.5, 30, 1.0, "#metal")
    for side in (0, 180):
        for a in (-56, 56):
            ang = math.radians(a + side)
            cx, cz = 8 + math.cos(ang) * DRUM_R, 8 + math.sin(ang) * DRUM_R
            frame_els += tube(cx, cz, 0.8, 0.25, 30, "#chrome", thick=0.8, axis="y")
    model_with("revolving_door_frame", dict(tex, particle=frame), frame_els, None, None)
    model_with("revolving_door_glass", dict(tex, particle=t("block/revolving_glass")), segments(1.5, 28.5, 0.4, "#glass"), None, None)
    wing = [boxed([9.5, 0.5, 7.4], [11, 29.5, 8.6], "#metal"), boxed([28.5, 0.5, 7.25], [30, 29.5, 8.75], "#metal"),
            boxed([11, 0.5, 7.4], [28.5, 4, 8.6], "#metal"), boxed([11, 28, 7.4], [28.5, 29.5, 8.6], "#metal"),
            boxed([11, 14, 7.6], [28.5, 15, 8.4], "#chrome")]
    model_with("revolving_door_wing", dict(tex, particle=frame), wing, None, None)
    model_with("revolving_door_wing_glass", dict(tex, particle=t("block/revolving_glass")),
               [boxed([11, 4, 7.85], [28.5, 28, 8.15], "#glass")], None, None)
    # the blocks themselves draw nothing: the renderer does it all
    from gen_facility import model
    model("revolving_door_cell", {"textures": {"particle": frame}})
    states("revolving_door", {"": {"model": t("block/revolving_door_cell")}})
    icon = HD(16, 16, seed=1)
    icon.glass(icon.disc(8, 8, 7.5), (150, 205, 220), 0.9)
    arc = icon.ring(8, 8, 6.5, 7.5) * (np.abs(icon.X - 8) > 3)
    icon.fill(arc, (54, 58, 66))
    icon.fill(icon.capsule(1.5, 6, 14.5, 10, 0.7) + icon.capsule(6, 14.5, 10, 1.5, 0.7), (54, 58, 66))
    icon.fill(icon.disc(8, 8, 1.2), CHROME)
    save_icon(icon, "revolving_door")
    loot_self("revolving_door")
    shaped("revolving_door", ["GIG", "GRG", "GIG"], {"G": t("reinforced_glass_pane"), "I": "iron_ingot", "R": "redstone"},
           t("revolving_door"), 1, "redstone")


def main():
    iris_doors()
    jaw_doors()
    vault_doors()
    cell_doors()
    airlock_doors()
    elevator_doors()
    floor_hatch()
    revolving_door()
    print("more door assets written")


if __name__ == "__main__":
    main()
