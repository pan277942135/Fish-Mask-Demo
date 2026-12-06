# F2 GPU Performance and Lifecycle Report

## Implemented source path

- Nine F2 mesh buffers are rebuilt when photo/layout geometry changes and uploaded with `GL_STATIC_DRAW`; the same buffers are reused between frames.
- Meshes, Stage04–05 textures, shader programs and particle buffers are released from the existing renderer's GL-thread lifecycle. `WATERLIGHT_MESH_RELEASED` now records the last valid identity when a mesh is deleted.
- The renderer publishes current mesh IDs, fingerprints, vertex counts and material IDs to its existing runtime status. It checks GL error after the complete perimeter draw in the scene host.
- GPU memory values available through the runtime status remain estimates. No estimate is presented as driver-reported memory.

## Measurements

| Metric | Result |
|---|---|
| P50/P95/P99 frame time | NOT_MEASURED |
| F2 mesh build time / rebuild count | Runtime breadcrumbs available; NOT_CAPTURED |
| CPU submission time | NOT_MEASURED |
| GPU time | NOT_MEASURED; no reliable timer-query result |
| Draw calls / vertices | Source instrumentation and latest runtime-status fields implemented; API36 capture pending |
| Native heap / graphics memory | NOT_CAPTURED for F2 |
| GL error | Host check implemented; API36 evidence pending |
| Context loss / pause-resume / repeated selection lifecycle | Source lifecycle retained; F2 hosted/device evidence pending |

No claim of 30/60 FPS or hardware lifecycle success is made. The next action is the existing hosted API36 workflow and its collected frame/receipt artifacts; device-specific performance remains a user-device check.

## Exact-head API36 baseline — Main `a707a5f`

Run `47508853297` captured the full-flow emulator at 1080×2400, API36, with the Mesa llvmpipe software GLES renderer. The runtime diagnostics recorded 24 continuous perimeter frames over 3.661s and 80 frames over 17.313s. This is an observed hosted renderer cadence, not CMS-AL20 GPU performance. The API36 visuals job retained native 1080×2400 display size and density 420, but its GLES renderer was also llvmpipe.

Usable P50/P95/P99 frame-time percentiles, current-derivative mesh build time, current mesh rebuild count, and GPU-specific memory remain `NOT_CAPTURED`. Do not use the software-renderer timing as a 30/60FPS product pass or as a hardware performance regression baseline.

## Exact Main `ed6b7e1` API36 native checkpoint — Actions `47663114698`

- Native display: 1080×2400, density 420; renderer: Android Emulator GLES translator over Mesa llvmpipe.
- Production perimeter sequence: 25 frames, 12.955 seconds wall time, logical flow 1.2–3.6 seconds. Production flow instrumentation reports a 888,599 ms hosted run including frame-gated screenshot capture and Inspector controls.
- No hardware frame-time percentile was collected; `P50/P95/P99`, GPU timer-query duration, driver-reported GPU memory and repeated target-device lifecycle remain `NOT_MEASURED`.
- Do not treat the llvmpipe cadence as CMS-AL20 performance. F2-G12 remains PARTIAL; target-device frame-time and lifecycle review remains user-owned.
