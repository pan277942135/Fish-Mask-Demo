> **SUPERSEDED — HISTORICAL V1.** This document records the original P0-01 design baseline and must be retained as historical evidence. Its Target Main lock (58890db7...) is not the current Main. Future implementation decisions are governed by [FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md](../FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md) and [GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_0.md](../GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_0.md). Do not use this file's old target SHA as a current source lock.

# Fish-Mask × AI Orb Architecture Contract V1

Target Main lock: 58890db7ebf2eea4494aacb2ac20fb83504b1034. AI-Orb source Main lock: 75929bff405e68c19a19151dae1bc1631638bb33. P0-01 freezes source reuse, geometry and handoff only; no production code is changed and no runtime pass is claimed.

Intended business sequence: EXIF-corrected photo; YOLOX, SlimSAM and TFLite parallel inference; Orb emits water energy; energy contacts photo; perimeter refraction and L1-L4 circulation; branch from live perimeter to real quality-gated ContourData; branch arrival triggers existing contour Canvas; true draw receipt remains stable one second; existing reveal policy may show ready Chinese species. Static image only evidences KF01-KF04. KF05/KF06 are based on existing contour/receipt/stability business logic, not shown complete in reference.

Primary renderer is one adapted Tab2WaterWorldSceneRenderer hosted by Tab2WaterWorldCanvas. WaterWorldStaticRenderer is sole shell/ecology/depth/resident owner. OrbFluidVolumeRenderer only draws volume in WATER_INTERIOR. Independent full AIOrbScene/Core shell and volume is excluded. Compose retains FishContourGlowCanvas, ContourDrawReceipt, ContourStabilityTracker and status/actions.

FishMaskViewModel is photo Bitmap owner; use its already EXIF-corrected Bitmap, never decode the URI twice. Every photo has a generation ID. Keep classifier/segmenter parallel. Use target ContentScale.Fit mapper and live geometry, no fixed screenshot coordinates. Every stage requires actual event receipts. GPU, true-mask branch, API36 Z-order/context recovery and KF01-KF06 evidence are NOT_TESTED.
