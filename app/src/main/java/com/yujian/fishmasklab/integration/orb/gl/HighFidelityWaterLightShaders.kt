package com.yujian.fishmasklab.integration.orb.gl

/**
 * High-fidelity procedural water-light shaders.
 *
 * The legacy F2 perimeter renderer samples a *thin* B15 alpha-coverage line and
 * blends it with source-over, which is why the authored waterlight collapsed to
 * a pale cyan outline regardless of parameter tuning. This pass instead uses a
 * signed-distance field of the photo's rounded rectangle and synthesises three
 * volumetric emissive layers (specular core, liquid body, outward bloom) that
 * are composited ADDITIVELY so they actually glow above the bright scene.
 *
 * Every emissive term is multiplied by [uCoverage], which the renderer wires to
 * the production B15 coverage/reveal state. Zero coverage => exactly zero
 * emission, preserving all causal-ablation gate semantics.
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

  const val PERIMETER_GLOW_FRAG = """#version 300 es
precision highp float;
in vec2 vPx;
out vec4 fragColor;

uniform vec4 uPhotoRect;      // left, top, right, bottom in surface px
uniform float uRadius;        // corner radius px
uniform float uCoverage;      // 0..1 causal gate (B15 coverage * reveal)
uniform float uFlowTime;      // seconds, drives travelling ripple/filament
uniform float uIntensity;     // global master gain
uniform float uReveal;        // 0..1 growth around the perimeter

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

void main() {
  float cov = clamp(uCoverage, 0.0, 1.0);
  if (cov <= 0.001) { discard; }

  vec2 c = vec2((uPhotoRect.x + uPhotoRect.z) * 0.5, (uPhotoRect.y + uPhotoRect.w) * 0.5);
  vec2 halfSize = vec2((uPhotoRect.z - uPhotoRect.x) * 0.5, (uPhotoRect.w - uPhotoRect.y) * 0.5);
  float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
  float p = vPx.x - c.x;
  float q = vPx.y - c.y;
  float d = sdRoundBox(vec2(p, q), halfSize, r);
  if (d < -0.5) { discard; }              // never paint the photo interior
  float outD = max(d, 0.0);

  // Angular parameter around the rectangle; bottom-center is the energy entry.
  float ang = atan(q, p);                  // -pi..pi
  float t = uFlowTime;

  // Travelling water ripple + fine filaments along the band.
  float ripple = 0.55 + 0.45 * sin(outD * 0.30 - t * 4.2 + sin(ang * 9.0) * 1.6);
  float silk = 0.5 + 0.5 * sin(ang * 46.0 + ripple * 3.0 - t * 2.3);
  float micro = hash21(floor(vPx * 0.5) + floor(t * 6.0));

  // Corner + bottom-contact energy concentration (matches authored bloom assets).
  float ax = abs(p) / max(halfSize.x, 1.0);
  float ay = abs(q) / max(halfSize.y, 1.0);
  float corner = smoothstep(0.72, 1.0, ax) * smoothstep(0.72, 1.0, ay);
  float bottomContact = smoothstep(0.55, 1.0, ay) * (1.0 - smoothstep(0.0, 0.55, ax));

  // Three volumetric emissive layers, exponential falloff outward from the edge.
  float core = exp(-outD / 2.6);                       // 0..4 px specular rim
  float body = exp(-outD / 10.0) * (0.78 + 0.34 * ripple);
  float glow = exp(-outD / 34.0) * (0.55 + 0.85 * corner + 0.75 * bottomContact);

  vec3 iceWhite = vec3(0.82, 0.98, 1.06);
  vec3 iceBlue  = vec3(0.20, 0.82, 1.14);
  vec3 emerald  = vec3(0.18, 1.00, 0.64);
  vec3 gold     = vec3(1.16, 0.86, 0.40);

  // Colour drifts around the ring: cool on top, emerald on sides, gold at bottom/corners.
  float coolWarm = 0.5 + 0.5 * sin(ang * 2.0 + 0.6);
  vec3 bodyCol = mix(iceBlue, emerald, 0.35 + 0.40 * coolWarm);
  vec3 glowCol = mix(gold, vec3(0.30, 0.92, 1.0), 0.55 - 0.45 * bottomContact);

  vec3 rgb = iceWhite * core * 0.55
           + bodyCol * body * (0.55 + 0.18 * silk)
           + glowCol * glow * 0.55
           + vec3(0.75, 1.0, 0.9) * body * silk * micro * 0.10;

  // Growth around the perimeter: entry at bottom-center expands with reveal.
  float fromEntry = atan(q, p + 0.0001);              // reuse angle for ordering
  float growth = smoothstep(-0.15, 0.85, uReveal + 0.35 * sin(fromEntry * 0.5 + 1.5708));
  rgb *= mix(0.35, 1.0, clamp(growth, 0.0, 1.0));

  rgb *= cov * uIntensity;
  fragColor = vec4(rgb, 1.0);                         // additive: ONE, ONE
}
"""
}
