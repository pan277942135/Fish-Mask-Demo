# Stage 05 Path Source Decision V1.0

- Original R06 photo-to-fish asset: `R06_ASSET_UNRESOLVED`.
- Stage05 route source: `LIVE_CONTOUR_DERIVED_BRANCH` — `LIVE_CONTOUR_DERIVED`.
- `geometryProvider = FishEnergyBranchGeometry`
- `sourceAssetId = null`
- `sourceAnchor = ACTIVE_PERIMETER` (a live point sampled from the current perimeter arc table after both sides are active and the continuous-flow receipt is accepted).
- `targetSource = REAL_MASK_CONTOUR` (closed production Bezier with current contour identity and photo generation).
- `pathIdentity = branchId + contourIdentity + photoGenerationId`, scoped further by host/session/context/task/replay/layout identity.
- `LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED` for design-source admission. This does not mean Stage05 GPU visuals have been accepted.

The production source is one dynamic path per current scene. It is not one of the five Orb Resident curves and is independent of B05/B06. The original B05/B06 Stage05 candidate role remains unresolved and neither is used for the accepted live geometry. Runtime arrival still requires the actual six-layer FishEnergyBranchDrawReceipt and current contour identity.
