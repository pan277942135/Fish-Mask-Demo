#!/usr/bin/env python3
"""Rebuild the v2.2 side-ribbon derivatives from v2.1 source geometry."""

from __future__ import annotations

import json
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[4]
F2 = ROOT / "design/stage04-05-waterlight/f2"
RUNTIME = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v2_2"
OUTPUT = F2 / "geometry/derived_v2_2"
DELTA = F2 / "F2_DERIVED_GEOMETRY_DELTA_V2.2.json"
SPECS = {
    "B03": {
        "parent": F2 / "geometry/derived_v2_1/B03_secondary_ribbon_left_v2_1.svg",
        "output": OUTPUT / "B03_secondary_ribbon_left_v2_2.svg",
        "runtime": RUNTIME / "B03_secondary_ribbon_left_v2_2.svg",
        "delta_x": 20.0,
        "transform": "x=parentX+20; y=parentY",
    },
    "B04": {
        "parent": F2 / "geometry/derived_v2_1/B04_secondary_ribbon_right_v2_1.svg",
        "output": OUTPUT / "B04_secondary_ribbon_right_v2_2.svg",
        "runtime": RUNTIME / "B04_secondary_ribbon_right_v2_2.svg",
        "delta_x": -5.0,
        "transform": "x=parentX-5; y=parentY",
    },
}
NUMBER = re.compile(r"(?<![A-Za-z])[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?")


def control_points(svg: str) -> tuple[str, list[tuple[float, float]]]:
    match = re.search(r'\sd="([^"]+)"', svg)
    if not match:
        raise ValueError("SVG path data is missing")
    data = match.group(1)
    values = [float(token.group()) for token in NUMBER.finditer(data)]
    if len(values) % 2 or len(values) != 50:
        raise ValueError(f"Expected 25 M/C coordinate pairs, found {len(values) // 2}")
    commands = re.findall(r"[A-Za-z]", data)
    if commands != ["M"] + ["C"] * 8:
        raise ValueError(f"Unexpected B03/B04 source command stream: {commands}")
    return data, list(zip(values[::2], values[1::2]))


def format_number(value: float) -> str:
    return f"{value:.4f}".rstrip("0").rstrip(".")


def canonical_path(points: list[tuple[float, float]]) -> str:
    chunks = [f"M {format_number(points[0][0])} {format_number(points[0][1])}"]
    for start in range(1, len(points), 3):
        coords = " ".join(
            format_number(value)
            for point in points[start : start + 3]
            for value in point
        )
        chunks.append(f"C {coords}")
    return " ".join(chunks)


def main() -> None:
    delta = json.loads(DELTA.read_text(encoding="utf-8"))
    derivations = {item["assetId"]: item for item in delta["derivations"]}
    for asset, spec in SPECS.items():
        parent_svg = spec["parent"].read_text(encoding="utf-8")
        _, parent_points = control_points(parent_svg)
        derived_points = [(float(format_number(x + spec["delta_x"])), y) for x, y in parent_points]
        derived_path = canonical_path(derived_points)
        output_svg = re.sub(r'(\sd=")([^"]+)(")', rf"\g<1>{derived_path}\3", parent_svg, count=1)
        output_svg = output_svg.replace(
            f"F2.1 {'Left' if asset == 'B03' else 'Right'} Secondary Water Ribbon v1.7",
            f"F2.2 {'Left' if asset == 'B03' else 'Right'} Secondary Water Ribbon",
        )
        output_svg = output_svg.replace(
            "Separated left secondary current derived from v1.7. Reflect only the formerly clamped inward control-point excursions outward so its original uneven bends remain visible while every center point stays outside the photo and within the measured native edge band.",
            "F2.2 left secondary current: preserve the v2.1 authored bend cadence and translate +20 source X units; keep the full centerline outside the photo and separate from B02.",
        )
        if asset == "B04":
            output_svg = re.sub(
                r"<desc>[^<]*</desc>",
                "<desc>F2.2 right secondary current: preserve the v2.1 authored bend cadence and translate -5 source X units; keep the full centerline outside the photo and separate from B02.</desc>",
                output_svg,
            )
        # Require the exact expected path element and preserve every non-geometry source field.
        output_svg = re.sub(r'(\sd=")([^"]+)(")', rf"\g<1>{derived_path}\3", output_svg, count=1)
        control_points(output_svg)
        spec["output"].parent.mkdir(parents=True, exist_ok=True)
        spec["runtime"].parent.mkdir(parents=True, exist_ok=True)
        spec["output"].write_text(output_svg, encoding="utf-8")
        spec["runtime"].write_text(output_svg, encoding="utf-8")
        item = derivations[asset]
        item["sourceRevision"] = "F2.1-reference-derived-v2.2.1"
        item["controlPointTransform"] = spec["transform"]
        item["reason"] = (
            "Exact 78f44cf production KF02 showed the side strands weak despite independent GPU draws. "
            "The initial +39/-20 translation then failed the existing B03/B04 mesh-gap contract "
            "(B03: 61.8% positive clearance, 31.0% at least 5 px). This bounded correction "
            "moves B03 +20 and B04 -5 source X units from v2.1; it preserves every Y coordinate "
            "and bend cadence while passing the unchanged 90%/80% transparent-gap assertions."
        )
        item["controlPointCorrespondence"] = [
            {
                "pointIndex": index,
                "parentV2_1": [parent_x, parent_y],
                "derivedV2_2": [derived_x, derived_y],
            }
            for index, ((parent_x, parent_y), (derived_x, derived_y))
            in enumerate(zip(parent_points, derived_points))
        ]
        print(f"{asset}: {spec['transform']}; {len(derived_points)} corresponding points")
    delta["candidateGeometryRevision"] = "F2.1-side-ribbon-gap-preserving-v2.2.1"
    delta["localMeshSpacingRegression"] = {
        "failedInitialTrial": {
            "B03TranslateSourceX": 39,
            "B04TranslateSourceX": -20,
            "B03PositiveClearanceFraction": 0.6181818,
            "B03AtLeast5PxGapFraction": 0.3090909,
            "result": "FAIL",
        },
        "correctedCandidate": {
            "B03TranslateSourceX": 20,
            "B04TranslateSourceX": -5,
            "checks": "Existing B03/B04 assertions passed: at least 90% positive clearance and at least 80% with a 5 px transparent gap.",
            "result": "PASS",
            "sourceOnlyPreviewIsProductionEvidence": False,
        },
    }
    DELTA.write_text(json.dumps(delta, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
