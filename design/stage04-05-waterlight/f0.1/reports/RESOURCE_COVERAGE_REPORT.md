# Resource Coverage Report

## Inventory

- Frozen F0 ZIP CRC opens successfully; its manifest contains exactly A01–A15 (15) and B01–B18 (18), total 33 resource IDs.
- Both archived original references decode as PNG at 941×1672. Their byte hashes were not checked.
- Every resource path in the manifest exists in the ZIP. Group A/B mappings are generated from the actual manifest paths, source files and layer/material JSON rather than filenames alone.
- Resource roles in source manifest: A01/A15/B18 are configuration; A02–A05, A14, B01–B10 are reconstructed geometry; A06–A13 and B11–B17 are procedural textures/material inputs. No isolated resource is directly extracted as an independent pixel layer from the flattened screenshots. Screenshots are `REFERENCE_ONLY`.
- Multi-file IDs: A14 has JSON+SVG; B01 JSON+SVG; B15 has 4 L8 coverages; B16 has 6 L8 local bloom masks. The JSON mapping expands every path and its native mode, size, alpha/coverage profile, vector stroke and colors.

## Visual mapping findings

- A02–A05 are individually defined SVG widths/colors/opacity in the 941×1672 reference canvas; widths are not uniform. A06/A07 are sprite atlases, while A08/A09 are RGBA optical masks. A10/A11 are RGB material fields, A12 is a single-channel beam coverage map, and A13 is a color LUT.
- B02 is a closed rounded centerline in F0 coordinates, but the runtime contract must reveal segments from the contact point along the live perimeter arc. Drawing it as a full stroke would violate the visual requirement.
- B05 and B06 source SVGs contradict their stated perimeter-lane role: B05 has a broad diagonal through the photo interior; B06 follows the top edge then crosses diagonally toward bottom-right. They remain unmodified in F0. The primary perimeter composite excludes them; separate unresolved-path overlay/composite evidence shows the untouched source routes so they cannot be mistaken for valid perimeter geometry.
- B16 has six L8 masks; they are optical input fields, not six visible square sprites. The composite does not tint/draw the mask canvas directly.

## Material coverage gaps

Configuration audit found omitted explicit bindings:

- A15 `layers_back_to_front` includes A08, A02–A07, A09, A10, A11, but not A12 or A13. They are present in the resource package but no explicit A15 material binding exists.
- B18 layer list includes B01–B16 except B17. B17 LUT is present in the ZIP but has no explicit B18 material binding.
- A14 is source geometry/aggregate metadata and not a visible layer; its relationship to A02–A05 is a control/source role and should stay documented as such.

These are source-package integration gaps; F0.1 does not alter the package or infer a runtime binding. `F0.1-G13` is therefore `PARTIAL / RESOURCE_MAPPING_INCOMPLETE`.

## Preview dimensions and alpha policy

- Overlay/composite canvases remain 941×1672; the references are not rescaled. B uses a measured frame transform `(90, 142)–(850, 1180)` for offline comparison only; runtime must use `PhotoFrameGeometry`.
- Each overlay is RGBA with non-zero transparency range and preserves RGBA sprite/mask source alpha or vector stroke opacity. RGB flow/normal maps and L8 masks remain control textures in the contact/alpha sheets.
- Flattened screenshot pixels cannot identify exact pass-specific source alpha. Mapped color and alpha targets are source definitions, not asserted pixel-perfect values recovered from the screenshot.

## Evidence outputs

All nine required preview images and two additional B05/B06 source-route audit images exist, decode, and are packaged with both original reference PNGs in `F0_1_VISUAL_EVIDENCE_PACK.zip`. See [validation report](F0_1_VALIDATION_REPORT.md) for CRC, entry uniqueness and protected-code checks.
