# RESOURCE MATERIAL BINDING MATRIX V1.0

Source baseline: `9a0638ad85c397bbf8eb94587b8d84e2f060a872`. Exact F0 files are design-pack assets; none is loaded from `app/src/main`.

The existing Main renderer named below is the intended single owner/consumer. `CONTRACT_DEFINED_RUNTIME_PENDING` means the contract is defined; it does not claim runtime integration.

| ID | Source file(s) | Slot | Consumer | Render owner | State | Role / disposition |
|---|---|---|---|---|---|---|
| A01 | source/orb-energy-release/config/A01_emitter_contact_anchors.json | `stage04.anchor_resolution` | Tab2WaterWorldSceneRenderer → TaskEnergyController / TaskEnergyRibbonRenderer | Tab2WaterWorldSceneRenderer / TaskEnergyController | `CONTRACT_DEFINED_RUNTIME_PENDING` | Control configuration; never a visible layer |
| A02 | source/orb-energy-release/geometry/A02_main_energy_stream.svg | `orb_energy.main_ribbon_geometry` | TaskEnergyRibbonRenderer | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible cubic ribbon path |
| A03 | source/orb-energy-release/geometry/A03_secondary_ribbon_left.svg | `orb_energy.secondary_left_geometry` | TaskEnergyRibbonRenderer | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible cubic ribbon path |
| A04 | source/orb-energy-release/geometry/A04_secondary_ribbon_right.svg | `orb_energy.secondary_right_geometry` | TaskEnergyRibbonRenderer | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible cubic ribbon path |
| A05 | source/orb-energy-release/geometry/A05_gold_energy_filament.svg | `orb_energy.gold_filament_geometry` | TaskEnergyRibbonRenderer | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible hairline cubic path |
| A06 | source/orb-energy-release/sprites/A06_energy_particle_atlas_4x4.png | `orb_energy.particle_atlas` | TaskEnergyRibbonRenderer particle-material adapter | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Transparent RGBA sprite atlas; visible only as placed sprites |
| A07 | source/orb-energy-release/sprites/A07_water_droplet_atlas_4x2.png | `orb_energy.droplet_atlas` | TaskEnergyRibbonRenderer particle-material adapter | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Transparent RGBA sprite atlas; visible only as placed droplets |
| A08 | source/orb-energy-release/textures/A08_source_glow_mask_rgba.png | `orb_energy.source_glow_mask` | TaskEnergyRibbonRenderer | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGBA optical mask input |
| A09 | source/orb-energy-release/textures/A09_photo_contact_glow_mask_rgba.png | `orb_energy.photo_contact_glow_mask` | PerimeterWaterLightRenderer contact pass | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGBA optical mask input |
| A10 | source/orb-energy-release/textures/A10_energy_flow_map_rgb.png | `orb_energy.flow_map` | TaskEnergyRibbonRenderer shader material | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGB shader input: direction R/G, strength B |
| A11 | source/orb-energy-release/textures/A11_water_normal_map_rgb.png | `orb_energy.normal_map` | TaskEnergyRibbonRenderer shader material | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGB tangent-space shader input |
| A12 | source/orb-energy-release/textures/A12_energy_alpha_mask_l.png | `orb_energy.coverage_mask` | TaskEnergyRibbonRenderer shader material | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Single-channel L8 shader coverage input |
| A13 | source/orb-energy-release/textures/A13_energy_color_lut_rgba.png | `orb_energy.progress_color_lut` | TaskEnergyRibbonRenderer shader material | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGBA color lookup texture |
| A14 | source/orb-energy-release/geometry/A14_path_geometry.json<br>source/orb-energy-release/geometry/A14_path_geometry.svg | `orb_energy.path_family_geometry` | TaskEnergyGeometry / TaskEnergyRibbonRenderer | TaskEnergyGeometry / TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Editable SVG plus JSON path source |
| A15 | source/orb-energy-release/config/A15_layer_order_material.json | `orb_energy.material_config` | Tab2WaterWorldSceneRenderer material adapter | TaskEnergyRibbonRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | JSON material and draw-order configuration |
| B01 | source/photo-perimeter/geometry/B01_photo_rounded_boundary.json<br>source/photo-perimeter/geometry/B01_photo_rounded_boundary.svg | `perimeter.live_photo_frame_geometry` | PhotoFrameGeometry / PerimeterPathGeometry | PhotoFrameGeometry / PerimeterPathGeometry / PerimeterArcLengthTable | `CONTRACT_DEFINED_RUNTIME_PENDING` | Geometry reference/clip input; not a visible border |
| B02 | source/photo-perimeter/geometry/B02_main_perimeter_ribbon.svg | `perimeter.main_ribbon_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible live-edge water ribbon centerline |
| B03 | source/photo-perimeter/geometry/B03_secondary_ribbon_left.svg | `perimeter.secondary_left_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible secondary ribbon path |
| B04 | source/photo-perimeter/geometry/B04_secondary_ribbon_right.svg | `perimeter.secondary_right_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Visible secondary ribbon path |
| B05 | source/photo-perimeter/geometry/B05_emerald_filament.svg | `perimeter.emerald_filament_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Original interior filament: perimeter role rejected; possible Stage05 candidate remains unresolved. Revised v1 candidate is perimeter-only. |
| B06 | source/photo-perimeter/geometry/B06_gold_filament.svg | `perimeter.gold_filament_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Original interior filament: perimeter role rejected; possible Stage05 candidate remains unresolved. Revised v1 candidate is perimeter-only. |
| B07 | source/photo-perimeter/geometry/B07_independent_corner_loop.svg | `perimeter.corner_top_left_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Independent visible Bezier loop |
| B08 | source/photo-perimeter/geometry/B08_independent_corner_loop.svg | `perimeter.corner_top_right_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Independent visible Bezier loop |
| B09 | source/photo-perimeter/geometry/B09_independent_corner_loop.svg | `perimeter.corner_bottom_left_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Independent visible Bezier loop |
| B10 | source/photo-perimeter/geometry/B10_independent_corner_loop.svg | `perimeter.corner_bottom_right_geometry` | PerimeterWaterLightRenderer | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Independent visible Bezier loop |
| B11 | source/photo-perimeter/sprites/B11_sparkle_atlas_4x4.png | `perimeter.sparkle_atlas` | PerimeterWaterLightRenderer sparkleProgram | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Transparent RGBA sprite atlas; shader/quad input |
| B12 | source/photo-perimeter/sprites/B12_droplet_atlas_4x2.png | `perimeter.droplet_atlas` | PerimeterWaterLightRenderer sparkleProgram | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Transparent RGBA sprite atlas; shader/quad input |
| B13 | source/photo-perimeter/textures/B13_perimeter_flow_map_rgb.png | `perimeter.flow_map` | TaskWaterLightShaders perimeter material | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGB shader input: direction R/G, strength B |
| B14 | source/photo-perimeter/textures/B14_perimeter_normal_map_rgb.png | `perimeter.normal_map` | TaskWaterLightShaders perimeter material | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGB tangent-space shader input |
| B15 | source/photo-perimeter/textures/B15_alpha_coverage_main_l.png<br>source/photo-perimeter/textures/B15_alpha_coverage_emerald_l.png<br>source/photo-perimeter/textures/B15_alpha_coverage_secondary_l.png<br>source/photo-perimeter/textures/B15_alpha_coverage_gold_l.png | `perimeter.layer_coverage_maps` | TaskWaterLightShaders perimeter material | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | Four L8 shader coverage maps |
| B16 | source/photo-perimeter/textures/B16_local_bloom_top_left_l.png<br>source/photo-perimeter/textures/B16_local_bloom_top_right_l.png<br>source/photo-perimeter/textures/B16_local_bloom_bottom_left_l.png<br>source/photo-perimeter/textures/B16_local_bloom_bottom_right_l.png<br>source/photo-perimeter/textures/B16_local_bloom_top_join_l.png<br>source/photo-perimeter/textures/B16_local_bloom_bottom_contact_l.png | `perimeter.local_bloom_masks` | PerimeterWaterLightRenderer contact/corner optics | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | L8 local optical bloom inputs |
| B17 | source/photo-perimeter/textures/B17_perimeter_color_lut_rgba.png | `perimeter.progress_color_lut` | TaskWaterLightShaders perimeter material adapter | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | RGBA color lookup texture |
| B18 | source/photo-perimeter/config/B18_layer_order_material.json | `perimeter.material_config` | PerimeterWaterLightRenderer material adapter | PerimeterWaterLightRenderer | `CONTRACT_DEFINED_RUNTIME_PENDING` | JSON material and draw-order configuration |

## State summary

- `CONTRACT_DEFINED_RUNTIME_PENDING`: 33 resources.
- `EXISTING_RUNTIME_VERIFIED`: 0 exact F0 resources.
- `REFERENCE_ONLY`: 0 among the 33 A/B resources; the two archived PNGs are outside this matrix and remain `REFERENCE_ONLY`.
- `UNBOUND`: 0 after the contract map.
- `UNRESOLVED`: 0 in the binding matrix. R06 asset provenance is tracked separately.

## Texture channel contracts

- A12 is a 512×1024 grayscale L8 coverage image (R8/RED at GLES3 upload); proposed U is ribbon cross-section, V is progress along the path. Read `.r` as coverage; linear filtering and clamp-to-edge; never treat it as a visible gray sprite.
- A13 is RGBA 256×16, alpha is 255 at every texel and all 16 rows are identical. Proposed U is normalized stream progress, V=0.5; linear filtering and clamp-to-edge. RGB is a color lookup; alpha is not opacity.
- B17 is RGBA 256×16, alpha is 255 at every texel and all rows are identical. Proposed U is normalized live perimeter progress/material phase, V=0.5; linear filtering and clamp-to-edge. Sample RGB only; keep lane coverage/opacity separate.
- A12/A13/B17 PNGs contain no embedded ICC/gamma profile. GPU color-space conversion remains an implementation contract to verify; do not infer a production color pipeline from file mode.
- Flow and normal maps, coverage masks, bloom masks and LUTs are shader inputs. Sprite atlases are sampled per sprite cell, not drawn as full-sheet backgrounds.

## Runtime reuse boundary

Current Main already has Task Energy, perimeter, contact, refraction, dynamic droplet, branch and receipt owners. These existing implementations consume their own current assets/material bundles. F0 resource IDs A01–A15/B01–B18 are not in `app/src/main` and have no exact runtime file binding. Next production work must adapt the existing owners only; no second Orb or perimeter renderer.
