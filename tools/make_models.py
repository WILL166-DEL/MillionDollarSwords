#!/usr/bin/env python3
"""Builds the 3D sword models, their textures and their inventory icons.
Run from the project folder:  python tools/make_models.py      (needs Pillow and numpy)
The JSON files also open in Blockbench (File > Open Model) if you would rather edit by hand.

Each sword stands upright along Y with its blade flat in the X direction. The hand grips it at about y = 1.
Minecraft only allows coordinates from -16 to 32."""
import json
import math
import random
from pathlib import Path

from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/milliondollarswords"
MOD = "milliondollarswords"
SHEET = 128  # texture is 128x128, split into 8x8 swatches; one swatch per colour and material


def rgb(c):
    return [c >> 16 & 255, c >> 8 & 255, c & 255]


def mix(a, b, t):
    a, b = rgb(a), rgb(b)
    r, g, bl = (round(p + (q - p) * t) for p, q in zip(a, b))
    return r << 16 | g << 8 | bl


def light(c, t=0.3):
    return mix(c, 0xFFFFFF, t)


def dark(c, t=0.3):
    return mix(c, 0x000000, t)


def swatch(color, material, rng):
    """8x8 pixels: a flat colour made to look like metal, wood, leather, gem, bone or energy."""
    rows = []
    for y in range(8):
        for x in range(8):
            n = rng.uniform(-1, 1)
            if material == "metal":
                t = 0.16 * (1 - abs((x + y) - 5) / 5) + n * 0.025 + (0.20 if x == 0 or y == 0 else -0.18 if x == 7 or y == 7 else 0)
            elif material == "wood":
                t = (-0.16 if (x + (y > 4)) % 3 == 0 else 0.04) + n * 0.07 + (0.10 if x == 0 else 0)
            elif material == "leather":
                t = (0.12 if (x + y) % 4 == 0 else -0.10 if (x - y) % 4 == 0 else 0) + n * 0.03
            elif material == "gem":
                t = 0.55 if x + y < 4 else 0.22 if x > y else -0.10 if x + y < 11 else -0.28
            elif material == "bone":
                t = n * 0.06 + (-0.14 if y in (2, 6) and x % 3 else 0.06)
            elif material == "scale":
                t = 0.20 if (x + (y // 2) * 2) % 4 == 0 else -0.18 if y % 2 else 0.02
            else:  # energy: bright in the middle
                t = 0.45 * (1 - math.hypot(x - 3.5, y - 3.5) / 5)
            rows.append(tuple(rgb(light(color, t) if t > 0 else dark(color, -t))) + (255,))
    return rows


class Model:
    def __init__(self, name):
        self.name = name
        self.boxes = []
        self.swatches = []

    def box(self, x0, x1, y0, y1, depth, color, mat="metal", glow=0, turn=None, z=0.0, x=0.0):
        """x0/x1 are measured from the middle of the sword, depth is the full thickness, turn is (axis, angle)."""
        x0, x1 = sorted((x0, x1))
        if glow and mat == "metal":
            mat = "energy"
        if (color, mat) not in self.swatches:
            self.swatches.append((color, mat))
        x, z = x + 8, z + 8
        element = {"from": [round(x + x0, 3), round(y0, 3), round(z - depth / 2, 3)],
                   "to": [round(x + x1, 3), round(y1, 3), round(z + depth / 2, 3)]}
        if turn:
            element["rotation"] = {"origin": [round(x + (x0 + x1) / 2, 3), round((y0 + y1) / 2, 3), round(z, 3)], "axis": turn[0], "angle": turn[1]}
        if glow:
            element["light_emission"] = glow
            element["shade"] = False
        element["_swatch"] = (color, mat)
        self.boxes.append(element)

    # ---- building blocks shared by the swords

    def wide(self, half, y0, y1, depth, color, mat="metal", **kw):
        self.box(-half, half, y0, y1, depth, color, mat, **kw)

    def pair(self, x0, x1, y0, y1, depth, color, mat="metal", turn=None, x=0.0, **kw):
        """The same box on the left and right."""
        self.box(x0, x1, y0, y1, depth, color, mat, turn=turn, x=x, **kw)
        self.box(-x1, -x0, y0, y1, depth, color, mat, turn=(turn[0], -turn[1]) if turn else None, x=-x, **kw)

    def faces(self, x0, x1, y0, y1, out, color, mat="metal", x=0.0, **kw):
        """A thin plate on the front and its mirror image on the back, so letters read correctly from both sides."""
        self.box(x0, x1, y0, y1, 0.16, color, mat, z=out, x=x, **kw)
        self.box(-x1, -x0, y0, y1, 0.16, color, mat, z=-out, x=-x, **kw)

    def diamond(self, size, y, depth, color, mat="gem", x=0.0, **kw):
        self.box(-size / 2, size / 2, y - size / 2, y + size / 2, depth, color, mat, turn=("z", 45), x=x, **kw)

    def round(self, half, y0, y1, color, mat="metal", **kw):
        """A rounded post: two boxes, one turned 45 degrees."""
        self.box(-half, half, y0, y1, half * 2, color, mat, **kw)
        self.box(-half, half, y0, y1, half * 2, color, mat, turn=("y", 45), **kw)

    def grip(self, y0, y1, wrap, band, half=0.6, mat="leather"):
        """A rounded handle with slanted wraps and metal collars at both ends."""
        self.round(half, y0, y1, wrap, mat)
        y = y0 + 0.9
        side = 1
        while y + 0.5 < y1 - 0.5:
            self.box(-half - 0.14, half + 0.14, y, y + 0.34, half * 2 + 0.28, band, mat, turn=("z", 22.5 * side))
            y += 0.95
            side = -side
        self.round(half + 0.22, y0, y0 + 0.5, dark(band, 0.2))
        self.round(half + 0.22, y1 - 0.5, y1, dark(band, 0.2))

    def pommel(self, y, size, metal, gem=None):
        self.round(size * 0.55, y - size * 0.45, y + size * 0.45, metal)
        self.diamond(size, y, size * 0.75, metal, "metal")
        if gem is not None:
            self.diamond(size * 0.5, y, size * 1.25, gem, glow=13)

    def blade(self, half, y0, y1, depth, color, edge=None, fuller=None, step=2.6, edge_glow=0, mat="metal", fuller_glow=0):
        """Plates with a raised spine, a groove, and thin bright cutting edges."""
        edge = light(color, 0.45) if edge is None else edge
        count = max(1, round((y1 - y0) / step))
        for i in range(count):
            a, b = y0 + (y1 - y0) * i / count, y0 + (y1 - y0) * (i + 1) / count
            tone = light(color, 0.05) if i % 2 else dark(color, 0.05)
            self.wide(half * 0.72, a, b, depth, tone, mat)
            self.pair(half * 0.72, half * 0.90, a, b, depth * 0.66, tone, mat)
            self.pair(half * 0.90, half + 0.14, a, b, depth * 0.30, edge, glow=edge_glow)
        if fuller is not None:
            self.wide(half * 0.24, y0, y1 - 0.6, depth + 0.14, fuller, glow=fuller_glow)

    def tip(self, half, y0, y1, depth, color, edge=None, steps=6, edge_glow=0, mat="metal", lean=0.0):
        """A stepped point with the same bright edges. lean pushes the point sideways."""
        edge = light(color, 0.45) if edge is None else edge
        for i in range(steps):
            a, b = y0 + (y1 - y0) * i / steps, y0 + (y1 - y0) * (i + 1) / steps
            w = half * (1 - (i + 0.55) / steps) + 0.16
            x = lean * ((i + 1) / steps) ** 2
            d = depth * (1 - 0.4 * i / steps)
            self.box(-w * 0.8, w * 0.8, a, b, d, color, mat, x=x)
            self.box(w * 0.8, w + 0.14, a - 0.1, b, d * 0.4, edge, glow=edge_glow, x=x)
            self.box(-w - 0.14, -w * 0.8, a - 0.1, b, d * 0.4, edge, glow=edge_glow, x=x)

    def rivets(self, points, out, color):
        for x, y in points:
            self.faces(-0.2, 0.2, y - 0.2, y + 0.2, out, color, x=x)

    def orbit(self, count, radius, y, size, colors, wobble=0.0, glow=15):
        """Shards floating in a ring around the blade."""
        for i in range(count):
            a = math.tau * i / count
            s = size * (1 if i % 2 else 0.7)
            self.box(-s / 2, s / 2, y + math.sin(a * 2) * wobble - s / 2, y + math.sin(a * 2) * wobble + s / 2, s, colors[i % len(colors)], "gem",
                     glow=glow, turn=("z", 45), x=math.cos(a) * radius, z=math.sin(a) * radius)

    # ---- output

    def save(self):
        rng = random.Random(self.name)
        sheet = Image.new("RGBA", (SHEET, SHEET))
        across = SHEET // 8
        for index, (color, mat) in enumerate(self.swatches):
            for i, pixel in enumerate(swatch(color, mat, rng)):
                sheet.putpixel((index % across * 8 + i % 8, index // across * 8 + i // 8), pixel)
        sheet.save(ASSETS / f"textures/item/{self.name}_3d.png")

        unit = 16 / across
        elements = []
        for source in self.boxes:
            element = {k: v for k, v in source.items() if k != "_swatch"}
            assert all(-16 <= v <= 32 for v in element["from"] + element["to"]), (self.name, element)
            index = self.swatches.index(source["_swatch"])
            u, v = index % across * unit, index // across * unit
            uv = [round(u + 0.01, 3), round(v + 0.01, 3), round(u + unit - 0.01, 3), round(v + unit - 0.01, 3)]
            element["faces"] = {side: {"uv": uv, "texture": "#0"} for side in ("north", "south", "east", "west", "up", "down")}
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
            "credit": "MillionDollarSwords", "texture_size": [SHEET, SHEET],
            "textures": {"0": texture, "particle": texture}, "elements": elements, "display": display})
        write(f"models/item/{self.name}.json", {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{MOD}:item/{self.name}"}})
        write(f"items/{self.name}.json", {"model": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["gui", "on_shelf"], "model": {"type": "minecraft:model", "model": f"{MOD}:item/{self.name}"}}],
            "fallback": {"type": "minecraft:model", "model": f"{MOD}:item/{self.name}_in_hand"}}})
        print(f"{self.name}: {len(elements)} boxes, y {low:.1f} to {high:.1f}")


def write(path, data):
    (ASSETS / path).write_text(json.dumps(data, indent=1) + "\n")


# ------------------------------------------------------------------ the swords, cheapest first

def twig():
    m = Model("twig_sword")
    bark, pale, card, tape = 0x6B4A28, 0xA9814F, 0xC79B62, 0xD8CFA8
    m.round(0.62, -3, 4, bark, "wood")
    for y in (-1.6, -1.2, -0.8, 0.9, 1.3, 1.7, 2.1):                       # string binding
        m.wide(0.86, y, y + 0.24, 1.72, tape, "leather", turn=("z", 6))
    m.box(0.5, 2.2, -1.5, -1.3, 0.2, tape, "leather", turn=("z", -45))      # loose end of string
    m.box(-3.4, 3.4, 4, 5.1, 1.5, card, "wood", turn=("z", 6))              # folded cardboard guard
    m.box(-3.2, 3.2, 4.3, 4.8, 1.7, dark(card, 0.25), "wood", turn=("z", 6))
    m.faces(-2.6, -1.0, 4.1, 5.0, 0.9, tape, "leather", turn=("z", 22.5))   # sticky tape
    segments = [(-0.1, 1.0), (0.15, 0.95), (0.35, 0.9), (0.15, 0.85), (-0.15, 0.78), (-0.3, 0.7), (-0.1, 0.58), (0.15, 0.45)]
    for i, (x, half) in enumerate(segments):
        m.box(-half, half, 5 + i * 1.85, 6.95 + i * 1.85, half * 1.5, pale if i % 2 else 0x9A7343, "wood", x=x, turn=("z", (-4, 5)[i % 2]))
    for y, x in ((7.5, 0.5), (12.3, -0.4), (16.0, 0.2)):                    # knots
        m.faces(-0.35, 0.35, y, y + 0.7, 0.72, 0x5A3C1E, "wood", x=x)
    m.box(0.4, 3.4, 10.2, 10.8, 0.6, bark, "wood", turn=("z", 45))
    m.box(-3.2, -0.4, 13.4, 13.9, 0.5, bark, "wood", turn=("z", -45))
    m.box(0.3, 2.2, 17.0, 17.4, 0.4, bark, "wood", turn=("z", 45))
    for x, y, s, a, c in ((3.1, 12.0, 1.5, 22.5, 0x6FBF4A), (3.7, 11.0, 1.1, -22.5, 0x58A53A), (-3.1, 14.9, 1.4, -22.5, 0x6FBF4A),
                          (-3.6, 13.9, 1.0, 22.5, 0x8AD05E), (2.3, 18.3, 1.1, 45, 0x58A53A), (1.6, 18.9, 0.9, 0, 0x8AD05E)):
        m.box(-s / 2, s / 2, y - s * 0.32, y + s * 0.32, 0.25, c, "leather", turn=("z", a), x=x)
    return m


def slime():
    m = Model("slime_slapper")
    goo, core, deep = 0x7BE05A, 0xB9FF8C, 0x3E9A35
    m.grip(-2.5, 4, 0x4A3B2A, 0x6B5638)
    m.round(1.1, -4, -2.5, goo, "gem")
    m.wide(0.5, -3.7, -2.9, 2.5, core, glow=9)
    m.wide(3.2, 4, 5.3, 2.3, deep, "gem")
    m.pair(2.5, 4.3, 3.5, 5.0, 1.9, goo, "gem")
    for x, l in ((-3.6, 1.6), (-1.2, 0.9), (1.5, 1.3), (3.5, 0.8)):         # drips
        m.box(-0.35, 0.35, 4 - l, 4.2, 0.8, goo, "gem", x=x)
        m.box(-0.48, 0.48, 3.6 - l, 4.3 - l, 1.0, core, "gem", x=x)
    wobble = (0.0, 0.35, 0.1, -0.3, -0.1, 0.3, 0.05)
    for i, x in enumerate(wobble):                                         # jelly blocks with a bright heart
        half = 2.2 - i * 0.07
        m.box(-half, half, 5.3 + i * 2, 7.35 + i * 2, 1.9 - i * 0.05, goo if i % 2 else mix(goo, deep, 0.25), "gem", x=x)
        m.box(-half * 0.45, half * 0.45, 5.7 + i * 2, 6.9 + i * 2, 2.15, core, glow=8, x=x)
        m.pair(half, half + 0.3, 5.8 + i * 2, 6.8 + i * 2, 1.0, core, "gem")
    m.wide(1.6, 19.3, 20.6, 1.6, goo, "gem")
    m.wide(0.9, 20.6, 21.5, 1.2, core, "gem")
    for s in (-1, 1):                                                       # a smug little face
        m.faces(-0.35, 0.35, 15.6, 16.5, 1.05, 0x17401A, "leather", x=0.85 * s)
        m.faces(-0.14, 0.14, 16.1, 16.4, 1.12, 0xFFFFFF, "energy", x=0.85 * s - 0.1)
    m.faces(-0.9, 0.9, 14.3, 14.6, 1.05, 0x17401A, "leather")
    m.faces(0.7, 1.0, 14.5, 14.9, 1.05, 0x17401A, "leather")
    for x, y, s in ((3.3, 10, 0.8), (-3.2, 13, 0.6), (3.0, 17.5, 0.5), (-2.9, 19.4, 0.7)):
        m.box(-s / 2, s / 2, y, y + s, s, core, "gem", x=x, glow=6)
    return m


def speedy():
    m = Model("speedy_blade")
    copper, steel, hot = 0xE07B45, 0x8C93A1, 0xFFE3C9
    m.grip(-2.5, 4, 0x343B48, 0x69748A, 0.52)
    m.pommel(-3.3, 1.5, steel, 0xFF9A4A)
    m.wide(2.0, 4, 5.2, 1.9, steel)
    m.wide(1.3, 3.7, 5.5, 2.2, dark(steel, 0.25))
    for i, (x, y, l, a) in enumerate(((1.7, 4.6, 3.4, 22.5), (1.9, 5.5, 2.7, 22.5), (1.9, 6.3, 1.9, 22.5))):  # swept wings
        m.pair(0, l, y - 0.26, y + 0.26, 1.1 - i * 0.2, light(steel, 0.12 * i), turn=("z", a), x=x)
        m.pair(l - 0.5, l + 0.2, y - 0.12, y + 0.12, 1.2 - i * 0.2, hot, glow=10, turn=("z", a), x=x)
    m.diamond(1.2, 4.6, 2.6, 0xFF9A4A, glow=13)
    m.blade(1.35, 5.4, 16.4, 0.62, copper, edge=0xFFC79A, fuller=0x9C4A24)
    m.tip(1.35, 16.4, 21.6, 0.6, copper, edge=0xFFC79A, steps=8, lean=0.5)
    for y in (6.6, 8.6, 10.6, 12.6, 14.6):                                  # chevrons: >>>>>
        m.faces(-0.75, 0.1, y, y + 0.34, 0.42, hot, glow=12, turn=("z", 22.5), x=-0.3)
        m.faces(-0.1, 0.75, y, y + 0.34, 0.42, hot, glow=12, turn=("z", -22.5), x=0.3)
    for i, (x, y, l) in enumerate(((-2.4, 8, 3.2), (-2.9, 12, 2.2), (2.5, 10, 2.6), (2.2, 15, 1.8))):         # speed lines
        m.box(-0.08, 0.08, y, y + l, 0.16, hot, glow=10, x=x)
    return m


def venom():
    m = Model("venom_fang")
    bone, green, skin = 0xE8E2C4, 0x8BFF3A, 0x35572B
    m.grip(-2.5, 4, 0x2E3A22, 0x4D6636, mat="scale")
    m.box(-0.9, 0.9, -4.1, -2.5, 1.8, skin, "scale", turn=("z", 22.5))       # curled tail pommel
    m.box(-0.6, 0.6, -5.0, -3.9, 1.3, skin, "scale", turn=("z", 45), x=0.9)
    m.box(-0.35, 0.35, -5.3, -4.5, 0.8, light(skin, 0.3), "scale", x=1.8)
    m.wide(2.3, 4, 6.4, 2.6, skin, "scale")                                 # snake head guard
    m.wide(1.8, 6.4, 7.3, 2.2, light(skin, 0.1), "scale")
    m.pair(2.2, 3.7, 4.4, 6.0, 1.9, skin, "scale", turn=("z", 22.5))
    m.pair(3.2, 4.6, 5.3, 6.1, 1.2, light(skin, 0.15), "scale", turn=("z", 22.5))
    for s in (-1, 1):
        m.faces(-0.45, 0.45, 5.1, 5.9, 1.36, 0xFFE14A, glow=14, x=1.15 * s)
        m.faces(-0.1, 0.1, 5.1, 5.9, 1.44, 0x101400, "leather", x=1.15 * s)
    m.pair(0.9, 1.6, 7.0, 9.0, 0.7, bone, "bone", turn=("z", 6))             # side fangs
    for i in range(10):                                                     # curved bone blade
        y = 7 + i * 1.45
        x = 1.7 * math.sin(i / 9 * math.pi * 0.9)
        half = 1.35 * (1 - i / 11)
        m.box(-half, half, y, y + 1.55, 1.1 - i * 0.07, bone if i % 2 else dark(bone, 0.08), "bone", x=x)
        m.box(-half - 0.18, -half, y, y + 1.55, 0.45, light(bone, 0.5), "bone", x=x)
        if i < 8:
            m.box(-0.22, 0.22, y + 0.1, y + 1.45, 1.35 - i * 0.07, green, glow=14, x=x + 0.15)
    for x, y, s in ((-0.9, 9.4, 0.5), (2.6, 13.5, 0.6), (-0.4, 17, 0.4), (2.9, 9.8, 0.4)):   # dripping venom
        m.box(-s / 2, s / 2, y - s * 1.6, y, s, green, "gem", glow=12, x=x)
        m.box(-s * 0.3, s * 0.3, y, y + s * 0.8, s * 0.5, green, "gem", glow=12, x=x)
    return m


def tnt():
    m = Model("tnt_sword")
    red, paper, iron, ink = 0xD9342B, 0xF4EFE6, 0x3A3D44, 0x1C1C1C
    m.grip(-2.5, 4, 0x5A3A22, 0x8A6238)
    m.pommel(-3.3, 1.9, iron, 0xFF8A1F)
    m.wide(3.7, 4, 5.4, 2.7, iron)
    m.wide(3.2, 3.7, 5.7, 2.2, light(iron, 0.15))
    m.pair(3.3, 4.5, 3.6, 5.8, 1.8, iron)
    m.rivets([(-3.0, 4.7), (-1.5, 4.7), (1.5, 4.7), (3.0, 4.7)], 1.4, 0xB9BDC8)
    for x in (-1.85, 0.0, 1.85):                                            # dynamite sticks, each one rounded
        top = 18.2 if x == 0 else 17.2
        shade = light(red, 0.08) if x == 0 else red
        m.box(-0.86, 0.86, 5.6, top, 1.5, shade, x=x)
        m.box(-0.66, 0.66, 5.6, top, 1.9, shade, x=x)
        m.box(-0.7, 0.7, top, top + 0.35, 1.5, 0xB9A07A, "leather", x=x)
        m.box(-0.12, 0.12, top + 0.3, top + 1.3, 0.24, 0x8C6B3F, "leather", x=x)
    for y in (6.6, 15.2):                                                   # metal straps with buckles
        m.wide(2.95, y, y + 0.8, 2.25, iron)
        m.faces(-0.6, 0.6, y - 0.15, y + 0.95, 1.2, 0xD9B45A)
        m.faces(-0.3, 0.3, y + 0.15, y + 0.65, 1.28, iron)
    m.wide(2.85, 9.0, 13.6, 2.1, paper, "leather")
    for x in (-1.85, 1.85):
        m.faces(-0.7, 0.7, 12.3, 12.9, 1.14, ink, "leather", x=x)
        m.faces(-0.24, 0.24, 9.8, 12.3, 1.14, ink, "leather", x=x)
    m.faces(-0.7, -0.3, 9.8, 12.9, 1.14, ink, "leather")
    m.faces(0.3, 0.7, 9.8, 12.9, 1.14, ink, "leather")
    for i in range(5):
        m.faces(-0.34 + i * 0.13, -0.18 + i * 0.13, 12.2 - i * 0.52, 12.8 - i * 0.5, 1.14, ink, "leather")
    for i, (x, y) in enumerate(((0.15, 19.3), (0.5, 19.8), (0.95, 20.1), (1.4, 20.2))):                       # fuse
        m.box(-0.3, 0.3, y, y + 0.3, 0.3, 0x8C6B3F if i % 2 else 0xB08A55, "leather", x=x, turn=("z", 22.5))
    m.diamond(1.5, 20.9, 0.5, 0xFF8A1F, x=2.0, glow=15)
    m.diamond(0.9, 20.9, 1.0, 0xFFE94A, x=2.0, glow=15)
    for a in range(0, 360, 45):                                             # sparks
        m.box(-0.12, 0.12, 20.78 + math.sin(math.radians(a)) * 1.5, 21.02 + math.sin(math.radians(a)) * 1.5, 0.24, 0xFFD21F, glow=15,
              x=2.0 + math.cos(math.radians(a)) * 1.5)
    return m


def frost():
    m = Model("frost_reaver")
    ice, deep, snow, steel = 0x8FDCFF, 0x3F8FD0, 0xF2FCFF, 0x53677D
    m.grip(-3, 4, 0x24405C, 0x4F7FA6)
    m.pommel(-3.9, 1.8, steel, 0xBFF0FF)
    m.wide(2.6, 4, 5.4, 2.2, steel)
    m.wide(2.1, 3.7, 5.8, 2.5, dark(steel, 0.2))
    for i, (x, l, a) in enumerate(((2.4, 3.2, 22.5), (2.5, 2.4, 45), (2.2, 2.2, -22.5))):   # icicle guard
        m.pair(0, l, 4.5, 5.1, 1.1 - 0.2 * i, ice, "gem", turn=("z", a), x=x)
        m.pair(l * 0.8, l + 0.7, 4.65, 4.95, 0.5, snow, "gem", turn=("z", a), x=x, glow=7)
    m.faces(-1.1, 1.1, 4.55, 4.85, 1.4, snow, glow=12)                       # snowflake
    m.faces(-0.15, 0.15, 3.6, 5.8, 1.4, snow, glow=12)
    for a in (45, -45):
        m.faces(-0.9, 0.9, 4.55, 4.85, 1.4, snow, glow=12, turn=("z", a))
    m.blade(2.0, 5.6, 17, 0.9, deep, edge=snow, fuller=ice, mat="gem", edge_glow=7, fuller_glow=8)
    m.tip(2.0, 17, 23.5, 0.9, ice, edge=snow, steps=7, mat="gem", edge_glow=7)
    for i, (x, y, l, a) in enumerate(((1.8, 8, 2.6, 45), (1.9, 11.5, 3.0, 45), (1.7, 15, 2.4, 45), (-1.8, 9.6, 2.8, -45), (-1.9, 13.2, 3.0, -45), (-1.6, 16.6, 2.0, -45))):
        s = 1 if x > 0 else -1                                              # crystals growing from the blade
        m.box(-0.45, 0.45, y, y + l, 0.8, ice if i % 2 else light(ice, 0.3), "gem", turn=("z", -a * 0.9), x=x + s * 0.6)
        m.box(-0.22, 0.22, y + l * 0.8, y + l + 0.6, 0.4, snow, "gem", turn=("z", -a * 0.9), x=x + s * 1.3, glow=7)
    m.orbit(8, 3.8, 12.5, 0.55, (snow, ice), 1.4, glow=10)
    return m


def storm():
    m = Model("storm_blade")
    blue, navy, bolt, pale = 0x3A93D6, 0x24406E, 0xFFE94A, 0xBFEAFF
    m.grip(-3, 4, 0x1B2A48, 0x4B74B8)
    m.pommel(-3.9, 1.9, navy, bolt)
    m.wide(3.0, 4, 5.5, 2.2, navy)
    m.wide(2.3, 3.6, 5.9, 2.5, light(navy, 0.15))
    for i, l in enumerate((3.4, 2.5, 1.7)):                                 # storm-cloud wings
        m.pair(0, l, 4.2 + i * 0.95, 4.95 + i * 0.95, 1.7 - i * 0.35, light(navy, 0.12 + 0.14 * i), turn=("z", 22.5), x=2.5)
    m.pair(0, 1.3, 5.1, 5.4, 1.0, bolt, glow=14, turn=("z", 45), x=5.0)
    m.blade(2.1, 5.8, 18, 0.85, blue, edge=pale, edge_glow=5)
    m.wide(1.35, 5.8, 17.6, 1.0, navy)
    m.tip(2.1, 18, 24, 0.85, blue, edge=pale, steps=7, edge_glow=5)
    path = [(0.5, 6.2), (-0.6, 8.3), (0.55, 9.3), (-0.6, 11.6), (0.55, 12.6), (-0.55, 14.9), (0.45, 15.9), (-0.2, 18.4), (0.25, 19.2), (0.0, 22.2)]
    for (xa, ya), (xb, yb) in zip(path, path[1:]):                           # one continuous lightning bolt
        length = math.hypot(xb - xa, yb - ya)
        angle = math.degrees(math.atan2(xa - xb, yb - ya))
        cy = (ya + yb) / 2
        m.box(-0.26, 0.26, cy - length / 2 - 0.1, cy + length / 2 + 0.1, 1.32, bolt, glow=15, turn=("z", round(angle, 2)), x=(xa + xb) / 2)
        m.box(-0.11, 0.11, cy - length / 2, cy + length / 2, 1.42, 0xFFFFFF, glow=15, turn=("z", round(angle, 2)), x=(xa + xb) / 2)
    m.diamond(1.9, 4.8, 2.9, bolt, glow=15)
    for s, y in ((1, 9), (-1, 12), (1, 15.5), (-1, 18.5)):                   # sparks jumping off the edge
        m.box(0, 1.1, y, y + 0.22, 0.22, pale, glow=15, turn=("z", 45), x=2.2 * s - (1.1 if s < 0 else 0))
        m.box(0, 0.9, y + 0.7, y + 0.9, 0.2, bolt, glow=15, turn=("z", -45), x=2.9 * s - (0.9 if s < 0 else 0))
    return m


def inferno():
    m = Model("inferno_cleaver")
    steel, hot, lava, yellow = 0x3B2D2D, 0xFF5A1A, 0xFF8A1F, 0xFFD84A
    m.grip(-4, 4, 0x3A1E14, 0x8A3A1E)
    m.pommel(-4.9, 1.9, 0x5A4038, hot)
    m.wide(2.4, 4, 5.6, 2.5, 0x5A4038)
    for s in (1, -1):                                                       # curled horns
        for i, (x, y, l, a) in enumerate(((2.2, 4.6, 1.9, 0), (3.6, 5.2, 1.7, 45), (4.3, 6.4, 1.4, 90))):
            m.box(-l / 2, l / 2, y - 0.45 + i * 0.08, y + 0.45 - i * 0.08, 1.4 - i * 0.3, light(0x5A4038, 0.1 * i), "bone", x=(x + 0.5) * s, turn=("z", a * s) if a < 90 else None)
    m.box(-0.4, 0.4, 7.0, 8.0, 0.6, yellow, glow=12, x=4.8)
    m.box(-0.4, 0.4, 7.0, 8.0, 0.6, yellow, glow=12, x=-4.8)
    for i in range(7):                                                      # broad cleaver, heavier on one side
        y = 5.6 + i * 2.1
        out = 3.0 + i * 0.22
        m.box(-1.7, out - 0.5, y, y + 2.15, 1.2, steel if i % 2 else light(steel, 0.07), "bone")
        m.box(out - 0.5, out, y, y + 2.15, 0.8, hot, glow=10)
        m.box(out, out + 0.35, y, y + 2.15, 0.4, yellow, glow=14)
        m.box(-2.05, -1.7, y + 0.2, y + 1.9, 0.9, light(steel, 0.2))
    for i in range(5):                                                      # slanted end
        m.box(-1.7 + i * 0.75, 4.1, 20.3 + i * 0.75, 21.1 + i * 0.75, 1.1 - i * 0.1, steel, "bone")
        m.box(-2.0 + i * 0.75, -1.6 + i * 0.75, 20.4 + i * 0.75, 21.2 + i * 0.75, 0.6, yellow, glow=13)
    m.box(4.1, 4.5, 20.3, 24.0, 0.4, yellow, glow=14)
    for x, y, l, a in ((-0.6, 6.4, 3.2, 22.5), (0.6, 9.0, 3.0, -30), (-0.3, 11.6, 3.4, 20), (1.0, 14.2, 3.0, -28), (0.2, 17.0, 3.2, 25), (1.9, 8.0, 2.0, 50), (-1.0, 14.4, 1.8, 55), (2.1, 18.0, 2.0, -50)):
        m.box(-0.2, 0.2, y, y + l, 1.36, lava, glow=15, turn=("z", a), x=x)  # glowing cracks
    for i, (x, y, h) in enumerate(((4.3, 7, 1.5), (4.7, 10, 1.9), (4.9, 13.2, 1.6), (5.2, 16.4, 2.1), (5.0, 19.6, 1.7), (3.2, 24.0, 1.6), (2.2, 23.6, 1.1))):
        m.box(-0.42, 0.42, y, y + h, 0.7, hot, glow=15, x=x, turn=("z", -14 if i < 5 else 8))     # flames licking off the edge
        m.box(-0.2, 0.2, y + 0.1, y + h * 0.7, 0.8, yellow, glow=15, x=x, turn=("z", -14 if i < 5 else 8))
    return m


def katana():
    m = Model("void_katana")
    black, purple, edge = 0x1A1424, 0x7A2FD0, 0xE9CCFF
    m.round(0.55, -5, 4, 0x241B31, "leather")
    for i in range(7):                                                      # diamond-wrapped handle
        y = -4.4 + i * 1.15
        m.wide(0.68, y, y + 0.3, 1.36, purple, "leather", turn=("z", 32))
        m.wide(0.68, y, y + 0.3, 1.36, light(purple, 0.15), "leather", turn=("z", -32))
    m.round(0.72, -5.8, -5, 0x4B2A6B)
    m.diamond(0.8, -5.5, 1.7, 0xB45CFF, glow=13)
    m.wide(2.1, 4, 4.5, 3.0, black)                                         # layered tsuba
    m.wide(1.5, 3.95, 4.55, 4.0, black)
    m.wide(2.3, 4.12, 4.38, 1.6, 0xB45CFF, glow=11)
    m.wide(0.9, 4.5, 5.2, 1.3, 0xD9B45A)
    segments = 16
    for i in range(segments):
        y = 5.2 + i * 1.3
        bend = -3.2 * (i / segments) ** 2
        half = 0.95 if i < segments - 3 else (0.75, 0.5, 0.28)[i - segments + 3]
        m.box(-half, half * 0.35, y, y + 1.36, 0.72, black if i % 2 else light(black, 0.08), x=bend)
        m.box(half * 0.35, half * 0.7, y, y + 1.36, 0.5, purple, x=bend, glow=7)
        m.box(half * 0.7, half + 0.12, y, y + 1.36, 0.24, edge, glow=14, x=bend)
        if i % 3 == 1 and i < 13:
            m.faces(-0.42, -0.02, y + 0.3, y + 1.05, 0.42, 0xD79BFF, glow=15, x=bend)   # runes
    for i, (x, y, s) in enumerate(((2.3, 9, 0.7), (-2.6, 12, 0.55), (1.7, 14, 0.5), (-3.3, 17, 0.6), (1.0, 18.5, 0.55), (-4.6, 21, 0.5), (-1.2, 23.5, 0.45), (2.9, 11.8, 0.35), (-4.0, 14.5, 0.3))):
        m.box(-s / 2, s / 2, y - s / 2, y + s / 2, s, 0xB45CFF if i % 2 else 0x5A1FA0, "gem", glow=14, turn=("z", 45), x=x, z=(-1) ** i * 0.6)
    return m


def soul():
    m = Model("soul_reaper")
    bone, teal, black = 0xD8D2C2, 0x3FF0E0, 0x1E2428
    m.grip(-4, 4, 0x1A2226, 0x3C555C)
    m.wide(1.2, -5.6, -4.1, 2.0, bone, "bone")                              # small skull pommel
    for s in (-1, 1):
        m.faces(-0.25, 0.25, -5.0, -4.6, 1.06, teal, glow=14, x=0.5 * s)
    m.wide(1.9, 4.2, 7.0, 3.2, bone, "bone")                                # large skull guard
    m.wide(2.2, 5.2, 7.6, 2.6, light(bone, 0.15), "bone")
    m.wide(1.3, 3.5, 4.3, 2.6, bone, "bone")
    for i in range(4):
        m.faces(-0.18, 0.18, 3.4, 4.1, 1.38, light(bone, 0.4), "bone", x=-0.9 + i * 0.6)
    for s in (-1, 1):
        m.faces(-0.55, 0.55, 5.2, 6.3, 1.64, black, "leather", x=0.95 * s)
        m.faces(-0.3, 0.3, 5.45, 6.05, 1.74, teal, glow=15, x=0.95 * s)
    m.faces(-0.2, 0.2, 4.5, 5.0, 1.64, black, "leather")
    m.pair(0, 2.6, 6.2, 7.0, 1.3, bone, "bone", turn=("z", 22.5), x=2.0)     # horns
    m.pair(0, 1.7, 7.4, 8.0, 0.9, light(bone, 0.15), "bone", turn=("z", 45), x=4.1)
    m.blade(1.8, 7.6, 18.6, 0.8, black, edge=teal, edge_glow=12)
    m.tip(1.8, 18.6, 25, 0.8, black, edge=teal, steps=7, edge_glow=12)
    m.wide(0.24, 7.8, 22, 1.1, bone, "bone")                                 # spine and ribs
    for i in range(6):
        y = 9 + i * 1.75
        m.pair(0.1, 1.35 - i * 0.1, y, y + 0.34, 1.05, bone, "bone", turn=("z", 22.5))
        m.faces(-0.18, 0.18, y + 0.6, y + 1.1, 0.6, teal, glow=15)
    for i, (x, y, s) in enumerate(((2.9, 11, 0.9), (-3.0, 14, 1.0), (2.7, 18, 0.8), (-2.5, 21.5, 0.7))):       # wandering souls
        m.box(-s / 2, s / 2, y, y + s, s * 0.8, teal, glow=13, x=x)
        m.box(-s / 3, s / 3, y - s * 0.9, y, s * 0.5, mix(teal, black, 0.3), glow=10, x=x + 0.12)
        for e in (-1, 1):
            m.faces(-0.09, 0.09, y + s * 0.45, y + s * 0.7, s * 0.44, black, "leather", x=x + e * s * 0.2) if x > 0 else None
    return m


def black_hole():
    m = Model("black_hole_sword")
    night, purple, fire, glowing = 0x120A1C, 0x3A2150, 0xFF6A10, 0xFFC04D
    m.grip(-4, 2.6, 0x3A2A20, 0x8A5A30)
    m.pommel(-5.0, 2.0, purple, fire)
    m.box(-1.6, 1.6, 4.0, 7.2, 3.2, 0x030106, "leather")                     # the hole itself
    m.box(-1.6, 1.6, 4.0, 7.2, 2.8, 0x030106, "leather", turn=("z", 45))
    m.box(-1.6, 1.6, 4.0, 7.2, 2.8, 0x030106, "leather", turn=("x", 45))
    for ring, (radius, count, size, c) in enumerate(((2.75, 16, 0.85, glowing), (3.7, 20, 0.7, fire), (4.7, 24, 0.5, 0xC9480F))):
        for i in range(count):                                              # accretion disc
            a = math.tau * (i + ring * 0.4) / count
            fade = mix(c, 0xFFF0C0, 0.5 * max(0, math.cos(a - 0.8)))
            m.box(-size * 0.75, size * 0.75, 5.6 + math.sin(a) * radius - size * 0.3, 5.6 + math.sin(a) * radius + size * 0.3, 0.9 - ring * 0.25,
                  fade, glow=15 - ring, turn=("z", round(math.degrees(a) + 90, 1) % 360 - (360 if math.degrees(a) + 90 > 180 else 0)), x=math.cos(a) * radius)
    m.blade(2.3, 9.4, 21, 1.2, night, edge=fire, edge_glow=14, mat="bone")
    m.tip(2.3, 21, 27.5, 1.2, night, edge=fire, steps=7, edge_glow=14, mat="bone")
    for x, y, l, a in ((-0.9, 10, 2.8, 24), (0.7, 11.6, 3.2, -26), (-0.6, 14.4, 3.0, 28), (0.8, 16.8, 3.0, -24), (-0.4, 19.6, 3.0, 20), (0.3, 22.4, 2.6, -16), (-1.3, 13.0, 1.4, -50), (1.4, 15.4, 1.4, 50)):
        m.box(-0.17, 0.17, y, y + l, 1.42, glowing, glow=15, turn=("z", a), x=x)
    for i in range(7):                                                      # debris being dragged in
        a = i * 0.9
        r = 3.1 + i * 0.35
        m.box(-0.35, 0.35, 11 + i * 2.0, 11.7 + i * 2.0, 0.7, purple if i % 2 else 0x5A4A40, "bone", turn=("z", 30 * (-1) ** i), x=math.cos(a) * r, z=math.sin(a) * 1.4)
    return m


def tidal():
    m = Model("tidal_breaker")
    navy, sea, foam, coral, gold, pearl = 0x1B4F8C, 0x35B6D8, 0xE8FBFF, 0xFF7A6B, 0xE0B84A, 0xFFF0F5
    m.grip(-4, 4, 0x174060, 0x3C8FB0, mat="scale")
    m.pommel(-5.0, 2.1, gold, pearl)
    for i, half in enumerate((3.9, 3.3, 2.6, 1.8)):                         # scallop-shell guard
        m.wide(half, 4 + i * 0.8, 4.85 + i * 0.8, 2.4 - i * 0.2, mix(pearl, coral, 0.18 * i), "bone")
    for x in (-2.8, -1.4, 1.4, 2.8):
        m.faces(-0.14, 0.14, 4.1, 6.6, 1.24, dark(coral, 0.1), x=x, turn=("z", -x * 7))
    m.diamond(1.7, 5.2, 3.0, pearl, glow=12)
    for s in (-1, 1):                                                       # coral branches
        for x, y, l, a in ((3.8, 4.4, 2.0, 30), (4.7, 5.4, 1.4, 62), (4.0, 5.8, 1.2, 5)):
            m.box(-0.25, 0.25, y, y + l, 0.55, coral, "bone", turn=("z", -a * s), x=x * s)
    m.blade(2.4, 7.0, 19, 0.95, navy, edge=foam, edge_glow=6)
    m.tip(2.4, 19, 26.5, 0.95, sea, edge=foam, steps=8, edge_glow=6, lean=1.2)
    for i in range(6):                                                      # waves rolling up the blade
        y = 7.6 + i * 2.0
        for j in range(4):
            x = -1.5 + j * 1.0
            h = 0.5 * math.sin(j * 1.2 + i * 0.9)
            m.box(-0.52, 0.52, y + h, y + h + 0.75, 1.14, sea if i % 2 else mix(sea, navy, 0.3), x=x)
            m.box(-0.52, 0.52, y + h + 0.75, y + h + 0.98, 1.2, foam, glow=8, x=x)
    m.pair(2.2, 3.1, 8.2, 8.9, 0.5, foam, glow=6, turn=("z", 45))
    m.pair(2.2, 3.1, 12.2, 12.9, 0.5, foam, glow=6, turn=("z", 45))
    m.pair(2.2, 3.1, 16.2, 16.9, 0.5, foam, glow=6, turn=("z", 45))
    for i, (x, y, s) in enumerate(((3.9, 10, 0.8), (-3.8, 13, 0.7), (3.5, 15.5, 0.5), (-3.4, 18, 0.9), (3.3, 20, 0.6), (-2.9, 22.5, 0.5), (4.4, 12.6, 0.4))):
        m.box(-s / 2, s / 2, y, y + s, s, mix(foam, sea, 0.35), "gem", glow=8, x=x, z=0.5 * (-1) ** i)   # bubbles
    return m


def dragon():
    m = Model("dragon_fang")
    scale, wing, magenta, horn, eye = 0x241B2E, 0x5B2A78, 0xE84DFF, 0xCFC6B8, 0xFF6BFF
    m.grip(-5, 3.6, 0x1E1626, 0x6B3A8A, mat="scale")
    for i in range(4):                                                      # claw pommel holding an orb
        a = math.tau * i / 4 + 0.785
        m.box(-0.3, 0.3, -7.2, -5.0, 0.6, horn, "bone", x=math.cos(a) * 0.95, z=math.sin(a) * 0.95)
    m.box(-0.75, 0.75, -7.0, -5.5, 1.5, magenta, "gem", glow=14)
    m.wide(2.0, 3.6, 6.6, 3.0, scale, "scale")                              # dragon head guard
    m.wide(1.5, 6.6, 8.4, 2.4, light(scale, 0.08), "scale")
    m.wide(1.15, 8.4, 9.6, 1.9, scale, "scale")
    for s in (-1, 1):
        m.faces(-0.5, 0.5, 5.5, 6.2, 1.56, eye, glow=15, x=1.05 * s, turn=("z", 22.5 * s))
        m.faces(-0.2, 0.2, 8.8, 9.2, 1.0, 0x08040C, "leather", x=0.5 * s)
        for i, (x, y, l, a) in enumerate(((1.6, 4.9, 2.6, -28), (2.3, 4.0, 2.2, -45))):
            m.box(-0.4 + i * 0.1, 0.4 - i * 0.1, y - l * 0.1, y + l, 0.9 - i * 0.2, horn, "bone", turn=("z", a * s), x=(x + 0.6) * s)
        for i in range(4):                                                  # folded wings
            m.box(-0.18, 0.18, 2.8 + i * 0.5, 8.4 - i * 0.9, 0.5, light(wing, 0.2), "bone", turn=("z", (-35 - i * 16) * s), x=(3.4 + i * 0.45) * s)
            m.box(-0.75, 0.75, 3.2 + i * 0.5, 7.2 - i * 0.8, 0.18, wing, "leather", turn=("z", (-43 - i * 16) * s), x=(3.6 + i * 0.5) * s)
    for i in range(4):                                                      # teeth around the blade root
        m.faces(-0.16, 0.16, 9.5, 10.5, 0.85, light(horn, 0.4), "bone", x=-0.9 + i * 0.6)
    for i in range(9):                                                      # serrated fang blade
        y = 9.6 + i * 1.75
        x = 0.9 * math.sin(i / 8 * 2.6)
        half = 1.9 * (1 - i / 10.5)
        m.box(-half, half, y, y + 1.85, 1.15 - i * 0.07, scale if i % 2 else light(scale, 0.07), "scale", x=x)
        m.box(half, half + 0.35, y, y + 1.85, 0.4, magenta, glow=13, x=x)
        m.box(-half - 0.35, -half, y, y + 1.85, 0.4, magenta, glow=13, x=x)
        m.box(-0.5, 0.5, y + 0.3, y + 1.2, 0.5, horn, "bone", turn=("z", 45), x=x - half - 0.35)
        m.box(-0.5, 0.5, y + 0.3, y + 1.2, 0.5, horn, "bone", turn=("z", 45), x=x + half + 0.35)
        if i < 7:
            m.diamond(0.85, y + 0.95, 1.5 - i * 0.07, magenta, glow=15, x=x)
    m.box(-0.25, 0.25, 25.3, 27.2, 0.4, 0xFFD0FF, glow=15, x=0.45)
    m.orbit(7, 4.3, 17, 0.55, (magenta, wing), 2.2)
    return m


def godslayer():
    m = Model("godslayer")
    gold, ivory, ruby, shine = 0xE0A526, 0xF6EFD8, 0xE0243C, 0xFFF1A8
    m.grip(-6, 4, 0x6A1624, 0xD9A53A, 0.72)
    m.pommel(-7.3, 2.6, gold, ruby)
    m.wide(4.0, 4, 6.4, 3.0, gold)
    m.wide(3.4, 3.5, 6.9, 2.6, dark(gold, 0.18))
    m.wide(2.5, 3.8, 6.6, 3.5, light(gold, 0.15))
    for i, (x, y, l) in enumerate(((3.6, 4.9, 4.9), (3.7, 6.0, 4.3), (3.7, 7.1, 3.6), (3.6, 8.1, 2.9), (3.5, 9.0, 2.1))):   # five-feather wings
        m.pair(0, l, y - 0.42, y + 0.42, 1.6 - i * 0.22, gold if i % 2 == 0 else light(gold, 0.25), turn=("z", 22.5), x=x)
        m.pair(l - 0.7, l + 0.25, y - 0.25, y + 0.25, 1.3 - i * 0.2, ivory, turn=("z", 22.5), x=x)
    m.pair(0, 1.5, 3.0, 3.7, 1.6, dark(gold, 0.1), turn=("z", -22.5), x=3.5)
    m.blade(3.3, 6.9, 22, 0.95, ivory, edge=0xFFFFFF, step=2.5)
    m.pair(2.0, 2.3, 7.2, 21.6, 1.06, gold)
    m.wide(0.95, 6.9, 25.4, 1.25, gold)
    m.wide(0.42, 6.9, 26.4, 1.5, shine, glow=12)
    m.tip(3.3, 22, 30.4, 0.95, ivory, edge=0xFFFFFF, steps=9)
    for i, y in enumerate((9.2, 12.2, 15.2, 18.2)):                          # runes either side of the core
        for s in (-1, 1):
            m.faces(-0.3, 0.3, y, y + 0.28, 0.56, shine, glow=14, x=1.5 * s)
            m.faces(-0.14, 0.14, y - 0.5, y + 0.9, 0.56, shine, glow=14, x=(1.5 + (0.2 if i % 2 else -0.2)) * s)
        m.diamond(1.15, y + 1.4, 1.9, ruby, glow=13)
    m.diamond(2.5, 5.2, 3.9, ruby, glow=15)
    for a in range(0, 360, 30):                                             # halo behind the guard
        r = math.radians(a)
        m.box(-0.75, 0.75, 9.2 + math.sin(r) * 4.9 - 0.2, 9.2 + math.sin(r) * 4.9 + 0.2, 0.3, shine, glow=14,
              turn=("z", (a + 90) % 180 - (180 if (a + 90) % 180 > 90 else 0)), x=math.cos(r) * 4.9, z=0.0)
    return m


def million():
    m = Model("million_dollar_sword")
    gold, deep, green, diamond, bright = 0xFFC61A, 0xC98A10, 0x18B352, 0x7FF0E8, 0x55FF7F
    m.grip(-6, 4, 0x1F7A42, 0xFFD84D, 0.74)
    m.pommel(-7.4, 2.9, gold, diamond)
    for a in range(0, 360, 60):
        r = math.radians(a)
        m.diamond(0.5, -7.4 + math.sin(r) * 1.75, 0.9, bright, glow=13, x=math.cos(r) * 1.75)
    m.wide(4.3, 4, 6.5, 3.2, gold)
    m.wide(3.7, 3.5, 7.0, 2.7, deep)
    m.wide(2.7, 3.8, 6.8, 3.8, light(gold, 0.2))
    m.rivets([(-3.7, 4.6), (-3.7, 5.9), (3.7, 4.6), (3.7, 5.9)], 1.66, diamond)
    for s in (-1, 1):                                                       # crown towers on each side
        m.box(-1.5, 1.5, 4.0, 6.9, 2.5, deep, x=5.6 * s)
        m.box(-1.2, 1.2, 4.3, 6.6, 2.8, gold, x=5.6 * s)
        for i, h in enumerate((9.0, 10.4, 9.0)):
            m.box(-0.42, 0.42, 6.9, h, 1.5, gold if i == 1 else light(gold, 0.15), x=(4.5 + i * 1.1) * s)
            m.diamond(0.95, h + 0.45, 0.95, diamond if i == 1 else bright, glow=15, x=(4.5 + i * 1.1) * s)
        m.diamond(1.4, 5.4, 3.1, bright, glow=14, x=5.6 * s)
        m.box(-0.7, 0.7, 3.0, 4.0, 1.4, gold, x=5.6 * s)
    m.blade(3.5, 7.0, 23, 1.15, gold, edge=diamond, edge_glow=13, step=2.0)
    m.pair(2.2, 2.55, 7.2, 22.6, 1.28, deep)
    m.wide(1.45, 7.0, 25.4, 1.4, 0x0F7A38)
    m.wide(1.15, 7.0, 25.0, 1.55, green, "gem", glow=8)
    m.tip(3.5, 23, 31.4, 1.15, 0xFFD84D, edge=diamond, steps=9, edge_glow=13)
    for y in (8.0, 12.9, 17.8):                                              # dollar signs
        for x0, x1, y0, y1 in ((-0.8, 0.8, 3.0, 3.5), (-0.8, -0.35, 2.2, 3.0), (-0.8, 0.8, 1.7, 2.2), (0.35, 0.8, 0.9, 1.7), (-0.8, 0.8, 0.4, 0.9), (-0.17, 0.17, -0.1, 4.0)):
            m.faces(x0, x1, y + y0, y + y1, 0.86, 0xF4FFE0, glow=15)
    for i in range(6):                                                      # jewels set into the gold
        m.pair(-0.28, 0.28, 8.2 + i * 2.4, 8.76 + i * 2.4, 1.5, (diamond, bright, 0xFF5A7A)[i % 3], "gem", glow=12, turn=("z", 45), x=1.85)
    m.diamond(2.7, 5.25, 4.2, bright, glow=15)
    m.orbit(10, 5.4, 15.5, 0.75, (0xFFF3B0, diamond, bright), 2.6)           # coins and sparkles in orbit
    m.orbit(8, 4.3, 22.5, 0.55, (0xFFF3B0, gold), 1.4)
    return m


SWORDS = (twig, slime, speedy, venom, tnt, frost, storm, inferno, katana, soul, black_hole, tidal, dragon, godslayer, million)

if __name__ == "__main__":
    for build in SWORDS:
        build().save()
    import render_icons
    render_icons.main([build().name for build in SWORDS])
