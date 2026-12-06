# F2 APK Size Audit

## Exact-head candidate — Main `3e823b315dd5dab9b74c240234117addb80de66d`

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
