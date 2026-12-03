# RecognitionScene Visual Fidelity V2.1 Progress

**Task:** `FISH_MASK_RECOGNITION_SCENE_REBUILD_VISUAL_FIDELITY_V2_1`

**Contract:** `RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1`

**Tracking:** [GitHub Issue #2](https://github.com/pan277942135/Fish-Mask-Demo/issues/2)

**Target:** `main` only

**Baseline SHA:** `fb39ef1f0967f334594169504c6e313e3f4906ec`

**Latest Main before current branch-gate repair:** `f5edae46dabd212c5d0547d478e48968f5235ae9` (`fix: restore visible perimeter water light`)

**Latest tested production full-flow runtime PASS:** `63e67c871ec530c0df39a3986a7ddc4fa7b67b67` (parent of the current Main). Actions run `47065352260` passed the reduced-viewport production flow, including the full same-session receipt chain. Its native-resolution job instead exposed the branch gate expiring after a slow GLES frame; Main `f5edae4` contains the separate L1/L2 perimeter visibility repair, with exact-head run `47066732120` evaluating that shader change.

**Updated:** 2026-12-03 (Asia/Shanghai)

## Goal state

Active. The closed Issue #1 remains the historical full-flow record. Issue #2 is the V2.1 visual rebuild tracker. HUAWEI CMS-AL20 acceptance remains `USER_DEVICE_QA_PENDING` and does not block hosted engineering completion.

## Admission and source lock

- Repository: `pan277942135/Fish-Mask-Demo`; origin: `https://github.com/pan277942135/Fish-Mask-Demo.git`.
- Branch: `main`; worktree was clean before V0 edits.
- Fetched `origin/main` equals the requested baseline SHA `fb39ef1f0967f334594169504c6e313e3f4906ec`.
- GitHub CLI authenticated as `pan277942135`; `git push --dry-run origin main` returned `Everything up-to-date`.
- Persistent Codex Goal is active for V0–V6 and exact-head delivery.

## V0 — current page, rendering and asset audit

### Production call graph after V1 implementation

```text
FishMaskHomeScreen
├── camera route / home empty state
├── non-empty recognition route
    └── RecognitionSceneScreen (full-screen; one RecognitionSceneLayout)
        ├── Tab2WaterWorldCanvas (only production recognition GL host)
        │   └── one Tab2WaterWorldSceneRenderer
        ├── Compose photo fallback until the valid GL photo draw receipt
        ├── FishContourGlowCanvas gated by the current real contour identity
        ├── RecognitionSceneOverlay
        └── TaskSceneLayoutSnapshot.fromComposeWindowBounds
├── diagnostic export / snackbar / source ModalBottomSheet
└── BackHandler and ViewModel callbacks
```

`RecognitionSceneScreen` owns one full-screen layout and one GLES3 host. The host draws the underwater background and Orb first, then Orb energy, the real photo, an actual same-frame framebuffer refraction snapshot, L1–L4 GPU materials, the real contour branch and contour overlay. `Tab2WaterWorldCanvas` shows the GLES surface only after a valid same-frame scene-base receipt; the Compose photo fallback remains until the GL photo draw receipt is valid. API36 full-flow evidence now verifies this runtime chain. Native-resolution screenshots and manual visual review remain pending.

### Deprecation and reuse map

| Old production structure to remove from recognition routing | Mature capability to retain |
| --- | --- |
| Radial-gradient page shell, recognition `BrandHeader`, weighted workspace | `FishMaskViewModel`, state machine and pipeline ownership |
| `PhotoStageSection` and its inset viewport/fallback layout | Single `Tab2WaterWorldCanvas` / GLES3 host |
| Recognition use of `BottomActionArea` as a height-taking column | Single `Tab2WaterWorldSceneRenderer` and live renderer receipts |
| Old page-local photo/Orb coordinate derivation | Photo upload queue, bitmap leases, generation/session/replay identity |
| GL visibility coupled to photo-ready status | Orb/WaterWorld owners, motion runtime, task energy, perimeter GPU materials, branch renderer |
| — | `FishContourGlowCanvas`, real contour gate, stability/species/result receipts |
| — | Existing picker, camera/permission, source sheet, snackbar, BackHandler, diagnostic ZIP |

`Tab2LayoutGeometry`/`Tab2PageLayoutSnapshot` is not called from production but is a second geometry model alongside the production `TaskSceneLayoutSnapshot`. The allocator silently degrades to 24 px while its page snapshot uses a 48 px threshold. V1 must consolidate around one live `RecognitionSceneLayoutSnapshot` and report `VISUAL_LAYOUT_UNSATISFIABLE` when the agreed minimum cannot fit; it must not call undersized Orb a successful layout.

### Frozen references and resources

- The requested visual-master path under `app/src/main/assets/models/` does not exist. The frozen reference with the requested SHA is `docs/ai-orb-integration/p0-01/references/水光触达鱼体：水下生态轨迹.png`, SHA256 `4c2c111c851782a740e10e9ae72340a6f1da7b12f83b9550ca6853fac2984a84`, 1672×941 RGB. Reference-only; do not package it.
- The production background loader uses `water_world_v2_1/tab2_underwater_bg.png`, SHA256 `f3dc1549919f48f939df5a6cf5baf18fb6846164c6f857df8e20cfe247b495ba`. The reused WaterWorld original is `water_world_v2_1/01_REUSED_ASSETS/01_BACKGROUND/background.png`, SHA256 `291e38407d556ac0cb8d9b85f6b5c72b5f66cda61075f7fcde24ee9f837705a2`.
- Existing resource manifest audit passed via `python3 scripts/verify_p0_02_runtime_assets.py`: 180 locked runtime assets and 4 model assets verified. No model or runtime asset was changed.
- Existing renderer source confirms production owners for background, WaterWorld, Orb volume/composite, task energy, photo draw, refraction capture, L1–L4 and fish branch. Dynamic visual fidelity still requires API36 runtime receipts/screenshots; source presence is not runtime acceptance.

### V1–V6 dependency sequence

1. **V1:** New route/root, one full-screen GL host, one authoritative layout, independent Compose overlay, real background/Orb base draw visibility.
2. **V2:** Correct full-resolution photo placement, Orb energy and true photo-contact/refraction receipt.
3. **V3:** Complete, continuous real L1–L4 perimeter and flow receipt chain.
4. **V4:** Real active-perimeter frontier to true mask contour branch, with actual GPU material/draw receipts.
5. **V5:** Real contour draw and 1000 ms stability followed by classifier result and result-handoff receipt.
6. **V6:** Raw-resolution API36 hosted visual run; same-session receipt checkpoints; original-resolution screenshots/MP4/contact sheet; motion/layout/material metrics and manual pixel review; diagnostics ZIP, Debug APK/SHA256 and exact-head CI.

## Milestone ledger

| Milestone | State | Evidence | Next action |
| --- | --- | --- | --- |
| Source admission | PASS | Exact baseline SHA, clean initial tree, origin and push dry-run recorded above | Keep main-only; fetch before each push |
| V0 audit/contract | PASS | Contract, AGENTS and progress ledger committed as `54ccd70e820312dda4fb4a65db5e672045adf3a5`; pushed to `origin/main`; initial manifest check passed | Begin V1 and create receipt-backed scene-base visibility |
| V1 RecognitionScene and full-scene visibility | Implemented; API36 full-flow proof passed | Main `bc298f8` reaches valid same-frame background + Orb base draw receipts on the production route | Review its native-resolution visibility in the visual artifact |
| V2 Orb energy, photo contact and refraction | API36 full-flow proof passed | Same-frame photo-contact receipt at frame 93; source framebuffer 0 copied into a complete, valid RGBA8 FBO snapshot; endpoint error 0.20 px | Inspect contact and refraction visually in receipt-gated KF01 |
| V3 L1–L4 perimeter and continuous flow | API36 full-flow proof passed | One identity carried all L1–L4 across 81 frames for 16.76 s; continuous flow times advanced from 1.1 s to 9.1 s | Review coverage, motion and distinct layer appearance in screenshots/MP4 |
| V4 real fish branch | API36 full-flow proof passed | Real Bezier branch reached the contour anchor with zero anchor error and six submitted draw layers including arrival spark | Review branch path and arrival appearance in KF03/KF04 |
| V5 contour, stability, species reveal and handoff | API36 full-flow proof passed | Real contour remained stable for 1.099999956 s over 9 draw receipts; TFLite revealed 黑鱼; Result Handoff accepted on the same session | Review C25–C100, S01, R01 and R02 screenshots |
| V6 hosted API36 visual gate | In progress; native flow and appearance still fail separate gates | Run `47065352260` on `63e67c8` passed reduced-viewport flow but native flow stayed `PLAYING` without branch/contour/result. Its 1080×2400 artifact `15700367404` contains KF01–KF03, MP4 and diagnostics. Frozen perimeter metric remains 16.6% coverage / 12.94% largest gap on this pre-shader-repair SHA. Exact-head run `47066732120` on Main `f5edae4` has Basic, classifier and reduced-viewport flow passing; native visual job is evaluating the L1/L2 repair. | Inspect exact-head f5 screenshots/metrics, then run the branch-latch repair through full native API36 evidence |
| Final exact-head APK/CI | Not complete | Exact-head `f5edae4` Debug APK is signed by Actions; V6 still lacks KF04–R02, accepted native visual metrics and a final exact-head run after the branch-latch repair | Keep Issue #2 open and regenerate final APK/diagnostics after the native flow reaches Result Handoff |

## Test and delivery evidence

- V0 resource integrity check: `python3 scripts/verify_p0_02_runtime_assets.py` — PASS (180 runtime entries; 4 model assets).
- `./gradlew --no-daemon testDebugUnitTest assembleDebug` — PASS: 94 tests, 0 failures/errors/skips; APK signature verified with `apksigner`; exact-checkpoint local APK SHA256 `ee041619190cfbe8a87098978b2cbb91c018710c33a13b1b0e512f2fb5b15c17`.
- Exact-head Actions run `47038329070`, Basic CI — PASS; hosted Debug APK artifact SHA256 `2f672c364c23244218c44b96d24467e85cb01d6bc5ec9872e967c9974b24c071`, signature and 180 runtime assets plus 4 models verified. Hosted and local APK hashes differ because CI creates a temporary signing key.
- Run `47038329070` exposed the missing `android.util.Log` import at `FishMaskRecognitionSceneVisualInstrumentationTest.kt:355`; its three API36 jobs stopped before Instrumentation. The import was fixed in Main `5ca360c`.
- Exact-head Actions run `47040301615`, Basic CI — PASS for `5ca360c`: hosted Kotlin compile passed; 31 JUnit reports show 94 tests, 0 failures/errors/skips; hosted APK SHA256 `1e91057a73982444a8f9d2cd53166ef3cef35c323eb9ec4fb43fd7539d6a4c2f`; APK v2 signature and 180 runtime assets plus 4 models independently verified. Artifact: [Debug APK](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15686464169).
- The same run's API36 classifier regression — PASS: both instrumentation methods passed (1 test each); four frozen photos were detected/classified with real YOLOX and TFLite using model SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. `preset_fish` honestly returned UNKNOWN at 0.187; the others returned 黄骨鱼、黑鱼、草鱼. Artifact: [classifier evidence](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15687969055).
- The same run's production full-flow job — FAIL: the app loaded models, recognized the real `preset_snakehead` photo and drew a closed Mask contour, but refraction/contact/perimeter sequence and branch arrival were absent; it ended at contour stability timeout before reveal/handoff. The runtime generated a 31-file diagnostics ZIP; SHA256 `d149dcd179f1903402294c8852b8c3e9e614be19e47bc0c1f2fd9c1c8bcb42db`; ZIP internal SHA256SUMS verification passed. Artifact: [runtime diagnostics](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15687614734).
- Runtime evidence: `Refraction` was marked `FAILED` on the startup frame with “no same-frame actual photo draw receipt”; this prevented later contact, continuous L1–L4 flow and branch receipts. GL reported 6.49 FPS while `ContourStabilityTracker` reset on gaps above 150ms. Main `bc298f8` defers snapshot capture until a real photo receipt exists and permits gaps up to 250ms without changing the required 1,000ms/eight-frame measured stability; the API36 full-flow replay now passes.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest --tests com.yujian.fishmasklab.renderer.ContourStabilityTrackerTest` after the working-tree repair — PASS (`BUILD SUCCESSFUL`). The new 160ms/approximately 6 FPS case completes only after 1.12s and eight actual draw receipts.
- Full local `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest` after the working-tree repair — PASS: 31 reports, 95 tests, 0 failures/errors/skips.
- Earlier Cloud-local AndroidTest compilation at Main `62cfddc` was blocked by unreachable `dl.google.com`; no Maven override or dependency substitution was made. Hosted AndroidTest compilation passed at `5ca360c`.
- The native-resolution visual job for `47040301615` failed before the runtime repairs: after its 15-minute window it had no checkpoint receipts and failed at Result Handoff. Device MP4 segments were present, but concatenation failed on duplicated relative paths; failure-state app-private files were unavailable after instrumentation uninstalled the app. Artifact id `15689887352`.
- Python verifier syntax, API36 runner shell syntax, workflow YAML parse and `git diff --check` — PASS at the implementation checkpoint.
- The managed Cloud workspace itself did not run an emulator. Hosted KVM/API36 instrumentation ran on GitHub Actions: reduced-viewport production full flow passed at `bc298f8` and again at `3749bf0`; the native-resolution visual job on `3749bf0` completed and failed at contour stability before V6 acceptance.
- HUAWEI CMS-AL20 / Android 16 user-device QA remains `USER_DEVICE_QA_PENDING`.
- Exact-head Actions run `47043491155` on Main `bc298f8f13750f4755552cf72f672a66b78bfd59` — Basic CI/job — PASS: hosted full suite and APK validation passed. Debug APK artifact id `15689207032`; APK SHA256 `e140fbd1d16ea8f961e8a173d2e976928272ca048bcd87dffa9afbc304621296`, size 216,734,281 bytes; signature and 180 runtime + 4 model assets independently verified.
- Run `47043491155` API36 classifier job — PASS: all four frozen photos were detected by real YOLOX and classified by the official TFLite model. Model SHA256 remains `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`; `preset_fish` returned UNKNOWN at 0.187 and the remaining fixtures returned 黄骨鱼、黑鱼、草鱼. Artifact id `15689952074`.
- Run `47043491155` API36 production full-flow job — PASS: `FULL_FLOW_CHAIN_CAPTURED` on one identity (`sess_1_1_2`, context 1, photo 1, task 2, replay 1, layout 2). Actual photo contact and refraction share frame 93; FBO is complete/valid; L1–L4 recorded 81 frames over 16.76 s; the real branch reached its Bezier contour anchor; contour stability measured 1.099999956 s over 9 actual draw frames; TFLite revealed 黑鱼 (`snakehead`, 0.86867946); Result Handoff accepted. Diagnostic ZIP contains 31 files; SHA256 `6e5aa5277abca26100c96a98b972cb901da9ef944b4859356d78d0505209e96a`; artifact id `15689387595`.
- The `bc298f8` full-flow pass validates the startup Refraction retry and 250 ms maximum inter-draw gap while preserving the required 1-second, real-draw stability receipt. This fixes both runtime defects first observed in run `47040301615`.
- Local `./gradlew --no-daemon --no-configuration-cache :app:compileDebugAndroidTestKotlin` for the pending evidence-collector changes could not resolve Google Maven because this Cloud environment could not reach `dl.google.com`; it failed before AndroidTest source compilation. No mirror or dependency override was introduced. The exact-head hosted Basic CI/API36 compile remains the acceptance check for those changes.
- A local concat smoke check with two captured MP4 segments produced a playable 306.9-second merged MP4 using absolute concat-list paths; shell syntax and `git diff --check` pass. The corrected runner script and richer failure-state receipt export are still uncommitted and need an exact-head hosted replay.
- The `47043491155` native-resolution visual job failed after instrumentation reached `KF01_ORB_CONTACT`; subsequent heartbeats stayed at `PLAYING` with no later receipt stage before device loss. AndroidTest XML ended with `device 'emulator-5554' not found` / `device offline`, and the runner could not pull test outputs. Host memory samples show QEMU PID 3973 growing from 5.8 GB RSS at 05:41:16Z to about 10.9 GB at 05:46–05:47Z while available host memory reached about 2.38 GB; the QEMU PID was absent by 05:47:38Z. The host cgroup recorded `oom_kill 0`; no Java/native app fatal stack was present. This is consistent with a host/QEMU memory-pressure or emulator-process exit, but the captured logs do not establish the exact exit cause. The emulator `screenrecord` encoder also failed with `Failed to query component interface for required system resources: 6`, so there is no MP4 from that run.
- Manual review of the earlier 1080×2400 video from run `47040301615` (artifact `15689887352`, before the refraction/stability repairs) found the full underwater background, a photo frame of about 85% scene width, and a correctly placed/appropriately sized Orb. The sampled video remained visually at the photo/Orb stage without visible perimeter or fish branch, so it is not evidence of V6 completion and must be superseded by a post-repair receipt-gated run.
- Pending local evidence changes now export detailed receipt state, diagnostic ZIP, partial JSON and evidence ZIP to Downloads before normal test failure cleanup; fix MP4 concat path handling; generate the video from real native-resolution `adb exec-out screencap` frames on the host to avoid the unavailable Android screenrecord encoder; and reduce only the visual Pixel 6 AVD guest RAM from 8 GB to 6 GB to leave more hosted-runner headroom. The AVD's physical screen resolution/density remain unchanged and the workflow still requires KVM.
- No accepted full-stage screenshot set, continuous native-resolution MP4, reference contact sheet, visual metrics or manual pixel review has been recorded yet.
- HUAWEI CMS-AL20 / Android 16 user-device QA remains `USER_DEVICE_QA_PENDING` and does not block hosted engineering work.
- Exact-head Actions run `47060743996` tested Main `3749bf068c608b98111eb895e4474f6bcbceded1`. Basic CI passed 95/95 JVM/Robolectric tests. Its signed Debug APK artifact `fish-mask-p0-02-r1-debug-3749bf068c608b98111eb895e4474f6bcbceded1` is 216,734,281 bytes with SHA256 `94822bdd726a9ca894f44afdafaf65acaf855291da128620f80f01c50d92bc63`; signature, 180 runtime entries, and all 4 model assets passed verification.
- Run `47060743996` API36 classifier regression passed both methods and all four real photos with locked TFLite SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. The reduced-viewport production MainActivity full flow also passed the shared R1–R4 receipt chain and exported a verified 31-file diagnostics ZIP (SHA256 `3e126f2146bcf94afa7465d026b10d5954108af82e2051594d82f497be2f6d21`).
- The same run's native-resolution API36 visual job (artifact `15697820996`) preserved 1080×2400 and collected KF01–KF04 plus C25. It proved complete bilateral perimeter activation, a valid same-session branch arrival at anchor error 0 px, and full real contour drawing; then failed with `CONTOUR_STABILITY_TIMEOUT` before a stability receipt, species reveal or result handoff. The exported diagnostic ZIP SHA256 is `c94751752e45adc3e3e91177b1e3ffb154b29b74bcec2675a60e9e1eff8b1a1a`.
- Failure evidence shows the 2.6 s contour timeline took 105.775 s of wall time on the native-resolution software-GLES runner, consistent with the 250 ms frame-gap cap repeatedly excluding slow frames. Source review also found the tracker could emit its one-shot completion at 1,000 ms before reaching 8 draw receipts; `FishMaskViewModel` rejects a callback below 8 frames, after which the tracker could not report completion again. The repair now allows up to 750 ms per fresh frame, and emits completion only when both 1,000 ms and 8 actual draws are met. Identity, geometry and longer-gap resets remain enforced.
- Local targeted `ContourStabilityTrackerTest` passed after the repair. The full local JVM/Robolectric suite passed 96 tests with 0 failures/errors/skips (31 XML reports). The stability repair is pushed in Main `63e67c8` and still requires the exact-Main hosted AndroidTest/visual result now in progress.
- On the same native-resolution screenshots, the frozen edge-light verifier measured 16.6% perimeter coverage and a 12.94% largest unlit arc; the perimeter remains a separate blocking visual defect even after the stability repair. Three KF03 samples show a changing eligible edge subset, but this does not satisfy coverage.
- Perimeter root-cause inspection confirms L1 and L2 used their sparse source texture alpha as their only body opacity (mean source alpha 0.0499 and 0.0127 respectively). Draw receipts and complete geometry therefore coexisted with large visually empty sections. A local shader repair adds a restrained continuous ice body and emerald veil beneath the authored texture, retaining flow, texture detail, the existing 0.30/0.16 caps, and unchanged assets. Local Kotlin compilation and `git diff --check` passed; image acceptance remains pending an exact-head native-resolution screenshot run.
- Exact-head Actions run `47065352260` tested parent Main `63e67c8`: Basic CI, four-photo classifier, and reduced-viewport production full-flow passed. The 1080×2400 visual job failed at its bounded wait with `The production flow did not reach RESULT HANDOFF`; app state remained `PLAYING`, with no Java/native crash or application error. Artifact `15700367404` has five same-session screenshots through KF03, a 122-frame MP4, and a verified diagnostics ZIP (SHA256 `7e3091efe06e2a17c54fe8bc9dc4724f31fbbe466eac478f6e6f553f3259ad0a`). The receipt chain records 24 contiguous actual L1–L4 perimeter frames (frames 53–76, 11.90 s timestamp span) but no branch draw, contour, stability, species or handoff receipt.
- Branch-gate root cause: after a valid full-cover interval was observed, a later >750 ms GLES frame gap reset the live perimeter sequence tracker. `drawFishEnergyBranch` treated the absent next-frame sequence as a reason to reset its branch origin. Breadcrumbs repeatedly alternate between `BRANCH_STARTING_FROM_ACTIVE_PERIMETER` and `WAITING_FOR_CONTINUOUS_PERIMETER_FLOW`, preventing the real branch from reaching its 0.72 s travel endpoint. The emulator stayed online; hosted cgroup `oom_kill` remained 0.
- Local repair introduces an identity-scoped `PerimeterFlowSequenceReceiptLatch`: only an actual valid 24-frame full-cover receipt triggers it, and that accepted proof survives later frame gaps for the same session. Photo/task/replay/context/layout identity changes still invalidate the proof. `EnergyFlowReceiptsTest` passed, then the full local JVM/Robolectric suite passed 98 tests in 31 XML files with 0 failures/errors/skips; `git diff --check` passed. This repair is prepared from Main `f5edae4` and still requires exact-head hosted validation.
- Exact-head Actions run `47066732120` tests Main `f5edae46dabd212c5d0547d478e48968f5235ae9`: Basic CI/APK, API36 classifier and reduced-viewport production full-flow passed. Its native-resolution visual job is running to evaluate the L1/L2 shader repair; no KF01–R02 acceptance is recorded yet.

## Current risks and open findings

1. Inspect the exact-`f5edae4` native screenshot/metric result; verify whether the shader repair clears the frozen 90% coverage and 1.5% longest-gap thresholds without losing motion.
2. Push the local branch-gate latch to Main and verify that the real branch, contour stability, Chinese species reveal and result handoff reach R02 at native resolution with one identity.
3. Produce final exact-head signed Debug APK, APK SHA256, API36 artifacts, diagnostics ZIP and full-stage visual evidence after all runtime fixes.
4. User-device QA remains separate as `USER_DEVICE_QA_PENDING`.

## Next implementation action

Finish exact-head Actions run `47066732120`, inspect its KF01–KF03 frames and frozen visual metrics, then push the identity-scoped branch-gate repair by ordinary fast-forward and rerun exact-head native API36. Keep Issue #2 open until every V6 criterion passes.

## Current execution update — 2026-12-03

- Main is `322c93658b00d11cfc1c152facad57791acbac57` (`fix: improve native visual capture and waterlight contrast`); the working tree is clean and the commit was pushed by ordinary fast-forward.
- Exact-head run `47071748212` for parent `cdc3d3d` has passed Basic CI/APK, the four-photo API36 classifier regression and reduced-viewport production full-flow. Its native-resolution visual job is still running; no native V6 pass is claimed.
- Exact-head run `47080173395` was triggered for `322c936`; it was pending at this update.
- The previous exact-head f5 native API36 attempt failed its 1800-second evidence-collection bound. The production app reached Chinese reveal and Result Handoff in logcat/video, but the instrumentation stopped after full perimeter coverage and no app-private visual report or diagnostic ZIP was collected. The app had no Java/native crash and the host OOM kill counter remained zero.
- Frozen V2.1 image analysis on that 1080×2400 run measured 17.84% perimeter coverage and a 23.74% longest unlit arc (required >=90% and <=1.5%). Motion was present, but sampled perimeter deltas remained below the frozen 20-level contrast threshold. Thresholds and the 1080×2400/420 dpi viewport remain unchanged.
- Main `322c936` removes the instrumentation's unbounded UI-idle wait before screenshots, logs capture start/completion and marks checkpoints only after successful evidence creation. It also deepens the L1 ice-blue pigment while retaining the authored texture assets, flow, alpha scales/caps, ribbon width and geometry. The exact Android Test and production Kotlin compile passed; the full local JVM/Robolectric suite passed 98/98 tests in 31 XML reports with no failures, errors or skips.
- Remaining V6 gates: complete native 1080×2400 screenshots through R02, pass the frozen image/motion/layout analyzer, automatically export and verify the same-session diagnostics ZIP, and publish an exact-latest-Main signed APK/SHA plus successful CI evidence. Issue #2 remains OPEN; `USER_DEVICE_QA_PENDING` is separate.

## Next implementation action

Inspect the `cdc3d3d` native job result, then run `322c936` through hosted API36 native visual evidence. Use the next capture logs and artifact contents to revise the screenshot-collection hypothesis or L1 color tuning if either gate still fails. Keep Issue #2 and the Persistent Goal open until every V6 criterion passes.

## Current execution update — 2026-12-03, native-resolution perimeter obstruction

- Latest verified Main before this repair: `182776b6fb6f7d7d7449bf61024ee7b7cae0e29e`; repository and `origin/main` matched, worktree was clean before the change.
- Exact-head run `47080436232` passed Basic CI/APK and the then-current hosted JVM suite, the four-photo API36 real-model regression (2/2 instrumentation methods), and reduced-viewport production full-flow with a valid same-session R1–R4 receipt chain and 31-entry diagnostics ZIP. Its 1080×2400 native visual instrumentation captured all 14 receipt-gated screenshots through R02 and exported the diagnostic ZIP, but the frozen image gate failed.
- Independent analysis of the downloaded native artifact measured 88.53% perimeter coverage and a 7.85% longest unlit arc. Perimeter motion passed at 41.73% and 54.27% changed sampled pixels across the two KF03 pairs. The dominant failure was a Compose `ProcessingStatusPill` overlay: its measured box began at y=1727 px while the photo ended at y=1728 px, obscuring a 165-sample contiguous section of the bottom perimeter. The bottom edge was only 56.31% covered; most failed probes were darkened by the overlaid status capsule, rather than missing GL geometry.
- Minimal repair in progress: derive the status center from the actual fitted photo bottom and a 24 px physical-pixel clearance while retaining the reference center as the lower bound. The Orb size/center, photo geometry, GL layout, material, analyzer thresholds and production flow are unchanged. Added a native-resolution layout regression asserting the clearance and accepted status-center band.
- Local verification for this working-tree repair: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` — PASS; 99/99 JVM/Robolectric tests, 0 failures/errors/skips, AndroidTest Kotlin compilation passed; `git diff --check` passed.
- Exact-head native visual validation of the status placement remains pending. No updated APK or final V6 visual pass is claimed. Issue #2 remains OPEN; `USER_DEVICE_QA_PENDING` is separate.

## Next implementation action

Commit the status-overlay clearance repair and layout regression on Main by ordinary fast-forward, trigger the exact-head hosted API36 native visual workflow, then inspect all frozen perimeter/layout/motion gates and full-flow artifacts. Continue repairing any failed product gate; keep Issue #2 and the Persistent Goal open until V6 passes.

## Current execution update — 2026-12-03, native coverage pass and motion-frame collector repair

- Main `633ee60885ecb4c4e6d52a355443cfd077e76fce` Basic CI/APK passed. Its hosted JUnit artifact independently confirms 31 XML reports, 99 tests, and 0 failures/errors/skips. Hosted APK artifact `15710490306` is exact-HEAD signed Debug APK, 216,734,281 bytes, SHA256 `43734982825358a48c69d60640bfda94d4bda62c811bdcab2cc1bd626d73ce22`; Build Tools `apksigner` verification, locked runtime assets and all four model hashes passed.
- The same exact-head run `47087991392` classifier job passed 2/2 API36 instrumentation methods. All four frozen photos were detected and classified by real YOLOX/TFLite with locked model SHA `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`; the low-confidence `preset_fish` result remained UNKNOWN.
- Native-resolution 1080×2400 API36/KVM screenshot artifact `15711380883` confirms the status-overlay layout repair passes the unchanged visual thresholds: **95.72% perimeter coverage**, **0.714% longest dark gap**. KF02 manual inspection confirms the bottom perimeter is no longer obscured.
- The native Instrumentation reached RESULT/R02 and exported a same-session `FULL_FLOW_CHAIN_CAPTURED` diagnostic ZIP. Its 31 entries passed checksum verification; ZIP SHA256 is `c47812ed560022c926b62ffee09382470c8ad31d1e2150b59742e4b3f7cf40c2`. The Orb/contact, branch, contour, 1.983 s stability over 8 frames, 黑鱼 reveal and result handoff share session `sess_1_1_2`.
- The native visual job still failed its evidence-completeness assertion because `KF03_A_FLOW_3` was absent. The loop captured several already-ready stages from a stale UI snapshot, then broke immediately after R02. Although the final actual perimeter draw had advanced to frame 138 / flow time 13.6 s, no later screenshot was collected. This is an instrumentation scheduling defect; it does not invalidate the measured KF02 coverage pass or fabricate runtime receipts.
- Instrumentation repair now samples only advancing perimeter draw frame IDs and flow times after KF02, permits collection after the R02 checkpoint, and records a bounded 15-second post-handoff motion-evidence timeout with diagnostic fields. The frozen analyzer still requires all three receipt-backed screenshots with advancing frames/time and passing motion metrics.
- The separate exact-head API36 production MainActivity job for `633ee60` has since passed. Independent `scripts/verify_api36_full_flow.py` validation passed for artifact `15712976496`: API36, real `preset_snakehead` fixture, same-session `FULL_FLOW_CHAIN_CAPTURED`, 黑鱼 at 0.8687, accepted Result Handoff, and a checksum-valid 31-entry ZIP (83,052 bytes, SHA256 `95fa0e9bfe4cfc949d999444ff3db13a136fc160f1fe266c782b8496f387d667`). The overall Actions run remains failed only because its separate native visual job missed `KF03_A_FLOW_3`.
- The test-only collector repair was pushed to Main as `6f8385d2da9d72f61b9d42c255a264f46cc96f29`. The local AndroidTest Kotlin compile passed after the final guard; the existing 31-report JVM suite is 99/99 with 0 failures/errors/skips.
- Follow-up scheduling guard: each polling iteration now captures at most one screenshot. This lets the next iteration read a fresh perimeter draw receipt after a blocking screenshot call, and gives advancing KF03 samples priority over other already-ready checkpoints. The post-guard local build succeeded; AndroidTest Kotlin compilation executed and passed, while the JVM task was `UP-TO-DATE` with the existing 99/99 passing report. No local emulator or instrumentation was run.

## Current execution update — 2026-12-03, native visual evidence diagnosis and repair

- Main is now `36b7fcb582b8dc1289a0671a3aaefb08f57ba732` on `main`; remote Main matches. The Persistent Goal is active, Issue #2 is OPEN, and GitHub CLI authentication is valid for `pan277942135`.
- Exact-head Actions run `47094848466`: Basic CI/JUnit/APK passed. JUnit artifact `15711189063` contains 31 reports / 99 tests / 0 failures, errors or skips. Debug APK artifact `15712263005` is 216,734,281 bytes, SHA256 `41caad0bda10e4f64ed40982d3a7a16b172dffbc0a79c026077d3186c0e92de8`; signature and 180 runtime-asset/four-model closure checks passed.
- API36 KVM classifier job `144215914617` passed both instrumentation methods and all four frozen photos with the locked model SHA `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`; low-confidence `preset_fish` remains UNKNOWN.
- API36 production MainActivity job `144215914528` passed. Artifact `15714035536` independently verifies exact build SHA, same-session `FULL_FLOW_CHAIN_CAPTURED` R1–R4, accepted Result Handoff and a checksum-valid 31-entry diagnostics ZIP (83,194 bytes; SHA256 `14e1eec1e44a66e173c57721b162d3a2857fa472245f715a25643aa0ce48bce7`).
- Native-resolution visual job `144215914711` produced artifact `15714937872` (151 MB; GitHub artifact digest `cf7c3828b6dedce451a495179da49e7298f91fa57a6b631028e1213ee65cba36`) but failed. API36/KVM, 1080×2400 native display, Mesa/host GPU preflight and artifact upload passed. The app reached RESULT/R02 and exported a checksum-valid 31-entry diagnostics ZIP (94,694 bytes; SHA256 `db055ead4ade16ed138cbaced3a0df14966f85a92ef5ee4e021b0473ab62b821`).
- Root cause of the visual assertion: the diagnostics contain all four same-session `CONTOUR_DRAW_PROGRESS_RECEIPT` events (25%, 50%, 75%, 100%; event sequences 543, 544, 595, 599; exact `drawIdentity` matches the active gate). The collector advanced its event cursor and marked each milestone before checking whether the one-screenshot-per-iteration budget allowed a capture. It therefore consumed every real event without writing C25/C50/C75/C100 screenshots; the required evidence assertion correctly failed. The local repair now advances the cursor only after a valid screenshot is captured, retries pending events, preserves the last active gate identity, and keeps polling after R02 until all contour and perimeter-motion evidence is present or a bounded timeout reports the missing stages.
- The hosted test then hung after writing `API36_VISUAL_PARTIAL` at 11:31:59. The instrumentation result has no test-finished status; device logs show no FishMask crash, ANR or OOM, and the app remained alive until the runner force-stopped it at 11:57:19. The source failure path calls `scenario.close()` without a bound. The local test-only repair gives ActivityScenario teardown a 10-second bound, issues a test-target-only force-stop if it does not finish, records the cleanup result in the report and re-packages the evidence so hosted runs terminate with usable diagnostics.
- Manual inspection of the existing native screenshots confirms the scene, photo, Orb, contour, reveal and result stages render at 1080×2400. Frozen analyzer measurements on these real frames: perimeter coverage **95.72%**, longest dark gap **0.714%**, KF03 motion deltas **29.89% / 44.21%**, branch progress **0.833 → 1.0**. Layout is within the frozen bounds (photo width 85%, top 21%, bottom 72%; Orb center 52% / 85.6%, shell 25.5%). These measurements do not make the run a V6 pass because the four C-stage screenshots are absent.
- The collector and bounded teardown repair were committed and ordinarily fast-forward pushed as `36b7fcb582b8dc1289a0671a3aaefb08f57ba732`. Local verification passed: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`; 31 JUnit XML reports independently parse as 99 tests / 0 failures, errors or skips; AndroidTest Kotlin compilation succeeded; `git diff --check` passed. No local emulator was run. Exact-head Actions run `47106972265` is in progress.

## Next implementation action

Inspect every job and artifact from exact-head Actions run `47106972265`. Verify hosted C25/C50/C75/C100 screenshots and event/scene draw receipts, run the frozen image analyzer, manually inspect the regenerated reference contact sheet and MP4, and verify the diagnostics ZIP, APK signature/SHA and exact-head checks. Continue root-cause repairs and full regression until V6 passes. Keep Issue #2 and the Persistent Goal open; report `USER_DEVICE_QA_PENDING` separately.

## Current execution update — 2026-12-03, exact-head visual evidence and material repair

- Exact-head Actions run `47106972265` completed on Main `36b7fcb582b8dc1289a0671a3aaefb08f57ba732`. Basic CI/APK, hosted API36 classifier regression, and production MainActivity R1–R4 flow passed. The Basic APK artifact `15718503245` is 216,734,281 bytes with SHA256 `d8301a7954b4ac4f352fa9667f263e0072549611055a3677950971665463338a`; the 99-test JVM/Robolectric artifact has 31 XML reports and no failures/errors/skips.
- The native visual job uploaded artifact `15720279518`. Its report and evidence ZIP contain all 14 receipt-gated screenshots at 1080×2400, including C25/C50/C75/C100, all on the same `sess_1_1_2` session and host. It exported a checksum-valid diagnostics ZIP of 99,702 bytes, SHA256 `bbfa7fafc9dd6dc7f78f7728ee45d2ad2b1d2d7455ba6cd984c7a65c8710d87a`.
- The unchanged frozen analyzer passed layout and perimeter coverage (95.72%, longest unlit arc 0.714%) and motion. Its report records advancing frames and flow times plus branch progress 0.833→1.0. The overall visual job still failed because the teardown helper timed out after 10 seconds and then force-stopped the instrumented target package; logcat shows that command killed the same process hosting instrumentation, so the runner reported “Process crashed.” The screenshot collector itself completed and published its evidence.
- Manual review of full-resolution KF02 confirms the perimeter is still a dark, nearly single-color teal outline. Pixel samples across the upper photo edge show the rendered band substantially darkening the bright cyan background. Source inspection found the V2 shader's direct-display colors below that background and Tab2 V2.2 alpha overrides below the renderer's frozen translucent limits.
- Local repair removes the self-terminating `am force-stop`, retains bounded scenario close while leaving timed-out cleanup to the hosted runner, restores the frozen L1/L2/L3 alpha ceilings, and raises the ice, emerald and gold display-referred material output. It preserves the existing renderer, assets, path geometry, flow and screenshot thresholds.
- Local verification on these changes: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed; 31 JUnit XML reports contain 99 tests with 0 failures/errors/skips, AndroidTest Kotlin compilation succeeded, and `git diff --check` passed. No local emulator or instrumentation was run.
- Issue #2 was updated with run `47106972265`, the evidence capture result, the test-runner kill root cause, and the visual defect. The repair remains local pending ordinary fast-forward Main update. V6 remains open.

## Next implementation action

Recheck exact Main and GitHub authorization, commit the verified teardown/material repair plus this ledger update, and push by ordinary fast-forward. Inspect the new exact-head hosted API36 visual run's cleanup status, full-resolution KF02/KF03/C/R screenshots, unchanged analyzer results, contact sheet, MP4, diagnostics ZIP and signed APK. Continue correcting any visual or runtime failure until V6 passes; keep Issue #2 and the Persistent Goal open and report `USER_DEVICE_QA_PENDING` separately.

## Current execution update — 2026-12-03, ice/gold/emerald visual rebalance

- Exact-head Main `7e4d50cc83345884020962516c37e09bc328f664` completed hosted Basic CI, API36 classifier, production full flow, and native-resolution visual jobs successfully. Its native screenshot analyzer passed the frozen coverage, gap, layout and motion gates, but manual full-resolution KF02 review still showed emerald dominating the perimeter; the ice-blue inner band and champagne-gold outer band were not distinct enough against the cyan background. This remains a V6 visual blocker despite the numeric analyzer pass.
- Follow-up material tuning adjusts only shader display colors and the L2 alpha cap: L1 moves toward a cooler ice cyan, L2 is less saturated and capped at 0.16 (within the frozen 0.24 ceiling), and L3 moves toward champagne gold. Existing widths, paths, geometry, draw ordering, assets, flow, thresholds, business state and renderer ownership are unchanged.
- Local `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed after the tuning. The JVM/Robolectric report remains 99 tests with 0 failures/errors/skips, and AndroidTest Kotlin compilation succeeded. `git diff --check` passed. No local emulator or instrumentation was run.
- Main and `origin/main` still match `7e4d50cc83345884020962516c37e09bc328f664`; only `PerimeterWaterLightRenderer.kt` and `TaskWaterLightShaders.kt` are modified locally. Hosted exact-head visual evidence for this material profile is pending; manual review of the next KF02/KF03/contact-sheet output decides whether the palette is accepted or needs another evidence-driven adjustment.

## Next implementation action

Recheck authorization and exact Main, commit this verified shader tuning plus the ledger update, and push by ordinary fast-forward. Run the exact-head hosted workflow, independently validate the frozen analyzer and diagnostics, and manually inspect the new native-resolution contact sheet and full-resolution frames. Keep V6, Issue #2 and the Persistent Goal open until all visual/runtime acceptance criteria pass; report `USER_DEVICE_QA_PENDING` separately.

## Current execution update — 2026-12-03, upper-edge contrast gate diagnosis

- Exact-head Actions run `47114769509` tested Main `6b310c7b5e73676ed7e159e765434847295c46c8`. Basic CI passed; the downloaded Debug APK is 216,734,281 bytes, signature-valid, with SHA256 `7fd891f4d2f8b71e55b78f6dce3768e154c817b781575d30573008198334c082`. The runtime asset closure (180 entries and four model hashes) passed. JUnit artifact `15724901385` contains 31 reports / 99 tests / 0 failures, errors or skips.
- API36 classifier job `144286317756` passed both instrumentation methods and all four frozen photos using model SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. Production MainActivity job `144286317922` passed API36 R1–R4 on one session, reached RESULT with 黑鱼 (0.86867946), and exported a verified 31-entry diagnostics ZIP (85,761 bytes; SHA256 `d8283cfffefe09c02d838ed40a3ce3a9112b987a040740425c920f0aa2f04c6a`).
- Native visual job `144286317988` captured all 14 required 1080×2400 receipt screenshots, including C25/C50/C75/C100, on the same identity and reached result handoff. The unchanged visual analyzer measured 95.576% edge coverage but a 2.664% longest dark arc, failing the 1.5% maximum. Independent pixel tracing localized the entire 56-sample continuous gap to the upper-center photo edge: the candidate ice pixels are visible but max out at 19 channel levels from the KF01 baseline, one below the frozen threshold of 20. This is a real display-contrast defect, not emulator infrastructure loss.
- Manual review of artifact `15726472777` shows the adjusted palette is less emerald-dominant, with cooler ice light and gold accents present; the top edge is still too subtle and its contrast assertion correctly remains blocking. The prior 7e4d50 profile's dark-arc analyzer passed, but its manually reviewed emerald strip was too dominant.
- Evidence-based local repair raises only `Tab2V22.l1IceAlphaScale` from 0.96 to 1.0, allowing the ice film to reach, but not exceed, its frozen 0.38 alpha ceiling. L2 color/cap, shader output colors, geometry, layout, assets, stage thresholds, business state and renderer ownership remain unchanged. Local verification for this one-line alpha-scale adjustment is pending.
- Issue #2 records the run, evidence, root cause and repair plan. V6 remains open; `USER_DEVICE_QA_PENDING` remains separate.

## Next implementation action

Run the local JVM/Robolectric suite and AndroidTest Kotlin compile for the alpha-scale adjustment, then commit and ordinary-fast-forward push it with this ledger update after confirming Main is still `6b310c7`. Launch a new exact-head hosted workflow; independently validate classifier/full-flow evidence, frozen visual metrics, diagnostic ZIP and signed APK, then manually inspect the new full-resolution frames/contact sheet. Keep iterating until visual and runtime gates pass without changing thresholds; keep Issue #2 and the Persistent Goal open.

## Current execution update — 2026-12-03, contour evidence queue and L2 contrast repair

- Exact-head Actions run `47118904736` tested Main `04be695bc4c26886a51eab9b338a89bdf8cea2d6`. Basic CI/APK, the four-photo API36 classifier regression and reduced-viewport production R1–R4 flow passed. The native-resolution job reached RESULT and exported diagnostics, but failed its evidence assertion because C50 was missing. The production app itself had completed contour drawing and stability, revealed 黑鱼, and accepted Result Handoff.
- C25/C50 receipt events (sequences 541/542) shared a frame. Capturing C25 blocks polling for about four seconds, while the live breadcrumb observer retains only the latest 256 records. The old collector stopped scanning after selecting C25, so C50 could be evicted before it was revisited. The visual instrumentation now scans and queues every valid milestone before taking one screenshot, keeps queued milestones across blocking screenshot I/O, and reports scanned and captured sequence positions separately. Pending milestones are cleared if contour gate identity changes.
- The unchanged KF02 analyzer independently measured 94.862% perimeter coverage and a 2.664% maximum dark arc. The upper-center candidate samples remained exactly unchanged after the prior L1-scale adjustment, localizing the residual gap to L2. The current repair reduces L2 green saturation, raises its cyan contribution and opacity floor, and sets the material cap to 0.20, below the frozen 0.24 ceiling. Geometry, flow, layers, assets, analyzer thresholds and application state remain unchanged.
- Local `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed: AndroidTest Kotlin compilation succeeded; 31 JUnit XML files report 99 tests with 0 failures, errors or skips. `git diff --check` passed. No local emulator or instrumentation was run.
- Main remains `04be695bc4c26886a51eab9b338a89bdf8cea2d6` pending this local repair. V6 remains open; exact-head hosted API36 evidence and full-resolution manual material review are still required.

## Next implementation action

Re-fetch and verify Main, commit the tested collector/L2 repair and ledger update using ordinary fast-forward, then run exact-head Hosted API36. Inspect all C25–C100 screenshots, frozen visual metrics, contact sheet, motion, diagnostics ZIP and final APK. Continue adjusting only evidence-backed visual parameters while preserving the frozen contracts; keep Issue #2 and the Persistent Goal open until all V6 gates pass.

## Current execution update — 2026-12-03, hosted V6 pass with stage-freshness and color review follow-up

- Exact-head Actions run `47124748554` tested Main `32456a827722aabb99e321ae2b7ae33eb8d90642`; Basic CI/APK, API36 four-photo classifier, API36 production full flow and native-resolution visual jobs all passed. Debug APK artifact `15733165102` is 216,734,281 bytes, SHA256 `f025389d6d94b12e36d74121ddcfede80d10febc80391200db9d10cdf2b31c4e`; independent v2 signature and 180 runtime/4 model closure verification passed. JUnit artifact `15731139920` contains 31 XML reports, 99 tests and no failures/errors/skips.
- API36 classifier artifact `15733441103` passed both methods and all four frozen fixtures with model SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. The preset fish fixture remains honest UNKNOWN; the other results are 黄骨鱼, 黑鱼 and 草鱼. Classifier inference starts before SlimSAM preprocessing.
- The native production runtime reached RESULT with 黑鱼 on one session (`sess_1_1_2`). Both independent verifiers passed the R1–R4 receipt chain and diagnostic ZIP; the 31-entry ZIP SHA256 is `d104d6c0a372991299c4295aa6a3944398b84a09a6f90bdf33526ead0f232ff0`. The chain records valid photo contact/refraction, full L1–L4 flow, branch arrival with 0 px anchor error, contour stability, species reveal and result handoff.
- Unchanged native visual verifier passed: 1080×2400 at 420 dpi, photo width 85%, perimeter coverage 98.620%, longest dark arc 0.476%, required motion changes, native-resolution 46 s video, and same-session receipt-backed screenshots. Artifact `15733436713`; visual evidence ZIP contains all 14 required stage frames.
- Manual Contact Sheet/KF02 review found the perimeter still appears mainly as a thin mint/turquoise band, with L3 champagne gold too faint to distinguish clearly from the reference. The screenshot receipt metadata also exposed that the C25/C50/C75/C100 images were requested 23–32 seconds after their source receipt; the images had progressed to the complete contour/result screen. The queue fix preserved all four receipt events but did not make the screenshots stage-fresh. Thus the automated visual metric pass does not clear the remaining manual fidelity/evidence review.
- Local follow-up now scans/handles contour receipts before other checkpoint requests, polls their bounded memory tail every 50 ms, uses native device `screencap -p`, records receipt-to-screenshot request delay, and fails if that delay exceeds 1.5 s. L3 alpha scale is restored from 0.92 to 1.10 while retaining its frozen 0.50 cap. Local `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin` passed: 31 XML reports, 99 tests, 0 failures/errors/skips, plus AndroidTest compilation; `git diff --check` passed. No local emulator was run.
- Main remains `32456a827722aabb99e321ae2b7ae33eb8d90642` while this tested follow-up is local. Issue #2 remains OPEN and the Goal remains active. V6 is not complete until the next exact-head native run proves fresh C-stage captures and manual review accepts distinct ice/emerald/champagne materials.

## Next implementation action

Fetch and verify Main, commit the screenshot-freshness and L3 visibility repair with this ledger update, then rerun exact-head Hosted API36. Independently validate the runtime ZIP, visual verifier, screenshot receipt delays, unchanged metrics, contact sheet, and resulting native KF02/C25–C100 frames. Keep tuning the existing material profile only if visual evidence requires it; do not alter analyzer thresholds or production flow ownership. Keep Issue #2 and the Persistent Goal open until V6 passes.

## Current execution update — 2026-12-03, asynchronous receipt screenshots and warmer L3

- Exact-head Actions run `47130957306` tested Main `3ba08a65f032100928a013faf43d0d2813b6e858`. Basic CI/APK (99 tests), the four-photo classifier regression, and the production R1–R4 runtime job passed. The native visual job failed only the unchanged C25 freshness gate: request lag was 1,755 ms against 1,500 ms.
- Device log timestamps show C25 was written while `KF03_B_BRANCH_ACTIVE` screenshot was being collected. The blocking PNG pipe read held the instrumentation polling loop for 2.74 s. This is the source of the late request, not an emulator/KVM failure. C25 itself was captured as partial contour, but the late receipt-to-request interval remains invalid evidence.
- Visual review of the same run's KF02 image found no measurable warm-gold pixels in an 8 px ring around the photo; the perimeter reads predominantly mint/cyan. The reference ring contains visible champagne-gold highlights. The existing L3 emission hue is therefore warmed and its pre-cap scale increased from 1.10 to 1.50; the authored thin geometry, L3 frozen 0.50 cap, other caps, thresholds, and stage flow remain unchanged.
- Local repair streams each native `screencap -p` output on a dedicated reader thread, allowing receipt polling to resume while the PNG is copied. The visual report retains the actual contour draw timestamp, screenshot request timestamp, command-ready timestamp, and capture completion timestamp. The unchanged 1.5 s receipt freshness assertion remains active.
- Local verification for these changes passed: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`; 31 XML files contain 99 tests with 0 failures/errors/skips, AndroidTest Kotlin compilation passed, and `git diff --check` passed. No local emulator or Instrumentation was run.
- The follow-up is still local on top of `3ba08a65f032100928a013faf43d0d2813b6e858`. Exact-head Hosted API36 verification and manual review of fresh C25–C100 stages and the revised KF02 palette are pending. Issue #2 remains OPEN; V6 and the Persistent Goal remain active; `USER_DEVICE_QA_PENDING` is separate.

## Next implementation action

Fetch Main and verify it still matches the tested parent, then commit and ordinary-fast-forward push the asynchronous screenshot/material repair and this ledger update. Run exact-head Hosted API36, inspect command dispatch and receipt delays, independently validate every C-stage receipt and the same-session diagnostics ZIP, rerun frozen layout/coverage/motion analysis, and manually inspect KF02 plus C25–C100. Continue fixing any remaining visual or product defect without changing the frozen analyzer gates; keep Issue #2 and the Persistent Goal open until all V6 criteria pass.

## Current execution update — 2026-12-03, contour frame-commit and low-frame-rate stage repair

- Exact-head Hosted run `47137102920` completed successfully for Basic/APK, native-resolution visual, production R1–R4, and four-photo classifier jobs on Main `8140ee655532ad6fd7916e283050eb63e82e09d4`. The screenshot freshness gate passed at 103/342/293/792 ms, but full-resolution C25–C100 images still showed only a start dot/short head arc while the stable/result frame showed the complete contour. V6 remains open.
- Device HWUI logs establish the presentation race: native-resolution frame work took about 0.9–2.1 seconds, with 30–99 Choreographer frames skipped. Canvas milestone receipts were recorded before the corresponding hardware frame completed; for example, a 0.55 contour draw event preceded its HWUI frame completion by roughly 425 ms, while C25/C50 screenshots were requested before that completion. The current 1-second active timeline also let a 2-FPS renderer cross multiple percentage gates in one draw (`.55` for both 25% and 50%, then `1.0` for 75% and 100%).
- The local repair caps timeline advancement at 100 ms per rendered frame, leaving 60-FPS timing unchanged while preserving separate actual progress stages on slow renderers. The visual instrumentation now waits for an API29+ hardware frame-commit callback before native `screencap` for each contour milestone, records the commit timestamp/wait, and rejects receipt progress that overshoots its stage's frozen evidence range. No mocked progress or screenshot source was added.
- Local verification passed: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`; 31 XML reports contain 99 tests with 0 failures/errors/skips, and AndroidTest Kotlin compilation succeeded. `git diff --check` passed. No local emulator or Instrumentation was run. Main/origin remain `8140ee655532ad6fd7916e283050eb63e82e09d4`; repair is local pending exact-head Hosted API36 verification.

## Next implementation action

Run the verified repair through exact-head Main CI and Hosted API36. Inspect actual C25/C50/C75/C100 screenshot pixels, receipt progress values, frame-commit wait and screenshot freshness, then rerun the frozen layout/perimeter/motion analyzer and manually review KF02/KF03/contact sheet/MP4. Verify classifier, R1–R4 diagnostic ZIP, signed APK and SHA. Continue tuning only from new evidence; keep Issue #2 and the Persistent Goal open until V6 passes.

## Current execution update — 2026-12-03, frame observer scheduling and L3 material follow-up

- Exact-head run `47143595494` tested Main `d4d9bacaec2a359e14c5f93f954df570156136b0`. Basic CI/APK, classifier, and production API36 runtime passed. The Debug APK SHA256 is `5cec3159f8b77fabf34424577442645aebe9ae521f06e7cbf342894b8519310f`; the 99-test suite passed. The four-photo model regression passed all fixtures with the locked model SHA, and the production flow reached RESULT/黑鱼 on one session.
- The production-flow emulator created a 31-entry checksum-valid diagnostics ZIP (SHA256 `32b4d67b7dcd41ebaed79cd3aa608e4c16ddc732561142cb6e82774547bdaf45`); independent R1–R4 verification passed.
- Visual job `144388565789` failed its C25 freshness assertion. The new timeline cap produced distinct real contour receipts: 37.6% for C25, 50% for C50, 82.5% for C75, and 100% for C100. However, `ActivityScenario.onActivity` blocked the test thread for 62 seconds while registering a per-stage frame callback on the busy UI thread; the resulting C25 screenshot showed the later RESULT state. The job uploaded visual artifact `15746003390`, whose report/logs identify this exact scheduling delay.
- Manual review of the same native KF02 screenshot found the border remains predominantly mint/cyan with only sparse, faint warm-gold marks. The L3 shader follow-up widens only the two shader-space gold filaments, keeps a moving gate floor to sustain their visibility around the loop, and shifts the display color toward pale champagne. Strip geometry, shader ownership, draw ordering, flow, alpha cap (0.50), and analyzer thresholds remain unchanged.
- The updated visual instrumentation attaches one hardware frame-commit observer before starting photo recognition and waits for commit timestamps on the instrumentation thread, removing per-milestone UI-thread synchronization. It records the actual committed-frame timestamp/wait and retains the 1.5-second screenshot freshness gate. Progress-range validation now ignores nonmatching historical events before checking their values.
- Local verification on this follow-up passed: `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`; 31 XML reports / 99 tests / 0 failures, errors or skips; AndroidTest Kotlin compilation and `git diff --check` passed. No local emulator or Instrumentation was run. Main/origin remain `d4d9bacaec2a359e14c5f93f954df570156136b0`; the follow-up is local pending exact-head Hosted API36 visual evidence.

## Next implementation action

Commit and ordinarily fast-forward push the frame observer/L3 material repair after confirming exact Main. Run the exact-head Hosted workflow; verify no UI-thread stall, fresh native C25/C50/C75/C100 captures with the distinct receipt values, unchanged visual thresholds, manual KF02/KF03/contact-sheet/MP4 fidelity, full-flow classifier/ZIP, signed APK and exact SHA. Continue from the next evidence; keep V6 and Issue #2 open.
