#!/usr/bin/env python3
"""Builds the textures, models and data for the big multi-block doors.

    python3 tools/gen_doors.py

The doors are drawn by BigDoorRenderer from standalone models (the moving parts) on top of each block's static frame
model. Models are drawn facing north with the side the door was placed from at +z ("south"), +x to the right.
Pictures use 16 px per block, so a 2x2 door's front is a 32x32 texture and each block's model maps its share of it.
Needs Pillow; shares its palette and helpers with gen_facility.py.
"""
import math

import numpy as np

from PIL import Image

from hd import HD, blend, tint

from gen_facility import (ASSETS, BLACK, CLEAR, GRAPHITE, GREEN, HAZARD, HORIZONTAL, RED, STEEL, STEEL_HI, STEEL_LO, TEAL,
                          WHITE, WHITE_LO, el, item_model, loot_self, model, shaped, shapeless, states, t)
import os

AMBER = (255, 170, 40)
CHROME = (186, 192, 200)


# ---- drawing helpers ------------------------------------------------------------------------------------
# Every door picture is an HD canvas (hd.py): 64 texels per block, anti-aliased. Coordinates stay in model pixels.

def rivet(c, x, y, r=0.75):
    """A domed rivet filling the model pixel (x, y)."""
    c.rivet(x + 0.5, y + 0.5, r)


def stripes(c, x, y, w, h, a=HAZARD, b=BLACK, size=3, flip=False, r=0.0):
    c.stripes(x, y, w, h, a, b, size, flip, r)


def plate(c, x, y, w, h, base, amp=3, r=0.75):
    c.panel(x, y, w, h, base, r=r, amp=amp)


def edge_tex(name, base, seed):
    """Side faces of door slabs: brushed metal with a few machined grooves."""
    c = HD(seed=seed)
    c.brushed(0, 0, 16, 16, base, horizontal=True, amp=0.08)
    for j in (3.5, 7.5, 11.5, 15.5):
        c.groove(0, j, 16, j, base, 0.35)
    c.grime(0.1)
    c.save(f"block/{name}")
    return t(f"block/{name}")


def save_icon(front, name):
    """Shrinks a full door picture into a 32x32 item icon."""
    img = front.img
    w, h = img.size
    k = 31 / max(w, h)
    small = img.resize((max(1, round(w * k)), max(1, round(h * k))), Image.LANCZOS)
    icon = Image.new("RGBA", (32, 32), CLEAR)
    icon.paste(small, ((32 - small.width) // 2, 32 - small.height))
    px = icon.load()
    for yy in range(32):
        for xx in range(32):
            r, g, b, a = px[xx, yy]
            px[xx, yy] = (r, g, b, 255 if a > 110 else 0)
    path = os.path.join(ASSETS, "textures", "item", name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    icon.save(path)
    item_model(name, {"parent": "minecraft:item/generated", "textures": {"layer0": t(f"item/{name}")}})


# ---- model helpers ---------------------------------------------------------------------------------------

def box(frm, to, front, back, side, tex_w, tex_h, ox=0, oy=0, faces="nsewud", shift=(0, 0)):
    """A box whose front (+z) and back faces show their part of a tex_w x tex_h door picture.

    frm/to are in door pixels (whole-door coordinates); ox/oy is the block's corner in door pixels, subtracted so the
    model sits in its own block. shift moves the picture lookup (for parts drawn somewhere else than they sit).
    """
    x0, y0, z0 = frm
    x1, y1, z1 = to
    su, sv = 16 / tex_w, 16 / tex_h
    px0, px1 = x0 + shift[0], x1 + shift[0]
    py0, py1 = y0 + shift[1], y1 + shift[1]
    u0, u1 = px0 * su, px1 * su
    v0, v1 = (tex_h - py1) * sv, (tex_h - py0) * sv
    f = {}
    if "s" in faces:
        f["south"] = {"texture": front, "uv": [u0, v0, u1, v1]}
    if "n" in faces:
        f["north"] = {"texture": back, "uv": [u1, v0, u0, v1]}
    if "e" in faces:
        f["east"] = {"texture": side, "uv": [0, 0, min(16, z1 - z0), min(16, y1 - y0)]}
    if "w" in faces:
        f["west"] = {"texture": side, "uv": [0, 0, min(16, z1 - z0), min(16, y1 - y0)]}
    if "u" in faces:
        f["up"] = {"texture": side, "uv": [0, 0, min(16, x1 - x0), min(16, z1 - z0)]}
    if "d" in faces:
        f["down"] = {"texture": side, "uv": [0, 0, min(16, x1 - x0), min(16, z1 - z0)]}
    return el([x0 - ox, y0 - oy, z0], [x1 - ox, y1 - oy, z1], f)


def plain(frm, to, tex, uv=None):
    f = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        f[d] = {"texture": tex} if uv is None else {"texture": tex, "uv": uv}
    return el(frm, to, f)


def disc_rows(cx, cy, r):
    """Horizontal strips (y0, y1, half_width) approximating a disc, merged where widths repeat."""
    rows = []
    for y in range(int(cy - r), int(cy + r)):
        d = (y + 0.5 - cy)
        hw = round(math.sqrt(max(0.0, r * r - d * d)))
        if hw <= 0:
            continue
        if rows and rows[-1][2] == hw and rows[-1][1] == y:
            rows[-1][1] = y + 1
        else:
            rows.append([y, y + 1, hw])
    return rows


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


def boxed(frm, to, tex, faces="nsewud"):
    """Like plain(), but with explicit per-face UVs that never sample outside the texture."""
    (x0, x1), (y0, y1), (z0, z1) = _span(frm[0], to[0]), _span(frm[1], to[1]), _span(frm[2], to[2])
    v = [16 - y1, 16 - y0]
    f = {"north": [16 - x1, v[0], 16 - x0, v[1]], "south": [x0, v[0], x1, v[1]],
         "west": [z0, v[0], z1, v[1]], "east": [16 - z1, v[0], 16 - z0, v[1]],
         "up": [x0, z0, x1, z1], "down": [x0, 16 - z1, x1, 16 - z0]}
    return el(frm, to, {d: {"texture": tex, "uv": uv} for d, uv in f.items() if d[0] in faces})


def tube(cx, cy, r, z0, z1, tex, thick=0.5, axis="z", n=16):
    """A round wall: 16 flat segments whose outer faces sit at radius r round (cx, cy).

    Block models only allow rotations in steps of 22.5 degrees, which is exactly what a 16-sided ring needs: each
    segment is laid out straight up, down, left or right of the centre, then turned by 0, +-22.5 or -45 degrees.
    axis "z": a ring in the x/y plane, z0..z1 deep (round door openings). axis "y": a ring in the x/z plane at heights
    z0..z1, with (cx, cy) being (x, z).
    """
    L = 2 * r * math.tan(math.pi / n) + 0.06
    out = []
    for k in range(n):
        th = k * 360 / n
        q = round(th / 90)
        rot = th - q * 90
        q %= 4
        a = {0: ([r - thick, -L / 2], [r, L / 2]), 1: ([-L / 2, r - thick], [L / 2, r]),
             2: ([-r, -L / 2], [-r + thick, L / 2]), 3: ([-L / 2, -r], [L / 2, -r + thick])}[q]
        (u0, w0), (u1, w1) = a
        if axis == "z":
            frm, to, origin = [cx + u0, cy + w0, z0], [cx + u1, cy + w1, z1], [cx, cy, z0]
        else:
            frm, to, origin = [cx + u0, z0, cy + w0], [cx + u1, z1, cy + w1], [cx, z0, cy]
        e = boxed(frm, to, tex)
        if rot:
            e["rotation"] = {"origin": origin, "axis": axis, "angle": rot}
        out.append(e)
    return out


def slab_faces(col, row, cols, rows, z0, z1, tex):
    """The outer side faces of a door slab cut into blocks: only the faces on the slab's outside edges."""
    faces = ("w" if col == 0 else "") + ("e" if col == cols - 1 else "") + ("d" if row == 0 else "") + ("u" if row == rows - 1 else "")
    return [boxed([0, 0, z0], [16, 16, z1], tex, faces)] if faces else []


def write_model(name, textures, elements, parent="minecraft:block/block", render_type=None):
    data = {"textures": textures, "elements": elements}
    if parent:
        data["parent"] = parent
    if render_type:
        data["render_type"] = render_type
    model(name, data)


def door_states(name, width, height, pick, extra_keys=("open",)):
    """Blockstates for every block of a door. pick(col, row, width, open) -> model name (without block/)."""
    variants = {}
    widths = range(1, 5)
    for facing, rot in HORIZONTAL.items():
        for w in widths:
            for col in range(4):
                for row in range(3):
                    for open_ in ("true", "false"):
                        m = pick(min(col, max(0, w - 1), width - 1), min(row, height - 1), max(2, min(w, width)), open_ == "true")
                        v = {"model": t(f"block/{m}")}
                        if rot:
                            v["y"] = rot
                        variants[f"facing={facing},col={col},row={row},open={open_},width={w}"] = v
    states(name, variants)


# ---- 2x2 double lab door ---------------------------------------------------------------------------------------

GLASS_BLUE = (150, 200, 220)


def window(c, x, y, w, h, dark=False, r=1.0):
    """A rounded window: a dark gasket, tinted glass and soft reflections."""
    c.fill(c.box(x - 0.5, y - 0.5, x + w + 0.5, y + h + 0.5, r + 0.5), (34, 36, 42))
    c.fill(c.box(x, y, x + w, y + h, r), (50, 86, 104) if dark else (120, 170, 192))
    g = c.box(x, y, x + w, y + h, r)
    c.shade(g, 1 + 0.25 * np.clip(1 - (c.Y - y) / max(h, 1), 0, 1))
    k = (c.X - x) + (c.Y - y) * 0.7
    c.fill(g * ((k > w * 0.25) & (k < w * 0.25 + 1.2)), (230, 246, 255), 0.55)
    c.fill(g * ((k > w * 0.25 + 2) & (k < w * 0.25 + 2.5)), (230, 246, 255), 0.4)


def double_front(secure):
    """32x32: the two panels as they meet in the middle. Header strip (y 0-1) is drawn by the frame."""
    c = HD(32, 32, seed=300 + secure)
    body = GRAPHITE if secure else WHITE
    acc = RED if secure else TEAL
    for x0 in (1, 16):
        c.panel(x0, 2, 15, 30, body, r=0.6, amp=2)
    c.rect(15.3, 2, 1.4, 30, BLACK)
    for x in (14.2, 17.0):
        c.fill(c.box(x - 0.4, 3, x + 1.2, 31, 0.6), acc, 0.25)
        c.rect(x, 3.2, 0.8, 27.6, acc, r=0.4)
        c.rect(x + 0.15, 3.4, 0.3, 27, blend(acc, (255, 255, 255), 0.5), op=0.7, r=0.15)
    if secure:
        for x0 in (3.5, 19.5):
            window(c, x0, 5.5, 9, 4.5, dark=True, r=0.8)
        c.stripes(2.5, 24, 11.5, 6, HAZARD, BLACK, 3, flip=True, r=0.8)
        c.stripes(18, 24, 11.5, 6, HAZARD, BLACK, 3, r=0.8)
        c.rect(2.5, 13, 11.5, 0.8, RED, r=0.4)
        c.rect(18, 13, 11.5, 0.8, RED, r=0.4)
        # keypad on the right panel
        c.fill(c.box(24.5, 14.5, 29.5, 21.5, 0.8), (26, 28, 32))
        c.rect(25.2, 15.2, 3.6, 1.3, (60, 140, 90), r=0.3)
        for j in range(2):
            for i in range(2):
                c.fill(c.disc(26 + i * 2, 18.2 + j * 1.8, 0.6), (150, 156, 166))
        for x0 in (4, 20):
            rivet(c, x0, 21)
            rivet(c, x0 + 7, 21)
    else:
        for x0 in (3.8, 19.2):
            window(c, x0, 5, 9, 11.5, r=1.2)
        c.rect(2.5, 19, 11.5, 0.8, TEAL, r=0.4)
        c.rect(18, 19, 11.5, 0.8, TEAL, r=0.4)
        for x0 in (2.5, 18):
            c.panel(x0, 26.5, 11.5, 4.5, WHITE_LO, r=0.6, amp=2)
            c.rect(x0 + 4, 21.6, 3.5, 1.6, STEEL_HI, r=0.5)
    c.grime(0.06)
    return c


def header_tex(lit):
    c = HD(seed=310 + lit)
    c.brushed(0, 0, 16, 16, STEEL)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO, 0.5)
    col = GREEN if lit else RED
    c.fill(c.box(0.6, 6.2, 15.4, 9.8, 1.2), col, 0.3 if lit else 0.15)
    c.rect(1, 6.8, 14, 2.4, (24, 26, 30), r=1.1)
    c.rect(1.3, 7.1, 13.4, 1.8, col, r=0.9)
    c.rect(1.8, 7.3, 12.4, 0.5, blend(col, (255, 255, 255), 0.55), r=0.25)
    return c


def double_doors():
    edge = edge_tex("big_door_edge", STEEL, 320)
    header_tex(True).save("block/large_door_header_open")
    header_tex(False).save("block/large_door_header_closed")
    for secure in (0, 1):
        name = "large_security_door" if secure else "large_lab_door"
        front = double_front(secure)
        front.save(f"block/{name}")
        tex = t(f"block/{name}")
        txs = {"front": tex, "side": edge, "particle": tex}
        write_model(f"{name}_panel_left", txs, [box([1, 0, 7], [16, 30, 9], "#front", "#front", "#side", 32, 32)], None)
        write_model(f"{name}_panel_right", txs, [box([16, 0, 7], [31, 30, 9], "#front", "#front", "#side", 32, 32, ox=16)], None)
        # frame: 1 px jambs, a 2 px header with the status light
        for col in (0, 1):
            for row in (0, 1):
                for lit in (0, 1):
                    els = []
                    if col == 0:
                        els.append(plain([0, 0, 6], [1, 16 if row == 0 else 14, 10], "#frame"))
                    else:
                        els.append(plain([15, 0, 6], [16, 16 if row == 0 else 14, 10], "#frame"))
                    if row == 1:
                        hdr = {d: {"texture": "#frame"} for d in ("north", "east", "west", "up", "down")}
                        hdr["south"] = {"texture": "#header", "uv": [0, 6, 16, 10]}
                        hdr["north"] = {"texture": "#header", "uv": [16, 6, 0, 10]}
                        els.append(el([0, 14, 6], [16, 16, 10], hdr))
                    write_model(f"{name}_frame_{col}_{row}{'_lit' if lit else ''}",
                                {"frame": t("block/door_frame"), "header": t(f"block/large_door_header_{'open' if lit else 'closed'}"),
                                 "particle": tex}, els)
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}{'_lit' if o and r == 1 else ''}")
        icon = front.copy()
        icon.rect(0, 0, 1, 32, STEEL)
        icon.rect(31, 0, 1, 32, STEEL)
        icon.rect(0, 0, 32, 2, STEEL)
        icon.rect(2, 0.6, 28, 0.8, RED if secure else GREEN, r=0.4)
        save_icon(icon, name)
        loot_self(name)
    shapeless("large_lab_door", [t("lab_door"), t("lab_door"), "iron_ingot"], t("large_lab_door"), 1, "redstone")
    shapeless("large_security_door", [t("large_lab_door"), "redstone", "iron_ingot"], t("large_security_door"), 1, "redstone")


# ---- 2x2 airtight bulkhead -------------------------------------------------------------------------------------

HATCH_R = 13      # hatch body radius == opening radius
LIP_R = 15        # sealing lip
CX = CY = 16
CUTOUT_MIPPED = "minecraft:cutout_mipped"


def bulkhead_frame_tex(secure):
    c = HD(32, 32, seed=330 + secure)
    base = STEEL_LO if secure else STEEL
    c.panel(0, 0, 32, 32, base, r=0.8)
    ang = c.angle(CX, CY)
    c.fill(c.ring(CX, CY, LIP_R + 2, LIP_R + 3.2), tint(base, 0.6))
    c.fill(c.ring(CX, CY, LIP_R + 3.2, LIP_R + 3.6), tint(base, 1.3), 0.7)
    band = c.ring(CX, CY, LIP_R - 0.2, LIP_R + 2)
    if secure:
        c.fill(band, BLACK)
        c.fill(band * ((np.floor(ang / 22.5) % 2) == 0), HAZARD)
    else:
        c.fill(band, HAZARD)
    c.shade(band, 1 + 0.18 * np.cos(np.radians(ang + 135)))
    c.fill(c.ring(CX, CY, HATCH_R, HATCH_R + 1.0), (30, 32, 36))     # the opening's dark lip
    for x, y in ((1.6, 1.6), (30.4, 1.6), (1.6, 30.4), (30.4, 30.4), (16, 0.9), (0.9, 16), (31.1, 16), (16, 31.1)):
        c.rivet(x, y, 0.7)
    for x, y in ((4, 4), (28, 4), (4, 28), (28, 28)):
        c.bolt_hex(x, y, 1.1)
    c.grime(0.1)
    c.erase(c.disc(CX, CY, HATCH_R))
    return c


def bulkhead_hatch_tex(secure):
    c = HD(32, 32, seed=340 + secure)
    base = (110, 116, 126)
    ang = c.angle(CX, CY)
    # a shallow dome: lit up-left
    lit = 1 + 0.16 * np.clip(((CX - c.X) + (CY - c.Y)) / LIP_R, -1, 1)
    col = np.clip(np.asarray(base, np.float32)[None, None] * (lit * (1 + 0.03 * c.vnoise(2, 1)))[..., None], 0, 255)
    c.fill(c.disc(CX, CY, LIP_R), col)
    c.fill(c.ring(CX, CY, LIP_R - 1.4, LIP_R), tint(base, 0.72))
    c.fill(c.ring(CX, CY, HATCH_R - 1.1, HATCH_R - 0.4), tint(base, 1.2))
    c.fill(c.ring(CX, CY, 8.6, 9.2), tint(base, 0.75))
    c.fill(c.ring(CX, CY, 9.2, 9.7), tint(base, 1.25), 0.8)
    if secure:
        band = c.ring(CX, CY, 10.5, 12.3)
        c.fill(band, BLACK)
        c.fill(band * ((np.floor(ang / 30) % 2) == 0), HAZARD)
    for a in range(12):
        an = a * math.pi / 6
        c.rivet(CX + math.cos(an) * 13.9, CY + math.sin(an) * 13.9, 0.6)
    # pressure gauge and status lamp
    c.fill(c.disc(23.5, 6.5, 2.1), (40, 42, 46))
    c.fill(c.disc(23.5, 6.5, 1.7), (232, 230, 220))
    c.fill(c.capsule(23.5, 6.5, 24.6, 5.6, 0.3), RED)
    c.lamp(8, 23, 1.0, RED if secure else GREEN)
    if secure:
        c.fill(c.box(20.5, 19.5, 25.5, 25, 0.7), (28, 30, 34))
        c.rect(21.3, 20.3, 3.4, 1.2, (80, 200, 120), r=0.3)
    c.grime(0.08)
    return c


def bulkhead_doors():
    edge = edge_tex("bulkhead_edge", (88, 94, 104), 350)
    chrome = HD(seed=351)
    chrome.brushed(0, 0, 16, 16, CHROME, horizontal=False, amp=0.1)
    chrome.shade(1, 1 + 0.18 * np.cos(chrome.X / 16 * math.pi * 2))
    chrome.save("block/bulkhead_chrome")
    wheel = HD(seed=352)
    wheel.noisy(0, 0, 16, 16, (170, 40, 36), 4)
    wheel.shade(1, 1 + 0.2 * np.cos(wheel.Y / 16 * math.pi * 2))
    wheel.scratches(12, col=(220, 200, 196), op=0.3)
    wheel.save("block/bulkhead_wheel")

    # the wheel: a round rim, a cross of spokes and a hub, centred on the hatch
    rim = tube(0, 0, 8, 13, 15, "#wheel", thick=1.8)
    spokes = [plain([-7, -0.75, 12.5], [7, 0.75, 13.5], "#chrome", [0, 0, 14, 1]),
              plain([-0.75, -7, 12.5], [0.75, 7, 13.5], "#chrome", [0, 0, 1, 14]),
              *tube(0, 0, 2, 12, 15.5, "#chrome", thick=2)]
    write_model("bulkhead_wheel", {"wheel": t("block/bulkhead_wheel"), "chrome": t("block/bulkhead_chrome"),
                                   "particle": t("block/bulkhead_wheel")}, rim + spokes, None)
    write_model("bulkhead_bolt", {"chrome": t("block/bulkhead_chrome"), "particle": t("block/bulkhead_chrome")},
                [plain([11, -1.5, 12], [17, 1.5, 13.5], "#chrome", [0, 0, 6, 3])], None)

    for secure in (0, 1):
        name = "secure_bulkhead_door" if secure else "bulkhead_door"
        ftex = bulkhead_frame_tex(secure)
        ftex.save(f"block/{name}_frame")
        htex = bulkhead_hatch_tex(secure)
        htex.save(f"block/{name}_hatch")
        fr, ha = t(f"block/{name}_frame"), t(f"block/{name}_hatch")

        # hatch: a round body inside the opening and a wider sealing lip in front, each a pair of round faces (the
        # picture is see-through outside the circle) joined by a 16-sided wall; the hinge knuckle on the left
        els = [box([1, 1, 12], [31, 31, 12], "#hatch", "#hatch", "#edge", 32, 32, faces="s"),
               box([1, 1, 11.02], [31, 31, 11.02], "#hatch", "#hatch", "#edge", 32, 32, faces="n"),
               box([1, 1, 5], [31, 31, 5], "#hatch", "#hatch", "#edge", 32, 32, faces="n")]
        els += tube(CX, CY, HATCH_R - 0.05, 5, 11, "#edge") + tube(CX, CY, LIP_R - 0.1, 11, 12, "#edge")
        els.append(plain([0, 11, 11], [2, 21, 13], "#chrome", [0, 0, 2, 10]))
        els.append(plain([1, 13, 11.5], [6, 19, 12.5], "#chrome", [0, 0, 5, 6]))
        write_model(f"{name}_hatch", {"hatch": ha, "edge": edge, "chrome": t("block/bulkhead_chrome"), "particle": ha}, els, None,
                    CUTOUT_MIPPED)

        # frame: a 2x2 plate with a round opening: front and back faces with the hole cut in the picture, a round wall
        # lining the opening, and side faces round the outside
        for col in (0, 1):
            for row in (0, 1):
                ox, oy = col * 16, row * 16
                els = [box([ox, oy, 11], [ox + 16, oy + 16, 11], "#front", "#front", "#edge", 32, 32, ox, oy, faces="s"),
                       box([ox, oy, 4], [ox + 16, oy + 16, 4], "#front", "#front", "#edge", 32, 32, ox, oy, faces="n")]
                els += slab_faces(col, row, 2, 2, 4, 11, "#edge")
                if col == 0 and row == 0:
                    els += tube(CX, CY, HATCH_R + 0.5, 4, 11, "#edge")
                if col == 0:
                    lo, hi = (7, 11) if row == 0 else (21, 25)
                    els.append(plain([0, lo - oy, 11], [2, hi - oy, 13], "#chrome", [0, 0, 2, 4]))
                write_model(f"{name}_frame_{col}_{row}", {"front": fr, "edge": edge, "chrome": t("block/bulkhead_chrome"),
                                                         "particle": fr}, els, render_type=CUTOUT_MIPPED)
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = ftex.copy()
        icon.paste(htex)
        icon.fill(icon.capsule(CX - 6, CY, CX + 6, CY, 1.2) + icon.capsule(CX, CY - 6, CX, CY + 6, 1.2), (190, 50, 44))
        icon.fill(icon.ring(CX, CY, 6, 7.2), (190, 50, 44))
        save_icon(icon, name)
        loot_self(name)
    shaped("bulkhead_door", ["IPI", "PDP", "IPI"], {"I": "iron_block", "P": t("metal_panel"), "D": "iron_door"},
           t("bulkhead_door"), 1, "redstone")
    shapeless("secure_bulkhead_door", [t("bulkhead_door"), "redstone", "iron_ingot"], t("secure_bulkhead_door"), 1, "redstone")


# ---- 3x3 blast door --------------------------------------------------------------------------------------------

def blast_tex(secure):
    c = HD(48, 48, seed=360 + secure)
    base = (92, 96, 102) if not secure else (78, 80, 88)
    c.noisy(0, 0, 48, 48, base, 4)
    c.fill(c.box(3, 3, 45, 5, 0.5), tint(base, 0.7))
    # vertical reinforcement behind the ribs
    for x in (13.5, 32.5):
        c.panel(x, 5, 2.5, 34, tint(base, 0.88), r=0.6, amp=2)
    # heavy horizontal ribs with hex bolts
    for y in (8, 20, 32):
        c.fill(c.box(3, y + 3, 45, y + 4.2, 0.6), (20, 22, 26), 0.5)
        c.panel(3, y, 42, 3.4, tint(base, 1.15), r=1.0, amp=2)
        for x in range(5, 44, 6):
            c.bolt_hex(x + 0.5, y + 1.7, 0.8, tint(base, 1.35))
    c.stripes(3, 39, 42, 5.5, HAZARD, BLACK, 4, r=0.8)
    c.rect(3, 44.2, 42, 0.8, BLACK)
    if secure:
        c.fill(c.box(18.5, 12.5, 29.5, 18.5, 1), (28, 30, 34))
        c.rect(19.5, 13.5, 9, 1.2, RED, r=0.5)
        c.rect(20.5, 15.8, 7, 1, (150, 156, 166), r=0.4)
        c.rect(3, 26, 42, 0.8, RED, r=0.4)
    else:
        # warning sign: a rounded yellow triangle with an exclamation mark
        tri = c.poly([(24, 11.6), (29.6, 18.6), (18.4, 18.6)])
        c.fill(c.poly([(24, 10.6), (30.8, 19.2), (17.2, 19.2)]), BLACK)
        c.fill(tri, HAZARD)
        c.fill(c.capsule(24, 13.4, 24, 16.0, 0.9), BLACK)
        c.fill(c.disc(24, 17.4, 0.5), BLACK)
    c.grime(0.16, cell=6)
    c.scratches(20, (3, 3, 45, 39), op=0.2)
    return c


def blast_frame_tex():
    c = HD(seed=370)
    c.stripes(0, 0, 16, 16, HAZARD, (40, 40, 44), 4)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO, 0.6)
    c.grime(0.15)
    return c


def beacon_tex(lit):
    c = HD(seed=380 + lit)
    col = (255, 196, 70) if lit else (150, 96, 30)
    c.noisy(0, 0, 16, 16, col, 3)
    c.shade(1, 1 + 0.3 * np.clip(1 - c.Y / 16, 0, 1) - 0.15)
    # a bright reflector sweeping round makes the spin visible
    refl = np.clip(1 - np.abs(c.X - 2) / 2.5, 0, 1)
    c.fill(refl, (255, 250, 210) if lit else tint(col, 1.3), 0.9)
    c.fill(c.box(7.5, 0, 10, 16), tint(col, 0.7), 0.6)
    return c


def blast_doors():
    edge = edge_tex("blast_door_edge", (74, 78, 86), 371)
    blast_frame_tex().save("block/blast_door_frame")
    beacon_tex(False).save("block/blast_door_beacon")
    beacon_tex(True).save("block/blast_door_beacon_lit")
    base = HD(seed=382)
    base.brushed(0, 0, 16, 16, (40, 42, 48))
    base.save("block/beacon_base")
    for lit in ("", "_lit"):
        write_model(f"blast_door_beacon{lit}", {"glass": t(f"block/blast_door_beacon{lit}"), "base": t("block/beacon_base"),
                                                "particle": t(f"block/blast_door_beacon{lit}")},
                    tube(8, 8, 2.6, -1, 0.5, "#base", thick=2.6, axis="y") + tube(8, 8, 2.1, 0.5, 4, "#glass", thick=2.1, axis="y")
                    + tube(8, 8, 1.6, 4, 4.5, "#base", thick=1.6, axis="y"), None)
    for secure in (0, 1):
        name = "secure_blast_door" if secure else "blast_door"
        front = blast_tex(secure)
        front.save(f"block/{name}")
        tex = t(f"block/{name}")
        txs = {"front": tex, "side": edge, "particle": tex}
        for c in range(3):
            for r in range(3):
                x0, x1 = max(3, c * 16), min(45, c * 16 + 16)
                y0, y1 = r * 16, min(45, r * 16 + 16)
                faces = "ns" + ("w" if c == 0 else "") + ("e" if c == 2 else "") + ("d" if r == 0 else "") + ("u" if r == 2 else "")
                write_model(f"{name}_panel_{c}_{r}", txs,
                            [box([x0, y0, 5], [x1, y1, 11], "#front", "#front", "#side", 48, 48, c * 16, r * 16, faces)], None)
        for c in range(3):
            for r in range(3):
                els = []
                if c == 0:
                    els.append(plain([0, 0, 3], [3, 16, 13], "#frame"))
                if c == 2:
                    els.append(plain([13, 0, 3], [16, 16, 13], "#frame"))
                if r == 2:
                    els.append(plain([0, 13, 3], [16, 16, 13], "#frame"))
                if r == 0:
                    els.append(plain([0, 0, 4], [16, 0.5, 12], "#edge"))
                write_model(f"{name}_frame_{c}_{r}", {"frame": t("block/blast_door_frame"), "edge": edge, "particle": tex}, els)
        door_states(name, 3, 3, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = front.copy()
        icon.stripes(0, 0, 3, 48, HAZARD, BLACK, 4)
        icon.stripes(45, 0, 3, 48, HAZARD, BLACK, 4)
        icon.stripes(0, 45, 48, 3, HAZARD, BLACK, 4)
        save_icon(icon, name)
        loot_self(name)
    shaped("blast_door", ["OIO", "IRI", "OIO"], {"O": "obsidian", "I": "iron_block", "R": "redstone_block"},
           t("blast_door"), 1, "redstone")
    shapeless("secure_blast_door", [t("blast_door"), "redstone", "iron_ingot"], t("secure_blast_door"), 1, "redstone")


# ---- roll-up shutter ------------------------------------------------------------------------------------------

def shutter_slat_tex(secure):
    c = HD(seed=390 + secure)
    base = (150, 156, 164) if not secure else (120, 124, 132)
    c.brushed(0, 0, 16, 16, base, horizontal=True, amp=0.05)
    # corrugated: each 3 px slat is a rounded ridge
    c.shade(1, 1 + 0.28 * np.cos((c.Y % 3) / 3 * math.pi * 2 + 0.6))
    c.grime(0.1)
    return c


def shutter_bar_tex(secure):
    c = HD(seed=395 + secure)
    if secure:
        c.stripes(0, 0, 16, 3.4, HAZARD, BLACK, 2)
    else:
        c.brushed(0, 0, 16, 3.4, (70, 74, 82))
    c.rect(0, 3.2, 16, 0.8, BLACK)
    c.fill(c.capsule(6.5, 0.4, 6.5, 2, 0.8) + c.capsule(9.5, 0.4, 9.5, 2, 0.8) + c.capsule(6.5, 2, 9.5, 2, 0.8), CHROME)
    c.brushed(0, 4, 16, 12, (70, 74, 82))
    return c


def housing_tex(secure):
    c = HD(seed=397 + secure)
    c.panel(0, 0, 16, 16, (104, 110, 120), r=0.6)
    c.groove(0.5, 12, 15.5, 12, (104, 110, 120), 0.5)
    if secure:
        c.stripes(1, 13, 14, 2, HAZARD, BLACK, 2, r=0.5)
    for x in (1.6, 14.4):
        c.rivet(x, 2.4, 0.7)
    c.grime(0.08)
    return c


def shutter_doors():
    edge = edge_tex("shutter_edge", (110, 116, 124), 398)
    for secure in (0, 1):
        name = "secure_shutter_door" if secure else "shutter_door"
        slat, bar, housing = shutter_slat_tex(secure), shutter_bar_tex(secure), housing_tex(secure)
        slat.save(f"block/{name}_slat")
        bar.save(f"block/{name}_bar")
        housing.save(f"block/{name}_housing")
        st, bt, ht = t(f"block/{name}_slat"), t(f"block/{name}_bar"), t(f"block/{name}_housing")
        write_model(f"{name}_slat", {"slat": st, "edge": edge, "particle": st}, [el([0, 0, 7.5], [16, 3, 8.5], {
            "south": {"texture": "#slat", "uv": [0, 0, 16, 3]}, "north": {"texture": "#slat", "uv": [16, 0, 0, 3]},
            "up": {"texture": "#edge", "uv": [0, 0, 16, 1]}, "down": {"texture": "#edge", "uv": [0, 0, 16, 1]},
            "east": {"texture": "#edge", "uv": [0, 0, 1, 3]}, "west": {"texture": "#edge", "uv": [0, 0, 1, 3]}})], None)
        write_model(f"{name}_bar", {"bar": bt, "edge": edge, "particle": bt}, [el([0, 0, 7], [16, 4, 9], {
            "south": {"texture": "#bar", "uv": [0, 0, 16, 4]}, "north": {"texture": "#bar", "uv": [16, 0, 0, 4]},
            "up": {"texture": "#edge", "uv": [0, 0, 16, 2]}, "down": {"texture": "#bar", "uv": [0, 14, 16, 16]},
            "east": {"texture": "#edge", "uv": [0, 0, 2, 4]}, "west": {"texture": "#edge", "uv": [0, 0, 2, 4]}})], None)
        for pos in ("left", "middle", "right"):
            for r in range(3):
                els = []
                rail_top = 16 if r < 2 else 8
                if pos == "left":
                    els.append(plain([0, 0, 6], [1.5, rail_top, 10], "#edge"))
                if pos == "right":
                    els.append(plain([14.5, 0, 6], [16, rail_top, 10], "#edge"))
                if r == 2:
                    hf = {d: {"texture": "#housing"} for d in ("north", "south", "up", "down", "east", "west")}
                    hf["south"]["uv"] = [0, 0, 16, 8]
                    hf["north"]["uv"] = [16, 0, 0, 8]
                    hf["up"]["uv"] = [0, 0, 16, 10]
                    hf["down"]["uv"] = [0, 0, 16, 10]
                    hf["east"]["uv"] = [0, 0, 10, 8]
                    hf["west"]["uv"] = [0, 0, 10, 8]
                    els.append(el([0, 8, 3], [16, 16, 13], hf))
                write_model(f"{name}_frame_{pos}_{r}", {"edge": edge, "housing": ht, "particle": ht}, els)

        def pick(c, r, w, o, n=name):
            pos = "left" if c == 0 else "right" if c == w - 1 else "middle"
            return f"{n}_frame_{pos}_{r}"
        door_states(name, 4, 3, pick)
        hs = housing.img
        sl = slat.img
        b = bar.img
        from hd import S
        big = Image.new("RGBA", (64 * S, 48 * S))
        for x in range(0, 64, 16):
            big.paste(hs.crop((0, 0, 16 * S, 8 * S)), (x * S, 0))
            for y in range(8, 44, 3):
                big.paste(sl.crop((0, 0, 16 * S, 3 * S)), (x * S, y * S))
            big.paste(b.crop((0, 0, 16 * S, 4 * S)), (x * S, 44 * S))
        icon_img(big, name, (0, 8, 2, 40), (62, 8, 2, 40))
        loot_self(name)
    shaped("shutter_door", ["ICI", "III", "ICI"], {"I": "iron_ingot", "C": "chain"}, t("shutter_door"), 1, "redstone")
    shapeless("secure_shutter_door", [t("shutter_door"), "redstone", "iron_ingot"], t("secure_shutter_door"), 1, "redstone")


def icon_img(big, name, *rails):
    """save_icon for a picture that's already a PIL image (with optional dark rails drawn on, in model pixels)."""
    from hd import S

    class _P:
        img = big
    from PIL import ImageDraw
    d = ImageDraw.Draw(big)
    for x, y, w, h in rails:
        d.rectangle([x * S, y * S, (x + w) * S - 1, (y + h) * S - 1], fill=STEEL_LO + (255,))
    save_icon(_P, name)


def main():
    double_doors()
    bulkhead_doors()
    blast_doors()
    shutter_doors()
    print("door assets written")


if __name__ == "__main__":
    main()
