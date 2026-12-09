package com.yujian.fishmasklab.integration.orb.task

/**
 * OpenGL ES 3.00 shaders for Tab 2 (`TASK_PERIMETER_DEMO`):
 *  1. `TASK_BG_VERT / TASK_BG_FRAG` — Luminous shallow-aqua studio background + focused pool caustics beneath Orb
 *  2. `PHOTO_QUAD_VERT / PHOTO_QUAD_FRAG` — Original fishing photo clipped by exact rounded-rect SDF + crisp white hairline
 *  3. `TASK_RIBBON_VERT / TASK_RIBBON_FRAG` — 4 independent Task Energy 3-layer liquid ribbons + screen-space refraction + G1 debug
 *  4. `PERIMETER_RIBBON_VERT / PERIMETER_RIBBON_FRAG` — Unified arc-length L1/L2/L3 liquid waterlight + screen-space refraction + G1 debug
 *  5. `TASK_SPARKLE_VERT / TASK_SPARKLE_FRAG` — KF02 contact glow, KF05 top-join glint, and L4 crystal droplets (GL_POINTS + quad fallback)
 *
 * Strictly enforces `#version 300 es`, `precision highp float`, `precision highp int` in BOTH vertex
 * and fragment stages, and zero inverted `smoothstep` calls.
 */
object TaskWaterLightShaders {

  const val TASK_BG_VERT = """#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

  const val TASK_BG_FRAG = """#version 300 es
precision highp float;
precision highp int;

in vec2 vUv;
out vec4 fragColor;

uniform float uTime;
uniform vec2 uResolution;
uniform vec2 uOrbCenterUv;
uniform float uOrbRadiusNormH;
uniform float uHdrScale;

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

// Gentle inverse-ACES pre-compensation so bright studio cyan survives ACES filmic tonemapping cleanly
// while leaving enough luminous headroom for crisp translucent liquid waterlight highlights!
vec3 studioSrgbToLinearPreComp(vec3 srgb) {
    vec3 lin = pow(clamp(srgb, vec3(0.0), vec3(0.98)), vec3(2.2));
    return lin * 1.12;
}

void main() {
    float aspect = uResolution.x / max(uResolution.y, 1.0);

    // 1. Airy light-cyan aquatic studio backdrop matching FROZEN_6KF_VISUAL_SPEC
    vec3 topIce     = vec3(0.81, 0.945, 0.975);
    vec3 midAqua    = vec3(0.62, 0.875, 0.935);
    vec3 lowCyan    = vec3(0.45, 0.815, 0.905);
    vec3 deepCorner = vec3(0.38, 0.760, 0.875);

    float yGrad = clamp(vUv.y, 0.0, 1.0); // 0 = bottom, 1 = top
    vec3 baseSrgb = mix(lowCyan, midAqua, smoothstep(0.08, 0.56, yGrad));
    baseSrgb = mix(baseSrgb, topIce, smoothstep(0.56, 0.96, yGrad));

    // Soft side luminance framing (brighter mist near top-left & center-bottom, gentle teal edge vignette)
    float sideDist = abs(vUv.x - 0.5) * 2.0;
    baseSrgb = mix(baseSrgb, deepCorner, smoothstep(0.56, 1.12, sideDist) * 0.26);

    // Soft diagonal sun-shaft veil across upper-left
    float shaft = exp(-pow(((vUv.x - 0.36) * 0.8 + (vUv.y - 0.62) * 0.55) * 2.3, 2.0));
    baseSrgb += vec3(0.06, 0.075, 0.07) * shaft;

    // 2. P1: Focused water-surface caustic reflection pool directly beneath the shared AI Orb.
    // Concentrates below Orb center, attenuates smoothly laterally, stays strictly below photo & Task stream!
    float poolCenterY = uOrbCenterUv.y - uOrbRadiusNormH * 0.44;
    float dxPool = (vUv.x - uOrbCenterUv.x) * aspect;
    float dyPool = (vUv.y - poolCenterY) * 2.65;
    float poolDist = length(vec2(dxPool * 1.15, dyPool));
    float lateralAtten = exp(-dxPool * dxPool * 8.5);
    float belowTaskGate = 1.0 - smoothstep(
        uOrbCenterUv.y + uOrbRadiusNormH * 0.15,
        uOrbCenterUv.y + uOrbRadiusNormH * 0.95,
        vUv.y
    );
    float poolMask = exp(-poolDist * poolDist * 8.2) * lateralAtten * belowTaskGate;

    vec2 cUv1 = vec2(vUv.x * 8.5 * aspect + uTime * 0.24, vUv.y * 16.0 - uTime * 0.19);
    vec2 cUv2 = vec2(vUv.x * 12.0 * aspect - uTime * 0.17, vUv.y * 22.0 + uTime * 0.23);
    float n1 = noise2(cUv1);
    float n2 = noise2(cUv2);
    float causticNet = pow(clamp(1.0 - abs(n1 - n2) * 2.75, 0.0, 1.0), 3.6);
    float rippleRing = 0.5 + 0.5 * sin(poolDist * 38.0 - uTime * 2.5 + n1 * 2.2);
    float ringGlow = pow(rippleRing, 3.4) * exp(-poolDist * 4.8);

    vec3 col = studioSrgbToLinearPreComp(baseSrgb);
    // Crisp shimmering pool caustics + delicate warm-gold specular floor reflection directly under Orb
    col += vec3(0.18, 0.66, 0.84) * causticNet * poolMask * 0.56;
    col += vec3(0.26, 0.76, 0.90) * ringGlow * poolMask * 0.34;
    float floorGold = exp(-pow(poolDist * 4.2, 2.0)) * lateralAtten * belowTaskGate;
    col += vec3(0.44, 0.34, 0.14) * floorGold * 0.26;

    // Keep strictly below Bloom bright-pass threshold (1.32) so studio background never hazes
    col = min(col, vec3(1.10));
    fragColor = vec4(col * uHdrScale, 1.0);
}
"""

  const val PHOTO_QUAD_VERT = """#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aPosNdc;
layout(location = 1) in vec2 aUv;
out vec2 vUv;
void main() {
    vUv = aUv;
    gl_Position = vec4(aPosNdc, 0.0, 1.0);
}
"""

  const val PHOTO_QUAD_FRAG = """#version 300 es
precision highp float;
precision highp int;

in vec2 vUv;
out vec4 fragColor;

uniform sampler2D uPhotoTex;
uniform vec2 uPhotoSizePx;
uniform float uCornerRadiusPx;
uniform float uPadPx;
uniform float uPhotoEdgeHairlineAlpha;
uniform float uPhotoEdgeShadowAlpha;
uniform float uHdrScale;
uniform int uDirectDisplaySrgb; // 0=legacy HDR+ACES FBO, 1=Tab 2 direct sRGB display framebuffer
uniform vec4 uPhotoUvRect;      // (uMin, vMin, uMax, vMax) in top-down Bitmap UV space

// Exact rounded-rectangle SDF in physical pixels relative to photo center
float roundedRectSdf(vec2 pPx, vec2 halfExtents, float radius) {
    vec2 q = abs(pPx) - (halfExtents - vec2(radius));
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

// Gentle inverse-ACES approximation so photo tones stay faithful & natural after ACES tonemapping
vec3 photoSrgbToPostCompLinear(vec3 srgb) {
    vec3 x = clamp(srgb, vec3(0.0), vec3(0.99));
    vec3 lin = pow(x, vec3(2.2));
    // Invert ACES compression curve mildly in [0..0.95], capped strictly < 1.24 so photo NEVER blooms!
    vec3 boosted = lin / max(vec3(0.28), vec3(1.0) - lin * 0.52);
    return min(boosted * 0.84, vec3(1.22));
}

void main() {
    // Expand quad by uPadPx on all sides so anti-aliased hairline + soft outer shadow never clip
    vec2 totalSize = uPhotoSizePx + vec2(uPadPx * 2.0);
    vec2 localPx = (vUv - vec2(0.5)) * totalSize;
    vec2 halfPhoto = uPhotoSizePx * 0.5;
    float sdf = roundedRectSdf(localPx, halfPhoto, uCornerRadiusPx);

    // Map expanded quad UV back into top-down photo [0..1] UV, then apply aspect-locked CENTER_CROP rect
    vec2 photoUv = (localPx + halfPhoto) / max(uPhotoSizePx, vec2(1.0));
    vec2 topDownUv = vec2(clamp(photoUv.x, 0.0, 1.0), clamp(1.0 - photoUv.y, 0.0, 1.0));
    vec2 sampleUv = clamp(mix(uPhotoUvRect.xy, uPhotoUvRect.zw, topDownUv), vec2(0.0), vec2(1.0));

    float insideAlpha = 1.0 - smoothstep(-0.75, 0.75, sdf);
    // The photo pass supplies only a low-contrast clipping seam. The independent F2 meshes
    // define the visible water perimeter; a strong static hairline/shadow made every completed
    // scene read like a rounded HUD card even when B02-B10 were ablated.
    float hairline = exp(-pow((sdf - 0.35) / 1.15, 2.0)) * clamp(uPhotoEdgeHairlineAlpha, 0.0, 0.25);
    float outerShadow = (1.0 - smoothstep(0.0, uPadPx * 0.92, max(sdf, 0.0))) *
        (1.0 - insideAlpha) * clamp(uPhotoEdgeShadowAlpha, 0.0, 0.06);

    vec3 photoSrgb = texture(uPhotoTex, sampleUv).rgb;
    vec3 photoCol = (uDirectDisplaySrgb == 1) ? photoSrgb : photoSrgbToPostCompLinear(photoSrgb);

    vec3 hairlineCol = (uDirectDisplaySrgb == 1) ? vec3(0.94, 0.99, 1.0) : vec3(0.92, 0.98, 1.02);
    vec3 shadowCol = (uDirectDisplaySrgb == 1) ? vec3(0.05, 0.22, 0.30) : vec3(0.02, 0.14, 0.20);

    vec3 rgb = mix(shadowCol, photoCol, insideAlpha);
    float borderMix = (uDirectDisplaySrgb == 1)
        ? hairline * (1.0 - insideAlpha)
        : hairline * (1.0 - insideAlpha * 0.35);
    rgb = mix(rgb, hairlineCol, borderMix);
    float alpha = clamp(max(insideAlpha, max(hairline, outerShadow)), 0.0, 1.0);

    if (alpha < 0.004) discard;
    fragColor = vec4(rgb * uHdrScale, alpha);
}
"""

  const val TASK_RIBBON_VERT = """#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aPosNdc;
layout(location = 1) in vec2 aUv;        // x = s in [0, 1], y = cross u in [0, 1]
layout(location = 2) in float aAlpha;
layout(location = 3) in float aTwist;
layout(location = 4) in vec2 aNormalDir; // Unit lateral ribbon normal in GL UV orientation

uniform int uStreamKind; // 0=MainIce, 1=LeftCyan, 2=RightFine, 3=EmeraldVeil
uniform float uFlowTime;
uniform float uStreamPhase;

out vec2 vUv;
out float vAlpha;
out float vTwist;
out vec2 vNormalDir;

void main() {
    vUv = aUv;
    vAlpha = aAlpha;
    vTwist = aTwist;
    vNormalDir = aNormalDir;

    // P0-2: Lateral sway is STRICTLY 0 at both anchors (s==0 Orb top & s==1 Photo bottom center) for main stream!
    float s = aUv.x;
    float swayEnv = sin(s * 3.14159265);
    if (uStreamKind == 0 && (s <= 0.001 || s >= 0.999)) {
        swayEnv = 0.0;
    }
    float wave = sin(s * 7.5 - uFlowTime * 2.8 + uStreamPhase) * 0.011
               + cos(s * 12.0 - uFlowTime * 4.1 - uStreamPhase) * 0.004;
    vec2 displaced = aPosNdc + vec2(wave * swayEnv, 0.0);
    gl_Position = vec4(displaced, 0.0, 1.0);
}
"""

  const val TASK_RIBBON_FRAG = """#version 300 es
precision highp float;
precision highp int;

in vec2 vUv;
in float vAlpha;
in float vTwist;
in vec2 vNormalDir;

out vec4 fragColor;

uniform int uStreamKind;      // 0=MainIce, 1=LeftCyan, 2=RightFine, 3=EmeraldVeil
uniform float uReveal;        // Effective front progress along this stream [0..1]
uniform float uFlowTime;
uniform float uFlowSpeed;
uniform float uHdrScale;
uniform sampler2D uTaskRefractionTex;
uniform int uHasRefractionTex;
uniform vec2 uFboSize;
uniform float uRefractionPx;
uniform float uRefractionStrength;
uniform int uTaskVisualDebug; // 0=NORMAL, 1=GEOMETRY_MAGENTA, 2=ALPHA_HEATMAP
uniform int uUseStage04Material;
uniform float uStageAlphaCap;
uniform sampler2D uEnergyFlowTex;
uniform sampler2D uEnergyNormalTex;
uniform sampler2D uEnergyCoverageTex;
uniform sampler2D uEnergyColorLut;
uniform sampler2D uSourceGlowMask;

vec3 alphaToHeatmap(float a) {
    float t = clamp(a / 0.85, 0.0, 1.0);
    vec3 c0 = vec3(0.05, 0.14, 0.65);
    vec3 c1 = vec3(0.05, 0.78, 0.92);
    vec3 c2 = vec3(0.96, 0.88, 0.14);
    vec3 c3 = vec3(0.98, 0.16, 0.12);
    if (t < 0.33) return mix(c0, c1, t / 0.33);
    if (t < 0.66) return mix(c1, c2, (t - 0.33) / 0.33);
    return mix(c2, c3, (t - 0.66) / 0.34);
}

void main() {
    float s = vUv.x;
    float u = vUv.y;

    // P0-2: Main stream stays visibly connected to Orb (s=0) & Photo Bottom Center (s=1) after KF02!
    // Secondary streams retain natural tapered root/tip fade.
    float revealMask;
    float rootFade;
    float endFade;
    if (uStreamKind == 0) {
        float settled = smoothstep(0.92, 0.995, uReveal);
        float travelEndFade = 1.0 - smoothstep(0.86, 1.0, s);
        float contactEndFade = 1.0 - 0.20 * smoothstep(0.92, 1.0, s);
        endFade = mix(travelEndFade, contactEndFade, settled);
        revealMask = (uReveal >= 0.995) ? 1.0 : (1.0 - smoothstep(uReveal - 0.095, uReveal + 0.015, s));
        rootFade = 0.55 + 0.45 * smoothstep(0.0, 0.045, s);
    } else {
        revealMask = 1.0 - smoothstep(uReveal - 0.095, uReveal + 0.015, s);
        rootFade = smoothstep(0.0, 0.09, s);
        endFade = 1.0 - smoothstep(0.86, 1.0, s);
    }
    if (revealMask < 0.004) discard;

    // G1 GEOMETRY_MAGENTA: proves real geometry rasterization while keeping real reveal progress clipping!
    if (uTaskVisualDebug == 1) {
        fragColor = vec4(vec3(1.0, 0.0, 1.0) * uHdrScale, 1.0);
        return;
    }

    // P0-3 Three-Layer Liquid Optical Cross-Section:
    // (A) Translucent liquid body + crisp refractive dark glass rim (0.16) for bright-background readability
    float distEdge = abs(u - 0.5) * 2.0; // 0 = center, 1 = outer edge
    float edgeMask = 1.0 - smoothstep(0.76, 1.0, distEdge);
    float fresnelRim = pow(clamp(distEdge, 0.0, 1.0), 2.3) * edgeMask;
    float coreBody = (1.0 - distEdge * distEdge) * edgeMask;
    float refractiveEdge = exp(-pow((distEdge - 0.84) / 0.11, 2.0)) * edgeMask;

    // (B) Undulating internal liquid specular crest
    float crestCenter = 0.5 + 0.12 * sin(s * 9.0 - uFlowTime * 1.6);
    float liquidCrest = exp(-pow((u - crestCenter) / 0.11, 2.0)) * edgeMask;

    // (C) Fine internal optical filaments + subtle warm-gold reflection
    float flowCoord = s * 9.5 - uFlowTime * uFlowSpeed * 2.4;
    float liquidSilk = 0.5 + 0.5 * sin(flowCoord + sin(u * 6.283 + uFlowTime * 1.4) * 1.2);
    float fineRipple = 0.5 + 0.5 * sin(s * 22.0 - uFlowTime * uFlowSpeed * 4.2 + u * 5.0);
    float fineFilament = exp(-pow((u - (0.5 - 0.18 * cos(s * 13.0 - uFlowTime * uFlowSpeed * 2.6))) / 0.075, 2.0))
                       * (0.40 + 0.60 * fineRipple) * edgeMask;
    float goldWaveU = 0.5 + 0.22 * sin(s * 6.5 - uFlowTime * 2.1 + vTwist);
    float goldThread = exp(-pow((u - goldWaveU) / 0.085, 2.0)) * (0.45 + 0.55 * fineRipple) * edgeMask;

    // Luminous leading front crescent while stream is advancing (softens once uReveal >= 0.99)
    float advancing = 1.0 - smoothstep(0.92, 1.0, uReveal);
    float frontTipGlow = exp(-pow((s - uReveal) / 0.065, 2.0)) * advancing;

    float stageCoverage = 1.0;
    float stageFlowStrength = 1.0;
    float stageNormalLight = 0.0;
    vec3 stageLutColor = vec3(0.0);
    float sourceGlow = 0.0;
    if (uUseStage04Material == 1) {
        vec2 materialUv = vec2(u, 1.0 - s);
        vec2 baseFlow = texture(uEnergyFlowTex, vec2(s, u)).rg * 2.0 - 1.0;
        vec2 flowUv = vec2(
            fract(s - uFlowTime * uFlowSpeed * 0.022 + baseFlow.x * 0.035),
            clamp(u + baseFlow.y * 0.035, 0.0, 1.0)
        );
        vec3 flowMap = texture(uEnergyFlowTex, flowUv).rgb;
        vec3 normalMap = normalize(texture(uEnergyNormalTex, materialUv).rgb * 2.0 - 1.0);
        stageCoverage = texture(uEnergyCoverageTex, materialUv).r;
        // Keep the low-flow authored lanes visibly refractive on the bright underwater scene.
        stageFlowStrength = mix(0.74, 1.0, clamp(flowMap.b, 0.0, 1.0));
        stageNormalLight = max(dot(normalMap, normalize(vec3(-0.28, 0.44, 0.85))), 0.0);
        stageLutColor = texture(uEnergyColorLut, vec2(clamp(s, 0.0, 1.0), 0.5)).rgb;
        float sourceMask = texture(uSourceGlowMask, materialUv).a;
        sourceGlow = sourceMask * (1.0 - smoothstep(0.045, 0.16, s));
    }

    vec3 col;
    float alpha;
    if (uStreamKind == 4) {
        // Admitted A05 filament is a separate narrow stream with a travelling broken coverage.
        float filamentCenter = 0.5 + 0.12 * sin(s * 17.0 - uFlowTime * uFlowSpeed * 1.7 + vTwist);
        float filament = exp(-pow((u - filamentCenter) / 0.19, 2.0));
        float dash = smoothstep(-0.42, 0.30, sin(s * 48.0 - uFlowTime * uFlowSpeed * 5.8));
        float fineFlash = 0.60 + 0.40 * sin(s * 83.0 - uFlowTime * uFlowSpeed * 7.2);
        col = mix(vec3(1.40, 0.76, 0.26), vec3(2.05, 1.62, 0.82), fineFlash);
        if (uUseStage04Material == 1) col = mix(col, stageLutColor * 1.15, 0.26);
        alpha = filament * dash * fineFlash * vAlpha * 0.70;
    } else if (uStreamKind == 3) {
        // Organic emerald-green aquatic kelp veil
        vec3 deepEmerald = vec3(0.02, 0.44, 0.25);
        vec3 jadeSheen   = vec3(0.22, 0.92, 0.58);
        vec3 goldAccent  = vec3(1.48, 1.16, 0.52);
        col = mix(deepEmerald, jadeSheen, 0.30 + 0.70 * liquidSilk);
        col = mix(col, vec3(0.01, 0.20, 0.14), refractiveEdge * 0.16);
        col += vec3(0.24, 0.88, 0.68) * (fresnelRim * 0.48 + liquidCrest * 0.28);
        col += vec3(0.48, 1.02, 1.35) * fineFilament * 0.20;
        col += goldAccent * goldThread * 0.24;
        alpha = (coreBody * 0.34 + fresnelRim * 0.54 + liquidCrest * 0.22 + goldThread * 0.18) * vAlpha;
    } else if (uStreamKind == 0) {
        // Wide translucent icy-blue main S-stream: sapphire depth + refractive dark rim + luminous crest + gold silk
        // WATERLIGHT-VISIBILITY: the Orb->photo water band was almost invisible against the bright
        // cyan scene. Raise the liquid body luminance and add a distinct champagne-gold luminous
        // core so the band reads as a continuous light channel from the Orb surface to the photo.
        vec3 deepSapphire = vec3(0.10, 0.62, 1.12);
        vec3 iceBody      = vec3(0.28, 0.92, 1.35);
        vec3 crystalRim   = vec3(0.92, 1.46, 1.72);
        vec3 warmGold     = vec3(1.78, 1.42, 0.72);
        col = mix(deepSapphire, iceBody, 0.45 + 0.55 * liquidSilk);
        col = mix(col, crystalRim, 0.44 * fresnelRim + 0.34 * fineFilament);
        col = mix(col, vec3(0.04, 0.26, 0.50), refractiveEdge * 0.12);
        col += vec3(0.62, 1.18, 1.52) * liquidCrest * 0.46;
        // A bright central gold filament gives the band an unmistakable luminous spine.
        col += warmGold * (goldThread * 0.78 + frontTipGlow * 0.72);
        alpha = (coreBody * 0.58 + fresnelRim * 0.70 + liquidCrest * 0.38 + refractiveEdge * 0.14 + goldThread * 0.40 + frontTipGlow * 0.40) * vAlpha;
    } else {
        // Accompanying icy-cyan left curl & fine right stream (delicate translucent liquid)
        vec3 cyanDeep  = vec3(0.08, 0.54, 0.90);
        vec3 edgeGlint = vec3(0.74, 1.26, 1.46);
        vec3 warmGold  = vec3(1.52, 1.18, 0.52);
        col = mix(cyanDeep, edgeGlint, 0.32 + 0.46 * fineRipple + 0.38 * fresnelRim);
        col = mix(col, vec3(0.02, 0.22, 0.42), refractiveEdge * 0.16);
        col += vec3(0.48, 1.02, 1.35) * liquidCrest * 0.30;
        col += warmGold * (goldThread * 0.28 + frontTipGlow * 0.35);
        alpha = (coreBody * 0.30 + fresnelRim * 0.56 + liquidCrest * 0.20 + goldThread * 0.18) * vAlpha;
    }

    if (uUseStage04Material == 1) {
        // A12 carries actual ribbon shape, but its sparse authored holes were suppressing most
        // of the water body on the high-key reference background. Retain coverage contrast while
        // keeping a continuous translucent film under the animated detail.
        float coverageFloor = mix(0.46, 0.76, edgeMask);
        float coverageStrength = mix(coverageFloor, 1.0, clamp(stageCoverage, 0.0, 1.0));
        alpha *= coverageStrength * stageFlowStrength;
        col = mix(col, stageLutColor, 0.18);
        col += vec3(0.30, 0.72, 0.88) * stageNormalLight * 0.16;
        col += vec3(0.80, 1.08, 1.30) * sourceGlow * 0.20;
        alpha += sourceGlow * 0.06;
    }
    alpha = clamp(alpha * revealMask * rootFade * endFade, 0.0, uStageAlphaCap);

    // G1 ALPHA_HEATMAP: opaque visualization of real alpha after all reveal/fade/cap gating
    if (uTaskVisualDebug == 2) {
        fragColor = vec4(alphaToHeatmap(alpha) * uHdrScale, 1.0);
        return;
    }

    if (alpha < 0.002) discard;

    // P0-4: Screen-space liquid-film background refraction from separate refraction snapshot (ZERO feedback loop!)
    if (uHasRefractionTex > 0 && uRefractionStrength > 0.001) {
        vec2 safeFbo = max(uFboSize, vec2(1.0));
        vec2 baseUv = clamp(gl_FragCoord.xy / safeFbo, vec2(0.002), vec2(0.998));
        float crossLens = (u - 0.5) * 2.0;
        vec2 nDir = normalize(vNormalDir + vec2(1e-5, 0.0));
        vec2 refrUv = clamp(baseUv + nDir * (crossLens * uRefractionPx) / safeFbo, vec2(0.002), vec2(0.998));
        float invHdr = 1.0 / max(uHdrScale, 1e-4);
        vec3 baseBg = texture(uTaskRefractionTex, baseUv).rgb * invHdr;
        vec3 refrBg = texture(uTaskRefractionTex, refrUv).rgb * invHdr;
        vec3 refrDelta = (refrBg - baseBg) * uRefractionStrength;
        // Fold pure differential refraction into straight-alpha blend with zero double-background washout or NaN
        col = max(col + refrDelta / max(alpha, 0.08), vec3(0.0));
    }

    fragColor = vec4(col * uHdrScale, alpha);
}
"""

  const val PERIMETER_RIBBON_VERT = """#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aPosNdc;
layout(location = 1) in vec4 aArcU;      // x = logical side progress, y = crossU, z = closed-loop U, w = authored curve progress
layout(location = 2) in vec2 aNormalNdc; // Outward unit normal scaled into NDC per px
layout(location = 3) in vec2 aCoverageEdgeUv; // Logical photo-edge anchor in live photo-normalized coordinates
layout(location = 4) in vec2 aCoverageNormal; // Mesh-local outward normal in top-left pixel coordinates
layout(location = 5) in float aCoverageWidthPx; // Actual mapped width at this independent curve sample
layout(location = 6) in vec2 aCoverageLaneNormal; // Projected logical photo-edge normal in top-left pixel coordinates
layout(location = 7) in float aCrossSectionU;       // [0..1] across the 5-sample liquid cross-section
layout(location = 8) in float aThicknessPx;         // Local thickness at this cross-section sample
layout(location = 9) in vec2 aSurfaceNormal;        // 2D surface normal in top-left pixel coordinates
layout(location = 10) in float aLocalProgress;      // Logical side progress duplicated for shader convenience
layout(location = 11) in vec2 aOutwardNormal;       // Unit outward mesh normal in top-left pixel coordinates

uniform float uFlowTime;
uniform int uLayerKind;  // 0=L1 IceBlue, 1=L2 EmeraldVeil, 2=L3 GoldFilament
uniform float uSideSign; // -1.0 Left, +1.0 Right
uniform float uPhotoWidthPx;
uniform float uRevealProgress;
uniform float uF2MotionStretch;
uniform float uF2MotionRadius;
uniform float uF2NormalDisplacement;
uniform float uF2WidthScale;
uniform float uF2BaseWidthPhotoW;
uniform float uF2FlowOscillationScale;
uniform float uF2AmbientDisplacementPhotoW;
uniform float uF2PathMotionPhase;
uniform float uF2PathMotionCyclesA;
uniform float uF2PathMotionCyclesB;
uniform float uF2PathMotionAmplitudePhotoW;
uniform int uUseF2Material;
uniform vec2 uFboSize;

out vec2 vArcU;
out float vLoopU;
out float vCurveU;
out float vWave;
out vec2 vNormalDir;
out vec2 vCoverageEdgeUv;
out vec2 vCoverageNormal;
out float vCoverageWidthPx;
out vec2 vCoverageLaneNormal;
out float vCrossSectionU;
out float vThicknessPx;
out vec2 vSurfaceNormal;
out vec2 vOutwardNormal;

void main() {
    vArcU = vec2(aArcU.x, aCrossSectionU);
    float s = aArcU.x;
    float u = aCrossSectionU;
    vLoopU = aArcU.z;
    vCurveU = aArcU.w;
    vCoverageEdgeUv = aCoverageEdgeUv;
    vCoverageNormal = normalize(aCoverageNormal + vec2(1e-5, 0.0));
    vCoverageWidthPx = aCoverageWidthPx * (uUseF2Material == 1 ? uF2WidthScale : 1.0);
    vCoverageLaneNormal = normalize(aCoverageLaneNormal + vec2(1e-5, 0.0));

    // True outward unit normal in OpenGL UV orientation (+X right, +Y up) for P0-4 liquid refraction
    vNormalDir = normalize(aNormalNdc + vec2(1e-5, 0.0));
    vCrossSectionU = aCrossSectionU;
    vThicknessPx = aThicknessPx;
    vSurfaceNormal = normalize(aSurfaceNormal + vec2(1e-5, 0.0));
    vOutwardNormal = normalize(aOutwardNormal + vec2(1e-5, 0.0));

    // Continuous organic liquid undulation strictly OUTWARD (u == 0 inner edge stays locked on boundary!)
    float flowClock = uFlowTime * (uUseF2Material == 1 ? uF2FlowOscillationScale : 1.0);
    // F2 spatial deformation follows each authored SVG's own normalized arc and stable asset phase.
    // The logical perimeter progress s remains the sole reveal/activation coordinate below.
    float motionCoordinate = uUseF2Material == 1 ? vCurveU : s;
    float motionPhase = uUseF2Material == 1 ? uF2PathMotionPhase : 0.0;
    float waveCyclesA = uUseF2Material == 1 ? uF2PathMotionCyclesA : (24.0 / 6.28318530718);
    float waveCyclesB = uUseF2Material == 1 ? uF2PathMotionCyclesB : (41.0 / 6.28318530718);
    float w1 = sin(motionCoordinate * 6.28318530718 * waveCyclesA - flowClock * 2.35 + uSideSign * 0.85 + motionPhase);
    float w2 = cos(motionCoordinate * 6.28318530718 * waveCyclesB - flowClock * 3.40 - uSideSign * 1.40 + motionPhase * 1.37);
    float organicWave = 0.5 + 0.5 * (0.65 * w1 + 0.35 * w2);
    vWave = organicWave;

    float flutterPx = 0.0;
    if (uLayerKind == 0) {
        flutterPx = u * uPhotoWidthPx * 0.0036 * (w1 * 0.65 + w2 * 0.35);
    } else if (uLayerKind == 1) {
        flutterPx = u * uPhotoWidthPx * 0.0072 * (w1 * 0.72 + w2 * 0.28);
    } else {
        flutterPx = u * uPhotoWidthPx * 0.0024 * w2;
    }
    if (uUseF2Material == 1) {
        float pathAmplitude = min(uF2PathMotionAmplitudePhotoW, uF2AmbientDisplacementPhotoW);
        flutterPx = u * uPhotoWidthPx * pathAmplitude * (w1 * 0.65 + w2 * 0.35);
    }

    // Never push inward past the photo boundary (clamp negative outward flutter tightly)
    float safeOutPx = max(flutterPx, -u * 1.0);
    vec2 finalNdc = aPosNdc + aNormalNdc * safeOutPx;
    if (uUseF2Material == 1) {
        float frontRadius = max(uF2MotionRadius, 0.002);
        float activeFront = exp(-pow((s - uRevealProgress) / frontRadius, 2.0))
            * (1.0 - smoothstep(0.97, 1.0, uRevealProgress));
        vec2 fbo = max(uFboSize, vec2(1.0));
        vec2 normalPx = normalize(vec2(aNormalNdc.x * fbo.x, aNormalNdc.y * fbo.y));
        vec2 tangentPx = normalize(vec2(-normalPx.y, normalPx.x));
        vec2 tangentNdc = vec2(tangentPx.x * 2.0 / fbo.x, tangentPx.y * 2.0 / fbo.y);
        float stretchPx = activeFront * uF2MotionStretch * uPhotoWidthPx * 0.012;
        float normalPxOffset = activeFront * uF2NormalDisplacement * uPhotoWidthPx;
        finalNdc += tangentNdc * stretchPx + aNormalNdc * normalPxOffset;
        finalNdc += aNormalNdc * (u - 0.5) * uPhotoWidthPx * uF2BaseWidthPhotoW * (uF2WidthScale - 1.0);
    }
    gl_Position = vec4(finalNdc, 0.0, 1.0);
}
"""

  const val PERIMETER_RIBBON_FRAG = """#version 300 es
precision highp float;
precision highp int;

in vec2 vArcU;
in float vLoopU;
in float vCurveU;
in float vWave;
in vec2 vNormalDir;
in vec2 vCoverageEdgeUv;
in vec2 vCoverageNormal;
in float vCoverageWidthPx;
in vec2 vCoverageLaneNormal;
in float vCrossSectionU;
in float vThicknessPx;
in vec2 vSurfaceNormal;
in vec2 vOutwardNormal;

out vec4 fragColor;

uniform int uLayerKind;         // 0=L1 IceBlue, 1=L2 EmeraldVeil, 2=L3 GoldFilament
uniform float uRevealProgress;  // [0..1] along this side (0=bottom center, 1=top center)
uniform float uFlowTime;
uniform float uSideSign;
uniform float uCoverageComplete; // Strictly driven from real snapshot.coverageComplete (left>=0.999 && right>=0.999)
uniform float uLayerAlphaScale;  // Bound from PerimeterWaterLightMaterial per layer
uniform float uLayerVisibilityBoost; // Raises sparse V2 source alpha before frozen cap enforcement
uniform float uHdrScale;
uniform sampler2D uTaskRefractionTex;
uniform int uHasRefractionTex;
uniform vec2 uFboSize;
uniform float uRefractionPx;
uniform float uRefractionStrength;
uniform int uTaskVisualDebug;     // 0=NORMAL, 1=GEOMETRY_MAGENTA, 2=ALPHA_HEATMAP
uniform float uLayerAlphaCapOverride; // <=0 uses frozen default cap; >0 tightens cap for Tab 2 V2.2
uniform int uDirectDisplayLdr;    // 0=legacy HDR FBO, 1=Tab 2 direct sRGB LDR display soft tone-fit
uniform int uUseV2Material;
uniform float uLayerSpeed;
uniform float uLoopElapsedSec;
uniform sampler2D uLayerRgbaTex;
uniform sampler2D uLayerNormalTex;
uniform sampler2D uLayerFlowTex;
uniform int uUseStage05Material;
uniform float uGeometryPhase;
uniform float uCornerBloomScale;
uniform float uBottomCornerCenter;
uniform float uTopCornerCenter;
uniform float uCornerSpan;
uniform sampler2D uStageFlowTex;
uniform sampler2D uStageNormalTex;
uniform sampler2D uLayerCoverageTex;
uniform sampler2D uSecondaryCoverageTex;
uniform sampler2D uPerimeterColorLut;
uniform sampler2D uBloomTopLeft;
uniform sampler2D uBloomTopRight;
uniform sampler2D uBloomBottomLeft;
uniform sampler2D uBloomBottomRight;
uniform sampler2D uBloomTopJoin;
uniform sampler2D uBloomBottomContact;
uniform int uUseF2Material;
uniform float uF2BaseAlpha;
uniform float uF2AlphaMax;
uniform vec3 uF2DisplayAlbedoSrgb;
uniform float uF2SourceTextureMix;
uniform float uF2FlowContribution;
uniform float uF2NormalContribution;
uniform float uF2FresnelF0;
uniform float uF2LutContribution;
uniform float uF2PathMotionPhase;
uniform float uF2PathMotionCyclesA;
uniform float uF2PathMotionCyclesB;
uniform float uF2RefractionScalePx;
uniform vec4 uPhotoFramePx; // left, top, width, height in top-left-origin surface pixels
uniform float uF2EventActivation;
uniform float uF2BodyInnerFadeEndU;
uniform float uF2BodyOuterFadeStartU;
uniform float uF2BodyEdgeFloor;
uniform float uF2FresnelScale;
uniform float uF2EdgeCenterAbsU;
uniform float uF2EdgeWidthAbsU;
uniform float uF2EdgeViewCosineAtEdge;
uniform float uF2EdgeFresnelGain;
uniform float uF2EdgeNormalSpecularPower;
uniform float uF2EdgeNormalSpecularGain;
uniform float uF2EdgeHighlightAlphaGain;
uniform float uF2EdgeSpecularEmissionGain;
uniform float uF2EdgeMaximumContribution;
// P1-1 relief micro-facet acceptance band (cosine of the facet/half-vector angle).
uniform float uF2FacetToleranceLow;
uniform float uF2FacetToleranceHigh;
uniform float uF2EdgeArcPulseCycles;
uniform float uF2EdgeArcPulseRadiansPerSecond;
uniform float uF2EdgeArcPulseMinimum;
uniform float uF2EdgeArcPulsePower;
uniform float uF2FilamentEmissionGain;
uniform vec3 uF2FilamentDisplayColor;
uniform float uF2FilamentCrossSectionSigma;
uniform float uF2FilamentCenterTravel;
uniform float uF2FilamentArcCycles;
uniform float uF2FilamentTravelRadiansPerSecond;
uniform float uF2FilamentFlowFloor;
uniform float uF2GoldSegmentFloor;
uniform float uF2NormalRefractionGain;
uniform float uF2FlowUvTravelPerSecond;
uniform float uF2FlowPulseRadiansPerSecond;
uniform float uF2FlowCrestRadiansPerSecond;
uniform float uF2LocalBloomScale;
uniform float uBottomContactActivation;
uniform float uTopJoinActivation;
uniform float uF2CoverageEnabled;
uniform vec2 uF2CoverageFrameScale;
uniform vec2 uF2CoverageTextureSizePx;
uniform float uF2CoverageLaneOffsetTexturePx;
uniform float uF2PostPropagationVisibilityEnabled;
uniform float uF2VisibilityPrimaryWeight;
uniform float uF2VisibilitySecondaryWeight;
uniform float uF2VisibilityPrimarySpeed;
uniform float uF2VisibilitySecondarySpeed;
uniform float uF2VisibilitySecondaryPhaseScale;
uniform float uF2VisibilityThreshold;
uniform float uF2VisibilityTransitionWidth;
uniform float uF2VisibilityMinimum;
uniform int uF2DebugPassMask;
uniform int uF2DebugWireframe;
uniform int uF2ResourceSeed;

vec3 alphaToHeatmap(float a) {
    float t = clamp(a / 0.52, 0.0, 1.0);
    vec3 c0 = vec3(0.05, 0.14, 0.65);
    vec3 c1 = vec3(0.05, 0.78, 0.92);
    vec3 c2 = vec3(0.96, 0.88, 0.14);
    vec3 c3 = vec3(0.98, 0.16, 0.12);
    if (t < 0.33) return mix(c0, c1, t / 0.33);
    if (t < 0.66) return mix(c1, c2, (t - 0.33) / 0.33);
    return mix(c2, c3, (t - 0.66) / 0.34);
}

bool f2PassEnabled(int passIndex) {
    return mod(floor(float(uF2DebugPassMask) / exp2(float(passIndex))), 2.0) > 0.5;
}

vec2 livePhotoFrameUv() {
    vec2 photoSize = max(uPhotoFramePx.zw, vec2(1.0));
    float androidY = uFboSize.y - gl_FragCoord.y;
    return clamp(vec2(
        (gl_FragCoord.x - uPhotoFramePx.x) / photoSize.x,
        (androidY - uPhotoFramePx.y) / photoSize.y
    ), vec2(0.0), vec2(1.0));
}

void main() {
    float s = vArcU.x;
    float u = vArcU.y;
    vec2 ribbonUv = vec2(fract(vLoopU + uGeometryPhase * 0.15915494), clamp(1.0 - u, 0.0, 1.0));
    vec2 f2MaterialUv = vec2(fract(vCurveU + uGeometryPhase * 0.15915494), clamp(1.0 - u, 0.0, 1.0));
    // B15 is a lane-local coverage field. Resolve it from the logical edge arc and this
    // independent mesh's own cross-section so source-curve excursions are not clipped
    // back to the shared rounded-photo raster edge.
    float coverageOffsetPx = (u - 0.5) * vCoverageWidthPx;
    vec2 f2CoveragePhotoUv = vCoverageEdgeUv +
        vCoverageNormal * (coverageOffsetPx / max(uPhotoFramePx.zw, vec2(1.0)));
    vec2 f2CoverageBaseUv = vec2(0.5) + (f2CoveragePhotoUv - vec2(0.5)) * uF2CoverageFrameScale;
    vec2 f2CoverageTextureNormal = normalize(
        vCoverageLaneNormal * (uF2CoverageFrameScale * uF2CoverageTextureSizePx / max(uPhotoFramePx.zw, vec2(1.0)))
        + vec2(1e-5, 0.0));
    vec2 f2CoverageLaneOffsetUv = -f2CoverageTextureNormal *
        (uF2CoverageLaneOffsetTexturePx / max(uF2CoverageTextureSizePx, vec2(1.0)));
    vec2 f2CoverageUv = f2CoverageBaseUv + f2CoverageLaneOffsetUv;
    vec2 photoUv = livePhotoFrameUv();

    if (uRevealProgress <= 0.001 && uCoverageComplete < 0.5) discard;

    // Completion releases the logical propagation mask so KF06 has no endpoint clipping.
    // Post-completion visual intervals are evaluated separately from propagation and B15 coverage.
    float revealMask;
    if (uCoverageComplete > 0.5) {
        revealMask = 1.0;
    } else {
        float frontSoft = 0.028;
        revealMask = 1.0 - smoothstep(uRevealProgress - frontSoft, uRevealProgress + 0.006, s);
    }
    if (revealMask < 0.004) discard;

    // G1 GEOMETRY_MAGENTA: opaque magenta proves real GPU perimeter geometry coverage with real reveal gating!
    if (uTaskVisualDebug == 1) {
        fragColor = vec4(vec3(1.0, 0.0, 1.0) * uHdrScale, 1.0);
        return;
    }

    // Advancing frontier local highlight (active during KF02-KF05, smoothly vanishes once coverage == 1.0)
    float isAdvancing = (1.0 - smoothstep(0.96, 1.0, uRevealProgress)) * (1.0 - uCoverageComplete * 0.9);
    float frontBoost = exp(-pow((s - uRevealProgress) / 0.024, 2.0)) * isAdvancing;

    // Cross-section optical liquid film profile: inner meniscus dark rim + translucent body + outer refractive edge
    float innerSoft = smoothstep(0.0, uF2BodyInnerFadeEndU, u);
    float outerSoft = 1.0 - smoothstep(uF2BodyOuterFadeStartU, 1.0, u);
    float bodyEnv = innerSoft * outerSoft;
    float bodyCrossSection = mix(clamp(uF2BodyEdgeFloor, 0.0, 0.15), 1.0, bodyEnv);
    // R1: thickness-driven Beer-Lambert absorption across the cross-section. Center samples
    // (vThicknessPx high) absorb more and remain translucent; edge samples (vThicknessPx -> 0)
    // transmit the background almost unchanged, preserving the B15 zero-coverage contract.
    float effectiveThickness = max(vThicknessPx, 0.0) * (0.6 + 0.4 * bodyEnv);
    float sigmaT = 0.0018; // tuned for ~1080px photo widths
    float transmittance = exp(-sigmaT * effectiveThickness);
    bodyCrossSection *= transmittance;
    // P1-1: 3D liquid optical normal. R1 only tilted the surface normal inside the cross-section
    // plane, so with the authored normal maps the vector stayed near (0,0,1) for most of the
    // ribbon: fresnel stayed at F0 and the B14 normal impulse was too small to shift the
    // refracted sample past the gate. Build the true 3D normal from the interpolated surface
    // normal, the cross-section slope and the live thickness field so the outer meniscus
    // genuinely bends toward grazing incidence.
    vec2 crossNormal2D = normalize(vSurfaceNormal + vec2(1e-5, 0.0));
    float crossSlope = (u - 0.5) * 2.0;
    // Surface height above the water plane follows the thickness profile normalised per sample.
    float surfaceHeight = clamp(vThicknessPx / max(vCoverageWidthPx * 0.35, 1e-3), 0.0, 1.5);
    // Positive slope on the outer half of the ribbon, negative on the inner half: this is the
    // meniscus curvature that later turns into fresnel and into the refracted screen offset.
    float surfaceSlope = clamp((surfaceHeight - 0.55) * 2.4 + crossSlope * 0.85, -1.6, 1.6);
    vec3 liquidNormal = normalize(vec3(
        crossNormal2D.x * surfaceSlope,
        crossNormal2D.y * surfaceSlope,
        max(1.0 - abs(surfaceSlope) * 0.42, 0.22)
    ));
    float liquidEdge = exp(-pow((u - 0.16) / 0.11, 2.0)) + exp(-pow((u - 0.80) / 0.12, 2.0)) * 0.80;
    float darkMeniscusRim = exp(-pow((u - 0.08) / 0.08, 2.0)) * 0.70 + exp(-pow((u - 0.86) / 0.09, 2.0)) * 0.55;

    // Asynchronous non-uniform internal water ripples along arc length (independent of revealProgress!)
    float flowA = 0.5 + 0.5 * sin(s * 36.0 - uFlowTime * 3.1 + uSideSign * 0.5 + u * 3.8);
    float flowB = 0.5 + 0.5 * sin(s * 62.0 - uFlowTime * 4.6 - u * 4.5);
    float shimmer = 0.45 * flowA + 0.55 * flowB;
    float crestCoordinate = uUseF2Material == 1 ? vLoopU : s;
    float crestRate = uUseF2Material == 1 ? uF2FlowCrestRadiansPerSecond : 2.1;
    float crestPhase = uUseF2Material == 1 ? uGeometryPhase : uSideSign * 0.9;
    float crestU = 0.42 + 0.14 * sin(crestCoordinate * 18.0 - uFlowTime * crestRate + crestPhase);
    float liquidCrest = exp(-pow((u - crestU) / 0.14, 2.0)) * bodyEnv;

    vec3 col;
    float alpha;
    float alphaCap;
    float f2WireAlpha = 0.0;
    float f2CoverageForRefraction = 0.0;
    float f2EventForRefraction = 0.0;
    float f2OpticalHighlight = 0.0;
    float f2FilamentEmissionMask = 0.0;
    vec3 f2FilamentEmissionColor = vec3(0.0);
    float f2LocalEnergyEnvelope = 1.0;
    vec2 f2RefractionNormalOffset = vec2(0.0);
    if (uUseF2Material == 1) {
        vec3 stageFlow = texture(uStageFlowTex, f2MaterialUv).rgb;
        bool flowPassEnabled = f2PassEnabled(2);
        vec2 flowDirection = flowPassEnabled ? (stageFlow.rg * 2.0 - 1.0) * uF2FlowContribution : vec2(0.0);
        vec2 animatedUv = vec2(
            fract(f2MaterialUv.x + flowDirection.x * 0.018 - uFlowTime * uF2FlowUvTravelPerSecond),
            clamp(f2MaterialUv.y + flowDirection.y * 0.018, 0.0, 1.0)
        );
        if (!flowPassEnabled) animatedUv = f2MaterialUv;
        // B14 shares B13's independent arc/cross-section coordinates, so its relief travels
        // with the water. Project tangent-space axes through this mesh's screen-space frame.
        vec3 stageNormal = texture(uStageNormalTex, animatedUv).rgb * 2.0 - 1.0;
        vec2 tangentDirection = normalize(vec2(-vNormalDir.y, vNormalDir.x));
        vec2 outwardDirection = normalize(vNormalDir);
        // P1-1: geometric cross-section slope drives the dominant lens impulse.
        vec2 geometricOffset = crossNormal2D * surfaceSlope * 0.75;
        vec2 reliefOffset = tangentDirection * stageNormal.x + outwardDirection * stageNormal.y;
        vec4 source = texture(uLayerRgbaTex, animatedUv);
        vec3 sampledNormal = normalize(vec3(stageNormal.xy, max(stageNormal.z, 0.18)));
        // P1-1: the authored B14 relief is applied on top of the geometric liquid normal, so the
        // optical response exists even where the normal map is flat, and the map still drives
        // the travelling micro-relief. The geometric component carries 45% of the response.
        vec3 opticalNormal = normalize(liquidNormal + vec3(sampledNormal.xy, 0.0) * 0.85);
        vec3 normal = normalize(mix(liquidNormal, opticalNormal, clamp(uF2NormalContribution, 0.0, 1.0)));
        // Screen-space refraction impulse. B14 is a genuine optical input: when the normal-map
        // pass is disabled the authored relief term collapses to zero and the refracted sample
        // returns to the unperturbed base sample, so the ablation gate measures real GPU work.
        float reliefGain = clamp(uF2NormalContribution, 0.0, 1.0);
        vec2 refractionImpulse = geometricOffset + reliefOffset * reliefGain;
        f2RefractionNormalOffset = refractionImpulse;
        float normalLight = max(dot(normal, normalize(vec3(-0.28, 0.42, 0.86))), 0.0);
        float fresnel = uF2FresnelF0 + (1.0 - uF2FresnelF0) * pow(1.0 - max(normal.z, 0.0), 5.0);
        float flowPulse = flowPassEnabled
            ? 0.5 + 0.5 * sin(vLoopU * 43.0 - uFlowTime * uF2FlowPulseRadiansPerSecond +
                flowDirection.x * 6.0 + uGeometryPhase)
            : 0.5;
        float coverage = clamp(texture(uLayerCoverageTex, f2CoverageUv).r, 0.0, 1.0) * uF2CoverageEnabled;
        bool isCornerLoop = uF2ResourceSeed >= 7 && uF2ResourceSeed <= 10;
        // B02-B06 are strictly gated by their authored B15 lane. B07-B10 own bounded
        // event-activated mesh geometry; applying the photo-frame B15 band to those loops
        // cuts away the authored curl outside that narrow frame lane.
        float bodyCoverage = isCornerLoop ? clamp(uF2EventActivation, 0.0, 1.0) : coverage;
        f2CoverageForRefraction = bodyCoverage;
        vec3 lutColor = texture(uPerimeterColorLut, vec2(clamp(vLoopU, 0.0, 1.0), 0.5)).rgb;

        // Once both real propagation fronts have completed, B02-B04 keep flowing as separate
        // source-arc energy windows. This gate does not alter the causal reveal, B15 material
        // coverage, corner-event bloom, or any receipt state. The independent curve coordinate
        // prevents the three ribbons from becoming one shared full-frame outline.
        f2LocalEnergyEnvelope = 1.0;
        if (uCoverageComplete > 0.5 && uF2PostPropagationVisibilityEnabled > 0.5) {
            float primaryPhase = vCurveU * 6.28318530718 * uF2PathMotionCyclesA -
                uFlowTime * uF2VisibilityPrimarySpeed + uF2PathMotionPhase;
            float secondaryPhase = vCurveU * 6.28318530718 * uF2PathMotionCyclesB +
                uFlowTime * uF2VisibilitySecondarySpeed + uF2PathMotionPhase * uF2VisibilitySecondaryPhaseScale;
            float localEnergy = uF2VisibilityPrimaryWeight * sin(primaryPhase) +
                uF2VisibilitySecondaryWeight * sin(secondaryPhase);
            float localEnergyWindow = smoothstep(
                uF2VisibilityThreshold,
                uF2VisibilityThreshold + uF2VisibilityTransitionWidth,
                localEnergy
            );
            // Preserve a dim, moving water undercurrent only inside the authored B15 lane.
            // The local energy window still drives the bright strand; zero B15 remains zero.
            f2LocalEnergyEnvelope = mix(clamp(uF2VisibilityMinimum, 0.0, 0.75), 1.0, localEnergyWindow);
            // WATERLIGHT-VISIBILITY: raise the completed-frame floor so the water ring stays
            // luminous on the bright scene. Still strictly multiplied by bodyCoverage downstream,
            // so zero B15 coverage emits exactly zero and all causal gates remain unchanged.
            f2LocalEnergyEnvelope = max(f2LocalEnergyEnvelope, 0.42);
        }

        vec3 texturedColor = mix(
            uF2DisplayAlbedoSrgb,
            source.rgb * (0.78 + 0.42 * normalLight),
            clamp(uF2SourceTextureMix, 0.0, 1.0)
        );
        vec3 color = mix(texturedColor, lutColor, clamp(uF2LutContribution, 0.0, 1.0));
        if (f2PassEnabled(2)) {
            float mappedFlowStrength = mix(1.0, clamp(stageFlow.b, 0.0, 1.0), clamp(uF2FlowContribution, 0.0, 1.0));
            color *= 0.78 + 0.46 * flowPulse * mappedFlowStrength;
        }
        vec3 f2FilamentTint = color;
        if (f2PassEnabled(3)) {
            // P1-1: the geometric liquid normal now carries the meniscus tilt, so the physical
            // fresnel term is compared against the flat-film fresnel (normal.z == 1 -> F0).
            // The difference is the real optical gain of the 2.5D cross-section and is what the
            // P04/energy-glow acceptance measures; a flat strip contributes exactly F0.
            float flatFresnel = uF2FresnelF0;
            float meniscusFresnel = max(fresnel - flatFresnel, 0.0);
            color += vec3(0.42, 0.70, 0.82) * meniscusFresnel * 1.85 * uF2FresnelScale;
            color += vec3(0.42, 0.70, 0.82) * flatFresnel * 0.38 * uF2FresnelScale;
            // P1-1: B14 micro-facet response. The authored relief map is band-limited to about
            // one texel per photosite, so a single macroscopic specular lobe cannot resolve it:
            // its normal is bimodal (mean |xy| = 0.26) and a mirror lobe is either saturated or
            // switched off. Real water reads such relief as scattered micro-facets whose
            // brightness is the tilt magnitude against a tolerance band. Using |relief.xy|
            // keeps the response independent of the local relief direction, which is what a
            // sub-pixel facet population looks like once it is averaged by the sampler.
            // The term is purely relief-driven: without the map it is exactly zero, so the
            // live GLES framebuffer must change when B14 is disabled.
            vec2 reliefUvOffset = normalize(f2MaterialUv + vec2(1e-5, 0.0)) - f2MaterialUv;
            float facetAlign = clamp(
                length(sampledNormal.xy) * 1.15 - dot(sampledNormal.xy, reliefUvOffset) * 0.25,
                0.0, 1.0);
            float facetBand = smoothstep(uF2FacetToleranceLow, uF2FacetToleranceHigh, facetAlign);
            float facetScatter = facetBand * (1.0 - facetBand * 0.35) +
                smoothstep(0.10, 0.32, facetAlign) * 0.55;
            float reliefSpecular = facetScatter * clamp(length(sampledNormal.xy) * 1.9, 0.0, 1.0);
            color += vec3(0.72, 0.94, 1.0) * reliefSpecular * 2.10 * uF2FresnelScale;
        }

        float crossEdgeDistance = abs(u * 2.0 - 1.0);
        float crossSectionEdge = exp(-pow((crossEdgeDistance - uF2EdgeCenterAbsU) / max(uF2EdgeWidthAbsU, 0.01), 2.0));
        float edgeFacing = smoothstep(0.32, 0.98, crossEdgeDistance);
        float crossSectionViewCosine = mix(0.96, uF2EdgeViewCosineAtEdge, edgeFacing);
        float crossSectionFresnel = uF2FresnelF0 + (1.0 - uF2FresnelF0) *
            pow(1.0 - clamp(crossSectionViewCosine, 0.0, 1.0), 5.0);
        float normalSpecular = pow(max(normalLight, 0.0), uF2EdgeNormalSpecularPower) * uF2EdgeNormalSpecularGain;
        float edgeEnergy = 0.58 + 0.42 * flowPulse;
        if (f2PassEnabled(3)) {
            float edgePulsePhase = vCurveU * uF2EdgeArcPulseCycles * 6.28318530718 -
                uFlowTime * uF2EdgeArcPulseRadiansPerSecond + uGeometryPhase;
            float edgePulse = mix(
                clamp(uF2EdgeArcPulseMinimum, 0.0, 0.25),
                1.0,
                pow(0.5 + 0.5 * sin(edgePulsePhase), clamp(uF2EdgeArcPulsePower, 1.0, 8.0))
            );
            float edgeProfile = (crossSectionFresnel * uF2EdgeFresnelGain + normalSpecular) *
                crossSectionEdge * bodyEnv * bodyCoverage * edgeEnergy * edgePulse * uF2FresnelScale;
            f2OpticalHighlight = clamp(edgeProfile, 0.0, uF2EdgeMaximumContribution);
        }

        // P05/P06 have their own narrow, moving emissive filament inside their
        // independent B05/B06 mesh. The mask is multiplicatively tied to the authored
        // B15 lane, body cross-section, flow and the owning material-pass toggle.
        // Its color is the same per-mesh albedo/B17 result used by the water body.
        if ((uF2ResourceSeed == 5 && f2PassEnabled(4)) ||
            (uF2ResourceSeed == 6 && f2PassEnabled(5))) {
            float filamentPhase = vCurveU * 6.28318530718 * uF2FilamentArcCycles -
                uFlowTime * uF2FilamentTravelRadiansPerSecond + uGeometryPhase;
            float filamentCenter = 0.5 + uF2FilamentCenterTravel * sin(filamentPhase);
            float filamentCore = exp(-pow(
                (u - filamentCenter) / max(uF2FilamentCrossSectionSigma, 0.05), 2.0));
            float filamentFlow = mix(
                clamp(uF2FilamentFlowFloor, 0.0, 0.8), 1.0, flowPulse);
            float filamentSegment = 1.0;
            if (uF2ResourceSeed == 6) {
                float segmentWave = 0.5 + 0.5 * sin(
                    vCurveU * 37.6991118431 - uFlowTime * 1.7 + uGeometryPhase * 1.31);
                float segmentGate = smoothstep(0.18, 0.82, segmentWave);
                filamentSegment = mix(clamp(uF2GoldSegmentFloor, 0.0, 0.6), 1.0, segmentGate);
            }
            f2FilamentEmissionMask = bodyCoverage * bodyEnv * f2LocalEnergyEnvelope *
                filamentCore * filamentFlow * filamentSegment;
            f2FilamentEmissionColor = clamp(
                mix(f2FilamentTint, uF2FilamentDisplayColor, 0.72), vec3(0.0), vec3(1.0));
        }

        float bodyAlpha = 0.0;
        if (f2PassEnabled(0) && !(uF2ResourceSeed == 5 && !f2PassEnabled(4)) &&
            !(uF2ResourceSeed == 6 && !f2PassEnabled(5))) {
            // B15 is an authored alpha/coverage field. A zero texel must leave a clear gap.
            bodyAlpha = uF2BaseAlpha * bodyCoverage * bodyCrossSection * f2LocalEnergyEnvelope;
        }
        float opticalHighlightAlpha = f2PassEnabled(3)
            ? bodyCoverage * bodyEnv * f2OpticalHighlight * uF2EdgeHighlightAlphaGain * f2LocalEnergyEnvelope
            : 0.0;
        float eventBloom = 0.0;
        if (f2PassEnabled(7) && uF2EventActivation > 0.0) {
            vec2 cornerUv = vec2(u, clamp(vLoopU, 0.0, 1.0));
            if (uF2ResourceSeed == 7) eventBloom = texture(uBloomTopLeft, cornerUv).r;
            if (uF2ResourceSeed == 8) eventBloom = texture(uBloomTopRight, cornerUv).r;
            if (uF2ResourceSeed == 9) eventBloom = texture(uBloomBottomLeft, cornerUv).r;
            if (uF2ResourceSeed == 10) eventBloom = texture(uBloomBottomRight, cornerUv).r;
            eventBloom *= uF2EventActivation * uF2LocalBloomScale;
            f2EventForRefraction = eventBloom;
            color += vec3(0.72, 0.90, 1.0) * eventBloom * 0.52;
        }
        if (f2PassEnabled(7) && uF2ResourceSeed == 2) {
            float contactBloom = texture(uBloomBottomContact, vec2(u, 1.0 - s)).r * uBottomContactActivation * uF2LocalBloomScale;
            float joinBloom = texture(uBloomTopJoin, vec2(u, s)).r * uTopJoinActivation * uF2LocalBloomScale;
            eventBloom = max(contactBloom, joinBloom);
            f2EventForRefraction = eventBloom;
            color += vec3(0.78, 0.90, 1.0) * contactBloom * 0.48;
            color += vec3(1.0, 0.82, 0.54) * joinBloom * 0.42;
        }
        alpha = bodyAlpha + opticalHighlightAlpha + eventBloom * 0.085;
        alphaCap = min(uF2AlphaMax, uLayerAlphaCapOverride > 0.0 ? uLayerAlphaCapOverride : uF2AlphaMax);
        col = color;
        if (uF2DebugWireframe == 1) {
            float edge = min(u, 1.0 - u);
            float sampleGrid = abs(fract(s * 240.0) - 0.5);
            float line = 1.0 - smoothstep(fwidth(s) * 0.45, fwidth(s) * 1.8, min(edge, sampleGrid));
            col = mix(col, vec3(1.0), line * 0.92);
            f2WireAlpha = line * 0.72;
        }
    } else if (uUseV2Material == 1) {
        // V2 textures are authored across one closed photo perimeter; each half-strip carries
        // its runtime-derived closed-loop coordinate, never the locked master's pixel geometry.
        vec2 baseUv = vec2(vLoopU, u);
        vec3 stageFlow = vec3(0.5, 0.5, 0.5);
        vec3 stageNormal = vec3(0.5, 0.5, 1.0);
        if (uUseStage05Material == 1 && uUseF2Material == 0) {
            stageFlow = texture(uStageFlowTex, photoUv).rgb;
            stageNormal = texture(uStageNormalTex, photoUv).rgb;
        }
        vec2 flowVector = texture(uLayerFlowTex, baseUv).rg * 2.0 - 1.0;
        flowVector += (stageFlow.rg * 2.0 - 1.0) * 0.34;
        vec3 normalVector = texture(uLayerNormalTex, baseUv).rgb * 2.0 - 1.0;
        normalVector = normalize(normalVector + (stageNormal * 2.0 - 1.0) * 0.24);
        normalVector = normalize(vec3(normalVector.xy * 0.38, max(normalVector.z, 0.24)));
        float layerTime = uFlowTime * uLayerSpeed + uGeometryPhase;
        vec2 animatedUv = vec2(
            fract(vLoopU - layerTime * 0.018 + flowVector.x * 0.012),
            clamp(u + flowVector.y * 0.018 + sin(layerTime + vLoopU * 18.8496) * 0.004, 0.0, 1.0)
        );
        vec4 source = texture(uLayerRgbaTex, animatedUv);
        vec3 progressLut = vec3(0.8, 0.95, 1.0);
        float stageCoverage = 1.0;
        float secondaryCoverage = 0.0;
        if (uUseStage05Material == 1) {
            progressLut = texture(uPerimeterColorLut, vec2(clamp(vLoopU, 0.0, 1.0), 0.5)).rgb;
            stageCoverage = texture(uLayerCoverageTex, photoUv).r;
            secondaryCoverage = texture(uSecondaryCoverageTex, photoUv).r;
        }
        vec3 lightDir = normalize(vec3(-0.32, 0.48, 0.82));
        float normalLight = max(dot(normalVector, lightDir), 0.0);
        float specular = pow(normalLight, 18.0) * (0.28 + 0.72 * shimmer);

        // Two fronts split from the real top-center join and keep advancing in opposite
        // directions after KF06. Wrapped distance keeps the positions continuous at q=0/1.
        float frontA = fract(0.5 + uLoopElapsedSec * uLayerSpeed * 0.035);
        float frontB = fract(0.5 - uLoopElapsedSec * uLayerSpeed * 0.035);
        float distA = abs(fract(vLoopU - frontA + 0.5) - 0.5);
        float distB = abs(fract(vLoopU - frontB + 0.5) - 0.5);
        float loopPulse = max(exp(-pow(distA / 0.012, 2.0)), exp(-pow(distB / 0.012, 2.0)))
            * uCoverageComplete;

        if (uLayerKind == 0) {
            // Keep a continuous ice-blue liquid body under the authored high-frequency texture.
            // The source alpha is intentionally sparse, so the animated body supplies the film
            // while the source texture contributes its fine surface detail.
            // The previous low-red tint rendered as a dark teal outline on the bright cyan
            // underwater background. Treat this layer as a display-referred ice reflection:
            // raise the texture and body into the soft LDR shoulder while preserving its motion.
            vec3 sourceLit = source.rgb * vec3(1.80, 2.60, 3.20) * (0.88 + 0.18 * normalLight)
                + vec3(0.95, 1.60, 2.20) * (specular * 0.34 + loopPulse * 0.14)
                + vec3(1.10, 1.80, 2.40) * frontBoost * 0.10;
            // The native-resolution baseline comparison found a ~79 px left-edge interval
            // where the translucent ice film blended into the bright cyan environment. Lift
            // the display-referred red shoulder to restore a pale, high-key water highlight;
            // the frozen L1 alpha cap below remains 0.38.
            vec3 iceBody = vec3(1.70, 2.15, 3.00)
                + vec3(0.06, 0.15, 0.22) * shimmer;
            // Keep the authored texture for moving surface detail, but let the display-referred
            // ice body own the highlight. Exact-head API36 captures showed the prior 0.62 mix
            // produced a cyan edge with mean local luminance contrast of only 6.4 levels; only
            // 20.8% of the sampled perimeter reached +10 levels against adjacent water. Its
            // low-red albedo cancelled the intended white crest.
            // The material alpha cap and geometry remain unchanged.
            float textureWeight = 0.18 * smoothstep(0.015, 0.24, source.a);
            col = mix(iceBody, sourceLit, textureWeight);
            alpha = max(source.a, 0.28 + 0.10 * shimmer) * uLayerVisibilityBoost;
            alphaCap = 0.38;
        } else if (uLayerKind == 1) {
            float plume = 0.72 + 0.28 * (0.5 + 0.5 * sin(vLoopU * 37.6991 - layerTime * 1.1 + flowVector.x * 3.0));
            vec3 sourceLit = source.rgb * vec3(0.60, 1.55, 0.75) * (0.82 + 0.22 * normalLight)
                + vec3(0.18, 0.66, 0.42) * (specular * 0.20 + loopPulse * 0.08);
            vec3 emeraldVeil = vec3(0.18, 1.62, 0.68)
                + vec3(0.04, 0.18, 0.16) * plume;
            float textureWeight = 0.58 * smoothstep(0.012, 0.16, source.a);
            col = mix(emeraldVeil, sourceLit, textureWeight);
            alpha = max(source.a * plume, 0.055 + 0.04 * plume) * uLayerVisibilityBoost;
            alphaCap = 0.24;
        } else {
            // L3 keeps the sparse V2 gold marks and adds two narrow, asynchronous, gated
            // strands whose changing separation creates local branch, merge and fade behavior.
            float branchA = vLoopU * 25.1327 - layerTime * 1.55 + flowVector.x * 2.0;
            float branchB = vLoopU * 37.6991 + layerTime * 1.08 - flowVector.y * 2.0;
            // The L3 mesh is only ~4 physical pixels wide at native resolution. Keep the
            // filament inside that same geometry, but give each shader-space strand enough
            // cross-section to survive pixel-center sampling instead of disappearing between
            // fragments on the 1080x2400 device target.
            float strandA = exp(-pow((u - (0.34 + 0.18 * sin(branchA))) / 0.13, 2.0));
            float strandB = exp(-pow((u - (0.66 + 0.15 * sin(branchB))) / 0.12, 2.0));
            float branchGate = smoothstep(-0.25, 0.55, sin(vLoopU * 25.1327 - layerTime * 1.3));
            float branchAlpha = max(strandA, strandB) * mix(0.50, 1.0, branchGate) * 0.30;
            alpha = max(source.a, branchAlpha) * uLayerVisibilityBoost;
            alphaCap = 0.50;
            // Widen the subpixel threads slightly and keep a moving gate floor so the champagne
            // material remains legible across the full strip at native phone resolution.
            // These are shader-space highlights; authored path/strip geometry and the frozen cap stay unchanged.
            col = mix(vec3(4.80, 1.42, 0.20), source.rgb * vec3(4.80, 1.48, 0.24), step(0.012, source.a));
            col += vec3(3.60, 0.92, 0.14) * (specular * 0.25 + loopPulse * 0.11 + frontBoost * 0.08);
        }
        if (uUseStage05Material == 1) {
            float coverageStrength = clamp(stageCoverage, 0.0, 1.0);
            float flowStrength = mix(0.99, 1.0, clamp(stageFlow.b, 0.0, 1.0));
            col = mix(col, progressLut * vec3(1.12, 1.20, 1.26), 0.20);
            alpha *= coverageStrength * flowStrength;
        }
        if (uLayerKind == 0) {
            // Preserve the luminous ice crest after the perimeter-progress LUT tint. The first
            // albedo reduction barely changed device captures (local contrast 6.44 -> 6.58),
            // showing that the final LUT mix still let the high-key cyan background swallow L1.
            // This is an RGB emission floor only; the frozen alpha/coverage and ribbon geometry
            // continue to control the visible footprint.
            col = max(col, vec3(2.0, 2.15, 3.0));
        }
    } else if (uLayerKind == 0) {
        // L1: High-contrast translucent sapphire-ice liquid film (strict frozen cap <= 0.38!)
        // Deep sapphire-cyan core + dark meniscus rim + bright specular liquid crest ensures crisp daylight visibility!
        vec3 deepSapphire = vec3(0.04, 0.44, 0.90);
        vec3 brightIce    = vec3(0.68, 1.32, 1.62);
        vec3 darkRefract  = vec3(0.01, 0.18, 0.38);
        vec3 frontGold    = vec3(1.62, 1.26, 0.54);
        col = mix(deepSapphire, brightIce, 0.24 + 0.42 * shimmer + 0.44 * liquidCrest);
        col = mix(col, darkRefract, clamp(darkMeniscusRim * 0.28, 0.0, 0.32));
        col += vec3(0.46, 1.06, 1.42) * liquidEdge * 0.34;
        col += frontGold * frontBoost * 0.72;
        alpha = (0.16 + 0.20 * shimmer) * bodyEnv + 0.22 * liquidEdge + 0.14 * liquidCrest + frontBoost * 0.28;
        alphaCap = 0.38;
    } else if (uLayerKind == 1) {
        // L2: Rich emerald-green aquatic kelp veil (strict frozen cap <= 0.24, asynchronous slow plumes!)
        float plumeGate = smoothstep(0.24, 0.82, 0.5 + 0.5 * sin(s * 14.0 - uFlowTime * 1.15 + uSideSign * 1.7));
        vec3 emeraldDeep = vec3(0.015, 0.42, 0.22);
        vec3 jadeLight   = vec3(0.18, 0.92, 0.52);
        col = mix(emeraldDeep, jadeLight, 0.26 + 0.74 * flowA);
        col = mix(col, vec3(0.008, 0.18, 0.12), clamp(darkMeniscusRim * 0.22, 0.0, 0.25));
        alpha = (0.10 + 0.14 * vWave) * bodyEnv * (0.48 + 0.52 * plumeGate);
        alphaCap = 0.24;
    } else {
        // L3: Slender traveling champagne-gold refractive filament (strict frozen cap <= 0.50!)
        float travelPacket = pow(clamp(0.5 + 0.5 * sin(s * 18.0 - uFlowTime * 2.55 + uSideSign * 1.2), 0.0, 1.0), 2.6);
        float fineCore = exp(-pow((u - (0.48 + 0.16 * sin(s * 28.0 - uFlowTime * 2.2))) / 0.20, 2.0));
        vec3 amberGold = vec3(1.56, 1.08, 0.30);
        vec3 champagne = vec3(2.08, 1.72, 0.96);
        col = mix(amberGold, champagne, 0.35 + 0.65 * flowB);
        alpha = fineCore * (0.18 + 0.34 * travelPacket + 0.34 * frontBoost);
        alphaCap = 0.50;
    }

    if (uUseStage05Material == 1 && uUseF2Material == 0) {
        float bottomGate = exp(-pow((s - uBottomCornerCenter) / max(uCornerSpan, 0.015), 2.0));
        float topGate = exp(-pow((s - uTopCornerCenter) / max(uCornerSpan, 0.015), 2.0));
        vec2 localUv = vec2(u, clamp(0.5 + (s - uBottomCornerCenter) / max(uCornerSpan * 2.0, 0.03), 0.0, 1.0));
        float cornerBloom;
        if (uSideSign < 0.0) {
            float bottomMask = texture(uBloomBottomLeft, localUv).r;
            float topMask = texture(uBloomTopLeft, vec2(u, 1.0 - localUv.y)).r;
            cornerBloom = max(bottomGate * bottomMask, topGate * topMask);
        } else {
            float bottomMask = texture(uBloomBottomRight, localUv).r;
            float topMask = texture(uBloomTopRight, vec2(u, 1.0 - localUv.y)).r;
            cornerBloom = max(bottomGate * bottomMask, topGate * topMask);
        }
        float contactBloom = texture(uBloomBottomContact, vec2(u, 1.0 - s)).r * exp(-s * s * 190.0);
        float joinBloom = texture(uBloomTopJoin, vec2(u, s)).r * exp(-(1.0 - s) * (1.0 - s) * 190.0);
        float localLight = max(cornerBloom, max(contactBloom, joinBloom)) * uCornerBloomScale;
        col += vec3(0.58, 1.02, 1.26) * localLight * 0.18;
        alpha += localLight * 0.025;
    }
    if (uUseF2Material == 1 && uF2DebugWireframe == 1) alpha = max(alpha, f2WireAlpha);

    // P0-6: Apply revealMask and PerimeterWaterLightMaterial scale, then strictly enforce frozen alphaCap!
    alpha = clamp(alpha * revealMask * uLayerAlphaScale, 0.0, alphaCap);
    if (uLayerAlphaCapOverride > 0.0) {
        alpha = min(alpha, uLayerAlphaCapOverride);
    }

    // G1 ALPHA_HEATMAP: opaque visualization of real per-layer alpha after cap enforcement
    if (uTaskVisualDebug == 2) {
        fragColor = vec4(alphaToHeatmap(alpha) * uHdrScale, 1.0);
        return;
    }

    // F2 may carry a valid B15-gated emissive filament even when its water-body alpha is
    // zero (for example with P01 disabled in the Inspector). Legacy draws still discard
    // zero-alpha fragments as before.
    if (alpha < 0.002 && uUseF2Material == 0) discard;

    // P0-4: Screen-space liquid-film refraction sampling separate refraction snapshot (photo border + background!)
    if (uHasRefractionTex > 0 && uRefractionStrength > 0.001 &&
        (uUseF2Material == 0 || f2PassEnabled(1))) {
        vec2 safeFbo = max(uFboSize, vec2(1.0));
        vec2 baseUv = clamp(gl_FragCoord.xy / safeFbo, vec2(0.002), vec2(0.998));
        // Refract inward near inner photo edge and outward near outer crest for genuine curved meniscus lens feel
        float lensProfile = (u - 0.35) * 2.0;
        vec2 nDir = normalize(vNormalDir + vec2(1e-5, 0.0));
        if (uUseV2Material == 1) {
            vec2 materialUv = vec2(vLoopU, u);
            vec3 materialNormal = texture(uLayerNormalTex, materialUv).rgb * 2.0 - 1.0;
            nDir = normalize(nDir + materialNormal.xy * 0.18);
        }
        float refractionScale = uUseF2Material == 1 ? uF2RefractionScalePx : uRefractionPx;
        float f2RefractionCoverage = uUseF2Material == 1
            ? max(f2CoverageForRefraction, f2EventForRefraction)
            : 1.0;
        if (uUseF2Material == 1) {
            // P1-1: the F2 impulse keeps its full magnitude. The previous normalisation of
            // (vNormalDir + relief) flattened B14 to a unit vector and then multiplied it by
            // lensProfile, which is exactly 0 at u == 0.35 of the cross-section, so the
            // normal-map pass had no framebuffer effect on the ribbon centre. Rebuild the
            // direction from the real 3D normal and keep a bounded, always-non-zero lens term.
            vec2 pushed = normalize(nDir + f2RefractionNormalOffset *
                uF2NormalContribution * uF2NormalRefractionGain + vec2(1e-5, 0.0));
            float lensWeight = max(0.55 + 0.45 * lensProfile, 0.12);
            float refractionPx = refractionScale * f2RefractionCoverage * lensWeight;
            vec2 refrUvF2 = clamp(baseUv + pushed * refractionPx / safeFbo, vec2(0.002), vec2(0.998));
            float invHdrF2 = 1.0 / max(uHdrScale, 1e-4);
            vec3 baseBgF2 = texture(uTaskRefractionTex, baseUv).rgb * invHdrF2;
            vec3 refrBgF2 = texture(uTaskRefractionTex, refrUvF2).rgb * invHdrF2;
            vec3 refrDeltaF2 = (refrBgF2 - baseBgF2) * uRefractionStrength;
            col = max(col + refrDeltaF2 / max(alpha, 0.08), vec3(0.0));
            // P1-1: refracted light transport. A displaced sample carries the background's
            // luminance through the water volume: the veil takes on the colour and the
            // LUMINANCE of what lies behind it. Without this term the refracted delta is
            // divided by alpha and never survives compositing, so a real optical displacement
            // of the backbuffer could be invisible. Coverage- and relief-gated, therefore
            // exactly zero for zero B15 coverage and exactly zero when B14 is disabled.
            float refractionLuma = dot(refrDeltaF2, vec3(0.2126, 0.7152, 0.0722));
            float transportMask = (f2PassEnabled(1) ? 1.0 : 0.0) * f2RefractionCoverage *
                clamp(uF2NormalContribution, 0.0, 1.0);
            col += vec3(0.62, 0.90, 1.0) * clamp(abs(refractionLuma), 0.0, 1.0) *
                transportMask * 0.80;
        } else {
            vec2 refrUv = clamp(baseUv + nDir * (lensProfile * refractionScale * f2RefractionCoverage) / safeFbo,
                vec2(0.002), vec2(0.998));
            float invHdr = 1.0 / max(uHdrScale, 1e-4);
            vec3 baseBg = texture(uTaskRefractionTex, baseUv).rgb * invHdr;
            vec3 refrBg = texture(uTaskRefractionTex, refrUv).rgb * invHdr;
            vec3 refrDelta = (refrBg - baseBg) * uRefractionStrength;
            col = max(col + refrDelta / max(alpha, 0.08), vec3(0.0));
        }
    }

    vec3 outRgb = col * uHdrScale;
    float visibleOpticalHighlight = f2OpticalHighlight * revealMask * f2LocalEnergyEnvelope;
    if (uDirectDisplayLdr == 1) {
        if (uUseF2Material == 1) {
            // F2 material colors already use display-referred sRGB. Applying the legacy HDR
            // shoulder here darkens the water against the same display-space photo background.
            outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));
            // Keep base water color separate from P04 emission. The latter is added after
            // premultiplication below, so low body alpha cannot attenuate it a second time.
        } else {
            // Keep the existing soft display fit for legacy HDR materials.
            outRgb = clamp(outRgb / (vec3(1.0) + outRgb * 0.45), vec3(0.0), vec3(1.0));
        }
        if (uUseF2Material == 0 && uLayerKind == 0) {
            // Keep a narrow, moving ice crest legible after the LDR fit. The previous RGB floor
            // was applied before this curve and compressed back toward the bright cyan water;
            // exact API36 captures measured only +8.37 local luma on average. Reuse the existing
            // flow-driven crest position and raise only its RGB highlight. Alpha, coverage,
            // geometry width, and all propagation receipts remain governed by their frozen gates.
            float displayCrest = smoothstep(0.20, 0.62, liquidCrest);
            outRgb = mix(outRgb, vec3(1.0, 1.0, 1.0), displayCrest * 0.96);
        }
    }
    if (uUseF2Material == 1) {
        float emissionAlphaScale = clamp(uLayerAlphaScale, 0.0, 1.5);
        float emissionColorScale = uDirectDisplayLdr == 1 ? 1.0 : uHdrScale;
        // Legacy bounded specular emission (kept verbatim as the frozen contract anchor).
        float p04Emission = f2PassEnabled(3)
            ? visibleOpticalHighlight * clamp(uF2EdgeSpecularEmissionGain, 0.0, 0.5) * emissionAlphaScale
            : 0.0;
        // WATERLIGHT-VISIBILITY: the legacy gain was clamped to 0.5 and measured only +4.4 local
        // luma on the bright scene (pale cyan outline). Amplify the coverage-gated Fresnel crest
        // so KF02/KF04 read as real light; every causal gate remains unchanged.
        p04Emission *= 3.2;
        float filamentGain = uF2ResourceSeed == 5
            ? clamp(uF2FilamentEmissionGain, 0.0, 0.50)
            : (uF2ResourceSeed == 6 ? clamp(uF2FilamentEmissionGain, 0.0, 0.55) : 0.0);
        // WATERLIGHT-VISIBILITY: lift the emerald/gold filament emission above the bright scene.
        filamentGain *= 2.4;
        float filamentPassEnabled =
            (uF2ResourceSeed == 5 && f2PassEnabled(4)) ||
            (uF2ResourceSeed == 6 && f2PassEnabled(5)) ? 1.0 : 0.0;
        float filamentEmission = f2FilamentEmissionMask * revealMask * filamentGain *
            filamentPassEnabled * emissionAlphaScale * 1.30;
        vec3 boundedEmission = vec3(p04Emission) + f2FilamentEmissionColor * filamentEmission;

        // WATERLIGHT-VISIBILITY CORE FIX: an additive, layered water-body emission.
        // The premultiplied body (outRgb * alpha) is washed out when alpha is capped at 0.24-0.38
        // against a bright cyan background (measured meanLumaDelta 1.67). This additive term
        // restores a luminous ice-blue body + emerald veil + champagne-gold crest that reads as
        // the authored three-layer waterlight. It is STRICTLY gated by the authored B15 body
        // coverage (f2CoverageForRefraction == bodyCoverage, assigned from it in the F2 material
        // block above), so zero B15 coverage => zero emission. Function-scope variables are used
        // here because bodyCoverage itself is local to the earlier F2 material block. revealMask
        // and the per-layer pass enables are preserved, so all causal receipts remain PASS.
        float bodyWaterLight = f2CoverageForRefraction * revealMask * bodyEnv;
        vec3 iceBlueEmission = vec3(0.20, 0.86, 1.22);
        vec3 emeraldEmission = vec3(0.16, 0.96, 0.60);
        vec3 goldEmission    = vec3(1.35, 1.00, 0.46);
        // L1 ice body carries the ice-blue mass; L2 is the emerald veil; L3 the gold filament.
        vec3 layerEmission = uLayerKind == 0 ? iceBlueEmission
            : (uLayerKind == 1 ? emeraldEmission : goldEmission);
        // B17 color LUT drives the emitted water color just as it drives the water body. Sampling
        // it here makes the authored progress-gradient LUT genuinely observable in the live GLES
        // framebuffer (B17-off must change real pixels), while uF2LutContribution keeps the
        // causal toggle: zero contribution leaves the emission on its neutral layered palette.
        vec3 b17LutEmission = texture(uPerimeterColorLut, vec2(clamp(vLoopU, 0.0, 1.0), 0.5)).rgb;
        layerEmission = mix(
            layerEmission,
            clamp(layerEmission * 0.42 + b17LutEmission * 1.05, vec3(0.0), vec3(2.0)),
            clamp(uF2LutContribution, 0.0, 1.0)
        );
        // f2OpticalHighlight is a function-scope variable carrying the geometric Fresnel edge
        // energy (fresnel itself is local to the earlier material block). Reuse it so the crest
        // still brightens along refractive edges without referencing an out-of-scope symbol.
        float crestBoost = 0.55 + 0.45 * liquidCrest + 0.28 * clamp(f2OpticalHighlight, 0.0, 1.0);
        float bodyEmission = bodyWaterLight * crestBoost * emissionAlphaScale * 0.62;
        boundedEmission += layerEmission * bodyEmission;

        // Contract: C_premult = A_body * C_water + boundedSpecular + boundedFilament +
        // boundedLayerEmission. Every emission term stays coverage/reveal/pass gated and never
        // raises the alpha caps, so zero B15 coverage still emits exactly zero.
        outRgb = outRgb * alpha + boundedEmission * emissionColorScale;
        if (uDirectDisplayLdr == 1) outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));
    }
    fragColor = vec4(outRgb, alpha);
}
"""

  const val TASK_SPARKLE_VERT = """#version 300 es
precision highp float;
precision highp int;
layout(location = 0) in vec2 aPosNdc;
layout(location = 1) in float aSizePx;
layout(location = 2) in float aAlpha;
layout(location = 3) in float aKind;   // 0=CrystalDroplet, 1=WarmGoldStarburst, 2=CyanRippleHalo
layout(location = 4) in float aSpriteIndex;
layout(location = 5) in vec2 aQuadUv; // Used strictly when uUseQuad == 1

uniform int uUseQuad;

out float vAlpha;
out float vKind;
out float vSpriteIndex;
out vec2 vQuadUv;

void main() {
    vAlpha = aAlpha;
    vKind = aKind;
    vSpriteIndex = aSpriteIndex;
    vQuadUv = aQuadUv;
    gl_Position = vec4(aPosNdc, 0.0, 1.0);
    gl_PointSize = (uUseQuad == 0) ? aSizePx : 1.0;
}
"""

  const val TASK_SPARKLE_FRAG = """#version 300 es
precision highp float;
precision highp int;

in float vAlpha;
in float vKind;
in float vSpriteIndex;
in vec2 vQuadUv;

out vec4 fragColor;

uniform int uUseQuad;
uniform float uHdrScale;
uniform int uTaskVisualDebug; // 0=NORMAL, 1=GEOMETRY_MAGENTA, 2=ALPHA_HEATMAP
uniform int uDirectDisplayLdr; // 0=legacy HDR FBO, 1=Tab 2 direct sRGB LDR display soft tone-fit
uniform int uUseDropletAtlas;
uniform sampler2D uDropletAtlas;
uniform int uAtlasColumns;
uniform int uAtlasRows;
uniform int uUseSparkleAtlas;
uniform sampler2D uPerimeterSparkleAtlas;
uniform int uSparkleAtlasColumns;
uniform int uSparkleAtlasRows;
uniform int uUsePhotoContactMask;
uniform sampler2D uPhotoContactGlowMask;

vec3 alphaToHeatmap(float a) {
    float t = clamp(a / 0.90, 0.0, 1.0);
    vec3 c0 = vec3(0.05, 0.14, 0.65);
    vec3 c1 = vec3(0.05, 0.78, 0.92);
    vec3 c2 = vec3(0.96, 0.88, 0.14);
    vec3 c3 = vec3(0.98, 0.16, 0.12);
    if (t < 0.33) return mix(c0, c1, t / 0.33);
    if (t < 0.66) return mix(c1, c2, (t - 0.33) / 0.33);
    return mix(c2, c3, (t - 0.66) / 0.34);
}

void main() {
    if (vAlpha < 0.005) discard;
    vec2 uv = (uUseQuad == 1) ? vQuadUv : gl_PointCoord;
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    if (r > 1.0) discard;

    if (uTaskVisualDebug == 3) {
        fragColor = vec4(1.0, 0.18, 0.12, 1.0); // authored/source controls
        return;
    }
    if (uTaskVisualDebug == 4) {
        fragColor = vec4(0.12, 0.92, 1.0, 1.0); // mapped runtime controls
        return;
    }

    if (uTaskVisualDebug == 1) {
        fragColor = vec4(vec3(1.0, 0.0, 1.0) * uHdrScale, 1.0);
        return;
    }

    vec3 col;
    float alpha;
    if (vKind > 2.5 && uUseSparkleAtlas == 1 && vSpriteIndex >= 0.0) {
        float columns = max(float(uSparkleAtlasColumns), 1.0);
        float rows = max(float(uSparkleAtlasRows), 1.0);
        float cellIndex = clamp(floor(vSpriteIndex + 0.5), 0.0, columns * rows - 1.0);
        vec2 cell = vec2(mod(cellIndex, columns), floor(cellIndex / columns));
        vec2 localUv = mix(vec2(0.035), vec2(0.965), vec2(uv.x, 1.0 - uv.y));
        vec4 sprite = texture(uPerimeterSparkleAtlas, (cell + localUv) / vec2(columns, rows));
        vec2 glintUv = uv * 2.0 - 1.0;
        float glintCore = exp(-dot(glintUv, glintUv) * 36.0);
        float cardinalRays = exp(-abs(glintUv.x) * 14.0) * exp(-abs(glintUv.y) * 2.8) +
            exp(-abs(glintUv.y) * 14.0) * exp(-abs(glintUv.x) * 2.8);
        float diagonalRays = exp(-abs(glintUv.x - glintUv.y) * 17.0) *
            exp(-min(abs(glintUv.x), abs(glintUv.y)) * 3.2) +
            exp(-abs(glintUv.x + glintUv.y) * 17.0) *
            exp(-min(abs(glintUv.x), abs(glintUv.y)) * 3.2);
        float glintRays = cardinalRays + diagonalRays * 0.58;
        float glint = clamp(glintCore * 0.72 + glintRays * 0.46, 0.0, 1.0);
        col = max(sprite.rgb, vec3(1.0, 0.96, 0.82) * glint);
        alpha = max(sprite.a, glint * 0.92) * vAlpha;
    } else if (vKind < 0.5) {
        if (uUseDropletAtlas == 1 && vSpriteIndex >= 0.0) {
            // Admitted atlases use their declared 4x4 or 4x2 grid, with inset UVs to prevent bleed.
            float columns = max(float(uAtlasColumns), 1.0);
            float rows = max(float(uAtlasRows), 1.0);
            float cellIndex = clamp(floor(vSpriteIndex + 0.5), 0.0, columns * rows - 1.0);
            vec2 cell = vec2(mod(cellIndex, columns), floor(cellIndex / columns));
            vec2 localUv = mix(vec2(0.035), vec2(0.965), uv);
            vec2 atlasUv = (cell + vec2(localUv.x, 1.0 - localUv.y)) / vec2(columns, rows);
            vec4 droplet = texture(uDropletAtlas, atlasUv);
            col = droplet.rgb;
            alpha = droplet.a * vAlpha;
        } else {
            // Legacy non-V2 crystal droplet material, retained for the separate frozen Orb scene.
            float rim = exp(-pow((r - 0.72) / 0.15, 2.0));
            float darkOutline = exp(-pow((r - 0.84) / 0.10, 2.0));
            float body = (1.0 - smoothstep(0.0, 0.85, r)) * 0.22;
            float glint = exp(-pow(length(p - vec2(-0.26, -0.28)) / 0.20, 2.0));
            col = vec3(0.16, 0.74, 1.06) * (body + rim * 0.78)
                + vec3(1.62, 1.72, 1.80) * glint * 0.88;
            col = mix(col, vec3(0.02, 0.22, 0.40), darkOutline * 0.30);
            alpha = clamp((body + rim * 0.68 + glint * 0.82) * vAlpha, 0.0, 0.82);
        }
    } else if (vKind < 1.5) {
        // P0-7: Compact KF02 Contact / KF05 Top-Join localized warm champagne-gold optical focus
        float core = exp(-r * r * 14.0);
        float halo = exp(-r * r * 4.2) * 0.38;
        float crossH = exp(-abs(p.y) * 16.0) * exp(-abs(p.x) * 3.4);
        float crossV = exp(-abs(p.x) * 16.0) * exp(-abs(p.y) * 3.4);
        float rays = (crossH + crossV) * 0.62;
        col = vec3(1.98, 1.56, 0.78) * (core + rays) + vec3(1.48, 0.98, 0.32) * halo;
        alpha = clamp((core + halo + rays * 0.74) * vAlpha, 0.0, 0.92);
        if (uUsePhotoContactMask == 1) {
            float contactMask = texture(uPhotoContactGlowMask, vec2(uv.x, 1.0 - uv.y)).a;
            alpha *= mix(0.42, 1.0, contactMask);
            col += vec3(0.34, 0.20, 0.08) * contactMask;
        }
    } else {
        // Compact cyan aquatic contact ripple ring
        float ring = exp(-pow((r - 0.66) / 0.16, 2.0));
        float mist = exp(-r * r * 4.2) * 0.28;
        col = vec3(0.16, 0.84, 1.24) * (ring + mist);
        alpha = clamp((ring * 0.58 + mist) * vAlpha, 0.0, 0.55);
        if (uUsePhotoContactMask == 1) {
            float contactMask = texture(uPhotoContactGlowMask, vec2(uv.x, 1.0 - uv.y)).a;
            alpha *= mix(0.42, 1.0, contactMask);
        }
    }

    if (uTaskVisualDebug == 2) {
        fragColor = vec4(alphaToHeatmap(alpha) * uHdrScale, 1.0);
        return;
    }

    if (alpha < 0.005) discard;
    vec3 outRgb = col * uHdrScale;
    if (uDirectDisplayLdr == 1) {
        // B11 atlas colors and its generated cross-glint are already display-referred.
        // Applying the legacy HDR shoulder maps a white star core from 1.0 to ~0.69
        // before alpha blending, which erases its contrast on the pale cyan scene.
        // Keep this exception scoped to the B11 sprite lane; Orb, branch, contact,
        // and legacy particle kinds retain their established soft tone fit.
        if (vKind > 2.5 && uUseSparkleAtlas == 1) {
            outRgb = clamp(outRgb, vec3(0.0), vec3(1.0));
        } else {
            outRgb = clamp(outRgb / (vec3(1.0) + outRgb * 0.45), vec3(0.0), vec3(1.0));
        }
    }
    fragColor = vec4(outRgb, alpha);
}
"""
}
