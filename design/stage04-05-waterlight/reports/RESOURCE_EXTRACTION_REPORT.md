# Stage 04–05 Waterlight Resource Extraction Report

## Source lock
- Repository: pan277942135/Fish-Mask-Demo
- Starting Main: 11afca2bdfe5cad0ea58aa6e3f318ad4e36d38a8
- Reference A: references/03_灵动水能释放.png, 941×1672 PNG
- Reference B: references/05_PATH_TO_FISH_光丝寻鱼.png, 941×1672 PNG
- Reference SHA identity comparison: NOT RUN, as instructed. Both files decoded and dimensions checked.
- No production Kotlin/Java, shader entry, model, inference, or app-layout files were changed.

## Resource inventory
- A, Orb Energy Release: 15 independently addressable resource IDs.
- B, Photo Perimeter Waterlight: 18 independently addressable resource IDs.
- Direct pixel extractions claimed: 0. Composite screenshot light has blended backgrounds/photo detail; forcing extraction would introduce contamination.
- Reconstructed vector items: 15.
- Procedural texture/sprite items: 15.
- Configuration items: 3.

All run-time-facing assets are separate editable SVG/PNG/JSON. The two full screenshots remain REFERENCE_ONLY and are not runtime textures. Each A and B group has its own paths, masks, maps, sprite atlases, and material configuration.

## Mapping and material
Group A reference coordinates are normalized, top-left-origin guides only. At runtime, resolve the Orb emitter from the live Orb transform and resolve contact from the live PhotoFrame bottom center. Group B uses a local normalized photo-frame space and maps all four independent corner loops to the current rounded photo bounds. No device-specific pixel constants are used.

Flow PNG channels: R/G are signed direction remapped around 0.5; B is strength. Normal maps are tangent-space RGB. Alpha coverage and bloom masks are grayscale L8. Sprites are transparent RGBA. Blend and layer ordering are recorded in A15, B18, and shared/material-contract.json.

See RESOURCE_PROVENANCE.csv and RESOURCE_COVERAGE_MATRIX.csv for per-resource files, provenance, formats, package-integrity hashes, intended use, generation dependency, and standalone preview.

## Limits
All curves and maps are design reconstructions/procedural authoring assets, not claims of isolated source pixels. Further GPU integration needs user review and runtime calibration. The screenshots must not be used as runtime textures.
