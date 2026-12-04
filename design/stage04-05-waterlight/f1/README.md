# F1 Stage 04–05 Production Delivery

Task: `FISH_MASK_F1_STAGE04_05_PRODUCTION_DELIVERY_V1`
Repository: `pan277942135/Fish-Mask-Demo`
Target: `main`

## Engineering result

Product-source Main `36f2c0e55c59a5a42af55f92fb9bdb4465ecf07f` passes API36 Pixel 6 KVM production-flow and native-resolution visual gates. The runtime path covers Orb-to-photo release/contact, bilateral perimeter flow, live-contour fish branch, contour stabilization, Chinese reveal, Result Handoff and app-generated diagnostics. A separate API36 job passes three real-model photo sessions, replay, replacements and cancellation.

Exact-head run [47442423494](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47442423494) passed all four jobs. JUnit: 33 suites, 110 tests, no failures/errors/skips. Native capture: 1080×2400, 100% perimeter coverage, 0% dark arc, 95.96% contrast samples at +10 luma or higher (80% required). Hosted rendering is Mesa llvmpipe, not Huawei GPU evidence.

## APK and evidence

Product-source Debug APK artifact [fish-mask-p0-02-r1-debug-36f2c0e55c59a5a42af55f92fb9bdb4465ecf07f](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47442423494/artifacts/15899200017): 217,426,704 bytes, v2 signature PASS, SHA-256 `e53e53e8b9dbdf5fdfeb7eaaaba47de362c85a3bf9138be84cb018e5184d4bd1`. GitHub login required. The report-only closeout commit has a newer exact-head APK linked in GitHub Issue #2.

`F1_DEVELOPMENT_TEST_EVIDENCE.zip` contains exact-head JUnit/build/signing/verifier evidence, not runtime evidence. `F1_API36_RUNTIME_EVIDENCE.zip` contains app-generated diagnostics, runtime reports, classifier results and native visual captures.

## User device review

HUAWEI CMS-AL20 / Android 16 subjective review remains `USER_DEVICE_QA_PENDING`. Follow `F1_DEVICE_TEST_GUIDE.md` using the latest exact-head APK from Issue #2. No Huawei visual PASS is claimed.

## Report index

Implementation and root-cause repair: `F1_IMPLEMENTATION_REPORT.md`; reuse: `F1_SOURCE_REUSE_REPORT.md`; Stage 04/05 and receipt chain: corresponding reports; test/fix history: `F1_TEST_RESULTS.md`, `F1_TEST_FIX_HISTORY.json`; resource, runtime, gates, APK and evidence: their matching JSON manifests.
