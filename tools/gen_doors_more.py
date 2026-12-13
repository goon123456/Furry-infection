#!/usr/bin/env python3
"""Builds the textures, models and data for the second batch of doors.

    python3 tools/gen_doors_more.py

Covers the iris, jaw, vault, containment cell, airlock and elevator doors (big doors drawn by BigDoorRenderer), the
floor hatch (HatchRenderer) and the revolving door (RevolvingDoorRenderer). Same conventions as gen_doors.py: models
face north with the side the door was placed from at +z, +x to the right, 16 px per block. Door pictures are drawn
in canvas coordinates (y down); model coordinates have y up. Run it after gen_facility.py and gen_doors.py.
Needs Pillow.
"""
import math

from gen_doors import box, disc_rows, door_states, edge_tex, plain, rivet, save_icon, stripes, write_model
from gen_facility import (BLACK, CLEAR, HAZARD, HORIZONTAL, RED, STEEL_HI, STEEL_LO, Canvas, el, loot_self, mix, shade, shaped,
                          shapeless, states, t)

CHROME = (186, 192, 200)
GUNMETAL = (58, 62, 70)
DEEP_RED = (170, 34, 30)
AMBER = (255, 170, 40)

CUTOUT = "minecraft:cutout"
TRANSLUCENT = "minecraft:translucent"


def model_with(name, textures, elements, render_type=CUTOUT, parent="minecraft:block/block"):
    data = {"textures": textures, "elements": elements}
    if parent:
        data["parent"] = parent
    if render_type:
        data["render_type"] = render_type
    from gen_facility import model
    model(name, data)


def quad(frm, to, tex, tw, th, ox=0, oy=0, shift=(0, 0), both=True):
    """A thin plate showing its part of a tw x th picture on the front (south) and, mirrored, on the back (north)."""
    return box(frm, to, tex, tex, tex, tw, th, ox, oy, faces="sn" if both else "s", shift=shift)


def accent(secure):
    return DEEP_RED if secure else HAZARD


def wear(c, n, x0, y0, x1, y1, k=0.8):
    for _ in range(n):
        x, y = c.rng.randrange(x0, x1), c.rng.randrange(y0, y1)
        p = c.get(x, y)
        if p[3]:
            c.px(x, y, shade(p[:3], k))


def metal(name, base, seed, streaks=True, amp=4):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, base, amp)
    if streaks:
        for i in range(0, 16, 3):
            c.rect(i, 0, 1, 16, shade(base, 1.08))
    c.save(f"block/{name}")
    return t(f"block/{name}")


# ---- iris door (3x3) -----------------------------------------------------------------------------------------

IRIS_R = 17          # hole radius
BLADE_R = 19         # blade reach (overlaps the plate)
BLADE_HALF = 25      # degrees either side of straight up


def iris_frame_tex(secure):
    c = Canvas(48, 48, seed=500 + secure)
    base = (96, 102, 112) if not secure else (80, 82, 92)
    c.noisy(0, 0, 48, 48, base, 4)
    c.bevel(0, 0, 48, 48, shade(base, 1.25), shade(base, 0.6))
    acc = accent(secure)
    for j in range(48):
        for i in range(48):
            d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
            a = math.degrees(math.atan2(j + 0.5 - 24, i + 0.5 - 24))
            if d < IRIS_R:
                c.px(i, j, CLEAR, 0)
            elif d < IRIS_R + 1:
                c.px(i, j, shade(base, 0.45))
            elif d < IRIS_R + 4:
                c.px(i, j, acc if int((a + 180) // 15) % 2 == 0 else (36, 36, 40))
            elif d < IRIS_R + 5:
                c.px(i, j, shade(base, 1.3))
    for k in range(12):
        a = math.radians(k * 30 + 15)
        rivet(c, round(24 + math.cos(a) * 21.5) - 1, round(24 + math.sin(a) * 21.5) - 1)
    for x, y in ((3, 3), (43, 3), (3, 43), (43, 43)):
        rivet(c, x, y)
        rivet(c, x + 1, y + 1)
    wear(c, 50, 1, 1, 47, 47)
    return c


def iris_blade_tex(secure):
    """32x32 picture of blade 0 (pointing up from the centre), u across x -8.1..8.1, v down from y 19 to 0."""
    c = Canvas(32, 32, fill=CLEAR, seed=510 + secure)
    base = (128, 136, 148) if not secure else (112, 104, 108)
    for j in range(32):
        for i in range(32):
            x = -8.1 + (i + 0.5) / 32 * 16.2
            y = 19 - (j + 0.5) / 32 * 19
            r = math.hypot(x, y)
            a = math.degrees(math.atan2(y, x))
            if r > BLADE_R or abs(a - 90) > BLADE_HALF:
                continue
            col = shade(base, 0.8 + 0.35 * (r / BLADE_R))
            if a - 90 > BLADE_HALF - 3:
                col = shade(base, 0.5)      # the edge that tucks under the next blade
            elif 90 - a > BLADE_HALF - 2:
                col = shade(base, 1.35)     # the leading edge catches the light
            if abs(r - 12) < 0.6:
                col = shade(base, 0.7)
            if secure and abs(r - 15) < 1:
                col = DEEP_RED
            c.px(i, j, col)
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
        for c in range(3):
            for r in range(3):
                ox, oy = c * 16, r * 16
                els = [quad([ox, oy, 10.5], [ox + 16, oy + 16, 11], "#frame", 48, 48, ox, oy),
                       quad([ox, oy, 5], [ox + 16, oy + 16, 5.5], "#frame", 48, 48, ox, oy)]
                if c == 0:
                    els.append(plain([0, 0, 5.5], [1, 16, 10.5], "#edge"))
                if c == 2:
                    els.append(plain([15, 0, 5.5], [16, 16, 10.5], "#edge"))
                if r == 0:
                    els.append(plain([0, 0, 5.5], [16, 1, 10.5], "#edge"))
                if r == 2:
                    els.append(plain([0, 15, 5.5], [16, 16, 10.5], "#edge"))
                model_with(f"{name}_frame_{c}_{r}", {"frame": fr, "edge": edge, "particle": fr}, els)
        door_states(name, 3, 3, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(48, 48, seed=1)
        for j in range(48):
            for i in range(48):
                d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
                a = math.degrees(math.atan2(j + 0.5 - 24, i + 0.5 - 24)) + d * 4
                icon.px(i, j, shade((128, 136, 148), 0.7 + 0.3 * ((a // 45) % 2)) if d < IRIS_R else frame.get(i, j))
        save_icon(icon, name)
        loot_self(name)
    shaped("iris_door", ["PIP", "ICI", "PIP"], {"P": t("metal_panel"), "I": "iron_ingot", "C": "clock"}, t("iris_door"), 1, "redstone")
    shapeless("secure_iris_door", [t("iris_door"), "redstone", "iron_ingot"], t("secure_iris_door"), 1, "redstone")


# ---- jaw door (2x2) ------------------------------------------------------------------------------------------

def zig(v):
    """The toothed seam: a triangle wave 3 px either side of the middle, 8 px long."""
    return (abs((v % 8) - 4) - 2) * 1.5


def jaw_owner(x, y):
    """Which panel owns door pixel (x, y), y up."""
    left = x + 0.5 < 16 + zig(y + 0.5)
    bottom = y + 0.5 < 16 + zig(x + 0.5)
    return ("b" if bottom else "t") + ("l" if left else "r")


def jaw_picture(secure):
    c = Canvas(32, 32, seed=530 + secure)
    base = (70, 78, 92) if not secure else (66, 64, 72)
    acc = accent(secure)
    c.noisy(0, 0, 32, 32, base, 4)
    owner = [[jaw_owner(i, 31 - j) for i in range(32)] for j in range(32)]
    for j in range(32):
        for i in range(32):
            o = owner[j][i]
            # chevrons on each panel pointing away from the middle
            dx, dy = abs(i + 0.5 - 16), abs(j + 0.5 - 16)
            if 8 < dx + dy < 11:
                c.px(i, j, acc)
            elif 19 < dx + dy < 21:
                c.px(i, j, shade(base, 1.3))
            # bright lips along the teeth
            for di, dj in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                ii, jj = i + di, j + dj
                if 0 <= ii < 32 and 0 <= jj < 32 and owner[jj][ii] != o:
                    c.px(i, j, (220, 224, 230) if not secure else (230, 170, 160))
                    break
    # a ring round the middle, split four ways when it opens
    for j in range(32):
        for i in range(32):
            d = math.hypot(i + 0.5 - 16, j + 0.5 - 16)
            if 4 < d < 5.5:
                c.px(i, j, RED if not secure else (255, 220, 120))
    for x, y in ((3, 3), (27, 3), (3, 27), (27, 27)):
        rivet(c, x, y)
    c.bevel(0, 0, 32, 32, shade(base, 1.2), shade(base, 0.6))
    wear(c, 30, 1, 1, 31, 31)
    return c, owner


def trim_tex(name, secure, seed):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, (60, 62, 68), 4)
    stripes(c, 0, 0, 16, 16, a=accent(secure), b=(34, 34, 38), size=3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    c.save(f"block/{name}")
    return t(f"block/{name}")


def trims(c, r, z_front, z_back, depth=1, side=2, top=2):
    """Frame strips in front of and behind a 2x2 door's panels: left and right jambs and a header."""
    els = []
    for z0 in (z_front, z_back - depth):
        if c == 0:
            els.append(plain([0, 0, z0], [side, 16, z0 + depth], "#trim"))
        if c == 1:
            els.append(plain([16 - side, 0, z0], [16, 16, z0 + depth], "#trim"))
        if r == 1:
            els.append(plain([0, 16 - top, z0], [16, 16, z0 + depth], "#trim"))
    return els


def jaw_doors():
    for secure in (0, 1):
        name = "secure_jaw_door" if secure else "jaw_door"
        pic, owner = jaw_picture(secure)
        trim = trim_tex(f"{name}_trim", secure, 540 + secure)
        for q in ("tl", "tr", "bl", "br"):
            part = Canvas(32, 32, fill=CLEAR, seed=1)
            for j in range(32):
                for i in range(32):
                    if owner[j][i] == q:
                        part.px(i, j, pic.get(i, j))
            part.save(f"block/{name}_panel_{q}")
            tex = t(f"block/{name}_panel_{q}")
            model_with(f"{name}_panel_{q}", {"panel": tex, "particle": tex},
                       [quad([0, 0, 10], [32, 32, 10], "#panel", 32, 32), quad([0, 0, 6], [32, 32, 6], "#panel", 32, 32)], CUTOUT, None)
        for c in range(2):
            for r in range(2):
                model_with(f"{name}_frame_{c}_{r}", {"trim": trim, "particle": trim}, trims(c, r, 10, 6))
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(32, 32, seed=1)
        icon.img.paste(pic.img, (0, 0))
        stripes(icon, 0, 0, 2, 32, a=accent(secure), size=3)
        stripes(icon, 30, 0, 2, 32, a=accent(secure), size=3)
        stripes(icon, 0, 0, 32, 2, a=accent(secure), size=3)
        save_icon(icon, name)
        loot_self(name)
    shaped("jaw_door", ["IPI", "SRS", "IPI"], {"I": "iron_ingot", "P": t("metal_panel"), "S": "piston", "R": "redstone"},
           t("jaw_door"), 1, "redstone")
    shapeless("secure_jaw_door", [t("jaw_door"), "redstone", "iron_ingot"], t("secure_jaw_door"), 1, "redstone")


# ---- vault door (3x3) ----------------------------------------------------------------------------------------

VAULT_R = 20


def vault_frame_tex(secure):
    c = Canvas(48, 48, seed=550 + secure)
    base = (110, 112, 116) if not secure else (90, 90, 98)
    c.noisy(0, 0, 48, 48, base, 3)
    for j in range(48):
        for i in range(48):
            d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
            a = math.degrees(math.atan2(j + 0.5 - 24, i + 0.5 - 24)) % 360
            if VAULT_R <= d < VAULT_R + 3:
                c.px(i, j, shade(base, 0.6))
                if min(abs(((a - 22.5) % 45)), 45 - ((a - 22.5) % 45)) < 4:
                    c.px(i, j, (24, 24, 28))       # bolt sockets
            elif VAULT_R + 3 <= d < VAULT_R + 4:
                c.px(i, j, DEEP_RED if secure else shade(base, 1.3))
    # brushed diagonal plates in the corners
    for j in range(48):
        for i in range(48):
            d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
            if d > VAULT_R + 4 and (i + j) % 5 == 0:
                c.px(i, j, shade(base, 1.08))
    for x, y in ((2, 2), (44, 2), (2, 44), (44, 44), (23, 1), (1, 23), (45, 23), (23, 45)):
        rivet(c, x, y)
    c.bevel(0, 0, 48, 48, shade(base, 1.3), shade(base, 0.55))
    return c


def vault_door_tex(secure):
    c = Canvas(48, 48, seed=560 + secure)
    base = (150, 154, 160) if not secure else (124, 120, 126)
    c.noisy(0, 0, 48, 48, base, 3)
    for j in range(48):
        for i in range(48):
            d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
            a = math.atan2(j + 0.5 - 24, i + 0.5 - 24)
            if d >= VAULT_R:
                c.px(i, j, shade(base, 0.5))
            elif d > VAULT_R - 2:
                c.px(i, j, shade(base, 1.3))          # polished rim
            elif d > VAULT_R - 3:
                c.px(i, j, shade(base, 0.7))
            elif d > 9:
                # radial brushing
                k = 0.92 + 0.12 * ((int(math.degrees(a)) // 6) % 2)
                c.px(i, j, shade(base, k))
                if abs(d - 14) < 0.7:
                    c.px(i, j, DEEP_RED if secure else shade(base, 0.65))
            elif d > 8:
                c.px(i, j, shade(base, 0.6))
            else:
                c.px(i, j, shade(base, 1.15 - d * 0.03))
    # dial ticks round the hub
    for k in range(16):
        a = math.radians(k * 22.5)
        c.px(round(24 + math.cos(a) * 10.5), round(24 + math.sin(a) * 10.5), (30, 30, 34))
    return c


def vault_doors():
    edge = edge_tex("vault_edge", (100, 104, 110), 570)
    chrome = metal("vault_chrome", CHROME, 571)
    steel = metal("vault_steel", (70, 74, 80), 572)
    write_model("vault_handle", {"chrome": chrome, "particle": chrome}, [
        plain([-9, -1, 13], [9, 1, 15], "#chrome", [0, 0, 16, 2]),
        plain([-1, -9, 13], [1, 9, 15], "#chrome", [0, 0, 2, 16]),
        plain([-3, -3, 13], [3, 3, 16], "#chrome", [0, 0, 6, 6]),
        plain([-10, -1.5, 13], [-8, 1.5, 17], "#chrome", [0, 0, 2, 4]),
        plain([8, -1.5, 13], [10, 1.5, 17], "#chrome", [0, 0, 2, 4]),
        plain([-1.5, -10, 13], [1.5, -8, 17], "#chrome", [0, 0, 3, 4]),
        plain([-1.5, 8, 13], [1.5, 10, 17], "#chrome", [0, 0, 3, 4])], None)
    write_model("vault_bolt", {"chrome": chrome, "particle": chrome}, [plain([16, -1.5, 6], [23, 1.5, 10], "#chrome", [0, 0, 7, 3])], None)
    write_model("vault_arm", {"steel": steel, "particle": steel}, [plain([3, 21, 13], [9, 27, 14], "#steel", [0, 0, 6, 6])], None)
    for secure in (0, 1):
        name = "secure_vault_door" if secure else "vault_door"
        ftex = vault_frame_tex(secure)
        ftex.save(f"block/{name}_frame")
        dtex = vault_door_tex(secure)
        dtex.save(f"block/{name}_front")
        fr, dr = t(f"block/{name}_frame"), t(f"block/{name}_front")
        # the door: a thick disc (the renderer moves it to the middle of the frame)
        # (centred on (8, 8): models must stay within -16..32)
        els = [box([8 - hw, y0, 3], [8 + hw, y1, 13], "#front", "#front", "#edge", 48, 48, shift=(16, 16))
               for y0, y1, hw in disc_rows(8, 8, VAULT_R)]
        model_with(f"{name}_body", {"front": dr, "edge": edge, "particle": dr}, els, None, None)
        # frame: a 3x3 slab with a round hole, split into its nine blocks
        rows = []
        for y in range(48):
            d = y + 0.5 - 24
            hw = round(math.sqrt(max(0.0, VAULT_R * VAULT_R - d * d))) if abs(d) < VAULT_R else 0
            rows.append([(0, 48)] if hw <= 0 else [(0, 24 - hw), (24 + hw, 48)])
        for c in range(3):
            for r in range(3):
                ox, oy = c * 16, r * 16
                merged = []
                for y in range(oy, oy + 16):
                    for a, b in rows[y]:
                        a2, b2 = max(a, ox), min(b, ox + 16)
                        if a2 >= b2:
                            continue
                        for m in merged:
                            if m[0] == a2 and m[1] == b2 and m[3] == y:
                                m[3] = y + 1
                                break
                        else:
                            merged.append([a2, b2, y, y + 1])
                els = [box([a, y0, 3], [b, y1, 13], "#front", "#front", "#edge", 48, 48, ox, oy) for a, b, y0, y1 in merged]
                if c == 0 and r == 1:
                    els.append(plain([2, 4, 13], [10, 12, 14], "#steel", [0, 0, 8, 8]))   # arm housing
                model_with(f"{name}_frame_{c}_{r}", {"front": fr, "edge": edge, "steel": steel, "particle": fr}, els, None)
        door_states(name, 3, 3, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(48, 48, seed=1)
        for j in range(48):
            for i in range(48):
                d = math.hypot(i + 0.5 - 24, j + 0.5 - 24)
                icon.px(i, j, dtex.get(i, j) if d < VAULT_R else ftex.get(i, j))
        for k in range(-7, 8):
            icon.px(24 + k, 24, CHROME)
            icon.px(24, 24 + k, CHROME)
        save_icon(icon, name)
        loot_self(name)
    shaped("vault_door", ["BOB", "OCO", "BOB"], {"B": "iron_block", "O": "obsidian", "C": "clock"}, t("vault_door"), 1, "redstone")
    shapeless("secure_vault_door", [t("vault_door"), "redstone", "iron_ingot"], t("secure_vault_door"), 1, "redstone")


# ---- containment cell door (2x2) -----------------------------------------------------------------------------

def cell_panel_tex(secure):
    """32x32 picture of the lifting panel (x 1..31, y 0..29 of the door): barred glass over a kick plate."""
    c = Canvas(32, 32, fill=CLEAR, seed=580 + secure)
    steel = (110, 116, 126)
    for j in range(32):
        y = 31 - j
        for i in range(32):
            if y > 28 or i < 1 or i > 30:
                continue
            if y < 5 or y > 26 or i < 3 or i > 28:
                col = shade(steel, 0.9 + 0.1 * ((i + y) % 2))
                if y < 5 and secure and 1 <= y <= 3:
                    col = DEEP_RED if (i // 3) % 2 else (230, 230, 236)
                elif y < 5 and not secure and 1 <= y <= 3:
                    col = HAZARD if (i // 3) % 2 else BLACK
                c.px(i, j, col)
            elif i % 5 == 0:
                c.px(i, j, shade(steel, 1.15))       # bars
                if i % 10 == 0:
                    c.px(i, j, shade(steel, 0.8))
            elif y == 15:
                c.px(i, j, shade(steel, 1.05))       # cross brace
            else:
                glass = (150, 220, 230) if not secure else (220, 170, 170)
                hi = (i - y) % 11 == 0
                c.px(i, j, (235, 250, 255) if hi else glass, 160 if hi else 70)
    c.bevel(1, 3, 30, 29, (150, 156, 166), (70, 74, 82))
    return c


def cell_doors():
    edge = edge_tex("cell_edge", (88, 92, 100), 590)
    steel = metal("cell_steel", (80, 84, 92), 591)
    chrome = metal("cell_chrome", CHROME, 592)
    cyl = Canvas(seed=593)
    cyl.noisy(0, 0, 16, 16, (50, 54, 60), 4)
    for j in range(0, 16, 4):
        cyl.rect(0, j, 16, 1, (90, 94, 100))
    cyl.save("block/cell_cylinder")
    hz = Canvas(seed=594)
    stripes(hz, 0, 0, 16, 16, size=3)
    hz.save("block/cell_clamp")
    write_model("cell_rod", {"chrome": chrome, "particle": chrome}, [plain([0, 0, 10.5], [2, 1, 12.5], "#chrome", [0, 0, 2, 1])], None)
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
                    cx = 0.5 if c == 0 else 13.5
                    els.append(plain([cx, 1, 10], [cx + 2, 12, 13], "#cyl", [0, 0, 2, 11]))      # hydraulic cylinder
                    els.append(plain([0, 0, 4], [16, 0.5, 12], "#edge"))                          # sill
                if r == 1:
                    els.append(plain([0, 13, 4], [16, 16, 6.5], "#steel"))                        # header, behind the slot
                    els.append(plain([0, 13, 9.5], [16, 16, 12], "#trim"))                        # header, in front
                model_with(f"{name}_frame_{c}_{r}", {"edge": edge, "steel": steel, "cyl": t("block/cell_cylinder"), "trim": trim,
                                                    "particle": steel}, els)
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(32, 32, seed=1)
        icon.rect(0, 0, 32, 32, (70, 74, 82))
        for j in range(32):
            for i in range(32):
                p = pic.get(i, j)
                if p[3]:
                    icon.px(i, j, p[:3] if p[3] > 120 else mix((40, 50, 60), p[:3], 0.6))
        stripes(icon, 0, 0, 32, 3, a=accent(secure), size=3)
        save_icon(icon, name)
        loot_self(name)
    shaped("containment_cell_door", ["IBI", "GPG", "IBI"], {"I": "iron_ingot", "B": "iron_bars", "G": t("reinforced_glass"), "P": "piston"},
           t("containment_cell_door"), 1, "redstone")
    shapeless("secure_containment_cell_door", [t("containment_cell_door"), "redstone", "iron_ingot"], t("secure_containment_cell_door"), 1,
              "redstone")


# ---- airlock door (2x2) --------------------------------------------------------------------------------------

def airlock_tex(secure):
    c = Canvas(32, 32, seed=600 + secure)
    base = (196, 202, 210) if not secure else (150, 154, 164)
    acc = accent(secure)
    c.noisy(0, 0, 32, 32, base, 3)
    # hazard band round the edge
    stripes(c, 0, 0, 32, 3, a=acc, size=3)
    stripes(c, 0, 29, 32, 3, a=acc, size=3)
    stripes(c, 0, 0, 3, 32, a=acc, size=3, flip=True)
    stripes(c, 29, 0, 3, 32, a=acc, size=3, flip=True)
    # porthole
    for j in range(32):
        for i in range(32):
            d = math.hypot(i + 0.5 - 16, j + 0.5 - 11)
            if d < 4.5:
                c.px(i, j, (40, 60, 72) if (i - j) % 6 else (150, 190, 210))
            elif d < 6:
                c.px(i, j, (90, 96, 106))
            elif d < 6.8:
                c.px(i, j, shade(base, 1.15))
    # ribs and a handle recess
    for y in (19, 24):
        c.rect(4, y, 24, 1, shade(base, 0.75))
        c.rect(4, y + 1, 24, 1, shade(base, 1.1))
    c.rect(5, 13, 3, 6, (60, 64, 72))
    c.rect(6, 14, 1, 4, CHROME)
    # warning triangle
    for k in range(5):
        c.rect(24 - k, 14 + k, 1 + 2 * k, 1, acc)
    c.px(24, 15, BLACK)
    c.px(24, 16, BLACK)
    c.px(24, 18, BLACK)
    c.bevel(0, 0, 32, 32, shade(base, 1.2), shade(base, 0.6))
    wear(c, 30, 3, 3, 29, 29)
    return c


def airlock_doors():
    edge = edge_tex("airlock_edge", (120, 126, 134), 610)
    chrome = metal("airlock_chrome", CHROME, 611)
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
    c = Canvas(w, h, seed=seed)
    c.noisy(0, 0, w, h, base, 2)
    for i in range(w):
        k = 0.94 + 0.12 * c.rng.random()
        for j in range(h):
            p = c.get(i, j)
            c.px(i, j, shade(p[:3], k))
    return c


def elevator_doors():
    fast = brushed(630, (176, 182, 190))
    fast.rect(15, 0, 1, 16, (40, 40, 44))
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
    jamb.bevel(0, 0, 16, 16, (180, 186, 194), (90, 94, 102))
    jamb.save("block/elevator_jamb")
    header = Canvas(32, 16, seed=634)
    header.noisy(0, 0, 32, 16, (52, 54, 60), 3)
    header.bevel(0, 10, 32, 6, (90, 94, 102), (30, 32, 36))
    header.rect(10, 11, 12, 4, (20, 6, 4))           # display window (the renderer writes in it)
    header.bevel(9, 10, 14, 6, (30, 32, 36), (110, 114, 122))
    header.rect(24, 11, 4, 4, (90, 94, 102))
    header.rect(25, 12, 2, 2, AMBER)                  # call button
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
                    # 6 px header across the top: picture row 10..16 of the 32x16 header
                    u0, u1 = (0, 8) if c == 0 else (8, 16)
                    f = {"south": {"texture": "#header", "uv": [u0, 10, u1, 16]}, "north": {"texture": "#header", "uv": [u1, 10, u0, 16]},
                         "up": {"texture": "#jamb"}, "down": {"texture": "#jamb"}, "east": {"texture": "#jamb"}, "west": {"texture": "#jamb"}}
                    els.append(el([0, 10, z0], [16, 16, z0 + 1], f))
            model_with(f"elevator_door_frame_{c}_{r}", {"jamb": t("block/elevator_jamb"), "header": t("block/elevator_header"),
                                                       "particle": t("block/elevator_jamb")}, els)
    door_states("elevator_door", 2, 2, lambda c, r, w, o: f"elevator_door_frame_{c}_{r}")
    icon = Canvas(32, 32, seed=1)
    for j in range(32):
        for i in range(32):
            icon.px(i, j, fast.get(i % 16, j % 16))
    icon.rect(15, 6, 2, 26, (40, 40, 44))
    icon.img.paste(header.img.crop((0, 10, 32, 16)), (0, 0))
    icon.rect(0, 6, 2, 26, (140, 146, 154))
    icon.rect(30, 6, 2, 26, (140, 146, 154))
    save_icon(icon, "elevator_door")
    loot_self("elevator_door")
    shaped("elevator_door", ["IGI", "PBP", "IGI"], {"I": "iron_ingot", "G": "gold_ingot", "P": t("metal_panel"), "B": "bell"},
           t("elevator_door"), 1, "redstone")


# ---- floor hatch ---------------------------------------------------------------------------------------------

def floor_hatch():
    lid = Canvas(seed=640)
    lid.noisy(0, 0, 16, 16, (104, 108, 114), 4)
    for j in range(16):
        for i in range(16):
            if (i + 2 * j) % 6 == 0 or (2 * i - j) % 6 == 0:
                lid.px(i, j, (150, 154, 160))            # diamond plate
    lid.rect(1, 1, 14, 1, HAZARD)
    lid.rect(1, 14, 14, 1, HAZARD)
    lid.rect(1, 1, 1, 14, HAZARD)
    lid.rect(14, 1, 1, 14, HAZARD)
    lid.save("block/floor_hatch_lid")
    under = Canvas(seed=641)
    under.noisy(0, 0, 16, 16, (70, 74, 80), 4)
    for j in (4, 11):
        under.rect(1, j, 14, 1, (50, 52, 58))
    under.save("block/floor_hatch_under")
    rim = Canvas(seed=642)
    stripes(rim, 0, 0, 16, 16, size=2)
    rim.save("block/floor_hatch_rim")
    edge = edge_tex("floor_hatch_edge", (84, 88, 96), 643)
    wheel = Canvas(seed=644)
    wheel.noisy(0, 0, 16, 16, (180, 44, 38), 5)
    wheel.save("block/floor_hatch_wheel")
    chrome = metal("floor_hatch_chrome", CHROME, 645)
    lidf = {"up": {"texture": "#lid", "uv": [1, 1, 15, 15]}, "down": {"texture": "#under", "uv": [1, 1, 15, 15]},
            "north": {"texture": "#edge"}, "south": {"texture": "#edge"}, "east": {"texture": "#edge"}, "west": {"texture": "#edge"}}
    write_model("floor_hatch_lid", {"lid": t("block/floor_hatch_lid"), "under": t("block/floor_hatch_under"), "edge": edge,
                                    "particle": t("block/floor_hatch_lid")},
                [el([1, 13, 1], [15, 16, 15], lidf),
                 plain([3, 14, 14.5], [6, 16.5, 16], "#edge"), plain([10, 14, 14.5], [13, 16.5, 16], "#edge")], None)
    write_model("floor_hatch_wheel", {"wheel": t("block/floor_hatch_wheel"), "chrome": chrome, "particle": t("block/floor_hatch_wheel")}, [
        plain([4, 16.5, 4], [12, 17.5, 5], "#wheel"), plain([4, 16.5, 11], [12, 17.5, 12], "#wheel"),
        plain([4, 16.5, 5], [5, 17.5, 11], "#wheel"), plain([11, 16.5, 5], [12, 17.5, 11], "#wheel"),
        plain([7.5, 16.2, 5], [8.5, 16.8, 11], "#chrome"), plain([5, 16.2, 7.5], [11, 16.8, 8.5], "#chrome"),
        plain([6.5, 16, 6.5], [9.5, 17.6, 9.5], "#chrome")], None)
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
    icon = Canvas(16, 16, seed=1)
    icon.img.paste(lid.img, (0, 0))
    icon.bevel(0, 0, 16, 16, HAZARD, BLACK)
    for i in range(4, 12):
        icon.px(i, 4, (200, 50, 44))
        icon.px(i, 11, (200, 50, 44))
        icon.px(4, i, (200, 50, 44))
        icon.px(11, i, (200, 50, 44))
    icon.rect(7, 7, 2, 2, CHROME)
    save_icon(icon, "floor_hatch")
    loot_self("floor_hatch")
    shapeless("floor_hatch", ["iron_trapdoor", "iron_ingot", "iron_ingot", "redstone"], t("floor_hatch"), 1, "redstone")


def _span(a, b):
    """UV range for a face edge from a to b, shifted to lie inside 0..16 (auto-UV would leave the sprite)."""
    lo, hi = min(a, b), max(a, b)
    if hi - lo >= 16:
        return 0, 16
    base = math.floor(lo / 16) * 16
    lo, hi = lo - base, hi - base
    if hi > 16:
        lo, hi = 16 - (hi - lo), 16
    return round(lo, 3), round(hi, 3)


def boxed(frm, to, tex):
    """Like plain(), but with explicit per-face UVs that never sample outside the texture."""
    (x0, x1), (y0, y1), (z0, z1) = _span(frm[0], to[0]), _span(frm[1], to[1]), _span(frm[2], to[2])
    v = [16 - y1, 16 - y0]
    f = {"north": [16 - x1, v[0], 16 - x0, v[1]], "south": [x0, v[0], x1, v[1]],
         "west": [z0, v[0], z1, v[1]], "east": [16 - z1, v[0], 16 - z0, v[1]],
         "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    return el(frm, to, {d: {"texture": tex, "uv": uv} for d, uv in f.items()})


# ---- revolving door ------------------------------------------------------------------------------------------

DRUM_R = 23.25


def revolving_door():
    glass = Canvas(seed=650)
    for j in range(16):
        for i in range(16):
            hi = (i + j) % 13 == 0
            glass.px(i, j, (235, 250, 255) if hi else (170, 220, 230), 150 if hi else 60)
    glass.save("block/revolving_glass")
    frame = metal("revolving_metal", (54, 58, 66), 651)
    bright = metal("revolving_chrome", CHROME, 652)
    floor = Canvas(seed=653)
    floor.noisy(0, 0, 16, 16, (40, 42, 46), 4)
    for j in range(0, 16, 2):
        floor.rect(0, j, 16, 1, (56, 58, 62))
    floor.save("block/revolving_floor")
    fl = t("block/revolving_floor")
    tex = {"metal": frame, "chrome": bright, "floor": fl, "glass": t("block/revolving_glass")}

    def disc(y0, y1, r, texname):
        out = []
        for z0, z1, hw in disc_rows(8, 8, r):
            out.append(boxed([8 - hw, y0, z0], [8 + hw, y1, z1], texname))
        return out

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

    frame_els = disc(0, 0.25, 24, "#floor") + disc(30, 32, 24, "#metal") + [boxed([6.5, 0, 6.5], [9.5, 30, 9.5], "#chrome")]
    frame_els += segments(0.25, 1.5, 1.0, "#metal") + segments(28.5, 30, 1.0, "#metal")
    # mullions at the ends of each glass wall
    for side in (0, 180):
        for a in (-56, 56):
            ang = math.radians(a + side)
            cx, cz = 8 + math.cos(ang) * DRUM_R, 8 + math.sin(ang) * DRUM_R
            frame_els.append(boxed([cx - 0.75, 0.25, cz - 0.75], [cx + 0.75, 30, cz + 0.75], "#chrome"))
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
    icon = Canvas(16, 16, seed=1)
    for j in range(16):
        for i in range(16):
            d = math.hypot(i + 0.5 - 8, j + 0.5 - 8)
            if d < 7.5:
                icon.px(i, j, (150, 205, 220))
            if 6.5 < d < 7.5 and abs(i + 0.5 - 8) > 3:
                icon.px(i, j, (54, 58, 66))
    for k in range(-7, 8):
        icon.px(8 + k, 8 + k // 3, (54, 58, 66))
        icon.px(8 - k // 3, 8 + k, (54, 58, 66))
    icon.rect(7, 7, 2, 2, CHROME)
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
