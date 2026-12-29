#!/usr/bin/env python3
"""Draws the Android TV home screen banner from the launcher icon's own vector layers.

Run from the repository root; needs Playwright with Chromium.
"""
import pathlib
import xml.etree.ElementTree as ET
from playwright.sync_api import sync_playwright

A = "{http://schemas.android.com/apk/res/android}"
RES = pathlib.Path("app/src/main/res")


def svg_paths(name):
    out, defs = [], []
    root = ET.parse(RES / "drawable" / name).getroot()
    for i, path in enumerate(root.findall("path")):
        a = lambda key, default=None: path.get(A + key, default)
        fill = a("fillColor", "none")
        gradient = path.find(".//gradient")
        if gradient is not None:
            g = lambda key: gradient.get(A + key)
            fill = f"url(#{name[:-4]}{i})"
            stops = "".join(
                f'<stop offset="{s.get(A + "offset")}" stop-color="{s.get(A + "color")}"/>'
                for s in gradient.findall("item")
            )
            defs.append(
                f'<linearGradient id="{name[:-4]}{i}" gradientUnits="userSpaceOnUse" x1="{g("startX")}" '
                f'y1="{g("startY")}" x2="{g("endX")}" y2="{g("endY")}">{stops}</linearGradient>'
            )
        out.append(
            f'<path d="{a("pathData")}" fill="{fill}" fill-opacity="{a("fillAlpha", 1)}" '
            f'stroke="{a("strokeColor", "none")}" stroke-width="{a("strokeWidth", 0)}" '
            f'stroke-opacity="{a("strokeAlpha", 1)}" stroke-linecap="{a("strokeLineCap", "butt")}"/>'
        )
    return f"<defs>{''.join(defs)}</defs>{''.join(out)}"


html = f"""<body style="margin:0;width:320px;height:180px;display:flex;align-items:center;justify-content:center;
gap:6px;background:linear-gradient(#ffffff,#eef0f4);font:600 46px Inter,sans-serif;letter-spacing:-1px;color:#0b0b0f">
<svg width="132" height="132" viewBox="18 18 72 72">{svg_paths("ic_launcher_foreground.xml")}</svg>
<span style="margin-right:22px">Safari</span></body>"""

with sync_playwright() as p:
    browser = p.chromium.launch()
    page = browser.new_page(viewport={"width": 320, "height": 180}, device_scale_factor=2)
    page.set_content(html)
    page.screenshot(path=str(RES / "drawable-xhdpi" / "tv_banner.png"))
    browser.close()
