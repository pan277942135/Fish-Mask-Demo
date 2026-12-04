# Stage 04–05 and recognition event chain

API36 native-resolution visual job in run [47442423494](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47442423494) captured this same-identity 1080×2400 production chain:

- `sessionId=sess_1_1_2`; `hostInstanceId=c68c1b32-0184-47f4-bab3-1aa4c370f43b`
- `contextEpoch=1`, `photoGenerationId=1`, `taskId=2`, `replayToken=1`, `layoutRevision=2`, `contourIdentity=1:2`

| Contract stage | Production evidence | API36 result |
|---|---|---|
| ORB_RELEASE | Current Orb-ready, volume, composite and Task Energy receipts | Frame 3; 456 vertices; 4 calls; GL error 0 |
| PHOTO_CONTACT | Same-identity photo draw, valid refraction snapshot, local highlight, contact receipt | Frame 159; endpoint error 0.099976 px; framebuffer complete; GL error 0 |
| PERIMETER_START | Accepted contact authorizes both active sides | Independent left/right progress receipts |
| PERIMETER_READY | Current PerimeterFlowSequenceReceipt and L1–L4 draws | Frames 53–79; 27 frames; 13.822 s |
| PATH_TO_FISH | Activated perimeter to current closed Bezier contour | Right-side source; contour segment 53, t=0.250 |
| FISH_ENERGY_ARRIVED | Receipt-v2 actual layer calls | Frame 81; 135 vertices; 3 droplets; anchor error 0 px; GL error 0 |
| CONTOUR_REVEAL_STARTED | Existing FishContourGlowCanvas and ViewModel gate | Same identity accepted |
| CONTOUR_DRAW_STABLE | Current contour draw and stability gate | 8 frames / 3.150 s |
| SPECIES_REVEALED | Real classifier and Chinese reveal policy | 黑鱼, SUCCESS, score 0.868679 |
| Result Handoff | Existing result state and committed action frame | Accepted after the committed Chinese text frame |

That visual-job emulator exported a 34-entry diagnostics ZIP (169,137 bytes); same-identity resource capture has 42 entries, 357 consumption events and 42/42 draw submissions. A12/A13/B17 each show 128 draws.

The separate API36 interaction job completed three photo sessions: 黑鱼, 黄骨鱼 and 草鱼; replay preserved photo/task/session identity; two replacements advanced identity; cancellation returned to EMPTY and cleared the selected bitmap and stale receipts. It used a distinct emulator host, so these receipts are not merged into the visual job's single-session chain.
