#!/usr/bin/env python3
"""Copy only admitted Stage 04–05 runtime resources and write a consumer manifest."""

from __future__ import annotations

import json
import shutil
import struct
from pathlib import Path


ROOT = Path(__file__).resolve().parents[4]
SOURCE = ROOT / "design/stage04-05-waterlight/source"
F02 = ROOT / "design/stage04-05-waterlight/f0.2"
DEST = ROOT / "app/src/main/assets/stage04_05_waterlight"


def item(rid, group, src, owner, consumer, kind, channel=None, slot=None, sampler=None, grid=None):
    return {
        "resourceId": rid,
        "sourcePath": src,
        "assetPath": group + "/" + src,
        "owner": owner,
        "consumer": consumer,
        "resourceType": kind,
        "channelFormat": channel,
        "materialSlot": slot,
        "shaderUniform": sampler,
        "atlasGrid": grid,
    }


RESOURCES = [
    item("A01", "orb_energy_release", "config/A01_emitter_contact_anchors.json", "Tab2WaterWorldSceneRenderer", "Stage04AnchorResolver", "JSON_CONFIG"),
    item("A15", "orb_energy_release", "config/A15_material_binding_v1.1.json", "TaskEnergyRibbonRenderer", "Stage04MaterialAdapter", "JSON_CONFIG"),
    *[item("A0" + str(i), "orb_energy_release", "geometry/A0" + str(i) + ("_main_energy_stream.svg" if i == 2 else "_secondary_ribbon_left.svg" if i == 3 else "_secondary_ribbon_right.svg" if i == 4 else "_gold_energy_filament.svg"), "TaskEnergyRibbonRenderer", "TaskEnergyGeometry", "SVG_GEOMETRY") for i in range(2, 6)],
    item("A14", "orb_energy_release", "geometry/A14_path_geometry.json", "TaskEnergyRibbonRenderer", "TaskEnergyGeometry", "JSON_PATHS"),
    item("A06", "orb_energy_release", "sprites/A06_energy_particle_atlas_4x4.png", "TaskEnergyRibbonRenderer", "TaskEnergyParticleAdapter", "TEXTURE_RGBA8", "RGBA8", "orb_energy.particle_atlas", "uDropletAtlas", [4, 4]),
    item("A07", "orb_energy_release", "sprites/A07_water_droplet_atlas_4x2.png", "TaskEnergyRibbonRenderer", "TaskEnergyParticleAdapter", "TEXTURE_RGBA8", "RGBA8", "orb_energy.droplet_atlas", "uDropletAtlas", [4, 2]),
    item("A08", "orb_energy_release", "textures/A08_source_glow_mask_rgba.png", "TaskEnergyRibbonRenderer", "TaskEnergyRibbonMaterial", "TEXTURE_RGBA8", "RGBA8", "orb_energy.source_glow_mask", "uSourceGlowMask"),
    item("A09", "orb_energy_release", "textures/A09_photo_contact_glow_mask_rgba.png", "PerimeterWaterLightRenderer", "PerimeterContactMaterial", "TEXTURE_RGBA8", "RGBA8", "orb_energy.photo_contact_glow_mask", "uPhotoContactGlowMask"),
    item("A10", "orb_energy_release", "textures/A10_energy_flow_map_rgb.png", "TaskEnergyRibbonRenderer", "TaskEnergyRibbonMaterial", "TEXTURE_RGBA8", "RGB8", "orb_energy.flow_map", "uEnergyFlowTex"),
    item("A11", "orb_energy_release", "textures/A11_water_normal_map_rgb.png", "TaskEnergyRibbonRenderer", "TaskEnergyRibbonMaterial", "TEXTURE_RGBA8", "RGB8", "orb_energy.normal_map", "uEnergyNormalTex"),
    item("A12", "orb_energy_release", "textures/A12_energy_alpha_mask_l.png", "TaskEnergyRibbonRenderer", "TaskEnergyRibbonMaterial", "TEXTURE_R8", "R8", "orb_energy.coverage_mask", "uEnergyCoverageTex"),
    item("A13", "orb_energy_release", "textures/A13_energy_color_lut_rgba.png", "TaskEnergyRibbonRenderer", "TaskEnergyRibbonMaterial", "TEXTURE_RGBA8", "RGBA8", "orb_energy.progress_color_lut", "uEnergyColorLut"),
    item("B01", "photo_perimeter", "geometry/B01_photo_rounded_boundary.json", "PerimeterWaterLightRenderer", "PhotoFrameGeometryAdapter", "JSON_GEOMETRY"),
    item("B01", "photo_perimeter", "geometry/B01_photo_rounded_boundary.svg", "PerimeterWaterLightRenderer", "PhotoFrameGeometryAdapter", "SVG_GEOMETRY"),
    *[item("B" + str(i).zfill(2), "photo_perimeter", "geometry/B" + str(i).zfill(2) + "_" + {2: "main_perimeter_ribbon", 3: "secondary_ribbon_left", 4: "secondary_ribbon_right"}.get(i, "independent_corner_loop") + ".svg", "PerimeterWaterLightRenderer", "PerimeterLiveGeometryAdapter", "SVG_GEOMETRY") for i in (2, 3, 4, 7, 8, 9, 10)],
    item("B05", "photo_perimeter", "geometry/B05_perimeter_lane_candidate_v1.svg", "PerimeterWaterLightRenderer", "PerimeterLiveGeometryAdapter", "SVG_GEOMETRY"),
    item("B06", "photo_perimeter", "geometry/B06_perimeter_lane_candidate_v1.svg", "PerimeterWaterLightRenderer", "PerimeterLiveGeometryAdapter", "SVG_GEOMETRY"),
    item("B18", "photo_perimeter", "config/B18_layer_order_material_v1.1.json", "PerimeterWaterLightRenderer", "PerimeterMaterialAdapter", "JSON_CONFIG"),
    item("B11", "photo_perimeter", "sprites/B11_sparkle_atlas_4x4.png", "PerimeterWaterLightRenderer", "PerimeterParticleMaterial", "TEXTURE_RGBA8", "RGBA8", "perimeter.sparkle_atlas", "uPerimeterSparkleAtlas", [4, 4]),
    item("B12", "photo_perimeter", "sprites/B12_droplet_atlas_4x2.png", "PerimeterWaterLightRenderer", "PerimeterParticleMaterial", "TEXTURE_RGBA8", "RGBA8", "perimeter.droplet_atlas", "uDropletAtlas", [4, 2]),
    item("B13", "photo_perimeter", "textures/B13_perimeter_flow_map_rgb.png", "PerimeterWaterLightRenderer", "PerimeterRibbonMaterial", "TEXTURE_RGBA8", "RGB8", "perimeter.flow_map", "uStageFlowTex"),
    item("B14", "photo_perimeter", "textures/B14_perimeter_normal_map_rgb.png", "PerimeterWaterLightRenderer", "PerimeterRibbonMaterial", "TEXTURE_RGBA8", "RGB8", "perimeter.normal_map", "uStageNormalTex"),
    *[item("B15", "photo_perimeter", "textures/B15_alpha_coverage_" + lane + "_l.png", "PerimeterWaterLightRenderer", "PerimeterRibbonMaterial", "TEXTURE_R8", "R8", "perimeter.layer_coverage_maps", "uSecondaryCoverageTex" if lane == "secondary" else "uLayerCoverageTex") for lane in ("main", "emerald", "secondary", "gold")],
    *[item("B16", "photo_perimeter", "textures/B16_local_bloom_" + locus + "_l.png", "PerimeterWaterLightRenderer", "PerimeterContactMaterial", "TEXTURE_R8", "R8", "perimeter.local_bloom_masks", "uBloom" + "".join(part.title() for part in locus.split("_"))) for locus in ("top_left", "top_right", "bottom_left", "bottom_right", "top_join", "bottom_contact")],
    item("B17", "photo_perimeter", "textures/B17_perimeter_color_lut_rgba.png", "PerimeterWaterLightRenderer", "PerimeterRibbonMaterial", "TEXTURE_RGBA8", "RGBA8", "perimeter.progress_color_lut", "uPerimeterColorLut"),
]


def main():
    if DEST.exists():
        shutil.rmtree(DEST)
    entries = []
    for resource in RESOURCES:
        if resource["resourceId"] == "A15":
            src = F02 / "materials/A15_material_binding_v1.1.json"
        elif resource["resourceId"] == "B18":
            src = F02 / "materials/B18_layer_order_material_v1.1.json"
        elif resource["resourceId"] in ("B05", "B06"):
            src = F02 / "geometry/B05_B06_REVISED_CANDIDATES" / Path(resource["sourcePath"]).name
        else:
            src = SOURCE / ("orb-energy-release" if resource["assetPath"].startswith("orb_energy_release/") else "photo-perimeter") / resource["sourcePath"]
        dst = DEST / resource["assetPath"]
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)
        if resource["resourceType"].startswith("TEXTURE_"):
            data = dst.read_bytes()
            if data[:8] != b"\x89PNG\r\n\x1a\n":
                raise ValueError(f"invalid PNG: {dst}")
            width, height = struct.unpack(">II", data[16:24])
            resource["expectedWidth"] = width
            resource["expectedHeight"] = height
        entries.append(resource)
    manifest = {
        "schemaVersion": "fish-mask-stage04-05-runtime-v1",
        "sourceDecision": {
            "fishPath": "LIVE_CONTOUR_DERIVED",
            "r06": "UNRESOLVED_NOT_PACKAGED",
            "B05B06": "ORIGINAL_INTERIOR_GEOMETRY_NOT_PACKAGED; PERIMETER_ONLY_REVISED_CANDIDATES",
            "referenceImages": "REFERENCE_ONLY_NOT_PACKAGED",
        },
        "resources": entries,
    }
    (DEST / "manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"prepared {len(entries)} resource files at {DEST}")


if __name__ == "__main__":
    main()
