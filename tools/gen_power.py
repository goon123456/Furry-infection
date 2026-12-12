#!/usr/bin/env python3
"""Builds the textures, models and data for facility power and the security console.

    python3 tools/gen_power.py

Run it after gen_facility.py and gen_security.py (it reuses their palette and helpers). Blocks are drawn facing
north; the breaker box is a wall device with its back against the wall at z = 16, the emergency light is drawn
hanging from a ceiling like the lab lights. Needs Pillow.
"""
import random

from gen_facility import (BLACK, DIRECTIONAL_DOWN, HAZARD, HORIZONTAL, STEEL, STEEL_HI, STEEL_LO, TEAL, TEAL_GLOW,
                          Canvas, el, flat_item, item_model, loot_self, mix, shade, shaped, shapeless, states, t)
from gen_security import DARK, SCREEN, SCREEN_HI, body_tex, device_model, faces, rot

LIVE = (92, 255, 138)
DEAD = (255, 70, 60)
OFF_LAMP = (60, 40, 40)
AMBER = (255, 176, 46)
OLIVE = (78, 92, 70)
OLIVE_HI = (110, 128, 98)
OLIVE_LO = (52, 62, 48)


def write(name, img):
    img.save(f"block/{name}")


# ---- security console -----------------------------------------------------------------------------------

def console_screen(on=True):
    c = Canvas(seed=600)
    c.rect(0, 0, 16, 16, SCREEN if on else (10, 12, 14))
    if not on:
        c.noisy(1, 1, 14, 14, (16, 18, 22), 3)
        return c
    rng = random.Random(9)
    # header bar and a list of devices with status pips
    c.rect(1, 1, 14, 2, (40, 96, 74))
    c.rect(2, 1, 5, 1, SCREEN_HI)
    for j in range(4, 15, 2):
        c.rect(2, j, rng.randint(4, 8), 1, (70, 150, 110))
        col = rng.choice([LIVE, LIVE, LIVE, DEAD, AMBER])
        c.rect(13, j, 2, 1, col)
    for j in range(0, 16, 2):
        for i in range(16):
            px = c.get(i, j)
            c.px(i, j, shade(px[:3], 0.85))
    return c


def console_desk():
    c = body_tex(610)
    # keyboard
    c.rect(2, 7, 12, 6, (24, 26, 30))
    for j in range(8, 12, 2):
        for i in range(3, 13, 2):
            c.rect(i, j, 1, 1, (120, 126, 136))
    # big buttons: red lockdown, amber evacuate, green normal
    for i, col in enumerate(((232, 66, 58), AMBER, (62, 196, 109))):
        c.rect(3 + i * 4, 2, 3, 3, shade(col, 0.6))
        c.rect(3 + i * 4, 2, 3, 2, col)
        c.px(3 + i * 4, 2, mix(col, (255, 255, 255), 0.5))
    return c


def console_front():
    c = body_tex(620)
    for j in range(3, 7):
        c.rect(3, j * 2, 10, 1, shade(DARK, 0.6))
    c.rect(2, 13, 12, 1, HAZARD)
    for i in range(2, 14, 2):
        c.px(i, 13, BLACK)
    return c


def console():
    write("console_screen", console_screen(True))
    write("console_screen_off", console_screen(False))
    write("console_desk", console_desk())
    write("console_front", console_front())
    side = t("block/security_device")
    for suffix, scr in (("", "console_screen"), ("_off", "console_screen_off")):
        device_model(f"security_console{suffix}", {"side": side, "front": t("block/console_front"), "desk": t("block/console_desk"),
                                                   "screen": t(f"block/{scr}"), "particle": side},
                     [el([0, 0, 2], [16, 9, 16], faces("#side", north={"texture": "#front"}, up={"texture": "#desk", "uv": [0, 0, 16, 14]})),
                      el([1, 9, 9], [15, 16, 15], faces("#side", north={"texture": "#screen", "uv": [1, 1, 15, 15]})),
                      el([7, 9, 15], [9, 13, 16], faces("#side"))])
    v = {}
    for d, r in HORIZONTAL.items():
        for off in ("true", "false"):
            for lvl in (1, 2, 3):
                v[f"facing={d},offline={off},clearance={lvl}"] = rot({"model": t(f"block/security_console{'_off' if off == 'true' else ''}")}, r)
    states("security_console", v)
    item_model("security_console", {"parent": t("block/security_console")})
    loot_self("security_console")
    shapeless("security_console", [t("security_monitor"), "iron_ingot", "iron_ingot", "redstone_block", "comparator"],
              t("security_console"), 1, "redstone")


# ---- breaker box ----------------------------------------------------------------------------------------

def breaker_front():
    c = Canvas(seed=630)
    c.noisy(0, 0, 16, 16, (120, 126, 136), 4)
    c.bevel(0, 0, 16, 16, (150, 156, 166), (80, 86, 96))
    # door seam and hinge
    c.rect(1, 1, 14, 1, (90, 96, 106))
    c.rect(2, 3, 1, 2, STEEL_LO)
    c.rect(2, 10, 1, 2, STEEL_LO)
    # lightning warning label
    c.rect(4, 2, 5, 5, HAZARD)
    for x, y in ((6, 3), (5, 4), (6, 4), (7, 4), (6, 5)):
        c.px(x, y, BLACK)
    # lever slot and switch rows
    c.rect(7, 7, 2, 7, BLACK)
    for j in range(8, 14, 2):
        c.rect(10, j, 3, 1, (60, 64, 72))
    return c


def lamp(col):
    c = Canvas(seed=640)
    c.rect(0, 0, 16, 16, col)
    c.rect(0, 0, 16, 5, mix(col, (255, 255, 255), 0.35))
    return c


def breaker():
    write("breaker_front", breaker_front())
    write("power_lamp_live", lamp(LIVE))
    write("power_lamp_dead", lamp(DEAD))
    write("power_lamp_off", lamp(OFF_LAMP))
    side = t("block/security_device")
    for on in ("on", "off"):
        for live in ("live", "dead"):
            handle = el([7, 9, 11], [9, 13, 13], faces("#steel")) if on == "on" else el([7, 7, 11], [9, 11, 13], faces("#steel"))
            device_model(f"breaker_box_{on}_{live}", {"front": t("block/breaker_front"), "side": side, "steel": t("block/lab_steel"),
                                                      "lamp": t(f"block/power_lamp_{live if on == 'on' else 'off'}"), "particle": side},
                         [el([3, 1, 13], [13, 15, 16], faces("#side", north={"texture": "#front", "uv": [3, 1, 13, 15]})),
                          handle,
                          el([10.5, 12, 12.5], [12, 13.5, 13], faces("#lamp", north={"texture": "#lamp", "uv": [0, 0, 16, 16]}))])
    v = {}
    for d, r in HORIZONTAL.items():
        for on in ("true", "false"):
            for p in ("true", "false"):
                v[f"facing={d},enabled={on},powered={p}"] = rot(
                    {"model": t(f"block/breaker_box_{'on' if on == 'true' else 'off'}_{'live' if p == 'true' else 'dead'}")}, r)
    states("breaker_box", v)
    item_model("breaker_box", {"parent": t("block/breaker_box_on_live")})
    loot_self("breaker_box")
    shapeless("breaker_box", ["iron_ingot", "iron_ingot", "lever", "redstone"], t("breaker_box"), 1, "redstone")


# ---- generators -----------------------------------------------------------------------------------------

def gen_front(kind, state):
    base, hi, lo = (OLIVE, OLIVE_HI, OLIVE_LO) if kind == "generator" else ((70, 76, 86), (104, 112, 124), (44, 48, 56))
    c = Canvas(seed=650 + (kind == "backup") * 10)
    c.noisy(0, 0, 16, 16, base, 5)
    c.bevel(0, 0, 16, 16, hi, lo)
    # control panel
    c.rect(2, 2, 12, 6, (34, 36, 42))
    c.bevel(2, 2, 12, 6, (70, 74, 82), (20, 22, 26))
    if kind == "generator":
        # fuel gauge (dial) and engine grille
        c.rect(3, 3, 4, 4, (220, 224, 214))
        c.px(5, 4, DEAD)
        c.px(4, 5, BLACK)
        c.px(5, 5, BLACK)
        for j in range(9, 15, 2):
            c.rect(2, j, 12, 1, shade(base, 0.5))
    else:
        # battery bar and cell vents
        cells = 5 if state != "broken" else 1
        for i in range(5):
            c.rect(3 + i * 2, 4, 1, 2, LIVE if i < cells else (30, 50, 36))
        c.rect(2, 9, 12, 1, HAZARD)
        for i in range(2, 14, 2):
            c.px(i, 9, BLACK)
        for j in range(11, 15, 2):
            c.rect(3, j, 10, 1, shade(base, 0.55))
    lampc = {"idle": OFF_LAMP, "running": LIVE, "broken": DEAD}[state]
    c.rect(11, 3, 2, 2, lampc)
    c.px(11, 3, mix(lampc, (255, 255, 255), 0.4))
    if state == "broken":
        rng = random.Random(3)
        # scorch marks and a crack
        for _ in range(26):
            x, y = rng.randint(1, 14), rng.randint(1, 14)
            c.px(x, y, shade(c.get(x, y)[:3], 0.45))
        for x, y in ((8, 8), (9, 9), (9, 10), (10, 11), (10, 12), (11, 13)):
            c.px(x, y, BLACK)
    return c


def gen_side(kind):
    base = OLIVE if kind == "generator" else (70, 76, 86)
    c = Canvas(seed=670 + (kind == "backup"))
    c.noisy(0, 0, 16, 16, base, 5)
    c.bevel(0, 0, 16, 16, shade(base, 1.35), shade(base, 0.65))
    if kind == "generator":
        for i in range(3, 14, 2):
            c.rect(i, 3, 1, 10, shade(base, 0.55))
    else:
        for i in range(2):
            c.rect(2 + i * 7, 3, 5, 10, (40, 44, 50))
            c.rect(3 + i * 7, 4, 3, 1, TEAL_GLOW)
            c.rect(3 + i * 7, 5, 3, 7, TEAL)
    return c


def gen_top(kind):
    base = OLIVE if kind == "generator" else (70, 76, 86)
    c = Canvas(seed=680 + (kind == "backup"))
    c.noisy(0, 0, 16, 16, base, 4)
    c.bevel(0, 0, 16, 16, shade(base, 1.3), shade(base, 0.7))
    c.rect(2, 2, 12, 1, HAZARD if kind == "backup" else shade(base, 0.6))
    return c


def generators():
    for kind, name in (("generator", "generator"), ("backup", "backup_generator")):
        for st in ("idle", "running", "broken"):
            write(f"{name}_front_{st}", gen_front(kind, st))
        write(f"{name}_side", gen_side(kind))
        write(f"{name}_top", gen_top(kind))
        for st in ("idle", "running", "broken"):
            tex = {"front": t(f"block/{name}_front_{st}"), "side": t(f"block/{name}_side"), "top": t(f"block/{name}_top"),
                   "steel": t("block/lab_steel"), "particle": t(f"block/{name}_side")}
            body_h = 13 if kind == "generator" else 12
            elements = [el([0, 0, 0], [16, body_h, 16], faces("#side", north={"texture": "#front", "uv": [0, 16 - body_h, 16, 16]},
                                                               up={"texture": "#top"}, down={"texture": "#top", "cullface": "down"}))]
            if kind == "generator":
                elements += [el([10, 13, 10], [13, 16, 13], faces("#steel")),       # exhaust stack
                             el([3, 13, 9], [6, 14, 12], faces("#steel"))]          # fuel cap
            else:
                elements += [el([3, 12, 6], [5, 14, 8], faces("#steel")), el([11, 12, 6], [13, 14, 8], faces("#steel"))]
            device_model(f"{name}_{st}", tex, elements)
        v = {}
        for d, r in HORIZONTAL.items():
            for run in ("true", "false"):
                for br in ("true", "false"):
                    st = "broken" if br == "true" else ("running" if run == "true" else "idle")
                    v[f"facing={d},running={run},broken={br}"] = rot({"model": t(f"block/{name}_{st}")}, r)
        states(name, v)
        item_model(name, {"parent": t(f"block/{name}_running")})
        loot_self(name)
    shaped("generator", ["IFI", "PRP", "III"], {"I": "iron_ingot", "F": "furnace", "P": "piston", "R": "redstone_block"},
           t("generator"), 1, "redstone")
    shaped("backup_generator", ["ICI", "CRC", "ICI"], {"I": "iron_ingot", "C": "copper_ingot", "R": "redstone_block"},
           t("backup_generator"), 1, "redstone")


# ---- emergency light ------------------------------------------------------------------------------------

def emergency():
    lit = lamp((255, 80, 50))
    lit.rect(5, 6, 6, 4, (255, 210, 170))
    write("emergency_lamp_lit", lit)
    write("emergency_lamp", lamp((110, 34, 30)))
    housing = Canvas(seed=700)
    housing.noisy(0, 0, 16, 16, (210, 214, 220), 4)
    housing.bevel(0, 0, 16, 16, (236, 240, 244), (150, 156, 166))
    housing.rect(3, 7, 10, 2, HAZARD)
    write("emergency_housing", housing)
    for on in ("", "_lit"):
        device_model(f"emergency_light{on}", {"housing": t("block/emergency_housing"), "lamp": t(f"block/emergency_lamp{on}"),
                                              "particle": t("block/emergency_housing")},
                     [el([3, 14, 5], [13, 16, 11], faces("#housing")),
                      el([3.5, 12, 6], [6.5, 14, 10], faces("#lamp")),
                      el([9.5, 12, 6], [12.5, 14, 10], faces("#lamp"))])
    v = {}
    for d, r in DIRECTIONAL_DOWN.items():
        for on in ("true", "false"):
            m = {"model": t(f"block/emergency_light{'_lit' if on == 'true' else ''}")}
            m.update(r)
            v[f"facing={d},lit={on}"] = m
    states("emergency_light", v)
    item_model("emergency_light", {"parent": t("block/emergency_light_lit")})
    loot_self("emergency_light")
    shapeless("emergency_light", ["iron_ingot", "redstone_torch", "red_stained_glass_pane"], t("emergency_light"), 2, "redstone")


# ---- facility linker ------------------------------------------------------------------------------------

def linker():
    c = Canvas(seed=710)
    # antenna
    c.rect(11, 1, 1, 5, STEEL_HI)
    c.px(11, 0, DEAD)
    # body
    c.rect(4, 5, 9, 10, (44, 46, 52))
    c.rect(5, 5, 7, 1, (80, 84, 92))
    c.rect(4, 14, 9, 1, (24, 26, 30))
    # screen with a link symbol
    c.rect(5, 6, 7, 4, (16, 40, 34))
    c.px(6, 8, TEAL_GLOW)
    c.px(7, 7, TEAL_GLOW)
    c.px(8, 8, TEAL_GLOW)
    c.px(9, 7, TEAL_GLOW)
    c.px(10, 8, TEAL_GLOW)
    # buttons
    c.rect(5, 11, 2, 2, (62, 196, 109))
    c.rect(8, 11, 2, 2, AMBER)
    c.px(11, 12, STEEL)
    c.save("item/facility_linker")
    flat_item("facility_linker", "facility_linker")
    shapeless("facility_linker", ["iron_ingot", "redstone", "copper_ingot", "glass_pane"], t("facility_linker"), 1, "tools")


def main():
    console()
    breaker()
    generators()
    emergency()
    linker()
    print("power assets written")


if __name__ == "__main__":
    main()
