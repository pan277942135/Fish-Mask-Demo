# Stage04–05 Render Ownership V1.1

## Single scene owners

| Content | Sole existing owner | F0.2 rule |
|---|---|---|
| Full GLES3 scene / frame coordinator | `Tab2WaterWorldCanvas` + `Tab2WaterWorldSceneRenderer` | Keep one host and one coordinator. |
| WaterWorld and Orb shell/volume | `WaterWorldStaticRenderer` + `OrbFluidVolumeRenderer` | Keep existing shell/volume graph; no separate production AIOrbScene. |
| Orb-to-photo release | `TaskEnergyController` + `TaskEnergyRibbonRenderer` | Bind A resources through this owner only. |
| Photo / refraction / perimeter | `PhotoTextureRenderer` + `PerimeterWaterLightRenderer` | Live `PhotoFrameGeometry`, one `PerimeterArcLengthTable`; no static rectangle. |
| Live fish branch | `FishEnergyBranchGeometry` + `FishEnergyBranchRenderer` | Adapt existing branch owner; max 1 current branch (future <=2); no second renderer. |
| Real contour | `FishContourGlowCanvas` | Keep Compose contour receipt/stability owner and true identity. |
| Event envelope | RuntimeBreadcrumbStore / receipt handoff (future adapter) | Current Main breadcrumbs are not yet the normalized V1.1 event stream. |

## Current Main draw/order and receipt facts

The scene draws Orb/WaterWorld, Orb energy, user photo, same-frame refraction snapshot, perimeter passes, then branch; real contour remains Compose-owned. Perimeter `PerimeterFlowDrawReceipt` requires actual L1/L2/L3 draw calls and L4 droplet/contact draw evidence, current V2 material, valid refraction texture and GL error 0. The continuous sequence additionally requires 24 contiguous frame IDs, >=250 ms, advancing flow time, and active layer IDs L1/L2/L3/L4. The scene only feeds sequence tracking while coverage is complete. Branch requires both side progress >=0.999 and an identity-valid sequence receipt.

The arrival receipt is emitted after all six branch calls are submitted and GL error is checked; it validates host/session/context/photo/task/layout/replay/contour identity, frame ID, progress, numerical anchor error <=0.5 px, all layer draw counts and arrival spark. This is draw-submission evidence, not visual-pixel evidence.
