# B05/B06 Geometry Ownership Audit V1.0

## Original source geometry

- B05 source: `source/photo-perimeter/geometry/B05_emerald_filament.svg`; three connected cubic segments, starting at `(42,842)` and ending at `(831,1173)` in the 1000×1200 photo-local source space; color `#28D6A1`, 8-unit stroke, opacity 0.86. It rises at the left edge then crosses the photo interior toward the center/right and loops near the lower frame.
- B06 source: `source/photo-perimeter/geometry/B06_gold_filament.svg`; three connected cubic segments, starting at `(42,113)` and ending at `(900,1126)`; color `#FFE5A0`, 5-unit stroke, opacity 0.86. It follows the upper portion briefly, then uses a long diagonal through the photo toward bottom-right.
- Both endpoints are static local vector endpoints. Neither stores a live perimeter frontier, contour identity or real Mask target. They cannot serve as the production live branch source as authored. Their possible role as Stage05 visual candidates remains unresolved; the flattened reference cannot confirm that either endpoint is a real fish-contour anchor.
- F0.1 mapping identifies the B role as edge waterlight, while both source paths traverse the photo interior. The references show the intended perimeter effect, but do not prove these exact interior routes are accepted Stage05 paths. The original edge effect is already composited.

## Ownership decision

| Resource | Original classification | Candidate classification | Rationale |
|---|---|---|---|
| B05 | `REJECTED` for `PERIMETER_LANE`; `UNRESOLVED` as `STAGE05_BRANCH_CANDIDATE` | `PERIMETER_LANE` candidate only | Original has interior crossings and no verified live contour endpoint. The independent candidate follows the B01/B02 edge from lower contact to top-center. |
| B06 | `REJECTED` for `PERIMETER_LANE`; `UNRESOLVED` as `STAGE05_BRANCH_CANDIDATE` | `PERIMETER_LANE` candidate only | Original long diagonal crosses the photo and has no verified contour endpoint. The independent candidate follows the opposite B01/B02 edge. |

The new SVG candidates are versioned under `B05_B06_REVISED_CANDIDATES/`; original source SVGs remain untouched. Candidates are strictly perimeter lanes, not Stage05 routes or pixels extracted from the flattened reference, and are not production-wired. Their sampled geometry is checked by `B05_B06_GEOMETRY_VALIDATION.json`. Stage05 continues to use live contour-derived branch geometry.
