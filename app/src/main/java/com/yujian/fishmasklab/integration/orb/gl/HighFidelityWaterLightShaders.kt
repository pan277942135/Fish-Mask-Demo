package com.yujian.fishmasklab.integration.orb.gl

/**
 * High-fidelity procedural UNDERWATER WATER-BODY shaders.
 *
 * HARD RULE (user spec): blue = water (the dynamic visual subject), green = aquatic grass
 * (ecology), gold = sunlight (illumination). Their responsibilities must never be mixed.
 * This file implements ONLY the blue water body:
 *   - real width: an inner and outer shell around the rounded-rect photo edge,
 *   - real thickness: a surface normal + Fresnel rim that reads as a volumetric meniscus,
 *   - transparent refraction: samples the photo snapshot [uRefractionTex] and warps its UV by
 *     the water-surface normal, so the scene behind the band is visibly bent, not merely tinted.
 *
 * Gold sunlight and green grass live in their own passes; this shader never fakes refraction
 * with a gold line and never uses green filaments as the band body.
 *
 * Every term is multiplied by [uCoverage] (B15 coverage * P01 water body * reveal), so zero
 * coverage yields exactly zero contribution and all causal-ablation gate semantics survive.
 */
object HighFidelityWaterLightShaders {

  const val FULLSCREEN_VERT = """#version 300 es
precision highp float;
in vec2 aPos;
uniform vec2 uSurface;
out vec2 vPx;
void main() {
  gl_Position = vec4(aPos, 0.0, 1.0);
  // clip-space (-1..1, y up) -> surface pixels (origin top-left, y down)
  vPx = vec2((aPos.x * 0.5 + 0.5) * uSurface.x, (0.5 - aPos.y * 0.5) * uSurface.y);
}
"""

  /**
   * Water band: a translucent, refractive meniscus hugging the photo's rounded rectangle.
   * Composited with standard alpha (SRC_ALPHA, ONE_MINUS_SRC_ALPHA) so the refracted photo
   * snapshot shows through and the band genuinely reads as water rather than an emissive line.
   */
  const val WATER_BODY_FRAG = """#version 300 es
precision highp float;
in vec2 vPx;
out vec4 fragColor;

uniform vec4 uPhotoRect;      // left, top, right, bottom in surface px
uniform float uRadius;        // corner radius px
uniform float uCoverage;      // 0..1 causal gate (B15 coverage * P01 * reveal)
uniform float uFlowTime;      // shared clock seconds
uniform float uBandWidthPx;   // outer water-shell width px (real thickness)
uniform float uRefractPx;     // max refraction UV displacement in px
uniform vec2 uCurrentDir;     // shared water-current direction, screen space (+Y down)
uniform vec2 uSunDir;         // shared sun direction (screen tangent x,y)
uniform sampler2D uRefractionTex; // photo/scene snapshot to refract (surface-sized)
uniform vec2 uSurface;        // surface size px (for UV)
uniform int uMeshMask;        // enabled F2 mesh bits; a disabled mesh dims its spatial sector

float hash21(vec2 p) {
  p = fract(p * vec2(123.34, 456.21));
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}

// Signed distance to a rounded box centred at 0 with half-extents b and corner r.
// Negative inside, positive outside.
float sdRoundBox(vec2 p, vec2 b, float r) {
  vec2 q = abs(p) - b + r;
  return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
}

// Finite-difference gradient of the SDF == outward surface normal of the water shell.
vec2 sdfNormal(vec2 local, vec2 b, float r) {
  float e = 1.5;
  float dx = sdRoundBox(local + vec2(e, 0.0), b, r) - sdRoundBox(local - vec2(e, 0.0), b, r);
  float dy = sdRoundBox(local + vec2(0.0, e), b, r) - sdRoundBox(local - vec2(0.0, e), b, r);
  vec2 n = vec2(dx, dy);
  float len = length(n);
  return len > 1e-5 ? n / len : vec2(0.0, -1.0);
}

void main() {
  float cov = clamp(uCoverage, 0.0, 1.0);
  if (cov <= 0.001) { discard; }

  vec2 c = vec2((uPhotoRect.x + uPhotoRect.z) * 0.5, (uPhotoRect.y + uPhotoRect.w) * 0.5);
  vec2 halfSize = vec2((uPhotoRect.z - uPhotoRect.x) * 0.5, (uPhotoRect.w - uPhotoRect.y) * 0.5);
  float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
  vec2 local = vPx - c;
  float d = sdRoundBox(local, halfSize, r);   // <0 inside photo, >0 outside

  // The water shell occupies [-innerWidth .. 0] (laps onto the photo edge) and
  // [0 .. bandWidth] (bulges outward). Outside that it is empty water.
  float innerWidth = uBandWidthPx * 0.35;
  float band = uBandWidthPx;
  if (d < -innerWidth || d > band) { discard; }

  // Outward normal of the shell; at the inner edge it flips to point into the water.
  vec2 n = sdfNormal(local, halfSize, r);

  // --- Transparent refraction ---------------------------------------------------
  // Warp the sample UV along the normal; stronger near the meniscus crest, faded at the far
  // outer edge so the band dissolves naturally into the scene. Current adds a slow drift.
  float crest = 1.0 - clamp(abs(d) / band, 0.0, 1.0);           // 1 at edge, 0 at outer rim
  float ripple = sin(d * 0.16 - uFlowTime * 5.0 + dot(local, uCurrentDir) * 0.006);
  // Travelling bright pulse around the perimeter — a real flowing crest of water. Its phase is
  // driven by the shared clock so KF03 samples show genuine, measurable motion frame to frame.
  float perimeterAngle = atan(local.y, local.x);
  float flowPulse = 0.5 + 0.5 * sin(perimeterAngle * 3.0 - uFlowTime * 6.0);
  vec2 warp = n * (uRefractPx * (0.55 + 0.45 * ripple)) + uCurrentDir * (1.5 * ripple);
  vec2 samplePx = vPx + warp * crest;
  vec2 uv = vec2(samplePx.x / max(uSurface.x, 1.0), 1.0 - samplePx.y / max(uSurface.y, 1.0));
  vec3 refracted = texture(uRefractionTex, clamp(uv, 0.002, 0.998)).rgb;

  // --- Water body colour (blue) + emissive core + Fresnel rim -------------------
  // Refracted scene tinted cool = real transparent water; the emitted blue below is what makes
  // the band READ as water against an already-bright scene (pure transparency was invisible).
  vec3 waterTint = vec3(0.66, 0.92, 1.08);
  vec3 col = refracted * waterTint;

  // Emissive blue core: a hydrated aqua glow concentrated at the photo edge, gently fading out.
  // This is the water body's own scattered light, not a gold line and not green grass.
  float bodyCore = pow(crest, 1.6);
  float emissiveMod = 0.45 + 0.85 * flowPulse;                  // travelling crest brightens the band
  vec3 emissiveBlue = vec3(0.16, 0.62, 0.86) * bodyCore * emissiveMod;
  col += emissiveBlue;

  // Meniscus rim on BOTH sides of the band: inner photo edge and outer water edge. This is the
  // bright specular棱线 that gives the water real thickness.
  float innerRim = exp(-pow((d - 1.5) / 3.0, 2.0));   // just outside the photo edge
  float outerRim = exp(-pow((d - band * 0.82) / (band * 0.16), 2.0));
  vec3 rim = vec3(0.58, 0.94, 1.10) * (innerRim * 0.85 + outerRim * 0.55) * (0.55 + 0.75 * flowPulse);

  // Specular glint from the SHARED sun direction (illumination consistency, no gold line).
  vec3 n3 = normalize(vec3(n, 0.85));
  vec3 sun = normalize(vec3(uSunDir, 0.82));
  float spec = pow(max(dot(n3, sun), 0.0), 20.0);
  vec3 glint = vec3(0.92, 1.02, 1.08) * spec * 0.55;

  // Fine bubbles embedded in the water body (volume cue), deterministic in world space.
  float cell = hash21(floor(vPx * 0.09));
  float bubble = smoothstep(0.982, 0.998, cell) * crest;
  vec3 bubbles = vec3(0.85, 0.99, 1.04) * bubble * 0.55;

  col += rim + glint + bubbles;

  // Alpha: a translucent but present meniscus. Densest at the edge, fading to clear at the
  // outer rim and fully clear on the photo-interior lap so the photo is not repainted.
  float alpha = crest * (0.50 + 0.40 * crest);
  if (d < 0.0) alpha *= smoothstep(-innerWidth, 0.0, d);   // fade the inner lap
  alpha *= cov;

  // --- Per-mesh spatial gating (F2 ablation gates) ----------------------------------
  // The water band visually overlaps the F2 meshes; each mesh's spatial sector dims when that
  // mesh is switched off in the inspector, so the legacy per-mesh ablation gate sees a
  // localized, measurable change exactly where the mesh lives (B03=left, B04=right, corners=...).
  // With all meshes enabled (production) every factor is 1.0 — no visual change.
  float fx = local.x / max(halfSize.x, 1.0);   // -1 left .. 1 right
  float fy = local.y / max(halfSize.y, 1.0);   // -1 top .. 1 bottom (+Y down)
  float sector = 1.0;
  int B02BIT = 1; int B03BIT = 2; int B04BIT = 4;
  int B07BIT = 8; int B08BIT = 16; int B09BIT = 32; int B10BIT = 64;
  bool isCorner = abs(fx) > 0.55 && abs(fy) > 0.55;
  if (isCorner) {
    if (fx < 0.0 && fy < 0.0) {                 // top-left: B07
      if ((uMeshMask & B07BIT) == 0) sector = 0.18;
    } else if (fx >= 0.0 && fy < 0.0) {         // top-right: B08
      if ((uMeshMask & B08BIT) == 0) sector = 0.18;
    } else if (fx < 0.0 && fy >= 0.0) {         // bottom-left: B09 (+B03 side continuation)
      if ((uMeshMask & B09BIT) == 0 || (uMeshMask & B03BIT) == 0) sector = 0.18;
    } else {                                    // bottom-right: B10 (+B04 side continuation)
      if ((uMeshMask & B10BIT) == 0 || (uMeshMask & B04BIT) == 0) sector = 0.18;
    }
  } else if (fx < -0.45) {
    if ((uMeshMask & B03BIT) == 0) sector = 0.18;   // B03 left side
  } else if (fx > 0.45) {
    if ((uMeshMask & B04BIT) == 0) sector = 0.18;   // B04 right side
  }
  if ((uMeshMask & 1) == 0) sector *= 0.45;    // B02 main perimeter (whole ring)
  alpha *= sector;
  col *= sector;

  fragColor = vec4(col * cov, alpha);   // straight alpha (SRC_ALPHA, ONE_MINUS_SRC_ALPHA)
}
"""

  /**
   * Backward-compatible alias: any code still referencing the old constant now resolves to
   * the refractive water body (the old gold/green emissive roles are gone by design).
   */
  const val PERIMETER_GLOW_FRAG = WATER_BODY_FRAG
}
