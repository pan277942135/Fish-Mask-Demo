package com.yujian.fishmasklab.integration.orb.task

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLUtils
import android.util.Log
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.json.JSONArray
import org.json.JSONObject

data class Stage04_05AssetEntry(
  val resourceId: String,
  val assetPath: String,
  val owner: String,
  val consumer: String,
  val resourceType: String,
  val channelFormat: String?,
  val materialSlot: String?,
  val shaderUniform: String?,
  val expectedWidth: Int,
  val expectedHeight: Int,
  val atlasColumns: Int,
  val atlasRows: Int,
)

data class Stage04_05SvgStats(
  val normalizedCenterX: Float,
  val normalizedCenterY: Float,
  val strokeWidth: Float,
  val opacity: Float,
  val pathCount: Int,
)

data class Stage04_05MaterialBindings(
  val energyOrder: List<String>,
  val perimeterOrder: List<String>,
  val energyAlphaCap: Float,
  val perimeterBounds: List<Float>,
  val perimeterCornerRadius: List<Float>,
)

data class Stage04_05AnchorContract(
  val coordinateSpace: String,
  val emitter: String,
  val contact: String,
  val usesReferencePixelConstants: Boolean,
) {
  val isLiveGeometryContract: Boolean
    get() = coordinateSpace == "normalized_reference_canvas_top_left_origin" &&
      emitter == "orb_top_center" &&
      contact == "resolve_live_photo_frame_bottom_center" &&
      !usesReferencePixelConstants
}

data class Stage04_05FrameIdentity(
  val frameId: Long,
  val photoGenerationId: Long,
  val taskId: Long,
  val hostInstanceId: String,
  val sessionId: String,
  val contextEpoch: Long,
  val layoutRevision: Long,
  val replayToken: Long,
)

/** Context-scoped F0.2 resources shared by the existing Stage 04/05 render owners. */
class Stage04_05GpuAssets private constructor(
  val contextEpoch: Long,
  val entries: List<Stage04_05AssetEntry>,
  private val textureIds: Map<String, Int>,
  val energyPathProfiles: Map<String, List<Vec2>>,
  val svgStats: Map<String, Stage04_05SvgStats>,
  internal val svgGeometry: Map<String, CompiledSvgAsset>,
  internal val f2Contracts: F2RuntimeContracts,
  val anchorContract: Stage04_05AnchorContract,
  val materialBindings: Stage04_05MaterialBindings,
  val sourceDecision: JSONObject,
) {
  private data class ConsumptionProgress(
    val shouldRecord: Boolean,
    val firstUse: Boolean,
    val cumulativeDrawCount: Long,
    val firstFrameId: Long,
  )

  private val consumedEntries = HashSet<String>()
  private val drawCounts = HashMap<String, Long>()
  private val firstFrameIds = HashMap<String, Long>()
  private val lastReportedDrawCountBuckets = HashMap<String, Int>()
  private val lock = Any()

  fun texture(resourceId: String, pathHint: String = ""): Int {
    val entry = entries.firstOrNull {
      it.resourceId == resourceId && it.resourceType.startsWith("TEXTURE_") &&
        (pathHint.isBlank() || it.assetPath.contains(pathHint))
    } ?: return 0
    return textureIds[entry.assetPath] ?: 0
  }

  fun atlasGrid(resourceId: String): Pair<Int, Int> {
    val entry = entries.firstOrNull { it.resourceId == resourceId && it.atlasColumns > 0 }
      ?: return 0 to 0
    return entry.atlasColumns to entry.atlasRows
  }

  fun energyPath(resourceId: String): List<Vec2> = energyPathProfiles[resourceId].orEmpty()

  fun energyHalfWidthRatio(resourceId: String): Float {
    val stroke = svgStats["$resourceId|"]?.strokeWidth ?: return 0f
    return (stroke * 0.5f / (941f * 0.238f)).coerceIn(0.001f, 0.12f)
  }

  fun perimeterPhase(resourceId: String): Float =
    svgStats["$resourceId|"]?.normalizedCenterX ?: 0.5f

  fun perimeterCornerBloomScale(resourceId: String): Float {
    val stats = svgStats["$resourceId|"] ?: return 1f
    return (stats.opacity * (0.8f + stats.strokeWidth / 12f)).coerceIn(0.35f, 1.25f)
  }

  fun energyLayerRank(resourceId: String): Int = materialBindings.energyOrder.indexOf(resourceId).let {
    if (it < 0) Int.MAX_VALUE else it
  }

  fun perimeterLayerRank(resourceId: String): Int = materialBindings.perimeterOrder.indexOf(resourceId).let {
    if (it < 0) Int.MAX_VALUE else it
  }

  fun markConsumed(
    resourceId: String,
    pathHint: String,
    frameId: Long,
    photoGenerationId: Long,
    taskId: Long,
    hostInstanceId: String,
    sessionId: String,
    layoutRevision: Long,
    replayToken: Long,
    shaderUniform: String? = null,
    materialSlot: String? = null,
    drawCount: Long = 1L,
  ) {
    val entry = entries.firstOrNull {
      it.resourceId == resourceId && it.assetPath.contains(pathHint)
    } ?: return
    val consumedState = synchronized(lock) {
      val count = (drawCounts[entry.assetPath] ?: 0L) + drawCount.coerceAtLeast(0L)
      drawCounts[entry.assetPath] = count
      val first = consumedEntries.add(entry.assetPath)
      if (first) firstFrameIds[entry.assetPath] = frameId
      val firstFrame = firstFrameIds[entry.assetPath] ?: frameId
      val bucket = if (count > 0L) 63 - java.lang.Long.numberOfLeadingZeros(count) else -1
      val previousBucket = lastReportedDrawCountBuckets[entry.assetPath] ?: Int.MIN_VALUE
      val shouldRecord = first || bucket > previousBucket
      if (shouldRecord) lastReportedDrawCountBuckets[entry.assetPath] = bucket
      ConsumptionProgress(shouldRecord, first, count, firstFrame)
    }
    if (consumedState.shouldRecord) {
      RuntimeBreadcrumbStore.record(
        event = "STAGE04_05_RESOURCE_CONSUMED",
        status = "DRAW_SUBMITTED",
        module = entry.owner,
        photoGenerationId = photoGenerationId,
        taskId = taskId,
        sessionId = sessionId,
        hostInstanceId = hostInstanceId,
        contextEpoch = contextEpoch,
        layoutRevision = layoutRevision,
        replayToken = replayToken,
        metrics = mapOf(
          "resourceId" to entry.resourceId,
          "assetPath" to entry.assetPath,
          "owner" to entry.owner,
          "consumer" to entry.consumer,
          "sourceOwner" to entry.owner,
          "targetOwner" to entry.consumer,
          "resourceType" to entry.resourceType,
          "loadStatus" to "READY",
          "decodedWidth" to entry.expectedWidth,
          "decodedHeight" to entry.expectedHeight,
          "channelFormat" to entry.channelFormat,
          "textureUploadStatus" to if (entry.resourceType.startsWith("TEXTURE_")) "UPLOADED" else "NOT_APPLICABLE",
          "textureId" to textureIds[entry.assetPath],
          "shaderUniform" to (shaderUniform ?: entry.shaderUniform),
          "materialSlot" to (materialSlot ?: entry.materialSlot),
          "contextEpoch" to contextEpoch,
          "frameId" to frameId,
          "firstConsumedFrameId" to consumedState.firstFrameId,
          "drawCount" to consumedState.cumulativeDrawCount,
          "failureReason" to JSONObject.NULL,
        ),
        // The first bind is durable. Later power-of-two count samples remain in the bounded
        // volatile journal so sustained rendering does not synchronously fsync each frame.
        durable = consumedState.firstUse,
      )
    }
  }

  fun resourceEvidenceJson(): JSONObject = JSONObject().apply {
    put("contextEpoch", contextEpoch)
    put("sourceDecision", sourceDecision)
    put("resources", JSONArray().apply {
      for (entry in entries) {
        val consumed = synchronized(lock) { entry.assetPath in consumedEntries }
        val count = synchronized(lock) { drawCounts[entry.assetPath] ?: 0L }
        put(JSONObject().apply {
          put("resourceId", entry.resourceId)
          put("assetPath", entry.assetPath)
          put("owner", entry.owner)
          put("consumer", entry.consumer)
          put("resourceType", entry.resourceType)
          put("loadStatus", "READY")
          put("decodedWidth", entry.expectedWidth)
          put("decodedHeight", entry.expectedHeight)
          put("channelFormat", entry.channelFormat ?: JSONObject.NULL)
          put("textureUploadStatus", if (entry.resourceType.startsWith("TEXTURE_")) "UPLOADED" else "NOT_APPLICABLE")
          put("textureId", textureIds[entry.assetPath] ?: JSONObject.NULL)
          put("shaderUniform", entry.shaderUniform ?: JSONObject.NULL)
          put("materialSlot", entry.materialSlot ?: JSONObject.NULL)
          put("contextEpoch", contextEpoch)
          put("firstConsumedFrameId", if (consumed) synchronized(lock) { firstFrameIds[entry.assetPath] ?: JSONObject.NULL } else JSONObject.NULL)
          put("drawCount", count)
          put("failureReason", JSONObject.NULL)
        })
      }
    })
  }

  fun releaseOnGlThread() {
    val ids = textureIds.values.filter { it != 0 }.toIntArray()
    if (ids.isNotEmpty()) GLES30.glDeleteTextures(ids.size, ids, 0)
  }

  companion object {
    private const val TAG = "Stage0405Assets"
    private const val MANIFEST = "stage04_05_waterlight/manifest.json"

    private data class ParsedEntry(
      val descriptor: Stage04_05AssetEntry,
      val svgStats: Stage04_05SvgStats? = null,
      val svgGeometry: CompiledSvgAsset? = null,
      val json: JSONObject? = null,
    )

    fun load(assetManager: AssetManager, contextEpoch: Long): Stage04_05GpuAssets {
      val uploaded = ArrayList<Int>()
      var currentPath = MANIFEST
      try {
        val manifest = JSONObject(assetManager.open(MANIFEST).bufferedReader().use { it.readText() })
        check(manifest.getString("schemaVersion") == "fish-mask-stage04-05-runtime-v1") {
          "STAGE04_05_MANIFEST_SCHEMA_UNSUPPORTED"
        }
        val parsed = ArrayList<ParsedEntry>()
        val resources = manifest.getJSONArray("resources")
        for (index in 0 until resources.length()) {
          val raw = resources.getJSONObject(index)
          val descriptor = Stage04_05AssetEntry(
            resourceId = raw.getString("resourceId"),
            assetPath = "stage04_05_waterlight/" + raw.getString("assetPath"),
            owner = raw.getString("owner"),
            consumer = raw.getString("consumer"),
            resourceType = raw.getString("resourceType"),
            channelFormat = raw.optNullableString("channelFormat"),
            materialSlot = raw.optNullableString("materialSlot"),
            shaderUniform = raw.optNullableString("shaderUniform"),
            expectedWidth = raw.optInt("expectedWidth", 0),
            expectedHeight = raw.optInt("expectedHeight", 0),
            atlasColumns = raw.optJSONArray("atlasGrid")?.optInt(0, 0) ?: 0,
            atlasRows = raw.optJSONArray("atlasGrid")?.optInt(1, 0) ?: 0,
          )
          currentPath = descriptor.assetPath
          val bytes = assetManager.open(descriptor.assetPath).use { it.readBytes() }
          check(bytes.isNotEmpty()) { "STAGE04_05_ASSET_EMPTY:" + descriptor.assetPath }
          val json = if (descriptor.resourceType.startsWith("JSON_")) {
            JSONObject(bytes.toString(Charsets.UTF_8))
          } else null
          val svgGeometry = if (descriptor.resourceType == "SVG_GEOMETRY") {
            Stage04_05SvgPathCompiler.compile(bytes.toString(Charsets.UTF_8))
          } else null
          val svgStats = svgGeometry?.let(::svgStats)
          parsed += ParsedEntry(descriptor, svgStats, svgGeometry, json)
          if (descriptor.resourceType.startsWith("TEXTURE_")) {
            uploaded += uploadTexture(bytes, descriptor)
          }
        }
        val entries = parsed.map { it.descriptor }
        val textures = entries.filter { it.resourceType.startsWith("TEXTURE_") }
        check(textures.size == 23) { "STAGE04_05_TEXTURE_SET_INCOMPLETE:" + textures.size }
        val textureIds = LinkedHashMap<String, Int>()
        var textureIndex = 0
        entries.filter { it.resourceType.startsWith("TEXTURE_") }.forEach {
          textureIds[it.assetPath] = uploaded[textureIndex++]
        }
        val sourceDecision = manifest.getJSONObject("sourceDecision")
        validateRequiredResources(entries, sourceDecision)
        val materialA15 = parsed.first { it.descriptor.resourceId == "A15" }.json
          ?: error("STAGE04_05_A15_CONFIG_INVALID")
        val materialB18 = parsed.first { it.descriptor.resourceId == "B18" }.json
          ?: error("STAGE04_05_B18_CONFIG_INVALID")
        val f2Contracts = F2RuntimeContracts.parse(
          parsed.first { it.descriptor.resourceId == "F2_MESH_GEOMETRY" }.json ?: error("F2_MESH_CONTRACT_MISSING"),
          parsed.first { it.descriptor.resourceId == "F2_SHADER_MATERIAL" }.json ?: error("F2_SHADER_CONTRACT_MISSING"),
          parsed.first { it.descriptor.resourceId == "F2_LAYER_COMPOSITE" }.json ?: error("F2_COMPOSITE_CONTRACT_MISSING"),
          parsed.first { it.descriptor.resourceId == "F2_MOTION_CURVE" }.json ?: error("F2_MOTION_CONTRACT_MISSING"),
        )
        f2Contracts.meshSpecs.forEach { spec ->
          val descriptor = entries.singleOrNull { it.assetPath == spec.sourcePath && it.resourceType == "SVG_GEOMETRY" }
            ?: error("F2_SOURCE_GEOMETRY_RESOURCE_MISSING:${spec.assetId}")
          val geometry = parsed.single { it.descriptor == descriptor }.svgGeometry
            ?: error("F2_SOURCE_GEOMETRY_PARSE_MISSING:${spec.assetId}")
          val sourcePath = geometry.paths.singleOrNull { it.pathId == spec.sourcePathId }
            ?: error("F2_SOURCE_PATH_ID_MISMATCH:${spec.assetId}")
          RuntimeBreadcrumbStore.record(
            event = "SVG_PATH_COMPILED",
            status = "SOURCE_PATH_COMPILED",
            module = "Stage04_05SvgPathCompiler",
            contextEpoch = contextEpoch,
            durable = true,
            metrics = mapOf(
              "sessionIdentity" to "NO_SESSION_COMPILE_TIME",
              "timestampMonotonicMs" to android.os.SystemClock.elapsedRealtime(),
              "sourceAssetId" to spec.assetId,
              "sourcePathId" to spec.sourcePathId,
              "sourcePath" to spec.sourcePath,
              "sourceRevision" to spec.sourceRevision,
              "sourceGeometryFingerprint" to geometry.geometryFingerprint,
              "viewBox" to listOf(geometry.viewBox.minX, geometry.viewBox.minY, geometry.viewBox.width, geometry.viewBox.height),
              "sourceCommandLength" to sourcePath.sourceCommands.length,
              "sourceControlPointCount" to sourcePath.originalControlPoints.size,
              "curveSegmentCount" to sourcePath.sourceSegments.size,
              "closed" to sourcePath.closed,
              "transform" to sourcePath.sourceTransform,
            ),
          )
        }
        val a01 = parsed.first { it.descriptor.resourceId == "A01" }.json
          ?: error("STAGE04_05_A01_CONFIG_INVALID")
        val anchorContract = Stage04_05AnchorContract(
          coordinateSpace = a01.getString("coordinate_space"),
          emitter = a01.getString("emitter"),
          contact = a01.getString("contact"),
          usesReferencePixelConstants = a01.optBoolean("pixel_constants_for_runtime", true),
        )
        check(anchorContract.isLiveGeometryContract) { "STAGE04_05_A01_STATIC_ANCHOR_CONTRACT_FORBIDDEN" }
        val b01 = parsed.first { it.descriptor.resourceId == "B01" && it.json != null }.json!!
        val materialBindings = Stage04_05MaterialBindings(
          energyOrder = materialA15.getJSONArray("layers_back_to_front").toStringList { it.getString("id") },
          perimeterOrder = materialB18.getJSONArray("layers_back_to_front").toStringList { it.getString("id") },
          energyAlphaCap = materialA15.optDouble("alpha_cap", 0.82).toFloat().coerceIn(0.1f, 0.82f),
          perimeterBounds = b01.getJSONArray("bounds").toFloatList(),
          perimeterCornerRadius = b01.getJSONArray("corner_radius").toFloatList(),
        )
        val result = Stage04_05GpuAssets(
          contextEpoch = contextEpoch,
          entries = entries,
          textureIds = textureIds,
          energyPathProfiles = parseEnergyPaths(parsed),
          svgStats = parsed.mapNotNull { item ->
            item.svgStats?.let { item.descriptor.resourceId + "|" to it }
          }.toMap(),
          svgGeometry = parsed.mapNotNull { item ->
            item.svgGeometry?.let { item.descriptor.resourceId to it }
          }.toMap(),
          f2Contracts = f2Contracts,
          anchorContract = anchorContract,
          materialBindings = materialBindings,
          sourceDecision = sourceDecision,
        )
        RuntimeBreadcrumbStore.record(
          event = "STAGE04_05_ASSETS_LOADED",
          status = "READY",
          module = "Tab2WaterWorldSceneRenderer",
          contextEpoch = contextEpoch,
          durable = true,
          metrics = mapOf(
            "resourceFiles" to entries.size,
            "resourceIds" to entries.map { it.resourceId }.distinct().size,
            "textureCount" to textures.size,
            "energyPathIds" to result.energyPathProfiles.keys,
            "sourceDecision" to sourceDecision,
          ),
        )
        return result
      } catch (failure: Exception) {
        if (uploaded.isNotEmpty()) GLES30.glDeleteTextures(uploaded.size, uploaded.toIntArray(), 0)
        val reason = failure.message?.replace('\n', ' ') ?: failure.javaClass.simpleName
        Log.e(TAG, "STAGE04_05_ASSET_LOAD_FAILED path=" + currentPath + " reason=" + reason, failure)
        RuntimeBreadcrumbStore.record(
          event = "ASSET_LOAD_FAILED",
          status = "FAILED",
          module = "Stage04_05GpuAssets",
          errorCode = "STAGE04_05_ASSET_LOAD_FAILED",
          contextEpoch = contextEpoch,
          metrics = mapOf("assetPath" to currentPath, "failureReason" to reason),
        )
        throw IllegalStateException("STAGE04_05_ASSET_LOAD_FAILED:" + currentPath + ":" + reason, failure)
      }
    }

    private fun validateRequiredResources(entries: List<Stage04_05AssetEntry>, decision: JSONObject) {
      val ids = entries.map { it.resourceId }.toSet()
      val expected = (1..15).map { "A" + it.toString().padStart(2, '0') } +
        (1..18).map { "B" + it.toString().padStart(2, '0') }
      check(ids.containsAll(expected)) { "STAGE04_05_RESOURCE_ID_GAP:" + (expected - ids).joinToString(",") }
      check(decision.optString("fishPath") == "LIVE_CONTOUR_DERIVED") { "STAGE04_05_FISH_PATH_SOURCE_INVALID" }
      check(decision.optString("r06").contains("UNRESOLVED")) { "STAGE04_05_R06_PROVENANCE_INVALID" }
      check(decision.optString("B05B06").contains("PERIMETER_ONLY")) { "STAGE04_05_B05_B06_ROLE_INVALID" }
      check(decision.optString("referenceImages").contains("NOT_PACKAGED")) { "STAGE04_05_REFERENCE_RUNTIME_ASSET_FORBIDDEN" }
    }

    private fun parseEnergyPaths(parsed: List<ParsedEntry>): Map<String, List<Vec2>> {
      val config = parsed.first { it.descriptor.resourceId == "A14" && it.descriptor.resourceType == "JSON_PATHS" }
        .json ?: error("STAGE04_05_A14_PATH_JSON_INVALID")
      val paths = config.getJSONObject("paths")
      val mainSegments = paths.getJSONObject("A02").getJSONArray("cubic_segments_normalized")
      val startY = mainSegments.getJSONArray(0).getJSONArray(0).getDouble(1).toFloat()
      val last = mainSegments.getJSONArray(mainSegments.length() - 1).getJSONArray(3)
      val endY = last.getDouble(1).toFloat()
      val canvasWidth = config.getJSONArray("canvas_px").getDouble(0).toFloat()
      val referenceOrbDiameter = canvasWidth * 0.238f
      return listOf("A02", "A03", "A04", "A05").associateWith { id ->
        val segments = paths.getJSONObject(id).getJSONArray("cubic_segments_normalized")
        val output = ArrayList<Vec2>()
        val count = minOf(segments.length(), if (id == "A05") 2 else segments.length())
        for (segmentIndex in 0 until count) {
          val segment = segments.getJSONArray(segmentIndex)
          for (sampleIndex in 0..4) {
            if (segmentIndex > 0 && sampleIndex == 0) continue
            val t = sampleIndex / 4f
            val p0 = segment.getJSONArray(0)
            val p1 = segment.getJSONArray(1)
            val p2 = segment.getJSONArray(2)
            val p3 = segment.getJSONArray(3)
            val one = 1f - t
            val x = one * one * one * p0.getDouble(0).toFloat() +
              3f * one * one * t * p1.getDouble(0).toFloat() +
              3f * one * t * t * p2.getDouble(0).toFloat() +
              t * t * t * p3.getDouble(0).toFloat()
            val y = one * one * one * p0.getDouble(1).toFloat() +
              3f * one * one * t * p1.getDouble(1).toFloat() +
              3f * one * t * t * p2.getDouble(1).toFloat() +
              t * t * t * p3.getDouble(1).toFloat()
            output += Vec2((x - 0.5f) * canvasWidth / referenceOrbDiameter, (startY - y) / (startY - endY))
          }
        }
        output
      }
    }

    private fun svgStats(geometry: CompiledSvgAsset): Stage04_05SvgStats {
      val paths = geometry.paths
      val points = paths.flatMap { it.originalControlPoints }
      val x = if (points.isEmpty()) geometry.viewBox.width * 0.5f else points.map { it.x }.average().toFloat()
      val y = if (points.isEmpty()) geometry.viewBox.height * 0.5f else points.map { it.y }.average().toFloat()
      val width = geometry.viewBox.width.coerceAtLeast(1f)
      val height = geometry.viewBox.height.coerceAtLeast(1f)
      val stroke = paths.maxOfOrNull { it.strokeWidth } ?: 1f
      val opacity = paths.map { it.opacity }.average().toFloat()
      return Stage04_05SvgStats(
        ((x - geometry.viewBox.minX) / width).coerceIn(0f, 1f),
        ((y - geometry.viewBox.minY) / height).coerceIn(0f, 1f),
        stroke,
        opacity,
        paths.size,
      )
    }

    private fun uploadTexture(bytes: ByteArray, entry: Stage04_05AssetEntry): Int {
      val options = BitmapFactory.Options().apply {
        inScaled = false
        inPreferredConfig = Bitmap.Config.ARGB_8888
        inPremultiplied = false
      }
      val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        ?: error("STAGE04_05_PNG_DECODE_FAILED:" + entry.assetPath)
      try {
        check(bitmap.width == entry.expectedWidth && bitmap.height == entry.expectedHeight) {
          "STAGE04_05_TEXTURE_DIMENSION_MISMATCH:" + entry.assetPath + ":" +
            bitmap.width + "x" + bitmap.height + "!=" + entry.expectedWidth + "x" + entry.expectedHeight
        }
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val id = ids[0]
        check(id != 0) { "STAGE04_05_TEXTURE_ALLOCATION_FAILED:" + entry.assetPath }
        try {
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
          GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
          GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
          GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
          GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
          GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
          if (entry.resourceType == "TEXTURE_R8") {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val buffer = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder())
            pixels.forEach { buffer.put(((it shr 16) and 0xff).toByte()) }
            buffer.position(0)
            GLES30.glTexImage2D(
              GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R8, bitmap.width, bitmap.height, 0,
              GLES30.GL_RED, GLES30.GL_UNSIGNED_BYTE, buffer,
            )
          } else {
            check(entry.resourceType == "TEXTURE_RGBA8") { "STAGE04_05_TEXTURE_FORMAT_UNSUPPORTED:" + entry.resourceType }
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
          }
          val error = GLES30.glGetError()
          check(error == GLES30.GL_NO_ERROR) { "STAGE04_05_TEXTURE_UPLOAD_GL_ERROR_0x" + error.toString(16) }
          return id
        } catch (failure: Throwable) {
          GLES30.glDeleteTextures(1, intArrayOf(id), 0)
          throw failure
        } finally {
          GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
          GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4)
        }
      } finally {
        bitmap.recycle()
      }
    }

    private fun JSONObject.optNullableString(key: String): String? =
      if (isNull(key)) null else optString(key).takeIf(String::isNotBlank)

    private fun JSONArray.toStringList(mapper: (JSONObject) -> String): List<String> =
      (0 until length()).map { mapper(getJSONObject(it)) }

    private fun JSONArray.toFloatList(): List<Float> = (0 until length()).map { getDouble(it).toFloat() }
  }
}
