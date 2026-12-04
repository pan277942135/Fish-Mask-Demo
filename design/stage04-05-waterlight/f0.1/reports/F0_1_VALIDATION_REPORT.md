# F0.1 Validation Report

**Start HEAD:** `e51f08c0a164c797f51a7efcb9f18c2c5427e273`

**Scope:** `design/stage04-05-waterlight/f0.1/` only
**Overall:** `PARTIAL` — no visual or production pass is claimed while R06 photo-to-fish paths and B05/B06 geometry/material coverage remain unresolved.

## Acceptance gates

| Gate | Result | Evidence / reason |
|---|---|---|
| F0.1-G01 A group mapping | **PASS** | A01–A15 15/15 generated from F0 manifest and each listed source file. |
| F0.1-G02 B group mapping | **PASS** | B01–B18 18/18 generated from F0 manifest; multi-file B15/B16 enumerate all mask files. B05/B06 semantic route mismatch is separately recorded below. |
| F0.1-G03 A overlay | **PASS** | RGBA overlay, original composite, contact sheet and alpha sheet generated and openable; overlay retains transparency and 941×1672 canvas. |
| F0.1-G04 B overlay | **PARTIAL** | Main perimeter evidence and raw B05/B06 audit overlays exist/open. Main overlay keeps only compatible edge geometry; separate untouched source-route composite exposes B05/B06 crossing the photo interior. The package geometry does not yet provide valid B05/B06 perimeter lanes. |
| F0.1-G05 stroke/color/alpha/position calibration | **PARTIAL** | SVG stroke width/color/opacity, per-file PNG channel/alpha/coverage profile, and reference-normalized bounds are recorded. Screenshot flattening prevents exact pass alpha recovery; B05/B06 are misplaced relative to their stated role; B07–B10 corner extent still needs runtime radius/scale calibration; runtime brightness remains uncalibrated. |
| F0.1-G06 Orb reuse audit | **PASS** | AI-Orb-Demo exact commit and paths verified. Current Main has a single Tab2 scene/Orb-volume owner; no duplicate scene is proposed. Historical AIOrbScene source is not a Main production callsite. |
| F0.1-G07 WaterWorld/caustics audit | **PASS** | WaterWorld pass/material owner, dynamic environment caustics, and distinct Orb-internal caustics documented. |
| F0.1-G08 BACK/FRONT vegetation | **PASS** | Separate resident/effect passes and far/near environment plants, assets and motion evidence documented. Environment plant bindings are `STATIC_T0`; no unverified sway/parallax claim is made. |
| F0.1-G09 R06 paths | **FAIL — ASSET_UNRESOLVED** | Exact source contains C01/G01/G02/A01/A02 as Orb-local 3D Residents. No five original photo-to-fish R06 routes or their requested expansion/retraction behavior were located. |
| F0.1-G10 B02–B18 responsibility | **PASS WITH SOURCE GAPS** | 17/17 IDs each have render/control role, anchor/geometry, Z, color, width/alpha, motion/events and owner. B05/B06 are explicitly disabled pending geometry resolution; B17 binding gap is recorded. |
| F0.1-G11 dynamic perimeter | **PASS** | Contract binds to live photo geometry and arc length, begins at actual contact, uses partial asynchronous arcs and true draw receipts. B02 is never drawn as a uniform full border. |
| F0.1-G12 dynamic event contract | **EVENT_CONTRACT_BLOCKED** | ORB_RELEASE, PHOTO_CONTACT and PERIMETER receipt gates map to current receipts. PATH_TO_FISH cannot be authorized until the original R06 path source is found. |
| F0.1-G13 resource coverage | **PARTIAL — RESOURCE_MAPPING_INCOMPLETE** | Manifest IDs and ZIP paths are covered, but A12/A13 are absent from A15 explicit layer/material bindings and B17 is absent from B18 layer/material bindings. B05/B06 geometry conflicts with package semantics. |
| F0.1-G14 file delivery | **PASS** | Mapping JSON/MD, reuse matrix, B responsibility, event schema/contract, three reports, nine required previews, two additional source-route audit previews and Evidence ZIP are present. ZIP CRC/unique entries and all PNG decodes are checked. |
| F0.1-G15 protected production scope | **PASS** | Git diff is restricted to `design/stage04-05-waterlight/f0.1/`; production code and F0 source package are not modified. |

## Static evidence checks

- Python preview builder compiles and runs; source and original PNG inputs are read-only.
- Both original PNGs decode at 941×1672; no source reference SHA check was performed.
- Frozen F0 resource ZIP reads with no CRC error; manifest IDs equal the expected 33 IDs; every manifest source path is present.
- Eleven preview PNGs decode; all RGBA overlay canvases use 941×1672, and main composites preserve the original reference dimensions.
- Evidence ZIP `testzip()` returns no corrupt entry; all archive entry names are unique; original reference PNGs are included byte-for-byte as inputs, without hash comparison.
- This is static asset/document validation only; no APK build, GLES run, GPU or device test was run.

## Unresolved items required before F0.1 can be called PASS

1. Locate or obtain the actual five R06 photo-to-fish paths and their source identity. Existing five Orb Resident paths are a different asset class.
2. Resolve B05 and B06 geometry without pretending the interior-crossing routes are photo-edge lanes; keep F0 ZIP untouched until the user approves an asset revision.
3. Add authoritative material binding semantics for A12, A13 and B17 before claiming every resource is consumed. Do not infer a shader binding from a filename.
4. Later, after review, run targeted GLES/visual calibration against live `PhotoFrameGeometry`; this report contains no runtime image proof.

## Protected-code receipt

- Production code modifications: **0**.
- Orb recreation/duplicate production scene: **0**.
- APKs generated: **0**.
- GPU integration and device run: **not executed**.
- F0 source ZIP overwritten: **no**.
- Reference SHA256 checked: **no**.
