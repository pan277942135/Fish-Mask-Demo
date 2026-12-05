# F2 High-Fidelity Comparison

## Reference evidence

`F2_REFERENCE_ROI_MEASUREMENTS.json` and `F2_REFERENCE_ROI_ATLAS.png` describe the two original 941×1672 composite references and ten review regions. Photo bounds are an estimated manual trace; individual water alpha, IOR, normal amplitude, refraction strength, and particle depth are not directly observable in the flattened images.

## F1 → F2 implementation comparison

- F1: six layer strips shared the analytical perimeter centerline; B02–B10 path-specific GPU geometry was not submitted.
- F2 source: nine independently compiled SVG paths (B02–B10), independent mapped meshes, per-path VAO/VBOs, per-path fingerprints, and separate logical activation projection.
- F2 source: B15 coverage multiplies water-body alpha; B13 flow, B14 normal, B17 LUT and event-gated B16 have distinct shader terms.
- F2 dynamic source: the F2 motion profile applies to the existing scene controller; local stretch and corner activation are tied to the advancing front.

## Native-resolution pre-fix comparison and UV correction

Actions run `47494006440`, exact source SHA `076a55b7b6a5d79c33487d108b734a82cf98e093`, captured real API36 Pixel 6 emulator frames at 1080×2400. The renderer identified and submitted all nine independent B02–B10 meshes with distinct source fingerprints. This verifies geometry identity and GPU submission only.

The completed frame was visually deficient: the photo perimeter retained a faint one-pixel edge, while the reference shows broad, separated waterlight, corner loops and local glints. In `KF01_ORB_CONTACT.png` → `KF02_PERIMETER_COMPLETE.png`, mean absolute RGB delta inside the photo-edge bands measured 0.87 left, 0.54 right, 1.53 top and 1.33 bottom. Manual review of the completed screenshot likewise found no readable side-band contribution. The earlier explanation that the authored B13/B14/B15 textures were photo-frame maps was incorrect and is superseded: F0.1's generated B15 masks are local ribbon coverage textures, and F2 V1.1 defines each ribbon's material coordinates as independent curve progress `s` and cross-section `u`.

Main `b4aaee7` carried authored curve progress as a separate per-vertex attribute and sampled B13/B14 using phase-shifted local `(s,u)` and B15 using unshifted local `(s,u)`. Exact-head API36 run `47501767816` passed the real R1–R4 receipt chain and captured 1080×2400 frames, but its KF02 still failed visual contribution: measured perimeter coverage was 12.46%, mean local luma delta was 1.44, and only 3.09% of sampled edge points reached the 10-level contrast floor. Manual review shows a faint outline without reference-like separated waterlight. This rejects the direct B15 `(s,u)` mapping despite its valid draw receipts.

The source generator confirms B15 is a full rounded-photo-frame mask with nested lane insets. The current correction maps unclamped live photo-frame UV through the main-mask centerline scale derived from its >128 source-alpha band (`[36.5, 36.5, 475.5, 603.5]` in a 512×640 texture); B13/B14 remain on independent local `(s,u)`. Each B15 lane retains its authored inset, and zero texels still multiply body alpha to zero. This correction is source-reviewed but has not yet been rendered on API36. Refraction, per-resource framebuffer ablation, mapped-geometry error and HUAWEI device results remain `NOT_MEASURED`. `F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16.
