#!/usr/bin/env python3
"""Validate the exact Stage 04/05 runtime asset set packaged into the Android app."""

from __future__ import annotations

import json
import math
import xml.etree.ElementTree as ET
from pathlib import Path, PurePosixPath

from PIL import Image


ROOT = Path(__file__).resolve().parents[4]
ASSETS = ROOT / "app/src/main/assets/stage04_05_waterlight"
APP_SOURCE = ROOT / "app/src/main/java/com/yujian/fishmasklab/integration/orb/task"
EXPECTED_IDS = {f"A{i:02}" for i in range(1, 16)} | {f"B{i:02}" for i in range(1, 19)}


def fail(message: str) -> None:
    raise SystemExit(f"RUNTIME_ASSET_VALIDATION_FAIL: {message}")


def main() -> None:
    manifest_path = ASSETS / "manifest.json"
    if not manifest_path.is_file():
        fail(f"missing {manifest_path}")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    if manifest.get("schemaVersion") != "fish-mask-stage04-05-runtime-v1":
        fail("unsupported manifest schema")
    decision = manifest.get("sourceDecision", {})
    if decision.get("fishPath") != "LIVE_CONTOUR_DERIVED":
        fail("fish path provenance changed")
    if "UNRESOLVED" not in decision.get("r06", ""):
        fail("unresolved R06 provenance must remain explicit")
    if "PERIMETER_ONLY" not in decision.get("B05B06", ""):
        fail("B05/B06 perimeter-only decision missing")
    if "NOT_PACKAGED" not in decision.get("referenceImages", ""):
        fail("reference images must not be APK runtime assets")

    entries = manifest.get("resources")
    if not isinstance(entries, list) or len(entries) != 42:
        fail(f"expected 42 runtime entries, got {len(entries) if isinstance(entries, list) else 'invalid'}")
    ids = {entry.get("resourceId") for entry in entries}
    if ids != EXPECTED_IDS:
        fail(f"resource ID coverage mismatch: missing={sorted(EXPECTED_IDS - ids)} extra={sorted(ids - EXPECTED_IDS)}")
    paths = [entry.get("assetPath") for entry in entries]
    if len(paths) != len(set(paths)):
        fail("duplicate runtime asset paths")

    shaders = "\n".join(path.read_text(encoding="utf-8") for path in APP_SOURCE.glob("*.kt"))
    texture_count = 0
    for entry in entries:
        path_text = entry.get("assetPath", "")
        path = PurePosixPath(path_text)
        if path.is_absolute() or ".." in path.parts or "references" in path.parts or path.suffix.lower() == ".zip":
            fail(f"forbidden runtime path: {path_text}")
        asset = ASSETS.joinpath(*path.parts)
        if not asset.is_file() or asset.stat().st_size == 0:
            fail(f"missing/empty asset: {path_text}")
        if not entry.get("owner") or not entry.get("consumer"):
            fail(f"missing production consumer mapping: {path_text}")

        resource_type = entry.get("resourceType", "")
        if resource_type.startswith("TEXTURE_"):
            texture_count += 1
            with Image.open(asset) as image:
                image.verify()
            with Image.open(asset) as image:
                image.load()
                expected = (entry.get("expectedWidth"), entry.get("expectedHeight"))
                if image.size != expected or min(image.size) <= 0:
                    fail(f"dimension mismatch for {path_text}: {image.size} != {expected}")
                channel = entry.get("channelFormat")
                if channel == "R8" and image.mode not in {"L", "LA"}:
                    fail(f"R8 source must be grayscale: {path_text} ({image.mode})")
                if channel == "RGB8" and image.mode not in {"RGB", "RGBA"}:
                    fail(f"RGB source channel mismatch: {path_text} ({image.mode})")
                if channel == "RGBA8" and image.mode not in {"RGB", "RGBA"}:
                    fail(f"RGBA source channel mismatch: {path_text} ({image.mode})")
            grid = entry.get("atlasGrid")
            if grid:
                columns, rows = grid
                if columns <= 0 or rows <= 0 or expected[0] % columns or expected[1] % rows:
                    fail(f"atlas cell bounds invalid for {path_text}: grid={grid}, size={expected}")
            uniform = entry.get("shaderUniform")
            if uniform and uniform not in shaders:
                fail(f"declared consumer uniform not present in production source: {uniform}")
        elif resource_type.startswith("JSON_") or resource_type == "JSON_CONFIG":
            json.loads(asset.read_text(encoding="utf-8"))
        elif resource_type == "SVG_GEOMETRY":
            root = ET.parse(asset).getroot()
            if not root.tag.endswith("svg") or not any(node.tag.endswith("path") and node.attrib.get("d") for node in root.iter()):
                fail(f"SVG has no drawable path: {path_text}")
        else:
            fail(f"unsupported resource type: {resource_type} ({path_text})")

    if texture_count != 23:
        fail(f"expected 23 textures, got {texture_count}")
    if list(ASSETS.rglob("*.png")) and len(list(ASSETS.rglob("*.png"))) != texture_count:
        fail("unmapped PNG exists in runtime asset directory")
    if (ASSETS / "references").exists():
        fail("reference images directory exists in APK runtime assets")

    print(f"RUNTIME_ASSET_VALIDATION_PASS entries={len(entries)} ids={len(ids)} textures={texture_count}")


if __name__ == "__main__":
    main()
