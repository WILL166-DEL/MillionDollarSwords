#!/usr/bin/env python3
"""Draws every texture in the mod. Run from the project folder:  python tools/make_textures.py
Needs Pillow (pip install pillow). Change the colours or shapes below, run it again, rebuild."""
import json
import math
import random
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/milliondollarswords"
N = 32  # swords are 32x32


def rgb(value, alpha=255):
    return (value >> 16 & 255, value >> 8 & 255, value & 255, alpha)


def shade(color, amount):
    """amount > 0 lightens, amount < 0 darkens."""
    target = 255 if amount > 0 else 0
    return tuple(int(c + (target - c) * abs(amount)) for c in color[:3]) + (255,)


def sword(name, blade, guard, grip, *, tip=30.0, width=1.7, guard_at=11.0, guard_width=5.0,
          outline=0x15121A, taper=4.0, width_fn=None, color_fn=None, bend=0.0, gem=None, extras=None):
    """The sword runs from bottom-left (0) to top-right. 'along' is distance up the diagonal, 'side' is distance from it."""
    img = Image.new("RGBA", (N, N))
    solid = {}
    diagonal = math.sqrt(2)

    for px in range(N):
        for py in range(N):
            x, y = px + 0.5, N - py - 0.5
            along = (x + y) / diagonal * (31 / 44) + 0.5   # 0..32 up the diagonal
            side = (x - y) / diagonal
            color = None

            if guard_at < along <= tip:
                offset = side - bend * ((along - guard_at) / (tip - guard_at)) ** 2
                half = width_fn(along) if width_fn else width
                half = min(half, max(0.0, (tip - along) / taper * half + 0.35))
                if abs(offset) <= half:
                    base = rgb(color_fn(along, offset) if color_fn else blade)
                    edge = offset / max(half, 0.01)
                    color = shade(base, -0.28 if edge > 0.35 else 0.35 if edge < -0.35 else 0.0)
            if abs(along - guard_at) <= 1.0 and abs(side) <= guard_width:
                color = shade(rgb(guard), 0.3 if side < 0 else -0.15)
            if 3.6 < along < guard_at - 1.0 and abs(side) <= 1.1:
                color = shade(rgb(grip), 0.15 if int(along * 1.2) % 2 else -0.2)
            if (along - 3.0) ** 2 + side ** 2 <= 3.2:
                color = shade(rgb(guard), 0.15)
            if gem is not None and (along - guard_at) ** 2 + side ** 2 <= 2.2:
                color = shade(rgb(gem), 0.25 if side < 0 else 0.0)

            if color:
                solid[px, py] = color

    if extras:
        extras(solid)

    for (px, py), color in solid.items():
        img.putpixel((px, py), color)

    for px in range(N):
        for py in range(N):
            if (px, py) not in solid and any((px + dx, py + dy) in solid for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                img.putpixel((px, py), rgb(outline))

    save(img, f"textures/item/{name}.png")


def save(img, path):
    target = ROOT / path
    target.parent.mkdir(parents=True, exist_ok=True)
    img.save(target)


def dot(solid, points, color):
    for point in points:
        solid[point] = rgb(color)


# ---- swords -----------------------------------------------------------------

def make_swords():
    # $10: a wobbly cardboard-brown twig with two leaves
    sword("twig_sword", 0xA9814F, 0x8A6236, 0x6B4A28, tip=27, width=1.0, guard_width=3.0, taper=2,
          width_fn=lambda a: 1.0 + 0.35 * math.sin(a * 1.7), bend=-1.2,
          extras=lambda s: (dot(s, [(17, 10), (16, 10), (16, 9)], 0x6FBF4A), dot(s, [(23, 14), (24, 14), (24, 15)], 0x58A53A)))

    # $100: slim copper with a pale speed stripe
    sword("speedy_blade", 0xE07B45, 0x8C8F99, 0x3E4450, width=1.5, guard_width=4.0, taper=6,
          color_fn=lambda a, s: 0xFFD9B8 if abs(s) < 0.4 and int(a) % 5 < 3 else 0xE07B45)

    # $1,000: dynamite red with a white TNT band, and a lit fuse at the tip
    sword("tnt_sword", 0xD9342B, 0x3A3A3A, 0x5A3A22, tip=28, width=2.9, guard_width=5.0, taper=1.2,
          color_fn=lambda a, s: (0x2A2A2A if int(a * 2 + s) % 3 == 0 else 0xF4EFE6) if 17 < a < 21.5 else 0xD9342B,
          extras=lambda s: (dot(s, [(28, 3), (29, 2)], 0x8C6B3F), dot(s, [(30, 1)], 0xFFD21F), dot(s, [(30, 2), (29, 1)], 0xFF8A1F)))

    # $10,000: ice blue with a yellow lightning bolt up the middle
    def storm(a, s):
        zigzag = 1.1 * (abs((a * 0.5) % 2 - 1) * 2 - 1)
        return 0xFFE94A if abs(s - zigzag) < 0.75 else 0x4FB4F0
    sword("storm_blade", 0x4FB4F0, 0x2E5C9A, 0x1F2F4F, width=2.3, guard_width=5.5, gem=0xFFE94A, color_fn=storm)

    # $50,000: long, thin, curved and purple
    sword("void_katana", 0x9A4DF0, 0x2B2233, 0x4B2A6B, tip=31, width=1.25, guard_width=2.6, guard_at=10, taper=5, bend=-2.4,
          color_fn=lambda a, s: 0xE9CCFF if s < -0.2 else 0x7A2FD0)

    # $100,000: near-black blade with burning edges and a black hole in the guard
    def hole(s):
        cx, cy = 10.5, 21.5
        for px in range(N):
            for py in range(N):
                d = math.hypot(px + 0.5 - cx, py + 0.5 - cy)
                if d < 2.4:
                    s[px, py] = rgb(0x07030C)
                elif d < 3.5:
                    s[px, py] = rgb(0xFF8A1F)
                elif d < 4.3:
                    s[px, py] = rgb(0xFFD27A if (px + py) % 2 else 0xC9480F)
    sword("black_hole_sword", 0x2A1838, 0x2A1838, 0x3A2A20, width=2.4, guard_at=11.5, guard_width=3.0, extras=hole,
          color_fn=lambda a, s: 0xFF8A1F if abs(s) > 1.5 or (abs(s) < 0.5 and int(a) % 4 == 0) else 0x3A2150)

    # $500,000: a huge gold-and-white greatsword with a ruby
    sword("godslayer", 0xF6EFD8, 0xE0A526, 0x7A1F2B, tip=31, width=3.6, guard_width=7.5, guard_at=11, taper=4.5, gem=0xE0243C,
          color_fn=lambda a, s: 0xE9B93A if abs(s) < 0.8 else 0xF6EFD8)

    # $1,000,000: solid gold, emerald core, diamond edge, dollar-green gem
    def million(a, s):
        if abs(s) > 2.7:
            return 0x7FF0E8
        if abs(s) < 0.8:
            return 0x2FD66B if int(a) % 4 else 0xEBFFF1
        return 0xFFC61A

    def sparkle(s):
        for cx, cy in ((6, 6), (26, 22), (13, 3)):
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                s[cx + dx, cy + dy] = rgb(0xFFFFFF if dx == dy == 0 else 0xFFE680)
    sword("million_dollar_sword", 0xFFC61A, 0xFFC61A, 0x1F7A42, tip=31, width=3.5, guard_width=7.0, guard_at=11, taper=4.5,
          gem=0x55FF7F, outline=0x5A3300, color_fn=million, extras=sparkle)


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
    art = Image.open(ROOT / "textures/item/million_dollar_sword.png").resize((96, 96), Image.NEAREST)
    icon.alpha_composite(art, (16, 16))
    save(icon, "icon.png")


if __name__ == "__main__":
    make_swords()
    make_block()
    make_tooltip()
    make_icon()
    print("Textures written to", ROOT)
