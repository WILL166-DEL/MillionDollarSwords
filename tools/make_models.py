#!/usr/bin/env python3
"""Builds the 3D in-hand sword models. Run from the project folder:  python tools/make_models.py
Needs Pillow. The JSON files also open in Blockbench (File > Open Model) if you would rather edit by hand.

Each sword stands upright along Y with its blade flat in the X direction. The hand grips it at about y = 1.
Minecraft only allows coordinates from -16 to 32."""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/milliondollarswords"
MOD = "milliondollarswords"
SHEET = 64  # texture is 64x64, split into 8x8 colour swatches


class Model:
    def __init__(self, name):
        self.name = name
        self.boxes = []
        self.colors = []

    def box(self, x0, x1, y0, y1, depth, color, glow=0, turn=None, z=8.0, x=8.0):
        """x0/x1 are measured from the middle of the sword, depth is the full thickness, turn is (axis, angle)."""
        if color not in self.colors:
            self.colors.append(color)
        element = {
            "from": [round(x + x0, 3), round(y0, 3), round(z - depth / 2, 3)],
            "to": [round(x + x1, 3), round(y1, 3), round(z + depth / 2, 3)],
        }
        if turn:
            element["rotation"] = {"origin": [round(x + (x0 + x1) / 2, 3), round((y0 + y1) / 2, 3), z], "axis": turn[0], "angle": turn[1]}
        if glow:
            element["light_emission"] = glow
            element["shade"] = False
        element["_color"] = color
        self.boxes.append(element)

    def wide(self, half, y0, y1, depth, color, **kw):
        self.box(-half, half, y0, y1, depth, color, **kw)

    def grip(self, y0, y1, wrap, band, width=0.75):
        """A handle with raised bands."""
        self.wide(width, y0, y1, width * 2, wrap)
        y = y0 + 0.4
        while y + 0.5 < y1:
            self.wide(width + 0.15, y, y + 0.5, width * 2 + 0.3, band)
            y += 1.3

    def diamond(self, size, y, depth, color, **kw):
        """A square turned 45 degrees, used for tips and gems."""
        self.box(-size / 2, size / 2, y - size / 2, y + size / 2, depth, color, turn=("z", 45), **kw)

    def save(self):
        rng = random.Random(self.name)
        sheet = Image.new("RGBA", (SHEET, SHEET))
        for index, color in enumerate(self.colors):
            cx, cy = index % 8 * 8, index // 8 * 8
            base = [color >> 16 & 255, color >> 8 & 255, color & 255]
            for px in range(8):
                for py in range(8):
                    tone = rng.choice((-10, -4, 0, 0, 0, 5, 11))
                    sheet.putpixel((cx + px, cy + py), tuple(max(0, min(255, c + tone)) for c in base) + (255,))
        sheet.save(ASSETS / f"textures/item/{self.name}_3d.png")

        elements = []
        for source in self.boxes:
            element = {k: v for k, v in source.items() if k != "_color"}
            index = self.colors.index(source["_color"])
            u, v = index % 8 * 2, index // 8 * 2
            w, h, d = (element["to"][i] - element["from"][i] for i in range(3))
            sizes = {"north": (w, h), "south": (w, h), "east": (d, h), "west": (d, h), "up": (w, d), "down": (w, d)}
            element["faces"] = {
                side: {"uv": [u, v, round(u + max(0.25, min(2, a * 0.25)), 3), round(v + max(0.25, min(2, b * 0.25)), 3)], "texture": "#0"}
                for side, (a, b) in sizes.items()
            }
            elements.append(element)

        low = min(b["from"][1] for b in elements)
        high = max(b["to"][1] for b in elements)
        middle = (low + high) / 2 - 8
        framed = round(min(1.0, 20 / (high - low)), 3)
        shift = round(middle * framed * math.sqrt(0.5), 3)
        # Same grip and angle as a vanilla sword, whose picture is drawn at 45 degrees.
        display = {
            "thirdperson_righthand": {"rotation": [0, -90, 10], "translation": [0, 4, 0.5], "scale": [0.85] * 3},
            "thirdperson_lefthand": {"rotation": [0, 90, -10], "translation": [0, 4, 0.5], "scale": [0.85] * 3},
            "firstperson_righthand": {"rotation": [0, -90, -20], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
            "firstperson_lefthand": {"rotation": [0, 90, 20], "translation": [1.13, 3.2, 1.13], "scale": [0.68] * 3},
            "ground": {"rotation": [0, 0, -45], "translation": [0, 3, 0], "scale": [0.5] * 3},
            "fixed": {"rotation": [0, 180, -45], "translation": [shift, -shift, 0], "scale": [framed] * 3},
        }
        texture = f"{MOD}:item/{self.name}_3d"
        write(f"models/item/{self.name}_in_hand.json", {
            "credit": "MillionDollarSwords",
            "texture_size": [SHEET, SHEET],
            "textures": {"0": texture, "particle": texture},
            "elements": elements,
            "display": display,
        })
        write(f"items/{self.name}.json", {"model": {
            "type": "minecraft:select",
            "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "on_shelf"], "model": {"type": "minecraft:model", "model": f"{MOD}:item/{self.name}"}}],
            "fallback": {"type": "minecraft:model", "model": f"{MOD}:item/{self.name}_in_hand"},
        }})
        print(f"{self.name}: {len(elements)} boxes, {high - low:.1f} units long")


def write(path, data):
    (ASSETS / path).write_text(json.dumps(data, indent=1) + "\n")


def taper(m, half, y0, y1, depth, color, steps, end=0.4, **kw):
    """A stepped point, from the full blade width down to 'end'."""
    for i in range(steps):
        width = half + (end - half) * (i + 1) / steps
        m.wide(width, y0 + (y1 - y0) * i / steps, y0 + (y1 - y0) * (i + 1) / steps, depth * (1 - 0.12 * i / steps), color, **kw)


def twig():
    m = Model("twig_sword")
    m.wide(0.8, -2.5, 4, 1.6, 0x6B4A28)
    m.wide(0.95, -0.5, 0.2, 1.9, 0xC9B48A)       # string binding
    m.wide(0.95, 1.6, 2.3, 1.9, 0xC9B48A)
    m.box(-2.8, 2.8, 4, 5, 1.2, 0xB98F58, turn=("z", 22.5))  # crooked cardboard guard
    m.box(-0.8, 0.7, 4.5, 9, 1.4, 0xA9814F)
    m.box(-0.5, 0.9, 9, 13, 1.2, 0x9A7343)
    m.box(-0.75, 0.45, 13, 16.5, 1.0, 0xA9814F)
    m.box(-0.35, 0.45, 16.5, 19, 0.7, 0x8A6236)
    m.box(0.6, 3.2, 10.2, 10.9, 0.6, 0x8A6236, turn=("z", 45))
    m.box(2.0, 3.8, 11.6, 12.9, 0.3, 0x6FBF4A, turn=("z", 22.5))
    m.box(-2.8, -0.5, 13.6, 14.2, 0.5, 0x8A6236, turn=("z", -45))
    m.box(-3.6, -1.9, 14.6, 15.8, 0.3, 0x58A53A, turn=("z", -22.5))
    return m


def speedy():
    m = Model("speedy_blade")
    m.grip(-2, 4, 0x3E4450, 0x5B6373, 0.65)
    m.wide(1.0, -3, -1.8, 2.0, 0x8C8F99)
    m.wide(2.6, 4, 5, 1.8, 0x8C8F99)
    m.box(2.2, 4.4, 4.6, 5.4, 1.2, 0xB9BDC8, turn=("z", 22.5))   # swept-back wings
    m.box(-4.4, -2.2, 4.6, 5.4, 1.2, 0xB9BDC8, turn=("z", -22.5))
    m.wide(1.35, 5, 16, 0.6, 0xE07B45)
    m.wide(0.75, 5, 16, 0.9, 0xF2A06B)
    taper(m, 1.35, 16, 20, 0.6, 0xE07B45, 4)
    for y in (6.5, 9.0, 11.5, 14.0):                               # pale speed stripes
        m.box(-0.9, 0.9, y, y + 0.55, 1.05, 0xFFE3C9, glow=8, turn=("z", 22.5))
    return m


def tnt():
    m = Model("tnt_sword")
    m.grip(-2, 4, 0x5A3A22, 0x7A5230)
    m.wide(1.1, -3.2, -1.9, 2.2, 0x3A3A3A)
    m.wide(3.6, 4, 5.4, 2.4, 0x3A3A3A)
    for x in (-1.75, 0.0, 1.75):                                    # three dynamite sticks side by side
        m.box(-0.8, 0.8, 5.4, 17 + (0.8 if x == 0 else 0), 1.7, 0xD9342B if x else 0xE8483E, x=8 + x)
        m.box(-0.55, 0.55, 17 + (0.8 if x == 0 else 0), 17.4 + (0.8 if x == 0 else 0), 1.2, 0xB9A07A, x=8 + x)
    m.wide(2.8, 9.5, 13.3, 2.0, 0xF4EFE6)                            # white label
    for x, bars in ((-1.8, "T"), (0.0, "N"), (1.8, "T")):
        for face in (-1.02, 1.02):
            if bars == "T":
                m.box(-0.65, 0.65, 12.2, 12.7, 0.1, 0x1C1C1C, x=8 + x, z=8 + face)
                m.box(-0.22, 0.22, 10.1, 12.2, 0.1, 0x1C1C1C, x=8 + x, z=8 + face)
            else:
                m.box(-0.65, -0.25, 10.1, 12.7, 0.1, 0x1C1C1C, x=8, z=8 + face)
                m.box(0.25, 0.65, 10.1, 12.7, 0.1, 0x1C1C1C, x=8, z=8 + face)
                for step in range(4):  # the N's diagonal, flipped on the back so it reads correctly
                    x0 = (-0.4 + step * 0.2) * (1 if face > 0 else -1)
                    m.box(min(x0, x0 + 0.2 * (1 if face > 0 else -1)), max(x0, x0 + 0.2 * (1 if face > 0 else -1)),
                          11.9 - step * 0.6, 12.7 - step * 0.6, 0.1, 0x1C1C1C, x=8, z=8 + face)
    m.wide(0.18, 18.2, 20, 0.36, 0x8C6B3F)                           # fuse and spark
    m.box(0.0, 1.4, 20.2, 20.55, 0.36, 0x8C6B3F, turn=("z", 45))
    m.diamond(1.1, 21.1, 1.1, 0xFF8A1F, glow=15, x=9.3)
    m.diamond(0.6, 21.1, 1.4, 0xFFE94A, glow=15, x=9.3)
    return m


def storm():
    m = Model("storm_blade")
    m.grip(-2.5, 4, 0x1F2F4F, 0x35538A)
    m.diamond(1.7, -3.2, 1.6, 0xFFE94A, glow=12)
    m.wide(3.2, 4, 5.4, 2.0, 0x2E5C9A)
    m.box(2.7, 5.2, 4.9, 6.0, 1.4, 0x4A7FC4, turn=("z", 45))
    m.box(-5.2, -2.7, 4.9, 6.0, 1.4, 0x4A7FC4, turn=("z", -45))
    m.wide(2.1, 5.4, 18, 0.7, 0x4FB4F0)
    m.wide(1.6, 5.4, 18, 1.0, 0x3A93D6)
    taper(m, 2.1, 18, 23, 0.7, 0x7CCBFA, 5)
    # A zigzag bolt that stands proud of both sides of the blade.
    for i, y in enumerate((6.2, 9.0, 11.8, 14.6)):
        lean = 22.5 if i % 2 else -22.5
        m.box(-0.35, 0.35, y, y + 3.2, 1.35, 0xFFE94A, glow=15, turn=("z", lean))
    m.wide(0.3, 17.6, 21.2, 1.2, 0xFFF7B0, glow=15)
    m.diamond(1.8, 4.7, 2.6, 0xFFE94A, glow=15)
    return m


def katana():
    m = Model("void_katana")
    m.grip(-4, 4, 0x2B2233, 0x7A2FD0, 0.6)
    m.wide(0.8, -4.7, -4, 1.6, 0x4B2A6B)
    m.wide(1.9, 4, 4.6, 3.0, 0x15101C)                               # round-ish tsuba
    m.wide(1.4, 4.05, 4.55, 3.8, 0x15101C)
    # The blade curves by nudging each segment sideways.
    segments = 12
    for i in range(segments):
        y = 4.6 + i * 1.65
        bend = -2.6 * (i / segments) ** 2
        half = 0.85 if i < segments - 2 else 0.6 if i == segments - 2 else 0.35
        m.box(-half, half * 0.5, y, y + 1.7, 0.6, 0x3B1660, x=8 + bend)
        m.box(half * 0.5, half, y, y + 1.7, 0.35, 0xE9CCFF, glow=13, x=8 + bend)
    for x, y, size in ((2.2, 9, 0.6), (-2.4, 14, 0.5), (1.4, 18, 0.45), (-3.6, 20.5, 0.4)):  # drifting void shards
        m.diamond(size, y, size, 0xB45CFF, glow=15, x=8 + x)
    return m


def black_hole():
    m = Model("black_hole_sword")
    m.grip(-3, 3, 0x3A2A20, 0x5C4030)
    m.wide(1.1, -4.2, -3, 2.2, 0x2A1838)
    # Guard: a black core inside a ring of burning blocks.
    m.box(-1.5, 1.5, 4.0, 7.0, 3.0, 0x050208)
    m.box(-1.5, 1.5, 4.0, 7.0, 2.6, 0x050208, turn=("z", 45))
    for i in range(12):
        a = math.tau * i / 12
        size = 0.75 if i % 2 else 0.95
        m.diamond(size, 5.5 + math.sin(a) * 3.0, 1.0, 0xFF8A1F if i % 2 else 0xFFC04D, glow=15, x=8 + math.cos(a) * 3.0)
    for i in range(8):
        a = math.tau * (i + 0.5) / 8
        m.diamond(0.5, 5.5 + math.sin(a) * 4.2, 0.5, 0xC9480F, glow=12, x=8 + math.cos(a) * 4.2)
    m.wide(2.1, 8, 20, 1.2, 0x241433)
    m.box(-2.5, -2.1, 9, 19, 0.7, 0xFF6A10, glow=14)
    m.box(2.1, 2.5, 9, 19, 0.7, 0xFF6A10, glow=14)
    taper(m, 2.1, 20, 25, 1.1, 0x241433, 5)
    for x, y, h, lean in ((-0.8, 9.5, 2.6, 22.5), (0.6, 12, 3.0, -22.5), (-0.5, 15, 2.8, 22.5), (0.4, 18, 2.4, -22.5)):  # magma cracks
        m.box(-0.22, 0.22, y, y + h, 1.4, 0xFF8A1F, glow=15, turn=("z", lean), x=8 + x)
    return m


def godslayer():
    m = Model("godslayer")
    m.grip(-5, 4, 0x7A1F2B, 0xE0A526, 0.85)
    m.diamond(2.2, -6, 2.0, 0xE0A526)
    m.diamond(1.1, -6, 2.4, 0xE0243C, glow=12)
    m.wide(3.8, 4, 6.2, 2.8, 0xE0A526)
    for s in (1, -1):                                                 # raised golden wings
        for i, (x, y, length) in enumerate(((4.0, 5.6, 4.2), (4.2, 6.9, 3.2), (4.0, 8.0, 2.2))):
            m.box(-0.2, length, y - 0.45, y + 0.45, 1.6 - i * 0.3, 0xF2C14A if i % 2 else 0xE0A526,
                  turn=("z", 22.5 * s), x=8 + (x if s > 0 else -x - length + 0.2))
    m.wide(3.3, 6.2, 22, 0.8, 0xF6EFD8)
    m.wide(2.5, 6.2, 22.6, 1.2, 0xE9DFC0)
    m.wide(0.7, 6.2, 25.5, 1.6, 0xE9B93A, glow=7)
    taper(m, 3.3, 22, 29.5, 0.8, 0xF6EFD8, 7)
    for y in (10, 14, 18):                                             # glowing runes
        m.diamond(1.0, y, 1.9, 0xFFF1A8, glow=15)
    m.diamond(2.1, 5.1, 3.4, 0xE0243C, glow=14)
    return m


def million():
    m = Model("million_dollar_sword")
    m.grip(-5, 4, 0x1F7A42, 0xFFD84D, 0.85)
    m.diamond(2.4, -6.1, 2.2, 0xFFC61A)
    m.diamond(1.3, -6.1, 2.7, 0x7FF0E8, glow=15)
    m.wide(4.0, 4, 6.2, 3.0, 0xFFC61A)
    m.wide(3.2, 6.2, 7.0, 2.4, 0xE09A12)
    for s in (1, -1):                                                  # crown-shaped guard with diamonds
        x = 5.0 * s
        m.box(-1.3, 1.3, 4.3, 6.6, 2.2, 0xE09A12, x=8 + x)
        m.box(-0.9, 0.9, 6.6, 8.4, 1.6, 0xFFC61A, x=8 + x)
        m.diamond(1.5, 9.1, 1.4, 0x7FF0E8, glow=15, x=8 + x)
        m.diamond(1.0, 5.4, 2.6, 0x55FF7F, glow=13, x=8 + x)
    m.box(-3.6, -2.7, 7, 23, 0.6, 0x7FF0E8, glow=11)                   # diamond edges
    m.box(2.7, 3.6, 7, 23, 0.6, 0x7FF0E8, glow=11)
    m.wide(2.7, 7, 23.6, 1.1, 0xFFC61A)
    m.wide(1.1, 7, 25.4, 1.5, 0x18B352, glow=9)                        # emerald core
    taper(m, 3.3, 23, 30.5, 0.9, 0xFFD84D, 7)
    # Dollar signs on both faces.
    for y in (8.2, 13.3, 18.4):
        for x0, x1, y0, y1 in ((-0.75, 0.75, 3.0, 3.5), (-0.75, -0.3, 2.2, 3.0), (-0.75, 0.75, 1.7, 2.2),
                               (0.3, 0.75, 0.9, 1.7), (-0.75, 0.75, 0.4, 0.9), (-0.17, 0.17, 0.0, 3.9)):
            m.box(x0, x1, y + y0, y + y1, 0.2, 0xF4FFE0, glow=15, z=8.8)
            m.box(-x1, -x0, y + y0, y + y1, 0.2, 0xF4FFE0, glow=15, z=7.2)  # flipped so the back reads correctly too
    m.diamond(2.2, 5.1, 3.6, 0x55FF7F, glow=15)
    for x, y, size in ((5.4, 15, 0.7), (-5.2, 19, 0.6), (4.6, 24.5, 0.55), (-4.4, 27, 0.5), (-5.8, 12, 0.5)):  # floating sparkles
        m.diamond(size, y, size, 0xFFF3B0, glow=15, x=8 + x)
    return m


if __name__ == "__main__":
    for build in (twig, speedy, tnt, storm, katana, black_hole, godslayer, million):
        build().save()
