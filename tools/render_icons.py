"""Turns the 3D models into 64x64 inventory icons. Called by make_models.py."""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

ASSETS = Path(__file__).resolve().parent.parent / "src/main/resources/assets/milliondollarswords"


def turn(axis, degrees):
    t = math.radians(degrees)
    c, s = math.cos(t), math.sin(t)
    return np.array({"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]], "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


CORNERS = {"north": [(1, 1, 0), (0, 1, 0), (0, 0, 0), (1, 0, 0)], "south": [(0, 1, 1), (1, 1, 1), (1, 0, 1), (0, 0, 1)],
           "west": [(0, 1, 0), (0, 1, 1), (0, 0, 1), (0, 0, 0)], "east": [(1, 1, 1), (1, 1, 0), (1, 0, 0), (1, 0, 1)],
           "up": [(0, 1, 0), (1, 1, 0), (1, 1, 1), (0, 1, 1)], "down": [(0, 0, 1), (1, 0, 1), (1, 0, 0), (0, 0, 0)]}


def quads(name):
    model = json.loads((ASSETS / f"models/item/{name}_in_hand.json").read_text())
    texture = np.array(Image.open(ASSETS / f"textures/item/{name}_3d.png").convert("RGB")).astype(float)
    result = []
    for e in model["elements"]:
        ends = np.array([e["from"], e["to"]], float)
        for side, corners in CORNERS.items():
            points = np.array([[ends[c[i]][i] for i in range(3)] for c in corners])
            if "rotation" in e:
                origin = np.array(e["rotation"]["origin"], float)
                points = (points - origin) @ turn(e["rotation"]["axis"], e["rotation"]["angle"]).T + origin
            result.append((points - 8, e["faces"][side]["uv"], e.get("light_emission", 0)))
    return result, texture


def draw(name, view, width, height, scale, center=(0, 0)):
    """A small software renderer. Returns RGB and a coverage mask."""
    faces, texture = quads(name)
    depth = np.full((height, width), -1e9)
    image = np.zeros((height, width, 3))
    size = texture.shape[0] / 16
    for points, uv, glow in faces:
        p = points @ view.T
        normal = np.cross(p[1] - p[0], p[3] - p[0])
        normal /= np.linalg.norm(normal) + 1e-9
        if normal[2] > 0:
            continue
        normal = -normal
        light = 1.06 if glow else 0.52 + 0.36 * normal[2] + 0.22 * max(0, normal[1]) + 0.08 * max(0, -normal[0])
        a = np.array([(p[0][0] - center[0]) * scale + width / 2, height / 2 - (p[0][1] - center[1]) * scale])
        e1 = np.array([(p[1][0] - p[0][0]) * scale, -(p[1][1] - p[0][1]) * scale])
        e2 = np.array([(p[3][0] - p[0][0]) * scale, -(p[3][1] - p[0][1]) * scale])
        det = e1[0] * e2[1] - e1[1] * e2[0]
        if abs(det) < 1e-6:
            continue
        xs = [a[0], a[0] + e1[0], a[0] + e2[0], a[0] + e1[0] + e2[0]]
        ys = [a[1], a[1] + e1[1], a[1] + e2[1], a[1] + e1[1] + e2[1]]
        x0, x1, y0, y1 = max(0, int(min(xs))), min(width, int(max(xs)) + 2), max(0, int(min(ys))), min(height, int(max(ys)) + 2)
        if x0 >= x1 or y0 >= y1:
            continue
        gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5 - a[0], np.arange(y0, y1) + 0.5 - a[1])
        s = (gx * e2[1] - gy * e2[0]) / det
        t = (gy * e1[0] - gx * e1[1]) / det
        z = p[0][2] + s * (p[1][2] - p[0][2]) + t * (p[3][2] - p[0][2])
        mask = (s >= 0) & (s <= 1) & (t >= 0) & (t <= 1) & (z > depth[y0:y1, x0:x1])
        if not mask.any():
            continue
        u = ((uv[0] + s * (uv[2] - uv[0])) * size).astype(int).clip(0, texture.shape[1] - 1)
        v = ((uv[1] + t * (uv[3] - uv[1])) * size).astype(int).clip(0, texture.shape[0] - 1)
        depth[y0:y1, x0:x1][mask] = z[mask]
        image[y0:y1, x0:x1][mask] = np.clip(texture[v, u][mask] * light, 0, 255)
    return image, depth > -1e8


def icon(name):
    faces, _ = quads(name)
    view = turn("z", -45) @ turn("y", 20)
    points = np.concatenate([f[0] for f in faces]) @ view.T
    low, high = points[:, :2].min(0), points[:, :2].max(0)
    big = 256
    image, mask = draw(name, view, big, big, (big - 20) / max(high - low), (low + high) / 2)
    k = big // 64
    weight = mask.reshape(64, k, 64, k).mean((1, 3))
    color = (image * mask[..., None]).reshape(64, k, 64, k, 3).mean((1, 3)) / np.maximum(weight, 1e-6)[..., None]
    solid = weight > 0.3
    out = np.zeros((64, 64, 4), "uint8")
    out[solid, :3] = np.clip(color[solid] * 1.05, 0, 255)
    out[solid, 3] = 255
    near = np.zeros_like(solid)
    near[1:] |= solid[:-1]
    near[:-1] |= solid[1:]
    near[:, 1:] |= solid[:, :-1]
    near[:, :-1] |= solid[:, 1:]
    out[near & ~solid] = (20, 16, 26, 255)
    Image.fromarray(out).save(ASSETS / f"textures/item/{name}.png")


def main(names):
    for name in names:
        icon(name)
    print(f"{len(names)} icons drawn")
