# Codex Long-Term Goal｜Fish-Mask-Demo AI Orb Full-Flow Product Completion

**Goal ID:** FISH_MASK_AI_ORB_FULL_FLOW_AUTONOMOUS_GOAL_V1  
**Repository:** pan277942135/Fish-Mask-Demo  
**Branch:** main only  
**Tracking Issue:** https://github.com/pan277942135/Fish-Mask-Demo/issues/1  
**Architecture Contract:** docs/ai-orb-integration/FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md  
**Repository Instructions:** /AGENTS.md  
**Initial Main Baseline:** 9d0273226eb0c7d0bcee0c930d07b59f46b9f9ea

## Goal statement

Autonomously analyze, plan, implement, test, repair and deliver the complete real AI fish-identification experience in Fish-Mask-Demo.

The final required product flow is:

**Real Photo → Existing Real Model Inference → Real AI Orb with 3D Fluid → Orb-Origin Energy → Photo Contact → Continuous L1–L4 Perimeter Waterlight → Real Perimeter-to-Fish Energy Branch → Real Mask/Contour Drawing → 1000ms Stability → Actual Chinese Species Reveal → Result Handoff.**

Do not treat this as a one-shot task. Operate as a persistent Goal: keep identifying the highest-impact remaining blocker, planning the next change, implementing it, running tests, fixing failures and continuing until the final completion criteria in the architecture contract are met.

## Required autonomous behavior

You own the complete engineering loop:

1. Analyze the latest Main code, current production call graph, runtime evidence, resource manifests and test coverage.
2. Produce and maintain an implementation plan with dependencies, risks, measurable acceptance criteria and progress.
3. Implement the plan in the existing architecture, reusing migrated source and assets rather than rebuilding them.
4. Run relevant tests and build checks after each coherent change.
5. Diagnose failures from logs and source, fix the root cause, and rerun the failing tests.
6. Continue to the next unresolved milestone after each intermediate success.
7. Build a signed Debug APK and validate its SHA/signature for each meaningful delivery checkpoint.
8. Commit and push to the sole Main branch using ordinary fast-forward only.
9. Verify Exact-HEAD CI and preserve APK, test report, SHA256 and diagnostic evidence.
10. Maintain a machine-readable or Markdown progress ledger in the repository and keep this Goal issue updated with actual evidence and the latest Main SHA.

Do not stop after writing a plan, updating documentation, completing R1, creating a commit, passing unit tests, passing CI or generating an intermediate APK. These are checkpoints, not the final goal.

Do not ask the user to approve routine technical choices within the frozen scope. Choose the safest implementation that satisfies the contract and continue.

Only pause for a genuine external blocker that cannot be resolved by code changes or available tools, such as missing repository write permission, unavailable required assets, upstream service outage, destructive ambiguity or a decision reserved for the user. Report exact evidence and the smallest action needed. A normal test failure, compiler error, runtime bug or incomplete phase is not a reason to stop; diagnose and repair it.

Do not repeat the same failed attempt without new evidence or a changed strategy. If a repair fails, isolate the smallest failing case, update the root-cause hypothesis and try a materially different correction.

## Ordered milestones

- **R1 — Real AI Orb display:** unified photo/Orb layout, permanent invalid-range fix, real WaterWorld base rendering, real 3D Volume upload/draw, actual Orb composite receipt.
- **R2 — Orb energy and photo perimeter:** real Orb-origin streams, photo contact, L1–L4 perimeter activation and draw receipts.
- **R3 — Perimeter-to-fish branch:** real active perimeter origin, real Mask/Contour Anchor, branch arrival, layered energy and actual contour drawing.
- **R4 — Species reveal and result handoff:** actual contour draw, 1000ms stability, actual classifier result, Chinese reveal, result handoff and lifecycle/cancel/replay regressions.

Do not wait for a new user prompt between these internal milestones. Continue R1 → R2 → R3 → R4 after each milestone's software acceptance, while preserving the required APK/evidence checkpoints.

## Protected constraints

- Work only in pan277942135/Fish-Mask-Demo.
- Use main only. No feature branches or PRs unless the user changes this rule.
- Never force-push, overwrite remote history or discard unrelated changes.
- Preserve YOLOX, TFLite classifier, SlimSAM models, hashes, preprocessing and inference semantics.
- Reuse the already migrated Orb/WaterWorld/perimeter resources and production modules.
- Keep one GLES3 host and one Orb shell/volume owner.
- No second standalone production AIOrbScene.
- No fixed BBox, fabricated Mask/Contour, random fish species or hardcoded Chinese reveal.
- No static reference image or decorative animation may substitute for a real runtime feature.
- Preserve Bitmap owner/lease lifecycle, GL thread ownership, context recovery, session identity and cancellation/replay semantics.
- Keep scope limited to the agreed full recognition-flow goal.

## Testing boundary

Run basic software tests autonomously: compile, unit/Robolectric, relevant integration/contract and negative tests, resource/model integrity, APK build/signature, Exact-HEAD CI and evidence export validation.

Do not run API36 Emulator/Hosted API36 acceptance or automated visual tests for this Goal. The user performs real-device visual verification on HUAWEI CMS-AL20 / Android 16. Do not claim device or visual PASS without user evidence.

At each checkpoint, deliver the APK, exact source Main SHA, APK SHA256, build metadata, test report and diagnostics ZIP. If the user returns a real-device log/video, treat it as mandatory new evidence, analyze it, fix the root cause and continue.

## Completion gate

The Goal is complete only when the entire R1–R4 product flow is implemented, all relevant software tests and Exact-HEAD CI pass, the complete runtime receipt chain is evidenced, the final APK is built from the exact Main SHA and hash/signature verified, the evidence package is available, and the user's real-device visual acceptance is recorded.

Until the user confirms real-device acceptance, report DEVICE_QA_PENDING. Never report full PASS based only on documentation, commits, unit tests or APK construction.
