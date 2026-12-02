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
- Exact-HEAD hosted run `46828527800` at `4a3422154a217ab8350b21ab0d028276f40103cc`: KVM and main compile/unit/APK gates passed; API36 full flow failed when LMK killed the app at about 780 MB RSS on the default-memory AVD. Evidence: artifact `15578692839`.
- Exact-HEAD hosted run `46829876016` at `abb8d476d66e4ec6b22b32f4ca61ccd5dcca4688`: KVM, compile, 81 JVM/Robolectric tests, signed APK, resource closure and model hashes passed. The API36 Pixel 6 AVD had `ram-size: 4096M`; the app reached 2,957,420 kB RSS and was killed. Logcat captured a real YOLOX detection, `snakehead` classifier `SUCCESS` at 0.8687, SlimSAM encoder/decoder readiness and Orb volume upload. Evidence artifact `15580006475`; no full-flow receipt ZIP was created.
- Correction: the failing AndroidJUnitRunner selected the production test first (`Tests 0/3 completed` at launch), so the four-photo suite was not run in either attempt. The current repair separates and orders the four-photo inference, classifier/SlimSAM timing and production full-flow instrumentation, matching the Pixel 6's 8192M RAM and sampling guest/app memory. Capture helpers now validate JSON and ZIP contents before naming them as artifacts.
- Retry implementation is in the worktree after `abb8d476d66e4ec6b22b32f4ca61ccd5dcca4688`: 8192M Pixel 6 RAM, deterministic separate instrumentation methods, per-method XML/HTML reports, guest/app memory samples, and emulator Downloads copies of the four-photo report, actual diagnostic ZIP and runtime report. ZIP/JSON collection validates file contents before artifact naming; runtime-report `PASS` is written only after all receipt assertions pass. Shell syntax, workflow YAML, Python syntax, exact 8192M input and `git diff --check` pass. Next action: commit and fast-forward to `main`, then monitor exact-HEAD hosted regression and inspect the per-method, memory, receipt and APK evidence.
- HUAWEI CMS-AL20 / Android 16 remains `USER_DEVICE_QA_PENDING`; it is separate and does not block hosted engineering validation.

## Current state

- Goal status: **ACTIVE**
- Product state: **IN PROGRESS**
- Device acceptance: **DEVICE_QA_PENDING**
- Development target: `pan277942135/Fish-Mask-Demo` `main`
- Current Main SHA at R3/R4 implementation start: `7eb884e89aba7f8555cdc8bbbfbee0bf0bba7a2f`
- Latest Main SHA before the current API36 memory/order repair: `abb8d476d66e4ec6b22b32f4ca61ccd5dcca4688`
- Last fully validated Main before the current runner-evidence repair: `c1741f92e6cde62a864822262b500b5a2f004ee1`.
- R3/R4 source implementation Main SHA: `eaaf56285d3216286e2f997f3c346a20828cd566`
- Issue tracker: [GitHub Issue #1](https://github.com/pan277942135/Fish-Mask-Demo/issues/1)
- Runtime receipt chain from an actual app session and user-device visual acceptance are still required before final completion.

## 2026-12-02 current API36 checkpoint — Main `c1741f92`

- The prior exact-head API36 run [46848649750](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46848649750) passed the four-photo and classifier/SlimSAM timing methods and exported a checksum-verified 63,337-byte runtime ZIP (SHA-256 `9e6b686f5bfe0d5105662d9548a3dd908a0216cae111775611fade54fee523cb`). Its receipt report showed 51 successful 3D volume draws but no upload/energy receipts. Root cause: WaterWorld wrote `JSONObject.NULL` for an absent draw failure; `optString()` converted it to `"null"`, falsely failing `OrbCoreVolume` and stopping downstream receipt progression.
- Main `c1741f92e6cde62a864822262b500b5a2f004ee1` fixed nullable failure parsing. Local JVM/Robolectric: 81 tests, 0 failures/errors/skips; Kotlin compile and 180-runtime-asset/four-model integrity checks passed.
- Exact-HEAD Actions [46852318091](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46852318091): compile/JVM/APK job **PASS**; API36 job **FAIL**. Four-photo YOLOX/TFLite and classifier/SlimSAM timing methods passed. MainActivity ran real model/Mask/Contour work, then the emulator disappeared from ADB at 162.771s, before ZIP/report collection. No fatal app stack was captured.
- Resource evidence before disconnect: app native heap telemetry 4,777,873 KB; sampled PSS about 3.9 GB; Android LMK removed `com.google.android.googlesdksetup`; Hosted Runner `qemu-system-x86` RSS about 10.4 GB and host available memory about 2.9 GB. No OOM kernel line was captured, so host/guest memory pressure remains a hypothesis rather than a confirmed cause.
- Signed Debug APK artifact `15589664152`: 216,668,745 bytes, SHA-256 `c8d9cd72b84dd3c936fb3a59062b9c2fd721d8402682ab84b04d40dfdcf04147`; exact commit metadata, V2 signature and runtime/model asset checks passed.
- Next action: retain the 8 GB API36 guest for the real inference workload, cap the API36 Gradle test JVM at 2 GB/two workers, and collect cgroup memory/oom counters plus explicit `dmesg` availability. Rerun the complete Exact-HEAD API36/CI regression and verify a real MainActivity R1–R4 chain and emulator-generated ZIP. Goal remains **ACTIVE**; `USER_DEVICE_QA_PENDING` remains separate.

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
- Required final Orb→contact→perimeter→branch→contour→stability→reveal→handoff runtime receipt chain and emulator-generated diagnostic ZIP: **HOSTED_API36_PENDING**. User CMS-AL20 / Android 16 acceptance is separately **USER_DEVICE_QA_PENDING** and does not block this Goal.
- Next action: finish the API36 runner memory-evidence repair on Main, then obtain four-photo inference, classifier/SlimSAM timing, production GLES flow, same-session R1–R4 receipts, diagnostic ZIP, crash/Logcat evidence, signed APK and Exact-HEAD CI before closing the Goal. Keep Issue #1 and the Goal open while any hosted criterion remains incomplete.

## 2026-12-02 API36 receipt-gate repair — based on Main `4f597836`

- Exact-HEAD Actions [46855214196](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46855214196) compile/JVM/APK job passed: 81 JUnit tests at that SHA, signed Debug APK artifact [15590423583](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46855214196/artifacts/15590423583), 216,668,745 bytes, SHA-256 `b8f79b3ebae9d2c2465c9f24f43bd18f82bb7d1c410c5d7fe917ba45b421d286`; V2 signature, exact-build metadata and four model hashes passed.
- API36 KVM kept the Pixel 6 emulator online. Four-photo YOLOX/TFLite and classifier-before-SlimSAM timing methods passed. MainActivity ran the real YOLOX, TFLite, SlimSAM Mask/closed Contour, Orb volume/composite, Orb energy, photo contact, L1–L4 perimeter draw and real fish branch arrival paths.
- The emulator exported and persisted a 31-entry diagnostic ZIP; `SHA256SUMS` verification passed. ZIP SHA-256 `489109e57dae6cf080a0feefa1527ba3cfa2a341a896ec0a3059ffda93c2a85b`, Actions artifact [15592395928](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46855214196/artifacts/15592395928). Runtime receipt status is **PARTIAL**: no contour draw/stability, species reveal or result handoff; the L1–L4 sequence receipt is also missing.
- API36 host evidence showed `oom=0`, `oom_kill=0`, `oom_group_kill=0` and zero memory pressure. The previous emulator-disconnect/resource-pressure issue did not recur.
- Root cause for the missing later contour gate: `onTimelineInitialWindowCompleted()` called `recordAnimationCompletion()`, which removed the coordinator's session mapping. Subsequent GL events for the same host/task/layout carried an empty session ID; identity validation then could not accept R1–R4 callbacks. The current worktree adds `recordAnimationWindowCompletion()` to record the first visual duration while retaining the session mapping. Existing task replacement/shutdown cleanup continues to release it. A lifecycle regression assertion verifies retention at the visual-window boundary and cleanup when the task is replaced.
- First local rerun caught a test-fixture mismatch: the lifecycle coordinator had no `RecognitionPerformanceRecorder`, so it could not create a session. The test fixture now injects the same recorder dependency as production. The full suite then passed: **81 tests, 0 failures/errors/skips**; Kotlin compilation and `git diff --check` passed.
- Current worktree contains the Session lifetime repair and test coverage; it is not yet pushed. Next: run exact-HEAD GitHub Actions on the resulting Main SHA, verify the same-session contour→1000ms stability→Chinese reveal→result handoff and ZIP, then diagnose any remaining missing perimeter sequence evidence. Issue #1 records the 468552 run, APK, ZIP, evidence, root-cause hypothesis and correction.
- Goal remains **ACTIVE**. HUAWEI CMS-AL20 / Android 16 remains separate as `USER_DEVICE_QA_PENDING`.

## 2026-12-02 API36 emulator isolation and full-flow progress evidence — based on Main `0c047775`

- Exact-HEAD Actions run [46860630849](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46860630849) passed exact-head compile, all 81 JVM/Robolectric tests, signed Debug APK, runtime closure and four-model SHA checks. APK artifact [15592973113](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46860630849/artifacts/15592973113): 216,668,745 bytes; SHA-256 `9b56c1284205ee404dcd066e177796f855e9737c643bce76d3cff3baf5bf7e26`.
- API36 KVM passed four-photo YOLOX/TFLite and classifier-before-SlimSAM instrumentation. The production MainActivity instrumentation launched and ran real model inference, but the emulator became unavailable before UTP could retrieve a terminal test result, app runtime report, diagnostic ZIP or host-readable device logs. Artifact [15594171052](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46860630849/artifacts/15594171052) contains the instrumentation report and host/guest samples. No R1–R4 completion is claimed.
- Captured app logcat shows the real classifier result and Orb V3 256×256×32 texture upload, a ~4.78 GB native-heap sample, low-memory kills of optional Android system apps, and a 23.566-second HWUI frame stall while SwiftShader was active. Host QEMU RSS reached ~10.4 GB and disappeared after the device went offline. Cgroup `oom`, `oom_kill`, `oom_group_kill` were all 0. The prior stable 4f run had a comparable QEMU RSS peak and completed diagnostic export; the exact device-loss cause remains unconfirmed.
- Candidate CI repair, not yet validated on Hosted Runner: run the existing four-photo/timing regression and the production MainActivity full-flow on separate fresh API36 KVM Pixel 6 Hosted Runners; configure four guest CPU cores; retain the eight-GB guest and SwiftShader GLES mode; emit a real state/session/receipt progress line every 15 seconds during production flow. The test now reports pipeline state, task/photo generation, active session, real contour/branch, draw/stability, classifier/species and handoff booleans without fabricating receipts. The script supports `classifier` and `full_flow` modes while retaining `all` as the default.
- Local `:app:testDebugUnitTest`: **PASS, 81 tests, 0 failures/errors/skips**. Shell syntax, YAML parse and `git diff --check`: **PASS**. Local `:app:compileDebugAndroidTestKotlin` could not resolve `androidx.test` from `dl.google.com` because the Cloud executor reported `Network is unreachable`; no repository, dependency-source or temporary installation workaround was applied. Exact-HEAD Hosted Actions must verify instrumentation compilation and execution.
- Next: push the reviewed candidate to Main by fast-forward, inspect all three exact-head Actions jobs and their artifacts, then use the new per-15-second production state evidence to repair the first missing real R1–R4 gate and rerun regression. Goal remains **ACTIVE**; HUAWEI CMS-AL20 / Android 16 remains separate as `USER_DEVICE_QA_PENDING`.

## 2026-12-02 API36 contour-gate memoization root cause — Main `0259b9ed`

- Exact-HEAD Actions run [46870320996](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46870320996) at Main `0259b9ed97d759052919a6d5fd140b5f15dd516c`: basic CI **PASS** (81 JVM/Robolectric tests, exact-head signed APK and integrity checks); existing API36 four-photo real YOLOX/TFLite and classifier-before-SlimSAM tests **PASS**; production MainActivity full flow **FAIL** after 530.8 seconds while state remained `PLAYING`.
- Debug APK artifact [15597978472](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46870320996/artifacts/15597978472), 216,685,129 bytes, SHA-256 `9ec3933852958b53db11049eb9d9cbfbb387cc508afe0be833e8c9c053736eb2`. It was downloaded and independently rehashed; APK V2 signature, 180 locked assets and four model assets verified. Four-photo evidence artifact [15598127996](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46870320996/artifacts/15598127996).
- Production runtime artifact [15599971017](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46870320996/artifacts/15599971017): real `snakehead` classification, closed contour, Orb volume/composite, energy output/photo contact, V2 L1–L4 perimeter draw, and real branch arrival at its contour anchor succeeded. The app exported its 31-entry diagnostic ZIP; all checksums verified; ZIP SHA-256 `e9cd3eea51a5a825f27f1696c4f51d257c9cac0532f4dfb491e6f7be9c3e408c`. Contour draw/stability/species reveal/result handoff were missing. No crash/ANR was indicated in collected evidence.
- Root cause confirmed by a durable runtime event at branch arrival: Compose and GL agreed on `sessionId=sess_1_1_2`, host, context epoch 1, layout revision 3, photo generation 1, task 2 and replay token 1, yet `activeContourGateIdentity` remained null. `FishMaskHomeScreen` memoized `contourGateIdentity` using `remember(...)` but omitted `runtimeStatus?.layoutRevision` from its key list. An initial layout mismatch therefore left the memoized identity null after GL later reached the Compose layout revision. The current worktree adds this missing key without weakening identity checks.
- The worktree also raises the production instrumentation observation deadline from 8 to 15 minutes to allow the real, slow API36 branch and subsequent contour/stability gates to complete. Local offline Debug Kotlin compile and JVM/Robolectric suite **PASS, 81 tests, 0 failures/errors/skips** after this repair. Exact-head Hosted Actions must validate AndroidTest compilation and the runtime behavior.
- Current Main remains `0259b9ed97d759052919a6d5fd140b5f15dd516c`; only `FishMaskHomeScreen.kt` and `FishClassifierFourPhotoInstrumentationTest.kt` are modified locally for the confirmed fix and longer observation window. Next: commit and fast-forward to Main, then rerun basic CI, both isolated API36 KVM jobs, and inspect the real diagnostic ZIP/receipt chain. Goal stays **ACTIVE**; HUAWEI CMS-AL20 / Android 16 stays `USER_DEVICE_QA_PENDING`, separate and non-blocking.

## 2026-12-02 API36 contour-gate rerun — Main `86be6e9`

- Exact-head run [46874386381](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46874386381) on `86be6e9e1e86f264084f70d7dbc4555487bf9fed`: hosted compile/JVM/APK **PASS** (81 tests, 0 failures/errors/skips); API36 KVM four-photo YOLOX/TFLite and classifier-before-SlimSAM timing **PASS**. APK artifact [15598454137](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46874386381/artifacts/15598454137): 216,685,129 bytes, SHA-256 `f7e639e6f63ddaa466195e7b0e9893d7c2fbf02c437c1cfb419924ec330212ac`; V2 signature and four model hashes passed. Four-photo artifact [15600931044](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46874386381/artifacts/15600931044).
- Production MainActivity API36 instrumentation ended before a terminal receipt/assertion result. UTP observed `emulator-5554` go offline and then disappear; artifact [15600483581](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46874386381/artifacts/15600483581) contains partial instrumentation Logcat, XML/textproto, guest/host memory samples and collection errors. No full-flow diagnostic ZIP or app exit-info record was recoverable after disconnect.
- Before the disconnect, real snakehead classification, SlimSAM inference and contour extraction ran; progress remained `PLAYING` with no branch/gate receipt in the last lines. Guest samples showed about 4.78GB native heap allocation and 3.85GB PSS. QEMU RSS reached about 10.4GB; host cgroup `oom`, `oom_kill` and `oom_group_kill` stayed zero and recorded pressure remained negligible. QEMU disappeared between host samples, so the exact emulator/guest loss cause remains unconfirmed.
- Next exact-head retry improves evidence collection: stream device Logcat to the host throughout instrumentation and preserve the emulator crash database before runner teardown. Use that data to distinguish a guest/emulator resource failure from a production runtime fault, then rerun the full regression. The Goal remains **ACTIVE**; device acceptance remains separately `USER_DEVICE_QA_PENDING`.

## 2026-12-02 API36 retry and SlimSAM memory investigation — Main `08035cb`

- Exact-head run [46878345244](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46878345244), attempt 1: basic CI and API36 four-photo/classifier jobs **PASS**; production MainActivity full-flow job **FAIL** after `emulator-5554` disappeared. Runtime artifact [15601313042](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46878345244/artifacts/15601313042) retained 9.9 MB live Logcat and host/guest samples, but no app exit-info or diagnostic ZIP.
- Exact-head full-flow retry, attempt 2, also **FAIL** on the same commit; artifact [15601584538](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46878345244/artifacts/15601584538) retained 8.8 MB Logcat, UTP XML/textproto and host/guest samples. Both attempts ran real `snakehead` classifier inference, SlimSAM encoder/decoder, contour extraction and Orb volume upload; progress reached `PLAYING` with a real contour, before device loss stopped collection. Neither Logcat contains an app fatal exception or ANR, and neither artifact has a diagnostic ZIP/exit-info.
- Attempt 2 guest samples show the SlimSAM stage increasing native heap from about 0.42 GB to 4.78 GB and PSS to about 3.88 GB on the 8 GB API36 guest. Android lowmemorykiller evicted background system apps. HWUI recorded 12–13 second frames. Host QEMU RSS peaked at 10,376,924 KB, host MemAvailable fell to 3,383,952 KB, while cgroup `oom`, `oom_kill` and `oom_group_kill` stayed zero. The exact QEMU/guest disconnect cause remains unconfirmed; historical run `0259b9e` had a comparable SlimSAM peak and advanced through real Orb, perimeter and branch receipts, so these memory figures do not alone prove the disconnect cause.
- Minimal product-side experiment now in the worktree: disable ONNX Runtime's per-session CPU arena for `SlimSamVisionEncoder` so temporary encoder work buffers are not retained by the arena across photos. Model assets/hashes, input/output shapes, thread count, inference, Bitmap ownership, classification and GLES owners are unchanged.
- Local verification after the experiment: `:app:compileDebugKotlin` **PASS**; `:app:testDebugUnitTest` **PASS, 81 tests, 0 failures/errors/skips**; `scripts/verify_p0_02_runtime_assets.py` **PASS, 180 runtime assets and 4 model assets**; `git diff --check` **PASS**. API36 has not yet validated the memory change.
- Previous exact-head Debug APK artifact [15601767188](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46878345244/artifacts/15601767188): 216,685,129 bytes, SHA-256 `81478ad8f0cb11f10759bb484ce4798b3e91e1787ee774f5a9c51ef4c09cced8`; V2 signature and asset integrity passed. This APK predates the encoder memory experiment.
- Issue #1 records both retry failures and the memory hypothesis. Goal remains **ACTIVE**; HUAWEI CMS-AL20 / Android 16 remains separately **USER_DEVICE_QA_PENDING**.
- Next: commit and fast-forward the minimal memory experiment and progress evidence to Main, run exact-head basic CI plus API36 real-model and production full-flow jobs, compare post-encoder memory against the 4.78 GB baseline, then repair the first remaining runtime receipt or runner failure from new evidence.

## 2026-12-02 API36 full-flow frame-cadence diagnosis — Main `caafa26`

- Exact-head run [46884222678](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46884222678): exact-head compile, 81 JVM/Robolectric tests, signed Debug APK, locked assets and four-photo API36 YOLOX/TFLite + classifier timing all **PASS**. APK artifact [15603698706](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46884222678/artifacts/15603698706): 216,685,129 bytes, SHA-256 `491ab21a1de43b09b04aef57e0c36a3300bb99171d8e31b0c5d66b6dae1877ca`, V2 signature verified.
- Full-flow runtime artifact [15607861963](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46884222678/artifacts/15607861963) includes live/device Logcat, host/guest memory sampling, instrumentation reports, emulator exit info, and an emulator-exported 31-file diagnostic ZIP whose internal checksums pass (SHA-256 `e99a52a266907544a06d1ca7cbb46b8595c525041df2fab3fa029c66eb826d9b`).
- In one real MainActivity session (`sess_1_1_2`), actual YOLOX/SlimSAM/TFLite produced the frozen `snakehead` result; actual Mask/closed contour, Orb volume/composite, energy release/photo contact, L1–L4 perimeter draw, and fish-branch arrival receipts were captured. The same session remained `PLAYING`; stability, species reveal and result handoff receipts are absent, so R1–R4 completion is **not** claimed.
- The previous Main-side gate session fix and `setCPUArenaAllocator(false)` experiment are working: identity matches across Compose/GL, contour draw is accepted, the encoder finished in 18.24 s, and app PSS was 238 MB at export. No host or guest OOM, emulator crash database, Java fatal exception or app exit record appeared.
- Root cause of this run's visual-gate stall is frame cadence, not session identity or memory exhaustion: `swiftshader_indirect` produced a median 9.89-second Orb draw interval and repeated HWUI frame stalls of 20–50 seconds. `AnimationTimelineController` correctly excludes frame gaps greater than 150 ms, so its active 2.6-second window never completed; the real one-second contour stability tracker consequently had no continuous qualifying draws. The app-generated report and receipts record this actual `PLAYING` failure.
- The 1,200-second host timeout wrapped Gradle build/install plus the 15-minute on-device observation; it interrupted Gradle/UTP cleanup just after instrumentation had persisted the failure report and diagnostic ZIP. The full-flow job now gives the command 2,400 seconds to return and upload complete diagnostics.
- Experiment result: Main `21d8e5348983d50b2c172fe2f1cf6202c2e30cbd` passed exact-head compile/JUnit/APK/model verification and four-photo API36 classifier regression. The production job failed before instrumentation: the Ubuntu 24.04 hosted runner reported that hardware GPU rendering was unavailable and global Vulkan emulation failed with `-gpu host`; ADB never found `emulator-5554`, then the emulator action reported its 1,200-second boot timeout. The job reached its 90-minute limit and was cancelled, with no runtime artifact or diagnostic ZIP. KVM device checks themselves passed.
- Restore the historically booting `swiftshader_indirect` backend for the next API36 full-flow attempt. Its real MainActivity run already produced a valid diagnostic ZIP and partial same-session R1–R3 receipts, but its measured ~9.89-second median Orb frame interval prevented the real 150 ms frame-cadence window and downstream stability/reveal/result receipts. Keep every production timing and receipt gate intact while investigating runner/software-renderer performance.
- Issue #1 records the host-GPU startup evidence and next action at [comment 7349442569](https://github.com/pan277942135/Fish-Mask-Demo/issues/1#issuecomment-7349442569). Goal remains **ACTIVE**; `USER_DEVICE_QA_PENDING` remains separate.

## 2026-12-02 API36 host-GPU startup failure — Main `21d8e53`

- Exact-head Actions run [46890063999](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46890063999): basic CI and four-photo API36 real-model classifier PASS; production full-flow job did not boot the emulator. No app or R1–R4 result is inferred from this attempt.
- The hosted runner had readable/writable `/dev/kvm`, but its emulator log says hardware GPU rendering could not be used and global Vulkan emulation initialization failed. `reactivecircus/android-emulator-runner@v2` emitted `Timeout waiting for emulator to boot` after its 1,200-second timeout; the enclosing 90-minute job later cancelled the step. There is no full-flow runtime artifact from this run.
- Reverting the workflow backend to `swiftshader_indirect` is the next infra action; no application rendering, animation, model, or receipt behavior is changed by this workflow-only adjustment.

## 2026-12-02 API36 QEMU/ADB disconnect analysis — Main `2ae91f9`

- Exact-head run [46908921622](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46908921622) passes basic CI/APK and the API36 four-photo YOLOX/TFLite regression. Its production runtime artifact [15621272827](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46908921622/artifacts/15621272827) confirms the real MainActivity launched, classification reached `SUCCESS`, and the same session reached `PLAYING` with a real contour. No complete R1–R4 chain is present.
- The device disconnected before instrumentation could retrieve the runtime report or emulator-exported ZIP (`device 'emulator-5554' not found`). QEMU RSS reached about 10.2 GiB and host `MemAvailable` fell to about 2.5 GiB; the guest lowmemorykiller evicted an optional setup app. Cgroup OOM counters remained zero, and no app Java fatal/ANR/native signal or emulator crash database was captured. Resource pressure is therefore a hypothesis, not a confirmed termination cause.
- Follow-up run [46912706688](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46912706688) used a 6144M production guest. It still lost `emulator-5554`; QEMU RSS fell to about 8.1 GiB and host `MemAvailable` stayed above about 4.3 GiB, with all cgroup OOM counters zero. The smaller guest crossed its low-memory watermark and killed 13 optional/system processes, so reducing guest RAM did not fix the disconnect and worsened guest system pressure.
- Revised infrastructure diagnosis: host OOM is not supported by captured counters or available-memory samples; the exact emulator/ADB termination cause remains unproven. Restore the 8192M guest that previously produced an emulator-generated diagnostic ZIP, enable emulator verbose and guest-kernel output, and record QEMU/ADB process liveness at each host sample. Keep the actual production path and receipt gates unchanged.
- Issue #1 records the 6144M result and revised evidence plan at [comment 7350572291](https://github.com/pan277942135/Fish-Mask-Demo/issues/1#issuecomment-7350572291). Goal remains **ACTIVE**; `USER_DEVICE_QA_PENDING` remains separate.

## 2026-12-02 API36 emulator disconnect evidence upgrade — Main `d0c412e`

- The 6144M job lost the device although host memory remained available; its guest lowmemorykiller evicted 13 processes. Restore the 8192M production guest based on the API36 runtime evidence and collect guest-kernel output (`-show-kernel`), verbose emulator messages and QEMU/ADB liveness samples.
- This is runner/test diagnostic instrumentation only. It does not alter production app code, models, GLES output or accepted frame/receipt timing.

## 2026-12-02 API36 production runner headroom experiment — Main `5fb05a5`

- Exact-head run [46916594891](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46916594891) passed exact-head basic CI (81 JVM/Robolectric tests, signed Debug APK and locked model hashes) and the API36 four-photo YOLOX/TFLite regression. Production evidence artifact [15627045690](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46916594891/artifacts/15627045690) did not contain a runtime report or diagnostic ZIP.
- The real MainActivity flow reached classifier `SUCCESS`, `PLAYING` and a real contour at 30.1 s, with the same runtime mapping `sess_1_1_2`. Its last logged state had no contour draw/stability, species reveal or result handoff receipt. No R1–R4 completion is claimed.
- Guest Logcat and responsive ADB memory sampling stop around 15:45:20Z. QEMU remains present through 15:46:44Z at about 10.42 GiB RSS; UTP reports `emulator-5554` missing at 15:46:49Z, after which action teardown removes QEMU. Host cgroup memory peak is 15.56 GB on a 16.08 GB host; MemAvailable bottoms at 2.64 GiB. Cgroup OOM counters remain zero. Guest lowmemorykiller evicts Bluetooth once; no app fatal/ANR/native signal or emulator crash database is available. The evidence indicates guest/ADB unresponsiveness before teardown; it does not prove the exact trigger.
- Issue #1 runtime evidence and next experiment are recorded at [comment 7351188239](https://github.com/pan277942135/Fish-Mask-Demo/issues/1#issuecomment-7351188239). The leading hypothesis is host resource pressure during real app/SlimSAM/GLES work, but it remains unconfirmed.
- Next Main change uses a GitHub-hosted Ubuntu 24.04 8-core runner only for production full-flow, retaining API36 Google APIs x86_64 Pixel 6, KVM, 8192M guest RAM, SwiftShader, actual app/models/GLES and every receipt/timing gate. Host QEMU/ADB samples also include CPU, elapsed time and thread count so the next run can separate runner starvation from guest/app/GLES failures.
- Goal remains **ACTIVE**. The runtime receipt chain, emulator-generated ZIP and full-flow APK/CI evidence are incomplete; HUAWEI CMS-AL20 / Android 16 remains separately **USER_DEVICE_QA_PENDING**.
