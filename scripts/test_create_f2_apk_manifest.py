#!/usr/bin/env python3
"""Unit tests for APK manifest inventory derived from the active runtime contract."""

from __future__ import annotations

import unittest

from scripts.create_f2_apk_manifest import active_geometry_inventory


class ActiveGeometryInventoryTest(unittest.TestCase):
    def setUp(self) -> None:
        self.contract = {
            "paths": [
                {
                    "assetId": f"B{index:02d}",
                    "sourcePath": (
                        f"stage04_05_waterlight/f2/geometry/derived_v1_9/"
                        f"B{index:02d}_active.svg"
                    ),
                }
                for index in range(2, 11)
            ]
        }
        self.entries = {"assets/" + row["sourcePath"] for row in self.contract["paths"]}

    def test_uses_active_paths_from_runtime_contract(self) -> None:
        inventory = active_geometry_inventory(self.entries, self.contract)
        self.assertEqual(len(inventory), 9)
        self.assertEqual(inventory[0], "assets/stage04_05_waterlight/f2/geometry/derived_v1_9/B02_active.svg")
        self.assertEqual(inventory[-1], "assets/stage04_05_waterlight/f2/geometry/derived_v1_9/B10_active.svg")

    def test_rejects_missing_active_svg(self) -> None:
        self.entries.remove("assets/stage04_05_waterlight/f2/geometry/derived_v1_9/B08_active.svg")
        with self.assertRaisesRegex(SystemExit, "missing active production geometry for B08"):
            active_geometry_inventory(self.entries, self.contract)

    def test_rejects_extra_or_missing_contract_ids(self) -> None:
        self.contract["paths"].pop()
        with self.assertRaisesRegex(SystemExit, "must map exactly B02-B10"):
            active_geometry_inventory(self.entries, self.contract)


if __name__ == "__main__":
    unittest.main()
