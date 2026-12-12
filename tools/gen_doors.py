#!/usr/bin/env python3
"""Builds the textures, models and data for the big multi-block doors.

    python3 tools/gen_doors.py

The doors are drawn by BigDoorRenderer from standalone models (the moving parts) on top of each block's static frame
model. Models are drawn facing north with the side the door was placed from at +z ("south"), +x to the right.
Pictures use 16 px per block, so a 2x2 door's front is a 32x32 texture and each block's model maps its share of it.
Needs Pillow; shares its palette and helpers with gen_facility.py.
"""
import math

from PIL import Image

from gen_facility import (ASSETS, BLACK, CLEAR, GRAPHITE, GREEN, GROUT, HAZARD, HORIZONTAL, RED, STEEL, STEEL_HI,
                          STEEL_LO, TEAL, TEAL_GLOW, WHITE, WHITE_HI, WHITE_LO, Canvas, el, item_model, loot_self, mix,
                          model, shade, shaped, shapeless, states, t)
import os

AMBER = (255, 170, 40)
CHROME = (186, 192, 200)


# ---- drawing helpers ------------------------------------------------------------------------------------

def rivet(c, x, y):
    c.px(x, y, STEEL_HI)
    c.px(x + 1, y + 1, STEEL_LO)


def stripes(c, x, y, w, h, a=HAZARD, b=BLACK, size=3, flip=False):
    for j in range(y, y + h):
        for i in range(x, x + w):
            k = (i - j) if flip else (i + j)
            c.px(i, j, a if (k // size) % 2 == 0 else b)


def plate(c, x, y, w, h, base, amp=3):
    c.noisy(x, y, w, h, base, amp)
    c.bevel(x, y, w, h, shade(base, 1.2), shade(base, 0.7))


def edge_tex(name, base, seed):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, base, 4)
    for j in range(0, 16, 4):
        c.rect(0, j, 16, 1, shade(base, 0.85))
    c.save(f"block/{name}")
    return t(f"block/{name}")


def save_icon(front, name):
    """Shrinks a full door picture into a 16x16 item icon."""
    img = front.img
    w, h = img.size
    k = 15 / max(w, h)
    small = img.resize((max(1, round(w * k)), max(1, round(h * k))), Image.LANCZOS)
    icon = Image.new("RGBA", (16, 16), CLEAR)
    icon.paste(small, ((16 - small.width) // 2, 16 - small.width // 2 * 0 - small.height))
    # make it crisp: no half-transparent edges
    px = icon.load()
    for yy in range(16):
        for xx in range(16):
            r, g, b, a = px[xx, yy]
            px[xx, yy] = (r, g, b, 255 if a > 100 else 0)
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
    depth = [0, 0, min(16, z1 - z0), min(16, y1 - y0)]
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


def write_model(name, textures, elements, parent="minecraft:block/block"):
    data = {"textures": textures, "elements": elements}
    if parent:
        data["parent"] = parent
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

def double_front(secure):
    """32x32: the two panels as they meet in the middle. Header strip (y 0-1) is drawn by the frame."""
    c = Canvas(32, 32, seed=300 + secure)
    body = GRAPHITE if secure else WHITE
    hi = (84, 90, 100) if secure else WHITE_HI
    lo = (36, 38, 44) if secure else WHITE_LO
    for x0 in (1, 16):
        plate(c, x0, 2, 15, 30, body)
        c.bevel(x0, 2, 15, 30, hi, lo)
    # meeting edges with rubber seals and light strips
    c.rect(15, 2, 2, 30, BLACK)
    for x in (14, 17):
        c.rect(x, 3, 1, 28, RED if secure else TEAL)
        c.px(x, 3, (255, 140, 140) if secure else TEAL_GLOW)
    if secure:
        for x0 in (3, 19):
            c.rect(x0, 6, 10, 4, (50, 86, 104))
            c.rect(x0, 6, 10, 1, (140, 190, 210))
            c.bevel(x0 - 1, 5, 12, 6, (30, 32, 36), (90, 96, 106))
        stripes(c, 2, 24, 12, 6, size=3, flip=True)
        stripes(c, 18, 24, 12, 6, size=3)
        c.rect(2, 13, 12, 1, RED)
        c.rect(18, 13, 12, 1, RED)
        # keypad on the right panel
        c.rect(25, 15, 4, 6, (30, 32, 36))
        for j in range(3):
            for i in range(2):
                c.px(26 + i * 2 - 1 + 1, 16 + j * 2, (120, 220, 140) if j == 0 else (150, 156, 166))
        for x0 in (4, 20):
            rivet(c, x0, 21)
            rivet(c, x0 + 7, 21)
    else:
        for x0 in (4, 19):
            c.rect(x0, 5, 9, 12, (150, 200, 220))
            c.rect(x0, 5, 9, 1, STEEL)
            c.rect(x0, 16, 9, 1, WHITE_HI)
            c.rect(x0 - 1, 5, 1, 12, WHITE_LO)
            for k in range(4):
                c.px(x0 + 1 + k, 6 + k, (220, 245, 255))
                c.px(x0 + 2 + k, 6 + k, (220, 245, 255))
        c.rect(2, 19, 12, 1, TEAL)
        c.rect(18, 19, 12, 1, TEAL)
        c.rect(2, 27, 12, 4, WHITE_LO)
        c.rect(18, 27, 12, 4, WHITE_LO)
        c.rect(2, 27, 12, 1, STEEL_HI)
        c.rect(18, 27, 12, 1, STEEL_HI)
        # little "LAB" plaque marks
        c.rect(6, 22, 5, 2, STEEL_HI)
        c.rect(21, 22, 5, 2, STEEL_HI)
    return c


def header_tex(lit):
    c = Canvas(seed=310 + lit)
    c.noisy(0, 0, 16, 16, STEEL, 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    col = GREEN if lit else RED
    c.rect(1, 7, 14, 2, col)
    c.rect(1, 7, 14, 1, mix(col, (255, 255, 255), 0.45))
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
        # icon: frame + closed panels
        icon = Canvas(32, 32, seed=1)
        icon.img.paste(front.img, (0, 0))
        icon.rect(0, 0, 1, 32, STEEL)
        icon.rect(31, 0, 1, 32, STEEL)
        icon.rect(0, 0, 32, 2, STEEL)
        icon.rect(2, 1, 28, 1, RED if secure else GREEN)
        save_icon(icon, name)
        loot_self(name)
    shapeless("large_lab_door", [t("lab_door"), t("lab_door"), "iron_ingot"], t("large_lab_door"), 1, "redstone")
    shapeless("large_security_door", [t("large_lab_door"), "redstone", "iron_ingot"], t("large_security_door"), 1, "redstone")


# ---- 2x2 airtight bulkhead -------------------------------------------------------------------------------------

HATCH_R = 13      # hatch body radius == opening radius
LIP_R = 15        # sealing lip
CX = CY = 16


def bulkhead_frame_tex(secure):
    c = Canvas(32, 32, seed=330 + secure)
    plate(c, 0, 0, 32, 32, STEEL_LO if secure else STEEL)
    for j in range(32):
        for i in range(32):
            d = math.hypot(i + 0.5 - CX, j + 0.5 - CY)
            if LIP_R <= d < LIP_R + 2:
                if secure:
                    ang = math.atan2(j + 0.5 - CY, i + 0.5 - CX)
                    c.px(i, j, HAZARD if int((ang + math.pi) / (math.pi / 8)) % 2 == 0 else BLACK)
                else:
                    c.px(i, j, HAZARD)
            elif LIP_R + 2 <= d < LIP_R + 3:
                c.px(i, j, STEEL_LO)
    for x, y in ((1, 1), (29, 1), (1, 29), (29, 29), (15, 0), (0, 15), (30, 15), (15, 30)):
        rivet(c, x, y)
    for x, y in ((3, 3), (27, 3), (3, 27), (27, 27)):
        c.rect(x, y, 2, 2, shade(STEEL, 0.6))
    return c


def bulkhead_hatch_tex(secure):
    c = Canvas(32, 32, seed=340 + secure)
    base = (110, 116, 126)
    for j in range(32):
        for i in range(32):
            d = math.hypot(i + 0.5 - CX, j + 0.5 - CY)
            k = 1 + c.rng.uniform(-0.03, 0.03)
            col = base
            if d > LIP_R - 1.2:
                col = shade(base, 0.7)
            elif d > HATCH_R - 1:
                col = shade(base, 1.15)
            elif abs(d - 9) < 0.6:
                col = shade(base, 0.8)
            elif abs(d - 9.8) < 0.5:
                col = shade(base, 1.2)
            if secure and 10.5 < d < 12.5:
                ang = math.atan2(j + 0.5 - CY, i + 0.5 - CX)
                col = HAZARD if int((ang + math.pi) / (math.pi / 6)) % 2 == 0 else BLACK
            c.px(i, j, shade(col, k))
    for a in range(12):
        ang = a * math.pi / 6
        rivet(c, int(CX + math.cos(ang) * 13.6), int(CY + math.sin(ang) * 13.6))
    # pressure gauge and status lamp
    c.rect(22, 5, 3, 3, (230, 230, 220))
    c.px(23, 6, RED)
    c.rect(7, 22, 2, 2, RED if secure else GREEN)
    if secure:
        c.rect(21, 20, 4, 5, (30, 32, 36))
        c.rect(22, 21, 2, 1, (120, 220, 140))
    return c


def bulkhead_doors():
    edge = edge_tex("bulkhead_edge", (88, 94, 104), 350)
    chrome = Canvas(seed=351)
    chrome.noisy(0, 0, 16, 16, CHROME, 4)
    for j in range(0, 16, 3):
        chrome.rect(0, j, 16, 1, shade(CHROME, 1.15))
    chrome.save("block/bulkhead_chrome")
    wheel = Canvas(seed=352)
    wheel.noisy(0, 0, 16, 16, (170, 40, 36), 6)
    wheel.rect(0, 0, 16, 1, (220, 90, 80))
    wheel.save("block/bulkhead_wheel")

    # the wheel: an octagonal rim, a cross of spokes and a hub, centred on the hatch
    rim = []
    for rot in (None, 45, -45):
        for (frm, to) in (([-3, 6, 13], [3, 8, 15]), ([-3, -8, 13], [3, -6, 15]),
                          ([6, -3, 13], [8, 3, 15]), ([-8, -3, 13], [-6, 3, 15])):
            if rot is None:
                e = plain(frm, to, "#wheel", [0, 0, 6, 2])
            else:
                if frm[0] != -3:
                    continue  # the rotated top/bottom bars make the four diagonals
                e = plain(frm, to, "#wheel", [0, 0, 6, 2])
                e["rotation"] = {"origin": [0, 0, 14], "axis": "z", "angle": rot}
            rim.append(e)
    spokes = [plain([-7, -0.75, 12.5], [7, 0.75, 13.5], "#chrome", [0, 0, 14, 1]),
              plain([-0.75, -7, 12.5], [0.75, 7, 13.5], "#chrome", [0, 0, 1, 14]),
              plain([-2, -2, 12], [2, 2, 15.5], "#chrome", [0, 0, 4, 4])]
    write_model("bulkhead_wheel", {"wheel": t("block/bulkhead_wheel"), "chrome": t("block/bulkhead_chrome"),
                                   "particle": t("block/bulkhead_wheel")}, rim + spokes, None)
    # a locking dog that slides along the lip and over the frame (drawn pointing right from the hatch centre)
    write_model("bulkhead_bolt", {"chrome": t("block/bulkhead_chrome"), "particle": t("block/bulkhead_chrome")},
                [plain([11, -1.5, 12], [17, 1.5, 13.5], "#chrome", [0, 0, 6, 3])], None)

    for secure in (0, 1):
        name = "secure_bulkhead_door" if secure else "bulkhead_door"
        ftex = bulkhead_frame_tex(secure)
        ftex.save(f"block/{name}_frame")
        htex = bulkhead_hatch_tex(secure)
        htex.save(f"block/{name}_hatch")
        fr, ha = t(f"block/{name}_frame"), t(f"block/{name}_hatch")

        # hatch: body disc inside the opening, a wider sealing lip in front, and the hinge knuckle on the left
        els = []
        for y0, y1, hw in disc_rows(CX, CY, HATCH_R):
            els.append(box([CX - hw, y0, 5], [CX + hw, y1, 11], "#hatch", "#hatch", "#edge", 32, 32, faces="newud"))
        for y0, y1, hw in disc_rows(CX, CY, LIP_R):
            els.append(box([CX - hw, y0, 11], [CX + hw, y1, 12], "#hatch", "#hatch", "#edge", 32, 32, faces="sewud"))
        els.append(plain([0, 11, 11], [2, 21, 13], "#chrome", [0, 0, 2, 10]))
        els.append(plain([1, 13, 11.5], [6, 19, 12.5], "#chrome", [0, 0, 5, 6]))
        write_model(f"{name}_hatch", {"hatch": ha, "edge": edge, "chrome": t("block/bulkhead_chrome"), "particle": ha}, els, None)

        # frame: a 2x2 plate with a round opening, split into its four blocks
        rows = []
        for y in range(32):
            d = y + 0.5 - CY
            hw = round(math.sqrt(max(0.0, HATCH_R * HATCH_R - d * d))) if abs(d) < HATCH_R else 0
            spans = [(0, 32)] if hw <= 0 else [(0, CX - hw), (CX + hw, 32)]
            rows.append(spans)
        for col in (0, 1):
            for row in (0, 1):
                ox, oy = col * 16, row * 16
                strips = []
                for y in range(oy, oy + 16):
                    for a, b in rows[y]:
                        a2, b2 = max(a, ox), min(b, ox + 16)
                        if a2 < b2:
                            strips.append([a2, b2, y, y + 1])
                # merge identical spans on consecutive rows
                merged = []
                for s in strips:
                    for m in merged:
                        if m[0] == s[0] and m[1] == s[1] and m[3] == s[2]:
                            m[3] = s[3]
                            break
                    else:
                        merged.append(list(s))
                els = [box([a, y0, 4], [b, y1, 11], "#front", "#front", "#edge", 32, 32, ox, oy) for a, b, y0, y1 in merged]
                if col == 0:
                    # hinge knuckles above and below the hatch's knuckle
                    lo, hi = (7, 11) if row == 0 else (21, 25)
                    els.append(plain([0, lo - oy, 11], [2, hi - oy, 13], "#chrome", [0, 0, 2, 4]))
                write_model(f"{name}_frame_{col}_{row}", {"front": fr, "edge": edge, "chrome": t("block/bulkhead_chrome"),
                                                         "particle": fr}, els)
        door_states(name, 2, 2, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(32, 32, seed=1)
        icon.img.paste(ftex.img, (0, 0))
        for j in range(32):
            for i in range(32):
                if math.hypot(i + 0.5 - CX, j + 0.5 - CY) < LIP_R:
                    icon.px(i, j, htex.get(i, j))
        for i in range(-6, 7):
            icon.px(CX + i, CY, (190, 50, 44))
            icon.px(CX, CY + i, (190, 50, 44))
        save_icon(icon, name)
        loot_self(name)
    shaped("bulkhead_door", ["IPI", "PDP", "IPI"], {"I": "iron_block", "P": t("metal_panel"), "D": "iron_door"},
           t("bulkhead_door"), 1, "redstone")
    shapeless("secure_bulkhead_door", [t("bulkhead_door"), "redstone", "iron_ingot"], t("secure_bulkhead_door"), 1, "redstone")


# ---- 3x3 blast door --------------------------------------------------------------------------------------------

def blast_tex(secure):
    c = Canvas(48, 48, seed=360 + secure)
    base = (92, 96, 102) if not secure else (78, 80, 88)
    c.noisy(0, 0, 48, 48, base, 4)
    # heavy horizontal ribs
    for y in (8, 20, 32):
        c.rect(3, y, 42, 3, shade(base, 1.18))
        c.rect(3, y + 3, 42, 1, shade(base, 0.6))
        for x in range(5, 44, 6):
            rivet(c, x, y + 1)
    # vertical reinforcement
    for x in (14, 33):
        c.rect(x, 3, 2, 36, shade(base, 0.85))
    stripes(c, 3, 39, 42, 6, size=4)
    c.rect(3, 45 - 1, 42, 1, BLACK)
    c.rect(3, 3, 42, 2, shade(base, 0.7))
    if secure:
        c.rect(19, 13, 10, 5, (30, 32, 36))
        c.rect(20, 14, 8, 1, RED)
        c.rect(21, 16, 6, 1, (150, 156, 166))
        c.rect(3, 26, 42, 1, RED)
    else:
        c.rect(19, 13, 10, 5, HAZARD)
        c.rect(20, 14, 8, 3, BLACK)
        c.rect(21, 15, 6, 1, HAZARD)
    # paint wear
    for _ in range(40):
        x, y = c.rng.randrange(3, 45), c.rng.randrange(3, 45)
        c.px(x, y, shade(c.get(x, y), 0.8))
    return c


def blast_frame_tex():
    c = Canvas(seed=370)
    c.noisy(0, 0, 16, 16, (70, 74, 82), 4)
    stripes(c, 0, 0, 16, 16, a=HAZARD, b=(40, 40, 44), size=4)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    return c


def beacon_tex(lit):
    c = Canvas(seed=380 + lit)
    col = (255, 196, 70) if lit else (150, 96, 30)
    c.noisy(0, 0, 16, 16, col, 5)
    # a bright reflector stripe sweeping round makes the spin visible
    c.rect(0, 0, 4, 16, (255, 250, 210) if lit else shade(col, 1.2))
    c.rect(8, 0, 2, 16, shade(col, 0.7))
    return c


def blast_doors():
    edge = edge_tex("blast_door_edge", (74, 78, 86), 371)
    blast_frame_tex().save("block/blast_door_frame")
    beacon_tex(False).save("block/blast_door_beacon")
    beacon_tex(True).save("block/blast_door_beacon_lit")
    base = Canvas(seed=382)
    base.noisy(0, 0, 16, 16, (40, 42, 48), 4)
    base.save("block/beacon_base")
    for lit in ("", "_lit"):
        write_model(f"blast_door_beacon{lit}", {"glass": t(f"block/blast_door_beacon{lit}"), "base": t("block/beacon_base"),
                                                "particle": t(f"block/blast_door_beacon{lit}")},
                    [plain([5.5, -1, 5.5], [10.5, 0.5, 10.5], "#base", [0, 0, 5, 1.5]),
                     plain([6, 0.5, 6], [10, 4, 10], "#glass", [0, 0, 4, 3.5]),
                     plain([6.5, 4, 6.5], [9.5, 4.5, 9.5], "#base", [0, 0, 3, 0.5])], None)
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
                    # floor track the slab lands in
                    els.append(plain([0, 0, 4], [16, 0.5, 12], "#edge"))
                write_model(f"{name}_frame_{c}_{r}", {"frame": t("block/blast_door_frame"), "edge": edge, "particle": tex}, els)
        door_states(name, 3, 3, lambda c, r, w, o, n=name: f"{n}_frame_{c}_{r}")
        icon = Canvas(48, 48, seed=1)
        icon.img.paste(front.img, (0, 0))
        stripes(icon, 0, 0, 3, 48, size=4)
        stripes(icon, 45, 0, 3, 48, size=4)
        stripes(icon, 0, 45, 48, 3, size=4)
        save_icon(icon, name)
        loot_self(name)
    shaped("blast_door", ["OIO", "IRI", "OIO"], {"O": "obsidian", "I": "iron_block", "R": "redstone_block"},
           t("blast_door"), 1, "redstone")
    shapeless("secure_blast_door", [t("blast_door"), "redstone", "iron_ingot"], t("secure_blast_door"), 1, "redstone")


# ---- roll-up shutter ------------------------------------------------------------------------------------------

def shutter_slat_tex(secure):
    c = Canvas(seed=390 + secure)
    base = (150, 156, 164) if not secure else (120, 124, 132)
    c.noisy(0, 0, 16, 16, base, 3)
    for j in range(0, 16, 3):
        c.rect(0, j, 16, 1, shade(base, 1.25))
        c.rect(0, j + 2, 16, 1, shade(base, 0.7))
    return c


def shutter_bar_tex(secure):
    c = Canvas(seed=395 + secure)
    if secure:
        stripes(c, 0, 0, 16, 4, size=2)
    else:
        c.noisy(0, 0, 16, 4, (70, 74, 82), 3)
    c.rect(0, 3, 16, 1, BLACK)
    c.rect(6, 1, 4, 1, CHROME)
    c.rect(6, 0, 1, 2, CHROME)
    c.rect(9, 0, 1, 2, CHROME)
    c.noisy(0, 4, 16, 12, (70, 74, 82), 3)
    return c


def housing_tex(secure):
    c = Canvas(seed=397 + secure)
    c.noisy(0, 0, 16, 16, (104, 110, 120), 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    c.rect(0, 12, 16, 1, STEEL_LO)
    if secure:
        stripes(c, 1, 13, 14, 2, size=2)
    for x in (1, 13):
        rivet(c, x, 2)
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
        icon = Canvas(64, 48, seed=1)
        for x in range(0, 64, 16):
            icon.img.paste(housing.img.crop((0, 0, 16, 8)), (x, 0))
            for y in range(8, 44, 3):
                icon.img.paste(slat.img.crop((0, 0, 16, 3)), (x, y))
            icon.img.paste(bar.img.crop((0, 0, 16, 4)), (x, 44))
        icon.rect(0, 8, 2, 40, STEEL_LO)
        icon.rect(62, 8, 2, 40, STEEL_LO)
        save_icon(icon, name)
        loot_self(name)
    shaped("shutter_door", ["ICI", "III", "ICI"], {"I": "iron_ingot", "C": "chain"}, t("shutter_door"), 1, "redstone")
    shapeless("secure_shutter_door", [t("shutter_door"), "redstone", "iron_ingot"], t("secure_shutter_door"), 1, "redstone")


def main():
    double_doors()
    bulkhead_doors()
    blast_doors()
    shutter_doors()
    print("door assets written")


if __name__ == "__main__":
    main()
