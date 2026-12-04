# Stage 05｜Perimeter waterlight and live fish seeking

## Dynamic perimeter

PerimeterWaterLightRenderer remains the sole photo-perimeter owner. It uses the current PhotoFrameGeometry, rounded corners and PerimeterArcLengthTable, and advances from the accepted contact instead of lighting the entire frame at once. B05/B06 are left/right perimeter lanes only.

The exact-head API36 receipt covers frames 53–141: 89 consecutive frames over 14.769 seconds with L1–L4 layers and monotonic flow time. A12/A13/B17 actual sample counts are 128 each. The native 1080×2400 automated visual run recorded 98.953% perimeter coverage, 0.333% longest unlit arc, and visible motion between sample pairs. Frozen thresholds remain coverage ≥90% and longest unlit arc ≤1.5%; each pixel in the original 22 px exterior probe band is checked.

## Dynamic fish branch

- Source is LIVE_CONTOUR_DERIVED; R06 remains UNRESOLVED_NOT_PACKAGED.
- The branch starts on a currently activated perimeter point and targets the current real closed Bezier Mask contour.
- Receipt v2 draws water_trace, gold_filament, path_droplets and arrival_spark; the API36 arrival used three droplets, segment 53, t=0.250, anchor error 0 px, and GL error 0.
- Motion uses the frozen 350–450 ms extension and 690–950 ms local-retract contracts; the 400 ms extend / 820 ms retract boundaries and accepted-arrival latch are covered by motion tests.
- The branch connects into existing FishContourGlowCanvas. The same identity then remained stable for 8 frames / 1.317 s, revealed the real Chinese classifier result 黑鱼 (0.868679), held the committed species frame, and reached Result Handoff.
- Hosted API36 interaction regression passed replay, two photo replacements and cancellation reset; three distinct real-photo sessions reached RESULT.

The CI renderer is llvmpipe/lavapipe software GLES, not HUAWEI hardware GPU evidence. HUAWEI CMS-AL20 subjective review remains USER_DEVICE_QA_PENDING.
