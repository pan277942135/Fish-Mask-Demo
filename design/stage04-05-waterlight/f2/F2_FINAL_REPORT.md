# F2 V1.1 Final Report — Active Repair Checkpoint

**Status:** `F2_V11_PARTIAL_WITH_APK_DELIVERED` (checkpoint only; high-fidelity visual work continues).

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045`

**Latest exact-hosted product SHA:** `bb53d82b66908f1bde11dd80af097877d05e0bf2`

**Branch:** `main`

**Latest hosted run:** [47527735187](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47527735187)

The latest run produced a valid exact-source ARM64 APK and passed the four-photo real model/classifier and production R1–R4 API36 checks. It did **not** pass the Inspector visual ablation. The native screenshot captured the Inspector baseline, B02 and P01 round trips passed, then Wireframe remained offscreen after 24 swipes on the tagged scrollable Column. The new retry moves gesture coordinates to the full-screen RecognitionScene root; AndroidTest compilation passes locally, but exact-host verification is pending. The F2 high-fidelity visual objective also remains unpassed: the latest reviewed production image is still a thin pale-cyan rounded frame, and no framebuffer material ablation completed.

The exact `bb53d82` ARM64 APK is 100,002,568 bytes, signed and packaged with only `arm64-v8a`; its hosted manifest records SHA256 `7c447b843b9c4b85f6a3638401cd68795c8008aab76d61eb0bfd994344e33ac3`. This is an intermediate checkpoint APK and must be rebuilt from the repaired exact Main before final delivery.

## Stage status

| Stage | Implementation / evidence | State |
|---|---|---|
| F2.0 source audit and reference ROI | Source root causes, ten measured ROIs and atlas exist; reference materials cannot reveal unique alpha/IOR values. | PASS for audit; visual calibration ongoing |
| F2.1 independent geometry | B02–B10 compile into distinct production mesh ranges and nine unique fingerprints. Current underlying curves still render mostly as a regular photo frame. | PARTIAL; derived high-fidelity geometry and ablations required |
| F2.2 layered optics | GLES shader and F2 material contracts are loaded and rendered. Current measured contrast is weak; distinct flow/normal/LUT/refraction and corner pixel contributions have not been established by ablation. | PARTIAL |
| F2.3 nonlinear motion | Existing production controller consumes the F2 event profile and live pixels change across frames. | PARTIAL; event intervals and speedup measurements required |
| F2.4 Inspector | Inspector shares the production host and renderer. Hosted baseline capture plus B02/P01 round trips pass; Wireframe scrolling failed on `bb53d82`. Root-coordinate scroll repair compiles locally. | PARTIAL; exact-host retry and framebuffer ablations pending |
| F2.5 production regression | Exact Main `bb53d82` API36 real-model classifier and R1–R4 full flow pass; hosted Basic/APK job passes. | PASS for those regressions; native visual job fails in the Inspector scroll helper |
| F2.6 ARM64 delivery | Exact Main `bb53d82` APK is signed, arm64-only, and manifest/source identity verified. | PARTIAL; final APK must be rebuilt after active repairs |

## Exact API36 visual evidence

- Emulator: API36 `sdk_gphone64_x86_64`, 1080×2400, density 420.
- All B02–B10 IDs and nine distinct geometry fingerprints were submitted in the production perimeter draw.
- KF02 support probe: coverage `1.0`, longest unlit arc `0.0`; mean local luma delta `8.7020`; only `29.02%` of samples reached delta 10.
- Manual inspection: thin pale-cyan rounded frame, without the references' broad separated streams, visible corner loops, jade/gold strands and localized glints. High fidelity is **not** achieved.
- Full production R1–R4 flow reached Result Handoff with real snakehead inference `黑鱼`; three photo sessions, replay/cancel cleanup and diagnostics export also passed.
- Memory artifact recorded 31 samples, PSS peak `1,213,672 KB` and native-heap peak `1,747,896 KB`. GPU memory is not captured; no GPU timing or allocation metric is claimed.

## Current implementation actions

1. Verify the root-coordinate Inspector scroll repair on hosted API36, complete all framebuffer ablations, and capture real baseline/tuned frames.
2. Preserve original F0/F0.2 SVGs; create versioned derived B02–B10 geometry where the measured reference requires more independent curves and corner loops.
3. Stop B15 frame coverage from erasing legal B07–B10 loop support; use event-local support and preserve zero B15 coverage for perimeter body.
4. Run per-asset and per-material framebuffer ablations, then calibrate default width/alpha against the actual screenshots rather than source-only assumptions.
5. Repeat API36 model/full-flow/visual checks, rebuild and publish the final exact-Main ARM64 APK and Evidence ZIP.

`F2-G11` remains `FAIL` until the measured reference gap is repaired. `F2-G15` is `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16. No overall PASS is claimed. The per-gate evidence and pending work are tracked in `F2_GATE_RESULTS.json` and GitHub Issue #2.

## Latest execution update — 2026-12-05, Inspector viewport gesture repair

Exact-head Actions run `47527735187` tested Main `bb53d82`. Basic CI/APK, four-photo API36 classifier, and API36 production full-flow jobs passed. The native visual job saved the 1080×2400 Inspector baseline and passed B02/P01 state round trips, but failed at Wireframe because 24 swipes against the tagged scrollable Column did not bring the control into view; no framebuffer ablations ran. The run's exact-source APK is signed ARM64-only, 100,002,568 bytes, SHA256 `7c447b843b9c4b85f6a3638401cd68795c8008aab76d61eb0bfd994344e33ac3`.

The current local repair sends the drag through `recognition_scene_root`, computes touch coordinates from the visible Inspector/root intersection, advances the paused Compose clock for the scroll settling interval, and records root/viewport/target bounds if it still fails. `:app:compileDebugAndroidTestKotlin`, fix-history JSON parsing and `git diff --check` pass locally. The exact-host retry is pending. The Inspector screen is test evidence only; production selection, inference, GLES, materials and layout were not changed. `F2-G09`, `F2-G10`, `F2-G11`, and final `F2-G14` remain incomplete; `F2-G15` remains `USER_DEVICE_QA_PENDING`.


## Main `a707a5f` hosted checkpoint and current implementation revision

The hosted real-model classifier and full R1–R4 flow passed on a707. The visual Inspector UI test failed at a stale B02 initial-state assertion. The captured photo perimeter remains a thin pale-cyan frame and still fails F2 high fidelity. The current implementation revision contains F2.1-reference-derived B02–B10 SVGs, coordinate correspondence, bounded B05/B06 accents, source-to-GPU mapping checks, Inspector state/assertion repair and MediaStore artifact export. It also records controller-generated motion milestones on the existing scene clock. The 124-test JVM/Robolectric suite, geometry regression and AndroidTest Kotlin compilation pass locally. These current derivatives and milestone records have not yet run on API36; no new visual or motion-timing pass is claimed.

Next action: run the existing exact-head KVM/API36 workflow, inspect the new production frame, Inspector screenshots and motion milestones, then repair each confirmed visual or runtime defect.
