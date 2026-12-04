# F1 implementation report

## Outcome

F1 production integration and API36 runtime gates pass. The full path uses the existing production screen, real YOLOX/TFLite/SlimSAM assets, live Mask/Bezier contour, Task Energy, perimeter renderer, fish branch renderer, contour stability gate, Chinese species reveal, Result handoff, and diagnostic ZIP export. No parallel recognition demo, second GLES host, duplicated Orb, or independent scene clock was introduced.

Production implementation SHA: 6620f98bdc85db8963a6c386ec85556a42ffa2ad. The perimeter probe fix at 00ef2271e5bc73e12a660a54d33567493117d0f7 scans each pixel in the existing 22 px exterior band; it preserved the 90% coverage and 1.5% longest-gap limits. The screenshot timing repair at 5445b3f06aac6c1922a0a92d2fc94d0c6ae78919 validates the actual captured frame and visible image instead of the synchronous API return timestamp. It also preserved the existing screenshot, species-hold, and result-action gates.

## Production and runtime evidence

- Orb output, photo texture draw, refraction framebuffer, contact highlight and contact receipt shared one current identity; endpoint error was 0.200 px and GL error was 0.
- Perimeter flow submitted 89 consecutive frames (frame 53–141) over 14.769 s with L1–L4 draw evidence and monotonic flow time.
- Live contour branch receipt schema v2 reached real contour segment 53 at curve t=0.250; anchor error 0 px; four material layers drew, including three path droplets; GL error was 0.
- Real contour stability was 8 frames / 1.317 s. The real TFLite result was 黑鱼 at 0.868679. The Chinese text frame was committed and held before Result Handoff.
- Runtime resource ZIP recorded 42 manifest entries, 357 consumption events, 42/42 DRAW_SUBMITTED entries, and 128 sampled draws each for A12, A13 and B17.
- Full-flow test additionally completed two photo replacements, replay identity preservation, cancellation reset, three successful photo results, and another verified 34-file diagnostics ZIP.

Exact-head run 47411566071 passed all four jobs. API36 hosted rendering uses Mesa software llvmpipe/lavapipe, not HUAWEI hardware GPU evidence. Native-resolution automated metrics passed, but subjective HUAWEI CMS-AL20 visual acceptance remains USER_DEVICE_QA_PENDING.

## Preserved decisions

- R06 remains UNRESOLVED_NOT_PACKAGED; production source is LIVE_CONTOUR_DERIVED.
- B05/B06 are perimeter lanes only; the unadmitted original interior geometry is not packaged or rendered.
- Classifier models, model SHA, inference parameters and parallel strategy were not modified.
- The final report-only Main commit is checked by its own Exact-HEAD Actions run; its latest APK artifact is recorded on Issue #2.
