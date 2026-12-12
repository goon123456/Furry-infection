#!/usr/bin/env python3
"""Generates all Latex Outbreak textures. Re-run after tweaking the palettes below:

    python3 tools/gen_textures.py
"""
import os
import random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "latexoutbreak")
TEX = os.path.join(ROOT, "textures")

# base, shadow, highlight, accent (belly/inner ear), eye, nose
PALETTES = {
    "dark":  dict(base=(24, 22, 32), shadow=(12, 11, 18), hi=(78, 66, 120), accent=(44, 38, 64), eye=(190, 150, 255), nose=(8, 8, 12)),
    "white": dict(base=(234, 233, 240), shadow=(196, 192, 214), hi=(255, 255, 255), accent=(214, 200, 236), eye=(110, 225, 170), nose=(232, 160, 182)),
    "shark": dict(base=(78, 110, 142), shadow=(52, 76, 102), hi=(150, 186, 214), accent=(226, 234, 240), eye=(255, 212, 90), nose=(30, 40, 52)),
}


def faces(u, v, w, h, d):
    """Texture rectangles (x, y, width, height) of a Minecraft model cube."""
    return {
        "top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d),
        "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
        "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h),
    }


def goo(img, rect, pal, rng, alpha=255):
    """Glossy latex fill: vertical shading, noise, and the odd shiny streak."""
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            t = y / max(1, h - 1)
            c = [int(pal["base"][i] * (1 - 0.35 * t) + pal["shadow"][i] * 0.35 * t) for i in range(3)]
            n = rng.randint(-6, 6)
            c = [max(0, min(255, ch + n)) for ch in c]
            img.putpixel((x0 + x, y0 + y), (*c, alpha))
    for _ in range(max(1, w * h // 40)):
        sx, sy = rng.randrange(w), rng.randrange(max(1, h - 2))
        for k in range(rng.randint(1, 3)):
            if sy + k < h:
                img.putpixel((x0 + sx, y0 + sy + k), (*pal["hi"], alpha))


def fill(img, rect, color):
    x0, y0, w, h = rect
    for y in range(h):
        for x in range(w):
            img.putpixel((x0 + x, y0 + y), color)


def box(img, u, v, w, h, d, pal, rng, alpha=255):
    for r in faces(u, v, w, h, d).values():
        goo(img, r, pal, rng, alpha)


def humanoid(strain):
    """64x64 skin in the shared zombie/drowned/player layout."""
    pal = PALETTES[strain]
    rng = random.Random(sum(map(ord, strain)))
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    box(img, 0, 0, 8, 8, 8, pal, rng)       # head
    box(img, 16, 16, 8, 12, 4, pal, rng)    # body
    box(img, 40, 16, 4, 12, 4, pal, rng)    # right arm
    box(img, 0, 16, 4, 12, 4, pal, rng)     # right leg
    box(img, 32, 48, 4, 12, 4, pal, rng)    # left arm
    box(img, 16, 48, 4, 12, 4, pal, rng)    # left leg

    # Belly / chest patch on the front of the body
    bx, by = 20, 20
    belly = (bx + 2, by + 1, 4, 10) if strain != "shark" else (bx + 1, by, 6, 12)
    goo(img, belly, dict(pal, base=pal["accent"], shadow=pal["accent"]), rng)

    # Darker paws / feet on the bottom 2 rows of each limb face, and on the soles
    for (u, v) in [(40, 16), (0, 16), (32, 48), (16, 48)]:
        for r in faces(u, v, 4, 12, 4).values():
            x0, y0, w, h = r
            if h == 12:
                for x in range(w):
                    for y in (10, 11):
                        img.putpixel((x0 + x, y0 + y), (*pal["shadow"], 255))
        fill(img, faces(u, v, 4, 12, 4)["bottom"], (*pal["shadow"], 255))

    # Face (front of head starts at 8,8)
    fx, fy = 8, 8
    eye = (*pal["eye"], 255)
    if strain == "shark":
        goo(img, (fx, fy + 4, 8, 4), dict(pal, base=pal["accent"], shadow=pal["accent"]), rng)  # pale lower jaw
        for x in (fx + 1, fx + 6):
            img.putpixel((x, fy + 3), eye)
        fill(img, (fx + 1, fy + 5, 6, 2), (20, 24, 32, 255))  # mouth
        for x in range(fx + 1, fx + 7, 2):
            img.putpixel((x, fy + 5), (250, 250, 250, 255))      # teeth
            img.putpixel((x + 1, fy + 6), (250, 250, 250, 255))
    else:
        goo(img, (fx + 2, fy + 4, 4, 4), dict(pal, base=pal["accent"], shadow=pal["accent"]), rng)  # muzzle
        for x in (fx + 1, fx + 2, fx + 5, fx + 6):
            img.putpixel((x, fy + 3), eye)
        img.putpixel((fx + 1, fy + 2), (*pal["shadow"], 255))  # brows
        img.putpixel((fx + 6, fy + 2), (*pal["shadow"], 255))
        fill(img, (fx + 3, fy + 5, 2, 1), (*pal["nose"], 255))
        img.putpixel((fx + 3, fy + 7), (*pal["shadow"], 255))
        img.putpixel((fx + 4, fy + 7), (*pal["shadow"], 255))
    # Sleeves: copies of the arms, used for the first-person goo arm
    img.paste(img.crop((40, 16, 56, 32)), (40, 32))
    img.paste(img.crop((32, 48, 48, 64)), (48, 48))
    return img


def eyes_only(strain):
    """Emissive layer: just the eye pixels."""
    full = humanoid(strain)
    out = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    eye = (*PALETTES[strain]["eye"], 255)
    for y in range(8, 16):
        for x in range(8, 16):
            if full.getpixel((x, y)) == eye:
                out.putpixel((x, y), eye)
    return out


def parts(strain):
    """32x32 texture for ears, tail and fin."""
    pal = PALETTES[strain]
    rng = random.Random(7 + len(strain))
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    box(img, 0, 0, 3, 4, 1, pal, rng)     # ear
    goo(img, faces(0, 0, 3, 4, 1)["front"], dict(pal, base=pal["accent"], shadow=pal["accent"]), rng)  # inner ear
    box(img, 0, 8, 2, 2, 10, pal, rng)    # tail
    box(img, 16, 0, 1, 5, 4, pal, rng)    # fin
    return img


def item(name, pixels, palette):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(pixels):
        for x, ch in enumerate(row):
            if ch in palette:
                img.putpixel((x, y), palette[ch])
    save(img, "item", name)


BOTTLE = [
    "................",
    "......kkkk......",
    "......kwwk......",
    ".......kk.......",
    "......kggk......",
    ".....kg..gk.....",
    "....kg....gk....",
    "...kgLLLLLLgk...",
    "...kLLLLhLLLk...",
    "...kLLLLLhLLk...",
    "...kLLLLLLLLk...",
    "...kLLLLLLLLk...",
    "....kLLLLLLk....",
    ".....kkkkkk.....",
    "................",
    "................",
]
BLOB = [
    "................",
    "................",
    "................",
    "......bbbb......",
    "....bbbbbbbb....",
    "...bbhhbbbbbb...",
    "..bbbhbbbbbbbb..",
    "..bbbbbbbbbbbb..",
    ".bbbbbbbbbbbbbb.",
    ".bbbbbbbbbbbsbb.",
    "..bbbbbbbbbssb..",
    "...bbbbbbbsbb...",
    ".....bbb..bb....",
    "......b.........",
    "................",
    "................",
]
TOOTH = [
    "................",
    "................",
    "....kkkkkkkk....",
    "....kwwwwwwk....",
    ".....kwwwwk.....",
    ".....kwwwwk.....",
    ".....kwwwsk.....",
    "......kwwk......",
    "......kwsk......",
    "......kwwk......",
    ".......kk.......",
    ".......kk.......",
    "................",
    "................",
    "................",
    "................",
]


def puddle(strain):
    pal = PALETTES[strain]
    rng = random.Random(99 + len(strain))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            n = rng.randint(-8, 8)
            c = [max(0, min(255, pal["base"][i] + n)) for i in range(3)]
            img.putpixel((x, y), (*c, 225))
    for _ in range(6):
        x, y = rng.randrange(15), rng.randrange(15)
        img.putpixel((x, y), (*pal["hi"], 240))
        img.putpixel((x + 1, y), (*pal["hi"], 200))
    return img


def save(img, folder, name):
    path = os.path.join(TEX, folder, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def main():
    for strain, mob in [("dark", "dark_goo_wolf"), ("white", "white_goo_cat"), ("shark", "goo_shark")]:
        save(humanoid(strain), "entity", mob)
        save(eyes_only(strain), "entity", mob + "_eyes")
        save(humanoid(strain), "entity", "player_" + strain)
        save(parts(strain), "entity", "parts_" + strain)

    k = (40, 40, 52, 255)
    item("antiserum", BOTTLE, {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                               "L": (90, 220, 190, 255), "h": (200, 255, 240, 255)})
    item("purified_antiserum", BOTTLE, {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                                        "L": (255, 220, 110, 255), "h": (255, 255, 230, 255)})
    item("dark_goo", BLOB, {"b": (28, 24, 38, 255), "h": (110, 90, 170, 255), "s": (10, 8, 14, 255)})
    item("white_goo", BLOB, {"b": (236, 235, 242, 255), "h": (255, 255, 255, 255), "s": (190, 184, 210, 255)})
    item("shark_tooth", TOOTH, {"k": (70, 70, 80, 255), "w": (245, 243, 230, 255), "s": (200, 196, 180, 255)})

    save(puddle("dark"), "block", "dark_goo_puddle")
    save(puddle("white"), "block", "white_goo_puddle")

    # Mod icon: the dark wolf's face, scaled up
    face = humanoid("dark").crop((8, 8, 16, 16)).resize((128, 128), Image.NEAREST)
    face.save(os.path.join(ROOT, "icon.png"))


if __name__ == "__main__":
    main()
