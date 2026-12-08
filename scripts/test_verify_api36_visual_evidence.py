#!/usr/bin/env python3
"""Regression tests for native-resolution perimeter coverage sampling."""

from __future__ import annotations

import math
import pathlib
import tempfile
import unittest

from PIL import Image, ImageDraw

from scripts.verify_api36_visual_evidence import (
    FROZEN_REFERENCE_FISH_SEEK,
    FROZEN_REFERENCE_FISH_SEEK_SHA256,
    FROZEN_REFERENCE_ORB_RELEASE,
    FROZEN_REFERENCE_ORB_RELEASE_SHA256,
    MIN_RESULT_ACTION_GOLD_PIXELS,
    count_result_actions_gold_pixels,
    f2_independent_mesh_receipt_metrics,
    frozen_reference_overlay,
    load_frozen_reference,
    perimeter_coverage,
    perimeter_local_contrast,
)


class PerimeterCoverageSamplingTest(unittest.TestCase):
    def test_dense_probe_detects_continuous_two_pixel_waterlight(self) -> None:
        width = height = 256
        photo = [48.0, 48.0, 208.0, 208.0]
        radius = min(photo[2] - photo[0], photo[3] - photo[1]) * 0.05571
        center_x = (photo[0] + photo[2]) * 0.5
        center_y = (photo[1] + photo[3]) * 0.5
        half_width = (photo[2] - photo[0]) * 0.5
        half_height = (photo[3] - photo[1]) * 0.5
        baseline = Image.new("RGB", (width, height), (130, 180, 205))
        frame = baseline.copy()
        pixels = frame.load()

        # Simulate a physically continuous, 2 px waterlight band centered 2.5 px
        # outside the rounded photo edge, like the 3–7 px production L1 ribbon.
        for y in range(height):
            for x in range(width):
                px, py = x + 0.5, y + 0.5
                qx = abs(px - center_x) - (half_width - radius)
                qy = abs(py - center_y) - (half_height - radius)
                distance = math.hypot(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - radius
                if 1.5 <= distance <= 3.5:
                    pixels[x, y] = (90, 220, 255)

        # The former 1/4/7/... probes skipped the narrow line. Dense probes see it
        # while keeping both frozen visual acceptance thresholds unchanged.
        sparse = perimeter_coverage(frame, baseline, photo, (1, 4, 7, 10, 14, 18, 22))
        dense = perimeter_coverage(frame, baseline, photo)
        self.assertGreater(sparse["longestUnlitArcFraction"], 0.015)
        self.assertGreaterEqual(dense["coverageFraction"], 0.90)
        self.assertLessEqual(dense["longestUnlitArcFraction"], 0.015)

    def test_f2_receipt_requires_all_independent_meshes_and_distinct_geometry(self) -> None:
        mesh_ids = [f"B{index:02d}" for index in range(2, 11)]
        receipt = {
            "coverageComplete": True,
            "independentMeshIds": mesh_ids,
            "geometryFingerprints": {
                asset_id: f"{index:064x}" for index, asset_id in enumerate(mesh_ids, start=1)
            },
        }
        self.assertTrue(f2_independent_mesh_receipt_metrics(receipt)["valid"])

        missing_mesh = dict(receipt, independentMeshIds=mesh_ids[:-1])
        self.assertFalse(f2_independent_mesh_receipt_metrics(missing_mesh)["valid"])

        repeated_geometry = dict(receipt, geometryFingerprints={asset_id: "a" * 64 for asset_id in mesh_ids})
        self.assertFalse(f2_independent_mesh_receipt_metrics(repeated_geometry)["valid"])

        incomplete_flow = dict(receipt, coverageComplete=False)
        self.assertFalse(f2_independent_mesh_receipt_metrics(incomplete_flow)["valid"])

    def test_waterlight_must_contrast_with_adjacent_bright_water(self) -> None:
        width = height = 256
        photo = [48.0, 48.0, 208.0, 208.0]
        radius = min(photo[2] - photo[0], photo[3] - photo[1]) * 0.05571
        center_x = (photo[0] + photo[2]) * 0.5
        center_y = (photo[1] + photo[3]) * 0.5
        half_width = (photo[2] - photo[0]) * 0.5
        half_height = (photo[3] - photo[1]) * 0.5
        water = Image.new("RGB", (width, height), (158, 228, 232))
        dim_cyan = water.copy()
        visible_white = water.copy()
        dim_pixels, bright_pixels = dim_cyan.load(), visible_white.load()
        for y in range(height):
            for x in range(width):
                px, py = x + 0.5, y + 0.5
                qx = abs(px - center_x) - (half_width - radius)
                qy = abs(py - center_y) - (half_height - radius)
                distance = math.hypot(max(qx, 0.0), max(qy, 0.0)) + min(max(qx, qy), 0.0) - radius
                if 1.5 <= distance <= 7.5:
                    # A chromatic change alone is not enough: this dim teal edge is close to
                    # the cyan environment in luminance, matching the old runtime failure.
                    dim_pixels[x, y] = (145, 220, 223)
                    bright_pixels[x, y] = (255, 255, 255)

        dim = perimeter_local_contrast(dim_cyan, photo)
        bright = perimeter_local_contrast(visible_white, photo)
        self.assertLess(dim["fractionAtMinimumContrast"], 0.80)
        self.assertGreaterEqual(bright["fractionAtMinimumContrast"], 0.80)


class PreHandoffResultActionVisibilityTest(unittest.TestCase):
    def test_species_card_text_does_not_count_as_result_replay_button(self) -> None:
        frame = Image.new("RGB", (300, 100), (12, 30, 34))
        draw = ImageDraw.Draw(frame)
        draw.rectangle((140, 40, 160, 60), fill=(255, 194, 67))

        self.assertLess(
            count_result_actions_gold_pixels(frame, [0, 0, 300, 100]),
            MIN_RESULT_ACTION_GOLD_PIXELS,
        )

        draw.rectangle((156, 0, 299, 99), fill=(232, 201, 128))
        self.assertGreaterEqual(
            count_result_actions_gold_pixels(frame, [0, 0, 300, 100]),
            MIN_RESULT_ACTION_GOLD_PIXELS,
        )


class FrozenReferenceOverlayTest(unittest.TestCase):
    def test_both_frozen_references_have_locked_hashes_and_dimensions(self) -> None:
        for path, sha in (
            (FROZEN_REFERENCE_ORB_RELEASE, FROZEN_REFERENCE_ORB_RELEASE_SHA256),
            (FROZEN_REFERENCE_FISH_SEEK, FROZEN_REFERENCE_FISH_SEEK_SHA256),
        ):
            with self.subTest(path=str(path)):
                image = load_frozen_reference(path, sha)
                self.assertEqual(image.size, (941, 1672))

    def test_overlay_and_heatmap_are_written_and_metrics_bound(self) -> None:
        ref = Image.new("RGB", (94, 167), (10, 120, 200))
        actual = Image.new("RGB", (108, 240), (220, 180, 30))
        with tempfile.TemporaryDirectory() as tmp:
            out = pathlib.Path(tmp) / "overlay.png"
            heat = pathlib.Path(tmp) / "heat.png"
            metrics = frozen_reference_overlay(ref, actual, out, heat)
            self.assertTrue(out.exists() and heat.exists())
            self.assertEqual(Image.open(out).size, (108, 240))
            self.assertEqual(Image.open(heat).size, (108, 240))
        self.assertGreater(metrics["meanAbsoluteLumaDiff"], 0.0)
        self.assertGreaterEqual(metrics["fractionDiffAbove16"], 0.0)
        self.assertLessEqual(metrics["fractionDiffAbove16"], 1.0)


if __name__ == "__main__":
    unittest.main()
