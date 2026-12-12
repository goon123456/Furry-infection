#!/usr/bin/env python3
"""Builds the detailed models for the facility's computers and power machines.

    python3 tools/gen_computers.py

Covers the Lab Computer, Security Monitor, Security Console, Generator, Backup Generator and Breaker Box: textures,
animated screen textures (vertical strips with .mcmeta files), block models, blockstates, item models, loot tables and
recipes. Screens and lamps glow: their faces carry NeoForge's "neoforge_data" light values, so they stay bright in a
blackout (until the block itself loses power and switches to its dark model).

Run it after gen_facility.py, gen_security.py and gen_power.py (it reuses their palette and helpers). Everything is
drawn facing north. Needs Pillow.
"""
import json
import math
import os
import random

from PIL import Image

from gen_facility import (ASSETS, BLACK, HAZARD, HORIZONTAL, STEEL, STEEL_HI, TEAL, TEAL_GLOW, WHITE,
                          WHITE_HI, WHITE_LO, Canvas, el, item_model, loot_self, mix, model, shade, shaped, shapeless,
                          states, t)

GREEN = (92, 255, 138)
RED = (255, 70, 60)
AMBER = (255, 176, 46)
OLIVE = (78, 92, 70)
CASE = (44, 47, 54)
CASE_HI = (70, 74, 82)
CASE_LO = (26, 28, 32)
PHOSPHOR = (110, 255, 170)
SCREEN_BG = (8, 24, 22)

GLOW = {"block_light": 15, "sky_light": 15, "ambient_occlusion": False}


# ---- helpers ----------------------------------------------------------------------------------------------

def write(name, c):
    c.save(f"block/{name}")


def animated(name, frames, frametime, interpolate=False):
    """Stacks 16x16 frames into a vertical strip with an .mcmeta, which Minecraft plays as an animation."""
    strip = Image.new("RGBA", (16, 16 * len(frames)))
    for i, f in enumerate(frames):
        strip.paste(f.img, (0, 16 * i))
    path = os.path.join(ASSETS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    strip.save(path)
    with open(path + ".mcmeta", "w") as fh:
        json.dump({"animation": {"frametime": frametime, "interpolate": interpolate}}, fh, indent=2)
        fh.write("\n")


def face(tex, uv=None, glow=False, cull=None):
    f = {"texture": tex}
    if uv:
        f["uv"] = uv
    if glow:
        f["neoforge_data"] = dict(GLOW)
    if cull:
        f["cullface"] = cull
    return f


def box(frm, to, tex, rotation=None, **over):
    """An element with every face in {tex}; keyword arguments override single faces (north=face(...))."""
    faces = {d: {"texture": tex} for d in ("north", "south", "east", "west", "up", "down")}
    faces.update(over)
    return el(frm, to, faces, rotation)


def glow_box(frm, to, tex, front="north", uv=None, lit=True, rotation=None, **over):
    """A thin screen or lamp: its front face glows when lit."""
    return box(frm, to, "#bezel_edge", rotation, **{front: face(tex, uv, glow=lit)}, **over)


def blockmodel(name, textures, elements, particle):
    textures = dict(textures)
    textures["particle"] = particle
    model(name, {"parent": "minecraft:block/block", "textures": textures, "elements": elements})


def plastic(seed, base, hi, lo, amp=3):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, base, amp)
    c.bevel(0, 0, 16, 16, hi, lo)
    return c


def scanlines(c, k=0.82):
    for j in range(0, 16, 2):
        for i in range(16):
            p = c.get(i, j)
            c.px(i, j, shade(p[:3], k), p[3])


def lamp(col, seed=900):
    c = Canvas(seed=seed)
    c.rect(0, 0, 16, 16, col)
    c.rect(0, 0, 16, 6, mix(col, (255, 255, 255), 0.45))
    c.rect(0, 12, 16, 4, shade(col, 0.75))
    return c


def dark_glass(seed):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, (14, 17, 20), 3)
    # a faint reflection streak
    for i in range(16):
        c.px(i, max(0, 4 - i // 3), (34, 38, 44))
        c.px(i, max(0, 5 - i // 3), (24, 28, 32))
    return c


# ---- shared textures ----------------------------------------------------------------------------------------

def shared():
    write("lamp_green", lamp(GREEN, 801))
    write("lamp_red", lamp(RED, 802))
    write("lamp_amber", lamp(AMBER, 803))
    write("lamp_off", lamp((54, 40, 40), 804))
    write("screen_dark", dark_glass(805))
    rubber = Canvas(seed=806)
    rubber.noisy(0, 0, 16, 16, (30, 31, 34), 4)
    write("rubber", rubber)
    steel = Canvas(seed=807)
    steel.noisy(0, 0, 16, 16, STEEL, 5)
    for j in range(0, 16, 4):
        steel.rect(0, j, 16, 1, STEEL_HI)
    write("machine_steel", steel)
    soot = Canvas(seed=808)
    soot.noisy(0, 0, 16, 16, (54, 52, 50), 8)
    for j in range(0, 16, 3):
        soot.rect(0, j, 16, 1, (38, 36, 34))
    write("exhaust", soot)
    red = plastic(809, (196, 40, 36), (236, 80, 70), (130, 24, 22))
    write("red_plastic", red)


# ---- lab computer -------------------------------------------------------------------------------------------

LOG_LINES = [(9, PHOSPHOR), (12, (70, 190, 130)), (6, (70, 190, 130)), (11, PHOSPHOR), (4, AMBER), (13, (70, 190, 130)),
             (8, PHOSPHOR), (10, (70, 190, 130)), (5, (255, 120, 100)), (12, PHOSPHOR), (7, (70, 190, 130)), (9, PHOSPHOR)]


def pc_screen_frames():
    frames = []
    for f in range(8):
        c = Canvas(seed=810 + f)
        c.rect(0, 0, 16, 16, SCREEN_BG)
        # title bar
        c.rect(0, 3, 16, 1, (30, 90, 80))
        c.rect(1, 3, 5, 1, TEAL_GLOW)
        c.px(14, 3, RED if f % 2 else (120, 40, 40))
        # log text scrolls up one line every frame
        for row in range(4):
            n, col = LOG_LINES[(f + row) % len(LOG_LINES)]
            y = 5 + row * 2
            for i in range(n):
                if (i * 7 + row * 3 + f) % 5 != 0:
                    c.px(1 + i, y, col)
        # prompt line with a blinking cursor
        c.px(1, 13, PHOSPHOR)
        c.px(2, 13, (70, 190, 130))
        if f % 4 < 2:
            c.rect(4, 13, 1, 1, PHOSPHOR)
            c.rect(4, 12, 1, 1, (60, 160, 110))
        scanlines(c, 0.85)
        frames.append(c)
    return frames


def pc_textures():
    animated("pc_screen", pc_screen_frames(), 6)
    bezel = plastic(820, WHITE, WHITE_HI, WHITE_LO, 2)
    # chin with a vent strip and badge
    bezel.rect(1, 12, 14, 1, shade(WHITE_LO, 0.9))
    bezel.rect(6, 13, 4, 1, (150, 160, 172))
    bezel.px(13, 13, (60, 64, 70))
    write("pc_bezel", bezel)
    case = plastic(821, shade(WHITE, 0.94), WHITE_HI, WHITE_LO, 2)
    for j in range(3, 13, 2):
        case.rect(3, j, 10, 1, shade(WHITE_LO, 0.8))
    write("pc_case", case)
    keys = Canvas(seed=822)
    keys.rect(0, 0, 16, 16, (34, 36, 40))
    for row in range(4):
        for col in range(8):
            x, y = 0 + col * 2, 0 + row * 2
            cap = (190, 196, 204) if row else (110, 180, 200)
            keys.px(x, y, cap)
            keys.px(x, y + 1, shade(cap, 0.7))
    keys.rect(4, 8, 8, 1, (190, 196, 204))   # space bar
    keys.rect(4, 9, 8, 1, (130, 136, 144))
    keys.px(14, 8, AMBER)
    write("pc_keys", keys)
    mouse = plastic(823, (210, 214, 220), WHITE_HI, (150, 156, 166), 2)
    mouse.rect(7, 0, 1, 6, (120, 126, 136))
    write("pc_mouse", mouse)


def lab_computer():
    pc_textures()
    tex = {"bezel": t("block/pc_bezel"), "case": t("block/pc_case"), "screen": t("block/pc_screen"), "keys": t("block/pc_keys"),
           "dark": t("block/rubber"), "mouse": t("block/pc_mouse"), "led": t("block/lamp_green"), "bezel_edge": t("block/pc_case")}
    elements = [
        box([5, 0, 9.5], [11, 0.8, 13], "#dark"),                                   # foot
        box([7, 0.8, 10.5], [9, 3, 12], "#dark"),                                   # neck
        box([1.5, 3, 9], [14.5, 12.5, 11], "#case", north=face("#bezel")),          # bezel
        box([3, 4, 11], [13, 11.5, 13], "#case"),                                   # back shell
        box([4.5, 5, 13], [11.5, 10.5, 14.5], "#case"),
        glow_box([2.3, 4.3, 8.8], [13.7, 12, 9], "#screen", uv=[0, 2.5, 16, 13.5]),  # screen
        glow_box([12.6, 3.4, 8.85], [13.3, 3.9, 9], "#led"),                       # power LED
        box([2, 0, 2.5], [12, 0.6, 6.5], "#dark"),                                  # keyboard
        box([2.4, 0.6, 2.9], [11.6, 1.0, 6.1], "#dark", up=face("#keys", [0, 0, 16, 10])),
        box([12.8, 0, 3.6], [14.2, 0.7, 5.6], "#mouse"),                            # mouse
        box([7, 0.05, 6.5], [7.4, 0.25, 9.5], "#dark"),                             # cables
        box([13.3, 0.05, 5.6], [13.7, 0.25, 9.6], "#dark"),
    ]
    blockmodel("lab_computer", tex, elements, t("block/pc_case"))
    states("lab_computer", {f"facing={d}": ({"model": t("block/lab_computer"), "y": r} if r else {"model": t("block/lab_computer")})
                            for d, r in HORIZONTAL.items()})
    item_model("lab_computer", {"parent": t("block/lab_computer")})
    loot_self("lab_computer")
    shapeless("lab_computer", ["glass_pane", "redstone", "iron_ingot", "iron_ingot"], t("lab_computer"), 1, "building")


# ---- security monitor (CRT) and camera feed -------------------------------------------------------------------

def feed_frames(seed=830, frames_n=8):
    rng = random.Random(seed)
    frames = []
    for f in range(frames_n):
        c = Canvas(seed=seed + f)
        for j in range(16):
            for i in range(16):
                # a corridor in perspective: floor and ceiling lines converge to the middle
                d = abs(i - 7.5)
                wall = 0.55 + 0.05 * math.sin(j)
                floor = j > 9 and d < (j - 6) * 1.3
                ceil = j < 5 and d < (9 - j) * 1.2
                v = wall + (0.25 if floor else 0) + (0.12 if ceil else 0) + rng.uniform(-0.09, 0.09)
                if 6 <= i <= 9 and 6 <= j <= 9:
                    v -= 0.25    # far doorway
                c.px(i, j, shade((70, 120, 96), v))
        # a figure lurking in the doorway on some frames
        if f in (3, 4, 5):
            c.rect(7, 6, 2, 4, (16, 14, 22))
            c.px(7, 6, (240, 240, 255))
        # the bright rolling band of an old CRT
        band = (f * 2) % 16
        for i in range(16):
            p = c.get(i, band)
            c.px(i, band, mix(p[:3], (200, 255, 220), 0.35))
        # REC dot and a timestamp strip
        if f % 4 < 2:
            c.px(1, 1, RED)
        c.rect(10, 14, 5, 1, (200, 230, 210))
        scanlines(c, 0.8)
        frames.append(c)
    return frames


def monitor_textures():
    animated("cam_feed", feed_frames(), 3)
    bezel = plastic(840, CASE, CASE_HI, CASE_LO)
    # control strip along the bottom: buttons and a brand plate
    for i in range(4):
        bezel.px(2 + i * 2, 13, (110, 116, 126))
    bezel.rect(10, 13, 3, 1, (150, 156, 166))
    write("crt_bezel", bezel)
    case = plastic(841, shade(CASE, 1.08), CASE_HI, CASE_LO)
    for j in range(2, 14, 2):
        case.rect(2, j, 12, 1, CASE_LO)
    write("crt_case", case)


def security_monitor():
    monitor_textures()
    for off in (False, True):
        tex = {"case": t("block/crt_case"), "bezel": t("block/crt_bezel"), "bezel_edge": t("block/crt_case"),
               "screen": t("block/screen_dark" if off else "block/cam_feed"), "led": t("block/lamp_off" if off else "block/lamp_green"),
               "steel": t("block/machine_steel")}
        elements = [
            box([2, 0, 5], [14, 1.5, 13], "#case"),                                         # plinth
            box([6.5, 1.5, 8], [9.5, 2.5, 11], "#steel"),                                   # swivel
            box([1, 2.5, 5], [15, 13.5, 8], "#case", north=face("#bezel")),                 # bezel
            box([2.5, 3.5, 8], [13.5, 12.5, 11], "#case"),                                  # tube
            box([4, 5, 11], [12, 11, 13.5], "#case"),
            glow_box([2.2, 4, 4.8], [13.8, 12.6, 5], "#screen", uv=[0, 2, 16, 14], lit=not off),
            glow_box([2.5, 3, 4.75], [3.2, 3.5, 5], "#led", lit=not off),
            box([11.2, 2.9, 4.6], [11.9, 3.6, 5], "#steel"),                                # knobs
            box([12.6, 2.9, 4.6], [13.3, 3.6, 5], "#steel"),
        ]
        blockmodel(f"security_monitor{'_off' if off else ''}", tex, elements, t("block/crt_case"))
    states("security_monitor", {f"facing={d},offline={o}": ({"model": t(f"block/security_monitor{'_off' if o == 'true' else ''}"), "y": r}
                                                             if r else {"model": t(f"block/security_monitor{'_off' if o == 'true' else ''}")})
                                for d, r in HORIZONTAL.items() for o in ("true", "false")})
    item_model("security_monitor", {"parent": t("block/security_monitor")})
    loot_self("security_monitor")
    shapeless("security_monitor", ["iron_ingot", "glass_pane", "glass_pane", "redstone", "glowstone_dust"], t("security_monitor"), 1, "redstone")


# ---- security console ----------------------------------------------------------------------------------------

def console_normal_frames():
    rng = random.Random(850)
    rows = [(rng.randint(4, 8), rng.choice([GREEN, GREEN, GREEN, AMBER, RED])) for _ in range(5)]
    frames = []
    for f in range(8):
        c = Canvas(seed=850 + f)
        c.rect(0, 0, 16, 16, SCREEN_BG)
        c.rect(0, 2, 16, 2, (24, 70, 60))
        c.rect(1, 2, 6, 1, PHOSPHOR)
        c.rect(12, 2, 3, 1, GREEN)
        for r, (n, col) in enumerate(rows):
            y = 5 + r * 2
            c.rect(1, y, n, 1, (80, 170, 130))
            blink = col != GREEN and f % 2 == 1
            c.rect(13, y, 2, 1, shade(col, 0.4) if blink else col)
        # a sweeping activity bar along the bottom
        c.rect(0, 13, 16, 1, (16, 44, 38))
        c.rect((f * 2) % 16, 13, 3, 1, PHOSPHOR)
        scanlines(c, 0.86)
        frames.append(c)
    return frames


def padlock(c, col):
    c.rect(6, 5, 4, 1, col)
    c.px(6, 6, col)
    c.px(9, 6, col)
    c.px(6, 7, col)
    c.px(9, 7, col)
    c.rect(5, 8, 6, 4, col)
    c.px(7, 9, (40, 0, 0))
    c.px(8, 9, (40, 0, 0))
    c.px(7, 10, (40, 0, 0))


def console_lockdown_frames():
    frames = []
    for f in range(4):
        c = Canvas(seed=860 + f)
        hot = f % 2 == 0
        c.rect(0, 0, 16, 16, (120, 10, 10) if hot else (40, 4, 6))
        # hazard stripes top and bottom
        for i in range(16):
            col = (255, 80, 60) if (i + f) % 4 < 2 else (60, 6, 6)
            c.px(i, 2, col)
            c.px(i, 13, col)
        padlock(c, (255, 230, 220) if hot else (255, 90, 80))
        scanlines(c, 0.85)
        frames.append(c)
    return frames


def console_evacuate_frames():
    frames = []
    for f in range(6):
        c = Canvas(seed=870 + f)
        c.rect(0, 0, 16, 16, (60, 36, 4))
        c.rect(0, 2, 16, 1, AMBER)
        c.rect(0, 13, 16, 1, AMBER)
        # chevrons marching right
        for k in range(3):
            x0 = (f * 2 + k * 6) % 18 - 2
            for d in range(3):
                c.px(x0 + d, 6 + d, (255, 220, 120))
                c.px(x0 + d, 10 - d, (255, 220, 120))
                c.px(x0 + d - 1, 6 + d, AMBER)
                c.px(x0 + d - 1, 10 - d, AMBER)
        scanlines(c, 0.86)
        frames.append(c)
    return frames


def console_graph_frames():
    frames = []
    for f in range(8):
        c = Canvas(seed=880 + f)
        c.rect(0, 0, 16, 16, SCREEN_BG)
        for j in range(1, 16, 4):
            c.rect(0, j, 16, 1, (16, 40, 34))
        for i in range(0, 16, 4):
            c.rect(i, 0, 1, 16, (16, 40, 34))
        for i in range(16):
            y = int(8 + 3.5 * math.sin((i + f * 2) * 0.55) + 1.5 * math.sin((i + f * 2) * 1.7))
            c.px(i, y, GREEN)
            c.px(i, y + 1, (40, 140, 80))
        c.rect(1, 1, 4, 1, AMBER)
        scanlines(c, 0.86)
        frames.append(c)
    return frames


def console_textures():
    animated("console_main_normal", console_normal_frames(), 5)
    animated("console_main_lockdown", console_lockdown_frames(), 8)
    animated("console_main_evacuate", console_evacuate_frames(), 3)
    animated("console_graph", console_graph_frames(), 3)
    animated("console_cam", feed_frames(890, 8), 4)
    cab = plastic(900, CASE, CASE_HI, CASE_LO)
    for j in range(3, 10, 2):
        cab.rect(3, j, 10, 1, CASE_LO)
    cab.rect(1, 13, 14, 2, HAZARD)
    for i in range(1, 15, 2):
        cab.px(i, 13, BLACK)
        cab.px(i + 1, 14, BLACK)
    cab.rect(12, 2, 2, 1, GREEN)
    write("console_cabinet", cab)
    desk = Canvas(seed=901)
    desk.noisy(0, 0, 16, 16, (58, 62, 70), 3)
    desk.bevel(0, 0, 16, 16, (84, 88, 96), (38, 40, 46))
    # keyboard
    desk.rect(3, 9, 9, 4, (26, 28, 32))
    for j in (10, 12):
        for i in range(4, 12, 2):
            desk.px(i, j, (150, 156, 166))
    # sliders and a trackball
    for i in range(3):
        desk.rect(2 + i * 2, 2, 1, 5, (26, 28, 32))
        desk.px(2 + i * 2, 3 + i, (210, 214, 220))
    desk.rect(9, 3, 2, 2, (40, 120, 140))
    desk.px(9, 3, TEAL_GLOW)
    write("console_desk", desk)
    housing = plastic(902, shade(CASE, 1.1), CASE_HI, CASE_LO)
    for j in range(2, 14, 3):
        housing.rect(2, j, 12, 1, CASE_LO)
    write("console_housing", housing)
    stripes = Canvas(seed=903)
    for i in range(16):
        for j in range(16):
            stripes.px(i, j, HAZARD if (i + j) % 6 < 3 else BLACK)
    write("hazard_stripes", stripes)


def security_console():
    console_textures()
    mains = {"normal": "console_main_normal", "lockdown": "console_main_lockdown", "evacuate": "console_main_evacuate"}
    strip = {"normal": "lamp_green", "lockdown": "lamp_red", "evacuate": "lamp_amber"}
    for mode in ("normal", "lockdown", "evacuate", "off"):
        off = mode == "off"
        tex = {"cab": t("block/console_cabinet"), "desk": t("block/console_desk"), "housing": t("block/console_housing"),
               "bezel_edge": t("block/console_housing"), "dark": t("block/rubber"), "steel": t("block/machine_steel"),
               "stripes": t("block/hazard_stripes"), "red": t("block/red_plastic"),
               "main": t("block/screen_dark" if off else f"block/{mains[mode]}"),
               "left": t("block/screen_dark" if off else "block/console_cam"),
               "right": t("block/screen_dark" if off else "block/console_graph"),
               "strip": t("block/lamp_off" if off else f"block/{strip[mode]}"),
               "button": t("block/lamp_off" if off else "block/lamp_red")}
        elements = [
            box([1, 0, 3], [15, 7, 16], "#cab", north=face("#cab")),                       # cabinet
            box([1.5, 0, 2], [14.5, 1, 3], "#dark"),                                         # kick plate
            box([0, 7, 1], [16, 8.5, 11], "#housing", up=face("#desk", [0, 0, 16, 16])),     # desk
            box([0, 7.5, 0.4], [16, 8.6, 1.4], "#dark"),                                     # arm rest
            box([12.4, 8.5, 2.6], [14.6, 8.9, 4.8], "#stripes"),                             # big red button: guard
            glow_box([12.9, 8.9, 3.1], [14.1, 9.7, 4.3], "#button", front="up", lit=not off,
                     north=face("#red"), south=face("#red"), east=face("#red"), west=face("#red")),
            box([2, 8.5, 3.4], [2.6, 9.4, 4.0], "#steel"),                                   # toggle switches
            box([3.2, 8.5, 3.4], [3.8, 9.4, 4.0], "#steel"),
            box([4.4, 8.5, 3.4], [5.0, 9.4, 4.0], "#steel"),
            box([0.5, 8.5, 11], [15.5, 16, 15.5], "#housing"),                               # screen housing
            box([0.2, 15.6, 10], [15.8, 16, 15.5], "#housing"),                              # hood
            glow_box([4, 9, 10.6], [12, 15.2, 11], "#main", uv=[0, 1.6, 16, 14], lit=not off),
            glow_box([0.8, 9.2, 10.2], [4.2, 14.6, 10.6], "#left", uv=[3, 0, 13, 16], lit=not off,
                     rotation={"origin": [4.2, 12, 10.6], "axis": "y", "angle": -22.5}),
            glow_box([11.8, 9.2, 10.2], [15.2, 14.6, 10.6], "#right", uv=[3, 0, 13, 16], lit=not off,
                     rotation={"origin": [11.8, 12, 10.6], "axis": "y", "angle": 22.5}),
            glow_box([5, 15.3, 10.5], [11, 15.6, 10.9], "#strip", lit=not off),             # status light bar
        ]
        blockmodel(f"security_console_{mode}", tex, elements, t("block/console_housing"))
    v = {}
    for d, r in HORIZONTAL.items():
        for off in ("true", "false"):
            for mode in ("normal", "lockdown", "evacuate"):
                for lvl in (1, 2, 3):
                    m = {"model": t(f"block/security_console_{'off' if off == 'true' else mode}")}
                    if r:
                        m["y"] = r
                    v[f"facing={d},offline={off},clearance={lvl},mode={mode}"] = m
    states("security_console", v)
    item_model("security_console", {"parent": t("block/security_console_normal")})
    loot_self("security_console")
    shapeless("security_console", [t("security_monitor"), "iron_ingot", "iron_ingot", "redstone_block", "comparator"],
              t("security_console"), 1, "redstone")


# ---- generators ---------------------------------------------------------------------------------------------

def gen_panel(state, f=0):
    """The generator's control panel, drawn 2 pixels per model unit (the panel face is 7 x 6)."""
    c = Canvas(seed=910)
    c.rect(0, 0, 16, 16, (30, 32, 36))
    c.bevel(0, 0, 14, 12, (70, 74, 82), (16, 18, 20))
    for k, cx in enumerate((3, 9)):
        c.rect(cx - 2, 2, 5, 5, (222, 224, 210))
        c.px(cx - 2, 2, (30, 32, 36))
        c.px(cx + 2, 2, (30, 32, 36))
        c.px(cx - 2, 6, (30, 32, 36))
        c.px(cx + 2, 6, (30, 32, 36))
        c.px(cx + 1, 3, RED)
        if state == "running":
            ang = [-0.9, -0.5, -0.7, -0.3][(f + k) % 4] if k == 0 else [0.3, 0.5, 0.4, 0.6][(f + k) % 4]
        elif state == "broken":
            ang = 1.3
        else:
            ang = -1.3
        for r in (1, 2):
            c.px(cx + round(math.sin(ang) * r), 4 - round(math.cos(ang) * r), BLACK)
        c.px(cx, 4, BLACK)
    lamp_col = {"idle": (60, 40, 40), "running": GREEN if f % 2 == 0 else (60, 200, 110), "broken": RED if f % 2 == 0 else (90, 20, 20)}[state]
    c.rect(2, 8, 2, 2, lamp_col)
    c.rect(5, 8, 3, 2, (170, 30, 30))       # stop button
    c.rect(9, 8, 3, 2, (60, 64, 72))        # key switch
    c.px(10, 8, STEEL_HI)
    return c


def gen_textures():
    animated("gen_panel_running", [gen_panel("running", f) for f in range(4)], 4)
    animated("gen_panel_broken", [gen_panel("broken", f) for f in range(2)], 6)
    write("gen_panel_idle", gen_panel("idle"))
    side = plastic(920, OLIVE, shade(OLIVE, 1.35), shade(OLIVE, 0.65), 5)
    for j in range(3, 11, 2):
        side.rect(3, j, 10, 1, shade(OLIVE, 0.45))
        side.rect(3, j + 1, 10, 1, shade(OLIVE, 1.2))
    side.rect(1, 13, 5, 2, HAZARD)
    write("gen_side", side)
    front = plastic(921, OLIVE, shade(OLIVE, 1.35), shade(OLIVE, 0.65), 5)
    front.rect(2, 13, 12, 1, shade(OLIVE, 0.6))
    write("gen_front", front)
    top = plastic(922, OLIVE, shade(OLIVE, 1.3), shade(OLIVE, 0.7), 5)
    top.rect(2, 2, 5, 3, HAZARD)
    for x, y in ((4, 2), (3, 3), (4, 3), (5, 3), (4, 4)):
        top.px(x, y, BLACK)
    write("gen_top", top)
    grille = Canvas(seed=923)
    grille.rect(0, 0, 16, 16, (24, 26, 28))
    for j in range(0, 16, 2):
        grille.rect(0, j, 16, 1, (70, 76, 70))
    write("gen_grille", grille)
    scorch = plastic(924, OLIVE, shade(OLIVE, 1.35), shade(OLIVE, 0.65), 5)
    rng = random.Random(4)
    for _ in range(70):
        x, y = rng.randint(0, 15), rng.randint(0, 15)
        scorch.px(x, y, shade(scorch.get(x, y)[:3], rng.uniform(0.25, 0.6)))
    for x, y in ((6, 3), (7, 4), (7, 5), (8, 6), (8, 7), (9, 8), (9, 9), (10, 10)):
        scorch.px(x, y, BLACK)
    write("gen_side_broken", scorch)
    cap = plastic(925, (180, 40, 34), (220, 80, 70), (120, 24, 20))
    write("fuel_cap", cap)

    # backup generator
    for state in ("idle", "running", "broken"):
        frames = []
        for f in range(6 if state == "running" else 1):
            c = Canvas(seed=930 + f)
            c.rect(0, 0, 16, 16, (8, 20, 18))
            c.bevel(0, 0, 16, 8, (40, 70, 64), (4, 10, 8))
            if state == "broken":
                for i in range(2, 14, 3):
                    c.rect(i, 3, 2, 2, RED if i == 2 else (60, 14, 14))
            else:
                # battery cells: idle shows steady bars, running drains them one by one
                lit = 5 if state == "idle" else 5 - (f % 6)
                for i in range(5):
                    col = GREEN if i < lit else (20, 50, 36)
                    if state == "running" and i < lit:
                        col = AMBER
                    c.rect(2 + i * 2, 2, 1, 4, col)
                c.rect(13, 3, 1, 2, TEAL_GLOW)
            frames.append(c)
        if state == "running":
            animated("bat_display_running", frames, 8)
        else:
            write(f"bat_display_{state}", frames[0])
    side = plastic(940, (70, 76, 86), (104, 112, 124), (44, 48, 56), 4)
    for i in range(2):
        side.rect(2 + i * 7, 3, 5, 9, (34, 38, 44))
        side.rect(3 + i * 7, 4, 3, 1, TEAL_GLOW)
        side.rect(3 + i * 7, 5, 3, 6, TEAL)
        side.rect(3 + i * 7, 5, 1, 6, shade(TEAL, 1.3))
    write("bat_side", side)
    front = plastic(941, (70, 76, 86), (104, 112, 124), (44, 48, 56), 4)
    front.rect(2, 12, 12, 2, HAZARD)
    for i in range(2, 14, 2):
        front.px(i, 12, BLACK)
        front.px(i + 1, 13, BLACK)
    write("bat_front", front)
    top = plastic(942, (70, 76, 86), (104, 112, 124), (44, 48, 56), 4)
    for j in range(10, 14):
        top.rect(4, j, 8, 1, (44, 48, 56) if j % 2 else (90, 96, 106))
    write("bat_top", top)


def generators():
    gen_textures()
    for st in ("idle", "running", "broken"):
        broken = st == "broken"
        tex = {"front": t("block/gen_front"), "side": t("block/gen_side_broken" if broken else "block/gen_side"),
               "top": t("block/gen_top"), "grille": t("block/gen_grille"), "steel": t("block/machine_steel"),
               "exhaust": t("block/exhaust"), "cap": t("block/fuel_cap"), "panel": t(f"block/gen_panel_{st}"),
               "dark": t("block/rubber"), "bezel_edge": t("block/rubber")}
        elements = [
            box([0, 0, 1], [16, 1.5, 3.5], "#steel"),                                      # skid rails
            box([0, 0, 12.5], [16, 1.5, 15], "#steel"),
            box([1, 1.5, 1.5], [15, 11, 14.5], "#side", north=face("#front"), up=face("#top")),
            glow_box([2, 4, 0.5], [9, 10, 1.5], "#panel", uv=[0, 0, 14, 12], lit=st != "idle"),
            box([10, 2.5, 1], [14, 10.5, 1.5], "#dark", north=face("#grille")),             # radiator
            box([3, 11, 10], [5, 12, 12], "#cap"),                                          # fuel cap
            box([10, 11, 9], [14, 13, 13], "#exhaust"),                                      # muffler
            box([11.25, 13, 10.25], [12.75, 16, 11.75], "#exhaust"),                         # stack
            box([10.9, 15.5, 9.9], [13.1, 16, 12.1], "#exhaust"),                            # rain cap
            box([7, 11, 6], [9, 12.5, 7], "#steel"),                                         # lifting eye
            box([15, 3, 4], [15.6, 4, 12], "#steel"),                                        # fuel line
        ]
        blockmodel(f"generator_{st}", tex, elements, t("block/gen_side"))

        btex = {"front": t("block/bat_front"), "side": t("block/bat_side"), "top": t("block/bat_top"),
                "display": t(f"block/bat_display_{st}"), "steel": t("block/machine_steel"), "dark": t("block/rubber"),
                "red": t("block/red_plastic"), "bezel_edge": t("block/rubber")}
        belements = [
            box([0, 0, 0], [16, 1, 16], "#dark"),                                            # plinth
            box([1, 1, 1], [15, 12, 15], "#side", north=face("#front"), up=face("#top")),
            glow_box([3, 6, 0.6], [13, 10, 1], "#display", uv=[0, 0, 16, 8], lit=True),
            box([1.5, 3, 0.4], [2.5, 9.5, 1], "#steel"),                                     # handles
            box([13.5, 3, 0.4], [14.5, 9.5, 1], "#steel"),
            box([3, 12, 6], [5, 13.5, 8], "#red"),                                           # terminals
            box([11, 12, 6], [13, 13.5, 8], "#dark"),
            box([5, 12.2, 6.7], [11, 12.8, 7.3], "#dark"),                                   # bus cable
        ]
        blockmodel(f"backup_generator_{st}", btex, belements, t("block/bat_side"))
    for name in ("generator", "backup_generator"):
        v = {}
        for d, r in HORIZONTAL.items():
            for run in ("true", "false"):
                for br in ("true", "false"):
                    st = "broken" if br == "true" else ("running" if run == "true" else "idle")
                    m = {"model": t(f"block/{name}_{st}")}
                    if r:
                        m["y"] = r
                    v[f"facing={d},running={run},broken={br}"] = m
        states(name, v)
        item_model(name, {"parent": t(f"block/{name}_running")})
        loot_self(name)
    shaped("generator", ["IFI", "PRP", "III"], {"I": "iron_ingot", "F": "furnace", "P": "piston", "R": "redstone_block"},
           t("generator"), 1, "redstone")
    shaped("backup_generator", ["ICI", "CRC", "ICI"], {"I": "iron_ingot", "C": "copper_ingot", "R": "redstone_block"},
           t("backup_generator"), 1, "redstone")


# ---- breaker box --------------------------------------------------------------------------------------------

def breaker_textures():
    door = plastic(950, (124, 130, 140), (156, 162, 172), (84, 90, 100), 3)
    door.rect(1, 1, 1, 3, (70, 74, 82))     # hinges
    door.rect(1, 11, 1, 3, (70, 74, 82))
    door.rect(4, 2, 6, 5, HAZARD)           # lightning label
    for x, y in ((7, 2), (6, 3), (7, 3), (6, 4), (5, 5), (6, 5), (5, 6)):
        door.px(x, y, BLACK)
    for j in range(9, 14, 2):               # circuit label lines
        door.rect(4, j, 5, 1, (230, 232, 236))
    door.rect(13, 7, 1, 2, (40, 42, 46))    # keyhole
    write("breaker_door", door)
    body = plastic(951, (104, 110, 120), (136, 142, 152), (70, 76, 86), 3)
    write("breaker_body", body)


def breaker():
    breaker_textures()
    for on in ("on", "off"):
        for live in ("live", "dead"):
            lamp_tex = "lamp_off" if on == "off" else ("lamp_green" if live == "live" else "lamp_red")
            tex = {"door": t("block/breaker_door"), "body": t("block/breaker_body"), "steel": t("block/machine_steel"),
                   "dark": t("block/rubber"), "red": t("block/red_plastic"), "lamp": t(f"block/{lamp_tex}"),
                   "bezel_edge": t("block/breaker_body")}
            if on == "on":
                lever = [box([7.4, 8.5, 10.5], [8.6, 11, 12.1], "#red"), box([6.8, 10.4, 10], [9.2, 11.4, 11], "#red")]
            else:
                lever = [box([7.4, 6, 10.5], [8.6, 8.5, 12.1], "#red"), box([6.8, 5.6, 10], [9.2, 6.6, 11], "#red")]
            elements = [
                box([3, 1, 13], [13, 15, 16], "#body", south=face("#body", cull="south")),
                box([3.3, 1.3, 12.6], [12.7, 14.7, 13], "#body", north=face("#door")),
                box([6.5, 5.5, 12.1], [9.5, 11.5, 12.6], "#dark"),                              # lever housing
                *lever,
                glow_box([10.2, 12.3, 12.3], [11.8, 13.6, 12.6], "#lamp", lit=on == "on"),
                box([7, 15, 13.5], [9, 16, 15.5], "#steel"),                                     # conduits
                box([7, 0, 13.5], [9, 1, 15.5], "#steel"),
            ]
            blockmodel(f"breaker_box_{on}_{live}", tex, elements, t("block/breaker_body"))
    v = {}
    for d, r in HORIZONTAL.items():
        for on in ("true", "false"):
            for p in ("true", "false"):
                m = {"model": t(f"block/breaker_box_{'on' if on == 'true' else 'off'}_{'live' if p == 'true' else 'dead'}")}
                if r:
                    m["y"] = r
                v[f"facing={d},enabled={on},powered={p}"] = m
    states("breaker_box", v)
    item_model("breaker_box", {"parent": t("block/breaker_box_on_live")})
    loot_self("breaker_box")
    shapeless("breaker_box", ["iron_ingot", "iron_ingot", "lever", "redstone"], t("breaker_box"), 1, "redstone")


def main():
    shared()
    lab_computer()
    security_monitor()
    security_console()
    generators()
    breaker()
    print("computer and machine models written")


if __name__ == "__main__":
    main()
