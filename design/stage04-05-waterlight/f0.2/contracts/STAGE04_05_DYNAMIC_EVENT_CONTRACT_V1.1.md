# Stage04–05 Dynamic Event Contract V1.1

## Canonical product flow

`ORB_RELEASE → PHOTO_CONTACT → PERIMETER_START → PERIMETER_READY → PATH_TO_FISH → FISH_ENERGY_ARRIVED`

These are normalized contract events. Main has not yet adopted this event envelope; the table distinguishes equivalent evidence from literal event names.

| Contract event | Main evidence / required receipt | Gate |
|---|---|---|
| `ORB_RELEASE` | Same-frame `OrbEnergyOutputReceipt` assembled after Orb, volume, composite and energy draws | Identity match, release progress >0, vertices/draw calls >0, GL error 0 |
| `PHOTO_CONTACT` | Durable `PHOTO_ENERGY_CONTACT_DRAW_RECEIPT` | Current output/photo/refraction receipts, same photo/refraction/perimeter frame, endpoint error <=1 px, release >=0.999 and actual contact highlight draw |
| `PERIMETER_START` | Current `TaskEnergySnapshot`, actual perimeter draw and `PerimeterActivationReceipt`; Main has no literal `PERIMETER_START` breadcrumb | Live rounded frame and arc-length table; two independent side progresses; identity current |
| `PERIMETER_READY` | Durable `PERIMETER_CONTINUOUS_FLOW_RECEIPT` backed by `PerimeterFlowSequenceReceipt` | Full coverage; >=24 contiguous frame IDs; >=250 ms; strictly increasing frame timestamp and flow time; max adjacent-frame gap 750 ms; L1/L2/L3 calls plus L4 droplet/contact evidence; actual draw receipt GL error 0 |
| `PATH_TO_FISH` | `FISH_BRANCH_GATE(status=BRANCH_STARTING_FROM_ACTIVE_PERIMETER)` is only a related breadcrumb; Main emits no literal `PATH_TO_FISH` event | Real live geometry exists and receives a current branch draw; never emit for unresolved path/source or stale identity |
| `FISH_ENERGY_ARRIVED` | Durable `FISH_BRANCH_ARRIVAL_DRAW_RECEIPT`, followed by ViewModel `FISH_BRANCH_ARRIVAL_ACCEPTED`; Main has no literal normalized event | Same branch/contour/photo/session/host/context/task/replay/layout identity; progress>=0.999; error<=0.5 px; GL error 0; all six passes and arrival spark |

## Identity envelope

The V1.1 JSON Schema requires `hostInstanceId`, `sessionId`, `contextEpoch`, `photoGenerationId`, `taskId`, `replayToken`, `layoutRevision`, `eventId`, per-identity `eventSequence`, monotonic milliseconds and nanoseconds, `pathSourceKind`, `pathId`, `sourceAnchor`, `targetAnchor`, `contourIdentity`, `branchId`, `geometryRevision`, `frameId`, `progress` and `drawReceiptIdentity`. Pre-path events carry explicit null path fields; the fields are not silently omitted.

`pathSourceKind` is strictly one of `AUTHORED_R06_ASSET`, `LIVE_CONTOUR_DERIVED`, `UNRESOLVED`, or null before path creation. F0.2 selects `LIVE_CONTOUR_DERIVED` and leaves source asset ID null.

## Ordering, identity and recovery

- Deduplicate by full identity tuple plus `eventId`; the same ID/same payload is idempotent; same ID/different payload is rejected.
- `eventSequence` and monotonic nanoseconds strictly increase within one identity tuple. A new host/session/context/photo/task/replay/layout identity starts a new stream; old events are stale.
- A geometry revision invalidates the current path and any later branch receipts.
- Every stage must reference the accepted upstream event/receipt; missing upstream evidence prevents progression.
- No `PATH_TO_FISH` without resolved, drawn geometry. No `FISH_ENERGY_ARRIVED` without the real six-pass draw receipt.
- `FLOW_CANCELLED` / `FLOW_FAILED` terminate the chain; they cannot be interpreted as success.

## Separate Stage05 phases

Expansion is 350–450 ms; local retract is a separate 690–950 ms phase. Those are design targets only. Current Main uses a 720 ms one-way progress interval and has no retract phase.
