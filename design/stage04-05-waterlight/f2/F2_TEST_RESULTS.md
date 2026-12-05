# F2 Test Results

## Latest local validation before B15 mapping commit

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

## Local API36 boundary

No emulator was run in Cloud. Exact-head hosted Actions is the API36 GLES and real-photo validation gate.
