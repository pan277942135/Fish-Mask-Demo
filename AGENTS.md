# Repository Instructions — Fish-Mask-Demo

## Active long-term product goal

The active goal is **Fish-Mask-Demo AI Orb full-flow product completion** (tracking issue: https://github.com/pan277942135/Fish-Mask-Demo/issues/1).

Before any work in this scope, read these documents:

1. docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_0.md
2. docs/ai-orb-integration/FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md
3. Existing P0-01 resource, reuse, render-graph, coordinate and lifecycle records when relevant.

The V2.0 architecture contract and Goal document supersede older P0-01/P0-02 design/execution instructions wherever they conflict. Historical manifests and audit reports remain evidence; do not silently rewrite their original locks.

## Autonomous Goal execution

- Treat the Goal as persistent and outcome-oriented, not as a one-turn task.
- Analyze the latest Main, maintain a dependency-aware implementation plan, implement, test, diagnose, repair and continue.
- Do not stop at a plan, contract, commit, CI pass, unit-test pass, intermediate APK or completion of R1. Continue through R2, R3 and R4 until the final completion gate.
- Do not ask the user to approve routine implementation decisions within the agreed scope.
- Pause only for a genuine external blocker or a decision reserved for the user. Normal coding/testing failures must be investigated and repaired.
- Keep a progress ledger with the latest Main SHA, completed acceptance criteria, test evidence, unresolved blockers and next action.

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

- Autonomously run compile, unit/Robolectric, relevant integration/contract and negative tests, resource/model integrity checks, APK build/signature verification and Exact-HEAD CI.
- Do not run API36 Emulator/Hosted API36 testing or automated visual testing for this goal.
- The user performs real-device visual verification. Never claim device/visual PASS without the user's evidence.
- Every delivery must include exact Main SHA, APK SHA256, test report, build metadata and diagnostics export.

## Final reporting

Report implementation, software tests, runtime evidence and device acceptance separately. The Goal is complete only when the full R1–R4 flow is evidenced and the user's real-device acceptance is recorded.
