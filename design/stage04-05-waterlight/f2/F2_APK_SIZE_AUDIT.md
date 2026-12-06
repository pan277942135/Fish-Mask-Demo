# F2 APK Size Audit

## Previous exact-head candidate — Main `3e823b315dd5dab9b74c240234117addb80de66d`

Actions run `47590337927` produced the current exact-source ARM64 Debug APK. It remains an intermediate package until API36 production visual review completes.

| Category | F1 compressed bytes | F1 uncompressed bytes | F2 compressed bytes | F2 uncompressed bytes |
|---|---:|---:|---:|---:|
| Models | 23,794,928 | 23,817,929 | 23,794,928 | 23,817,929 |
| ARM64 native libraries | 37,780,464 | 37,780,464 | 37,780,464 | 37,780,464 |
| Other ABI native libraries | 117,463,572 | 117,463,572 | 0 | 0 |
| Orb assets | 1,368,461 | 1,379,869 | 1,368,461 | 1,379,869 |
| WaterWorld assets | 3,477 | 25,022 | 3,743 | 26,972 |
| F2 geometry | 3,930 | 6,032 | 17,682 | 27,606 |
| F2 material contracts | 0 | 0 | 7,588 | 23,879 |
| Waterlight textures | 280,911 | 280,911 | 280,911 | 280,911 |
| Android resources | 1,716,180 | 1,830,592 | 1,716,180 | 1,830,592 |
| DEX | 19,053,686 | 62,920,060 | 19,225,533 | 63,335,052 |
| Other assets | 15,611,104 | 16,388,750 | 15,611,104 | 16,388,750 |
| Other files | 19,909 | 75,236 | 19,909 | 75,236 |
| **ZIP member total** | **217,096,622** | **261,968,437** | **99,826,503** | **144,967,260** |

| APK | Size | Identity |
|---|---:|---|
| F1 `cb97d468c5e87db262c55b6ea753272c003cb045` | 217,426,704 bytes | SHA256 `09164dcf8690dfa21e33fe62e7a73f56cf96b1a3bafef87edf27c69a2fc6624c` |
| F2 `3e823b315dd5dab9b74c240234117addb80de66d` | 100,019,561 bytes | SHA256 `d43327249745d4d92072fb67520e89304e3da4334157c52414c7a27d1c7e467d` |

The exact F2 artifact contains only `arm64-v8a`, six ARM64 native libraries, all 18 model-related assets, the nine production geometry IDs, runtime contracts, and the Debug Inspector. Its APK signature and ZIP integrity pass; the Actions APK manifest confirms the full source SHA is embedded in DEX. The four required model files retain their original assets and verified model closure.

The APK is 117,407,143 bytes smaller than F1 (54.00%). F1's 117,463,572 compressed bytes of non-ARM64 native libraries were removed; all ARM64 native libraries and model bytes are unchanged. F2 adds 21,340 bytes compressed F2 geometry/contracts and 171,847 bytes compressed DEX over F1. This comparison attributes the reduction to ABI filtering and reports the F2 feature payload separately; it does not claim a model-size reduction.

The ZIP member sums differ from total APK size due to archive structure, alignment and signing blocks. The final accepted product SHA/APK pair will replace this candidate row if visual repair changes source.

Reference images, design ZIPs, comparison previews and development evidence are not packaged as application assets.

The local v1.6 geometry / v1.7 optics candidate is not represented by this APK row. Its exact-head hosted APK, package size and asset inventory are pending; no size or package claim is carried forward from the 3e823 intermediate artifact.


## Latest exact Main checkpoint — `ed6b7e12` — Actions `47663114698`

Actions produced exact-source ARM64 APK artifact `15993741517`. APK size is 100,052,323 bytes; ZIP member totals are 99,856,714 compressed / 145,035,667 uncompressed bytes. Compared with the F1 217,426,704-byte APK, this checkpoint is 117,374,381 bytes smaller (54.00%). The package contains ARM64-only native libraries, the original model assets, independent B02-B10 geometry, Stage04–05 runtime contracts/textures and the Debug Inspector; the exact APK manifest is stored at `F2_APK_MANIFEST.json`.

This is the last exact Main checkpoint package, not the final candidate: motion contract v1.5 changes are local and require another exact-head APK and visual run. The final APK row and size categories must be refreshed from that artifact.


## Exact Main `f0d2d99` hosted APK checkpoint — 2026-12-06

Actions run `47668472951` produced artifact `15995991447` from exact source `f0d2d99cbab3d01d9505bf87838c025d0f3be56a`. The ARM64-only signed Debug APK is 100,052,375 bytes (SHA256 `801847f58d0c54319095f82bcf7f92b1c27102f7080cb3bdaeea5f8153594b42`); v2 signature, ZIP integrity, model/runtime closure and embedded 40-character source identity pass. This is the last exact-hosted APK and does not include the local v2.5 candidate; that candidate requires its own exact-head Actions package.


## Exact Main checkpoint `64503b2a07929d1dd92301778de54a5dd415305c` / Actions `47674627370`

The hosted ARM64-only APK is `100053343` bytes with SHA256 `e48d572e0b791fc09b8c89ad12a0c00cc2aabd7f15313c45b9936f7b6d89b886`. It contains the six ARM64 native libraries, all three production model families, current F2 geometry/material assets, and the Debug Inspector; the APK manifest from the exact evidence artifact is synchronized in this directory. This package predates the local v2.6 shader candidate and is an intermediate APK, not the candidate delivery.
