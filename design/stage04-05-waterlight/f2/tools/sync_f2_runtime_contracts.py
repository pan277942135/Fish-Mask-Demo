#!/usr/bin/env python3
"""Copy the four versioned F2 authority contracts into the APK asset tree."""

from pathlib import Path
import shutil

ROOT = Path(__file__).resolve().parents[4]
SOURCE = ROOT / "design/stage04-05-waterlight/f2"
DEST = ROOT / "app/src/main/assets/stage04_05_waterlight/f2"
FILES = (
    "F2_MESH_GEOMETRY_CONTRACT.json",
    "F2_SHADER_MATERIAL_CONTRACT.json",
    "F2_LAYER_COMPOSITE_CONTRACT.json",
    "F2_MOTION_CURVE_CONTRACT.json",
)

DEST.mkdir(parents=True, exist_ok=True)
for name in FILES:
    source = SOURCE / name
    target = DEST / name
    if not source.is_file():
        raise SystemExit(f"missing authority contract: {source}")
    shutil.copyfile(source, target)
    if source.read_bytes() != target.read_bytes():
        raise SystemExit(f"runtime contract drift: {name}")
print(f"PASS: synchronized {len(FILES)} F2 runtime authority contracts")
