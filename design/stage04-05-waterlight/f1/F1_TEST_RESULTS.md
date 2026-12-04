# F1 automated tests, API36 runtime and repair evidence

## Exact-head product validation

Latest product-code Main SHA: `36f2c0e55c59a5a42af55f92fb9bdb4465ecf07f`. Exact-head Actions run [47442423494](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47442423494) completed all four jobs successfully; every job asserted the same Main SHA.

- Debug Kotlin compilation and full JVM/Robolectric suite: **110 tests, 0 failures, 0 errors, 0 skipped**, across 33 JUnit XML suites.
- Python visual-verifier regression suite: **3/3 pass**. A direct-file invocation initially failed package import resolution; module invocation passed without code or assertion changes.
- Debug APK assembled and v2 signed. CI verified package metadata, 180 locked runtime assets and all four model assets.
- API36 classifier instrumentation passed both methods. Four real YOLOX/TFLite fixtures: catfish → 黄骨鱼 0.823459; snakehead → 黑鱼 0.868679; fish crop → 草鱼 0.634120; `preset_fish` remains `UNKNOWN` under the existing confidence rule (top class 罗非鱼 0.187050). Locked model SHA remains `29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18`.
- API36 production runtime completed three real-photo sessions, replay identity preservation, two replacements and cancellation reset. The app exported a verified 34-entry diagnostics ZIP (164,000 bytes).
- Native-resolution visual instrumentation passed at 1080×2400 with 2,102 perimeter samples: coverage **100%**, longest unlit arc **0%**, mean local luma delta **19.04**, and **95.96%** of samples at or above +10 luma (required ≥80%). Motion changed 12.39% and 12.03% of eligible perimeter pixels across the two sample pairs.
- The visual full-flow capture records one identity from Orb release to Result Handoff: 27 perimeter frames (13.82 seconds), actual contour arrival, 8-frame/3.15-second contour stability, and 黑鱼 reveal. Its app-generated diagnostic ZIP has 34 entries; resource capture records 42/42 draws and 357 consumption events.

## Root-cause repair

The earlier visual capture measured only 0.432 contrast coverage. The main L1 band was inside the photo-frame shadow ramp, 0.5–8 px outside the photo; increasing color could not overcome 10–30 luma attenuation under the frozen alpha ceiling. Repair moved L1 to 1.0% of photo width with maximum 0.8% width, kept B05/B06 threads inboard and adjusted B15/B13 attenuation floors from measured native background. Geometry tests cover 320/918/1440 px widths. The 0.80 contrast threshold and alpha cap were not relaxed.

## Evidence and APK

- `F1_DEVELOPMENT_TEST_EVIDENCE.zip`: current JUnit XML, APK build/sign metadata, verifier source/tests/output and repair history; no runtime-device evidence.
- `F1_API36_RUNTIME_EVIDENCE.zip`: app-generated diagnostics, runtime reports, classifier output, visual screenshots/contact sheet/video and provenance. Production lifecycle and visual receipt-chain jobs are separate emulator executions; the R1–R4 receipt chain is same-session within the visual job.
- Product-source APK artifact: [run 47442423494, artifact 15899200017](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47442423494/artifacts/15899200017); GitHub login required. The report-only closeout Main has a separate exact-head APK linked from Issue #2.

## Runtime boundary

The Cloud workspace has no local `adb` or attached Android device. Runtime used the existing API36 KVM Pixel 6 hosted jobs; Mesa llvmpipe/lavapipe is not HUAWEI GPU evidence. HUAWEI CMS-AL20 / Android 16 installation and subjective visual review remain `USER_DEVICE_QA_PENDING`.
