#!/usr/bin/env python3
"""Render a source-only v1.4/v1.5 path comparison; this is not a production render."""

from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[4]
GEOMETRY = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry"
OUTPUT = ROOT / "design/stage04-05-waterlight/f2/F2_DERIVED_GEOMETRY_COMPARISON_V1.5.png"
ASSET_FILES = {
    "B02": ("B02_main_perimeter_ribbon_v1_4.svg", "B02_main_perimeter_ribbon_v1_5.svg"),
    "B03": ("B03_secondary_ribbon_left_v1_4.svg", "B03_secondary_ribbon_left_v1_5.svg"),
    "B04": ("B04_secondary_ribbon_right_v1_4.svg", "B04_secondary_ribbon_right_v1_5.svg"),
    "B07": ("B07_corner_loop_top_left_v1_4.svg", "B07_corner_loop_top_left_v1_5.svg"),
    "B08": ("B08_corner_loop_top_right_v1_4.svg", "B08_corner_loop_top_right_v1_5.svg"),
    "B09": ("B09_corner_loop_bottom_left_v1_4.svg", "B09_corner_loop_bottom_left_v1_5.svg"),
    "B10": ("B10_corner_loop_bottom_right_v1_4.svg", "B10_corner_loop_bottom_right_v1_5.svg"),
}
COLORS = {
    "B02": (238, 255, 255, 240), "B03": (45, 223, 242, 235),
    "B04": (42, 177, 218, 225), "B07": (208, 248, 255, 235),
    "B08": (83, 219, 242, 235), "B09": (104, 248, 255, 235),
    "B10": (255, 213, 126, 235),
}


def sample_path(data: str) -> list[tuple[float, float]]:
    tokens = re.findall(r"[MCZ]|[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?", data)
    cursor = 0
    current = (0.0, 0.0)
    points: list[tuple[float, float]] = []
    while cursor < len(tokens):
        command = tokens[cursor]
        cursor += 1
        if command == "M":
            current = (float(tokens[cursor]), float(tokens[cursor + 1]))
            cursor += 2
            points.append(current)
        elif command == "C":
            p0 = current
            p1 = (float(tokens[cursor]), float(tokens[cursor + 1]))
            p2 = (float(tokens[cursor + 2]), float(tokens[cursor + 3]))
            p3 = (float(tokens[cursor + 4]), float(tokens[cursor + 5]))
            cursor += 6
            for step in range(1, 33):
                t = step / 32
                one = 1 - t
                points.append((
                    one**3 * p0[0] + 3 * one**2 * t * p1[0] + 3 * one * t**2 * p2[0] + t**3 * p3[0],
                    one**3 * p0[1] + 3 * one**2 * t * p1[1] + 3 * one * t**2 * p2[1] + t**3 * p3[1],
                ))
            current = p3
        elif command == "Z":
            if points and points[-1] != points[0]:
                points.append(points[0])
        else:
            raise ValueError(f"unsupported comparison path command: {command}")
    return points


def points(version: int, asset_id: str) -> list[tuple[float, float]]:
    folder = "derived_v1_4" if version == 4 else "derived_v1_5"
    path = GEOMETRY / folder / ASSET_FILES[asset_id][version == 5]
    root = ET.parse(path).getroot()
    element = next(node for node in root.iter()
                   if node.tag.rsplit("}", 1)[-1] == "path" and node.attrib.get("id") == asset_id)
    return sample_path(element.attrib["d"])


def main() -> None:
    width, height = 2020, 1320
    canvas = Image.new("RGBA", (width, height), (165, 231, 239, 255))
    draw = ImageDraw.Draw(canvas, "RGBA")
    draw.text((18, 38), "SOURCE-ONLY comparison; not a production render", fill=(25, 67, 81, 255))
    for origin_x, title in ((0, "v1.4 parent — dashed lavender"), (1000, "v1.5 candidate — solid per-asset colors")):
        draw.text((origin_x + 12, 12), title, fill=(15, 75, 92, 255))
        draw.rounded_rectangle((origin_x + 22, 84, origin_x + 978, 1228), radius=78,
                               outline=(255, 255, 255, 220), width=3)
    for asset_id in ASSET_FILES:
        old = [(round(x + 22), round(y + 84)) for x, y in points(4, asset_id)]
        new = [(round(x + 1022), round(y + 84)) for x, y in points(5, asset_id)]
        for index, (a, b) in enumerate(zip(old, old[1:])):
            if index % 8 < 4:
                draw.line((a, b), fill=(153, 73, 171, 210), width=5)
        draw.line(new, fill=COLORS[asset_id], width=6, joint="curve")
    draw.text((28, 1260), "Photo frame reference: [22,28]-[978,1172]; frozen SVG originals and v1.1-v1.4 history are preserved.",
              fill=(25, 67, 81, 255))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUTPUT, optimize=True)
    print(f"wrote source-only comparison: {OUTPUT.relative_to(ROOT)} ({width}x{height})")


if __name__ == "__main__":
    main()
