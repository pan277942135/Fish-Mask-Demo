#!/usr/bin/env python3
"""Regression tests for native-resolution perimeter coverage sampling."""

from __future__ import annotations

import math
import unittest

from PIL import Image

from scripts.verify_api36_visual_evidence import perimeter_coverage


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


if __name__ == "__main__":
    unittest.main()
