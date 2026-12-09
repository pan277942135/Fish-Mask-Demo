package com.yujian.fishmasklab.integration.orb.gl

/**
 * P0-3 — aquatic GRASS (ecology, green). Responsibility is strictly ecology: natural blade /
 * stem morphology and flexible sway. It never serves as the water band and never fakes
 * refraction. Water (blue) and sunlight (gold) are separate passes sharing the same scene
 * state.
 *
 * Geometry is fully procedural from gl_VertexID: [uLeafCount] blades, each [uSegments] long,
 * drawn as a triangle strip of 2 vertices per segment. Blade roots are planted along the photo
 * band edges and the lower water line; the vertex shader bends each blade with the SHARED
 * current clock so all grass sways in one motion logic.
 */
object WaterGrassShaders {

  const val GRASS_VERT = """#version 300 es
precision highp float;
uniform vec2 uSurface;
uniform vec4 uPhotoRect;
uniform float uRadius;
uniform float uTime;
uniform vec2 uCurrentDir;
uniform float uLeafCount;
uniform float uSegments;
uniform float uBladeHeightPx;
out float vT;        // 0 root .. 1 tip
out float vSide;     // -1..1 across blade width
out float vLeaf;     // stable per-blade id for colour variation

float hash11(float n) { return fract(sin(n * 127.1) * 43758.5453); }

void main() {
  int vid = gl_VertexID;
  int perBlade = int(uSegments) * 2;
  int leaf = vid / perBlade;
  int within = vid - leaf * perBlade;
  int seg = within / 2;
  float side = (within % 2 == 0) ? -1.0 : 1.0;
  float t = float(seg) / max(uSegments - 1.0, 1.0);

  float fl = float(leaf);
  float seed = hash11(fl + 0.5);
  float seed2 = hash11(fl + 9.3);

  // Plant roots: most blades along the two photo side edges + bottom band, a few near top corners.
  vec2 root;
  float sidePick = hash11(fl + 3.7);
  vec2 c = vec2((uPhotoRect.x + uPhotoRect.z) * 0.5, (uPhotoRect.y + uPhotoRect.w) * 0.5);
  vec2 halfSize = vec2((uPhotoRect.z - uPhotoRect.x) * 0.5, (uPhotoRect.w - uPhotoRect.y) * 0.5);
  float bandOut = 10.0 + 26.0 * seed2;
  if (sidePick < 0.34) {
    root = vec2(uPhotoRect.x - bandOut, mix(uPhotoRect.y, uPhotoRect.w, seed));
  } else if (sidePick < 0.68) {
    root = vec2(uPhotoRect.z + bandOut, mix(uPhotoRect.y, uPhotoRect.w, seed));
  } else {
    root = vec2(mix(uPhotoRect.x, uPhotoRect.z, seed), uPhotoRect.w + bandOut * 0.6);
  }

  // Blade grows upward (screen -Y) with a gentle inherent lean; flexible sway grows toward tip.
  float bladeH = uBladeHeightPx * (0.55 + 0.9 * seed);
  float lean = (seed - 0.5) * 0.9;
  float swayPhase = uTime * 1.6 + fl * 1.7 + dot(root, uCurrentDir) * 0.004;
  float sway = sin(swayPhase) * 0.55 + sin(swayPhase * 1.9 + seed) * 0.25;
  float tipBend = lean + sway * 0.9;

  // Curve the centreline: quadratic lean so the tip bends more than the root (natural grass).
  vec2 centre = root;
  centre.x += tipBend * bladeH * t * t;
  centre.y -= bladeH * t;

  // Blade width tapers to a point at the tip; perpendicular to the local growth direction.
  float widthPx = (2.2 + 3.2 * seed2) * (1.0 - t) + 0.6;
  vec2 tangent = normalize(vec2(tipBend * bladeH * 2.0 * t + 0.0001, -bladeH));
  vec2 normal = vec2(-tangent.y, tangent.x);
  vec2 pos = centre + normal * widthPx * side;

  gl_Position = vec4(pos.x / uSurface.x * 2.0 - 1.0, 1.0 - pos.y / uSurface.y * 2.0, 0.0, 1.0);
  vT = t;
  vSide = side;
  vLeaf = fl;
}
"""

  const val GRASS_FRAG = """#version 300 es
precision highp float;
in float vT;
in float vSide;
in float vLeaf;
uniform float uCoverage;
uniform vec3 uSunDir;
out vec4 fragColor;

float hash11(float n) { return fract(sin(n * 127.1) * 43758.5453); }

void main() {
  float cov = clamp(uCoverage, 0.0, 1.0);
  if (cov <= 0.001) { discard; }

  // Leaf silhouette softens at the edges and fades at the very tip/root.
  float widthFade = 1.0 - smoothstep(0.55, 1.0, abs(vSide));
  float lengthFade = smoothstep(0.0, 0.12, vT) * (1.0 - smoothstep(0.86, 1.0, vT));
  float a = widthFade * lengthFade;
  if (a <= 0.01) { discard; }

  // Natural green variation per blade + a lighter centre vein.
  float v = hash11(vLeaf + 0.5);
  vec3 deepGreen = vec3(0.06, 0.34, 0.20);
  vec3 leafGreen = vec3(0.16, 0.62, 0.34);
  vec3 col = mix(deepGreen, leafGreen, 0.35 + 0.5 * v);
  float vein = 1.0 - smoothstep(0.0, 0.28, abs(vSide));
  col += vec3(0.10, 0.22, 0.12) * vein;

  // Sunlight (illumination) lightly warms the blades facing the shared sun; a rim, not a gold line.
  float lit = clamp(0.35 + 0.4 * uSunDir.y, 0.0, 1.0);
  col += vec3(0.16, 0.14, 0.05) * lit * (1.0 - vSide * 0.5);

  fragColor = vec4(col * cov, a * cov * 0.88);
}
"""
}
