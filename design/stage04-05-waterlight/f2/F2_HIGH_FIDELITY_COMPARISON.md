# F2 High-Fidelity Comparison

## Reference evidence

`F2_REFERENCE_ROI_MEASUREMENTS.json` and `F2_REFERENCE_ROI_ATLAS.png` describe the two original 941×1672 composite references and ten review regions. Photo bounds are an estimated manual trace; individual water alpha, IOR, normal amplitude, refraction strength, and particle depth are not directly observable in the flattened images.

## F1 → F2 implementation comparison

- F1: six layer strips shared the analytical perimeter centerline; B02–B10 path-specific GPU geometry was not submitted.
- F2 source: nine independently compiled SVG paths (B02–B10), independent mapped meshes, per-path VAO/VBOs, per-path fingerprints, and separate logical activation projection.
- F2 source: B15 coverage multiplies water-body alpha; B13 flow, B14 normal, B17 LUT and event-gated B16 have distinct shader terms.
- F2 dynamic source: the F2 motion profile applies to the existing scene controller; local stretch and corner activation are tied to the advancing front.

## Actual image comparison status

No F2 API36 framebuffer capture or hardware renderer image has been analyzed yet. Therefore the visual result, support ratio, visible ribbon width, curvature error, refraction pixels, local contrast and resource-ablation deltas are `NOT_MEASURED`. Do not use the original references, ROI atlas, or debug-only synthetic progress as evidence of a successful F2 runtime render.

Next evidence: run the existing exact-HEAD API36 native-resolution visual workflow, inspect its real production frames and F2 receipts, then revise this report and `F2_REFERENCE_VISUAL_GATE.json`. `F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16.
