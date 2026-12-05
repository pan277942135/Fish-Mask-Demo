# F2 V1.1 Final Report — Active Repair Checkpoint

**Status:** `F2_V11_PARTIAL_WITH_APK_DELIVERED` (checkpoint only; high-fidelity visual work continues).

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045`

**Latest exact-hosted product SHA:** `b75441ba15051325145984a581384c345cba0f78`

**Branch:** `main`

**Latest hosted run:** [47537001748](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47537001748)

The latest run produced a valid exact-source ARM64 APK and passed Basic/JVM, the four-photo real model/classifier, and production R1–R4 API36 checks. It did **not** pass the Inspector visual ablation. The Inspector baseline and B02/P01 round trips succeeded, but the Wireframe target remained invisible after 24 root-coordinate swipes. Runtime geometry exposed the root cause: `boundsInRoot` for the fully clipped target was `Rect.Zero`, so direction selection incorrectly treated a below-viewport control as above the viewport. The new local repair uses `positionInRoot + size` for the un-clipped target location and compiles; its hosted retry is pending. The production perimeter also fails the F2 high-fidelity gate: native evidence shows only 8.47% of sampled edge points at luma delta 10 and a mean local luma delta of 4.10. No GPU ablation completed.

The exact `bb53d82` ARM64 APK is 100,002,568 bytes, signed and packaged with only `arm64-v8a`; its hosted manifest records SHA256 `7c447b843b9c4b85f6a3638401cd68795c8008aab76d61eb0bfd994344e33ac3`. This is an intermediate checkpoint APK and must be rebuilt from the repaired exact Main before final delivery.

## Stage status

| Stage | Implementation / evidence | State |
|---|---|---|
| F2.0 source audit and reference ROI | Source root causes, ten measured ROIs and atlas exist; reference materials cannot reveal unique alpha/IOR values. | PASS for audit; visual calibration ongoing |
| F2.1 independent geometry | B02–B10 compile into distinct production mesh ranges and nine unique fingerprints. Current underlying curves still render mostly as a regular photo frame. | PARTIAL; derived high-fidelity geometry and ablations required |
| F2.2 layered optics | GLES shader and F2 material contracts are loaded and rendered. Current measured contrast is weak; distinct flow/normal/LUT/refraction and corner pixel contributions have not been established by ablation. | PARTIAL |
| F2.3 nonlinear motion | Existing production controller consumes the F2 event profile and live pixels change across frames. | PARTIAL; event intervals and speedup measurements required |
| F2.4 Inspector | Inspector shares the production host and renderer. Exact `e91d59e` baseline capture plus B02/P01 toggles pass; Wireframe scroll failed due `Rect.Zero` clipped bounds. The `positionInRoot + size` repair compiles locally. | PARTIAL; exact-host retry and all framebuffer ablations pending |
| F2.5 production regression | Exact Main `e91d59e` Basic/JVM/ARM64, four-photo API36 classifier, and real production R1–R4 flow pass. The native visual job fails in the Inspector scroll helper before ablations. | PARTIAL; production regression passes, Inspector and visual closure remain incomplete |
| F2.6 ARM64 delivery | Exact Main `e91d59e` APK is signed, arm64-only, and manifest/source identity verified. | PARTIAL; rebuild after active F2 repairs and complete final artifact delivery |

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

## Latest execution update — 2026-12-05, clipped Inspector target bounds and e91 native evidence

Exact-head Actions run `47530462353` tested Main `e91d59e`. Basic/JVM/APK, four-photo API36 classifier, and API36 production full-flow jobs passed. The classifier detected and classified all four real photos with the locked TFLite SHA. The production flow exported a verified 34-file diagnostic ZIP (SHA256 `5bf36915a0d3d87c78f15011bf533c07446f2d99f0e5e6ea938962112f46dc8c`), reached the real `黑鱼` result and committed Result Actions, and passed three photo sessions, replay identity, and cancellation cleanup.

The native visual job failed after 117.7 seconds in the Inspector test. The failure report records root `1080×2400`, panel viewport `Rect(240,26,1054,2374)`, and `Wireframe` clipped bounds `Rect.Zero`; no framebuffer ablations ran. The same API36 run's KF02 metrics are coverage `0.9068`, longest unlit arc `0.0457`, mean local luma delta `4.1043`, and `8.47%` at luma delta 10. The independent B02–B10 IDs and nine distinct fingerprints are present, but the production image remains visually weak; legacy border coverage is diagnostic only. The exact `e91d59e` checkpoint APK is signed ARM64-only, 100,002,568 bytes, SHA256 `5c13832ac7ccea9cf8f471d80eee5ef823b6e02464aa5be1a52fd5d08d1a6c88`.

The current local fix keeps full-screen root-coordinate gestures, reads the target's `positionInRoot` and `size` when clipping zeros `boundsInRoot`, and retains an explicit header/footer fallback only when the target has no layout size. Local AndroidTest compilation, F2 runtime-contract verification, JSON parsing and `git diff --check` pass. The exact-host retry is pending. The visual Inspector changes are test-only; production selection, inference, GLES rendering, materials and layout were not changed. `F2-G09`, `F2-G10`, `F2-G11`, and final `F2-G14` remain incomplete; `F2-G15` remains `USER_DEVICE_QA_PENDING`.


## Main `a707a5f` hosted checkpoint and current implementation revision

The hosted real-model classifier and full R1–R4 flow passed on a707. The visual Inspector UI test failed at a stale B02 initial-state assertion. The captured photo perimeter remains a thin pale-cyan frame and still fails F2 high fidelity. The current implementation revision contains F2.1-reference-derived B02–B10 SVGs, coordinate correspondence, bounded B05/B06 accents, source-to-GPU mapping checks, Inspector state/assertion repair and MediaStore artifact export. It also records controller-generated motion milestones on the existing scene clock. The 124-test JVM/Robolectric suite, geometry regression and AndroidTest Kotlin compilation pass locally. These current derivatives and milestone records have not yet run on API36; no new visual or motion-timing pass is claimed.

Next action: run the existing exact-head KVM/API36 workflow, inspect the new production frame, Inspector screenshots and motion milestones, then repair each confirmed visual or runtime defect.


## Latest exact-head checkpoint — Main 5a0e011, run 47533788302

The exact Main run passed Basic/JVM/ARM64 packaging, four-photo real-model classification, and the production same-session R1–R4 flow. Production and native visual jobs each exported an independently verified 34-file diagnostics ZIP. The production result was snakehead / 黑鱼; the same runtime identity carried Orb readiness/contact, 85 perimeter-flow frames, real contour branch, accepted contour stability, and Result Handoff. The exact-head APK is signed arm64-v8a only, 100,002,568 bytes (artifact 15939305089, SHA256 74a758633d33c491cbfdf91ce4b27c04899d51b5b010fc115bb603273c499b32).

The native visual job still fails in Inspector before GPU ablations: Wireframe remained unselected at visible bounds (266,42)-(450,126)px. The KF02 contact sheet remains a faint narrow perimeter (mean local luma delta 4.1043; 8.47% at delta 10). The generic screenshot analyzer PASS is limited to its layout/background/motion checks and is not F2 high-fidelity acceptance. The local direct-semantics-action, safe-area, screenshot-on-failure test repair passes AndroidTest Kotlin compilation but awaits exact-host validation. F2-G09/G11/G14 remain incomplete, and no overall PASS is claimed.

## Latest exact-head checkpoint — Main b75441b, run 47537001748

The exact-head run passed Basic/JVM/ARM64 packaging, four-photo model classification, and production R1-R4. Its production receipt chain reached snakehead / 黑鱼, accepted 1.417s contour stability, recorded 82 perimeter-flow frames and committed Result Handoff. The 34-entry production diagnostics ZIP is verified. The signed ARM64-only checkpoint APK is 100,002,568 bytes (artifact 15940231383, SHA256 45c8115d3df84c07668d9ace9052df3ac6af3c629f036da1545d53855f9605ae).

The native visual job fails in Inspector setup before framebuffer ablations. B02 toggles successfully; scrolling to P01 stopped at y=2310-2374px, short of the safe area. Wireframe was not reached. The luma metrics and contact sheet still show a faint outline, so F2 high fidelity remains FAIL. The new local slow-drag helper compiles and saves a screenshot on future scroll failure; it needs an exact-head KVM retry. F2-G09/G11/G14 remain incomplete. No overall PASS is claimed.
