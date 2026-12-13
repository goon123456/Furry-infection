"""High-resolution, anti-aliased texture drawing for the door generators.

Coordinates are in model pixels (16 per block, y down), as in the 16x16 Canvas, but a picture is stored at S texels per
model pixel (64 per block) and every shape is drawn at SS x SS samples per texel, then averaged down: edges and circles
come out smooth instead of stair-stepped. Shapes are masks (numpy arrays over the sample grid) that `fill` paints
through, so any per-pixel formula can be written as array maths on `c.X` / `c.Y`.

Needs numpy and Pillow. Seeded: the same calls give the same file.
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw

ASSETS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "assets", "latexoutbreak")
S = 4       # texels per model pixel: 64 x 64 per block face
SS = 4      # samples per texel along each axis (anti-aliasing)


def _col(c):
    a = np.asarray(c, np.float32)
    return a[..., :3] / 255.0


class HD:
    def __init__(self, w=16, h=16, fill=None, seed=1, grain=0.03):
        self.w, self.h = w, h
        self.n = S * SS
        hs, ws = h * self.n, w * self.n
        self.a = np.zeros((hs, ws, 4), np.float32)
        xs = (np.arange(ws, dtype=np.float32) + 0.5) / self.n
        ys = (np.arange(hs, dtype=np.float32) + 0.5) / self.n
        self.X, self.Y = np.meshgrid(xs, ys)
        self.seed = seed
        self.rng = np.random.RandomState(seed)
        self.grain = grain
        if fill is not None and (len(fill) < 4 or fill[3]):
            self.fill(1.0, fill)

    # ---- painting ---------------------------------------------------------------------------------

    def fill(self, mask, color, op=1.0):
        """Paints `color` (rgb tuple or an (H, W, 3) array, 0-255) over the picture through `mask` (0..1)."""
        m = np.broadcast_to(np.asarray(mask, np.float32) * op, self.a.shape[:2])
        src = _col(color)
        da = self.a[..., 3]
        oa = m + da * (1 - m)
        w_dst = da * (1 - m)
        rgb = (src * m[..., None] + self.a[..., :3] * w_dst[..., None]) / np.maximum(oa, 1e-6)[..., None]
        self.a[..., :3] = rgb
        self.a[..., 3] = oa

    def erase(self, mask):
        self.a[..., 3] *= 1 - np.asarray(mask, np.float32)

    def shade(self, mask, k):
        """Multiplies the colour under `mask` by k (a number or an array)."""
        m = np.asarray(mask, np.float32)
        k = np.asarray(k, np.float32)
        f = 1 + (k - 1) * m
        self.a[..., :3] = np.clip(self.a[..., :3] * f[..., None], 0, 1)

    def paste(self, other, mask=1.0):
        """Paints another canvas of the same size over this one through `mask`."""
        m = np.asarray(mask, np.float32) * other.a[..., 3]
        da = self.a[..., 3]
        oa = m + da * (1 - m)
        w_dst = da * (1 - m)
        self.a[..., :3] = (other.a[..., :3] * m[..., None] + self.a[..., :3] * w_dst[..., None]) / np.maximum(oa, 1e-6)[..., None]
        self.a[..., 3] = oa

    def copy(self):
        c = HD(self.w, self.h, seed=self.seed, grain=self.grain)
        c.a = self.a.copy()
        return c

    # ---- masks ------------------------------------------------------------------------------------

    def box(self, x0, y0, x1, y1, r=0.0):
        X, Y = self.X, self.Y
        if r <= 0:
            return ((X >= x0) & (X < x1) & (Y >= y0) & (Y < y1)).astype(np.float32)
        dx = np.maximum(np.maximum(x0 + r - X, X - (x1 - r)), 0)
        dy = np.maximum(np.maximum(y0 + r - Y, Y - (y1 - r)), 0)
        return ((X >= x0) & (X < x1) & (Y >= y0) & (Y < y1) & (dx * dx + dy * dy <= r * r)).astype(np.float32)

    def disc(self, cx, cy, r):
        return ((self.X - cx) ** 2 + (self.Y - cy) ** 2 < r * r).astype(np.float32)

    def ring(self, cx, cy, r0, r1):
        d = self.dist(cx, cy)
        return ((d >= r0) & (d < r1)).astype(np.float32)

    def dist(self, cx, cy):
        return np.hypot(self.X - cx, self.Y - cy)

    def angle(self, cx, cy):
        """Degrees 0..360, 0 pointing right, turning clockwise on the picture (y down)."""
        return np.degrees(np.arctan2(self.Y - cy, self.X - cx)) % 360

    def capsule(self, x0, y0, x1, y1, w):
        px, py = self.X - x0, self.Y - y0
        vx, vy = x1 - x0, y1 - y0
        L = vx * vx + vy * vy or 1e-6
        t = np.clip((px * vx + py * vy) / L, 0, 1)
        return (np.hypot(px - t * vx, py - t * vy) <= w / 2).astype(np.float32)

    def poly(self, pts):
        img = Image.new("L", (self.a.shape[1], self.a.shape[0]), 0)
        ImageDraw.Draw(img).polygon([(x * self.n, y * self.n) for x, y in pts], fill=255)
        return np.asarray(img, np.float32) / 255

    # ---- texture fields ---------------------------------------------------------------------------

    def vnoise(self, cell, seed=0):
        """Smooth value noise in -1..1 with features about `cell` model pixels across."""
        rng = np.random.RandomState(self.seed * 7919 + seed)
        gw, gh = int(self.w / cell) + 3, int(self.h / cell) + 3
        g = rng.uniform(-1, 1, (gh, gw)).astype(np.float32)
        fx, fy = self.X / cell, self.Y / cell
        ix, iy = fx.astype(int), fy.astype(int)
        tx, ty = fx - ix, fy - iy
        tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
        a = g[iy, ix] * (1 - tx) + g[iy, ix + 1] * tx
        b = g[iy + 1, ix] * (1 - tx) + g[iy + 1, ix + 1] * tx
        return a * (1 - ty) + b * ty

    def streaks(self, horizontal=True, amp=0.06, seed=0):
        """Brushed-metal streaks: a factor around 1 that varies across the brushing direction only."""
        rng = np.random.RandomState(self.seed * 104729 + seed)
        n = (self.h if horizontal else self.w) * S
        line = rng.uniform(-1, 1, n + 2).astype(np.float32)
        line = (line[:-2] + 2 * line[1:-1] + line[2:]) / 4
        idx = ((self.Y if horizontal else self.X) * S).astype(int).clip(0, n - 1)
        return 1 + amp * line[idx]

    # ---- shapes with lighting ---------------------------------------------------------------------

    def rect(self, x, y, w, h, c, op=1.0, r=0.0):
        self.fill(self.box(x, y, x + w, y + h, r), c, op)

    def noisy(self, x, y, w, h, c, amp=4, r=0.0):
        """A plate of colour c with soft mottling (amp in percent, like Canvas.noisy)."""
        k = 1 + amp / 100 * (0.6 * self.vnoise(3, 1) + 0.4 * self.vnoise(0.75, 2))
        col = np.clip(np.asarray(c[:3], np.float32)[None, None] * k[..., None], 0, 255)
        self.fill(self.box(x, y, x + w, y + h, r), col)

    def brushed(self, x, y, w, h, c, horizontal=True, amp=0.07, r=0.0):
        k = self.streaks(horizontal, amp) * (1 + 0.02 * self.vnoise(4, 3))
        col = np.clip(np.asarray(c[:3], np.float32)[None, None] * k[..., None], 0, 255)
        self.fill(self.box(x, y, x + w, y + h, r), col)

    def bevel(self, x, y, w, h, hi, lo, width=0.6, r=0.0):
        """A soft rim: lit along the top and left, shadowed along the bottom and right."""
        outer = self.box(x, y, x + w, y + h, r)
        inner = self.box(x + width, y + width, x + w - width, y + h - width, max(0.0, r - width))
        band = outer * (1 - inner)
        # split along the diagonal from bottom-left to top-right
        upper = ((self.X - x) / max(w, 1e-6) + (self.Y - y) / max(h, 1e-6) < 1).astype(np.float32)
        self.fill(band * upper, hi)
        self.fill(band * (1 - upper), lo)

    def panel(self, x, y, w, h, c, r=0.75, bev=0.6, amp=3, hi=1.22, lo=0.62, grad=0.08):
        """A raised plate: mottled colour with a gentle top-to-bottom gradient and a soft bevel."""
        g = 1 + grad * (0.5 - np.clip((self.Y - y) / max(h, 1e-6), 0, 1))
        k = g * (1 + amp / 100 * (0.6 * self.vnoise(3, 4) + 0.4 * self.vnoise(0.75, 5)))
        col = np.clip(np.asarray(c[:3], np.float32)[None, None] * k[..., None], 0, 255)
        self.fill(self.box(x, y, x + w, y + h, r), col)
        self.bevel(x, y, w, h, tint(c, hi), tint(c, lo), bev, r)

    def groove(self, x0, y0, x1, y1, base, w=0.5):
        """A cut line: dark, with a light lip below/right of it."""
        self.fill(self.capsule(x0, y0, x1, y1, w), tint(base, 0.55))
        self.fill(self.capsule(x0 + w * 0.6, y0 + w * 0.6, x1 + w * 0.6, y1 + w * 0.6, w * 0.6) * (1 - self.capsule(x0, y0, x1, y1, w)),
                  tint(base, 1.25), 0.7)

    def rivet(self, x, y, r=0.8, base=(150, 156, 166)):
        """A domed rivet head centred on (x, y) with a highlight up-left and a shadow down-right."""
        self.fill(self.disc(x + r * 0.35, y + r * 0.35, r * 1.05), (20, 22, 26), 0.45)
        dx, dy = (self.X - x) / r, (self.Y - y) / r
        lit = np.clip(1.0 - 0.55 * (dx + dy), 0.45, 1.6)
        col = np.clip(np.asarray(base[:3], np.float32)[None, None] * lit[..., None], 0, 255)
        self.fill(self.disc(x, y, r), col)
        self.fill(self.disc(x - r * 0.35, y - r * 0.35, r * 0.3), (245, 248, 252), 0.7)

    def bolt_hex(self, x, y, r=1.0, base=(150, 156, 166)):
        pts = [(x + r * math.cos(math.radians(30 + 60 * k)), y + r * math.sin(math.radians(30 + 60 * k))) for k in range(6)]
        self.fill(self.poly([(px + r * 0.3, py + r * 0.3) for px, py in pts]), (20, 22, 26), 0.4)
        self.fill(self.poly(pts), base)
        self.fill(self.poly(pts) * ((self.X - x) + (self.Y - y) < 0), tint(base, 1.25))
        self.fill(self.disc(x, y, r * 0.35), tint(base, 0.7))

    def stripes(self, x, y, w, h, a, b, size=3.0, flip=False, r=0.0):
        """Diagonal hazard stripes, smooth-edged."""
        k = ((self.X - self.Y) if flip else (self.X + self.Y)) / size
        on = ((np.floor(k) % 2) == 0).astype(np.float32)
        m = self.box(x, y, x + w, y + h, r)
        self.fill(m, b)
        self.fill(m * on, a)

    def glass(self, mask, tint_rgb, op=0.35, streak=(235, 250, 255)):
        """Tinted glass with two soft diagonal reflections."""
        self.fill(mask, tint_rgb, op)
        k = (self.X + self.Y * 0.6)
        for c0, wd in ((6.0, 1.2), (9.0, 0.5)):
            band = ((k % 16) > c0) & ((k % 16) < c0 + wd)
            self.fill(mask * band, streak, 0.35)

    def lamp(self, cx, cy, r, c):
        """A round indicator lamp with a glow and a hotspot."""
        self.fill(self.disc(cx, cy, r + 0.6), (24, 26, 30))
        d = self.dist(cx, cy) / r
        k = np.clip(1.35 - 0.6 * d, 0.6, 1.4)
        col = np.clip(np.asarray(c[:3], np.float32)[None, None] * k[..., None], 0, 255)
        self.fill(self.disc(cx, cy, r), col)
        self.fill(self.disc(cx - r * 0.3, cy - r * 0.3, r * 0.3), (255, 255, 255), 0.8)

    def grime(self, amount=0.12, cell=5, mask=1.0):
        """Darkens patches (dirt and wear) without touching transparency."""
        n = np.clip(self.vnoise(cell, 9) * 0.7 + self.vnoise(cell / 3, 10) * 0.3, 0, 1)
        self.shade(np.asarray(mask, np.float32) * (self.a[..., 3] > 0), 1 - amount * n)

    def scratches(self, n=10, area=None, col=(230, 232, 236), op=0.35, seed=0):
        rng = np.random.RandomState(self.seed * 31 + seed)
        x0, y0, x1, y1 = area or (0, 0, self.w, self.h)
        for _ in range(n):
            x, y = rng.uniform(x0, x1), rng.uniform(y0, y1)
            a = rng.uniform(0, math.pi)
            L = rng.uniform(0.8, 3)
            self.fill(self.capsule(x, y, x + math.cos(a) * L, y + math.sin(a) * L, 0.18) * (self.a[..., 3] > 0.5), col, op)

    # ---- output -----------------------------------------------------------------------------------

    @property
    def img(self):
        hs, ws = self.h * S, self.w * S
        a = self.a
        pm = (a[..., :3] * a[..., 3:4]).reshape(hs, SS, ws, SS, 3).mean(axis=(1, 3))
        al = a[..., 3].reshape(hs, SS, ws, SS).mean(axis=(1, 3))
        rgb = pm / np.maximum(al, 1e-6)[..., None]
        if self.grain:
            g = np.random.RandomState(self.seed + 4242).uniform(-self.grain, self.grain, (hs, ws)).astype(np.float32)
            rgb = rgb * (1 + g[..., None])
        out = np.dstack([np.clip(rgb, 0, 1), al[..., None]])
        return Image.fromarray((out * 255 + 0.5).astype(np.uint8), "RGBA")

    def save(self, rel, assets=ASSETS):
        path = os.path.join(assets, "textures", rel + ".png")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        self.img.save(path, optimize=True)


def tint(c, k):
    return tuple(max(0, min(255, int(v * k))) for v in c[:3])


def blend(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
