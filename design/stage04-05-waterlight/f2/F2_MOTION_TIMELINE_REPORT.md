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
