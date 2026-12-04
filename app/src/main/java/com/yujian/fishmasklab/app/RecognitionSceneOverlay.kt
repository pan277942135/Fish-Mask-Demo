package com.yujian.fishmasklab.app

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.DeepLakeBackground
import com.example.ui.theme.DeepLakeBorder
import com.example.ui.theme.DeepLakeSurfaceElevated
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.domain.RecognitionErrorReason
import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutState
import com.yujian.fishmasklab.integration.orb.task.RecognitionSceneLayoutSnapshot
import com.yujian.fishmasklab.integration.orb.task.Tab2RectPx
import com.yujian.fishmasklab.renderer.ContourGateIdentity
import com.yujian.fishmasklab.runtime.FishClassificationStatus
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun RecognitionSceneOverlay(
  uiState: FishMaskUiState,
  geometry: RecognitionSceneGeometry?,
  layoutSnapshot: RecognitionSceneLayoutSnapshot?,
  sceneVisible: Boolean,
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
  val density = LocalDensity.current
  val statusRect = geometry?.statusRect?.takeIf { it.isValid() }
  val layoutFailure = geometry?.layoutFailureReason
    ?: layoutSnapshot?.layoutFailureReason
  val layoutUnsatisfiable = geometry?.layoutState == RecognitionSceneLayoutState.VISUAL_LAYOUT_UNSATISFIABLE ||
    layoutSnapshot?.layoutState == RecognitionSceneLayoutState.VISUAL_LAYOUT_UNSATISFIABLE

  Box(modifier = modifier.fillMaxSize()) {
    if (statusRect != null) {
      val statusWidth = with(density) { statusRect.widthPx.toDp() }
      val statusHeight = with(density) { statusRect.heightPx.toDp() }
      val statusTop = with(density) { statusRect.topPx.toDp() }
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .offset(y = statusTop)
          .width(statusWidth)
          .height(statusHeight),
        contentAlignment = Alignment.Center,
      ) {
        when {
          layoutUnsatisfiable -> Text(
            text = "场景空间不足",
            color = ErrorCoral,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
          )
          uiState.pipelineState == PipelineState.ERROR -> Unit
          isRevealValidForCurrentIdentity(uiState) -> FishSpeciesReveal(
            uiState = uiState,
            statusRectPx = statusRect,
            onSpeciesRevealTextDrawn = onSpeciesRevealTextDrawn,
          )
          uiState.isProcessing || !sceneVisible || (uiState.isResultVisible && !uiState.recognitionResultReady) ->
            ProcessingStatusPill(
              pipelineState = uiState.pipelineState,
              sceneVisible = sceneVisible,
              modifier = Modifier,
            )
          uiState.photoGenerationId > 0L -> FishSpeciesReveal(
            uiState = uiState,
            statusRectPx = statusRect,
            onSpeciesRevealTextDrawn = onSpeciesRevealTextDrawn,
          )
        }
      }
    }

    if (layoutUnsatisfiable) {
      Surface(
        modifier = Modifier
          .align(Alignment.Center)
          .fillMaxWidth(0.88f)
          .testTag("recognition_scene_layout_error"),
        color = DeepLakeBackground.copy(alpha = 0.94f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.7f)),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("VISUAL_LAYOUT_UNSATISFIABLE", color = ErrorCoral, fontWeight = FontWeight.SemiBold)
          Text(
            layoutFailure.orEmpty(),
            color = TextSecondary,
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
    } else if (uiState.pipelineState == PipelineState.ERROR) {
      ErrorStatusCard(
        reason = uiState.errorReason ?: RecognitionErrorReason.RECOGNITION_INCOMPLETE,
        diagnosticDetail = uiState.diagnosticDetail,
        modifier = Modifier
          .align(Alignment.Center)
          .fillMaxWidth(0.88f),
      )
    }

    geometry?.resultActionRect?.takeIf { it.isValid() }?.let { actionRect ->
      val left = with(density) { actionRect.leftPx.toDp() }
      val top = with(density) { actionRect.topPx.toDp() }
      val width = with(density) { actionRect.widthPx.toDp() }
      val height = with(density) { actionRect.heightPx.toDp() }
      RecognitionSceneResultActions(
        uiState = uiState,
        speciesTextVisibleTimestampNs =
          uiState.speciesRevealPresentationReceipt?.visibleSinceTimestampNs ?: 0L,
        onResultHandoffPresented = onResultHandoffPresented,
        onResultActionsFrameCommitted = onResultActionsFrameCommitted,
        onResultHandoffTimedOut = onResultHandoffTimedOut,
        onChangePhoto = onChangePhoto,
        onReplay = onReplay,
        onRetrySelect = onRetrySelect,
        onBackHome = onBackHome,
        modifier = Modifier.offset(x = left, y = top).size(width = width, height = height),
      )
    }
  }
}

private fun isRevealValidForCurrentIdentity(uiState: FishMaskUiState): Boolean {
  val identity = uiState.activeContourGateIdentity
  return uiState.recognitionResultReady && uiState.classificationTerminal &&
    isValidSpeciesRevealReceipt(uiState.speciesRevealReceipt, identity)
}

@Composable
private fun RecognitionSceneResultActions(
  uiState: FishMaskUiState,
  speciesTextVisibleTimestampNs: Long,
  onResultHandoffPresented: (ContourGateIdentity, Long) -> Unit,
  onResultActionsFrameCommitted: (ResultActionsPresentationReceipt) -> Unit,
  onResultHandoffTimedOut: (ContourGateIdentity, Long) -> Unit,
  onChangePhoto: () -> Unit,
  onReplay: () -> Unit,
  onRetrySelect: () -> Unit,
  onBackHome: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val handoffIdentity = uiState.activeContourGateIdentity
  val view = LocalView.current
  val resultActionsReceiptSubmitted = remember(
    handoffIdentity,
    uiState.resultHandoffReceipt?.frameTimestampNs,
  ) { AtomicBoolean(false) }
  var resultActionsBoundsPx by remember(handoffIdentity) { mutableStateOf<Tab2RectPx?>(null) }
  val handoffPresented = uiState.pipelineState == PipelineState.RESULT &&
    uiState.recognitionResultReady &&
    isValidSpeciesRevealReceipt(uiState.speciesRevealReceipt, handoffIdentity) &&
    isValidSpeciesRevealPresentationReceipt(
      uiState.speciesRevealPresentationReceipt,
      uiState.speciesRevealReceipt,
      handoffIdentity,
    ) &&
    isValidResultHandoffReceipt(uiState.resultHandoffReceipt, handoffIdentity)
  val handoffPending = uiState.pipelineState == PipelineState.RESULT &&
    uiState.recognitionResultReady &&
    isValidSpeciesRevealReceipt(uiState.speciesRevealReceipt, handoffIdentity) &&
    isValidContourStabilityReceipt(uiState.contourStabilityReceipt, handoffIdentity) &&
    !isValidResultHandoffReceipt(uiState.resultHandoffReceipt, handoffIdentity)
  LaunchedEffect(handoffIdentity, handoffPending, speciesTextVisibleTimestampNs) {
    val identity = handoffIdentity ?: return@LaunchedEffect
    if (!handoffPending) return@LaunchedEffect
    if (speciesTextVisibleTimestampNs > 0L) {
      val revealTimestampNs = uiState.speciesRevealReceipt?.timestampNs ?: return@LaunchedEffect
      val revealDwellStartsAtNs = maxOf(revealTimestampNs, speciesTextVisibleTimestampNs)
      val earliestHandoffTimestampNs = revealDwellStartsAtNs + SPECIES_REVEAL_MINIMUM_DWELL_NS
      while (SystemClock.elapsedRealtimeNanos() < earliestHandoffTimestampNs) {
        withFrameNanos { }
      }
      onResultHandoffPresented(identity, SystemClock.elapsedRealtimeNanos())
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

  if (uiState.isProcessing || handoffPending || handoffPresented || uiState.pipelineState == PipelineState.ERROR) {
    Column(
      modifier = modifier
        .fillMaxWidth()
        .widthIn(max = 560.dp)
        .then(if (handoffPresented) Modifier.testTag("result_handoff_page") else Modifier),
      verticalArrangement = Arrangement.Center,
    ) {
      when {
        uiState.isProcessing -> Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          TextButton(
            onClick = onBackHome,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("btn_cancel_processing"),
          ) {
            Text(stringResource(R.string.action_cancel), color = TextPrimary)
          }
        }
        handoffPending -> Surface(
          modifier = Modifier.fillMaxWidth().height(54.dp).testTag("result_handoff_pending"),
          color = DeepLakeBackground.copy(alpha = 0.92f),
          shape = RoundedCornerShape(16.dp),
          border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.48f)),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = uiState.speciesRevealReceipt?.displayNameZh?.takeIf(String::isNotBlank) ?: "识别完成",
              color = ChampagneGoldBright,
              fontWeight = FontWeight.SemiBold,
              textAlign = TextAlign.Center,
            )
          }
        }
        handoffPresented -> Row(
          modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
              val bounds = coordinates.boundsInRoot()
              resultActionsBoundsPx = Tab2RectPx(bounds.left, bounds.top, bounds.right, bounds.bottom)
            }
            .drawWithContent {
              drawContent()
              val identity = handoffIdentity ?: return@drawWithContent
              if (!resultActionsReceiptSubmitted.compareAndSet(false, true)) return@drawWithContent
              val bounds = resultActionsBoundsPx
              if (bounds == null || !bounds.isValid()) {
                resultActionsReceiptSubmitted.set(false)
                return@drawWithContent
              }
              val drawTimestampNs = SystemClock.elapsedRealtimeNanos().coerceAtLeast(1L)
              fun submit(frameCommitTimestampNs: Long) {
                onResultActionsFrameCommitted(
                  ResultActionsPresentationReceipt(
                    identity = identity,
                    drawTimestampNs = drawTimestampNs,
                    frameCommitTimestampNs = frameCommitTimestampNs,
                    boundsPx = bounds,
                  ),
                )
              }
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val observer = view.viewTreeObserver
                if (observer.isAlive) {
                  val registered = runCatching {
                    observer.registerFrameCommitCallback {
                      submit(SystemClock.elapsedRealtimeNanos().coerceAtLeast(drawTimestampNs))
                    }
                  }.isSuccess
                  if (!registered) resultActionsReceiptSubmitted.set(false)
                } else {
                  submit(0L)
                }
              } else {
                submit(0L)
              }
            },
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SecondaryTealButton(
            text = stringResource(R.string.action_change_photo),
            icon = Icons.Default.SwapHoriz,
            onClick = onChangePhoto,
            modifier = Modifier.weight(1f).testTag("btn_change_photo"),
          )
          PrimaryChampagneButton(
            text = stringResource(R.string.action_replay),
            icon = Icons.Default.Refresh,
            onClick = onReplay,
            modifier = Modifier.weight(1f).testTag("btn_replay"),
          )
        }
        uiState.pipelineState == PipelineState.ERROR -> Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          SecondaryTealButton(
            text = stringResource(R.string.action_back_home),
            icon = null,
            onClick = onBackHome,
            modifier = Modifier.weight(1f).testTag("btn_back_home"),
          )
          PrimaryChampagneButton(
            text = stringResource(R.string.action_retry_pick),
            icon = Icons.Default.SwapHoriz,
            onClick = onRetrySelect,
            modifier = Modifier.weight(1.3f).testTag("btn_retry_pick"),
          )
        }
      }
    }
  }
}

@Composable
private fun ProcessingStatusPill(
  pipelineState: PipelineState,
  sceneVisible: Boolean,
  modifier: Modifier = Modifier,
) {
  val label = when {
    !sceneVisible -> "正在准备水下场景"
    else -> when (pipelineState) {
      PipelineState.PHOTO_SELECTED, PipelineState.MODEL_LOADING -> stringResource(R.string.status_preparing_photo)
      PipelineState.DETECTING, PipelineState.YOLOX_RESULT_VALIDATION -> stringResource(R.string.status_finding_fish)
      PipelineState.SAM_PREPROCESSING,
      PipelineState.SAM_ENCODER,
      PipelineState.PROMPT_BUILDING,
      PipelineState.SAM_DECODER,
      PipelineState.MASK_POSTPROCESSING,
      PipelineState.MASK_CANDIDATE_RANKING,
      PipelineState.MASK_QUALITY_GATE -> stringResource(R.string.status_segmenting_edge)
      PipelineState.BUILDING_CONTOUR -> stringResource(R.string.status_building_contour)
      PipelineState.PLAYING -> stringResource(R.string.status_lighting_catch)
      else -> "正在理解照片"
    }
  }
  Surface(
    modifier = modifier.testTag("processing_status_pill"),
    color = DeepLakeBackground.copy(alpha = 0.76f),
    shape = RoundedCornerShape(28.dp),
    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(16.dp),
        color = ChampagneGoldBright,
        strokeWidth = 2.dp,
      )
      Text(text = label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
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
    modifier = modifier.testTag("error_status_card"),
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
        Text(headline, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        if (!diagnosticDetail.isNullOrBlank()) {
          Text(diagnosticDetail, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
      }
    }
  }
}

@Composable
private fun FishSpeciesReveal(
  uiState: FishMaskUiState,
  statusRectPx: Tab2RectPx,
  onSpeciesRevealTextDrawn: (SpeciesRevealPresentationReceipt) -> Unit,
) {
  val identity = uiState.activeContourGateIdentity
  val view = LocalView.current
  val presentationReceiptSubmitted = remember(identity) { AtomicBoolean(false) }
  val receipt = uiState.speciesRevealReceipt.takeIf {
    uiState.recognitionResultReady && uiState.classificationTerminal &&
      isValidSpeciesRevealReceipt(it, identity)
  }
  val classificationPending = identity != null && uiState.contourStabilityReceipt?.identity == identity &&
    uiState.classifierStatus in setOf(FishClassificationStatus.WAITING_MODEL, FishClassificationStatus.CLASSIFYING)
  val label = speciesRevealDisplayText(receipt)
    ?: if (classificationPending) "正在识别鱼种…" else ""
  Box(
    modifier = Modifier.fillMaxSize().testTag("fish_species_reveal"),
    contentAlignment = Alignment.Center,
  ) {
    if (label.isNotEmpty()) {
      var textBoundsPx by remember(identity) { mutableStateOf<Tab2RectPx?>(null) }
      Text(
        text = label,
        modifier = Modifier
          .testTag(
            if (receipt?.classifierStatus in setOf(FishClassificationStatus.SUCCESS, FishClassificationStatus.CONFIRM))
              "fish_species_name" else "fish_species_status",
          )
          .onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            textBoundsPx = Tab2RectPx(bounds.left, bounds.top, bounds.right, bounds.bottom)
          }
          .drawWithContent {
            drawContent()
            val currentReceipt = receipt ?: return@drawWithContent
            val bounds = textBoundsPx ?: return@drawWithContent
            if (!presentationReceiptSubmitted.compareAndSet(false, true)) return@drawWithContent
            val textDrawTimestampNs = SystemClock.elapsedRealtimeNanos().coerceAtLeast(1L)
            fun submit(frameCommitTimestampNs: Long) {
              onSpeciesRevealTextDrawn(
                SpeciesRevealPresentationReceipt(
                  identity = currentReceipt.identity,
                  displayText = label,
                  textBoundsPx = bounds,
                  statusRectPx = statusRectPx,
                  timestampNs = textDrawTimestampNs,
                  frameCommitTimestampNs = frameCommitTimestampNs,
                ),
              )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
              val observer = view.viewTreeObserver
              if (observer.isAlive) {
                val registered = runCatching {
                  observer.registerFrameCommitCallback {
                    submit(SystemClock.elapsedRealtimeNanos().coerceAtLeast(textDrawTimestampNs))
                  }
                }.isSuccess
                if (!registered) presentationReceiptSubmitted.set(false)
              } else {
                submit(0L)
              }
            } else {
              submit(0L)
            }
          },
        color = ChampagneGoldBright,
        fontSize = 22.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
      )
    }
  }
}

@Composable
internal fun PrimaryChampagneButton(
  text: String,
  icon: ImageVector,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    modifier = modifier.height(54.dp),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = DeepLakeBackground),
    contentPadding = PaddingValues(horizontal = 20.dp),
  ) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
    Spacer(modifier = Modifier.size(8.dp))
    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
  }
}

@Composable
internal fun SecondaryTealButton(
  text: String,
  icon: ImageVector?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = modifier.height(54.dp).border(1.dp, DeepLakeBorder, RoundedCornerShape(16.dp)),
    shape = RoundedCornerShape(16.dp),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = DeepLakeSurfaceElevated.copy(alpha = 0.72f),
      contentColor = TextPrimary,
    ),
    border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
    contentPadding = PaddingValues(horizontal = 20.dp),
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.size(8.dp))
    }
    Text(text, style = MaterialTheme.typography.labelLarge)
  }
}
