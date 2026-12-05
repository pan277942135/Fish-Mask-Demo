# F2 V1.1 Final Report — Active Repair Checkpoint

**Status:** `F2_V11_PARTIAL_WITH_CHECKPOINT_APK` (not a visual or final-delivery pass).

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045`

**Latest exact-hosted product SHA:** `63e96fb868906b09f23e1edf3913ff5331363091`

**Branch:** `main`

**Latest hosted run:** [47539370678](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47539370678)

The exact-head Basic/JVM/ARM64 build, API36 four-photo classifier, production R1–R4 full flow, and evidence packaging passed. The real `preset_snakehead` session reached `snakehead` / `黑鱼` Result Handoff; its 169,601-byte diagnostics ZIP passed entry verification. The native Inspector successfully exercised B02 and P01 toggle round trips and selected Wireframe, then failed while scrolling to `Complete`. Its clipped bounds show the preset is horizontally absent from the panel. Source inspection found the seven progress presets were split into lists but placed in one `Row`, so later controls overflow. A local repair now creates one Compose Row per chunk and mirrors Inspector outputs to a shell-owned public path before Android test cleanup. Exact-head validation is pending.

The production perimeter is still visually weak: native KF02 mean local luma delta `4.1043`, only `8.47%` of edge probes reach delta `10`, and the contact sheet shows a faint narrow line rather than the reference's broad layered water, separate ribbons, corner loops, and glints. The test stopped before GPU framebuffer ablations, so material/mesh pixel contributions are still unmeasured. `F2-G11` remains `FAIL`; no overall PASS is claimed.

The exact `63e96fb` checkpoint ARM64 APK is signed and model-verified (artifact `15940927489`, 100,002,568 bytes, SHA256 `656e19563c90b0fa1088b2714940803d8ecb9365b9e10516fb570ff0640c438a`). It predates the Inspector layout and evidence-retention repair and is not the final user delivery build.

## Stage status

| Stage | Implementation / evidence | State |
|---|---|---|
| F2.0 source audit and reference ROI | Source root causes, ten measured ROIs, and atlas exist; flattened references do not reveal unique alpha/IOR values. | PASS for audit; visual calibration ongoing |
| F2.1 independent geometry | B02–B10 submit distinct production mesh ranges and fingerprints; current output remains a thin frame. | PARTIAL; mapped overlays and isolated pixel contributions pending |
| F2.2 layered optics | GLES shader/material passes are connected; exact native edge contrast remains weak and GPU ablations have not run. | PARTIAL |
| F2.3 nonlinear motion | Production controller emits real events and the runtime receipt chain passes; target interval and propagation tuning remain. | PARTIAL |
| F2.4 Inspector | B02/P01 and Wireframe controls worked. `Complete` overflowed because the preset chunks shared one Row; a real two-row layout and durable artifact export are in the working tree. | PARTIAL; exact-host validation pending |
| F2.5 production regression | Exact Main `63e96fb` Basic/JVM/ARM64, four-photo classifier, and production R1–R4 pass. Native Inspector fails before ablations. | PARTIAL |
| F2.6 ARM64 delivery | Signed exact-source ARM64 checkpoint APK is verified. | PARTIAL; rebuild after visual repair and final evidence gates |

## Exact API36 visual evidence

- Emulator: API36 `sdk_gphone64_x86_64`, 1080×2400, density 420, Mesa llvmpipe.
- Native job confirms all B02–B10 mesh IDs and nine distinct geometry fingerprints.
- KF02 diagnostics: coverage `0.906280`, longest unlit arc `0.045671`, mean local luma delta `4.104307`, and `8.47%` of samples at delta 10. Coverage values are diagnostic only; the contrast and manual image still fail the F2 high-fidelity objective.
- Production flow reached Result Handoff on session `sess_1_1_2`; three photo sessions, replay identity, cancellation reset, contour evidence, Orb/perimeter/branch receipts, and diagnostics export passed.
- Production diagnostic ZIP: 169,601 bytes; SHA256 `9dcaafb17df7a06dbd101439996953e8227905d0e9dac1690c000ef4f17aea17`; all listed entries verified.
- Visual and Inspector evidence artifact: [run 47539370678 artifact 15940564643](https://github.com/pan277942135/Fish-Mask-Demo/actions/runs/47539370678/artifacts/15940564643). Inspector stopped before GPU ablations.

## Current implementation actions

1. Compile and exact-head API36 validate the progress-row layout and shell-owned Inspector artifact export.
2. Complete framebuffer ablations for B15 zero coverage, B13/B14/B17, B12, each B02–B10 mesh, and every material pass.
3. Inspect wireframe/control-point and ablation captures; use measured pixel contributions to correct production geometry/material appearance.
4. Rework and measure Orb-to-photo propagation intervals while preserving real controller/receipt causality.
5. Repeat exact-head API36 full flow and native visual gate, then rebuild and publish the final ARM64 Debug APK and evidence ZIP.

`F2-G11` remains `FAIL` until the measured reference gap is repaired. `F2-G15` remains `USER_DEVICE_QA_PENDING` for HUAWEI CMS-AL20 / Android 16 and is tracked separately. Issue #2 remains open.

Historical exact-head checkpoints and their original evidence follow.

## Historical execution update — Main e91d59e, clipped Inspector target bounds

Exact-head Actions run `47530462353` tested Main `e91d59e`. Basic/JVM/APK, four-photo API36 classifier, and API36 production full-flow jobs passed. The classifier detected and classified all four real photos with the locked TFLite SHA. The production flow exported a verified 34-file diagnostic ZIP (SHA256 `5bf36915a0d3d87c78f15011bf533c07446f2d99f0e5e6ea938962112f46dc8c`), reached the real `黑鱼` result and committed Result Actions, and passed three photo sessions, replay identity, and cancellation cleanup.

The native visual job failed after 117.7 seconds in the Inspector test. The failure report records root `1080×2400`, panel viewport `Rect(240,26,1054,2374)`, and `Wireframe` clipped bounds `Rect.Zero`; no framebuffer ablations ran. The same API36 run's KF02 metrics are coverage `0.9068`, longest unlit arc `0.0457`, mean local luma delta `4.1043`, and `8.47%` at luma delta 10. The independent B02–B10 IDs and nine distinct fingerprints are present, but the production image remains visually weak; legacy border coverage is diagnostic only. The exact `e91d59e` checkpoint APK is signed ARM64-only, 100,002,568 bytes, SHA256 `5c13832ac7ccea9cf8f471d80eee5ef823b6e02464aa5be1a52fd5d08d1a6c88`.

The current local fix keeps full-screen root-coordinate gestures, reads the target's `positionInRoot` and `size` when clipping zeros `boundsInRoot`, and retains an explicit header/footer fallback only when the target has no layout size. Local AndroidTest compilation, F2 runtime-contract verification, JSON parsing and `git diff --check` pass. The exact-host retry is pending. The visual Inspector changes are test-only; production selection, inference, GLES rendering, materials and layout were not changed. `F2-G09`, `F2-G10`, `F2-G11`, and final `F2-G14` remain incomplete; `F2-G15` remains `USER_DEVICE_QA_PENDING`.


## Main `a707a5f` hosted checkpoint and current implementation revision

The hosted real-model classifier and full R1–R4 flow passed on a707. The visual Inspector UI test failed at a stale B02 initial-state assertion. The captured photo perimeter remains a thin pale-cyan frame and still fails F2 high fidelity. The current implementation revision contains F2.1-reference-derived B02–B10 SVGs, coordinate correspondence, bounded B05/B06 accents, source-to-GPU mapping checks, Inspector state/assertion repair and MediaStore artifact export. It also records controller-generated motion milestones on the existing scene clock. The 124-test JVM/Robolectric suite, geometry regression and AndroidTest Kotlin compilation pass locally. These current derivatives and milestone records have not yet run on API36; no new visual or motion-timing pass is claimed.

Next action: run the existing exact-head KVM/API36 workflow, inspect the new production frame, Inspector screenshots and motion milestones, then repair each confirmed visual or runtime defect.


## Historical exact-head checkpoint — Main 5a0e011, run 47533788302

The exact Main run passed Basic/JVM/ARM64 packaging, four-photo real-model classification, and the production same-session R1–R4 flow. Production and native visual jobs each exported an independently verified 34-file diagnostics ZIP. The production result was snakehead / 黑鱼; the same runtime identity carried Orb readiness/contact, 85 perimeter-flow frames, real contour branch, accepted contour stability, and Result Handoff. The exact-head APK is signed arm64-v8a only, 100,002,568 bytes (artifact 15939305089, SHA256 74a758633d33c491cbfdf91ce4b27c04899d51b5b010fc115bb603273c499b32).

The native visual job still fails in Inspector before GPU ablations: Wireframe remained unselected at visible bounds (266,42)-(450,126)px. The KF02 contact sheet remains a faint narrow perimeter (mean local luma delta 4.1043; 8.47% at delta 10). The generic screenshot analyzer PASS is limited to its layout/background/motion checks and is not F2 high-fidelity acceptance. The local direct-semantics-action, safe-area, screenshot-on-failure test repair passes AndroidTest Kotlin compilation but awaits exact-host validation. F2-G09/G11/G14 remain incomplete, and no overall PASS is claimed.

## Historical exact-head checkpoint — Main b75441b, run 47537001748

The exact-head run passed Basic/JVM/ARM64 packaging, four-photo model classification, and production R1-R4. Its production receipt chain reached snakehead / 黑鱼, accepted 1.417s contour stability, recorded 82 perimeter-flow frames and committed Result Handoff. The 34-entry production diagnostics ZIP is verified. The signed ARM64-only checkpoint APK is 100,002,568 bytes (artifact 15940231383, SHA256 45c8115d3df84c07668d9ace9052df3ac6af3c629f036da1545d53855f9605ae).

The native visual job fails in Inspector setup before framebuffer ablations. B02 toggles successfully; scrolling to P01 stopped at y=2310-2374px, short of the safe area. Wireframe was not reached. The luma metrics and contact sheet still show a faint outline, so F2 high fidelity remains FAIL. The new local slow-drag helper compiles and saves a screenshot on future scroll failure; it needs an exact-head KVM retry. F2-G09/G11/G14 remain incomplete. No overall PASS is claimed.
