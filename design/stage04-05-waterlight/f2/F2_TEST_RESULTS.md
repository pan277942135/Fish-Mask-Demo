## Previous geometry checkpoint — v2.4 local candidate, based on Main `b1e00e0b335f13d6da2aa145462bfe0690e0dc86` (2026-12-07)

- Exact Main v2.3 Actions run [47718232809](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47718232809) passed all five jobs; its manual G11 review failed.
- v2.4 introduces pointwise clearance-bounded B03 inward movement (maximum 3.6 photo px), B04 -0.5 source X, and 0.002 PhotoW width increases for both side lanes.
- Local full suite: 130/130 tests, 38 XML, zero failures/errors/skips; AndroidTest Kotlin compilation passed. F2/P0 verifiers and runtime/model closure 180/4 passed.
- Geometry spacing remains above frozen limits: B03 98.18% positive / 81.82% >=5px, B04 100% / 96.97%. Exact-head API36 and manual G11 review remain pending.

## Current checkpoint — exact b063 visual finding and local v2.7 secondary-albedo correction (2026-12-07)

- Exact Main `b063315109405b6986f6cba97478a9a0202546db`, Actions run `47725606919`, native artifact `16020279851`, passed hosted build, API36 classifier, production R1–R4 runtime, native Inspector/ablation capture and evidence packaging. Manual KF02 review against both frozen references still fails G11.
- The same-session B03/B04 ablations alter their target ROIs, but mean absolute luma deltas are only `0.6778`/`0.5836`. The source-to-runtime contract mismatch is confirmed: authored B03/B04 SVG stroke is `#34D9EC`, while `SECONDARY_ICE_WATER.displayAlbedoSrgb` was `[0.08, 0.68, 0.88]`.
- Local material v2.7 restores the authored sRGB color as `[0.20392157, 0.8509804, 0.9254902]`. Alpha bounds, geometry, B15 coverage, material passes, motion, receipts and recognition behavior are unchanged.
- Local verification: `:app:testDebugUnitTest` PASS (130 tests / 38 XML reports / 0 failures, errors or skips); `:app:compileDebugAndroidTestKotlin` PASS; F2 runtime contract verifier PASS; design/runtime contract parity and JSON parsing PASS; `git diff --check` PASS.
- This is source/software validation only. Exact-head API36 rendering and manual G11 review for v2.7 remain pending; Issue #2 stays OPEN and Huawei remains `USER_DEVICE_QA_PENDING`.

## Latest local candidate — v2.3 geometry adjustment, based on Main `b1e7581298f399b4b8458f50d64265203e4aa436` (2026-12-06)

- Full `:app:testDebugUnitTest`: **PASS**, 130 tests across 38 JUnit XML reports; 0 failures, errors, or skips.
- `:app:compileDebugAndroidTestKotlin`: **PASS**.
- `python3 scripts/verify_f2_runtime_contracts.py`: **PASS**; `python3 scripts/verify_p0_02_runtime_assets.py`: **PASS** (180 runtime assets, 4 models); `git diff --check`: **PASS**.
- Strict B03/B04 mesh-gap assertions were not weakened. An intermediate B03 +10 candidate measured 78.18% of samples with at least a 5 px gap and failed the existing 80% threshold. After reviewing all narrow-gap sample indices, B03 was revised to +7 while B04 remained -7 from v2.2.1. The resulting tests pass: B03 98.18% positive clearance and 90.91% at least 5 px gap over 55 samples; B04 100% / 100% over 33 samples.
- Exact Main `b1e7581298f399b4b8458f50d64265203e4aa436` Actions run [47711844638](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47711844638) passed all five jobs. API36 classifier, same-session production flow, native renderer/Inspector and package jobs passed. Native artifact `16014637457` was manually reviewed at 1080×2400: **F2-G11 FAIL**. The v2.3 local candidate has not yet been rendered on API36.
- No production Kotlin/Java, Gradle, model, inference, layout, recognition behavior, or renderer ownership change is included in this candidate. Hosted exact-head validation and APK for v2.3 remain pending its Main commit.

---

# Latest local candidate — RC-24 orientation-aware mesh mapping (2026-12-06), based on Main `a52471cec5f263f8740259d6a89dda00944194a1`

- Full `:app:testDebugUnitTest`: **PASS**, 128 tests across 38 JUnit XML reports; 0 failures, 0 errors, 0 skipped.
- Targeted `Stage04_05SvgPathCompilerTest`: **PASS**, 6/6; includes the portrait case proving a vertical-ribbon horizontal normal uses photo-width scaling.
- `:app:compileDebugAndroidTestKotlin`: **PASS**.
- `python3 scripts/verify_f2_runtime_contracts.py`: **PASS**; `git diff --check`: **PASS**; design/runtime mesh-contract copies match.
- Exact Main `a52471cec5f263f8740259d6a89dda00944194a1` hosted run [47635552573](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47635552573) passed all five jobs: ARM64/JVM, four-photo classifier, same-session production R1-R4, native Renderer/Inspector with 33 ablations, and evidence packaging. Its KF02 was manually reviewed and **fails G11**.
- RC-24 is committed on local `main` as `b5e514454b457ada452306b055c157d39992aebd` (parent Main `a52471cec5f263f8740259d6a89dda00944194a1`); the ordinary remote push and exact-head Actions run await repaired authentication. `:app:assembleDebug -Pf2Arm64Only=true` and `create_f2_apk_manifest.py` pass for that commit. The APK is 100,468,711 bytes, arm64-v8a only, signed v2, 180 locked runtime assets / 4 models / 6 native libraries verified; SHA256 `b7143c393fd9995fba8214cf3e3afbe69c16fe47b411acf66135f5ad3cb71b35`. It is a local candidate, not a hosted artifact. Its API36 render and evidence package remain pending; no visual claim is allowed.

## Latest exact-head API36 result — Main `0a28a200a610fb16d1d136b9ad4bd44681490eaa`, run 47564300672

Basic/JVM/ARM64 package, four-photo classifier, same-session R1-R4 production flow and diagnostic ZIP verification passed. Native Inspector executed all B02-B10 GPU mesh ablations, B15 zero-coverage/gap checks, B13/B14/B17 material texture checks and P01-P08 pass contribution checks. It captured wireframe and source-mapped control-point overlays. It failed afterward while scrolling to the terminal profile-export button; the full chip bottom was 5px beyond the helper's safe-area boundary. A separate stale v1.1 profile assertion was found before retry.

The working-tree repair sets the safe inset to one quarter of the target height (minimum 16px) and expects production profile v1.2. Local `:app:compileDebugAndroidTestKotlin` passes on JDK 21. Exact Main rerun is pending.

KF02 remains a high-fidelity failure despite the successful GPU contribution checks: edge probe support 0.8416 (diagnostic), mean local luma delta 4.2967, and 9.90% at delta 10. The production screenshot remains a faint narrow line with weak corner loops. F2-G11 remains FAIL; no overall pass is claimed.

# F2 Test Results

## Current worktree — v1.6 geometry / v1.7 optical candidate (2026-12-06, based on Main `3e823b3`)

- `:app:testDebugUnitTest` targeted `F2RuntimeContractsTest`, `Stage04_05SvgPathCompilerTest`, `PerimeterIndependentMeshBuilderTest`, and `TaskEnergyControllerF2Test`, plus `:app:compileDebugAndroidTestKotlin`: **PASS** after a stale SVG edit fixture was updated to the active B03 v1.6 move point.
- `python3 scripts/verify_f2_runtime_contracts.py`: **PASS**; current mesh/material contracts, design/runtime copies, manifest entries, SVG lineage and renderer bindings agree.
- F2 design JSON and all packaged F2 SVG files parse; v1.6 source-only geometry comparison renders; `git diff --check`: **PASS**.
- Full JDK21 JVM/Robolectric suite: **RUNNING**. Exact-head hosted API36 KVM rendering, Inspector/ablation, same-session production flow, ARM64 APK and evidence packaging: **PENDING**.
- These local checks do not establish visual fidelity. G11 remains **FAIL** until the next exact-head native KF02 is manually reviewed.

## Current repair — based on Main `95aa279836db8deac3fbdcf5a7c30a1929ae4102`

- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`: **PASS**, 125 tests across 38 JUnit XML files; 0 failures, errors, or skipped tests.
- `python3 scripts/verify_f2_runtime_contracts.py`: **PASS**; active design/runtime contracts, B02–B10 source identities and production consumers agree.
- JSON parsing for the v1.2 mesh/material contracts and B06 derivation record: **PASS**.
- `git diff --check`: **PASS**.
- B06 actual production-mesh-to-B15 mask test: **PASS**, mean alpha >=215/255 and at least 95% of centerline samples alpha>=128.
- Hosted API36 shader compile, GPU framebuffer ablations, native-resolution screenshot review and final ARM64 APK: **PENDING**. F2 high fidelity remains **FAIL** until these captures pass.

The initial full local attempt caught a wrong asset root in the new test and a generic signed-distance gate that conflicted with the measured B15 gold lane. Both were corrected from the emitted file path and exact signed-distance result; focused tests and the full suite now pass.

## Historical test results

### Latest exact Main `3dc41a2` hosted checkpoint — run 47546597850

- Basic/JVM/ARM64 Debug APK and API36 four-photo classifier passed. APK artifact `15944171111` is signed ARM64-only, 100,002,568 bytes; SHA256 `07933a4ced6f25a1bcee9852f42ea39e3e0dff1872c97da2c54e53f8bd05614b`. This is an intermediate checkpoint.
- Native visual artifact `15944498089` contains eight production screenshot stages and a real `C25_DRAW_PROGRESS` capture. The next actual C50 receipt was emitted, but the Android window-commit observer did not report a commit after its timestamp `298669233817`; its last observed commit was `298551143212`. The test timed out after 2.5 seconds. The application continued through real contour stability, snakehead / 黑鱼 reveal and Result Handoff in the device log. The mismatch is isolated to the screenshot host-frame gate; no business event was fabricated.
- The same API36 job's Inspector test wrote the baseline PNG to MediaStore, then failed at `F2_INSPECTOR_SCREENSHOT_DOWNLOAD_EXPORT_FAILED:f2_inspector_baseline_screen.png`. The shell-owned Downloads mirror returned no usable output. The test stopped before controls and framebuffer ablations.
- Recomputed native KF02 metrics: perimeter support `0.906755` (diagnostic only), longest gap `0.045671`, mean local luma delta `4.104307`, and `8.47%` at the diagnostic delta 10. Manual inspection still shows a faint regular line rather than the reference's broad, separated waterlight and corner loops. `F2-G11` remains FAIL.
- The working-tree repair requests a real DecorView frame after a current production draw receipt and stages Inspector artifacts in `/data/local/tmp/FishMaskApi36/f2-evidence` for collection before cleanup. Local forced `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin --rerun-tasks` passed: 38 XML reports / 124 tests / 0 failures, errors, or skips. F2 contract verification, JSON parsing, shell syntax, and `git diff --check` also pass. Exact-head KVM API36 revalidation is required.
- At this ledger snapshot the separate production R1-R4 Actions job was still running. Do not infer its result from the native visual partial report.


## Latest exact Main `4668c7c` hosted checkpoint — run 47542884285

- Exact-head Basic/JVM/ARM64 Debug APK PASS; API36 four-photo real-model classifier PASS (4/4 detections and 4/4 inference calls; locked TFLite SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`); production R1–R4 full flow PASS; evidence packaging PASS.
- Production session `sess_1_1_2` reached `snakehead` / `黑鱼` Result Handoff. Three-photo recognition, replay identity, and cancellation cleanup passed. Its diagnostic ZIP passed entry verification (173,872 bytes; SHA256 `0c929dc78c18f5789601876b9801bb0f97518f54cba30ef3c61681add30c99b0`).
- Native visual test failed during baseline screenshot export with `F2_INSPECTOR_SCREENSHOT_DOWNLOAD_EXPORT_FAILED:f2_inspector_baseline_screen.png`. The MediaStore write completed, but its shell-owned mirror failed. The test did not reach B02/P01/Wireframe or GPU framebuffer ablations. The one-Row-per-chunk preset layout fix is present in Main but was not exercised.
- KF02 native metrics remain coverage `0.906280` (diagnostic only), longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `8.47%` at delta 10. The contact sheet remains a faint narrow outline; F2-G11 FAIL.
- API36 visual artifact `15942218355` and package artifact `15942981464` are retained. APK artifact `15942064334`: 100,002,568 bytes, signed v2, ARM64-only, model/native closure verified; SHA256 `3ac300bdd3b129356989cca3d28c93c4a5c947a105dd9a4e10bcdc4238dc690a`. It predates the evidence-copy repair and visual tuning.
- The local repair copies the published Download file, falls back to `content read` on the MediaStore URI, then to `run-as`; it records byte count or shell diagnostics. Forced `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin --rerun-tasks` completed successfully: 124 tests, 0 failures/errors/skips, and the changed AndroidTest source recompiled. Exact-host API36 retry is pending.
- F2 visual gate remains FAIL; user-device acceptance remains `USER_DEVICE_QA_PENDING`.

## Exact Main `63e96fb` hosted checkpoint — run 47539370678

- Exact-head Basic/JVM/ARM64 Debug APK PASS; API36 four-photo real-model classifier PASS (4/4 detections/classification calls; TFLite SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`); production R1–R4 full flow PASS; evidence package job PASS.
- Production session `sess_1_1_2` reached `snakehead` / `黑鱼` Result Handoff. Three-photo recognition, replay identity, and cancellation cleanup passed. Its 169,601-byte diagnostics ZIP passed all listed entry checks (SHA256 `9dcaafb17df7a06dbd101439996953e8227905d0e9dac1690c000ef4f17aea17`).
- Native visual job: B02 and P01 toggle round trips and Wireframe selection passed; scrolling to the `Complete` motion preset failed. The actual source had iterated `chunked(4)` values inside one `Row` instead of creating a Row per chunk; the later progress presets overflowed the Inspector horizontally. No GPU framebuffer ablations ran.
- The same native production capture remains weak: coverage `0.906280` (diagnostic only), longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `8.47%` at delta 10. Contact-sheet review shows a faint narrow outline, not the reference's layered water ribbons and glints. F2-G11 remains FAIL.
- The artifact collector ran after Android test cleanup had uninstalled the target app, so app-owned Inspector files could not be recovered through `run-as`. The local repair now lays progress presets out in separate Rows, mirrors evidence through `run-as` to a shell-owned Download path, and includes Inspector failure screenshots in collection. `:app:testDebugUnitTest` and `:app:compileDebugAndroidTestKotlin` pass locally (124 tests; zero failures/errors/skips); exact-head API36 verification is pending.
- Exact-source ARM64 APK artifact `15940927489`: 100,002,568 bytes, signed v2, ARM64-only, model/native closure verified; SHA256 `656e19563c90b0fa1088b2714940803d8ecb9365b9e10516fb570ff0640c438a`. This checkpoint predates the active repair and is intermediate only.
- F2 visual gate remains FAIL; API36 user-device acceptance remains `USER_DEVICE_QA_PENDING`.

## Historical Main `e91d59e` hosted checkpoint

- Exact-head run [`47530462353`](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47530462353): Basic/JVM/ARM64 APK PASS; API36 four-photo classifier PASS; API36 production R1–R4 flow PASS; API36 native-resolution visual/Inspector test FAIL.
- Classifier artifact verified 4 detections / 4 classifications against locked TFLite SHA `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. The production runtime exported and verified a 34-file diagnostic ZIP (SHA256 `5bf36915a0d3d87c78f15011bf533c07446f2d99f0e5e6ea938962112f46dc8c`), reached `snakehead` / `黑鱼` and committed Result Actions. Three real-photo sessions, replay identity and cancellation cleanup passed.
- Native visual run confirmed all B02–B10 IDs and nine distinct geometry fingerprints. Its KF02 support/contrast diagnostics were coverage `0.906755`, longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `0.084681` fraction at luma delta 10. These legacy coverage values are diagnostic only; the rendered scene is still not high fidelity.
- Inspector baseline capture and B02/P01 round trips passed. Wireframe remained offscreen after 24 root-space swipes because the clipped target's `boundsInRoot` became `Rect.Zero`; no framebuffer ablations ran. Report: `/tmp/f2-visual-e91/api36-instrumentation/f2_inspector_runtime_report.json`.
- The next local fix uses un-clipped `SemanticsNode.positionInRoot + size` to determine direction, with explicit Inspector header/footer ordering only for a zero-size target. `./gradlew --no-daemon --no-configuration-cache :app:compileDebugAndroidTestKotlin`, `python3 scripts/verify_f2_runtime_contracts.py`, JSON parsing, and `git diff --check` pass. Exact-head KVM API36 retry pending.
- The workflow generated an exact-`e91d59e` signed ARM64 APK. This is a checkpoint artifact and will be superseded after visual repairs.
- APK manifest: 100,002,568 bytes, supported ABI `arm64-v8a` only, SHA256 `5c13832ac7ccea9cf8f471d80eee5ef823b6e02464aa5be1a52fd5d08d1a6c88`; APK signature, source SHA, locked models and native dependencies passed. This is an intermediate checkpoint build.

## Historical Main `bb53d82` hosted checkpoint

- Exact-head Actions run [`47527735187`](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47527735187): Basic compile/unit/ARM64 APK PASS; API36 four-photo classifier PASS; API36 real production R1–R4 flow PASS; native-resolution visual test FAIL in the Inspector scrolling helper.
- The visual job captured the Inspector baseline and passed B02 and P01 toggle round trips. It failed when the `Wireframe` control remained offscreen after 24 swipes against the tagged scrollable Column; no GPU framebuffer ablations ran. The same run's visual contact sheet confirms the production perimeter is still a faint narrow outline, far from the source reference's separated water ribbons and corner loops.
- Exact `bb53d82` ARM64 APK: 100,002,568 bytes, signed and ARM64-only; manifest SHA256 `7c447b843b9c4b85f6a3638401cd68795c8008aab76d61eb0bfd994344e33ac3`. This is a checkpoint artifact, not the final post-repair build.
- Local retry repair switches to full-screen `recognition_scene_root` input coordinates, positions touch events in the visible panel/root intersection, advances the paused Compose clock, and reports root/viewport/target bounds on failure. `./gradlew --no-daemon --no-configuration-cache :app:compileDebugAndroidTestKotlin` — BUILD SUCCESSFUL. Fix-history JSON and `git diff --check` pass. Exact-head hosted retry pending.
- F2 visual Gate G11 remains FAIL. API36 visual acceptance is not claimed.

## Current Main `a707a5f` checkpoint

- Exact-head Actions run `47508853297`: basic compile/unit/ARM64 APK PASS; API36 four-photo real classifier PASS; API36 real production R1–R4 flow PASS; F2 evidence package PASS. Native-resolution visual job failed in the Inspector test on the stale initial B02 selection assertion.
- API36 production screenshot remains the previously known pale regular frame; 100% perimeter support and zero unlit arc do not indicate high fidelity. Exact metrics: mean luma delta `8.7020249`; `29.01998%` at delta 10.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest --tests 'com.yujian.fishmasklab.integration.orb.task.Stage04_05SvgPathCompilerTest'`: BUILD SUCCESSFUL after adjusting B06 within the local legal-region bound.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL; full JVM/Robolectric tests and AndroidTest Kotlin source compile.
- `python3 scripts/verify_f2_runtime_contracts.py`: PASS before source-to-GPU mapping validation was added; rerun against the current contract set before commit.
- F2.1-derived geometry, Inspector fixes and motion milestone records are in the current source revision and have no exact-head hosted API36 evidence yet.

## Inspector test root cause

Run `47508853297` reached the render-only Inspector after a successful real result. It failed at `FishMaskF2InspectorInstrumentationTest.kt:94`: the assertion expected `· B02`, while the actual initial semantics were `[✓ B02]`. The updated test now verifies selected → unselected → selected, advances the Compose test clock after actions, and exports screenshots/report to `Download/FishMaskApi36` for reliable artifact collection. Hosted validation is pending.

## API36 evidence retained

- Production full-flow runtime artifact: `15928976223` from run `47508853297`; real same-session Result Handoff passed.
- Four-photo classifier artifact: `15927908875`; real classifier regression passed.
- Native visual artifact: `15927984515`; its production frame is the pre-F2.1-derivative baseline and Inspector interaction failed as described above.
- Exact Main a707 ARM64 Debug APK artifact: `15927714225`; valid for that checkpoint only, not the current source revision.
- No API36 emulator was run in Cloud. API36 testing occurs only in the existing KVM-enabled GitHub Actions workflow.

## Motion milestone instrumentation (current source revision)

- The authoritative renderer now records real controller milestones after full Orb readiness with `WaterWorldMotionRuntime` scene-clock seconds and controller elapsed milliseconds, under the complete render identity.
- New `TaskEnergyControllerF2Test` coverage verifies the release/contact event cursor returns only new milestones and an empty steady-state result.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL; 124 JVM/Robolectric tests, 0 failures, 0 errors, 0 skipped; revised AndroidTest Kotlin source compiles.
- The milestone record has not yet been exercised by the hosted API36 runtime. F2-G07 stays PARTIAL pending exact-head event data.


## Exact Main 5a0e011 hosted checkpoint

- Exact-head run [47533788302](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47533788302) tested source 5a0e0115a6abcb3304c8055346960c615f9e08d5. Basic/JVM and signed ARM64 APK passed; the API36 four-photo real classifier passed 4/4 detections and 4/4 classifications (the low-confidence preset_fish remained UNKNOWN as required); real production R1-R4 flow passed.
- Production diagnostics reached the same-session Result Handoff for snakehead / 黑鱼, emitted 85 perimeter flow frames, accepted a 1.367 s contour stability receipt, and exported a 34-file diagnostics ZIP whose checksums passed (172,349 bytes; SHA256 51e13c6d4828be81eb8b0b9fb5d7e526e9daf36e93e139f35b8dd84a47a79353). The separate native visual job also exported and verified a 34-file ZIP (179,495 bytes; SHA256 e32eb1cd3d646d3a1dacb5a34adc334c5d258e6836453affc6522282c5553a06).
- Native visual/Inspector job failed before ablations: Wireframe remained [· Wireframe] at (266,42)-(450,126)px. The saved baseline/contact sheet shows the perimeter is still a faint narrow outline. Metrics are coverage 0.906755 (diagnostic only), mean luma delta 4.1043, and 8.47% of samples at delta 10. F2 high fidelity remains FAIL.
- The local follow-up uses a central safe area, direct semantics OnClick, two Compose/UI idle frames and a failure screenshot containing both clipped and layout bounds. AndroidTest Kotlin compilation, runtime-contract verifier, and git diff --check pass locally; the exact-host retry remains pending. The run's signed ARM64 APK artifact is 15939305089, 100,002,568 bytes, SHA256 74a758633d33c491cbfdf91ce4b27c04899d51b5b010fc115bb603273c499b32; intermediate only.

## Exact Main b75441b hosted checkpoint

- Exact-head Actions run [47537001748](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47537001748) passed Basic/JVM and signed ARM64 packaging, the API36 four-photo real-model classifier, and production R1-R4 flow. The JVM report contains 124 tests with zero failures, errors or skips.
- Production session sess_1_1_2 reached snakehead / 黑鱼 Result Handoff after an accepted 1.417s contour-stability interval and 82 real perimeter-flow frames. The 34-file diagnostics ZIP passed all checks (180,578 bytes; SHA256 95527500dfa63c90d4690d7b199adb6a26df9d0e623ebb377f753c5c7b08de52); three-photo, replay identity and cancellation cleanup also passed.
- Native visual job failed before GPU ablations while scrolling to the initial P01 material pass. B02 toggle round-trip passed; P01 stopped partly clipped at y=2310-2374px, below the 2332px safe bottom. Wireframe was not reached. The production comparison still measures mean local luma delta 4.1043 and 8.47% of edge samples at delta 10; F2 high fidelity remains FAIL.
- New local test helper uses slow bounded root drags, unclipped node coordinates for direction, a full safe-area visibility requirement, and a screenshot on scroll failure. AndroidTest Kotlin compilation passes; exact-host rerun is pending. Checkpoint APK artifact 15940231383: 100,002,568 bytes, signed ARM64-only, SHA256 45c8115d3df84c07668d9ace9052df3ac6af3c629f036da1545d53855f9605ae. Intermediate only.

## Exact Main `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` hosted checkpoint — run 47567783152

- Exact-head Basic/JVM/ARM64 Debug APK, API36 four-photo real-model classifier, production R1-R4 runtime, and F2 evidence packaging passed. Native visual/Inspector instrumentation failed; exact source artifacts: ARM64 APK `15952667609`, classifier `15953147487`, production runtime `15952204841`, native visual `15954090695`.
- API36 GPU ablations passed for B02-B10 and P01-P08, including independent mesh identities, B15 zero coverage/gap behavior, and texture/material contribution checks. The Inspector test then failed at its profile export assertion because the test attempted to parse empty clipboard text; production exports a JSON document through `CreateDocument`.
- The full-resolution visual test stopped at C50 after a real contour draw receipt when the DecorView frame observer did not report a newer host commit within 2.5s. Device logs show 201- and 300-frame Choreographer skips. The application runtime still completed recognition/result flow in its separate production job.
- Native KF02 remains visibly below reference: support `0.84158` (diagnostic), longest gap `0.06898`, mean local luma delta `4.29667`, and `9.90%` at delta 10. Manual review rejects high fidelity.
- Local repairs use a 100ms hardware-frame probe then a receipt-timed native screenshot, validate contour pixels at C25/C50/C75/C100, and test the real CreateDocument output. A bounded P04 specular-emission candidate is also in the local diff and has not been rendered by Actions. AndroidTest compilation and runtime-contract verification pass. A forced focused `F2RuntimeContractsTest` rerun passed; Gradle printed its existing missing `app/google-services.json` warning, and no placeholder was added.
- APK artifact `15952667609` is an intermediate 71,011,494-byte ARM64 build from `4ef50ee6ca66b3bb2e9a91c48caf3600cc48f557` and predates the current local changes. No final APK or F2 high-fidelity pass is claimed. Issue #2 remains OPEN; `USER_DEVICE_QA_PENDING` remains separate.


## d648da7 exact-head hosted checkpoint and local v1.3 follow-up

Run [47573060594](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47573060594) passed Basic/JVM/ARM64 packaging, API36 four-photo classifier, production R1-R4 runtime, diagnostics ZIP verification, native contour checkpoint pixel gates C25-C100, and source mesh identities. The native Inspector test stopped at B08 because its screenshot contained the panel while the baseline did not; B08 localization and later ablations are invalid/unreached. Native KF02 remains visibly below high fidelity (diagnostic mean luma delta 4.93141; 13.56% at delta 10).

Local v1.3 geometry contract/resource checks pass. Targeted `Stage04_05SvgPathCompilerTest` and `F2RuntimeContractsTest` plus `:app:compileDebugAndroidTestKotlin` pass after updating the path-edit test to use active B03 v1.3. The full JVM/Robolectric rerun is in progress. Exact-head API36 must validate the source paths and post-hide frame-commit assertion before these changes have runtime evidence.

Local validation complete for the v1.3 source geometry and Inspector frame-capture repair: `:app:testDebugUnitTest --rerun-tasks` passed 125 tests across 38 reports with 0 failures/errors/skips; targeted Stage04_05SvgPathCompilerTest/F2RuntimeContractsTest and `:app:compileDebugAndroidTestKotlin` passed. `scripts/verify_f2_runtime_contracts.py`, all F2 JSON/SVG parsing, and `git diff --check` passed. Hosted exact-head API36 validation is the next gate.

## Current worktree — v1.4 candidate (2026-12-05)

- `:app:testDebugUnitTest --tests '*Stage04_05SvgPathCompilerTest' --tests '*F2RuntimeContractsTest' :app:compileDebugAndroidTestKotlin` — PASS.
- Forced full `:app:testDebugUnitTest --rerun-tasks` — PASS, 125 tests, 38 XML reports, 0 failures, 0 errors, 0 skipped.
- `python3 scripts/verify_f2_runtime_contracts.py` — PASS; all B02-B10 source paths and production consumers connect.
- 20 design/runtime F2 JSON documents parsed; `git diff --check` — PASS.
- Existing build output warns `app/google-services.json` is absent and notes the available Android SDK tools read XML v3 while the SDK package contains v4 metadata. No temporary Google Services config was added. No emulator was started in Cloud.
- These results verify the local v1.4 source and instrumentation only. Exact-head API36 shader compilation, native pixels, all ablations and candidate APK/evidence remain pending.

## Local v1.6 geometry / v1.7 optics candidate — base Main `3e823b315dd5dab9b74c240234117addb80de66d` — 2026-12-06

- Full `:app:testDebugUnitTest` — PASS: 126 tests across 38 XML reports, 0 failures, 0 errors, 0 skipped.
- `:app:compileDebugAndroidTestKotlin` — PASS.
- `python3 scripts/verify_f2_runtime_contracts.py` — PASS.
- 18 F2 design JSON files and 67 SVG files parsed; `git diff --check` — PASS.
- Android SDK metadata v4 compatibility and missing `app/google-services.json` warnings remain present; no temporary SDK package or Google Services config was installed/created. No local emulator was started.
- This validates source/contracts only. The API36 exact-head renderer capture, GPU ablations and manual G11 review are pending; no visual pass is claimed.

## Local v1.7/v1.8 B15 coverage mapping candidate — base Main `3547214b2566ed3458c545cf9c0e48e08e15130a` — 2026-12-06

- Full JDK21 `:app:testDebugUnitTest` — PASS: 127 tests across 38 XML reports, 0 failures, 0 errors, 0 skipped.
- `:app:compileDebugAndroidTestKotlin` — PASS.
- `python scripts/verify_f2_runtime_contracts.py` — PASS; design contracts and APK runtime contracts synchronize.
- B03/B04 edge lane checks — PASS against measured secondary-mask alpha runs; B05/B06 mapped Mesh centerlines — PASS against the actual emerald/gold L8 mask pixels at >=95% support.
- F2 JSON parsing and `git diff --check` — PASS.
- Local source now carries B15 anchor modes, independent mesh cross-section and separate logical-edge normals. No local emulator was run. Exact-head hosted API36 render and manual G11 review remain pending; the previous exact Main KF02 still fails manual fidelity review.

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

## Local v1.10 independent spatial motion candidate — base Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8`

- JDK21 `:app:testDebugUnitTest` and `:app:compileDebugAndroidTestKotlin` — PASS; 127 tests across 38 XML reports, 0 failures, 0 errors, 0 skipped.
- `scripts/verify_f2_runtime_contracts.py` and `git diff --check` — PASS; motion contract v1.2 is synchronized and consumed by the production renderer/shader path.
- Shader spatial deformation now uses each SVG mesh's source-normalized arc and contract-driven path profile. Logical reveal activation and legacy F1 coefficients remain unchanged.
- This is local source validation only. Exact candidate Main API36 shader compilation/render, Inspector ablations and manual G11 comparison are pending; no visual pass is claimed. F2-G15 remains `USER_DEVICE_QA_PENDING`.

## Exact Main `b41420aa020a9c7fe8bc50ed813ff61aa42465b8` — Actions run `47611301447`

- All five jobs passed: Exact-HEAD compile/JVM/ARM64 APK, API36 four-photo classifier, API36 production R1-R4, native-resolution visual/Inspector, and F2 evidence packaging. Artifacts: evidence `15972656187`, native visual `15971874047`, runtime `15971808966`, classifier `15970944756`, APK `15972046491`, JUnit `15972150099`.
- Production API36 report reached `FULL_FLOW_CHAIN_CAPTURED`, same-session `snakehead` / `黑鱼` Result Handoff, and published a 34-entry diagnostics ZIP. SHA256 in the run report: `8fdc65d60187301d49f3e80c41043f3ab864502e5499123e0789b10ea8ec94ed`; archive verification passed.
- Native full-resolution report records 1080×2400 at 420 dpi, host Mesa llvmpipe, all required KF frames, MP4, Inspector and GPU framebuffer ablations. Automated evidence collection passed; manual KF02 comparison still fails G11. Diagnostic support `0.962892`, longest gap `0.009039`, mean local luma delta `12.7151`, and `62.46%` of samples at delta 10 do not meet the 80% diagnostic comparison fraction and do not establish high-fidelity acceptance.
- The separate local v1.10 candidate uses each independent source-normalized path arc for F2 ambient deformation. It has not been included in run `47611301447`; exact-head API36 validation is pending after the next ordinary Main push.


## Exact Main `c676286667b3f375a1559c0f56596d4fc682f733` visual diagnosis — run `47614594587`

- Exact-head JDK21 build, 127 JVM/Robolectric tests, AndroidTest Kotlin compilation, signed ARM64 Debug APK, API36 four-photo real-model regression (4/4), same-session production R1–R4, Result handoff and 34-entry diagnostic ZIP all passed.
- The native visual/Inspector instrumentation methods exited successfully and captured the production frames and 33 framebuffer ablations. The final verifier failed at C25 because it required gold pixels before the contour's gold segment appears. C25 records 2,071 changed blue-or-gold contour pixels and zero gold; C50 records 6,942 total / 2,642 gold, so the contour is present and the per-stage gold condition was invalid. The corrected repository verifier passes against the c676 artifact.
- Exact KF02 manual comparison still **fails G11**: the edge reads as a pale regular cyan frame, corner curls are tight/symmetric, and emerald/gold strands remain weak.
- Source audit confirmed the post-completion shader path promotes `revealMask` to 1 for the full path. The new unhosted candidate separates logical propagation from post-completion source-arc energy windows, keeps B15 coverage and event-local bloom independent, and derives B02-B04 v1.7 with broader non-periodic asymmetric turns. It has not yet been rendered; no visual pass is claimed.
- Local targeted F2 contract/SVG tests passed. The full `:app:testDebugUnitTest` and `:app:compileDebugAndroidTestKotlin` then passed: 127 JVM/Robolectric tests in 38 reports, 0 failures/errors/skips. `scripts/verify_f2_runtime_contracts.py` and `git diff --check` pass. Exact-head API36 rendering for this source candidate is pending Main push.

## Exact Main `c7b78c9fc094d5600c03bf1decdb02f6043046af` — run `47623923392` and local v1.9 candidate

- Exact-head hosted checkpoint `47623923392` passed all five jobs: signed ARM64 APK/JVM, 4/4 API36 model detections and classifier calls, same-session production R1-R4 Result Handoff with a verified 34-entry diagnostic ZIP, and native-resolution Inspector/33 GPU ablations. Artifacts: APK `15976633912`, classifier `15976757702`, basic test `15976887857`, native visual `15977173489`, production runtime `15977261988`, combined evidence `15977781459`.
- Manual review of exact c7 KF02 still fails G11: narrow pale cyan outline, large fine corner curls, weak separate emerald/gold strands and glints. Diagnostics: 35.49% edge support, 10.47% longest gap, mean local luma delta 5.05, and 25.93% at delta >=10. P05/P06 mean-luma contributions are 0.192/0.148; B15 zero-coverage equivalence passed. Automated evidence completeness does not establish visual fidelity.
- Local v1.9 replaces only B07-B10 with compact, independent asymmetric curls bounded to <=110 reference units and outside the photo boundary; material assignments preserve the authored gold/cyan roles. The APK manifest generator now reads the active B02-B10 source paths from the embedded F2 mesh contract. The production Kotlin schema pin was advanced to mesh v1.9 after the first targeted run correctly failed with `F2_MESH_CONTRACT_SCHEMA_UNSUPPORTED`.
- Local validation after that repair: `:app:testDebugUnitTest` PASS, 127 tests / 38 reports / 0 failures/errors/skips; `:app:compileDebugAndroidTestKotlin` PASS; F2 runtime contract verifier PASS; APK manifest helper tests PASS (3/3); `git diff --check` PASS. Exact v1.9 API36 rendering, visual review, final APK and evidence are still pending. G11 remains FAIL.

## Local v1.10 post-propagation visibility candidate — base Main `9be6041ff503e766afe3faef6367b9d9f04370f3` — 2026-12-06

- Focused `F2RuntimeContractsTest` — PASS after updating stale shader-source assertions to verify the new local-energy gate and reveal-gated Fresnel output.
- Full JDK21 `:app:testDebugUnitTest` — PASS: 127 tests across 38 XML reports, 0 failures, 0 errors, 0 skipped.
- `:app:compileDebugAndroidTestKotlin` — PASS; `:app:assembleDebug -Pf2Arm64Only=true` — PASS.
- `python3 scripts/verify_f2_runtime_contracts.py` and `git diff --check` — PASS.
- `scripts/create_f2_apk_manifest.py` — PASS on the local candidate: arm64-v8a only, 6 native libraries, 18 model assets, B02-B10 active geometry paths present, signature and APK ZIP valid, BuildConfig source identity matches base Main `9be6041`.
- Existing Cloud warnings remain: Android SDK XML metadata v4 exceeds this installed parser's v3 support, and `/home/agent/.android/analytics.settings` is not writable. Tasks completed successfully; no local emulator was started.
- This is source/build evidence only. Hosted API36 shader/framebuffer/Inspector validation and manual G11 review for this candidate remain pending; exact Main `9be6041` still fails G11.

## Local F2.2 optical profile v2.1 candidate — base Main `508207fc35801e32ac177795b4563e7fb79d6808` — 2026-12-06

- Candidate values: P04 specular emission gain 0.50 (declared max), P05/P06 emission gains 0.22/0.24 (declared maxima), filament cross-section sigma 0.20, flow floor 0.68 and gold segment floor 0.40. Coverage, reveal, local-energy, B17 tint, alpha scale and per-layer alpha caps are unchanged; zero B15 coverage still contributes zero emission.
- `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` — PASS: 128 JVM/Robolectric tests in 38 XML reports, 0 failures, 0 errors, 0 skipped; AndroidTest Kotlin compile passed. The first attempt encountered a full shared temporary filesystem (315 MB free) and failed Robolectric native-library extraction/temp-directory setup. After removing only downloaded prior-run artifacts from `/tmp`, the full rerun passed.
- `python3 design/stage04-05-waterlight/f2/tools/sync_f2_runtime_contracts.py` — PASS; source/runtime contracts synchronized. `python3 scripts/verify_f2_runtime_contracts.py` — PASS; 180 runtime assets and four model assets verified; `git diff --check` — PASS.
- This is local source validation only. Exact-head API36 shader/render, B02-B10/P01-P08 ablations and manual KF02 high-fidelity review are pending. No visual pass is claimed; G11 remains FAIL.


## Exact Main `9d797e6` hosted checkpoint and local candidate `fc14cfc` — 2026-12-06

- Exact-hosted Actions run `47652627952` passed all five jobs: Basic/JVM/ARM64, four-photo API36 classifier, production API36 R1–R4 flow, native-resolution visual/Inspector, and evidence packaging. Artifacts: APK `15988638585`, classifier `15989766013`, production runtime `15989701427`, native visual `15989499530`, evidence `15989988007`, JUnit `15989585696`.
- The real production flow reached same-session `snakehead` / `黑鱼` Result Handoff and exported a verified 34-entry diagnostics ZIP. API36 native capture exercised the production Renderer, Inspector, B02–B10 meshes and P01–P08 material ablations; automated evidence passed.
- Manual comparison of the exact 1080×2400 KF02 still fails G11. P05/P06 mean luma deltas are 0.264/0.215 and P07 is 0.029; B15-zero equivalence passes. Those measurements explain weak visible strands/glints and do not imply a visual pass.
- Candidate `fc14cfc19dd0adc3c5913a08e2a18eace756cc66` preserves the F1 receipt chain and frozen alpha caps while widening B03–B06 independent material cross-sections, strengthening separate emerald/gold display color and bounded P05/P06 emission, increasing local refraction scales, and adding propagation-gated side-midpoint B11 glints. `F2_SHADER_MATERIAL_CONTRACT.json` and the runtime verifier now declare/match these bounds.
- Local `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed: 128 tests / 38 XML reports / 0 failures, errors or skips; AndroidTest Kotlin compile passed. `scripts/verify_f2_runtime_contracts.py`, JSON parsing and `git diff --check` passed. The first attempt correctly exposed stale parser/validator alpha and emission bounds; those were repaired and the full rerun passed.
- Exact-head Actions run `47657642299` for fc14 is running. Its native visual, material ablations, ARM64 APK and evidence package remain pending. No visual pass or final APK claim is made. HUAWEI CMS-AL20 review stays `USER_DEVICE_QA_PENDING`.

## Exact fc14 Main checkpoint and local F2 v2.4/v1.11 candidate — 2026-12-06

Exact Main `fc14cfc19dd0adc3c5913a08e2a18eace756cc66`, Actions run `47657642299`, passed all five jobs. The native 1080×2400 production KF02 still **fails F2-G11**: photo water remains a regular cyan outline, and separate jade/gold strands and localized glints remain too weak. B05/B06 target-ROI deltas were 2.294/2.071, P05/P06 were 0.468/0.456, and P07 was 0.029; these measurements are diagnostics, not visual acceptance. The run did pass real same-session R1–R4/Result Handoff, 4/4 classifier, Inspector/33 ablations, ARM64 packaging and evidence collection. Artifacts: APK `15991223217`, runtime `15991511615`, native `15991733130`, evidence `15991603547`, classifier `15991701716`, JUnit `15990659265`.

The next local candidate bounds body alpha and refraction to the F2 search ranges, widens independent B02–B06 support, raises P05/P06 emission only to the existing shader bounds, enlarges gated glints, and leaves receipt, B15-zero, recognition, and renderer ownership unchanged. The first test run caught only stale test expectations for the prior alpha values; after updating those assertions, the full local suite passed 128/128 tests in 38 reports, AndroidTest Kotlin compilation, F2 contract verification, JSON asset parity and `git diff --check`. Candidate code is not yet in the exact-head Actions run. No visual pass is claimed; G11 remains FAIL and G15 `USER_DEVICE_QA_PENDING`.

## Exact Main `ed6b7e1` visual checkpoint and motion v1.5 candidate — 2026-12-06

- Actions run [47663114698](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47663114698) completed all five jobs: exact-HEAD JVM/ARM64 build, four-photo API36 classifier, production R1–R4 full flow, native-resolution Renderer/Inspector/ablations, and F2 evidence packaging. Artifacts: APK `15993741517`, runtime `15994066094`, classifier `15994161061`, native visual `15994232486`, combined evidence `15994571823`, JUnit `15993562606`.
- The production API36 flow captured same-session `FULL_FLOW_CHAIN_CAPTURED`, `snakehead / 黑鱼`, Result Handoff, replay/replacement/cancel coverage, and a 34-entry diagnostic ZIP. All ZIP entries verified. The native visual run used API36 `sdk_gphone64_x86_64` at 1080×2400 / 420 dpi on Mesa llvmpipe.
- Manual review of exact KF02 still **fails G11**. It shows a pale, regular cyan perimeter line with weakly separated strands and sparse glints. Diagnostics only: support `0.748335`, longest gap `0.034253`, mean local luma delta `17.1263`, and `57.42%` of samples at delta 10. B05/B06 target-ROI mean luma deltas are `3.8491/3.4321`; P05/P06/P07 are `0.8684/0.8270/0.0540`. Ablations confirm causal output; these values do not establish reference fidelity.
- Evidence-based root cause: after propagation, B02-B04 each kept a 0.30 local-energy undercurrent. Their overlapping residual water bodies left a regular outline between bright moving windows. The local motion v1.5 candidate lowers only this floor to 0.06; authored B15 alpha coverage, moving energy windows, propagation/event receipts, material alpha caps, renderer ownership and recognition behavior remain unchanged.
- Local verification of the current candidate passes: 128 JVM/Robolectric tests across 38 XML reports, 0 failures/errors/skips; `:app:compileDebugAndroidTestKotlin`; `scripts/verify_f2_runtime_contracts.py`; design/runtime JSON mirror parity; JSON parsing; and `git diff --check`. The first attempt ran with 224 MB available and failed 17 Robolectric cases with `No space left on device`, plus a stale 0.30 test assertion. After removing obsolete temporary F2 downloads from `/tmp`, free space was 19 GB; the full rerun passed.
- The exact ed6b checkpoint APK is 100,052,323 bytes, ARM64-only, signature/ZIP/model/native closure verified, SHA256 `a4dd2f10c91d38a756b507d7423b2ea9d48545ff6b0c98f4d2368415559a1905`. It predates the local v1.5 candidate and is an intermediate artifact.
- F2-G11 remains FAIL; F2-G15 remains `USER_DEVICE_QA_PENDING`. Commit the local motion candidate by ordinary fast-forward and run exact-head API36 before claiming its visual result.


## Exact Main `f0d2d99` checkpoint and local F2.2 material v2.5 candidate — 2026-12-06

Actions run [47668472951](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47668472951) passed all five jobs. Artifacts: ARM64 APK `15995991447`, classifier `15996351449`, runtime `15996262144`, native visual `15996662092`, evidence `15996601812`, JUnit `15995782175`. The four-photo classifier passed 4/4; production API36 reached same-session R1-R4 `snakehead` / `黑鱼` Result Handoff and verified the diagnostics ZIP; native production Renderer and Inspector ablations completed.

Manual review of exact-head 1080×2400 KF02 still fails G11: the photo frame reads as a pale, regular outline, and separate emerald/gold filaments and corner glints remain weak. P04/P05/P06/P07 mean luma deltas were 4.407/0.902/0.845/0.048; B05/B06 target ROI means were 3.975/3.493. These are diagnostic values and do not establish visual acceptance.

The local material v2.5 candidate narrows and arc-pulses P04, adds bounded B15/B17-gated P05/P06 emissive tint while retaining authored B17/material color, and profiles B11 corner atlas cells/sizes plus diagonal rays. Independent geometry, business receipts, B15-zero semantics and recognition behavior are unchanged. Local verification: 128 JVM/Robolectric tests / 38 reports / 0 failures, AndroidTest Kotlin compilation, F2 runtime verifier, byte-identical design/runtime material contract and `git diff --check` PASS. Candidate exact-head rendering and manual G11 review are pending. No final APK is claimed; F2-G15 remains `USER_DEVICE_QA_PENDING`.


## Exact Main `64503b2a07929d1dd92301778de54a5dd415305c` — Actions `47674627370`; local v2.6 candidate

All five hosted jobs passed: exact-head JVM/ARM64 APK, four-photo API36 classifier, production R1–R4 full flow, native-resolution Renderer/Inspector ablations, and combined evidence packaging. Artifacts: APK `15998232100`, classifier `15999075213`, runtime `15998412162`, native visual `15998079237`, evidence `15999775069`, JUnit `15998252971`. The exact ARM64 APK is `100053343` bytes, SHA256 `e48d572e0b791fc09b8c89ad12a0c00cc2aabd7f15313c45b9936f7b6d89b886`. Production Result Handoff is `snakehead / 黑鱼`; the same-session diagnostics ZIP has 34 verified entries.

Manual KF02 comparison still **fails G11**. Diagnostic deltas (not pass thresholds): P04/P05/P06/P07 = 0.924/1.200/1.035/0.080; B05/B06 target ROI = 3.595/2.999; B11 mean = 0.068. The top-left reference crop shows a bright corner glint that is nearly absent in the candidate. Source inspection found the direct-LDR particle shader applies its old shoulder curve to the display-referred B11 sprite/glint (1.0 maps to 0.6897). Local v2.6 clamps only B11 directly to sRGB and preserves the old curve for every other particle kind.

Local verification of v2.6: 129 JVM/Robolectric tests in 38 reports, 0 failures/errors/skips; AndroidTest Kotlin compile; F2 runtime-contract verifier; design/runtime contract parity; `git diff --check` pass. Exact-head rendering of v2.6 is pending. G15 remains `USER_DEVICE_QA_PENDING`.


## Exact Main `fe3ffdda44dd80f0cf590745775a3694203bb4dc` — run 47692091172; v2.2 candidate local validation

- All five exact-head Actions jobs passed on `fe3ffdda44dd80f0cf590745775a3694203bb4dc`. Artifacts: ARM64 APK `16004983043`, native visual `16006631136`, runtime `16005997314`, classifier `16005757462`, JUnit `16005646557`, combined evidence `16006636306`. Same-session production R1-R4, real `snakehead / 黑鱼` Result Handoff, four-photo classifier and 34-entry app diagnostic ZIP passed.
- Manual review of `KF02_PERIMETER_COMPLETE.png` still FAILS F2-G11: a broad regular B02 photo rim dominates the independent side-ribbon layers. GPU ablations measured B02 mean luma delta `3.1468`, B03 `0.2795`, B04 `0.7821`; B15-zero and P01 body-off are pixel-identical.
- Candidate `f2/F2_CROSS_SECTION_CALIBRATION_V2.2.json` restores only B02 base width from `0.038` to the authored F0 `0.028 PhotoW`. B03/B04 move/widen adjustments were withheld because their measured P10 transparent gaps are only 5.22/5.8 reference units.
- Local verification: targeted `F2RuntimeContractsTest` PASS; full `:app:testDebugUnitTest` PASS (129 tests / 38 XML reports / 0 failures, errors or skips); `:app:compileDebugAndroidTestKotlin` PASS; runtime contract verifier PASS; locked asset check PASS (180 runtime assets, 4 models); `git diff --check` PASS.
- The local v2.2 candidate has no exact-head visual evidence yet. G11 remains FAIL, G15 remains `USER_DEVICE_QA_PENDING`.

## Exact Main `2565f379861d25b9aa99c78061b63c2b33e39822` — Actions `47739131631` and local visibility repair

All five exact-head jobs passed: JDK21/JVM/ARM64 APK, API36 classifier, production R1–R4/Result flow, native-resolution production capture/Inspector/ablation, and evidence packaging. Artifacts: APK `16024939958`, classifier `16025222252`, production runtime `16026210796`, native visual `16025739521`, evidence ZIP `16025953045`, JUnit `16025441667`.

Manual comparison of KF02/KF03/KF04 from the native visual artifact against both frozen references fails G11. KF02 B03 left is a faint cyan line with a small green section; B04 right is a narrow cyan trace at the rim. In KF03–KF04, the real fish-branch event and draw/arrival receipts exist, but the visible connection is still a thin, low-contrast cyan/gold trace. GPU ablation is diagnostic only; no image metric overrides the manual comparison.

For same-session `sess_1_1_2`, direct monotonic event records in `runtime_breadcrumbs.jsonl` / `gl_runtime_events.jsonl` report Orb output at `191.008700s`, photo contact at `193.761053s` (+`2.752353s`), first `TOP_JOIN_RENDERED` at `196.758475s` (+`2.997423s` after contact), perimeter continuous-flow receipt at `205.124239s`, fish branch start at `205.228455s`, and accepted arrival at `207.529851s` (+`13.768798s` after contact). A semantic split event is absent: `NOT_MEASURED`. These are API36 emulator timestamps on Mesa llvmpipe and do not establish Huawei device speed. The end-state receipt snapshot carries a later contact timestamp than the direct onset event; these values are taken from the timestamped onset/event records.

The local follow-up raises only the post-propagation B03/B04 visibility floor (0.30 to 0.65, still multiplicatively gated by B15 alpha) and the existing fish-branch water/gold trace width and source-side alpha. It does not alter event timing, geometry, recognition, Orb ownership, scene layout or the B15 zero-coverage gate. JDK21 `:app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passes: 131 tests / 38 XML reports / 0 failures, errors or skips; the F2 contract verifier, JSON parsing and `git diff --check` pass. This candidate is not yet hosted or visually reviewed; G11 stays FAIL.
