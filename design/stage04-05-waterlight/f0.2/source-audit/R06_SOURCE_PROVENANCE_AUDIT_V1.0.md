# R06 Source Provenance Audit V1.0

## Search scope and provenance

- Fish-Mask-Demo Main baseline: `9a0638ad85c397bbf8eb94587b8d84e2f060a872`; searched current production assets/source, the Fish-Mask Git history, F0.1 resource package contents and F0.1 provenance reports. The production asset search finds Orb Resident assets/contracts but no authored photo-perimeter-to-fish R06 route.
- AI-Orb-Demo was inspected read-only at exact commit `35f5e735d1ba2570968447ece20ffed60d2a0069` in `/tmp/fish-mask-f0_1-source-audit`; that checkout reports the exact detached HEAD and a clean status.
- Its `AIOrbOrbitRibbons.kt` defines five `Vec3` Orb-local Resident ribbons: C01, G01, G02, A01 and A02, with independent 4400/6100/5300/3700/2900 ms periods. They orbit/overlap the Orb and have front/back depth. They are not photo-to-fish paths. `AIOrbScene.kt` separately owns the Orb-to-photo task-energy pass; that pass also does not end at a fish contour.
- Fish-Mask Main has no active production `AIOrbScene` callsite. The integrated owner is the single `Tab2WaterWorldCanvas` / `Tab2WaterWorldSceneRenderer`, with `WaterWorldStaticRenderer` / `OrbFluidVolumeRenderer`, `TaskEnergyRibbonRenderer`, `PerimeterWaterLightRenderer` and the live branch geometry.
- A14 is an Orb-to-photo path family. B01–B10 are photo-local geometry. Neither is an authored photo-to-fish R06 asset. The existing `FishEnergyBranchGeometry` is live geometry generated from a current perimeter receipt and true closed contour; it must retain a separate source identity.

## Finding

**`R06_ASSET_UNRESOLVED`.** No original photo-to-fish R06 path asset was located in the searched authorities. Do not rename C01/G01/G02/A01/A02 or A14/B paths to R06. The requested route does not depend on an authored R06 if the actual Main live branch geometry passes the reuse review.
