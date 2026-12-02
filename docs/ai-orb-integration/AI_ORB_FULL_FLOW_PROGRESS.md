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
- `:app:testDebugUnitTest`: PASS locally; 71 tests, 0 failures, 0 errors, 0 skipped at the R1 implementation checkpoint.
- `scripts/verify_p0_02_runtime_assets.py`: PASS; 180 runtime assets and 4 model assets verified.
- `git diff --check`: PASS.
- API 36 emulator, instrumentation, GPU, and automated visual tests were not run.

### Exact-HEAD Actions result

- Exact-HEAD run for `a109aa3fd385937fdc041332aab06532eb2ca2c6`: [run 46810263941](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/46810263941).
- Compile, asset verification, APK build, APK signature/resource/model SHA256 checks, and artifact uploads passed.
- Complete suite: 70/71; `NativeLifecycleTest.switching photos mid-flight releases work bitmap and leaves display bitmap to Compose GC` reported `expected EMPTY but was PLAYING` after cancellation. JUnit artifact: `fish-mask-p0-02-r1-junit-a109aa3fd385937fdc041332aab06532eb2ca2c6`; Debug APK artifact ID: `15570477348`.
- Root cause: a queued old pipeline event could pass a pre-update identity check, then overwrite the reset state in a later atomic update. The R2 checkpoint includes an identity recheck inside that update and invalidates the active task on reset; bitmap ownership/release behavior is unchanged.

### Remaining R1 evidence

- Runtime Orb receipts from a real app session and user visual acceptance: pending device execution.
- R1 remains a software checkpoint only until the lifecycle repair passes exact-HEAD Actions and a user device session records the actual Orb receipts.

## R2 — Orb energy output, photo contact, and continuous perimeter flow

- Gated the Task Energy timeline on a current full Orb receipt (base, 3D volume draw, and same-frame composite).
- Added actual energy GPU draw receipt, photo-boundary contact receipt with a one-pixel endpoint tolerance, and L1–L4 draw receipts tied to the current host/context/photo/task/layout/replay identity.
- Added a 24-frame / 250 ms continuous-flow receipt that requires advancing frame and flow clocks, all L1–L3 ribbon draws, L4 particles and contact highlights, V2 material textures, and refraction.
- Added `ai_orb_energy_flow.json` to the existing diagnostic ZIP and a short-gap geometry regression test.
- Added a regression repair for stale pipeline events reapplying `PLAYING` after cancellation.
- Local compile/test/assets checks: 75 tests, 0 failures/errors/skips; exact-HEAD Actions and signed Debug APK for this checkpoint: pending push.
- R2 runtime receipts and user visual acceptance: pending device execution.

## R3–R4

- R3 perimeter-to-fish branch and real contour drawing: **NOT COMPLETE**.
- R4 1000 ms contour stability, Chinese species reveal, Result handoff, and lifecycle regressions: **NOT COMPLETE**.
- Required final runtime receipt chain: **NOT VERIFIED**.
- Next implementation action: bind branch arrival receipts to the active GLES host, persist the branch-to-contour milestone, and audit the atomic stability/reveal gates for stale identity races.
