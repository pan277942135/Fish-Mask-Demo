# Stage 05｜Perimeter waterlight and live fish seeking

## Dynamic perimeter

`PerimeterWaterLightRenderer` remains the sole photo-perimeter owner. It uses current `PhotoFrameGeometry`, corner radius and `PerimeterArcLengthTable`; flow starts from accepted contact. B05/B06 are left/right perimeter lanes only.

Exact-head API36 receipts cover frames 53–79: **27 consecutive frames / 13.822 s**, with L1–L4 draws and monotonic flow time. A12/A13/B17 each have 128 sampled draws. Native 1080×2400 visual analysis measured **100% perimeter coverage**, **0% longest dark arc**, mean local luma delta **19.04**, and **95.96%** of samples at or above +10 luma. Frozen gates remain coverage ≥90%, contrast ≥80%, longest gap ≤1.5%.

The contrast repair moves L1 to 1.0% of photo width, maximum 0.8% width; emerald/gold lanes remain inboard. Alpha caps and visual thresholds are unchanged.

## Dynamic fish branch

- Source is `LIVE_CONTOUR_DERIVED`; R06 remains `UNRESOLVED_NOT_PACKAGED`.
- Branch begins at an activated perimeter point and targets the current quality-gated closed Bezier Mask contour.
- Receipt v2 draws `water_trace`, `gold_filament`, `path_droplets` and `arrival_spark`; API36 arrival used 3 droplets, segment 53 at t=0.250, anchor error 0 px, GL error 0.
- Motion retains the 350–450 ms extension and 690–950 ms local-retract contract. Tests cover 400 ms extension and 820 ms retraction; terminal progress reaches zero while arrival stays latched.
- Same identity entered `FishContourGlowCanvas`; contour was stable for 8 frames / 3.150 s before real classifier result 黑鱼 (0.868679) and Result Handoff.
- Separate API36 lifecycle regression passed three real-photo sessions, replay, two replacements and cancellation reset.

Hosted llvmpipe/lavapipe is not HUAWEI GPU evidence. CMS-AL20 review remains `USER_DEVICE_QA_PENDING`.
