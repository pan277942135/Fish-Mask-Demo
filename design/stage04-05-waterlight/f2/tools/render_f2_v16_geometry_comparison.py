#!/usr/bin/env python3
"""Render a source-only v1.5/v1.6 B02-B04 comparison; not production evidence."""

from __future__ import annotations

import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[4]
GEOMETRY = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry"
OUTPUT = ROOT / "design/stage04-05-waterlight/f2/F2_DERIVED_GEOMETRY_COMPARISON_V1.6.png"
FILES = {
    "B02": ("B02_main_perimeter_ribbon_v1_5.svg", "B02_main_perimeter_ribbon_v1_6.svg"),
    "B03": ("B03_secondary_ribbon_left_v1_5.svg", "B03_secondary_ribbon_left_v1_6.svg"),
    "B04": ("B04_secondary_ribbon_right_v1_5.svg", "B04_secondary_ribbon_right_v1_6.svg"),
}
COLORS = {"B02": (238, 255, 255, 245), "B03": (45, 223, 242, 235), "B04": (42, 177, 218, 225)}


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
                    one**3*p0[0] + 3*one**2*t*p1[0] + 3*one*t*t*p2[0] + t**3*p3[0],
                    one**3*p0[1] + 3*one**2*t*p1[1] + 3*one*t*t*p2[1] + t**3*p3[1],
                ))
            current = p3
        elif command == "Z":
            if points and points[-1] != points[0]:
                points.append(points[0])
        else:
            raise ValueError(f"unsupported comparison path command: {command}")
    return points


def path_points(version: int, asset_id: str) -> list[tuple[float, float]]:
    folder = f"derived_v1_{version}"
    path = GEOMETRY / folder / FILES[asset_id][version == 6]
    root = ET.parse(path).getroot()
    element = next(node for node in root.iter()
                   if node.tag.rsplit("}", 1)[-1] == "path" and node.attrib.get("id") == asset_id)
    return sample_path(element.attrib["d"])


def main() -> None:
    width, height = 2020, 1320
    canvas = Image.new("RGBA", (width, height), (165, 231, 239, 255))
    draw = ImageDraw.Draw(canvas, "RGBA")
    draw.text((14, 12), "SOURCE-ONLY v1.5 -> v1.6; does not represent GLES output", fill=(25, 67, 81, 255))
    for origin_x, title in ((0, "v1.5 parent — dashed lavender"), (1000, "v1.6 candidate — per-asset colors")):
        draw.text((origin_x + 12, 36), title, fill=(15, 75, 92, 255))
        draw.rounded_rectangle((origin_x + 22, 84, origin_x + 978, 1228), radius=78,
                               outline=(255, 255, 255, 220), width=3)
    for asset_id, color in COLORS.items():
        old = [(round(x + 22), round(y + 84)) for x, y in path_points(5, asset_id)]
        new = [(round(x + 1022), round(y + 84)) for x, y in path_points(6, asset_id)]
        for index, (a, b) in enumerate(zip(old, old[1:])):
            if index % 8 < 4:
                draw.line((a, b), fill=(153, 73, 171, 210), width=5)
        draw.line(new, fill=color, width=7, joint="curve")
    draw.text((28, 1260), "B02-B04 only; B05/B06 and v1.5 corner paths remain source-preserved.",
              fill=(25, 67, 81, 255))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUTPUT, optimize=True)
    print(f"wrote source-only comparison: {OUTPUT.relative_to(ROOT)} ({width}x{height})")


if __name__ == "__main__":
    main()
