#!/usr/bin/env python3
"""Builds the textures, models and data for security systems and goo gas.

    python3 tools/gen_security.py

Wall devices are drawn facing north with their back against the wall at z = 16. Moving parts (camera head, fan
blades, scrubber fan, clearance lamp) are standalone models drawn by block entity renderers. Shares the palette and
helpers in gen_facility.py; needs Pillow.
"""
import math
import os
import random

from PIL import Image

from gen_facility import (ASSETS, BLACK, CLEAR, GRAPHITE, GREEN, HAZARD, HORIZONTAL, RED, STEEL, STEEL_HI, STEEL_LO,
                          TEAL, TEAL_GLOW, WHITE, WHITE_HI, WHITE_LO, Canvas, el, flat_item, item_model, keycard,
                          loot_self, mix, model, shade, shaped, shapeless, states, t, write_json, RES)

CLEARANCE = {1: (62, 196, 109), 2: (255, 176, 46), 3: (232, 66, 58)}
DARK = (34, 36, 42)
SCREEN = (16, 40, 34)
SCREEN_HI = (92, 255, 138)
GOO = (26, 22, 34)
GOO_HI = (84, 64, 116)


def faces(tex, uv_all=None, **over):
    f = {}
    for d in ("north", "south", "east", "west", "up", "down"):
        f[d] = {"texture": tex}
        if uv_all:
            f[d]["uv"] = uv_all
    for k, v in over.items():
        f[k] = v
    return f


def device_model(name, textures, elements, parent="minecraft:block/block", render_type=None):
    data = {"textures": textures, "elements": elements}
    if parent:
        data["parent"] = parent
    if render_type:
        data["render_type"] = render_type
    model(name, data)


def wall_states(name, pick):
    """pick(extra dict) -> model name; variants for every facing."""
    return {f"facing={d}": ({"model": t(f"block/{pick}"), "y": r} if r else {"model": t(f"block/{pick}")}) for d, r in HORIZONTAL.items()}


def rot(v, r):
    v = dict(v)
    if r:
        v["y"] = r
    return v


# ---- textures ---------------------------------------------------------------------------------------------

def body_tex(seed, base=DARK):
    c = Canvas(seed=seed)
    c.noisy(0, 0, 16, 16, base, 4)
    c.bevel(0, 0, 16, 16, shade(base, 1.4), shade(base, 0.7))
    return c


def card_reader_tex(level, on=False):
    c = body_tex(400 + level)
    # card slot
    c.rect(5, 4, 6, 1, BLACK)
    c.rect(5, 5, 6, 1, (70, 74, 82))
    # status lamp
    col = (120, 255, 150) if on else CLEARANCE[level]
    c.rect(6, 8, 4, 2, col)
    c.rect(6, 8, 4, 1, mix(col, (255, 255, 255), 0.4))
    # clearance bar along the bottom
    for i in range(level):
        c.rect(5 + i * 2, 12, 1, 1, CLEARANCE[level])
    return c


def keypad_tex(on=False):
    c = body_tex(410)
    c.rect(5, 3, 6, 2, SCREEN_HI if on else SCREEN)
    for j in range(4):
        for i in range(3):
            c.rect(5 + i * 2, 6 + j * 2, 1, 1, (200, 204, 210) if not (j == 3 and i != 1) else (RED if i == 0 else GREEN))
    return c


def camera_tex():
    c = Canvas(seed=420)
    c.noisy(0, 0, 16, 16, WHITE, 3)
    c.rect(0, 12, 16, 4, WHITE_LO)
    return c


def lens_tex():
    c = Canvas(seed=421)
    c.rect(0, 0, 16, 16, (20, 22, 26))
    for j in range(16):
        for i in range(16):
            d = math.hypot(i - 7.5, j - 7.5)
            if d < 6:
                c.px(i, j, mix((40, 60, 90), (10, 12, 18), d / 6))
            if 2 < d < 3:
                c.px(i, j, (90, 140, 200))
    c.rect(4, 4, 2, 2, (200, 230, 255))
    c.px(12, 3, RED)
    return c


def monitor_tex():
    c = Canvas(seed=430)
    c.rect(0, 0, 16, 16, SCREEN)
    rng = random.Random(5)
    # a grainy camera feed: a corridor in perspective
    for j in range(16):
        for i in range(16):
            v = 0.5 + 0.5 * math.sin(j * 0.9) * 0.15 + rng.uniform(-0.08, 0.08)
            c.px(i, j, shade((40, 96, 74), v + (0.3 if abs(i - 7.5) < (j - 4) * 0.6 and j > 6 else 0)))
    for j in range(0, 16, 2):
        c.rect(0, j, 16, 1, shade((30, 70, 56), 0.8))
    c.rect(1, 1, 5, 1, SCREEN_HI)
    c.rect(13, 1, 2, 1, RED)
    return c


def alarm_tex(on):
    c = Canvas(seed=440 + on)
    base = (255, 70, 60) if on else (120, 30, 30)
    c.noisy(0, 0, 16, 16, base, 6)
    for j in range(0, 16, 4):
        c.rect(0, j, 16, 1, shade(base, 1.3 if on else 1.15))
    if on:
        c.rect(3, 3, 3, 3, (255, 210, 200))
    return c


def lamp_tex():
    c = Canvas(seed=450)
    c.rect(0, 0, 16, 16, (235, 235, 235))
    c.rect(0, 0, 16, 4, (255, 255, 255))
    return c


def pipe_tex(burst):
    c = Canvas(seed=460 + burst)
    c.noisy(0, 0, 16, 16, (150, 156, 166), 3)
    for x in (0, 7, 15):
        c.rect(x, 0, 1, 16, shade((150, 156, 166), 0.8))
    c.rect(4, 0, 2, 16, (190, 196, 206))
    # goo stripe label
    c.rect(0, 6, 16, 3, HAZARD)
    c.rect(2, 7, 3, 1, BLACK)
    if burst:
        rng = random.Random(9)
        pts = [(8, 2), (9, 5), (7, 8), (10, 11), (8, 14)]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
            for k in range(6):
                x = round(x0 + (x1 - x0) * k / 5)
                y = round(y0 + (y1 - y0) * k / 5)
                c.px(x, y, GOO)
                c.px(x + 1, y, GOO_HI if rng.random() < 0.3 else (60, 50, 74))
        c.rect(7, 13, 3, 3, GOO)
    return c


def flange_tex():
    c = Canvas(seed=465)
    c.noisy(0, 0, 16, 16, STEEL, 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    for x, y in ((2, 2), (12, 2), (2, 12), (12, 12)):
        c.rect(x, y, 2, 2, STEEL_LO)
    return c


def tank_glass_tex(cracked):
    c = Canvas(seed=470 + cracked)
    for j in range(16):
        for i in range(16):
            c.px(i, j, (180, 220, 230), 40)
    c.bevel(0, 0, 16, 16, (210, 235, 240), (120, 150, 160))
    for k in range(4):
        c.px(2 + k, 2 + k, (240, 250, 255), 160)
    if cracked:
        rng = random.Random(3)
        x, y = 9, 1
        for _ in range(14):
            c.px(x, y, (240, 250, 255), 230)
            x += rng.choice((-1, 0, 1))
            y += 1
            if y > 14:
                break
        for (bx, by) in ((9, 5), (8, 9)):
            for k in range(4):
                c.px(bx + k, by + k // 2, (240, 250, 255), 200)
    return c


def goo_tex():
    c = Canvas(seed=475)
    c.noisy(0, 0, 16, 16, GOO, 10)
    for _ in range(10):
        c.px(random.Random(_).randrange(16), random.Random(_ + 9).randrange(16), GOO_HI)
    return c


def sensor_tex(on):
    c = body_tex(480 + on, (70, 76, 86))
    for j in range(3, 12, 2):
        c.rect(3, j, 10, 1, (36, 38, 44))
    c.rect(11, 12, 2, 2, (255, 120, 60) if on else (60, 120, 70))
    return c


def scrubber_side_tex():
    c = Canvas(seed=490)
    c.noisy(0, 0, 16, 16, (200, 206, 214), 3)
    c.bevel(0, 0, 16, 16, WHITE_HI, (140, 146, 156))
    for j in range(3, 11, 2):
        c.rect(3, j, 10, 1, (90, 96, 106))
    c.rect(2, 12, 12, 2, TEAL)
    c.rect(2, 12, 12, 1, TEAL_GLOW)
    return c


def scrubber_top_tex():
    c = Canvas(seed=491)
    c.noisy(0, 0, 16, 16, (200, 206, 214), 3)
    for j in range(16):
        for i in range(16):
            d = math.hypot(i - 7.5, j - 7.5)
            if d < 6.5:
                c.px(i, j, (40, 44, 50) if int(d) % 2 else (70, 76, 86))
    return c


def blade_tex():
    c = Canvas(seed=495)
    c.noisy(0, 0, 16, 16, (170, 176, 186), 4)
    c.rect(0, 0, 16, 1, (210, 216, 226))
    return c


def fan_frame_tex():
    c = Canvas(seed=496)
    c.noisy(0, 0, 16, 16, STEEL, 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    for j in range(2, 14):
        for i in range(2, 14):
            c.px(i, j, (24, 26, 30) if (i + j) % 3 else (60, 64, 72))
    return c


def particle_tex(i):
    c = Canvas(seed=500 + i)
    rng = random.Random(i)
    blobs = [(7.5 + rng.uniform(-2, 2), 7.5 + rng.uniform(-2, 2), rng.uniform(3, 5.5)) for _ in range(4)]
    for j in range(16):
        for x in range(16):
            a = 0
            for bx, by, r in blobs:
                d = math.hypot(x - bx, j - by) / r
                a = max(a, max(0, 1 - d) ** 1.5)
            if a > 0.02:
                c.px(x, j, (255, 255, 255), int(min(1, a * 1.4) * 255))
    path = os.path.join(ASSETS, "textures", "particle", f"goo_gas_{i}.png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    c.img.save(path)


def gas_mask_armor():
    """64x32 texture for GasMaskModel."""
    c = Canvas(64, 32, seed=510)
    RUB, RUB_HI = (44, 46, 52), (80, 84, 94)

    def fc(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def fill(box, base):
        for n, (x, y, w, h) in fc(*box).items():
            c.noisy(x, y, w, h, shade(base, {"top": 1.1, "bottom": 0.8}.get(n, 1)), 4)

    # head straps: transparent cage, only two straps drawn
    straps = fc(0, 0, 8, 8, 8)
    for n in ("right", "left", "back"):
        x, y, w, h = straps[n]
        c.rect(x, y + 2, w, 1, RUB)
        c.rect(x, y + 5, w, 1, RUB)
    x, y, w, h = straps["top"]
    c.rect(x + 3, y, 2, h, RUB)
    for n in ("right", "left"):
        x, y, w, h = straps[n]
        c.rect(x + 6, y + 2, 1, 4, RUB_HI)       # buckle
    fill((32, 0, 7, 5, 1), RUB)
    x, y, w, h = fc(32, 0, 7, 5, 1)["front"]
    c.rect(x, y, w, 1, RUB_HI)
    c.rect(x + 1, y + 3, 5, 1, (30, 32, 36))
    fill((48, 0, 3, 2, 1), (60, 64, 72))
    x, y, w, h = fc(48, 0, 3, 2, 1)["front"]
    c.rect(x, y, w, h, (60, 120, 130))
    c.px(x, y, (190, 240, 250))
    fill((32, 8, 3, 3, 2), (70, 74, 82))
    x, y, w, h = fc(32, 8, 3, 3, 2)["front"]
    for i in range(w):
        for j in range(h):
            c.px(x + i, y + j, (30, 32, 36) if (i + j) % 2 else (90, 94, 104))
    fill((48, 8, 2, 3, 2), (70, 112, 70))
    f = fc(48, 8, 2, 3, 2)
    for n in ("right", "front", "left", "back"):
        x, y, w, h = f[n]
        c.rect(x, y, w, 1, HAZARD)
    x, y, w, h = f["bottom"]
    c.rect(x, y, w, h, (30, 32, 36))
    c.save("models/armor/gas_mask")


def icon(name, draw):
    c = Canvas(seed=sum(map(ord, name)))
    draw(c)
    c.save(f"item/{name}")
    flat_item(name, name)


def draw_mask(c):
    c.rect(4, 3, 8, 9, (44, 46, 52))
    c.rect(5, 4, 2, 2, (60, 120, 130))
    c.rect(9, 4, 2, 2, (60, 120, 130))
    c.px(5, 4, (190, 240, 250))
    c.px(9, 4, (190, 240, 250))
    c.rect(6, 8, 4, 4, (90, 94, 104))
    c.rect(7, 9, 2, 2, (30, 32, 36))
    c.rect(2, 9, 3, 4, (70, 112, 70))
    c.rect(11, 9, 3, 4, (70, 112, 70))
    c.rect(2, 9, 3, 1, HAZARD)
    c.rect(11, 9, 3, 1, HAZARD)
    c.rect(3, 1, 10, 1, (44, 46, 52))


def draw_filter(c):
    c.rect(4, 3, 8, 11, (70, 112, 70))
    c.rect(4, 3, 8, 1, (110, 150, 110))
    c.rect(4, 6, 8, 2, HAZARD)
    c.rect(5, 6, 2, 2, BLACK)
    c.rect(5, 1, 6, 2, (60, 64, 72))
    c.rect(6, 11, 4, 1, (40, 70, 40))


def draw_detector(c):
    c.rect(4, 2, 8, 13, (232, 196, 46))
    c.bevel(4, 2, 8, 13, (250, 222, 100), (190, 150, 30))
    c.rect(5, 3, 6, 4, SCREEN)
    c.rect(6, 5, 1, 1, SCREEN_HI)
    c.rect(7, 4, 1, 2, SCREEN_HI)
    c.rect(8, 5, 2, 1, SCREEN_HI)
    c.rect(6, 9, 4, 3, (40, 40, 44))
    c.px(10, 13, RED)
    c.rect(10, 0, 1, 2, (60, 64, 72))


def draw_camera(c):
    c.rect(3, 4, 9, 5, WHITE)
    c.bevel(3, 4, 9, 5, WHITE_HI, WHITE_LO)
    c.rect(1, 5, 2, 3, (20, 22, 26))
    c.px(1, 6, (90, 140, 200))
    c.rect(7, 9, 2, 3, STEEL)
    c.rect(5, 12, 6, 2, STEEL_LO)
    c.px(10, 5, RED)


# ---- blocks -------------------------------------------------------------------------------------------------

def security_blocks():
    write = lambda name, img: img.save(f"block/{name}")
    body = body_tex(399)
    write("security_device", body)
    dev = t("block/security_device")
    # card reader
    for lvl in (1, 2, 3):
        write(f"card_reader_{lvl}", card_reader_tex(lvl))
    write("card_reader_on", card_reader_tex(1, True))
    for name in ("1", "2", "3", "on"):
        device_model(f"card_reader_{name}", {"front": t(f"block/card_reader_{name}"), "side": dev, "particle": dev},
                     [el([4, 2, 13], [12, 14, 16], faces("#side", north={"texture": "#front", "uv": [4, 2, 12, 14]},
                                                         south={"texture": "#side", "cullface": "south"}))])
    v = {}
    for d, r in HORIZONTAL.items():
        for lvl in (1, 2, 3):
            for p in ("true", "false"):
                v[f"facing={d},clearance={lvl},powered={p}"] = rot({"model": t(f"block/card_reader_{'on' if p == 'true' else lvl}")}, r)
    states("card_reader", v)
    item_model("card_reader", {"parent": t("block/card_reader_1")})
    # keypad
    write("keypad", keypad_tex())
    write("keypad_on", keypad_tex(True))
    for name in ("keypad", "keypad_on"):
        device_model(name, {"front": t(f"block/{name}"), "side": dev, "particle": dev},
                     [el([4, 2, 14], [12, 14, 16], faces("#side", north={"texture": "#front", "uv": [4, 2, 12, 14]}))])
    states("keypad", {f"facing={d},powered={p}": rot({"model": t(f"block/keypad{'_on' if p == 'true' else ''}")}, r)
                      for d, r in HORIZONTAL.items() for p in ("true", "false")})
    item_model("keypad", {"parent": t("block/keypad")})
    # camera: bracket (block model) + head (standalone)
    write("camera_shell", camera_tex())
    write("camera_lens", lens_tex())
    device_model("security_camera", {"steel": t("block/lab_steel"), "particle": t("block/camera_shell")},
                 [el([5, 7, 15], [11, 13, 16], faces("#steel")), el([7, 9, 11], [9, 11, 15], faces("#steel"))])
    device_model("security_camera_head", {"shell": t("block/camera_shell"), "lens": t("block/camera_lens"),
                                          "particle": t("block/camera_shell")},
                 [el([5, 8, 4], [11, 12, 12], faces("#shell", north={"texture": "#lens", "uv": [4, 4, 12, 12]})),
                  el([4.5, 12, 3], [11.5, 12.5, 11], faces("#shell")),
                  el([6, 8.5, 3.5], [10, 11.5, 4], faces("#lens", north={"texture": "#lens", "uv": [2, 2, 14, 14]}))], None)
    states("security_camera", {f"facing={d}": rot({"model": t("block/security_camera")}, r) for d, r in HORIZONTAL.items()})
    icon("security_camera", draw_camera)
    # monitor
    write("monitor_screen", monitor_tex())
    dead = Canvas(seed=431)
    dead.noisy(0, 0, 16, 16, (14, 16, 20), 3)
    write("monitor_screen_off", dead)
    for suffix in ("", "_off"):
        device_model(f"security_monitor{suffix}", {"case": t("block/security_device"), "screen": t(f"block/monitor_screen{suffix}"),
                                                   "particle": t("block/security_device")},
                     [el([3, 0, 6], [13, 1, 13], faces("#case")), el([7, 1, 9], [9, 3, 11], faces("#case")),
                      el([1, 3, 7], [15, 14, 11], faces("#case", north={"texture": "#screen", "uv": [0, 0, 16, 16]}))])
    # without power (facility power, gen_power.py) the screen goes dark
    states("security_monitor", {f"facing={d},offline={o}": rot({"model": t(f"block/security_monitor{'_off' if o == 'true' else ''}")}, r)
                                for d, r in HORIZONTAL.items() for o in ("true", "false")})
    item_model("security_monitor", {"parent": t("block/security_monitor")})
    # lockdown alarm (drawn hanging from a ceiling)
    write("alarm_dome", alarm_tex(0))
    write("alarm_dome_on", alarm_tex(1))
    for on in ("", "_on"):
        device_model(f"lockdown_alarm{on}", {"base": t("block/security_device"), "dome": t(f"block/alarm_dome{on}"),
                                             "particle": t(f"block/alarm_dome{on}")},
                     [el([4, 14, 4], [12, 16, 12], faces("#base")), el([5, 10, 5], [11, 14, 11], faces("#dome")),
                      el([6, 9, 6], [10, 10, 10], faces("#dome"))])
    down = {"down": {}, "up": {"x": 180}, "north": {"x": 270}, "south": {"x": 90}, "west": {"x": 90, "y": 90}, "east": {"x": 90, "y": 270}}
    v = {}
    for d, r in down.items():
        for a in ("true", "false"):
            m = {"model": t(f"block/lockdown_alarm{'_on' if a == 'true' else ''}")}
            m.update(r)
            v[f"facing={d},active={a}"] = m
    states("lockdown_alarm", v)
    item_model("lockdown_alarm", {"parent": t("block/lockdown_alarm_on")})
    # clearance lamp (tinted by the renderer)
    write("lock_light", lamp_tex())
    lamp = {d: {"texture": "#lamp", "tintindex": 0} for d in ("north", "south", "east", "west", "up", "down")}
    device_model("lock_light", {"lamp": t("block/lock_light"), "particle": t("block/lock_light")}, [el([0, 0, 0], [2, 2, 0.5], lamp)], None)
    # keycards
    keycard(CLEARANCE[2]).save("item/keycard_amber")
    keycard(CLEARANCE[3]).save("item/keycard_red")
    flat_item("keycard_amber", "keycard_amber")
    flat_item("keycard_red", "keycard_red")
    for n in ("card_reader", "keypad", "security_camera", "security_monitor", "lockdown_alarm"):
        loot_self(n)
    shapeless("keycard_amber", [t("keycard"), "gold_ingot", "redstone"], t("keycard_amber"), 1, "redstone")
    shapeless("keycard_red", [t("keycard_amber"), "diamond", "redstone"], t("keycard_red"), 1, "redstone")
    shapeless("card_reader", ["iron_ingot", "redstone", "gold_nugget", "stone_button"], t("card_reader"), 1, "redstone")
    shapeless("keypad", ["iron_ingot", "redstone", "stone_button", "stone_button"], t("keypad"), 1, "redstone")
    shapeless("security_camera", ["iron_ingot", "iron_ingot", "glass_pane", "redstone"], t("security_camera"), 1, "redstone")
    shapeless("security_monitor", ["iron_ingot", "glass_pane", "glass_pane", "redstone", "glowstone_dust"], t("security_monitor"), 1, "redstone")
    shapeless("lockdown_alarm", ["iron_ingot", "redstone", "red_dye", "note_block", "glass_pane"], t("lockdown_alarm"), 1, "redstone")


def gas_blocks():
    write = lambda name, img: img.save(f"block/{name}")
    for i in range(4):
        particle_tex(i)
    write_json("particles/goo_gas.json", {"textures": [t(f"goo_gas_{i}") for i in range(4)]})
    gas_mask_armor()
    # pipes, drawn upright
    write("goo_pipe", pipe_tex(0))
    write("burst_goo_pipe", pipe_tex(1))
    write("pipe_flange", flange_tex())
    for name in ("goo_pipe", "burst_goo_pipe"):
        device_model(name, {"pipe": t(f"block/{name}"), "flange": t("block/pipe_flange"), "particle": t(f"block/{name}")},
                     [el([4, 0, 4], [12, 16, 12], faces("#pipe", up={"texture": "#flange", "uv": [4, 4, 12, 12], "cullface": "up"},
                                                        down={"texture": "#flange", "uv": [4, 4, 12, 12], "cullface": "down"})),
                      el([3, 0, 3], [13, 2, 13], faces("#flange")), el([3, 14, 3], [13, 16, 13], faces("#flange"))])
        states(name, {"axis=y": {"model": t(f"block/{name}")}, "axis=z": {"model": t(f"block/{name}"), "x": 90},
                      "axis=x": {"model": t(f"block/{name}"), "x": 90, "y": 90}})
        item_model(name, {"parent": t(f"block/{name}")})
        loot_self(name)
    # cracked tank
    write("tank_glass", tank_glass_tex(0))
    write("tank_glass_cracked", tank_glass_tex(1))
    write("tank_goo", goo_tex())
    device_model("cracked_goo_tank", {"glass": t("block/tank_glass"), "cracked": t("block/tank_glass_cracked"),
                                      "goo": t("block/tank_goo"), "cap": t("block/pipe_flange"), "particle": t("block/tank_glass_cracked")},
                 [el([3, 2, 3], [13, 9, 13], faces("#goo")),
                  el([2, 2, 2], [14, 14, 14], faces("#glass", north={"texture": "#cracked"})),
                  el([1, 0, 1], [15, 2, 15], faces("#cap")), el([1, 14, 1], [15, 16, 15], faces("#cap"))],
                 render_type="minecraft:translucent")
    states("cracked_goo_tank", {f"facing={d}": rot({"model": t("block/cracked_goo_tank")}, r) for d, r in HORIZONTAL.items()})
    item_model("cracked_goo_tank", {"parent": t("block/cracked_goo_tank")})
    loot_self("cracked_goo_tank")
    # gas sensor
    write("gas_sensor", sensor_tex(0))
    write("gas_sensor_on", sensor_tex(1))
    for on in ("", "_on"):
        device_model(f"gas_sensor{on}", {"front": t(f"block/gas_sensor{on}"), "side": t("block/security_device"),
                                         "particle": t("block/gas_sensor")},
                     [el([4, 4, 14], [12, 12, 16], faces("#side", north={"texture": "#front", "uv": [4, 4, 12, 12]}))])
    v = {}
    for d, r in HORIZONTAL.items():
        for p in ("true", "false"):
            v[f"facing={d},powered={p}"] = rot({"model": t(f"block/gas_sensor{'_on' if p == 'true' else ''}")}, r)
    states("gas_sensor", v)
    item_model("gas_sensor", {"parent": t("block/gas_sensor")})
    loot_self("gas_sensor")
    # air scrubber
    write("scrubber_side", scrubber_side_tex())
    write("scrubber_top", scrubber_top_tex())
    write("fan_blade", blade_tex())
    device_model("air_scrubber", {"side": t("block/scrubber_side"), "top": t("block/scrubber_top"), "particle": t("block/scrubber_side")},
                 [el([1, 0, 1], [15, 13, 15], faces("#side", up={"texture": "#top"}, down={"texture": "#top", "cullface": "down"})),
                  el([1, 13, 1], [3, 15, 15], faces("#side")), el([13, 13, 1], [15, 15, 15], faces("#side")),
                  el([3, 13, 1], [13, 15, 3], faces("#side")), el([3, 13, 13], [13, 15, 15], faces("#side"))])
    blades = [el([7, 13, 7], [9, 14.5, 9], faces("#blade"))]
    for frm, to in (([3, 13.5, 7.25], [7, 14, 8.75]), ([9, 13.5, 7.25], [13, 14, 8.75]),
                    ([7.25, 13.5, 3], [8.75, 14, 7]), ([7.25, 13.5, 9], [8.75, 14, 13])):
        blades.append(el(frm, to, faces("#blade")))
    device_model("air_scrubber_fan", {"blade": t("block/fan_blade"), "particle": t("block/fan_blade")}, blades, None)
    states("air_scrubber", {"powered=false": {"model": t("block/air_scrubber")}, "powered=true": {"model": t("block/air_scrubber")}})
    item_model("air_scrubber", {"parent": t("block/air_scrubber")})
    loot_self("air_scrubber")
    # vent fan: a frame with a grille behind, blades spun by the renderer (drawn facing north)
    write("fan_frame", fan_frame_tex())
    frame = []
    for frm, to in (([0, 0, 0], [16, 2, 16]), ([0, 14, 0], [16, 16, 16]), ([0, 2, 0], [2, 14, 16]), ([14, 2, 0], [16, 14, 16])):
        frame.append(el(frm, to, faces("#frame")))
    frame.append(el([2, 2, 14], [14, 14, 15], faces("#grille", north={"texture": "#grille", "uv": [2, 2, 14, 14]},
                                                     south={"texture": "#grille", "uv": [2, 2, 14, 14]})))
    device_model("vent_fan", {"frame": t("block/lab_steel"), "grille": t("block/fan_frame"), "particle": t("block/lab_steel")}, frame)
    fb = [el([7, 7, 6], [9, 9, 9], faces("#blade"))]
    for frm, to in (([2, 7, 7.25], [7, 9, 7.75]), ([9, 7, 7.25], [14, 9, 7.75]), ([7, 2, 7.25], [9, 7, 7.75]), ([7, 9, 7.25], [9, 14, 7.75])):
        fb.append(el(frm, to, faces("#blade")))
    device_model("vent_fan_blades", {"blade": t("block/fan_blade"), "particle": t("block/fan_blade")}, fb, None)
    dirs = {"north": {}, "south": {"y": 180}, "east": {"y": 90}, "west": {"y": 270}, "up": {"x": 270}, "down": {"x": 90}}
    v = {}
    for d, r in dirs.items():
        for p in ("true", "false"):
            m = {"model": t("block/vent_fan")}
            m.update(r)
            v[f"facing={d},powered={p}"] = m
    states("vent_fan", v)
    item_model("vent_fan", {"parent": t("block/vent_fan")})
    loot_self("vent_fan")
    # items
    icon("gas_mask", draw_mask)
    icon("gas_filter", draw_filter)
    icon("gas_detector", draw_detector)
    shaped("goo_pipe", ["I", "G", "I"], {"I": "iron_ingot", "G": "glass"}, t("goo_pipe"), 4, "building")
    shapeless("burst_goo_pipe", [t("goo_pipe"), t("dark_goo")], t("burst_goo_pipe"), 1, "building")
    shaped("cracked_goo_tank", ["IGI", "GDG", "IGI"], {"I": "iron_ingot", "G": "glass", "D": t("dark_goo")}, t("cracked_goo_tank"), 1, "building")
    shapeless("gas_sensor", ["iron_ingot", "redstone", "quartz"], t("gas_sensor"), 1, "redstone")
    shaped("air_scrubber", ["III", "FRF", "III"], {"I": "iron_ingot", "F": t("gas_filter"), "R": "redstone"}, t("air_scrubber"), 1, "redstone")
    shaped("vent_fan", ["IBI", "BRB", "IBI"], {"I": "iron_ingot", "B": "iron_bars", "R": "redstone"}, t("vent_fan"), 1, "redstone")
    shaped("gas_mask", ["LLL", "GLG", " F "], {"L": "leather", "G": "glass_pane", "F": t("gas_filter")}, t("gas_mask"), 1, "equipment")
    shapeless("gas_filter", ["#minecraft:coals", "paper", "string"], t("gas_filter"), 2, "equipment")
    shapeless("gas_detector", ["iron_ingot", "redstone", "glowstone_dust", "gold_nugget"], t("gas_detector"), 1, "equipment")
    write_json("tags/item/head_armor.json", {"replace": False, "values": [t("hazmat_helmet"), t("gas_mask")]}, os.path.join(RES, "data", "minecraft"))


def main():
    security_blocks()
    gas_blocks()
    print("security and gas assets written")


if __name__ == "__main__":
    main()
