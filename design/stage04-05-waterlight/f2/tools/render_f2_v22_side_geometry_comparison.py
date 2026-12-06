#!/usr/bin/env python3
"""Render reproducible source-to-reference overlays for the F2.2 B03/B04 spacing candidate."""

from __future__ import annotations

import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[4]
F2 = ROOT / "design/stage04-05-waterlight/f2"
RUNTIME = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry"
REFERENCE = ROOT / "design/stage04-05-waterlight/references/05_PATH_TO_FISH_光丝寻鱼.png"
ROI = json.loads((F2 / "F2_REFERENCE_ROI_MEASUREMENTS.json").read_text(encoding="utf-8"))
FRAME = json.loads((F2 / "F2_MESH_GEOMETRY_CONTRACT.json").read_text(encoding="utf-8"))["referenceFrame"]
BOUNDS = ROI["referencePhotoBounds"]["boundsPx"]
SPECS = {
    "B03": ("B03_secondary_ribbon_left_v2_1.svg", "B03_secondary_ribbon_left_v2_2.svg", (20, 225, 248, 255)),
    "B04": ("B04_secondary_ribbon_right_v2_1.svg", "B04_secondary_ribbon_right_v2_2.svg", (255, 207, 102, 255)),
}


def sample_path(path: Path) -> list[tuple[float, float]]:
    root = ET.parse(path).getroot()
    node = next(element for element in root.iter()
                if element.tag.rsplit("}", 1)[-1] == "path")
    tokens = re.findall(r"[MC]|[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?", node.attrib["d"])
    cursor = 0
    command = ""
    current = (0.0, 0.0)
    points: list[tuple[float, float]] = []
    while cursor < len(tokens):
        if tokens[cursor] in {"M", "C"}:
            command = tokens[cursor]
            cursor += 1
        if command == "M":
            current = (float(tokens[cursor]), float(tokens[cursor + 1]))
            cursor += 2
            points.append(current)
            command = "C"
            continue
        if command != "C" or cursor + 6 > len(tokens):
            raise ValueError(f"unsupported path stream in {path}")
        p0 = current
        p1 = (float(tokens[cursor]), float(tokens[cursor + 1]))
        p2 = (float(tokens[cursor + 2]), float(tokens[cursor + 3]))
        p3 = (float(tokens[cursor + 4]), float(tokens[cursor + 5]))
        cursor += 6
        for step in range(1, 33):
            t = step / 32
            u = 1 - t
            points.append((u**3*p0[0] + 3*u*u*t*p1[0] + 3*u*t*t*p2[0] + t**3*p3[0],
                           u**3*p0[1] + 3*u*u*t*p1[1] + 3*u*t*t*p2[1] + t**3*p3[1]))
        current = p3
    return points


def map_to_reference(point: tuple[float, float]) -> tuple[int, int]:
    x0, y0, x1, y1 = (BOUNDS[key] for key in ("x0", "y0", "x1", "y1"))
    left, top, right, bottom = FRAME["photoBounds"]
    return (round(x0 + (point[0] - left) / (right - left) * (x1 - x0)),
            round(y0 + (point[1] - top) / (bottom - top) * (y1 - y0)))


def dashed(draw: ImageDraw.ImageDraw, points: list[tuple[int, int]], color: tuple[int, int, int, int]) -> None:
    for index, (start, end) in enumerate(zip(points, points[1:])):
        if (index // 6) % 2 == 0:
            draw.line((start, end), fill=color, width=2)


def main() -> None:
    reference = Image.open(REFERENCE).convert("RGBA")
    overlay = Image.new("RGBA", reference.size, (0, 0, 0, 0))
    overlay_draw = ImageDraw.Draw(overlay, "RGBA")
    combined = reference.copy()
    combined_draw = ImageDraw.Draw(combined, "RGBA")
    crops = []
    for asset, (old_name, new_name, color) in SPECS.items():
        parent = F2 / "geometry/derived_v2_1" / old_name
        candidate = RUNTIME / "derived_v2_2" / new_name
        old_pixels = [map_to_reference(point) for point in sample_path(parent)]
        new_pixels = [map_to_reference(point) for point in sample_path(candidate)]
        old_color = (245, 55, 179, 235)
        dashed(overlay_draw, old_pixels, old_color)
        dashed(combined_draw, old_pixels, old_color)
        overlay_draw.line(new_pixels, fill=color, width=3)
        combined_draw.line(new_pixels, fill=color, width=3)
        x0, y0, x1, y1 = (BOUNDS[key] for key in ("x0", "y0", "x1", "y1"))
        crop = combined.crop((max(0, x0 - 60), y0 + 155, min(reference.width, x1 + 60), y1 - 130))
        crops.append((asset, crop))

    overlay.save(F2 / "F2_DERIVED_GEOMETRY_OVERLAY_V2.2.png", optimize=True)
    comparison = Image.new("RGBA", (crops[0][1].width + crops[1][1].width + 24,
                                     max(crops[0][1].height, crops[1][1].height) + 42),
                           (232, 247, 248, 255))
    draw = ImageDraw.Draw(comparison)
    x = 0
    for name, crop in crops:
        draw.text((x + 8, 8), f"{name}: v2.1 parent dashed magenta / v2.2 translated solid", fill=(16, 66, 78, 255))
        comparison.alpha_composite(crop, (x, 34))
        x += crop.width + 24
    comparison.save(F2 / "F2_DERIVED_GEOMETRY_LOCAL_COMPARISON_V2.2.png", optimize=True)
    print("wrote transparent overlay and photo-edge local comparison; not production render evidence")


if __name__ == "__main__":
    main()
