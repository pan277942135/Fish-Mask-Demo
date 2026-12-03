package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.gl.GlBufferUtils
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Draws a multi-pass water ribbon from a receipt-gated active perimeter frontier to true contour. */
class FishEnergyBranchRenderer {
  private data class LayerSpec(
    val id: String,
    val shaderLayer: Int,
    val halfWidthPx: Float,
    val opacity: Float,
  )

  private data class DrawRange(
    val layer: LayerSpec,
    val firstVertex: Int,
    val vertexCount: Int,
  )

  private var program: GlShaderProgram? = null
  private var vao = 0
  private var vbo = 0

  fun init() {
    release()
    program = GlShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER, "FishEnergyBranch")
    val vaos = IntArray(1)
    val vbos = IntArray(1)
    GLES30.glGenVertexArrays(1, vaos, 0)
    GLES30.glGenBuffers(1, vbos, 0)
    vao = vaos[0]
    vbo = vbos[0]
  }

  /** Returns a receipt only after all required material passes were actually submitted. */
  fun draw(snapshot: FishEnergyBranchSnapshot, layout: TaskSceneLayoutSnapshot): FishEnergyBranchDrawReceipt? {
    val shader = program ?: return null
    if (vao == 0 || vbo == 0 || !layout.isValid() || snapshot.curveControlPoints.size != 4) return null
    if (snapshot.curveControlPoints.any { !it.isFinite() } || snapshot.photoGenerationId <= 0L ||
      snapshot.frameTimestampNs <= 0L || snapshot.frameId <= 0L
    ) return null
    val progress = snapshot.branchProgress.coerceIn(0f, 1f)
    if (progress <= 0f) return null
    val start = snapshot.curveControlPoints.first()
    val end = snapshot.curveControlPoints.last()
    if ((end - start).length() <= 0.001f || (end - snapshot.targetContourPosition).length() > 0.001f) return null

    val photoScalePx = min(layout.photoFrame.widthPx, layout.photoFrame.heightPx)
    if (!photoScalePx.isFinite() || photoScalePx <= 1f) return null
    val flatnessPx = max(0.35f, photoScalePx * 0.0015f)
    val maximumChordPx = max(12f, photoScalePx * 0.045f)
    val parameters = adaptiveTValues(snapshot.curveControlPoints, progress, flatnessPx, maximumChordPx)
    if (parameters.size < 2) return null

    val layers = listOf(
      LayerSpec("outer_halo", 0, photoScalePx * 0.045f, 0.84f),
      LayerSpec("soft_body", 1, photoScalePx * 0.020f, 0.92f),
      LayerSpec("core_ribbon", 2, photoScalePx * 0.007f, 1.0f),
      LayerSpec("gold_filament", 3, max(2f, photoScalePx * 0.005f), 1.0f),
      LayerSpec("energy_head", 4, photoScalePx * 0.025f, 0.95f),
    )
    val meshes = layers.map { layer -> layer to ribbonVertices(snapshot.curveControlPoints, parameters, progress, layer.halfWidthPx, layout) }
    val arrived = snapshot.arrivalReached && progress >= 1f &&
      FishEnergyBranchGeometry.cubic(snapshot.curveControlPoints, 1f) == snapshot.targetContourPosition &&
      snapshot.anchorErrorPx.isFinite() && snapshot.anchorErrorPx <= MAX_BRANCH_ANCHOR_ERROR_PX
    val sparkVertices = if (arrived) arrivalSparkVertices(snapshot.targetContourPosition, photoScalePx, layout) else FloatArray(0)
    val floatCount = meshes.sumOf { it.second.size } + sparkVertices.size
    if (floatCount <= 0) return null
    val allVertices = FloatArray(floatCount)
    val ranges = ArrayList<DrawRange>(meshes.size)
    var floatOffset = 0
    var vertexOffset = 0
    meshes.forEach { (layer, mesh) ->
      mesh.copyInto(allVertices, destinationOffset = floatOffset)
      val vertexCount = mesh.size / STRIDE_FLOATS
      ranges += DrawRange(layer, vertexOffset, vertexCount)
      floatOffset += mesh.size
      vertexOffset += vertexCount
    }
    val sparkFirstVertex = vertexOffset
    if (sparkVertices.isNotEmpty()) sparkVertices.copyInto(allVertices, destinationOffset = floatOffset)

    val previousDepthTest = GLES30.glIsEnabled(GLES30.GL_DEPTH_TEST)
    val previousBlend = GLES30.glIsEnabled(GLES30.GL_BLEND)
    val previousDepthMask = IntArray(1).also { GLES30.glGetIntegerv(GLES30.GL_DEPTH_WRITEMASK, it, 0) }[0] != 0
    val blendSources = IntArray(4)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_RGB, blendSources, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_RGB, blendSources, 1)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_ALPHA, blendSources, 2)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_ALPHA, blendSources, 3)

    val layerDrawCalls = linkedMapOf<String, Int>()
    var drawCalls = 0
    var submittedVertexCount = 0
    try {
      GLES30.glDisable(GLES30.GL_DEPTH_TEST)
      GLES30.glDepthMask(false)
      GLES30.glEnable(GLES30.GL_BLEND)
      GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
      shader.use()
      shader.setFloat("uProgress", progress)
      shader.setFloat("uTime", snapshot.frameTimestampNs / 1_000_000_000f)
      GLES30.glBindVertexArray(vao)
      GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
      GLES30.glBufferData(
        GLES30.GL_ARRAY_BUFFER,
        allVertices.size * Float.SIZE_BYTES,
        GlBufferUtils.toFloatBuffer(allVertices),
        GLES30.GL_DYNAMIC_DRAW,
      )
      val strideBytes = STRIDE_FLOATS * Float.SIZE_BYTES
      GLES30.glEnableVertexAttribArray(0)
      GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, strideBytes, 0)
      GLES30.glEnableVertexAttribArray(1)
      GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, strideBytes, 2 * Float.SIZE_BYTES)
      GLES30.glEnableVertexAttribArray(2)
      GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, strideBytes, 3 * Float.SIZE_BYTES)
      GLES30.glEnableVertexAttribArray(3)
      GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, strideBytes, 4 * Float.SIZE_BYTES)

      ranges.forEach { range ->
        shader.setInt("uLayer", range.layer.shaderLayer)
        shader.setFloat("uOpacity", range.layer.opacity)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, range.firstVertex, range.vertexCount)
        layerDrawCalls[range.layer.id] = 1
        drawCalls++
        submittedVertexCount += range.vertexCount
      }
      if (sparkVertices.isNotEmpty()) {
        shader.setInt("uLayer", ARRIVAL_SPARK_LAYER)
        shader.setFloat("uOpacity", 0.92f)
        GLES30.glDrawArrays(GLES30.GL_LINES, sparkFirstVertex, sparkVertices.size / STRIDE_FLOATS)
        layerDrawCalls["arrival_spark"] = 1
        drawCalls++
        submittedVertexCount += sparkVertices.size / STRIDE_FLOATS
      }
    } finally {
      GLES30.glBindVertexArray(0)
      GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
      GLES30.glDepthMask(previousDepthMask)
      if (previousDepthTest) GLES30.glEnable(GLES30.GL_DEPTH_TEST) else GLES30.glDisable(GLES30.GL_DEPTH_TEST)
      if (previousBlend) GLES30.glEnable(GLES30.GL_BLEND) else GLES30.glDisable(GLES30.GL_BLEND)
      GLES30.glBlendFuncSeparate(blendSources[0], blendSources[1], blendSources[2], blendSources[3])
    }
    if (!layerDrawCalls.keys.containsAll(REQUIRED_BRANCH_LAYER_IDS - "arrival_spark")) return null
    if (arrived && layerDrawCalls["arrival_spark"] != 1) return null
    val error = GLES30.glGetError()
    check(error == GLES30.GL_NO_ERROR) { "Fish Energy Branch draw failed with GL error 0x${error.toString(16)}" }
    return FishEnergyBranchDrawReceipt(
      branchId = snapshot.branchId,
      contourIdentity = snapshot.contourIdentity,
      hostInstanceId = snapshot.hostInstanceId,
      sessionId = snapshot.sessionId,
      photoGenerationId = snapshot.photoGenerationId,
      contextEpoch = snapshot.contextEpoch,
      layoutRevision = snapshot.layoutRevision,
      taskId = snapshot.taskId,
      replayToken = snapshot.replayToken,
      drawTimestampNs = System.nanoTime(),
      frameId = snapshot.frameId,
      vertexCount = submittedVertexCount,
      drawCalls = drawCalls,
      branchProgress = progress,
      sourcePositionPx = snapshot.sourcePosition,
      targetPositionPx = snapshot.targetContourPosition,
      anchorErrorPx = snapshot.anchorErrorPx,
      glError = error,
      arrivedAtRealAnchor = arrived,
      layerDrawCalls = layerDrawCalls,
      arrivalSparkDrawn = sparkVertices.isNotEmpty(),
      tessellationSegments = parameters.size - 1,
    )
  }

  fun release() {
    program?.release()
    program = null
    if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    if (vbo != 0) GLES30.glDeleteBuffers(1, intArrayOf(vbo), 0)
    vao = 0
    vbo = 0
  }

  private fun ribbonVertices(
    controlPoints: List<Vec2>,
    parameters: List<Float>,
    progress: Float,
    halfWidthPx: Float,
    layout: TaskSceneLayoutSnapshot,
  ): FloatArray {
    val vertices = FloatArray(parameters.size * 2 * STRIDE_FLOATS)
    val delta = max(0.0001f, progress * 0.008f)
    parameters.forEachIndexed { pointIndex, t ->
      val point = requireNotNull(FishEnergyBranchGeometry.cubic(controlPoints, t))
      val before = FishEnergyBranchGeometry.cubic(controlPoints, (t - delta).coerceAtLeast(0f)) ?: point
      val after = FishEnergyBranchGeometry.cubic(controlPoints, (t + delta).coerceAtMost(progress)) ?: point
      val tangent = (after - before).normalized()
      val normal = Vec2(-tangent.y, tangent.x)
      val fade = (0.24f + 0.76f * (t / progress).coerceIn(0f, 1f)).coerceIn(0f, 1f)
      for (sideIndex in 0..1) {
        val side = if (sideIndex == 0) -1f else 1f
        val x = point.x + normal.x * halfWidthPx * side
        val y = point.y + normal.y * halfWidthPx * side
        val offset = (pointIndex * 2 + sideIndex) * STRIDE_FLOATS
        vertices[offset] = x / layout.surfaceWidthPx * 2f - 1f
        vertices[offset + 1] = 1f - y / layout.surfaceHeightPx * 2f
        vertices[offset + 2] = t
        vertices[offset + 3] = fade
        vertices[offset + 4] = side
      }
    }
    return vertices
  }

  private fun arrivalSparkVertices(target: Vec2, photoScalePx: Float, layout: TaskSceneLayoutSnapshot): FloatArray {
    val rayCount = 8
    val radius = photoScalePx * 0.022f
    val vertices = FloatArray(rayCount * 2 * STRIDE_FLOATS)
    for (ray in 0 until rayCount) {
      val angle = (ray.toFloat() / rayCount * 2f * PI.toFloat()) + 0.13f
      val innerRadius = radius * (0.16f + 0.08f * (ray % 3))
      val outerRadius = radius * (0.72f + 0.16f * (ray % 2))
      for (endpoint in 0..1) {
        val distance = if (endpoint == 0) innerRadius else outerRadius
        val x = target.x + cos(angle) * distance
        val y = target.y + sin(angle) * distance
        val offset = (ray * 2 + endpoint) * STRIDE_FLOATS
        vertices[offset] = x / layout.surfaceWidthPx * 2f - 1f
        vertices[offset + 1] = 1f - y / layout.surfaceHeightPx * 2f
        vertices[offset + 2] = 1f
        vertices[offset + 3] = if (endpoint == 0) 0.96f else 0.16f
        vertices[offset + 4] = 0f
      }
    }
    return vertices
  }

  internal companion object {
    const val MAX_ADAPTIVE_SEGMENTS = 256
    private const val MAX_SUBDIVISION_DEPTH = 12
    private const val ARRIVAL_SPARK_LAYER = 5
    private const val STRIDE_FLOATS = 5
    private const val MAX_BRANCH_ANCHOR_ERROR_PX = 0.5f
    private val REQUIRED_BRANCH_LAYER_IDS = setOf(
      "outer_halo", "soft_body", "core_ribbon", "gold_filament", "energy_head", "arrival_spark",
    )

    internal fun adaptiveTValues(
      controlPoints: List<Vec2>,
      progress: Float,
      flatnessTolerancePx: Float,
      maximumChordPx: Float,
    ): List<Float> {
      if (controlPoints.size != 4 || controlPoints.any { !it.isFinite() } || !progress.isFinite() ||
        !flatnessTolerancePx.isFinite() || !maximumChordPx.isFinite() ||
        flatnessTolerancePx <= 0f || maximumChordPx <= 0f
      ) return emptyList()
      val end = progress.coerceIn(0f, 1f)
      if (end <= 0f) return emptyList()
      val result = ArrayList<Float>()
      result += 0f
      fun subdivide(t0: Float, t1: Float, p0: Vec2, p1: Vec2, depth: Int) {
        val tm = (t0 + t1) * 0.5f
        val pm = FishEnergyBranchGeometry.cubic(controlPoints, tm) ?: return
        val chord = (p1 - p0).length()
        val flatness = pointToSegmentDistance(pm, p0, p1)
        if (depth < MAX_SUBDIVISION_DEPTH && result.size < MAX_ADAPTIVE_SEGMENTS &&
          (flatness > flatnessTolerancePx || chord > maximumChordPx)
        ) {
          subdivide(t0, tm, p0, pm, depth + 1)
          subdivide(tm, t1, pm, p1, depth + 1)
        } else {
          result += t1
        }
      }
      val first = FishEnergyBranchGeometry.cubic(controlPoints, 0f) ?: return emptyList()
      val last = FishEnergyBranchGeometry.cubic(controlPoints, end) ?: return emptyList()
      subdivide(0f, end, first, last, 0)
      return result.distinct().sorted()
    }

    private fun pointToSegmentDistance(point: Vec2, start: Vec2, end: Vec2): Float {
      val dx = end.x - start.x
      val dy = end.y - start.y
      val lengthSquared = dx * dx + dy * dy
      if (lengthSquared <= 1e-8f) return (point - start).length()
      val projection = (((point.x - start.x) * dx + (point.y - start.y) * dy) / lengthSquared).coerceIn(0f, 1f)
      val closest = Vec2(start.x + dx * projection, start.y + dy * projection)
      return (point - closest).length()
    }

    internal val VERTEX_SHADER = """
      #version 300 es
      layout(location=0) in vec2 aPosition;
      layout(location=1) in float aAlong;
      layout(location=2) in float aAlpha;
      layout(location=3) in float aSide;
      out float vAlong;
      out float vAlpha;
      out float vSide;
      void main() {
        gl_Position = vec4(aPosition, 0.0, 1.0);
        vAlong = aAlong;
        vAlpha = aAlpha;
        vSide = aSide;
      }
    """.trimIndent()

    internal val FRAGMENT_SHADER = """
      #version 300 es
      precision mediump float;
      in float vAlong;
      in float vAlpha;
      in float vSide;
      uniform int uLayer;
      uniform float uProgress;
      uniform float uOpacity;
      uniform float uTime;
      out vec4 fragColor;
      void main() {
        vec3 ice = vec3(0.38, 0.88, 1.0);
        vec3 jade = vec3(0.18, 0.92, 0.70);
        vec3 gold = vec3(1.0, 0.68, 0.22);
        float side = abs(vSide);
        float shimmer = 0.72 + 0.28 * sin(vAlong * 28.0 - uTime * 5.2);
        float head = exp(-pow((vAlong - uProgress) / max(0.012, uProgress * 0.032), 2.0) * 1.8);
        vec3 color = ice;
        float profile = 1.0;
        float alpha = 0.0;
        if (uLayer == 0) {
          color = mix(ice, jade, 0.34 + 0.12 * sin(vAlong * 8.0 - uTime * 1.7));
          profile = exp(-side * side * 2.4);
          alpha = 0.30 * profile * shimmer;
        } else if (uLayer == 1) {
          color = mix(jade, ice, 0.42 + 0.16 * sin(vAlong * 12.0 - uTime * 2.1));
          profile = 1.0 - smoothstep(0.15, 1.0, side) * 0.54;
          alpha = 0.36 * profile * shimmer;
        } else if (uLayer == 2) {
          color = mix(ice, vec3(0.86, 0.98, 1.0), 0.28);
          profile = 1.0 - smoothstep(0.18, 1.0, side) * 0.30;
          alpha = 0.84 * profile;
        } else if (uLayer == 3) {
          color = gold;
          profile = 1.0 - smoothstep(0.15, 0.95, side) * 0.52;
          alpha = 0.98 * profile * (0.82 + 0.18 * shimmer);
        } else if (uLayer == 4) {
          color = mix(ice, gold, smoothstep(0.48, 1.0, uProgress) * 0.42);
          profile = exp(-side * side * 3.0);
          alpha = 0.95 * profile * head;
        } else {
          color = mix(vec3(1.0), gold, 0.32 + 0.18 * sin(uTime * 7.0));
          alpha = 1.0;
        }
        fragColor = vec4(color, clamp(alpha * vAlpha * uOpacity, 0.0, 1.0));
      }
    """.trimIndent()
  }
}
