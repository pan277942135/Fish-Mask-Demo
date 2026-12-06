# F2 Motion Timeline Report

**Profile source:** `F2_MOTION_CURVE_CONTRACT.json` (calibration target, not measured hardware timing). The existing single scene clock and `TaskEnergyController` remain the only production timeline.

| Event interval | Contract target | Measured production interval | Current evidence |
|---|---:|---|---|
| Orb release → photo contact | 350 ms (engineering target; 450 ms upper bound) | 400 ms scene-clock | Exact API36 e91 milestone run; one sample |
| Contact → left/right split | 80 ms (50–100 ms tuning interval) | 100 ms scene-clock | Exact API36 e91 milestone run; one sample |
| Split → bottom corner passed | 130 ms (100–160 ms tuning interval) | 100 ms left / 199 ms right | Exact API36 e91 milestone run; right side exceeds the upper tuning interval |
| Bottom corner → top corner (side ascent) | 420 ms (350–500 ms tuning interval) | 499 ms left / 400 ms right | Exact API36 e91 milestone run; one sample |
| Top corner → completed top join | 170 ms (100–180 ms tuning interval) | 100 ms scene-clock | Exact API36 e91 milestone run; one sample |
| Contact → perimeter loop entry | 800–1200 ms | 899 ms scene-clock | Exact API36 e91 milestone run; not a substitute for the separate 24-frame ready receipt |
| Fish branch expansion/retraction | 400/820 ms (retraction tuning interval 690–950 ms) | ≈492 ms scene-clock expansion / 900 ms retraction | Exact API36 e91 runtime trace; one sample, retraction actual duration reported by renderer |
| Contour stability minimum | 1000 ms | 1099.999956 ms, 9 frames | Exact API36 e91 full-flow receipt |

Right-side phase offset is 45 ms. Local stretch is shader-front gated with amplitude 0.28, normalized radius 0.035, and normal displacement 0.0022 photo-width. These are calibrated defaults; no device timing or visual result is inferred from them.

`LOCAL_STRETCH_ACTIVATED`, `CORNER_LOOP_ACTIVATED`, and `TOP_JOIN_RENDERED` breadcrumbs record render submission and event identity. They do not prove visible pixel contribution. Inspector preview time is `DEBUG_INSPECTION` and cannot satisfy a production receipt gate.

## Latest hosted timing evidence — Main `a707a5f`

Actions run `47508853297` exact-head runtime artifact `15928976223` contains a real production session (`sess_1_1_2`) with the same API36 emulator identity across the receipt chain. The `ORB_ENERGY_OUTPUT_RECEIPT` was drawn at monotonic `250510671397ns`; the first `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` was drawn at `251925499444ns`, a 1414.8ms receipt-to-receipt gap. The Orb receipt is not the `ORB_RELEASE` start event, so that difference is not labeled as the contract's release-to-contact duration.

The perimeter sequence recorded 24 valid frames in `3660762795ns` and 80 frames across `17312811318ns`; the sequence's logical `flowTimeSec` went from `1.2` to `9.1`. The 24-frame gate therefore passed, but its observed wall-clock span exceeded the 250ms minimum because the hosted GLES renderer was Mesa llvmpipe. Top-join draw submission was observed at monotonic `253130870693ns` with join intensity `0.01936`; this is a submitted draw, not a completed top-join receipt. Branch launch waited for the real perimeter sequence and contour readiness.

These values expose an instrumentation/render-cadence limitation and do not establish handset timing. The exact Main `a707` runtime did not emit a stable `ORB_RELEASE_START` timestamp or an accepted `PERIMETER_READY` timestamp suitable for measuring each F2 timing target. Keep F2-G07 PARTIAL until current-revision event timestamps and supported-device cadence are captured; do not infer the 350ms contact target from the motion profile value.

## Current source instrumentation

The renderer emits one durable `TASK_ENERGY_MILESTONE` breadcrumb for each real `TaskEnergyController` event after the full Orb readiness gate. Each event carries the existing `WaterWorldMotionRuntime` scene time, controller elapsed milliseconds, release/left/right progress, stage, session identity, and a diagnostic event alias. The controller remains the single source of event causality; the logging layer does not advance time or alter progress. Exact Main `e91d59e` API36 confirmation is recorded below.

## Exact-head API36 timing — Main `e91d59e`

Run `47530462353` diagnostics from session `sess_1_1_2` contain real `TASK_ENERGY_MILESTONE` events on the existing `WaterWorldMotionRuntime` clock with `quintic_smootherstep`; release starts at scene time `0.2s`, contact at `0.6s`, split at `0.7s`, left/right bottom corners at `0.8/0.9s`, left/right side ascent at `0.9/1.0s`, top corners at `1.3s`, join completion at `1.4s`, and perimeter loop entry at `1.5s`. The contract-elapsed values provide intervals above. Real full-flow receipts independently record 93 perimeter frames over 12.244s wall time on Mesa llvmpipe, fish-branch retraction `900ms`, and contour stability `1.099999956s` over 9 frames.

This is one hosted software-GLES sample, with 100ms scene-clock milestone granularity and much slower wall-clock rendering. It confirms that the instrumentation now measures event timing, but it does not establish handset cadence or repeatability. The right bottom-corner interval is 199ms against a 100–160ms tuning interval; branch expansion is approximately 492ms against a 400ms center target. Keep F2-G07 PARTIAL until those intervals are reviewed/tuned and repeated evidence is captured. HUAWEI CMS-AL20 timing/visual QA remains user-owned.


## Exact-head API36 timing — Main 5a0e011

Run [47533788302](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47533788302) production diagnostic ZIP from session sess_1_1_2 records all 11 TASK_ENERGY_MILESTONE events on the one WaterWorldMotionRuntime clock with quintic_smootherstep: release at 0.2s (elapsed 0ms), contact at 0.6s (400ms), split at 0.7s (500ms), bottom corners at 0.8/0.9s (600/699ms), sides at 0.9/1.0s (699/799ms), top corners at 1.3s (1099ms), join at 1.4s (1199ms), and loop entry at 1.5s (1299ms). Intervals are release-to-contact 400ms, contact-to-split 100ms, split-to-left/right bottom corner 100/199ms, bottom-to-top 499/400ms, top-to-join 100ms, and contact-to-loop 899ms. The right bottom-corner interval still exceeds its 100–160ms tuning range.

The production receipt chain recorded 85 perimeter frames, 14.4s wall time on Mesa llvmpipe, a real contour-anchored branch, accepted contour stability for 1.367s across 8 frames, and committed Result Handoff. The separate native-resolution visual job reported 51 perimeter frames and its own accepted 2.85s stability interval. These are one-run hosted software-GLES samples, not handset timing or repeatability. Keep F2-G07 PARTIAL; the F2 material/geometry ablations remain blocked by Inspector interaction and CMS-AL20 visual acceptance remains user-owned.

## Exact-head API36 timing — Main b75441b

Run [47537001748](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47537001748) diagnostics from session sess_1_1_2 record real TaskEnergyController milestones on WaterWorldMotionRuntime with quintic_smootherstep. Release 0.2s/0ms, contact 0.6s/400ms, split 0.7s/500ms, bottom corners 0.8/0.9s, sides 0.9/1.0s, top corners 1.289s/1088ms, top join 1.389s/1188ms, and loop entry 1.489s/1288ms. Derived intervals are 400ms release-to-contact, 100ms contact-to-split, 100/199ms split-to-left/right bottom corners, 488/389ms bottom-to-top, 100ms top-to-join, and 889ms contact-to-loop. The right bottom-corner interval remains above the 100-160ms tuning interval.

The same production runtime receipt records 82 perimeter frames over 10.80s wall time on Mesa llvmpipe, same-identity contour stability 1.417s/8 frames, real contour-derived branch, and committed Result Handoff. This is one hosted sample; no handset cadence or repeatability claim. F2-G07 remains PARTIAL.

## Independent spatial path motion — local v1.10 candidate

`F2_MOTION_CURVE_CONTRACT` v1.2 now defines distinct ambient wave frequency and displacement profiles for the nine production motion profile IDs. In the F2 vertex shader, spatial deformation follows the independent SVG normalized arc (`vCurveU`) and stable asset phase; logical perimeter `s` still governs event reveal and activation. This separates path-local shape motion from the shared business propagation coordinate. Contract values are calibration targets, not measured reference or device values. The candidate passes local JVM/Robolectric, AndroidTest Kotlin compile and contract checks; API36 exact-head visual validation is pending.

## Exact Main `ed6b7e1` API36 event timing checkpoint — Actions `47663114698`

The native-resolution production capture records the perimeter sequence from frame 14 through frame 38 over 25 frames. Its receipt reports 12.955 seconds of wall time while logical material time advances from 1.2 to 3.6 seconds on Mesa llvmpipe. The same session reaches photo contact, both real propagation fronts, a contour-anchored branch, contour stability, species reveal and Result Handoff. The separate production runtime run verifies three real photo sessions, replay identity, replacement and cancellation cleanup. This is hosted software-GLES evidence; its cadence is not a handset timing result.

The visual frame still reads as a regular outline after completion. Contract v1.5 lowers only B02-B04's post-propagation minimum visibility from 0.30 to 0.06 to expose the authored moving energy gaps. Its exact-head API36 timing and visual response are pending.
