# F0.2 Resource Admission Pack

**Task:** `FISH_MASK_F0_2_RESOURCE_ADMISSION_R1`
**Repository:** `pan277942135/Fish-Mask-Demo`
**F0.1 accepted baseline:** `9a0638ad85c397bbf8eb94587b8d84e2f060a872`
**Target:** `main` only.

This package audits and closes the static resource/geometry/material/event contract for Stage 04–05. It does not change production Kotlin/Java/Shader files, run Gradle/APK/GPU/device tests or claim runtime visual acceptance. Exact F0 design source files remain `CONTRACT_DEFINED_RUNTIME_PENDING` until a later implementation binds them.

## Main findings

- **FishEnergyBranch:** reuse geometry with renderer adaptation. `preferredTargetPositionPx` ranks actual contour candidates; it is not the endpoint. Existing branch is one 720 ms forward reveal, five continuous ribbon passes plus arrival spark; branch-specific moving droplets/retract are absent.
- **R06:** `R06_ASSET_UNRESOLVED`; accept the independent `LIVE_CONTOUR_DERIVED_BRANCH` source through Main's current geometry (`sourceAssetId=null`). Do not rename Orb Resident curves.
- **B05/B06:** original wide interior-crossing paths are rejected for perimeter use; their possible Stage05 authored-candidate role remains `UNRESOLVED` because the flattened reference cannot prove live Mask anchoring. New local-photo edge-lane candidates are provided and statically sampled; original files are preserved.
- **A12/A13/B17:** v1.1 configs define actual slots, channels, UV orientation, filter and wrap; production sampling remains pending.
- **A01–A15/B01–B18:** all 33 IDs have a source file, single owner/consumer contract and explicit status in the matrix.
- **Event contract:** v1.1 schema preserves full identity, source provenance, anchors, branch and draw receipt; current Main evidence names and gaps are recorded.

## Previews

`previews/A/` and `previews/B/` contain static source overlays/composites, resource sheets, binding diagrams and channel previews. `previews/STAGE05/` contains abstract contract diagrams because no runtime Mask sample is included. `previews/B05_B06/` contains source/candidate overlays, control handles and ownership decision. None is a GLES screenshot.

## Validation and evidence

From repository root, run `python3 design/stage04-05-waterlight/f0.2/tools/validate_svg_geometry.py`, `python3 design/stage04-05-waterlight/f0.2/tools/validate_f0_2_resources.py`, `python3 design/stage04-05-waterlight/f0.2/tools/build_f0_2_previews.py`, then `python3 design/stage04-05-waterlight/f0.2/tools/validate_f0_2_evidence.py`. The evidence tool reruns both static validators, verifies every preview, writes reports/manifest, and packages the complete F0.2 evidence ZIP with CRC and unique-entry checks. It does not check SHA256 for either archived reference image.

The evidence ZIP is `F0_2_RESOURCE_ADMISSION_PACK.zip`; original reference PNGs and the original F0 resource ZIP are included as input copies.
