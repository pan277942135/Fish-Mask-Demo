#!/usr/bin/env python3
"""Validate static F0.2 resource contracts without hashing archived reference images."""
from __future__ import annotations

import json
import math
import zipfile
from pathlib import Path
import xml.etree.ElementTree as ET

from PIL import Image

ROOT = Path(__file__).resolve().parents[4]
BASE = ROOT / "design/stage04-05-waterlight"
OUT = BASE / "f0.2"
MAPPING = json.loads((BASE / "f0.1/RESOURCE_VISUAL_MAPPING_V1.0.json").read_text())
MATRIX = json.loads((OUT / "materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json").read_text())


def assert_unique(values, label):
    assert len(values) == len(set(values)), f"duplicate {label}"


def resource_file(path: str) -> Path:
    if path.startswith("source/"):
        return BASE / path
    return OUT / path


def validate_png(path: Path):
    with Image.open(path) as image:
        image.load()
        return {"path": str(path.relative_to(ROOT)), "mode": image.mode, "size": list(image.size), "infoKeys": sorted(image.info)}


def main():
    ids = [x["resourceId"] for x in MAPPING]
    matrix_ids = [x["resourceId"] for x in MATRIX["resources"]]
    assert len(MAPPING) == 33 and len(MATRIX["resources"]) == 33
    assert_unique(ids, "F0.1 resource IDs")
    assert_unique(matrix_ids, "matrix resource IDs")
    assert set(ids) == {f"A{i:02d}" for i in range(1, 16)} | {f"B{i:02d}" for i in range(1, 19)}
    assert set(ids) == set(matrix_ids), "matrix IDs differ from A01-A15/B01-B18"
    assert MATRIX["resourceCount"] == 33
    assert all(x["runtimeStatus"] == "CONTRACT_DEFINED_RUNTIME_PENDING" for x in MATRIX["resources"])

    source_paths = []
    json_files, svg_files, png_records = [], [], []
    for resource in MAPPING:
        source_paths.extend(resource["filePaths"])
        assert resource["filePaths"], f"{resource['resourceId']} has no source file"
        for relative in resource["filePaths"]:
            path = resource_file(relative)
            assert path.is_file(), f"missing {resource['resourceId']} source: {relative}"
            suffix = path.suffix.lower()
            if suffix == ".json":
                json.loads(path.read_text())
                json_files.append(relative)
            elif suffix == ".svg":
                ET.parse(path)
                svg_files.append(relative)
            elif suffix == ".png":
                png_records.append(validate_png(path))
        for native in resource["nativeFiles"]:
            assert native["path"] in resource["filePaths"], f"native file missing from {resource['resourceId']} file list"
    assert_unique(source_paths, "resource source file paths")

    matrix_by_id = {x["resourceId"]: x for x in MATRIX["resources"]}
    for resource in MAPPING:
        matrix_item = matrix_by_id[resource["resourceId"]]
        assert matrix_item["sourceFiles"] == resource["filePaths"], f"matrix source mismatch for {resource['resourceId']}"
        assert matrix_item["materialSlot"] and matrix_item["shaderConsumer"] and matrix_item["currentRenderOwner"]
        assert matrix_item["runtimeStatus"] in {
            "EXISTING_RUNTIME_VERIFIED", "CONTRACT_DEFINED_RUNTIME_PENDING", "REFERENCE_ONLY", "UNBOUND", "UNRESOLVED"
        }

    a15 = json.loads((OUT / "materials/A15_material_binding_v1.1.json").read_text())
    b18 = json.loads((OUT / "materials/B18_layer_order_material_v1.1.json").read_text())
    assert a15["schema_version"] == "1.1" and a15["runtime_status"] == "CONTRACT_DEFINED_RUNTIME_PENDING"
    assert b18["schema_version"] == "1.1" and b18["runtime_status"] == "CONTRACT_DEFINED_RUNTIME_PENDING"
    a_bindings = {x["resource_id"]: x for x in a15["material_bindings"]}
    b_bindings = {x["resource_id"]: x for x in b18["material_bindings"]}
    assert {"A12", "A13"} <= set(a_bindings)
    assert a_bindings["A12"]["channel"] == "R only"
    assert a_bindings["A12"]["uv"]["u"] == "across_ribbon_width"
    assert a_bindings["A13"]["uv"]["v"] == 0.5
    assert {"B15", "B16", "B17"} <= set(b_bindings)
    assert b_bindings["B17"]["uv"]["v"] == 0.5
    assert b_bindings["B17"]["alpha"].startswith("constant")

    specialized = {}
    for rid, relative in [
        ("A12", "source/orb-energy-release/textures/A12_energy_alpha_mask_l.png"),
        ("A13", "source/orb-energy-release/textures/A13_energy_color_lut_rgba.png"),
        ("B17", "source/photo-perimeter/textures/B17_perimeter_color_lut_rgba.png"),
    ]:
        p = BASE / relative
        with Image.open(p) as im:
            im.load()
            record = {"file": relative, "mode": im.mode, "size": list(im.size), "infoKeys": sorted(im.info)}
            if rid == "A12":
                assert im.mode == "L" and im.size == (512, 1024)
                histogram = im.histogram()
                pixel_count = im.width * im.height
                record.update({"min": im.getextrema()[0], "max": im.getextrema()[1], "mean": round(sum(i * n for i, n in enumerate(histogram)) / pixel_count, 3), "nonzeroPixels": pixel_count - histogram[0]})
            else:
                assert im.mode == "RGBA" and im.size == (256, 16)
                alpha = im.getchannel("A")
                assert alpha.getextrema() == (255, 255), f"{rid} is not opaque across alpha"
                rows_equal = all(im.crop((0, y, im.width, y + 1)).tobytes() == im.crop((0, 0, im.width, 1)).tobytes() for y in range(1, im.height))
                assert rows_equal, f"{rid} LUT rows differ; v=0.5 assumption invalid"
                colors = im.convert("RGB")
                record.update({"alphaMinMax": list(alpha.getextrema()), "rowsIdentical": rows_equal, "sampledRGB": {str(x): list(colors.getpixel((x, 0))) for x in (0, 64, 128, 192, 255)}})
            specialized[rid] = record

    for label, p in [("referenceA", OUT / "inputs/03_灵动水能释放.png"), ("referenceB", OUT / "inputs/05_PATH_TO_FISH_光丝寻鱼.png")]:
        with Image.open(p) as im:
            im.load()
            assert im.format == "PNG" and im.size == (941, 1672)
            assert label == "referenceA" or im.mode in {"RGB", "RGBA"}

    original_pack = OUT / "inputs/STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip"
    with zipfile.ZipFile(original_pack) as zf:
        names = [i.filename for i in zf.infolist() if not i.is_dir()]
        assert_unique(names, "original resource ZIP entries")
        assert zf.testzip() is None, "original resource ZIP CRC failure"

    schema = json.loads((OUT / "contracts/STAGE04_05_EVENT_SCHEMA_V1.1.json").read_text())
    required = set(schema["required"])
    expected = {"hostInstanceId", "sessionId", "contextEpoch", "photoGenerationId", "taskId", "replayToken", "layoutRevision", "eventId", "eventSequence", "timestampMonotonicMs", "pathSourceKind", "pathId", "sourceAnchor", "targetAnchor", "contourIdentity", "branchId", "geometryRevision", "frameId", "progress", "drawReceiptIdentity"}
    assert expected <= required
    path_kind_schema = schema["properties"]["pathSourceKind"]
    enum_values = set(path_kind_schema["oneOf"][0]["enum"])
    assert enum_values >= {"AUTHORED_R06_ASSET", "LIVE_CONTOUR_DERIVED", "UNRESOLVED"}
    assert path_kind_schema["oneOf"][1]["type"] == "null"

    print(json.dumps({
        "result": "RESOURCE_CONTRACT_STATIC_PASS_RUNTIME_PENDING",
        "resourceCount": len(ids), "jsonFilesParsed": len(json_files), "svgFilesParsed": len(svg_files),
        "pngFilesDecoded": len(png_records), "matrixStatusCounts": {"CONTRACT_DEFINED_RUNTIME_PENDING": 33},
        "specializedTextureAnalysis": specialized,
        "referencePNGs": "941x1672 readable; SHA256 intentionally not checked",
        "originalResourceZip": {"entryCount": len(names), "crc": "PASS", "uniqueEntries": True},
        "eventSchemaRequiredFields": len(required),
    }, indent=2))


if __name__ == "__main__":
    main()
