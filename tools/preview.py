#!/usr/bin/env python3
"""Draws the creature models without starting the game, to check shapes and textures while editing creatures.py.

    python3 tools/preview.py [name ...] [--out DIR] [--armor]

Writes one PNG per creature (four views: front, three-quarter, side, back three-quarter) into DIR (default:
build/preview). It follows the game's box layout and part rotations exactly, with the resting pose the game gives
bent animal legs, flat shading by face direction like Minecraft's, and cut-out transparency. It doesn't animate.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import creatures  # noqa: E402

SCALE = 8  # screen pixels per model pixel


def rot(rx, ry, rz):
    """Minecraft's part rotation: Z, then Y, then X (R = Rz * Ry * Rx)."""
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return mz @ my @ mx


def transforms(parts, pose=None):
    """name -> (3x3 rotation, translation) in model space, with the game's resting adjustments applied."""
    by = {p.name: p for p in parts}
    out = {"root": (np.eye(3), np.zeros(3))}
    digi = "right_shin" in by

    def get(name):
        if name in out:
            return out[name]
        p = by[name]
        pr, pt = get(p.parent)
        piv, r = np.array(p.pivot, float), list(p.rot)
        if digi and name in ("right_leg", "left_leg"):
            r[0] -= 0.4
            piv[1] -= 0.3
        if pose and name in pose:
            r = [a + b for a, b in zip(r, pose[name])]
        out[name] = (pr @ rot(*r), pt + pr @ piv)
        return out[name]

    for p in parts:
        get(p.name)
    return out


def quads(c):
    """The six faces of a box as the game builds them: (four corners, their texel coordinates)."""
    g = getattr(c, "grow", 0) or 0
    gx, gy, gz = g if isinstance(g, tuple) else (g, g, g)
    x0, y0, z0 = c.x - gx, c.y - gy, c.z - gz
    x1, y1, z1 = c.x + c.w + gx, c.y + c.h + gy, c.z + c.d + gz
    if c.mirror:
        x0, x1 = x1, x0
    v = {1: (x0, y0, z0), 2: (x1, y0, z0), 3: (x1, y1, z0), 4: (x0, y1, z0),
         5: (x0, y0, z1), 6: (x1, y0, z1), 7: (x1, y1, z1), 8: (x0, y1, z1)}
    u, t = c.u, c.v
    w, h, d = c.w, c.h, c.d
    l, m, n, o, p, q = u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w
    r, s, tt = t, t + d, t + d + h
    spec = [((6, 5, 1, 2), (m, r, n, s)), ((3, 4, 8, 7), (n, s, o, r)), ((1, 5, 8, 4), (l, s, m, tt)),
            ((2, 1, 4, 3), (m, s, n, tt)), ((6, 2, 3, 7), (n, s, p, tt)), ((5, 6, 7, 8), (p, s, q, tt))]
    out = []
    for idx, (u1, v1, u2, v2) in spec:
        pts = [v[i] for i in idx]
        uvs = [(u2, v1), (u1, v1), (u1, v2), (u2, v2)]
        out.append((np.array(pts, float), np.array(uvs, float)))
    return out


def render(parts, tex, yaw, pitch=0.18, size=(440, 440), pose=None, origin=(220, 150)):
    tw, th = tex.size
    texa = np.asarray(tex.convert("RGBA"), dtype=np.float32)
    W, H = size
    col = np.zeros((H, W, 4), np.float32)
    col[..., :3] = (58, 62, 72)
    col[..., 3] = 255
    depth = np.full((H, W), 1e9, np.float32)
    view = rot(pitch, 0, 0) @ rot(0, yaw, 0)
    tr = transforms(parts, pose)
    for part in parts:
        if part.name in creatures.EXPRESSIONS:
            continue
        pr, pt = tr[part.name]
        for c in part.cubes:
            if c.u is None:
                continue
            for pts, uvs in quads(c):
                world = (pr @ pts.T).T + pt
                cam = (view @ world.T).T
                sx = cam[:, 0] * SCALE + origin[0]
                sy = cam[:, 1] * SCALE + origin[1]
                e1 = np.array([sx[0] - sx[1], sy[0] - sy[1]])
                e2 = np.array([sx[2] - sx[1], sy[2] - sy[1]])
                det = e1[0] * e2[1] - e1[1] * e2[0]
                if abs(det) < 1e-6:
                    continue
                nrm = np.cross(world[0] - world[1], world[2] - world[1])
                ln = np.linalg.norm(nrm)
                if ln < 1e-9:
                    continue
                nrm = nrm / ln
                shade = 0.6 * nrm[0] ** 2 + 0.8 * nrm[2] ** 2 + nrm[1] ** 2 * 0.75
                # which way a flat face looks doesn't matter here (both sides are drawn); tops are lit, undersides dark
                cn = view @ nrm
                facing_up = (nrm[1] < 0) == (cn[2] < 0) if abs(cn[2]) > 1e-6 else True
                if abs(nrm[1]) > 0.5:
                    up = nrm[1] * (1 if cn[2] > 0 else -1) > 0
                    shade = 0.6 * nrm[0] ** 2 + 0.8 * nrm[2] ** 2 + nrm[1] ** 2 * (1.0 if up else 0.5)
                x_lo, x_hi = int(max(0, math.floor(sx.min()))), int(min(W - 1, math.ceil(sx.max())))
                y_lo, y_hi = int(max(0, math.floor(sy.min()))), int(min(H - 1, math.ceil(sy.max())))
                if x_lo > x_hi or y_lo > y_hi:
                    continue
                gx, gy = np.meshgrid(np.arange(x_lo, x_hi + 1) + 0.5, np.arange(y_lo, y_hi + 1) + 0.5)
                dx, dy = gx - sx[1], gy - sy[1]
                a = (dx * e2[1] - dy * e2[0]) / det
                b = (e1[0] * dy - e1[1] * dx) / det
                inside = (a >= 0) & (a <= 1) & (b >= 0) & (b <= 1)
                if not inside.any():
                    continue
                z = cam[1, 2] + a * (cam[0, 2] - cam[1, 2]) + b * (cam[2, 2] - cam[1, 2])
                tu = uvs[1, 0] + a * (uvs[0, 0] - uvs[1, 0]) + b * (uvs[2, 0] - uvs[1, 0])
                tv = uvs[1, 1] + a * (uvs[0, 1] - uvs[1, 1]) + b * (uvs[2, 1] - uvs[1, 1])
                lo_u, hi_u = min(uvs[:, 0]), max(uvs[:, 0])
                lo_v, hi_v = min(uvs[:, 1]), max(uvs[:, 1])
                iu = np.clip(np.floor(np.clip(tu, lo_u, hi_u - 1e-4)), 0, tw - 1).astype(int)
                iv = np.clip(np.floor(np.clip(tv, lo_v, hi_v - 1e-4)), 0, th - 1).astype(int)
                px = texa[iv, iu]
                sub_d = depth[y_lo:y_hi + 1, x_lo:x_hi + 1]
                sub_c = col[y_lo:y_hi + 1, x_lo:x_hi + 1]
                ok = inside & (px[..., 3] > 25) & (z < sub_d - 1e-4)
                sub_d[ok] = z[ok]
                sub_c[ok, :3] = px[ok, :3] * shade
    return Image.fromarray(np.clip(col, 0, 255).astype(np.uint8), "RGBA")


VIEWS = (0.0, 0.6, math.pi / 2, math.pi - 0.6)


def sheet(parts, tex, pose=None):
    tiles = [render(parts, tex, yaw, pose=pose) for yaw in VIEWS]
    out = Image.new("RGBA", (sum(t.width for t in tiles), tiles[0].height))
    x = 0
    for t in tiles:
        out.paste(t, (x, 0))
        x += t.width
    return out


def main():
    args = [a for a in sys.argv[1:] if not a.startswith("--")]
    out = "build/preview"
    if "--out" in sys.argv:
        out = sys.argv[sys.argv.index("--out") + 1]
        args.remove(out)
    os.makedirs(out, exist_ok=True)
    every = dict(creatures.CREATURES)
    every.update({k: v[1] for k, v in creatures.EXTRA_CREATURES.items()})
    for name in args or every:
        parts = every[name]()
        size = creatures.pack(parts)
        tex, _ = creatures.paint_creature(name, parts, size)
        sheet(parts, tex).save(os.path.join(out, name + ".png"))
        tex.resize((tex.width * 4, tex.height * 4), Image.NEAREST).save(os.path.join(out, name + "_tex.png"))
        print(name, size)


if __name__ == "__main__":
    main()
