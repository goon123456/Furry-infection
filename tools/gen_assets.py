#!/usr/bin/env python3
"""Generates every Latex Outbreak model and texture from one place.

The 3D creature shapes live in creatures.py. Running this writes:
  * src/main/java/com/latexoutbreak/client/model/BeastModels.java  (the Java model geometry)
  * every creature, item, block and icon texture, laid out to match the geometry

    python3 tools/gen_assets.py

Tweak a palette or a creature's parts below and re-run. Hand-drawn PNGs can replace the generated ones
as long as the model geometry (and therefore the texture layout) isn't changed afterwards.
"""
import math
import os
import random
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, "..", "src", "main", "resources", "assets", "latexoutbreak")
TEX = os.path.join(ASSETS, "textures")
JAVA_OUT = os.path.join(HERE, "..", "src", "main", "java", "com", "latexoutbreak", "client", "model", "BeastModels.java")

import sys
sys.path.insert(0, HERE)
import creatures  # noqa: E402  (the creature shapes, textures and Java model code)
from creatures import mix  # noqa: E402

# Colours for the item sprites and goo puddles (the creatures have their own in creatures.py).
PALETTES = {
    "dark":   dict(base=(26, 24, 34), shadow=(12, 11, 18), hi=(84, 70, 128), accent=(46, 40, 66), paw=(14, 13, 20),
                   eye=(196, 156, 255), nose=(8, 8, 12), bone=(70, 64, 92), membrane=(40, 34, 60), mark=(46, 40, 66), tip=(46, 40, 66)),
    "white":  dict(base=(234, 233, 240), shadow=(196, 192, 214), hi=(255, 255, 255), accent=(216, 204, 238), paw=(206, 200, 222),
                   eye=(110, 226, 172), nose=(232, 160, 182), bone=(250, 248, 255), membrane=(220, 214, 236), mark=(216, 204, 238), tip=(216, 204, 238)),
    "shark":  dict(base=(80, 112, 144), shadow=(52, 76, 102), hi=(152, 188, 216), accent=(228, 236, 242), paw=(60, 86, 112),
                   eye=(255, 212, 92), nose=(28, 38, 50), bone=(240, 240, 232), membrane=(70, 100, 130), mark=(64, 92, 120), tip=(64, 92, 120)),
    "fox":    dict(base=(226, 118, 44), shadow=(176, 82, 26), hi=(255, 186, 120), accent=(248, 232, 210), paw=(52, 34, 28),
                   eye=(150, 236, 120), nose=(30, 22, 20), bone=(240, 236, 220), membrane=(200, 100, 40), mark=(52, 34, 28), tip=(250, 248, 242)),
    "tiger":  dict(base=(236, 142, 52), shadow=(190, 100, 30), hi=(255, 204, 140), accent=(250, 244, 232), paw=(236, 230, 220),
                   eye=(120, 230, 110), nose=(200, 110, 110), bone=(244, 240, 228), membrane=(230, 140, 50), mark=(26, 20, 22), tip=(26, 20, 22)),
    "dragon": dict(base=(54, 132, 96), shadow=(32, 90, 64), hi=(140, 216, 170), accent=(226, 210, 150), paw=(36, 88, 62),
                   eye=(255, 120, 60), nose=(20, 50, 36), bone=(232, 222, 190), membrane=(110, 180, 140), mark=(40, 108, 78), tip=(232, 222, 190)),
    "bat":    dict(base=(92, 74, 86), shadow=(60, 46, 58), hi=(150, 128, 146), accent=(160, 136, 120), paw=(48, 36, 46),
                   eye=(255, 80, 90), nose=(40, 28, 36), bone=(70, 54, 66), membrane=(120, 70, 86), mark=(70, 54, 66), tip=(60, 46, 58)),
    "snake":  dict(base=(84, 156, 64), shadow=(52, 110, 40), hi=(170, 226, 140), accent=(230, 216, 120), paw=(60, 120, 46),
                   eye=(250, 226, 60), nose=(30, 60, 24), bone=(248, 246, 236), membrane=(200, 80, 90), mark=(36, 80, 30), tip=(52, 110, 40)),
    "squid":  dict(base=(204, 92, 150), shadow=(150, 56, 108), hi=(250, 170, 210), accent=(246, 206, 224), paw=(176, 70, 126),
                   eye=(90, 236, 236), nose=(70, 24, 52), bone=(246, 206, 224), membrane=(204, 92, 150), mark=(150, 56, 108), tip=(246, 206, 224)),
    "deer":   dict(base=(172, 120, 72), shadow=(130, 86, 48), hi=(222, 176, 128), accent=(244, 232, 210), paw=(56, 40, 30),
                   eye=(255, 190, 90), nose=(30, 22, 18), bone=(236, 222, 190), membrane=(172, 120, 72), mark=(250, 244, 230), tip=(250, 246, 238)),
    # The lumen otter is not a strain: a shy glowing goo critter that can be tamed. Its spots glow in the dark.
    "otter":  dict(base=(46, 128, 136), shadow=(26, 84, 94), hi=(150, 236, 226), accent=(196, 244, 232), paw=(30, 92, 100),
                   eye=(255, 236, 130), nose=(18, 44, 50), bone=(230, 250, 244), membrane=(46, 128, 136), mark=(120, 255, 220), tip=(120, 255, 220)),
}


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


# ---------------------------------------------------------------------------------------------
# Items, blocks, icon
# ---------------------------------------------------------------------------------------------

SPRITES = {
    "bottle": [
        "................", "......kkkk......", "......kwwk......", ".......kk.......",
        "......kggk......", ".....kg..gk.....", "....kg....gk....", "...kgLLLLLLgk...",
        "...kLLLLhLLLk...", "...kLLLLLhLLk...", "...kLLLLLLLLk...", "...kLLLLLLLLk...",
        "....kLLLLLLk....", ".....kkkkkk.....", "................", "................"],
    "blob": [
        "................", "................", "................", "......bbbb......",
        "....bbbbbbbb....", "...bbhhbbbbbb...", "..bbbhbbbbbbbb..", "..bbbbbbbbbbbb..",
        ".bbbbbbbbbbbbbb.", ".bbbbbbbbbbbsbb.", "..bbbbbbbbbssb..", "...bbbbbbbsbb...",
        ".....bbb..bb....", "......b.........", "................", "................"],
    "tooth": [
        "................", "................", "....kkkkkkkk....", "....kwwwwwwk....",
        ".....kwwwwk.....", ".....kwwwwk.....", ".....kwwwsk.....", "......kwwk......",
        "......kwsk......", "......kwwk......", ".......kk.......", ".......kk.......",
        "................", "................", "................", "................"],
    "claw": [
        "................", "................", "..........kk....", ".........kwwk...",
        "........kwwwk...", ".......kwwwk....", "......kwwwk.....", ".....kwwwsk.....",
        "....kwwwsk......", "...kwwssk.......", "..kwwsk.........", "..kssk..........",
        "..kkk...........", "................", "................", "................"],
    "scale": [
        "................", "................", "......kkkk......", ".....kbbbbk.....",
        "....kbhhbbbk....", "...kbhbbbbbbk...", "...kbbbbbbbbk...", "...kbbbbbbbbk...",
        "...kbbbbbbbsk...", "....kbbbbbsk....", ".....kbbbsk.....", "......kbsk......",
        ".......kk.......", "................", "................", "................"],
    "tuft": [
        "................", "................", "........ww......", ".......wwww.....",
        "......bbbwww....", ".....bbbbbw.....", "....bbhbbbb.....", "...bbhbbbbb.....",
        "...bbbbbbb......", "..bbbbbbbb......", "..bbbbbbs.......", "..bbbbss........",
        "...bss..........", "................", "................", "................"],
    "membrane": [
        "................", "................", "..k.....k.....k.", "..kb...kbb...kb.",
        "..kbb.kbbbb.kbb.", "..kbbbbbsbbbbbb.", "..kbbbbbsbbbbbb.", "..kbbbbbsbbbbb..",
        "..kbbbbbsbbbbb..", "..kbbbbsbbbbb...", "..kbbbbsbbbb....", "..kbbbsbbb......",
        "..kbbsbb........", "..kbb...........", "................", "................"],
    "antler": [
        "................", "..k.......k.....", "..k...k...k...k.", "..kk..k...kk..k.",
        "...k.kk....k.kk.", "...kkk.....kkk..", "....k........k..", "....kk......kk..",
        ".....k.....k....", ".....kk...kk....", "......k...k.....", "......kkkkk.....",
        ".......kkk......", "................", "................", "................"],
}


def sprite(name, pattern, palette):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(SPRITES[pattern]):
        for x, ch in enumerate(row):
            if ch in palette:
                img.putpixel((x, y), palette[ch])
    save(img, "item", name)


def rgba(c, a=255):
    return (*c, a)


def items():
    k = (40, 40, 52, 255)
    sprite("antiserum", "bottle", {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                                   "L": (90, 220, 190, 255), "h": (200, 255, 240, 255)})
    sprite("purified_antiserum", "bottle", {"k": k, "w": (150, 110, 70, 255), "g": (200, 220, 230, 160),
                                            "L": (255, 220, 110, 255), "h": (255, 255, 230, 255)})

    def goo(strain):
        p = PALETTES[strain]
        return {"b": rgba(p["base"]), "h": rgba(p["hi"]), "s": rgba(p["shadow"]), "k": rgba(p["shadow"]),
                "w": rgba(p["tip"])}

    sprite("dark_goo", "blob", goo("dark"))
    sprite("white_goo", "blob", goo("white"))
    sprite("shark_tooth", "tooth", {"k": (70, 70, 80, 255), "w": (245, 243, 230, 255), "s": (200, 196, 180, 255)})
    sprite("fox_tail_tuft", "tuft", goo("fox"))
    sprite("tiger_claw", "claw", {"k": (60, 50, 50, 255), "w": (246, 240, 226, 255), "s": (200, 190, 170, 255)})
    sprite("dragon_scale", "scale", goo("dragon"))
    sprite("bat_wing_membrane", "membrane", {"k": rgba(PALETTES["bat"]["shadow"]), "b": rgba(PALETTES["bat"]["membrane"]),
                                             "s": rgba(PALETTES["bat"]["shadow"])})
    sprite("snake_fang", "tooth", {"k": (50, 80, 40, 255), "w": (248, 246, 236, 255), "s": (150, 220, 110, 255)})
    sprite("goo_ink_sac", "blob", goo("squid"))
    sprite("deer_antler", "antler", {"k": rgba(PALETTES["deer"]["bone"])})
    sprite("goo_spit", "blob", {"b": (110, 200, 150, 255), "h": (210, 255, 230, 255), "s": (40, 110, 70, 255)})


def puddle(strain):
    pal = PALETTES[strain]
    rng = random.Random(99 + len(strain))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            n = rng.randint(-8, 8)
            img.putpixel((x, y), (*clamp([pal["base"][i] + n for i in range(3)]), 225))
    for _ in range(6):
        x, y = rng.randrange(15), rng.randrange(15)
        img.putpixel((x, y), (*pal["hi"], 240))
        img.putpixel((x + 1, y), (*pal["hi"], 200))
    return img



CRYSTAL_COLORS = {
    "dark": dict(edge=(18, 12, 30), body=(58, 38, 104), light=(140, 100, 226), core=(214, 186, 255)),
    "white": dict(edge=(132, 150, 162), body=(214, 226, 234), light=(250, 252, 255), core=(150, 255, 214)),
}


def crystal(strain, age):
    """A cross-model crystal cluster texture: three shards that grow taller with age."""
    col = CRYSTAL_COLORS[strain]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    full = (5, 8, 11, 15)[age]
    for cx, w, ratio in ((3.5, 3, 0.65), (8, 4, 1.0), (12.5, 3, 0.55)):
        h = max(3, round(full * ratio))
        for y in range(16 - h, 16):
            t = (y - (16 - h)) / max(1, h - 1)          # 0 at the tip, 1 at the base
            half = max(0.5, min(w / 2, (t * h) / 2.2))  # pointed tip
            x0, x1 = math.floor(cx - half), math.ceil(cx + half) - 1
            for x in range(x0, x1 + 1):
                if not 0 <= x < 16:
                    continue
                if x in (x0, x1) or y == 16 - h:
                    c = col["edge"]
                else:
                    u = (x - x0) / max(1, x1 - x0)
                    c = mix(col["body"], col["light"], u)
                    if x == x1 - 1 and t < 0.85:
                        c = col["core"]
                img.putpixel((x, y), (*clamp(c), 255))
    return img


def write_json(rel, data):
    import json
    path = os.path.join(ASSETS, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")


FACING_ROT = {"up": {}, "down": {"x": 180}, "north": {"x": 90}, "south": {"x": 90, "y": 180},
              "east": {"x": 90, "y": 90}, "west": {"x": 90, "y": 270}}


def crystals():
    for strain in CRYSTAL_COLORS:
        name = f"{strain}_goo_crystal"
        variants = {}
        for age in range(4):
            save(crystal(strain, age), "block", f"{name}_{age}")
            write_json(f"models/block/{name}_{age}.json", {
                "parent": "minecraft:block/cross", "textures": {"cross": f"latexoutbreak:block/{name}_{age}"},
                "render_type": "minecraft:cutout"})
            for facing, rot in FACING_ROT.items():
                variants[f"age={age},facing={facing}"] = {"model": f"latexoutbreak:block/{name}_{age}", **rot}
        write_json(f"blockstates/{name}.json", {"variants": variants})
        write_json(f"models/item/{name}.json", {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": f"latexoutbreak:block/{name}_3"}})


def save(img, folder, name):
    path = os.path.join(TEX, folder, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def main():
    blocks = creatures.build_all(lambda img, name: save(img, "entity", name))
    creatures.write_java(JAVA_OUT, blocks)
    creatures.write_armour_java(os.path.join(os.path.dirname(JAVA_OUT), "BeastArmorModels.java"))

    items()
    save(puddle("dark"), "block", "dark_goo_puddle")
    save(puddle("white"), "block", "white_goo_puddle")
    crystals()

    # Mod icon: the dark wolf's face, scaled up
    parts = creatures.dark()
    size = creatures.pack(parts)
    tex, _ = creatures.paint_creature("dark", parts, size)
    face = creatures.face_crop("dark", parts, tex)
    side = max(face.size)
    square = Image.new("RGBA", (side, side), (*creatures.PALETTES["dark"]["base"], 255))
    square.paste(face, ((side - face.width) // 2, (side - face.height) // 2))
    square.resize((128, 128), Image.NEAREST).save(os.path.join(ASSETS, "icon.png"))
    print("generated", len(creatures.CREATURES), "creatures")


if __name__ == "__main__":
    main()
