# RecognitionScene Visual Fidelity V2.1 Progress

**Task:** `FISH_MASK_RECOGNITION_SCENE_REBUILD_VISUAL_FIDELITY_V2_1`

**Contract:** `RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1`

**Tracking:** [GitHub Issue #2](https://github.com/pan277942135/Fish-Mask-Demo/issues/2)

**Target:** `main` only

**Baseline SHA:** `fb39ef1f0967f334594169504c6e313e3f4906ec`

**Latest fetched Main:** `63e67c871ec530c0df39a3986a7ddc4fa7b67b67` (`fix: keep native resolution contour stability measurable`)

**Latest Main with production full-flow runtime PASS:** `3749bf068c608b98111eb895e4474f6bcbceded1`. The reduced-viewport flow passed in Actions run `47060743996`; that exact SHA's native-resolution visual run reached the contour but did not pass its stability gate. Main `63e67c8` contains the stability-gate repair; the current local change addresses the remaining perimeter visibility defect.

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
| V6 hosted API36 visual gate | Previous run failed; stability repair exact-head run in progress | Run `47065352260` tests Main `63e67c8`; Basic CI passed and all three API36 jobs are active. The prior 1080×2400 run `47060743996` reached branch arrival and full real Contour draw, then timed out before stability/reveal/handoff; measured perimeter coverage was 16.6% with 12.9% longest gap versus frozen 90% / 1.5% targets. | Review run `47065352260`; then exact-head verify the local L1/L2 visibility repair and keep the frozen image thresholds unchanged |
| Final exact-head APK/CI | Not complete | Exact-head `bc298f8` Debug APK is signed and verified; V6 still needs native-resolution evidence, pixel review and final exact-head CI after evidence collector fixes | Finish V6 review and rerun exact-head CI before closing Issue #2 |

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
- Exact Main `63e67c871ec530c0df39a3986a7ddc4fa7b67b67` has a fresh full Actions run `47065352260` in progress. The Exact-HEAD Basic CI passed; the four-photo classifier, reduced-viewport production full flow and 1080×2400 visual gate are running against that same SHA. The hosted visual outcome is not yet known.
- Perimeter root-cause inspection confirms L1 and L2 used their sparse source texture alpha as their only body opacity (mean source alpha 0.0499 and 0.0127 respectively). Draw receipts and complete geometry therefore coexisted with large visually empty sections. A local shader repair adds a restrained continuous ice body and emerald veil beneath the authored texture, retaining flow, texture detail, the existing 0.30/0.16 caps, and unchanged assets. Local Kotlin compilation and `git diff --check` passed; image acceptance remains pending an exact-head native-resolution screenshot run.

## Current risks and open findings

1. Exact-head run `47065352260` must show whether the contour gate repair produces stability, reveal and handoff at 1080×2400; its native visual job is in progress.
2. The local L1/L2 opacity-floor shader repair has compile evidence only; it needs the unchanged frozen visual thresholds and native-resolution screenshot review on exact Main.
3. Final exact-head APK, all API36 regressions, diagnostics, and visual evidence must be regenerated after the shader repair.
4. User-device QA remains separate from Codex's hosted engineering gate.

## Next implementation action

Finish exact-head Actions run `47065352260`, push and verify the L1/L2 visibility repair, then inspect the new KF01–R02/contact sheet/MP4 and frozen coverage/motion metrics. Keep Issue #2 open until every V6 criterion passes.
