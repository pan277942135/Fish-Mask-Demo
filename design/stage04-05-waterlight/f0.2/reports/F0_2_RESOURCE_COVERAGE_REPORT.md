# F0.2 Resource Coverage Report

## Decision scope

F0.1 remains the immutable source pack. The F0.2 matrix covers 33 unique resources: A01–A15 and B01–B18. Every row names source file(s), resource type and role, coordinate space, Z order where visible, color/alpha semantics, event gate, material slot, shader consumer, current render owner, exact-file production-use status and next-stage interface.

All 33 source IDs have an explicit single primary material/owner binding in `materials/RESOURCE_MATERIAL_BINDING_MATRIX_V1.0.json`. Current exact F0 files are design inputs: `CONTRACT_DEFINED_RUNTIME_PENDING` does not mean those files are loaded by Main.

## Material closure

- A12: `source/orb-energy-release/textures/A12_energy_alpha_mask_l.png` source is L8 512×1024, consumed as `GL_R8/GL_RED`, R-only coverage. U spans ribbon width and V spans Orb-to-contact distance; linear/clamp-to-edge.
- A13: `source/orb-energy-release/textures/A13_energy_color_lut_rgba.png` source is RGBA8 256×16 with constant opaque alpha and identical rows. U is normalized stream progress; V=0.5; it is a color LUT, not a coverage mask.
- B17: `source/photo-perimeter/textures/B17_perimeter_color_lut_rgba.png` source is RGBA8 256×16 with constant opaque alpha and identical rows. U follows normalized live perimeter progress/material phase; V=0.5; it is a color LUT. B18 separates opacity in lane/coverage controls.
- A15 and B18 v1.1 bind explicit sampler slots and consumers. Their exact F0 source use remains pending runtime integration.

## Geometry and path identity

The source B05/B06 paths are preserved but rejected as perimeter lanes because they cross the photo interior. Their possible authored Stage05-candidate role remains `UNRESOLVED`: neither has a verified real Mask endpoint in the flattened reference. Separate SVG edge-lane candidates are provided with source/control-point previews and a static 24-local-unit B01 centerline tolerance. Stage05 production admission instead uses `FishEnergyBranchGeometry` as a separate `LIVE_CONTOUR_DERIVED` source; the missing authored R06 asset is not renamed or fabricated.

## Runtime boundary

All 33 matrix rows remain `CONTRACT_DEFINED_RUNTIME_PENDING`. No production Kotlin/Java/Shader changes, APK, GLES screenshot or device visual test is included in F0.2. The next F1 work may bind the resource contracts in the existing owners and then verify on the authorized virtual runtime path.
