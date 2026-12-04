# F0.2 Resource Admission Decision

**Final state: `RESOURCE_ADMISSION_PASS`**

Admission is for the Stage 04–05 production development contract, not proof that F0 resources are already loaded by the application. Runtime rows remain explicitly pending until F1 binds and verifies them.

## Decisions

- FishEnergyBranch: `GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION`.
- Authored R06: `R06_ASSET_UNRESOLVED`; separate live path: `LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED`.
- B05/B06 originals: retained and rejected for perimeter use; their possible Stage05 role remains unresolved. Revised candidates are perimeter-only lanes, runtime pending; Stage05 uses separate accepted live contour-derived geometry.
- A12/A13/B17: slot/channel/UV/sampler closures are defined in A15/B18 v1.1; runtime pending.
- Stage 04 and Stage 05: admitted to F1 under the explicit receipts and visual contracts.
- User-facing runtime visual acceptance: not claimed here.

## Gate matrix

| Gate | Result | Evidence |
|---|---|---|
| F201 | PASS | Main/F0.1 baseline 9a0638ad85c397bbf8eb94587b8d84e2f060a872 verified; final Main recorded in delivery response. |
| F202 | PASS | FishEnergyBranch geometry, renderer, scene invocation, receipts and focused tests source-audited. |
| F203 | PASS | GEOMETRY_REUSE_WITH_RENDERER_ADAPTATION; retain production geometry and identity/receipt owner. |
| F204 | PASS | R06_ASSET_UNRESOLVED is explicit; LIVE_CONTOUR_DERIVED_BRANCH_ACCEPTED as separate source identity. |
| F205 | PASS | B05/B06 are rejected for perimeter use; their authored Stage05 role remains unresolved and they are not wired. Independent edge candidates pass B01 band validation; accepted live branch source is separate. |
| F206 | PASS | A12 R8 coverage and A13 opaque RGBA LUT have explicit slot, channel, UV and sampler contracts. |
| F207 | PASS | B17 opaque RGBA LUT is bound through B18 with progress U, row V=0.5, linear/clamp sampling. |
| F208 | PASS | A01–A15 mapped with one source identity, owner/consumer and explicit pending status. |
| F209 | PASS | B01–B18 mapped with one source identity, owner/consumer and explicit pending status. |
| F210 | PASS | Stage 04 receipts, sequence gates, identities and actual Main breadcrumb names documented. |
| F211 | PASS | Stage 05 source/target geometry, branch receipt, arrival gate and separate extend/retract targets documented. |
| F212 | PASS | V1.1 JSON parses; identity, ordering, provenance and nullable pre-path fields are represented. |
| F213 | PASS | All requested static overlays/contact sheets/alpha sheets and source-vs-contract diagrams decode; no runtime visual claim. |
| F214 | PASS | Original resource ZIP and F0.2 evidence ZIP CRC and unique-entry checks are enforced by this successful run. |
| F215 | PASS | Production source remains untouched; F0.2-only change is committed and fast-forward pushed on main. |

The final Main commit SHA and clean worktree are recorded in the delivery response because the commit cannot contain its own resulting SHA.
