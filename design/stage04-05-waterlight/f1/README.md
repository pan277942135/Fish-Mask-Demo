# F1 Stage 04–05 Production Delivery

Task: FISH_MASK_F1_STAGE04_05_PRODUCTION_DELIVERY_V1
Repository: pan277942135/Fish-Mask-Demo
Target branch: main

## Final engineering result

Stage 04 Orb-to-photo release and contact, two-sided perimeter propagation, live-contour fish branch, contour stabilization, Chinese species reveal, result handoff, replay, photo replacement, cancellation, runtime evidence export, and the native-resolution visual gate passed on an API 36 Pixel 6 hosted emulator with KVM.

Exact-head source validation Main SHA: 5445b3f06aac6c1922a0a92d2fc94d0c6ae78919. Exact-head run: https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47411566071. The four jobs passed. The production Kotlin implementation originated at 6620f98bdc85db8963a6c386ec85556a42ffa2ad; later commits repaired visual sampling and screenshot timing verification without lowering visual thresholds.

The native visual gate measured 1080×2400, 46 seconds, 98.953% perimeter coverage, and 0.333% longest unlit arc. Hosted rendering uses Mesa software GLES (llvmpipe/lavapipe); it does not measure the HUAWEI GPU or replace subjective device review.

F114 was exercised on the hosted emulator: three real-photo production recognition sessions, replay with the same session identity, two photo replacements creating new generations, and cancellation clearing the selected bitmap and stale receipts. The emulator exported a verified 34-file runtime diagnostics ZIP.

## APK and evidence

The signed Debug APK is delivered as a GitHub Actions artifact from run 47411566071. Artifact name, package metadata, source SHA and APK digest are recorded in F1_APK_MANIFEST.json. The action artifact requires GitHub login. The report-only Main commit will trigger a newer exact-head APK build; its run and artifact link will be added to GitHub Issue #2.

Two distinct downloadable evidence archives are committed here:

- F1_DEVELOPMENT_TEST_EVIDENCE.zip contains JUnit results, APK build/signing evidence, and the verifier regression test.
- F1_API36_RUNTIME_EVIDENCE.zip contains the emulator-generated diagnostics ZIP, runtime receipts, classifier results, native screenshots/contact sheet, and video.

These archives distinguish development/build evidence from actual emulator runtime evidence.

## User device review

HUAWEI CMS-AL20 / Android 16 visual review remains USER_DEVICE_QA_PENDING. Install the latest exact-head APK and follow F1_DEVICE_TEST_GUIDE.md. No subjective high-fidelity PASS is claimed before user evidence is available.

## Report index

- F1_IMPLEMENTATION_REPORT.md — implementation boundary, evidence, caveats.
- F1_SOURCE_REUSE_REPORT.md — production modules reused.
- F1_STAGE04_REPORT.md and F1_STAGE05_REPORT.md — release/contact/perimeter/branch behavior.
- F1_RESOURCE_RUNTIME_BINDINGS.json — A/B resources and same-session draw evidence.
- F1_EVENT_CHAIN_REPORT.md — single-session R1–R4 receipt chain.
- F1_TEST_RESULTS.md and F1_TEST_FIX_HISTORY.json — exact-head tests and root-cause repairs.
- F1_RUNTIME_STATUS.json and F1_GATE_RESULTS.json — runtime and F101–F120 gates.
- F1_APK_MANIFEST.json and F1_EVIDENCE_MANIFEST.json — APK and artifacts.
- F1_DEVICE_TEST_GUIDE.md — user device procedure.
