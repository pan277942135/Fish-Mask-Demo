# Fish-Mask-Demo｜AI Orb × Photo Perimeter × Fish Energy Branch 全流程融合架构合同 V2.0

**Contract ID:** FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2  
**Repository:** pan277942135/Fish-Mask-Demo  
**Target Branch:** main  
**Target Main Baseline at Freeze:** 9d0273226eb0c7d0bcee0c930d07b59f46b9f9ea  
**AI-Orb Source Repository:** pan277942135/AI-Orb-Demo  
**AI-Orb Source Main Baseline at Audit:** 75929bff405e68c19a19151dae1bc1631638bb33  
**Status:** Authoritative architecture contract for the full-flow goal  
**Supersedes:** docs/ai-orb-integration/p0-01/FISH_MASK_AI_ORB_ARCHITECTURE_CONTRACT_V1.md and docs/ai-orb-integration/p0-01/P0_02_CODEX_EXECUTION_CONTRACT_V1.md for future implementation decisions.

---

## 0. Authority, scope and working rules

This contract governs the AI Orb → Photo Perimeter → Fish Energy Branch → real contour → species reveal product flow in **Fish-Mask-Demo only**.

- Fish-Mask-Demo is the sole development repository and sole Main branch.
- Do not switch back to Fish-Mask-Gold-Contour-Lab-Demo.
- AI-Orb-Demo is a read-only source/reference repository for already migrated implementation and assets. Do not develop the product in that repository.
- The current target baseline is the Main SHA recorded above. Before every implementation session and every push, fetch the latest Main. If it changed, inspect and reconcile the delta; never overwrite remote work.
- Use one Main development line. No feature branch or PR unless the user explicitly changes this rule.
- Push only by ordinary fast-forward. Never force-push, reset remote history, or silently discard commits.
- Existing V1 documents and migration manifests remain historical evidence. Their old Main locks and deferred labels must not be rewritten as if they were current facts. Reconcile them against actual current source code and record a new audit.
- This is a product goal, not a documentation-only task. A contract, plan, commit, CI pass, or intermediate APK is not final product completion.

## 1. Product outcome

Deliver one real, integrated fish-identification experience:

1. The user selects or captures a real fishing photo.
2. Existing YOLOX, TFLite classifier and SlimSAM inference run using the existing production models and preprocessing contracts.
3. A real AI Orb appears in the same recognition scene. It uses the migrated WaterWorld shell/ecology renderer and the real 3D fluid volume.
4. Energy visibly originates from the Orb and travels to the photo.
5. The energy contacts the photo and activates a continuous, animated perimeter water-light system.
6. Energy branches from an actually activated perimeter point toward the real fish mask/contour.
7. The branch arrives at the real contour and triggers the existing contour drawing implementation.
8. The real fish outline is drawn and remains valid/stable for 1000ms.
9. The actual classifier result is revealed in Chinese only after the reveal conditions are satisfied.
10. The recognition result is handed off to the result page without hanging, silently falling back, or losing session identity.

The intended visual and business sequence is:

**Photo → Real Recognition → AI Orb → Orb Energy Output → Photo Contact → Perimeter Waterlight → Fish Energy Branch → Real Fish Contour → Stable 1000ms → Chinese Species Reveal → Result Handoff.**

The product is not complete if only the Orb is visible, only the contour is visible, or only the recognition result is returned.

## 2. Confirmed architecture decisions

### 2.1 Single Orb and single GL ownership

- Keep one production GLES3 host: Tab2WaterWorldCanvas.
- Keep one scene coordinator: Tab2WaterWorldSceneRenderer.
- Keep WaterWorldStaticRenderer as the sole owner of the Orb shell, ecology, Resident/depth composition and WaterWorld scene passes.
- Keep OrbFluidVolumeRenderer responsible for the internal 3D fluid volume only.
- Keep SphereComposite as the screen-composition owner.
- Do not mount a second standalone AIOrbScene/AIOrbCore in production. That would duplicate shell, volume, optics and lifecycle ownership.
- Reuse and adapt existing source implementation; do not recreate already migrated systems from scratch.

### 2.2 Existing recognition ownership is protected

- FishMaskViewModel remains the photo/session state owner.
- RecognitionPipelineCoordinator remains the inference orchestration owner.
- YOLOX, TFLite classifier and SlimSAM remain the existing model implementations.
- Existing model files, model hashes, preprocessing, inference parameters and result semantics are protected.
- Existing true Mask, ContourData, FishContourGlowCanvas, contour draw receipt, stability tracking and species reveal policy must be reused.
- Do not replace real model output with random species, fixed Chinese labels, canned contours, fixed BBox or mock production data.

### 2.3 Existing visual module ownership

| Module | Required responsibility |
|---|---|
| Tab2WaterWorldCanvas | Sole GLES3 Surface/host and lifecycle boundary |
| Tab2WaterWorldSceneRenderer | Frame scheduling, shared snapshots, pass orchestration and failure isolation |
| WaterWorldStaticRenderer | One Orb shell, WaterWorld scene, ecology and optical composition |
| OrbFluidVolumeRenderer | Internal 3D fluid volume only |
| SphereComposite | Orb scene composition into the scene/framebuffer |
| WaterWorldMotionRuntime | Existing WaterWorld motion state and timing |
| TaskEnergyRibbonRenderer | Orb-origin energy travelling to the photo |
| PerimeterWaterLightRenderer | Photo perimeter L1–L4, flow, contact and refraction |
| FishEnergyBranchGeometry | Geometry from a live perimeter activation to a valid real contour |
| FishEnergyBranchRenderer | Multi-layer branch rendering |
| FishContourGlowCanvas | Existing real contour drawing |
| FishMaskViewModel / RecognitionPipelineCoordinator | Photo and inference ownership |
| Existing result/reveal components | Actual species reveal and result handoff |

Codex must verify actual current call sites and responsibilities before changing them. A file's presence or an initialization flag is not proof that the feature is active.

## 3. End-to-end business state machine

Use one generation-scoped business state, named RecognitionEnergyStage or an equivalent existing type if one already provides the same semantics.

Required logical stages:

1. PHOTO_READY
2. RECOGNITION_RUNNING
3. ORB_INITIALIZING
4. ORB_BASE_READY
5. ORB_VOLUME_READY
6. ORB_COMPOSITE_READY
7. ORB_ENERGY_OUTPUT
8. PHOTO_ENERGY_CONTACT
9. PERIMETER_ACTIVATING
10. PERIMETER_ACTIVE
11. FISH_BRANCH_ACTIVE
12. FISH_ENERGY_ARRIVED
13. FISH_CONTOUR_DRAWING
14. FISH_CONTOUR_STABLE
15. SPECIES_REVEAL
16. RESULT_HANDOFF
17. COMPLETED

Failure/cancellation states must be explicit, including CANCELLED, DEGRADED, FAILED and UNKNOWN_SPECIES.

Use existing state types where possible; do not add a duplicate state machine if current production types can be extended safely.

Rules:

- A stage advances only on a real event/receipt from its owning module.
- Animation elapsed time alone cannot claim business completion.
- Model completion cannot be fabricated from animation completion.
- A failed visual subsystem must not corrupt or falsely complete recognition.
- A successful recognition result must not be reported as full visual-flow success.
- Every asynchronous callback must be validated against the current photo/session identity.

## 4. Separate recognition and visual clocks

Maintain two independent time domains.

### Recognition clock

Owns inference start/end, model completion, valid Mask, contour readiness, contour stability and result handoff.

### Visual clock

Owns Orb movement, fluid animation, energy propagation, perimeter circulation, branch movement and contour animation.

The visual clock must use a monotonic time source, support pause/resume and context recreation, and must not jump after lifecycle recovery.

Connect the two clocks only through explicit, identity-scoped events and receipts.

Do not block model inference on animation. Do not let animation completion bypass real model/Mask/contour gates.

## 5. One authoritative scene layout and coordinate contract

Create or adapt one immutable RecognitionSceneLayoutSnapshot. If an equivalent existing structure is sufficient, extend it rather than creating parallel geometry systems.

It must represent:

- physical viewport width/height;
- density and safe insets;
- actual available content bounds;
- current photo source dimensions after EXIF correction;
- actual ContentScale.Fit display rectangle;
- photo-to-Compose transform;
- Compose-to-GL/framebuffer transform;
- Orb viewport rectangle, center, radius and visible energy origin;
- status region and bottom action safe region;
- perimeter geometry and branch coordinate transforms;
- layout revision and photo generation.

Coordinate chain:

**EXIF-corrected source pixels → normalized photo coordinates → Compose physical pixels → GL framebuffer pixels → NDC.**

Requirements:

- Use the actual runtime viewport and real photo dimensions.
- Support portrait, landscape, square and extreme-aspect-ratio photos.
- Respect status/navigation insets and the bottom action area.
- The photo, status region and Orb must have non-overlapping valid layout regions.
- Orb must retain a usable minimum size where the available viewport permits it.
- If a viewport cannot satisfy all constraints, return an explicit layout-degraded result with a safe deterministic layout; never pass an invalid range to coerceIn or silently produce NaN/Infinity.
- One layout snapshot is consumed by Compose and GLES. No independent recomputation of photo/Orb/energy geometry in separate modules.
- Every layout change increments layoutRevision. Receipts from an old layout revision are rejected.

The previously observed Tab2OrbViewportRect.compute failure, where the coerceIn lower bound exceeded its upper bound, must be permanently fixed at the layout-allocation level. Swapping bounds or catching IllegalArgumentException without correcting the layout contract is not an acceptable fix.

## 6. Orb initialization and rendering contract

Use progressive readiness rather than one all-or-nothing gate:

- ORB_BASE_READY: shell, base material and required scene resources are ready.
- ORB_VOLUME_READY: real 3D volume has been decoded, uploaded and validated in the current GL context.
- ORB_COMPOSITE_READY: the Orb scene has actually been drawn/composited into the active framebuffer.

The base Orb should be allowed to render while optional/noncritical volume preparation is pending, provided the scene remains visually coherent. If the real 3D volume is required for the full Orb acceptance, do not report full Orb PASS until its actual draw receipt exists.

A volume initialization/upload/draw failure must be isolated and diagnosed. It must not automatically suppress independent WaterWorld shell/ecology rendering unless a real shared-resource dependency makes that unavoidable.

Required evidence:

- asset manifest and hash validation;
- decode result and dimensions;
- GL texture allocation/upload result;
- GL context epoch;
- volume draw call and result;
- sphere composite draw call and result;
- frame identifier and timestamp;
- resource release/recreation events.

A READY flag alone is not proof of a visible draw.

## 7. Orb → photo energy contract

Reuse TaskEnergyRibbonRenderer and the existing four energy streams where they satisfy the behavior. Do not create a parallel fake ray system.

Energy origin must come from the actual Orb geometry in the current RecognitionSceneLayoutSnapshot.

Energy destination must come from the actual photo frame boundary.

Required behavior:

- visible and traceable origin at the Orb;
- continuous travel from Orb toward the photo;
- clear contact at the photo boundary;
- contact light/refraction response;
- generation-scoped PHOTO_ENERGY_CONTACT receipt;
- stale photo/layout/context receipts rejected.

The energy path must visually and technically connect the Orb to the photo. A disconnected decorative line is not a pass.

## 8. Photo perimeter water-light contract

Reuse PerimeterWaterLightRenderer and the existing perimeter resource closure.

Preserve the four visual layers:

| Layer | Role |
|---|---|
| L1 | Ice-blue primary water-light body |
| L2 | Translucent emerald flow/film |
| L3 | Champagne-gold energy filaments |
| L4 | Irregular droplets, particles and contact highlights |

Required behavior:

- continuous perimeter coverage around the actual displayed photo frame;
- animated, irregular, non-static flow rather than a fixed border;
- independent phase, speed, width and intensity per layer;
- visible directional flow and changing energy concentration;
- stronger contact response where Orb energy arrives;
- stable circulation after activation;
- correct clipping and photo-frame geometry;
- no heavy neon outline or fixed HUD treatment.

Preserve the existing Tab2V22 material configuration as the R1 baseline. Do not perform broad material/brightness redesign in R1. Tune appearance in the perimeter phase using the frozen reference and the user's device feedback.

A perimeter is not ACTIVE merely because its renderer exists or its textures are loaded. It requires a real activation event and actual draw receipt.

## 9. Perimeter → fish energy branch contract

Reuse FishEnergyBranchGeometry and FishEnergyBranchRenderer where valid.

- Branch origin must be selected from an actually activated perimeter segment.
- Branch target must be a valid Anchor on the current real fish ContourData.
- The contour must be derived from the current real Mask and pass quality/identity checks.
- Geometry must use the same photo/layout coordinate mapping.
- Branch must be generation-, context- and layout-scoped.
- Branch arrival requires an actual geometry/draw receipt and a valid endpoint connection.

Branch appearance may be upgraded to multiple coherent layers:

1. translucent water-light envelope;
2. cyan/emerald moving body;
3. bright energy core;
4. irregular gold filaments;
5. restrained particles/refraction.

The branch must visually connect perimeter to fish contour. A fixed ray, unrelated particle stream or line that merely points toward the fish is not a pass.

## 10. Real fish contour and species reveal contract

Keep the existing real Mask → ContourData → FishContourGlowCanvas pipeline.

Required conditions:

- valid current Mask;
- valid closed contour geometry;
- correct source-photo coordinate mapping;
- valid perimeter/branch arrival;
- actual contour draw receipt;
- uninterrupted 1000ms contour stability;
- current RecognitionSession identity;
- valid classifier output.

Reveal condition:

**ContourStable(1000ms) AND ClassifierResultValid AND CurrentSessionIdentityValid.**

Classifier may finish early and its result may be cached. It must not reveal early.

If the classifier result is UNKNOWN or invalid, preserve that state; never substitute a random or fixed Chinese species name.

After reveal, complete the existing result handoff. Do not leave the app stuck on an intermediate screen.

## 11. Identity and receipt contract

Use the existing identity model if it already carries the required fields; otherwise extend it.

Every asynchronous event and receipt must be scoped by:

- taskId;
- sessionId;
- photoGenerationId;
- replayToken;
- glContextEpoch;
- layoutRevision;
- frameId or monotonic event timestamp where applicable.

Required logical receipts:

1. OrbBaseReadyReceipt
2. OrbVolumeUploadReceipt
3. OrbVolumeDrawReceipt
4. OrbCompositeDrawReceipt
5. OrbEnergyOutputReceipt
6. PhotoEnergyContactReceipt
7. PerimeterActivationReceipt
8. PerimeterDrawReceipt
9. FishEnergyBranchReceipt
10. FishEnergyArrivalReceipt
11. ContourDrawReceipt
12. ContourStabilityReceipt
13. SpeciesRevealReceipt
14. ResultHandoffReceipt

Receipts must report actual success/failure, owner, timestamp, identity and relevant resource/geometry revision.

Do not add redundant receipt classes if existing receipt types already provide equivalent verifiable evidence.

## 12. GL, Bitmap and memory lifecycle

- Tab2WaterWorldCanvas remains the only production GL host.
- Create, upload, draw and release GL resources on the GL thread.
- Decode/stage CPU-side resources off the GL thread where safe.
- FishMaskViewModel remains owner of the existing EXIF-corrected photo Bitmap.
- GL upload borrows the Bitmap through the existing owner/lease contract.
- Never decode the same selected photo URI again for Orb rendering.
- Never recycle a Bitmap while Compose or an upload task still owns a lease.
- Photo replacement/cancellation releases stale textures and invalidates old events.
- GL context loss increments context epoch and recreates required GPU resources.
- Pause/resume must not duplicate resources or jump the visual clock.
- Stage large resources progressively; avoid concurrent duplicate volume decode/upload.
- Retain Native Heap, PSS, Java Heap, GC and GPU resource diagnostics.
- A low-memory failure must produce a classified diagnostic and safe recovery/degradation path, not an unexplained crash or permanent spinner.

## 13. Diagnostics and evidence

Persist enough evidence to reconstruct each run:

- build commit SHA and APK SHA256;
- device/API/GPU/GLES identity when available;
- RecognitionSession identity;
- layout snapshot and revision;
- photo dimensions and display rectangle;
- Orb asset/decode/upload/draw receipts;
- WaterWorld pass receipts;
- Task Energy origin/contact receipts;
- perimeter activation/draw receipts;
- branch origin/target/arrival receipts;
- Mask/Contour quality and contour draw/stability receipts;
- classifier completion and species reveal;
- frame timing/FPS;
- Java Heap, Native Heap, PSS, GC and resource counts;
- Java/Kotlin crash, Native Crash, ANR and low-memory exit records.

Evidence ZIP must include actual run logs, manifests and SHA256SUMS. Do not fabricate GPU evidence from unit tests or static code inspection.

Failure categories must distinguish at least:

- LAYOUT_INVALID
- PHOTO_UPLOAD_FAILED
- ORB_BASE_FAILED
- ORB_VOLUME_DECODE_FAILED
- ORB_VOLUME_UPLOAD_FAILED
- ORB_VOLUME_DRAW_FAILED
- SPHERE_COMPOSITE_FAILED
- GL_CONTEXT_LOST
- ENERGY_OUTPUT_MISSING
- PHOTO_CONTACT_MISSING
- PERIMETER_NOT_ACTIVATED
- PERIMETER_DRAW_FAILED
- BRANCH_GEOMETRY_INVALID
- BRANCH_ARRIVAL_MISSING
- MASK_INVALID
- CONTOUR_DRAW_FAILED
- CONTOUR_STABILITY_RESET
- CLASSIFIER_RESULT_INVALID
- RESULT_HANDOFF_FAILED
- LOW_MEMORY_TERMINATION

## 14. Autonomous development route

Codex must pursue the final product outcome, not merely execute one bounded coding ticket.

Internal milestones:

### R1 — Real AI Orb display and unified layout

- inspect and repair the actual production layout conflict;
- unify Compose/GLES geometry;
- fix the invalid coerceIn interval at its source;
- recover WaterWorld base rendering;
- decode/upload/draw the real 3D volume;
- prove Orb composite draw with real receipts;
- preserve model, Mask, contour, Bitmap and existing energy/perimeter code;
- produce a signed Debug APK and diagnostics.

### R2 — Orb energy output and photo perimeter

- connect actual Orb energy origin to photo boundary;
- prove photo contact;
- activate L1–L4 perimeter flow;
- prove continuous perimeter drawing and receipt chain;
- calibrate materials only after the rendering path is active;
- produce a signed Debug APK and diagnostics.

### R3 — Perimeter-to-fish branch and real contour drawing

- use real active perimeter origin;
- connect to real current Mask/ContourData Anchor;
- implement/repair multi-layer branch;
- prove branch arrival;
- trigger existing real contour drawing;
- produce a signed Debug APK and diagnostics.

### R4 — Stable contour, species reveal and result handoff

- validate contour stability for 1000ms;
- join actual classifier output with current session identity;
- reveal actual Chinese species result;
- complete result handoff;
- prove cancellation, replay, photo replacement and failure recovery;
- produce final signed Debug APK and diagnostics.

These milestones are implementation order, not terminal stopping points. Completing R1, a document, a commit, CI, a test suite or an intermediate APK does not complete the Goal. Codex must continue to the final outcome unless a genuine external blocker prevents further work.

## 15. Autonomous analysis, planning, test and repair loop

For every work cycle:

1. Read this contract, the Goal document and AGENTS.md.
2. Fetch latest Main and inspect changes since the last verified checkpoint.
3. Inspect the current production call graph, runtime evidence, relevant tests and resource ownership.
4. Identify the highest-impact remaining blocker from observed evidence.
5. Write/update a concrete implementation plan with dependency order and measurable acceptance criteria.
6. Implement the smallest coherent change that advances the final goal.
7. Run targeted tests, relevant regression tests, compile, resource/model integrity checks and APK build.
8. If a test/build fails, inspect the actual failure, identify root cause, repair it and rerun. Do not merely report the failure and stop.
9. Review the final diff for scope, ownership, model preservation, resource changes and stale/duplicate code.
10. Commit to Main using ordinary fast-forward only after exact-head verification.
11. Verify Exact-HEAD CI and archive APK, SHA256, test reports and diagnostics.
12. Update the Goal progress ledger with completed criteria, remaining blockers, latest Main SHA and next action.
13. Continue to the next unresolved criterion. Do not ask the user to approve routine internal implementation decisions.

Do not repeat an identical failed attempt without changing the diagnosis or strategy. If the same failure persists, gather additional evidence, isolate a smaller reproduction and change the repair approach.

Pause only for a genuine external blocker such as unavailable credentials/permissions, unavailable required source assets, destructive ambiguity, an upstream service outage or a decision that only the user can make. Explain the exact blocker, evidence and smallest required user action. A normal code/test failure is not an external blocker; keep debugging and repairing it.

## 16. Testing and device-validation boundary

Codex must autonomously perform:

- Kotlin/Gradle compilation;
- unit tests;
- Robolectric/basic JVM tests;
- relevant deterministic integration/contract tests;
- negative tests for invalid layout, stale identity, context loss and resource lifecycle;
- model/resource hash validation;
- APK packaging and signature verification;
- GitHub Actions Exact-HEAD CI;
- diagnostic ZIP export validation.

For this Goal, do **not** make API36 Emulator/Hosted API36 testing or automated visual testing a prerequisite. Do not claim either has passed.

The user performs real-device installation and visual acceptance on the HUAWEI CMS-AL20 / Android 16 device. Each APK must be accompanied by install/build identity, SHA256, test summary and a reliable diagnostics export path. If the user returns a device log/video, Codex must use it as new evidence, identify root cause, repair and repeat.

Codex must not mark final visual acceptance as PASS based only on unit tests, code inspection, static screenshots or a successful APK build.

## 17. GitHub and delivery guardrails

- Repository: pan277942135/Fish-Mask-Demo only.
- Branch: main only.
- Fetch latest Main before changes and before every push.
- Never force-push or overwrite remote history.
- Do not create branches/PRs unless the user explicitly changes the single-Main rule.
- Do not commit secrets, tokens, signing credentials or private user data.
- Use the available authenticated GitHub connection or configured noninteractive credentials; never ask the user to paste a token into chat.
- If credentials fail, diagnose the credential path once and stop only if write permission is genuinely unavailable. Do not repeatedly generate device codes when a valid connection/credential should be used.
- Preserve unrelated user changes.
- Build and verify APK from the exact committed Main SHA.
- Record APK SHA256, size, application ID, version, signing fingerprint, CI run and Artifact ID.
- Keep delivery artifacts retrievable; do not rely only on ephemeral local paths.

## 18. Final completion criteria

The Goal is COMPLETE only when all of the following are true:

### Product behavior
- Real Orb shell/ecology is visible.
- Real 3D fluid volume is uploaded and drawn.
- Energy visibly and technically originates from Orb.
- Energy contacts the actual displayed photo.
- L1–L4 perimeter is continuously activated and drawn.
- Energy branches from the live perimeter to the real fish contour.
- Real contour drawing is triggered by branch arrival.
- Contour is stable for 1000ms.
- Actual classifier result is revealed in Chinese.
- Result page handoff completes.
- Cancellation, replay, photo replacement and lifecycle recovery do not leave stale or stuck sessions.

### Engineering evidence
- Relevant basic tests pass.
- Exact-HEAD CI passes.
- Production models and protected assets remain intact.
- No unresolved P0 blocker remains.
- Runtime receipts prove the complete chain; unit tests are not substituted for runtime evidence.
- Final APK is built from the exact Main SHA, signed, hash-verified and downloadable.
- Evidence ZIP and final report are available.
- User's real-device visual acceptance is explicitly recorded. Until the user supplies that acceptance, report DEVICE_QA_PENDING rather than claiming full product PASS.

The final report must distinguish PRODUCT_IMPLEMENTED, SOFTWARE_TEST_PASS, DEVICE_QA_PENDING and FINAL_ACCEPTED. Never collapse these states into one PASS.

**Final objective: deliver a real, stable, end-to-end AI fish identification experience, not a collection of partially completed modules.**
