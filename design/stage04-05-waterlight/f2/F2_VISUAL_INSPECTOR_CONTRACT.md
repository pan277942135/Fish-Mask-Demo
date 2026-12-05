# F2 Waterlight Visual Inspector Contract

**Implementation:** Debug build only. The panel is in `RecognitionSceneScreen` and enters on long-press of the result photo. The path is `RecognitionSceneScreen` → `Tab2WaterWorldCanvas` → `Tab2WaterWorldSceneRenderer` → the production `PerimeterWaterLightRenderer`. It creates no second GLES host or production state machine. The render-only progress override is suppressed from formal perimeter receipt collection.

## Implemented controls

- Independently toggle B02–B10 meshes and B11–B18 texture/resource gates; view current B18 composite order, geometry fingerprints, vertex counts, photo bounds, activation arc and Mask branch anchor.
- Toggle the production shader's normal, magenta geometry and alpha heatmap modes, wireframe, and P01–P08 material passes.
- Adjust main and secondary width, water/emerald/gold alpha, refraction, normal, flow speed, Fresnel, local stretch, droplet density, local bloom and left/right phase offset within the ranges declared in the panel.
- Play/pause the isolated preview, step at 1/60 of the two-second debug timeline, choose progress and named phases, and play at 0.25×–2×.
- Restore production defaults, apply preview settings, export a versioned Profile JSON to the clipboard and document picker, and load a Profile JSON only when schema, source SHA, contract revisions, resource IDs, shader mode and every parameter are valid. Out-of-range or incompatible profiles are rejected.
- Export the current GLES surface PNG through PixelCopy with a companion metadata JSON. Export render-only Motion Snapshot, Mesh Statistics and Material Binding JSON. Screenshot metadata labels the render as `DEBUG_INSPECTION`, records source SHA, renderer/device/session identity and explicitly sets `businessEvidence=false`.

## Evidence and limits

- `Current Frame PNG` captures the existing GLES surface. `Wireframe PNG` first enables the renderer's mesh wireframe. `Resource Isolation PNG` captures the currently enabled B02–B10 set; disable other mesh IDs before capture to isolate one resource.
- PNG and JSON exports are user-triggered; there is no dedicated artifact ZIP exporter inside the Inspector. The app's existing diagnostics ZIP remains a separate production/runtime evidence channel.
- **Transparent Waterlight Contribution PNG is not implemented.** PixelCopy captures the surface composite, not an alpha-only FBO. It must not be described as transparent-contribution evidence.
- Motion Snapshot currently records selected progress and playback speed; it does not independently freeze a material phase. Mesh statistics report only meshes actually present in the latest runtime status; an empty map is `NOT_AVAILABLE`, not zero geometry.
- The mapped control-point overlay and wireframe are debug views. The panel does not provide a separate source-versus-mapped control-point overlay export.
- Inspector captures cannot prove real Orb contact, inference, Mask creation, production propagation, visual contribution, or Result Handoff. GPU framebuffer ablation, shader visual contribution, performance and reference-to-render ROI comparison remain pending a captured runtime run.
- Release builds hide the entry and render controls behind `BuildConfig.DEBUG`.
