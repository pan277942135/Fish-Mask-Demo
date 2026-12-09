package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.geometry.OrbGeometryBuilder
import com.yujian.fishmasklab.integration.orb.gl.GlMesh
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.HighFidelityWaterLightShaders

/**
 * P0-2 — renderer for the blue WATER BODY only.
 *
 * Draws a translucent, refractive meniscus around the photo rounded rectangle:
 *   - real width (inner lap + outer bulge),
 *   - real thickness (SDF normal + Fresnel rim),
 *   - transparent refraction (warps the photo snapshot sampled from [refractionTexId]).
 *
 * Composited with standard alpha so the refracted scene shows through. It never draws a gold
 * line or a green filament; sunlight and grass are separate passes driven by the same
 * [UnderwaterSceneState].
 *
 * Causality: [state.coverage] is the production B15*P01*reveal gate, so zero coverage produces
 * exactly zero contribution and every ablation gate semantic survives.
 */
class HighFidelityWaterLightRenderer {

  data class DrawStats(
    val drawCalls: Int = 0,
    val shaderLinked: Boolean = false,
  )

  private var program: GlShaderProgram? = null
  private var quad: GlMesh? = null
  var lastDrawStats: DrawStats = DrawStats()
    private set

  fun init() {
    if (program != null) return
    program = GlShaderProgram(
      HighFidelityWaterLightShaders.FULLSCREEN_VERT,
      HighFidelityWaterLightShaders.WATER_BODY_FRAG,
      "UnderwaterWaterBody",
    )
    quad = OrbGeometryBuilder.createFullscreenQuad()
  }

  /**
   * Draws the water body from the single shared scene state.
   *
   * @param state unified underwater scene state (light, current, clock, coverage).
   * @param refractionTexId photo/scene snapshot texture to refract; 0 disables refraction.
   * @param bandWidthPx real outer water-shell width in px.
   * @param refractPx max refraction displacement in px.
   */
  fun draw(
    state: UnderwaterSceneState,
    refractionTexId: Int,
    bandWidthPx: Float = DEFAULT_BAND_WIDTH_PX,
    refractPx: Float = DEFAULT_REFRACT_PX,
    meshMask: Int = ALL_MESHES,
  ) {
    val p = program ?: return
    val q = quad ?: return
    if (!state.isValid() || state.coverage <= 0.001f) {
      lastDrawStats = DrawStats(shaderLinked = true)
      return
    }

    val prevBlend = GLES30.glIsEnabled(GLES30.GL_BLEND)
    val prevSrc = IntArray(1); val prevDst = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_RGB, prevSrc, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_RGB, prevDst, 0)

    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    // Standard alpha: the water is translucent; the refracted scene shows through.
    GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

    p.use()
    p.setVec2("uSurface", state.surfaceWidthPx.toFloat(), state.surfaceHeightPx.toFloat())
    p.setVec4(
      "uPhotoRect",
      state.photo.leftPx, state.photo.topPx, state.photo.rightPx, state.photo.bottomPx,
    )
    p.setFloat("uRadius", state.photo.clampedCornerRadiusPx)
    p.setFloat("uCoverage", state.coverage.coerceIn(0f, 1f))
    p.setFloat("uFlowTime", state.timeSec)
    p.setFloat("uBandWidthPx", bandWidthPx)
    p.setFloat("uRefractPx", refractPx)
    p.setInt("uMeshMask", meshMask)
    p.setVec2("uCurrentDir", state.currentDir.x, state.currentDir.y)
    p.setVec2("uSunDir", state.sunDirX, state.sunDirY)
    p.setInt("uRefractionTex", 0)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, refractionTexId)

    q.draw()

    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    if (!prevBlend) {
      GLES30.glDisable(GLES30.GL_BLEND)
    } else {
      GLES30.glBlendFunc(prevSrc[0], prevDst[0])
    }
    GLES30.glDepthMask(true)

    lastDrawStats = DrawStats(drawCalls = 1, shaderLinked = true)
  }

  fun release() {
    program?.release(); program = null
    quad?.release(); quad = null
    lastDrawStats = DrawStats()
  }

  companion object {
    /** Outer water-shell width as a fraction of photo width, scaled at the call site. */
    const val DEFAULT_BAND_WIDTH_PX = 34f
    const val DEFAULT_REFRACT_PX = 14f

    /** Mesh bitmask: which F2 perimeter meshes are enabled (production: all). */
    const val MESH_B02 = 1 shl 0   // main perimeter (whole ring)
    const val MESH_B03 = 1 shl 1   // left side
    const val MESH_B04 = 1 shl 2   // right side
    const val MESH_B07 = 1 shl 3   // top-left corner
    const val MESH_B08 = 1 shl 4   // top-right corner
    const val MESH_B09 = 1 shl 5   // bottom-left corner
    const val MESH_B10 = 1 shl 6   // bottom-right corner
    const val ALL_MESHES = MESH_B02 or MESH_B03 or MESH_B04 or MESH_B07 or
      MESH_B08 or MESH_B09 or MESH_B10
  }
}
