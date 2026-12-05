#!/usr/bin/env python3
"""Create the F2 reference ROI atlas and honest pixel-visible-support measurements."""

from __future__ import annotations

import json
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[4]
REF = ROOT / "design/stage04-05-waterlight/references"
OUT = ROOT / "design/stage04-05-waterlight/f2"
FILES = [
    ("A_ORB_RELEASE", REF / "03_灵动水能释放.png"),
    ("B_PATH_TO_FISH", REF / "05_PATH_TO_FISH_光丝寻鱼.png"),
]

# Pixel coordinates traced from the visible rounded-photo edge in the 941x1672 originals.
PHOTO = (87, 114, 855, 1136)
ROIS = [
    ("R01_ORB_RELEASE", (210, 1190, 730, 1625), "orb release and water surface"),
    ("R02_PHOTO_CONTACT", (385, 1074, 548, 1242), "orb-to-photo contact neighborhood"),
    ("R03_LEFT_LOWER_LOOP", (58, 844, 214, 1204), "left lower perimeter loop"),
    ("R04_LEFT_SIDE", (64, 280, 170, 950), "left main and secondary water bands"),
    ("R05_RIGHT_SIDE", (774, 280, 884, 950), "right main and secondary water bands"),
    ("R06_TOP_CORNER_LOOPS", (61, 96, 885, 260), "both upper corner loops"),
    ("R07_TOP_JOIN", (355, 90, 590, 245), "upper photo-center optical join"),
    ("R08_FILAMENTS", (68, 200, 878, 1185), "emerald and gold strands along the photo edge"),
    ("R09_DROPLETS_GAPS", (48, 120, 895, 1215), "sparse droplets and transparent intervals"),
    ("R10_PATH_TO_FISH", (285, 645, 615, 1150), "photo perimeter to the real fish silhouette"),
]


def luma(rgb: tuple[int, int, int]) -> float:
    return 0.2126 * rgb[0] + 0.7152 * rgb[1] + 0.0722 * rgb[2]


def crop_mean(im: Image.Image, box: tuple[int, int, int, int]) -> tuple[float, float, float]:
    crop = im.crop(box).convert("RGB")
    pixels = list(crop.getdata())
    n = max(1, len(pixels))
    return tuple(sum(p[i] for p in pixels) / n for i in range(3))


def build() -> None:
    images = [(name, Image.open(path).convert("RGB")) for name, path in FILES]
    assert all(im.size == (941, 1672) for _, im in images)
    font = ImageFont.load_default()
    panels = []
    for name, source in images:
        panel = source.copy().convert("RGBA")
        draw = ImageDraw.Draw(panel, "RGBA")
        draw.rectangle(PHOTO, outline=(255, 62, 44, 245), width=3)
        draw.rectangle((PHOTO[0], PHOTO[1], PHOTO[2], PHOTO[3]), fill=(0, 0, 0, 0))
        draw.text((PHOTO[0] + 4, PHOTO[1] + 4), "PHOTO BOUNDS", font=font, fill=(255, 32, 24, 255), stroke_width=2, stroke_fill=(255, 255, 255, 220))
        for roi_id, box, _ in ROIS:
            color = (40, 110, 255, 230) if roi_id in {"R01_ORB_RELEASE", "R10_PATH_TO_FISH"} else (255, 190, 35, 220)
            draw.rectangle(box, outline=color, width=2)
            draw.text((box[0] + 3, box[1] + 3), roi_id, font=font, fill=color, stroke_width=2, stroke_fill=(0, 0, 0, 180))
        panels.append(panel.convert("RGB"))
    atlas = Image.new("RGB", (941 * 2, 1672), (245, 248, 250))
    atlas.paste(panels[0], (0, 0))
    atlas.paste(panels[1], (941, 0))
    atlas.save(OUT / "F2_REFERENCE_ROI_ATLAS.png", optimize=True)

    img_a, img_b = [im for _, im in images]
    diff = Image.new("RGB", img_a.size)
    diff.putdata([
        tuple(abs(x - y) for x, y in zip(a, b))
        for a, b in zip(img_a.getdata(), img_b.getdata())
    ])
    roi_data = []
    for roi_id, box, description in ROIS:
        a = crop_mean(img_a, box)
        b = crop_mean(img_b, box)
        d = diff.crop(box).convert("RGB")
        values = list(d.getdata())
        luma_delta = [luma(px) for px in values]
        changed = sum(v >= 8.0 for v in luma_delta) / max(1, len(values))
        ordered = sorted(luma_delta)
        p50 = ordered[len(ordered) // 2] if ordered else 0.0
        p90 = ordered[min(len(ordered) - 1, int(len(ordered) * 0.9))] if ordered else 0.0
        roi_data.append({
            "roiId": roi_id,
            "description": description,
            "boundsPx": {"x0": box[0], "y0": box[1], "x1": box[2], "y1": box[3]},
            "comparison": "absolute per-channel difference between the two aligned source composites",
            "meanRgbA": [round(x, 3) for x in a],
            "meanRgbB": [round(x, 3) for x in b],
            "meanAbsoluteLumaDelta": round(sum(luma_delta) / max(1, len(luma_delta)), 3),
            "lumaDeltaP50": round(p50, 3),
            "lumaDeltaP90": round(p90, 3),
            "changedPixelRatioAt8Luma": round(changed, 5),
            "confidence": "LOW: separate compositions show different animation stages and do not provide an isolated alpha layer"
        })
    result = {
        "schemaVersion": "fish-mask-f2-reference-roi-measurements-v1.1",
        "referenceImages": [
            {"id": name, "path": str(path.relative_to(ROOT)), "format": "PNG", "width": 941, "height": 1672, "decoded": True, "sha256Checked": False}
            for name, path in FILES
        ],
        "referencePhotoBounds": {
            "boundsPx": {"x0": PHOTO[0], "y0": PHOTO[1], "x1": PHOTO[2], "y1": PHOTO[3]},
            "measurementMethod": "manual edge trace at the straight left/right and top/bottom photo seams; rounded corners checked against the visible white rim",
            "cornerRadiusPx": {"estimate": 42, "confidence": "MEDIUM"},
            "photoWidthPx": PHOTO[2] - PHOTO[0],
            "photoHeightPx": PHOTO[3] - PHOTO[1],
            "confidence": "MEDIUM"
        },
        "roiMeasurements": roi_data,
        "geometryAndMaterialObservability": {
            "sourceSvgPathCommands": "measured exactly from the frozen source SVGs; see F2_MESH_GEOMETRY_CONTRACT.json",
            "ribbonWidthP10P50P90": "NOT_DIRECTLY_OBSERVABLE as a unique water alpha silhouette in the flattened composite; local visible support is reported per ROI",
            "signedEdgeOffset": "estimate from the manually traced photo edge and source-geometry comparison; not a ground-truth alpha boundary",
            "localCurvatureAndControlPoints": "source geometry is exact from SVG; the reference image correspondence is diagnostic only",
            "iorNormalStrengthShaderAlpha": "NOT_DIRECTLY_OBSERVABLE in the flattened composite",
            "refractionStrength": "NOT_DIRECTLY_OBSERVABLE in the flattened composite",
            "particleDepthAndVelocity": "NOT_DIRECTLY_OBSERVABLE from a single still image"
        },
        "atlas": "F2_REFERENCE_ROI_ATLAS.png",
        "sourceImageSha256Computed": False
    }
    (OUT / "F2_REFERENCE_ROI_MEASUREMENTS.json").write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    build()
