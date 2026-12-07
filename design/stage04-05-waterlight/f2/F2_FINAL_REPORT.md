## Current checkpoint — v2.4 local candidate based on exact Main `b1e00e0b335f13d6da2aa145462bfe0690e0dc86` (2026-12-07)

The exact Main v2.3 Actions run [47718232809](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47718232809) passed all five jobs. Manual KF02 review still fails F2-G11: the photo reads as a regular cyan rim and B03/B04 side ribbons are weak. The v2.4 candidate adds independent clearance-bounded B03/B04 derivatives, widens each side cross-section by 0.002 PhotoW, and preserves B02 at 0.022 PhotoW. Local verification: 130/130 JVM/Robolectric tests across 38 reports; AndroidTest Kotlin compilation; F2/P0 verifiers and asset closure 180/4 pass. Mesh gap tests remain unchanged: B03 98.18% positive / 81.82% with >=5px gap; B04 100% / 96.97%. Exact-head v2.4 API36 capture and visual review are pending; G11 remains FAIL and G15 remains USER_DEVICE_QA_PENDING.

## Current checkpoint — v2.3 local candidate on Main `b1e7581298f399b4b8458f50d64265203e4aa436` (2026-12-06)

The exact-head API36 run `47711844638` completed all five jobs successfully on Main `b1e7581298f399b4b8458f50d64265203e4aa436`. Its same-session production flow reached the real `snakehead / 黑鱼` Result Handoff, and the production diagnostics ZIP with 34 entries was verified. The ARM64 Debug APK artifact is `16014445324` (100,062,918 bytes; SHA256 `137ee0f1569b7e20abde8a2e6a36f42b10ca6a0522213010053fc39eec4f3d2c`). Native visual artifact `16014637457` contains the exact 1080×2400 production KF02 and GPU ablations.

Manual review of that KF02 **fails F2-G11**: the B02/P01 composition still reads as a regular cyan rim; B03/B04 are too weak and sit outside the reference-side neighborhood. The measured source-to-photo clearance was B03 25–58 px and B04 25.9–45.1 px. The v2.3 local candidate moves the independent SVG curves B03 +7 and B04 -7 source X units from v2.2.1 and reduces B02 base width from 0.028 to 0.022 PhotoW. The existing mesh separation thresholds remain unchanged. Strict geometry tests report B03 98.18% positive clearance / 90.91% with at least 5 px gap (55 samples), and B04 100% / 100% (33 samples).

Local verification on the uncommitted v2.3 candidate: 130/130 JVM/Robolectric tests passed across 38 reports, `:app:compileDebugAndroidTestKotlin` passed, F2 contract checks passed, and runtime/model closure remains 180 assets / 4 models. This is source and contract evidence only; v2.3 has not yet been captured on API36. No visual claim is allowed, G11 remains FAIL, and G15 remains `USER_DEVICE_QA_PENDING`.

Next action: commit the candidate with ordinary fast-forward on `main`, inspect every exact-head Actions job and artifact, then manually review its production KF02 against both frozen reference images. Continue the evidence-driven geometry/material correction loop if G11 fails.

---

# F2 Final Report

## Current local candidate — Main base `78f44cf` — F2 v2.2.1 / material v2.2

The exact-head API36 KF02 from Actions `47703922786` still fails F2-G11: B02 reads as a regular rim and the independent side lanes are weak. Shader inspection found a concrete P01 cause: the body alpha retained a hard-coded `0.40` floor at both cross-section edges despite the material contract's zero-edge mask. The candidate now drives inner/outer fades (`0.12` / `0.74`) and a zero edge floor from the synchronized material contract through `F2RuntimeContracts`, the production `PerimeterWaterLightRenderer`, and `PERIMETER_RIBBON_FRAG`.

The initial B03/B04 translation (+39 / -20 SVG X units) violated the existing independent-mesh gap assertions: B03 had only 61.8% positive clearance and 31.0% of its path at least 5 px clear of B02. I kept the original 90% / 80% acceptance thresholds and revised the derivatives to +20 / -5 units, preserving every Y coordinate and each curve's bend cadence. The geometry test then passed both B03 and B04 photo exterior and inter-ribbon clearance checks. Design and runtime SVGs are generated from the v2.1 parent by `derive_f2_v22_side_geometry.py`; the comparison PNG is source-only, not renderer evidence.

Local verification on this candidate: **130/130 JVM/Robolectric tests pass** across 38 reports; `:app:compileDebugAndroidTestKotlin` passes; F2 source/runtime contract verifier passes; every F2 JSON parses; all four mirrored runtime contracts are byte-identical; locked asset closure remains 180 runtime assets and 4 models; APK manifest tests pass 3/3; `git diff --check` passes. Model assets, inference, motion/receipt gates, B15, layout, renderer ownership and Orb code are unchanged.

This candidate has not yet run on hosted API36. The previous native KF02 remains the only visual evidence and **F2-G11 remains FAIL**. Exact-head production capture and manual comparison are required before any visual claim; F2-G15 remains `USER_DEVICE_QA_PENDING`.


## Latest exact Main checkpoint — `ed6b7e12`, Actions run [47663114698](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698)

**Current state:** `F2_V11_PARTIAL_WITH_APK_DELIVERED`. The exact Main checkpoint APK is delivered; F2-G11 remains FAIL and the next local motion candidate still requires an exact-head render. This is not a visual or final-completion pass.

All five hosted jobs passed: exact-HEAD JVM/ARM64 APK, API36 four-photo classifier, production R1–R4 full flow, native-resolution production Renderer/Inspector/ablations, and F2 evidence packaging. The real flow reached `snakehead / 黑鱼` Result Handoff in one session; its 34-entry diagnostic ZIP passed verification. The API36 capture used 1080×2400 at 420 dpi on Mesa llvmpipe.

Manual review of `KF02_PERIMETER_COMPLETE.png` still rejects the current perimeter: the frame reads as a pale, regular cyan rectangle; separated ribbons, green/gold lines and localized glints remain too weak. P05/P06/P07 mean luma deltas are 0.868/0.827/0.054 and B05/B06 target means are 3.849/3.432; these demonstrate contribution, not high-fidelity acceptance. Legacy perimeter support metrics remain diagnostic only.

The exact ed6b ARM64 Debug APK is 100,052,323 bytes, SHA256 `a4dd2f10c91d38a756b507d7423b2ea9d48545ff6b0c98f4d2368415559a1905`, v2 signature/ZIP/model/native closure verified. APK artifact [15993741517](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698/artifacts/15993741517). Combined F2 evidence artifact [15994571823](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698/artifacts/15994571823); native visual [15994232486](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698/artifacts/15994232486); runtime [15994066094](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698/artifacts/15994066094); classifier [15994161061](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698/artifacts/15994161061).

The next local candidate changes the post-propagation B02–B04 visibility floor from 0.30 to 0.06 (motion contract v1.5) to stop overlapping residual layers filling authored energy gaps. Local verification passes 128/128 JVM/Robolectric tests, AndroidTest Kotlin compilation, F2 contract checks, design/runtime JSON parity and `git diff --check`. It is not yet in Main or the exact-head Actions run. F2-G15 remains `USER_DEVICE_QA_PENDING`; Issue #2 remains OPEN.

## Previous exact Main checkpoint — `fc14cfc`, run `47657642299`; next candidate is local

Exact Main `fc14cfc19dd0adc3c5913a08e2a18eace756cc66` passed all five hosted jobs: JDK21/full JVM and ARM64 APK, API36 four-photo classifier, production same-session R1–R4/Result Handoff, native Renderer/Inspector with 33 ablations, and evidence packaging. Artifacts: APK `15991223217`, runtime `15991511615`, native visual `15991733130`, evidence ZIP `15991603547`, classifier `15991701716`, JUnit `15990659265`.

Manual review of the exact 1080×2400 KF02 still **fails F2-G11**: a regular cyan frame dominates; the independent emerald/gold lines and localized glints remain weak. P05/P06/P07 deltas were 0.468/0.456/0.029, with B05/B06 target means 2.294/2.071. These are contribution diagnostics, not fidelity scores. The real R1–R4 receipt chain, 4/4 model regression, 34-entry diagnostics ZIP, Inspector, and automated ablations passed.

The local v2.4/v1.11 candidate keeps the single production renderer and F1 business path, caps P01 base alpha at 0.35, refraction at 2.5px, widens independent B02–B06 material support, raises bounded P05/P06 gains to their existing limits, and strengthens receipt-gated glints. Local verification now passes 128/128 JVM/Robolectric tests, AndroidTest Kotlin compilation, F2 runtime contract checks, source/runtime asset mirror parity and `git diff --check`. This candidate still needs a Main commit, exact-head API36 capture and manual G11 review. G15 remains `USER_DEVICE_QA_PENDING`; Issue #2 remains open.

## Latest exact-head visual checkpoint — Main `0a28a200a610fb16d1d136b9ad4bd44681490eaa`, run 47564300672

The exact-head Basic/JVM/ARM64 APK job, four-photo real-model classifier, production R1-R4 flow and evidence aggregation passed. The production flow reached `snakehead` / `黑鱼` Result Handoff; its 34-entry diagnostic ZIP independently verifies. API36 native visual artifact `15952505711` contains the production-frame contact sheet, KF02/KF03/KF04 screenshots, video, Inspector reports and GPU framebuffer ablations.

All B02-B10 mesh contributions, B15 zero-coverage/gap checks, B13/B14/B17 texture contributions and P01-P08 material contribution checks passed. Wireframe and source-mapped control-point overlays were captured. The Inspector test then failed at the final current-profile export control after 24 scroll attempts: the whole chip ended at y=2253..2337px while the computed safe bottom was 2332px. This is a 5px automation boundary mismatch. The test also still expected debug profile schema v1.1 while production exports v1.2. Both test issues are corrected locally; JDK 21 AndroidTest Kotlin compilation passes. Exact-head API36 rerun is pending.

The production KF02 is still below the high-fidelity target: native 1080x2400 edge probes report mean local luma delta `4.2967`, with `9.90%` reaching delta 10; coverage `0.8416` is diagnostic only. Manual review of the actual production screenshot shows a faint narrow perimeter and corner loops. GPU contribution PASS does not resolve this visual gap. **F2-G11 remains FAIL**, and no visual PASS is claimed. Next, validate the Inspector repair on Main, then tune the production renderer from the native image and rerender. Issue #2 remains open; `F2-G15` stays `USER_DEVICE_QA_PENDING`.

The exact-head checkpoint APK is artifact `15951845317` (100,002,788 bytes, signed ARM64-only, native/model closure verified; SHA256 `b07b1e9f4c283a2ba8627ea7a34f9a82b82516e34f3ae16cb3406edb68548f5f`). It predates the current test repair and visual tuning and is not final delivery.

## Historical pre-run local repair status — Main `95aa279836db8deac3fbdcf5a7c30a1929ae4102`

A new v1.2 B06 gold-lane derivative now fits the packaged B15 coverage mask. The production F2 shader flow-advects B14 and projects its tangent-space normal through each mesh's real screen-space tangent/outward frame. Contract parameters control local refraction and edge-highlight response. The Inspector ablation gate now compares normalized ROI densities, preserving absolute and relative locality thresholds.

Local verification passes: 125 JVM/Robolectric tests, AndroidTest Kotlin compilation, F2 resource-contract validation and diff whitespace checks. That local snapshot preceded Hosted API36 run 47564300672; its results are superseded by the latest exact-head checkpoint below. The native ablations passed, but high-fidelity visual comparison and final delivery remain incomplete.

# F2 V1.1 Final Report — Active Visual Gate Repair

**Status:** `F2_V11_PARTIAL_WITH_CHECKPOINT_APK` (not a visual or final-delivery pass).

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045`

**Latest exact-hosted product SHA:** `3dc41a265b6630b6fdd2f1d42631ac8d6409a5af`

**Branch:** `main`

**Latest hosted run:** [47546597850](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47546597850)

The exact-head Basic/JVM/ARM64 build, API36 four-photo classifier, production R1–R4 full flow, and evidence packaging passed. The classifier verified 4/4 real detections and inference calls against TFLite SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. Production session `sess_1_1_2` reached `snakehead` / `黑鱼` Result Handoff; its 173,872-byte diagnostics ZIP passed entry verification (SHA256 `0c929dc78c18f5789601876b9801bb0f97518f54cba30ef3c61681add30c99b0`).

The native visual job reached its Inspector but failed while exporting the first baseline screenshot. MediaStore had written the image; mirroring it to the shell-owned collector directory failed, so the test stopped before B02/P01/Wireframe controls or any framebuffer ablation. Main `4668c7c` already contains the one-Row-per-chunk progress preset layout repair, but that fix was not reached in this run. The current test repair tries a shell copy from Downloads, a MediaStore URI read, then `run-as`, and records shell error output. Exact-head verification is still required.

The production perimeter remains visually weak: native KF02 mean local luma delta `4.104307`, only `8.47%` of edge probes reach delta `10`, and the contact sheet shows a faint narrow line rather than the reference's broad layered water, independent ribbons, corner loops, and glints. GPU framebuffer ablations have not run. `F2-G11` remains `FAIL`; no overall PASS is claimed.

The exact `4668c7c` checkpoint ARM64 APK is signed and model-verified (artifact `15942064334`, 100,002,568 bytes, SHA256 `3ac300bdd3b129356989cca3d28c93c4a5c947a105dd9a4e10bcdc4238dc690a`). It predates the current evidence-copy repair and any visual tuning; it is not the final user delivery build. Native visual evidence is artifact `15942218355`; the assembled evidence ZIP is artifact `15942981464`.


## Latest exact Main checkpoint — `3dc41a2`, run 47546597850

The exact-head Basic/JVM/ARM64 Debug APK and four-photo API36 classifier passed. APK artifact `15944171111` is ARM64-only and signature/model verified; it is an intermediate checkpoint. Native evidence artifact `15944498089` captured eight production stages and failed at C50 because the host-window frame observer did not produce a commit after a genuine C50 contour draw receipt within 2.5 seconds. Device logs show the production pipeline later completed contour stability, snakehead / 黑鱼 reveal, and Result Handoff. This is a screenshot freshness gate failure; the production receipt was not synthesized.

The following Inspector test failed during its first screenshot export, after the MediaStore write and before controls or GPU ablations. The current working-tree repair requests a real DecorView frame after a current production draw receipt and stages output in shell-owned `/data/local/tmp/FishMaskApi36/f2-evidence`. Local forced `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin --rerun-tasks` passed (124 tests, 0 failures/errors/skips), as did F2 contract verification, JSON parsing, shell syntax, and `git diff --check`.

Native KF02 is still a visual failure: support `0.906755` (diagnostic), longest gap `0.045671`, mean local luma delta `4.104307`, and `8.47%` at the diagnostic delta 10. The screenshot remains a faint regular outline. No framebuffer ablations ran; `F2-G11` remains **FAIL**. The separate production full-flow Actions job was still running at this update.

## Stage status

| Stage | Implementation / evidence | State |
|---|---|---|
| F2.0 source audit and reference ROI | Source root causes, ten measured ROIs, and atlas exist; flattened references do not reveal unique alpha/IOR values. | PASS for audit; visual calibration ongoing |
| F2.1 independent geometry | B02–B10 submit distinct production mesh ranges and fingerprints; the current output remains a thin frame. | PARTIAL; mapped overlays and isolated pixel contributions pending |
| F2.2 layered optics | GLES shader/material passes are connected; exact native edge contrast remains weak and GPU ablations have not run. | PARTIAL |
| F2.3 nonlinear motion | Production controller emits real events and the runtime receipt chain passes; target interval and propagation tuning remain. | PARTIAL |
| F2.4 Inspector | Main contains the two-row preset layout; latest run failed during first screenshot mirroring, before controls. | PARTIAL; exact-host artifact export validation pending |
| F2.5 production regression | Exact Main `4668c7c` Basic/JVM/ARM64, four-photo classifier, and production R1–R4 pass. Native Inspector fails before ablations. | PARTIAL |
| F2.6 ARM64 delivery | Signed exact-source ARM64 checkpoint APK is verified. | PARTIAL; rebuild after visual repair and final evidence gates |

## Exact API36 visual evidence

- Emulator: API36 `sdk_gphone64_x86_64`, 1080×2400, density 420, Mesa llvmpipe.
- Native job confirms all B02–B10 mesh IDs and nine distinct geometry fingerprints.
- KF02 diagnostics: coverage `0.906280`, longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `8.47%` of samples at delta 10. Coverage values are diagnostic only; image contrast and shape still fail the F2 high-fidelity objective.
- Production flow reached Result Handoff on session `sess_1_1_2`; three photo sessions, replay identity, cancellation reset, contour evidence, Orb/perimeter/branch receipts, and diagnostics export passed.
- Production diagnostic ZIP: 173,872 bytes; SHA256 `0c929dc78c18f5789601876b9801bb0f97518f54cba30ef3c61681add30c99b0`; all listed entries verified.
- Visual/Inspector evidence artifact: [run 47542884285 artifact 15942218355](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47542884285/artifacts/15942218355). Inspector stopped before GPU ablations.

## Current implementation actions

1. Forced `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin --rerun-tasks` passed locally (124 tests, 0 failures/errors/skips; revised AndroidTest source compiled); commit and exact-head API36 validate the row layout and evidence export.
2. Complete framebuffer ablations for B15 zero coverage, B13/B14/B17, B12, each B02–B10 mesh, and every material pass.
3. Inspect wireframe/control-point and ablation captures; use measured pixel contributions to correct production geometry/material appearance.
4. Rework and measure Orb-to-photo propagation intervals while preserving real controller/receipt causality.
5. Repeat exact-head API36 full flow and native visual gate, then rebuild and publish the final ARM64 Debug APK and evidence ZIP.

`F2-G11` remains `FAIL` until the measured reference gap is repaired. `F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16 and is tracked separately. Issue #2 remains open.

Historical exact-head checkpoints and their original evidence follow.

## Historical Main `63e96fb` hosted checkpoint — run 47539370678

The exact-head Basic/JVM/ARM64 build, API36 four-photo classifier, production R1–R4 flow, and evidence packaging passed. The real `preset_snakehead` session reached `snakehead` / `黑鱼`; the 169,601-byte diagnostics ZIP passed entry verification. B02/P01 toggle round trips and Wireframe selection passed, but `Complete` was horizontally outside the panel because seven progress presets shared a single `Row`. The repair now uses one Row per chunk. KF02 mean local luma delta was `4.1043`, with `8.47%` of edge probes at delta 10; F2-G11 remained FAIL. APK artifact `15940927489` was signed ARM64-only, 100,002,568 bytes, SHA256 `656e19563c90b0fa1088b2714940803d8ecb9365b9e10516fb570ff0640c438a`.

## Historical execution update — Main e91d59e, clipped Inspector target bounds

Exact-head Actions run `47530462353` tested Main `e91d59e`. Basic/JVM/APK, four-photo API36 classifier, and API36 production full-flow jobs passed. The classifier detected and classified all four real photos with the locked TFLite SHA. The production flow exported a verified 34-file diagnostic ZIP (SHA256 `5bf36915a0d3d87c78f15011bf533c07446f2d99f0e5e6ea938962112f46dc8c`), reached the real `黑鱼` result and committed Result Actions, and passed three photo sessions, replay identity, and cancellation cleanup.

The native visual job failed after 117.7 seconds in the Inspector test. The failure report records root `1080×2400`, panel viewport `Rect(240,26,1054,2374)`, and `Wireframe` clipped bounds `Rect.Zero`; no framebuffer ablations ran. The same API36 run's KF02 metrics are coverage `0.9068`, longest unlit arc `0.0457`, mean local luma delta `4.1043`, and `8.47%` at luma delta 10. The independent B02–B10 IDs and nine distinct fingerprints are present, but the production image remains visually weak; legacy border coverage is diagnostic only. The exact `e91d59e` checkpoint APK is signed ARM64-only, 100,002,568 bytes, SHA256 `5c13832ac7ccea9cf8f471d80eee5ef823b6e02464aa5be1a52fd5d08d1a6c88`.

The current local fix keeps full-screen root-coordinate gestures, reads the target's `positionInRoot` and `size` when clipping zeros `boundsInRoot`, and retains an explicit header/footer fallback only when the target has no layout size. Local AndroidTest compilation, F2 runtime-contract verification, JSON parsing and `git diff --check` pass. The exact-host retry is pending. The visual Inspector changes are test-only; production selection, inference, GLES rendering, materials and layout were not changed. `F2-G09`, `F2-G10`, `F2-G11`, and final `F2-G14` remain incomplete; `F2-G15` remains `USER_DEVICE_QA_PENDING`.


## Main `a707a5f` hosted checkpoint and current implementation revision

The hosted real-model classifier and full R1–R4 flow passed on a707. The visual Inspector UI test failed at a stale B02 initial-state assertion. The captured photo perimeter remains a thin pale-cyan frame and still fails F2 high fidelity. The current implementation revision contains F2.1-reference-derived B02–B10 SVGs, coordinate correspondence, bounded B05/B06 accents, source-to-GPU mapping checks, Inspector state/assertion repair and MediaStore artifact export. It also records controller-generated motion milestones on the existing scene clock. The 124-test JVM/Robolectric suite, geometry regression and AndroidTest Kotlin compilation pass locally. These current derivatives and milestone records have not yet run on API36; no new visual or motion-timing pass is claimed.

Next action: run the existing exact-head KVM/API36 workflow, inspect the new production frame, Inspector screenshots and motion milestones, then repair each confirmed visual or runtime defect.


## Historical exact-head checkpoint — Main 5a0e011, run 47533788302

The exact Main run passed Basic/JVM/ARM64 packaging, four-photo real-model classification, and the production same-session R1–R4 flow. Production and native visual jobs each exported an independently verified 34-file diagnostics ZIP. The production result was snakehead / 黑鱼; the same runtime identity carried Orb readiness/contact, 85 perimeter-flow frames, real contour branch, accepted contour stability, and Result Handoff. The exact-head APK is signed arm64-v8a only, 100,002,568 bytes (artifact 15939305089, SHA256 74a758633d33c491cbfdf91ce4b27c04899d51b5b010fc115bb603273c499b32).

The native visual job still fails in Inspector before GPU ablations: Wireframe remained unselected at visible bounds (266,42)-(450,126)px. The KF02 contact sheet remains a faint narrow perimeter (mean local luma delta 4.1043; 8.47% at delta 10). The generic screenshot analyzer PASS is limited to its layout/background/motion checks and is not F2 high-fidelity acceptance. The local direct-semantics-action, safe-area, screenshot-on-failure test repair passes AndroidTest Kotlin compilation but awaits exact-host validation. F2-G09/G11/G14 remain incomplete, and no overall PASS is claimed.

## Historical exact-head checkpoint — Main b75441b, run 47537001748

The exact-head run passed Basic/JVM/ARM64 packaging, four-photo model classification, and production R1-R4. Its production receipt chain reached snakehead / 黑鱼, accepted 1.417s contour stability, recorded 82 perimeter-flow frames and committed Result Handoff. The 34-entry production diagnostics ZIP is verified. The signed ARM64-only checkpoint APK is 100,002,568 bytes (artifact 15940231383, SHA256 45c8115d3df84c07668d9ace9052df3ac6af3c629f036da1545d53855f9605ae).

The native visual job fails in Inspector setup before framebuffer ablations. B02 toggles successfully; scrolling to P01 stopped at y=2310-2374px, short of the safe area. Wireframe was not reached. The luma metrics and contact sheet still show a faint outline, so F2 high fidelity remains FAIL. The new local slow-drag helper compiles and saves a screenshot on future scroll failure; it needs an exact-head KVM retry. F2-G09/G11/G14 remain incomplete. No overall PASS is claimed.

## Exact Main `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` hosted checkpoint — run 47567783152

- Exact-head Basic/JVM/ARM64 Debug APK, API36 four-photo real-model classifier, production R1-R4 runtime, and F2 evidence packaging passed. Native visual/Inspector instrumentation failed; exact source artifacts: ARM64 APK `15952667609`, classifier `15953147487`, production runtime `15952204841`, native visual `15954090695`.
- API36 GPU ablations passed for B02-B10 and P01-P08, including independent mesh identities, B15 zero coverage/gap behavior, and texture/material contribution checks. The Inspector test then failed at its profile export assertion because the test attempted to parse empty clipboard text; production exports a JSON document through `CreateDocument`.
- The full-resolution visual test stopped at C50 after a real contour draw receipt when the DecorView frame observer did not report a newer host commit within 2.5s. Device logs show 201- and 300-frame Choreographer skips. The application runtime still completed recognition/result flow in its separate production job.
- Native KF02 remains visibly below reference: support `0.84158` (diagnostic), longest gap `0.06898`, mean local luma delta `4.29667`, and `9.90%` at delta 10. Manual review rejects high fidelity.
- Local repairs use a 100ms hardware-frame probe then a receipt-timed native screenshot, validate contour pixels at C25/C50/C75/C100, and test the real CreateDocument output. A bounded P04 specular-emission candidate is also in the local diff and has not been rendered by Actions. AndroidTest compilation and runtime-contract verification pass. A forced focused `F2RuntimeContractsTest` rerun passed; Gradle printed its existing missing `app/google-services.json` warning, and no placeholder was added.
- APK artifact `15952667609` is an intermediate 71,011,494-byte ARM64 build from `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` and predates the current local changes. No final APK or F2 high-fidelity pass is claimed. Issue #2 remains OPEN; `USER_DEVICE_QA_PENDING` remains separate.


## Current status — exact hosted checkpoint d648da7 and local v1.3 candidate

F2 remains PARTIAL. Exact Main run 47573060594 passed the Android/JVM test, classifier, production R1-R4 and diagnostic gates, and the receipt-bound contour screenshot pixel checks. Its Inspector fails at an invalid B08 screenshot comparison because the Inspector overlay was present in the disabled image but absent from the baseline. The 1080×2400 KF02 still shows a narrow, regular frame instead of the separated, organic reference ribbons, so F2-G11 is FAIL.

The local follow-up adds source-preserving v1.3 active geometry for B02/B03/B04/B07-B10 and a panel-hidden frame-commit assertion. Targeted geometry/contract tests and AndroidTest compilation pass; the full suite and hosted visual/Inspector rerun are pending. The d648 APK is intermediate and is not the final F2 deliverable. F2-G15 remains `USER_DEVICE_QA_PENDING` for Huawei and is user-owned.

Local F2 v1.3 source and test verification now passes: 125 JVM/Robolectric tests / 38 XML reports / zero failures, errors or skips; targeted geometry/contract tests, AndroidTest Kotlin compilation, runtime-contract/source-to-manifest verification and JSON/SVG checks pass. This verifies the editable source and instrumentation only. The v1.3 production frame, B08 hidden-panel pixel comparison, remaining Inspector ablations and final hosted APK are unverified; F2-G11 remains FAIL.

## Current checkpoint — exact Main `a95ae46`, local v1.4 candidate

Exact Main run [47578347072](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47578347072) concluded all five CI jobs successfully. It passed the JDK21/JVM/ARM64 build, API36 four-photo classifier, production R1-R4 flow, native capture/Inspector and ablations, and evidence packaging. Native artifact `15958355592` confirms all mesh/material ablations and Inspector evidence pass. The 32-entry production diagnostic ZIP in artifact `15956544939` independently verified (SHA256 `d46db163ed9dfc3be037a92844f3b71e2b99b8ac595a9d5c8b58cb6b06d359ae`). The exact-head ARM64 APK artifact `15957720811` is 71,015,553 bytes; it predates the current v1.4 source candidate and is intermediate.

Manual review of the native 1080×2400 KF02 still fails high fidelity: edge support `0.859657469`, longest unlit arc `0.046622265`, mean local luma delta `5.777778877`, and `14.2721%` of probes at delta 10. The scene lacks the references' separated broad side water ribbons and strong, distinct corner flow. These metrics are diagnostic and do not make the visual gate pass.

The local v1.4 candidate adds revised B02/B03/B04/B07-B10 geometry and aspect-invariant B03/B04 B15 lane mapping. It passes targeted mesh/contract tests, AndroidTest Kotlin compilation, the full forced 125-test / 38-report JVM suite, contract validation and JSON parsing. It has not been run on API36. F2-G11 remains FAIL; final APK and issue completion remain pending exact-head visual validation and any further repair. `F2-G15` remains separately `USER_DEVICE_QA_PENDING`.

## Exact-head visual checkpoint — Main `dd61ce010ad4a5ad1099bb34eb41803f3d575b69`, Actions run `47585185516`

All five hosted jobs completed successfully, including Basic/JVM/ARM64 APK packaging, API36 classifier regression, same-session production R1–R4 flow, the native Inspector and framebuffer ablations, and evidence packaging. Manual review of the exact-head native KF02 still fails F2-G11. The border remains pale and too regular; the independent side strips contribute weakly, while the v1.4 corner loops are oversized and fine compared with the reference. The native artifact is `15961176011`; the ARM64 APK artifact is `15960880104` and is an intermediate build relative to current local changes.

The API36 GPU ablation report records B03/B04 mean luma deltas 0.5618/0.5454 and upper corner deltas 0.4690/0.6282. The diagnostic support metrics (0.88344 perimeter fraction, 0.07326 longest unlit arc, 7.86952 mean local luma delta, 0.37393 at delta 10) confirm frame contribution but are not visual pass criteria. B15 zero-coverage and P01 body-off were pixel-identical, so the coverage gate is functioning.

The current worktree contains versioned v1.5 paths and per-curve width profiles plus a bounded v1.6 optical profile. The local verification checkpoint is recorded below. These changes require a new exact-head hosted render; no high-fidelity or final APK claim is made. F2-G15 remains `USER_DEVICE_QA_PENDING` for Huawei CMS-AL20 / Android 16.

## Local verification checkpoint — v1.5 geometry / v1.6 material candidate — 2026-12-06

Based on exact Main `dd61ce010ad4a5ad1099bb34eb41803f3d575b69`, the candidate passes the focused `F2RuntimeContractsTest` and `Stage04_05SvgPathCompilerTest`, the full JDK21 JVM/Robolectric suite (125 tests across 38 XML reports, with 0 failures, errors, or skips), and `:app:compileDebugAndroidTestKotlin`. The F2 contract verifier passes, all 17 F2 JSON documents parse, and `git diff --check` passes. No APK has been built from this worktree yet. The API36 production screenshot and B02-B10/P01-P08 ablations remain pending exact-head Actions; F2-G11 is still FAIL, Issue #2 remains OPEN, and `F2-G15` remains separately `USER_DEVICE_QA_PENDING`.

## Local v1.7/v1.8 B15 mapping repair — based on Main `3547214b2566ed3458c545cf9c0e48e08e15130a` — 2026-12-06

The prior exact-head hosted KF02 still showed a thin pale frame and weak side-ribbon contribution. Source review found the B15 fragment coordinates followed the shared framebuffer/photo frame rather than each independent mesh cross-section. The former B03/B04 X-only anchor also could not define the inward lane direction around the bottom turn. B05/B06 had already-calibrated source centerlines, so projecting them to the main edge and applying a second lane displacement moved them away from their masks.

The local candidate adds per-path coverage anchor modes, a 15-float F2-only vertex stream, a mesh normal for cross-section coverage, and a separate logical-edge normal for B03/B04 lane movement in B15 texel space. B05/B06 retain their independent lane-fitted centerlines with zero extra offset; B07-B10 remain event-activated. B15 alpha is still the strict multiplicative body gate.

Local verification passes: 127 JVM/Robolectric tests across 38 reports with zero failures/errors/skips, AndroidTest Kotlin compilation, the F2 contract verifier, and JSON/diff checks. API36 hosted rendering of this candidate is pending. The latest exact Main baseline run `47596636730` passed the runtime and Inspector jobs, but manual review rejected its KF02, so G11 remains FAIL and no final APK is claimed. F2-G15 remains `USER_DEVICE_QA_PENDING` for Huawei CMS-AL20 / Android 16.



## Exact Main `e42a92086ac2f7bebb97a5838b4b7881b9127695` checkpoint — Actions run [47604742656](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47604742656)

- Basic/JVM/ARM64 build, API36 four-photo real-model classifier, native visual/Inspector ablations, and evidence packaging passed. Artifact IDs: APK `15968925733`, classifier `15968776929`, native visual `15969695605`, package evidence `15970131299`, production runtime `15970420580`.
- The visual run captured a 1080×2400 production KF02. B15 zero coverage matched P01-off exactly; all B02-B10/P01-P08 ablations executed. Diagnostic coverage was 0.9710, longest gap 0.0219, mean local luma delta 12.43, but only 60.85% of edge probes met minimum contrast (80% comparison threshold). Manual review still rejects the pale, narrow perimeter and weakly separated corner/water ribbons: **G11 FAIL**.
- The separate production runtime test completed real same-session R1-R4 receipts and exported a diagnostic ZIP, then hung in replay/replacement/cancel regression. The runner timed out and uninstalled the app before its collector recovered the final runtime report. This is a test-harness completion/reporting failure after a real production-flow receipt, not a product pass for the lifecycle tail.

## Current local candidate — based on Main `e42a920`

- Material contract v1.9 maps B02-B06 to frozen SVG stroke colors, gives B07/B10 a dedicated event-gated gold material while B08/B09 stay cyan, raises only L1 water-body alpha to 0.35 (maximum 0.38), and moves the existing B14/P04 optical response to declared profile bounds. Geometry widths, B05/B06 alpha, B15 zero-alpha semantics and recognition/event timing are unchanged.
- AndroidTest removes `scenario.onActivity` idle synchronization from the additional lifecycle loop, writes the R1-R4 PASS report before running that loop, emits bounded progress receipts, and upserts same-name app-owned Downloads evidence.
- JDK21 full JVM/Robolectric suite: **PASS**, 127 tests / 38 XML reports / zero failures, errors or skips. AndroidTest Kotlin compilation, targeted F2 contract tests, runtime contract verifier, JSON parsing and `git diff --check`: **PASS**. No local emulator was started.
- Exact-head API36 rendering, interaction-tail regression and candidate APK are pending. G11 remains **FAIL**; Issue #2 remains open; F2-G15 remains `USER_DEVICE_QA_PENDING`.

## Exact Main `17e32e8bbdf7cf020e9a58ed5afc207b0d5a013e` — Actions run [47609678250](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47609678250)

- Basic/JVM/ARM64 passed, including the full hosted unit suite and exact-source signed ARM64 APK checks. Four-photo API36 YOLOX/TFLite regression passed 4/4 detections and 4/4 classifier calls.
- Production API36 logs show the complete same-session R1-R4 receipt chain and diagnostic ZIP, then three successful production-photo sessions, replay identity preservation, and cancellation cleanup. `API36_PRODUCTION_FULL_FLOW` and the standalone interaction report both contain PASS.
- The production job failed only in post-run report verification: the collector selected the early snapshot, which intentionally predates the interaction report, so it did not match the separate PASS interaction JSON. I extracted the final JSON from the device log and reran `verify_api36_session_regression.py`; that verification passed.
- Repair gives the early checkpoint `fish-mask-api36-runtime-flow-report.json` and keeps the completed result at `fish-mask-api36-runtime-report.json`; the shell collector reads final first and falls back to the early checkpoint if the interaction tail times out. Local AndroidTest Kotlin compilation, shell syntax, F2 runtime-contract check and diff check pass.
- Native-resolution visual job for 17e32e8 is still running at this ledger update; G11 remains FAIL until the actual KF02 is reviewed. The collector repair requires another exact-head hosted run.

## Exact Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8` checkpoint — Actions run `47611301447`

All five exact-head jobs passed. API36 classifier detected/classified all four fixtures; the production full flow reached a same-session R1–R4 Result Handoff for `snakehead` / `黑鱼` and exported its verified diagnostic archive. The API36 native visual run captured the app at 1080×2400 / 420 dpi, completed the production Inspector and mesh/material ablations, and packaged the screenshot set, video and runtime diagnostics. Evidence artifact `15972656187`; native visual `15971874047`; production runtime `15971808966`; APK `15972046491`.

The real KF02 image still fails F2-G11 on manual comparison: it reads as a pale regular cyan frame with tight symmetric curls and weakly separated jade/gold strands, unlike the reference's local bright points and more independent water ribbons. The probe's 0.96289 perimeter support and 0.00904 longest gap are diagnostic only; only 62.46% of edge probes reach delta 10 against the 80% comparison threshold. Zero B15 coverage is pixel-identical to P01-off, so the strict body coverage gate itself is valid. Evidence ZIP verification passed. G07/G12 remain partial because hosted llvmpipe timings do not establish target hardware performance; G14 is partial because this signed ARM64 APK predates the active local v1.10 candidate. F2-G15 remains separately `USER_DEVICE_QA_PENDING`.

The local v1.10 candidate moves F2 spatial deformation onto each path's independent normalized SVG arc with a stable per-path phase and versioned frequency/amplitude. It leaves logical reveal and existing business receipts unchanged. The full local suite passes 127/127 with AndroidTest Kotlin compilation and contract checks; API36 screenshot and framebuffer validation are pending. No final high-fidelity or final APK claim is made.

## Current F2 checkpoint — c7 production review and v1.9 candidate

Exact Main `c7b78c9fc094d5600c03bf1decdb02f6043046af` / Actions `47623923392` passed hosted build, API36 classifier, production R1-R4, native Inspector/ablation collection and evidence packaging. Manual KF02 comparison still fails G11. The local v1.9 compact-corner geometry and active APK geometry-inventory repair pass 127/127 JVM tests, AndroidTest Kotlin compilation, three manifest-helper tests, and the F2 contract verifier. They have not yet run in hosted API36, so no F2 high-fidelity pass or final APK claim is made. The next gate is exact-head hosted execution and manual KF02 review; `USER_DEVICE_QA_PENDING` remains separate.

## Exact Main `9be6041ff503e766afe3faef6367b9d9f04370f3` checkpoint and local v1.10 candidate — 2026-12-06

Actions run [47629455062](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47629455062) passed all five jobs: exact-head JDK21 build and full JVM suite, signed ARM64 APK closure, API36 four-photo classifier, production API36 flow and same-session diagnostics, native-resolution Renderer/Inspector capture with ablations, and evidence packaging. Artifacts: ARM64 APK `15979585748`, classifier `15979124665`, production runtime `15978984989`, native visual `15979828849`, evidence ZIP `15979838665`, JUnit `15978454148`.

Manual review of exact Main's 1080×2400 KF02 still fails F2-G11. The waterline remains pale and too narrow; broad layered water, separately readable jade/gold strands and strong local glints are missing. GPU execution and nonzero ablation values do not establish the required appearance. Reported diagnostics (support 35.49%, longest gap 10.47%, mean local luma delta 5.05, 25.93% at delta >=10) are descriptive only. The main body and selected material paths contribute weakly; B15 zero coverage remains pixel-equivalent to P01-off.

The local v1.10 candidate is based on that exact Main SHA. It adds a bounded 20% post-propagation undercurrent inside B15-supported B02-B04 intervals and gates P04 display emission by the causal reveal and local energy window. It leaves B15 multiplicative coverage and F1/runtime event behavior unchanged. JDK21 full JVM/Robolectric: 127 tests, 0 failures/errors/skips; AndroidTest Kotlin compilation, F2 contract verifier, diff check, ARM64-only Debug build and APK manifest/signature/model/native/active-geometry validation all pass. The local candidate has not yet been rendered on API36. Exact-head hosted capture, manual comparison and a downloadable candidate APK are pending; G11 remains FAIL and no final F2 pass is claimed. F2-G15 remains separately `USER_DEVICE_QA_PENDING`.

## Latest exact-Main checkpoint and RC-24 candidate — 2026-12-06

Exact Main `a52471cec5f263f8740259d6a89dda00944194a1` / Actions run [47635552573](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47635552573) completed all five hosted jobs successfully. Artifacts: ARM64 APK `15982085820`, classifier `15981888009`, runtime `15981927439`, native visual `15983020118`, evidence `15983070172`, JUnit `15981941554`. The real four-photo classifier, same-session production R1-R4, 34-entry diagnostic export, production Inspector and 33 ablations passed.

Manual review of its exact 1080×2400 KF02 still fails G11: the photo perimeter reads too pale and regular, and the water, emerald/gold strands and localized glints remain too weakly separated from the references. Hosted Mesa llvmpipe is not Huawei GPU evidence. No F2 high-fidelity PASS is claimed.

The local uncommitted RC-24 repair fixes a concrete aspect-ratio mapping error: reference tangent/normal offsets are scaled per photo X/Y axis before projection into the live perimeter basis. This prevents a vertical side's horizontal normal from receiving the photo-height ratio. Verification passes 128/128 JVM tests across 38 reports, 6/6 targeted geometry tests, AndroidTest Kotlin compilation, the F2 runtime-contract verifier and `git diff --check`. These checks validate the transform and software integration only; candidate API36 pixels and APK remain unverified. The code is committed on local `main` as `b5e514454b457ada452306b055c157d39992aebd`, one commit ahead of the recorded remote Main. A local ARM64-only Debug APK from that exact commit passed v2 signature and asset-closure verification (100,468,711 bytes; SHA256 `b7143c393fd9995fba8214cf3e3afbe69c16fe47b411acf66135f5ad3cb71b35`); details are in `F2_APK_MANIFEST.json`. This is a local candidate, not a hosted Actions deliverable. Its API36 rendering and evidence bundle remain pending authenticated push and an exact-head KVM run.

GitHub credential repair was saved as a Cloud environment configuration draft, declaring a user-provided `GH_TOKEN` for `github.com` and `api.github.com`; the value is not present in the draft. The environment settings must be reviewed, populated securely and published before authenticated push, Issue updates, artifact access and candidate Actions can proceed.

F2-G11 remains **FAIL**, F2-G14 remains **PARTIAL**, and F2-G15 remains **USER_DEVICE_QA_PENDING**. The queued F1 closeout is not started until F2's engineering gate is resolved.


## Exact Main `f0d2d99` checkpoint and local F2.2 material v2.5 candidate — 2026-12-06

Actions run [47668472951](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47668472951) passed all five jobs. Artifacts: ARM64 APK `15995991447`, classifier `15996351449`, runtime `15996262144`, native visual `15996662092`, evidence `15996601812`, JUnit `15995782175`. The four-photo classifier passed 4/4; production API36 reached same-session R1-R4 `snakehead` / `黑鱼` Result Handoff and verified the diagnostics ZIP; native production Renderer and Inspector ablations completed.

Manual review of exact-head 1080×2400 KF02 still fails G11: the photo frame reads as a pale, regular outline, and separate emerald/gold filaments and corner glints remain weak. P04/P05/P06/P07 mean luma deltas were 4.407/0.902/0.845/0.048; B05/B06 target ROI means were 3.975/3.493. These are diagnostic values and do not establish visual acceptance.

The local material v2.5 candidate narrows and arc-pulses P04, adds bounded B15/B17-gated P05/P06 emissive tint while retaining authored B17/material color, and profiles B11 corner atlas cells/sizes plus diagonal rays. Independent geometry, business receipts, B15-zero semantics and recognition behavior are unchanged. Local verification: 128 JVM/Robolectric tests / 38 reports / 0 failures, AndroidTest Kotlin compilation, F2 runtime verifier, byte-identical design/runtime material contract and `git diff --check` PASS. Candidate exact-head rendering and manual G11 review are pending. No final APK is claimed; F2-G15 remains `USER_DEVICE_QA_PENDING`.


## Latest exact Main checkpoint — `64503b2a07929d1dd92301778de54a5dd415305c` / Actions `47674627370`

Five hosted jobs passed. Exact ARM64 Debug APK artifact `15998232100` is `100053343` bytes (SHA256 `e48d572e0b791fc09b8c89ad12a0c00cc2aabd7f15313c45b9936f7b6d89b886`). The real API36 four-photo YOLOX/TFLite regression passed 4/4; the production same-session R1-R4 chain reached `snakehead / 黑鱼` Result Handoff and exported a verified 34-entry diagnostics ZIP. Native Inspector and framebuffer ablations completed. Manual G11 still **FAILS** because the frame remains too regular and its corner star/side strands are weak. F2-G07/G12 remain **PARTIAL** for target-Huawei hardware timing; F2-G15 remains `USER_DEVICE_QA_PENDING`.

The local v2.6 repair fixes the confirmed B11 display-space tone-fit mismatch and passes 129/129 JVM/Robolectric tests, AndroidTest Kotlin compilation, contract verifier, mirror parity and diff checks. It has not yet been run at an exact Main head; no visual pass is claimed.


## Continuing F2 V1.1 checkpoint — Main `fe3ffdda44dd80f0cf590745775a3694203bb4dc` / run 47692091172

The exact Main pipeline passed compile/JVM/ARM64 packaging, API36 four-photo model regression, production full-flow runtime, native-resolution Inspector and all framebuffer ablations, plus evidence packaging. The real flow reached `snakehead / 黑鱼`; the emulator-generated 34-entry diagnostic ZIP verified. APK artifact 16004983043; native visual artifact 16006631136; runtime 16005997314; combined evidence 16006636306.

The manual G11 visual gate remains FAIL. The v2.2 width-balance candidate is local and passes 129/129 JVM tests, AndroidTest Kotlin compilation, F2 runtime contracts, asset/model closure and diff checks. It has not yet run on API36. Continue the production renderer loop; no F2 completion is claimed. G15 remains `USER_DEVICE_QA_PENDING`.

## Exact Main `6feeaee5faade7f64f08d133ef5de0a8b416c8ef` checkpoint and local photo-edge cue repair — 2026-12-06

Actions run [47697584639](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47697584639) passed all five exact-head jobs: build/JVM/ARM64 APK, API36 four-photo classifier, production R1–R4 flow, native production Renderer/Inspector ablations, and evidence packaging. Classifier fixtures passed 4/4; the full-flow run retained same-session R1–R4 receipts, real `snakehead / 黑鱼` Result Handoff and diagnostic export. APK artifact `16007797135` is a signed 100,060,197-byte ARM64 Debug build; native visual artifact `16008334819` contains the KF02 and ablation captures.

Manual review of the exact 1080×2400 KF02 still fails G11: the result reads as a pale regular photo rim and the separate water strands remain too weak. The B02-off capture retains the rounded outline. Source tracing found that the existing photo pass itself adds a static hairline/shadow at alpha `0.42`/`0.10`, independently of F2 mesh visibility. This explains part of the visual competition but does not establish that the remaining water geometry/material meets the frozen references.

The local composite-contract v1.3 candidate lowers only that photo cue to `0.14`/`0.025` (bounded by `0.25`/`0.06`) and wires it into the same production photo shader before the existing F2 mesh draws. Photo frame/UV mapping, layout, event flow, mesh geometry and recognition are unchanged; no-profile callers retain their old defaults. Local verification passes 130 JVM/Robolectric tests in 38 reports (0 failures/errors/skips), `:app:compileDebugAndroidTestKotlin`, the F2 runtime-contract verifier, mirrored contract parity and `git diff --check`. This is source/software verification only. The exact-head API36 screenshot/ablation review and signed candidate APK are pending; G11 stays **FAIL**, and F2-G15 remains `USER_DEVICE_QA_PENDING`.

## Exact Main b063315 and local v2.7 secondary-albedo repair — 2026-12-07

Exact Main `b063315109405b6986f6cba97478a9a0202546db`, Actions run `47725606919`, passed the compile/JVM/ARM64 APK, API36 classifier, production full-flow, native Inspector/ablation and evidence jobs. Manual review of its production KF02 against both frozen references still fails G11. B03/B04 are drawn, but their target mean absolute luma deltas are `0.6778`/`0.5836` and their water bands remain faint.

The source albedo for both secondary SVGs is `#34D9EC`, while the F2 runtime material had drifted to `[0.08, 0.68, 0.88]`. Local v2.7 restores the normalized source sRGB color. Full local verification passes 130/130 JVM/Robolectric tests, AndroidTest Kotlin compilation, F2 runtime-contract validation, contract parity, JSON parsing and diff checks. Exact-head API36 pixels have not yet been reviewed. Issue #2 remains OPEN; Huawei CMS-AL20 / Android 16 remains `USER_DEVICE_QA_PENDING`.

## Exact Main `2565f379861d25b9aa99c78061b63c2b33e39822` checkpoint — Actions `47739131631`

All five hosted jobs passed, including exact-head build/JVM/ARM64 APK, API36 classifier, production R1–R4 Result flow, native capture/Inspector/ablation, and evidence packaging. Manual comparison of the exact native KF02/KF03/KF04 against both frozen references fails G11: the B03/B04 side bands are still too faint/narrow, and the real fish branch is drawn but not clearly visible as a continuous path. The run's real session timing and `NOT_MEASURED` split status are recorded in `F2_TEST_RESULTS.md`; they are emulator-only.

A local visibility repair now raises the B03/B04 post-propagation floor while retaining the multiplicative B15 mask and strengthens only the existing fish-branch water/gold trace. Local JDK21 unit/Robolectric tests (131/131), AndroidTest Kotlin compilation, contract validation and diff check pass. Exact-head API36 rendering is pending. F2 remains PARTIAL, Issue #2 stays OPEN, and Huawei CMS-AL20 / Android 16 remains `USER_DEVICE_QA_PENDING`.
