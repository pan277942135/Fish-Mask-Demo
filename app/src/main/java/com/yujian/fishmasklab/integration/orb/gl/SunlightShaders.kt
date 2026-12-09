package com.yujian.fishmasklab.integration.orb.gl

/**
 * P0-4 — SUNLIGHT (illumination system, gold). Responsibility is strictly illumination:
 * a single directional light, caustics, and natural falloff. It lights the photo contents
 * (the fish), the water band and the water surface. It is NOT a water band and NOT a refraction
 * fake — no gold outlines stand in for water.
 *
 * All lighting reads the SHARED [UnderwaterSceneState] (sun direction, current clock) so the
 * gold illumination obeys the same scene as the blue water and green grass.
 */
object SunlightShaders {

  const val SUNLIGHT_FRAG = """#version 300 es
precision highp float;
in vec2 vPx;
out vec4 fragColor;

uniform vec2 uSurface;
uniform vec4 uPhotoRect;
uniform float uCoverage;
uniform float uTime;
uniform vec2 uCurrentDir;
uniform vec3 uSunDir;
uniform sampler2D uRefractionTex; // scene snapshot, sampled for luminance-based lighting

float hash21(vec2 p) {
  p = fract(p * vec2(123.34, 456.21));
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}

// Irregular curved-wave caustic web (domain-warped sines), no honeycomb/grid.
float caustics(vec2 p, float t) {
  vec2 q = p * 0.013;
  float drift = t * 0.35;
  q += uCurrentDir * drift * 0.4;
  float w1 = sin(q.x * 2.3 + cos(q.y * 2.1 + t * 0.7)) + cos(q.y * 2.7 - sin(q.x * 1.9 - t * 0.6));
  float w2 = sin(q.x * 3.1 - sin(q.y * 2.4 + t * 0.5)) + cos(q.y * 2.9 + cos(q.x * 2.2 - t * 0.8));
  float web = 1.0 - abs(w1 * w2) * 0.28;
  return pow(clamp(web, 0.0, 1.0), 7.0);
}

void main() {
  float cov = clamp(uCoverage, 0.0, 1.0);
  if (cov <= 0.001) { discard; }

  vec2 uv = vec2(vPx.x / max(uSurface.x, 1.0), 1.0 - vPx.y / max(uSurface.y, 1.0));
  vec3 scene = texture(uRefractionTex, clamp(uv, 0.002, 0.998)).rgb;
  float luma = dot(scene, vec3(0.299, 0.587, 0.114));

  // Directional light term: geometry whose normal faces the shared sun gets warmer light.
  // We approximate scene normal from the luminance gradient (bright fish scales read as ridges).
  float e = 1.5;
  vec2 px = vec2(e, 0.0);
  float lx = dot(texture(uRefractionTex, clamp(uv + vec2(px.x / uSurface.x, 0.0), 0.002, 0.998)).rgb, vec3(0.299, 0.587, 0.114));
  float ly = dot(texture(uRefractionTex, clamp(uv - vec2(0.0, px.y / uSurface.y), 0.002, 0.998)).rgb, vec3(0.299, 0.587, 0.114));
  vec2 grad = vec2(lx - luma, luma - ly);
  vec3 n = normalize(vec3(grad * 3.0, 1.0));
  float ndl = max(dot(n, normalize(uSunDir)), 0.0);

  // Caustic web drifting with the shared current, projected onto the scene.
  float caustic = caustics(vPx, uTime);

  // Natural falloff: strongest from the sun-facing upper-left, decaying toward lower-right.
  vec2 sunScreen = normalize(uSunDir.xy + vec2(0.0001, 0.0001));
  vec2 rel = (vPx - vec2(uPhotoRect.x, uPhotoRect.y)) / max(uSurface, vec2(1.0));
  float falloff = 1.0 - clamp(dot(normalize(rel - vec2(0.5)), sunScreen) * 0.5 + 0.5, 0.0, 1.0);
  falloff = mix(0.45, 1.0, falloff);

  // Illumination colour: warm champagne sunlight. Applied as additive light, never as an outline.
  vec3 warmSun = vec3(1.16, 0.86, 0.40);
  float litFish = smoothstep(0.30, 0.78, luma) * ndl;         // fish / bright objects catch the sun
  float litCaustic = caustic * (0.35 + 0.65 * ndl);           // caustic net on surfaces
  vec3 lightContribution = warmSun * (litFish * 0.55 + litCaustic * 0.30) * falloff;

  // Confine the strongest illumination to the photo area and its immediate water band.
  float inPhotoBand = step(uPhotoRect.x - 30.0, vPx.x) * step(vPx.x, uPhotoRect.z + 30.0) *
    step(uPhotoRect.y - 30.0, vPx.y) * step(vPx.y, uPhotoRect.w + 30.0);
  lightContribution *= mix(0.35, 1.0, inPhotoBand);

  fragColor = vec4(lightContribution * cov, 1.0);   // additive: ONE, ONE
}
"""
}
