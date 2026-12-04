# F1 implementation report

## Outcome

F1 production integration and API36 runtime gates pass on product-source SHA `36f2c0e55c59a5a42af55f92fb9bdb4465ecf07f`. The live path uses the existing production screen, YOLOX/TFLite/SlimSAM models, Mask/Bezier contour, Task Energy, perimeter and fish-branch renderers, contour stability gate, Chinese species reveal, Result handoff and diagnostics export. No parallel demo, second GLES host, Orb, scene or independent clock was added.

## Contrast root cause and repair

The prior native capture measured 43.2% local-contrast coverage. L1 occupied the first 0.5–8 px outside the photo, inside the frame's dark shadow ramp; adjacent water lost 10–30 luma levels. Color increase alone could not overcome it beneath the frozen alpha ceiling. Repair moved L1 to 1.0% of photo width, capped width at 0.8%, kept B05/B06 threads inboard and calibrated B15/B13 attenuation floors from native capture. Geometry regression covers 320/918/1440 px. Alpha caps and visual thresholds were not relaxed.

## Runtime evidence

- One API36 visual session records Orb output, real contact, bilateral flow, live-contour branch arrival, stable contour, real result 黑鱼 and Result Handoff. Contact error 0.099976 px; branch anchor error 0 px; GL errors 0.
- Perimeter sequence: frames 53–79, 27 frames / 13.822 s. Native capture: 100% coverage, 0 dark arc, 95.96% local-contrast samples at +10 against unchanged 80% threshold.
- Resource evidence: 42 entries, 357 identity-scoped events, all 42 drawn; A12/A13/B17 each sampled 128 times.
- Separate API36 interaction job completed three real photo sessions (黑鱼, 黄骨鱼, 草鱼), replay identity preservation, two replacements, cancel reset and application-generated verified diagnostics ZIP.
- Exact-head run 47442423494 passed all four jobs: compile/JUnit/APK, real-model classifier, production runtime and native-resolution visual.

Mesa llvmpipe/lavapipe is software GLES, not Huawei GPU proof. HUAWEI CMS-AL20 subjective review stays `USER_DEVICE_QA_PENDING`.

## Preserved decisions

- Fish path source: `LIVE_CONTOUR_DERIVED`; R06 remains `UNRESOLVED_NOT_PACKAGED`.
- B05/B06 are revised left/right perimeter lanes. Original interior geometry is not packaged or rendered.
- Model assets, inference parameters and parallel strategy are unchanged.
- Product-source APK metadata is in `F1_APK_MANIFEST.json`. The report-only closeout commit gets its own exact-head APK; run and download link are posted to Issue #2.
