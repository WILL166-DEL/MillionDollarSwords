#!/usr/bin/env python3
"""Draws the sell counter, the golden tooltip and the mod icon. Sword textures come from make_models.py.
Run from the project folder:  python tools/make_textures.py
Needs Pillow (pip install pillow). Change the colours or shapes below, run it again, rebuild."""
import json
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/milliondollarswords"


def rgb(value, alpha=255):
    return (value >> 16 & 255, value >> 8 & 255, value & 255, alpha)


def shade(color, amount):
    """amount > 0 lightens, amount < 0 darkens."""
    target = 255 if amount > 0 else 0
    return tuple(int(c + (target - c) * abs(amount)) for c in color[:3]) + (255,)


def save(img, path):
    target = ROOT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    img.save(target)


# ---- shop block -------------------------------------------------------------

DOLLAR = [".###.", "#.#..", ".###.", "..#.#", ".###."]


def make_block():
    rng = random.Random(7)
    planks = Image.new("RGBA", (16, 16))
    for x in range(16):
        for y in range(16):
            tone = -0.35 if y % 4 == 3 else rng.uniform(-0.08, 0.08)
            planks.putpixel((x, y), shade(rgb(0x7A5230), tone))
    save(planks, "textures/block/sword_shop_bottom.png")

    top = planks.copy()
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15):
                top.putpixel((x, y), rgb(0xE0A526))
            elif 2 <= x <= 13 and 2 <= y <= 13:
                top.putpixel((x, y), shade(rgb(0x1F7A42), rng.uniform(-0.06, 0.06)))
    for row, line in enumerate(DOLLAR):
        for col, mark in enumerate(line):
            if mark == "#":
                top.putpixel((5 + col, 5 + row), rgb(0xFFD84D))
    for y in (4, 10):
        top.putpixel((7, y), rgb(0xFFD84D))
    save(top, "textures/block/sword_shop_top.png")

    side = planks.copy()
    for x in range(16):
        for y in range(4):  # striped awning
            if y < 3 or x % 4 < 2:
                side.putpixel((x, y), rgb(0x2FA85A if x % 4 < 2 else 0xF4EFE6))
    for i in range(7):  # a small sword on the front
        side.putpixel((5 + i, 13 - i), rgb(0xE8F4F8 if i > 1 else 0x3E2A18))
    for x, y in ((5, 11), (6, 11), (7, 12), (7, 13)):
        side.putpixel((x, y), rgb(0xFFC61A))
    save(side, "textures/block/sword_shop_side.png")


# ---- tooltip frame and icon ---------------------------------------------------

def make_tooltip():
    size = 100
    background = Image.new("RGBA", (size, size))
    frame = Image.new("RGBA", (size, size))
    for x in range(size):
        for y in range(size):
            edge = min(x, y, size - 1 - x, size - 1 - y)
            corner = (x in (8, size - 9)) and (y in (8, size - 9))
            if edge >= 8 and not corner:
                background.putpixel((x, y), (14, 26, 16, 244))
            mix = y / size
            gold = tuple(int(a + (b - a) * mix) for a, b in zip((255, 214, 64), (85, 255, 127)))
            if edge == 9:
                frame.putpixel((x, y), gold + (255,))
            elif edge in (7, 8) and not corner:
                frame.putpixel((x, y), gold + (70 if edge == 8 else 35,))
    for x, y in ((9, 9), (size - 10, 9), (9, size - 10), (size - 10, size - 10)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            frame.putpixel((x + dx, y + dy), (255, 255, 255, 255))
    for name, img, border in (("background", background, 11), ("frame", frame, 12)):
        save(img, f"textures/gui/sprites/tooltip/million_{name}.png")
        meta = {"gui": {"scaling": {"type": "nine_slice", "width": size, "height": size, "border": border, "stretch_inner": True}}}
        (ROOT / f"textures/gui/sprites/tooltip/million_{name}.png.mcmeta").write_text(json.dumps(meta, indent=2) + "\n")


def make_icon():
    icon = Image.new("RGBA", (128, 128), rgb(0x123D24))
    for x in range(128):
        for y in range(128):
            if min(x, y, 127 - x, 127 - y) < 6:
                icon.putpixel((x, y), rgb(0xFFC61A))
    art = Image.open(ROOT / "textures/item/million_dollar_sword.png").resize((128, 128), Image.NEAREST)
    icon.alpha_composite(art, (0, 0))
    save(icon, "icon.png")


if __name__ == "__main__":
    make_block()
    make_tooltip()
    make_icon()
    print("Textures written to", ROOT)
