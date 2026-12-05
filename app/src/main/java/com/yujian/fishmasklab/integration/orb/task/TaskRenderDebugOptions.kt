package com.yujian.fishmasklab.integration.orb.task

/** Render-only diagnostic modes shared by the migrated Task Energy and perimeter passes. */
enum class TaskVisualDebugMode(val shaderDebugId: Int, val shortLabel: String) {
  NORMAL(0, "Normal"),
  GEOMETRY_MAGENTA(1, "Magenta"),
  ALPHA_HEATMAP(2, "Alpha"),
}

/** Debug switches do not change the Task Energy timeline or its events. */
data class TaskRenderDebugOptions(
  val mode: TaskVisualDebugMode = TaskVisualDebugMode.NORMAL,
  val showMainStream: Boolean = true,
  val showSecondaryStreams: Boolean = true,
  val showL1: Boolean = true,
  val showL2: Boolean = true,
  val showL3: Boolean = true,
  val showL4: Boolean = true,
  val enabledF2AssetIds: Set<String> = F2_ASSET_IDS,
  val enabledF2TextureAssets: Set<String> = F2_TEXTURE_ASSETS,
  val enabledMaterialPasses: Set<String> = F2_MATERIAL_PASSES,
  val showF2Wireframe: Boolean = false,
  val showF2SourceControlPoints: Boolean = false,
  val showF2MappedControlPoints: Boolean = false,
  val debugTransparentOutput: Boolean = false,
  val debugInspection: Boolean = false,
  val inspectionProgress: Float? = null,
  val fixedMaterialPhaseSeconds: Float? = null,
  val mainWidthScale: Float = 1f,
  val secondaryWidthScale: Float = 1f,
  val bodyAlphaScale: Float = 1f,
  val refractionScale: Float = 1f,
  val normalScale: Float = 1f,
  val flowSpeedScale: Float = 1f,
  val fresnelScale: Float = 1f,
  val emeraldAlphaScale: Float = 1f,
  val goldAlphaScale: Float = 1f,
  val localStretchScale: Float = 1f,
  val particleDensityScale: Float = 1f,
  val localBloomScale: Float = 1f,
  val leftRightPhaseOffsetMs: Float = 45f,
) {
  val isTaskEnergyEnabled: Boolean get() = showMainStream || showSecondaryStreams
  val isPerimeterEnabled: Boolean get() = showL1 || showL2 || showL3 || showL4

  companion object {
    val F2_ASSET_IDS = (2..10).mapTo(linkedSetOf()) { "B" + it.toString().padStart(2, '0') }
    val F2_TEXTURE_ASSETS = setOf(
      "B11", "B12", "B13", "B14", "B15_MAIN", "B15_SECONDARY", "B15_EMERALD", "B15_GOLD", "B16", "B17", "B18",
    )
    val F2_MATERIAL_PASSES = setOf(
      "P01_TRANSPARENT_WATER_BODY", "P02_LOCAL_REFRACTION", "P03_INTERNAL_FLOW",
      "P04_FRESNEL_HIGHLIGHT", "P05_EMERALD_FILAMENT", "P06_GOLD_FILAMENT",
      "P07_DROPLET_SPARKLE", "P08_EVENT_LOCAL_BLOOM",
    )
    val Default = TaskRenderDebugOptions()
  }
}
