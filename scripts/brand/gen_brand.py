#!/usr/bin/env python3
"""Generates every Trove brand asset from one gem definition and one font, so nothing is drawn twice.

Needs: python3, fonttools, Pillow, and `iconutil` (macOS) for the desktop .icns.
Font: Space Grotesk Bold (SIL OFL). Pass its path in SPACE_GROTESK_BOLD, or put it at the default below.

Writes:
  docs/media/brand/*.svg                         wordmark (light, dark), icon, favicon
  cmp-android/src/main/res/...                   adaptive icon (vector), monochrome layer, launcher colour
  cmp-ios/iosApp/Assets.xcassets/AppIcon...      1024 square icon
  cmp-desktop/appicon/ and src/jvmMain/resources   png, ico, icns
  cmp-web/src/wasmJsMain/resources/              favicon.svg, apple-touch-icon.png, icon-512.png
  cmp-brand/.../brand/WordmarkData.kt            the wordmark outlines and gem facets for Compose
Re-run after changing GEM, TEAL or the font. Output is deterministic.
"""
import os, subprocess, shutil, sys
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from PIL import Image, ImageDraw

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
FONT = os.environ.get("SPACE_GROTESK_BOLD", os.path.expanduser("~/.cache/trove-fonts/SpaceGrotesk-Bold.ttf"))
TEAL, TEAL_NIGHT = "#0B6B63", "#4FD1C0"
INK_DAY, INK_NIGHT = "#1B1A17", "#ECEAE3"

# Gem in the 108 by 108 adaptive-icon viewport, already lifted so it is optically centred.
T1, T2, L, R, C, M = (38, 33), (70, 33), (28, 47), (80, 47), (54, 75), (54, 47)
FACETS = [  # (points, fill)
    ([T1, T2, M], "#FFD479"),
    ([T1, M, L], "#F2B84B"),
    ([T2, R, M], "#E39F2B"),
    ([L, M, C], "#D98E1F"),
    ([M, R, C], "#B87414"),
]
OUTLINE = [T1, T2, R, C, L]


def fmt(v):
    s = f"{v:.2f}".rstrip("0").rstrip(".")
    return s if s != "-0" else "0"


def poly_d(pts, dx=0.0, dy=0.0, s=1.0):
    return "M" + " L".join(f"{fmt(x * s + dx)},{fmt(y * s + dy)}" for x, y in pts) + " Z"


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        f.write(text)


def gem_svg_group(dx=0.0, dy=0.0, s=1.0):
    return "".join(f'<path d="{poly_d(p, dx, dy, s)}" fill="{c}"/>' for p, c in FACETS)


def icon_svg(size, bg, scale, rounded):
    # gem box is 52 x 42 in the 108 viewport; centre it on the tile
    cx, cy = 54.0, 54.0
    s = scale * size / 108.0
    dx, dy = size / 2 - cx * s, size / 2 - cy * s
    rx = size * 0.225 if rounded else 0
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}" viewBox="0 0 {size} {size}">'
            f'<rect width="{size}" height="{size}" rx="{fmt(rx)}" fill="{bg}"/>{gem_svg_group(dx, dy, s)}</svg>\n')


def raster(size, bg, scale, rounded, out):
    k = 4
    S = size * k
    img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    rgb = lambda h: tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
    if rounded:
        d.rounded_rectangle([0, 0, S - 1, S - 1], radius=int(S * 0.225), fill=rgb(bg))
    else:
        d.rectangle([0, 0, S, S], fill=rgb(bg))
    s = scale * S / 108.0
    dx, dy = S / 2 - 54 * s, S / 2 - 54 * s
    for pts, c in FACETS:
        d.polygon([(x * s + dx, y * s + dy) for x, y in pts], fill=rgb(c))
    img = img.resize((size, size), Image.LANCZOS)
    os.makedirs(os.path.dirname(out), exist_ok=True)
    img.save(out)
    return img


def wordmark():
    font = TTFont(FONT)
    gs = font.getGlyphSet()
    cmap = font.getBestCmap()
    upm = font["head"].unitsPerEm
    xh = font["OS/2"].sxHeight
    tracking = -0.01 * upm
    x = 0.0
    parts = []   # (glyph path d)
    gem_box = None
    for ch in "trove":
        name = cmap[ord(ch)]
        adv = gs[name].width
        if ch == "o":
            # the gem is wider than the round o it replaces; centre it in the same advance, a touch larger
            h = xh * 1.04
            w = h * 52 / 42
            gx = x + 0.075 * upm
            gem_box = (gx, w, h)
            x += 0.075 * upm + w + 0.015 * upm + tracking
            continue
        pen = SVGPathPen(gs, ntos=fmt)
        tp = TransformPen(pen, (1, 0, 0, -1, x, 0))  # flip Y, baseline at 0
        gs[name].draw(tp)
        parts.append(pen.getCommands())
        x += adv + tracking
    width = x - tracking
    top = -max(font["OS/2"].sCapHeight, xh * 1.04) * 1.04
    bottom = upm * 0.06
    gx, gw, gh = gem_box
    # gem sits on the baseline, grows upward
    gs_scale = gw / 52.0
    return parts, (gx, gw, gh, gs_scale), width, top, bottom, upm


def main():
    if not os.path.exists(FONT):
        sys.exit(f"Space Grotesk Bold not found at {FONT}; set SPACE_GROTESK_BOLD")
    # --- wordmark ---
    parts, (gx, gw, gh, gsc), width, top, bottom, upm = wordmark()
    letters_d = " ".join(parts)
    gem_x0, gem_y0 = 28.0, 33.0   # gem bbox origin in the 108 viewport
    gem_dx = gx - gem_x0 * gsc
    gem_dy = -gh - gem_y0 * gsc   # bbox top at -gh, bottom at 0
    pad = 0.12 * upm
    vb = (-pad, top - pad, width + 2 * pad, (bottom - top) + 2 * pad)
    for mode, ink in (("light", INK_DAY), ("dark", INK_NIGHT)):
        svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{fmt(vb[0])} {fmt(vb[1])} {fmt(vb[2])} {fmt(vb[3])}" '
               f'role="img" aria-label="Trove"><path d="{letters_d}" fill="{ink}"/>'
               f'<g transform="translate({fmt(gem_dx)} {fmt(gem_dy)}) scale({fmt(gsc)})">{gem_svg_group()}</g></svg>\n')
        write(f"{ROOT}/docs/media/brand/trove-wordmark-{mode}.svg", svg)

    words = letters_d.split(' ')
    chunks, cur = [], ''
    for w in words:
        if len(cur) + len(w) + 1 > 100:
            chunks.append(cur); cur = ''
        cur += w + ' '
    chunks.append(cur.rstrip())
    letters_kt = ' +\n'.join('        "' + c + '"' for c in chunks)
    facets = "\n".join('            "' + " ".join(f"{x},{y}" for x, y in p) + '" to 0xFF' + c[1:] + 'L,' for p, c in FACETS)
    kt = f'''package com.pandalai.trove.brand

/** Generated by scripts/brand/gen_brand.py from Space Grotesk Bold (SIL OFL). Do not edit; re-run the script. */
internal object WordmarkData {{
    const val LETTERS =
{letters_kt}
    const val VIEW_X = {fmt(vb[0])}f
    const val VIEW_Y = {fmt(vb[1])}f
    const val VIEW_W = {fmt(vb[2])}f
    const val VIEW_H = {fmt(vb[3])}f
    const val GEM_DX = {fmt(gem_dx)}f
    const val GEM_DY = {fmt(gem_dy)}f
    const val GEM_SCALE = {fmt(gsc)}f

    /** The gem in its own 108 by 108 viewport: polygon points as "x,y x,y ..." and the fill as 0xAARRGGBB. */
    val FACETS: List<Pair<String, Long>> =
        listOf(
{facets}
        )
}}
'''
    write(f"{ROOT}/cmp-brand/src/commonMain/kotlin/com/pandalai/trove/brand/WordmarkData.kt", kt)

    # --- icon svgs ---
    write(f"{ROOT}/docs/media/brand/trove-icon.svg", icon_svg(512, TEAL, 1.3, True))
    write(f"{ROOT}/cmp-web/src/wasmJsMain/resources/favicon.svg", icon_svg(64, TEAL, 1.3, True))

    # --- android adaptive icon ---
    res = f"{ROOT}/cmp-android/src/main/res"
    fg = ['<?xml version="1.0" encoding="utf-8"?>',
          '<!-- Generated by scripts/brand/gen_brand.py. The gem sits inside the 66dp safe zone of the 108dp viewport. -->',
          '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" '
          'android:viewportWidth="108" android:viewportHeight="108">']
    for pts, c in FACETS:
        fg.append(f'    <path android:fillColor="{c}" android:pathData="{poly_d(pts)}"/>')
    fg.append('</vector>\n')
    write(f"{res}/drawable/ic_launcher_foreground.xml", "\n".join(fg))
    write(f"{res}/drawable/ic_launcher_monochrome.xml",
          '<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated by scripts/brand/gen_brand.py. -->\n'
          '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" '
          'android:viewportWidth="108" android:viewportHeight="108">\n'
          f'    <path android:fillColor="#FF000000" android:pathData="{poly_d(OUTLINE)}"/>\n</vector>\n')
    write(f"{res}/values/ic_launcher_background.xml",
          f'<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">{TEAL}</color>\n</resources>\n')
    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_launcher_background"/>\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground"/>\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome"/>\n'
                '</adaptive-icon>\n')
    write(f"{res}/mipmap-anydpi-v26/ic_launcher.xml", adaptive)
    write(f"{res}/mipmap-anydpi-v26/ic_launcher_round.xml", adaptive)

    # --- ios ---
    ios = f"{ROOT}/cmp-ios/iosApp/Assets.xcassets"
    raster(1024, TEAL, 1.3, False, f"{ios}/AppIcon.appiconset/icon-1024.png")
    write(f"{ios}/AppIcon.appiconset/Contents.json",
          '{\n  "images" : [\n    { "filename" : "icon-1024.png", "idiom" : "universal", "platform" : "ios", "size" : "1024x1024" }\n  ],\n'
          '  "info" : { "author" : "xcode", "version" : 1 }\n}\n')
    write(f"{ios}/Contents.json", '{\n  "info" : { "author" : "xcode", "version" : 1 }\n}\n')

    # --- desktop ---
    dt = f"{ROOT}/cmp-desktop/appicon"
    base = raster(1024, TEAL, 1.3, True, f"{dt}/trove-1024.png")
    base.resize((512, 512), Image.LANCZOS).save(f"{dt}/trove.png")
    os.makedirs(f"{ROOT}/cmp-desktop/src/jvmMain/resources", exist_ok=True)
    shutil.copy(f"{dt}/trove.png", f"{ROOT}/cmp-desktop/src/jvmMain/resources/trove.png")
    os.remove(f"{dt}/trove-1024.png")
    base.resize((256, 256), Image.LANCZOS).save(f"{dt}/trove.ico", sizes=[(16, 16), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
    iconset = f"{dt}/trove.iconset"
    os.makedirs(iconset, exist_ok=True)
    for sz in (16, 32, 128, 256, 512):
        raster(sz, TEAL, 1.3, True, f"{iconset}/icon_{sz}x{sz}.png")
        raster(sz * 2, TEAL, 1.3, True, f"{iconset}/icon_{sz}x{sz}@2x.png")
    if shutil.which("iconutil"):
        subprocess.run(["iconutil", "-c", "icns", iconset, "-o", f"{dt}/trove.icns"], check=True)
    shutil.rmtree(iconset)

    # --- web ---
    web = f"{ROOT}/cmp-web/src/wasmJsMain/resources"
    raster(180, TEAL, 1.3, False, f"{web}/apple-touch-icon.png")
    raster(512, TEAL, 1.3, True, f"{web}/icon-512.png")
    print("brand assets written")


if __name__ == "__main__":
    main()
