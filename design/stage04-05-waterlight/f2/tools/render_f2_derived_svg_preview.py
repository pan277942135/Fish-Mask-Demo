#!/usr/bin/env python3
"""Render the current F2 derived cubic paths as a source-only layout preview."""

from __future__ import annotations

import math
import json
import re
import argparse
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[4]
ASSETS = ROOT / "app/src/main/assets"
CONTRACT = ROOT / "design/stage04-05-waterlight/f2/F2_MESH_GEOMETRY_CONTRACT.json"
OUTPUT_DIR = ROOT / "design/stage04-05-waterlight/f2"
SCALE = 1
PADDING = 24
COLORS = {
    "B02": (225, 255, 255, 245), "B03": (60, 225, 243, 230),
    "B04": (43, 192, 227, 220), "B05": (25, 207, 147, 245),
    "B06": (255, 202, 104, 255), "B07": (230, 255, 255, 245),
    "B08": (100, 235, 252, 245), "B09": (105, 245, 255, 245),
    "B10": (255, 217, 142, 245),
}


def sample_path(data: str) -> list[tuple[float, float]]:
    tokens = re.findall(r"[MCZ]|[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?", data)
    cursor = 0
    command = ""
    current = (0.0, 0.0)
    points: list[tuple[float, float]] = []
    while cursor < len(tokens):
        if tokens[cursor] in {"M", "C", "Z"}:
            command = tokens[cursor]
            cursor += 1
        if command == "M":
            current = (float(tokens[cursor]), float(tokens[cursor + 1]))
            cursor += 2
            points.append(current)
            command = "L"
        elif command == "C":
            p0 = current
            p1 = (float(tokens[cursor]), float(tokens[cursor + 1]))
            p2 = (float(tokens[cursor + 2]), float(tokens[cursor + 3]))
            p3 = (float(tokens[cursor + 4]), float(tokens[cursor + 5]))
            cursor += 6
            for step in range(1, 25):
                t = step / 24
                one = 1 - t
                points.append((
                    one**3*p0[0] + 3*one**2*t*p1[0] + 3*one*t*t*p2[0] + t**3*p3[0],
                    one**3*p0[1] + 3*one**2*t*p1[1] + 3*one*t*t*p2[1] + t**3*p3[1],
                ))
            current = p3
        elif command == "Z":
            cursor += 0
            command = ""
        elif command == "L":
            current = (float(tokens[cursor]), float(tokens[cursor + 1]))
            cursor += 2
            points.append(current)
        else:
            raise ValueError(f"unsupported preview SVG command: {command}")
    return points


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--version", default="1.9", help="preview output version suffix, for example 1.9")
    args = parser.parse_args()
    output = OUTPUT_DIR / f"F2_DERIVED_GEOMETRY_SOURCE_ONLY_PREVIEW_V{args.version}.png"
    mesh_contract = json.loads(CONTRACT.read_text(encoding="utf-8"))
    paths = [ASSETS / spec["sourcePath"] for spec in mesh_contract["paths"]]
    if len(paths) != 9:
        raise SystemExit(f"expected nine contract-selected SVGs, got {len(paths)}")
    sampled: list[tuple[Path, str, list[tuple[float, float]], float]] = []
    for path in paths:
        root = ET.parse(path).getroot()
        path_element = next(element for element in root.iter() if element.tag.rsplit("}", 1)[-1] == "path")
        asset_id = path_element.attrib["id"]
        samples = sample_path(path_element.attrib["d"])
        stroke = float(path_element.attrib.get("stroke-width", "8"))
        sampled.append((path, asset_id, samples, stroke))
    frame = mesh_contract["referenceFrame"]
    photo_left, photo_top, photo_right, photo_bottom = frame["photoBounds"]
    all_points = [point for _, _, points, _ in sampled for point in points]
    min_x = min(photo_left, *(point[0] for point in all_points)) - PADDING
    min_y = min(photo_top, *(point[1] for point in all_points)) - PADDING
    max_x = max(photo_right, *(point[0] for point in all_points)) + PADDING
    max_y = max(photo_bottom, *(point[1] for point in all_points)) + PADDING
    width = int(round(max_x - min_x))
    height = int(round(max_y - min_y))
    image = Image.new("RGBA", (width, height), (170, 240, 246, 255))
    draw = ImageDraw.Draw(image, "RGBA")
    shift = lambda point: ((point[0] - min_x) * SCALE, (point[1] - min_y) * SCALE)
    bounds = [shift((photo_left, photo_top)), shift((photo_right, photo_bottom))]
    draw.rounded_rectangle(
        (*bounds[0], *bounds[1]), radius=round(frame["cornerRadius"] * SCALE),
        outline=(255, 255, 255, 210), width=2,
    )
    for _, asset_id, samples, stroke in sampled:
        draw.line([shift(point) for point in samples], fill=COLORS[asset_id],
                  width=max(2, round(stroke * 0.6 * SCALE)), joint="curve")
        for x, y in samples[::48]:
            sx, sy = shift((x, y))
            draw.ellipse((sx-2, sy-2, sx+2, sy+2), fill=COLORS[asset_id])
    output.parent.mkdir(parents=True, exist_ok=True)
    image.save(output, optimize=True)
    print(f"source-only preview: {output.relative_to(ROOT)} ({width}x{height})")


if __name__ == "__main__":
    main()
