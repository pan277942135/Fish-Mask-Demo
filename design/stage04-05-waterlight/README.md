# Stage 04–05 Waterlight Resource Pack

This directory contains the editable source assets and reproducible delivery pack for the two archived visual references:

- `references/03_灵动水能释放.png` — Group A, Orb Energy Release.
- `references/05_PATH_TO_FISH_光丝寻鱼.png` — Group B, Photo Perimeter Waterlight.

Both source PNGs decode as 941×1672. Per instruction, source-image SHA256 identity comparison was not run. The reference screenshots are included as `REFERENCE_ONLY`; they are not runtime textures. No isolated original pixels are claimed because the visible effects are blended into the complete screenshots.

## Editable resources

- Group A is an independent 15-ID system for the Orb emitter, primary water stream, secondary ribbons, gold filament, particles, droplets, photo contact glow, flow/normal/alpha maps, and material contract.
- Group B is an independent 18-ID system for the photo perimeter, secondary and emerald bands, gold filaments, four corner loops, sparkles, droplets, local glow, flow/normal/alpha maps, and material contract.
- SVG files hold reconstructed vector paths. PNG files hold procedural transparent sprites, masks, flow maps, normal maps, and LUTs. JSON files define geometry, layer order, coordinate mapping, and material settings.
- `previews/` contains group breakdowns, per-resource previews, a transparent-background check, and texture-channel examples. `reports/` contains the extraction report, source/provenance and coverage tables, and validation result.
- `SHA256SUMS` is an internal package-integrity list, not a comparison against a reference-image lock.

## Regeneration

From the repository root, run:

```bash
python3 design/stage04-05-waterlight/tools/reproducible-resource-generation-scripts/generate_resource_pack.py
```

The script uses Python 3 and Pillow. It regenerates the independently editable A/B resources, reports, previews, internal checksum list, and `STAGE04_05_WATERLIGHT_RESOURCE_PACK_V1.zip`. ZIP timestamps and file metadata are fixed for repeatable output.

All reconstructed coordinates are guides: Group A resolves its emitter and photo contact point from live layout transforms; Group B maps its normalized perimeter and corner loops to the current rounded photo bounds. GPU integration and runtime calibration are outside this resource-only delivery.

## Review state

`RESOURCE_PACK_PASS_PENDING_USER_REVIEW` — delivered for review; no GPU implementation work is included.
