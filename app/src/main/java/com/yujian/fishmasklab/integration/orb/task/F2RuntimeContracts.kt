package com.yujian.fishmasklab.integration.orb.task

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.sin

internal data class F2MeshSpec(
  val assetId: String,
  val sourcePath: String,
  val sourcePathId: String,
  val sourceRevision: String,
  val logicalSide: String,
  val materialId: String,
  val materialLayer: Int,
  val coverageTexture: String,
  val coverageAnchorMode: String,
  val coverageLaneOffsetTexturePx: Float,
  val baseWidthPhotoW: Float,
  val widthVariation: Float,
  val widthProfile: List<Float>,
  val endTaper: Float,
  val motionProfileId: String,
)

internal data class F2CoverageShaderMapping(
  val laneOffsetTexturePx: Float,
)

internal fun F2MeshSpec.coverageShaderMapping(textureWidthPx: Float, textureHeightPx: Float): F2CoverageShaderMapping {
  check(textureWidthPx.isFinite() && textureWidthPx > 0f && textureHeightPx.isFinite() && textureHeightPx > 0f) {
    "F2_COVERAGE_TEXTURE_SIZE_INVALID"
  }
  check(coverageLaneOffsetTexturePx.isFinite() && coverageLaneOffsetTexturePx in 0f..16f) {
    "F2_COVERAGE_LANE_OFFSET_INVALID:$assetId"
  }
  return F2CoverageShaderMapping(
    laneOffsetTexturePx = coverageLaneOffsetTexturePx,
  )
}

/** Maps B15 through the logical photo-edge anchor and this mesh's own normal/cross-section. */
internal fun F2MeshSpec.coverageTextureUv(
  logicalEdgePhotoUv: Vec2,
  outwardNormalTopLeft: Vec2,
  crossSectionU: Float,
  meshWidthPx: Float,
  photoWidthPx: Float,
  photoHeightPx: Float,
  frameScaleX: Float,
  frameScaleY: Float,
  textureWidthPx: Float,
  textureHeightPx: Float,
  logicalEdgeOutwardNormalTopLeft: Vec2 = outwardNormalTopLeft,
  dynamicWidthScale: Float = 1f,
): Vec2 {
  check(logicalEdgePhotoUv.isFinite() && outwardNormalTopLeft.isFinite() && logicalEdgeOutwardNormalTopLeft.isFinite()) {
    "F2_COVERAGE_ANCHOR_NONFINITE:$assetId"
  }
  check(crossSectionU.isFinite() && crossSectionU in 0f..1f && meshWidthPx.isFinite() && meshWidthPx >= 0f) {
    "F2_COVERAGE_CROSS_SECTION_INVALID:$assetId"
  }
  check(photoWidthPx.isFinite() && photoWidthPx > 0f && photoHeightPx.isFinite() && photoHeightPx > 0f &&
    frameScaleX.isFinite() && frameScaleX in 0f..1f && frameScaleY.isFinite() && frameScaleY in 0f..1f &&
    textureWidthPx.isFinite() && textureWidthPx > 0f && textureHeightPx.isFinite() && textureHeightPx > 0f &&
    dynamicWidthScale.isFinite() && dynamicWidthScale in 0.25f..4f) {
    "F2_COVERAGE_FRAME_MAPPING_INVALID:$assetId"
  }
  val offsetPx = (crossSectionU - 0.5f) * meshWidthPx * dynamicWidthScale
  val photoUv = Vec2(
    logicalEdgePhotoUv.x + outwardNormalTopLeft.x * offsetPx / photoWidthPx,
    logicalEdgePhotoUv.y + outwardNormalTopLeft.y * offsetPx / photoHeightPx,
  )
  val baseUv = Vec2(
    0.5f + (photoUv.x - 0.5f) * frameScaleX,
    0.5f + (photoUv.y - 0.5f) * frameScaleY,
  )
  val textureNormal = Vec2(
    logicalEdgeOutwardNormalTopLeft.x * frameScaleX * textureWidthPx / photoWidthPx,
    logicalEdgeOutwardNormalTopLeft.y * frameScaleY * textureHeightPx / photoHeightPx,
  ).normalized()
  val laneOffset = coverageShaderMapping(textureWidthPx, textureHeightPx).laneOffsetTexturePx
  return Vec2(
    baseUv.x - textureNormal.x * laneOffset / textureWidthPx,
    baseUv.y - textureNormal.y * laneOffset / textureHeightPx,
  )
}

internal data class F2MaterialSpec(
  val materialId: String,
  val layer: Int,
  val displayAlbedoSrgb: List<Float>,
  val sourceTextureMix: Float,
  val baseAlpha: Float,
  val alphaMax: Float,
  val coverageTexture: String,
  val flowContribution: Float,
  val normalContribution: Float,
  val fresnelF0: Float,
  val refractionScalePxAtPhotoW918: Float,
  val lutContribution: Float,
)

internal data class F2OpticalProfile(
  val bodyInnerFadeEndU: Float,
  val bodyOuterFadeStartU: Float,
  val bodyEdgeFloor: Float,
  val edgeCenterAbsU: Float,
  val edgeWidthAbsU: Float,
  val edgeViewCosineAtEdge: Float,
  val edgeFresnelGain: Float,
  val edgeNormalSpecularPower: Float,
  val edgeNormalSpecularGain: Float,
  val edgeHighlightAlphaGain: Float,
  val edgeSpecularEmissionGain: Float,
  val edgeMaximumContribution: Float,
  val edgeArcPulseCycles: Float,
  val edgeArcPulseRadiansPerSecond: Float,
  val edgeArcPulseMinimum: Float,
  val edgeArcPulsePower: Float,
  val normalMapRefractionGain: Float,
  val facetToleranceLow: Float,
  val facetToleranceHigh: Float,
  val flowUvTravelPerSecond: Float,
  val flowPulseRadiansPerSecond: Float,
  val flowCrestRadiansPerSecond: Float,
  val vertexOscillationScale: Float,
  val displacementPhotoW: Float,
) {
  fun isValid(): Boolean =
    bodyInnerFadeEndU in 0.02f..0.35f && bodyOuterFadeStartU in 0.55f..0.98f &&
      bodyInnerFadeEndU < bodyOuterFadeStartU && bodyEdgeFloor in 0f..0.15f &&
      edgeCenterAbsU in 0.5f..0.95f && edgeWidthAbsU in 0.05f..0.4f &&
      edgeViewCosineAtEdge in 0.05f..0.8f && edgeFresnelGain in 0f..8f &&
      edgeNormalSpecularPower in 1f..24f && edgeNormalSpecularGain in 0f..1f &&
      edgeHighlightAlphaGain in 0f..0.6f && edgeSpecularEmissionGain in 0f..0.5f &&
      normalMapRefractionGain in 0f..2f &&
      facetToleranceLow in 0f..0.95f && facetToleranceHigh in 0.1f..1f &&
      facetToleranceLow < facetToleranceHigh &&
      edgeMaximumContribution in 0f..1f && edgeArcPulseCycles in 0.25f..6f &&
      edgeArcPulseRadiansPerSecond in 0.1f..6f && edgeArcPulseMinimum in 0f..0.25f &&
      edgeArcPulsePower in 1f..8f && flowUvTravelPerSecond in 0f..0.5f &&
      flowPulseRadiansPerSecond in 0.5f..12f && flowCrestRadiansPerSecond in 0.5f..12f &&
      vertexOscillationScale in 0.5f..3f && displacementPhotoW in 0.001f..0.012f
}

internal data class F2BoundedEmissionProfile(
  val p05EmeraldGain: Float,
  val p06GoldGain: Float,
  val p05EmeraldDisplaySrgb: List<Float>,
  val p06GoldDisplaySrgb: List<Float>,
  val crossSectionSigma: Float,
  val centerTravel: Float,
  val emeraldArcCycles: Float,
  val goldArcCycles: Float,
  val emeraldTravelRadiansPerSecond: Float,
  val goldTravelRadiansPerSecond: Float,
  val flowFloor: Float,
  val goldSegmentFloor: Float,
  val cornerSparkleSizePhotoWByAssetId: Map<String, Float>,
  val cornerSparkleAtlasCellByAssetId: Map<String, Int>,
  val sideGlintSizePhotoW: Float,
) {
  fun isValid(): Boolean =
    p05EmeraldGain.isFinite() && p05EmeraldGain in 0f..0.50f &&
      p06GoldGain.isFinite() && p06GoldGain in 0f..0.55f &&
      p05EmeraldDisplaySrgb.size == 3 && p05EmeraldDisplaySrgb.all { it.isFinite() && it in 0f..1f } &&
      p06GoldDisplaySrgb.size == 3 && p06GoldDisplaySrgb.all { it.isFinite() && it in 0f..1f } &&
      crossSectionSigma.isFinite() && crossSectionSigma in 0.08f..0.50f &&
      centerTravel.isFinite() && centerTravel in 0.05f..0.32f &&
      emeraldArcCycles.isFinite() && emeraldArcCycles in 1f..8f &&
      goldArcCycles.isFinite() && goldArcCycles in 1f..8f &&
      emeraldTravelRadiansPerSecond.isFinite() && emeraldTravelRadiansPerSecond in 0.5f..6f &&
      goldTravelRadiansPerSecond.isFinite() && goldTravelRadiansPerSecond in 0.5f..6f &&
      flowFloor.isFinite() && flowFloor in 0f..0.8f &&
      goldSegmentFloor.isFinite() && goldSegmentFloor in 0f..0.6f &&
      cornerSparkleSizePhotoWByAssetId.keys == setOf("B07", "B08", "B09", "B10") &&
      cornerSparkleSizePhotoWByAssetId.values.all { it.isFinite() && it in 0.02f..0.08f } &&
      cornerSparkleAtlasCellByAssetId.keys == setOf("B07", "B08", "B09", "B10") &&
      cornerSparkleAtlasCellByAssetId.values.all { it in 0..15 } &&
      sideGlintSizePhotoW.isFinite() && sideGlintSizePhotoW in 0.02f..0.08f
}

internal data class F2ReferenceFrame(
  val minX: Float,
  val minY: Float,
  val maxX: Float,
  val maxY: Float,
  val cornerRadius: Float,
  val canvasMinX: Float = 0f,
  val canvasMinY: Float = 0f,
  val canvasWidth: Float = 1000f,
  val canvasHeight: Float = 1200f,
) {
  val width: Float get() = maxX - minX
  val height: Float get() = maxY - minY
}

internal data class F2RuntimeContracts(
  val meshSpecs: List<F2MeshSpec>,
  val referenceFrame: F2ReferenceFrame,
  val adaptiveErrorTargetPx: Float,
  val maximumSamplesPerPath: Int,
  val materials: Map<String, F2MaterialSpec>,
  val opticalProfile: F2OpticalProfile,
  val boundedEmission: F2BoundedEmissionProfile,
  val textureCoordinateSpaces: Map<String, String>,
  val coverageFrameScaleX: Float,
  val coverageFrameScaleY: Float,
  val coverageTextureWidthPx: Float,
  val coverageTextureHeightPx: Float,
  val compositeOrder: List<String>,
  val photoEdgeCue: F2PhotoEdgeCueProfile,
  val motion: F2MotionCurveProfile,
  val spatialRibbonMotionProfiles: Map<String, F2SpatialRibbonMotionProfile>,
  val postPropagationVisibility: F2PostPropagationVisibilityProfile,
) {
  companion object {
    fun parse(mesh: JSONObject, material: JSONObject, composite: JSONObject, motion: JSONObject): F2RuntimeContracts {
      check(mesh.optString("schemaVersion") == "fish-mask-f2-mesh-geometry-v2.2") { "F2_MESH_CONTRACT_SCHEMA_UNSUPPORTED" }
      check(material.optString("schemaVersion") == "fish-mask-f2-shader-material-v2.2") { "F2_SHADER_CONTRACT_SCHEMA_UNSUPPORTED" }
      check(material.optString("alphaConvention") == "PREMULTIPLIED_BODY_PLUS_BOUNDED_LOCAL_EMISSION" &&
        material.optString("blendMode") == "ONE,ONE_MINUS_SRC_ALPHA"
      ) { "F2_MATERIAL_ALPHA_BLEND_CONTRACT_INVALID" }
      check(material.optString("f2DirectDisplayOutput").contains("premultiply the water body")) {
        "F2_DISPLAY_COLOR_SPACE_CONTRACT_INVALID"
      }
      check(composite.optString("schemaVersion") == "fish-mask-f2-layer-composite-v1.3") { "F2_COMPOSITE_CONTRACT_SCHEMA_UNSUPPORTED" }
      check(composite.optString("alphaConvention") == material.optString("alphaConvention") &&
        composite.optString("blendMode") == material.optString("blendMode") &&
        composite.optString("legacyBlendModeRestoredAfterF2Mesh") == "SRC_ALPHA,ONE_MINUS_SRC_ALPHA"
      ) { "F2_COMPOSITE_ALPHA_BLEND_CONTRACT_INVALID" }
      check(motion.optString("schemaVersion") == "fish-mask-f2-motion-curve-v1.8") { "F2_MOTION_CONTRACT_SCHEMA_UNSUPPORTED" }

      val reference = mesh.getJSONObject("referenceFrame")
      val bounds = reference.getJSONArray("photoBounds").floatList()
      check(bounds.size == 4 && bounds[2] > bounds[0] && bounds[3] > bounds[1]) { "F2_REFERENCE_FRAME_INVALID" }
      val canvas = reference.getJSONArray("viewBox").floatList()
      check(canvas.size == 4 && canvas[2] > 0f && canvas[3] > 0f) { "F2_REFERENCE_VIEWBOX_INVALID" }
      val geometry = mesh.getJSONObject("mapping")
      check(geometry.optBoolean("visualVerticesProjectedBackToLogicalPath", true).not()) { "F2_SHARED_PATH_PROJECTION_FORBIDDEN" }
      check(geometry.optString("logicalProjectionPurpose") == "activation_arc_only") { "F2_LOGICAL_PATH_ROLE_INVALID" }
      val specs = mesh.getJSONArray("paths").mapObjects { raw ->
        val laneOffsetPx = raw.getDouble("coverageLaneOffsetTexturePx").toFloat()
        check(laneOffsetPx.isFinite() && laneOffsetPx in 0f..16f) {
          "F2_COVERAGE_LANE_MAPPING_INVALID:${raw.optString("assetId")}"
        }
        F2MeshSpec(
          assetId = raw.getString("assetId"),
          sourcePath = raw.getString("sourcePath"),
          sourcePathId = raw.getString("sourcePathId"),
          sourceRevision = raw.getString("sourceRevision"),
          logicalSide = raw.getString("logicalSide"),
          materialId = raw.getString("materialId"),
          materialLayer = raw.getInt("materialLayer"),
          coverageTexture = raw.getString("coverageTexture"),
          coverageAnchorMode = raw.getString("coverageAnchorMode"),
          coverageLaneOffsetTexturePx = laneOffsetPx,
          baseWidthPhotoW = raw.getDouble("baseWidthPhotoW").toFloat(),
          widthVariation = raw.getDouble("widthVariation").toFloat(),
          widthProfile = raw.getJSONArray("widthProfile").floatList(),
          endTaper = raw.getDouble("endTaper").toFloat(),
          motionProfileId = raw.getString("motionProfileId"),
        )
      }
      check(specs.map { it.assetId }.toSet() == (2..10).map { "B" + it.toString().padStart(2, '0') }.toSet()) {
        "F2_INDEPENDENT_MESH_ASSET_SET_INVALID"
      }
      check(specs.all { it.baseWidthPhotoW > 0f && it.baseWidthPhotoW <= 0.04f && it.materialLayer in 0..2 }) {
        "F2_MESH_SPEC_RANGE_INVALID"
      }
      check(specs.all { spec ->
        when (spec.coverageTexture) {
          "EVENT_ACTIVATED_MESH" -> spec.coverageAnchorMode == "EVENT_ACTIVATED_MESH"
          else -> spec.coverageAnchorMode in setOf("LOGICAL_EDGE_ARC", "INDEPENDENT_MESH_CENTERLINE")
        }
      }) { "F2_COVERAGE_ANCHOR_MODE_INVALID" }
      check(specs.all { spec ->
        spec.widthVariation.isFinite() && spec.widthVariation in 0f..1f &&
          spec.widthProfile.size in 3..33 && spec.widthProfile.all { it.isFinite() && it in 0.2f..1.8f }
      }) { "F2_WIDTH_PROFILE_INVALID" }
      val mats = material.getJSONObject("materials")
      val materials = mats.keys().asSequence().associateWith { id ->
        val raw = mats.getJSONObject(id)
        F2MaterialSpec(
          materialId = id,
          layer = raw.getInt("layer"),
          displayAlbedoSrgb = raw.getJSONArray("displayAlbedoSrgb").floatList(),
          sourceTextureMix = raw.getDouble("sourceTextureMix").toFloat(),
          baseAlpha = raw.getDouble("baseAlpha").toFloat(),
          alphaMax = raw.getDouble("alphaMax").toFloat(),
          coverageTexture = raw.getString("coverageTexture"),
          flowContribution = raw.getDouble("flowContribution").toFloat(),
          normalContribution = raw.getDouble("normalContribution").toFloat(),
          fresnelF0 = raw.getDouble("fresnelF0").toFloat(),
          refractionScalePxAtPhotoW918 = raw.getDouble("refractionScalePxAtPhotoW918").toFloat(),
          lutContribution = raw.getDouble("lutContribution").toFloat(),
        )
      }
      check(materials.values.all { spec ->
        spec.displayAlbedoSrgb.size == 3 && spec.displayAlbedoSrgb.all { it.isFinite() && it in 0f..1f } &&
          spec.sourceTextureMix.isFinite() && spec.sourceTextureMix in 0f..1f
      }) { "F2_DISPLAY_MATERIAL_COLOR_INVALID" }
      check(materials.values.all { spec ->
        val frozenLayerCap = when (spec.layer) {
          0 -> PerimeterWaterLightMaterial.FROZEN_CAP_L1_ALPHA
          1 -> PerimeterWaterLightMaterial.FROZEN_CAP_L2_ALPHA
          2 -> PerimeterWaterLightMaterial.FROZEN_CAP_L3_ALPHA
          else -> 0f
        }
        val f2BaseAlphaRange = when (spec.layer) {
          0 -> 0.12f..0.35f
          1 -> 0.12f..0.30f
          2 -> 0.08f..0.22f
          else -> 1f..0f
        }
        spec.baseAlpha.isFinite() && spec.baseAlpha in f2BaseAlphaRange &&
          spec.alphaMax.isFinite() && spec.baseAlpha <= spec.alphaMax && spec.alphaMax <= frozenLayerCap &&
          spec.refractionScalePxAtPhotoW918.isFinite() && spec.refractionScalePxAtPhotoW918 in 0.6f..2.5f
      }) { "F2_MATERIAL_ALPHA_PROFILE_INVALID" }
      val optical = material.getJSONObject("opticalProfile")
      val bodyCrossSection = optical.getJSONObject("bodyCrossSection")
      val edge = optical.getJSONObject("crossSectionEdge")
      val flow = optical.getJSONObject("continuousFlow")
      val opticalProfile = F2OpticalProfile(
        bodyInnerFadeEndU = bodyCrossSection.getDouble("innerFadeEndU").toFloat(),
        bodyOuterFadeStartU = bodyCrossSection.getDouble("outerFadeStartU").toFloat(),
        bodyEdgeFloor = bodyCrossSection.getDouble("edgeBodyFloor").toFloat(),
        edgeCenterAbsU = edge.getDouble("centerAbsU").toFloat(),
        edgeWidthAbsU = edge.getDouble("widthAbsU").toFloat(),
        edgeViewCosineAtEdge = edge.getDouble("viewCosineAtEdge").toFloat(),
        edgeFresnelGain = edge.getDouble("fresnelGain").toFloat(),
        edgeNormalSpecularPower = edge.getDouble("normalSpecularPower").toFloat(),
        edgeNormalSpecularGain = edge.getDouble("normalSpecularGain").toFloat(),
        edgeHighlightAlphaGain = edge.getDouble("highlightAlphaGain").toFloat(),
        edgeSpecularEmissionGain = edge.getDouble("specularEmissionGain").toFloat(),
        edgeMaximumContribution = edge.getDouble("maximumContribution").toFloat(),
        edgeArcPulseCycles = edge.getDouble("arcPulseCycles").toFloat(),
        edgeArcPulseRadiansPerSecond = edge.getDouble("arcPulseRadiansPerSecond").toFloat(),
        edgeArcPulseMinimum = edge.getDouble("arcPulseMinimum").toFloat(),
        edgeArcPulsePower = edge.getDouble("arcPulsePower").toFloat(),
        normalMapRefractionGain = optical.getJSONObject("localRefraction").getDouble("normalOffsetGain").toFloat(),
        facetToleranceLow = optical.getJSONObject("localRefraction").getDouble("facetToleranceLow").toFloat(),
        facetToleranceHigh = optical.getJSONObject("localRefraction").getDouble("facetToleranceHigh").toFloat(),
        flowUvTravelPerSecond = flow.getDouble("uvTravelPerSecond").toFloat(),
        flowPulseRadiansPerSecond = flow.getDouble("pulseRadiansPerSecond").toFloat(),
        flowCrestRadiansPerSecond = flow.getDouble("crestRadiansPerSecond").toFloat(),
        vertexOscillationScale = flow.getDouble("vertexOscillationScale").toFloat(),
        displacementPhotoW = flow.getDouble("displacementPhotoW").toFloat(),
      )
      check(opticalProfile.isValid()) { "F2_OPTICAL_PROFILE_INVALID" }
      val rawEmission = material.getJSONObject("boundedEmission")
      check(rawEmission.optString("bodyFormula") == "C_premult = A_body * C_water + boundedSpecular + boundedFilament" &&
        rawEmission.optString("blendMode") == "ONE,ONE_MINUS_SRC_ALPHA" &&
        rawEmission.optString("colorSource") == "B17_LUT_MIXED_WITH_AUTHORED_MATERIAL_ALBEDO_AND_EMISSIVE_PROFILE" &&
        rawEmission.optString("coverageGate").contains("B15_TEXTURE_ALPHA") &&
        rawEmission.optBoolean("alphaScaleCoupled") &&
        rawEmission.optBoolean("emissionDoesNotRaiseAlpha") &&
        rawEmission.optDouble("zeroB15CoverageEmission", Double.NaN) == 0.0
      ) { "F2_BOUNDED_EMISSION_CONTRACT_INVALID" }
      val boundedEmission = F2BoundedEmissionProfile(
        p05EmeraldGain = rawEmission.getDouble("p05EmeraldGain").toFloat(),
        p06GoldGain = rawEmission.getDouble("p06GoldGain").toFloat(),
        p05EmeraldDisplaySrgb = rawEmission.getJSONArray("p05EmeraldDisplaySrgb").floatList(),
        p06GoldDisplaySrgb = rawEmission.getJSONArray("p06GoldDisplaySrgb").floatList(),
        crossSectionSigma = rawEmission.getDouble("crossSectionSigma").toFloat(),
        centerTravel = rawEmission.getDouble("centerTravel").toFloat(),
        emeraldArcCycles = rawEmission.getDouble("emeraldArcCycles").toFloat(),
        goldArcCycles = rawEmission.getDouble("goldArcCycles").toFloat(),
        emeraldTravelRadiansPerSecond = rawEmission.getDouble("emeraldTravelRadiansPerSecond").toFloat(),
        goldTravelRadiansPerSecond = rawEmission.getDouble("goldTravelRadiansPerSecond").toFloat(),
        flowFloor = rawEmission.getDouble("flowFloor").toFloat(),
        goldSegmentFloor = rawEmission.getDouble("goldSegmentFloor").toFloat(),
        cornerSparkleSizePhotoWByAssetId = rawEmission.getJSONObject("cornerSparkleSizePhotoWByAssetId")
          .floatMap(),
        cornerSparkleAtlasCellByAssetId = rawEmission.getJSONObject("cornerSparkleAtlasCellByAssetId")
          .intMap(),
        sideGlintSizePhotoW = rawEmission.getDouble("sideGlintSizePhotoW").toFloat(),
      )
      check(boundedEmission.isValid()) { "F2_BOUNDED_EMISSION_PROFILE_INVALID" }
      check(specs.all { it.materialId in materials && materials.getValue(it.materialId).layer == it.materialLayer }) {
        "F2_MATERIAL_MESH_BINDING_INVALID"
      }
      val passMask = material.getJSONObject("passContributions")
      check(passMask.keys().asSequence().all(passMask::getBoolean)) { "F2_MATERIAL_PASS_DISABLED" }
      val textureSpacesJson = material.getJSONObject("textureCoordinates").getJSONObject("spaces")
      val textureCoordinateSpaces = textureSpacesJson.keys().asSequence().associateWith(textureSpacesJson::getString)
      check(listOf("B13", "B14").all {
        textureCoordinateSpaces[it] == "INDEPENDENT_RIBBON_ARC_CROSS_SECTION_UV"
      }) { "F2_FLOW_NORMAL_TEXTURE_UV_CONTRACT_INVALID" }
      check(textureCoordinateSpaces["B15"] == "LOGICAL_EDGE_ARC_AND_MESH_CROSS_SECTION_UV") {
        "F2_COVERAGE_TEXTURE_UV_CONTRACT_INVALID"
      }
      check(textureCoordinateSpaces["B16"] == "EVENT_LOCAL_RIBBON_UV" &&
        textureCoordinateSpaces["B17"] == "LIVE_PERIMETER_ARC_NORMALIZED"
      ) { "F2_LOCAL_TEXTURE_UV_CONTRACT_INVALID" }
      val coverageSampling = material.getJSONObject("textureCoordinates").getJSONObject("coverageSampling")
      check(coverageSampling.optString("inputSpace") == "LOGICAL_PHOTO_EDGE_ANCHOR_PLUS_MESH_CROSS_SECTION" &&
        coverageSampling.optString("outsidePhotoClamp") == "NONE_BEFORE_TEXTURE_LOOKUP"
      ) { "F2_COVERAGE_MAPPING_INPUT_INVALID" }
      val coverageScale = coverageSampling.getJSONArray("photoFrameScale").floatList()
      check(coverageScale.size == 2 && coverageScale.all { it.isFinite() && it in 0f..1f }) {
        "F2_COVERAGE_MAPPING_SCALE_INVALID"
      }
      val coverageTextureSize = coverageSampling.getJSONArray("sourceTextureSizePx").floatList()
      check(coverageTextureSize.size == 2 && coverageTextureSize.all { it.isFinite() && it > 0f }) {
        "F2_COVERAGE_TEXTURE_SIZE_INVALID"
      }
      val laneOffsets = coverageSampling.getJSONObject("pathSpecificLaneCenterlineOffsetsTexturePx")
      check(specs.filter { it.assetId in setOf("B02", "B03", "B04", "B05", "B06") }.all { spec ->
        laneOffsets.optDouble(spec.assetId, Double.NaN).toFloat() == spec.coverageLaneOffsetTexturePx
      }) { "F2_COVERAGE_MESH_MATERIAL_LANE_OFFSET_MISMATCH" }
      val anchorModes = coverageSampling.getJSONObject("pathSpecificAnchorModes")
      check(specs.all { spec -> anchorModes.optString(spec.assetId) == spec.coverageAnchorMode }) {
        "F2_COVERAGE_MESH_MATERIAL_ANCHOR_MODE_MISMATCH"
      }
      val drawOrder = composite.getJSONArray("layersBackToFront").stringList()
      check(composite.optBoolean("runtimeConsumesThisOrder", false)) { "F2_COMPOSITE_ORDER_NOT_RUNTIME" }
      val rawPhotoEdgeCue = composite.getJSONObject("photoEdgeCue")
      val photoEdgeCue = F2PhotoEdgeCueProfile(
        hairlineAlpha = rawPhotoEdgeCue.getDouble("hairlineAlpha").toFloat(),
        outerShadowAlpha = rawPhotoEdgeCue.getDouble("outerShadowAlpha").toFloat(),
      )
      check(photoEdgeCue.isValid() &&
        rawPhotoEdgeCue.optString("purpose") == "LOW_CONTRAST_CLIP_SEAM_F2_MESHES_DEFINE_WATER_PERIMETER"
      ) { "F2_PHOTO_EDGE_CUE_INVALID" }
      val duration = motion.getJSONObject("durationMs")
      val stretch = motion.getJSONObject("localStretch")
      val profile = F2MotionCurveProfile(
        contactMs = duration.getLong("orbReleaseToPhotoContact"),
        splitMs = duration.getLong("contactToSplit"),
        bottomCornerMs = duration.getLong("bottomCornerTravel"),
        sideAscendMs = duration.getLong("sideAscend"),
        topJoinMs = duration.getLong("topJoin"),
        loopMs = duration.getLong("perimeterEntry"),
        rightSidePhaseOffsetMs = motion.getLong("rightSidePhaseOffsetMs"),
        stretchAmplitude = stretch.getDouble("amplitude").toFloat(),
        stretchRadiusNormalizedArc = stretch.getDouble("radiusNormalizedArc").toFloat(),
        normalDisplacementPhotoW = stretch.getDouble("normalDisplacementPhotoW").toFloat(),
      )
      check(profile.isValid()) { "F2_MOTION_CURVE_PROFILE_INVALID" }
      val spatialMotion = motion.getJSONObject("spatialRibbonMotion")
      check(spatialMotion.optString("coordinate") == "INDEPENDENT_SOURCE_NORMALIZED_ARC" &&
        spatialMotion.optString("phaseSource") == "STABLE_PATH_ASSET_PHASE"
      ) { "F2_SPATIAL_RIBBON_MOTION_COORDINATE_INVALID" }
      val rawSpatialProfiles = spatialMotion.getJSONObject("profiles")
      val spatialProfiles = rawSpatialProfiles.keys().asSequence().associateWith { profileId ->
        val raw = rawSpatialProfiles.getJSONObject(profileId)
        F2SpatialRibbonMotionProfile(
          waveCyclesA = raw.getDouble("waveCyclesA").toFloat(),
          waveCyclesB = raw.getDouble("waveCyclesB").toFloat(),
          displacementPhotoW = raw.getDouble("displacementPhotoW").toFloat(),
        )
      }
      check(spatialProfiles.values.all(F2SpatialRibbonMotionProfile::isValid) &&
        specs.all { it.motionProfileId in spatialProfiles }
      ) { "F2_SPATIAL_RIBBON_MOTION_PROFILE_INVALID" }
      val rawPostVisibility = motion.getJSONObject("postPropagationVisibility")
      val rawAssetFloors = rawPostVisibility.getJSONObject("minimumVisibilityByAssetId")
      val postVisibility = F2PostPropagationVisibilityProfile(
        enabledAssetIds = rawPostVisibility.getJSONArray("enabledAssetIds").stringList().toSet(),
        coordinate = rawPostVisibility.getString("coordinate"),
        phaseSource = rawPostVisibility.getString("phaseSource"),
        primaryWeight = rawPostVisibility.getDouble("primaryWeight").toFloat(),
        secondaryWeight = rawPostVisibility.getDouble("secondaryWeight").toFloat(),
        primaryRadiansPerSecond = rawPostVisibility.getDouble("primaryRadiansPerSecond").toFloat(),
        secondaryRadiansPerSecond = rawPostVisibility.getDouble("secondaryRadiansPerSecond").toFloat(),
        secondaryPhaseScale = rawPostVisibility.getDouble("secondaryPhaseScale").toFloat(),
        threshold = rawPostVisibility.getDouble("threshold").toFloat(),
        transitionWidth = rawPostVisibility.getDouble("transitionWidth").toFloat(),
        minimumVisibility = rawPostVisibility.getDouble("minimumVisibility").toFloat(),
        minimumVisibilityByAssetId = rawAssetFloors.keys().asSequence().associateWith { assetId ->
          rawAssetFloors.getDouble(assetId).toFloat()
        },
        applyTo = rawPostVisibility.getString("applyTo"),
        preserveEventLocalBloom = rawPostVisibility.getBoolean("preserveEventLocalBloom"),
      )
      check(postVisibility.isValid() && specs.filter { it.assetId in postVisibility.enabledAssetIds }
        .all { it.assetId in setOf("B02", "B03", "B04") }) { "F2_POST_PROPAGATION_VISIBILITY_INVALID" }
      return F2RuntimeContracts(
        meshSpecs = specs,
        referenceFrame = F2ReferenceFrame(
          bounds[0], bounds[1], bounds[2], bounds[3], reference.getDouble("cornerRadius").toFloat(),
          canvas[0], canvas[1], canvas[2], canvas[3],
        ),
        adaptiveErrorTargetPx = geometry.getDouble("adaptiveErrorTargetPx").toFloat(),
        maximumSamplesPerPath = geometry.getInt("maximumSamplesPerPath"),
        materials = materials,
        opticalProfile = opticalProfile,
        boundedEmission = boundedEmission,
        textureCoordinateSpaces = textureCoordinateSpaces,
        coverageFrameScaleX = coverageScale[0],
        coverageFrameScaleY = coverageScale[1],
        coverageTextureWidthPx = coverageTextureSize[0],
        coverageTextureHeightPx = coverageTextureSize[1],
        compositeOrder = drawOrder,
        photoEdgeCue = photoEdgeCue,
        motion = profile,
        spatialRibbonMotionProfiles = spatialProfiles,
        postPropagationVisibility = postVisibility,
      )
    }
  }
}

class F2PhotoEdgeCueProfile internal constructor(
  val hairlineAlpha: Float,
  val outerShadowAlpha: Float,
) {
  internal fun isValid(): Boolean =
    hairlineAlpha.isFinite() && hairlineAlpha in 0.05f..0.25f &&
      outerShadowAlpha.isFinite() && outerShadowAlpha in 0f..0.06f
}

internal data class F2MotionCurveProfile(
  val contactMs: Long = 350L,
  val splitMs: Long = 80L,
  val bottomCornerMs: Long = 130L,
  val sideAscendMs: Long = 420L,
  val topJoinMs: Long = 170L,
  val loopMs: Long = 1200L,
  val rightSidePhaseOffsetMs: Long = 45L,
  val stretchAmplitude: Float = 0.28f,
  val stretchRadiusNormalizedArc: Float = 0.035f,
  val normalDisplacementPhotoW: Float = 0.0022f,
) {
  fun isValid(): Boolean = contactMs in 250..450 && splitMs in 50..100 && bottomCornerMs in 100..160 &&
    sideAscendMs in 350..500 && topJoinMs in 100..180 && loopMs in 1050..1600 &&
    rightSidePhaseOffsetMs in 30..80 && stretchAmplitude in 0.15f..0.45f &&
    stretchRadiusNormalizedArc in 0.01f..0.08f && normalDisplacementPhotoW in 0.001f..0.004f
}

internal data class F2SpatialRibbonMotionProfile(
  val waveCyclesA: Float,
  val waveCyclesB: Float,
  val displacementPhotoW: Float,
) {
  fun isValid(): Boolean =
    waveCyclesA.isFinite() && waveCyclesA in 0.75f..12f &&
      waveCyclesB.isFinite() && waveCyclesB in 1f..16f &&
      displacementPhotoW.isFinite() && displacementPhotoW in 0.001f..0.008f
}

internal data class F2PostPropagationVisibilityProfile(
  val enabledAssetIds: Set<String>,
  val coordinate: String,
  val phaseSource: String,
  val primaryWeight: Float,
  val secondaryWeight: Float,
  val primaryRadiansPerSecond: Float,
  val secondaryRadiansPerSecond: Float,
  val secondaryPhaseScale: Float,
  val threshold: Float,
  val transitionWidth: Float,
  val minimumVisibility: Float,
  val minimumVisibilityByAssetId: Map<String, Float>,
  val applyTo: String,
  val preserveEventLocalBloom: Boolean,
) {
  fun isValid(): Boolean = enabledAssetIds == setOf("B02", "B03", "B04") &&
    coordinate == "INDEPENDENT_SOURCE_NORMALIZED_ARC" &&
    phaseSource == "MATERIAL_FLOW_CLOCK_PLUS_STABLE_PATH_ASSET_PHASE" &&
    primaryWeight.isFinite() && secondaryWeight.isFinite() &&
    primaryWeight in 0.5f..0.9f && secondaryWeight in 0.1f..0.5f &&
    kotlin.math.abs(primaryWeight + secondaryWeight - 1f) <= 0.0001f &&
    primaryRadiansPerSecond.isFinite() && primaryRadiansPerSecond in 0.1f..4f &&
    secondaryRadiansPerSecond.isFinite() && secondaryRadiansPerSecond in 0.1f..4f &&
    secondaryPhaseScale.isFinite() && secondaryPhaseScale in -1.5f..1.5f &&
    threshold.isFinite() && threshold in -0.2f..0.4f &&
    transitionWidth.isFinite() && transitionWidth in 0.1f..0.6f &&
    minimumVisibility.isFinite() && minimumVisibility in 0f..0.3f &&
    minimumVisibilityByAssetId.keys == setOf("B03", "B04") &&
    minimumVisibilityByAssetId.values.all { it.isFinite() && it in 0.24f..0.75f } &&
    applyTo == "WATER_BODY_AND_CROSS_SECTION_HIGHLIGHT" && preserveEventLocalBloom

  fun minimumFor(assetId: String): Float = minimumVisibilityByAssetId[assetId] ?: minimumVisibility

  fun envelope(normalizedArc: Float, flowTimeSec: Float, phaseRadians: Float, cyclesA: Float, cyclesB: Float): Float {
    val tau = (2.0 * PI).toFloat()
    val primaryPhase = normalizedArc * cyclesA * tau - flowTimeSec * primaryRadiansPerSecond + phaseRadians
    val secondaryPhase = normalizedArc * cyclesB * tau + flowTimeSec * secondaryRadiansPerSecond +
      phaseRadians * secondaryPhaseScale
    val energy = primaryWeight * sin(primaryPhase) + secondaryWeight * sin(secondaryPhase)
    val t = ((energy - threshold) / transitionWidth).coerceIn(0f, 1f)
    val window = t * t * (3f - 2f * t)
    return minimumVisibility + (1f - minimumVisibility) * window
  }

  /** Core visible windows at the current material-flow phase, matching the shader smoothstep. */
  fun activeIntervals(
    flowTimeSec: Float,
    phaseRadians: Float,
    cyclesA: Float,
    cyclesB: Float,
    sampleCount: Int = 256,
  ): List<List<Float>> {
    require(sampleCount >= 32)
    val active = (0..sampleCount).map { index ->
      envelope(index.toFloat() / sampleCount, flowTimeSec, phaseRadians, cyclesA, cyclesB) >= 0.5f
    }
    val intervals = ArrayList<List<Float>>()
    var start: Float? = if (active.first()) 0f else null
    for (index in 1..sampleCount) {
      val value = active[index]
      if (value && !active[index - 1]) start = (index - 1).toFloat() / sampleCount
      if (!value && active[index - 1]) {
        intervals += listOf(start ?: (index - 1).toFloat() / sampleCount, (index - 1).toFloat() / sampleCount)
        start = null
      }
    }
    if (active.last()) intervals += listOf(start ?: 1f, 1f)
    return intervals
  }
}

private fun JSONArray.floatList(): List<Float> = (0 until length()).map { getDouble(it).toFloat() }
private fun JSONArray.stringList(): List<String> = (0 until length()).map { getString(it) }
private fun JSONObject.floatMap(): Map<String, Float> = keys().asSequence().associateWith { getDouble(it).toFloat() }
private fun JSONObject.intMap(): Map<String, Int> = keys().asSequence().associateWith { getInt(it) }
private inline fun JSONArray.mapObjects(block: (JSONObject) -> F2MeshSpec): List<F2MeshSpec> =
  (0 until length()).map { block(getJSONObject(it)) }
