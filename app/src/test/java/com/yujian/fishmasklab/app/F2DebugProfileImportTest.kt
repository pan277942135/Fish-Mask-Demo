package com.yujian.fishmasklab.app

import com.yujian.fishmasklab.integration.orb.task.Tab2DebugOptions
import com.yujian.fishmasklab.integration.orb.task.Tab2ShaderDebugMode
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class F2DebugProfileImportTest {
  @Test
  fun acceptsCompatibleProfileAndRestoresValidatedPreviewValues() {
    val decoded = importF2DebugProfile(profile().toString(), Tab2DebugOptions.Default)

    assertNotNull(decoded)
    assertEquals(Tab2ShaderDebugMode.ALPHA_HEATMAP, decoded?.shaderMode)
    assertEquals(setOf("B02", "B04"), decoded?.enabledF2AssetIds)
    assertEquals(setOf("P01_TRANSPARENT_WATER_BODY", "P03_INTERNAL_FLOW"), decoded?.enabledMaterialPasses)
    assertTrue(decoded?.showF2Wireframe == true)
    assertTrue(decoded?.debugInspection == true)
    assertEquals(0.65f, decoded?.inspectionProgress ?: -1f, 0.0001f)
    assertEquals(1.4f, decoded?.mainWidthScale ?: -1f, 0.0001f)
    assertEquals(1.6f, decoded?.normalScale ?: -1f, 0.0001f)
    assertEquals(35f, decoded?.leftRightPhaseOffsetMs ?: -1f, 0.0001f)
  }

  @Test
  fun rejectsIncompatibleRevisionUnknownResourcesAndOutOfRangeParameters() {
    val incompatible = profile().put("materialRevision", "F2_SHADER_MATERIAL_CONTRACT_V0")
    val unknownMesh = profile().put("enabledMeshes", JSONArray().put("B99"))
    val invalidTuning = profile().apply { getJSONObject("parameterValues").put("normalScale", 2.01) }
    val invalidSha = profile().put("sourceCommitSha", "not-a-commit")

    assertNull(importF2DebugProfile(incompatible.toString(), Tab2DebugOptions.Default))
    assertNull(importF2DebugProfile(unknownMesh.toString(), Tab2DebugOptions.Default))
    assertNull(importF2DebugProfile(invalidTuning.toString(), Tab2DebugOptions.Default))
    assertNull(importF2DebugProfile(invalidSha.toString(), Tab2DebugOptions.Default))
    assertNull(importF2DebugProfile("{broken", Tab2DebugOptions.Default))
  }

  private fun profile(): JSONObject {
    val values = JSONObject()
      .put("mainWidthScale", 1.4)
      .put("secondaryWidthScale", 0.9)
      .put("bodyAlphaScale", 1.0)
      .put("refractionScale", 0.8)
      .put("normalScale", 1.6)
      .put("flowSpeedScale", 1.25)
      .put("fresnelScale", 0.9)
      .put("emeraldAlphaScale", 0.7)
      .put("goldAlphaScale", 0.6)
      .put("localStretchScale", 0.8)
      .put("particleDensityScale", 1.1)
      .put("localBloomScale", 0.65)
      .put("leftRightPhaseOffsetMs", 35.0)
    return JSONObject()
      .put("schemaVersion", "fish-mask-f2-debug-profile-v1.1")
      .put("profileVersion", "1.1")
      .put("debugMode", "DEBUG_INSPECTION")
      .put("meshRevision", "F2_MESH_GEOMETRY_CONTRACT_V1.1")
      .put("materialRevision", "F2_SHADER_MATERIAL_CONTRACT_V1.1")
      .put("motionRevision", "F2_MOTION_CURVE_CONTRACT_V1.1")
      .put("sourceCommitSha", "0123456789abcdef0123456789abcdef01234567")
      .put("enabledMeshes", JSONArray().put("B02").put("B04"))
      .put("enabledTextures", JSONArray().put("B13").put("B15_MAIN"))
      .put("enabledPasses", JSONArray().put("P01_TRANSPARENT_WATER_BODY").put("P03_INTERNAL_FLOW"))
      .put("shaderMode", Tab2ShaderDebugMode.ALPHA_HEATMAP.name)
      .put("wireframe", true)
      .put("showF2SourceControlPoints", true)
      .put("showF2MappedControlPoints", true)
      .put("fixedMaterialPhaseSeconds", 0.75)
      .put("inspectionProgress", 0.65)
      .put("parameterValues", values)
  }
}
