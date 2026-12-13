#!/usr/bin/env python3
"""Renders the Gasolum launcher icon to a 512 px PNG."""

import math
import re
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

MINT = (184, 242, 208)
CHARCOAL = (19, 42, 35)
SIZE = 512
SUPERSAMPLE = 4

BODY = (
    "M18,42 L20,34 C21,31 24,30 28,31 L66,40 C86,45 106,54 132,69 L138,62 "
    "C141,59 145,59 150,61 L198,88 C206,93 210,101 210,111 L210,121 "
    "C210,124 208,126 205,127 L232,184 C234,188 233,191 230,194 L238,208 "
    "L220,220 L211,206 C207,207 204,205 202,202 L192,184 L168,201 "
    "C165,203 163,201 164,197 L168,188 C169,186 167,185 165,187 L156,195 "
    "C153,198 150,197 148,193 L122,135 C119,129 119,123 122,116 L128,101 "
    "L122,95 L126,87 L118,83 L117,87 L110,78 L105,75 L104,79 L97,71 L92,69 "
    "L91,73 L84,66 L79,64 L77,68 L67,61 L24,51 C20,50 18,47 18,42 Z "
    "M136,123 C132,127 131,133 134,140 L151,178 C153,182 155,183 158,181 "
    "L160,179 L143,141 C141,136 142,130 145,125 C142,121 139,121 136,123 Z "
    "M155,127 L148,134 L165,173 L185,159 L166,127 Z"
)
DROP = (
    "M-2,95 C-2,95 5,106 5,112 C5,116.5 1.8,119.5 -2,119.5 "
    "C-5.8,119.5 -9,116.5 -9,112 C-9,106 -2,95 -2,95 Z"
)


def subpaths(path: str) -> list[list[tuple[float, float]]]:
    tokens = re.findall(r"[MLCZ]|-?\d+(?:\.\d+)?", path)
    result: list[list[tuple[float, float]]] = []
    current: list[tuple[float, float]] = []
    cursor = (0.0, 0.0)
    start = (0.0, 0.0)
    index = 0

    def take(count: int) -> list[float]:
        nonlocal index
        values = [float(tokens[index + i]) for i in range(count)]
        index += count
        return values

    while index < len(tokens):
        command = tokens[index]
        index += 1
        if command == "M":
            if current:
                result.append(current)
            cursor = tuple(take(2))
            start = cursor
            current = [cursor]
        elif command == "L":
            cursor = tuple(take(2))
            current.append(cursor)
        elif command == "C":
            p0 = cursor
            p1 = tuple(take(2))
            p2 = tuple(take(2))
            p3 = tuple(take(2))
            for step in range(1, 31):
                t = step / 30
                x = (
                    (1 - t) ** 3 * p0[0]
                    + 3 * (1 - t) ** 2 * t * p1[0]
                    + 3 * (1 - t) * t**2 * p2[0]
                    + t**3 * p3[0]
                )
                y = (
                    (1 - t) ** 3 * p0[1]
                    + 3 * (1 - t) ** 2 * t * p1[1]
                    + 3 * (1 - t) * t**2 * p2[1]
                    + t**3 * p3[1]
                )
                current.append((x, y))
            cursor = p3
        elif command == "Z":
            cursor = start
            if current:
                result.append(current)
            current = []
    if current:
        result.append(current)
    return result


def rotate(point: tuple[float, float], degrees: float, pivot=(128.0, 128.0)):
    angle = math.radians(degrees)
    dx, dy = point[0] - pivot[0], point[1] - pivot[1]
    return (
        pivot[0] + dx * math.cos(angle) - dy * math.sin(angle),
        pivot[1] + dx * math.sin(angle) + dy * math.cos(angle),
    )


def render() -> Image.Image:
    body = [[rotate(p, -16) for p in ring] for ring in subpaths(BODY)]
    drop = [[rotate(p, -16) for p in ring] for ring in subpaths(DROP)]
    points = [p for ring in body + drop for p in ring]
    min_x = min(p[0] for p in points)
    max_x = max(p[0] for p in points)
    min_y = min(p[1] for p in points)
    max_y = max(p[1] for p in points)

    canvas = SIZE * SUPERSAMPLE
    target = canvas * 0.62
    scale = min(target / (max_x - min_x), target / (max_y - min_y))
    offset_x = (canvas - (max_x - min_x) * scale) / 2 - min_x * scale
    offset_y = (canvas - (max_y - min_y) * scale) / 2 - min_y * scale

    def project(ring):
        return [((x * scale) + offset_x, (y * scale) + offset_y) for x, y in ring]

    mask = np.zeros((canvas, canvas), dtype=bool)
    for ring in body:
        layer = Image.new("1", (canvas, canvas), 0)
        ImageDraw.Draw(layer).polygon(project(ring), fill=1)
        mask ^= np.array(layer, dtype=bool)
    for ring in drop:
        layer = Image.new("1", (canvas, canvas), 0)
        ImageDraw.Draw(layer).polygon(project(ring), fill=1)
        mask |= np.array(layer, dtype=bool)

    rgb = np.zeros((canvas, canvas, 3), dtype=np.uint8)
    rgb[:] = MINT
    rgb[mask] = CHARCOAL
    image = Image.fromarray(rgb, "RGB").resize((SIZE, SIZE), Image.LANCZOS)
    return image


def main() -> None:
    root = Path(__file__).resolve().parents[2]
    icon = render()
    targets = [root / "artwork" / "icon.png"]
    targets += sorted((root / "fastlane" / "metadata" / "android").glob("*/images/icon.png"))
    for target in targets:
        target.parent.mkdir(parents=True, exist_ok=True)
        icon.save(target, format="PNG")
        print(target.relative_to(root))


if __name__ == "__main__":
    main()
