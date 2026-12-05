# F2 High-Fidelity Comparison

## Reference evidence

`F2_REFERENCE_ROI_MEASUREMENTS.json` and `F2_REFERENCE_ROI_ATLAS.png` describe the two original 941×1672 composite references and ten review regions. Photo bounds are an estimated manual trace; individual water alpha, IOR, normal amplitude, refraction strength, and particle depth are not directly observable in the flattened images.

## F1 → F2 implementation comparison

- F1: six layer strips shared the analytical perimeter centerline; B02–B10 path-specific GPU geometry was not submitted.
- F2 source: nine independently compiled SVG paths (B02–B10), independent mapped meshes, per-path VAO/VBOs, per-path fingerprints, and separate logical activation projection.
- F2 source: B15 coverage multiplies water-body alpha; B13 flow, B14 normal, B17 LUT and event-gated B16 have distinct shader terms.
- F2 dynamic source: the F2 motion profile applies to the existing scene controller; local stretch and corner activation are tied to the advancing front.

## Native-resolution pre-fix comparison

Actions run `47494006440`, exact source SHA `076a55b7b6a5d79c33487d108b734a82cf98e093`, captured real API36 Pixel 6 emulator frames at 1080×2400. The renderer identified and submitted all nine independent B02–B10 meshes with distinct source fingerprints. This verifies geometry identity and GPU submission only.

The completed frame was visually deficient: the photo perimeter retained a faint one-pixel edge, while the reference shows broad, separated waterlight, corner loops and local glints. In `KF01_ORB_CONTACT.png` → `KF02_PERIMETER_COMPLETE.png`, mean absolute RGB delta inside the photo-edge bands measured 0.87 left, 0.54 right, 1.53 top and 1.33 bottom. B15 main's high-coverage edge is 24/640 pixels; mapping that as ribbon cross-section onto B02's 14.7px runtime width yields about 0.55px. The source contract instead declares B13/B14/B15 in live-photo normalized coordinates. The previous shader sampled them as `(perimeterArc, ribbonCrossSection)`, explaining the subpixel contribution. This establishes a concrete defect; it does not establish final post-fix visual quality.

The production shader and runtime contract now map B13/B14/B15 through the live photo frame, with B17 still sampled by perimeter arc. The exact-head API36 rerender after this repair is pending. Refraction, per-resource framebuffer ablation, mapped-geometry error and the hardware-device visual result remain `NOT_MEASURED` until their evidence is captured. `F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16.
