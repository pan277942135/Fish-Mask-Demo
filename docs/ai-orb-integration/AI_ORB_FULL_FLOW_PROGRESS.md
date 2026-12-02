# AI Orb Full-Flow Progress Ledger

## V1.1 virtual Android runtime gate restoration

- Goal V1.1: `docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_1.md`; V1.0 and Architecture V2.0 are preserved unchanged.
- Starting Main SHA: `8f8438f566c31cf3165c437e32f12802fae463d5`; fetched `origin/main` matched at start.
- Goal status: **ACTIVE**. Current engineering state: `API36_EMULATOR_RESTORATION_IN_PROGRESS`.
- User device state: **USER_DEVICE_QA_PENDING**, separate and non-blocking.
- Historical implementation verified from Actions run [46167979537](https://github.com/18694061757-ctrl/Fish-Mask-Gold-Contour-Lab-Demo/actions/runs/46167979537), commit `d838a8a716c221ca01a76fcd7d44d101c7d4b893`: Ubuntu 24.04, `/dev/kvm` grant/check, API 36 Google APIs x86_64 Pixel 6, `reactivecircus/android-emulator-runner@v2`; hosted classifier instrumentation passed.
- Existing test assets preserved: four frozen photo fixtures, their SHA256 checks, real YOLOX/TFLite inference and parallel timing assertions in `scripts/run_api36_classifier_regression.sh` and `FishClassifierFourPhotoInstrumentationTest.kt`.
- Remaining V1.1 acceptance: add real `MainActivity` production-path emulator instrumentation and automatic runtime ZIP collection; restore KVM-backed API36 job; run Exact-HEAD Actions; diagnose and repair failures; attach runtime/API36 evidence to Issue #1.
- V1.1 instrumentation/workflow implementation is now in the worktree: the existing four-photo test class also launches `MainActivity`, feeds the frozen real `preset_snakehead` JPEG through `FishMaskViewModel.onPhotoPicked`, requires actual model/GL/contour/species/handoff receipts, invokes the app diagnostic ZIP export, and verifies the same-session chain. The existing regression script now collects ZIP, full Logcat, app exit-info, memory summary, instrumentation XML and runtime report.
- Historical API36 run `46167979537` confirmed the Pixel 6 profile and model output `黑鱼` with real `SUCCESS` on this exact fixture SHA. No fixture/model was changed.
- Local `:app:testDebugUnitTest --offline --rerun-tasks`: **PASS, 81 tests, 0 failures/errors/skips** after the V1.1 diagnostic identity fields. Runtime/model integrity: **PASS, 180 runtime assets and four models**. YAML, Bash, Python syntax and `git diff --check`: **PASS**.
- Local `:app:assembleAndroidTest` could not resolve uncached `androidx.test.espresso:espresso-core:3.7.0` / AndroidX Test artifacts because this Cloud process received `Network is unreachable` from `dl.google.com`; instrumentation compilation and execution are delegated to the networked Hosted Runner. This is recorded as an environment dependency-fetch failure, not a product PASS or product-code failure.
- API36 runtime, hosted instrumentation compilation, full-flow receipts and emulator-generated ZIP: pending exact-HEAD Hosted Actions.
- Latest runtime CI/APK/artifact: pending V1.1 workflow run.
- Next action: finish diff review, commit/push the V1.1 gate by fast-forward, run and monitor exact-HEAD Hosted Actions, then repair any compile, emulator, inference, GLES or flow failures.

## Current state

- Goal status: **ACTIVE**
- Product state: **IN PROGRESS**
- Device acceptance: **DEVICE_QA_PENDING**
- Development target: `pan277942135/Fish-Mask-Demo` `main`
- Current Main SHA at R3/R4 implementation start: `7eb884e89aba7f8555cdc8bbbfbee0bf0bba7a2f`
- R3/R4 source implementation Main SHA: `eaaf56285d3216286e2f997f3c346a20828cd566`
- Issue tracker: [GitHub Issue #1](https://github.com/pan277942135/Fish-Mask-Demo/issues/1)
- Runtime receipt chain from an actual app session and user-device visual acceptance are still required before final completion.

## R1 — Real AI Orb display and unified layout

### Implemented

- Unified the GLES Orb viewport and Task Energy origin/target geometry in `TaskSceneLayoutSnapshot`.
- Replaced the invalid-range-prone viewport calculation with a deterministic allocator that reports a degraded layout when available space cannot satisfy the normal size constraints.
- Assigned monotonically increasing layout revisions and used them for photo upload, Orb, perimeter, branch, and contour identities.
- Added typed receipts for WaterWorld base readiness, real 3D volume upload/draw, and same-frame Orb screen compositing.
- Kept WaterWorld base rendering and its screen composite available while the 3D volume is pending or has an isolated draw failure.
- Defined full Orb readiness as a current volume draw plus the matching base and screen composite receipts.
- Kept `WaterWorldStaticRenderer` as the shell/ecology owner and `OrbFluidVolumeRenderer` as the sole 3D volume owner. No second production AI Orb scene was added.

### Software evidence

- `:app:compileDebugKotlin`: PASS.
- `:app:testDebugUnitTest`: PASS locally; 71 tests, 0 failures, 0 errors, 0 skipped at the R1 implementation checkpoint.
- `scripts/verify_p0_02_runtime_assets.py`: PASS; 180 runtime assets and 4 model assets verified.
- `git diff --check`: PASS.
- API 36 emulator, instrumentation, GPU, and automated visual tests were not run.

### Exact-HEAD Actions result

- Exact-HEAD run for `a109aa3fd385937fdc041332aab06532eb2ca2c6`: [run 46810263941](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46810263941).
- Compile, asset verification, APK build, APK signature/resource/model SHA256 checks, and artifact uploads passed.
- Complete suite: 70/71; `NativeLifecycleTest.switching photos mid-flight releases work bitmap and leaves display bitmap to Compose GC` reported `expected EMPTY but was PLAYING` after cancellation. JUnit artifact: `fish-mask-p0-02-r1-junit-a109aa3fd385937fdc041332aab06532eb2ca2c6`; Debug APK artifact ID: `15570477348`.
- Root cause: a queued old pipeline event could pass a pre-update identity check, then overwrite the reset state in a later atomic update. The R2 checkpoint includes an identity recheck inside that update and invalidates the active task on reset; bitmap ownership/release behavior is unchanged.

### R1 checkpoint evidence

- The stale cancellation event race repair is included in Main `7eb884e89aba7f8555cdc8bbbfbee0bf0bba7a2f`; its exact-HEAD Actions run passed the complete 75-test suite.
- Runtime Orb receipts from a real app session and user visual acceptance: pending device execution.

## R2 — Orb energy output, photo contact, and continuous perimeter flow

- Gated the Task Energy timeline on a current full Orb receipt (base, 3D volume draw, and same-frame composite).
- Added actual energy GPU draw receipt, photo-boundary contact receipt with a one-pixel endpoint tolerance, and L1–L4 draw receipts tied to the current host/context/photo/task/layout/replay identity.
- Added a 24-frame / 250 ms continuous-flow receipt that requires advancing frame and flow clocks, all L1–L3 ribbon draws, L4 particles and contact highlights, V2 material textures, and refraction.
- Added `ai_orb_energy_flow.json` to the existing diagnostic ZIP and a short-gap geometry regression test.
- Added a regression repair for stale pipeline events reapplying `PLAYING` after cancellation.
- Local compile/test/assets checks: 75 tests, 0 failures/errors/skips; asset check verified 180 runtime assets and 4 model assets.
- Exact-HEAD Actions run [46812740593](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46812740593) passed all checks at Main `7eb884e89aba7f8555cdc8bbbfbee0bf0bba7a2f`.
- Debug APK artifact ID `15572071057`; SHA-256 `e765bb990542609d33fb9411f15a6fadbfcfd5b941736b781367cb3615cf06cc`; size 216,652,361 bytes; apksigner v2 passed. Debug certificate SHA-256 `e3317f2a998dcaded4a3317bbefccec16784af9b5c39f7d1f72e459413d095bc`.
- R2 runtime receipts and user visual acceptance: pending device execution.

## R3 — Perimeter-to-fish branch and real contour receipt chain

- Bound branch arrival acceptance to the active recognition session, GLES host, context epoch, photo, task, replay, layout, closed real contour, completed branch draw and sub-pixel anchor residual.
- Persisted branch arrival and contour draw milestones in the existing runtime breadcrumb journal and diagnostic ZIP; added `full_flow_receipts.json` as a session snapshot.
- Main implementation commit: `eaaf56285d3216286e2f997f3c346a20828cd566`.
- Exact-HEAD Actions: [run 46818694141](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46818694141), PASS.
- JUnit artifact ID `15574069983`: 81 tests, 0 failures/errors/skips.
- Signed Debug APK artifact ID `15574651479`; SHA-256 `99704d4a69aa3f8d71a16d0ed8f41a6657198ca749f73c292c137b131720705c`; size 216,668,745 bytes; V2 signature PASS; certificate SHA-256 `795530a7e7455b3fca7833872abcaf75d9c394e5ff326c59387a575d3074fafa`.
- Runtime/model assets: PASS, 180 locked assets and 4 model SHA256 checks.
- Real app-session branch and contour receipts: pending user-device execution.

## R4 — Stable contour, classifier reveal and result handoff

- Stability now requires the current contour draw receipt, at least 1 second of successive real draw frames, at least 8 frames, and an identity match across session/host/context/photo/task/replay/layout.
- Species reveal now requires a valid stability receipt and an actual terminal classifier outcome. `SUCCESS`/`CONFIRM` require the classifier's real species key, Chinese display name and finite score; `UNKNOWN`/`ERROR` remain explicit status text without inventing a species.
- Result handoff is recorded only after the result controls and reveal are drawn by Compose; the receipt is identity-scoped and included in diagnostic export. A 5-second foreground-frame timeout records `RESULT_HANDOFF_FAILED` and moves the flow to the retryable error state.
- Photo switch, tap-to-reclassify, replay, host replacement and GL context/layout identity changes clear downstream receipts. Added negative tests for stale session, host, duration, frame count, classifier state and result handoff identity.
- Local compile and full `:app:testDebugUnitTest`: PASS, 81 tests, 0 failures/errors/skips. Runtime/model asset verification: PASS, 180 runtime assets and 4 model assets. `git diff --check`: PASS.
- Exact-HEAD Actions and signed APK are the same R3/R4 checkpoint above; all Actions steps passed.
- Required final Orb→contact→perimeter→branch→contour→stability→reveal→handoff runtime receipt chain and user CMS-AL20/Android 16 acceptance: **DEVICE_QA_PENDING**.
- Next action: keep Issue #1 and the Goal open for target-device runtime receipt validation. The user installs the signed APK on HUAWEI CMS-AL20 / Android 16, exercises the full photo-to-result path, and exports the diagnostic ZIP. Analyze the identity-bound `full_flow_receipts.json` and event timeline, then repair any device-observed issue.
