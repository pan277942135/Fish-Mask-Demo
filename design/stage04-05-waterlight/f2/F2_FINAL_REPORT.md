# F2 V1.1 Final Report — Current Checkpoint

**State:** `IN_PROGRESS / PARTIAL`. The local Debug APK is only a pre-commit structural diagnostic; the exact-Main Actions APK and evidence artifact are pending.

**Starting Main SHA:** `cb97d468c5e87db262c55b6ea753272c003cb045` on `main`. Product Source SHA and any documentation closeout SHA will be recorded separately after Actions artifacts are available.

## Stage status

| Stage | Implementation | Evidence status |
|---|---|---|
| F2.0 source audit and reference ROI | Root causes recorded; ten ROIs and atlas generated from the supplied composites | Source analysis passes; flattened material ground truth is unavailable |
| F2.1 independent geometry | Production B02–B10 compiler/mapper/mesh route implemented; B05/B06 use F0.2 candidates | Local geometry tests pass; live GPU receipts pending |
| F2.2 layered optics | B15 coverage, B13 flow, B14 normal, B17 LUT, B16 event blooms and refraction wired | Static contract passes; GPU contribution validation pending |
| F2.3 nonlinear motion | Existing controller consumes versioned F2 timing profile | Local controller tests pass; measured runtime intervals pending |
| F2.4 Visual Inspector | Debug-only production-renderer panel, capture/profile and JSON exporters implemented | Local compile/tests pass; device UI evidence pending; alpha-only contribution PNG remains unimplemented |
| F2.5 regression | 119 JVM/Robolectric tests and 7 Python regressions pass; assets/contracts pass | Exact-head hosted API36 tests pending |
| F2.6 ARM64 delivery | Opt-in ARM64 package and APK inventory verifier implemented | Local diagnostic APK passes inventory; exact Main Actions artifact pending |

## Unresolved hard gates

- Exact-head API36 hosted model/classifier, production full-flow, GLES and visual evidence.
- Actual reference-to-runtime comparisons and GPU resource ablations.
- Frame time, native/graphics memory and GL lifecycle evidence.
- Transparent waterlight contribution PNG and separate source/mapped overlay export.
- User review on HUAWEI CMS-AL20 / Android 16 (`USER_DEVICE_QA_PENDING`).

No high-fidelity or complete PASS is claimed until measured runtime evidence is present. See `F2_GATE_RESULTS.json` for per-gate states.
