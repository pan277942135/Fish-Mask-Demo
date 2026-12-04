# F0.2 Validation Report

## Static checks

- Resource validator: PASS. 33 resources; 5 JSON files; 15 SVG files; 23 PNG files decoded; all 33 matrix rows are `CONTRACT_DEFINED_RUNTIME_PENDING`.
- A12: L8 512×1024, min/max 0/255, mean 44.27, nonzero pixels 351594.
- A13/B17: 256×16 RGBA, constant alpha 255, identical rows; both have explicit U progress/V=0.5 LUT bindings.
- SVG geometry validator: PASS. Wrote design/stage04-05-waterlight/f0.2/geometry/B05_B06_GEOMETRY_VALIDATION.json; 4 SVG paths parsed; candidate band max <=24 units.
- Reference PNGs: readable at 941×1672; their SHA256 was intentionally not checked.
- F0.1 resource ZIP: CRC PASS; 97 source entries; names unique.
- All 18 required preview images decode as PNG.
- JSON matrices, material configurations and event schema parse; IDs A01–A15/B01–B18 are unique and complete.
- Evidence ZIP packaging enforces unique paths and CRC validation; this run completed successfully.

## Exact-image/runtime limitation

Previews use archived F0.1 source vectors/textures over the two frozen reference images or as explicit static contract diagrams. B05/B06 candidate coordinates are design-space candidates; Stage05 paths shown are abstract. These are not application screenshots, GPU evidence, runtime receipts or pixel-level acceptance. No mock fish mask, fixed fish endpoint or synthetic success receipt is used.

## Protected scope

Production Kotlin/Java/Shader files were not modified. No Gradle build, APK, API36 emulator, instrumentation, GPU or visual test was run in F0.2.
