#!/usr/bin/env python3
"""Builds the textures, models and data for the emergency light and the Facility Linker.

    python3 tools/gen_power.py

Run it after gen_facility.py and gen_security.py (it reuses their palette and helpers). The emergency light is drawn
hanging from a ceiling like the lab lights. The console, breaker box and generators are in gen_computers.py.
Needs Pillow.
"""
from gen_facility import (DIRECTIONAL_DOWN, HAZARD, STEEL, STEEL_HI, TEAL_GLOW, Canvas, el, flat_item, item_model,
                          loot_self, mix, shapeless, states, t)
from gen_security import device_model, faces

LIVE = (92, 255, 138)
DEAD = (255, 70, 60)
OFF_LAMP = (60, 40, 40)
AMBER = (255, 176, 46)
OLIVE = (78, 92, 70)
OLIVE_HI = (110, 128, 98)
OLIVE_LO = (52, 62, 48)


def write(name, img):
    img.save(f"block/{name}")


def lamp(col):
    c = Canvas(seed=640)
    c.rect(0, 0, 16, 16, col)
    c.rect(0, 0, 16, 5, mix(col, (255, 255, 255), 0.35))
    return c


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
    emergency()
    linker()
    print("power assets written")


if __name__ == "__main__":
    main()
