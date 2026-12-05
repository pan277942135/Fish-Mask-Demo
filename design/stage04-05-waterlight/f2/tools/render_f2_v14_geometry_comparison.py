#!/usr/bin/env python3
"""Render an explicitly source-only v1.3/v1.4 SVG geometry overlay for review."""

from __future__ import annotations

import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[4]
DESIGN = ROOT / "design/stage04-05-waterlight/f2"
RUNTIME = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry"
CONTRACT = DESIGN / "F2_MESH_GEOMETRY_CONTRACT.json"
OUTPUT = DESIGN / "F2_DERIVED_GEOMETRY_COMPARISON_V1.4.png"
ASSET_IDS = ("B02", "B03", "B04", "B07", "B08", "B09", "B10")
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


def path_for(version: str, asset_id: str) -> Path:
    contract = json.loads(CONTRACT.read_text(encoding="utf-8"))
    spec = next(row for row in contract["paths"] if row["assetId"] == asset_id)
    if version == "v1.4":
        return ROOT / "app/src/main/assets" / spec["sourcePath"]
    filename = Path(spec["sourcePath"]).name.replace("v1_4", "v1_3")
    return ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v1_3" / filename


def points_for(version: str, asset_id: str) -> list[tuple[float, float]]:
    svg = ET.parse(path_for(version, asset_id)).getroot()
    path = next(node for node in svg.iter() if node.tag.rsplit("}", 1)[-1] == "path" and node.attrib.get("id") == asset_id)
    return sample_path(path.attrib["d"])


def draw_panel(draw: ImageDraw.ImageDraw, origin_x: int, title: str) -> None:
    draw.text((origin_x + 12, 12), title, fill=(15, 75, 92, 255))
    frame = (origin_x + 22, 84, origin_x + 978, 1228)
    draw.rounded_rectangle(frame, radius=78, outline=(255, 255, 255, 220), width=3)


def main() -> None:
    width, height = 2020, 1320
    canvas = Image.new("RGBA", (width, height), (165, 231, 239, 255))
    draw = ImageDraw.Draw(canvas, "RGBA")
    draw.text((18, 38), "SOURCE-ONLY geometry comparison; this is not a production render", fill=(25, 67, 81, 255))
    draw_panel(draw, 0, "v1.3 parent — dashed lavender")
    draw_panel(draw, 1000, "v1.4 production candidate — solid per-asset colors")
    for asset_id in ASSET_IDS:
        old_points = points_for("v1.3", asset_id)
        new_points = points_for("v1.4", asset_id)
        old_xy = [(round(x + 22), round(y + 84)) for x, y in old_points]
        new_xy = [(round(x + 1022), round(y + 84)) for x, y in new_points]
        # The first panel shows the v1.3 source path; its lavender segments are a clear baseline.
        for index, (a, b) in enumerate(zip(old_xy, old_xy[1:])):
            if index % 8 < 4:
                draw.line((a, b), fill=(153, 73, 171, 210), width=5)
        draw.line(new_xy, fill=COLORS[asset_id], width=6, joint="curve")
    draw.text((28, 1260), "Photo frame reference: [22,28]-[978,1172]; original SVG sources and v1.3 history are preserved.",
              fill=(25, 67, 81, 255))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUTPUT, optimize=True)
    print(f"wrote source-only comparison: {OUTPUT.relative_to(ROOT)} ({width}x{height})")


if __name__ == "__main__":
    main()
