#!/usr/bin/env python3
"""Check that F2 source contracts, packaged runtime assets and production consumers agree."""

from __future__ import annotations

import json
import pathlib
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
    expected_ids = {f"B{index:02d}" for index in range(2, 11)}
    require({spec["assetId"] for spec in path_specs} == expected_ids, "F2 mesh set must be exactly B02-B10")
    require(mesh["mapping"]["visualVerticesProjectedBackToLogicalPath"] is False,
            "Independent F2 visual vertices were projected back onto the shared logical path")
    require(mesh["mapping"]["logicalProjectionPurpose"] == "activation_arc_only",
            "Logical path is not restricted to activation/causality")

    source_fingerprints: dict[str, bytes] = {}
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
        source_fingerprints[spec["assetId"]] = local_path.read_bytes()
    require(source_fingerprints["B03"] != source_fingerprints["B04"], "B03 and B04 share one source geometry")
    require({pathlib.Path(spec["sourcePath"]).name for spec in path_specs if spec["assetId"] in {"B05", "B06"}} == {
        "B05_perimeter_lane_candidate_v1.svg", "B06_perimeter_lane_candidate_v1.svg"
    }, "B05/B06 are not the admitted F0.2 perimeter candidates")

    material_passes = material["passContributions"]
    require(all(material_passes.values()), "An F2 material pass is disabled by the production contract")
    require(all(not value["bodyVisibleWhenCoverageZero"] for value in material["materials"].values()),
            "Material contract permits body alpha where its B15 coverage is zero")
    uv_spaces = material["textureCoordinates"]["spaces"]
    require(all(uv_spaces.get(resource_id) == "INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV"
                for resource_id in ("B13", "B14")),
            "B13/B14 must use the authored independent-curve s/u material coordinate")
    require(uv_spaces.get("B15") == "LIVE_PHOTO_FRAME_TO_AUTHORED_MASK_CENTERLINE_UV",
            "B15 must retain the authored photo-frame coverage mask space")
    coverage = material["textureCoordinates"].get("coverageSampling", {})
    require(coverage.get("inputSpace") == "UNCLAMPED_LIVE_PHOTO_FRAME_NORMALIZED" and
            coverage.get("outsidePhotoClamp") == "NONE_BEFORE_TEXTURE_LOOKUP" and
            coverage.get("photoFrameScale") == [0.857421875, 0.8859375],
            "B15 source mask must map the live photo frame to its authored centerline without pre-clamping")
    require(composite["runtimeConsumesThisOrder"] is True, "B18 order is not designated for runtime consumption")
    require(set(composite["runtimeConsumptionMapping"]) >= {"B01", "B16", "B02-B10", "B11-B12", "B13-B15", "B17"},
            "B18 runtime mapping is incomplete")
    require(motion["durationMs"]["orbReleaseToPhotoContact"] == 350,
            "Unexpected F2 Orb-to-contact calibration")

    runtime_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterWaterLightRenderer.kt").read_text()
    independent_mesh_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/PerimeterIndependentMeshBuilder.kt").read_text()
    scene_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/Tab2WaterWorldSceneRenderer.kt").read_text()
    shader_source = (ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/TaskWaterLightShaders.kt").read_text()
    require("PerimeterIndependentMeshBuilder.build(" in runtime_source, "Production Renderer does not build F2 independent geometry")
    require('contracts.coverageFrameScaleX' in runtime_source and
            'contracts.coverageFrameScaleY' in runtime_source,
            "Production Renderer does not consume the B15 photo-frame coverage mapping")
    require("livePhotoFrameUvUnclamped()" in shader_source and
            "uF2CoverageFrameScale" in shader_source and
            "texture(uLayerCoverageTex, f2CoverageUv).r" in shader_source,
            "Production shader does not use the unclamped source-defined B15 coverage mapping")
    require("contracts.compositeOrder.indexOf(mesh.spec.assetId)" in runtime_source,
            "Production Renderer does not consume B18 mesh order")
    require("taskEnergyTimeline.controller.applyMotionProfile(profile)" in scene_source,
            "F2 motion contract is not applied to the existing authoritative controller")
    require("bodyAlpha = uF2BaseAlpha * coverage" in shader_source,
            "F2 water body does not multiply actual B15 coverage")
    require("uF2CoverageEnabled" in shader_source and "uF2FlowContribution" in shader_source and
            "uF2NormalContribution" in shader_source and "uF2LutContribution" in shader_source,
            "F2 material texture contributions are not connected to shader uniforms")
    require("bodyAlpha = uF2BaseAlpha * coverage" in shader_source,
            "B15 zero Coverage does not zero the F2 water body contribution")
    require("vCurveU = aArcU.w" in shader_source and "curveProgress" in independent_mesh_source,
            "F2 independent source-curve progress is not passed to the production material shader")
    require("texture(uLayerCoverageTex, f2CoverageUv).r" in shader_source and
            "(f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale" in shader_source,
            "B15 coverage is not sampled in the authored live-photo frame mapping")
    require("stageFlow.rg" in shader_source and "stageFlow.b" in shader_source and "flowDirection" in shader_source,
            "B13 direction/strength do not alter F2 UV advection and flow envelope")
    require("stageNormal.xy" in shader_source and "uF2NormalContribution" in shader_source,
            "B14 does not affect the F2 optical normal/refraction direction")
    require("lutColor" in shader_source and "uF2LutContribution" in shader_source,
            "B17 does not affect the F2 material color")
    require("uF2EventActivation" in shader_source and "uTopJoinActivation" in shader_source and
            "uBottomContactActivation" in shader_source,
            "B16 local optical contribution is missing event gates")
    require("f2PassEnabled(1)" in shader_source and "f2RefractionCoverage" in shader_source,
            "F2 refraction does not have an independently gated, coverage-local contribution")

    print("PASS: F2 contracts match packaged runtime assets; B02-B10 source paths and production consumers are connected")


if __name__ == "__main__":
    try:
        main()
    except (AssertionError, KeyError, OSError, ValueError, json.JSONDecodeError) as error:
        print(f"FAIL: {error}", file=sys.stderr)
        raise SystemExit(1)
