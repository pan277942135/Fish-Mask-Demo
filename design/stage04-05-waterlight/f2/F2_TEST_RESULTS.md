# F2 Test Results

## Local validation of Inspector clock repair

- Workspace still targets `main`; exact remote source at the last hosted run is `7e8571e72a6bc9b16016c65dba793bcd621779ea`.
- The Inspector instrumentation test now advances `composeRule.mainClock` while real inference and scene state are polled; the prior Compose-clock hold is addressed in the local test harness.
- `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL; 123 JVM/Robolectric tests, 0 failures, 0 errors, plus the revised AndroidTest source compiles.
- `python3 scripts/verify_f2_runtime_contracts.py`, shell syntax, runtime/design shader contract parity and `git diff --check`: PASS.
- The clock repair and screenshot collection have not yet run on hosted API36. It is not marked verified until the exact Main API36 rerun.

## Exact-head API36 evidence — Main `7e8571e72a6bc9b16016c65dba793bcd621779ea`

- Actions run `47504895700`: basic compile/unit/ARM64 APK job PASS; four-photo real-model classifier job PASS; real production R1–R4 full-flow job PASS; evidence packaging PASS; native-resolution visual job FAIL only in the Inspector interaction case.
- Real production full-flow: run reached same-session `FULL_FLOW_CHAIN_CAPTURED`, real snakehead result `黑鱼`, Result handoff/action frame, and a 34-entry diagnostics ZIP. The same hosted run also verified three real-photo result identities, replay and cancellation cleanup. Runtime evidence: artifact `15926628301`.
- Four-photo/classifier regression passed on API36; artifact `15926467696`.
- The production visual instrumentation case passed and captured original 1080×2400 resolution at density 420. The subsequent Inspector case remained `PLAYING` until its 900,000 ms timeout. Logcat shows detection, classifier, SlimSAM, contour and recognition work had completed; `ComposeTestClock` was not advanced in the test polling loop. This is a test-clock harness failure, not evidence of a production crash.
- Exact-host visual probe: all B02–B10 IDs and distinct fingerprints submitted; perimeter coverage 1.0 and longest unlit arc 0, but mean local luma delta is 8.702 and only 29.02% of perimeter samples reach delta 10. Manual inspection of KF02 rejects high fidelity: current output is a thin pale-cyan rounded frame, without the reference's broad separated ribbons, readable jade/gold strands or corner loops.
- Exact-host visual artifact `15927097524`; Inspector failure details and `KF02_PERIMETER_COMPLETE.png` are retained. Main `7e8571e` ARM64 APK artifact `15926720377` is an intermediate checkpoint; the next source change needs its own exact-head APK before final delivery.

- Source base for this checkpoint: Main `b4aaee76280d42c3ab25d5ed2669f0cc0776baa2`; local B15 photo-frame remap and Inspector evidence test are pending commit and exact-head Actions.
- `./gradlew --no-daemon :app:testDebugUnitTest :app:compileDebugAndroidTestKotlin`: BUILD SUCCESSFUL; JUnit XML reports contain 123 tests, 0 failures, and 0 errors. This includes the new compatible/incompatible Inspector profile import tests. The real-production-result Inspector instrumentation test compiles successfully.
- `python3 scripts/verify_f2_runtime_contracts.py`: PASS; B13/B14 stay in independent ribbon coordinates while B15 uses the contract-driven live-photo-frame-to-mask-centerline mapping consumed by the production renderer and shader.
- Design/runtime `F2_SHADER_MATERIAL_CONTRACT.json` files are byte-identical; `git diff --check` passes.
- The earlier local package inventory and Python regression results below remain diagnostics from their recorded source checkpoint; they are not relabeled as this pending source's APK or runtime evidence.

## Exact-head Hosted API36 evidence before this repair

- Run `47501767816` on Main `b4aaee76280d42c3ab25d5ed2669f0cc0776baa2` completed all five jobs successfully: JVM/ARM64 package, API36 four-photo classifier, API36 production full flow, API36 native-resolution visual capture, and F2 evidence packaging.
- The real production flow reached the same-session R1–R4 chain, recognized the real snakehead sample as `黑鱼`, produced a diagnostics ZIP, and recorded B02–B10 mesh submissions/fingerprints. This confirms draw submission and business identity, not high-fidelity appearance.
- The actual `KF02_PERIMETER_COMPLETE.png` visual gate failed: measured perimeter coverage `0.12464319695528069` (12.46%), longest unlit arc `0.2878211227402474`, mean local luma delta `1.4358644`, and 3.092% of sampled points at minimum contrast. Manual frame inspection showed a faint edge line rather than the distinct water body in the reference. This is a product visual failure, despite successful CI jobs.
- A second root cause was traced to B15's authored full-photo rounded-frame masks being sampled with local ribbon coordinates. The current repair maps the unclamped live photo-frame UV to the authored main-lane centerline while retaining source lane insets and CLAMP_TO_EDGE sampling. Exact-head API36 rendering, Inspector operation, new framebuffer contribution and visual metrics are pending this change's Actions run. The fix is not declared visually effective until the resulting frame is inspected.

## Earlier software/test-infrastructure repair history

- Exact-head Actions run `47498138473` exposed a race in `EvidenceAndParityExportTest`: a `Dispatchers.Default` collector appended to a mutable `ArrayList` while `JSONArray(Collection)` iterated it. It reported `ConcurrentModificationException` during `pipeline_events.json` export.
- The test was repaired with a concurrent-safe collection, synchronization on the final refocus `PLAYING` event, and stable snapshot serialization. Later exact-head run `47501767816` passed the full JVM and API36 workflow.
- The earlier exact-head run `47499054312` also passed classifier regressions on `17620f803c33795617ad5cb262fcb750a5115d34`; its visual frames were independently inspected and are not treated as a pass for this F2 gate.

## Current repair actions

1. Correct the Inspector test clock and collect baseline/tuned production screenshots; local compilation and 123-test suite now pass, hosted API36 validation pending.
2. Preserve the original F0/F0.2 paths and introduce versioned photo-local derivatives where the measured reference requires more independent water shape. Current source geometry itself explains why nine distinct fingerprints still render mostly as a rounded border.
3. Use event-local coverage for B07–B10 corner loops and run per-mesh/material framebuffer ablations to prove actual pixel contribution.

## Local API36 boundary

No emulator was run in Cloud. Exact-head hosted Actions is the API36 GLES and real-photo validation gate.
