#!/usr/bin/env python3
"""Verify and describe the F2 ARM64 APK without relying on its filename."""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import os
import pathlib
import re
import shutil
import subprocess
import tempfile
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
EXPECTED_APK_NAME = "Fish-Mask-Demo-F2-V1.1-arm64-v8a-debug.apk"
EXPECTED_MODELS = {
    "assets/models/fish_detector_yolox_nano_v0_1.onnx",
    "assets/models/fish_classifier_v0_2.tflite",
    "assets/models/slimsam/onnx/vision_encoder_quantized.onnx",
    "assets/models/slimsam/onnx/prompt_encoder_mask_decoder_quantized.onnx",
}
def fail(message: str) -> None:
    raise SystemExit(f"F2 APK verification failed: {message}")


def sdk_tool(name: str) -> pathlib.Path:
    sdk = pathlib.Path(os.environ.get("ANDROID_SDK_ROOT") or os.environ.get("ANDROID_HOME") or "")
    if not sdk.is_dir():
        fail("ANDROID_SDK_ROOT/ANDROID_HOME is unavailable")
    candidates = sorted((sdk / "build-tools").glob(f"*/{name}"))
    if not candidates:
        fail(f"Android Build Tools does not provide {name}")
    return candidates[-1]


def parse_aapt_badging(aapt: pathlib.Path, apk: pathlib.Path) -> dict[str, str]:
    output = subprocess.run(
        [str(aapt), "dump", "badging", str(apk)], check=True, capture_output=True, text=True,
    ).stdout
    package_line = next((line for line in output.splitlines() if line.startswith("package:")), "")
    values = dict(re.findall(r"\b(name|versionCode|versionName)='([^']*)'", package_line))
    if not {"name", "versionCode", "versionName"}.issubset(values):
        fail("aapt could not read applicationId/version metadata")
    return values


def native_dependency_report(apk: pathlib.Path, entries: dict[str, zipfile.ZipInfo]) -> dict:
    readelf = shutil.which("readelf")
    if not readelf:
        return {"status": "NOT_RUN", "reason": "readelf is unavailable", "libraries": []}
    system_libraries = {
        "libandroid.so", "libc.so", "libdl.so", "libEGL.so", "libGLESv1_CM.so",
        "libGLESv2.so", "libjnigraphics.so", "liblog.so", "libm.so", "libOpenSLES.so",
        "libstdc++.so", "libz.so", "libvulkan.so", "libmediandk.so", "libc++_shared.so",
    }
    libraries = [name for name in entries if name.startswith("lib/arm64-v8a/") and name.endswith(".so")]
    available = {pathlib.PurePosixPath(name).name for name in libraries} | system_libraries
    result = []
    with tempfile.TemporaryDirectory(prefix="f2-apk-native-") as temp:
        with zipfile.ZipFile(apk) as archive:
            for name in libraries:
                local = pathlib.Path(temp) / pathlib.PurePosixPath(name).name
                local.write_bytes(archive.read(name))
                output = subprocess.run([readelf, "-d", str(local)], check=True, capture_output=True, text=True).stdout
                needed = sorted(set(re.findall(r"Shared library: \[(.*?)\]", output)))
                missing = sorted(set(needed) - available)
                result.append({"path": name, "needed": needed, "unresolved": missing})
                if missing:
                    fail(f"unresolved ARM64 native dependencies in {name}: {missing}")
    return {"status": "PASS", "libraries": result}


def active_geometry_inventory(entries: set[str], mesh_contract: dict) -> list[str]:
    """Resolve the exact production SVGs from the APK's embedded F2 contract."""
    required_ids = {f"B{index:02d}" for index in range(2, 11)}
    specs = mesh_contract.get("paths", [])
    by_id = {spec.get("assetId"): spec for spec in specs}
    if len(specs) != len(required_ids) or set(by_id) != required_ids:
        fail("embedded F2 mesh contract must map exactly B02-B10")
    resolved: list[str] = []
    for asset_id in sorted(required_ids):
        source_path = by_id[asset_id].get("sourcePath", "")
        packaged_path = "assets/" + source_path
        if not source_path.startswith("stage04_05_waterlight/f2/geometry/") or packaged_path not in entries:
            fail(f"APK is missing active production geometry for {asset_id}: {packaged_path}")
        resolved.append(packaged_path)
    return resolved


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--apk", required=True, type=pathlib.Path)
    parser.add_argument("--source-sha", required=True)
    parser.add_argument("--output", required=True, type=pathlib.Path)
    args = parser.parse_args()
    source_sha = args.source_sha.lower()
    if not re.fullmatch(r"[0-9a-f]{40}", source_sha):
        fail("--source-sha must be a full 40-character Git commit")
    apk = args.apk.resolve()
    if not apk.is_file() or apk.stat().st_size == 0:
        fail(f"APK is missing or empty: {apk}")

    with zipfile.ZipFile(apk) as archive:
        broken_entry = archive.testzip()
        if broken_entry is not None:
            fail(f"ZIP integrity failed at {broken_entry}")
        infos = {info.filename: info for info in archive.infolist() if not info.is_dir()}
        names = set(infos)
        abis = sorted({name.split("/")[1] for name in names if name.startswith("lib/") and name.count("/") >= 2})
        if abis != ["arm64-v8a"]:
            fail(f"APK must contain only arm64-v8a native libraries; found {abis}")
        if not EXPECTED_MODELS.issubset(names):
            fail(f"APK is missing locked production models: {sorted(EXPECTED_MODELS - names)}")
        contracts = [f"assets/stage04_05_waterlight/f2/{name}" for name in (
            "F2_MESH_GEOMETRY_CONTRACT.json", "F2_SHADER_MATERIAL_CONTRACT.json",
            "F2_LAYER_COMPOSITE_CONTRACT.json", "F2_MOTION_CURVE_CONTRACT.json",
        )]
        if not set(contracts).issubset(names):
            fail("APK is missing a production F2 runtime contract")
        mesh_contract = json.loads(archive.read(contracts[0]).decode("utf-8"))
        geometry_inventory = active_geometry_inventory(names, mesh_contract)
        dex = b"\n".join(archive.read(name) for name in names if re.fullmatch(r"classes(?:[0-9]+)?\.dex", name))
        if source_sha.encode("ascii") not in dex:
            fail("full SOURCE SHA is not embedded in DEX BuildConfig")
        if b"f2_renderer_inspector" not in dex:
            fail("Debug APK does not contain the F2 Renderer Inspector")

    aapt = sdk_tool("aapt")
    apksigner = sdk_tool("apksigner")
    badging = parse_aapt_badging(aapt, apk)
    signature = subprocess.run(
        [str(apksigner), "verify", "--verbose", str(apk)], check=True, capture_output=True, text=True,
    )
    native_deps = native_dependency_report(apk, infos)
    apk_sha = hashlib.sha256(apk.read_bytes()).hexdigest()
    f2_texture_entries = sorted(
        name for name in names
        if name.startswith("assets/stage04_05_waterlight/") and name.lower().endswith((".png", ".webp"))
    )
    model_inventory = [
        {"path": name, "sizeBytes": infos[name].file_size, "compressedSizeBytes": infos[name].compress_size}
        for name in sorted(n for n in names if n.startswith("assets/models/"))
    ]
    native_inventory = [
        {"path": name, "sizeBytes": infos[name].file_size, "compressedSizeBytes": infos[name].compress_size}
        for name in sorted(n for n in names if n.startswith("lib/arm64-v8a/"))
    ]
    payload = {
        "schemaVersion": "fish-mask-f2-apk-manifest-v1.1",
        "repository": "pan277942135/Fish-Mask-Demo",
        "branch": "main",
        "sourceCommitSha": source_sha,
        "buildVariant": "debug (F2 arm64-only package)",
        "applicationId": badging["name"],
        "versionCode": int(badging["versionCode"]),
        "versionName": badging["versionName"],
        "apkFileName": EXPECTED_APK_NAME,
        "apkSizeBytes": apk.stat().st_size,
        "apkSha256": apk_sha,
        "supportedAbis": abis,
        "nativeLibraryInventory": native_inventory,
        "nativeDependencyCheck": native_deps,
        "modelInventory": model_inventory,
        "geometryInventory": geometry_inventory,
        "materialInventory": {
            "runtimeContracts": contracts,
            "textureAssets": f2_texture_entries,
            "shaderSource": "app/src/main/java/com/yujian/fishmasklab/integration/orb/task/TaskWaterLightShaders.kt",
        },
        "debugInspectorInventory": {"embeddedTag": "f2_renderer_inspector", "present": True},
        "signatureStatus": "PASS",
        "signatureToolOutput": signature.stdout.strip().splitlines(),
        "zipIntegrityStatus": "PASS",
        "embeddedSourceIdentityStatus": "PASS (full 40-character SHA in DEX)",
        "buildTimestampUtc": dt.datetime.now(dt.timezone.utc).isoformat(),
    }
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({"status": "PASS", "apkSizeBytes": payload["apkSizeBytes"], "supportedAbis": abis,
                      "applicationId": payload["applicationId"], "apkSha256": apk_sha,
                      "nativeLibraries": len(native_inventory), "models": len(model_inventory),
                      "geometryPaths": geometry_inventory}, ensure_ascii=False))


if __name__ == "__main__":
    main()
