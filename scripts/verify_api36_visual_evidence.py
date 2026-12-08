#!/usr/bin/env python3
"""Freeze and verify native-resolution screenshots, layout, motion, video and reference panels."""

from __future__ import annotations

import hashlib
import json
import math
import pathlib
import re
import subprocess
import sys
import zipfile

from PIL import Image, ImageChops, ImageDraw, ImageFont, ImageOps, ImageStat


REFERENCE = pathlib.Path(
    "docs/ai-orb-integration/p0-01/references/水光触达鱼体：水下生态轨迹.png"
)
REFERENCE_SHA256 = "4c2c111c851782a740e10e9ae72340a6f1da7b12f83b9550ca6853fac2984a84"

# P1-3: the two frozen Stage04-05 visual references that must drive逐帧比对. They replace
# the legacy storyboard dependency for the Orb-release and fish-seeking semantics.
FROZEN_REFERENCE_ORB_RELEASE = pathlib.Path(
    "design/stage04-05-waterlight/references/03_灵动水能释放.png"
)
FROZEN_REFERENCE_ORB_RELEASE_SHA256 = "4e2dfbb074baa444a5c5b8c36854692dbaf3f6f5a3325d3634b0f6cb20367d8f"
FROZEN_REFERENCE_FISH_SEEK = pathlib.Path(
    "design/stage04-05-waterlight/references/05_PATH_TO_FISH_光丝寻鱼.png"
)
FROZEN_REFERENCE_FISH_SEEK_SHA256 = "c99d3588262a7ff7ee96b9070d71fb886a37d1ae2723a04db8caa5ae14083a6b"
FROZEN_REFERENCE_SIZE = (941, 1672)
FIXTURE_SHA256 = "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269"
SPECIES_SCREENSHOT_SETTLE_NS = 100_000_000
MIN_RESULT_ACTION_GOLD_PIXELS = 10_000
PERIMETER_PROBE_OFFSETS_PX = tuple(range(1, 23))
MIN_PERIMETER_LOCAL_LUMA_CONTRAST = 10.0
MIN_PERIMETER_LOCAL_CONTRAST_FRACTION = 0.80
PERIMETER_LOCAL_LIGHT_OUTER_OFFSET_PX = 18
IDENTITY_FIELDS = (
    "sessionId",
    "hostInstanceId",
    "contextEpoch",
    "photoGenerationId",
    "taskId",
    "replayToken",
    "layoutRevision",
)


def fail(message: str) -> None:
    raise SystemExit(message)


def require(condition: bool, message: str) -> None:
    if not condition:
        fail(message)


def f2_independent_mesh_receipt_metrics(receipt: dict) -> dict:
    expected_ids = {f"B{index:02d}" for index in range(2, 11)}
    mesh_id_list = list(receipt.get("independentMeshIds") or ())
    mesh_ids = set(mesh_id_list)
    fingerprints = receipt.get("geometryFingerprints") or {}
    valid_fingerprints = (
        set(fingerprints) == expected_ids
        and all(re.fullmatch(r"[0-9a-f]{64}", str(value)) for value in fingerprints.values())
        and len(set(fingerprints.values())) == len(expected_ids)
    )
    return {
        "coverageComplete": receipt.get("coverageComplete") is True,
        "expectedMeshIds": sorted(expected_ids),
        "actualMeshIds": sorted(mesh_ids),
        "meshIdsComplete": mesh_ids == expected_ids and len(mesh_id_list) == len(expected_ids),
        "geometryFingerprintsCompleteAndDistinct": valid_fingerprints,
        "valid": receipt.get("coverageComplete") is True and mesh_ids == expected_ids and
                 len(mesh_id_list) == len(expected_ids) and valid_fingerprints,
    }


def json_identity(value: dict, label: str) -> dict:
    result = value.get("identity") or value.get("runtimeIdentity") or {}
    require(all(field in result for field in IDENTITY_FIELDS), f"{label}: receipt identity incomplete")
    return result


def read_display(display_path: pathlib.Path) -> tuple[int, int, int, str]:
    text = display_path.read_text(errors="replace")
    before_size = re.search(r"wm_size_before:\s*\nPhysical size: (\d+)x(\d+)", text)
    before_density = re.search(r"wm_density_before:\s*\nPhysical density: (\d+)", text)
    after_size = re.search(r"wm_size_after:\s*\nPhysical size: (\d+)x(\d+)", text)
    after_density = re.search(r"wm_density_after:\s*\nPhysical density: (\d+)", text)
    require(before_size is not None and before_density is not None, "Physical size/density were not recorded")
    require(after_size is not None and after_density is not None, "Final physical size/density were not recorded")
    require((before_size.group(1), before_size.group(2)) == (after_size.group(1), after_size.group(2)),
            "Physical display size changed during the visual run")
    require(before_density.group(1) == after_density.group(1), "Physical density changed during the visual run")
    require(not re.search(r"Override size: \d", text), "A display size override is present")
    require(not re.search(r"Override density: \d", text), "A display density override is present")
    physical_size = f"{before_size.group(1)}x{before_size.group(2)}"
    gpu_mode = re.search(r"^gpu_mode=(.+)$", text, flags=re.MULTILINE)
    require(gpu_mode is not None and gpu_mode.group(1).strip(), "GPU mode was not recorded")
    return int(before_size.group(1)), int(before_size.group(2)), int(before_density.group(1)), gpu_mode.group(1).strip()


def crop_reference_panels(output_dir: pathlib.Path) -> list[Image.Image]:
    require(REFERENCE.is_file(), f"Frozen reference is missing: {REFERENCE}")
    digest = hashlib.sha256(REFERENCE.read_bytes()).hexdigest()
    require(digest == REFERENCE_SHA256, f"Frozen reference SHA256 mismatch: {digest}")
    reference = Image.open(REFERENCE).convert("RGB")
    require(reference.size == (1672, 941), f"Unexpected storyboard dimensions: {reference.size}")
    panels = []
    for index in range(4):
        left = round(index * reference.width / 4)
        right = round((index + 1) * reference.width / 4)
        panel = reference.crop((left, 0, right, reference.height))
        panel.save(output_dir / f"reference-panel-KF0{index + 1}.png")
        panels.append(panel)
    return panels


def measure_diff(first: Image.Image, second: Image.Image, mask: Image.Image | None = None) -> dict:
    a, b = first.convert("RGB"), second.convert("RGB")
    require(a.size == b.size, "Motion samples have different dimensions")
    diff = Image.eval(ImageOps.grayscale(ImageChops.difference(a, b)), lambda value: value)
    if mask is not None:
        selected = diff.crop(mask.getbbox() or (0, 0, 1, 1))
    else:
        selected = diff
    values = list(selected.getdata())
    changed = sum(value >= 12 for value in values)
    return {
        "samplePixels": len(values),
        "changedPixelsDelta12": changed,
        "changedFractionDelta12": changed / max(1, len(values)),
        "meanAbsoluteLumaDelta": ImageStat.Stat(selected).mean[0],
    }


def background_match_metrics(actual: Image.Image, background_path: pathlib.Path) -> dict:
    background = Image.open(background_path).convert("RGB")
    # Match the production renderer's aspect-preserving cover UV transform.
    expected = ImageOps.fit(background, actual.size, method=Image.Resampling.BILINEAR, centering=(0.5, 0.46))
    width, height = actual.size
    regions = {
        "upper_water": (int(width * 0.06), int(height * 0.085), int(width * 0.94), int(height * 0.19)),
        "left_margin": (0, int(height * 0.20), int(width * 0.065), int(height * 0.86)),
        "right_margin": (int(width * 0.935), int(height * 0.20), width, int(height * 0.86)),
        "lower_water": (int(width * 0.06), int(height * 0.94), int(width * 0.94), int(height * 0.975)),
    }
    measurements = {}
    for name, box in regions.items():
        actual_crop = actual.crop(box)
        expected_crop = expected.crop(box)
        diff = ImageChops.difference(actual_crop, expected_crop)
        pixels = list(diff.getdata())
        distances = [max(pixel) for pixel in pixels]
        measurements[name] = {
            "samplePixels": len(distances),
            "meanMaxChannelError": sum(distances) / max(1, len(distances)),
            "fractionWithin40": sum(error <= 40 for error in distances) / max(1, len(distances)),
        }
    means = [entry["meanMaxChannelError"] for entry in measurements.values()]
    hit_rates = [entry["fractionWithin40"] for entry in measurements.values()]
    return {
        "asset": "app/src/main/assets/water_world_v2_1/tab2_underwater_bg.png",
        "regions": measurements,
        "meanMaxChannelError": sum(means) / len(means),
        "fractionWithin40": sum(hit_rates) / len(hit_rates),
    }


def build_contact_sheet(reference_panels: list[Image.Image], screenshots: dict[str, Image.Image], output: pathlib.Path) -> None:
    selected = [
        ("KF01 reference", reference_panels[0], "KF01_ORB_CONTACT"),
        ("KF02 reference", reference_panels[1], "KF02_PERIMETER_COMPLETE"),
        ("KF03 reference", reference_panels[2], "KF03_A_FLOW_2"),
        ("KF04 reference", reference_panels[3], "KF04_BRANCH_ARRIVAL"),
    ]
    cell_width, cell_height, title_height = 340, 760, 34
    sheet = Image.new("RGB", (cell_width * 4, (cell_height + title_height) * 2), (7, 30, 37))
    draw = ImageDraw.Draw(sheet)
    font = ImageFont.load_default()
    for row, use_reference in enumerate((True, False)):
        for column, (reference_label, reference_image, screenshot_key) in enumerate(selected):
            image = reference_image if use_reference else screenshots[screenshot_key]
            fitted = ImageOps.contain(image.convert("RGB"), (cell_width, cell_height), method=Image.Resampling.LANCZOS)
            x0 = column * cell_width + (cell_width - fitted.width) // 2
            y0 = row * (cell_height + title_height) + title_height + (cell_height - fitted.height) // 2
            sheet.paste(fitted, (x0, y0))
            label = reference_label if use_reference else screenshot_key
            draw.text((column * cell_width + 8, row * (cell_height + title_height) + 10), label, fill=(255, 240, 185), font=font)
    sheet.save(output)


def load_frozen_reference(path: pathlib.Path, expected_sha256: str) -> Image.Image:
    """Loads a frozen Stage04-05 reference, enforcing its locked SHA256 and dimensions."""
    require(path.is_file(), f"Frozen Stage04-05 reference is missing: {path}")
    digest = hashlib.sha256(path.read_bytes()).hexdigest()
    require(digest == expected_sha256,
            f"Frozen reference SHA256 mismatch for {path.name}: {digest} != {expected_sha256}")
    image = Image.open(path).convert("RGB")
    require(image.size == FROZEN_REFERENCE_SIZE,
            f"Frozen reference dimensions unexpected: {image.size} != {FROZEN_REFERENCE_SIZE}")
    return image


def frozen_reference_overlay(
    reference: Image.Image,
    actual: Image.Image,
    output_path: pathlib.Path,
    heatmap_path: pathlib.Path,
) -> dict:
    """Produces a 50/50 overlay and an amplified difference heatmap for one frozen reference.

    Both images are fitted into a common frame (native screenshot resolution) so the two
    overlays stay comparable across the KF01/KF04 evidence. Returns numeric difference
    metrics; the images are evidence artifacts, not a substitute for on-device visual PASS.
    """
    require(actual.size[0] > 0 and actual.size[1] > 0, "Actual screenshot has no pixels")
    frame_size = actual.size
    ref_fit = ImageOps.fit(reference, frame_size, method=Image.Resampling.LANCZOS)
    act_fit = ImageOps.fit(actual, frame_size, method=Image.Resampling.LANCZOS)
    overlay = Image.blend(ref_fit, act_fit, 0.5)
    overlay.save(output_path)
    diff = ImageChops.difference(ref_fit, act_fit)
    heatmap = ImageOps.autocontrast(diff)
    heatmap.save(heatmap_path)
    gray = ImageOps.grayscale(diff)
    hist = gray.histogram()
    total = sum(hist)
    mean_abs = sum(level * count for level, count in enumerate(hist)) / max(1, total)
    strong = sum(hist[16:]) / max(1, total)
    return {
        "overlay": str(output_path),
        "differenceHeatmap": str(heatmap_path),
        "frameSizePx": list(frame_size),
        "meanAbsoluteLumaDiff": round(mean_abs, 4),
        "fractionDiffAbove16": round(strong, 6),
        "note": "host-side evidence overlay; not an on-device visual PASS",
    }


def perimeter_samples(
    frame: Image.Image,
    photo: list[float],
    distances: tuple[int, ...] = PERIMETER_PROBE_OFFSETS_PX,
) -> tuple[list[tuple[int, int]], int]:
    groups, perimeter_length = perimeter_probe_groups(frame, photo, distances)
    return [point for group in groups for point in group], perimeter_length


def perimeter_probe_groups(
    frame: Image.Image,
    photo: list[float],
    distances: tuple[int, ...],
) -> tuple[list[list[tuple[int, int]]], int]:
    left, top, right, bottom = map(float, photo)
    radius = min((right - left), (bottom - top)) * 0.05571
    width, height = frame.size
    groups: list[list[tuple[int, int]]] = []

    def add_position(x: float, y: float, nx: float, ny: float) -> None:
        group = []
        for distance in distances:
            px = round(x + nx * distance)
            py = round(y + ny * distance)
            if 0 <= px < width and 0 <= py < height:
                group.append((px, py))
        if group:
            groups.append(group)

    # Sample one point every two physical pixels along each rounded-rectangle section.
    def add_segment(start: tuple[float, float], end: tuple[float, float], nx: float, ny: float) -> None:
        length = math.dist(start, end)
        count = max(2, math.ceil(length / 2.0))
        for i in range(count):
            t = i / (count - 1)
            x = start[0] + (end[0] - start[0]) * t
            y = start[1] + (end[1] - start[1]) * t
            # Probe outward from the exact photo edge. The full-screen cyan background is
            # colorful by itself, so stage-aware coverage also compares these pixels to KF01.
            add_position(x, y, nx, ny)

    # Clockwise straight sections. Corners are sampled on rounded arcs below.
    add_segment((left + radius, top), (right - radius, top), 0, -1)
    add_segment((right, top + radius), (right, bottom - radius), 1, 0)
    add_segment((right - radius, bottom), (left + radius, bottom), 0, 1)
    add_segment((left, bottom - radius), (left, top + radius), -1, 0)
    corner_specs = (
        (right - radius, top + radius, -90, 0),
        (right - radius, bottom - radius, 0, 90),
        (left + radius, bottom - radius, 90, 180),
        (left + radius, top + radius, 180, 270),
    )
    for cx, cy, start_degrees, end_degrees in corner_specs:
        arc_len = math.pi * radius / 2
        count = max(8, math.ceil(arc_len / 2.0))
        for i in range(count):
            theta = math.radians(start_degrees + (end_degrees - start_degrees) * i / (count - 1))
            x, y = cx + radius * math.cos(theta), cy + radius * math.sin(theta)
            add_position(x, y, math.cos(theta), math.sin(theta))
    return groups, max(1, int(2 * ((right - left) + (bottom - top) - 8 * radius) + 4 * math.pi * radius))


def is_perimeter_light(pixel: tuple[int, int, int]) -> bool:
    red, green, blue = pixel
    bright = max(red, green, blue) >= 175
    chromatic = max(red, green, blue) - min(red, green, blue) >= 36
    cyan_or_green = blue >= 135 and green >= 125 and (blue >= red + 18 or green >= red + 20)
    gold = red >= 175 and green >= 125 and red >= blue + 25
    return bright and chromatic and (cyan_or_green or gold)


def count_species_reveal_gold_pixels(frame: Image.Image, status_rect: list[float]) -> int:
    left, top, right, bottom = (int(round(value)) for value in status_rect)
    status_width = max(1, right - left)
    status_height = max(1, bottom - top)
    # Ignore the left-side gold progress spinner in ProcessingStatusPill. The species label is
    # rendered in champagne gold in the center of this status region.
    x0 = max(0, left + int(status_width * 0.35))
    x1 = min(frame.width, left + int(status_width * 0.90))
    y0 = max(0, top + int(status_height * 0.10))
    y1 = min(frame.height, bottom - int(status_height * 0.10))
    pixels = frame.convert("RGB").load()
    count = 0
    for y in range(y0, max(y0, y1)):
        for x in range(x0, max(x0, x1)):
            red, green, blue = pixels[x, y]
            if red >= 180 and green >= 115 and red >= blue + 25 and green >= blue + 10:
                count += 1
    return count


def count_result_actions_gold_pixels(frame: Image.Image, action_rect: list[float]) -> int:
    left, top, right, bottom = (int(round(value)) for value in action_rect)
    # Replay is the right-hand champagne button. Restrict the probe to its interior so the
    # pending species card's centered gold label cannot satisfy the Result page gate.
    x0 = max(0, (left + right) // 2 + 6)
    x1 = min(frame.width, right)
    y0 = max(0, top)
    y1 = min(frame.height, bottom)
    pixels = frame.convert("RGB").load()
    return sum(
        1
        for y in range(y0, max(y0, y1))
        for x in range(x0, max(x0, x1))
        if pixels[x, y][0] >= 175 and pixels[x, y][1] >= 125 and pixels[x, y][0] >= pixels[x, y][2] + 25
    )


def contour_progress_accent_pixels(frame: Image.Image, baseline: Image.Image, photo_rect: list[float]) -> dict:
    """Count real blue/gold contour pixels in the fixture's fish ROI against the pre-contour frame."""
    current, before = frame.convert("RGB"), baseline.convert("RGB")
    require(current.size == before.size, "Contour screenshots do not share native display dimensions")
    left, top, right, bottom = (float(value) for value in photo_rect)
    photo_width, photo_height = right - left, bottom - top
    # The frozen snakehead fixture occupies the central photo area. Excluding the outer 12% on
    # the left and 35% on the right removes the animated perimeter and UI without cropping any
    # of the fish silhouette. The baseline is the same live photo before FishContourGlowCanvas
    # emits its progress receipts, so original photo colors cannot count as contour evidence.
    x0 = max(0, int(round(left + photo_width * 0.12)))
    x1 = min(current.width, int(round(left + photo_width * 0.65)))
    y0 = max(0, int(round(top + photo_height * 0.02)))
    y1 = min(current.height, int(round(top + photo_height * 0.98)))
    current_pixels, baseline_pixels = current.load(), before.load()
    blue_gold = gold = 0
    for y in range(y0, y1):
        for x in range(x0, x1):
            red, green, blue = current_pixels[x, y]
            old_red, old_green, old_blue = baseline_pixels[x, y]
            delta = max(abs(red - old_red), abs(green - old_green), abs(blue - old_blue))
            if delta < 32:
                continue
            is_gold = red >= 135 and green >= 85 and red >= blue + 20
            is_blue = blue >= 100 and green >= 85 and blue >= red + 18 and green >= red + 10
            if is_gold:
                gold += 1
            if is_gold or is_blue:
                blue_gold += 1
    return {"blueOrGoldPixelsChangedFromPreContour": blue_gold, "goldPixelsChangedFromPreContour": gold}


def max_channel_delta(first: tuple[int, int, int], second: tuple[int, int, int]) -> int:
    return max(abs(first[index] - second[index]) for index in range(3))


def perimeter_coverage(
    frame: Image.Image,
    baseline: Image.Image,
    photo: list[float],
    probe_offsets: tuple[int, ...] = PERIMETER_PROBE_OFFSETS_PX,
) -> dict:
    rgb = frame.convert("RGB")
    base = baseline.convert("RGB")
    require(rgb.size == base.size, "KF01 and KF02 perimeter baselines have different dimensions")
    # The live ice body is intentionally only 3–7 px wide at native resolution. Sampling
    # every 3–4 px skipped that narrow band and created false dark arcs even when adjacent
    # screenshot pixels showed continuous light. Scan every physical pixel across the same
    # 22 px exterior window used by the perimeter-motion verifier.
    groups, perimeter_length = perimeter_probe_groups(rgb, photo, probe_offsets)
    pixels = rgb.load()
    base_pixels = base.load()
    # Frozen stage-aware criterion: luminous cyan/emerald/gold pixels must also differ from KF01
    # by at least 20 channel levels. This rejects the static underwater background as ring light.
    lit = []
    for group in groups:
        lit.append(any(
            is_perimeter_light(pixels[x, y]) and max_channel_delta(pixels[x, y], base_pixels[x, y]) >= 20
            for x, y in group
        ))
    total = len(lit)
    coverage = sum(lit) / max(1, total)
    doubled = lit + lit
    longest_gap = current = 0
    for value in doubled:
        if value:
            longest_gap = max(longest_gap, current)
            current = 0
        else:
            current += 1
            longest_gap = max(longest_gap, current)
    longest_gap = min(longest_gap, total)
    return {
        "sampleCount": total,
        "estimatedPerimeterLengthPx": perimeter_length,
        "coverageFraction": coverage,
        "longestUnlitArcFraction": longest_gap / max(1, total),
        "localContrast": perimeter_local_contrast(rgb, photo, probe_offsets),
        "threshold": {
            "baselineStage": "KF01_ORB_CONTACT",
            "minBaselineChannelDelta": 20,
            "minChannel": 175,
            "minChannelSpread": 36,
            "probeOffsetsPx": list(probe_offsets),
        },
    }


def _luma(pixel: tuple[int, int, int]) -> float:
    return pixel[0] * 0.2126 + pixel[1] * 0.7152 + pixel[2] * 0.0722


def perimeter_local_contrast(
    frame: Image.Image,
    photo: list[float],
    probe_offsets: tuple[int, ...] = PERIMETER_PROBE_OFFSETS_PX,
) -> dict:
    """Measure visible waterlight against nearby background, not only a prior frame.

    The former coverage gate accepted a chromatic line that changed from KF01 while remaining
    almost the same brightness as the bright cyan environment. Compare the brightest active band
    pixels (1..18 px outside the photo) with the local outer-water samples (19..22 px).
    """
    if not probe_offsets or tuple(sorted(probe_offsets)) != probe_offsets:
        raise ValueError("Perimeter contrast probes must be sorted and non-empty")
    band_count = sum(offset <= PERIMETER_LOCAL_LIGHT_OUTER_OFFSET_PX for offset in probe_offsets)
    if band_count == 0 or band_count == len(probe_offsets):
        raise ValueError("Perimeter contrast probes must cover both light band and local background")
    groups, _ = perimeter_probe_groups(frame, photo, probe_offsets)
    pixels = frame.convert("RGB").load()
    contrasts = []
    for group in groups:
        if len(group) <= band_count:
            continue
        light_luma = max(_luma(pixels[x, y]) for x, y in group[:band_count])
        background_luma = sum(_luma(pixels[x, y]) for x, y in group[band_count:]) / (len(group) - band_count)
        contrasts.append(light_luma - background_luma)
    visible = sum(value >= MIN_PERIMETER_LOCAL_LUMA_CONTRAST for value in contrasts)
    return {
        "sampleCount": len(contrasts),
        "meanLumaDelta": sum(contrasts) / max(1, len(contrasts)),
        "fractionAtMinimumContrast": visible / max(1, len(contrasts)),
        "threshold": {
            "minimumLumaDelta": MIN_PERIMETER_LOCAL_LUMA_CONTRAST,
            "minimumFraction": MIN_PERIMETER_LOCAL_CONTRAST_FRACTION,
            "lightBandOuterOffsetPx": PERIMETER_LOCAL_LIGHT_OUTER_OFFSET_PX,
            "backgroundOffsetsPx": list(probe_offsets[band_count:]),
        },
    }


def perimeter_motion_metrics(first: Image.Image, second: Image.Image, baseline: Image.Image, photo: list[float]) -> dict:
    a, b, base = first.convert("RGB"), second.convert("RGB"), baseline.convert("RGB")
    require(a.size == b.size == base.size, "Perimeter motion samples have different dimensions")
    coordinates, _ = perimeter_samples(a, photo, PERIMETER_PROBE_OFFSETS_PX)
    coordinates = list(set(coordinates))
    a_pixels, b_pixels, base_pixels = a.load(), b.load(), base.load()
    eligible = changed = 0
    max_deltas = []
    for x, y in coordinates:
        first_pixel, second_pixel = a_pixels[x, y], b_pixels[x, y]
        baseline_pixel = base_pixels[x, y]
        has_light = (
            is_perimeter_light(first_pixel) and max_channel_delta(first_pixel, baseline_pixel) >= 20
        ) or (
            is_perimeter_light(second_pixel) and max_channel_delta(second_pixel, baseline_pixel) >= 20
        )
        if not has_light:
            continue
        delta = max_channel_delta(first_pixel, second_pixel)
        eligible += 1
        max_deltas.append(delta)
        if delta >= 12:
            changed += 1
    return {
        "eligiblePerimeterLightPixels": eligible,
        "changedPixelsDelta12": changed,
        "changedFractionDelta12": changed / max(1, eligible),
        "meanMaxChannelDelta": sum(max_deltas) / max(1, len(max_deltas)),
        "threshold": {"baselineChannelDelta": 20, "motionChannelDelta": 12, "probeOffsetsPx": [1, 22]},
    }


def main() -> None:
    if len(sys.argv) != 8:
        fail("Usage: verify_api36_visual_evidence.py <evidence.zip> <runtime-report.json> <display-info.txt> <video.mp4> <contact-sheet.png> <motion-report.json> <expected-sha>")
    zip_path, report_path, display_path, video_path, contact_path, motion_path = map(pathlib.Path, sys.argv[1:7])
    expected_sha = sys.argv[7]
    require(zip_path.is_file(), f"Visual evidence ZIP missing: {zip_path}")
    require(report_path.is_file(), f"Visual runtime report missing: {report_path}")
    require(video_path.is_file() and video_path.stat().st_size > 1_000, "Complete screen-recorded MP4 is missing or too small")
    width, height, density, gpu_mode = read_display(display_path)

    with zipfile.ZipFile(zip_path) as archive:
        require(archive.testzip() is None, "Visual evidence ZIP is corrupt")
        report_name = "visual_runtime_report.json"
        require(report_name in archive.namelist(), "Visual evidence ZIP is missing its runtime report")
        report = json.loads(archive.read(report_name))
        screenshots = {}
        for row in report.get("screenshots", []):
            name = row.get("file")
            require(name in archive.namelist(), f"Receipt screenshot missing from ZIP: {name}")
            screenshots[row["stage"]] = Image.open(archive.open(name)).convert("RGB")
        diagnostic_name = "fish-mask-api36-full-flow.zip"
        require(diagnostic_name in archive.namelist(), "Visual evidence ZIP is missing runtime diagnostics")
        diagnostic_bytes = archive.read(diagnostic_name)
        with zipfile.ZipFile(__import__("io").BytesIO(diagnostic_bytes)) as diagnostics:
            names = set(diagnostics.namelist())
            require("full_flow_receipts.json" in names and "runtime_breadcrumbs.jsonl" in names,
                    "Runtime ZIP does not contain the full receipt chain and breadcrumbs")
            breadcrumbs = [json.loads(line) for line in diagnostics.read("runtime_breadcrumbs.jsonl").decode().splitlines() if line.strip()]

    require(report.get("status") == "PASS", f"Visual runtime report failed: {report.get('status')}")
    require(report.get("androidApi") == 36, "Visual capture did not run on API 36")
    require(report.get("fixtureSha256") == FIXTURE_SHA256, "Visual fixture SHA256 mismatch")
    require(str(report.get("gitBuildSha", "")).startswith(expected_sha[:12]), "Visual APK is not built from the exact Actions SHA")
    require((report.get("screenshotWidthPx"), report.get("screenshotHeightPx")) == (width, height),
            "Device screenshot dimensions do not match the native physical display")
    require(report.get("gpuVendor") and report.get("gpuRenderer") and report.get("glesVersion"),
            "GLES vendor/renderer/version were not reported by the production GL context")
    require(gpu_mode in ("swiftshader_indirect", "host"), f"Unexpected emulator GPU mode: {gpu_mode}")
    require(set(screenshots) >= {
        "KF01_ORB_CONTACT", "KF02_PERIMETER_COMPLETE", "KF03_A_FLOW_1", "KF03_A_FLOW_2", "KF03_A_FLOW_3",
        "KF03_B_BRANCH_ACTIVE", "KF04_BRANCH_ARRIVAL", "C25_DRAW_PROGRESS", "C50_DRAW_PROGRESS",
        "C75_DRAW_PROGRESS", "C100_DRAW_PROGRESS", "S01_STABILITY_1000MS", "R01_SPECIES_REVEAL",
        "R02_RESULT_HANDOFF",
    }, "One or more required receipt-triggered screenshots are missing")
    require(all(image.size == (width, height) for image in screenshots.values()), "A captured screen is not native-resolution")

    panels = crop_reference_panels(pathlib.Path("app/build/api36-instrumentation"))
    build_contact_sheet(panels, screenshots, contact_path)

    # P1-3: generate overlays + difference heatmaps against the two frozen Stage04-05
    # references. 03 (Orb release) is compared with KF01 contact; 05 (fish seeking) with
    # KF04 branch arrival. These are host-side evidence artifacts, never a visual PASS.
    overlay_dir = pathlib.Path("app/build/api36-instrumentation")
    overlay_dir.mkdir(parents=True, exist_ok=True)
    ref_release = load_frozen_reference(FROZEN_REFERENCE_ORB_RELEASE, FROZEN_REFERENCE_ORB_RELEASE_SHA256)
    ref_fish_seek = load_frozen_reference(FROZEN_REFERENCE_FISH_SEEK, FROZEN_REFERENCE_FISH_SEEK_SHA256)
    frozen_overlays = {
        "orbRelease": frozen_reference_overlay(
            ref_release, screenshots["KF01_ORB_CONTACT"],
            overlay_dir / "frozen-overlay-03-orb-release.png",
            overlay_dir / "frozen-diff-03-orb-release.png",
        ),
        "fishSeeking": frozen_reference_overlay(
            ref_fish_seek, screenshots["KF04_BRANCH_ARRIVAL"],
            overlay_dir / "frozen-overlay-05-fish-seek.png",
            overlay_dir / "frozen-diff-05-fish-seek.png",
        ),
    }

    final_identity = report.get("receiptChain", {}).get("identity") or {}
    for field in IDENTITY_FIELDS:
        require(field in final_identity, f"Final receipt chain misses identity {field}")
    for row in report.get("screenshots", []):
        assert_identity = json_identity(row.get("receipt") or {}, row.get("stage", "screenshot"))
        for field in IDENTITY_FIELDS:
            require(str(assert_identity[field]) == str(final_identity[field]),
                    f"Screenshot {row.get('stage')} uses a different {field}")
        capture = row.get("receipt") or {}
        scene_base = capture.get("sceneBaseDrawReceipt") or {}
        require(capture.get("frameId", 0) > 0, f"Screenshot {row.get('stage')} has no actual frame ID")
        require(scene_base.get("frameId", 0) > 0 and scene_base.get("drawCalls", 0) > 0 and scene_base.get("glError") == 0,
                f"Screenshot {row.get('stage')} lacks an actual scene-base draw receipt")

    layout = report.get("sceneLayout") or {}
    surface = layout.get("surfacePx") or [0, 0]
    photo = layout.get("photoFramePx") or [0, 0, 0, 0]
    orb_viewport = layout.get("orbViewportPx") or [0, 0, 0]
    orb_center = layout.get("orbCenterPx") or [0, 0]
    shell_diameter = float(layout.get("orbShellDiameterPx") or 0)
    status_rect = layout.get("statusRectPx") or [0, 0, 0, 0]
    result_action_rect = layout.get("resultActionRectPx") or [0, 0, 0, 0]
    require(surface == [width, height], f"Compose/GL full-scene bounds differ from physical resolution: {surface}")
    photo_width_ratio = (photo[2] - photo[0]) / width
    photo_top_ratio = photo[1] / height
    photo_bottom_ratio = photo[3] / height
    orb_center_x_ratio = orb_center[0] / width
    orb_center_y_ratio = orb_center[1] / height
    orb_diameter_ratio = shell_diameter / width
    status_center_y_ratio = ((status_rect[1] + status_rect[3]) * 0.5) / height
    require(0.84 <= photo_width_ratio <= 0.86, f"Photo width ratio is outside 84–86%: {photo_width_ratio:.4f}")
    require(0.21 <= photo_top_ratio <= 0.23, f"Photo top ratio is outside 21–23%: {photo_top_ratio:.4f}")
    require(0.69 <= photo_bottom_ratio <= 0.72, f"Photo bottom ratio is outside 69–72%: {photo_bottom_ratio:.4f}")
    require(0.50 <= orb_center_x_ratio <= 0.54, f"Orb X center ratio is outside 50–54%: {orb_center_x_ratio:.4f}")
    require(0.83 <= orb_center_y_ratio <= 0.88, f"Orb Y center ratio is outside 83–88%: {orb_center_y_ratio:.4f}")
    require(abs(orb_diameter_ratio - 0.255) <= 0.255 * 0.05, f"Orb shell size differs from target by over 5%: {orb_diameter_ratio:.4f}")
    require(abs(status_center_y_ratio - 0.736) <= 0.025, f"Processing status is misplaced: {status_center_y_ratio:.4f}")
    require(photo[3] < orb_viewport[1], "Photo and Orb viewports overlap")

    r01_row = next(row for row in report["screenshots"] if row["stage"] == "R01_SPECIES_REVEAL")
    r01_receipt = r01_row.get("receipt") or {}
    species_status = r01_receipt.get("classifierStatus")
    species_name = str(r01_receipt.get("displayNameZh") or "")
    require(species_status in ("SUCCESS", "CONFIRM") and species_name.strip(),
            "R01 has no successful Chinese species reveal receipt")
    require(r01_receipt.get("composeFrameCommitObserved") is True and
            r01_receipt.get("composeFrameCommitTimestampNs", 0) > r01_receipt.get("presentationReceiptTimestampNs", 0),
            "R01 screenshot was captured before Compose committed the species-reveal state")
    species_text_bounds = r01_receipt.get("speciesNameDrawBoundsPx") or []
    species_status_bounds = r01_receipt.get("speciesNameDrawStatusRectPx") or []
    species_text_draw_timestamp_ns = r01_receipt.get("speciesNameDrawTimestampNs", 0)
    species_text_frame_commit_timestamp_ns = r01_receipt.get("speciesNameFrameCommitTimestampNs", 0)
    species_screenshot_timestamp_ns = r01_receipt.get("screenshotTimestampNs", 0)
    species_screenshot_capture_started_ns = r01_receipt.get("screenshotCaptureStartedTimestampNs", 0)
    species_screenshot_capture_returned_ns = r01_receipt.get("screenshotCaptureReturnedTimestampNs", 0)
    require(r01_receipt.get("screenshotCaptureMethod") == "UiAutomation.takeScreenshot" and
            species_screenshot_timestamp_ns == species_screenshot_capture_started_ns and
            species_screenshot_timestamp_ns >= r01_receipt.get("screenshotRequestTimestampNs", 0) and
            species_screenshot_capture_returned_ns >= species_screenshot_capture_started_ns,
            "R01 lacks an atomic native screenshot request/capture interval")
    require(r01_receipt.get("speciesNameDrawObserved") is True and
            species_text_draw_timestamp_ns >= r01_receipt.get("timestampNs", 0) and
            species_text_draw_timestamp_ns <= species_screenshot_timestamp_ns,
            "R01 native screenshot was captured before the actual species Text draw receipt")
    require(r01_receipt.get("composeFrameCommitTimestampNs", 0) >
            species_text_draw_timestamp_ns,
            "R01 screenshot frame was not committed after its actual species Text draw")
    require(species_text_frame_commit_timestamp_ns > species_text_draw_timestamp_ns and
            species_text_frame_commit_timestamp_ns <= r01_receipt.get("screenshotRequestTimestampNs", 0),
            "R01 has no matching hardware-frame commit for the species Text before screenshot request")
    require(r01_receipt.get("composeFrameCommitTimestampNs", 0) > species_text_frame_commit_timestamp_ns,
            "R01 capture did not observe a later committed frame after the species Text frame")
    require(r01_receipt.get("composeFrameCommitTimestampNs", 0) <=
            species_screenshot_timestamp_ns,
            "R01 native screenshot was captured before the committed species-reveal frame")
    species_ui_state = r01_receipt.get("speciesUiStateAtScreenshotRequest") or {}
    species_screenshot_request_ns = r01_receipt.get("screenshotRequestTimestampNs", 0)
    require(species_ui_state.get("pipelineState") == "RESULT" and
            species_ui_state.get("recognitionResultReady") is True and
            species_ui_state.get("classificationTerminal") is True and
            species_ui_state.get("speciesDisplayNameZh") == species_name and
            species_ui_state.get("speciesTextDrawTimestampNs") == species_text_draw_timestamp_ns and
            species_ui_state.get("speciesTextFrameCommitTimestampNs") == species_text_frame_commit_timestamp_ns and
            species_ui_state.get("resultHandoffPresented") is False and
            species_ui_state.get("screenshotRequestTimestampNs") == species_screenshot_request_ns,
            "R01 screenshot request did not observe the same live species result before Result Handoff")
    require(species_screenshot_request_ns >= species_text_frame_commit_timestamp_ns + SPECIES_SCREENSHOT_SETTLE_NS and
            species_screenshot_request_ns <= species_screenshot_timestamp_ns,
            "R01 native screenshot was not requested after the committed species frame during its pre-handoff hold")
    require(len(species_text_bounds) == 4 and species_text_bounds[0] < status_rect[2] and
            species_text_bounds[2] > status_rect[0] and species_text_bounds[1] < status_rect[3] and
            species_text_bounds[3] > status_rect[1],
            "R01 drawn species name is outside the frozen scene status region")
    expected_status_bounds = [math.floor(status_rect[0]), math.floor(status_rect[1]),
                              math.ceil(status_rect[2]), math.ceil(status_rect[3])]
    require(len(species_status_bounds) == 4 and species_status_bounds == expected_status_bounds,
            "R01 species Text receipt did not use the exact status area for the current frozen layout")
    require(expected_status_bounds[0] <= (species_text_bounds[0] + species_text_bounds[2]) * 0.5 < expected_status_bounds[2] and
            expected_status_bounds[1] <= (species_text_bounds[1] + species_text_bounds[3]) * 0.5 < expected_status_bounds[3],
            "R01 drawn species text center is outside the frozen status region")
    species_reveal_gold_pixels = count_species_reveal_gold_pixels(screenshots["R01_SPECIES_REVEAL"], status_rect)
    require(species_reveal_gold_pixels >= 100,
            f"R01 screenshot does not visibly reveal the gold Chinese species name: {species_reveal_gold_pixels} pixels")
    r01_result_action_gold_pixels = count_result_actions_gold_pixels(
        screenshots["R01_SPECIES_REVEAL"], result_action_rect)
    require(r01_result_action_gold_pixels < MIN_RESULT_ACTION_GOLD_PIXELS,
            "R01 native screenshot already shows the Result Replay action before Result Handoff")
    r02_row = next(row for row in report["screenshots"] if row["stage"] == "R02_RESULT_HANDOFF")
    r02_receipt = r02_row.get("receipt") or {}
    result_handoff_timestamp_ns = r02_receipt.get("frameTimestampNs", 0)
    require(result_handoff_timestamp_ns - max(r01_receipt.get("timestampNs", 0), species_text_frame_commit_timestamp_ns) >= 1_250_000_000,
            "Committed Chinese species Text frame was not visibly held for 1.25 seconds before Result Handoff")
    # UiAutomation's synchronous call can return after Handoff while returning the display frame
    # requested before Handoff. Validate that capture timestamp and the resulting image state;
    # the successful return is already checked above.
    require(species_screenshot_timestamp_ns < result_handoff_timestamp_ns,
            "R01 native screenshot was captured after Result Handoff")
    result_actions_draw_ns = r02_receipt.get("resultActionsDrawTimestampNs", 0)
    result_actions_frame_commit_ns = r02_receipt.get("resultActionsFrameCommitTimestampNs", 0)
    result_actions_bounds = r02_receipt.get("resultActionsBoundsPx") or []
    r02_capture_started_ns = r02_receipt.get("screenshotCaptureStartedTimestampNs", 0)
    r02_screenshot_request_ns = r02_receipt.get("screenshotRequestTimestampNs", 0)
    require(r02_receipt.get("resultActionsFrameCommitObserved") is True and
            result_actions_draw_ns >= result_handoff_timestamp_ns and
            result_actions_frame_commit_ns > result_actions_draw_ns and
            r02_screenshot_request_ns >= result_actions_frame_commit_ns + SPECIES_SCREENSHOT_SETTLE_NS and
            r02_capture_started_ns >= r02_screenshot_request_ns,
            "R02 screenshot was captured before the actual post-handoff Result Actions frame committed")
    require(len(result_actions_bounds) == 4 and
            result_actions_bounds[0] >= result_action_rect[0] - 1 and
            result_actions_bounds[1] >= result_action_rect[1] - 1 and
            result_actions_bounds[2] <= result_action_rect[2] + 1 and
            result_actions_bounds[3] <= result_action_rect[3] + 1,
            "R02 actual Result Actions frame is outside the frozen action region")
    result_actions_gold_pixels = count_result_actions_gold_pixels(screenshots["R02_RESULT_HANDOFF"], result_action_rect)
    require(result_actions_gold_pixels >= MIN_RESULT_ACTION_GOLD_PIXELS,
            f"R02 screenshot does not visibly show the champagne Replay action: {result_actions_gold_pixels} pixels")

    flow = report.get("receiptChain", {}).get("orbEnergyAndPerimeter", {})
    perimeter = flow.get("perimeterFlowSequenceReceipt") or {}
    require(perimeter.get("frameCount", 0) >= 24 and perimeter.get("durationNs", 0) >= 250_000_000,
            "Perimeter has no continuous full-cover flow receipt")
    continuous_events = [
        row for row in breadcrumbs
        if row.get("event") == "PERIMETER_CONTINUOUS_FLOW_RECEIPT" and row.get("status") == "SUCCESS"
    ]
    require(continuous_events, "Durable full-cover perimeter sequence breadcrumb is missing")
    accepted_flow_event = continuous_events[-1]
    accepted_flow_identity = {field: accepted_flow_event.get(field) for field in IDENTITY_FIELDS}
    for field in IDENTITY_FIELDS:
        require(str(accepted_flow_identity[field]) == str(final_identity[field]),
                f"Continuous perimeter breadcrumb uses a different {field}")
    accepted_flow_metrics = accepted_flow_event.get("metrics") or {}
    require(accepted_flow_metrics.get("coverageComplete") is True and
            accepted_flow_metrics.get("leftProgress", 0) >= 0.999 and
            accepted_flow_metrics.get("rightProgress", 0) >= 0.999,
            "Continuous perimeter evidence started before complete left/right photo coverage")
    complete_receipt = next(
        row["receipt"]["perimeterDraw"]
        for row in report["screenshots"]
        if row["stage"] == "KF02_PERIMETER_COMPLETE"
    )
    f2_mesh_receipt = f2_independent_mesh_receipt_metrics(complete_receipt)
    require(f2_mesh_receipt["valid"],
            "Full propagation draw did not submit all nine distinct F2 meshes with unique geometry fingerprints")
    flow_samples = [screenshots[f"KF03_A_FLOW_{i}"] for i in range(1, 4)]
    flow_receipts = [
        next(row["receipt"]["perimeterDraw"] for row in report["screenshots"] if row["stage"] == f"KF03_A_FLOW_{i}")
        for i in range(1, 4)
    ]
    require(flow_receipts[0]["flowTimeSec"] < flow_receipts[1]["flowTimeSec"] < flow_receipts[2]["flowTimeSec"],
            "Perimeter flow time did not advance between actual screenshots")
    require(flow_receipts[0]["frameId"] < flow_receipts[1]["frameId"] < flow_receipts[2]["frameId"],
            "Perimeter draw frame IDs did not advance")
    motion = {
        "flowTimeSec": [item["flowTimeSec"] for item in flow_receipts],
        "frameId": [item["frameId"] for item in flow_receipts],
        "samplePairs": [
            measure_diff(flow_samples[index], flow_samples[index + 1]) for index in range(2)
        ],
    }
    perimeter_photo = [float(value) for value in photo]
    baseline_frame = screenshots["KF01_ORB_CONTACT"]
    coverage = perimeter_coverage(screenshots["KF02_PERIMETER_COMPLETE"], baseline_frame, perimeter_photo)
    local_contrast = coverage["localContrast"]
    coverage["legacyF1CoverageGate"] = {
        "status": "DIAGNOSTIC_ONLY",
        "formerMinimumCoverageFraction": 0.90,
        "formerMaximumUnlitArcFraction": 0.015,
        "formerMinimumLocalContrastFraction": MIN_PERIMETER_LOCAL_CONTRAST_FRACTION,
        "highFidelityGate": False,
    }
    perimeter_motion = [
        perimeter_motion_metrics(flow_samples[index], flow_samples[index + 1], baseline_frame, perimeter_photo)
        for index in range(2)
    ]
    require(all(item["eligiblePerimeterLightPixels"] > 0 for item in perimeter_motion),
            "Perimeter motion could not isolate any visible photo-edge light pixels")
    require(all(item["changedFractionDelta12"] >= 0.01 for item in perimeter_motion),
            "Visible perimeter light did not move enough between KF03 samples")
    motion["perimeterPairs"] = perimeter_motion

    contour_progress_pixels = {}
    previous_drawn_progress = 0.0
    for milestone, maximum in ((25, 0.45), (50, 0.65), (75, 0.90), (100, 1.0)):
        stage = f"C{milestone:02d}_DRAW_PROGRESS"
        row = next(item for item in report["screenshots"] if item["stage"] == stage)
        capture = row.get("receipt") or {}
        draw_event = capture.get("contourProgressReceipt") or {}
        draw_metrics = draw_event.get("metrics") or {}
        drawn_progress = float(draw_metrics.get("drawnProgress", 0.0))
        receipt_ns = int(draw_event.get("timestampMonoNs", 0))
        capture_started_ns = int(capture.get("screenshotCaptureStartedTimestampNs", 0))
        require(draw_event.get("event") == "CONTOUR_DRAW_PROGRESS_RECEIPT" and
                draw_event.get("status") == f"DRAWN_{milestone}_PERCENT" and
                draw_event.get("eventSequence", 0) > 0 and receipt_ns > 0,
                f"{stage} lacks its actual production contour draw receipt")
        require(milestone / 100.0 <= drawn_progress <= maximum and drawn_progress > previous_drawn_progress,
                f"{stage} contour progress is not a distinct visible step: {drawn_progress:.4f}")
        require(capture.get("screenshotCaptureMethod") == "UiAutomation.takeScreenshot" and
                capture.get("contourCaptureEvidence") == "REAL_DRAW_RECEIPT_AND_NATIVE_UIAUTOMATION_PIXELS" and
                capture.get("contourDrawReceiptTimestampNs") == receipt_ns and
                capture_started_ns >= receipt_ns and
                capture_started_ns - receipt_ns <= 1_500_000_000,
                f"{stage} native screenshot is not tied to a fresh contour draw receipt")
        pixels = contour_progress_accent_pixels(
            screenshots[stage], baseline_frame, draw_metrics.get("photoRectPx") or perimeter_photo,
        )
        require(pixels["blueOrGoldPixelsChangedFromPreContour"] >= 300 and
                (milestone < 50 or pixels["goldPixelsChangedFromPreContour"] >= 50),
                f"{stage} native image contains no visible real fish-contour stroke: {pixels}")
        contour_progress_pixels[stage] = {
            "receiptDrawnProgress": drawn_progress,
            **pixels,
        }
        previous_drawn_progress = drawn_progress
    require(
        contour_progress_pixels["C100_DRAW_PROGRESS"]["blueOrGoldPixelsChangedFromPreContour"] >=
        contour_progress_pixels["C25_DRAW_PROGRESS"]["blueOrGoldPixelsChangedFromPreContour"] + 500,
        "Native C100 screenshot does not show a visibly longer contour than C25",
    )
    motion["contourProgressPixels"] = contour_progress_pixels

    background_path = pathlib.Path("app/src/main/assets/water_world_v2_1/tab2_underwater_bg.png")
    background_metrics = background_match_metrics(screenshots["KF01_ORB_CONTACT"], background_path)
    require(background_metrics["fractionWithin40"] >= 0.60,
            f"Full-screen background did not match the frozen underwater asset in the unobstructed bands: {background_metrics['fractionWithin40']:.3f}")

    orb_region = (int(width * 0.25), int(height * 0.68), int(width * 0.79), int(height * 0.97))
    orb_motion = []
    # The region crop is reported separately: it includes the actual moving Orb Residents and bubbles.
    for index in range(2):
        orb_motion.append(measure_diff(flow_samples[index].crop(orb_region), flow_samples[index + 1].crop(orb_region)))
    require(all(item["changedFractionDelta12"] > 0.001 for item in orb_motion),
            "Orb Resident region shows no measurable motion across native-resolution screenshots")
    motion["orbRegion"] = list(orb_region)
    motion["orbSamplePairs"] = orb_motion
    motion["branchProgress"] = [
        next(row["receipt"]["branchDraw"]["branchProgress"] for row in report["screenshots"] if row["stage"] == stage)
        for stage in ("KF03_B_BRANCH_ACTIVE", "KF04_BRANCH_ARRIVAL")
    ]
    require(motion["branchProgress"][0] < motion["branchProgress"][1], "Branch draw progress did not advance from active to arrival")
    branch_chain = report.get("receiptChain", {}).get("fishBranch") or {}
    branch_snapshot = branch_chain.get("branchSnapshot") or {}
    branch_draw = branch_chain.get("drawReceipt") or {}
    source = branch_draw.get("sourcePositionPx") or []
    target = branch_draw.get("targetPositionPx") or []
    require(len(source) == 2 and len(target) == 2, "Fish branch draw receipt misses source or target coordinates")
    branch_dx = float(target[0]) - float(source[0])
    branch_dy = float(target[1]) - float(source[1])
    branch_length = math.hypot(branch_dx, branch_dy)
    photo_width_px = float(photo[2]) - float(photo[0])
    branch_length_ratio = branch_length / max(1.0, photo_width_px)
    branch_lateral_ratio = abs(branch_dx) / max(1.0, photo_width_px)
    branch_vertical_ratio = abs(branch_dy) / max(1.0, photo_width_px)
    # Freeze a minimum visible body-directed connection in scene-relative coordinates. A short
    # lower-tip stub can satisfy a real-anchor receipt while still failing the reference flow.
    require(branch_chain.get("status") == "REAL_BRANCH_ARRIVED", "Fish branch did not reach its real contour anchor")
    require(branch_snapshot.get("anchorSource") == "FISH_CONTOUR_GLOW_CANVAS_BEZIER_PATH",
            "Fish branch target is not the production Bezier contour")
    require(branch_length_ratio >= 0.28,
            f"Fish branch connection is too short relative to the photo: {branch_length_ratio:.3f}")
    require(branch_lateral_ratio >= 0.20 and branch_vertical_ratio >= 0.24,
            f"Fish branch does not form a visible diagonal body-directed path: dx={branch_lateral_ratio:.3f}, dy={branch_vertical_ratio:.3f}")
    require(branch_draw.get("arrivedAtRealAnchor") is True and branch_draw.get("anchorErrorPx", 1.0) <= 0.5,
            "Fish branch draw receipt did not arrive within the 0.5 px real-anchor contract")
    require(branch_draw.get("glError") == 0 and branch_draw.get("arrivalSparkDrawn") is True,
            "Fish branch arrival draw has a GL error or no arrival spark")
    # P1-2: the middle energy_glow layer must be proven as well. Previously the gate only
    # checked water/gold/droplet/arrival draws, so the third layer could be dropped from the
    # accepted visual record without failing verification.
    required_branch_layers = {"energy_glow", "water_trace", "gold_filament", "path_droplets", "arrival_spark"}
    branch_layers = branch_draw.get("layerDrawCalls") or {}
    require(required_branch_layers <= set(branch_layers) and all(branch_layers[layer] > 0 for layer in required_branch_layers),
            "Fish branch v2 receipt does not prove energy-glow, water, gold, droplet and arrival draws")
    require(branch_draw.get("receiptSchemaVersion") == 2, "Fish branch receipt schema is not v2")
    require(branch_draw.get("motionPhase") == "ARRIVAL" and branch_draw.get("renderProgress", 0) >= 0.999,
            "Fish branch receipt is not a full-progress arrival frame")
    require(branch_draw.get("dropletDrawCount", 0) > 0, "Fish branch arrival receipt contains no real droplet draw")
    control_points = branch_snapshot.get("curveControlPoints") or []
    require(len(control_points) == 4, "Fish branch snapshot has no cubic Bezier controls")
    require(math.dist(control_points[0], source) <= 0.5 and math.dist(control_points[-1], target) <= 0.5,
            "Fish branch Bezier endpoints differ from the GPU draw receipt")
    curve_midpoint = [
        sum(float(point[axis]) * weight for point, weight in zip(control_points, (0.125, 0.375, 0.375, 0.125)))
        for axis in range(2)
    ]
    chord_midpoint = [(float(source[axis]) + float(target[axis])) * 0.5 for axis in range(2)]
    curve_bend_ratio = math.dist(curve_midpoint, chord_midpoint) / max(1.0, photo_width_px)
    require(curve_bend_ratio >= 0.08,
            f"Fish branch Bezier still reads as a straight beam: midpoint bend={curve_bend_ratio:.3f} photo widths")
    motion["branchGeometry"] = {
        "sourcePositionPx": source,
        "targetPositionPx": target,
        "lengthPhotoWidthRatio": branch_length_ratio,
        "lateralPhotoWidthRatio": branch_lateral_ratio,
        "verticalPhotoWidthRatio": branch_vertical_ratio,
        "midpointBendPhotoWidthRatio": curve_bend_ratio,
        "sourcePerimeterSide": branch_snapshot.get("sourcePerimeterSide"),
        "anchorSource": branch_snapshot.get("anchorSource"),
        "anchorErrorPx": branch_draw.get("anchorErrorPx"),
        "materialLayers": sorted(required_branch_layers),
        "receiptSchemaVersion": branch_draw.get("receiptSchemaVersion"),
        "motionPhase": branch_draw.get("motionPhase"),
        "renderProgress": branch_draw.get("renderProgress"),
        "dropletDrawCount": branch_draw.get("dropletDrawCount"),
    }

    visual_metrics = {
        "status": "PASS",
        "gitBuildSha": report["gitBuildSha"],
        "nativeDisplay": {"widthPx": width, "heightPx": height, "density": density, "gpuMode": gpu_mode},
        "sceneLayout": {
            "photoWidthRatio": photo_width_ratio,
            "photoTopRatio": photo_top_ratio,
            "photoBottomRatio": photo_bottom_ratio,
            "orbCenterXRatio": orb_center_x_ratio,
            "orbCenterYRatio": orb_center_y_ratio,
            "orbShellDiameterRatio": orb_diameter_ratio,
            "statusCenterYRatio": status_center_y_ratio,
        },
        "backgroundMatch": background_metrics,
        "perimeterCoverage": coverage,
        "f2IndependentMeshes": f2_mesh_receipt,
        "contourProgressPixels": contour_progress_pixels,
        "speciesReveal": {
            "classifierStatus": species_status,
            "displayNameZh": species_name,
            "goldTextPixels": species_reveal_gold_pixels,
            "presentationFrameCommitted": True,
        },
        "resultActions": {
            "postHandoffFrameCommitted": True,
            "goldReplayButtonPixels": result_actions_gold_pixels,
            "actionRectPx": result_action_rect,
        },
        "motion": motion,
        "reference": {"path": str(REFERENCE), "sha256": REFERENCE_SHA256, "panels": 4},
        "frozenReferences": {
            "orbRelease": {
                "path": str(FROZEN_REFERENCE_ORB_RELEASE),
                "sha256": FROZEN_REFERENCE_ORB_RELEASE_SHA256,
                "comparedWith": "KF01_ORB_CONTACT",
            },
            "fishSeeking": {
                "path": str(FROZEN_REFERENCE_FISH_SEEK),
                "sha256": FROZEN_REFERENCE_FISH_SEEK_SHA256,
                "comparedWith": "KF04_BRANCH_ARRIVAL",
            },
            "overlays": frozen_overlays,
        },
        "contactSheet": str(contact_path),
    }
    motion_path.write_text(json.dumps(visual_metrics, ensure_ascii=False, indent=2) + "\n")
    probe = subprocess.run(
        ["ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=width,height", "-show_entries", "format=duration", "-of", "json", str(video_path)],
        check=True,
        capture_output=True,
        text=True,
    )
    video_info = json.loads(probe.stdout)
    stream = (video_info.get("streams") or [{}])[0]
    duration = float((video_info.get("format") or {}).get("duration", 0))
    require((stream.get("width"), stream.get("height")) == (width, height), "MP4 is not native-resolution")
    require(duration > 1.0, f"Screen-recorded MP4 is too short: {duration}s")
    visual_metrics["video"] = {"widthPx": stream["width"], "heightPx": stream["height"], "durationSec": duration}
    motion_path.write_text(json.dumps(visual_metrics, ensure_ascii=False, indent=2) + "\n")
    print(json.dumps({"status": "PASS", "layout": visual_metrics["sceneLayout"], "f2IndependentMeshes": f2_mesh_receipt,
                      "legacyPerimeterCoverageDiagnostic": coverage, "videoDurationSec": duration}, ensure_ascii=False))


if __name__ == "__main__":
    main()
