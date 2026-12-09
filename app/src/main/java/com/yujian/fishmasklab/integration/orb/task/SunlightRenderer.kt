package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.geometry.OrbGeometryBuilder
import com.yujian.fishmasklab.integration.orb.gl.GlMesh
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.HighFidelityWaterLightShaders
import com.yujian.fishmasklab.integration.orb.gl.SunlightShaders

/**
 * P0-4 — renderer for GOLD SUNLIGHT (illumination only).
 *
 * Adds a directional light with caustics and natural falloff onto the scene: the fish and bright
 * objects in the photo catch warm sun, and a caustic web drifts across surfaces with the shared
 * current. It reads the shared [UnderwaterSceneState] so light direction and motion match the
 * water and grass exactly. It never draws a gold line standing in for water or refraction.
 *
 * Causality: [state.coverage] gate; zero coverage => zero light.
 */
class SunlightRenderer {

  data class DrawStats(val drawCalls: Int = 0, val shaderLinked: Boolean = false)

  private var program: GlShaderProgram? = null
  private var quad: GlMesh? = null
  var lastDrawStats: DrawStats = DrawStats()
    private set

  fun init() {
    if (program != null) return
    program = GlShaderProgram(
      HighFidelityWaterLightShaders.FULLSCREEN_VERT,
      SunlightShaders.SUNLIGHT_FRAG,
      "UnderwaterSunlight",
    )
    quad = OrbGeometryBuilder.createFullscreenQuad()
  }

  fun draw(state: UnderwaterSceneState, refractionTexId: Int) {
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
    GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)   // additive light

    p.use()
    p.setVec2("uSurface", state.surfaceWidthPx.toFloat(), state.surfaceHeightPx.toFloat())
    p.setVec4("uPhotoRect", state.photo.leftPx, state.photo.topPx, state.photo.rightPx, state.photo.bottomPx)
    p.setFloat("uCoverage", state.coverage.coerceIn(0f, 1f))
    p.setFloat("uTime", state.timeSec)
    p.setVec2("uCurrentDir", state.currentDir.x, state.currentDir.y)
    p.setVec3("uSunDir", state.sunDirX, state.sunDirY, state.sunDirZ)
    p.setInt("uRefractionTex", 0)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, refractionTexId)

    q.draw()

    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    if (!prevBlend) GLES30.glDisable(GLES30.GL_BLEND)
    else GLES30.glBlendFunc(prevSrc[0], prevDst[0])
    GLES30.glDepthMask(true)

    lastDrawStats = DrawStats(drawCalls = 1, shaderLinked = true)
  }

  fun release() {
    program?.release(); program = null
    quad?.release(); quad = null
    lastDrawStats = DrawStats()
  }
}
