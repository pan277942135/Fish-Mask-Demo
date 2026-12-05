# F2 APK Size Audit

F1 Main reported Debug APK: **217,426,704 bytes**, containing multiple ABI payloads.

A local pre-commit F2 diagnostic build with `-Pf2Arm64Only=true` produced a signed APK of **100,427,752 bytes** and the verifier found only `arm64-v8a`, 6 native libraries, 18 model assets and B02–B10 geometry. The local package passed ZIP, signature, native dependency and required-asset checks. Its Gradle BuildConfig SHA referred to the checked-out base HEAD while the working tree contained uncommitted changes, so this is package-shape evidence only and is **not** the final exact-source APK.

The apparent size delta is not an apples-to-apples F2 code-size comparison: the F1 APK included other ABI libraries; the F2 diagnostic package is ARM64-only. The final exact-HEAD Actions artifact will supply its APK manifest with per-entry compressed/uncompressed size inventories. This report must be refreshed from that artifact before delivery. Reference images, design ZIPs and developer evidence are not added to application assets by the F2 packaging changes.
