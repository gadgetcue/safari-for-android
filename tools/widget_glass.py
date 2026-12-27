"""Draws the Liquid Glass nine-patches behind the Home Screen widgets.

A widget cannot see or blur the wallpaper, so the glass is painted: a see-through tint,
a bright rim lit from above, a soft glow just inside the edge where real glass would bend
light, and a thin shaded line that gives it depth.

Run from the repository root: python3 tools/widget_glass.py  (needs numpy and Pillow)
"""
import os
import numpy as np
from PIL import Image

RES = "app/src/main/res"
S = 3  # xxhdpi

# name: (corner radius dp, width dp, height dp of the undivided image, is the widget pane, glow scale)
# The pill is exactly as tall as the layouts draw it (44dp) with half that as its radius, and only
# stretches sideways, so its ends stay true semicircles.
SHAPES = {"widget_bg": (28, 62, 62, True, 1.0), "widget_pill": (22, 46, 44, False, 0.55), "widget_circle": (22, 44, 44, False, 0.55)}
# theme: (tint rgb, widget alpha, inner control rgb, inner alpha, rim, glow, shade)
THEMES = {
    "": ((250, 251, 255), 0.78, (255, 255, 255), 0.46, 1.0, 0.55, 0.10),
    "-night": ((28, 30, 38), 0.72, (255, 255, 255), 0.11, 0.62, 0.20, 0.28),
}


def over(rgb, a, top_rgb, top_a):
    out_a = top_a + a * (1 - top_a)
    out = (np.array(top_rgb, float) * top_a[..., None] + rgb * (a * (1 - top_a))[..., None]) / np.maximum(out_a, 1e-6)[..., None]
    return out, out_a


def draw(radius, width, height, base_rgb, base_a, rim, glow, shade):
    w, h, r = width * S, height * S, radius * S
    y, x = np.mgrid[0:h, 0:w] + 0.5
    # Signed distance to the rounded square, and the outward direction of its edge
    px, py = x - w / 2, y - h / 2
    qx, qy = np.abs(px) - (w / 2 - r), np.abs(py) - (h / 2 - r)
    ox, oy = np.maximum(qx, 0), np.maximum(qy, 0)
    length = np.hypot(ox, oy)
    dist = length + np.minimum(np.maximum(qx, qy), 0) - r
    corner = length > 0
    nx = np.where(corner, ox / np.maximum(length, 1e-6), (qx > qy).astype(float)) * np.sign(px)
    ny = np.where(corner, oy / np.maximum(length, 1e-6), (qx <= qy).astype(float)) * np.sign(py)
    inside = np.clip(0.5 - dist, 0, 1)
    depth = np.maximum(-dist, 0) / S  # dp in from the edge
    # Light falls from above and a little to the left, and leaves through the far edge
    facing = nx * -0.5 + ny * -0.866
    lit = np.clip(facing, 0, 1) ** 2 + 0.6 * np.clip(-facing, 0, 1) ** 2

    rgb = np.zeros((h, w, 3)) + base_rgb
    a = np.full((h, w), float(base_a))
    fade = np.clip(1 - depth / 14, 0, 1) ** 2  # reaches zero before the stretched middle
    rgb, a = over(rgb, a, (255, 255, 255), glow * fade * (0.25 + 0.75 * lit))
    groove = np.exp(-((depth - 2.2) / 0.9) ** 2)
    rgb, a = over(rgb, a, (10, 20, 45), shade * groove * (1 - 0.7 * lit))
    edge = np.clip(1.6 - depth, 0, 1)
    rgb, a = over(rgb, a, (255, 255, 255), np.clip(rim * edge * (0.28 + 0.9 * lit), 0, 1))
    return np.dstack([rgb, a * inside * 255]).clip(0, 255).round().astype(np.uint8)


def nine_patch(img):
    """Splits the image at its middle and marks that pixel as the only part that stretches."""
    h, w = img.shape[:2]
    out = np.zeros((h + 2, w + 2, 4), np.uint8)
    out[1:-1, 1:-1] = img
    black = (0, 0, 0, 255)
    out[0, w // 2 + 1] = out[h // 2 + 1, 0] = black
    out[-1, 1:-1] = out[1:-1, -1] = black  # content may use the whole area
    return out


for theme, (tint, alpha, inner, inner_alpha, rim, glow, shade) in THEMES.items():
    folder = f"{RES}/drawable{theme}-xxhdpi"
    os.makedirs(folder, exist_ok=True)
    for name, (radius, width, height, is_widget, glow_scale) in SHAPES.items():
        base = (tint, alpha) if is_widget else (inner, inner_alpha)
        img = draw(radius, width, height, base[0], base[1], rim, glow * glow_scale, shade * (1.0 if is_widget else 0.5))
        file = f"{folder}/{name}_glass" if name == "widget_bg" else f"{folder}/{name}"
        if name == "widget_circle":  # fixed size, so a plain picture
            Image.fromarray(img, "RGBA").save(file + ".png")
        else:
            Image.fromarray(nine_patch(img), "RGBA").save(file + ".9.png")
