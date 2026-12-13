"""Generate LabPBR normal (_n) and specular (_s) maps for the mod's block, creature and armour textures.

Shader packs that read LabPBR maps (Complementary, BSL, SEUS PTGI and others, with their PBR option set to labPBR)
then show bumpy panels, shiny metal, wet goo, glass reflections and real glowing lamps, screens and eyes. Without such
a pack these files do nothing.

    python tools/gen_pbr.py

Every map is made from its colour texture, so re-run this after changing any texture. Deterministic.

LabPBR 1.3 layout:
  _n  R,G = normal X,Y (DirectX, Y down)   B = ambient occlusion (255 = none)   A = height (255 = top)
  _s  R = perceptual smoothness   G = F0 (0..229 = dielectric reflectance, 230 = iron, 255 = other metal)
      B = porosity (0..64) or subsurface scattering (65..255)   A = emission (0..254; 255 = none)
"""
import glob
import os
import shutil

import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets",
                    "latexoutbreak", "textures")
CREATURES = {"bat", "dark", "deer", "dragon", "fox", "lumen_otter", "shark", "snake", "squid", "tiger", "white"}

# name fragment -> material, first match wins (names are matched without the folder)
RULES = [
    ("_glowmask", None), ("_eyes", None),
    ("glass", "glass"), ("tank_goo", "goo"), ("crystal", "crystal"), ("puddle", "goo"), ("goo_top", "goo"),
    ("goo_pipe", "metal"), ("goo_covered", "goo_tile"),
    ("screen_dark", "screen_off"), ("pc_screen", "screen"), ("cam_feed", "screen"), ("console_main", "screen"),
    ("console_graph", "screen"), ("console_cam", "screen"), ("_display_", "screen"), ("gen_panel", "screen"),
    ("lamp_off", "plastic"), ("lab_light_off", "plastic"), ("emergency_lamp_lit", "lamp"), ("emergency_lamp", "plastic"),
    ("lab_light", "lamp"), ("lamp_", "lamp"), ("exit_sign", "lamp"), ("beacon_lit", "lamp"), ("alarm_dome_on", "lamp"),
    ("_on", "device_lit"), ("lock_light", "lamp"), ("alarm_dome", "plastic"), ("blast_door_beacon", "plastic"),
    ("rubber", "rubber"), ("red_plastic", "plastic"), ("pc_keys", "plastic"), ("pc_mouse", "plastic"),
    ("crt_", "plastic"), ("pc_case", "plastic"), ("pc_bezel", "plastic"),
    ("hazmat_suit", "fabric"), ("gas_mask", "rubber"),
    ("chrome", "chrome"), ("lab_tiles", "tile"), ("lab_floor", "tile"), ("revolving_floor", "tile"), ("lab_white", "tile"),
    ("desk_top", "plastic"), ("shelf_items", "plastic"), ("research_top", "plastic"), ("hazard_sign", "paint"),
    ("exhaust", "metal"),
]


def material(name):
    if name in CREATURES:
        return "creature"
    for frag, mat in RULES:
        if frag in name:
            return mat
    return "metal"


# material -> (smoothness, f0 / metal code, porosity-or-sss, normal strength, emissive)
PARAMS = {
    "metal":      (0.55, None, 10, 2.0, False),    # per pixel: grey = bare metal, coloured = paint
    "chrome":     (0.85, 255, 0, 1.0, False),
    "paint":      (0.45, 12, 20, 1.5, False),
    "plastic":    (0.50, 11, 10, 1.0, False),
    "rubber":     (0.25, 9, 30, 1.2, False),
    "fabric":     (0.20, 8, 50, 1.6, False),
    "tile":       (0.65, 14, 15, 1.2, False),
    "glass":      (0.95, 10, 0, 0.3, False),
    "goo":        (0.85, 14, 140, 0.6, False),
    "goo_tile":   (0.65, 14, 15, 1.2, False),   # per pixel: dark goo splashes are wet
    "creature":   (0.75, 14, 110, 0.7, False),
    "crystal":    (0.90, 20, 180, 0.8, True),
    "screen":     (0.90, 10, 0, 0.2, True),
    "screen_off": (0.90, 10, 0, 0.2, False),
    "lamp":       (0.80, 10, 120, 0.4, True),
    "device_lit": (0.55, None, 10, 1.5, True),  # a metal device with lit indicators
}


def luminance(rgb):
    return rgb[..., 0] * 0.2126 + rgb[..., 1] * 0.7152 + rgb[..., 2] * 0.0722


def saturation(rgb):
    mx, mn = rgb.max(-1), rgb.min(-1)
    return np.where(mx > 1e-4, (mx - mn) / np.maximum(mx, 1e-4), 0)


def blur(a, r=1):
    """Box blur with clamped edges."""
    out = a.copy()
    for axis in (0, 1):
        p = np.pad(out, [(r, r) if i == axis else (0, 0) for i in range(2)], mode="edge")
        acc = np.zeros_like(out)
        for k in range(2 * r + 1):
            acc += np.take(p, range(k, k + out.shape[axis]), axis=axis)
        out = acc / (2 * r + 1)
    return out


def frames(h, w, name):
    """Animated textures are vertical strips of square frames: work on each frame on its own."""
    if os.path.exists(name + ".mcmeta") and h > w and h % w == 0:
        return [(i * w, (i + 1) * w) for i in range(h // w)]
    return [(0, h)]


def normal_map(height, alpha, strength, texels_per_block):
    # scale so the relief looks the same whatever the texture's resolution
    s = strength * texels_per_block / 16.0
    p = np.pad(height, 1, mode="edge")
    dx = (p[1:-1, 2:] - p[1:-1, :-2]) * 0.5
    dy = (p[2:, 1:-1] - p[:-2, 1:-1]) * 0.5
    nx, ny, nz = -dx * s, -dy * s, np.ones_like(height)
    ln = np.sqrt(nx * nx + ny * ny + nz * nz)
    nx, ny = nx / ln, ny / ln
    # ny is already in texture space (y down), which is the DirectX convention LabPBR uses
    r = (nx * 0.5 + 0.5) * 255
    g = (ny * 0.5 + 0.5) * 255
    cavity = np.clip((blur(height, 2) - height) * 4.0, 0, 1)
    ao = 255 - cavity * 90
    h = 205 + height * 50
    out = np.stack([r, g, ao, h], -1)
    out[alpha <= 0.0] = (128, 128, 255, 255)
    return out


def spec_map(rgb, alpha, mat, emit_mask):
    smooth, f0, sss, _, emissive = PARAMS[mat]
    lum, sat = luminance(rgb), saturation(rgb)
    hw = lum.shape
    R = np.full(hw, smooth, np.float32)
    G = np.full(hw, float(f0 if f0 is not None else 12), np.float32)
    B = np.full(hw, float(sss), np.float32)
    A = np.full(hw, 255.0, np.float32)
    detail = lum - blur(lum, 2)                       # scratches and grime read as rougher
    if f0 is None:                                    # metal objects: grey is bare steel, colour is paint
        bare = (sat < 0.18) & (lum > 0.12)
        G = np.where(bare, 230.0, 12.0)
        R = np.where(bare, 0.6 + lum * 0.2, 0.45)
        B = np.where(bare, 0.0, 20.0)
    if mat == "goo_tile":                             # goo splashes on tiles are wet, the rest is glazed tile
        wet = lum < 0.25
        R = np.where(wet, 0.88, R)
        B = np.where(wet, 120.0, B)
    # only worn surfaces get rougher where the picture has scratches; screen text or eye spots must not
    wear = {"metal": 1.5, "device_lit": 1.5, "paint": 1.2, "tile": 0.8, "goo_tile": 0.8, "rubber": 0.8, "fabric": 0.8}.get(mat, 0.2)
    R = np.clip(R - np.abs(detail) * wear, 0.05, 0.98)
    if emissive:
        if emit_mask is not None:
            e = emit_mask
        else:
            e = np.clip((lum - 0.45) / 0.45, 0, 1) * np.clip(0.4 + sat, 0, 1)
            if mat in ("lamp", "screen", "crystal"):
                e = np.clip((lum - 0.30) / 0.55, 0, 1)
            if mat == "device_lit":                  # only the bright coloured indicator pixels
                e = np.where((sat > 0.45) & (lum > 0.35), np.clip(lum * 1.2, 0, 1), 0)
        A = np.where(e > 0.02, np.clip(e, 0, 1) * 254, 255)
    elif emit_mask is not None:
        A = np.where(emit_mask > 0.02, emit_mask * 254, 255)
    out = np.stack([R * 255, G, B, A], -1)
    out[alpha <= 0.0] = (0, 0, 0, 255)
    return out


def mask_from(path, base_shape):
    """Emission from a matching glow layer (GeckoLib glowmask or creature eye layer): its opaque pixels glow."""
    if not os.path.exists(path):
        return None
    m = np.asarray(Image.open(path).convert("RGBA"), np.float32) / 255
    if m.shape[:2] != base_shape:
        return None
    return m[..., 3] * np.clip(luminance(m[..., :3]) * 1.3, 0.3, 1)


def process(path):
    stem = path[:-4]
    name = os.path.basename(stem)
    mat = material(name)
    if mat is None or name.endswith("_n") or name.endswith("_s"):
        return None
    img = np.asarray(Image.open(path).convert("RGBA"), np.float32) / 255
    rgb, alpha = img[..., :3], img[..., 3]
    h, w = alpha.shape
    emit = mask_from(stem + "_glowmask.png", (h, w)) if mat != "creature" else mask_from(stem + "_eyes.png", (h, w))
    tpb = 64 if (w >= 64 and "/entity/" not in path and "/models/" not in path) else 16
    if mat == "creature":
        tpb = 16  # creatures are pixel art at one texel per model pixel (see creatures.py)
    nmap = np.zeros((h, w, 4), np.float32)
    smap = np.zeros((h, w, 4), np.float32)
    for y0, y1 in frames(h, w, path):
        lum = luminance(rgb[y0:y1])
        height = blur(lum, 1) if tpb > 16 else lum
        if mat == "goo_tile":                         # dark goo splashes sit on top of the tiles
            height = np.where(lum < 0.25, 0.9, height)
        if mat in ("screen", "screen_off", "lamp"):    # flat glass: text and light don't make bumps
            height = height * 0.2
        nmap[y0:y1] = normal_map(height, alpha[y0:y1], PARAMS[mat][3], tpb)
        smap[y0:y1] = spec_map(rgb[y0:y1], alpha[y0:y1], mat, None if emit is None else emit[y0:y1])
    for suffix, arr in (("_n", nmap), ("_s", smap)):
        out = stem + suffix + ".png"
        Image.fromarray(np.clip(np.round(arr), 0, 255).astype(np.uint8), "RGBA").save(out, optimize=True)
        if os.path.exists(path + ".mcmeta"):
            shutil.copyfile(path + ".mcmeta", out + ".mcmeta")
    return mat


def main():
    counts = {}
    for folder in ("block", "entity", "models/armor"):
        for path in sorted(glob.glob(os.path.join(ROOT, folder, "*.png"))):
            mat = process(path)
            if mat:
                counts[mat] = counts.get(mat, 0) + 1
    print("PBR maps written:", sum(counts.values()), counts)


if __name__ == "__main__":
    main()
