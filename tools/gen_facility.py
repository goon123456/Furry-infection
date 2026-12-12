#!/usr/bin/env python3
"""Builds the assets and data for lab building blocks and research items.

    python3 tools/gen_facility.py

Writes, under src/main/resources/:
  assets/latexoutbreak/textures/{block,item,models/armor}/...   pixel-art textures, drawn here in code
  assets/latexoutbreak/{blockstates,models/block,models/item}/   JSON models
  data/latexoutbreak/{loot_table,recipe}/  and  data/minecraft/tags/  drops, recipes and tool tags

The style matches the lab equipment: white bevelled shells, graphite trim, teal light strips and hazard yellow.
Requires Pillow. Everything is seeded, so re-running gives identical files.
"""
import json
import math
import os
import random

from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "src", "main", "resources")
ASSETS = os.path.join(RES, "assets", "latexoutbreak")
DATA = os.path.join(RES, "data", "latexoutbreak")
MC_TAGS = os.path.join(RES, "data", "minecraft", "tags")
NS = "latexoutbreak"

STRAINS = ["dark", "white", "shark", "fox", "tiger", "dragon", "bat", "snake", "squid", "deer"]

# ---- palette ------------------------------------------------------------------------------------
WHITE = (232, 236, 241)
WHITE_HI = (248, 250, 252)
WHITE_LO = (196, 203, 212)
GROUT = (176, 184, 194)
STEEL = (96, 103, 114)
STEEL_HI = (128, 136, 148)
STEEL_LO = (62, 67, 76)
GRAPHITE = (52, 56, 64)
TEAL = (36, 166, 176)
TEAL_GLOW = (110, 250, 236)
HAZARD = (236, 188, 40)
BLACK = (28, 28, 32)
GOO = (26, 22, 34)
GOO_HI = (84, 64, 116)
RED = (214, 52, 52)
GREEN = (46, 170, 84)
YELLOW_SUIT = (232, 196, 46)
YELLOW_SUIT_LO = (190, 150, 30)
YELLOW_SUIT_HI = (250, 222, 100)
CLEAR = (0, 0, 0, 0)


def rgba(c, a=255):
    return c if len(c) == 4 else (c[0], c[1], c[2], a)


def shade(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


class Canvas:
    def __init__(self, w=16, h=16, fill=CLEAR, seed=1):
        self.img = Image.new("RGBA", (w, h), rgba(fill))
        self.w, self.h = w, h
        self.rng = random.Random(seed)

    def px(self, x, y, c, a=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.img.putpixel((x, y), rgba(c, a))

    def get(self, x, y):
        return self.img.getpixel((x, y))

    def rect(self, x, y, w, h, c, a=255):
        for j in range(y, y + h):
            for i in range(x, x + w):
                self.px(i, j, c, a)

    def noisy(self, x, y, w, h, c, amp=5):
        for j in range(y, y + h):
            for i in range(x, x + w):
                k = 1 + self.rng.uniform(-amp, amp) / 100
                self.px(i, j, shade(c, k))

    def bevel(self, x, y, w, h, hi, lo):
        for i in range(x, x + w):
            self.px(i, y, hi)
            self.px(i, y + h - 1, lo)
        for j in range(y, y + h):
            self.px(x, j, hi)
            self.px(x + w - 1, j, lo)

    def save(self, rel):
        path = os.path.join(ASSETS, "textures", rel + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.img.save(path)


# ---- block textures ------------------------------------------------------------------------------

def tiles(c=None):
    c = c or Canvas(seed=11)
    c.rect(0, 0, 16, 16, GROUT)
    for ty in (0, 8):
        for tx in (0, 8):
            c.noisy(tx, ty, 7, 7, WHITE, 3)
            for i in range(7):
                c.px(tx + i, ty, WHITE_HI)
                c.px(tx, ty + i, WHITE_HI)
                c.px(tx + i, ty + 6, WHITE_LO)
                c.px(tx + 6, ty + i, WHITE_LO)
    return c


def cracked_tiles():
    c = tiles(Canvas(seed=12))
    crack = [(2, 1), (3, 2), (3, 3), (4, 4), (5, 4), (6, 5), (7, 6), (8, 7), (9, 7), (9, 8), (10, 9), (11, 10),
             (11, 11), (12, 12), (13, 12), (4, 5), (3, 6), (3, 7), (10, 10), (9, 11), (9, 12), (8, 13)]
    for x, y in crack:
        c.px(x, y, (128, 134, 144))
    c.px(12, 3, WHITE_LO)
    c.px(2, 12, WHITE_LO)
    return c


def lab_floor():
    c = Canvas(seed=13)
    a, b = (206, 210, 216), (164, 170, 180)
    for ty in range(4):
        for tx in range(4):
            col = a if (tx + ty) % 2 == 0 else b
            c.noisy(tx * 4, ty * 4, 4, 4, col, 3)
            c.px(tx * 4, ty * 4, shade(col, 1.06))
            c.px(tx * 4 + 3, ty * 4 + 3, shade(col, 0.9))
    return c


def metal_panel(c=None):
    c = c or Canvas(seed=14)
    c.noisy(0, 0, 16, 16, STEEL, 4)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    for i in range(1, 15):
        c.px(i, 7, STEEL_LO)
        c.px(i, 8, STEEL_HI)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13), (2, 5), (13, 5), (2, 10), (13, 10)):
        c.px(x, y, (168, 176, 188))
        c.px(x + 1, y + 1, STEEL_LO)
    return c


def grate():
    c = Canvas(seed=15)
    for j in range(16):
        for i in range(16):
            if i in (0, 15) or j in (0, 15):
                c.px(i, j, STEEL)
            elif j % 3 == 1:
                c.px(i, j, STEEL_HI if i % 5 else STEEL)
            elif i in (5, 10):
                c.px(i, j, STEEL_LO)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    return c


def caution():
    c = Canvas(seed=16)
    for j in range(16):
        for i in range(16):
            c.px(i, j, HAZARD if ((i + j) // 4) % 2 == 0 else BLACK)
    c.bevel(0, 0, 16, 16, (90, 90, 96), (40, 40, 44))
    return c


def reinforced_glass():
    c = Canvas(seed=17)
    for i in range(16):
        for e in (0, 15):
            c.px(i, e, WHITE_LO)
            c.px(e, i, WHITE_LO)
    for i in range(1, 15):
        c.px(i, 1, WHITE)
        c.px(1, i, WHITE)
    for k in range(4):
        c.px(4 + k, 9 - k, (214, 240, 250), 160)
        c.px(5 + k, 9 - k, (214, 240, 250), 110)
    c.px(11, 4, (214, 240, 250), 140)
    c.px(12, 3, (214, 240, 250), 140)
    return c


def pane_top():
    c = Canvas(seed=18)
    c.rect(0, 0, 16, 16, WHITE_LO)
    c.rect(7, 0, 2, 16, WHITE)
    return c


def goo_over(base, seed):
    """Drapes goo over a base texture from the top, with drips running down."""
    c = base
    rng = random.Random(seed)
    edge = [rng.randint(5, 9) for _ in range(16)]
    for i in range(16):
        for j in range(edge[i]):
            c.px(i, j, GOO if (i * 7 + j * 3) % 11 else shade(GOO, 1.3))
    for i in rng.sample(range(16), 5):
        length = rng.randint(3, 7)
        for j in range(edge[i], min(16, edge[i] + length)):
            c.px(i, j, GOO)
        c.px(i, min(15, edge[i] + length), shade(GOO, 1.4))
    for _ in range(6):
        x, y = rng.randint(1, 14), rng.randint(1, 5)
        c.px(x, y, GOO_HI)
    c.px(3, 2, (150, 130, 190))
    c.px(10, 3, (150, 130, 190))
    return c


def light_panel(color, lit=True):
    c = Canvas(seed=19)
    c.rect(0, 0, 16, 16, STEEL)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    for j in range(2, 14):
        for i in range(2, 14):
            d = max(abs(i - 7.5), abs(j - 7.5)) / 6
            col = mix(WHITE_HI, color, 0.35 + d * 0.4) if lit else mix((120, 124, 132), (90, 94, 102), d)
            c.px(i, j, col)
    if lit:
        for i in range(3, 13, 3):
            c.rect(i, 2, 1, 12, mix(WHITE_HI, color, 0.55))
    return c


LIGHTS = {"white": (236, 244, 255), "cyan": (90, 230, 240), "red": (255, 70, 60), "amber": (255, 180, 50)}


def door_half(security, top):
    """One block's worth of a sliding door picture: left panel in columns 0-7, right panel in 8-15."""
    c = Canvas(seed=20 + security * 2 + top)
    body = GRAPHITE if security else WHITE
    hi = (80, 86, 96) if security else WHITE_HI
    lo = (36, 38, 44) if security else WHITE_LO
    c.noisy(0, 0, 16, 16, body, 3)
    for x0 in (0, 8):
        c.bevel(x0, 0, 8, 16, hi, lo)
    c.rect(7, 0, 2, 16, BLACK if security else GROUT)
    if top:
        if security:
            for x0 in (2, 10):
                c.rect(x0, 4, 4, 6, (60, 100, 120))
                c.px(x0, 4, (140, 190, 210))
            c.rect(1, 13, 14, 1, RED)
            c.rect(1, 12, 14, 1, shade(RED, 0.6))
        else:
            for x0 in (2, 9):
                c.rect(x0, 3, 5, 8, (150, 200, 220))
                c.rect(x0, 3, 5, 1, STEEL)
                c.rect(x0, 10, 5, 1, WHITE_HI)
                c.px(x0 + 1, 4, (220, 245, 255))
                c.px(x0 + 2, 5, (220, 245, 255))
            c.rect(1, 14, 14, 1, TEAL)
    else:
        if security:
            for j in range(10, 15):
                for i in range(1, 15):
                    if i in (7, 8):
                        continue
                    c.px(i, j, HAZARD if ((i + j) // 2) % 2 == 0 else BLACK)
            c.rect(4, 4, 1, 3, (150, 156, 166))
            c.rect(11, 4, 1, 3, (150, 156, 166))
        else:
            c.rect(1, 1, 14, 1, TEAL)
            c.rect(5, 5, 1, 4, STEEL_HI)
            c.rect(10, 5, 1, 4, STEEL_HI)
            c.rect(1, 13, 14, 2, WHITE_LO)
    return c


def door_frame():
    c = Canvas(seed=24)
    c.noisy(0, 0, 16, 16, STEEL, 3)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    c.rect(0, 6, 16, 1, HAZARD)
    c.rect(0, 9, 16, 1, HAZARD)
    return c


def sprayer():
    c = Canvas(seed=25)
    c.noisy(0, 0, 16, 16, WHITE, 3)
    c.bevel(0, 0, 16, 16, WHITE_HI, WHITE_LO)
    for i in range(2, 14):
        c.px(i, 7, TEAL)
    for x, y in ((4, 4), (8, 4), (12, 4), (6, 10), (10, 10)):
        c.px(x, y, STEEL_LO)
    return c


def nozzle():
    c = Canvas(seed=26)
    c.noisy(0, 0, 16, 16, STEEL, 3)
    for j in range(16):
        for i in range(16):
            if (i % 4 == 1) and (j % 4 == 1):
                c.px(i, j, BLACK)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    return c


def vent():
    c = Canvas(seed=27)
    for j in range(16):
        for i in range(16):
            if i < 2 or i > 13 or j < 2 or j > 13:
                c.px(i, j, STEEL)
            elif j % 3 == 2:
                c.px(i, j, STEEL_HI)
            elif j % 3 == 0:
                c.px(i, j, STEEL_LO)
    c.bevel(0, 0, 16, 16, STEEL_HI, STEEL_LO)
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        c.px(x, y, (170, 178, 190))
    return c


def desk_top():
    c = Canvas(seed=28)
    c.noisy(0, 0, 16, 16, WHITE, 2)
    c.bevel(0, 0, 16, 16, WHITE_HI, WHITE_LO)
    c.rect(0, 0, 16, 1, GRAPHITE)
    return c


def screen():
    c = Canvas(seed=29)
    c.rect(0, 0, 16, 16, GRAPHITE)
    c.rect(1, 1, 14, 10, (10, 30, 34))
    rng = random.Random(3)
    for row in range(2, 10, 2):
        n = rng.randint(4, 12)
        for i in range(2, 2 + n):
            c.px(i, row, (90, 230, 160) if rng.random() > 0.2 else (40, 120, 90))
    c.rect(10, 2, 4, 3, (30, 90, 100))
    c.px(12, 3, TEAL_GLOW)
    c.rect(1, 12, 14, 1, STEEL_LO)
    c.px(13, 13, (90, 230, 160))
    return c


def keyboard():
    c = Canvas(seed=30)
    c.rect(0, 0, 16, 16, GRAPHITE)
    for j in range(1, 16, 3):
        for i in range(1, 16, 2):
            c.px(i, j, (120, 126, 136))
            c.px(i, j + 1, (90, 96, 106))
    return c


def locker_front():
    c = Canvas(seed=31)
    base = (98, 120, 140)
    c.noisy(0, 0, 16, 16, base, 3)
    c.bevel(0, 0, 16, 16, shade(base, 1.25), shade(base, 0.7))
    for j in (2, 4, 6):
        c.rect(4, j, 8, 1, shade(base, 0.6))
    c.rect(12, 8, 1, 4, (190, 196, 206))
    c.px(12, 12, (120, 126, 136))
    c.rect(3, 11, 5, 3, WHITE)
    c.rect(4, 12, 3, 1, GRAPHITE)
    return c


def locker_side():
    c = Canvas(seed=32)
    base = (98, 120, 140)
    c.noisy(0, 0, 16, 16, base, 3)
    c.bevel(0, 0, 16, 16, shade(base, 1.2), shade(base, 0.72))
    return c


def shelf_items():
    c = Canvas(seed=33)
    cols = [(180, 60, 60), (60, 110, 180), (70, 150, 90), (220, 180, 60), (120, 80, 160), (230, 230, 236)]
    for k in range(8):
        col = cols[k % len(cols)]
        c.rect(k * 2, 0, 2, 8, col)
        c.px(k * 2, 0, shade(col, 1.2))
        c.rect(k * 2, 3, 2, 1, WHITE_HI)
    for i in range(16):
        for j in range(8, 16):
            c.px(i, j, (200, 236, 248) if (i // 2) % 2 == 0 else (150, 220, 160))
    for i in range(0, 16, 4):
        c.rect(i, 8, 3, 2, STEEL)
    return c


def hazard_sign():
    """A yellow warning triangle with a goo drop in it."""
    c = Canvas(seed=34)
    c.rect(0, 0, 16, 16, (60, 62, 68))
    c.rect(1, 2, 14, 12, (238, 238, 240))
    c.bevel(1, 2, 14, 12, WHITE_HI, WHITE_LO)
    rows = [  # half-widths of the triangle per row, from the apex down
        (3, 1), (4, 2), (5, 2), (6, 3), (7, 3), (8, 4), (9, 4), (10, 5), (11, 5), (12, 6), (13, 6)]
    for j, w in rows:
        for k in range(w):
            left, right = 7 - k, 8 + k
            edge = k == w - 1 or j == 13
            c.px(left, j, BLACK if edge else HAZARD)
            c.px(right, j, BLACK if edge else HAZARD)
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8), (6, 9), (7, 9), (8, 9), (9, 9), (6, 10), (7, 10), (8, 10), (9, 10), (7, 11), (8, 11)):
        c.px(x, y, GOO)
    c.px(7, 9, GOO_HI)
    return c


def exit_sign():
    c = Canvas(seed=35)
    c.rect(0, 0, 16, 16, (30, 140, 70))
    c.bevel(0, 0, 16, 16, (90, 210, 130), (20, 90, 46))
    font = {
        "E": ["111", "100", "110", "100", "111"],
        "X": ["101", "101", "010", "101", "101"],
        "I": ["1", "1", "1", "1", "1"],
        "T": ["111", "010", "010", "010", "010"],
    }
    x = 2
    for ch in "EXIT":
        g = font[ch]
        for j, row in enumerate(g):
            for i, b in enumerate(row):
                if b == "1":
                    c.px(x + i, 3 + j, WHITE_HI)
        x += len(g[0]) + 1
    for i in range(4, 12):
        c.px(i, 11, WHITE_HI)
    for k in range(3):
        c.px(11 - k, 11 - k, WHITE_HI)
        c.px(11 - k, 11 + k, WHITE_HI)
    return c


def research_top():
    c = Canvas(seed=36)
    c.noisy(0, 0, 16, 16, WHITE, 2)
    c.bevel(0, 0, 16, 16, WHITE_HI, WHITE_LO)
    c.rect(9, 3, 5, 6, (246, 242, 226))
    c.rect(11, 3, 1, 6, WHITE_LO)
    for j in (4, 6, 8):
        c.rect(9, j, 2, 1, (120, 130, 150))
        c.rect(12, j, 2, 1, (120, 130, 150))
    c.rect(2, 11, 12, 1, TEAL)
    return c


def research_side():
    c = Canvas(seed=37)
    c.noisy(0, 0, 16, 16, WHITE, 2)
    c.bevel(0, 0, 16, 16, WHITE_HI, WHITE_LO)
    c.rect(1, 6, 14, 1, WHITE_LO)
    c.rect(7, 3, 2, 1, STEEL)
    c.rect(7, 10, 2, 1, STEEL)
    c.rect(1, 1, 14, 1, TEAL)
    return c


# ---- item textures -------------------------------------------------------------------------------

def keycard(stripe=(62, 196, 109)):
    """A keycard; the stripe shows its clearance (green, amber or red)."""
    c = Canvas(seed=40)
    c.rect(2, 4, 12, 8, WHITE)
    c.bevel(2, 4, 12, 8, WHITE_HI, WHITE_LO)
    c.rect(2, 6, 12, 2, stripe)
    c.rect(2, 6, 12, 1, mix(stripe, (255, 255, 255), 0.35))
    c.rect(4, 9, 3, 2, HAZARD)
    c.px(4, 9, (250, 220, 120))
    c.rect(9, 9, 4, 1, STEEL)
    c.rect(9, 10, 3, 1, WHITE_LO)
    c.px(13, 5, RED)
    return c


def cure_bottle():
    c = Canvas(seed=41)
    outline = (70, 80, 96)
    glass = (210, 236, 248)
    # round flask with a long neck
    for j in range(16):
        for i in range(16):
            dx, dy = i - 7.5, j - 10.5
            if dx * dx + dy * dy <= 20:
                c.px(i, j, glass, 110)
    for i in range(6, 10):
        for j in range(3, 7):
            c.px(i, j, glass, 110)
    for j in range(16):
        for i in range(16):
            if c.get(i, j)[3] == 0:
                for nx, ny in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)):
                    if 0 <= nx < 16 and 0 <= ny < 16 and c.get(nx, ny)[3] == 110:
                        c.px(i, j, outline)
                        break
    c.rect(6, 1, 4, 2, (150, 104, 64))
    c.px(6, 1, (180, 130, 84))
    c.px(5, 9, (255, 255, 255))
    c.px(5, 10, (255, 255, 255))
    return c


def cure_liquid():
    c = Canvas(seed=42)
    for j in range(16):
        for i in range(16):
            dx, dy = i - 7.5, j - 10.5
            if dx * dx + dy * dy <= 14 and j >= 9:
                k = 1.0 - (j - 9) * 0.04
                c.px(i, j, shade((240, 240, 240), k))
    for i in range(6, 10):
        c.px(i, 9, (255, 255, 255))
    c.rect(7, 11, 2, 1, (255, 255, 255))
    c.rect(7, 10, 1, 3, (255, 255, 255))
    return c


def immunity_serum():
    c = Canvas(seed=43)
    glass = (210, 236, 248)
    liquid = (130, 220, 250)
    c.rect(6, 3, 4, 11, glass)
    c.rect(6, 6, 4, 8, liquid)
    c.rect(6, 6, 1, 8, shade(liquid, 1.15))
    c.rect(9, 6, 1, 8, shade(liquid, 0.8))
    c.rect(5, 2, 6, 2, (230, 190, 70))
    c.rect(6, 1, 4, 1, (250, 220, 110))
    c.rect(6, 14, 4, 1, (90, 100, 116))
    for j in range(3, 14):
        c.px(5, j, (90, 100, 116))
        c.px(10, j, (90, 100, 116))
    c.px(7, 8, WHITE_HI)
    c.px(8, 8, WHITE_HI)
    c.px(7, 9, WHITE_HI)
    c.px(8, 9, WHITE_HI)
    c.px(7, 10, WHITE_HI)
    return c


def fabric():
    c = Canvas(seed=44)
    for j in range(4, 13):
        for i in range(2, 14):
            if i - 2 + j - 4 < 19 and (j < 11 or i > 3):
                c.px(i, j, YELLOW_SUIT if (i + j) % 5 else YELLOW_SUIT_HI)
    for i in range(2, 14):
        c.px(i, 8, YELLOW_SUIT_LO)
        c.px(i, 4, YELLOW_SUIT_HI)
    for i in range(3, 13, 2):
        c.px(i, 6, YELLOW_SUIT_LO)
    c.rect(2, 12, 12, 1, YELLOW_SUIT_LO)
    return c


def hazmat_icon(piece):
    c = Canvas(seed=45)
    Y, L, H = YELLOW_SUIT, YELLOW_SUIT_LO, YELLOW_SUIT_HI
    if piece == "helmet":
        c.rect(3, 2, 10, 10, Y)
        c.rect(3, 2, 10, 1, H)
        c.rect(4, 5, 8, 4, (40, 60, 70))
        c.rect(5, 5, 2, 1, (120, 180, 200))
        c.rect(3, 11, 10, 2, L)
        c.rect(6, 10, 4, 2, GRAPHITE)
    elif piece == "chestplate":
        c.rect(3, 2, 10, 12, Y)
        c.rect(1, 3, 2, 7, Y)
        c.rect(13, 3, 2, 7, Y)
        c.rect(1, 10, 2, 2, GRAPHITE)
        c.rect(13, 10, 2, 2, GRAPHITE)
        c.rect(7, 2, 2, 12, L)
        c.rect(7, 3, 1, 10, (200, 200, 206))
        c.rect(3, 2, 10, 1, H)
        c.rect(4, 5, 2, 2, (40, 40, 44))
        c.px(4, 5, HAZARD)
    elif piece == "leggings":
        c.rect(3, 2, 10, 3, Y)
        c.rect(3, 5, 4, 9, Y)
        c.rect(9, 5, 4, 9, Y)
        c.rect(3, 2, 10, 1, GRAPHITE)
        c.rect(3, 8, 4, 1, L)
        c.rect(9, 8, 4, 1, L)
    else:
        c.rect(2, 7, 5, 6, GRAPHITE)
        c.rect(9, 7, 5, 6, GRAPHITE)
        c.rect(2, 11, 6, 2, BLACK)
        c.rect(9, 11, 6, 2, BLACK)
        c.rect(2, 7, 5, 1, Y)
        c.rect(9, 7, 5, 1, Y)
    return c


def door_icon(security):
    c = Canvas(seed=46 + security)
    body = GRAPHITE if security else WHITE
    c.rect(3, 0, 10, 16, STEEL)
    c.rect(4, 1, 8, 15, body)
    c.rect(7, 1, 2, 15, BLACK if security else GROUT)
    if security:
        for j in range(11, 15):
            for i in range(4, 12):
                if i not in (7, 8):
                    c.px(i, j, HAZARD if ((i + j) // 2) % 2 == 0 else BLACK)
        c.rect(4, 7, 8, 1, RED)
    else:
        c.rect(5, 3, 2, 4, (150, 200, 220))
        c.rect(9, 3, 2, 4, (150, 200, 220))
        c.rect(4, 8, 8, 1, TEAL)
    return c


def hazmat_suit():
    """Paints the Hazmat Suit's 128x64 texture for its 3D model (client/model/HazmatSuitModel.java).

    Every box below matches one addBox there: (u, v, width, height, depth). Each box unwraps the vanilla way into
    top, bottom, right, front, left and back faces.
    """
    Y, L, H = YELLOW_SUIT, YELLOW_SUIT_LO, YELLOW_SUIT_HI
    RUBBER = (34, 36, 40)
    RUBBER_HI = (70, 74, 82)
    GLOVE = (44, 78, 54)
    GLOVE_HI = (76, 118, 84)
    GLASS = (34, 70, 84)
    GLASS_HI = (150, 220, 236)
    REFLECT = (200, 204, 210)
    TANK = (92, 128, 160)
    c = Canvas(128, 64, seed=50)

    def faces(u, v, w, h, d):
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}

    def fill(box, base, amp=4, shade_sides=True):
        f = faces(*box)
        for name, (x, y, w, h) in f.items():
            k = {"top": 1.08, "bottom": 0.8}.get(name, 1.0)
            c.noisy(x, y, w, h, shade(base, k), amp)
            if shade_sides and name not in ("top", "bottom") and h > 2:
                c.rect(x, y, w, 1, shade(base, 1.15))
                c.rect(x, y + h - 1, w, 1, shade(base, 0.82))
        return f

    def band(f, y, color, hi=None, names=("right", "front", "left", "back")):
        for n in names:
            x, y0, w, h = f[n]
            if 0 <= y < h:
                c.rect(x, y0 + y, w, 1, color)
                if hi and y + 1 < h:
                    c.rect(x, y0 + y + 1, w, 1, hi)

    # ---- hood ----
    hood = fill((0, 0, 8, 8, 8), Y)
    x, y, w, h = hood["front"]
    c.rect(x, y + 1, w, 5, GRAPHITE)             # visor gasket, mostly behind the visor box
    c.rect(x + 2, y + 6, 4, 2, RUBBER)            # filter mount
    for n in ("right", "left"):
        x, y, w, h = hood[n]
        c.rect(x + 3, y, 1, h, L)                 # seams
        c.rect(x + 1, y + 2, 3, 3, RUBBER)        # ear-side air port
        c.px(x + 2, y + 3, RUBBER_HI)
    x, y, w, h = hood["back"]
    c.rect(x + 3, y, 2, h, L)
    # hazard triangle (black outline, goo drop inside) on the back of the hood
    for dx, dy in ((3, 1), (4, 1), (2, 2), (5, 2), (2, 3), (5, 3), (1, 4), (6, 4)):
        c.px(x + dx, y + dy, BLACK)
    c.rect(x + 1, y + 5, 6, 1, BLACK)
    c.rect(x + 3, y + 2, 2, 3, HAZARD)
    c.rect(x + 2, y + 4, 4, 1, HAZARD)
    c.px(x + 3, y + 3, GOO)
    c.rect(x + 3, y + 4, 2, 1, GOO)
    x, y, w, h = hood["top"]
    c.rect(x + 1, y + 1, 6, 6, L)
    c.rect(x + 2, y + 2, 4, 4, Y)
    # visor and its side panes: dark glass with a sweep of reflection
    for box in ((32, 0, 6, 4, 1), (48, 0, 2, 4, 1)):
        f = fill(box, GRAPHITE, 3, False)
        x, y, w, h = f["front"]
        c.rect(x, y, w, h, GLASS)
        for k in range(min(w, h)):
            c.px(x + k, y + k, GLASS_HI)
            if k + 1 < w:
                c.px(x + k + 1, y + k, mix(GLASS, GLASS_HI, 0.5))
        c.px(x + w - 1, y + h - 1, mix(GLASS, (0, 0, 0), 0.4))
    # breathing filter
    f = fill((32, 8, 4, 3, 2), GRAPHITE)
    x, y, w, h = f["front"]
    for j in range(h):
        c.rect(x, y + j, w, 1, RUBBER if j % 2 else GRAPHITE)
    f = fill((48, 8, 3, 2, 1), (150, 156, 166), 3, False)
    x, y, w, h = f["front"]
    c.px(x + 1, y, (60, 64, 72))
    c.px(x, y + 1, (60, 64, 72))
    c.px(x + 2, y + 1, (60, 64, 72))
    f = fill((96, 0, 6, 1, 6), GRAPHITE, 3, False)
    x, y, w, h = f["top"]
    for j in range(1, h - 1):
        c.rect(x + 1, y + j, w - 2, 1, RUBBER if j % 2 else RUBBER_HI)

    # ---- suit top ----
    jacket = fill((0, 16, 8, 12, 4), Y)
    band(jacket, 7, REFLECT, (240, 242, 246))
    x, y, w, h = jacket["front"]
    c.rect(x + 3, y + 1, 2, h - 1, L)             # zip flap
    for j in range(1, h, 2):
        c.px(x + 4, y + j, (200, 200, 206))
    c.rect(x + 1, y, 1, h, GRAPHITE)              # harness straps
    c.rect(x + 6, y, 1, h, GRAPHITE)
    c.rect(x + 1, y + 10, 6, 1, GRAPHITE)         # waist strap
    c.px(x + 4, y + 10, (190, 194, 200))          # buckle
    c.rect(x + 5, y + 2, 1, 2, TEAL)              # lab badge
    c.px(x + 5, y + 2, TEAL_GLOW)
    x, y, w, h = jacket["back"]
    c.rect(x + 1, y, 1, h, GRAPHITE)
    c.rect(x + 6, y, 1, h, GRAPHITE)
    c.rect(x + 1, y + 2, 6, 1, GRAPHITE)
    c.rect(x + 1, y + 10, 6, 1, GRAPHITE)
    for n in ("right", "left"):
        x, y, w, h = jacket[n]
        c.rect(x + 2, y, 1, h, L)
    fill((24, 16, 8, 2, 4), RUBBER, 3, False)
    band(faces(24, 16, 8, 2, 4), 0, RUBBER_HI)
    # twin air tanks: rounded with a shine down the middle and a hazard band near the top
    f = fill((64, 0, 3, 9, 3), TANK, 3, False)
    for n in ("right", "front", "left", "back"):
        x, y, w, h = f[n]
        c.rect(x, y, 1, h, shade(TANK, 0.78))
        c.rect(x + w - 1, y, 1, h, shade(TANK, 0.85))
        c.rect(x + 1, y, 1, h, shade(TANK, 1.25))
        c.rect(x, y + 1, w, 1, HAZARD)
        c.rect(x, y + 2, w, 1, BLACK)
        c.rect(x, y + h - 1, w, 1, shade(TANK, 0.6))
    c.px(65, 4, (230, 240, 250))
    f = fill((64, 12, 2, 2, 2), (170, 176, 186), 3, False)
    c.rect(*f["top"][:2], 2, 2, RED)
    # hoses: ribbed black rubber
    for box in ((80, 0, 1, 1, 5), (80, 8, 3, 1, 1)):
        f = fill(box, RUBBER, 2, False)
        for n, (x, y, w, h) in f.items():
            for i in range(w):
                for j in range(h):
                    if (i + j) % 2:
                        c.px(x + i, y + j, RUBBER_HI)
    sleeve = fill((0, 32, 4, 12, 4), Y)
    band(sleeve, 3, REFLECT, (240, 242, 246))
    x, y, w, h = sleeve["right"]
    c.rect(x + 2, y, 1, h, L)
    fill((32, 32, 4, 1, 4), GRAPHITE, 3, False)
    glove = fill((16, 32, 4, 4, 4), GLOVE, 5)
    band(glove, 0, GLOVE_HI)
    for n in ("front", "back"):
        x, y, w, h = glove[n]
        c.rect(x, y + 2, w, 1, shade(GLOVE, 0.75))   # finger creases

    # ---- trousers ----
    belt = fill((48, 32, 8, 3, 4), GRAPHITE, 3)
    band(belt, 1, RUBBER)
    x, y, w, h = belt["front"]
    c.rect(x + 3, y, 2, 3, (190, 194, 200))
    c.px(x + 3, y + 1, GRAPHITE)
    legs = fill((0, 48, 4, 12, 4), Y)
    band(legs, 8, REFLECT, (240, 242, 246))
    band(legs, 0, L)
    for n in ("right", "left"):
        x, y, w, h = legs[n]
        c.rect(x + 2, y, 1, h, L)
    knee = fill((16, 48, 4, 3, 1), GRAPHITE, 3)
    x, y, w, h = knee["front"]
    c.rect(x + 1, y + 1, 2, 1, RUBBER_HI)

    # ---- boots ----
    boot = fill((32, 48, 4, 5, 4), RUBBER, 4)
    band(boot, 0, Y)
    band(boot, 1, RUBBER_HI)
    band(boot, 4, (20, 20, 24))
    fill((72, 48, 4, 2, 1), RUBBER, 3, False)
    c.rect(73, 49, 4, 1, (130, 136, 146))
    sole = fill((48, 48, 5, 1, 5), (22, 22, 26), 3, False)
    x, y, w, h = sole["bottom"]
    for j in range(h):
        if j % 2 == 0:
            c.rect(x, y + j, w, 1, (48, 48, 54))
    c.save("models/armor/hazmat_suit")
    for old in ("hazmat_layer_1", "hazmat_layer_2"):
        path = os.path.join(ASSETS, "textures", "models", "armor", old + ".png")
        if os.path.exists(path):
            os.remove(path)


# ---- JSON helpers ----------------------------------------------------------------------------------

def write_json(rel, data, root=ASSETS):
    path = os.path.join(root, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def t(name):
    return f"{NS}:{name}"


def model(name, data):
    write_json(f"models/block/{name}.json", data)


def item_model(name, data):
    write_json(f"models/item/{name}.json", data)


def block_item(name, parent=None):
    item_model(name, {"parent": parent or t(f"block/{name}")})


def flat_item(name, *layers):
    item_model(name, {"parent": "minecraft:item/generated",
                      "textures": {f"layer{i}": t(f"item/{l}") for i, l in enumerate(layers)}})


def states(name, variants):
    write_json(f"blockstates/{name}.json", {"variants": variants})


def el(frm, to, faces, rotation=None):
    e = {"from": frm, "to": to, "faces": faces}
    if rotation:
        e["rotation"] = rotation
    return e


def all_faces(tex, uv=None, tint=None, cull=False):
    out = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        d = {"texture": tex}
        if uv:
            d["uv"] = uv
        out[f] = d
    return out


HORIZONTAL = {"north": 0, "east": 90, "south": 180, "west": 270}
# models drawn facing down (hung from a ceiling)
DIRECTIONAL_DOWN = {"down": {}, "up": {"x": 180}, "north": {"x": 270}, "south": {"x": 90},
                    "west": {"x": 90, "y": 90}, "east": {"x": 90, "y": 270}}


def horizontal_states(name, model_name=None, extra=""):
    m = t(f"block/{model_name or name}")
    states(name, {f"facing={d}{extra}": ({"model": m, "y": r} if r else {"model": m}) for d, r in HORIZONTAL.items()})


# ---- data helpers -----------------------------------------------------------------------------------

def loot_self(name, condition=None):
    entry = {"type": "minecraft:item", "name": t(name)}
    pool = {"rolls": 1, "entries": [entry], "conditions": [{"condition": "minecraft:survives_explosion"}]}
    if condition:
        pool["conditions"].append(condition)
    write_json(f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [pool]}, DATA)


def loot_slab(name):
    entry = {"type": "minecraft:item", "name": t(name), "functions": [
        {"function": "minecraft:set_count", "count": 2, "add": False,
         "conditions": [{"condition": "minecraft:block_state_property", "block": t(name), "properties": {"type": "double"}}]},
        {"function": "minecraft:explosion_decay"}]}
    write_json(f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [entry]}]}, DATA)


def recipe(name, data):
    write_json(f"recipe/{name}.json", data, DATA)


def ing(x):
    if x.startswith("#"):
        return {"tag": x[1:]}
    return {"item": x if ":" in x else f"minecraft:{x}"}


def shaped(name, pattern, key, result, count=1, category="building"):
    recipe(name, {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern,
                  "key": {k: ing(v) for k, v in key.items()}, "result": {"id": result, "count": count}})


def shapeless(name, items, result, count=1, category="misc", result_components=None):
    res = {"id": result, "count": count}
    if result_components:
        res["components"] = result_components
    recipe(name, {"type": "minecraft:crafting_shapeless", "category": category,
                  "ingredients": [i if isinstance(i, dict) else ing(i) for i in items], "result": res})


# ---- blocks ------------------------------------------------------------------------------------------

def cube_blocks():
    simple = {
        "lab_tiles": tiles, "cracked_lab_tiles": cracked_tiles, "lab_floor": lab_floor, "metal_panel": metal_panel,
        "caution_block": caution,
    }
    for name, fn in simple.items():
        fn().save(f"block/{name}")
        model(name, {"parent": "minecraft:block/cube_all", "textures": {"all": t(f"block/{name}")}})
        states(name, {"": {"model": t(f"block/{name}")}})
        block_item(name)
        loot_self(name)

    goo_over(tiles(Canvas(seed=60)), 61).save("block/goo_covered_tiles")
    goo_over(metal_panel(Canvas(seed=62)), 63).save("block/goo_covered_panel")
    for name in ("goo_covered_tiles", "goo_covered_panel"):
        side = t(f"block/{name}")
        top = t("block/goo_top")
        model(name, {"parent": "minecraft:block/cube_bottom_top",
                     "textures": {"side": side, "top": top, "bottom": t("block/" + ("lab_tiles" if "tiles" in name else "metal_panel"))}})
        states(name, {"": {"model": t(f"block/{name}")}})
        block_item(name)
        loot_self(name)
    g = Canvas(seed=64)
    g.noisy(0, 0, 16, 16, GOO, 18)
    for x, y in ((3, 4), (10, 2), (12, 11), (5, 12)):
        g.px(x, y, GOO_HI)
        g.px(x + 1, y, (150, 130, 190))
    g.save("block/goo_top")

    # cutout cubes
    grate().save("block/metal_grate")
    reinforced_glass().save("block/reinforced_glass")
    vent().save("block/vent")
    for name in ("metal_grate", "reinforced_glass", "vent"):
        model(name, {"parent": "minecraft:block/cube_all", "render_type": "minecraft:cutout",
                     "textures": {"all": t(f"block/{name}")}})
        states(name, {"": {"model": t(f"block/{name}")}})
        block_item(name)
        loot_self(name)

    # stairs and slabs
    for base, prefix in (("lab_tiles", "lab_tile"), ("metal_panel", "metal_panel"), ("lab_floor", "lab_floor")):
        tex = t(f"block/{base}")
        slab = f"{prefix}_slab"
        model(slab, {"parent": "minecraft:block/slab", "textures": {"bottom": tex, "top": tex, "side": tex}})
        model(slab + "_top", {"parent": "minecraft:block/slab_top", "textures": {"bottom": tex, "top": tex, "side": tex}})
        states(slab, {"type=bottom": {"model": t(f"block/{slab}")}, "type=top": {"model": t(f"block/{slab}_top")},
                      "type=double": {"model": t(f"block/{base}")}})
        block_item(slab)
        loot_slab(slab)
        shaped(slab, ["###"], {"#": t(base)}, t(slab), 6)
        if prefix == "lab_floor":
            continue
        st = f"{prefix}_stairs"
        for kind, parent in (("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")):
            model(st + kind, {"parent": f"minecraft:block/{parent}", "textures": {"bottom": tex, "top": tex, "side": tex}})
        write_stairs_states(st)
        block_item(st)
        loot_self(st)
        shaped(st, ["#  ", "## ", "###"], {"#": t(base)}, t(st), 4)

    # glass pane: vanilla templates
    pane_top().save("block/reinforced_glass_pane_top")
    pane = "reinforced_glass_pane"
    ptex = {"pane": t("block/reinforced_glass"), "edge": t("block/reinforced_glass_pane_top")}
    for part, parent in (("post", "template_glass_pane_post"), ("side", "template_glass_pane_side"),
                         ("side_alt", "template_glass_pane_side_alt"), ("noside", "template_glass_pane_noside"),
                         ("noside_alt", "template_glass_pane_noside_alt")):
        model(f"{pane}_{part}", {"parent": f"minecraft:block/{parent}", "render_type": "minecraft:cutout", "textures": ptex})
    write_json(f"blockstates/{pane}.json", {"multipart": [
        {"apply": {"model": t(f"block/{pane}_post")}},
        {"when": {"north": "true"}, "apply": {"model": t(f"block/{pane}_side")}},
        {"when": {"east": "true"}, "apply": {"model": t(f"block/{pane}_side"), "y": 90}},
        {"when": {"south": "true"}, "apply": {"model": t(f"block/{pane}_side_alt")}},
        {"when": {"west": "true"}, "apply": {"model": t(f"block/{pane}_side_alt"), "y": 90}},
        {"when": {"north": "false"}, "apply": {"model": t(f"block/{pane}_noside")}},
        {"when": {"east": "false"}, "apply": {"model": t(f"block/{pane}_noside_alt")}},
        {"when": {"south": "false"}, "apply": {"model": t(f"block/{pane}_noside_alt"), "y": 90}},
        {"when": {"west": "false"}, "apply": {"model": t(f"block/{pane}_noside"), "y": 270}},
    ]})
    item_model(pane, {"parent": "minecraft:item/generated", "textures": {"layer0": t("block/reinforced_glass")}})
    loot_self(pane)


def write_stairs_states(st):
    m = lambda k: t(f"block/{st}{k}")
    variants = {}
    yrot = {"east": 0, "south": 90, "west": 180, "north": 270}
    for facing, y in yrot.items():
        for half in ("bottom", "top"):
            for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                kind = "" if shape == "straight" else ("_inner" if "inner" in shape else "_outer")
                r = y
                if half == "bottom" and shape.endswith("left"):
                    r = (y + 270) % 360
                if half == "top" and shape.endswith("right"):
                    r = (y + 90) % 360
                v = {"model": m(kind)}
                if half == "top":
                    v["x"] = 180
                if r:
                    v["y"] = r
                if half == "top" or r:
                    v["uvlock"] = True
                variants[f"facing={facing},half={half},shape={shape}"] = v
    states(st, variants)


def lights():
    frame = t("block/lab_steel")
    off = light_panel((120, 124, 132), lit=False)
    off.save("block/lab_light_off")
    for color, rgb in LIGHTS.items():
        name = f"lab_light_{color}"
        light_panel(rgb).save(f"block/{name}")
        for lit, tex in (("", t(f"block/{name}")), ("_off", t("block/lab_light_off"))):
            model(name + lit, {
                "parent": "minecraft:block/block",
                "textures": {"particle": tex, "frame": frame, "panel": tex},
                "elements": [
                    el([2, 14, 2], [14, 16, 14], {
                        "down": {"texture": "#panel", "uv": [2, 2, 14, 14]},
                        "up": {"texture": "#frame", "cullface": "up"},
                        "north": {"texture": "#frame", "uv": [2, 0, 14, 2]},
                        "south": {"texture": "#frame", "uv": [2, 0, 14, 2]},
                        "east": {"texture": "#frame", "uv": [2, 0, 14, 2]},
                        "west": {"texture": "#frame", "uv": [2, 0, 14, 2]},
                    })],
            })
        variants = {}
        for facing, rot in DIRECTIONAL_DOWN.items():
            for lit in ("true", "false"):
                v = {"model": t(f"block/{name}" + ("" if lit == "true" else "_off"))}
                v.update(rot)
                variants[f"facing={facing},lit={lit}"] = v
        states(name, variants)
        item_model(name, {"parent": "minecraft:item/generated", "textures": {"layer0": t(f"block/{name}")}})
        loot_self(name)
        dye = {"white": "white_dye", "cyan": "cyan_dye", "red": "red_dye", "amber": "orange_dye"}[color]
        shapeless(name, ["iron_nugget", "glowstone_dust", "glass_pane", dye], t(name), 2, "building")


def doors():
    door_frame().save("block/door_frame")
    for security in (0, 1):
        name = "security_door" if security else "lab_door"
        door_half(security, 0).save(f"block/{name}_bottom")
        door_half(security, 1).save(f"block/{name}_top")
        door_icon(security).save(f"item/{name}")
        edge = t("block/door_frame")
        for side, x0, x1, u0, u1 in (("left", 0, 8, 0, 8), ("right", 8, 16, 8, 16)):
            faces_lo = {
                "north": {"texture": "#bottom", "uv": [u0, 0, u1, 16]},
                "south": {"texture": "#bottom", "uv": [u1, 0, u0, 16]},
                "east": {"texture": "#edge", "uv": [7, 0, 9, 16]},
                "west": {"texture": "#edge", "uv": [7, 0, 9, 16]},
                "down": {"texture": "#edge", "uv": [u0, 7, u1, 9]},
            }
            faces_hi = {
                "north": {"texture": "#top", "uv": [u0, 1, u1, 16]},
                "south": {"texture": "#top", "uv": [u1, 1, u0, 16]},
                "east": {"texture": "#edge", "uv": [7, 1, 9, 16]},
                "west": {"texture": "#edge", "uv": [7, 1, 9, 16]},
                "up": {"texture": "#edge", "uv": [u0, 7, u1, 9]},
            }
            model(f"{name}_panel_{side}", {
                "textures": {"bottom": t(f"block/{name}_bottom"), "top": t(f"block/{name}_top"), "edge": edge,
                             "particle": t(f"block/{name}_bottom")},
                "elements": [el([x0, 0, 7], [x1, 16, 9], faces_lo), el([x0, 16, 7], [x1, 31, 9], faces_hi)],
            })
        jamb = {f: {"texture": "#frame"} for f in ("north", "south", "east", "west", "up", "down")}
        model(f"{name}_frame_lower", {
            "parent": "minecraft:block/block",
            "textures": {"frame": edge, "particle": t(f"block/{name}_bottom")},
            "elements": [el([0, 0, 6], [1, 16, 10], jamb), el([15, 0, 6], [16, 16, 10], jamb)],
        })
        model(f"{name}_frame_upper", {
            "parent": "minecraft:block/block",
            "textures": {"frame": edge, "particle": t(f"block/{name}_top")},
            "elements": [el([0, 0, 6], [1, 15, 10], jamb), el([15, 0, 6], [16, 15, 10], jamb), el([0, 15, 6], [16, 16, 10], jamb)],
        })
        variants = {}
        for facing, y in HORIZONTAL.items():
            for half in ("lower", "upper"):
                for open_ in ("true", "false"):
                    for powered in ("true", "false"):
                        v = {"model": t(f"block/{name}_frame_{half}")}
                        if y % 180:
                            v["y"] = 90
                        variants[f"facing={facing},half={half},open={open_},powered={powered}"] = v
        states(name, variants)
        flat_item(name, name)
        loot_self(name, {"condition": "minecraft:block_state_property", "block": t(name), "properties": {"half": "lower"}})
    shaped("lab_door", ["II", "IG", "II"], {"I": "iron_ingot", "G": "glass_pane"}, t("lab_door"), 2, "redstone")
    shapeless("security_door", [t("lab_door"), "redstone", "iron_ingot"], t("security_door"), 1, "redstone")
    keycard().save("item/keycard")
    flat_item("keycard", "keycard")
    shapeless("keycard", ["paper", "gold_nugget", "redstone"], t("keycard"), 1, "redstone")


def sprayer_and_vent():
    sprayer().save("block/decon_sprayer")
    nozzle().save("block/decon_nozzle")
    s, n = "#shell", "#nozzle"
    model("decon_sprayer", {
        "parent": "minecraft:block/block",
        "textures": {"shell": t("block/decon_sprayer"), "nozzle": t("block/decon_nozzle"), "trim": t("block/lab_steel"),
                     "particle": t("block/decon_sprayer")},
        "elements": [
            el([3, 14, 3], [13, 16, 13], {f: {"texture": s if f != "down" else "#trim"} for f in ("north", "south", "east", "west", "up", "down")}),
            el([5, 12, 5], [11, 14, 11], {f: {"texture": "#trim"} for f in ("north", "south", "east", "west")} | {"down": {"texture": n}}),
            el([4, 11, 4], [12, 12, 12], {f: {"texture": n} for f in ("north", "south", "east", "west", "down", "up")}),
        ],
    })
    variants = {}
    for facing, rot in DIRECTIONAL_DOWN.items():
        for powered in ("true", "false"):
            v = {"model": t("block/decon_sprayer")}
            v.update(rot)
            variants[f"facing={facing},powered={powered}"] = v
    states("decon_sprayer", variants)
    block_item("decon_sprayer")
    loot_self("decon_sprayer")
    shapeless("decon_sprayer", ["dispenser", "iron_ingot", "water_bucket"], t("decon_sprayer"), 1, "redstone")
    shaped("vent", ["IBI", "B B", "IBI"], {"I": "iron_ingot", "B": "iron_bars"}, t("vent"), 4)


def furniture():
    # desk
    desk_top().save("block/desk_top")
    model("lab_desk", {
        "parent": "minecraft:block/block",
        "textures": {"top": t("block/desk_top"), "shell": t("block/lab_white"), "trim": t("block/lab_steel"),
                     "particle": t("block/lab_white")},
        "elements": [
            el([0, 13, 0], [16, 16, 16], {"up": {"texture": "#top"}, "down": {"texture": "#shell"},
                                          "north": {"texture": "#trim", "uv": [0, 0, 16, 3]}, "south": {"texture": "#trim", "uv": [0, 0, 16, 3]},
                                          "east": {"texture": "#trim", "uv": [0, 0, 16, 3]}, "west": {"texture": "#trim", "uv": [0, 0, 16, 3]}}),
            el([0, 0, 1], [2, 13, 15], all_faces("#shell")),
            el([14, 0, 1], [16, 13, 15], all_faces("#shell")),
            el([2, 4, 14], [14, 13, 15], all_faces("#trim")),
            el([9, 7, 1], [14, 12, 14], all_faces("#shell") | {"north": {"texture": "#trim", "uv": [0, 0, 5, 5]}}),
        ],
    })
    horizontal_states("lab_desk")
    block_item("lab_desk")
    loot_self("lab_desk")
    shaped("lab_desk", ["SSS", "I I"], {"S": "smooth_stone_slab", "I": "iron_ingot"}, t("lab_desk"), 2)

    # computer
    screen().save("block/computer_screen")
    keyboard().save("block/keyboard")
    model("lab_computer", {
        "parent": "minecraft:block/block",
        "textures": {"screen": t("block/computer_screen"), "case": t("block/lab_steel"), "keys": t("block/keyboard"),
                     "particle": t("block/lab_steel")},
        "elements": [
            el([2, 2, 10], [14, 11, 12], {"north": {"texture": "#screen", "uv": [1, 1, 15, 12]}, "south": {"texture": "#case"},
                                          "east": {"texture": "#case"}, "west": {"texture": "#case"},
                                          "up": {"texture": "#case"}, "down": {"texture": "#case"}}),
            el([4, 3, 12], [12, 9, 14], all_faces("#case")),
            el([7, 0, 11], [9, 2, 13], all_faces("#case")),
            el([5, 0, 10], [11, 0.5, 14], all_faces("#case")),
            el([3, 0, 3], [13, 1, 7], {"up": {"texture": "#keys", "uv": [0, 0, 10, 4]}, "north": {"texture": "#case"},
                                       "south": {"texture": "#case"}, "east": {"texture": "#case"}, "west": {"texture": "#case"},
                                       "down": {"texture": "#case"}}),
        ],
    })
    horizontal_states("lab_computer")
    block_item("lab_computer")
    loot_self("lab_computer")
    shapeless("lab_computer", ["glass_pane", "redstone", "iron_ingot", "iron_ingot"], t("lab_computer"), 1, "building")

    # locker
    locker_front().save("block/locker_front")
    locker_side().save("block/locker_side")
    model("lab_locker", {
        "parent": "minecraft:block/block",
        "textures": {"front": t("block/locker_front"), "side": t("block/locker_side"), "particle": t("block/locker_side")},
        "elements": [el([1, 0, 2], [15, 16, 16], {"north": {"texture": "#front"}, "south": {"texture": "#side"},
                                                  "east": {"texture": "#side"}, "west": {"texture": "#side"},
                                                  "up": {"texture": "#side"}, "down": {"texture": "#side"}})],
    })
    horizontal_states("lab_locker")
    block_item("lab_locker")
    loot_self("lab_locker")
    shaped("lab_locker", ["II", "IC", "II"], {"I": "iron_ingot", "C": "chest"}, t("lab_locker"), 1)

    # shelf
    shelf_items().save("block/shelf_items")
    w, it = "#shell", "#items"
    model("lab_shelf", {
        "parent": "minecraft:block/block",
        "textures": {"shell": t("block/lab_white"), "items": t("block/shelf_items"), "particle": t("block/lab_white")},
        "elements": [
            el([0, 0, 15], [16, 16, 16], all_faces(w)),
            el([0, 0, 8], [1, 16, 15], all_faces(w)),
            el([15, 0, 8], [16, 16, 15], all_faces(w)),
            el([1, 0, 8], [15, 1, 15], all_faces(w)),
            el([1, 7, 8], [15, 8, 15], all_faces(w)),
            el([1, 15, 8], [15, 16, 15], all_faces(w)),
            el([2, 1, 10], [14, 6, 14], {"north": {"texture": it, "uv": [0, 0, 12, 5]}, "up": {"texture": it, "uv": [0, 0, 12, 2]},
                                         "east": {"texture": it, "uv": [0, 0, 4, 5]}, "west": {"texture": it, "uv": [0, 0, 4, 5]}}),
            el([3, 8, 10], [5, 12, 12], {f: {"texture": it, "uv": [0, 8, 2, 12]} for f in ("north", "south", "east", "west", "up")}),
            el([7, 8, 10], [9, 13, 12], {f: {"texture": it, "uv": [4, 8, 6, 13]} for f in ("north", "south", "east", "west", "up")}),
            el([11, 8, 10], [13, 11, 12], {f: {"texture": it, "uv": [8, 8, 10, 11]} for f in ("north", "south", "east", "west", "up")}),
        ],
    })
    horizontal_states("lab_shelf")
    block_item("lab_shelf")
    loot_self("lab_shelf")
    shaped("lab_shelf", ["SSS", " B ", "SSS"], {"S": "smooth_stone_slab", "B": "glass_bottle"}, t("lab_shelf"), 2)

    # signs
    hazard_sign().save("block/hazard_sign")
    exit_sign().save("block/exit_sign")
    for name in ("hazard_sign", "exit_sign"):
        model(name, {
            "parent": "minecraft:block/block",
            "textures": {"face": t(f"block/{name}"), "back": t("block/lab_steel"), "particle": t(f"block/{name}")},
            "elements": [el([1, 2, 15], [15, 14, 16], {"north": {"texture": "#face", "uv": [1, 2, 15, 14]},
                                                        "south": {"texture": "#back"}, "east": {"texture": "#back"},
                                                        "west": {"texture": "#back"}, "up": {"texture": "#back"},
                                                        "down": {"texture": "#back"}})],
        })
        horizontal_states(name)
        item_model(name, {"parent": "minecraft:item/generated", "textures": {"layer0": t(f"block/{name}")}})
        loot_self(name)
    shapeless("hazard_sign", ["iron_ingot", "yellow_dye", "black_dye"], t("hazard_sign"), 3, "building")
    shapeless("exit_sign", ["iron_nugget", "green_dye", "glowstone_dust"], t("exit_sign"), 2, "building")

    # goo-covered and cracked
    shapeless("goo_covered_tiles", [t("lab_tiles"), t("dark_goo")], t("goo_covered_tiles"), 1, "building")
    shapeless("goo_covered_panel", [t("metal_panel"), t("dark_goo")], t("goo_covered_panel"), 1, "building")
    recipe("cracked_lab_tiles", {"type": "minecraft:smelting", "category": "blocks", "ingredient": ing(t("lab_tiles")),
                                 "result": {"id": t("cracked_lab_tiles")}, "experience": 0.1, "cookingtime": 200})
    shaped("lab_tiles", ["SSS", "SDS", "SSS"], {"S": "smooth_stone", "D": "white_dye"}, t("lab_tiles"), 8)
    shaped("lab_floor", ["SSS", "SDS", "SSS"], {"S": "smooth_stone", "D": "light_gray_dye"}, t("lab_floor"), 8)
    shaped("metal_panel", ["SSS", "SIS", "SSS"], {"S": "stone", "I": "iron_ingot"}, t("metal_panel"), 8)
    shaped("metal_grate", ["BB", "BB"], {"B": "iron_bars"}, t("metal_grate"), 4)
    shaped("caution_block", ["SY", "BS"], {"S": "stone", "Y": "yellow_dye", "B": "black_dye"}, t("caution_block"), 4)
    shaped("reinforced_glass", [" G ", "GNG", " G "], {"G": "glass", "N": "iron_nugget"}, t("reinforced_glass"), 4)
    shaped("reinforced_glass_pane", ["GGG", "GGG"], {"G": t("reinforced_glass")}, t("reinforced_glass_pane"), 16)


def research():
    research_top().save("block/research_top")
    research_side().save("block/research_side")
    m = {
        "parent": "minecraft:block/block",
        "textures": {"top": t("block/research_top"), "side": t("block/research_side"), "trim": t("block/lab_steel"),
                     "shell": t("block/lab_white"), "glass": t("item/vial_glass"), "particle": t("block/research_side")},
        "elements": [
            el([0, 12, 0], [16, 16, 16], {"up": {"texture": "#top"}, "down": {"texture": "#shell"},
                                          "north": {"texture": "#side", "uv": [0, 0, 16, 4]}, "south": {"texture": "#side", "uv": [0, 0, 16, 4]},
                                          "east": {"texture": "#side", "uv": [0, 0, 16, 4]}, "west": {"texture": "#side", "uv": [0, 0, 16, 4]}}),
            el([1, 0, 1], [15, 12, 15], {"north": {"texture": "#side", "uv": [1, 4, 15, 16]}, "south": {"texture": "#side", "uv": [1, 4, 15, 16]},
                                         "east": {"texture": "#side", "uv": [1, 4, 15, 16]}, "west": {"texture": "#side", "uv": [1, 4, 15, 16]},
                                         "down": {"texture": "#shell"}}),
            # microscope
            el([2, 16, 5], [7, 17, 10], all_faces("#trim")),
            el([5, 17, 7], [6.5, 22, 8.5], all_faces("#trim")),
            el([3, 20, 6.5], [6, 21, 9], all_faces("#shell")),
            el([3.5, 21, 7], [5, 25, 8.5], all_faces("#shell"), {"origin": [4, 21, 7.5], "axis": "z", "angle": 22.5}),
            el([3, 18, 6], [5.5, 18.5, 9.5], all_faces("#trim")),
            # sample vials
            el([10, 16, 11], [11, 19, 12], all_faces("#glass")),
            el([12, 16, 11], [13, 19, 12], all_faces("#glass")),
            el([9.5, 16, 10.5], [13.5, 17, 12.5], all_faces("#trim")),
        ],
    }
    model("research_table", m)
    horizontal_states("research_table")
    block_item("research_table")
    loot_self("research_table")
    shaped("research_table", ["BRB", "SSS", "I I"], {"B": "glass_bottle", "R": "spyglass", "S": "smooth_stone_slab", "I": "iron_ingot"},
           t("research_table"), 1, "misc")

    cure_bottle().save("item/strain_cure_bottle")
    cure_liquid().save("item/strain_cure_liquid")
    flat_item("strain_cure", "strain_cure_bottle", "strain_cure_liquid")
    immunity_serum().save("item/immunity_serum")
    flat_item("immunity_serum", "immunity_serum")
    fabric().save("item/hazmat_fabric")
    flat_item("hazmat_fabric", "hazmat_fabric")
    for piece in ("helmet", "chestplate", "leggings", "boots"):
        hazmat_icon(piece).save(f"item/hazmat_{piece}")
        flat_item(f"hazmat_{piece}", f"hazmat_{piece}")
    hazmat_suit()

    # strain cures: antiserum + that strain's serum vial + glowstone
    for s in STRAINS:
        vial = {"type": "neoforge:components", "items": t("serum_vial"), "components": {t("strain"): s}}
        shapeless(f"strain_cure_{s}", [t("antiserum"), vial, "glowstone_dust"], t("strain_cure"), 1, "misc",
                  {t("strain"): s})
    shapeless("immunity_serum", [t("antiserum"), "amethyst_shard", "honey_bottle", "golden_carrot"], t("immunity_serum"), 1, "misc")
    shapeless("hazmat_fabric", ["leather", "slime_ball", "yellow_dye"], t("hazmat_fabric"), 2, "misc")
    F = t("hazmat_fabric")
    shaped("hazmat_helmet", ["FFF", "FGF"], {"F": F, "G": "glass_pane"}, t("hazmat_helmet"), 1, "equipment")
    shaped("hazmat_chestplate", ["F F", "FFF", "FFF"], {"F": F}, t("hazmat_chestplate"), 1, "equipment")
    shaped("hazmat_leggings", ["FFF", "F F", "F F"], {"F": F}, t("hazmat_leggings"), 1, "equipment")
    shaped("hazmat_boots", ["F F", "L L"], {"F": F, "L": "leather"}, t("hazmat_boots"), 1, "equipment")


def tags():
    pickaxe = ["lab_tiles", "cracked_lab_tiles", "lab_tile_stairs", "lab_tile_slab", "lab_floor", "lab_floor_slab",
               "metal_panel", "metal_panel_stairs", "metal_panel_slab", "metal_grate", "caution_block",
               "goo_covered_tiles", "goo_covered_panel", "lab_door", "security_door", "decon_sprayer", "vent",
               "lab_desk", "lab_computer", "lab_locker", "lab_shelf", "research_table",
               # big doors from gen_doors.py
               "large_lab_door", "large_security_door", "bulkhead_door", "secure_bulkhead_door",
               "blast_door", "secure_blast_door", "shutter_door", "secure_shutter_door",
               # security and gas blocks from gen_security.py
               "card_reader", "keypad", "security_camera", "security_monitor", "lockdown_alarm",
               "goo_pipe", "burst_goo_pipe", "cracked_goo_tank", "gas_sensor", "air_scrubber", "vent_fan",
               # facility power from gen_power.py
               "security_console", "breaker_box", "generator", "backup_generator", "emergency_light",
               # lab equipment from gen_lab.py and the goo crystals
               "cryo_chamber", "centrifuge", "dark_goo_crystal", "white_goo_crystal"]
    write_json("tags/block/mineable/pickaxe.json", {"replace": False, "values": [t(n) for n in pickaxe]}, os.path.join(RES, "data", "minecraft"))
    write_json("tags/block/slabs.json", {"replace": False, "values": [t(n) for n in ("lab_tile_slab", "lab_floor_slab", "metal_panel_slab")]},
               os.path.join(RES, "data", "minecraft"))
    write_json("tags/block/stairs.json", {"replace": False, "values": [t(n) for n in ("lab_tile_stairs", "metal_panel_stairs")]},
               os.path.join(RES, "data", "minecraft"))
    write_json("tags/item/slabs.json", {"replace": False, "values": [t(n) for n in ("lab_tile_slab", "lab_floor_slab", "metal_panel_slab")]},
               os.path.join(RES, "data", "minecraft"))
    write_json("tags/item/stairs.json", {"replace": False, "values": [t(n) for n in ("lab_tile_stairs", "metal_panel_stairs")]},
               os.path.join(RES, "data", "minecraft"))
    write_json("tags/block/impermeable.json", {"replace": False, "values": [t("reinforced_glass")]}, os.path.join(RES, "data", "minecraft"))
    for tag, piece in (("chest_armor", "chestplate"), ("leg_armor", "leggings"), ("foot_armor", "boots")):
        write_json(f"tags/item/{tag}.json", {"replace": False, "values": [t(f"hazmat_{piece}")]}, os.path.join(RES, "data", "minecraft"))


def main():
    cube_blocks()
    lights()
    doors()
    sprayer_and_vent()
    furniture()
    research()
    tags()
    print("facility assets written")


if __name__ == "__main__":
    main()
