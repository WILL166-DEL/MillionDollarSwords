#!/usr/bin/env python3
"""Designs the sword hall, the colosseum and the starting teleporter, and saves them as blueprints the mod places in the world.
Run from the project folder:  python tools/make_builds.py

x/z are measured from the middle of the build and y is the real height. Players walk on top of y = 64."""
import gzip
import json
import math
import random
import struct
from pathlib import Path

import make_models

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "src/main/resources/blueprints"
FLOOR = 64

# Used to pick blocks for the giant statues, and to draw previews.
COLORS = {
    "gold_block": 0xF6D03D, "emerald_block": 0x2BCB57, "diamond_block": 0x62EDE4, "iron_block": 0xDCDCDC, "quartz_block": 0xECE6DF, "netherite_block": 0x433D40,
    "redstone_block": 0xB01905, "black_concrete": 0x080A0F, "gray_concrete": 0x373A3E, "light_gray_concrete": 0x7D7D73, "white_concrete": 0xCFD5D6,
    "red_concrete": 0x8E2121, "orange_concrete": 0xE06101, "yellow_concrete": 0xF1AF15, "lime_concrete": 0x5EA918, "green_concrete": 0x495B24,
    "cyan_concrete": 0x157788, "light_blue_concrete": 0x2489C7, "blue_concrete": 0x2C2E8F, "purple_concrete": 0x641F9C, "magenta_concrete": 0xA9309F,
    "pink_concrete": 0xD5658F, "brown_concrete": 0x603B1F, "purpur_block": 0xA97DA9, "packed_ice": 0x8DB4FA, "blue_ice": 0x74A7FD, "bone_block": 0xE5E1CF,
    "sea_lantern": 0xACC7BE, "glowstone": 0xFFD97A, "shroomlight": 0xF09246, "verdant_froglight": 0xE5F4E4, "pearlescent_froglight": 0xF5F0EF, "ochre_froglight": 0xFAF5CE,
    "crying_obsidian": 0x3A0F70, "obsidian": 0x0F0A18, "amethyst_block": 0x8561BF, "copper_block": 0xC06B4F,
}


class Build:
    def __init__(self):
        self.blocks = {}

    def set(self, x, y, z, block):
        self.blocks[round(x), round(y), round(z)] = block

    def get(self, x, y, z):
        return self.blocks.get((round(x), round(y), round(z)))

    def fill(self, x0, x1, y0, y1, z0, z1, block):
        for x in range(min(x0, x1), max(x0, x1) + 1):
            for y in range(min(y0, y1), max(y0, y1) + 1):
                for z in range(min(z0, z1), max(z0, z1) + 1):
                    self.set(x, y, z, block)

    def island(self, radius, top, depth, rng):
        """The hanging rock under a floating build: only the outside is filled."""
        r = int(radius) + 1

        def bottom(x, z):
            d = math.hypot(x, z) / radius
            if d > 1:
                return None
            bumps = 2.5 * math.sin(x * 0.31) * math.cos(z * 0.27) + 1.6 * math.sin(x * 0.83 + z * 0.61)
            return top - 2 - (1 - d ** 1.7) * depth - bumps * (1 - d)

        for x in range(-r, r + 1):
            for z in range(-r, r + 1):
                low = bottom(x, z)
                if low is None:
                    continue
                around = [bottom(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))]
                reach = max((top if b is None else b) for b in around)
                for y in range(round(low), min(top, round(reach) + 1) + 1):
                    deep = (top - y) / depth
                    pick = rng.random()
                    self.set(x, y, z, "end_stone" if deep > 0.75 and pick < 0.5 else "deepslate" if deep > 0.35 else "blackstone" if pick < 0.5 else "deepslate")
                if rng.random() < 0.035 and low < top - 8:
                    for i in range(rng.randint(1, 4)):
                        self.set(x, round(low) - 1 - i, z, "amethyst_block" if i == 0 else "crying_obsidian" if i == 1 else "obsidian")

    def statue(self, model, scale, cx, base, cz, point_down=True, face="z"):
        """Builds a giant copy of one of the sword models out of blocks."""
        boxes = []
        for b in model.boxes:
            f, t = b["from"], b["to"]
            rot = b.get("rotation")
            boxes.append((f, t, rot, nearest(b["_swatch"][0]), b.get("light_emission", 0)))
        ys = [v for b in model.boxes for v in (b["from"][1], b["to"][1])]
        low, high = min(ys), max(ys)
        cells = {}
        pad = 0.5 / scale * 0.9
        for f, t, rot, block, glow in boxes:
            size = max(t[i] - f[i] for i in range(3)) * 0.8 + pad
            mid = [(f[i] + t[i]) / 2 for i in range(3)]
            lo = [math.floor((mid[i] - size) * scale) for i in range(3)]
            hi = [math.ceil((mid[i] + size) * scale) for i in range(3)]
            for ix in range(lo[0], hi[0] + 1):
                for iy in range(lo[1], hi[1] + 1):
                    for iz in range(lo[2], hi[2] + 1):
                        p = [(ix + 0.5) / scale, (iy + 0.5) / scale, (iz + 0.5) / scale]
                        q = list(p)
                        if rot:
                            a = math.radians(-rot["angle"])
                            i, j = {"x": (1, 2), "y": (2, 0), "z": (0, 1)}[rot["axis"]]
                            du, dv = p[i] - rot["origin"][i], p[j] - rot["origin"][j]
                            q[i] = rot["origin"][i] + du * math.cos(a) - dv * math.sin(a)
                            q[j] = rot["origin"][j] + du * math.sin(a) + dv * math.cos(a)
                        if all(f[k] - (pad if t[k] - f[k] < 1 / scale else 0) * 0.55 <= q[k] <= t[k] + (pad if t[k] - f[k] < 1 / scale else 0) * 0.55 for k in range(3)):
                            cells[ix, iy, iz] = block
        for (ix, iy, iz), block in cells.items():
            x = ix + 0.5 - 8 * scale
            z = iz + 0.5 - 8 * scale
            y = (high * scale - iy - 1) if point_down else (iy - low * scale)
            if face == "x":
                x, z = z, x
            self.set(cx + math.floor(x), base + math.floor(y), cz + math.floor(z), block)

    def save(self, name, extra=None):
        OUT.mkdir(parents=True, exist_ok=True)
        # The game turns covered grass to dirt, so the design does it first.
        plants = ("grass", "allium", "orchid", "daisy", "cornflower", "tulip", "air")
        for (x, y, z), b in list(self.blocks.items()):
            above = self.blocks.get((x, y + 1, z))
            if b == "grass_block" and above and not above.split("[")[0].endswith(plants):
                self.blocks[x, y, z] = "dirt"
        palette = sorted({b if ":" in b else "minecraft:" + b for b in self.blocks.values()})
        index = {b: i for i, b in enumerate(palette)}
        data = struct.pack(">H", len(palette))
        for entry in palette:
            raw = entry.encode()
            data += struct.pack(">H", len(raw)) + raw
        data += struct.pack(">I", len(self.blocks))
        # Column by column, so the game finishes one chunk before starting the next.
        for (x, y, z), b in sorted(self.blocks.items(), key=lambda e: (e[0][0] >> 4, e[0][2] >> 4, e[0][1], e[0][0], e[0][2])):
            data += struct.pack(">hhhH", x, y, z, index[b if ":" in b else "minecraft:" + b])
        (OUT / f"{name}.bin").write_bytes(gzip.compress(data, 9, mtime=0))
        if extra is not None:
            (OUT / f"{name}.json").write_text(json.dumps(extra, indent=1) + "\n")
        print(f"{name}: {len(self.blocks)} blocks, {len(palette)} kinds")


def nearest(color):
    c = make_models.rgb(color)
    return min(COLORS, key=lambda b: sum((p - q) ** 2 * w for p, q, w in zip(c, make_models.rgb(COLORS[b]), (3, 4, 2))))


def outward(x, z):
    return ("east" if x > 0 else "west") if abs(x) > abs(z) else ("south" if z > 0 else "north")


OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}


def stairs(kind, facing, half="bottom"):
    return f"{kind}_stairs[facing={facing},half={half}]"


def polar(angle, radius):
    """0 degrees is south (+z), turning clockwise when seen from above."""
    a = math.radians(angle)
    return -math.sin(a) * radius, math.cos(a) * radius


# ------------------------------------------------------------------ the colosseum

ACCENTS = ["brown", "lime", "orange", "green", "red", "light_blue", "blue", "yellow", "purple", "cyan", "black", "cyan", "magenta", "white", "lime"]


def colosseum():
    b = Build()
    rng = random.Random(11)
    outer = 64
    b.island(outer, FLOOR - 2, 34, rng)

    def stone():
        p = rng.random()
        return "polished_blackstone_bricks" if p < 0.72 else "cracked_polished_blackstone_bricks" if p < 0.9 else "gilded_blackstone" if p < 0.93 else "blackstone"

    # Floor: gold heart, rays, two glowing rings and a worn outer field.
    for x in range(-outer, outer + 1):
        for z in range(-outer, outer + 1):
            d = math.hypot(x, z)
            if d > outer:
                continue
            b.set(x, FLOOR - 1, z, "blackstone")
            angle = math.degrees(math.atan2(x, z)) % 360
            ray = min(abs((angle + 11.25) % 22.5 - 11.25), 99) * math.pi / 180 * d
            big = abs((angle + 22.5) % 45 - 22.5) * math.pi / 180 * d
            if d < 7.4:
                top = "emerald_block" if d < 6.5 else "gold_block"
            elif d < 8.5:
                top = "chiseled_polished_blackstone"
            elif 20.5 <= d < 22.5 or 36.5 <= d < 37.6:
                hot = d < 30
                b.set(x, FLOOR - 1, z, "shroomlight" if hot else "sea_lantern")
                top = "orange_stained_glass" if hot else "cyan_stained_glass"
                if big < 1.6:
                    top = "gold_block"
            elif d < 20.5:
                top = "gilded_blackstone" if big < 0.9 else "red_nether_bricks" if ray < 0.8 else ("polished_deepslate" if (x + z) % 2 else "deepslate_tiles")
            elif d < 36.5:
                top = "red_nether_bricks" if big < 1.2 else "chiseled_polished_blackstone" if abs(d - 29.5) < 0.5 else stone()
            elif d < 47.5:
                top = "gold_block" if abs(d - 40) < 0.5 and ray < 1.2 else "polished_basalt[axis=y]" if big < 1.2 else ("smooth_basalt" if rng.random() < 0.55 else "deepslate_tiles" if rng.random() < 0.7 else "cracked_deepslate_tiles")
            else:
                top = "polished_blackstone_bricks"
            b.set(x, FLOOR, z, top)
    for row, line in enumerate((".#####.", "#..#..#", "#..#...", ".#####.", "...#..#", "#..#..#", ".#####.")):      # $ in the middle
        for col, mark in enumerate(line):
            if mark == "#":
                b.set(col - 3, FLOOR, row - 3, "gold_block")
    for z in (-5, -4, 4, 5):
        b.set(0, FLOOR, z, "gold_block")

    # Eight obelisks with soul fire.
    for i in range(8):
        cx, cz = (round(v) for v in polar(i * 45 + 22.5, 15.5))
        b.fill(cx - 1, cx + 1, 65, 65, cz - 1, cz + 1, "polished_blackstone")
        for dx, dz, f in ((2, 0, "west"), (-2, 0, "east"), (0, 2, "north"), (0, -2, "south")):
            b.set(cx + dx, 65, cz + dz, stairs("polished_blackstone", f))
        b.fill(cx, cx, 66, 71, cz, cz, "polished_blackstone_bricks")
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            b.fill(cx + dx, cx + dx, 66, 68, cz + dz, cz + dz, "polished_blackstone_brick_wall")
            b.set(cx + dx, 72, cz + dz, stairs("polished_blackstone_brick", outward(-dx, -dz), "top"))
        b.set(cx, 69, cz, "crying_obsidian")
        b.set(cx, 72, cz, "soul_soil")
        b.set(cx, 73, cz, "soul_fire")

    # Ruined columns, some fallen.
    for i in range(12):
        angle = i * 30 + 15
        cx, cz = (round(v) for v in polar(angle, 27))
        height = (7, 3, 5, 2)[i % 4]
        b.fill(cx - 1, cx + 1, 65, 65, cz - 1, cz + 1, "chiseled_quartz_block" if i % 2 else "quartz_bricks")
        b.fill(cx, cx, 66, 65 + height, cz, cz, "quartz_pillar[axis=y]")
        if height >= 5:
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    if dx or dz:
                        b.set(cx + dx, 66 + height, cz + dz, "quartz_slab[type=top]")
            b.set(cx, 66 + height, cz, "chiseled_quartz_block")
        else:
            b.set(cx, 66 + height, cz, "quartz_slab[type=bottom]")
            along_x = i % 2 == 0
            for k in range(3, 6):                                          # the broken half lies beside it
                b.set(cx + (k if along_x else 1), 65, cz + (1 if along_x else k), f"quartz_pillar[axis={'x' if along_x else 'z'}]")

    # Four raised forts with stairs on two sides.
    for i in range(4):
        cx, cz = (round(v) for v in polar(i * 90 + 45, 32.5))
        b.fill(cx - 3, cx + 3, 65, 66, cz - 3, cz + 3, "polished_blackstone_bricks")
        b.fill(cx - 2, cx + 2, 66, 66, cz - 2, cz + 2, "red_nether_bricks")
        b.set(cx, 66, cz, "gold_block")
        for k in range(-3, 4):
            for x, z in ((cx + k, cz - 3), (cx + k, cz + 3), (cx - 3, cz + k), (cx + 3, cz + k)):
                if abs(k) > 1:
                    b.set(x, 67, z, "polished_blackstone_brick_wall")
        for dx in (-3, 3):
            for dz in (-3, 3):
                b.fill(cx + dx, cx + dx, 67, 69, cz + dz, cz + dz, "polished_blackstone_bricks")
                b.set(cx + dx, 70, cz + dz, "soul_lantern[hanging=false]")
        for k in (-1, 0, 1):
            for sx, sz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                for step in range(2):
                    px, pz = cx + sx * (4 + step) + (k if sz else 0), cz + sz * (4 + step) + (k if sx else 0)
                    if step == 0:
                        b.set(px, 65, pz, "polished_blackstone_bricks")
                        b.set(px, 66, pz, stairs("polished_blackstone_brick", OPPOSITE[outward(sx, sz)]))
                    else:
                        b.set(px, 65, pz, stairs("polished_blackstone_brick", OPPOSITE[outward(sx, sz)]))

    # Inner wall, seating and outer wall.
    for x in range(-outer, outer + 1):
        for z in range(-outer, outer + 1):
            d = math.hypot(x, z)
            angle = math.degrees(math.atan2(-x, z)) % 360
            gate = min(angle % 90, 90 - angle % 90) * math.pi / 180 * d
            face = outward(x, z)
            if 47.5 <= d < 49.5:                                           # wall around the fighting pit
                for y in range(65, 73):
                    b.set(x, y, z, "chiseled_polished_blackstone" if y == 71 else "gilded_blackstone" if y == 65 and rng.random() < 0.25 else stone())
                b.set(x, 73, z, "polished_blackstone_brick_wall" if d < 48.5 else "polished_blackstone_bricks")
                for y in range(74, 96):
                    if d < 48.5:
                        b.set(x, y, z, "barrier")                          # nobody gets launched into the seats
            elif 49.5 <= d < 60.5:                                         # eleven rows of seats
                row = int(d - 49.5)
                top = 73 + row
                for y in range(65, top):
                    if y > top - 3 or y < 67 or d > 59.5:
                        b.set(x, y, z, "blackstone")
                aisle = min(angle % 30, 30 - angle % 30) * math.pi / 180 * d < 1.1
                if aisle:
                    b.set(x, top, z, stairs("polished_blackstone_brick", face))
                elif row % 2:
                    b.set(x, top, z, stairs("red_nether_brick", face))
                else:
                    b.set(x, top, z, "nether_brick_slab[type=bottom]" if rng.random() < 0.96 else "lantern[hanging=false]")
                    if rng.random() < 0.10 and row > 0:                    # the crowd
                        b.set(x, top, z, rng.choice(ACCENTS) + "_wool")
                        b.set(x, top + 1, z, rng.choice(("jack_o_lantern", "carved_pumpkin")) + f"[facing={OPPOSITE[face]}]")
            elif 60.5 <= d <= 64:                                          # two storeys of arches
                arch = (angle % 10 - 5) * math.pi / 180 * d
                for y in range(63, 97):
                    level = (y - 65) % 15
                    hole = abs(arch) < 2.6 and 3 <= level < 10 + (1 if abs(arch) < 1.6 else 0) + (1 if abs(arch) < 0.7 else 0)
                    if y > 94 and abs(arch) < 3:
                        continue                                           # battlements
                    if hole and y > 66 and y < 94:
                        if 61.5 <= d < 62.5:
                            b.set(x, y, z, "iron_bars")
                        continue
                    band = y in (79, 80, 93, 94)
                    b.set(x, y, z, ("gold_block" if y == 80 and abs(arch) > 4.2 else "chiseled_polished_blackstone" if band else stone()))
            # Gates at the four compass points.
            if gate < 3.2 and 46.5 <= d < 50.5:
                for y in range(65, 72):
                    if y < 70 + (1 if gate < 1.8 else 0):
                        b.set(x, y, z, "iron_bars" if 47.5 <= d < 48.5 else "black_concrete" if d >= 48.5 else "air")
                    elif 46.5 <= d < 48.5:
                        b.set(x, y, z, "gold_block")

    # Fifteen banners on the pit wall, one in the colour of every sword, with lanterns between them.
    for i in range(30):
        angle = i * 12 + 6
        x, z = polar(angle, 47)
        x, z = round(x), round(z)
        if min(angle % 90, 90 - angle % 90) < 6:
            continue
        if i % 2 == 0:
            color = ACCENTS[i // 2]
            for y in range(67, 72):
                b.set(x, y, z, "gold_block" if y == 71 else f"{color}_wool")
        else:
            b.set(x, 71, z, "polished_blackstone_bricks")
            b.set(x, 70, z, "soul_lantern[hanging=true]")
    # Fire bowls on top of the outer wall.
    for i in range(36):
        x, z = polar(i * 10, 62.3)
        x, z = round(x), round(z)
        b.fill(x - 1, x + 1, 97, 97, z - 1, z + 1, "polished_blackstone_brick_slab[type=top]")
        b.set(x, 97, z, "netherrack")
        b.set(x, 98, z, "fire")

    # Giant swords: The $1,000,000 Sword hangs over the middle, four more stand in the corners.
    b.statue(make_models.million(), 1.15, 0, 90, 0)
    for i in range(48):                                                    # halo around it
        x, z = polar(i * 7.5, 15)
        b.set(x, 112, z, "gold_block" if i % 4 else "sea_lantern")
        if i % 4 == 0:
            b.set(x, 113, z, "end_rod[facing=up]")
            b.set(x, 111, z, "end_rod[facing=down]")
    for build, angle in ((make_models.godslayer, 45), (make_models.dragon, 135), (make_models.storm, 225), (make_models.inferno, 315)):
        x, z = polar(angle, 55.5)
        b.statue(build(), 0.95, round(x), 76, round(z))
    return b


# ------------------------------------------------------------------ the sword hall

def hall():
    b = Build()
    rng = random.Random(5)
    wall = 24
    b.island(33, FLOOR - 2, 26, rng)
    for x in range(-33, 34):                                                # garden around the hall
        for z in range(-33, 34):
            d = math.hypot(x, z)
            if d <= 33:
                b.set(x, FLOOR - 1, z, "dirt")
                b.set(x, FLOOR, z, "grass_block" if d > wall + 3 else "smooth_quartz")
                if wall + 3 < d < 32 and rng.random() < 0.22:
                    b.set(x, 65, z, rng.choice(("short_grass", "short_grass", "allium", "blue_orchid", "oxeye_daisy", "cornflower", "pink_tulip")))
                if 32 <= d:
                    b.set(x, 65, z, "quartz_slab[type=bottom]")

    # Marble floor with a gold sunburst and a red carpet ring that joins every stand.
    for x in range(-wall, wall + 1):
        for z in range(-wall, wall + 1):
            d = math.hypot(x, z)
            if d > wall + 2.5:
                continue
            angle = math.degrees(math.atan2(-x, z)) % 360
            ray = abs((angle + 12) % 24 - 12) * math.pi / 180 * d
            if d < 7.5:
                top = "gold_block" if 6.4 <= d else "emerald_block" if 5.4 <= d else "smooth_quartz"
            elif d < 11.5:
                top = "gold_block" if ray < 0.45 else ("polished_blackstone" if (x + z) % 2 else "smooth_quartz")
            elif d < 14.5:
                top = "red_wool" if 12.3 <= d < 13.7 else "polished_blackstone"
            elif d < 20.5:
                top = "gold_block" if 19.5 <= d else ("quartz_bricks" if (x // 2 + z // 2) % 2 else "calcite")
            else:
                top = "polished_deepslate"
            b.set(x, FLOOR, z, top)
            if 11.5 <= d < 14.5 and abs(d - 13) < 0.4 and round(angle) % 24 == 12:
                b.set(x, FLOOR, z, "sea_lantern")
    b.fill(-1, 1, FLOOR, FLOOR, 7, 15, "red_wool")                          # aisle from the teleporter to the middle

    # Fifteen bays. The teleporter fills the south one and the $1,000,000 Sword gets the middle of the room.
    panel = {"twig_sword": ("spruce_planks", "brown"), "slime_slapper": ("slime_block", "lime"), "speedy_blade": ("cut_copper", "orange"), "venom_fang": ("moss_block", "green"),
             "tnt_sword": ("tnt", "red"), "frost_reaver": ("packed_ice", "light_blue"), "storm_blade": ("lapis_block", "blue"), "inferno_cleaver": ("magma_block", "orange"),
             "void_katana": ("crying_obsidian", "purple"), "soul_reaper": ("bone_block[axis=y]", "cyan"), "black_hole_sword": ("obsidian", "orange"), "tidal_breaker": ("dark_prismarine", "cyan"),
             "dragon_fang": ("purpur_block", "magenta"), "godslayer": ("gold_block", "white")}
    stands = []
    names = [s().name for s in make_models.SWORDS]
    for x in range(-wall - 3, wall + 4):
        for z in range(-wall - 3, wall + 4):
            d = math.hypot(x, z)
            if not 20.5 <= d < wall + 1.5:
                continue
            angle = math.degrees(math.atan2(-x, z)) % 360
            bay = int((angle + 12) // 24) % 15
            off = ((angle + 12) % 24 - 12) * math.pi / 180 * d
            pillar = abs(off) > 3.3
            back = d >= 22.5
            for y in range(65, 80):
                if d >= wall + 0.5 and not pillar:
                    continue
                if pillar:
                    block = "chiseled_quartz_block" if y in (65, 78) else "gold_block" if y in (66, 77) else "quartz_pillar[axis=y]" if d < 21.5 else "quartz_bricks"
                elif y >= 77:
                    block = "quartz_bricks" if y < 79 else "gold_block"
                elif y == 76 and not back:
                    block = stairs("quartz", outward(x, z), "top")
                elif back:
                    if bay == 0:
                        block = "black_concrete" if d >= 23.5 else "amethyst_block" if abs(off) > 2.3 or y > 74 else "purple_stained_glass"
                    else:
                        main, color = panel[names[bay - 1]]
                        glass = abs(off) < 1.4 and 67 <= y <= 74
                        if d >= 23.5:
                            block = "sea_lantern" if glass else "quartz_bricks"
                        else:
                            block = f"{color}_stained_glass" if glass else "gold_block" if abs(off) < 2.1 and 66 <= y <= 75 else main
                else:
                    continue
                b.set(x, y, z, block)
    for bay in range(1, 15):
        x, z = (round(v) for v in polar(bay * 24, 17.5))
        for dx in range(-2, 3):                                             # two-step plinth
            for dz in range(-2, 3):
                if abs(dx) + abs(dz) < 4:
                    b.set(x + dx, 65, z + dz, "quartz_slab[type=bottom]" if max(abs(dx), abs(dz)) == 2 else "polished_blackstone")
        b.set(x, 66, z, "milliondollarswords:sword_stand")
        for y in (67, 68, 69):
            b.set(x, y, z, "milliondollarswords:sword_case")
        stands.append({"sword": names[bay - 1], "x": x, "y": 66, "z": z, "scale": 1.15})
        for dx, dz in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
            b.set(x + dx, 66, z + dz, "candle[candles=3,lit=true]")
        lx, lz = (round(v) for v in polar(bay * 24 + 12, 19.3))             # lamp posts between bays
        b.fill(lx, lx, 65, 67, lz, lz, "quartz_pillar[axis=y]")
        b.set(lx, 68, lz, "gold_block")
        b.set(lx, 69, lz, "lantern[hanging=false]")

    # The grand dais.
    for x in range(-6, 7):
        for z in range(-6, 7):
            d = math.hypot(x, z)
            if d < 5.5:
                b.set(x, 65, z, "quartz_slab[type=bottom]" if d >= 4.5 else "gold_block" if d >= 3.5 else "smooth_quartz")
            if d < 3.5:
                b.set(x, 66, z, "gold_block" if d < 2.5 else "quartz_slab[type=bottom]")
            if d < 1.5:
                b.set(x, 67, z, "emerald_block")
    b.set(0, 68, 0, "milliondollarswords:sword_stand")
    for y in range(69, 74):
        b.set(0, y, 0, "milliondollarswords:sword_case")
    stands.append({"sword": "million_dollar_sword", "x": 0, "y": 68, "z": 0, "scale": 1.9})
    for i in range(4):
        x, z = (round(v) for v in polar(i * 90 + 45, 5.2))
        b.fill(x, x, 65, 68, z, z, "quartz_pillar[axis=y]")
        b.set(x, 69, z, "diamond_block")
        b.set(x, 70, z, "end_rod[facing=up]")

    # Dome: gold ribs, coloured glass and an open eye at the top.
    for x in range(-wall - 2, wall + 3):
        for z in range(-wall - 2, wall + 3):
            for y in range(80, 102):
                r = math.sqrt(x * x + z * z + ((y - 79) * 1.22) ** 2)
                if not wall - 0.5 <= r < wall + 0.75:
                    continue
                d = math.hypot(x, z)
                if d < 4:
                    continue
                angle = math.degrees(math.atan2(-x, z)) % 360
                rib = abs(((angle + 12) % 24) - 12)
                rib = (12 - rib) * math.pi / 180 * d
                ring = y in (80, 88, 95)
                b.set(x, y, z, "gold_block" if rib < 0.75 or ring else ("light_blue_stained_glass" if y < 88 else "blue_stained_glass" if y < 95 else "purple_stained_glass"))
    for i in range(24):
        x, z = polar(i * 15, 4)
        b.set(x, 98, z, "gold_block")
        b.set(x, 99, z, "gold_block" if i % 2 else "sea_lantern")
    # Chandelier.
    b.fill(0, 0, 90, 98, 0, 0, "gold_block")
    for dx in range(-4, 5):
        b.set(dx, 98, 0, "gold_block")
        b.set(0, 98, dx, "gold_block")
    for radius, y in ((6, 89), (3.4, 86)):
        for i in range(40):
            x, z = polar(i * 9, radius)
            b.set(x, y, z, "gold_block" if i % 5 else "glowstone")
            if i % 5 == 0:
                b.set(x, y - 1, z, "end_rod[facing=down]")
        for k in range(-int(radius), int(radius) + 1):
            b.set(k, y, 0, "gold_block")
            b.set(0, y, k, "gold_block")
    b.fill(0, 0, 85, 90, 0, 0, "sea_lantern")
    # A giant gold sword on the roof.
    b.statue(make_models.million(), 0.55, 0, 100, 0, point_down=False)

    # Teleporter bay, and a counter that buys your loot.
    pads = []
    for dx in range(-3, 4):
        for dz in range(-2, 3):
            b.set(dx, 65, 19 + dz, "air")
    for dx in (-1, 0, 1):
        for dz in (-1, 0, 1):
            b.set(dx, FLOOR, 18 + dz, "crying_obsidian" if (dx + dz) % 2 else "purpur_block")
    b.set(0, 65, 18, "milliondollarswords:teleporter_pad")
    pads.append([0, 65, 18])
    for s in (-1, 1):
        b.fill(3 * s, 3 * s, 65, 69, 19, 19, "purpur_pillar[axis=y]")
        b.set(3 * s, 70, 19, "end_rod[facing=up]")
        cx = 5 * s
        b.set(cx, 65, 15, "milliondollarswords:sword_shop")
    b.save("hall", {"arrival": [0.5, 65, 14.5], "pads": pads, "stands": stands, "counters": [[-5, 65, 15], [5, 65, 15]]})
    return b


# ------------------------------------------------------------------ the starting teleporter

def start_pad():
    b = Build()
    for x in range(-3, 4):
        for z in range(-3, 4):
            d = math.hypot(x, z)
            if d > 3.7:
                continue
            for y in range(1, 7):
                b.set(x, y, z, "air")
            b.set(x, -1, z, "deepslate_bricks")
            b.set(x, 0, z, "sea_lantern" if (abs(x), abs(z)) in ((2, 0), (0, 2)) else "purpur_block" if d < 1.5 else "polished_deepslate" if d < 2.9 else "deepslate_tiles")
    b.set(0, 0, 0, "crying_obsidian")
    b.set(0, 1, 0, "milliondollarswords:teleporter_pad")
    for sx in (-1, 1):
        for sz in (-1, 1):
            b.set(2 * sx, 1, 2 * sz, "chiseled_deepslate")
            b.fill(2 * sx, 2 * sx, 2, 3, 2 * sz, 2 * sz, "purpur_pillar[axis=y]")
            b.set(2 * sx, 4, 2 * sz, "amethyst_block")
            b.set(2 * sx, 5, 2 * sz, "end_rod[facing=up]")
    for k in (-1, 0, 1):                                                    # arch over the back
        b.set(k, 5, -2, "gold_block" if k == 0 else "purpur_block")
    for sx in (-1, 1):
        b.set(2 * sx, 4, -2, "purpur_block")
        b.set(2 * sx, 5, -2, stairs("purpur", "east" if sx < 0 else "west"))
    b.set(0, 6, -2, "end_rod[facing=up]")
    b.set(0, 4, -2, "soul_lantern[hanging=true]")
    return b


if __name__ == "__main__":
    import sys
    builds = {"colosseum": colosseum(), "hall": hall(), "start_pad": start_pad()}
    builds["colosseum"].save("colosseum")
    builds["start_pad"].save("start_pad")
    if len(sys.argv) > 1:                                                   # optional: dump for a preview
        Path(sys.argv[1]).write_text(json.dumps({n: [[*k, v] for k, v in b.blocks.items()] for n, b in builds.items()}))
