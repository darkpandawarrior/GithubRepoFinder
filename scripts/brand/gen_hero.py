#!/usr/bin/env python3
"""Builds docs/media from the Roborazzi baselines in cmp-shared/screenshots: picks the README set, shrinks it, and composes hero.png.

Needs Pillow. Run after `./gradlew :cmp-shared:recordRoborazziJvm`. The hero is four phones over warm stone: day on the left,
night on the right. The shots are renders of the real screens (the same code the apps run), not mock-ups.
"""
import os, shutil
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
SRC = f"{ROOT}/cmp-shared/screenshots"
SHOTS = f"{ROOT}/docs/media/shots"
OUT = f"{ROOT}/docs/media/hero.png"
STONE_DAY, STONE_NIGHT = (246, 244, 239), (18, 19, 17)
PICK = [
    "discover-light", "repo-kept-light", "trove-light", "compare-light", "discover-offline-light", "repo-offline-light",
    "discover-dark", "repo-kept-dark", "trove-dark",
    "desktop-trove-light", "desktop-trove-dark", "desktop-discover-light", "desktop-repo-dark",
]


def shrink(src, dst):
    im = Image.open(src).convert("RGB")
    im.quantize(colors=160, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(dst, optimize=True)


def framed(im, radius, border):
    w, h = im.size
    pad = 40
    canvas = Image.new("RGBA", (w + 2 * pad, h + 2 * pad), (0, 0, 0, 0))
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle([pad, pad + 14, pad + w, pad + h + 14], radius, fill=(0, 0, 0, 90))
    canvas.alpha_composite(shadow.filter(ImageFilter.GaussianBlur(18)))
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, w - 1, h - 1], radius, fill=255)
    body = im.convert("RGBA")
    body.putalpha(mask)
    canvas.alpha_composite(body, (pad, pad))
    ImageDraw.Draw(canvas).rounded_rectangle([pad, pad, pad + w - 1, pad + h - 1], radius, outline=border, width=3)
    return canvas


def main():
    os.makedirs(SHOTS, exist_ok=True)
    for name in PICK:
        shrink(f"{SRC}/{name}.png", f"{SHOTS}/{name}.png")
    W, H = 2400, 1260
    hero = Image.new("RGB", (W, H), STONE_DAY)
    ImageDraw.Draw(hero).rectangle([W // 2, 0, W, H], fill=STONE_NIGHT)
    slots = [("discover-light", 150), ("repo-kept-light", 650), ("trove-dark", 1250), ("repo-kept-dark", 1750)]
    for i, (name, x) in enumerate(slots):
        im = Image.open(f"{SRC}/{name}.png").convert("RGB")
        im = im.resize((round(im.width * 1010 / im.height), 1010), Image.LANCZOS)
        fr = framed(im, 46, (216, 211, 197) if name.endswith("light") else (52, 53, 47))
        hero.paste(fr, (x, 100 + (70 if i % 2 else 0)), fr)
    hero = hero.resize((1800, 945), Image.LANCZOS)
    hero.quantize(colors=200, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(OUT, optimize=True)


if __name__ == "__main__":
    main()
