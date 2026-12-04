# FishEnergyBranch Reuse Audit V1.0

**Baseline:** Fish-Mask-Demo Main `9a0638ad85c397bbf8eb94587b8d84e2f060a872` (F0.1 accepted Main).

## Evidence

- `app/src/main/java/com/yujian/fishmasklab/integration/orb/task/FishEnergyBranchGeometry.kt:116-160` requires a valid `PhotoFrameGeometry`, current photo generation and nonblank contour identity; rejects open/non-returned contours; builds a ContentScale.Fit transform from the current photo frame and mapper source dimensions; samples only perimeter fractions admitted by left/right activation progress.
- `FishEnergyBranchGeometry.kt:164-245,267-322` chooses candidate target points from the closed production Bezier, refines the selected point on the exact cubic, requires a source on the opposite active side when a preferred scene anchor exists, builds a cubic path and clamps control points into the photo frame. All four controls are checked finite and in-frame. `ImageCoordinateMapper` supplies the EXIF-corrected source dimensions; `PhotoDisplayTransform.forFit` recomputes the same top-left Fit scale/offset formula. It does not call a mapper UV-transform object directly, so runtime integration must keep the PhotoTextureRenderer Fit transform identical.
- `PerimeterArcLengthTable.kt:1-58` samples the shared live `PerimeterPathGeometry` at 220 points per side by default and is the geometry source used by both perimeter draws and branch source selection.
- `Tab2WaterWorldSceneRenderer.kt:2212-2329` gates on current `PerimeterActivationReceipt`, both sides >=0.999, a valid continuous-flow sequence for the full `OrbReceiptIdentity`, current photo upload and a current real contour input. The cache key includes photo generation, session, contour identity, photo frame, Orb center, original dimensions, context, task, layout revision and replay token. It passes `layout.orbTransform.orbCenterPx` as `preferredTargetPositionPx`.
- `FishEnergyBranchRenderer.kt:34-104,193-296` samples the cubic adaptively by flatness and maximum chord. It submits five triangle-strip layers and an arrival-spark line pass; the receipt is issued after the GL draw submissions and error check.
- `FishEnergyBranchGeometry.kt:40-106` records host/session/context/photo/task/layout/replay/contour identity, frame, source/target, progress, layer draw counts and anchor error. Arrival requires all six pass IDs, an actual arrival spark, progress >=0.999, closed real contour, finite positions, <=0.5 px numerical anchor error and GL error 0.
- Tests inspected: `app/src/test/java/com/yujian/fishmasklab/integration/FishEnergyBranchGeometryTest.kt` covers true cubic target anchoring, active-side restriction, fit mapping, invalid/open contours and Orb-preference behavior; `.../FishEnergyBranchReceiptTest.kt` rejects identity, anchor, frame and missing-layer failures; `.../FishEnergyBranchTessellationTest.kt` checks adaptive subdivision and caps. These are source-level test cases; they were not run in this resource-only task.

## Orb-center parameter trace

`preferredTargetPositionPx = layout.orbTransform.orbCenterPx` is not the branch endpoint and does not snap the target to the Orb. The endpoint is resolved on the actual closed contour Bezier via `closestPointOnCurves`. The Orb center influences target choice only as a tie-break after maximum clearance from active perimeter samples; it also influences source ranking by selecting the Orb-near point among valid angled sources. Thus it is a dynamic geometric preference, not a fixed target. The branch cache includes Orb center, so layout/Orb movement invalidates and recomputes the geometry.

## What production currently draws

| Pass | Current source behavior | Visual-contract gap |
|---|---|---|
| `outer_halo` | continuous wide translucent ribbon; half-width = 4.5% of min(photo width,height), opacity 0.84 | broad continuous halo can soften the fish/photo detail |
| `soft_body` | continuous body; half-width = 2.0% | continuous water band, not a discrete strand |
| `core_ribbon` | continuous core; half-width = 0.7% | uniform along existing path |
| `gold_filament` | one continuous gold ribbon; half-width = max(2 px, 0.5% photo scale); alpha is near-opaque in shader | not a discontinuous hairline and can dominate |
| `energy_head` | shader head envelope around current progress | exists, but no separate droplet head |
| `arrival_spark` | 8 rays emitted only at arrival | not an along-path droplet |

All passes share one cubic centerline. Blend is straight-alpha `SRC_ALPHA, ONE_MINUS_SRC_ALPHA`, depth test is disabled during this overlay, and prior GL state is restored. Draw receipts prove that the pass calls were submitted and numerically anchored; they do not prove pixel visibility or high-fidelity appearance. Current renderer is instantiated as one `FishEnergyBranchRenderer` and the scene holds one singular branch snapshot/receipt; it does not draw two independent branch paths concurrently.

## Timing and invocation

`Tab2WaterWorldSceneRenderer.kt:2341` advances branch progress over `FISH_BRANCH_TRAVEL_SECONDS = 0.72`. It is one forward reveal interval. There is no separate 350–450 ms expansion and 690–950 ms local retract stage in this code. The branch remains at full progress while the current identity is active; no local-retract animation is implemented.

Invocation is one live Main path: `Tab2WaterWorldCanvas` → `Tab2WaterWorldSceneRenderer` → `drawFishEnergyBranch()` → `FishEnergyBranchGeometry.create()` → the same renderer's `FishEnergyBranchRenderer.draw()`. Start waits for full perimeter coverage and the valid continuous-flow receipt, then current photo/real contour. The source point is any qualifying sample on an already active side of the current arc table, selected by geometry; it is not guaranteed to be the instantaneous propagation frontier. Since the production gate waits for both sides at 0.999 and a complete-flow receipt, this is an active perimeter source after the loop is covered.

## Actual call/receipt chain

Current durable breadcrumb names are `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` → `PERIMETER_FLOW_DRAW_RECEIPT` / `PERIMETER_CONTINUOUS_FLOW_RECEIPT` → `FISH_BRANCH_GATE(status=BRANCH_STARTING_FROM_ACTIVE_PERIMETER)` → `FISH_BRANCH_ARRIVAL_DRAW_RECEIPT` → ViewModel `FISH_BRANCH_ARRIVAL_ACCEPTED`. The normalized `PATH_TO_FISH` event name is not emitted by Main. `FISH_BRANCH_PROGRESS` is represented by current per-frame snapshot/receipt state, not a separate durable named event. This audit does not manufacture those events.
