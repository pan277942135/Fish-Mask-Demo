# Repository Instructions — Fish-Mask-Demo

## Active long-term product goal

The active goal is **Fish-Mask-Demo RecognitionScene full rebuild and V2.1 visual fidelity** (tracking issue: https://github.com/pan277942135/Fish-Mask-Demo/issues/2). Issue #1 remains closed as the historical full-flow completion record; do not reopen or overwrite it.

Before any work in this scope, read these documents:

1. docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_1.md
2. docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_0.md (preserved history)
3. docs/ai-orb-integration/FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md (preserved architecture)
4. `docs/ai-orb-integration/RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1.md` (active page-structure, visual and raw-resolution API36 acceptance contract).
5. `docs/ai-orb-integration/RECOGNITION_SCENE_PROGRESS_V2_1.md` (current evidence and milestone ledger).
6. Existing P0-01 resource, reuse, render-graph, coordinate and lifecycle records when relevant.

The V2.1 RecognitionScene contract supersedes earlier page-shape and visual-gate requirements only. It does not supersede model, ownership, coordinate, lifecycle, receipt, resource-integrity or Git-protection rules from V1.1, V1.0, Architecture V2.0 and P0-01. Historical documents, manifests and audit reports remain evidence; do not silently rewrite their original locks.

For testing and Goal status, V1.1 is the additive authority over the conflicting V1.0 and Architecture V2.0 §16 API36 restriction and V1.0 / Architecture V2.0 §18 user-device completion blocker. V2.1 adds full-resolution visual acceptance on the hosted API36 runner; preserve all historical originals unchanged.

## Autonomous Goal execution

- Treat the Goal as persistent and outcome-oriented, not as a one-turn task.
- Analyze the latest Main, maintain a dependency-aware implementation plan, implement, test, diagnose, repair and continue.
- Do not stop at a plan, contract, commit, CI pass, unit-test pass, intermediate APK or completion of R1. Continue through R2, R3 and R4 until the final completion gate.
- Do not ask the user to approve routine implementation decisions within the agreed scope.
- Pause only for a genuine external blocker or a decision reserved for the user. Normal coding/testing failures must be investigated and repaired.
- Keep a progress ledger with the latest Main SHA, completed acceptance criteria, test evidence, unresolved blockers and next action.
- Continue V1 through V6 without waiting for approval of routine engineering decisions. A contract, commit, CI pass, intermediate APK or unit-test pass is only a checkpoint.
- V2.1 hosted visual acceptance must preserve original emulator resolution and density; never use `wm size`/`wm density` overrides. Keep the HUAWEI device gate separate as `USER_DEVICE_QA_PENDING`.

## Repository and Git safety

- This repository is the sole development target: pan277942135/Fish-Mask-Demo.
- Use main only. No feature branch or PR unless the user explicitly changes this rule.
- Fetch latest Main before starting work and before pushing.
- Never force-push, rewrite remote history, reset away remote commits or overwrite unrelated user changes.
- Push by ordinary fast-forward only. If remote Main changes unexpectedly, inspect and reconcile before continuing.
- Never put credentials, tokens, private signing material or personal data in source control or chat.

## Product and architecture protections

- Preserve existing YOLOX, TFLite, SlimSAM models, hashes, preprocessing and inference semantics.
- Reuse migrated AI Orb, WaterWorld, perimeter and recognition modules.
- Keep one GLES3 host, one Orb shell/volume owner and one authoritative scene layout/coordinate snapshot.
- Do not add a second standalone production AIOrbScene.
- Never fabricate Mask, ContourData, BBox, fish species or Chinese reveal text.
- Preserve Bitmap owner/lease, GL-thread resource ownership, context epoch, photo generation and cancellation/replay identity.
- A READY flag is not proof of a visible draw; require actual render receipts.

## Test and device boundary

- Autonomously run compile, unit/Robolectric, relevant integration/contract and negative tests, resource/model integrity checks, APK build/signature verification, Exact-HEAD CI, and the required API36 Android Hosted Runner gate from V1.1.
- Use Ubuntu 24.04 Hosted Runner with `/dev/kvm` and `reactivecircus/android-emulator-runner@v2`; fail if KVM is unavailable. Do not attempt TCG in Codex Cloud.
- Run the real four-photo model instrumentation and production MainActivity full-flow instrumentation. Do not fabricate BBox, Mask, Contour, species or receipts.
- For RecognitionScene V2.1, run the new production visual instrumentation on API36 Google APIs x86_64 Pixel 6 with KVM. Capture raw-resolution screenshots/video at receipt milestones, record motion/layout/material metrics, inspect per-panel comparisons/contact sheet, and attach emulator diagnostics evidence.
- The user performs HUAWEI CMS-AL20 / Android 16 visual acceptance. Report `USER_DEVICE_QA_PENDING` without blocking Codex engineering work or requiring a user diagnostic ZIP. Never claim device/visual PASS without user evidence.
- Every delivery must include exact Main SHA, APK SHA256, test report, build metadata, emulator Logcat and the runtime diagnostics ZIP generated on the emulator.

## Final reporting

Report implementation, software tests, Hosted API36 runtime evidence and user-device acceptance separately. Engineering Goal completion requires the real R1–R4 runtime receipts and emulator diagnostics on exact Main; `USER_DEVICE_QA_PENDING` is separately reported and does not block Goal completion.
