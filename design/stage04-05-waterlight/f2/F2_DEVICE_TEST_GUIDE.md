# F2 Device Test Guide — HUAWEI CMS-AL20 / Android 16

Install the signed `Fish-Mask-Demo-F2-V1.1-arm64-v8a-debug.apk` from the exact-HEAD Actions artifact. This remains a Debug APK; Android may ask you to allow the installation source.

## Formal recognition path

1. Choose a real fish photo from the device.
2. Observe Orb release, contact with the photo, separate left/right waterlight propagation and independent corner loops.
3. Confirm water bands preserve visible gaps and do not wash out the photo; check the emerald/gold filaments and sparse droplets.
4. Wait for the actual model result and Mask-driven fish branch. Confirm the Chinese species reveal and Result handoff.
5. Export the app's existing diagnostic ZIP after success or failure.

## Debug Waterlight Inspector

1. On the result photo, long-press to open `F2 Renderer Inspector`.
2. Pin propagation progress or choose a named phase. Toggle one B02–B10 ID at a time; use wireframe and the mapped control-point count to inspect geometry.
3. Toggle P01–P08 and B11–B18 to isolate material/resource effects. Adjust the listed width, alpha, normal, refraction, flow, Fresnel, stretch, particle and phase controls.
4. Export a current GLES surface PNG and its metadata sidecar, Profile JSON, Motion Snapshot JSON, Mesh Statistics JSON, and Material Binding JSON.
5. Treat all Inspector exports as `DEBUG_INSPECTION`, not formal recognition receipts. There is no transparent-contribution PNG export yet.

Please report any crash, missing band, opaque/plastic appearance, photo tinting, corner loop distortion, motion hesitation or lost recognition result with the exported diagnostic ZIP and the screenshot/profile files. User visual acceptance is still pending.
