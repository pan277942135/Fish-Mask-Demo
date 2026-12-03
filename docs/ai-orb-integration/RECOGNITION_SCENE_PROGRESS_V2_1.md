# RecognitionScene Visual Fidelity V2.1 Progress

**Task:** `FISH_MASK_RECOGNITION_SCENE_REBUILD_VISUAL_FIDELITY_V2_1`

**Contract:** `RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1`

**Tracking:** [GitHub Issue #2](https://github.com/pan277942135/Fish-Mask-Demo/issues/2)

**Target:** `main` only

**Baseline SHA:** `fb39ef1f0967f334594169504c6e313e3f4906ec`

**Latest Main before the current runtime repair:** `5ca360cafdfbb1561d87114bec0fb40e028768b0` (`fix: import Android log in visual instrumentation`)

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

### Production call graph

```text
FishMaskHomeScreen
├── camera route / home empty state
├── old recognition route: BrandHeader + weighted workspace + BottomActionArea
│   └── PhotoStageSection (16 dp horizontal / 8 dp vertical inset)
│       ├── Compose photo fallback
│       ├── Tab2WaterWorldCanvas (only current production call site)
│       │   └── one Tab2WaterWorldSceneRenderer
│       ├── FishContourGlowCanvas
│       ├── ProcessingStatusPill / ErrorStatusCard
│       └── TaskSceneLayoutSnapshot.fromComposeWindowBounds
├── diagnostic export / snackbar / source ModalBottomSheet
└── BackHandler and ViewModel callbacks
```

The renderer draws the frozen underwater background first, then waits for a live Compose layout snapshot. It next renders WaterWorld and the Orb, Orb-to-photo energy and contact state, the real photo, a framebuffer refraction snapshot, L1–L4 GPU materials and subsequent branch/contour flow. `Tab2WaterWorldCanvas` currently sets `GLSurfaceView.alpha` from `status.photoDisplayReady`; this hides the already-drawn background and Orb until the photo is ready. The new scene must separate scene-base readiness from photo texture/upload/draw readiness, using actual receipts.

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
| V1 RecognitionScene and full-scene visibility | Implemented in Main checkpoint `62cfddc`; hosted runtime proof pending | New `RecognitionSceneScreen`, geometry and overlay; non-empty pipeline state routes to the new screen; one full-screen `Tab2WaterWorldCanvas`; base visibility uses a same-frame Background+Orb receipt; photo fallback follows its actual GL draw receipt | Verify on native-resolution API36 |
| V2 Orb energy, photo contact and refraction | Source implemented; API36 draw proof pending | Same-frame actual photo draw copied from framebuffer 0 into an RGBA8 texture attached to a complete FBO; photo-contact receipt requires the current refraction snapshot and separately submitted contact-highlight draw | Verify receipt and visible contact/refraction in KF01 on hosted API36 |
| V3 L1–L4 perimeter and continuous flow | Source gates implemented; API36 visual proof pending | Existing material renderer retained; flow sequence requires contiguous frames, changing flow time, all L1–L4 and actual contact/refraction draw; KF02 and three KF03 captures are enabled | Verify coverage, motion and material distinction from screenshots/MP4 |
| V4 real fish branch | Source gates and layered renderer implemented; API36 visual proof pending | Branch waits for complete two-sided perimeter coverage plus a valid continuous sequence; actual Bezier frame IDs, adaptive multi-layer draw calls and arrival spark are captured | Verify arrival and multi-layer visuals on the current real contour |
| V5 contour, stability, species reveal and handoff | Existing production gates retained and wired into the new overlay; hosted proof pending | Existing Mask/Contour, stability, classifier and handoff receipts remain the production owners; visual instrumentation observes their real receipts | Verify C25–C100, S01, R01 and R02 from one session |
| V6 hosted API36 visual gate | First compile repair reached hosted runtime; product fixes in progress | Run `47040301615` for Main `5ca360c`: Basic CI and the four-photo classifier job passed; production full flow failed with a real diagnostic ZIP and partial receipts; native-resolution visual job is still running. Root cause found: Refraction permanently fails on a startup frame before the photo draw receipt exists. Contour stability also rejects frame gaps above 150ms despite the runtime reporting 6.49 FPS. Local fixes defer Refraction until a real same-frame receipt and allow up to 250ms while preserving the 1s/eight-draw gate. | Run the focused stability regression, push both runtime fixes, inspect the original-resolution artifact, and rerun all three API36 jobs |
| Final exact-head APK/CI | Not complete | Basic CI APK is valid for `5ca360c`, but this SHA's production flow is not complete and visual review is pending | Complete hosted full flow, inspect visual evidence, and rerun exact-head CI before closing Issue #2 |

## Test and delivery evidence

- V0 resource integrity check: `python3 scripts/verify_p0_02_runtime_assets.py` — PASS (180 runtime entries; 4 model assets).
- `./gradlew --no-daemon testDebugUnitTest assembleDebug` — PASS: 94 tests, 0 failures/errors/skips; APK signature verified with `apksigner`; exact-checkpoint local APK SHA256 `ee041619190cfbe8a87098978b2cbb91c018710c33a13b1b0e512f2fb5b15c17`.
- Exact-head Actions run `47038329070`, Basic CI — PASS; hosted Debug APK artifact SHA256 `2f672c364c23244218c44b96d24467e85cb01d6bc5ec9872e967c9974b24c071`, signature and 180 runtime assets plus 4 models verified. Hosted and local APK hashes differ because CI creates a temporary signing key.
- Run `47038329070` exposed the missing `android.util.Log` import at `FishMaskRecognitionSceneVisualInstrumentationTest.kt:355`; its three API36 jobs stopped before Instrumentation. The import was fixed in Main `5ca360c`.
- Exact-head Actions run `47040301615`, Basic CI — PASS for `5ca360c`: hosted Kotlin compile passed; 31 JUnit reports show 94 tests, 0 failures/errors/skips; hosted APK SHA256 `1e91057a73982444a8f9d2cd53166ef3cef35c323eb9ec4fb43fd7539d6a4c2f`; APK v2 signature and 180 runtime assets plus 4 models independently verified. Artifact: [Debug APK](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15686464169).
- The same run's API36 classifier regression — PASS: both instrumentation methods passed (1 test each); four frozen photos were detected/classified with real YOLOX and TFLite using model SHA256 `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`. `preset_fish` honestly returned UNKNOWN at 0.187; the others returned 黄骨鱼、黑鱼、草鱼. Artifact: [classifier evidence](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15687969055).
- The same run's production full-flow job — FAIL: the app loaded models, recognized the real `preset_snakehead` photo and drew a closed Mask contour, but refraction/contact/perimeter sequence and branch arrival were absent; it ended at contour stability timeout before reveal/handoff. The runtime generated a 31-file diagnostics ZIP; SHA256 `d149dcd179f1903402294c8852b8c3e9e614be19e47bc0c1f2fd9c1c8bcb42db`; ZIP internal SHA256SUMS verification passed. Artifact: [runtime diagnostics](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47040301615/artifacts/15687614734).
- Runtime evidence: `Refraction` was marked `FAILED` on the startup frame with “no same-frame actual photo draw receipt”; this prevented later contact, continuous L1–L4 flow and branch receipts. GL reported 6.49 FPS while `ContourStabilityTracker` reset on gaps above 150ms. Working-tree repair defers snapshot capture until a real photo receipt exists and raises the continuity tolerance to 250ms without changing the required 1,000ms/eight-frame measured stability.
- `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest --tests com.yujian.fishmasklab.renderer.ContourStabilityTrackerTest` after the working-tree repair — PASS (`BUILD SUCCESSFUL`). The new 160ms/approximately 6 FPS case completes only after 1.12s and eight actual draw receipts.
- Full local `./gradlew --no-daemon --no-configuration-cache :app:testDebugUnitTest` after the working-tree repair — PASS: 31 reports, 95 tests, 0 failures/errors/skips.
- Earlier Cloud-local AndroidTest compilation at Main `62cfddc` was blocked by unreachable `dl.google.com`; no Maven override or dependency substitution was made. Hosted AndroidTest compilation passed at `5ca360c`.
- The native-resolution visual job for `47040301615` is still in progress. Its artifact and any screenshots/MP4 have not yet been inspected. No accepted R1–R4 receipt chain or result handoff exists yet.
- Python verifier syntax, API36 runner shell syntax, workflow YAML parse and `git diff --check` — PASS at the implementation checkpoint.
- The managed Cloud workspace did not run an emulator. Hosted KVM/API36 classifier and production full-flow instrumentation ran at `5ca360c`; the visual instrumentation is still in progress.
- HUAWEI CMS-AL20 / Android 16 user-device QA remains `USER_DEVICE_QA_PENDING`.
- The available hosted APK is an intermediate artifact for `5ca360c`, not a final delivery after the current runtime fixes. Do not claim scene, runtime, visual-fidelity or engineering completion until V6 evidence passes.

## Current risks and open findings

1. The Refraction and slow-frame stability fixes are present only in the local working tree pending push and hosted replay.
2. The `47040301615` native-resolution visual job is still running; its full-resolution visual evidence has not been reviewed.
3. Same-session R1–R4 receipts, screenshots/MP4, reference comparison and frozen-metric review are not yet accepted.
4. Final exact-head APK and CI must be regenerated after the runtime fixes.
5. User-device QA remains separate from Codex's hosted engineering gate.

## Next implementation action

Fast-forward-push the Refraction/stability repairs to Main, then rerun exact-head API36. Inspect the in-flight `47040301615` visual artifact and the repair run's real screenshots/MP4 and diagnostic ZIP, fix further runtime or visual failures, and keep Issue #2 open until V6 passes.
