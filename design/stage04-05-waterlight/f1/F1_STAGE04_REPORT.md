# Stage 04｜Orb water-energy release and photo contact

- Release requires the current Orb readiness, real volume draw and screen composite receipt.
- A01 resolves the current Orb top anchor and current photo bottom-center from scene geometry; no fixed screenshot coordinates are used.
- A02–A05 connect the main water flow, two secondary ribbons and independent gold filament to the existing Task Energy renderer. A06/A07 supply the actual particle and droplet atlases.
- A10/A11/A12/A13 bind flow, normal, R8 coverage and progress color LUT. A08 is the Orb source glow mask; A09 is the contact glow mask; A15 controls layer order and alpha.
- The API36 runtime sampled A12, A13 and B17 128 times each. The runtime diagnostic ZIP records all 42 resource entries and 357 consumption events; 42 entries have DRAW_SUBMITTED evidence.
- The contact candidate is drawn from real geometry before the PhotoEnergyContactReceipt is accepted, avoiding a circular gate. Runtime frame 141 included the actual photo draw, valid refraction framebuffer, contact highlight and accepted receipt.
- Reported endpoint error was 0.200 px; framebuffer complete, texture valid and GL error 0.

## Runtime result

Exact-head API36 production flow 47411566071 recorded same-identity Orb release and PHOTO_CONTACT, then authorized bilateral perimeter flow. The hosted renderer is Mesa software GLES and does not replace HUAWEI GPU testing.
