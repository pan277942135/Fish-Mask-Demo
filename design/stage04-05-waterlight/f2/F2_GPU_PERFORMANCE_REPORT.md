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
