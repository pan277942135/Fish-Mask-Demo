# Stage 04–05 and recognition event chain

Run 47411566071 API36 Pixel 6 production flow captured this chain under one identity:

sessionId=sess_1_1_2; hostInstanceId=eebae992-6271-40c1-86de-049be9d28fed; contextEpoch=1; photoGenerationId=1; taskId=2; replayToken=1; layoutRevision=2; contourIdentity=1:2.

| Contract stage | Production evidence | API36 result |
|---|---|---|
| ORB_RELEASE | Current Orb-ready, volume, composite and Task Energy receipts | Frame 3 release draw; 456 vertices; 4 draw calls; GL error 0 |
| PHOTO_CONTACT | Same-identity photo draw, valid refraction snapshot, local highlight and contact receipt | Frame 141; endpoint error 0.200 px; framebuffer complete; GL error 0 |
| PERIMETER_START | Accepted contact authorizes both active sides | Left and right progress reached 1 |
| PERIMETER_READY | Current PerimeterFlowSequenceReceipt and L1–L4 draws | Frames 53–141, 89 consecutive frames, 14.769 s |
| PATH_TO_FISH | Activated perimeter location to current real closed Bezier contour | Segment 53, t=0.250; receipt source was the right perimeter |
| FISH_ENERGY_ARRIVED | Receipt-v2 branch draw and actual layer calls | 135 vertices; 4 calls; 3 droplets; anchor error 0 px; GL error 0 |
| CONTOUR_REVEAL_STARTED | Existing FishContourGlowCanvas and current ViewModel gate | Accepted under the same identity |
| CONTOUR_DRAW_STABLE | Current contour draw and stability gate | 8 frames / 1,316,666,614 ns |
| SPECIES_REVEALED | Real model classifier and Chinese reveal policy | 黑鱼, SUCCESS, score 0.868679 |
| Result Handoff | Existing result-page state and committed action frame | Handoff accepted after committed Chinese text; actions frame committed |

The emulator exported a 34-file diagnostics ZIP. Its resource manifest contains 42 entries, and its identity-scoped consumption list contains 357 events; 42/42 entries have DRAW_SUBMITTED evidence. A12/A13/B17 each have 128 sampled draws.

The additional hosted interaction regression used three successful photo sessions (黑鱼, 黄骨鱼, 草鱼), replayed the first photo without changing its session/task/photo generation, replaced the photo twice with new identities, then cancelled and verified EMPTY state, cleared display bitmap and no stale contour/result receipts.
