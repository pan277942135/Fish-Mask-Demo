package com.yujian.fishmasklab.integration.orb.task

/**
 * Real Tab 2 Perimeter Water-Light GPU Shader Diagnostic Modes (strictly independent from legacy
 * Tab 1/6KF `TaskVisualDebugMode` and `AIOrbScene`).
 */
enum class Tab2ShaderDebugMode(val shaderDebugId: Int, val shortLabel: String) {
  NORMAL(0, "Normal"),
  GEOMETRY_MAGENTA(1, "Geo"),
  ALPHA_HEATMAP(2, "Alpha"),
}

/**
 * Independent live diagnostic options bound directly to Tab 2's [Tab2WaterWorldSceneRenderer]
 * and [PerimeterWaterLightRenderer].
 */
data class Tab2DebugOptions(
  val shaderMode: Tab2ShaderDebugMode = Tab2ShaderDebugMode.NORMAL,
  val showL1: Boolean = true,
  val showL2: Boolean = true,
  val showL3: Boolean = true,
  val showL4: Boolean = true,
  val enableRefraction: Boolean = true,
  val enabledF2AssetIds: Set<String> = TaskRenderDebugOptions.F2_ASSET_IDS,
  val enabledF2TextureAssets: Set<String> = TaskRenderDebugOptions.F2_TEXTURE_ASSETS,
  val enabledMaterialPasses: Set<String> = TaskRenderDebugOptions.F2_MATERIAL_PASSES,
  val showF2Wireframe: Boolean = false,
  val showF2SourceControlPoints: Boolean = false,
  val showF2MappedControlPoints: Boolean = false,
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
  /** Adapts to [TaskRenderDebugOptions] for zero-duplication reuse of [PerimeterWaterLightRenderer]. */
  fun toPerimeterDebugOptions(): TaskRenderDebugOptions {
    val mappedMode = when (shaderMode) {
      Tab2ShaderDebugMode.NORMAL -> TaskVisualDebugMode.NORMAL
      Tab2ShaderDebugMode.GEOMETRY_MAGENTA -> TaskVisualDebugMode.GEOMETRY_MAGENTA
      Tab2ShaderDebugMode.ALPHA_HEATMAP -> TaskVisualDebugMode.ALPHA_HEATMAP
    }
    return TaskRenderDebugOptions(
      mode = mappedMode,
      // Tab 2 production owns the Task Energy path. These defaults must not silently
      // disable KF01-KF05 while leaving only the later perimeter reveal visible.
      showMainStream = true,
      showSecondaryStreams = true,
      showL1 = showL1,
      showL2 = showL2,
      showL3 = showL3,
      showL4 = showL4,
      enabledF2AssetIds = enabledF2AssetIds,
      enabledF2TextureAssets = enabledF2TextureAssets,
      enabledMaterialPasses = enabledMaterialPasses,
      showF2Wireframe = showF2Wireframe,
      showF2SourceControlPoints = showF2SourceControlPoints,
      showF2MappedControlPoints = showF2MappedControlPoints,
      debugInspection = debugInspection,
      inspectionProgress = inspectionProgress,
      fixedMaterialPhaseSeconds = fixedMaterialPhaseSeconds,
      mainWidthScale = mainWidthScale,
      secondaryWidthScale = secondaryWidthScale,
      bodyAlphaScale = bodyAlphaScale,
      refractionScale = refractionScale,
      normalScale = normalScale,
      flowSpeedScale = flowSpeedScale,
      fresnelScale = fresnelScale,
      emeraldAlphaScale = emeraldAlphaScale,
      goldAlphaScale = goldAlphaScale,
      localStretchScale = localStretchScale,
      particleDensityScale = particleDensityScale,
      localBloomScale = localBloomScale,
      leftRightPhaseOffsetMs = leftRightPhaseOffsetMs,
    )
  }

  companion object {
    val Default = Tab2DebugOptions()
  }
}
