#!/usr/bin/env python3
"""Draws the 50 original Start Page wallpapers and their catalog.

    python3 tools/make_wallpapers.py OUT_DIR

Writes OUT_DIR/full/<id>.webp, OUT_DIR/thumb/<id>.webp and OUT_DIR/catalog.json.
Everything is drawn from maths here; nothing is traced or copied from other art.
"""
import json
import sys
from multiprocessing import Pool
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

W, H = 1440, 3120
ASPECT = H / W
yy, xx = np.mgrid[0:H, 0:W].astype(np.float32)
X, Y = xx / W, yy / W          # both in widths, so shapes are not stretched
V = yy / H                     # 0 at the top, 1 at the bottom
PX = 1.0 / W
del xx, yy


def rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32) / 255


def ramp(t, colors):
    """Smooth gradient through evenly spaced colours."""
    cs = np.stack([rgb(c) for c in colors])
    t = np.clip(t, 0, 1) * (len(cs) - 1)
    i = np.minimum(t.astype(np.int32), len(cs) - 2)
    f = (t - i)[..., None].astype(np.float32)
    f = f * f * (3 - 2 * f) * 0.5 + f * 0.5
    return cs[i] * (1 - f) + cs[i + 1] * f


def mix(img, color, alpha):
    a = np.clip(alpha, 0, 1)[..., None].astype(np.float32)
    return img * (1 - a) + color * a


def screen(img, color, alpha):
    a = np.clip(alpha, 0, 1)[..., None].astype(np.float32)
    return 1 - (1 - img) * (1 - color * a)


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def noise(x, y, seed):
    """Value noise, -1..1."""
    table = np.random.default_rng(seed).random((256, 256)).astype(np.float32) * 2 - 1
    x0, y0 = np.floor(x), np.floor(y)
    fx, fy = (x - x0).astype(np.float32), (y - y0).astype(np.float32)
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    i, j = x0.astype(np.int64) & 255, y0.astype(np.int64) & 255
    i1, j1 = (i + 1) & 255, (j + 1) & 255
    top = table[j, i] * (1 - fx) + table[j, i1] * fx
    bot = table[j1, i] * (1 - fx) + table[j1, i1] * fx
    return top * (1 - fy) + bot * fy


def fbm(x, y, seed, octaves=4):
    total, amp, freq = 0, 0.5, 1.0
    for o in range(octaves):
        total = total + amp * noise(x * freq + o * 17.3, y * freq + o * 9.1, seed + o)
        amp *= 0.5
        freq *= 2.03
    return total


def glow(img, cx, cy, r, color, strength=1.0):
    d2 = (X - cx) ** 2 + (Y - cy) ** 2
    return screen(img, rgb(color), np.exp(-d2 / (r * r)) * strength)


# ---- Flow: stacked glossy waves --------------------------------------------

def flow(seed, sky, layers, angle):
    r = np.random.default_rng(seed)
    a = np.radians(angle)
    u = (X - 0.5) * np.cos(a) + (Y - ASPECT / 2) * np.sin(a)
    v = -(X - 0.5) * np.sin(a) + (Y - ASPECT / 2) * np.cos(a)
    img = ramp(V, sky)
    img = glow(img, r.uniform(0.2, 0.8), r.uniform(0.2, 0.7), 0.7, "ffffff", 0.18)
    n = len(layers)
    for k, (lit, deep) in enumerate(layers):
        base = -0.42 + 1.45 * k / max(n - 1, 1) + r.uniform(-0.07, 0.07)
        f1, f2 = r.uniform(0.6, 1.5), r.uniform(1.6, 2.6)
        p1, p2 = r.uniform(0, 6.28, 2)
        edge = base + 0.17 * np.sin(u * f1 * np.pi + p1) + 0.055 * np.sin(u * f2 * np.pi + p2)
        d = v - edge                                   # positive inside the wave
        outside = np.clip(-d, 0, None)
        img = img * (1 - 0.30 * np.exp(-outside / 0.055) * (d < 0))[..., None]
        depth = smooth(0, 0.75, d + 0.06 * np.sin(u * 2.3 + p2))
        body = ramp(depth, [lit, deep])
        body = screen(body, np.ones(3, np.float32), 0.42 * np.exp(-np.clip(d, 0, None) / 0.012))
        body = screen(body, rgb(lit), 0.35 * np.exp(-((d - 0.11 - 0.04 * np.sin(u * 3 + p1)) / 0.05) ** 2))
        img = mix(img, body, d / (1.4 * PX) + 0.5)
    return img


# ---- Coast and hills -------------------------------------------------------

def ridge_line(seed, base, amp, freq, sharp):
    line = fbm(X * freq, np.zeros_like(X), seed, 5)
    if sharp:
        line = -np.abs(fbm(X * freq, np.full_like(X, 3.7), seed + 40, 5)) * 1.6 + 0.3 + line * 0.4
    return base * ASPECT - amp * line


def land(seed, sky, sun, far, near, horizon=0.56, sharp=False, water=None, count=5):
    r = np.random.default_rng(seed)
    img = ramp(V / (horizon + 0.12), sky)
    sx, sy, sr, sc = sun
    img = glow(img, sx, sy * ASPECT, sr * 4.5, sc, 0.55)
    d = np.sqrt((X - sx) ** 2 + (Y - sy * ASPECT) ** 2)
    img = mix(img, rgb(sc), (sr - d) / (1.5 * PX) + 0.5)
    for k in range(3):                                  # thin high cloud
        cy = r.uniform(0.12, horizon - 0.12) * ASPECT
        c = smooth(0.0, 0.45, fbm(X * 2.2 + k * 5, Y * 14, seed + 60 + k)) * np.exp(-((Y - cy) / 0.09) ** 2)
        img = screen(img, rgb(sc), c * 0.42)
    end = 0.80 if water else 0.93
    haze = rgb(sky[-1])
    for k in range(count):
        t = k / max(count - 1, 1)
        base = horizon + (end - horizon) * t ** 1.05
        line = ridge_line(seed + k * 7, base, 0.25 - 0.08 * t, 1.6 + 1.1 * t + r.uniform(0, 0.5), sharp and k < 3)
        color = rgb(far) * (1 - t) + rgb(near) * t
        below = Y - line
        body = color + (haze - color) * (0.42 * (1 - t) * smooth(0.0, 0.30, below) + 0.08 * (1 - t))[..., None]
        body = screen(body, rgb(sc), 0.20 * (1 - t) * np.exp(-np.clip(below, 0, None) / 0.02))
        img = mix(img, body.astype(np.float32), below / (1.4 * PX) + 0.5)
    if water:
        top = int(H * 0.79)
        rows, cols = np.mgrid[top:H, 0:W]
        depth = (rows - top) / (H - top)
        wob = noise(cols / W * 7, rows / W * 90, seed + 90) * (3 + 46 * depth)
        src_y = np.clip(top - (rows - top) * 1.5 - 1, 0, H - 1).astype(np.int64)
        src_x = np.clip(cols + wob, 0, W - 1).astype(np.int64)
        refl = img[src_y, src_x] * 0.62 + rgb(water) * 0.38
        refl = refl * (1 - 0.28 * depth)[..., None]
        glint = smooth(0.25, 0.6, noise(cols / W * 26, rows / W * 210, seed + 91))
        glint *= np.exp(-((cols / W - sx) / (0.05 + 0.16 * depth)) ** 2)
        refl = 1 - (1 - refl) * (1 - rgb(sc) * (glint * 0.85)[..., None])
        img[top:] = refl
    return img


# ---- Night skies -----------------------------------------------------------

def stars(img, seed, count, until):
    r = np.random.default_rng(seed)
    layer = np.zeros((H, W), np.float32)
    for _ in range(count):
        cx, cy = r.uniform(0, W), r.uniform(0, H * until)
        rad = 0.7 + r.pareto(3.2) * 0.9
        rad = min(rad, 4.0)
        x0, y0, n = int(cx) - 6, int(cy) - 6, 13
        if x0 < 0 or y0 < 0 or x0 + n > W or y0 + n > H:
            continue
        gy, gx = np.mgrid[y0:y0 + n, x0:x0 + n]
        a = np.clip(rad - np.hypot(gx - cx, gy - cy) + 0.5, 0, 1) * r.uniform(0.35, 1.0)
        layer[y0:y0 + n, x0:x0 + n] = np.maximum(layer[y0:y0 + n, x0:x0 + n], a)
    return screen(img, rgb("eef3ff"), layer)


def night(seed, sky, aurora=(), moon=None, nebula=(), land_color="05070f", ridge=0.86, count=900):
    r = np.random.default_rng(seed)
    img = ramp(V, sky)
    for k, color in enumerate(nebula):
        u = X * 0.8 + Y * 0.55
        band = np.exp(-(((Y - X * 0.9) - ASPECT * (0.22 + 0.17 * k)) / 0.30) ** 2)
        cloud = smooth(-0.15, 0.55, fbm(u * 3.1 + fbm(X * 4, Y * 4, seed + k), Y * 3.1, seed + 20 + k, 5))
        img = screen(img, rgb(color), band * cloud * 0.75)
    img = stars(img, seed, count, ridge)
    for k, color in enumerate(aurora):
        sway = fbm(X * 1.7 + k * 3, Y * 0.35, seed + 30 + k)
        foot = ASPECT * (0.34 + 0.15 * k) + 0.30 * np.sin(X * r.uniform(2.0, 3.6) + r.uniform(0, 6)) + sway * 0.35
        up = foot - Y
        curtain = np.where(up > 0, np.exp(-up / 0.55), np.exp(up / 0.13))
        rays = 0.52 + 0.9 * fbm((X + sway * 0.4) * 15, Y * 0.7, seed + 50 + k)
        img = screen(img, rgb(color), curtain * np.clip(rays, 0, 1) * 0.95)
    if moon:
        mx, my, mr, mc = moon
        img = glow(img, mx, my * ASPECT, mr * 3.5, mc, 0.45)
        d = np.sqrt((X - mx) ** 2 + (Y - my * ASPECT) ** 2)
        face = rgb(mc) * (0.90 + 0.16 * fbm(X * 16, Y * 16, seed + 70))[..., None]
        img = mix(img, np.clip(face, 0, 1).astype(np.float32), (mr - d) / (1.5 * PX) + 0.5)
    for k in range(2):
        line = ridge_line(seed + 80 + k, ridge + 0.08 * k, 0.16 - 0.06 * k, 1.5 + k, True)
        color = rgb(land_color) * (1.0 - 0.45 * k) + rgb(sky[-1]) * (0.35 * (1 - k))
        img = mix(img, color.astype(np.float32), (Y - line) / (1.4 * PX) + 0.5)
    return img


# ---- Glass shapes over colour ----------------------------------------------

def mesh(seed, colors, warp=0.35):
    r = np.random.default_rng(seed)
    # Long sine swirls, which stay smooth where noise would leave blotches
    p = r.uniform(0, 6.28, 4)
    wx = X + warp * 0.45 * np.sin(Y * 2.6 + p[0]) + warp * 0.2 * np.sin((X + Y) * 4.1 + p[1])
    wy = Y + warp * 0.55 * np.sin(X * 3.1 + p[2]) + warp * 0.2 * np.sin((X - Y) * 3.7 + p[3])
    total = np.zeros((H, W, 3), np.float32)
    weight = np.zeros((H, W), np.float32)
    n = len(colors)
    for k, c in enumerate(colors):
        cx = (0.15 if k % 2 == 0 else 0.85) + r.uniform(-0.2, 0.2)
        cy = ASPECT * (k + 0.5) / n + r.uniform(-0.2, 0.2)
        w = np.exp(-((wx - cx) ** 2 + (wy - cy) ** 2) / (0.36 ** 2)) + 1e-6
        total += rgb(c) * w[..., None]
        weight += w
    return total / weight[..., None]


def glass(seed, colors, shapes):
    img = mesh(seed, colors)
    for cx, cy, hw, hh, round_, turn in shapes:
        cy *= ASPECT
        a = np.radians(turn)
        lx = (X - cx) * np.cos(a) + (Y - cy) * np.sin(a)
        ly = -(X - cx) * np.sin(a) + (Y - cy) * np.cos(a)
        qx, qy = np.abs(lx) - hw + round_, np.abs(ly) - hh + round_
        sd = np.hypot(np.clip(qx, 0, None), np.clip(qy, 0, None)) + np.minimum(np.maximum(qx, qy), 0) - round_
        shade = np.hypot(np.clip(np.abs(lx - 0.02) - hw + round_, 0, None),
                         np.clip(np.abs(ly - 0.05) - hh + round_, 0, None)) - round_
        img = img * (1 - 0.22 * np.exp(-np.clip(shade, 0, None) / 0.06) * (sd > 0))[..., None]
        # The lens: near the rim the picture behind is pulled in from further out
        bend = np.exp(np.clip(sd, None, 0) / 0.055)
        gy, gx = np.gradient(sd.astype(np.float32))
        length = np.hypot(gx, gy) + 1e-9
        sx = np.clip(np.arange(W)[None, :] + gx / length * bend * 130, 0, W - 1).astype(np.int64)
        sy = np.clip(np.arange(H)[:, None] + gy / length * bend * 130, 0, H - 1).astype(np.int64)
        inside = img[sy, sx]
        inside = screen(inside, np.ones(3, np.float32), 0.08 + 0.10 * smooth(hh, -hh, ly))
        facing = (gx * -0.55 + gy * -0.83) / length
        rim = np.exp(-np.abs(sd) / 0.006) * (0.20 + 0.65 * np.abs(facing) ** 3)
        inside = screen(inside, np.ones(3, np.float32), rim)
        img = mix(img, inside.astype(np.float32), -sd / (1.4 * PX) + 0.5)
    return img


# ---- Soft colour -----------------------------------------------------------

def soft(seed, colors, sheen=0.30):
    r = np.random.default_rng(seed)
    img = mesh(seed, colors, warp=0.6)
    for k in range(3):                                  # silk folds
        p = r.uniform(0, 6.28, 2)
        line = (ASPECT * (0.22 + 0.29 * k) + 0.24 * np.sin(X * r.uniform(2.0, 3.4) + p[0])
                + 0.08 * np.sin(X * r.uniform(4.0, 6.0) + p[1]) + (X - 0.5) * r.uniform(-0.9, 0.9))
        d = Y - line
        lit = np.where(d > 0, np.exp(-d / 0.16), 0) + np.where(d <= 0, np.exp(d / 0.006), 0)
        img = screen(img, np.ones(3, np.float32), sheen * lit)
        img = img * (1 - 0.16 * np.where(d < 0, np.exp(d / 0.12), 0) * smooth(0.0, 0.01, -d))[..., None]
    return img


# ---- The catalog -----------------------------------------------------------

def L(*pairs):
    return [tuple(p.split("-")) for p in pairs]


FLOW = [
    ("Golden Hour", ["ffe2b8", "ff9e6d"], L("ffc47a-e8663c", "ff8a5c-b8324f", "d9466b-6a1f5c", "7a2a72-24103f"), -18),
    ("Pacific", ["d8f3ff", "8fd0f5"], L("7cd4f0-1c8ac9", "3aa7e0-135aa8", "1f6fc4-0c2f70", "143f8a-061236"), 14),
    ("Orchid", ["f7e1ff", "d7b3ff"], L("e9a8f5-a558d6", "b977f2-5b35b5", "7c4ddb-2b1c73", "41228f-120a3a"), -28),
    ("Fern", ["eef9d8", "bfe8b0"], L("b5e36a-4f9f3e", "62c46a-167a55", "1f8f6c-0a4a4a", "0f5a55-04222b"), 22),
    ("Ruby", ["ffd9d2", "ff9a92"], L("ff7a6b-d7263d", "e63950-8f1140", "a8154e-4a0a35", "5c0c40-1c0416"), -40),
    ("Glacier", ["ffffff", "d5ecf7"], L("e6f7ff-9cc9e6", "b6dcf2-6a9fd1", "86b9e3-3d6fab", "4f82bd-1d3a6a"), 8),
    ("Citrus", ["fff6c2", "ffd86b"], L("ffe25a-ffa21f", "ffb12e-f2661b", "ff7a2f-d62e3c", "e0405a-7d1452"), 32),
    ("Graphite", ["5a5d66", "2a2c33"], L("6e727d-32343c", "4a4d57-1d1f26", "363943-101116", "23252c-06070a"), -22),
    ("Lagoon", ["c9fff2", "77e8dc"], L("4fe0cf-0fa3a8", "17b6c0-0b6a93", "0f7fa6-12397a", "25478f-0b1440"), -10),
    ("Rosewater", ["fff1ee", "ffd3dc"], L("ffc2cf-f58aa8", "ff9fbc-d35f9a", "e47ab0-8c4a9e", "9a5cae-3b2a6e"), 40),
]

LAND = [
    ("Morning Ridge", dict(sky=["8fb8e8", "f7cfc0", "ffe8c9"], sun=(0.7, 0.42, 0.06, "fff1cf"), far="9d8fb8", near="1f2547")),
    ("Alpine Dusk", dict(sky=["1d2a5e", "7a5a92", "f29a7a"], sun=(0.28, 0.48, 0.07, "ffd9a0"), far="6b5785", near="120f2a", sharp=True)),
    ("Misty Pines", dict(sky=["b9d2cf", "dfeae2", "f2f4ea"], sun=(0.6, 0.30, 0.05, "ffffff"), far="8fb0a8", near="163a36", count=6)),
    ("Red Desert", dict(sky=["5aa6d6", "bfe0ea", "ffe3bd"], sun=(0.22, 0.24, 0.05, "fff7df"), far="d9895f", near="5e2015", horizon=0.62)),
    ("Still Bay", dict(sky=["2b4a7f", "c5789a", "ffc07f"], sun=(0.5, 0.50, 0.085, "ffe3b0"), far="7d5c86", near="241c45", water="3a3566", count=3, horizon=0.60)),
    ("Blue Harbour", dict(sky=["5e93d1", "a8cdee", "e8f3fb"], sun=(0.75, 0.28, 0.05, "ffffff"), far="7ea6cf", near="1c3f66", water="2d5f8c", count=3, horizon=0.60)),
    ("Snow Line", dict(sky=["4d7fc0", "a9c9e8", "eef4fb"], sun=(0.3, 0.26, 0.045, "ffffff"), far="d9e6f5", near="2a4368", sharp=True)),
    ("Olive Hills", dict(sky=["a9d3f0", "e3f1ee", "fff4d2"], sun=(0.78, 0.36, 0.06, "fff6c8"), far="b7cf8a", near="2f5a2b", horizon=0.60)),
    ("Ember Coast", dict(sky=["2a1538", "a62f55", "ff8a3d"], sun=(0.64, 0.52, 0.10, "ffc45e"), far="8a2d55", near="1a0a20", water="4a1b3e", count=3, horizon=0.61, sharp=True)),
    ("Lilac Valley", dict(sky=["9aa3e6", "d9bdea", "ffe1e6"], sun=(0.42, 0.40, 0.055, "fff4ee"), far="a996d4", near="2e2460", count=6)),
]

NIGHT = [
    ("Green Aurora", dict(sky=["030716", "08202e", "0d3440"], aurora=("3dffa8", "1fb6c9"))),
    ("Violet Aurora", dict(sky=["070519", "1a0f3c", "2c1f57"], aurora=("b06bff", "3fd5ff"))),
    ("Rose Aurora", dict(sky=["0a0616", "231036", "3a1c48"], aurora=("ff5fa8", "7dffb0"))),
    ("Full Moon", dict(sky=["050a1f", "14285a", "2f4a80"], moon=(0.68, 0.24, 0.13, "f4f1e4"), count=500)),
    ("Harvest Moon", dict(sky=["0c0a1c", "2b1c3e", "7a3f3a"], moon=(0.34, 0.50, 0.19, "ffc37a"), count=350)),
    ("Milky Way", dict(sky=["02030a", "0a1030", "1b2450"], nebula=("8a7bd8", "d98f9a"), count=2600)),
    ("Deep Field", dict(sky=["010208", "050a1c", "0a1530"], nebula=("2f7fd0", "8b3fc0", "2fb0a0"), count=2200, ridge=1.3)),
    ("Crimson Nebula", dict(sky=["08020a", "1c0616", "2a0a20"], nebula=("e0466a", "f08a3c"), count=1800, ridge=1.3)),
    ("Quiet Peaks", dict(sky=["0b1433", "223766", "56709c"], moon=(0.22, 0.18, 0.055, "eef4ff"), land_color="0a1226", ridge=0.76, count=700)),
    ("Polar Night", dict(sky=["020b16", "07303c", "1a5a5c"], aurora=("7affd0",), moon=(0.8, 0.14, 0.045, "f0fbff"), ridge=0.80)),
]

# x, y (fraction of height), half width, half height, corner radius, turn
GLASS = [
    ("Bubbles", ["7cc8ff", "b79bff", "ff9ac2", "ffd08a"], [(.30, .24, .26, .26, .26, 0), (.76, .48, .33, .33, .33, 0), (.28, .73, .21, .21, .21, 0), (.80, .86, .14, .14, .14, 0)]),
    ("Pills", ["0f4c9c", "17a2b8", "5ee0a0", "f7e27a"], [(.45, .24, .52, .14, .14, -24), (.60, .50, .55, .15, .15, -24), (.40, .76, .50, .13, .13, -24)]),
    ("Panes", ["ff6f61", "ff9e4f", "d94f8c", "4b2a7b"], [(.38, .34, .34, .46, .09, -12), (.64, .66, .34, .46, .09, 10)]),
    ("Lens", ["101b4a", "3b3fa8", "b0489b", "ff8a5c"], [(.5, .50, .42, .42, .42, 0)]),
    ("Frost", ["e8f4ff", "cfd9ff", "f1e3ff", "d8fbf2"], [(.34, .30, .30, .30, .12, 18), (.68, .58, .33, .33, .14, -14), (.32, .82, .24, .24, .10, 30)]),
    ("Ribbons", ["06101f", "0d3b66", "1f8a70", "bfdb38"], [(.3, .5, .11, 1.0, .11, 28), (.64, .5, .09, 1.0, .09, 28), (.92, .5, .06, 1.0, .06, 28)]),
    ("Orbit", ["1a0b2e", "4a1a6b", "c2367a", "ffb05c"], [(.5, .40, .40, .40, .40, 0), (.72, .56, .20, .20, .20, 0), (.24, .66, .12, .12, .12, 0)]),
    ("Mosaic", ["ffdd67", "ff8066", "c04cfd", "3f7cff"], [(x, y, .21, .21, .09, 0) for x, y in ((.27, .28), (.73, .28), (.27, .50), (.73, .50), (.27, .72), (.73, .72))]),
    ("Tide Glass", ["002b45", "015c80", "28a7b8", "a8efe0"], [(.15, .72, .62, .62, .62, 0), (.95, .34, .48, .48, .48, 0)]),
    ("Smoke Glass", ["0b0c10", "23262f", "4a4f5e", "15161c"], [(.66, .28, .40, .40, .40, 0), (.30, .64, .48, .20, .20, -34)]),
]

SOFT = [
    ("Peach Sky", ["ffd9b8", "ffb3a7", "ffc9de", "fff0d0"]),
    ("Mint Air", ["d9fff0", "b5f0e2", "cde9ff", "f2ffd9"]),
    ("Lavender Mist", ["e9ddff", "cfd0ff", "ffdcf3", "e4ecff"]),
    ("Sunburst", ["ffcc33", "ff7a33", "ff3d6e", "ffa928"]),
    ("Electric", ["2b2bff", "8a2bff", "ff2bb5", "17b8ff"]),
    ("Deep Sea", ["021a3a", "04506b", "0b8f8a", "061c4d"]),
    ("Berry", ["3a0646", "8e1262", "e0407b", "4b127a"]),
    ("Forest Floor", ["08231a", "1f5c38", "8aa33a", "0d3a33"]),
    ("Midnight Ink", ["04040c", "131a45", "2a1650", "070a1f"]),
    ("Candy", ["ff9ad5", "9ad7ff", "fff29a", "b9a0ff"]),
]


def recipes():
    out = []

    def add(category, name, fn):
        out.append((name.lower().replace(" ", "-"), name, category, fn))

    for i, (name, sky, layers, angle) in enumerate(FLOW):
        add("Flow", name, (flow, dict(seed=101 + i, sky=sky, layers=layers, angle=angle)))
    for i, (name, kw) in enumerate(LAND):
        add("Landscapes", name, (land, dict(seed=201 + i * 11, **kw)))
    for i, (name, kw) in enumerate(NIGHT):
        add("Night Sky", name, (night, dict(seed=401 + i * 7, **kw)))
    for i, (name, colors, shapes) in enumerate(GLASS):
        add("Glass", name, (glass, dict(seed=501 + i, colors=colors, shapes=shapes)))
    for i, (name, colors) in enumerate(SOFT):
        add("Colour", name, (soft, dict(seed=601 + i, colors=colors)))
    return out


def is_dark(img):
    """Whether white titles read better: judged where the Start Page puts its text."""
    part = img[int(H * 0.05):int(H * 0.75):8, ::8]
    lin = part ** 2.2
    return bool((lin @ np.array([0.2126, 0.7152, 0.0722], np.float32)).mean() < 0.25)


def render(job):
    index, out = job
    ident, name, category, (fn, kw) = recipes()[index]
    img = np.clip(fn(**kw), 0, 1).astype(np.float32)
    rng = np.random.default_rng(index)
    dither = (rng.random((H, W), np.float32) - rng.random((H, W), np.float32))[..., None]
    pixels = Image.fromarray(np.clip(img * 255 + dither * 0.6 + 0.5, 0, 255).astype(np.uint8))
    pixels.save(out / "full" / f"{ident}.webp", quality=90, method=5)
    pixels.resize((300, 650), Image.LANCZOS).save(out / "thumb" / f"{ident}.webp", quality=82, method=5)
    print(ident, flush=True)
    return dict(id=ident, name=name, category=category, dark=is_dark(img),
                bytes=(out / "full" / f"{ident}.webp").stat().st_size)


def main():
    out = Path(sys.argv[1])
    (out / "full").mkdir(parents=True, exist_ok=True)
    (out / "thumb").mkdir(parents=True, exist_ok=True)
    only = sys.argv[2:]
    jobs = [(i, out) for i, r in enumerate(recipes()) if not only or r[0] in only]
    with Pool(3) as pool:
        entries = pool.map(render, jobs, chunksize=1)
    if not only:
        (out / "catalog.json").write_text(json.dumps({"wallpapers": entries}, indent=1) + "\n")


if __name__ == "__main__":
    main()
