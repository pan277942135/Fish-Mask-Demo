# F2 Motion Timeline Report

**Profile source:** `F2_MOTION_CURVE_CONTRACT.json` (calibration target, not measured hardware timing). The existing single scene clock and `TaskEnergyController` remain the only production timeline.

| Event interval | Contract target | Measured production interval | Current evidence |
|---|---:|---|---|
| Orb release → photo contact | 350 ms | NOT_MEASURED | Existing contact receipt retained; API36 F2 run pending |
| Contact → left/right split | 80 ms | NOT_MEASURED | Controller unit coverage; runtime timeline pending |
| Bottom corner travel | 130 ms | NOT_MEASURED | Independent corner mesh gates in source; runtime pending |
| Side ascent | 420 ms | NOT_MEASURED | Existing logical arc + F2 profile; runtime pending |
| Top join | 170 ms | NOT_MEASURED | B02 and join-glint event breadcrumbs added; runtime pending |
| Perimeter entry | 1200 ms | NOT_MEASURED | Target profile only |
| Mask branch expansion/retraction | 400/820 ms | NOT_MEASURED | F1 production semantics preserved; F2 hosted regression pending |
| Contour stability minimum | 1000 ms | Existing F1 contract | F2 exact-head hosted regression pending |

Right-side phase offset is 45 ms. Local stretch is shader-front gated with amplitude 0.28, normalized radius 0.035, and normal displacement 0.0022 photo-width. These are calibrated defaults; no device timing or visual result is inferred from them.

`LOCAL_STRETCH_ACTIVATED`, `CORNER_LOOP_ACTIVATED`, and `TOP_JOIN_RENDERED` breadcrumbs record render submission and event identity. They do not prove visible pixel contribution. Inspector preview time is `DEBUG_INSPECTION` and cannot satisfy a production receipt gate.

## Latest hosted timing evidence — Main `a707a5f`

Actions run `47508853297` exact-head runtime artifact `15928976223` contains a real production session (`sess_1_1_2`) with the same API36 emulator identity across the receipt chain. The `ORB_ENERGY_OUTPUT_RECEIPT` was drawn at monotonic `250510671397ns`; the first `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` was drawn at `251925499444ns`, a 1414.8ms receipt-to-receipt gap. The Orb receipt is not the `ORB_RELEASE` start event, so that difference is not labeled as the contract's release-to-contact duration.

The perimeter sequence recorded 24 valid frames in `3660762795ns` and 80 frames across `17312811318ns`; the sequence's logical `flowTimeSec` went from `1.2` to `9.1`. The 24-frame gate therefore passed, but its observed wall-clock span exceeded the 250ms minimum because the hosted GLES renderer was Mesa llvmpipe. Top-join draw submission was observed at monotonic `253130870693ns` with join intensity `0.01936`; this is a submitted draw, not a completed top-join receipt. Branch launch waited for the real perimeter sequence and contour readiness.

These values expose an instrumentation/render-cadence limitation and do not establish handset timing. The exact Main `a707` runtime did not emit a stable `ORB_RELEASE_START` timestamp or an accepted `PERIMETER_READY` timestamp suitable for measuring each F2 timing target. Keep F2-G07 PARTIAL until current-revision event timestamps and supported-device cadence are captured; do not infer the 350ms contact target from the motion profile value.

## Current source instrumentation

The renderer now emits one durable `TASK_ENERGY_MILESTONE` breadcrumb for each real `TaskEnergyController` event after the full Orb readiness gate. Each event carries the existing `WaterWorldMotionRuntime` scene time, controller elapsed milliseconds, release/left/right progress, stage, session identity, and a diagnostic event alias. The controller remains the single source of event causality; the logging layer does not advance time or alter progress. Local unit tests and AndroidTest Kotlin compilation pass. Exact-head API36 confirmation of the new milestone records is pending.
