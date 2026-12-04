# FishEnergyBranch Reuse Decision V1.0

**Decision: `GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION`.**

Reuse `FishEnergyBranchGeometry`, its active-perimeter arc-table sampling, true closed contour Bezier target, current Fit mapping, receipt identity checks, anchor error rule and adaptive tessellation. No replacement path solver is justified by this audit. The real target is not an Orb coordinate; the Orb center only participates in dynamic preference ranking.

Next renderer work may adapt the existing owner in place: turn the continuous broad gold pass into a thin/discontinuous filament, add one or two independently moving droplet instances if the visual contract accepts them, keep the existing shared cubic and arrival receipt, and define separate expansion and local-retract phases. Do not add a second branch renderer, fixed fish coordinates, another Orb scene or a mock contour.

Current Main supports one branch path at a time. Its 720 ms forward reveal is neither the proposed 350–450 ms expansion nor the separate 690–950 ms local retract. This decision is geometry reuse only; the current renderer does not meet the final optical/timing appearance contract and no GPU visual acceptance was run here.
