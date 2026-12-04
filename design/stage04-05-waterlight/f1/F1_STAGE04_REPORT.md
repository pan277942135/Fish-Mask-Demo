# Stage 04｜Orb water-energy release and photo contact

- Release requires current Orb readiness, real volume/composite draws and current Task Energy identity receipts.
- A01 resolves the current Orb release anchor and photo contact anchor from scene geometry; no fixed screenshot coordinates are used.
- A02–A05 connect the main flowing water ribbon, secondary ribbons and independent fine gold filament to the existing Task Energy renderer. A06/A07 provide particle and transparent-drop atlases.
- A10/A11/A12/A13 bind Flow, Normal, R8 coverage and progress Color LUT. A08/A09 are local Orb/contact glow masks; A15 controls layer order and alpha.
- Current API36 evidence sampled A12/A13/B17 128 times each. Same-session diagnostics record 42 resource entries, 357 consumption events and 42/42 draw submissions.
- The contact candidate is drawn from real geometry before accepting PhotoEnergyContactReceipt. API36 recorded the actual photo draw, valid refraction snapshot, local highlight and accepted contact receipt.

## Runtime result

Exact-head run [47442423494]({url}) records Orb output on frame 3 and real photo contact on frame 159. Endpoint error was **0.099976 px**; framebuffer complete, contact highlight drawn, GL error 0. The chain identity is session `sess_1_1_2` at 1080×2400. Hosted Mesa software GLES is not HUAWEI hardware evidence.
