# F1 automated tests, API36 runtime and repair evidence

## Exact-head run

Exact Main SHA 5445b3f06aac6c1922a0a92d2fc94d0c6ae78919, run 47411566071: all four jobs passed.

- Kotlin Debug compilation and complete JVM/Robolectric suite: 109 tests, 0 failures, 0 errors, 0 skipped; 33 JUnit XML suites.
- Debug APK assembled, signed with APK Signature Scheme v2, manifest/package/version readable, 180 locked runtime assets and 4 model assets verified.
- API36 classifier instrumentation: both methods passed. Four real YOLOX/TFLite fixtures: catfish → 黄骨鱼 0.823459; snakehead → 黑鱼 0.868679; fish_crop → 草鱼 0.634120; preset_fish remains UNKNOWN by the existing confidence rule (top class 罗非鱼 0.187050). Model SHA remains 29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18.
- API36 production runtime: one instrumentation test passed. Three full production photo recognitions completed, replay identity remained stable, two replacements advanced photo/session identities, and cancellation cleared the photo bitmap plus stale receipts.
- API36 native-resolution visual instrumentation: 1/1 passed at 1080×2400. Coverage 98.953%, longest unlit arc 0.333%, native video 46 seconds. Frozen thresholds were unchanged.
- Local visual-verifier regression suite: 2 tests passed; the exact API36 visual artifact was re-run through the corrected verifier and passed.
- Runtime ZIP: 34 files / 162650 bytes; internal entries verified. The same-session resource data has 42 manifest entries, 357 consumption events and 42/42 DRAW_SUBMITTED.

## Visual verification repair history

Run 47401112542 reported C75 at 1536 ms against the frozen 1500 ms checkpoint. The test had finished collecting KF03 motion samples but still waited for previous synchronous screenshot calls before polling contour receipts. The harness now waits only while a KF03 sample is pending. The checkpoint timing limit was not changed.

Run 47405095925 had a passing API36 screenshot instrumentation test but the offline verifier failed because it treated the synchronous UiAutomation.takeScreenshot() return time as the frame capture time. The frame request and actual captured frame preceded Result Handoff and showed the real Chinese species text. The verifier now uses the captured-frame timestamp and image state, keeps the committed-text hold and R02 action checks, and guards against gold text being counted as a replay button. The 10000-pixel action threshold and all perimeter thresholds remain unchanged. A synthetic regression checks that species-card text is below the action threshold while a full action region passes.

## Downloadable evidence

- F1_DEVELOPMENT_TEST_EVIDENCE.zip: JUnit XML, APK signing/build verification, test-fix history, Python verifier regression source and result.
- F1_API36_RUNTIME_EVIDENCE.zip: device-generated runtime ZIP, runtime reports, classifier results, actual visual contact sheet and native video.
- Signed APK artifact: GitHub Actions run 47411566071, artifact name and required GitHub login recorded in F1_APK_MANIFEST.json.

## Test boundary

The Cloud workspace has no local adb executable or attached Android device. Android runtime was executed on the existing API36 KVM hosted Pixel 6 jobs. Hosted GLES uses Mesa software rendering and is not Huawei GPU testing. HUAWEI CMS-AL20 / Android 16 human visual review remains USER_DEVICE_QA_PENDING.
