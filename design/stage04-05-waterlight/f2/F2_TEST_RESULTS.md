# F2 Test Results

## Local validation at pre-commit checkpoint

- `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleDebug -Pf2Arm64Only=true`: BUILD SUCCESSFUL; 119 tests, 0 failures, 0 errors, 0 skipped. This includes the Inspector profile validation/import, capture sidecar, mesh/material statistics, and F2 runtime breadcrumbs.
- `python3 -m unittest scripts.test_verify_api36_visual_evidence scripts.test_verify_api36_session_regression`: 7 tests passed.
- `scripts/verify_p0_02_runtime_assets.py`: 180 runtime assets and 4 locked model groups passed.
- `scripts/verify_f2_runtime_contracts.py`: PASS; F2 contract copies, B02–B10 SVG path identities and production source call sites agree.
- Local APK structural verifier: ZIP/signature/ARM64-only/native dependencies/models/contracts/geometry/Inspector checks passed; 100,427,752 bytes, 6 ARM64 libraries, 18 model files, B02–B10. The local APK is a pre-commit diagnostic, not an Exact-HEAD deliverable.

## Not run in Cloud

API36 emulator, production GLES runtime, framebuffer ablation and reference-to-render visual comparison have not run in Cloud. Hosted Actions is the allowed API36 gate.
