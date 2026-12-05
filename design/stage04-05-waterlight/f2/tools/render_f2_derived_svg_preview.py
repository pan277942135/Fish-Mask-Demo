#!/usr/bin/env python3
"""Render the current F2 derived cubic paths as a source-only layout preview."""

from __future__ import annotations

import math
import json
import re
import xml.etree.ElementTree as ET
from pathlib import Path

from PIL import Image, ImageDraw


ROOT = Path(__file__).resolve().parents[4]
ASSETS = ROOT / "app/src/main/assets"
CONTRACT = ROOT / "design/stage04-05-waterlight/f2/F2_MESH_GEOMETRY_CONTRACT.json"
OUTPUT = ROOT / "design/stage04-05-waterlight/f2/F2_DERIVED_GEOMETRY_SOURCE_ONLY_PREVIEW.png"
SCALE = 1
WIDTH, HEIGHT = 1000, 1200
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
    image = Image.new("RGBA", (WIDTH, HEIGHT), (170, 240, 246, 255))
    draw = ImageDraw.Draw(image, "RGBA")
    draw.rounded_rectangle((22, 28, 978, 1172), radius=78, outline=(255, 255, 255, 210), width=2)
    mesh_contract = json.loads(CONTRACT.read_text(encoding="utf-8"))
    paths = [ASSETS / spec["sourcePath"] for spec in mesh_contract["paths"]]
    if len(paths) != 9:
        raise SystemExit(f"expected nine contract-selected SVGs, got {len(paths)}")
    for path in paths:
        root = ET.parse(path).getroot()
        path_element = next(element for element in root.iter() if element.tag.rsplit("}", 1)[-1] == "path")
        asset_id = path_element.attrib["id"]
        samples = sample_path(path_element.attrib["d"])
        stroke = float(path_element.attrib.get("stroke-width", "8"))
        draw.line(samples, fill=COLORS[asset_id], width=max(2, round(stroke * 0.6)), joint="curve")
        for x, y in samples[::48]:
            draw.ellipse((x-2, y-2, x+2, y+2), fill=COLORS[asset_id])
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    image.save(OUTPUT, optimize=True)
    print(f"source-only preview: {OUTPUT.relative_to(ROOT)} ({WIDTH}x{HEIGHT})")


if __name__ == "__main__":
    main()
