# Stage05 Branch Geometry Contract V1.0

## Accepted source

`LIVE_CONTOUR_DERIVED` through the existing `FishEnergyBranchGeometry`; `sourceAssetId = null`; `targetSource = REAL_MASK_CONTOUR`; `sourceAnchor = ACTIVE_PERIMETER`. The R06 asset itself remains unresolved and is not renamed.

## Geometry and identity

1. Wait for current identity-matched perimeter activation with both sides >=0.999 and a valid >=24-frame / >=250 ms continuous-flow receipt.
2. Require current photo texture, `photoGenerationId`, quality-gated closed `ContourData`, `contourIdentity`, live `PhotoFrameGeometry`, `ImageCoordinateMapper`, current host/context/task/replay/layout revision.
3. Source is sampled from a real currently active arc-table side; the production path does not guarantee the exact instantaneous propagation frontier because it starts after full loop coverage.
4. Target is a refined point on the real contour cubic. `preferredTargetPositionPx` is a ranking preference only.
5. The source, two controls and target form one cubic; controls are clamped to the live photo frame. Geometry changes or identity changes invalidate the cached path.
6. Current production cardinality is one branch. Future contract may allow no more than 1–2 independent branches, each with unique branch/path identity; no path is added without real receipt-backed endpoints.

## Timing and renderer work

Design targets are separate: expansion 350–450 ms; local retract 690–950 ms. Main currently has one 720 ms forward reveal and no local retract. Renderer adaptation must preserve one centerline and existing receipt owner while adding a thin broken champagne-gold line and sparse path-following water drops. Current Main gold is continuous and Main has no branch-specific moving droplet.

## Evidence boundary

F0.2 has no real runtime Mask/Contour pixel sample, so Stage05 PNGs are explicitly abstract contract diagrams. They do not claim runtime output or a fixed target.
