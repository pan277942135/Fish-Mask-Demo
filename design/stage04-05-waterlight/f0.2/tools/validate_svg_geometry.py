#!/usr/bin/env python3
"""Offline geometric validation for the F0.2 B05/B06 review candidates."""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

sys.dont_write_bytecode = True

ROOT = Path(__file__).resolve().parents[4]
OUT = ROOT / "design/stage04-05-waterlight/f0.2"
SRC = ROOT / "design/stage04-05-waterlight/source/photo-perimeter/geometry"
sys.path.insert(0, str(OUT / "tools"))
from build_f0_2_previews import cubic, parse_svg, sample_path  # noqa: E402


def finite_point(p):
    return all(math.isfinite(v) for v in p)


def distance_to_segment(p, a, b):
    dx, dy = b[0] - a[0], b[1] - a[1]
    denom = dx * dx + dy * dy
    if denom == 0:
        return math.dist(p, a)
    t = max(0.0, min(1.0, ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy) / denom))
    return math.dist(p, (a[0] + dx * t, a[1] + dy * t))


def polyline_distance(p, line):
    return min(distance_to_segment(p, a, b) for a, b in zip(line, line[1:]))


def load_path(path: Path):
    view_box, paths = parse_svg(path)
    assert len(paths) == 1, f"expected one path in {path}"
    curves = paths[0]["curves"]
    assert curves, f"empty path in {path}"
    prior = None
    for curve in curves:
        assert all(finite_point(p) for p in curve), f"non-finite coordinate in {path}"
        if prior is not None:
            assert math.dist(prior, curve[0]) <= 1e-6, f"discontinuous path in {path}"
        prior = curve[3]
    points = sample_path(paths, steps=50)
    assert all(finite_point(p) for p in points)
    assert all(0 <= p[0] <= view_box[2] and 0 <= p[1] <= view_box[3] for p in points), f"viewBox overflow in {path}"
    bounds = [min(p[0] for p in points), min(p[1] for p in points), max(p[0] for p in points), max(p[1] for p in points)]
    return view_box, paths[0], points, bounds


def main():
    b01 = load_path(SRC / "B01_photo_rounded_boundary.svg")[2]
    definitions = [
        ("B05", SRC / "B05_emerald_filament.svg", "ORIGINAL", "REJECTED_PERIMETER_AND_STAGE05"),
        ("B06", SRC / "B06_gold_filament.svg", "ORIGINAL", "REJECTED_PERIMETER_AND_STAGE05"),
        ("B05", OUT / "geometry/B05_B06_REVISED_CANDIDATES/B05_perimeter_lane_candidate_v1.svg", "CANDIDATE", "PERIMETER_LANE"),
        ("B06", OUT / "geometry/B05_B06_REVISED_CANDIDATES/B06_perimeter_lane_candidate_v1.svg", "CANDIDATE", "PERIMETER_LANE"),
    ]
    results = []
    for rid, path, revision, classification in definitions:
        vb, parsed, points, bounds = load_path(path)
        dists = [polyline_distance(p, b01) for p in points]
        result = {
            "resourceId": rid,
            "revision": revision,
            "file": str(path.relative_to(ROOT)),
            "classification": classification if revision == "CANDIDATE" else "PERIMETER_ROLE_REJECTED_STAGE05_CANDIDATE_UNRESOLVED",
            "stage05CandidateStatus": "UNRESOLVED" if revision == "ORIGINAL" else "NOT_A_STAGE05_PATH",
            "viewBox": list(vb),
            "pathId": parsed["id"],
            "curveCount": len(parsed["curves"]),
            "start": list(parsed["curves"][0][0]),
            "end": list(parsed["curves"][-1][3]),
            "sampleCount": len(points),
            "sampledBoundsLTRB": [round(x, 3) for x in bounds],
            "maxDistanceToB01Centerline": round(max(dists), 3),
            "meanDistanceToB01Centerline": round(sum(dists) / len(dists), 3),
            "maxDistanceAcceptanceUnits": 24 if revision == "CANDIDATE" else None,
            "passesPerimeterBand": (max(dists) <= 24) if revision == "CANDIDATE" else None,
            "liveMaskTarget": False,
            "runtimeWired": False,
        }
        results.append(result)
    assert all(r["passesPerimeterBand"] for r in results if r["revision"] == "CANDIDATE"), "candidate escaped 24-unit B01 perimeter band"
    report = {
        "schemaVersion": "1.0",
        "coordinateSpace": "1000x1200 local-photo SVG units",
        "method": "SVG parse; cubic sampling at 50 subdivisions per segment; continuity/finite/viewBox checks; candidate point distance to sampled B01 centerline",
        "perimeterBandRule": "candidate centerline <=24 local units from B01 centerline; margin is a static review tolerance, not runtime geometry",
        "limitations": ["No real runtime PhotoFrameGeometry or Mask Contour is included.", "Static candidate validation does not establish GPU visibility or production wiring.", "Original B05/B06 are recorded as provenance and rejected for these roles; this validator does not assign them a live fish target."],
        "paths": results,
        "result": "STATIC_GEOMETRY_PASS_RUNTIME_PENDING",
    }
    target = OUT / "geometry/B05_B06_GEOMETRY_VALIDATION.json"
    target.write_text(json.dumps(report, indent=2) + "\n")
    print(f"Wrote {target.relative_to(ROOT)}; 4 SVG paths parsed; candidate band max <=24 units.")


if __name__ == "__main__":
    main()
