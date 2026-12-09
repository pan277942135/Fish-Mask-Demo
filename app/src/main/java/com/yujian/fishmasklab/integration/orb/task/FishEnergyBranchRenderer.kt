package com.yujian.fishmasklab.integration.orb.task

import android.opengl.GLES30
import com.yujian.fishmasklab.integration.orb.gl.GlBufferUtils
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The sole renderer for the current live-perimeter to real-mask contour branch. */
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
  private var dropletProgram: GlShaderProgram? = null
  private var stageAssets: Stage04_05GpuAssets? = null
  private var vao = 0
  private var vbo = 0
  private var dropletVao = 0
  private var dropletVbo = 0
  private val dropletFloats = FloatArray(MAX_PATH_DROPLETS * DROPLET_STRIDE_FLOATS)

  fun init(assets: Stage04_05GpuAssets? = null) {
    release()
    stageAssets = assets
    program = GlShaderProgram(VERTEX_SHADER, FRAGMENT_SHADER, "FishEnergyBranch")
    dropletProgram = GlShaderProgram(
      TaskWaterLightShaders.TASK_SPARKLE_VERT,
      TaskWaterLightShaders.TASK_SPARKLE_FRAG,
      "FishEnergyBranchDroplets",
    )
    val vaos = IntArray(1)
    val vbos = IntArray(1)
    GLES30.glGenVertexArrays(1, vaos, 0)
    GLES30.glGenBuffers(1, vbos, 0)
    vao = vaos[0]
    vbo = vbos[0]
    val dropVaos = IntArray(1)
    val dropVbos = IntArray(1)
    GLES30.glGenVertexArrays(1, dropVaos, 0)
    GLES30.glGenBuffers(1, dropVbos, 0)
    dropletVao = dropVaos[0]
    dropletVbo = dropVbos[0]
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dropletVbo)
    GLES30.glBufferData(
      GLES30.GL_ARRAY_BUFFER,
      dropletFloats.size * Float.SIZE_BYTES,
      null,
      GLES30.GL_STREAM_DRAW,
    )
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
  }

  /** Returns draw evidence only after the live path, droplets, and required arrival pass were submitted. */
  fun draw(snapshot: FishEnergyBranchSnapshot, layout: TaskSceneLayoutSnapshot): FishEnergyBranchDrawReceipt? {
    val shader = program ?: return null
    if (vao == 0 || vbo == 0 || !layout.isValid() || snapshot.curveControlPoints.size != 4) return null
    if (snapshot.curveControlPoints.any { !it.isFinite() } || snapshot.photoGenerationId <= 0L ||
      snapshot.frameTimestampNs <= 0L || snapshot.frameId <= 0L
    ) return null
    val renderProgress = snapshot.renderProgress.coerceIn(0f, 1f)
    if (renderProgress <= 0f) return null
    val start = snapshot.curveControlPoints.first()
    val end = snapshot.curveControlPoints.last()
    if ((end - start).length() <= 0.001f || (end - snapshot.targetContourPosition).length() > 0.001f) return null

    val photoScalePx = min(layout.photoFrame.widthPx, layout.photoFrame.heightPx)
    if (!photoScalePx.isFinite() || photoScalePx <= 1f) return null
    val flatnessPx = max(0.35f, photoScalePx * 0.0015f)
    val maximumChordPx = max(12f, photoScalePx * 0.045f)
    val parameters = adaptiveTValues(snapshot.curveControlPoints, renderProgress, flatnessPx, maximumChordPx)
    if (parameters.size < 2) return null

    val layers = listOf(
      // R1 three-layer continuous light path (water body -> energy glow -> gold core) sharing one
      // Bezier path and one progress value, as required by the F2 R1 branch contract.
      LayerSpec("energy_glow", 2, photoScalePx * ENERGY_GLOW_HALF_WIDTH_PHOTO_SCALE, ENERGY_GLOW_OPACITY),
      LayerSpec("water_trace", 0, photoScalePx * WATER_TRACE_HALF_WIDTH_PHOTO_SCALE, WATER_TRACE_OPACITY),
      LayerSpec("gold_filament", 1, max(1.25f, photoScalePx * GOLD_TRACE_HALF_WIDTH_PHOTO_SCALE), 0.98f),
    )
    val meshes = layers.map { layer ->
      layer to ribbonVertices(snapshot.curveControlPoints, parameters, renderProgress, layer.halfWidthPx, layout)
    }
    val arrived = snapshot.arrivalReached && snapshot.motionPhase == FishEnergyBranchMotionPhase.ARRIVAL &&
      snapshot.branchProgress >= 0.999f && renderProgress >= 0.999f &&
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
    var dropletCount = 0
    try {
      GLES30.glDisable(GLES30.GL_DEPTH_TEST)
      GLES30.glDepthMask(false)
      GLES30.glEnable(GLES30.GL_BLEND)
      GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
      shader.use()
      shader.setFloat("uProgress", renderProgress)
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
      GLES30.glBindVertexArray(0)

      dropletCount = drawPathDroplets(snapshot, layout, renderProgress, photoScalePx)
      if (dropletCount > 0) {
        layerDrawCalls["path_droplets"] = 1
        drawCalls++
        submittedVertexCount += dropletCount
      }
      if (sparkVertices.isNotEmpty()) {
        shader.use()
        shader.setInt("uLayer", ARRIVAL_SPARK_LAYER)
        shader.setFloat("uOpacity", 0.84f)
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_LINES, sparkFirstVertex, sparkVertices.size / STRIDE_FLOATS)
        GLES30.glBindVertexArray(0)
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
    if (dropletCount <= 0 || !layerDrawCalls.keys.containsAll(REQUIRED_BRANCH_LAYER_IDS - "arrival_spark")) return null
    if (arrived && layerDrawCalls["arrival_spark"] != 1) return null
    val error = GLES30.glGetError()
    check(error == GLES30.GL_NO_ERROR) { "Fish Energy Branch draw failed with GL error 0x" + error.toString(16) }
    val textureId = stageAssets?.texture("A07") ?: 0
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
      branchProgress = snapshot.branchProgress.coerceIn(0f, 1f),
      sourcePositionPx = snapshot.sourcePosition,
      targetPositionPx = snapshot.targetContourPosition,
      anchorErrorPx = snapshot.anchorErrorPx,
      glError = error,
      arrivedAtRealAnchor = arrived,
      layerDrawCalls = layerDrawCalls,
      arrivalSparkDrawn = sparkVertices.isNotEmpty(),
      tessellationSegments = parameters.size - 1,
      receiptSchemaVersion = RECEIPT_SCHEMA_VERSION,
      motionPhase = snapshot.motionPhase,
      renderProgress = renderProgress,
      dropletDrawCount = dropletCount,
    )
  }

  private fun drawPathDroplets(
    snapshot: FishEnergyBranchSnapshot,
    layout: TaskSceneLayoutSnapshot,
    visibleProgress: Float,
    photoScalePx: Float,
  ): Int {
    val shader = dropletProgram ?: return 0
    if (dropletVao == 0 || dropletVbo == 0 || visibleProgress <= 0.01f) return 0
    val assets = stageAssets ?: return 0
    val texture = assets.texture("A07")
    val columnsRows = assets.atlasGrid("A07")
    if (texture == 0 || columnsRows.first <= 0 || columnsRows.second <= 0) return 0
    val count = min(MAX_PATH_DROPLETS, 3)
    val time = snapshot.frameTimestampNs / 1_000_000_000f
    for (i in 0 until count) {
      val phase = fractional(time * 0.48f + i * 0.37f)
      val t = (0.08f + phase * 0.84f) * visibleProgress
      val point = FishEnergyBranchGeometry.cubic(snapshot.curveControlPoints, t) ?: continue
      val offset = i * DROPLET_STRIDE_FLOATS
      dropletFloats[offset] = point.x / layout.surfaceWidthPx.coerceAtLeast(1) * 2f - 1f
      dropletFloats[offset + 1] = 1f - point.y / layout.surfaceHeightPx.coerceAtLeast(1) * 2f
      dropletFloats[offset + 2] = max(4f, photoScalePx * (0.012f + (i % 2) * 0.003f))
      dropletFloats[offset + 3] = 0.56f + (i % 2) * 0.12f
      dropletFloats[offset + 4] = 0f
      dropletFloats[offset + 5] = ((i * 3) + 1).toFloat()
    }
    shader.use()
    shader.setInt("uUseQuad", 0)
    shader.setFloat("uHdrScale", 1f)
    shader.setInt("uTaskVisualDebug", 0)
    shader.setInt("uDirectDisplayLdr", 1)
    shader.setInt("uUseDropletAtlas", 1)
    shader.setInt("uUseSparkleAtlas", 0)
    shader.setInt("uUsePhotoContactMask", 0)
    shader.setInt("uDropletAtlas", 0)
    shader.setInt("uAtlasColumns", columnsRows.first)
    shader.setInt("uAtlasRows", columnsRows.second)
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
    GLES30.glBindVertexArray(dropletVao)
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, dropletVbo)
    val stride = DROPLET_STRIDE_FLOATS * Float.SIZE_BYTES
    GLES30.glBufferSubData(
      GLES30.GL_ARRAY_BUFFER,
      0,
      count * stride,
      GlBufferUtils.toFloatBuffer(dropletFloats.copyOf(count * DROPLET_STRIDE_FLOATS)),
    )
    GLES30.glEnableVertexAttribArray(0)
    GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
    GLES30.glEnableVertexAttribArray(1)
    GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 2 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(2)
    GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 3 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(3)
    GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 4 * Float.SIZE_BYTES)
    GLES30.glEnableVertexAttribArray(4)
    GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, stride, 5 * Float.SIZE_BYTES)
    GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
    GLES30.glBindVertexArray(0)
    GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    assets.markConsumed(
      "A07", "A07_water_droplet_atlas", snapshot.frameId, snapshot.photoGenerationId, snapshot.taskId,
      snapshot.hostInstanceId, snapshot.sessionId, snapshot.layoutRevision, snapshot.replayToken,
      "uDropletAtlas", "orb_energy.droplet_atlas", count.toLong(),
    )
    return count
  }

  fun release() {
    program?.release()
    program = null
    dropletProgram?.release()
    dropletProgram = null
    val vaos = intArrayOf(vao, dropletVao).filter { it != 0 }.toIntArray()
    val vbos = intArrayOf(vbo, dropletVbo).filter { it != 0 }.toIntArray()
    if (vaos.isNotEmpty()) GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
    if (vbos.isNotEmpty()) GLES30.glDeleteBuffers(vbos.size, vbos, 0)
    vao = 0
    vbo = 0
    dropletVao = 0
    dropletVbo = 0
    stageAssets = null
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
      val fade = (BRANCH_SOURCE_ALPHA_FLOOR + (1f - BRANCH_SOURCE_ALPHA_FLOOR) *
        (t / progress).coerceIn(0f, 1f)).coerceIn(0f, 1f)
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
    val radius = photoScalePx * 0.014f
    val vertices = FloatArray(rayCount * 2 * STRIDE_FLOATS)
    for (ray in 0 until rayCount) {
      val angle = ray.toFloat() / rayCount * 2f * PI.toFloat() + 0.13f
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
        vertices[offset + 3] = if (endpoint == 0) 0.92f else 0.12f
        vertices[offset + 4] = 0f
      }
    }
    return vertices
  }

  private fun fractional(value: Float): Float = value - kotlin.math.floor(value)

  internal companion object {
    const val RECEIPT_SCHEMA_VERSION = 2
    const val MAX_ADAPTIVE_SEGMENTS = 256
    internal const val WATER_TRACE_HALF_WIDTH_PHOTO_SCALE = 0.013f
    internal const val WATER_TRACE_OPACITY = 0.96f
    /** R1 middle glow layer: wider than the water body, lower opacity, no neon edge. */
    internal const val ENERGY_GLOW_HALF_WIDTH_PHOTO_SCALE = 0.0205f
    internal const val ENERGY_GLOW_OPACITY = 0.42f
    internal const val GOLD_TRACE_HALF_WIDTH_PHOTO_SCALE = 0.0026f
    internal const val BRANCH_SOURCE_ALPHA_FLOOR = 0.55f
    private const val MAX_SUBDIVISION_DEPTH = 12
    private const val ARRIVAL_SPARK_LAYER = 3
    private const val STRIDE_FLOATS = 5
    private const val DROPLET_STRIDE_FLOATS = 6
    private const val MAX_PATH_DROPLETS = 3
    private const val MAX_BRANCH_ANCHOR_ERROR_PX = 0.5f
    // P1-2: the middle energy_glow layer is drawn (layer 2) but was not part of the
    // required set, so a silent drop of the third layer still produced a valid receipt.
    // Forcing it here makes the draw() gate reject any frame where the glow was not submitted.
    private val REQUIRED_BRANCH_LAYER_IDS = setOf(
      "energy_glow", "water_trace", "gold_filament", "path_droplets", "arrival_spark",
    )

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
        float side = abs(vSide);
        float shimmer = 0.76 + 0.24 * sin(vAlong * 39.0 - uTime * 5.1);
        if (uLayer == 0) {
          float body = exp(-side * side * 2.3);
          float crest = exp(-pow((side - 0.44) / 0.24, 2.0));
          vec3 water = mix(vec3(0.18, 0.77, 0.91), vec3(0.78, 0.98, 1.0), crest * shimmer);
          float alpha = (0.44 * body + 0.32 * crest) * vAlpha * uOpacity;
          fragColor = vec4(water, alpha);
        } else if (uLayer == 1) {
          float strand = exp(-pow(side / 0.60, 2.0));
          float dash = smoothstep(-0.42, 0.30, sin(vAlong * 57.0 - uTime * 6.0));
          float sparkle = 0.70 + 0.30 * sin(vAlong * 103.0 - uTime * 8.0);
          // WATERLIGHT-VISIBILITY: champagne-gold filament raised above the bright cyan scene so
          // the real-mask contour reads as a luminous outline instead of a faint warm line.
          vec3 gold = mix(vec3(1.18, 0.74, 0.28), vec3(1.62, 1.34, 0.86), sparkle);
          float alpha = strand * max(dash, 0.55) * sparkle * vAlpha * uOpacity;
          fragColor = vec4(gold, alpha);
        } else {
          // R1 layer 2: soft energy glow that envelops the water body and falls off naturally,
          // avoiding a hard neon outline while still reading as a continuous direction of travel.
          // WATERLIGHT-VISIBILITY: broaden the translucent envelope and lift its luminance so the
          // arrival reads as a bloom around the gold contour on the bright underwater photo.
          float glowBody = exp(-pow(side / 1.15, 2.0));
          float glowFalloff = 1.0 - smoothstep(0.60, 1.0, vAlong);
          float energy = 0.55 + 0.45 * sin(vAlong * 22.0 - uTime * 3.6);
          vec3 glow = mix(vec3(0.42, 1.02, 0.92), vec3(1.32, 1.18, 0.86), 0.35 + 0.35 * energy);
          float alpha = glowBody * vAlpha * uOpacity * (0.42 + 0.26 * energy) * mix(1.0, glowFalloff, 0.45);
          fragColor = vec4(glow, alpha);
        }
      }
    """.trimIndent()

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
        } else result += t1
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
  }
}
