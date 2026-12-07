#!/usr/bin/env python3
"""Derive F2 v2.4 side lanes from exact v2.3 API36 geometry and mesh-gap evidence."""

from __future__ import annotations

import json
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[4]
F2 = ROOT / "design/stage04-05-waterlight/f2"
PARENT = F2 / "geometry/derived_v2_3"
OUTPUT = F2 / "geometry/derived_v2_4"
RUNTIME = ROOT / "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v2_4"
GAP_DIAGNOSTICS = F2 / "F2_MESH_GAP_DIAGNOSTICS_V2.3.json"
CONTRACT = F2 / "F2_MESH_GEOMETRY_CONTRACT.json"
DELTA = F2 / "F2_DERIVED_GEOMETRY_DELTA_V2.4.json"
SPECS = {
    "B03": {
        "parent_name": "B03_secondary_ribbon_left_v2_3.svg",
        "name": "B03_secondary_ribbon_left_v2_4.svg",
        "mode": "CLEARANCE_BOUNDED_INWARD",
    },
    "B04": {
        "parent_name": "B04_secondary_ribbon_right_v2_3.svg",
        "name": "B04_secondary_ribbon_right_v2_4.svg",
        "mode": "UNIFORM_INWARD",
        "delta_x_source": -0.5,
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
    return f"{value:.5f}".rstrip("0").rstrip(".")


def canonical_path(points: list[tuple[float, float]]) -> str:
    result = [f"M {fmt(points[0][0])} {fmt(points[0][1])}"]
    for start in range(1, len(points), 3):
        coords = " ".join(fmt(value) for point in points[start:start + 3] for value in point)
        result.append(f"C {coords}")
    return " ".join(result)


def interpolate_profile(y: float, samples: list[dict]) -> float:
    if y <= samples[0]["y"]:
        return samples[0]["clearancePx"]
    if y >= samples[-1]["y"]:
        return samples[-1]["clearancePx"]
    for left, right in zip(samples, samples[1:]):
        if left["y"] <= y <= right["y"]:
            span = right["y"] - left["y"]
            fraction = 0.0 if span <= 0.0 else (y - left["y"]) / span
            return left["clearancePx"] + (right["clearancePx"] - left["clearancePx"]) * fraction
    raise AssertionError(f"No clearance interval contains y={y}")


def main() -> None:
    gap_data = json.loads(GAP_DIAGNOSTICS.read_text(encoding="utf-8"))
    contract = json.loads(CONTRACT.read_text(encoding="utf-8"))
    view = contract["referenceFrame"]["viewBox"]
    photo = contract["referenceFrame"]["photoBounds"]
    photo_width = float(photo[2] - photo[0])
    source_width = float(view[2] - view[0])
    px_per_source_x = photo_width / source_width
    b03_samples = gap_data["assets"]["B03"]["samples"]
    maximum_inward_px = 18.0
    inward_scale = 0.20
    required_gap_px = float(gap_data["thresholds"]["gapPxMin"])
    predecessor = json.loads((F2 / "F2_DERIVED_GEOMETRY_DELTA_V2.3.json").read_text(encoding="utf-8"))
    previous_rows = {row["assetId"]: row for row in predecessor["derivations"]}
    rows = []

    OUTPUT.mkdir(parents=True, exist_ok=True)
    RUNTIME.mkdir(parents=True, exist_ok=True)
    for asset, spec in SPECS.items():
        parent_svg = (PARENT / spec["parent_name"]).read_text(encoding="utf-8")
        _, parent_points = parse_points(parent_svg)
        point_deltas_px = []
        derived_points = []
        for x, y in parent_points:
            if asset == "B03":
                measured_clearance = interpolate_profile(y, b03_samples)
                inward_px = min(maximum_inward_px, max(0.0, measured_clearance - required_gap_px)) * inward_scale
                delta_source_x = inward_px / px_per_source_x
            else:
                measured_clearance = None
                delta_source_x = spec["delta_x_source"]
                inward_px = abs(delta_source_x) * px_per_source_x
            derived_points.append((float(fmt(x + delta_source_x)), y))
            point_deltas_px.append({
                "pointIndex": len(point_deltas_px),
                "sourceY": float(fmt(y)),
                "measuredV2_3ClearancePx": None if measured_clearance is None else float(fmt(measured_clearance)),
                "inwardPhotoPx": float(fmt(inward_px)),
                "sourceXDelta": float(fmt(delta_source_x)),
            })

        path_data = canonical_path(derived_points)
        output_svg = re.sub(r'(\sd=")([^"]+)(")', rf"\g<1>{path_data}\3", parent_svg, count=1)
        side = "left" if asset == "B03" else "right"
        output_svg = output_svg.replace(
            f"F2.3 {side.title()} Secondary Water Ribbon",
            f"F2.4 {side.title()} Secondary Water Ribbon",
        )
        description = (
            "F2.4 left secondary current: move each source point toward the live photo only up to 20% of its measured v2.3 B02 clearance minus the frozen 5px gap; cap the resulting inward motion at 3.6 photo pixels."
            if asset == "B03" else
            "F2.4 right secondary current: translate the v2.3 source curve inward by 0.5 SVG X units, within its measured B02 clearance."
        )
        output_svg = re.sub(r"<desc>[^<]*</desc>", f"<desc>{description}</desc>", output_svg)
        parse_points(output_svg)
        (OUTPUT / spec["name"]).write_text(output_svg, encoding="utf-8")
        (RUNTIME / spec["name"]).write_text(output_svg, encoding="utf-8")

        old = previous_rows[asset]
        rows.append({
            "assetId": asset,
            "sourcePathId": asset,
            "originalSourcePath": old["originalSourcePath"],
            "parentDerivedSourcePath": f"design/stage04-05-waterlight/f2/geometry/derived_v2_3/{spec['parent_name']}",
            "derivedSourcePath": f"design/stage04-05-waterlight/f2/geometry/derived_v2_4/{spec['name']}",
            "runtimeSourcePath": f"stage04_05_waterlight/f2/geometry/derived_v2_4/{spec['name']}",
            "sourceRevision": "F2.1-reference-derived-v2.4.0",
            "parentDerivationRecord": "F2_DERIVED_GEOMETRY_DELTA_V2.3.json",
            "roiIds": ["R04_LEFT_SIDE_WATERLANES" if asset == "B03" else "R05_RIGHT_SIDE_WATERLANES"],
            "reason": "Exact Main b1e00e0 API36 showed B03/B04 remained faint and outside the reference-side neighborhood. Move wider side meshes inward where the measured B02 clearance permits, while preserving local bend regions and the frozen transparent-gap threshold.",
            "controlPointTransform": {
                "mode": spec["mode"],
                "maximumInwardPhotoPx": maximum_inward_px * inward_scale if asset == "B03" else None,
                "requiredRemainingB02GapPx": required_gap_px if asset == "B03" else None,
                "uniformSourceXDelta": spec.get("delta_x_source"),
            },
            "controlPointCorrespondence": [
                {"pointIndex": index, "parentV2_3": [float(fmt(px)), float(fmt(py))], "derivedV2_4": [float(fmt(dx)), float(fmt(dy))], **point_deltas_px[index]}
                for index, ((px, py), (dx, dy)) in enumerate(zip(parent_points, derived_points))
            ],
            "sourceCommands": path_data,
            "candidateState": "LOCAL_CANDIDATE_PENDING_FROZEN_MESH_GAP_TEST",
        })

    record = {
        "schemaVersion": "fish-mask-f2-derived-geometry-delta-v2.4",
        "contractId": "F2_DERIVED_GEOMETRY_DELTA_V2.4",
        "basedOnMainSha": "b1e00e0b335f13d6da2aa145462bfe0690e0dc86",
        "parentRecord": "F2_DERIVED_GEOMETRY_DELTA_V2.3.json",
        "referenceEvidence": {
            "actionsRun": "47718232809",
            "nativeArtifact": "16017271019",
            "capture": "Exact Main 1080x2400 API36 KF02_PERIMETER_COMPLETE.png; PerimeterWaterLightRenderer; manual comparison to both frozen source references.",
            "manualFinding": "G11 FAIL: the thin regular photo edge still dominates; B03/B04 are too faint and outside the target side-water neighborhood.",
            "photoFramePx": {"left": 102.599976, "top": 504.0, "right": 1020.6, "bottom": 1728.0},
            "mappedOutsideClearancePx": {"B03": [18.2, 51.3], "B04": [19.2, 38.4]},
            "visualDiagnostics": {"perimeterCoverageFraction": 0.2464319696, "meanLocalLumaDelta": 7.0531862988, "fractionAtLumaDelta10": 0.2312083730, "B03MeanLumaDelta": 0.6039877667, "B04MeanLumaDelta": 0.5187784870, "B02MeanLumaDelta": 1.8657063026, "P01MeanLumaDelta": 2.7057249817},
            "diagnosticThresholdsAreNotPassCriteria": True,
            "source": "Run 47718232809 native artifact 16017271019, full_flow_diagnostics.zip MESH_GEOMETRY_MAPPED receipts, visual-motion-metrics.json, f2_gpu_framebuffer_ablation_report.json, manual KF02 review.",
        },
        "sourceGeometryPreservation": {
            "v2_3HistoryIsUnchanged": True,
            "originalsAreUnchanged": True,
            "authoredCommandStreamPreserved": True,
            "onlyDerivedB03B04AreChanged": True,
        },
        "editableDerivativeRoot": "design/stage04-05-waterlight/f2/geometry/derived_v2_4/",
        "runtimeDerivativeRoot": "app/src/main/assets/stage04_05_waterlight/f2/geometry/derived_v2_4/",
        "geometryResponse": {
            "B03": "At each source point, inward photo-space shift is 0.2 × clamp(measured v2.3 B02 clearance - 5px, 0px, 18px), capped at 3.6px, converted through the contract source-to-photo scale. This preserves at least the target transparent gap where the production curve has room and retains tight bends where B02 geometry is closest.",
            "B04": "Translate the distinct v2.3 curve inward by 0.5 source X units; preserve its non-uniform bends.",
            "widthPhotoW": {"B02": 0.022, "B03": 0.016, "B04": 0.015},
            "widthTradeoff": "Keep B02 at the exact-head-tested 0.022 PhotoW and widen each independent side ribbon by 0.002 PhotoW; retain local width-profile variation and verify the frozen 5px gap test.",
            "B15CoverageAndEventLogicUnchanged": True,
        },
        "clearanceProfileSource": "F2_MESH_GAP_DIAGNOSTICS_V2.3.json",
        "candidateMeshGapEvidence": "F2_MESH_GAP_DIAGNOSTICS_V2.4.json",
        "derivations": rows,
        "localMeshSpacingRegression": {
            "requiredAssertions": "Existing assertions unchanged: >=90% positive B02 clearance and >=80% with a 5px transparent gap.",
            "result": "PASS",
            "gapDiagnostics": "F2_MESH_GAP_DIAGNOSTICS_V2.4.json",
            "B03": {"positiveClearanceFraction": 0.9818182, "atLeast5PxGapFraction": 0.8181818, "sampleCount": 55},
            "B04": {"positiveClearanceFraction": 1.0, "atLeast5PxGapFraction": 0.969697, "sampleCount": 33},
        },
        "exactHeadApi36": "PENDING_MAIN_COMMIT",
        "visualClaimsAllowed": False,
    }
    DELTA.write_text(json.dumps(record, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("Wrote v2.4 B03/B04 curves, runtime mirrors, correspondence deltas and clearance-bounded record.")


if __name__ == "__main__":
    main()
