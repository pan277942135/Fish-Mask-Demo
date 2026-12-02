package com.yujian.fishmasklab.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.BuildConfig
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CyanAura
import com.example.ui.theme.DeepLakeBackground
import com.example.ui.theme.DeepLakeBorder
import com.example.ui.theme.DeepLakeSurface
import com.example.ui.theme.DeepLakeSurfaceElevated
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.IceCyanHighlight
import com.example.ui.theme.LakeTealAccent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.domain.RecognitionErrorReason
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import com.yujian.fishmasklab.runtime.RuntimeDiagnosticsStore
import com.yujian.fishmasklab.runtime.FishClassificationStatus
import com.yujian.fishmasklab.renderer.ContourDrawReceipt
import com.yujian.fishmasklab.renderer.FishContourGlowCanvas
import com.yujian.fishmasklab.renderer.rememberAnimationTimelineState
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus
import com.yujian.fishmasklab.renderer.ContourGateIdentity
import com.yujian.fishmasklab.integration.orb.task.Tab2DebugOptions
import com.yujian.fishmasklab.integration.orb.task.TaskSceneLayoutSnapshot
import java.util.UUID
import com.yujian.fishmasklab.integration.orb.ui.Tab2WaterWorldCanvas

private data class WindowBounds(
  val left: Float,
  val top: Float,
  val width: Float,
  val height: Float,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FishMaskHomeScreen(
  viewModel: FishMaskViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      viewModel.onPhotoPicked(uri)
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      viewModel.openCamera()
    } else {
      viewModel.onCameraPermissionDenied()
    }
  }

  val diagnosticExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/zip"),
  ) { uri ->
    if (uri != null) viewModel.exportDiagnosticLogs(uri)
  }

  val launchCameraFlow = {
    val hasPerm = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.CAMERA,
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPerm) {
      viewModel.openCamera()
    } else {
      cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }
  }

  val launchGalleryFlow = {
    viewModel.dismissSourceSheet()
    photoPickerLauncher.launch(
      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
    )
  }

  val deniedMsg = stringResource(R.string.camera_permission_denied)
  LaunchedEffect(uiState.cameraPermissionDenied) {
    if (uiState.cameraPermissionDenied) {
      snackbarHostState.showSnackbar(deniedMsg)
      viewModel.dismissPermissionNotice()
    }
  }

  LaunchedEffect(viewModel) {
    withFrameNanos { }
    withFrameNanos { }
    viewModel.onFirstFramePresented()
  }

  LaunchedEffect(uiState.diagnosticExportMessage) {
    val message = uiState.diagnosticExportMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    viewModel.onDiagnosticExportMessageShown()
  }

  if (uiState.isCameraOpen) {
    CameraCaptureScreen(
      onPhotoCaptured = viewModel::onPhotoCaptured,
      onClose = viewModel::closeCamera,
    )
    return
  }

  // System Back cancels processing or returns from error cleanly
  BackHandler(enabled = uiState.isProcessing || uiState.pipelineState == PipelineState.ERROR) {
    viewModel.cancelAndResetToEmpty()
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.radialGradient(
          colors = listOf(
            Color(0xFF0B3540),
            DeepLakeBackground,
            Color(0xFF020D11),
          ),
        ),
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Brand Header
      BrandHeader(
        showSubtitle = uiState.pipelineState == PipelineState.EMPTY,
      )

      // Core Workspace Area
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center,
      ) {
        AnimatedContent(
          targetState = uiState.pipelineState == PipelineState.EMPTY,
          transitionSpec = { fadeIn() togetherWith fadeOut() },
          label = "screen_stage_transition",
        ) { isEmpty ->
          if (isEmpty) {
            EmptyHeroSection(
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            PhotoStageSection(
              uiState = uiState,
              onTapViewport = viewModel::onTapViewport,
              onTimelineInitialCompleted = viewModel::onTimelineInitialWindowCompleted,
              onFpsSampled = viewModel::onFpsSampled,
              onContourGateIdentityChanged = viewModel::onContourGateIdentityChanged,
              onContourFullyDrawn = viewModel::onContourFullyDrawn,
              onContourStable = viewModel::onContourStable,
              onContourGateTimeout = viewModel::onContourGateTimeout,
              currentPhotoGenerationId = viewModel::currentPhotoGenerationId,
              currentSessionId = viewModel::currentRecognitionSessionId,
              onVisualHostCreated = viewModel::onVisualHostCreated,
              onVisualRuntimeStatusChanged = viewModel::onVisualRuntimeStatusChanged,
              currentTaskId = viewModel::currentActiveTaskId,
              createPhotoUploadRequest = viewModel::createPhotoTextureUploadRequest,
              onPhotoUploadReceipt = viewModel::onPhotoTextureUploadReceipt,
              onFishEnergyArrived = viewModel::onFishEnergyArrived,
            )
          }
        }
      }

      // Bottom Controls per Page State
      BottomActionArea(
        uiState = uiState,
        onResultHandoffPresented = viewModel::onResultHandoffPresented,
        onResultHandoffTimedOut = viewModel::onResultHandoffTimedOut,
        onTakePhoto = launchCameraFlow,
        onPickPhoto = launchGalleryFlow,
        onChangePhoto = viewModel::openSourceSheet,
        onReplay = viewModel::onReplayClicked,
        onRetrySelect = viewModel::openSourceSheet,
        onBackHome = viewModel::cancelAndResetToEmpty,
      )
    }

    if (BuildConfig.DEBUG) {
      TextButton(
        onClick = { diagnosticExportLauncher.launch(RuntimeDiagnosticsStore.defaultZipFileName()) },
        modifier = Modifier
          .align(Alignment.TopEnd)
          .statusBarsPadding()
          .padding(end = 12.dp, top = 4.dp),
      ) {
        Text("导出诊断 ZIP", color = ChampagneGold, fontSize = 11.sp)
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(16.dp),
    )

    if (uiState.isSourceSheetVisible) {
      val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
      ModalBottomSheet(
        onDismissRequest = viewModel::dismissSourceSheet,
        sheetState = sheetState,
        containerColor = DeepLakeSurface,
        contentColor = TextPrimary,
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = stringResource(R.string.source_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            color = ChampagneGold,
          )
          Spacer(modifier = Modifier.height(4.dp))
          PrimaryChampagneButton(
            text = stringResource(R.string.action_take_photo),
            icon = Icons.Default.CameraAlt,
            onClick = launchCameraFlow,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("sheet_take_photo"),
          )
          SecondaryTealButton(
            text = stringResource(R.string.action_pick_photo),
            icon = Icons.Default.PhotoLibrary,
            onClick = launchGalleryFlow,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("sheet_pick_photo"),
          )
        }
      }
    }
  }
}

@Composable
private fun BrandHeader(showSubtitle: Boolean) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 16.dp, bottom = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.brand_title),
      style = MaterialTheme.typography.displaySmall.copy(
        fontSize = if (showSubtitle) 26.sp else 20.sp,
        letterSpacing = 5.sp,
      ),
      color = TextPrimary,
    )
    if (showSubtitle) {
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = stringResource(R.string.brand_subtitle),
        style = MaterialTheme.typography.labelSmall,
        color = ChampagneGold.copy(alpha = 0.88f),
      )
    }
  }
}

@Composable
private fun EmptyHeroSection(modifier: Modifier = Modifier) {
  Column(
    modifier = modifier
      .widthIn(max = 560.dp)
      .padding(horizontal = 28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    // Minimalist fish catch luminous emblem
    FishEmblemArtwork(
      modifier = Modifier
        .size(210.dp)
        .padding(bottom = 12.dp),
    )

    Spacer(modifier = Modifier.height(20.dp))

    Text(
      text = stringResource(R.string.empty_headline),
      style = MaterialTheme.typography.headlineMedium,
      color = TextPrimary,
      textAlign = TextAlign.Center,
    )

    Spacer(modifier = Modifier.height(10.dp))

    Text(
      text = stringResource(R.string.empty_subhead),
      style = MaterialTheme.typography.bodyLarge,
      color = TextSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FishEmblemArtwork(modifier: Modifier = Modifier) {
  val cd = stringResource(R.string.cd_brand_emblem)
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.48f

    // Deep lake ambient halo
    drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(
          LakeTealAccent.copy(alpha = 0.30f),
          CyanAura.copy(alpha = 0.10f),
          Color.Transparent,
        ),
        center = Offset(cx, cy),
        radius = w * 0.48f,
      ),
      radius = w * 0.48f,
      center = Offset(cx, cy),
    )

    // Subtle concentric water rings
    drawArc(
      color = ChampagneGold.copy(alpha = 0.32f),
      startAngle = 15f,
      sweepAngle = 150f,
      useCenter = false,
      topLeft = Offset(cx - w * 0.34f, cy + h * 0.16f),
      size = androidx.compose.ui.geometry.Size(w * 0.68f, h * 0.16f),
      style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
    )
    drawArc(
      color = CyanAura.copy(alpha = 0.24f),
      startAngle = 25f,
      sweepAngle = 130f,
      useCenter = false,
      topLeft = Offset(cx - w * 0.24f, cy + h * 0.20f),
      size = androidx.compose.ui.geometry.Size(w * 0.48f, h * 0.10f),
      style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
    )

    // Blue-gold sleek fish silhouette contour
    val fishPath = Path().apply {
      moveTo(cx - w * 0.28f, cy + h * 0.04f)
      cubicTo(
        cx - w * 0.14f,
        cy - h * 0.20f,
        cx + w * 0.14f,
        cy - h * 0.18f,
        cx + w * 0.28f,
        cy - h * 0.02f,
      )
      cubicTo(
        cx + w * 0.14f,
        cy + h * 0.14f,
        cx - w * 0.12f,
        cy + h * 0.15f,
        cx - w * 0.28f,
        cy + h * 0.04f,
      )
      // Tail fin
      moveTo(cx - w * 0.26f, cy + h * 0.03f)
      lineTo(cx - w * 0.36f, cy - h * 0.09f)
      cubicTo(
        cx - w * 0.32f,
        cy + h * 0.02f,
        cx - w * 0.32f,
        cy + h * 0.05f,
        cx - w * 0.36f,
        cy + h * 0.14f,
      )
      close()
    }

    val blueGoldBrush = Brush.linearGradient(
      colors = listOf(
        CyanAura,
        IceCyanHighlight,
        ChampagneGoldBright,
        CyanAura,
      ),
      start = Offset(cx - w * 0.35f, cy - h * 0.20f),
      end = Offset(cx + w * 0.30f, cy + h * 0.18f),
    )

    drawPath(
      path = fishPath,
      color = Color(0xFF063B46).copy(alpha = 0.85f),
      style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = fishPath,
      brush = blueGoldBrush,
      style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    // Eye jewel
    drawCircle(
      color = ChampagneGoldBright,
      radius = 2.8.dp.toPx(),
      center = Offset(cx + w * 0.18f, cy - h * 0.03f),
    )
    val unused = cd
  }
}

@Composable
private fun PhotoStageSection(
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
  onVisualRuntimeStatusChanged: (Tab2WaterWorldRuntimeStatus) -> Unit,
  createPhotoUploadRequest: (Long, Long) -> com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest?,
  onPhotoUploadReceipt: (PhotoTextureUploadReceipt) -> Unit,
  onFishEnergyArrived: (FishEnergyBranchDrawReceipt) -> Unit,
) {
  val bitmap: Bitmap? = uiState.displayBitmap
  val mapper: ImageCoordinateMapper? = uiState.coordinateMapper

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 16.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    val visualHostInstanceId = remember { UUID.randomUUID().toString() }
    val glOwnsPhoto = uiState.visualRuntimeStatus?.let { status ->
      status.hostInstanceId == visualHostInstanceId &&
        status.photoGenerationId == uiState.photoGenerationId &&
        status.taskId == uiState.taskId && status.replayToken == uiState.replayToken.toLong() &&
        status.photoDisplayReady
    } == true
    LaunchedEffect(visualHostInstanceId, uiState.photoGenerationId) {
      onVisualHostCreated(visualHostInstanceId, uiState.photoGenerationId)
    }
    val density = LocalDensity.current
    val viewportWidthPx = with(density) { maxWidth.toPx() }
    val viewportHeightPx = with(density) { maxHeight.toPx() }

    val displayRect = remember(mapper, viewportWidthPx, viewportHeightPx) {
      mapper?.computeDisplayRect(viewportWidthPx, viewportHeightPx)
    }
    var viewportBounds by remember { mutableStateOf<WindowBounds?>(null) }
    var surfaceBounds by remember { mutableStateOf<WindowBounds?>(null) }
    val liveLayout = remember(viewportBounds, surfaceBounds, displayRect, density) {
      val view = viewportBounds
      val surface = surfaceBounds
      val fitted = displayRect
      if (view == null || surface == null || fitted == null || fitted.width <= 1f || fitted.height <= 1f) {
        null
      } else {
        TaskSceneLayoutSnapshot.fromComposeWindowBounds(
          surfaceWindowLeftPx = surface.left,
          surfaceWindowTopPx = surface.top,
          surfaceWidthPx = surface.width.toInt(),
          surfaceHeightPx = surface.height.toInt(),
          photoWindowLeftPx = view.left + fitted.left,
          photoWindowTopPx = view.top + fitted.top,
          photoWindowRightPx = view.left + fitted.right,
          photoWindowBottomPx = view.top + fitted.bottom,
          photoCornerRadiusPx = with(density) { 18.dp.toPx() },
        )
      }
    }
    val contourIdentity = uiState.contourIdentity.takeIf { uiState.contourData != null }
    val runtimeStatus = uiState.visualRuntimeStatus
    val contourSessionId = runtimeStatus?.sessionId?.takeIf { it.isNotBlank() }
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
        runtimeStatus.glContextEpoch,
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
    ) {
      if (contourIdentity == null || drawIdentity == null || displayRect == null || liveLayout == null || contourSessionId == null ||
        runtimeStatus.hostInstanceId != visualHostInstanceId ||
        runtimeStatus.photoGenerationId != uiState.photoGenerationId || runtimeStatus.taskId != uiState.taskId ||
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
            "sessionIdReady" to (contourSessionId != null),
            "drawIdentityReady" to (drawIdentity != null),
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

    Box(
      modifier = Modifier
        .fillMaxSize()
        .testTag("result_photo_viewport")
        .onGloballyPositioned { coords ->
          val pos = coords.positionInWindow()
          viewportBounds = WindowBounds(pos.x, pos.y, coords.size.width.toFloat(), coords.size.height.toFloat())
        }
        .pointerInput(uiState.isResultVisible, mapper, viewportWidthPx, viewportHeightPx) {
          if (uiState.isResultVisible && mapper != null) {
            detectTapGestures { offset ->
              onTapViewport(offset.x, offset.y, viewportWidthPx, viewportHeightPx)
            }
          }
        },
      contentAlignment = Alignment.Center,
    ) {
      if (bitmap != null && !bitmap.isRecycled) {
        if (!glOwnsPhoto) {
          val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
          Image(
            bitmap = imageBitmap,
            contentDescription = stringResource(R.string.cd_catch_photo),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
          )
        }
        Tab2WaterWorldCanvas(
          layoutSnapshot = liveLayout,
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
            surfaceBounds = WindowBounds(left, top, width.toFloat(), height.toFloat())
          },
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Normal path starts on a real branch receipt. Branch-module failure may use this same
      // real contour renderer only after an explicit degraded-fallback authorization.
      if (uiState.isResultVisible && uiState.contourData != null && displayRect != null &&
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
          gateIdentity = contourGateIdentity ?: return@Box,
          config = uiState.contourConfig,
          modifier = Modifier.fillMaxSize(),
        )
      }

      // Page B: Real event-driven processing status pill (no BBox, no debug mask, no percentage)
      if (uiState.isProcessing) {
        ProcessingStatusPill(
          pipelineState = uiState.pipelineState,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 16.dp),
        )
      }

      // Page D: Honest error overlay keeping original photo visible
      if (uiState.pipelineState == PipelineState.ERROR) {
        ErrorStatusCard(
          reason = uiState.errorReason ?: RecognitionErrorReason.RECOGNITION_INCOMPLETE,
          diagnosticDetail = uiState.diagnosticDetail,
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 12.dp)
            .widthIn(max = 460.dp),
        )
      }
    }
  }
}

@Composable
private fun ProcessingStatusPill(
  pipelineState: PipelineState,
  modifier: Modifier = Modifier,
) {
  val label = when (pipelineState) {
    PipelineState.PHOTO_SELECTED,
    PipelineState.MODEL_LOADING,
    -> stringResource(R.string.status_preparing_photo)
    PipelineState.DETECTING,
    PipelineState.YOLOX_RESULT_VALIDATION,
    -> stringResource(R.string.status_finding_fish)
    PipelineState.SAM_PREPROCESSING,
    PipelineState.SAM_ENCODER,
    PipelineState.PROMPT_BUILDING,
    PipelineState.SAM_DECODER,
    PipelineState.MASK_POSTPROCESSING,
    PipelineState.MASK_CANDIDATE_RANKING,
    PipelineState.MASK_QUALITY_GATE,
    -> stringResource(R.string.status_segmenting_edge)
    PipelineState.BUILDING_CONTOUR -> stringResource(R.string.status_building_contour)
    PipelineState.PLAYING -> stringResource(R.string.status_lighting_catch)
    else -> stringResource(R.string.status_preparing_photo)
  }

  Surface(
    modifier = modifier.testTag("processing_status_pill"),
    color = DeepLakeBackground.copy(alpha = 0.82f),
    shape = RoundedCornerShape(28.dp),
    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(18.dp),
        color = ChampagneGoldBright,
        strokeWidth = 2.dp,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
    }
  }
}

@Composable
private fun ErrorStatusCard(
  reason: RecognitionErrorReason,
  diagnosticDetail: String?,
  modifier: Modifier = Modifier,
) {
  val headline = when (reason) {
    RecognitionErrorReason.NO_CLEAR_FISH -> stringResource(R.string.error_no_clear_fish)
    RecognitionErrorReason.SEGMENTATION_FAILED -> stringResource(R.string.error_segmentation_failed)
    RecognitionErrorReason.MODEL_INIT_FAILED -> stringResource(R.string.error_model_init_failed)
    RecognitionErrorReason.RECOGNITION_INCOMPLETE -> stringResource(R.string.error_recognition_incomplete)
  }

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("error_status_card"),
    color = DeepLakeBackground.copy(alpha = 0.90f),
    shape = RoundedCornerShape(20.dp),
    border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.45f)),
  ) {
    Row(
      modifier = Modifier.padding(16.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Outlined.ErrorOutline,
        contentDescription = headline,
        tint = ErrorCoral,
        modifier = Modifier.size(22.dp),
      )
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = headline,
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
        if (!diagnosticDetail.isNullOrBlank()) {
          Text(
            text = diagnosticDetail,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }
      }
    }
  }
}

@Composable
private fun BottomActionArea(
  uiState: FishMaskUiState,
  onResultHandoffPresented: (ContourGateIdentity, Long) -> Unit,
  onResultHandoffTimedOut: (ContourGateIdentity, Long) -> Unit,
  onTakePhoto: () -> Unit,
  onPickPhoto: () -> Unit,
  onChangePhoto: () -> Unit,
  onReplay: () -> Unit,
  onRetrySelect: () -> Unit,
  onBackHome: () -> Unit,
) {
  val handoffIdentity = uiState.activeContourGateIdentity
  val resultHandoffPresented = uiState.pipelineState == PipelineState.RESULT &&
    uiState.recognitionResultReady &&
    isValidSpeciesRevealReceipt(uiState.speciesRevealReceipt, handoffIdentity) &&
    isValidResultHandoffReceipt(uiState.resultHandoffReceipt, handoffIdentity)
  val resultHandoffPending = uiState.pipelineState == PipelineState.RESULT &&
    uiState.recognitionResultReady &&
    isValidSpeciesRevealReceipt(uiState.speciesRevealReceipt, handoffIdentity) &&
    isValidContourStabilityReceipt(uiState.contourStabilityReceipt, handoffIdentity) &&
    !isValidResultHandoffReceipt(uiState.resultHandoffReceipt, handoffIdentity)
  var resultDrawTimestampNs by remember(handoffIdentity) { mutableLongStateOf(0L) }
  LaunchedEffect(handoffIdentity, resultHandoffPending, resultDrawTimestampNs) {
    val identity = handoffIdentity ?: return@LaunchedEffect
    if (!resultHandoffPending) return@LaunchedEffect
    if (resultDrawTimestampNs > 0L) {
      onResultHandoffPresented(identity, resultDrawTimestampNs)
      return@LaunchedEffect
    }
    var firstFrameNs = -1L
    while (true) {
      val frameTimestampNs = withFrameNanos { it }
      if (firstFrameNs < 0L) firstFrameNs = frameTimestampNs
      if (frameTimestampNs - firstFrameNs >= 5_000_000_000L) {
        onResultHandoffTimedOut(identity, frameTimestampNs)
        return@LaunchedEffect
      }
    }
  }
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .widthIn(max = 560.dp)
      .padding(horizontal = 24.dp, vertical = 16.dp)
      .then(if (resultHandoffPresented) Modifier.testTag("result_handoff_page") else Modifier)
      .drawWithContent {
        drawContent()
        if (resultHandoffPending && resultDrawTimestampNs == 0L) {
          resultDrawTimestampNs = SystemClock.elapsedRealtimeNanos().coerceAtLeast(1L)
        }
      },
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (uiState.photoGenerationId > 0L) {
      FishSpeciesReveal(uiState)
    }
    when {
      uiState.pipelineState == PipelineState.EMPTY -> {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          PrimaryChampagneButton(
            text = stringResource(R.string.action_take_photo),
            icon = Icons.Default.CameraAlt,
            onClick = onTakePhoto,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("btn_take_photo"),
          )
          SecondaryTealButton(
            text = stringResource(R.string.action_pick_photo),
            icon = Icons.Default.PhotoLibrary,
            onClick = onPickPhoto,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("btn_pick_photo"),
          )
        }
      }

      uiState.isProcessing -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          TextButton(
            onClick = onBackHome,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("btn_cancel_processing"),
          ) {
            Text(
              text = stringResource(R.string.action_cancel),
              style = MaterialTheme.typography.labelLarge,
              color = TextSecondary,
            )
          }
        }
      }

      uiState.isResultVisible -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SecondaryTealButton(
            text = stringResource(R.string.action_change_photo),
            icon = Icons.Default.SwapHoriz,
            onClick = onChangePhoto,
            modifier = Modifier
              .weight(1f)
              .testTag("btn_change_photo"),
          )
          PrimaryChampagneButton(
            text = stringResource(R.string.action_replay),
            icon = Icons.Default.Refresh,
            onClick = onReplay,
            modifier = Modifier
              .weight(1f)
              .testTag("btn_replay"),
          )
        }
      }

      uiState.pipelineState == PipelineState.ERROR -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SecondaryTealButton(
            text = stringResource(R.string.action_back_home),
            icon = null,
            onClick = onBackHome,
            modifier = Modifier
              .weight(1f)
              .testTag("btn_back_home"),
          )
          PrimaryChampagneButton(
            text = stringResource(R.string.action_retry_pick),
            icon = Icons.Default.SwapHoriz,
            onClick = onRetrySelect,
            modifier = Modifier
              .weight(1.3f)
              .testTag("btn_retry_pick"),
          )
        }
      }
    }
  }
}

@Composable
private fun FishSpeciesReveal(uiState: FishMaskUiState) {
  val identity = uiState.activeContourGateIdentity
  val receipt = uiState.speciesRevealReceipt.takeIf {
    uiState.recognitionResultReady && uiState.classificationTerminal &&
      isValidSpeciesRevealReceipt(it, identity)
  }
  val classificationPending = identity != null && uiState.contourStabilityReceipt?.identity == identity &&
    uiState.classifierStatus in setOf(FishClassificationStatus.WAITING_MODEL, FishClassificationStatus.CLASSIFYING)
  val label = when {
    receipt?.classifierStatus == FishClassificationStatus.SUCCESS -> receipt.displayNameZh.orEmpty()
    receipt?.classifierStatus == FishClassificationStatus.CONFIRM -> receipt.displayNameZh?.let { "疑似$it" } ?: "请确认鱼种"
    receipt?.classifierStatus == FishClassificationStatus.UNKNOWN -> "暂未识别出具体鱼种"
    receipt?.classifierStatus == FishClassificationStatus.ERROR -> "鱼种识别暂不可用"
    classificationPending -> "正在识别鱼种…"
    else -> ""
  }
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .height(48.dp)
      .testTag("fish_species_reveal"),
    color = Color.Transparent,
  ) {
    Box(contentAlignment = Alignment.Center) {
      if (label.isNotEmpty()) {
        Text(
          text = label,
          modifier = Modifier.testTag(
            if (receipt?.classifierStatus in setOf(
                FishClassificationStatus.SUCCESS,
                FishClassificationStatus.CONFIRM,
              )
            ) "fish_species_name" else "fish_species_status",
          ),
          color = ChampagneGoldBright,
          fontSize = 24.sp,
          fontWeight = FontWeight.SemiBold,
          textAlign = TextAlign.Center,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun PrimaryChampagneButton(
  text: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    modifier = modifier.height(54.dp),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = ChampagneGold,
      contentColor = DeepLakeBackground,
    ),
    contentPadding = PaddingValues(horizontal = 20.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.size(8.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
  }
}

@Composable
private fun SecondaryTealButton(
  text: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier
      .height(54.dp)
      .border(1.dp, DeepLakeBorder, RoundedCornerShape(16.dp)),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = DeepLakeSurfaceElevated.copy(alpha = 0.72f),
      contentColor = TextPrimary,
    ),
    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
    contentPadding = PaddingValues(horizontal = 20.dp),
  ) {
    if (icon != null) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = ChampagneGold,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.size(8.dp))
    }
    Text(
      text = text,
      style = MaterialTheme.typography.labelLarge,
    )
  }
}
