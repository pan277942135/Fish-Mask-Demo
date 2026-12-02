# Codex Long-Term Goal｜Fish-Mask-Demo AI Orb Full-Flow Completion V1.1

**Goal ID:** `FISH_MASK_AI_ORB_FULL_FLOW_AUTONOMOUS_GOAL_V1_1`  
**Execution Repair:** `FISH_MASK_GOAL_VIRTUAL_ANDROID_RUNTIME_GATE_REPAIR_V1_1`  
**Repository:** `pan277942135/Fish-Mask-Demo`  
**Branch:** `main` only  
**Tracking:** [GitHub Issue #1](https://github.com/pan277942135/Fish-Mask-Demo/issues/1)  
**Baseline to re-check:** `8f8438f566c31cf3165c437e32f12802fae463d5`  
**Preserved history:** Goal V1.0 and Architecture V2.0 remain unchanged.

## Authority and scope

This document is an additive Goal amendment. It preserves the product behavior, architecture owners, model constraints, identity rules, R1–R4 sequence, and Git governance in Goal V1.0 and Architecture V2.0. It changes only the virtual-device validation gate and the role of user-device acceptance.

For this Goal, this V1.1 amendment overrides conflicting API36 test restrictions in V1.0 and Architecture V2.0 §16, and overrides the real-device blocker language in V1.0 and Architecture V2.0 §18. Do not edit those originals to erase their historical decision.

The current implementation baseline is the latest fetched `origin/main`; the listed SHA is only the starting reference. Work only in `pan277942135/Fish-Mask-Demo` on `main`, using ordinary fast-forward pushes. Never force-push or rewrite history.

## Product goal

Complete the existing production flow:

**Real Photo → YOLOX / SlimSAM / TFLite → real AI Orb and 3D fluid → Orb-origin energy → photo contact → L1–L4 perimeter → real contour branch → real contour draw → 1000ms stability → actual Chinese species reveal → result handoff.**

Preserve the existing YOLOX, SlimSAM, TFLite models, hashes, preprocessing, inference semantics, Bitmap ownership, single GLES3 host, Orb shell/volume owners, one scene layout, and production rendering path. Never use mock BBox, fixed Mask, fabricated contour/species, canned success receipts, or a duplicate production AIOrbScene.

## Required virtual Android runtime gate

Every engineering completion candidate must execute on **GitHub Actions Ubuntu 24.04 Hosted Runner**, using API 36 Google APIs x86_64 with the Pixel 6 emulator profile and KVM. Codex Cloud itself is not an Android-emulator fallback.

Reuse the successful mechanism from [historical Actions run 46167979537](https://github.com/18694061757-ctrl/Fish-Mask-Gold-Contour-Lab-Demo/actions/runs/46167979537), commit `d838a8a716c221ca01a76fcd7d44d101c7d4b893`. That run used workflow `.github/workflows/android-ci.yml`, job `api36-classifier-regression`, step “Grant hosted runner access to KVM,” and `reactivecircus/android-emulator-runner@v2`. Preserve its verified configuration:

```yaml
runs-on: ubuntu-24.04
api-level: 36
target: google_apis
arch: x86_64
profile: pixel_6
disable-linux-hw-accel: false
disable-animations: true
emulator-boot-timeout: 1200
```

Before emulator startup, require `/dev/kvm`, grant the hosted runner read/write access with `sudo chmod a+rw /dev/kvm`, and verify it. If KVM is absent or unusable, fail the infrastructure gate and preserve logs. Never retry in Codex Cloud with TCG or label an infrastructure failure as product PASS.

Reuse `scripts/run_api36_classifier_regression.sh` and `FishClassifierFourPhotoInstrumentationTest.kt`. Keep the frozen four-photo SHA256, real YOLOX detections, TFLite inference, model identity, and classifier/SlimSAM parallel timing assertions.

Add a production-path API36 instrumentation flow which starts `MainActivity`, feeds a frozen real-photo fixture through the app's real photo-loading and `FishMaskViewModel` path, and lets the actual `Tab2WaterWorldCanvas`, model pipeline, Mask/Contour logic, branch, reveal, and result handoff execute. Instrumentation may inspect receipts and accessibility/UI state; it must not mock or inject intermediate outputs. Require one shared identity across session, host, context epoch, photo generation, task, replay token and layout revision, with real draw receipts at every render-owned gate.

The runtime test must automatically request the existing `FishMaskViewModel.exportDiagnosticLogs` path and write a real diagnostic ZIP from the emulator. Verify its `SHA256SUMS` and `full_flow_receipts.json`, and assert the same-session R1–R4 chain before reporting full-flow PASS. Always collect instrumentation XML, full Logcat, focused model/GL logs, app exit information, the run summary and any generated ZIP, even if a test fails.

The API36 job must run the existing `:app:connectedDebugAndroidTest` regression and the production-flow instrumentation. The overall Exact-HEAD Actions result must also pass compile, JVM/Robolectric suite, model/resource integrity, Debug APK build/signature/hash checks, and artifact upload. Keep the emulator result tied to `GITHUB_SHA`.

## Autonomous repair loop

Treat all failures as evidence to diagnose. Separate runner/KVM/image/startup failures from APK/install/model/GL/flow failures. Use emulator logs, test XML, `logcat`, `dumpsys activity exit-info`, persisted breadcrumbs and the runtime ZIP to locate the failing owner. Fix the root cause and rerun the smallest affected test plus the full API36 and Exact-HEAD regression. Do not stop at a plan, document, commit, unit-test PASS, CI checkpoint or intermediate APK.

At meaningful milestones, update Issue #1 and the progress ledger with Main SHA, exact Actions run, tests, APK/hash/artifacts, runtime receipt result, unresolved issues and next action.

## User-device separation and completion states

HUAWEI CMS-AL20 / Android 16 visual acceptance remains user-owned and must be reported as `USER_DEVICE_QA_PENDING` until the user performs it. It is separate from Codex engineering acceptance: do not pause implementation, mark this Goal blocked, or require the user to upload a phone diagnostic ZIP solely because user-device QA is pending.

Use distinct status labels:

- `PRODUCT_IMPLEMENTED`: R1–R4 implementation is present in Main.
- `SOFTWARE_TEST_PASS`: compile, JVM/Robolectric, integrity and APK gates pass.
- `HOSTED_API36_RUNTIME_PASS`: real API36 emulator app flow, model inference, GLES receipts, same-session receipt chain and emulator-generated diagnostic ZIP pass.
- `USER_DEVICE_QA_PENDING`: CMS-AL20 user validation has not yet been recorded.
- `ENGINEERING_GOAL_COMPLETE`: all engineering criteria above and Issue #1 evidence are complete. This may coexist with `USER_DEVICE_QA_PENDING`.

Never claim user-device acceptance without user evidence. Keep the Goal active until `PRODUCT_IMPLEMENTED`, `SOFTWARE_TEST_PASS`, and `HOSTED_API36_RUNTIME_PASS` are all evidenced on exact Main, the final signed APK and emulator diagnostic artifacts are downloadable, and Issue #1 records them. User-device QA is not a Goal completion prerequisite.
