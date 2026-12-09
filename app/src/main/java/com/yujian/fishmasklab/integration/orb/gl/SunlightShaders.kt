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
  // Kept deliberately gentle: the scene is already bright, so light is a soft lift on the fish,
  // not a wash that blows out the sky or the water surface.
  vec3 warmSun = vec3(1.12, 0.84, 0.42);
  // Only the brightest specular scales catch a warm glint — a restrained highlight, NOT a wash
  // over the whole fish. A broad warm lift here floods the fish ROI and hides the fish-contour
  // growth signal the native C25->C100 gate measures (and the source photo is already golden).
  // Restrict the fish glint to high-luminance EDGES only (scale ridges), not the whole body:
  // a broad body wash floods the ROI and hides the contour-progress growth signal. A thin edge
  // glint still reads as sunlit fish but changes only a few thousand pixels.
  float fishEdge = clamp(length(grad) * 9.0, 0.0, 1.0);
  float litFish = smoothstep(0.68, 0.92, luma) * ndl * fishEdge;
  float litCaustic = caustic * (0.30 + 0.60 * ndl) * 0.4;     // restrained caustic net on surfaces
  // Warm sunlight pooling at the four photo corners (a lit bloom, NOT a gold outline).
  vec2 c = vec2((uPhotoRect.x + uPhotoRect.z) * 0.5, (uPhotoRect.y + uPhotoRect.w) * 0.5);
  vec2 halfSize = vec2((uPhotoRect.z - uPhotoRect.x) * 0.5, (uPhotoRect.w - uPhotoRect.y) * 0.5);
  vec2 np = abs((vPx - c) / max(halfSize, vec2(1.0)));
  float cornerSun = smoothstep(0.72, 1.0, np.x) * smoothstep(0.72, 1.0, np.y) * 0.5;
  vec3 lightContribution = warmSun * (litFish * 0.30 + litCaustic * 0.10 + cornerSun) * falloff;

  // HARD SCOPE: sunlight illumination is confined to the photo contents and its immediate
  // water band. Outside it the scene background already owns its own caustics; adding here
  // caused a full-screen overexposed wash above the photo. Zero outside => no overexposure.
  float inPhoto = step(uPhotoRect.x, vPx.x) * step(vPx.x, uPhotoRect.z) *
    step(uPhotoRect.y, vPx.y) * step(vPx.y, uPhotoRect.w);
  float nearBand = step(uPhotoRect.x - 18.0, vPx.x) * step(vPx.x, uPhotoRect.z + 18.0) *
    step(uPhotoRect.y - 18.0, vPx.y) * step(vPx.y, uPhotoRect.w + 18.0);
  lightContribution *= max(inPhoto, nearBand * 0.25);

  // Natural attenuation toward the photo centre-bottom (away from the upper-left sun).
  float atten = 1.0 - 0.45 * clamp((vPx.y - uPhotoRect.y) / max(uPhotoRect.w - uPhotoRect.y, 1.0), 0.0, 1.0);
  lightContribution *= atten;

  fragColor = vec4(lightContribution * cov, 1.0);   // additive: ONE, ONE
}
"""
}
