package com.yujian.fishmasklab.app

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest
import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutSnapshot
import com.yujian.fishmasklab.integration.orb.task.Tab2DebugOptions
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
      debugOptions = Tab2DebugOptions.Default,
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
              detectTapGestures { offset ->
                onTapViewport(offset.x, offset.y, photoSlot.widthPx, photoSlot.heightPx)
              }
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
  }
}
