# Existing production implementation reuse

| Production responsibility | Reused implementation | F1 change / runtime evidence |
|---|---|---|
| Single scene and GLES host | Tab2WaterWorldSceneRenderer, existing GLSurfaceView | Coordinated material loading and release/contact/perimeter/branch receipts in the same scene. No second Activity or Scene. |
| Orb and motion clock | WaterWorldStaticRenderer, WaterWorldMotionRuntime, Orb volume/composite receipts | Preserved Orb kernel, layout, environment and clock. |
| Orb-to-photo energy | TaskEnergyController, TaskEnergyTimelineAdapter, TaskEnergyRibbonRenderer | Connected A-group material resources to existing Task Energy; actual OrbEnergyOutputReceipt recorded. |
| Photo boundary | PhotoFrameGeometry, PerimeterArcLengthTable | Existing PerimeterWaterLightRenderer consumes B-group materials and propagates bilaterally on live photo geometry. |
| Fish branch geometry | FishEnergyBranchGeometry and FishContourGlowCanvas live Bezier/Contour identity | Kept activated perimeter source, photo transform, Mask quality gate, session identity and real contour anchor. Arrival error 0 px. |
| Fish branch renderer | FishEnergyBranchRenderer | Updated the existing owner to receipt-v2 water trace, independent gold filament, path droplets and arrival spark. |
| Recognition and result | Existing YOLOX, SlimSAM, TFLite, contour stability, Chinese reveal and Result handoff | Model files, parameters and parallel strategy unchanged. Real four-photo classifier and production handoff passed. |
| Diagnostics | RuntimeBreadcrumbStore and existing ZIP export | Resource consumption and Stage events exported with current identity; emulator ZIP had 34 validated files. |

R06 remains unresolved and is not claimed as an authored runtime asset. Fish path source is LIVE_CONTOUR_DERIVED. The original B05/B06 interior geometry is not packaged; admitted revised candidates are used only as left/right perimeter lanes.
