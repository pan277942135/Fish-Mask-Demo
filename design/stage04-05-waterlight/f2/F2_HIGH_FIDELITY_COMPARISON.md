## Current checkpoint — v2.4 local candidate

The latest exact rendered comparison is v2.3 on Main `b1e00e0b335f13d6da2aa145462bfe0690e0dc86`, Actions [47718232809](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47718232809), native artifact `16017271019`. Manual G11 fails: the regular cyan/photo edge still dominates, and the independent side bands remain too faint and too far from the target neighborhood. The v2.4 geometry candidate passes local gap tests but has not yet been rendered on API36; no visual pass is claimed.

## Latest exact-head visual diagnosis and next geometry candidate

Exact Main `b1e7581298f399b4b8458f50d64265203e4aa436`, Actions run `47711844638`, native artifact `16014637457`, production `PerimeterWaterLightRenderer`, Android API36 emulator, KF02 at 1080×2400. The capture and automated evidence verifier passed, but manual comparison against both frozen references **fails F2-G11**. The completed frame is still dominated by a regular rounded cyan B02/P01 rim. B03/B04 are independently submitted, yet visually subordinate and too far from the photo edge: mapped outside clearance is B03 25–58 px and B04 25.9–45.1 px, while the reference side-water neighborhood is approximately 0–30 px. GPU ablation confirms causal contribution but not adequate composition: B02 mean luma delta 2.321, B03 0.577, B04 0.510, P01 3.095, P05 1.195, P06 1.018, P07 0.076. These values are diagnostic comparisons, not pass thresholds.

The next local candidate (v2.3) translates the independently authored B03/B04 curves +7/−7 source X units from v2.2.1 and narrows B02 base width to 0.022 PhotoW. Existing B02-to-side-lane clearance requirements remain unchanged and pass locally. Predicted side clearance is B03 18–51 px and B04 19–38 px; therefore the next exact-head pixels still require manual review. The exact b1 frame remains the active visual evidence until a v2.3 API36 capture exists. No claim that the candidate resolves G11 is permitted.

---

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

The source generator confirms B15 is a full rounded-photo-frame mask with nested lane insets. Main `7e8571e72a6bc9b16016c65dba793bcd621779ea` maps unclamped live photo-frame UV through the main-mask centerline scale derived from its >128 source-alpha band (`[36.5, 36.5, 475.5, 603.5]` in a 512×640 texture); B13/B14 remain on independent local `(s,u)`. This exact-head API36 capture raised the perimeter probe from 12.46% to 100% coverage and removed the unlit arc, but the visual remains far from the reference: mean local luma delta is 8.70, only 29.02% of samples reach delta 10, and manual review shows a thin pale-cyan rounded frame rather than the reference's separated wide strands, visible corner loops, jade/gold traces and glints. The successful coverage metric therefore diagnoses support only and is not a high-fidelity pass.

### Exact-head API36 evidence — Main `7e8571e`

- Native frame: 1080×2400 at density 420; the production visual test reached its receipt-gated KF02 frame.
- All nine B02–B10 mesh IDs and distinct source geometry fingerprints were present in the completed draw receipt. This establishes identity/submission, not independent pixel contribution.
- KF02 probe: perimeter support `1.0`; longest unlit arc `0.0`; mean local luma delta `8.7020`; fraction reaching the legacy diagnostic contrast delta 10 was `0.2902`.
- Manual image inspection rejects high-fidelity: source paths still read mostly as a regular frame; the screenshot lacks the reference's broad, separated, flowing perimeter strands and readable corner/green/gold layers.
- The current F0-derived B02 path is a near-uniform rounded rectangle; B03/B04 are narrow side curves; B05/B06 reuse a rounded-frame trajectory. Preserve these originals and create explicitly versioned photo-local derivatives for the visual corrections. Corner meshes also need event-local B16 coverage so the rounded-frame B15 mask does not cut away the loop portions.
- The run's full-flow chain, real species result, final action frame and diagnostics ZIP passed, but the Inspector UI case timed out because its Compose test clock did not advance. A local test-clock repair now compiles and the local 123-test suite passes; hosted verification is pending.

`F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16. Refraction strength, per-resource framebuffer contribution, mapped-geometry error, GPU-specific memory and per-frame GPU timings remain unmeasured. The visual-only Main 7e result is retained as a diagnostic and is not called high fidelity.


## Latest hosted checkpoint — Main `a707a5f`

Run `47508853297` exact Main API36 native-resolution output is the same diagnosed pre-derivative appearance: 100% sampled perimeter support, zero unlit arc, mean local luma delta `8.7020`, and `29.02%` of samples reaching the legacy delta-10 threshold. It remains a thin pale-cyan regular frame and fails the F2 visual hard gate. The run passed real classifier and full-flow runtime jobs, but its Inspector test failed because it expected B02 unselected at initial entry while production semantics show B02 selected.

The current source revision `F2.1-reference-derived-v1.1` has distinct, editable B02–B10 curves, localized B05/B06, and explicit source-landmark correspondence. Local geometry tests and full JVM/AndroidTest compilation pass. The a707 screenshot does not include these derivatives; no claim is made about their runtime visual result until the exact-head API36 rerun.

The current source revision also records controller-generated motion milestones with monotonic scene-clock values so the next hosted run can measure event timing instead of treating contract defaults as measurements. The a707 metrics above remain the last real hosted visual evidence and are unchanged by this instrumentation.

## Exact-head native evidence — Main `e91d59e`

Actions run `47530462353` rendered the current F2.1-derived B02–B10 assets on the API36 Pixel 6 profile at 1080×2400 and reported all nine independent mesh IDs with distinct source fingerprints. This confirms geometry compilation and production draw submission, not high-fidelity appearance. The Inspector baseline and B02/P01 controls worked, but the test failed before framebuffer ablations; therefore no pass contribution is proven for B13, B14, B15, B17, corner loops, or individual shader passes.

The KF02 diagnostic probe measured 90.68% edge support, a 4.57% longest unlit arc, mean local luma delta 4.104, and only 8.47% of probes at the legacy luma-delta-10 threshold. These F1-style support/contrast metrics are diagnostic only. Manual review of the current native contact sheet still shows a faint narrow perimeter line, without the reference's broad separated water ribbons, corner loops, emerald threads and local sparkle. F2 high fidelity remains **FAIL**.

The Inspector scroll failure provided a separate test-driving root cause. The 1080×2400 root and `Rect(240,26,1054,2374)` panel viewport were correct, but a fully clipped Wireframe semantics node reported `boundsInRoot=Rect.Zero`. The helper treated its zero center as a control above the viewport and swiped downward. The local retry now uses `SemanticsNode.positionInRoot` plus `size` to derive the un-clipped target center; it has compiled locally but has not yet run on API36.


## Exact-head API36 recheck — Main `3dc41a2`, run 47546597850

The new native KF02 frame is on the current F2.1-derived B02–B10 source set. Re-running the existing probe against KF01/KF02 yields support `0.906755`, longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `0.084681` fraction at diagnostic delta 10. These are diagnostic values, not a high-fidelity gate pass. Manual review of the 1080×2400 KF02 shows a thin, low-contrast rounded frame, without reference-like separated bands or readable loop geometry.

The capture reached a genuine C50 contour-progress receipt but the host decor-window commit tracker stalled on an otherwise static window; the test then stopped after 2.5s. The same native job's Inspector evidence transfer failed before any framebuffer ablation. Artifact `15944498089` retains the partial frames and Logcat. Production path/material changes are not inferred from this failed Inspector; the next exact-head run must validate the host-frame request and shell-owned staging, then capture actual resource/pass contribution pixels. F2 high fidelity remains **FAIL**.

## Exact Main `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` hosted checkpoint — run 47567783152

- Exact-head Basic/JVM/ARM64 Debug APK, API36 four-photo real-model classifier, production R1-R4 runtime, and F2 evidence packaging passed. Native visual/Inspector instrumentation failed; exact source artifacts: ARM64 APK `15952667609`, classifier `15953147487`, production runtime `15952204841`, native visual `15954090695`.
- API36 GPU ablations passed for B02-B10 and P01-P08, including independent mesh identities, B15 zero coverage/gap behavior, and texture/material contribution checks. The Inspector test then failed at its profile export assertion because the test attempted to parse empty clipboard text; production exports a JSON document through `CreateDocument`.
- The full-resolution visual test stopped at C50 after a real contour draw receipt when the DecorView frame observer did not report a newer host commit within 2.5s. Device logs show 201- and 300-frame Choreographer skips. The application runtime still completed recognition/result flow in its separate production job.
- Native KF02 remains visibly below reference: support `0.84158` (diagnostic), longest gap `0.06898`, mean local luma delta `4.29667`, and `9.90%` at delta 10. Manual review rejects high fidelity.
- Local repairs use a 100ms hardware-frame probe then a receipt-timed native screenshot, validate contour pixels at C25/C50/C75/C100, and test the real CreateDocument output. A bounded P04 specular-emission candidate is also in the local diff and has not been rendered by Actions. AndroidTest compilation and runtime-contract verification pass. A forced focused `F2RuntimeContractsTest` rerun passed; Gradle printed its existing missing `app/google-services.json` warning, and no placeholder was added.
- APK artifact `15952667609` is an intermediate 71,011,494-byte ARM64 build from `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` and predates the current local changes. No final APK or F2 high-fidelity pass is claimed. Issue #2 remains OPEN; `USER_DEVICE_QA_PENDING` remains separate.


## Exact Main `d648da7312caccf80d0bb567828aa98bddae69d2` hosted checkpoint — run 47573060594

The Basic/JVM/ARM64 build, 125-test JVM/Robolectric suite, API36 four-photo classifier, production R1-R4 flow and diagnostic ZIP verification passed. The native 1080×2400 visual job captured receipt-gated C25/C50/C75/C100 fish-contour pixels, but the Inspector failed at B08 mesh localization. Its B08-off screenshot visibly contains the translucent Inspector while the no-panel baseline does not, so the out-of-region delta is invalid evidence for B08 production contribution.

The native KF02 shows a faint narrow perimeter and corner curls that remain too regular and delicate compared with the frozen reference. Diagnostic support was 0.86394, longest unlit arc 0.07136, mean local luma delta 4.93141, and 13.56% of samples at delta 10. These values are not a high-fidelity pass. The P04 edge-emission candidate changed these diagnostics modestly but did not close the shape/material gap.

A local v1.3 source revision now changes B02/B03/B04 and B07-B10 using seven independently authored paths while preserving the v1.1/v1.2 SVGs and records. Its source-only preview demonstrates curve layout only. The v1.3 runtime frame, B08-B10 pixels, P01-P08 ablations and full Inspector export/isolation behavior are pending exact-head API36; F2-G11 remains FAIL.

## Exact Main `a95ae46` visual review and v1.4 candidate — 2026-12-05

Actions run `47578347072` completed all jobs at exact Main `a95ae46d5c9cb6ba0eaf6ec0b76b7d55f71b8414`. The hosted native-resolution KF02 screenshot is in artifact `15958355592` at 1080×2400. Manual review still fails: the perimeter reads as a thin, regular rounded frame and does not match the references' separated side water ribbons and distinct flowing corner forms. Diagnostic edge support is `0.859657469`, longest unlit arc `0.046622265`, mean local luma delta `5.777778877`, and `14.2721%` of probes reach delta 10. These diagnostics do not replace visual judgment.

The exact a95 run did pass all B02-B10 mesh ablations, P01-P08 material ablations, B15 zero-coverage/gap checks, full Inspector wireframe/control-point/profile/reset/close/isolation flow, native contour captures, four-photo classifier, production R1-R4, and diagnostics ZIP verification. Those contribution and behavior checks are not a visual high-fidelity pass.

The local v1.4 source candidate preserves prior derivative histories and changes B02, B03, B04, and B07-B10. B03/B04 sample the authored B15 secondary lanes by anchoring coverage X to the corresponding live photo edge and applying the measured signed 9.5 texture-pixel offset. Live Y and real B15 alpha remain in use. This avoids aspect-sensitive remaps, but v1.4 is only source/test verified; it has not been captured on API36. Keep F2-G11 FAIL pending exact-head runtime comparison.

## Exact-head API36 visual review — Main `dd61ce010ad4a5ad1099bb34eb41803f3d575b69`

Actions run `47585185516` completed all five exact-head jobs. Classifier, same-session production R1–R4, Result Handoff, diagnostic ZIP verification, Inspector flow, B02–B10 mesh ablations and P01–P08 pass ablations passed. Native artifact `15961176011` includes the real 1080×2400 KF02 screenshot and framebuffer reports. Manual review still **FAILS** F2-G11: the frame reads as a thin pale regular photo edge; side ribbons do not separate strongly enough; the upper curls are fine and overscaled relative to the reference's short, local water curls and bright water strands.

The ablation means are low in the selected ROIs (B03 0.5618, B04 0.5454, B07 0.4690, B08 0.6282). The production pixel support and shader effects are real, but these averages do not establish reference-level appearance. Diagnostic edge support is 0.88344, longest unlit arc 0.07326, mean local luma delta 7.86952, and delta-10 fraction 0.37393. These are retained for trend diagnosis and are not a high-fidelity score.

## Local v1.5 geometry / v1.6 material candidate

The new source candidate replaces the fixed 17-cycle width oscillation with contract-authored nine-knot profiles sampled over each independent curve, makes B03/B04 side paths broader and differently curved, keeps B02 photo-edge anchored, and reduces the four v1.4 corner-loop footprints. It retains B05/B06 paths and the aspect-invariant B15 secondary-lane mapping. The v1.6 profile increases supported ICE body/secondary/corner alpha only within the task ranges and frozen F1 caps and adjusts the cross-section P04 highlight within the validated emission limit.

These edits are source and contract candidates until an exact-head API36 production capture runs. G11 remains **FAIL**. The next evidence needed is KF02 plus B02-B10/P01-P08 framebuffer ablations from the new Main SHA, followed by another manual ROI comparison. No source-only preview or software test can claim visual fidelity.

## Exact Main `e42a920` native review and v1.9 material candidate

Run `47604742656` completed the exact Main native-resolution renderer capture and all B02–B10/P01–P08 framebuffer ablations. Manual KF02 review still **fails** G11: the production water ribbons read pale and narrow compared with the bright cyan layered strands, separate green/gold filaments, and mixed-color corner loops in the reference. The real B15 zero-coverage/body-off frames are identical; B02 zero coverage changes 27.81% of the left-edge ROI with mean luma delta 9.82. Yet B03/B04 average only 1.04/0.88 luma levels in their target ROI, B05/B06 0.58/0.59, B14 changes 1.23% of perimeter samples, and P04 averages 1.79 luma levels. Thus the issue is weak material appearance rather than an absent production draw.

The unhosted v1.9 candidate uses the frozen SVG stroke colors for B02–B06, assigns the source-gold B07/B10 loops a separate corner material while B08/B09 remain cyan, raises L1 base alpha to 0.35 (cap 0.38), and increases normal/Fresnel response within the validated profile ceiling. It does not change geometry widths, event progression, B15 alpha gates or business logic. This is a testable hypothesis, not a visual result; G11 remains **FAIL** until a new exact-head API36 screenshot, all material ablations, and manual reference review are complete.

## Local verification checkpoint — base Main `dd61ce010ad4a5ad1099bb34eb41803f3d575b69` — 2026-12-06

The v1.5/v1.6 candidate passes the targeted F2 contract and SVG mesh tests, the complete JDK21 JVM/Robolectric suite (125 tests in 38 XML reports; 0 failures, errors, or skips), and `:app:compileDebugAndroidTestKotlin`. The runtime contract verifier confirms synchronized design/runtime contracts and all B02-B10 source-to-GPU paths; all 17 F2 JSON documents parse, and `git diff --check` passes. These checks confirm source consistency only. The candidate has not yet been rendered by the API36 production Renderer, so G11 stays **FAIL** and visual claims remain disallowed.

## Local v1.6 geometry / v1.7 optical candidate — 2026-12-06

Exact Main `3e823b315dd5dab9b74c240234117addb80de66d`, Actions run `47590337927`, completed the v1.5 B02-B10 production render and all mesh/material ablations. Manual KF02 review still rejects high fidelity: B03/B04 each changed only about 11.5% of their target ROI with mean luma delta near 1.05, B14 affected 1.28% of perimeter samples, and the L4 particle resource changed 0.25% of its sampled target. These are evidence of weak visual contribution, not evidence that those passes are absent.

The local v1.6 geometry candidate changes only B02-B04: it increases unequal low-frequency main-edge excursions, gives left/right exterior ribbons larger distinct wave cadences, and widens their independently authored mesh profiles. B05/B06 F0.2 paths and B07-B10 v1.5 corner paths remain intact. The v1.7 material candidate shifts the secondary water toward a more separated cyan, raises emerald/gold use within frozen alpha caps, strengthens B14/P04 local edge glints and refraction, advances existing flow faster, and adds two deterministic perimeter droplets per side. The existing photo hairline and outer shadow are reduced so the live B02 mesh, rather than a static white frame, defines the edge. No full-frame bloom, model, recognition, layout, or Orb change is included.

`F2_DERIVED_GEOMETRY_COMPARISON_V1.6.png` and `F2_DERIVED_GEOMETRY_SOURCE_ONLY_PREVIEW.png` are source-only geometry drawings. They do not show the shader, transparency, animation, B15 gating, GL sampling, or production result. The targeted contract/compiler/controller tests and AndroidTest Kotlin compilation pass after repairing a stale B03 path-edit fixture. Full `:app:testDebugUnitTest` completed successfully: 126 tests across 38 XML reports, 0 failures, 0 errors, 0 skipped; `:app:compileDebugAndroidTestKotlin` also passed. Exact-head API36 production capture and manual KF02/ROI review remain pending, so G11 remains **FAIL**.

## Exact Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8` — run `47611301447`

The native 1080×2400 KF02 in artifact `15971874047` is from the production Renderer at 420 dpi; the comparison panel is the frozen KF02 reference crop. It does not yet meet the reference's visual structure. The actual image shows a continuous pale cyan outline, tightly repeated corner spirals and little independently legible jade/gold filament. The reference panel has brighter localized star points, visibly separated curved water strands, mixed local color and looser corner motion. This is a qualitative manual review of the collected images, not a handset acceptance.

Diagnostic values were support `0.962892`, longest gap `0.009039`, mean local luma delta `12.7151`, and `62.4643%` of edge samples at delta 10 against a diagnostic comparison fraction of 80%. The exact b414 Inspector report proves B15-zero equals P01-off and all B02-B10/P01-P08 ablations execute; B05/B06 and P05/P06 remain low in mean target ROI contribution. Therefore **F2-G11 remains FAIL**. Current local v1.10 motion candidate changes the spatial phase coordinate only and has not been captured by API36.


## Exact Main `c676286667b3f375a1559c0f56596d4fc682f733` visual review — run `47614594587`

Exact-head hosted build, four-photo classifier, production R1-R4 and native visual/Inspector capture all ran. The visual job's final check rejected C25 because it required gold at every contour step: C25 has 2,071 changed blue-or-gold pixels and zero gold, with gold first present at C50 (2,642 pixels). The per-stage color threshold was corrected and the same exact c676 evidence now passes the automated screenshot verifier. This corrects a test assumption only.

Manual native KF02 review still fails G11. The complete perimeter looks pale and regular, the four curls remain tightly symmetric, and the separate emerald/gold strands are too weak. The exact-c676 framebuffer report proves the draw and texture contributions, not reference fidelity.

The local candidate now addresses a confirmed shader behavior: `uCoverageComplete` selected a full-path reveal indefinitely. A new motion-contract v1.3 keeps the logical front complete for event/endpoint correctness while applying flowing local-energy intervals to B02-B04 on their own normalized source arcs; B15 coverage remains multiplicative and event bloom remains separately gated. Derived geometry v1.7 replaces the repeating B02-B04 excursions with wider non-periodic turns while retaining B03/B04 outside the frozen photo bounds. These source changes are not yet hosted or visually reviewed; G11 stays **FAIL** until the exact-head production screenshot is compared again.


## Exact Main `9d797e6da091ac3e07fa25abb8e0d9db6bb04fd9` — run `47652627952`

The exact 1080×2400 native KF02 was manually reviewed from visual artifact `15989499530`. It still **fails F2-G11**: the border reads as a thin, almost uniform cyan line. It lacks the reference’s readily separated water strands, saturated green/gold filaments and localized glints. B02–B10 independent meshes and P01–P08 all passed GPU ablations, but these prove real draw contributions only. P04’s mean local luma delta was 5.015; P05/P06 were 0.264/0.215; P07 was 0.0288. B15 zero coverage matched body-off exactly.

Candidate `fc14cfc19dd0adc3c5913a08e2a18eace756cc66` responds to those measured weak lanes: B03/B04/B05/B06 cross-sections are wider but remain independently mapped to their authored B15 support; emerald/gold albedos are more distinct; P05/P06 gains increase to 0.46/0.52 under new shader/contract bounds; local refraction scales increase; B11 atlas star sprites gain a small glint core/cross and two additional mid-side glints are gated by real side propagation progress. The candidate passed 128 local JVM/Robolectric tests, AndroidTest Kotlin compilation, runtime contract verification and diff checks. Exact-head API36 run `47657642299` is in progress; no candidate visual result is inferred yet.

## Exact fc14 Main checkpoint and local F2 v2.4/v1.11 candidate — 2026-12-06

Exact Main `fc14cfc19dd0adc3c5913a08e2a18eace756cc66`, Actions run `47657642299`, passed all five jobs. The native 1080×2400 production KF02 still **fails F2-G11**: photo water remains a regular cyan outline, and separate jade/gold strands and localized glints remain too weak. B05/B06 target-ROI deltas were 2.294/2.071, P05/P06 were 0.468/0.456, and P07 was 0.029; these measurements are diagnostics, not visual acceptance. The run did pass real same-session R1–R4/Result Handoff, 4/4 classifier, Inspector/33 ablations, ARM64 packaging and evidence collection. Artifacts: APK `15991223217`, runtime `15991511615`, native `15991733130`, evidence `15991603547`, classifier `15991701716`, JUnit `15990659265`.

The next local candidate bounds body alpha and refraction to the F2 search ranges, widens independent B02–B06 support, raises P05/P06 emission only to the existing shader bounds, enlarges gated glints, and leaves receipt, B15-zero, recognition, and renderer ownership unchanged. The first test run caught only stale test expectations for the prior alpha values; after updating those assertions, the full local suite passed 128/128 tests in 38 reports, AndroidTest Kotlin compilation, F2 contract verification, JSON asset parity and `git diff --check`. Candidate code is not yet in the exact-head Actions run. No visual pass is claimed; G11 remains FAIL and G15 `USER_DEVICE_QA_PENDING`.

## Exact Main `ed6b7e1` native comparison — Actions `47663114698`

Manual inspection of the production `KF02_PERIMETER_COMPLETE.png` against both frozen references still fails F2-G11. The capture shows the photo's own white edge plus a pale cyan line that tracks a rounded rectangle along most of the frame. The references place several more separated water ribbons outside the photo edge, with unequal curved turns, clearly differentiated emerald and gold strands, and brighter localized glints. The current corner curls exist and the source paths are independently rendered, but the completed image still combines them into a regular outline.

Framebuffer ablations demonstrate independent causal contributions, not enough visible separation: B05/B06 target-region mean luma deltas are 3.849/3.432, while P05/P06/P07 are 0.868/0.827/0.054. The local water layers also retain a 0.30 post-propagation floor. The next candidate changes this floor to 0.06 so overlapping B02-B04 residuals do not fill gaps between their local energy windows. Exact candidate capture and comparison remain pending; `visualClaimsAllowed` stays false.

Native probe metrics (support 0.748335, longest gap 0.034253, mean local luma delta 17.1263, fraction at delta 10 0.5742) remain diagnostics only and are not used to pass the visual gate.


## Exact Main `64503b2a07929d1dd92301778de54a5dd415305c` native comparison — Actions `47674627370`

The production frame was reviewed against both frozen 941×1672 references. G11 remains **FAIL**: its photo edge reads as a pale regular rim; the upper-left corner loop has only a dim center point where the references show a bright, localized star; the separate side strands still lack enough visual separation. B02-B10 all have unique production fingerprints and ablation output, so a submitted mesh is not being treated as appearance proof.

The native B11 ablation changes 0.666% of perimeter probe pixels with mean luma delta 0.0684; P07 mean delta is 0.0805. Exact shader source inspection found that direct-display B11 atlas/glint color was sent through the legacy HDR shoulder (`1.0 → 0.6897`) before alpha blending on the pale scene. The local v2.6 candidate clamps only this B11 display-referred lane; exact-head API36 confirmation is pending. If the star improves but ribbon geometry remains regular, continue with the independent B02-B06/B07-B10 geometry and support correction. Diagnostic pixel metrics remain non-gating.


## Exact Main `fe3ffdda44dd80f0cf590745775a3694203bb4dc` — v2.1 geometry review and v2.2 width candidate

Run 47692091172 produced the native 1080×2400 production KF02 in artifact 16006631136. Manual review remains **FAIL**: the continuous main photo-water body reads as a regular rim and visually outweighs the independent side ribbons. Framebuffer ablations measured B02 mean target delta 3.1468 over 18.14% changed pixels, B03 0.2795 over 3.34%, and B04 0.7821 over 7.49%. P01 mean local delta is 3.9647. These measurements describe material/geometry influence and are not visual scores. B15 zero-coverage equals P01-off exactly.

Runtime geometry receipts map B03 control points to x=25.4–58.4 px against the 102.6 px photo edge, and B04 to x=1051.3–1070.5 px against the 1020.6 px photo edge. Existing P10 inter-ribbon gaps are only 5.22/5.8 reference units. Moving or widening either secondary mesh is therefore deferred until a new geometry calculation proves a positive transparent gap.

The local v2.2 trial restores B02 base width from 0.038 to the F0 source width 0.028 PhotoW. Source SVGs, B03/B04 paths, materials, event timing and B15 gates remain unchanged. Candidate-only; exact-head API36 visual evidence is pending and G11 remains **FAIL**.


## Local F2 v2.2.1 gap-preserving side lanes and zero-edge body mask — based on Main `78f44cf`

Exact Main `78f44cf71d1de449c714d2a8b7476c056780859c`, Actions `47703922786`, produced a native 1080×2400 KF02 reviewed against both frozen 941×1672 references. Manual G11 still fails: a rounded B02 rim dominates and B03/B04 water is weak. The previous B03 mapped controls were 44–77 px outside the photo edge and B04 31–50 px outside; B03/B04 ablations changed 3.34% / 7.49% of their target ROIs, with mean luma deltas 0.2795 / 0.7821. This indicated weak geometry/material contribution, not a missing production draw.

The first inward attempt (`B03 +39`, `B04 -20` source X units) improved photo proximity but failed the frozen mesh-gap test: B03 positive clearance was 61.818% and 5 px transparent-gap coverage 30.909%. I preserved those acceptance thresholds and re-derived the paths to `B03 +20`, `B04 -5`; the unchanged independent-mesh test passed both paths. The active widths use source-authored `0.014 / 0.013 PhotoW`; B15 and local activation remain untouched.

The P01 shader no longer carries an alpha floor at the strip edges. `bodyCrossSection` now mixes the contract's `edgeBodyFloor=0` with the body envelope computed from `innerFadeEndU=0.12` and `outerFadeStartU=0.74`; the Renderer binds these contract values. This keeps appearance controls in the F2 material contract and leaves all event/recognition/Orb behavior unchanged.

Local checks pass: 130/130 JVM/Robolectric tests, AndroidTest Kotlin compilation, F2 runtime verifier, contract mirror parity, 180 runtime assets / 4 models, APK manifest Python tests 3/3 and whitespace checks. This is not a production visual result. Run exact-head hosted API36, collect native KF02 and all B02-B10/P01-P08 ablations, then manually judge against the two references. **G11 remains FAIL pending that capture; G15 remains `USER_DEVICE_QA_PENDING`.**

## Exact Main `b063315109405b6986f6cba97478a9a0202546db` — Actions `47725606919`

Manual review of the exact-head 1080×2400 KF02 against both frozen 941×1672 references still **fails G11**. B03/B04 are present in the left/right target regions, but remain faint and visually merge into the regular cyan/photo edge. Same-session GPU ablations report B03/B04 mean absolute luma deltas `0.6778`/`0.5836`; these are contribution diagnostics, not a visual pass.

The exact source mapping shows the secondary-water runtime albedo was darker than the authored B03/B04 SVG stroke `#34D9EC`. Local v2.7 restores the source color in the shared secondary-water material. Its source tests pass; the v2.7 production pixels remain unverified until an exact-head API36 capture is manually compared. `visualClaimsAllowed` remains false.

## Exact Main `2565f379861d25b9aa99c78061b63c2b33e39822` — KF02/KF03/KF04 manual review

Native artifact `16025739521` is exact-head and contains the production KF02, KF03 and KF04 frames at 1080×2400. Compared side by side with both frozen 941×1672 references, KF02 B03 on the left remains a faint cyan stroke with a short green section, and B04 on the right is a narrow cyan trace close to the rim. The reference has separate, wider water bands, locally bright bends and more visible color separation. KF03–KF04 have real branch-start, draw and arrival receipts, but the rendered connection remains a thin, low-contrast cyan/gold hairline at full-frame size. Event execution is proven; perceptual continuity is not. **G11 FAIL.**

The exact same-session runtime records contact and branch timing, but they come from the API36 Mesa llvmpipe emulator and are not evidence of Huawei performance. The same-session split event is absent (`NOT_MEASURED`). The `full_flow_receipts.json` end-state contact snapshot has a later timestamp than the direct contact-onset event, so only the direct event-log onset value is used for the interim timing ledger.

The local source candidate increases only B03/B04 post-propagation visibility within the authored B15 mask and enlarges the existing fish-branch water/gold cross-sections. It has local tests but no exact-head production pixels yet. No visual claim is allowed until its own KF02/KF03/KF04 frames are compared against both frozen references.
