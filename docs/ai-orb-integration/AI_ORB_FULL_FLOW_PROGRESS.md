# AI Orb Full-Flow Progress Ledger

## Current state

- Goal status: **ACTIVE**
- Product state: **IN PROGRESS**
- Device acceptance: **DEVICE_QA_PENDING**
- Development target: `pan277942135/Fish-Mask-Demo` `main`
- Baseline Main SHA for this work: `4aaee32836e3412218849448702ac63269b91789`
- Issue tracker: [GitHub Issue #1](https://github.com/pan277942135/Fish-Mask-Demo/issues/1)
- Runtime receipt chain and user-device visual acceptance are still required before final completion.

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
- `:app:testDebugUnitTest`: PASS; 71 tests, 0 failures, 0 errors, 0 skipped.
- `scripts/verify_p0_02_runtime_assets.py`: PASS; 180 runtime assets and 4 model assets verified.
- `git diff --check`: PASS.
- API 36 emulator, instrumentation, GPU, and automated visual tests were not run.

### Remaining evidence and next action

- Exact-HEAD GitHub Actions, signed Debug APK, artifact hash/signature, and artifact ID: pending this Main milestone run.
- Runtime Orb receipts from a real app session: pending device execution.
- R1 user visual acceptance: pending user device verification.
- Next implementation action: gate Orb energy on full current Orb readiness, record Orb output and photo-contact receipts, and prove continuous L1–L4 perimeter draws for R2.

## R2–R4

- R2 Orb energy and photo perimeter: **NOT COMPLETE**.
- R3 perimeter-to-fish branch and real contour drawing: **NOT COMPLETE**.
- R4 1000 ms contour stability, Chinese species reveal, Result handoff, and lifecycle regressions: **NOT COMPLETE**.
- Required final runtime receipt chain: **NOT VERIFIED**.
