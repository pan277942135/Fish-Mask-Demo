package com.yujian.fishmasklab.app

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest
import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutSnapshot
import com.yujian.fishmasklab.integration.orb.task.Tab2DebugOptions
import com.yujian.fishmasklab.integration.orb.task.Tab2ShaderDebugMode
import com.yujian.fishmasklab.integration.orb.task.TaskRenderDebugOptions
import com.yujian.fishmasklab.integration.orb.task.Tab2RectPx
import com.yujian.fishmasklab.integration.orb.task.Tab2SafeInsetsPx
import com.yujian.fishmasklab.integration.orb.task.TaskSceneLayoutSnapshot
import com.yujian.fishmasklab.integration.orb.ui.Tab2WaterWorldCanvas
import com.yujian.fishmasklab.renderer.ContourDrawReceipt
import com.yujian.fishmasklab.renderer.ContourGateIdentity
import com.yujian.fishmasklab.renderer.FishContourGlowCanvas
import com.yujian.fishmasklab.renderer.rememberAnimationTimelineState
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import java.util.UUID

private data class RecognitionSceneWindowBounds(
  val leftPx: Float,
  val topPx: Float,
  val widthPx: Int,
  val heightPx: Int,
)

@Composable
fun RecognitionSceneScreen(
  uiState: FishMaskUiState,
  onTapViewport: (Float, Float, Float, Float) -> Unit,
  onTimelineInitialCompleted: () -> Unit,
  onFpsSampled: (Float) -> Unit,
  onContourGateIdentityChanged: (ContourGateIdentity?) -> Unit,
  onContourFullyDrawn: (ContourGateIdentity, Long) -> Unit,
  onContourStable: (ContourGateIdentity, Long, Long, Int) -> Unit,
  onContourGateTimeout: (ContourGateIdentity, String) -> Unit,
  currentPhotoGenerationId: () -> Long,
  currentSessionId: () -> String,
  currentTaskId: () -> Long,
  onVisualHostCreated: (String, Long) -> Unit,
  onVisualRuntimeStatusChanged: (com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus) -> Unit,
  createPhotoUploadRequest: (Long, Long) -> PhotoTextureUploadRequest?,
  onPhotoUploadReceipt: (PhotoTextureUploadReceipt) -> Unit,
  onFishEnergyArrived: (FishEnergyBranchDrawReceipt) -> Unit,
  onSpeciesRevealTextDrawn: (SpeciesRevealPresentationReceipt) -> Unit,
  onResultHandoffPresented: (ContourGateIdentity, Long) -> Unit,
  onResultActionsFrameCommitted: (ResultActionsPresentationReceipt) -> Unit,
  onResultHandoffTimedOut: (ContourGateIdentity, Long) -> Unit,
  onChangePhoto: () -> Unit,
  onReplay: () -> Unit,
  onRetrySelect: () -> Unit,
  onBackHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val bitmap: Bitmap? = uiState.displayBitmap
  val mapper: ImageCoordinateMapper? = uiState.coordinateMapper
  val context = LocalContext.current
  val visualHostInstanceId = remember { UUID.randomUUID().toString() }
  val density = LocalDensity.current
  val safeDrawing = WindowInsets.safeDrawing.asPaddingValues()
  val safeInsets = with(density) {
    Tab2SafeInsetsPx(
      topPx = safeDrawing.calculateTopPadding().toPx(),
      bottomPx = safeDrawing.calculateBottomPadding().toPx(),
      leftPx = safeDrawing.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr).toPx(),
      rightPx = safeDrawing.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr).toPx(),
    )
  }
  var sceneBounds by remember { mutableStateOf<RecognitionSceneWindowBounds?>(null) }
  var surfaceBounds by remember { mutableStateOf<RecognitionSceneWindowBounds?>(null) }
  var f2InspectorOpen by remember { mutableStateOf(false) }
  var f2InspectorPanelVisible by remember { mutableStateOf(false) }
  var f2DebugOptions by remember { mutableStateOf(Tab2DebugOptions.Default) }
  var f2DebugCaptureToken by remember { mutableStateOf(0) }
  var f2DebugCaptureKind by remember { mutableStateOf("SURFACE") }
  var pendingF2CaptureKind by remember { mutableStateOf("SURFACE") }
  var pendingF2PngBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var pendingF2PngFileName by remember { mutableStateOf("F2_CURRENT_FRAME.png") }
  var pendingF2CaptureMetadata by remember { mutableStateOf("") }
  var pendingF2CaptureMetadataName by remember { mutableStateOf("F2_CURRENT_FRAME.metadata.json") }
  var pendingF2ProfileJson by remember { mutableStateOf("") }
  val f2CaptureMetadataExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    val metadata = pendingF2CaptureMetadata
    pendingF2CaptureMetadata = ""
    if (uri != null && metadata.isNotBlank()) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(metadata) }
          ?: error("F2_CAPTURE_METADATA_OUTPUT_STREAM_UNAVAILABLE")
      }.onFailure {
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_EXPORT_FAILED", status = "CAPTURE_METADATA_WRITE_FAILED",
          module = "RecognitionSceneScreen", photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId, sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION",
          hostInstanceId = visualHostInstanceId,
          metrics = mapOf("failure" to it.javaClass.simpleName), durable = true,
        )
      }
    }
  }
  val f2PngExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("image/png"),
  ) { uri ->
    val captured = pendingF2PngBitmap
    pendingF2PngBitmap = null
    if (uri != null && captured != null) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.use { output ->
          check(captured.compress(Bitmap.CompressFormat.PNG, 100, output))
        } ?: error("F2_PNG_OUTPUT_STREAM_UNAVAILABLE")
      }.onFailure {
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_EXPORT_FAILED", status = "PNG_WRITE_FAILED", module = "RecognitionSceneScreen",
          photoGenerationId = uiState.photoGenerationId, taskId = uiState.taskId,
          sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION",
          hostInstanceId = visualHostInstanceId,
          metrics = mapOf("fileName" to pendingF2PngFileName, "failure" to it.javaClass.simpleName), durable = true,
        )
      }.onSuccess {
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_FRAME_EXPORTED", status = pendingF2CaptureKind,
          module = "RecognitionSceneScreen", photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId, sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION",
          hostInstanceId = visualHostInstanceId,
          metrics = mapOf("fileName" to pendingF2PngFileName, "widthPx" to captured.width, "heightPx" to captured.height,
            "debugInspection" to f2InspectorOpen, "sourceSha" to BuildConfig.GIT_BUILD_SHA,
            "captureRequestId" to f2DebugCaptureToken,
            "sceneTimeSeconds" to (uiState.visualRuntimeStatus?.dynamicTimeSeconds ?: 0.0),
            "gpuVendor" to (uiState.visualRuntimeStatus?.gpuVendor ?: "NOT_QUERIED"),
            "gpuRenderer" to (uiState.visualRuntimeStatus?.gpuRenderer ?: "NOT_QUERIED"),
            "glesVersion" to (uiState.visualRuntimeStatus?.glesVersion ?: "NOT_QUERIED"),
            "captureKind" to pendingF2CaptureKind,
            "alphaChannel" to if (pendingF2CaptureKind == "TRANSPARENT_WATERLIGHT_CONTRIBUTION") "PREMULTIPLIED_RGBA8_FBO" else "SURFACE_COMPOSITE"), durable = true,
        )
        f2CaptureMetadataExportLauncher.launch(pendingF2CaptureMetadataName)
      }
      captured.recycle()
    } else {
      captured?.recycle()
    }
  }
  val f2ProfileExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    val profile = pendingF2ProfileJson
    pendingF2ProfileJson = ""
    if (uri != null && profile.isNotBlank()) {
      runCatching {
        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(profile) }
          ?: error("F2_PROFILE_OUTPUT_STREAM_UNAVAILABLE")
      }.onFailure {
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_EXPORT_FAILED", status = "PROFILE_WRITE_FAILED", module = "RecognitionSceneScreen",
          photoGenerationId = uiState.photoGenerationId, taskId = uiState.taskId,
          sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION", hostInstanceId = visualHostInstanceId,
          metrics = mapOf("failure" to it.javaClass.simpleName), durable = true,
        )
      }
    }
  }
  val f2ProfileImportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      val imported = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
      val options = imported?.let { importF2DebugProfile(it, f2DebugOptions) }
      if (options != null) {
        f2DebugOptions = options
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_PROFILE_IMPORT", status = "COMPATIBLE_DEBUG_PROFILE_APPLIED",
          module = "RecognitionSceneScreen", photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId, sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION",
          hostInstanceId = visualHostInstanceId,
          metrics = mapOf("debugMode" to "DEBUG_INSPECTION", "sourceSha" to BuildConfig.GIT_BUILD_SHA), durable = true,
        )
      } else {
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_PROFILE_IMPORT", status = "PROFILE_REJECTED_INCOMPATIBLE_OR_INVALID",
          module = "RecognitionSceneScreen", photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId, sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION",
          hostInstanceId = visualHostInstanceId,
          metrics = mapOf("reason" to "schema_revision_sha_resource_or_parameter_validation_failed"), durable = true,
        )
      }
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF06232B))
      .testTag("recognition_scene_root")
      .onGloballyPositioned { coordinates ->
        val position = coordinates.positionInWindow()
        sceneBounds = RecognitionSceneWindowBounds(
          leftPx = position.x,
          topPx = position.y,
          widthPx = coordinates.size.width,
          heightPx = coordinates.size.height,
        )
      },
  ) {
    val sceneWidthPx = sceneBounds?.widthPx ?: with(density) { maxWidth.toPx().toInt() }
    val sceneHeightPx = sceneBounds?.heightPx ?: with(density) { maxHeight.toPx().toInt() }
    val geometry = remember(
      sceneWidthPx,
      sceneHeightPx,
      density.density,
      safeInsets,
      mapper?.origWidth,
      mapper?.origHeight,
    ) {
      RecognitionSceneLayout.calculate(
        widthPx = sceneWidthPx,
        heightPx = sceneHeightPx,
        density = density.density,
        safeInsets = safeInsets,
        photoSourceWidthPx = mapper?.origWidth ?: 0,
        photoSourceHeightPx = mapper?.origHeight ?: 0,
      )
    }
    val layoutSnapshot = remember(sceneBounds, surfaceBounds, geometry) {
      val scene = sceneBounds
      val surface = surfaceBounds
      if (scene == null || surface == null || geometry == null) {
        null
      } else {
        TaskSceneLayoutSnapshot.fromComposeWindowBounds(
          surfaceWindowLeftPx = surface.leftPx,
          surfaceWindowTopPx = surface.topPx,
          surfaceWidthPx = surface.widthPx,
          surfaceHeightPx = surface.heightPx,
          photoWindowLeftPx = scene.leftPx + geometry.photoFrame.leftPx,
          photoWindowTopPx = scene.topPx + geometry.photoFrame.topPx,
          photoWindowRightPx = scene.leftPx + geometry.photoFrame.rightPx,
          photoWindowBottomPx = scene.topPx + geometry.photoFrame.bottomPx,
          photoCornerRadiusPx = geometry.photoFrame.cornerRadiusPx,
          density = geometry.density,
          safeInsets = geometry.safeInsets,
          photoSourceWidthPx = mapper?.origWidth ?: 0,
          photoSourceHeightPx = mapper?.origHeight ?: 0,
          photoUvTransform = geometry.photoUvTransform,
          statusRect = geometry.statusRect,
          resultActionRect = geometry.resultActionRect,
        )
      }
    }

    LaunchedEffect(visualHostInstanceId, uiState.photoGenerationId) {
      onVisualHostCreated(visualHostInstanceId, uiState.photoGenerationId)
    }
    LaunchedEffect(f2InspectorOpen, f2DebugOptions, uiState.photoGenerationId, uiState.taskId) {
      if (BuildConfig.DEBUG && f2InspectorOpen) {
        val runtime = uiState.visualRuntimeStatus
        RuntimeBreadcrumbStore.record(
          event = "F2_INSPECTOR_STATE",
          status = "RENDER_ONLY_DEBUG_OPTIONS",
          module = "RecognitionSceneScreen",
          photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId,
          sessionId = runtime?.sessionId ?: "NO_SESSION",
          hostInstanceId = runtime?.hostInstanceId ?: visualHostInstanceId,
          contextEpoch = runtime?.glContextEpoch ?: 0L,
          layoutRevision = runtime?.layoutRevision ?: 0L,
          replayToken = uiState.replayToken.toLong(),
          durable = true,
          metrics = mapOf(
            "shaderMode" to f2DebugOptions.shaderMode.name,
            "enabledMeshIds" to f2DebugOptions.enabledF2AssetIds.sorted(),
            "enabledTextureAssets" to f2DebugOptions.enabledF2TextureAssets.sorted(),
            "enabledMaterialPasses" to f2DebugOptions.enabledMaterialPasses.sorted(),
            "wireframe" to f2DebugOptions.showF2Wireframe,
            "inspectionProgress" to f2DebugOptions.inspectionProgress,
            "tuning" to mapOf(
              "mainWidthScale" to f2DebugOptions.mainWidthScale,
              "secondaryWidthScale" to f2DebugOptions.secondaryWidthScale,
              "bodyAlphaScale" to f2DebugOptions.bodyAlphaScale,
              "refractionScale" to f2DebugOptions.refractionScale,
              "normalScale" to f2DebugOptions.normalScale,
              "flowSpeedScale" to f2DebugOptions.flowSpeedScale,
              "fresnelScale" to f2DebugOptions.fresnelScale,
              "emeraldAlphaScale" to f2DebugOptions.emeraldAlphaScale,
              "goldAlphaScale" to f2DebugOptions.goldAlphaScale,
              "localStretchScale" to f2DebugOptions.localStretchScale,
              "particleDensityScale" to f2DebugOptions.particleDensityScale,
              "localBloomScale" to f2DebugOptions.localBloomScale,
              "leftRightPhaseOffsetMs" to f2DebugOptions.leftRightPhaseOffsetMs,
            ),
            "sameGlesHost" to true,
          ),
        )
      }
    }
    LaunchedEffect(layoutSnapshot?.layoutRevision, layoutSnapshot?.layoutState) {
      val snapshot = layoutSnapshot ?: return@LaunchedEffect
      RuntimeBreadcrumbStore.record(
        event = if (snapshot.isValid()) "RECOGNITION_SCENE_LAYOUT_READY" else "RECOGNITION_SCENE_LAYOUT_UNSATISFIABLE",
        status = snapshot.layoutFailureReason ?: snapshot.layoutState.name,
        module = "RecognitionSceneLayout",
        photoGenerationId = uiState.photoGenerationId,
        taskId = uiState.taskId,
        sessionId = uiState.visualRuntimeStatus?.sessionId,
        hostInstanceId = visualHostInstanceId,
        contextEpoch = uiState.visualRuntimeStatus?.glContextEpoch ?: 0L,
        layoutRevision = snapshot.layoutRevision,
        replayToken = uiState.replayToken.toLong(),
        durable = true,
        metrics = mapOf(
          "surfacePx" to listOf(snapshot.surfaceWidthPx, snapshot.surfaceHeightPx),
          "density" to snapshot.density,
          "safeInsetsPx" to listOf(
            snapshot.safeInsets.topPx,
            snapshot.safeInsets.bottomPx,
            snapshot.safeInsets.leftPx,
            snapshot.safeInsets.rightPx,
          ),
          "photoFramePx" to listOf(
            snapshot.photoFrame.leftPx,
            snapshot.photoFrame.topPx,
            snapshot.photoFrame.rightPx,
            snapshot.photoFrame.bottomPx,
          ),
          "photoSourcePx" to listOf(snapshot.photoSourceWidthPx, snapshot.photoSourceHeightPx),
          "photoUvTransform" to listOf(
            snapshot.photoUvTransform.uMin,
            snapshot.photoUvTransform.vMin,
            snapshot.photoUvTransform.uMax,
            snapshot.photoUvTransform.vMax,
          ),
          "fullSceneRectPx" to listOf(
            snapshot.sceneRect.leftPx,
            snapshot.sceneRect.topPx,
            snapshot.sceneRect.rightPx,
            snapshot.sceneRect.bottomPx,
          ),
          "statusRectPx" to listOf(
            snapshot.statusRect.leftPx,
            snapshot.statusRect.topPx,
            snapshot.statusRect.rightPx,
            snapshot.statusRect.bottomPx,
          ),
          "resultActionRectPx" to listOf(
            snapshot.resultActionRect.leftPx,
            snapshot.resultActionRect.topPx,
            snapshot.resultActionRect.rightPx,
            snapshot.resultActionRect.bottomPx,
          ),
          "orbViewportPx" to listOf(
            snapshot.orbViewport.leftPx,
            snapshot.orbViewport.topPxFromTopOrigin,
            snapshot.orbViewport.sidePx,
          ),
          "orbCenterPx" to listOf(snapshot.orbTransform.orbCenterPx.x, snapshot.orbTransform.orbCenterPx.y),
          "orbShellDiameterPx" to snapshot.orbTransform.orbDiameterPx,
        ),
      )
    }

    val runtimeStatus = uiState.visualRuntimeStatus
    val liveLayout = layoutSnapshot?.takeIf { it.isValid() }
    val sceneBaseReceipt = runtimeStatus?.sceneBaseDrawReceipt
    val sceneBaseIdentity = sceneBaseReceipt?.identity
    val sceneBaseVisible = sceneBaseReceipt != null && sceneBaseIdentity != null &&
      sceneBaseReceipt.isValidFor(sceneBaseIdentity) &&
      runtimeStatus.hostInstanceId == visualHostInstanceId &&
      sceneBaseIdentity.hostInstanceId == visualHostInstanceId &&
      sceneBaseIdentity.sessionId == runtimeStatus.sessionId &&
      sceneBaseIdentity.contextEpoch == runtimeStatus.glContextEpoch &&
      runtimeStatus.photoGenerationId == uiState.photoGenerationId &&
      runtimeStatus.taskId == uiState.taskId &&
      runtimeStatus.replayToken == uiState.replayToken.toLong() &&
      runtimeStatus.layoutRevision == liveLayout?.layoutRevision &&
      sceneBaseIdentity.photoGenerationId == uiState.photoGenerationId &&
      sceneBaseIdentity.taskId == uiState.taskId &&
      sceneBaseIdentity.replayToken == uiState.replayToken.toLong() &&
      sceneBaseIdentity.layoutRevision == liveLayout?.layoutRevision
    val photoReceipt = runtimeStatus?.photoDrawReceipt
    val photoReceiptIdentity = photoReceipt?.identity
    val glOwnsPhoto = photoReceipt != null && photoReceiptIdentity != null &&
      photoReceipt.isValidFor(photoReceiptIdentity) &&
      photoReceiptIdentity.hostInstanceId == visualHostInstanceId &&
      photoReceiptIdentity.sessionId == runtimeStatus.sessionId &&
      photoReceiptIdentity.contextEpoch == runtimeStatus.glContextEpoch &&
      photoReceiptIdentity.photoGenerationId == uiState.photoGenerationId &&
      photoReceiptIdentity.taskId == uiState.taskId &&
      photoReceiptIdentity.replayToken == uiState.replayToken.toLong() &&
      photoReceiptIdentity.layoutRevision == liveLayout?.layoutRevision &&
      runtimeStatus.hostInstanceId == visualHostInstanceId &&
      runtimeStatus.photoGenerationId == uiState.photoGenerationId &&
      runtimeStatus.taskId == uiState.taskId &&
      runtimeStatus.replayToken == uiState.replayToken.toLong() &&
      runtimeStatus.layoutRevision == liveLayout?.layoutRevision &&
      runtimeStatus.photoDisplayReady

    val contourIdentity = uiState.contourIdentity.takeIf { uiState.contourData != null }
    val contourSessionId = runtimeStatus?.sessionId?.takeIf { it.isNotBlank() }
    val photoSlot = geometry?.photoSlot
    val displayRect = remember(mapper, geometry) {
      if (mapper == null || geometry == null || mapper.origWidth <= 0 || mapper.origHeight <= 0) {
        null
      } else {
        ImageCoordinateMapper.DisplayPhotoRect(
          left = geometry.photoFrame.leftPx,
          top = geometry.photoFrame.topPx,
          width = geometry.photoFrame.widthPx,
          height = geometry.photoFrame.heightPx,
          scale = geometry.photoFrame.widthPx / mapper.origWidth.toFloat(),
        )
      }
    }
    val drawIdentity = remember(
      contourIdentity,
      uiState.replayToken,
      displayRect,
      liveLayout?.layoutRevision,
      contourSessionId,
      runtimeStatus?.glContextEpoch,
      visualHostInstanceId,
    ) {
      if (contourIdentity == null || displayRect == null || contourSessionId == null) null else listOf(
        contourIdentity,
        contourSessionId,
        visualHostInstanceId,
        runtimeStatus?.glContextEpoch,
        uiState.replayToken,
        liveLayout?.layoutRevision ?: 0L,
        displayRect.left,
        displayRect.top,
        displayRect.right,
        displayRect.bottom,
      ).joinToString(":")
    }
    val drawReceipt = remember(drawIdentity) { ContourDrawReceipt() }
    val contourGateIdentity = remember(
      uiState.photoGenerationId,
      uiState.taskId,
      contourIdentity,
      drawIdentity,
      uiState.replayToken,
      displayRect,
      liveLayout?.layoutRevision,
      contourSessionId,
      runtimeStatus?.glContextEpoch,
      runtimeStatus?.hostInstanceId,
      runtimeStatus?.layoutRevision,
      runtimeStatus?.photoGenerationId,
      runtimeStatus?.taskId,
      runtimeStatus?.replayToken,
      photoReceipt,
    ) {
      if (
        contourIdentity == null || drawIdentity == null || displayRect == null || liveLayout == null ||
        contourSessionId == null || !glOwnsPhoto ||
        runtimeStatus?.hostInstanceId != visualHostInstanceId ||
        runtimeStatus.photoGenerationId != uiState.photoGenerationId ||
        runtimeStatus.taskId != uiState.taskId ||
        runtimeStatus.replayToken != uiState.replayToken.toLong() ||
        runtimeStatus.layoutRevision != liveLayout.layoutRevision
      ) null else ContourGateIdentity(
        photoGenerationId = uiState.photoGenerationId,
        taskId = uiState.taskId,
        contourIdentity = contourIdentity,
        drawIdentity = drawIdentity,
        replayToken = uiState.replayToken.toLong(),
        layoutRevision = liveLayout.layoutRevision,
        sessionId = contourSessionId,
        hostInstanceId = visualHostInstanceId,
        contextEpoch = runtimeStatus.glContextEpoch,
      )
    }
    val contourGateBlockReason = when {
      contourIdentity == null -> "CONTOUR_NOT_READY"
      drawIdentity == null -> "DRAW_IDENTITY_NOT_READY"
      displayRect == null -> "PHOTO_DISPLAY_RECT_NOT_READY"
      liveLayout == null -> "LIVE_LAYOUT_NOT_READY"
      runtimeStatus == null -> "RUNTIME_STATUS_NOT_READY"
      contourSessionId == null -> "SESSION_ID_NOT_READY"
      !glOwnsPhoto -> "PHOTO_DRAW_RECEIPT_NOT_READY"
      runtimeStatus.hostInstanceId != visualHostInstanceId -> "HOST_ID_MISMATCH"
      runtimeStatus.photoGenerationId != uiState.photoGenerationId -> "PHOTO_GENERATION_MISMATCH"
      runtimeStatus.taskId != uiState.taskId -> "TASK_ID_MISMATCH"
      runtimeStatus.replayToken != uiState.replayToken.toLong() -> "REPLAY_TOKEN_MISMATCH"
      runtimeStatus.layoutRevision != liveLayout.layoutRevision -> "LAYOUT_REVISION_MISMATCH"
      else -> "UNCLASSIFIED_GATE_BLOCK"
    }
    LaunchedEffect(contourGateIdentity) {
      onContourGateIdentityChanged(contourGateIdentity)
    }
    LaunchedEffect(
      uiState.photoGenerationId,
      uiState.taskId,
      uiState.contourIdentity,
      uiState.fishBranchArrivalIdentity,
      uiState.replayToken,
      contourGateIdentity,
      contourGateBlockReason,
      runtimeStatus?.sessionId,
      runtimeStatus?.hostInstanceId,
      runtimeStatus?.glContextEpoch,
      runtimeStatus?.layoutRevision,
      liveLayout?.layoutRevision,
    ) {
      if (contourIdentity != null && uiState.fishBranchArrivalIdentity == contourIdentity) {
        RuntimeBreadcrumbStore.record(
          event = if (contourGateIdentity == null) "CONTOUR_GATE_IDENTITY_BLOCKED" else "CONTOUR_GATE_IDENTITY_CANDIDATE",
          status = if (contourGateIdentity == null) contourGateBlockReason else "CANDIDATE_AVAILABLE",
          module = "FishContourGlowCanvas",
          photoGenerationId = uiState.photoGenerationId,
          taskId = uiState.taskId,
          sessionId = runtimeStatus?.sessionId,
          hostInstanceId = runtimeStatus?.hostInstanceId ?: visualHostInstanceId,
          contextEpoch = runtimeStatus?.glContextEpoch ?: 0L,
          layoutRevision = liveLayout?.layoutRevision ?: 0L,
          replayToken = uiState.replayToken.toLong(),
          durable = true,
          metrics = mapOf(
            "contourIdentity" to contourIdentity,
            "blockReason" to if (contourGateIdentity == null) contourGateBlockReason else null,
            "runtimeSessionId" to runtimeStatus?.sessionId,
            "expectedHostInstanceId" to visualHostInstanceId,
            "runtimeHostInstanceId" to runtimeStatus?.hostInstanceId,
            "runtimeContextEpoch" to runtimeStatus?.glContextEpoch,
            "runtimeLayoutRevision" to runtimeStatus?.layoutRevision,
            "composeLayoutRevision" to liveLayout?.layoutRevision,
            "runtimePhotoGenerationId" to runtimeStatus?.photoGenerationId,
            "runtimeTaskId" to runtimeStatus?.taskId,
            "runtimeReplayToken" to runtimeStatus?.replayToken,
            "photoDrawReceiptFrame" to photoReceipt?.frameId,
          ),
        )
      }
    }
    val timeline = rememberAnimationTimelineState(
      isActive = uiState.isResultVisible && uiState.contourData != null &&
        (uiState.fishBranchArrivalIdentity == contourIdentity ||
          uiState.visualFallbackContourIdentity == contourIdentity),
      replayToken = uiState.replayToken,
      totalWindowMs = uiState.contourConfig.totalTimelineMs,
      contourIdentity = contourIdentity,
      drawIdentity = drawIdentity,
      photoGenerationId = uiState.photoGenerationId,
      taskId = uiState.taskId,
      layoutRevision = liveLayout?.layoutRevision ?: 0L,
      gateIdentity = contourGateIdentity,
      drawReceipt = drawReceipt,
      onInitialWindowCompleted = onTimelineInitialCompleted,
      onFpsSampled = onFpsSampled,
      onContourFullyDrawn = onContourFullyDrawn,
      onContourStable = onContourStable,
      onGateTimeout = onContourGateTimeout,
    )

    Tab2WaterWorldCanvas(
      layoutSnapshot = layoutSnapshot,
      photoGenerationId = uiState.photoGenerationId,
      hostInstanceId = visualHostInstanceId,
      photoMapper = mapper,
      contourIdentity = contourIdentity,
      contourData = uiState.contourData,
      currentPhotoGenerationId = currentPhotoGenerationId,
      currentSessionId = currentSessionId,
      createPhotoUploadRequest = createPhotoUploadRequest,
      onPhotoUploadReceipt = onPhotoUploadReceipt,
      onFishEnergyArrived = onFishEnergyArrived,
      currentTaskId = currentTaskId,
      restartToken = uiState.replayToken,
      togglePlayPauseToken = 0,
      debugOptions = f2DebugOptions.copy(
        debugInspection = f2InspectorOpen,
        inspectionProgress = if (f2InspectorOpen) f2DebugOptions.inspectionProgress ?: 0f else null,
      ),
      debugCaptureToken = if (BuildConfig.DEBUG && f2InspectorOpen) f2DebugCaptureToken else 0,
      debugCaptureKind = f2DebugCaptureKind,
      onDebugFrameCaptured = { captured ->
        if (captured != null && BuildConfig.DEBUG && f2InspectorOpen) {
          pendingF2PngBitmap?.takeIf { it !== captured }?.recycle()
          pendingF2PngBitmap = captured
          f2PngExportLauncher.launch(pendingF2PngFileName)
        } else {
          captured?.recycle()
          RuntimeBreadcrumbStore.record(
            event = "F2_INSPECTOR_CAPTURE_FAILED", status = "DEBUG_CAPTURE_FAILED", module = "RecognitionSceneScreen",
            photoGenerationId = uiState.photoGenerationId, taskId = uiState.taskId,
            sessionId = uiState.visualRuntimeStatus?.sessionId ?: "NO_SESSION", hostInstanceId = visualHostInstanceId,
            metrics = mapOf("debugInspection" to f2InspectorOpen, "captureKind" to f2DebugCaptureKind), durable = true,
          )
        }
      },
      onStatusChanged = onVisualRuntimeStatusChanged,
      onHostCreated = onVisualHostCreated,
      onSurfaceWindowBoundsChanged = { left, top, width, height ->
        surfaceBounds = RecognitionSceneWindowBounds(left, top, width, height)
      },
      modifier = Modifier.fillMaxSize(),
    )

    if (photoSlot != null) {
      val slotLeftDp = with(density) { photoSlot.leftPx.toDp() }
      val slotTopDp = with(density) { photoSlot.topPx.toDp() }
      val slotWidthDp = with(density) { photoSlot.widthPx.toDp() }
      val slotHeightDp = with(density) { photoSlot.heightPx.toDp() }
      Box(
        modifier = Modifier
          .offset(x = slotLeftDp, y = slotTopDp)
          .size(width = slotWidthDp, height = slotHeightDp)
          .testTag("result_photo_viewport")
          .pointerInput(uiState.isResultVisible, mapper, photoSlot) {
            if (uiState.isResultVisible && mapper != null) {
              detectTapGestures(
                onTap = { offset -> onTapViewport(offset.x, offset.y, photoSlot.widthPx, photoSlot.heightPx) },
                onLongPress = {
                  if (BuildConfig.DEBUG) {
                    if (f2InspectorOpen) {
                      f2InspectorPanelVisible = !f2InspectorPanelVisible
                    } else {
                      f2InspectorOpen = true
                      f2InspectorPanelVisible = true
                    }
                  }
                },
              )
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        if (bitmap != null && !bitmap.isRecycled && !glOwnsPhoto) {
          Image(
            bitmap = remember(bitmap) { bitmap.asImageBitmap() },
            contentDescription = androidx.compose.ui.res.stringResource(com.example.R.string.cd_catch_photo),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
          )
        }
      }
    }

    if (
      uiState.isResultVisible && uiState.contourData != null && displayRect != null &&
      (uiState.fishBranchArrivalIdentity == contourIdentity ||
        uiState.visualFallbackContourIdentity == contourIdentity)
    ) {
      FishContourGlowCanvas(
        contourData = uiState.contourData,
        elapsedMs = timeline.elapsedMs,
        displayRect = displayRect,
        contourIdentity = drawIdentity ?: "",
        frameTimestampNs = timeline.frameTimestampNanos,
        drawReceipt = drawReceipt,
        gateIdentity = contourGateIdentity ?: return@BoxWithConstraints,
        config = uiState.contourConfig,
        modifier = Modifier.fillMaxSize(),
      )
    }

    RecognitionSceneOverlay(
      uiState = uiState,
      geometry = geometry,
      layoutSnapshot = layoutSnapshot,
      sceneVisible = sceneBaseVisible,
      onSpeciesRevealTextDrawn = onSpeciesRevealTextDrawn,
      onResultHandoffPresented = onResultHandoffPresented,
      onResultActionsFrameCommitted = onResultActionsFrameCommitted,
      onResultHandoffTimedOut = onResultHandoffTimedOut,
      onChangePhoto = onChangePhoto,
      onReplay = onReplay,
      onRetrySelect = onRetrySelect,
      onBackHome = onBackHome,
      modifier = Modifier.fillMaxSize(),
    )
    if (BuildConfig.DEBUG && f2InspectorOpen && f2InspectorPanelVisible) {
      val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
      F2InspectorPanel(
        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        options = f2DebugOptions.copy(inspectionProgress = f2DebugOptions.inspectionProgress ?: 0f),
        photoFrameSummary = liveLayout?.photoFrame?.let {
          "PhotoFrame L=${it.leftPx.toInt()} T=${it.topPx.toInt()} R=${it.rightPx.toInt()} B=${it.bottomPx.toInt()} r=${it.cornerRadiusPx.toInt()}px"
        } ?: "PhotoFrame waiting for live layout",
        activationSummary = runtimeStatus?.perimeterActivationReceipt?.let {
          "Logical arc left=${"%.3f".format(it.leftActiveProgress)} right=${"%.3f".format(it.rightActiveProgress)}"
        } ?: "Logical propagation arc waiting for contact",
        branchAnchorSummary = runtimeStatus?.fishEnergyBranchSnapshot?.let {
          "Fish anchor ${it.targetPositionPx.x.toInt()}, ${it.targetPositionPx.y.toInt()} · ${it.anchorErrorPx.toInt()}px"
        } ?: "Fish contour anchor waiting for Mask",
        rendererInfo = org.json.JSONObject()
          .put("renderer", "PerimeterWaterLightRenderer")
          .put("glesHost", "Tab2WaterWorldCanvas")
          .put("sceneTimeSeconds", runtimeStatus?.dynamicTimeSeconds ?: 0.0)
          .put("gpuVendor", runtimeStatus?.gpuVendor ?: "NOT_QUERIED")
          .put("gpuRenderer", runtimeStatus?.gpuRenderer ?: "NOT_QUERIED")
          .put("glesVersion", runtimeStatus?.glesVersion ?: "NOT_QUERIED")
          .put("perimeterTextureIds", org.json.JSONArray(runtimeStatus?.perimeterTextureIds.orEmpty()))
          .put("refractionTextureId", runtimeStatus?.refractionTexId ?: 0)
          .put("refractionEnabled", runtimeStatus?.refractionEnabled ?: false)
          .put("hostInstanceId", runtimeStatus?.hostInstanceId ?: visualHostInstanceId)
          .put("sessionId", runtimeStatus?.sessionId ?: "NO_SESSION")
          .put("contextEpoch", runtimeStatus?.glContextEpoch ?: 0L),
        compositeOrder = runtimeStatus?.f2CompositeOrder.orEmpty(),
        drawnMeshIds = runtimeStatus?.f2IndependentMeshIds.orEmpty(),
        geometryFingerprints = runtimeStatus?.f2GeometryFingerprints.orEmpty(),
        meshVertexCounts = runtimeStatus?.f2MeshVertexCounts.orEmpty(),
        materialBindings = runtimeStatus?.f2MaterialBindings.orEmpty(),
        debugControlPointCount = runtimeStatus?.f2DebugControlPointCount ?: 0,
        onOptionsChanged = { f2DebugOptions = it },
        onHideOverlay = { f2InspectorPanelVisible = false },
        onClose = {
          f2InspectorOpen = false
          f2InspectorPanelVisible = false
          f2DebugOptions = Tab2DebugOptions.Default
        },
        onLoadProfile = {
          f2ProfileImportLauncher.launch(arrayOf("application/json", "text/plain"))
        },
        onExportProfile = { profileText ->
          clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(profileText))
          pendingF2ProfileJson = profileText
          val filename = "F2_VISUAL_PROFILE_${BuildConfig.GIT_BUILD_SHA.take(12)}_${System.currentTimeMillis()}.json"
          f2ProfileExportLauncher.launch(filename)
        },
        onExportJson = { fileName, payload ->
          pendingF2ProfileJson = payload
          f2ProfileExportLauncher.launch(fileName)
        },
        onCapturePng = { fileName, captureKind ->
          pendingF2PngFileName = fileName
          pendingF2CaptureKind = captureKind
          f2DebugCaptureKind = captureKind
          pendingF2CaptureMetadataName = fileName.removeSuffix(".png") + ".metadata.json"
          val captureRequestId = f2DebugCaptureToken + 1
          pendingF2CaptureMetadata = org.json.JSONObject()
            .put("schemaVersion", "fish-mask-f2-inspector-capture-v1.1")
            .put("renderMode", "DEBUG_INSPECTION")
            .put("captureKind", captureKind)
            .put("captureRequestId", captureRequestId)
            .put("sceneTimeSeconds", runtimeStatus?.dynamicTimeSeconds ?: 0.0)
            .put("gpuVendor", runtimeStatus?.gpuVendor ?: "NOT_QUERIED")
            .put("gpuRenderer", runtimeStatus?.gpuRenderer ?: "NOT_QUERIED")
            .put("glesVersion", runtimeStatus?.glesVersion ?: "NOT_QUERIED")
            .put("profileId", "${BuildConfig.GIT_BUILD_SHA.take(12)}-$captureRequestId")
            .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
            .put("hostInstanceId", runtimeStatus?.hostInstanceId ?: visualHostInstanceId)
            .put("sessionId", runtimeStatus?.sessionId ?: "NO_SESSION")
            .put("photoGenerationId", uiState.photoGenerationId)
            .put("taskId", uiState.taskId)
            .put("shaderMode", f2DebugOptions.shaderMode.name)
            .put("inspectionProgress", f2DebugOptions.inspectionProgress ?: 0f)
            .put("enabledMeshes", org.json.JSONArray(f2DebugOptions.enabledF2AssetIds.sorted()))
            .put("enabledMaterialPasses", org.json.JSONArray(f2DebugOptions.enabledMaterialPasses.sorted()))
            .put("showF2SourceControlPoints", f2DebugOptions.showF2SourceControlPoints)
            .put("showF2MappedControlPoints", f2DebugOptions.showF2MappedControlPoints)
            .put("captureTimestamp", java.time.Instant.now().toString())
            .put("businessEvidence", false)
            .put("businessEvidenceReason", "DEBUG_INSPECTION_RENDER_ONLY_NO_PRODUCTION_RECEIPT")
            .put("alphaChannel", if (captureKind == "TRANSPARENT_WATERLIGHT_CONTRIBUTION") "PREMULTIPLIED_RGBA8_FBO_EXPORTED_AS_PNG" else "SURFACE_COMPOSITE")
            .put("refractionContributionIncluded", captureKind != "TRANSPARENT_WATERLIGHT_CONTRIBUTION")
            .toString(2)
          f2DebugCaptureToken += 1
        },
      )
    }
  }
}

@Composable
private fun F2InspectorPanel(
  modifier: Modifier,
  options: Tab2DebugOptions,
  photoFrameSummary: String,
  activationSummary: String,
  branchAnchorSummary: String,
  rendererInfo: org.json.JSONObject,
  compositeOrder: List<String>,
  drawnMeshIds: List<String>,
  geometryFingerprints: Map<String, String>,
  meshVertexCounts: Map<String, Int>,
  materialBindings: Map<String, String>,
  debugControlPointCount: Int,
  onOptionsChanged: (Tab2DebugOptions) -> Unit,
  onHideOverlay: () -> Unit,
  onClose: () -> Unit,
  onLoadProfile: () -> Unit,
  onExportProfile: (String) -> Unit,
  onExportJson: (String, String) -> Unit,
  onCapturePng: (String, String) -> Unit,
) {
  var previewProgress by remember(options.inspectionProgress) { mutableStateOf(options.inspectionProgress ?: 0f) }
  var playing by remember { mutableStateOf(false) }
  var playbackSpeed by remember { mutableStateOf(1f) }
  val latestOptions by rememberUpdatedState(options)
  val latestOnOptionsChanged by rememberUpdatedState(onOptionsChanged)
  LaunchedEffect(playing, playbackSpeed) {
    var lastFrameMs = android.os.SystemClock.elapsedRealtime()
    while (playing) {
      kotlinx.coroutines.delay(16L)
      val nowMs = android.os.SystemClock.elapsedRealtime()
      val deltaMs = (nowMs - lastFrameMs).coerceIn(1L, 100L)
      lastFrameMs = nowMs
      val next = (previewProgress + deltaMs / 2_000f * playbackSpeed).coerceAtMost(1f)
      previewProgress = next
      latestOnOptionsChanged(latestOptions.copy(inspectionProgress = next))
      if (next >= 1f) playing = false
    }
  }
  val passIds = TaskRenderDebugOptions.F2_MATERIAL_PASSES.toList()
  fun ensureDebugGeometryActive() {
    if ((options.inspectionProgress ?: 0f) <= 0.001f) {
      previewProgress = 0.5f
      onOptionsChanged(options.copy(inspectionProgress = 0.5f))
    }
  }
  Column(
    modifier = modifier
      .widthIn(max = 310.dp)
      .clip(RoundedCornerShape(14.dp))
      .testTag("f2_renderer_inspector")
      .background(Color(0xE9002C3A))
      .verticalScroll(rememberScrollState())
      .padding(10.dp),
  ) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Text("F2 Renderer Inspector", color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
      InspectorChip("Hide Panel", false, testTag = "f2_inspector_chip_hide_panel") { onHideOverlay() }
      InspectorChip("Close", true) { onClose() }
      InspectorChip("Reset Default", false) { playing = false; previewProgress = 0f; onOptionsChanged(Tab2DebugOptions.Default.copy(inspectionProgress = 0f)) }
    }
    Text("Render only · long press photo to open", color = Color(0xFFB8DDE5), fontSize = 10.sp)
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip("Current Frame PNG", false) { onCapturePng("F2_CURRENT_FRAME_${System.currentTimeMillis()}.png", "SURFACE") }
      InspectorChip("Wireframe PNG", false) {
        onOptionsChanged(options.copy(showF2Wireframe = true))
        onCapturePng("F2_GEOMETRY_WIREFRAME_${System.currentTimeMillis()}.png", "SURFACE")
      }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip("Transparent Contribution PNG", false) {
        ensureDebugGeometryActive()
        onCapturePng("F2_WATERLIGHT_CONTRIBUTION_${System.currentTimeMillis()}.png", "TRANSPARENT_WATERLIGHT_CONTRIBUTION")
      }
      InspectorChip("Control Point Overlay PNG", false) {
        ensureDebugGeometryActive()
        onOptionsChanged(options.copy(showF2SourceControlPoints = true, showF2MappedControlPoints = true))
        onCapturePng("F2_SOURCE_MAPPED_CONTROLS_${System.currentTimeMillis()}.png", "CONTROL_POINT_OVERLAY")
      }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip("Source Controls", options.showF2SourceControlPoints) {
        onOptionsChanged(options.copy(showF2SourceControlPoints = !options.showF2SourceControlPoints))
      }
      InspectorChip("Mapped Controls", options.showF2MappedControlPoints) {
        onOptionsChanged(options.copy(showF2MappedControlPoints = !options.showF2MappedControlPoints))
      }
    }
    Text("Isolation capture uses the currently enabled B02–B10 mesh set; disable other IDs first.", color = Color(0xFFB8DDE5), fontSize = 9.sp)
    InspectorChip("Resource Isolation PNG", false) {
      ensureDebugGeometryActive()
      onCapturePng("F2_RESOURCE_ISOLATION_${System.currentTimeMillis()}.png", "SURFACE")
    }
    Text(photoFrameSummary, color = Color.White, fontSize = 9.sp)
    Text(activationSummary, color = Color.White, fontSize = 9.sp)
    Text(branchAnchorSummary, color = Color.White, fontSize = 9.sp)
    Text("B18 ${compositeOrder.joinToString(" → ").ifBlank { "order unavailable" }}", color = Color(0xFFB8DDE5), fontSize = 9.sp)
    Text("GPU meshes ${drawnMeshIds.joinToString().ifBlank { "waiting for active front" }}", color = Color.White, fontSize = 9.sp)
    if (geometryFingerprints.isNotEmpty()) {
      Text("Fingerprints ${geometryFingerprints.toSortedMap().mapValues { it.value.take(8) }}", color = Color(0xFFB8DDE5), fontSize = 9.sp)
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip("Motion Snapshot JSON", false) {
        val payload = org.json.JSONObject()
          .put("schemaVersion", "fish-mask-f2-motion-snapshot-v1.1")
          .put("renderMode", "DEBUG_INSPECTION")
          .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
          .put("captureTimestamp", java.time.Instant.now().toString())
          .put("sceneTimeSeconds", rendererInfo.optDouble("sceneTimeSeconds", 0.0))
          .put("selectedPropagationProgress", previewProgress)
          .put("playbackSpeed", playbackSpeed)
          .put("fixedMaterialPhaseSeconds", options.fixedMaterialPhaseSeconds ?: org.json.JSONObject.NULL)
          .put("rendererInfo", rendererInfo)
          .put("productionReceiptMutation", false)
          .put("enabledMeshes", org.json.JSONArray(options.enabledF2AssetIds.sorted()))
        onExportJson("F2_MOTION_SNAPSHOT_${System.currentTimeMillis()}.json", payload.toString(2))
      }
      InspectorChip("Mesh Statistics JSON", false) {
        val perMesh = org.json.JSONArray()
        drawnMeshIds.sorted().forEach { id ->
          perMesh.put(org.json.JSONObject()
            .put("assetId", id)
            .put("vertexCount", meshVertexCounts[id] ?: org.json.JSONObject.NULL)
            .put("geometryFingerprint", geometryFingerprints[id] ?: "NOT_AVAILABLE")
            .put("enabledForInspection", id in options.enabledF2AssetIds))
        }
        val payload = org.json.JSONObject()
          .put("schemaVersion", "fish-mask-f2-mesh-statistics-v1.1")
          .put("renderMode", "DEBUG_INSPECTION")
          .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
          .put("captureTimestamp", java.time.Instant.now().toString())
          .put("meshCount", drawnMeshIds.size)
          .put("debugControlPointCount", debugControlPointCount)
          .put("meshes", perMesh)
          .put("rendererInfo", rendererInfo)
        onExportJson("F2_MESH_STATISTICS_${System.currentTimeMillis()}.json", payload.toString(2))
      }
    }
    InspectorChip("Material Binding JSON", false) {
      val payload = org.json.JSONObject()
        .put("schemaVersion", "fish-mask-f2-material-binding-v1.1")
        .put("renderMode", "DEBUG_INSPECTION")
        .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
        .put("captureTimestamp", java.time.Instant.now().toString())
        .put("materialsByMesh", org.json.JSONObject(materialBindings))
        .put("compositeOrder", org.json.JSONArray(compositeOrder))
        .put("enabledMaterialPasses", org.json.JSONArray(options.enabledMaterialPasses.sorted()))
        .put("enabledTextureAssets", org.json.JSONArray(options.enabledF2TextureAssets.sorted()))
        .put("rendererInfo", rendererInfo)
      onExportJson("F2_MATERIAL_BINDING_${System.currentTimeMillis()}.json", payload.toString(2))
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      listOf(Tab2ShaderDebugMode.NORMAL, Tab2ShaderDebugMode.GEOMETRY_MAGENTA, Tab2ShaderDebugMode.ALPHA_HEATMAP).forEach { mode ->
        InspectorChip(mode.shortLabel, options.shaderMode == mode) { onOptionsChanged(options.copy(shaderMode = mode)) }
      }
    }
    Text("Independent source meshes", color = Color.White, fontSize = 11.sp)
    TaskRenderDebugOptions.F2_ASSET_IDS.toList().chunked(3).forEach { row ->
      Row(modifier = Modifier.fillMaxWidth()) {
        row.forEach { assetId ->
          val enabled = assetId in options.enabledF2AssetIds
          InspectorChip(assetId, enabled) {
            onOptionsChanged(options.copy(enabledF2AssetIds = options.enabledF2AssetIds.toggle(assetId)))
          }
        }
      }
    }
    Text("Source textures / lanes", color = Color.White, fontSize = 11.sp)
    TaskRenderDebugOptions.F2_TEXTURE_ASSETS.toList().chunked(3).forEach { row ->
      Row(modifier = Modifier.fillMaxWidth()) {
        row.forEach { assetId ->
          val enabled = assetId in options.enabledF2TextureAssets
          InspectorChip(assetId, enabled) {
            onOptionsChanged(options.copy(enabledF2TextureAssets = options.enabledF2TextureAssets.toggle(assetId)))
          }
        }
      }
    }
    Text("Material passes", color = Color.White, fontSize = 11.sp)
    passIds.chunked(2).forEach { row ->
      Row(modifier = Modifier.fillMaxWidth()) {
        row.forEach { passId ->
          val shortName = F2_INSPECTOR_PASS_LABELS.getValue(passId)
          val enabled = passId in options.enabledMaterialPasses
          InspectorChip(shortName, enabled, testTag = "f2_inspector_pass_$passId") {
            onOptionsChanged(options.copy(enabledMaterialPasses = options.enabledMaterialPasses.toggle(passId)))
          }
        }
      }
    }
    InspectorChip("Wireframe", options.showF2Wireframe) {
      onOptionsChanged(options.copy(showF2Wireframe = !options.showF2Wireframe))
    }
    Text("Motion Inspection · debug render only", color = Color.White, fontSize = 11.sp)
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip(if (playing) "Pause" else "Play", playing) { playing = !playing }
      InspectorChip("−1 frame", false) {
        playing = false
        previewProgress = (previewProgress - 1f / 120f).coerceAtLeast(0f)
        onOptionsChanged(options.copy(inspectionProgress = previewProgress))
      }
      InspectorChip("+1 frame", false) {
        playing = false
        previewProgress = (previewProgress + 1f / 120f).coerceAtMost(1f)
        onOptionsChanged(options.copy(inspectionProgress = previewProgress))
      }
    }
    InspectorSlider("Propagation ${"%.0f".format(previewProgress * 100f)}%", previewProgress, 0f..1f) { value ->
      playing = false
      previewProgress = value
      onOptionsChanged(options.copy(inspectionProgress = value))
    }
    Column(modifier = Modifier.fillMaxWidth()) {
      listOf("Release" to 0f, "Contact" to 0.18f, "Split" to 0.25f, "Corners" to 0.36f,
        "Ascend" to 0.70f, "Top join" to 0.91f, "Complete" to 1f).chunked(4).forEach { row ->
        Row(modifier = Modifier.fillMaxWidth()) {
          row.forEach { (label, progress) ->
            InspectorChip(label, previewProgress == progress) {
              playing = false
              previewProgress = progress
              onOptionsChanged(options.copy(inspectionProgress = progress))
            }
          }
        }
      }
    }
    Row(modifier = Modifier.fillMaxWidth()) {
      listOf(0.25f, 0.5f, 1f, 1.5f, 2f).forEach { speed ->
        InspectorChip("${speed}×", playbackSpeed == speed) { playbackSpeed = speed }
      }
    }
    Text("Material tuning · live preview", color = Color.White, fontSize = 11.sp)
    InspectorSlider("Main width ${"%.2f".format(options.mainWidthScale)}×", options.mainWidthScale, 0.3f..1.8f) {
      onOptionsChanged(options.copy(mainWidthScale = it))
    }
    InspectorSlider("Secondary width ${"%.2f".format(options.secondaryWidthScale)}×", options.secondaryWidthScale, 0.3f..1.8f) {
      onOptionsChanged(options.copy(secondaryWidthScale = it))
    }
    InspectorSlider("Water alpha ${"%.2f".format(options.bodyAlphaScale)}×", options.bodyAlphaScale, 0f..1.5f) {
      onOptionsChanged(options.copy(bodyAlphaScale = it))
    }
    InspectorSlider("Refraction ${"%.2f".format(options.refractionScale)}×", options.refractionScale, 0f..1.8f) {
      onOptionsChanged(options.copy(refractionScale = it))
    }
    InspectorSlider("Normal ${"%.2f".format(options.normalScale)}×", options.normalScale, 0f..2f) {
      onOptionsChanged(options.copy(normalScale = it))
    }
    InspectorSlider("Flow speed ${"%.2f".format(options.flowSpeedScale)}×", options.flowSpeedScale, 0.25f..2f) {
      onOptionsChanged(options.copy(flowSpeedScale = it))
    }
    InspectorSlider("Fresnel ${"%.2f".format(options.fresnelScale)}×", options.fresnelScale, 0f..1.5f) {
      onOptionsChanged(options.copy(fresnelScale = it))
    }
    InspectorSlider("Emerald alpha ${"%.2f".format(options.emeraldAlphaScale)}×", options.emeraldAlphaScale, 0f..1.5f) {
      onOptionsChanged(options.copy(emeraldAlphaScale = it))
    }
    InspectorSlider("Gold alpha ${"%.2f".format(options.goldAlphaScale)}×", options.goldAlphaScale, 0f..1.5f) {
      onOptionsChanged(options.copy(goldAlphaScale = it))
    }
    InspectorSlider("Local stretch ${"%.2f".format(options.localStretchScale)}×", options.localStretchScale, 0f..1.5f) {
      onOptionsChanged(options.copy(localStretchScale = it))
    }
    InspectorSlider("Droplet density ${"%.2f".format(options.particleDensityScale)}×", options.particleDensityScale, 0f..2f) {
      onOptionsChanged(options.copy(particleDensityScale = it))
    }
    InspectorSlider("Local bloom ${"%.2f".format(options.localBloomScale)}×", options.localBloomScale, 0f..1.5f) {
      onOptionsChanged(options.copy(localBloomScale = it))
    }
    InspectorSlider("L/R phase ${options.leftRightPhaseOffsetMs.toInt()}ms", options.leftRightPhaseOffsetMs, 0f..100f) {
      onOptionsChanged(options.copy(leftRightPhaseOffsetMs = it))
    }
    InspectorChip("Freeze Material Phase", options.fixedMaterialPhaseSeconds != null) {
      val currentPhase = options.fixedMaterialPhaseSeconds ?: ((options.inspectionProgress ?: previewProgress) * 2f)
      onOptionsChanged(options.copy(fixedMaterialPhaseSeconds = if (options.fixedMaterialPhaseSeconds == null) currentPhase else null))
    }
    InspectorSlider(
      "Material phase ${"%.2f".format(options.fixedMaterialPhaseSeconds ?: previewProgress * 2f)}s",
      options.fixedMaterialPhaseSeconds ?: previewProgress * 2f,
      0f..2f,
    ) { onOptionsChanged(options.copy(fixedMaterialPhaseSeconds = it)) }
    Row(modifier = Modifier.fillMaxWidth()) {
      InspectorChip("Restore Production Profile", false) {
        playing = false
        previewProgress = 0f
        onOptionsChanged(Tab2DebugOptions.Default.copy(inspectionProgress = 0f))
      }
      InspectorChip("Load Compatible Profile", false) { onLoadProfile() }
    }
    InspectorChip("Apply Preview Profile", true) { onOptionsChanged(options.copy(inspectionProgress = previewProgress)) }
    InspectorChip("Export Current Profile", false) {
      val settings = org.json.JSONObject()
        .put("schemaVersion", "fish-mask-f2-debug-profile-v1.2")
        .put("profileVersion", "1.2")
        .put("captureTimestamp", java.time.Instant.now().toString())
        .put("deviceInfo", org.json.JSONObject()
          .put("manufacturer", android.os.Build.MANUFACTURER)
          .put("model", android.os.Build.MODEL)
          .put("androidApi", android.os.Build.VERSION.SDK_INT)
          .put("buildDisplay", android.os.Build.DISPLAY))
        .put("rendererInfo", rendererInfo)
        .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
        .put("debugMode", "DEBUG_INSPECTION")
        .put("meshContract", "F2_MESH_GEOMETRY_CONTRACT")
        .put("materialContract", "F2_SHADER_MATERIAL_CONTRACT")
        .put("motionContract", "F2_MOTION_CURVE_CONTRACT")
        .put("enabledMeshes", org.json.JSONArray(options.enabledF2AssetIds.sorted()))
        .put("enabledTextures", org.json.JSONArray(options.enabledF2TextureAssets.sorted()))
        .put("enabledPasses", org.json.JSONArray(options.enabledMaterialPasses.sorted()))
        .put("shaderMode", options.shaderMode.name)
        .put("wireframe", options.showF2Wireframe)
        .put("showF2SourceControlPoints", options.showF2SourceControlPoints)
        .put("showF2MappedControlPoints", options.showF2MappedControlPoints)
        .put("fixedMaterialPhaseSeconds", options.fixedMaterialPhaseSeconds ?: org.json.JSONObject.NULL)
        .put("inspectionProgress", previewProgress)
        .put("photoGeometry", photoFrameSummary)
        .put("meshRevision", "F2_MESH_GEOMETRY_CONTRACT_V1.2")
        .put("materialRevision", "F2_SHADER_MATERIAL_CONTRACT_V1.2")
        .put("motionRevision", "F2_MOTION_CURVE_CONTRACT_V1.1")
        .put("parameterValues", org.json.JSONObject()
          .put("mainWidthScale", options.mainWidthScale)
          .put("secondaryWidthScale", options.secondaryWidthScale)
          .put("bodyAlphaScale", options.bodyAlphaScale)
          .put("refractionScale", options.refractionScale)
          .put("normalScale", options.normalScale)
          .put("flowSpeedScale", options.flowSpeedScale)
          .put("fresnelScale", options.fresnelScale)
          .put("emeraldAlphaScale", options.emeraldAlphaScale)
          .put("goldAlphaScale", options.goldAlphaScale)
          .put("localStretchScale", options.localStretchScale)
          .put("particleDensityScale", options.particleDensityScale)
          .put("localBloomScale", options.localBloomScale)
          .put("leftRightPhaseOffsetMs", options.leftRightPhaseOffsetMs))
      onExportProfile(settings.toString(2))
    }
  }
}

@Composable
private fun InspectorSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Text(label, color = Color(0xFFB8DDE5), fontSize = 10.sp)
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      modifier = Modifier.testTag("f2_inspector_slider_${label.substringBefore(' ')}"),
    )
  }
}

@Composable
private fun InspectorChip(
  label: String,
  selected: Boolean,
  testTag: String = "f2_inspector_chip_${label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}",
  onClick: () -> Unit,
) {
  Text(
    text = (if (selected) "✓ " else "· ") + label,
    color = if (selected) Color.White else Color(0xFFB8DDE5),
    fontSize = 10.sp,
    modifier = Modifier
      .padding(end = 4.dp, bottom = 4.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(if (selected) Color(0xFF087E91) else Color(0xFF16444F))
      .clickable(onClick = onClick)
      .testTag(testTag)
      .padding(horizontal = 7.dp, vertical = 5.dp),
  )
}

private val F2_INSPECTOR_PASS_LABELS = mapOf(
  "P01_TRANSPARENT_WATER_BODY" to "1 WATER BODY",
  "P02_LOCAL_REFRACTION" to "2 REFRACTION",
  "P03_INTERNAL_FLOW" to "3 FLOW",
  "P04_FRESNEL_HIGHLIGHT" to "4 FRESNEL",
  "P05_EMERALD_FILAMENT" to "5 EMERALD",
  "P06_GOLD_FILAMENT" to "6 GOLD",
  "P07_DROPLET_SPARKLE" to "7 DROPLETS",
  "P08_EVENT_LOCAL_BLOOM" to "8 EVENT GLOW",
)

private fun Set<String>.toggle(value: String): Set<String> =
  if (value in this) this - value else this + value

internal fun importF2DebugProfile(imported: String, fallback: Tab2DebugOptions): Tab2DebugOptions? = runCatching {
  val profile = org.json.JSONObject(imported)
  check(profile.getString("schemaVersion") in setOf("fish-mask-f2-debug-profile-v1.1", "fish-mask-f2-debug-profile-v1.2"))
  check(profile.getString("profileVersion") in setOf("1.1", "1.2"))
  check(profile.getString("debugMode") == "DEBUG_INSPECTION")
  check(profile.getString("meshRevision") in setOf("F2_MESH_GEOMETRY_CONTRACT_V1.1", "F2_MESH_GEOMETRY_CONTRACT_V1.2"))
  check(profile.getString("materialRevision") in setOf("F2_SHADER_MATERIAL_CONTRACT_V1.1", "F2_SHADER_MATERIAL_CONTRACT_V1.2"))
  check(profile.getString("motionRevision") == "F2_MOTION_CURVE_CONTRACT_V1.1")
  check(profile.getString("sourceCommitSha").matches(Regex("[0-9a-fA-F]{40}")))
  val meshes = profile.getJSONArray("enabledMeshes").strings().toSet()
  val textures = profile.getJSONArray("enabledTextures").strings().toSet()
  val passes = profile.getJSONArray("enabledPasses").strings().toSet()
  check(meshes.all { it in TaskRenderDebugOptions.F2_ASSET_IDS })
  check(textures.all { it in TaskRenderDebugOptions.F2_TEXTURE_ASSETS })
  check(passes.all { it in TaskRenderDebugOptions.F2_MATERIAL_PASSES })
  val mode = Tab2ShaderDebugMode.valueOf(profile.getString("shaderMode"))
  val rawProgress = profile.getDouble("inspectionProgress").toFloat()
  check(rawProgress.isFinite() && rawProgress in 0f..1f)
  val fixedMaterialPhaseSeconds = if (!profile.has("fixedMaterialPhaseSeconds") || profile.isNull("fixedMaterialPhaseSeconds")) null else {
    profile.getDouble("fixedMaterialPhaseSeconds").toFloat().also { check(it.isFinite() && it in 0f..2f) }
  }
  val tuning = profile.getJSONObject("parameterValues")
  fun number(name: String, range: ClosedFloatingPointRange<Float>): Float {
    val value = tuning.getDouble(name).toFloat()
    check(value.isFinite() && value in range) { "F2_PROFILE_PARAMETER_OUT_OF_RANGE:$name" }
    return value
  }
  fallback.copy(
    shaderMode = mode,
    enabledF2AssetIds = meshes,
    enabledF2TextureAssets = textures,
    enabledMaterialPasses = passes,
    showF2Wireframe = profile.getBoolean("wireframe"),
    showF2SourceControlPoints = profile.optBoolean("showF2SourceControlPoints", false),
    showF2MappedControlPoints = profile.optBoolean("showF2MappedControlPoints", false),
    debugInspection = true,
    inspectionProgress = rawProgress,
    fixedMaterialPhaseSeconds = fixedMaterialPhaseSeconds,
    mainWidthScale = number("mainWidthScale", 0.3f..1.8f),
    secondaryWidthScale = number("secondaryWidthScale", 0.3f..1.8f),
    bodyAlphaScale = number("bodyAlphaScale", 0f..1.5f),
    refractionScale = number("refractionScale", 0f..1.8f),
    normalScale = number("normalScale", 0f..2f),
    flowSpeedScale = number("flowSpeedScale", 0.25f..2f),
    fresnelScale = number("fresnelScale", 0f..1.5f),
    emeraldAlphaScale = number("emeraldAlphaScale", 0f..1.5f),
    goldAlphaScale = number("goldAlphaScale", 0f..1.5f),
    localStretchScale = number("localStretchScale", 0f..1.5f),
    particleDensityScale = number("particleDensityScale", 0f..2f),
    localBloomScale = number("localBloomScale", 0f..1.5f),
    leftRightPhaseOffsetMs = number("leftRightPhaseOffsetMs", 0f..100f),
  )
}.getOrNull()

private fun org.json.JSONArray.strings(): List<String> =
  (0 until length()).map { getString(it) }
