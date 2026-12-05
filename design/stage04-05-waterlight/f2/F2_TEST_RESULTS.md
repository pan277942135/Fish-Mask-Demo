# F2 Test Results

## Local validation at pre-commit checkpoint

- `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug -Pf2Arm64Only=true`: BUILD SUCCESSFUL; 119 tests, 0 failures, 0 errors, 0 skipped. This includes the Inspector profile validation/import, capture sidecar, mesh/material statistics, and F2 runtime breadcrumbs.
- `python3 -m unittest scripts.test_verify_api36_visual_evidence scripts.test_verify_api36_session_regression`: 7 tests passed.
- `scripts/verify_p0_02_runtime_assets.py`: 180 runtime assets and 4 locked model groups passed.
- `scripts/verify_f2_runtime_contracts.py`: PASS; F2 contract copies, B02–B10 SVG path identities and production source call sites agree.
- Local APK structural verifier: ZIP/signature/ARM64-only/native dependencies/models/contracts/geometry/Inspector checks passed; 100,427,752 bytes, 6 ARM64 libraries, 18 model files, B02–B10. The local APK is a pre-commit diagnostic, not an Exact-HEAD deliverable.

## Not run in Cloud

API36 emulator, production GLES runtime, framebuffer ablation and reference-to-render visual comparison have not run in Cloud. Hosted Actions is the allowed API36 gate.

## Exact-head failure diagnosis and repair

- Exact-head Actions run `47498138473` compiled the production app and F2 contracts, then exposed a race in the existing `EvidenceAndParityExportTest`: a `Dispatchers.Default` collector appended to a mutable `ArrayList` while `JSONArray(Collection)` iterated it. The hosted run reported `ConcurrentModificationException` at `pipeline_events.json` export; API36 dependent jobs were skipped because the JVM gate failed.
- The test now uses `CopyOnWriteArrayList`, waits for the final refocus `PLAYING` event to be recorded, joins the collector, and serializes a stable snapshot. Product model, inference and rendering code are unchanged by this test-only repair.
- Post-repair local `./gradlew --no-daemon :app:testDebugUnitTest --rerun-tasks`: BUILD SUCCESSFUL; 37 XML reports, 121 tests, 0 failures/errors/skips. `EvidenceAndParityExportTest` passed in 27.125 seconds.
- The exact-head hosted retry, API36 model/full-flow/visual runs, and their APK/evidence artifacts remain pending until the test repair is committed and pushed.
