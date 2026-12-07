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

## Native-resolution visual audit — source SHA `076a55b7b6a5d79c33487d108b734a82cf98e093`

The API36 native-resolution run `47494006440` captured real 1080×2400 production frames. B02–B10 had distinct source IDs and geometry fingerprints and were submitted by `PerimeterWaterLightRenderer`, but the completed frame showed only a faint edge and no readable multi-layer waterlight. A pixel comparison between `KF01_ORB_CONTACT.png` and `KF02_PERIMETER_COMPLETE.png` found mean absolute RGB deltas of 0.87 on the left edge, 0.54 on the right, 1.53 on the top and 1.33 on the bottom. The left/right control regions away from the photo changed by 0. These values diagnose weak contribution; they are not a visual pass threshold.

### RC-07 — Photo-space maps sampled as ribbon UVs

**Status:** SUPERSEDED. The proposed photo-frame UV repair in commit `50aa2e2` was not the correct coordinate interpretation. The post-fix API36 capture still showed no readable perimeter contribution (mean RGB delta across the side bands was below 0.08), so the hypothesis was rejected rather than treated as a pass.

| Item | Evidence | Status |
|---|---|---|
| Earlier coordinate-space assumption | The then-current F2 shader contract declared B13/B14/B15 as photo-frame normalized maps. | SUPERSEDED; contradicted by the frozen F0.1 generation semantics and F2 V1.1 `s/u` material coordinates |
| Previous production sampling | The F2 branch passed `(vLoopU, 1-u)` to B13, B14 and B15, treating photo-space images as arc-length/cross-section textures. | CONFIRMED |
| Resulting B15 support scale | B15 main has a 24/640-pixel high-coverage edge band. Applied to the 14.7px B02 mesh width at 918px photo width, that band maps to about 0.55px and becomes subpixel. | CONFIRMED |
| Runtime impact | The preceding API36 frame comparison shows near-zero mean RGB changes along most side support despite successful mesh draw receipts. | CONFIRMED |
| First repair attempt | The production shader derived photo-frame UVs from `gl_FragCoord`; B13/B14/B15 selected those coordinates. | REJECTED by the next API36 pixel comparison; source remains part of history, but its coordinate contract is corrected in RC-08 |

### RC-08 — B15 authored local coverage sampled in photo coordinates

| Item | Evidence | Status |
|---|---|---|
| B15 coordinate semantics | The frozen resource generator builds each 512×640 L8 mask as an authored rounded-rectangle coverage field; F0.1 says to follow live local UV/arc-length, and F2 V1.1 defines `s` as independent curve progress and `u` as cross-section. | CONFIRMED |
| Why the photo-space sample vanished | The B15 mask has black gutters outside its authored local border. Sampling it with clamped screen/photo UV at the runtime photo edge reads those gutters; strict multiplicative coverage therefore drives the water body to zero along most perimeter geometry. The near-zero side-band pixel deltas on exact Main `17620f8` corroborate this. | CONFIRMED |
| Correct mapping | F2 carries authored per-mesh curve progress separately from logical perimeter activation progress. B13/B14 sample phase-shifted independent `(s,u)` material UV; B15 samples the same local curve/cross-section coordinates without phase shift so its authored end taper and coverage gaps remain intact. | IMPLEMENTED; exact-head API36 render pending |
| Compatibility | The shared F1 perimeter mesh keeps its previous logical progress and closed-loop coordinates; it writes the added curve-progress component at the expanded vertex stride. Recognition, models, thresholds and session receipts are unchanged. | SOURCE REVIEWED; hosted regression pending |

### RC-09 — B15 rounded-photo mask collapsed into ribbon cross-section UV

| Item | Evidence | Status |
|---|---|---|
| Authored B15 shape | The reproducible generator creates each B15 map as a full 512×640 rounded-rectangle outline; its four lanes use insets 0/10/16/22px and outline widths 24/12/11/7px. | CONFIRMED |
| Exact-head outcome | API36 run `47501767816` captured 1080×2400 production frames at exact Main `b4aaee76280d42c3ab25d5ed2669f0cc0776baa2`. The KF02 image still had only a faint edge; perimeter coverage measured 12.46%, mean local luma delta 1.44, and 3.09% of sampled edge points reached the 10-level contrast floor. | CONFIRMED VISUAL FAILURE |
| Failed mapping | Sampling the full photo-frame outline as direct `(independentCurveProgress, ribbonCrossSection)` UV places its narrow white border on only the ribbon cross-section extremes and curve endpoints. Geometry submission and receipt completion did not prove visible contribution. | CONFIRMED |
| Corrected mapping | B15 now uses unclamped live photo-frame UV remapped to the authored main-mask centerline with scale `[439/512, 567/640]`; lane source masks retain their nested authored insets. B13/B14 keep independent local `(s,u)` flow/normal coordinates. Zero B15 texels remain a strict zero body-alpha gate. | IMPLEMENTED; API36 RERENDER PENDING |
| Boundary handling | UVs are not clamped before the coverage lookup. The source mask remains `CLAMP_TO_EDGE`, so sufficiently distant fragments sample the black gutter; the photo edge itself maps to the authored white centerline. | SOURCE REVIEWED |

The flat reference images do not reveal an exact refraction coefficient or alpha ground truth. The B15 photo-frame remapping is a source-geometry interpretation that must be judged on the next exact-head API36 image; no F2 visual pass is claimed until that capture is manually reviewed.

### RC-10 — Full B15 support still reads as a uniform frame

| Item | Evidence | Status |
|---|---|---|
| Exact-head B15 remap | Main `7e8571e72a6bc9b16016c65dba793bcd621779ea`, API36 run `47504895700`, native 1080×2400 KF02. The probe reports coverage 1.0 and no unlit arc, while mean local luma delta is 8.702 and only 29.02% of samples reach delta 10. | CONFIRMED |
| Qualitative result | Manual inspection of `KF02_PERIMETER_COMPLETE.png` shows a thin pale-cyan rounded frame with faint hairline traces; the reference has broader separated water ribbons, visible corner loops, jade/gold filaments and local glints. | CONFIRMED VISUAL FAILURE |
| Source-geometry limitation | The active B02 source path is a single near-uniform rounded rectangle; B03/B04 are narrow, nearly side-parallel curves; B05/B06 follow the same rounded-frame route. Unique IDs/fingerprints prove identity, but do not supply the missing reference-like undulations and separation. The corner loop bodies are also multiplied by the frame-aligned B15 mask, which suppresses portions outside that narrow mask. | CONFIRMED FROM SOURCE; GPU CONTRIBUTION OF EACH CAUSE NOT YET ISOLATED |
| Next repair | Preserve original F0/F0.2 SVGs and create versioned derived paths with photo-local offset/curvature tied to the measured reference ROIs. Give corner loops an event-local B16 support path while retaining strict B15 body coverage on perimeter ribbons. Validate each B02–B10 and material pass through real framebuffer ablations. | REQUIRED; NOT IMPLEMENTED |

### RC-11 — Inspector test held the Compose scene clock

| Item | Evidence | Status |
|---|---|---|
| Test-time failure | Exact Main `7e8571e...` Inspector test remained in PLAYING for 900,000 ms. Logcat showed detection, classifier, SlimSAM, mask and contour work completing; Compose test-clock advancement was absent while the test polled with `Thread.sleep`. | CONFIRMED TEST-HARNESS FAILURE; NOT A PRODUCTION CRASH |
| Repair | The local instrumentation test now advances the Compose test clock once per state poll and captures baseline/tuned frames. Local compile and 123-test JVM/Robolectric suite pass. | IMPLEMENTED LOCALLY; API36 VERIFICATION PENDING |


### RC-12 — a707 exact-head rerun and F2.1 derivative boundary

Exact Main `a707a5f0623a533080c727e9370c35435964e7e7`, Actions run `47508853297`: the production real-model R1–R4 flow, four-photo classifier, APK, and evidence packaging passed. The native-resolution visual job reached its Inspector case and failed at the old assertion that expected B02 to start unselected; the actual production-backed Inspector correctly reported `[✓ B02]`. This is a UI test expectation failure, not a renderer/runtime crash.

The captured KF02 still predates the current F2.1 path set and measures 100% perimeter support, mean local luma delta 8.702, and 29.02% of samples at delta 10. Manual inspection still rejects the result as a pale, regular frame. The current source revision now contains preserved-source, versioned B02–B10 derivatives; localized B05/B06 paths; an explicit source/control-point correspondence record; and stricter local B05/B06 legal-region tests. The targeted geometry test and full JVM/Robolectric + AndroidTest Kotlin compile pass locally. These derivatives have not yet run on API36, so the hosted frame cannot be used to judge them.

Next: commit and push the repaired Inspector test, source mapping, derived SVGs and contracts to Main; rerun the exact-head hosted workflow; inspect the resulting production KF02 and Inspector exports. Keep F2-G11 FAIL until the new image and framebuffer contribution evidence pass.

### RC-13 — motion contract values lacked persisted start/end milestone timestamps

The `F2_MOTION_CURVE_CONTRACT.json` values were applied to the existing controller, but the a707 diagnostics did not persist a `TASK_RELEASE_STARTED` timestamp in the controller's scene-clock timeline. The available Orb-output and contact draw receipts were not sufficient to assert the configured 350ms event duration. The current work adds bounded, once-per-milestone `TASK_ENERGY_MILESTONE` breadcrumbs with the controller elapsed time, unified WaterWorld runtime time, progress and full session identity. A cursor API avoids copying the event list on steady-state frames. The targeted event-cursor unit test, complete JVM/Robolectric suite (124 tests) and AndroidTest Kotlin compilation pass locally. Hosted event-timestamp verification is pending; no propagation timing PASS is claimed.


## Exact Main `95aa279` visual evidence and v1.2 repair rationale

The hosted API36 ablation on Main `95aa279836db8deac3fbdcf5a7c30a1929ae4102` showed B07's localization assertion comparing raw changed-pixel counts across unequal regions: target 1,447/31,329 samples (4.62%) versus other perimeter 3,836/543,803 samples (0.705%). The target effect was about 6.55 times denser; the test incorrectly failed because the other ROI contains far more pixels. The corrected gate retains a 24 changed-pixel minimum and also requires target density >=0.5% and >=2x the other-region density.

B06's prior independent curve did not align with its actual B15 gold support after the contract's live-photo-to-authored-mask UV transform. Direct 801-point cubic sampling of the actual 512x640 B15 gold texture measured mean alpha 4.5/255 and 0% at alpha>=128 for v1.1. The versioned v1.2 B06 override is centered inside the measured gold lane; corresponding sampling measured mean 236.25/255 and 100% at alpha>=128. The new Robolectric regression builds B06 with `PerimeterIndependentMeshBuilder` and checks its actual mapped centerline against the packaged mask. The former generic 24-viewBox-unit interior bound rejected this legitimate source-mask lane, so B06 is now constrained by the stronger mask-support test and remains bounded against going outside the photo. B05 retains its previous signed-distance test.

B14 previously changed 185/63,838 edge samples (0.29%), with mean luma difference 0.0534 and maximum 4.93. Source inspection found two causes: tangent-space normal XY was added directly as screen-space XY, and the normal map did not share B13's advected UV. Production now samples B14 at the flow-advected independent-ribbon UV, projects tangent and outward components through the actual mesh basis, and consumes bounded per-contract normal-refraction and edge-highlight gains. The main photo refraction scale is calibrated from 1.4px to 4.8px at a 918px photo width. This is a local optical displacement; the actual effect remains coverage- and material-pass-gated.

Local verification on the above parent Main passed all 125 JVM/Robolectric tests (38 XML reports, zero failures/errors/skips), AndroidTest Kotlin compilation, the F2 source/runtime contract verifier, and `git diff --check`. The repair has not yet run on Hosted API36; shader compilation, GPU ablation values, native screenshots and visual comparison remain pending. The high-fidelity gate stays FAIL until that real capture is reviewed.

### RC-14 — Exterior secondary ribbons used an aspect-sensitive B15 lane remap

Exact Main `a95ae46d5c9cb6ba0eaf6ec0b76b7d55f71b8414`, Actions run `47578347072`, artifact `15958355592`: the Renderer successfully submitted the independently authored v1.3 side ribbons, but visual review still showed weak separation and an overly regular frame. The local v1.4 derivation moves B03/B04 outside the photo edge. A static normalized UV offset would vary its effective photo-normal compensation as photo width and height changed; scaling the entire offset by live height/width would also scale the fixed 9.5px B15 secondary-lane spacing.

The current candidate instead maps only the B15 coverage sample X coordinate to 0 for B03 or 1 for B04, then adds +9.5/512 or -9.5/512 texture UV. The live Y coordinate is unchanged, B15 alpha is still multiplicative, and zero-alpha samples remain zero. This is invariant to photo aspect ratio and retains the authored secondary stripe. Targeted tests and the contract verifier pass, but Shader/runtime pixels are pending exact-head API36. The a95 render remains the latest production visual evidence and still fails F2-G11.

### RC-15 — dd61 production frame remains too pale despite valid mesh/material contributions

Exact Main `dd61ce010ad4a5ad1099bb34eb41803f3d575b69`, API36 run `47585185516`, native artifact `15961176011`, captured a 1080×2400 KF02 from `PerimeterWaterLightRenderer` on hosted Mesa llvmpipe. The native frame and the reference contact sheet were manually reviewed; the F2 high-fidelity decision remains **FAIL**. The frame still reads as a thin pale rounded photo edge, with weakly separated side ribbons and corner curls that are finer and much larger than the reference swirls.

The GPU ablation report shows why contribution PASS is not appearance PASS. B03/B04 target ROI mean luma deltas are 0.5618/0.5454. B07/B08 top-corner deltas are 0.4690/0.6282. P01 water-body mean luma delta is 4.9861 and P04 Fresnel is 1.3330 over the full mesh target regions. These values span large dark/empty ROI areas and are diagnostic only; they identify weak supported color contribution, not a new pass threshold. B15 zero coverage remains exactly equivalent to P01 body-off (zero changed pixels), confirming the coverage gate is correct.

### RC-16 — periodic width modulation and oversized corner loops reduce the organic read

The v1.4 production mesh builder applied `sin(sourceProgress * 17 + resourcePhase)` to every resource's width. This creates a repeated cadence shared by all paths even though their centerlines and phases differ. The four v1.4 authored corner sources also occupy roughly 15–23% of the reference photo width, visibly larger than the compact reference corner curls. These are confirmed from the exact production SVG/control data and KF02 capture.

The local v1.5 source candidate replaces that repeated width wave with nine per-path width knots, Catmull-Rom sampled over the independent normalized arc and bounded through the authored variation. It replaces B02/B03/B04/B07-B10 using versioned paths: B03/B04 receive separate broad asymmetrical side turns; B07-B10 are reduced and retain distinct control points. B05/B06 source paths and geometry versions remain unchanged. The v1.5 candidate has local source/contract checks; no exact-head render claim is made until the hosted API36 capture.

### RC-17 — material profile was below the frozen reference's readable water edges

On dd61 the real body, Fresnel, flow, normal, LUT and event-local passes execute, but the final cross-section and side strand contribution is subtle against the underwater display-space background. The next candidate raises only bounded supported contributions: ICE body base alpha 0.30 (cap 0.35), secondary/corner base alpha 0.28 (cap 0.32), and P04 highlight gains within the existing profile validation ceiling. The F1 frozen L1/L2 caps and strict B15 zero-coverage semantics remain in force. This material revision is versioned as v1.6 and still requires production framebuffer review; it is not evidence that G11 passes.

### RC-18 — B15 coverage followed the shared framebuffer instead of each ribbon

Exact Main `3547214b2566ed3458c545cf9c0e48e08e15130a`, Actions run `47596636730`, native artifact `15965717728`: the production KF02 still reads as a thin pale photo frame. The prior fragment shader derived B15 coordinates from `gl_FragCoord` and the shared photo frame; B03/B04 then replaced only the X edge coordinate. Neither path used its own mesh cross-section for B15. B05/B06 also lacked a distinct per-path anchor mode even though their accepted SVG centerlines were already fitted to the emerald/gold masks.

The first local repair added independent edge/cross-section UVs but applied each lane distance along texture X. The B06 gold-centerline probe failed with 38.9% of samples at alpha 128 or higher. Mapping that displacement along the independent SVG normal improved support to 72.2%, still below the 95% floor around the lower-right turn. The current source candidate separates the independent mesh normal from the projected logical-edge normal and declares per-path anchor modes: B02-B04 use logical edge arcs, B05/B06 use their already-calibrated source centerlines, and B07-B10 retain event-activated mesh support. B03/B04 lane distance now follows the projected logical-edge normal in B15 texel space. B15 alpha remains multiplicative, so zero coverage remains zero.

The corrected B05/B06 centerline probes and contract checks pass locally. Exact-head API36 shader capture, framebuffer ablations, and manual G11 review remain pending; the source repair does not establish visual fidelity.

### RC-25 — B11 display-space star glints were compressed by the legacy particle tone fit

Exact Main `64503b2a07929d1dd92301778de54a5dd415305c`, Actions run `47674627370`, native artifact `15998079237`: the KF02 crop shows the top-corner loop with only a dim center point, while both frozen references show a distinct bright localized glint at the photo edge. The exact-source shader path confirms that `TASK_SPARKLE_FRAG` applied `x / (1 + 0.45x)` whenever direct-display LDR was active, including the B11 display-referred atlas and generated star core. That maps a white value of 1.0 to 0.6897 before straight-alpha blending against the pale cyan scene. The F2 perimeter material pass already correctly clamps display-referred colors without this shoulder, so the particle lane had inconsistent output treatment.

The same run's B11 ablation changes only 0.666% of the perimeter probe pixels and has a mean local luma delta of 0.0684; P07 mean is 0.0805. These are diagnostic contribution values, not a visual gate. The local v2.6 repair clamps only the B11 atlas/glint lane to display sRGB and leaves the old tone fit for Orb, fish-branch, contact and legacy particle kinds. It does not change geometry, event anchors, alpha, particle size, B15 coverage or receipts. Exact-head API36 capture and manual review are required to establish whether the corner contrast improves; G11 remains **FAIL** until then.

### RC-19 — Source-albedo desaturation and shared cyan corner material

Exact Main `e42a92086ac2f7bebb97a5838b4b7881b9127695`, run `47604742656`, produced a valid native 1080×2400 production KF02 and completed the Inspector framebuffer ablations. Manual review still fails G11: the perimeter is pale and narrow against the vivid Stage 04–05 reference. The zero-B15 frame is pixel-identical to disabling P01, with 27.81% of the sampled left-edge region changed and mean luma delta 9.82, proving the body follows the authored coverage. Per-resource contribution is nevertheless weak in visible luminance: B03/B04 mean deltas are 1.04/0.88; B05/B06 are 0.58/0.59; B14 changes 1.23% of sampled pixels; P04 averages 1.79 luma levels. These passes execute, but their ablation PASS does not establish high-fidelity appearance.

Source review found the F2 display albedos had drifted away from the frozen SVG strokes (`#91F4FF`, `#34D9EC`, `#28D6A1`, `#FFE5A0`). All four independent B07–B10 corner loops also used the same pale cyan material even though B07/B10 are authored gold and B08/B09 are cyan. The local v1.9 candidate restores source-aligned material colors, gives B07/B10 a separate event-gated gold corner material, raises only the L1 body alpha to 0.35 with alpha maximum 0.38, and increases B14/P04 profile values only to their declared bounds. B05/B06 alpha, mesh widths, B15 zero-alpha semantics, event timing, and recognition behavior remain unchanged. Exact-head API36 review is still required; G11 remains FAIL until the resulting native capture is manually compared with both references.

### RC-20 — shared logical arc synchronized the supposedly independent water paths

Source review of exact Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8` found the F2 perimeter vertex shader still evaluated both ambient deformation waves against the same logical photo-edge coordinate (`s`, sourced from `aArcU.x`). The independent SVG arc (`vCurveU`, sourced from `aArcU.w`) and per-asset phase existed for material evaluation, but were not used by the spatial wave. Thus separate path control points could still exhibit synchronized rhythmic motion. Manual review of the prior native KF02 also shows a repeated, narrow outline; this image supports the visual symptom but does not quantify the causal contribution.

The local v1.10 candidate changes only F2 spatial deformation to use each mesh's independent normalized source arc and a stable per-path phase. Per-path wave frequencies and bounded amplitude are read from `F2_MOTION_CURVE_CONTRACT` v1.2. The logical perimeter coordinate remains the reveal/activation authority; the legacy F1 shader branch keeps its original 24/41 coefficients. These profile values are engineering calibration targets, not measurements taken from the references. Local JVM/AndroidTest compilation and contract checks pass. Exact-head API36 capture and framebuffer comparison are pending; G11 remains FAIL.

### RC-21 — exact Main b414 KF02 remains below the reference despite completed ablations

Exact Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8`, Actions run `47611301447`, native artifact `15971874047`, produced the real 1080×2400 production KF02 at 420 dpi. The Inspector and all B02–B10/P01–P08 and event-texture ablations completed. B15 zero coverage is pixel-identical to P01 body-off, confirming that the strict coverage gate is working. However, the edge probe measured 0.9629 support and 0.0090 longest gap while only 62.46% of samples reached luma delta 10 (the 80% comparison target); these are diagnostics, not standalone acceptance criteria.

Manual review against the frozen KF02 panel still rejects the image: the live result reads as a pale, regular cyan frame; corner curls are tight and symmetric; emerald/gold strands and local bright water glints are weak. The ablation report supports that finding: B05/B06 target-ROI mean luma deltas are 0.680/0.671 and P05/P06 are 0.168/0.181. Their pixel contribution is real, but the visible distinction is not yet reference-level. This establishes an appearance gap, not a missing draw path. The next source candidate addresses the independently observed shared-coordinate motion issue; if the exact v1.10 capture remains weak, continue into source geometry and supported emerald/gold material contribution rather than using the coverage score as a pass.

### RC-22 — c7 production frame still reads as a narrow outline; corner geometry remains oversized

Exact Main `c7b78c9fc094d5600c03bf1decdb02f6043046af`, Actions run `47623923392`, native artifact `15977173489`, produced the 1080×2400 / 420 dpi KF02 from the production `PerimeterWaterLightRenderer`. Manual comparison to both frozen references remains **F2-G11 FAIL**. The rendered perimeter reads as a narrow pale regular cyan outline; the v1.8 exterior corner sweeps are large fine curls; emerald/gold strands and local glints remain weak. Diagnostic edge support is 35.49%, longest unlit arc 10.47%, mean local luma delta 5.05, with 25.93% of samples at delta >=10. These values describe the frame and are not acceptance thresholds. P05/P06 contribute measurable but weak mean luma deltas of 0.192/0.148; B15 zero-coverage equivalence passes.

The local v1.9 derivative changes only B07-B10: each uses an independent compact asymmetric corner curve bounded to <=110 reference units in both axes, preserving its source material role and keeping the centerline outside the frozen photo boundary. The preceding v1.8 curls spanned approximately 180-200 reference units. This is a geometry hypothesis based on the exact production capture; the source-only preview is not runtime evidence. The mesh parser's v1.8 schema pin was also updated to v1.9 after targeted tests exposed the stale pin. APK geometry inventory now resolves B02-B10 directly from the embedded runtime mesh contract rather than guessing from the obsolete `photo_perimeter/geometry/` directory.

Local JDK21 verification passes 127 JVM/Robolectric tests across 38 reports (0 failures/errors/skips), AndroidTest Kotlin compilation, the F2 contract verifier, three APK-manifest inventory tests, and `git diff --check`. The candidate is not yet in hosted exact-head evidence. Push and rerun API36 native capture/Inspector, production R1-R4, classifier, signed ARM64 APK, and evidence packaging; manually review the resulting KF02. G11 remains FAIL until that exact candidate image meets the frozen reference.

### RC-23 — post-propagation water body vanished between local energy windows, while P04 display emission bypassed those gates

Exact Main `9be6041ff503e766afe3faef6367b9d9f04370f3`, Actions run `47629455062`, produced the latest 1080×2400 native KF02. All five hosted jobs and the 33 Inspector/framebuffer ablations completed successfully, but manual review still fails G11. The frame remains pale and narrow, with weakly distinguished side water, jade/gold strands and local glints. Diagnostics report 35.49% support, 10.47% longest gap, mean local luma delta 5.05 and 25.93% at delta >=10; these values describe the image only. B15 zero coverage remains pixel-identical to P01-off.

The current production shader source exposed two separate post-propagation behaviors: (1) `localEnergyEnvelope` was a zero-to-one smoothstep multiplied across the entire B02-B04 body alpha, so the undercurrent disappeared everywhere outside the narrow bright windows; (2) P04 cross-section Fresnel emission was added to display RGB without the same causal reveal/local-energy gate used by the authored water body. These are confirmed source/contract inconsistencies, but do not explain the entire appearance gap; the weak production ablation values show broad geometry/material contribution still needs further visual work.

The local v1.10 candidate versions the motion contract to add a bounded minimum visibility of 0.20 after propagation. The minimum affects only the B02-B04 local energy envelope inside the real B15-supported body, keeping zero coverage strictly transparent and full-strength local windows moving. P04 display emission now shares the causal `revealMask` and local energy envelope. Existing activation/receipt timing, B05/B06 material lanes, F1 shader branch and recognition behavior remain unchanged. Focused and full JDK21 tests, AndroidTest Kotlin compilation, F2 contract verification, ARM64-only APK creation and manifest/signature/model/geometry validation pass locally. Hosted API36 shader/framebuffer capture for v1.10 is pending; G11 remains FAIL until that image is manually reviewed against both frozen references.

### RC-24 — portrait photo mapping applied the height ratio to side-normal offsets

The exact Main `a52471cec5f263f8740259d6a89dda00944194a1` API36 KF02 from Actions run `47635552573` still shows the perimeter as a mostly regular, weakly separated frame. Coordinate evidence identifies a mapping defect: the frozen reference ROI is 768×1022px (aspect 0.7515), the live KF02 photo is 918×1224px (aspect 0.7496), but the F2 mesh reference frame is 956×1144 units (aspect 0.8357). Thus live/reference X scale is approximately 0.960 and Y scale 1.070. `PerimeterIndependentMeshBuilder.mapControl` previously multiplied every reference normal offset by the Y scale. On left/right edges the normal is horizontal, so this expands side excursions by about 11.4% compared with the correct X scale. Unique mesh IDs and framebuffer ablations did not detect this shape-mapping error.

The local candidate now scales the decomposed reference offset componentwise in X/Y and projects it into the live perimeter basis. Corner-local affine mapping, logical activation arcs, B15 sampling, shader materials, session identity and receipts are unchanged. A new asymmetric portrait-layout regression verifies that a known left-side normal offset scales by live/reference photo width. The focused SVG/mesh suite passes 6/6 tests. This proves the mapper correction, not that its pixels pass visual review. The exact-head API36 capture and framebuffer comparison are still required; G11 remains **FAIL**. GitHub API writes currently return 401 because the injected `GH_TOKEN` is invalid, so this candidate has not been pushed or hosted.

### RC-26 — static photo shader still owns a high-contrast rounded frame

Exact Main `6feeaee5faade7f64f08d133ef5de0a8b416c8ef`, Actions run `47697584639`, native visual artifact `16008334819`: manual review of `KF02_PERIMETER_COMPLETE.png` still fails G11. The completed image reads as a regular pale-cyan rounded photo rim; independently authored water strands remain visually subordinate. In the same artifact, the B02-off ablation retains the regular photo outline, while B15-zero remains pixel-identical to P01-off. Source inspection locates the residual line in `TaskWaterLightShaders.PHOTO_QUAD_FRAG`: the static photo pass applies hairline alpha `0.42` and outer-shadow alpha `0.10` independently of dynamic mesh state. This is a separate compositing owner from B02-B10 and explains why geometry/material ablations alone cannot remove the frame.

The local v1.3 composite-contract candidate declares a clipping-only cue at hairline alpha `0.14` and outer-shadow alpha `0.025`, capped at `0.25`/`0.06`. `Tab2WaterWorldSceneRenderer` passes the parsed F2 profile to the existing `PhotoTextureRenderer`; the photo UV transform, `ContentScale.Fit` frame, draw order and F1 no-profile defaults remain unchanged. This candidate only lowers the static cue so the independently animated F2 meshes can define the visible water perimeter. The exact-head API36 capture must still verify the resulting pixels; G11 remains **FAIL** pending that review.

### RC-27 — B03/B04 runtime albedo diverged from the frozen source color

Exact Main `b063315109405b6986f6cba97478a9a0202546db`, Actions run `47725606919`, native artifact `16020279851`: manual review of the 1080×2400 production KF02 against both frozen references still fails G11. The side lanes are present, but the completed frame remains a regular cyan/photo edge with faint secondary water. Same-session GPU ablations measured B03/B04 target-region mean absolute luma deltas of `0.6778`/`0.5836`; these confirm draw contribution but not visual acceptance.

Source tracing found the B03/B04 geometry uses `SECONDARY_ICE_WATER`, whose runtime albedo was `[0.08, 0.68, 0.88]`, while both authored secondary-ribbon SVGs specify `#34D9EC`. This conflicts with the material calibration note that display albedo follows the original SVG stroke colors. The local v2.7 correction restores normalized source sRGB `[0.20392157, 0.8509804, 0.9254902]`. It does not change alpha, caps, mesh geometry, B15 coverage, motion, material-pass gates, event receipts or F1 behavior. Full local JVM/Robolectric tests (130/130), AndroidTest Kotlin compilation, runtime-contract verification, JSON parsing, design/runtime contract parity and `git diff --check` pass. Exact-head API36 rendering and manual G11 review remain pending; no visual pass is claimed.
