#!/usr/bin/env python3
"""Check that F2 source contracts, packaged runtime assets and production consumers agree."""

from __future__ import annotations

import json
import math
import pathlib
import re
import sys
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
DESIGN = ROOT / "design/stage04-05-waterlight/f2"
ASSETS = ROOT / "app/src/main/assets/stage04_05_waterlight"
MANIFEST = json.loads((ASSETS / "manifest.json").read_text(encoding="utf-8"))
CONTRACTS = {
    "mesh": "F2_MESH_GEOMETRY_CONTRACT.json",
    "material": "F2_SHADER_MATERIAL_CONTRACT.json",
    "composite": "F2_LAYER_COMPOSITE_CONTRACT.json",
    "motion": "F2_MOTION_CURVE_CONTRACT.json",
}


def require(condition: bool, message: str) -> None:
    if not condition:
        raise AssertionError(message)


def sample_cubic_path(path_data: str, samples_per_segment: int = 48) -> list[tuple[float, float]]:
    tokens = re.findall(r"[MC]|[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?", path_data)
    points: list[tuple[float, float]] = []
    current = (0.0, 0.0)
    command = ""
    cursor = 0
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
        require(command == "C" and cursor + 6 <= len(tokens),
                "Corner mesh must be represented by finite M/C cubic paths")
        p0 = current
        p1 = (float(tokens[cursor]), float(tokens[cursor + 1]))
        p2 = (float(tokens[cursor + 2]), float(tokens[cursor + 3]))
        p3 = (float(tokens[cursor + 4]), float(tokens[cursor + 5]))
        cursor += 6
        for step in range(1, samples_per_segment + 1):
            t = step / samples_per_segment
            u = 1.0 - t
            points.append(tuple(
                u**3 * p0[axis] + 3 * u**2 * t * p1[axis] +
                3 * u * t**2 * p2[axis] + t**3 * p3[axis]
                for axis in (0, 1)
            ))
        current = p3
    return points


def rounded_rect_signed_distance(
    point: tuple[float, float], bounds: list[float], corner_radius: float
) -> float:
    left, top, right, bottom = bounds
    center_x = (left + right) * 0.5
    center_y = (top + bottom) * 0.5
    qx = abs(point[0] - center_x) - ((right - left) * 0.5 - corner_radius)
    qy = abs(point[1] - center_y) - ((bottom - top) * 0.5 - corner_radius)
    return math.hypot(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - corner_radius


def main() -> None:
    resources = MANIFEST["resources"]
    by_runtime_path = {"stage04_05_waterlight/" + row["assetPath"]: row for row in resources}
    by_resource_id = {row["resourceId"]: row for row in resources}

    parsed: dict[str, dict] = {}
    for key, filename in CONTRACTS.items():
        source_path = DESIGN / filename
        runtime_path = ASSETS / "f2" / filename
        require(source_path.is_file() and runtime_path.is_file(), f"Missing F2 contract {filename}")
        source_payload = source_path.read_bytes()
        require(source_payload == runtime_path.read_bytes(), f"Design/runtime contract drift: {filename}")
        parsed[key] = json.loads(source_payload)
        resource_id = {
            "mesh": "F2_MESH_GEOMETRY",
            "material": "F2_SHADER_MATERIAL",
            "composite": "F2_LAYER_COMPOSITE",
            "motion": "F2_MOTION_CURVE",
        }[key]
        entry = by_resource_id.get(resource_id)
        require(entry is not None, f"Runtime manifest omits {resource_id}")
        require(entry["assetPath"] == f"f2/{filename}", f"Runtime path mismatch for {resource_id}")

    mesh = parsed["mesh"]
    material = parsed["material"]
    composite = parsed["composite"]
    motion = parsed["motion"]
    path_specs = mesh["paths"]
    require(mesh.get("schemaVersion") == "fish-mask-f2-mesh-geometry-v2.2",
            "F2 mesh contract must include the v2.2 reference-balanced main cross-section, asymmetric side ribbons, independent B15 sampling, and compact corner curls")
    require(material.get("schemaVersion") == "fish-mask-f2-shader-material-v2.2",
            "F2 material contract must declare a zero-edge body profile, pulsed P04 highlights, profiled P05/P06 emission and independent B15 lane UVs")
    body_cross_section = material.get("opticalProfile", {}).get("bodyCrossSection", {})
    require(body_cross_section.get("innerFadeEndU") == 0.12 and
            body_cross_section.get("outerFadeStartU") == 0.74 and
            body_cross_section.get("edgeBodyFloor") == 0.0,
            "F2 P01 body must use the contract-backed zero-alpha cross-section edges")
    require(material.get("alphaConvention") == "PREMULTIPLIED_BODY_PLUS_BOUNDED_LOCAL_EMISSION" and
            material.get("blendMode") == "ONE,ONE_MINUS_SRC_ALPHA" and
            composite.get("alphaConvention") == material.get("alphaConvention") and
            composite.get("blendMode") == material.get("blendMode") and
            composite.get("legacyBlendModeRestoredAfterF2Mesh") == "SRC_ALPHA,ONE_MINUS_SRC_ALPHA",
            "F2 body, bounded emission and per-mesh blend-state restoration are inconsistent")
    expected_ids = {f"B{index:02d}" for index in range(2, 11)}
    require({spec["assetId"] for spec in path_specs} == expected_ids, "F2 mesh set must be exactly B02-B10")
    path_by_id = {spec["assetId"]: spec for spec in path_specs}
    require(path_by_id["B02"]["baseWidthPhotoW"] == 0.022 and
            path_by_id["B03"]["baseWidthPhotoW"] == 0.016 and
            path_by_id["B04"]["baseWidthPhotoW"] == 0.015,
            "The v2.4 profile must retain B02 width and apply only the tested 0.002 PhotoW side-lane widening")
    require(path_by_id["B07"]["materialId"] == "CORNER_GOLD_WATER" and
            path_by_id["B10"]["materialId"] == "CORNER_GOLD_WATER" and
            path_by_id["B08"]["materialId"] == "CORNER_ICE_WATER" and
            path_by_id["B09"]["materialId"] == "CORNER_ICE_WATER",
            "F2 corner loop materials must preserve authored gold/cyan source roles")
    delta_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.1.json"
    require(delta_path.is_file(), "Missing v1.1 source-to-derived control-point correspondence record")
    delta = json.loads(delta_path.read_text(encoding="utf-8"))
    derivations = {row["assetId"]: row for row in delta["derivations"]}
    require(set(derivations) == expected_ids, "v1.1 derived-geometry record must cover exactly B02-B10")
    require(delta["sourceGeometryPreservation"]["originalsAreUnchanged"] is True,
            "v1.1 geometry record must preserve the frozen F0/F0.2 originals")
    delta_v12_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.2.json"
    require(delta_v12_path.is_file(), "Missing active v1.2 geometry override record")
    delta_v12 = json.loads(delta_v12_path.read_text(encoding="utf-8"))
    derivations_v12 = {row["assetId"]: row for row in delta_v12["derivations"]}
    require(delta_v12.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.1.json" and
            set(derivations_v12) == {"B06"} and
            delta_v12["sourceGeometryPreservation"].get("v1_1HistoryIsUnchanged") is True,
            "v1.2 must be a single-path override with immutable v1.1 history")
    delta_v13_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.3.json"
    require(delta_v13_path.is_file(), "Missing API36-evidence-driven v1.3 geometry revision")
    delta_v13 = json.loads(delta_v13_path.read_text(encoding="utf-8"))
    derivations_v13 = {row["assetId"]: row for row in delta_v13["derivations"]}
    expected_v13_ids = {"B02", "B03", "B04", "B07", "B08", "B09", "B10"}
    require(delta_v13.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.2.json" and
            set(derivations_v13) == expected_v13_ids and
            delta_v13["sourceGeometryPreservation"].get("v1_1HistoryIsUnchanged") is True and
            delta_v13["sourceGeometryPreservation"].get("v1_2HistoryIsUnchanged") is True,
            "v1.3 must preserve prior geometry history and override only its declared seven paths")
    delta_v14_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.4.json"
    require(delta_v14_path.is_file(), "Missing API36-review-driven v1.4 geometry revision")
    delta_v14 = json.loads(delta_v14_path.read_text(encoding="utf-8"))
    derivations_v14 = {row["assetId"]: row for row in delta_v14["derivations"]}
    expected_v14_ids = {"B02", "B03", "B04", "B07", "B08", "B09", "B10"}
    require(delta_v14.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.3.json" and
            set(derivations_v14) == expected_v14_ids and
            all(delta_v14["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged", "v1_3HistoryIsUnchanged")),
            "v1.4 must preserve frozen sources and every earlier derivative")
    delta_v15_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.5.json"
    require(delta_v15_path.is_file(), "Missing exact-head-reviewed v1.5 geometry and width-profile revision")
    delta_v15 = json.loads(delta_v15_path.read_text(encoding="utf-8"))
    derivations_v15 = {row["assetId"]: row for row in delta_v15["derivations"]}
    expected_v15_ids = {"B02", "B03", "B04", "B07", "B08", "B09", "B10"}
    require(delta_v15.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.4.json" and
            set(derivations_v15) == expected_v15_ids and
            all(delta_v15["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged")),
            "v1.5 must preserve frozen sources and all prior derivative history")
    delta_v16_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.6.json"
    require(delta_v16_path.is_file(), "Missing API36-ablation-driven v1.6 geometry revision")
    delta_v16 = json.loads(delta_v16_path.read_text(encoding="utf-8"))
    derivations_v16 = {row["assetId"]: row for row in delta_v16["derivations"]}
    expected_v16_ids = {"B02", "B03", "B04"}
    require(delta_v16.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.5.json" and
            set(derivations_v16) == expected_v16_ids and
            all(delta_v16["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged")),
            "v1.6 must preserve all prior geometry and override only its declared main/secondary ribbons")
    delta_v17_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.7.json"
    require(delta_v17_path.is_file(), "Missing exact-head-review-driven v1.7 aperiodic perimeter geometry revision")
    delta_v17 = json.loads(delta_v17_path.read_text(encoding="utf-8"))
    derivations_v17 = {row["assetId"]: row for row in delta_v17["derivations"]}
    expected_v17_ids = {"B02", "B03", "B04"}
    require(delta_v17.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.6.json" and
            set(derivations_v17) == expected_v17_ids and
            all(delta_v17["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged")),
            "v1.7 must preserve frozen geometry history and override only B02-B04")
    delta_v18_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.8.json"
    require(delta_v18_path.is_file(), "Missing exact-head-driven v1.8 exterior corner sweep revision")
    delta_v18 = json.loads(delta_v18_path.read_text(encoding="utf-8"))
    derivations_v18 = {row["assetId"]: row for row in delta_v18["derivations"]}
    expected_v18_ids = {"B07", "B08", "B09", "B10"}
    require(delta_v18.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.7.json" and
            set(derivations_v18) == expected_v18_ids and
            all(delta_v18["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged")),
            "v1.8 must preserve all prior geometry and override only B07-B10")
    delta_v19_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V1.9.json"
    require(delta_v19_path.is_file(), "Missing exact-head-reviewed v1.9 compact corner geometry revision")
    delta_v19 = json.loads(delta_v19_path.read_text(encoding="utf-8"))
    derivations_v19 = {row["assetId"]: row for row in delta_v19["derivations"]}
    expected_v19_ids = {"B07", "B08", "B09", "B10"}
    require(delta_v19.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.8.json" and
            set(derivations_v19) == expected_v19_ids and
            all(delta_v19["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged", "v1_8HistoryIsUnchanged")),
            "v1.9 must preserve all prior geometry and override only B07-B10")
    delta_v20_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V2.0.json"
    require(delta_v20_path.is_file(), "Missing exact-head-measured v2.0 side-ribbon separation revision")
    delta_v20 = json.loads(delta_v20_path.read_text(encoding="utf-8"))
    derivations_v20 = {row["assetId"]: row for row in delta_v20["derivations"]}
    require(delta_v20.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V1.9.json" and
            set(derivations_v20) == {"B03", "B04"} and
            all(delta_v20["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged", "v1_8HistoryIsUnchanged",
                "v1_9HistoryIsUnchanged")),
            "v2.0 must preserve every prior revision and override only B03/B04")
    delta_v21_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V2.1.json"
    require(delta_v21_path.is_file(), "Missing exact-head-render-driven v2.1 side-curve shape revision")
    delta_v21 = json.loads(delta_v21_path.read_text(encoding="utf-8"))
    derivations_v21 = {row["assetId"]: row for row in delta_v21["derivations"]}
    require(delta_v21.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V2.0.json" and
            set(derivations_v21) == {"B03", "B04"} and
            all(delta_v21["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged", "v1_8HistoryIsUnchanged",
                "v1_9HistoryIsUnchanged", "v2_0HistoryIsUnchanged")),
            "v2.1 must preserve all prior geometry history and override only B03/B04")
    delta_v22_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V2.2.json"
    require(delta_v22_path.is_file(), "Missing exact-head-render-driven v2.2 side-curve edge-spacing revision")
    delta_v22 = json.loads(delta_v22_path.read_text(encoding="utf-8"))
    derivations_v22 = {row["assetId"]: row for row in delta_v22["derivations"]}
    require(delta_v22.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V2.1.json" and
            set(derivations_v22) == {"B03", "B04"} and
            all(delta_v22["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged", "v1_8HistoryIsUnchanged",
                "v1_9HistoryIsUnchanged", "v2_0HistoryIsUnchanged", "v2_1HistoryIsUnchanged")),
            "v2.2 must preserve every prior source revision and change only B03/B04")
    delta_v23_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V2.3.json"
    require(delta_v23_path.is_file(), "Missing exact-head-render-driven v2.3 side-lane photo-neighborhood revision")
    delta_v23 = json.loads(delta_v23_path.read_text(encoding="utf-8"))
    derivations_v23 = {row["assetId"]: row for row in delta_v23["derivations"]}
    require(delta_v23.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V2.2.json" and
            set(derivations_v23) == {"B03", "B04"} and
            all(delta_v23["sourceGeometryPreservation"].get(key) is True for key in (
                "originalsAreUnchanged", "v1_1HistoryIsUnchanged", "v1_2HistoryIsUnchanged",
                "v1_3HistoryIsUnchanged", "v1_4HistoryIsUnchanged", "v1_5HistoryIsUnchanged",
                "v1_6HistoryIsUnchanged", "v1_7HistoryIsUnchanged", "v1_8HistoryIsUnchanged",
                "v1_9HistoryIsUnchanged", "v2_0HistoryIsUnchanged", "v2_1HistoryIsUnchanged",
                "v2_2HistoryIsUnchanged")),
            "v2.3 must preserve every prior source revision and change only B03/B04")
    delta_v24_path = DESIGN / "F2_DERIVED_GEOMETRY_DELTA_V2.4.json"
    require(delta_v24_path.is_file(), "Missing exact-head-driven v2.4 adaptive side-lane geometry revision")
    delta_v24 = json.loads(delta_v24_path.read_text(encoding="utf-8"))
    derivations_v24 = {row["assetId"]: row for row in delta_v24["derivations"]}
    require(delta_v24.get("parentRecord") == "F2_DERIVED_GEOMETRY_DELTA_V2.3.json" and
            set(derivations_v24) == {"B03", "B04"} and
            delta_v24["sourceGeometryPreservation"].get("onlyDerivedB03B04AreChanged") is True,
            "v2.4 must preserve v2.3 history and change only the independent B03/B04 derivatives")
    require(delta_v24.get("localMeshSpacingRegression", {}).get("result") == "PASS" and
            delta_v24.get("exactHeadApi36", "").startswith("PENDING"),
            "v2.4 must pass frozen local gap tests before exact-head API36 review")
    require(mesh.get("mapping", {}).get("widthProfile", {}).get("interpolation") ==
            "CLAMPED_CATMULL_ROM_UNIFORMLY_SPACED_KNOTS" and
            all(len(spec.get("widthProfile", [])) == 9 and
                all(0.2 <= width <= 1.8 for width in spec["widthProfile"]) for spec in path_specs),
            "Every F2 independent mesh must use a valid contract-authored nine-knot width profile")
    require(mesh["mapping"]["visualVerticesProjectedBackToLogicalPath"] is False,
            "Independent F2 visual vertices were projected back onto the shared logical path")
    require(mesh["mapping"]["logicalProjectionPurpose"] == "activation_arc_only",
            "Logical path is not restricted to activation/causality")

    source_to_gpu = json.loads((DESIGN / "F2_SOURCE_TO_GPU_MAPPING.json").read_text(encoding="utf-8"))
    source_map = {row["assetId"]: row for row in source_to_gpu["meshes"]}
    require(set(source_map) == expected_ids, "Source-to-GPU mapping must cover exactly B02-B10")

    source_fingerprints: dict[str, bytes] = {}
    source_control_points: dict[str, list[tuple[float, float]]] = {}
    for spec in path_specs:
        path = spec["sourcePath"]
        descriptor = by_runtime_path.get(path)
        require(descriptor is not None and descriptor["resourceType"] == "SVG_GEOMETRY",
                f"Manifest does not own {spec['assetId']} source path {path}")
        local_path = ROOT / "app/src/main/assets" / path
        require(local_path.is_file() and local_path.stat().st_size > 0, f"Missing source SVG: {path}")
        try:
            svg_root = ET.parse(local_path).getroot()
        except ET.ParseError as error:
            raise AssertionError(f"Invalid SVG XML for {spec['assetId']}: {error}") from error
        path_ids = {
            element.attrib["id"]
            for element in svg_root.iter()
            if element.tag.rsplit("}", 1)[-1] == "path" and "id" in element.attrib
        }
        require(spec["sourcePathId"] in path_ids,
                f"{spec['assetId']} sourcePathId missing from SVG")
        path_element = next(element for element in svg_root.iter()
                            if element.tag.rsplit("}", 1)[-1] == "path" and
                            element.attrib.get("id") == spec["sourcePathId"])
        path_data = path_element.attrib["d"]
        coordinate_tokens = [float(value) for value in re.findall(
            r"[-+]?(?:\d*\.\d+|\d+)(?:[eE][-+]?\d+)?", path_data)]
        require(len(coordinate_tokens) >= 2 and len(coordinate_tokens) % 2 == 0,
                f"{spec['assetId']} source path has malformed control points")
        control_pairs = {(coordinate_tokens[index], coordinate_tokens[index + 1])
                         for index in range(0, len(coordinate_tokens), 2)}
        source_control_points[spec["assetId"]] = sorted(control_pairs)
        derivation_record = spec.get("derivationRecord")
        if derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.1.json":
            require(spec["sourceRevision"] == "F2.1-reference-derived-v1.1",
                    f"{spec['assetId']} v1.1 source revision is inconsistent")
            derivation = derivations[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.2.json":
            require(spec["assetId"] == "B06" and spec["sourceRevision"] == "F2.1-reference-derived-v1.2",
                    f"{spec['assetId']} is not a valid v1.2 B06 override")
            derivation = derivations_v12[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.3.json":
            require(spec["assetId"] in expected_v13_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.3",
                    f"{spec['assetId']} is not a declared v1.3 geometry override")
            derivation = derivations_v13[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.4.json":
            require(spec["assetId"] in expected_v14_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.4",
                    f"{spec['assetId']} is not a declared v1.4 geometry override")
            derivation = derivations_v14[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.5.json":
            require(spec["assetId"] in expected_v15_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.5",
                    f"{spec['assetId']} is not a declared v1.5 geometry override")
            derivation = derivations_v15[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.6.json":
            require(spec["assetId"] in expected_v16_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.6",
                    f"{spec['assetId']} is not a declared v1.6 geometry override")
            derivation = derivations_v16[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.7.json":
            require(spec["assetId"] in expected_v17_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.7",
                    f"{spec['assetId']} is not a declared v1.7 geometry override")
            derivation = derivations_v17[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.8.json":
            require(spec["assetId"] in expected_v18_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.8",
                    f"{spec['assetId']} is not a declared v1.8 corner geometry override")
            derivation = derivations_v18[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.9.json":
            require(spec["assetId"] in expected_v19_ids and
                    spec["sourceRevision"] == "F2.1-reference-derived-v1.9",
                    f"{spec['assetId']} is not a declared v1.9 compact corner geometry override")
            derivation = derivations_v19[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.0.json":
            require(spec["assetId"] in {"B03", "B04"} and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.0",
                    f"{spec['assetId']} is not a declared v2.0 side-ribbon separation override")
            derivation = derivations_v20[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.1.json":
            require(spec["assetId"] in {"B03", "B04"} and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.1",
                    f"{spec['assetId']} is not a declared v2.1 asymmetric side-ribbon override")
            derivation = derivations_v21[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.2.json":
            require(spec["assetId"] in {"B03", "B04"} and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.2.1",
                    f"{spec['assetId']} is not a declared v2.2.1 gap-preserving side-ribbon override")
            derivation = derivations_v22[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.3.json":
            require(spec["assetId"] in {"B03", "B04"} and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.3.0",
                    f"{spec['assetId']} is not a declared v2.3.0 side-neighborhood override")
            derivation = derivations_v23[spec["assetId"]]
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.4.json":
            require(spec["assetId"] in {"B03", "B04"} and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.4.0",
                    f"{spec['assetId']} is not a declared v2.4.0 clearance-bounded side-lane override")
            derivation = derivations_v24[spec["assetId"]]
        else:
            raise AssertionError(f"{spec['assetId']} has an unsupported derivation record")
        original_path = ROOT / spec["derivedFromOriginalSourcePath"]
        require(original_path.is_file(), f"{spec['assetId']} original SVG is not preserved: {original_path}")
        mapped = source_map[spec["assetId"]]
        require(mapped["sourceAssetPath"] == "app/src/main/assets/" + path and
                mapped["sourceRevision"] == spec["sourceRevision"] and
                mapped.get("materialId") == spec["materialId"] and
                mapped.get("derivedFromOriginalSourcePath") == spec["derivedFromOriginalSourcePath"] and
                mapped.get("derivationRecord") == spec["derivationRecord"],
                f"{spec['assetId']} source-to-GPU or material mapping is stale against the runtime mesh contract")
        design_relative = pathlib.Path("design/stage04-05-waterlight/f2") / pathlib.Path(path).relative_to("stage04_05_waterlight/f2")
        require(derivation["sourcePathId"] == spec["sourcePathId"] and
                derivation["derivedSourcePath"] == design_relative.as_posix() and
                derivation["runtimeSourcePath"] == path and
                pathlib.Path(derivation["originalSourcePath"]).as_posix() ==
                pathlib.Path(spec["derivedFromOriginalSourcePath"]).as_posix(),
                f"{spec['assetId']} source/runtime/derivation paths do not correspond")
        correspondence = derivation["controlPointCorrespondence"]
        if derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.1.json":
            require(correspondence and all(len(row["original"]) == 2 and len(row["derived"]) == 2
                                           for row in correspondence),
                    f"{spec['assetId']} is missing v1.1 source/control-point correspondence")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.2.json":
            require(len(correspondence) == 13 and
                    all(len(row["parentV1_1"]) == 2 and len(row["derivedV1_2"]) == 2
                        for row in correspondence),
                    "B06 v1.2 is missing parent-to-derived cubic control-point correspondence")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.3.json":
            require(correspondence and all(len(row["original"]) == 2 and
                                           len(row["parentV1_1"]) == 2 and
                                           len(row["derivedV1_3"]) == 2
                                           for row in correspondence),
                    f"{spec['assetId']} v1.3 is missing three-revision control-point correspondence")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.4.json":
            require(correspondence and all(
                len(row["original"]) == 2 and len(row["parentV1_3"]) == 2 and
                len(row["derivedV1_4"]) == 2 and
                tuple(float(value) for value in row["derivedV1_4"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.4 correspondence must identify actual SVG control points")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.5.json":
            require(correspondence and all(
                len(row["original"]) == 2 and len(row["parentV1_4"]) == 2 and
                len(row["derivedV1_5"]) == 2 and
                tuple(float(value) for value in row["derivedV1_5"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.5 correspondence must identify actual SVG control points")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.6.json":
            require(correspondence and all(
                len(row["parentV1_5"]) == 2 and len(row["derivedV1_6"]) == 2 and
                tuple(float(value) for value in row["derivedV1_6"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.6 correspondence must identify actual SVG control points")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.7.json":
            require(correspondence and all(
                len(row["parentV1_6"]) == 2 and len(row["derivedV1_7"]) == 2 and
                tuple(float(value) for value in row["derivedV1_7"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.7 correspondence must identify actual SVG control points")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.8.json":
            require(correspondence and all(
                len(row["original"]) == 2 and len(row["parentV1_5"]) == 2 and
                len(row["derivedV1_8"]) == 2 and
                tuple(float(value) for value in row["derivedV1_8"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.8 correspondence must point to actual SVG control points")
            bounds = mesh["referenceFrame"]["photoBounds"]
            corner_radius = float(mesh["referenceFrame"]["cornerRadius"])
            for sample in sample_cubic_path(path_data):
                require(rounded_rect_signed_distance(sample, bounds, corner_radius) >= -0.5,
                        f"{spec['assetId']} v1.8 centerline enters the reference photo: {sample}")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V1.9.json":
            require(correspondence and all(
                len(row["original"]) == 2 and len(row["parentV1_8"]) == 2 and
                len(row["derivedV1_9"]) == 2 and
                tuple(float(value) for value in row["derivedV1_9"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v1.9 correspondence must point to actual SVG control points")
            bounds = mesh["referenceFrame"]["photoBounds"]
            corner_radius = float(mesh["referenceFrame"]["cornerRadius"])
            samples = sample_cubic_path(path_data)
            for sample in samples:
                require(rounded_rect_signed_distance(sample, bounds, corner_radius) >= -0.5,
                        f"{spec['assetId']} v1.9 centerline enters the reference photo: {sample}")
            width = max(point[0] for point in samples) - min(point[0] for point in samples)
            height = max(point[1] for point in samples) - min(point[1] for point in samples)
            require(width <= 110.0 and height <= 110.0,
                    f"{spec['assetId']} v1.9 corner curl exceeds the measured compact ROI: {width}x{height}")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.0.json":
            require(correspondence and all(
                row["assetId"] == spec["assetId"] and
                len(row["parentV1_7"]) == 2 and len(row["derivedV2_0"]) == 2 and
                tuple(float(value) for value in row["derivedV2_0"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v2.0 correspondence must identify actual SVG control points")
            if spec["assetId"] == "B03":
                require(all(point[0] <= -24.0 for point in control_pairs) and
                        spec["baseWidthPhotoW"] == 0.022,
                        "B03 v2.0 must retain its measured exterior separation and calibrated cross-section")
            else:
                require(all(1010.0 <= point[0] <= 1030.0 for point in control_pairs) and
                        spec["baseWidthPhotoW"] == 0.022,
                        "B04 v2.0 must retain its measured exterior separation within the native right margin")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.1.json":
            require(correspondence and all(
                row["assetId"] == spec["assetId"] and
                len(row["parentV1_7"]) == 2 and len(row["derivedV2_1"]) == 2 and
                tuple(float(value) for value in row["derivedV2_1"]) in control_pairs
                for row in correspondence),
                f"{spec['assetId']} v2.1 correspondence must identify actual SVG control points")
            x_values = [point[0] for point in control_pairs]
            if spec["assetId"] == "B03":
                require(max(x_values) <= -24.0 and min(x_values) >= -60.0 and
                        len({round(value, 2) for value in x_values}) >= 18 and
                        spec["baseWidthPhotoW"] == 0.022,
                        "B03 v2.1 must retain the v2.0 clearance band while restoring the source curve's uneven control-point cadence")
            else:
                require(min(x_values) >= 1010.0 and max(x_values) <= 1030.0 and
                        len({round(value, 2) for value in x_values}) >= 18 and
                        spec["baseWidthPhotoW"] == 0.022,
                        "B04 v2.1 must expand the authored right-side bends without exceeding its measured native margin")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.2.json":
            require(derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.2.json" and
                    spec["sourceRevision"] == "F2.1-reference-derived-v2.2.1" and
                    correspondence and all(
                        len(row["parentV2_1"]) == 2 and len(row["derivedV2_2"]) == 2 and
                        tuple(float(value) for value in row["derivedV2_2"]) in control_pairs
                        for row in correspondence),
                    f"{spec['assetId']} v2.2 correspondence must identify actual translated SVG control points")
            x_values = [point[0] for point in control_pairs]
            if spec["assetId"] == "B03":
                require(all(abs((row["derivedV2_2"][0] - row["parentV2_1"][0]) - 20.0) < 0.001 and
                            row["derivedV2_2"][1] == row["parentV2_1"][1]
                            for row in correspondence) and min(x_values) >= -38.5 and
                        max(x_values) <= -4.0,
                        "B03 v2.2.1 must preserve its bends, maintain source-side clearance and satisfy the independent B02 mesh-gap test")
            else:
                require(all(abs((row["derivedV2_2"][0] - row["parentV2_1"][0]) + 5.0) < 0.001 and
                            row["derivedV2_2"][1] == row["parentV2_1"][1]
                            for row in correspondence) and min(x_values) >= 1005.0 and
                        max(x_values) <= 1025.0,
                        "B04 v2.2.1 must preserve its distinct bends and satisfy the independent B02 mesh-gap test")
            require(spec["baseWidthPhotoW"] == (0.014 if spec["assetId"] == "B03" else 0.013),
                    f"{spec['assetId']} v2.2 must use its F0-authored side-ribbon width scale")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.3.json":
            require(spec["sourceRevision"] == "F2.1-reference-derived-v2.3.0" and
                    correspondence and len(correspondence) == 25 and all(
                        len(row["parentV2_2"]) == 2 and len(row["derivedV2_3"]) == 2 and
                        tuple(float(value) for value in row["derivedV2_3"]) in control_pairs
                        for row in correspondence),
                    f"{spec['assetId']} v2.3 correspondence must identify actual translated SVG control points")
            x_values = [point[0] for point in control_pairs]
            expected_delta = 7.0 if spec["assetId"] == "B03" else -7.0
            require(all(abs((row["derivedV2_3"][0] - row["parentV2_2"][0]) - expected_delta) < 0.001 and
                        row["derivedV2_3"][1] == row["parentV2_2"][1]
                        for row in correspondence),
                    f"{spec['assetId']} v2.3 must preserve source bend cadence and apply its measured X translation")
            if spec["assetId"] == "B03":
                require(min(x_values) >= -32.0 and max(x_values) <= 5.0 and
                        spec["baseWidthPhotoW"] == 0.014,
                        "B03 v2.3 must keep its translated source curve and F0-authored width")
            else:
                require(min(x_values) >= 998.0 and max(x_values) <= 1018.0 and
                        spec["baseWidthPhotoW"] == 0.013,
                        "B04 v2.3 must keep its distinct translated source curve and F0-authored width")
        elif derivation_record == "F2_DERIVED_GEOMETRY_DELTA_V2.4.json":
            derivation = derivations_v24[spec["assetId"]]
            require(spec["sourceRevision"] == "F2.1-reference-derived-v2.4.0" and
                    correspondence and len(correspondence) == 25 and all(
                        len(row["parentV2_3"]) == 2 and len(row["derivedV2_4"]) == 2 and
                        tuple(float(value) for value in row["derivedV2_4"]) in control_pairs
                        for row in correspondence),
                    f"{spec['assetId']} v2.4 correspondence must identify the source and transformed control points")
            if spec["assetId"] == "B03":
                inward = [row["inwardPhotoPx"] for row in correspondence]
                require(max(inward) <= 3.6 and min(inward) >= 0 and
                        spec["baseWidthPhotoW"] == 0.016,
                        "B03 v2.4 must cap clearance-driven inward motion and preserve its tested side width")
            else:
                require(all(abs((row["derivedV2_4"][0] - row["parentV2_3"][0]) + 0.5) < 0.001 and
                            row["derivedV2_4"][1] == row["parentV2_3"][1]
                            for row in correspondence) and spec["baseWidthPhotoW"] == 0.015,
                        "B04 v2.4 must retain its independent curve and measured inward adjustment")
        else:
            raise AssertionError(f"{spec['assetId']} has unsupported correspondence record {derivation_record}")
        design_svg = ROOT / derivation["derivedSourcePath"]
        require(design_svg.is_file() and design_svg.read_bytes() == local_path.read_bytes(),
                f"{spec['assetId']} editable design SVG and packaged runtime SVG differ")
        source_fingerprints[spec["assetId"]] = local_path.read_bytes()
    require(source_fingerprints["B03"] != source_fingerprints["B04"], "B03 and B04 share one source geometry")
    coverage_sampling = material["textureCoordinates"]["coverageSampling"]
    stripe_runs = coverage_sampling.get("alphaThresholdRunsAtCenter", {})
    require(stripe_runs.get("sourceAlphaThreshold") == coverage_sampling.get("sourceAlphaThreshold") == 128 and
            stripe_runs.get("secondaryLeftPx") == [41, 51] and
            stripe_runs.get("secondaryRightPx") == [461, 471],
            "B03/B04 must use measured B15 secondary stripe extents")
    bounds = mesh["referenceFrame"]["photoBounds"]
    photo_width = bounds[2] - bounds[0]
    coverage_scale_x = coverage_sampling["photoFrameScale"][0]
    texture_width = coverage_sampling["sourceTextureSizePx"][0]
    lane_offsets = {spec["assetId"]: spec["coverageLaneOffsetTexturePx"] for spec in path_specs}
    expected_lane_offsets = {"B02": 0.0, "B03": 9.5, "B04": 9.5, "B05": 0.0, "B06": 0.0}
    require({asset_id: lane_offsets[asset_id] for asset_id in expected_lane_offsets} == expected_lane_offsets,
            "B02-B06 must sample their measured main, secondary, emerald and gold B15 lane centers")
    contract_offsets = coverage_sampling.get("pathSpecificLaneCenterlineOffsetsTexturePx", {})
    require({asset_id: contract_offsets.get(asset_id) for asset_id in expected_lane_offsets} == expected_lane_offsets,
            "F2 material and mesh contracts disagree on B15 lane offsets")
    expected_anchor_modes = {
        "B02": "LOGICAL_EDGE_ARC", "B03": "LOGICAL_EDGE_ARC", "B04": "LOGICAL_EDGE_ARC",
        "B05": "INDEPENDENT_MESH_CENTERLINE", "B06": "INDEPENDENT_MESH_CENTERLINE",
    }
    all_anchor_modes = expected_anchor_modes | {
        "B07": "EVENT_ACTIVATED_MESH", "B08": "EVENT_ACTIVATED_MESH",
        "B09": "EVENT_ACTIVATED_MESH", "B10": "EVENT_ACTIVATED_MESH",
    }
    require({spec["assetId"]: spec.get("coverageAnchorMode") for spec in path_specs} == all_anchor_modes and
            coverage_sampling.get("pathSpecificAnchorModes") == all_anchor_modes,
            "F2 path-specific B15 anchor modes disagree across mesh and material contracts")
    lane_samples = (
        ("B02", 0.0, 0.0, 1.0, [25, 48]),
        ("B03", 0.0, 9.5, 1.0, stripe_runs["secondaryLeftPx"]),
        ("B04", 1.0, 9.5, -1.0, stripe_runs["secondaryRightPx"]),
    )
    for asset_id, edge_u, offset_px, inward_x, measured_band in lane_samples:
        sample_u = 0.5 + (edge_u - 0.5) * coverage_scale_x
        mask_x = sample_u * texture_width + inward_x * offset_px
        require(measured_band[0] <= mask_x <= measured_band[1],
                f"{asset_id} logical edge plus B15 lane offset misses its measured lane at x={mask_x}")
    for asset_id, edge_x, outward in (("B03", bounds[0], "left"), ("B04", bounds[2], "right")):
        xs = [point[0] for point in source_control_points[asset_id]]
        require(max(xs) < edge_x if outward == "left" else min(xs) > edge_x,
                f"{asset_id} exterior strand must remain outside its photo edge")
        edge_u = 0.0 if outward == "left" else 1.0
        expected_lane_x = (0.5 + (edge_u - 0.5) * coverage_scale_x) * texture_width + (1.0 if outward == "left" else -1.0) * lane_offsets[asset_id]
        for live_width, live_height in ((356.0, 640.0), (600.0, 1200.0), (900.0, 1200.0)):
            for source_x in xs:
                raw_photo_u = edge_u + (source_x - edge_x) * (live_height / (bounds[3] - bounds[1])) / live_width
                require(raw_photo_u < 0.0 if outward == "left" else raw_photo_u > 1.0,
                        f"{asset_id} visual geometry is no longer outside the photo edge in {live_width}x{live_height}")
                sample_u = (0.5 + (edge_u - 0.5) * coverage_scale_x) * texture_width + (1.0 if outward == "left" else -1.0) * lane_offsets[asset_id]
                require(abs(sample_u - expected_lane_x) < 1e-9,
                        f"{asset_id} logical-edge B15 mapping changed with live aspect ratio")
    clearance = mesh["crossSectionCalibration"]["candidateMeasuredClearance"]
    require(clearance["B03"]["fractionWithPositiveEdgeGap"] >= 0.90 and
            clearance["B03"]["fractionWithAtLeast6pxGap"] >= 0.80 and
            clearance["B04"]["fractionWithPositiveEdgeGap"] >= 0.90 and
            clearance["B04"]["fractionWithAtLeast6pxGap"] >= 0.80,
            "v2.0 side ribbons must meet the measured cross-section separation targets")
    require({pathlib.Path(spec["derivedFromOriginalSourcePath"]).name for spec in path_specs if spec["assetId"] in {"B05", "B06"}} == {
        "B05_perimeter_lane_candidate_v1.svg", "B06_perimeter_lane_candidate_v1.svg"
    }, "B05/B06 derived geometry does not preserve the admitted F0.2 perimeter candidates")
    corners = {spec["assetId"]: spec for spec in path_specs if spec["assetId"] in {"B07", "B08", "B09", "B10"}}
    require(all(spec["coverageTexture"] == "EVENT_ACTIVATED_MESH" for spec in corners.values()),
            "B07-B10 corner loop coverage must be tied to their activated mesh geometry, not the B15 photo-frame lane")
    lane_offsets = material["textureCoordinates"]["coverageSampling"]["laneCenterlineOffsetFromMainMaskPx"]
    require(lane_offsets == {"main": 0.0, "secondary": 9.5, "emerald": 4.0, "gold": 13.5},
            "B15 lane offsets do not match the alpha-thresholded source mask centerlines")

    material_passes = material["passContributions"]
    require(all(material_passes.values()), "An F2 material pass is disabled by the production contract")
    require(all(not value["bodyVisibleWhenCoverageZero"] for value in material["materials"].values()),
            "Material contract permits body alpha where its B15 coverage is zero")
    require(all(len(value.get("displayAlbedoSrgb", [])) == 3 and
                all(0.0 <= channel <= 1.0 for channel in value["displayAlbedoSrgb"]) and
                0.0 <= value.get("sourceTextureMix", -1.0) <= 1.0
                for value in material["materials"].values()),
            "F2 materials must declare display-referred sRGB albedo and bounded source-texture mix")
    require("premultiply the water body" in material.get("f2DirectDisplayOutput", ""),
            "F2 display output must premultiply the water body and keep bounded emission separate")
    shader_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/TaskWaterLightShaders.kt").read_text()
    sparkle_shader = shader_source.split("const val TASK_SPARKLE_FRAG =", 1)[1]
    sparkle_output = sparkle_shader.split("vec3 outRgb = col * uHdrScale;", 1)[1]
    particle_output = material.get("particleDirectDisplayOutput", {})
    require("clamp to sRGB [0,1] without the legacy HDR shoulder" in particle_output.get("B11", "") and
            "vKind > 2.5 && uUseSparkleAtlas == 1" in sparkle_output and
            "outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));" in sparkle_output and
            "outRgb = clamp(outRgb / (vec3(1.0) + outRgb * 0.45), vec3(0.0), vec3(1.0));" in sparkle_output,
            "B11 display-referred star lane must bypass the legacy HDR shoulder without changing other particle kinds")
    bounded_emission = material.get("boundedEmission", {})
    require(bounded_emission.get("blendMode") == "ONE,ONE_MINUS_SRC_ALPHA" and
            bounded_emission.get("bodyFormula") == "C_premult = A_body * C_water + boundedSpecular + boundedFilament" and
            0.0 < bounded_emission.get("p05EmeraldGain", 0.0) <= 0.50 and
            0.0 < bounded_emission.get("p06GoldGain", 0.0) <= 0.55 and
            0.08 <= bounded_emission.get("crossSectionSigma", 0.0) <= 0.50 and
            bounded_emission.get("colorSource") == "B17_LUT_MIXED_WITH_AUTHORED_MATERIAL_ALBEDO_AND_EMISSIVE_PROFILE" and
            len(bounded_emission.get("p05EmeraldDisplaySrgb", [])) == 3 and
            len(bounded_emission.get("p06GoldDisplaySrgb", [])) == 3 and
            all(0.0 <= channel <= 1.0 for color in (
                bounded_emission.get("p05EmeraldDisplaySrgb", []),
                bounded_emission.get("p06GoldDisplaySrgb", [])) for channel in color) and
            "B15_TEXTURE_ALPHA" in bounded_emission.get("coverageGate", "") and
            bounded_emission.get("alphaScaleCoupled") is True and
            bounded_emission.get("emissionDoesNotRaiseAlpha") is True and
            bounded_emission.get("zeroB15CoverageEmission") == 0.0,
            "P05/P06 must be bounded, pass-local, B15/B17-linked emission without changing alpha")
    require("clamp(uF2FilamentEmissionGain, 0.0, 0.50)" in shader_source and
            "clamp(uF2FilamentEmissionGain, 0.0, 0.55)" in shader_source,
            "P05/P06 production shader emission bounds must match the material contract")
    uv_spaces = material["textureCoordinates"]["spaces"]
    require(all(uv_spaces.get(resource_id) == "INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV"
                for resource_id in ("B13", "B14")),
            "B13/B14 must use the authored independent-curve s/u material coordinate")
    require(uv_spaces.get("B15") == "LOGICAL_EDGE_ARC_AND_MESH_CROSS_SECTION_UV",
            "B15 must follow the logical edge arc and independent mesh cross-section")
    coverage = material["textureCoordinates"].get("coverageSampling", {})
    require(coverage.get("inputSpace") == "LOGICAL_PHOTO_EDGE_ANCHOR_PLUS_MESH_CROSS_SECTION" and
            coverage.get("outsidePhotoClamp") == "NONE_BEFORE_TEXTURE_LOOKUP" and
            coverage.get("photoFrameScale") == [0.857421875, 0.8859375] and
            coverage.get("pathSpecificLaneCenterlineOffsetsTexturePx") == expected_lane_offsets,
            "B15 source mask must consume the logical edge, mesh cross-section and per-path lane offsets")
    require("crossSectionU - 0.5" in coverage.get("formula", "") and
            "meshWidthPx" in coverage.get("formula", "") and
            "uF2WidthScale" in coverage.get("formula", "") and
            "Preserve B15 alpha multiplicatively" in coverage.get("meshUvOffsetApplication", ""),
            "B15 coverage mapping must follow the independent rendered mesh width and preserve authored alpha")
    optics = material.get("opticalProfile", {})
    edge = optics.get("crossSectionEdge", {})
    flow = optics.get("continuousFlow", {})
    require(edge.get("centerAbsU") == 0.86 and edge.get("widthAbsU") == 0.105 and
            edge.get("maximumContribution") == 0.85 and
            0.5 <= edge.get("fresnelGain", 0.0) <= 8.0 and
            0.0 < edge.get("normalSpecularGain", 0.0) <= 0.85 and
            0.0 < edge.get("highlightAlphaGain", 0.0) <= 0.32 and
            0.0 < edge.get("specularEmissionGain", 0.0) <= 0.5 and
            0.25 <= edge.get("arcPulseCycles", 0.0) <= 6.0 and
            0.1 <= edge.get("arcPulseRadiansPerSecond", 0.0) <= 6.0 and
            0.0 <= edge.get("arcPulseMinimum", -1.0) <= 0.25 and
            1.0 <= edge.get("arcPulsePower", 0.0) <= 8.0,
            "F2 P04 must be a narrow, moving, bounded cross-section highlight")
    alpha_ranges = {0: (0.12, 0.35), 1: (0.12, 0.30), 2: (0.08, 0.22)}
    require(all(alpha_ranges[spec["layer"]][0] <= spec["baseAlpha"] <= alpha_ranges[spec["layer"]][1] and
                spec["baseAlpha"] <= spec["alphaMax"] <= {0: 0.38, 1: 0.24, 2: 0.5}[spec["layer"]]
                for spec in material["materials"].values()),
            "F2 material alpha values exceed their authored range or frozen F1 caps")
    local_refraction = optics.get("localRefraction", {})
    require(local_refraction.get("normalMapSpace") == "TANGENT_ARC_AND_OUTWARD_CROSS_SECTION" and
            local_refraction.get("normalMapUv") == "B13_FLOW_ADVECTED_RIBBON_UV" and
            all(0.6 <= spec.get("refractionScalePxAtPhotoW918", 0.0) <= 2.5
                for spec in material["materials"].values()) and
            0.0 < local_refraction.get("normalOffsetGain", 0.0) <= 2.0,
            "B14 must be advected with flow and projected through the ribbon's tangent/outward frame")
    require(flow.get("uvTravelPerSecond") == 0.12 and
            flow.get("pulseRadiansPerSecond") == 6.2 and
            flow.get("vertexOscillationScale") == 1.8 and
            0.001 <= flow.get("displacementPhotoW", 0.0) <= 0.012,
            "F2 P03 continuous-flow profile is missing or outside its bounded calibration")
    require(composite["runtimeConsumesThisOrder"] is True, "B18 order is not designated for runtime consumption")
    photo_edge_cue = composite.get("photoEdgeCue", {})
    require(composite.get("schemaVersion") == "fish-mask-f2-layer-composite-v1.3" and
            0.05 <= photo_edge_cue.get("hairlineAlpha", -1.0) <= 0.25 and
            0.0 <= photo_edge_cue.get("outerShadowAlpha", -1.0) <= 0.06 and
            photo_edge_cue.get("purpose") == "LOW_CONTRAST_CLIP_SEAM_F2_MESHES_DEFINE_WATER_PERIMETER" and
            photo_edge_cue.get("drawOrder") == "PHOTO_BEFORE_F2_WATER_MESHES" and
            photo_edge_cue.get("limits", {}).get("hairlineAlphaMax") == 0.25 and
            photo_edge_cue.get("limits", {}).get("outerShadowAlphaMax") == 0.06,
            "F2 composite must bound the static photo seam below the independent mesh perimeter")
    require(set(composite["runtimeConsumptionMapping"]) >= {"B01", "B16", "B02-B10", "B11-B12", "B13-B15", "B17"},
            "B18 runtime mapping is incomplete")
    require(motion["durationMs"]["orbReleaseToPhotoContact"] == 350,
            "Unexpected F2 Orb-to-contact calibration")
    spatial_motion = motion.get("spatialRibbonMotion", {})
    spatial_profiles = spatial_motion.get("profiles", {})
    required_motion_profiles = {spec["motionProfileId"] for spec in path_specs}
    post_visibility = motion.get("postPropagationVisibility", {})
    require(motion.get("schemaVersion") == "fish-mask-f2-motion-curve-v1.8" and
            spatial_motion.get("coordinate") == "INDEPENDENT_SOURCE_NORMALIZED_ARC" and
            spatial_motion.get("phaseSource") == "STABLE_PATH_ASSET_PHASE" and
            set(spatial_profiles) == required_motion_profiles and
            all(0.75 <= profile["waveCyclesA"] <= 12.0 and
                1.0 <= profile["waveCyclesB"] <= 16.0 and
                0.001 <= profile["displacementPhotoW"] <= 0.008
                for profile in spatial_profiles.values()) and
            spatial_profiles["SECONDARY_LEFT"] != spatial_profiles["SECONDARY_RIGHT"] and
            post_visibility.get("enabledAssetIds") == ["B02", "B03", "B04"] and
            post_visibility.get("coordinate") == "INDEPENDENT_SOURCE_NORMALIZED_ARC" and
            post_visibility.get("phaseSource") == "MATERIAL_FLOW_CLOCK_PLUS_STABLE_PATH_ASSET_PHASE" and
            abs(post_visibility.get("primaryWeight", 0.0) + post_visibility.get("secondaryWeight", 0.0) - 1.0) < 1e-6 and
            0.0 < post_visibility.get("transitionWidth", 0.0) <= 0.6 and
            post_visibility.get("minimumVisibility") == 0.14 and
            post_visibility.get("minimumVisibilityByAssetId") == {"B03": 0.65, "B04": 0.65} and
            post_visibility.get("preserveEventLocalBloom") is True,
            "Independent B02-B10 path-motion coordinates, phases or profiles are incomplete")

    runtime_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterWaterLightRenderer.kt").read_text()
    scene_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/Tab2WaterWorldSceneRenderer.kt").read_text()
    independent_mesh_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterIndependentMeshBuilder.kt").read_text()
    contract_parser_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/F2RuntimeContracts.kt").read_text()
    photo_shader_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/TaskWaterLightShaders.kt").read_text()
    photo_renderer_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PhotoTextureRenderer.kt").read_text()
    require("PerimeterIndependentMeshBuilder.build(" in runtime_source, "Production Renderer does not build F2 independent geometry")
    require('"fish-mask-f2-layer-composite-v1.3"' in contract_parser_source and
            'rawPhotoEdgeCue.getDouble("hairlineAlpha")' in contract_parser_source and
            'rawPhotoEdgeCue.getDouble("outerShadowAlpha")' in contract_parser_source and
            "photoEdgeCue.isValid()" in contract_parser_source and
            "uniform float uPhotoEdgeHairlineAlpha;" in photo_shader_source and
            "uniform float uPhotoEdgeShadowAlpha;" in photo_shader_source and
            "clamp(uPhotoEdgeHairlineAlpha, 0.0, 0.25)" in photo_shader_source and
            "clamp(uPhotoEdgeShadowAlpha, 0.0, 0.06)" in photo_shader_source and
            'photoEdgeCue = stage04_05Assets?.f2Contracts?.photoEdgeCue' in scene_source and
            'prog.setFloat("uPhotoEdgeHairlineAlpha", photoEdgeCue?.hairlineAlpha ?: LEGACY_PHOTO_EDGE_HAIRLINE_ALPHA)' in photo_renderer_source and
            'prog.setFloat("uPhotoEdgeShadowAlpha", photoEdgeCue?.outerShadowAlpha ?: LEGACY_PHOTO_EDGE_SHADOW_ALPHA)' in photo_renderer_source,
            "The bounded F2 photo-edge cue is not parsed, bound to the photo shader, or supplied by the production scene")
    require('rProg.setFloat("uF2VisibilityMinimum", postVisibility.minimumFor(spec.assetId))' in runtime_source and
            "uF2VisibilityMinimum" in shader_source and
            "visibleOpticalHighlight = f2OpticalHighlight * revealMask * f2LocalEnergyEnvelope" in shader_source,
            "Post-propagation undercurrent or reveal/local-energy-gated F2 Fresnel emission is not bound by the production renderer")
    require("sampleWidthProfile(spec.widthProfile, sourceProgress)" in independent_mesh_source and
            "CLAMPED_CATMULL_ROM" in mesh["mapping"]["widthProfile"]["interpolation"] and
            "widthSamplesPx" in independent_mesh_source,
            "Production mesh builder does not consume and report the authored per-path width profile")
    require('contracts.coverageFrameScaleX' in runtime_source and
            'contracts.coverageFrameScaleY' in runtime_source and
            'spec.coverageShaderMapping(' in runtime_source and
            'contracts.coverageTextureWidthPx' in runtime_source and
            'contracts.coverageTextureHeightPx' in runtime_source and
            'rProg.setFloat("uF2CoverageLaneOffsetTexturePx", coverageMapping.laneOffsetTexturePx)' in runtime_source and
            '"uF2CoverageTextureSizePx",' in runtime_source and
            'GLES30.glVertexAttribPointer(3, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 32)' in runtime_source and
            'GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, f2StrideBytes, 48)' in runtime_source and
            'GLES30.glVertexAttribPointer(6, 2, GLES30.GL_FLOAT, false, f2StrideBytes, 52)' in runtime_source,
            "Production Renderer does not consume the B15 photo-frame coverage mapping")
    require("uF2CoverageFrameScale" in shader_source and
            "vCoverageEdgeUv +" in shader_source and
            "(u - 0.5) * vCoverageWidthPx" in shader_source and
            "f2CoverageTextureNormal" in shader_source and
            "vCoverageLaneNormal * (uF2CoverageFrameScale * uF2CoverageTextureSizePx" in shader_source and
            "f2CoverageLaneOffsetUv = -f2CoverageTextureNormal" in shader_source and
            "vCoverageWidthPx = aCoverageWidthPx * (uUseF2Material == 1 ? uF2WidthScale : 1.0)" in shader_source and
            "texture(uLayerCoverageTex, f2CoverageUv).r" in shader_source and
            "uF2CoveragePhotoEdgeAnchor" not in shader_source,
            "Production shader does not use independent logical-edge/cross-section B15 coverage mapping")
    require('coverageAnchorMode == "INDEPENDENT_MESH_CENTERLINE"' in independent_mesh_source and
            'raw.getString("coverageAnchorMode")' in contract_parser_source,
            "B05/B06 lane-fitted source centerline modes are not consumed")
    require("contracts.compositeOrder.indexOf(mesh.spec.assetId)" in runtime_source,
            "Production Renderer does not consume B18 mesh order")
    require("taskEnergyTimeline.controller.applyMotionProfile(profile)" in scene_source,
            "F2 motion contract is not applied to the existing authoritative controller")
    task_energy_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/TaskEnergyController.kt").read_text()
    require('event = "TASK_ENERGY_MILESTONE"' in scene_source and
            '"clockOwner" to "WaterWorldMotionRuntime"' in scene_source and
            '"sceneClockElapsedMs" to eventElapsedMs' in scene_source and
            '"controllerEventElapsedMs" to eventElapsedMs' in scene_source and
            '"renderObservedElapsedMs" to renderObservedElapsedMs' in scene_source and
            'fun eventElapsedMs(event: TaskEnergyEvent): Long? = emittedEventElapsedMs[event]' in task_energy_source and
            'emittedEventElapsedMs[event] = (elapsedSec * 1000.0).toLong()' in task_energy_source,
            "F2 controller milestones must preserve exact monotonic substep times and their render-observation lag")
    require("float bodyCoverage = isCornerLoop ? clamp(uF2EventActivation, 0.0, 1.0) : coverage;" in shader_source and
            "bodyAlpha = uF2BaseAlpha * bodyCoverage * bodyCrossSection * f2LocalEnergyEnvelope;" in shader_source and
            "mix(clamp(uF2BodyEdgeFloor, 0.0, 0.15), 1.0, bodyEnv)" in shader_source and
            all(f'rProg.setFloat("{uniform}"' in runtime_source for uniform in (
                "uF2BodyInnerFadeEndU", "uF2BodyOuterFadeStartU", "uF2BodyEdgeFloor")),
            "F2 body must consume its contract-driven transparent cross-section profile and B15/event coverage")
    require("uF2PostPropagationVisibilityEnabled" in shader_source and
            "float f2LocalEnergyEnvelope = 1.0;" in shader_source and
            "vCurveU * 6.28318530718 * uF2PathMotionCyclesA" in shader_source and
            "* f2LocalEnergyEnvelope" in shader_source and
            'rProg.setFloat("uF2PostPropagationVisibilityEnabled", if (postVisibilityEnabled) 1f else 0f)' in runtime_source and
            '"activeVisibleIntervals" to activeVisibleIntervals' in runtime_source and
            '"propagationVisitedIntervals" to listOf(listOf(0f, progress))' in runtime_source and
            '"materialCoverage" to mapOf(' in runtime_source,
            "Completed propagation must release independent path-local visibility windows without replacing B15 material coverage or event receipts")
    require("uF2CoverageEnabled" in shader_source and "uF2FlowContribution" in shader_source and
            "uF2NormalContribution" in shader_source and "uF2LutContribution" in shader_source,
            "F2 material texture contributions are not connected to shader uniforms")
    require("uF2DisplayAlbedoSrgb" in shader_source and "uF2SourceTextureMix" in shader_source and
            'rProg.setVec3("uF2DisplayAlbedoSrgb", materialSpec.displayAlbedoSrgb.toFloatArray())' in runtime_source and
            'rProg.setFloat("uF2SourceTextureMix", materialSpec.sourceTextureMix)' in runtime_source,
            "F2 display-space material colors and texture mix are not bound from the runtime contract")
    require("outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));" in shader_source and
            "if (uUseF2Material == 1) {\n            // F2 material colors already use display-referred sRGB." in shader_source,
            "F2 display-referred sRGB is still passed through the legacy HDR shoulder")
    require("vCurveU = aArcU.w" in shader_source and "curveProgress" in independent_mesh_source,
            "F2 independent source-curve progress is not passed to the production material shader")
    require("contracts.spatialRibbonMotionProfiles.getValue(spec.motionProfileId)" in runtime_source and
            all(f'rProg.setFloat("{uniform}"' in runtime_source for uniform in (
                "uF2PathMotionPhase", "uF2PathMotionCyclesA", "uF2PathMotionCyclesB",
                "uF2PathMotionAmplitudePhotoW")) and
            "uUseF2Material == 1 ? vCurveU : s" in shader_source and
            "motionCoordinate * 6.28318530718 * waveCyclesA" in shader_source and
            "motionCoordinate * 6.28318530718 * waveCyclesB" in shader_source and
            "uF2PathMotionPhase" in shader_source and
            "uF2PathMotionAmplitudePhotoW" in shader_source,
            "F2 vertex motion still shares the logical perimeter arc or ignores path-specific phase/profile")
    require("texture(uLayerCoverageTex, f2CoverageUv).r" in shader_source and
            "(f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale" in shader_source and
            "edgePhotoUv" in independent_mesh_source and
            "coverageNormal" in independent_mesh_source and
            "anchor.outwardNormal" in independent_mesh_source and
            "coverageLaneOffsetTexturePx" in contract_parser_source and
            "F2_COVERAGE_MESH_MATERIAL_LANE_OFFSET_MISMATCH" in contract_parser_source,
            "B15 coverage is not sampled from each independent mesh edge/cross-section mapping")
    require("stageFlow.rg" in shader_source and "stageFlow.b" in shader_source and "flowDirection" in shader_source,
            "B13 direction/strength do not alter F2 UV advection and flow envelope")
    require("texture(uStageNormalTex, animatedUv)" in shader_source and
            "tangentDirection * stageNormal.x + outwardDirection * stageNormal.y" in shader_source and
            "uF2NormalRefractionGain" in shader_source and "uF2NormalContribution" in shader_source,
            "B14 must flow-advect and project its tangent-space normal through the ribbon basis")
    require("lutColor" in shader_source and "uF2LutContribution" in shader_source,
            "B17 does not affect the F2 material color")
    require("uF2EventActivation" in shader_source and "uTopJoinActivation" in shader_source and
            "uBottomContactActivation" in shader_source,
            "B16 local optical contribution is missing event gates")
    require("f2PassEnabled(1)" in shader_source and "f2RefractionCoverage" in shader_source,
            "F2 refraction does not have an independently gated, coverage-local contribution")
    require('val opticalProfile = contracts.opticalProfile' in runtime_source and
            'rProg.setFloat("uF2FlowUvTravelPerSecond", opticalProfile.flowUvTravelPerSecond)' in runtime_source and
            'rProg.setFloat("uF2EdgeFresnelGain", opticalProfile.edgeFresnelGain)' in runtime_source and
            'rProg.setFloat("uF2EdgeHighlightAlphaGain", opticalProfile.edgeHighlightAlphaGain)' in runtime_source and
            'rProg.setFloat("uF2EdgeSpecularEmissionGain", opticalProfile.edgeSpecularEmissionGain)' in runtime_source and
            'rProg.setFloat("uF2EdgeArcPulseCycles", opticalProfile.edgeArcPulseCycles)' in runtime_source and
            'rProg.setFloat("uF2EdgeArcPulseRadiansPerSecond", opticalProfile.edgeArcPulseRadiansPerSecond)' in runtime_source and
            'rProg.setFloat("uF2EdgeArcPulseMinimum", opticalProfile.edgeArcPulseMinimum)' in runtime_source and
            'rProg.setFloat("uF2EdgeArcPulsePower", opticalProfile.edgeArcPulsePower)' in runtime_source and
            'rProg.setFloat("uF2NormalRefractionGain", opticalProfile.normalMapRefractionGain)' in runtime_source and
            'rProg.setFloat("uF2AmbientDisplacementPhotoW", opticalProfile.displacementPhotoW)' in runtime_source,
            "F2 optical profile is not consumed by the production Renderer uniforms")
    require('rProg.setVec3("uF2FilamentDisplayColor"' in runtime_source and
            'boundedEmission.p05EmeraldDisplaySrgb.toFloatArray()' in runtime_source and
            'boundedEmission.p06GoldDisplaySrgb.toFloatArray()' in runtime_source and
            'mix(f2FilamentTint, uF2FilamentDisplayColor, 0.72)' in shader_source,
            "P05/P06 must consume their profiled emission tint while retaining authored B17 tint contribution")
    require("float opticalHighlightAlpha = f2PassEnabled(3)" in shader_source and
            "crossSectionFresnel" in shader_source and "uF2FlowPulseRadiansPerSecond" in shader_source and
            "f2OpticalHighlight * revealMask * f2LocalEnergyEnvelope" in shader_source and
            "outRgb = outRgb * alpha + boundedEmission * emissionColorScale;" in shader_source and
            "bodyCoverage * bodyEnv * f2LocalEnergyEnvelope *" in shader_source and
            "uF2ResourceSeed == 5 && f2PassEnabled(4)" in shader_source and
            "uF2ResourceSeed == 6 && f2PassEnabled(5)" in shader_source and
            "if (alpha < 0.002 && uUseF2Material == 0) discard;" in shader_source,
            "F2 P03/P04 do not produce their independently gated flow and cross-section optics")
    require("float glintCore = exp(-dot(glintUv, glintUv) * 36.0)" in shader_source and
            "float diagonalRays =" in shader_source and "alpha = max(sprite.a, glint * 0.92) * vAlpha;" in shader_source,
            "P07 B11 sprites must retain their authored atlas and add eight-ray localized production glints")
    require('cornerSparkleSizePhotoWByAssetId?.get(path.assetId)' in runtime_source and
            'cornerSparkleAtlasCellByAssetId?.get(path.assetId)' in runtime_source and
            'sparkleProfile?.sideGlintSizePhotoW' in runtime_source and
            'sparkleProfile = f1Assets?.f2Contracts?.boundedEmission' in runtime_source and
            "if (progress < 0.52f) continue" in runtime_source,
            "P07 corner/side glints must consume the material profile and remain localized and receipt-progress gated")
    require("float crestRate = uUseF2Material == 1 ? uF2FlowCrestRadiansPerSecond : 2.1;" in shader_source and
            "float crestU = 0.42 + 0.14 * sin(crestCoordinate * 18.0 - uFlowTime * crestRate + crestPhase);" in shader_source,
            "F2 continuous crest motion is not driven by its authoritative optical profile")
    legacy_material_branch = shader_source.split("} else if (uUseV2Material == 1) {", 1)[1].split(
        "} else if (uLayerKind == 0) {", 1
    )[0]
    require("f2OpticalHighlight" not in legacy_material_branch,
            "F2 P04 highlight leaked into the legacy V2 material branch")
    ldr_output = shader_source.split("vec3 outRgb = col * uHdrScale;", 1)[1]
    require("outRgb = mix(outRgb, vec3(1.0), visibleOpticalHighlight);" not in ldr_output and
            "float p04Emission = f2PassEnabled(3)" in ldr_output and
            "visibleOpticalHighlight * clamp(uF2EdgeSpecularEmissionGain, 0.0, 0.5)" in ldr_output and
            "outRgb = outRgb * alpha + boundedEmission * emissionColorScale;" in ldr_output,
            "F2 P04 must use the bounded premultiplied emission path exactly once")
    require('GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)' in runtime_source and
            'GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA,\n              GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA' in runtime_source and
            '"blendMode" to "ONE_ONE_MINUS_SRC_ALPHA_PREMULTIPLIED_F2"' in runtime_source,
            "Production F2 mesh output does not use and restore the declared premultiplied blend mode")

    print("PASS: F2 contracts match packaged runtime assets; B02-B10 source paths and production consumers are connected")


if __name__ == "__main__":
    try:
        main()
    except (AssertionError, KeyError, OSError, ValueError, json.JSONDecodeError) as error:
        print(f"FAIL: {error}", file=sys.stderr)
        raise SystemExit(1)
