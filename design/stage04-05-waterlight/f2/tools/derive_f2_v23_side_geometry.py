#!/usr/bin/env python3
"""Create measured v2.3 side-ribbon derivatives from the v2.2 F2 paths."""

from __future__ import annotations

import json
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[4]
F2 = ROOT / "design/stage04-05-waterlight/f2"
PARENT = F2 / "geometry/derived_v2_2"
OUTPUT = F2 / "geometry/derived_v2_3"
RUNTIME = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v2_3"
DELTA = F2 / "F2_DERIVED_GEOMETRY_DELTA_V2.3.json"
SPECS = {
    "B03": {
        "parent_name": "B03_secondary_ribbon_left_v2_2.svg",
        "name": "B03_secondary_ribbon_left_v2_3.svg",
        "delta_x": 7.0,
    },
    "B04": {
        "parent_name": "B04_secondary_ribbon_right_v2_2.svg",
        "name": "B04_secondary_ribbon_right_v2_3.svg",
        "delta_x": -7.0,
    },
}
NUMBER = re.compile(r"(?<![A-Za-z])[+-]?(?:\d+(?:\.\d*)?|\.\d+)(?:[eE][+-]?\d+)?")


def parse_points(svg: str) -> tuple[str, list[tuple[float, float]]]:
    match = re.search(r'\sd="([^"]+)"', svg)
    if not match:
        raise ValueError("SVG path data is missing")
    data = match.group(1)
    values = [float(token.group()) for token in NUMBER.finditer(data)]
    if len(values) != 50:
        raise ValueError(f"Expected 25 M/C coordinate pairs, found {len(values) // 2}")
    if re.findall(r"[A-Za-z]", data) != ["M"] + ["C"] * 8:
        raise ValueError("Unexpected side-ribbon path command stream")
    return data, list(zip(values[::2], values[1::2]))


def fmt(value: float) -> str:
    return f"{value:.4f}".rstrip("0").rstrip(".")


def canonical_path(points: list[tuple[float, float]]) -> str:
    result = [f"M {fmt(points[0][0])} {fmt(points[0][1])}"]
    for start in range(1, len(points), 3):
        coords = " ".join(fmt(value) for point in points[start:start + 3] for value in point)
        result.append(f"C {coords}")
    return " ".join(result)


def main() -> None:
    previous = json.loads((F2 / "F2_DERIVED_GEOMETRY_DELTA_V2.2.json").read_text(encoding="utf-8"))
    previous_rows = {row["assetId"]: row for row in previous["derivations"]}
    new_rows = []
    for asset, spec in SPECS.items():
        parent_path = PARENT / spec["parent_name"]
        parent_svg = parent_path.read_text(encoding="utf-8")
        _, parent_points = parse_points(parent_svg)
        derived_points = [
            (float(fmt(x + spec["delta_x"])), y)
            for x, y in parent_points
        ]
        path_data = canonical_path(derived_points)
        output_svg = re.sub(r'(\sd=")([^"]+)(")', rf"\g<1>{path_data}\3", parent_svg, count=1)
        side = "left" if asset == "B03" else "right"
        output_svg = output_svg.replace(
            f"F2.2 {side.title()} Secondary Water Ribbon",
            f"F2.3 {side.title()} Secondary Water Ribbon",
        )
        transform = f"x=parentV2_2_x{'+' if spec['delta_x'] > 0 else ''}{fmt(spec['delta_x'])}; y=parentV2_2_y"
        output_svg = re.sub(
            r"<desc>[^<]*</desc>",
            f"<desc>F2.3 {side} secondary current: preserve the v2.2 curve cadence and translate {fmt(spec['delta_x'])} source X units; retain the frozen side-gap checks.</desc>",
            output_svg,
        )
        parse_points(output_svg)
        OUTPUT.mkdir(parents=True, exist_ok=True)
        RUNTIME.mkdir(parents=True, exist_ok=True)
        (OUTPUT / spec["name"]).write_text(output_svg, encoding="utf-8")
        (RUNTIME / spec["name"]).write_text(output_svg, encoding="utf-8")

        old = previous_rows[asset]
        parent_v22_points = [
            [float(fmt(x)), float(fmt(y))]
            for x, y in parent_points
        ]
        derived_v23_points = [
            [float(fmt(x)), float(fmt(y))]
            for x, y in derived_points
        ]
        new_rows.append({
            "assetId": asset,
            "sourcePathId": asset,
            "originalSourcePath": old["originalSourcePath"],
            "parentDerivedSourcePath": f"design/stage04-05-waterlight/f2/geometry/derived_v2_2/{spec['parent_name']}",
            "derivedSourcePath": f"design/stage04-05-waterlight/f2/geometry/derived_v2_3/{spec['name']}",
            "runtimeSourcePath": f"stage04_05_waterlight/f2/geometry/derived_v2_3/{spec['name']}",
            "sourceRevision": "F2.1-reference-derived-v2.3.0",
            "parentDerivationRecord": "F2_DERIVED_GEOMETRY_DELTA_V2.2.json",
            "roiIds": ["R04_LEFT_SIDE_WATERLANES" if asset == "B03" else "R05_RIGHT_SIDE_WATERLANES"],
            "reason": "Exact Main b1e758 native API36 capture showed the independent lane still outside the measured reference-side neighborhood. Move only this derived side curve toward the live photo edge, retain the source bend cadence and keep the unchanged B02 clearance and 5px transparent-gap assertions.",
            "controlPointTransform": transform,
            "controlPointCorrespondence": [
                {"pointIndex": index, "parentV2_2": parent, "derivedV2_3": derived}
                for index, (parent, derived) in enumerate(zip(parent_v22_points, derived_v23_points))
            ],
            "sourceCommands": parse_points(output_svg)[0],
            "candidateState": "LOCAL_CANDIDATE_PENDING_FROZEN_MESH_GAP_TEST_AND_EXACT_HEAD_API36",
        })

    new_record = {
        "schemaVersion": "fish-mask-f2-derived-geometry-delta-v2.3",
        "contractId": "F2_DERIVED_GEOMETRY_DELTA_V2.3",
        "basedOnMainSha": "b1e7581298f399b4b8458f50d64265203e4aa436",
        "parentRecord": "F2_DERIVED_GEOMETRY_DELTA_V2.2.json",
        "referenceEvidence": {
            "actionsRun": "47711844638",
            "nativeArtifact": "16014637457",
            "capture": "Exact Main 1080x2400 API36 production KF02_PERIMETER_COMPLETE.png from PerimeterWaterLightRenderer.",
            "manualFinding": "G11 FAIL: the completed image still reads as a regular cyan photo rim; independent B03/B04 lanes remain visually subordinate.",
            "photoFramePx": {"left": 102.599976, "top": 504.0, "right": 1020.6, "bottom": 1728.0},
            "mappedControlPointBoundsPx": {
                "B03": {"x": [44.6, 77.6], "photoLeftEdgePx": 102.599976, "outsideClearancePx": [25.0, 58.0]},
                "B04": {"x": [1046.5, 1065.7], "photoRightEdgePx": 1020.6, "outsideClearancePx": [25.9, 45.1]},
            },
            "referenceSideWaterNeighborhoodPhotoLocalPx": {
                "B03": {"outsideClearanceApprox": [0, 30], "confidence": "MEDIUM"},
                "B04": {"outsideClearanceApprox": [0, 30], "confidence": "MEDIUM"},
            },
            "gpuContributions": {
                "B02TargetMeanAbsoluteLumaDelta": 2.3213231773,
                "B03TargetMeanAbsoluteLumaDelta": 0.5770149274,
                "B04TargetMeanAbsoluteLumaDelta": 0.5096619698,
                "P01MeanAbsoluteLumaDelta": 3.0949374825,
                "P05MeanAbsoluteLumaDelta": 1.1948645156,
                "P06MeanAbsoluteLumaDelta": 1.0181567320,
            },
            "source": "Actions 47711844638, artifact 16014637457, full_flow_diagnostics.zip MESH_GEOMETRY_MAPPED receipts, f2_gpu_framebuffer_ablation_report.json, manual KF02 review.",
        },
        "sourceGeometryPreservation": {
            **previous["sourceGeometryPreservation"],
            "v2_2HistoryIsUnchanged": True,
            "originalsAreUnchanged": True,
        },
        "editableDerivativeRoot": "design/stage04-05-waterlight/f2/geometry/derived_v2_3/",
        "runtimeDerivativeRoot": "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v2_3/",
        "diagnosis": {
            "cause": "The v2.2.1 side curves still mapped 25-58px and 26-45px outside the live photo edge, wider than the measured 0-30px reference-side neighborhood. The continuous B02/P01 contribution remained more than four times the B03/B04 mean ROI contribution.",
            "response": "Translate only derived B03/B04 source-X control points inward by +10/-7 units from v2.2.1, shrink B02 base cross-section from 0.028 to 0.022 PhotoW, and keep source widths, curve cadence, B15 multiplication and all event logic unchanged.",
        },
        "derivations": new_rows,
        "candidateGeometryRevision": "F2.1-reference-derived-v2.3.0",
        "candidateWidthsPhotoW": {"B02": 0.022, "B03": 0.014, "B04": 0.013},
        "localMeshSpacingRegression": {
            "requiredAssertions": "Existing B03/B04 tests remain unchanged: >=90% positive B02 clearance and >=80% with a 5px transparent gap.",
            "candidateTransformsFromV2_1": {"B03TranslateSourceX": 27, "B04TranslateSourceX": -12},
            "candidateTransformsFromV2_2": {"B03TranslateSourceX": 7, "B04TranslateSourceX": -7},
            "result": "PENDING_LOCAL_TEST",
        },
        "visualClaimsAllowed": False,
    }
    DELTA.write_text(json.dumps(new_record, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Wrote v2.3 B03/B04 source derivatives, runtime mirrors, control-point correspondence, and measured delta record.")


if __name__ == "__main__":
    main()
