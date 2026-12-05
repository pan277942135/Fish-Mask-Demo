# F2 Renderer Root Cause Audit

**Task:** `FISH_MASK_F2_V11_HIGH_FIDELITY_MESH_OPTICAL_RENDERING_ARM64`
**Source lock:** `cb97d468c5e87db262c55b6ea753272c003cb045`

## Confirmed source findings

| ID | Finding | Evidence in Main | Status |
|---|---|---|---|
| RC-01 | The production ribbon builder offsets every layer from the same `PerimeterArcLengthTable` samples. | `PerimeterRibbonMeshBuilder.buildLayerStripNdc()` obtains `table.rawSamples(side)` for all L1/L2/L3; only normal offsets and width profiles differ. | CONFIRMED |
| RC-02 | The analytical rounded-photo path is both the business propagation route and the centerline for all perimeter visual strips. | `PerimeterPathGeometry` and its table are passed into every call that rebuilds the six production strips. | CONFIRMED |
| RC-03 | B15 Coverage barely affects Stage05 shader alpha. | `coverageStrength = mix(0.99, 1.0, coverage)` leaves at least 99% of the layer contribution when Coverage is zero. | CONFIRMED |
| RC-04 | Completion reveals the complete strip geometry. | `uCoverageComplete` selects `revealMask = 1.0`; it does not distinguish logical propagation completion from authored material support. | CONFIRMED |
| RC-05 | The prior native-resolution gate rewards continuous border contrast. | `verify_api36_visual_evidence.py` requires >=90% perimeter coverage and <=1.5% longest unlit arc. F2 V1.1 supersedes these as the high-fidelity visual objective while retaining historical results and real propagation receipts. | CONFIRMED |
| RC-06a | B03/B04 and B07–B10 are loaded for metadata, not used to build the GPU vertices. | The six strips are produced only from `PerimeterRibbonMeshBuilder`; the renderer marks all matching SVG entries consumed after any of those strips draws. | CONFIRMED |
| RC-06b | B05/B06 revised candidates reach material metadata but their source control points are not used as production vertices. | `PerimeterRibbonMeshBuilder` consumes the analytical perimeter table; the renderer only applies B05/B06 side activation and phase values. | CONFIRMED |
| RC-06c | `Draw Submitted` does not establish independent geometry contribution. | `Stage04_05GpuAssets.markConsumed` records SVG entries from the shared-strip loop without a path-specific GPU range. | CONFIRMED |

## Reference ROI method

Both supplied PNGs decode at 941×1672. `F2_REFERENCE_ROI_MEASUREMENTS.json` records the visually traced photo rectangle and named ROIs, plus pixel-difference/luminance measurements for aligned crops. The reference art is a composited image: those measurements describe visible support and color contrast only. They do not identify a unique water alpha, IOR, normal amplitude, or refraction strength. Such material parameters are marked `NOT_DIRECTLY_OBSERVABLE` and are calibration inputs for a real Renderer capture.

The ROI atlas uses the two original images unchanged and overlays labeled measurement regions. It is a review artifact, not a production texture.

## F2 implementation direction

Retain `PerimeterPathGeometry` and `PerimeterArcLengthTable` as the causal propagation, corner-arrival, activation-anchor, and Receipt source. Compile the B02–B10 source curves once per source revision, map their local tangent/normal offsets to the live photo frame, sample them adaptively, and build independent variable-width triangle meshes. Only the sampled logical arc coordinate is projected to the analytical route; the visual vertices remain on the mapped source curves.

Coverage is multiplicative for water-body alpha. A completed logical propagation reveals only authored active material support; it does not fill transparent gaps. Flow, normal, LUT, and refraction each affect distinct shader terms. Debug Inspection reuses the production Renderer and carries a debug identity separate from production receipts.
