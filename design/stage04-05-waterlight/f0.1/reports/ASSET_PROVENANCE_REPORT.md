# Asset Provenance Report

## Revisions

| Repository | SHA | Access result | Role |
|---|---|---|---|
| `pan277942135/Fish-Mask-Demo` | `e51f08c0a164c797f51a7efcb9f18c2c5427e273` | Main start revision | Production owner/source audit |
| `pan277942135/AI-Orb-Demo` | `35f5e735d1ba2570968447ece20ffed60d2a0069` | Exact commit object fetched, `git cat-file -t` returned `commit`; detached checkout confirmed | Read-only historical asset audit |

No source repository or production asset was modified.

## Orb / R06 provenance

The exact AI-Orb commit contains `app/src/main/java/com/example/orb/scene/AIOrbScene.kt`, `AIOrbOrbitRibbons.kt`, `AIOrbEnergyHighlights.kt`, `AIOrbParticles.kt`, and task `TaskEnergyRibbonRenderer`/`PerimeterWaterLightRenderer`. `AIOrbScene` has a real task-energy pass from Orb top to photo bottom as well as Orb highlights/particles. `AIOrbOrbitRibbons` defines five Orb-local `Vec3` residents C01, G01, G02, A01 and A02 with independent periods 4400, 6100, 5300, 3700 and 2900 ms. Their source path arrays are `c01Points`, `g01Points`, `a02Points`, `a01Points` and `g02Points`; they are open paths around/over the Orb with BACK/FRONT depth, not photo-perimeter → fish-body routes. The source does not establish the requested 350–450 ms path extension and 690–950 ms local retraction behavior for a photo-to-fish path.

Fish-Mask Main has no production `AIOrbScene.kt` / active `AIOrbOrbitRibbons` callsite. Its current integrated owner is `Tab2WaterWorldCanvas` → `Tab2WaterWorldSceneRenderer` → `WaterWorldStaticRenderer`, with `OrbFluidVolumeRenderer` for Orb volume, `TaskEnergyRibbonRenderer` for task release, and `PerimeterWaterLightRenderer` for perimeter draw. Main contains `WaterWorldResidentContractV1` and separate geometry/asset bindings for five Orb residents. Main's `FishEnergyBranchGeometry` creates a path from active photo-perimeter progress to a true closed contour; it is a separate live geometry system, not the source R06 path. Therefore the Stage 05 R06 source is `ASSET_UNRESOLVED`.

## WaterWorld / plants / caustics

- `WaterWorldStaticRenderer` owns the WaterWorld render graph. The graph contains distinct BACK and FRONT resident passes and separate far/near ecology passes. They remain separate scene geometry and are not flattened into a new image.
- Environment plant textures `plant_left.png` / `plant_right.png` use separate meshes and multiple draw bindings in `05_FAR_ECOLOGY` and `08_NEAR_ECOLOGY`. Their scene-graph motion IDs use `STATIC_T0`; no independent runtime sway/parallax claim is made here.
- Environment caustics use `water_world_v2_1/01_REUSED_ASSETS/04_WATER/caustics/caustics_height.png`, the `CAUSTICS` shader/draw binding in `06_LIGHTING`, and the WaterWorld motion phase. Orb-internal caustics separately use `orb_v3/optics/caustics.webp` in the Orb volume optics.
- F0 B16 local L8 bloom fields are local optical controls and do not substitute for either existing caustics asset.

## Provenance rule for the next phase

Preserve the existing scene and asset owners. F0 A/B SVGs and textures remain design-only until reviewed and bound through the existing `PerimeterWaterLightRenderer` owner. Do not import a parallel AIOrbScene, duplicate the Orb core/shell, duplicate WaterWorld, repaint plants, or create substitute R06 paths. Resolve R06 and the B05/B06 route mismatches with traceable sources before enabling `PATH_TO_FISH`.
