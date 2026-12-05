# F2 Waterlight Visual Inspector Contract

**Implementation:** Debug build only. The panel is in `RecognitionSceneScreen` and enters on long-press of the result photo. The path is `RecognitionSceneScreen` → `Tab2WaterWorldCanvas` → `Tab2WaterWorldSceneRenderer` → the production `PerimeterWaterLightRenderer`. It creates no second GLES host or production state machine. The render-only progress override is suppressed from formal perimeter receipt collection.

## Implemented controls

- Independently toggle B02–B10 meshes and B11–B18 texture/resource gates; view current B18 composite order, geometry fingerprints, vertex counts, photo bounds, activation arc and Mask branch anchor.
- Toggle the production shader's normal, magenta geometry and alpha heatmap modes, wireframe, source (red) and mapped (cyan) control points, and P01–P08 material passes.
- Adjust main and secondary width, water/emerald/gold alpha, refraction, normal, flow speed, Fresnel, local stretch, droplet density, local bloom and left/right phase offset within the ranges declared in the panel.
- Play/pause the isolated preview, step at 1/60 of the two-second debug timeline, choose progress and named phases, freeze material phase independently from geometry progress, and play at 0.25×–2×.
- Restore production defaults, apply preview settings, export a versioned Profile JSON to the clipboard and document picker, and load a Profile JSON only when schema, source SHA, contract revisions, resource IDs, shader mode and every parameter are valid. Out-of-range or incompatible profiles are rejected.
- Hide the Inspector panel while retaining the selected geometry/material profile and `DEBUG_INSPECTION` render mode for unobstructed production-renderer captures; reopening uses the existing long-press entry. Hiding does not switch to the production timeline or collect formal receipts. `Close` exits inspection and restores defaults.
- Export the current GLES surface PNG through PixelCopy, the transparent waterlight contribution through a request-only RGBA8 FBO pass of the production perimeter renderer, and a source-versus-mapped control-point surface overlay. Each PNG has a companion metadata JSON. Export render-only Motion Snapshot, Mesh Statistics and Material Binding JSON. Screenshot metadata labels the render as `DEBUG_INSPECTION`, records source SHA, renderer/device/session identity and explicitly sets `businessEvidence=false`.

## Evidence and limits

- `Current Frame PNG` captures the existing GLES surface. `Wireframe PNG` first enables the renderer's mesh wireframe. `Resource Isolation PNG` captures the currently enabled B02–B10 set; disable other mesh IDs before capture to isolate one resource. If progress is zero, capture actions move the render-only preview to 50% so the mesh is visible.
- `Transparent Contribution PNG` clears a temporary RGBA8 target, draws the same production B02–B10 meshes/materials through `PerimeterWaterLightRenderer`, and reads the alpha-bearing result. It omits the scene-color refraction sample, records that omission in metadata, and never mutates production receipts or draw statistics.
- Each independent ribbon carries its authored curve coordinate `s` and cross-section coordinate `u`. B13 flow and B14 normal sample phase-shifted local `(s,u)` material UVs. B15 is authored as a full rounded photo-frame mask: the live, unclamped photo-frame UV maps the frame to the B15 main-mask centerline, while each lane keeps its authored inset. The texture's zero texels remain zero body coverage. B17 uses live perimeter arc coordinates and B16 uses the event-local ribbon tile. The transparent target accumulates straight-alpha shader output into premultiplied framebuffer color.
- `Control Point Overlay PNG` draws authored source controls in red and photo-mapped runtime controls in cyan over a surface capture. Both are generated from the loaded compiled SVG path and live mapped mesh.
- PNG and JSON exports are user-triggered; there is no dedicated artifact ZIP exporter inside the Inspector. The app's existing diagnostics ZIP remains a separate production/runtime evidence channel.
- The contribution FBO is a diagnostic pass; it does not provide the photo background required to judge refraction quality. `refractionIncluded=false` is explicit.
- Motion Snapshot reports selected progress, playback speed and optional fixed material phase. Mesh statistics report only meshes actually present in the latest runtime status; an empty map is `NOT_AVAILABLE`, not zero geometry.
- Control-point overlays and wireframes are debug views, not production receipts.
- Inspector captures cannot prove real Orb contact, inference, Mask creation, production propagation, visual contribution, or Result Handoff. The exact-head API36 production run verifies the real R1–R4 receipt chain, but the current post-render UV repair still needs a new API36 capture before B15 visual contribution, framebuffer ablation, performance and reference-to-render ROI comparison can pass.
- Release builds hide the entry and render controls behind `BuildConfig.DEBUG`.
