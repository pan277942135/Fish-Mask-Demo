# F2 V1.1 Final Report — Active Repair Checkpoint

**Status:** `F2_V11_PARTIAL_WITH_APK_DELIVERED` (checkpoint only; high-fidelity visual work continues).

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045`

**Latest exact-hosted product SHA:** `7e8571e72a6bc9b16016c65dba793bcd621779ea`

**Branch:** `main`

**Latest hosted run:** [47504895700](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47504895700)

The run produced a valid exact-source ARM64 APK and passed real model/classifier and production R1–R4 API36 checks. It did **not** pass the high-fidelity visual objective. The completed KF02 has 100% perimeter support, but remains a thin pale-cyan rounded frame; independent mesh receipts do not prove reference-like pixel contributions. The Inspector UI case timed out because its Compose test clock did not advance. A local test-clock repair compiles, but still requires exact-host verification.

## Stage status

| Stage | Implementation / evidence | State |
|---|---|---|
| F2.0 source audit and reference ROI | Source root causes, ten measured ROIs and atlas exist; reference materials cannot reveal unique alpha/IOR values. | PASS for audit; visual calibration ongoing |
| F2.1 independent geometry | B02–B10 compile into distinct production mesh ranges and nine unique fingerprints. Current underlying curves still render mostly as a regular photo frame. | PARTIAL; derived high-fidelity geometry and ablations required |
| F2.2 layered optics | GLES shader and F2 material contracts are loaded and rendered. Current measured contrast is weak; distinct flow/normal/LUT/refraction and corner pixel contributions have not been established by ablation. | PARTIAL |
| F2.3 nonlinear motion | Existing production controller consumes the F2 event profile and live pixels change across frames. | PARTIAL; event intervals and speedup measurements required |
| F2.4 Inspector | Inspector shares the production host and renderer. Local test clock fix and screenshot collection compile. | PARTIAL; exact-host UI validation pending |
| F2.5 production regression | Exact Main API36 real-model classifier and R1–R4 full flow pass; basic hosted suite reports 123 tests passing. | PASS for those regressions; Inspector retry pending |
| F2.6 ARM64 delivery | Exact Main 7e APK passed ABI, model, native, signature and source identity checks. | PASS for checkpoint SHA; final APK must be rebuilt after active repairs |

## Exact API36 visual evidence

- Emulator: API36 `sdk_gphone64_x86_64`, 1080×2400, density 420.
- All B02–B10 IDs and nine distinct geometry fingerprints were submitted in the production perimeter draw.
- KF02 support probe: coverage `1.0`, longest unlit arc `0.0`; mean local luma delta `8.7020`; only `29.02%` of samples reached delta 10.
- Manual inspection: thin pale-cyan rounded frame, without the references' broad separated streams, visible corner loops, jade/gold strands and localized glints. High fidelity is **not** achieved.
- Full production R1–R4 flow reached Result Handoff with real snakehead inference `黑鱼`; three photo sessions, replay/cancel cleanup and diagnostics export also passed.
- Memory artifact recorded 31 samples, PSS peak `1,213,672 KB` and native-heap peak `1,747,896 KB`. GPU memory is not captured; no GPU timing or allocation metric is claimed.

## Current implementation actions

1. Verify the Compose test-clock repair on hosted API36 and capture real Inspector baseline/tuned frames.
2. Preserve original F0/F0.2 SVGs; create versioned derived B02–B10 geometry where the measured reference requires more independent curves and corner loops.
3. Stop B15 frame coverage from erasing legal B07–B10 loop support; use event-local support and preserve zero B15 coverage for perimeter body.
4. Run per-asset and per-material framebuffer ablations, then calibrate default width/alpha against the actual screenshots rather than source-only assumptions.
5. Repeat API36 model/full-flow/visual checks, rebuild and publish the final exact-Main ARM64 APK and Evidence ZIP.

`F2-G11` remains `FAIL` until the measured reference gap is repaired. `F2-G15` is `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16. No overall PASS is claimed. The per-gate evidence and pending work are tracked in `F2_GATE_RESULTS.json` and GitHub Issue #2.
