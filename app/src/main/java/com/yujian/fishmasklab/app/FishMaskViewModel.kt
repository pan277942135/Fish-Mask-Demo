package com.yujian.fishmasklab.app

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.yujian.fishmasklab.domain.ContourData
import com.yujian.fishmasklab.domain.ContourPoint
import com.yujian.fishmasklab.domain.FishDetection
import com.yujian.fishmasklab.domain.FrozenContourConfig
import com.yujian.fishmasklab.domain.FrozenEffect02Config
import com.yujian.fishmasklab.domain.ImageCoordinateMapper
import com.yujian.fishmasklab.domain.MaskQualityGate
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.domain.RecognitionErrorReason
import com.yujian.fishmasklab.runtime.PipelineProgressEvent
import com.yujian.fishmasklab.runtime.FishClassifierAssetAudit
import com.yujian.fishmasklab.runtime.FishClassifierCacheIdentity
import com.yujian.fishmasklab.runtime.FishClassifierPreprocessor
import com.yujian.fishmasklab.runtime.FishClassifierResult
import com.yujian.fishmasklab.runtime.FishClassifierTrace
import com.yujian.fishmasklab.runtime.FishClassificationStatus
import com.yujian.fishmasklab.runtime.FishSpeciesClassifier
import com.yujian.fishmasklab.runtime.StageOutcome
import com.yujian.fishmasklab.runtime.RecognitionPipelineCoordinator
import com.yujian.fishmasklab.runtime.RecognitionPerformanceRecorder
import com.yujian.fishmasklab.runtime.RuntimeDiagnosticsStore
import com.yujian.fishmasklab.runtime.RuntimeStageSpan
import com.yujian.fishmasklab.runtime.RuntimeTelemetry
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import com.yujian.fishmasklab.runtime.ShutdownPhase
import com.yujian.fishmasklab.runtime.SlimSamSegmenter
import com.yujian.fishmasklab.runtime.YoloxFishDetector
import com.yujian.fishmasklab.renderer.ContourGateIdentity
import com.yujian.fishmasklab.renderer.ContourStabilityReceipt
import com.yujian.fishmasklab.integration.orb.task.DisplayBitmapLeaseRegistry
import com.yujian.fishmasklab.integration.orb.task.DisplayBitmapUploadLease
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.integration.orb.task.isValidFishEnergyBranchArrivalReceipt
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus
import com.yujian.fishmasklab.integration.orb.task.Tab2RectPx
import com.yujian.fishmasklab.integration.orb.task.VisualModuleState
import com.yujian.fishmasklab.integration.orb.task.VisualRuntimeFallbackPolicy
import java.io.File
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class FishMaskUiState(
  val pipelineState: PipelineState = PipelineState.EMPTY,
  val photoGenerationId: Long = 0L,
  val taskId: Long = 0L,
  val displayBitmap: Bitmap? = null,
  val uploadedPhotoGenerationId: Long? = null,
  val coordinateMapper: ImageCoordinateMapper? = null,
  val contourData: ContourData? = null,
  val errorReason: RecognitionErrorReason? = null,
  val diagnosticDetail: String? = null,
  val replayToken: Int = 0,
  val isCameraOpen: Boolean = false,
  val isSourceSheetVisible: Boolean = false,
  val cameraPermissionDenied: Boolean = false,
  val contourConfig: FrozenContourConfig = FrozenContourConfig(),
  val effect02Config: FrozenEffect02Config = FrozenEffect02Config(),
  val diagnosticExportMessage: String? = null,
  val classifierStatus: FishClassificationStatus = FishClassificationStatus.IDLE,
  val classifierResult: FishClassifierResult? = null,
  val contourIdentity: String? = null,
  val contourStableRevealKey: String? = null,
  val fishBranchArrivalIdentity: String? = null,
  val visualHostInstanceId: String? = null,
  val visualRuntimeStatus: Tab2WaterWorldRuntimeStatus? = null,
  val visualFallbackContourIdentity: String? = null,
  val animationWindowComplete: Boolean = false,
  val contourDrawComplete: Boolean = false,
  val contourDrawReceipt: ContourDrawCompleteReceipt? = null,
  val activeContourGateIdentity: ContourGateIdentity? = null,
  val contourStable: Boolean = false,
  val classificationTerminal: Boolean = false,
  val recognitionResultReady: Boolean = false,
  val contourStabilityReceipt: ContourStabilityReceipt? = null,
  val speciesRevealReceipt: SpeciesRevealReceipt? = null,
  val speciesRevealPresentationReceipt: SpeciesRevealPresentationReceipt? = null,
  val resultHandoffReceipt: ResultHandoffReceipt? = null,
  val resultActionsPresentationReceipt: ResultActionsPresentationReceipt? = null,
) {
  val isProcessing: Boolean
    get() = pipelineState == PipelineState.PHOTO_SELECTED ||
      pipelineState == PipelineState.MODEL_LOADING ||
      pipelineState == PipelineState.DETECTING ||
      pipelineState == PipelineState.YOLOX_RESULT_VALIDATION ||
      pipelineState == PipelineState.SAM_PREPROCESSING ||
      pipelineState == PipelineState.SAM_ENCODER ||
      pipelineState == PipelineState.PROMPT_BUILDING ||
      pipelineState == PipelineState.SAM_DECODER ||
      pipelineState == PipelineState.MASK_POSTPROCESSING ||
      pipelineState == PipelineState.MASK_CANDIDATE_RANKING ||
      pipelineState == PipelineState.MASK_QUALITY_GATE ||
      pipelineState == PipelineState.BUILDING_CONTOUR

  val isResultVisible: Boolean
    get() = pipelineState == PipelineState.PLAYING || pipelineState == PipelineState.RESULT
}

data class SpeciesRevealReceipt(
  val identity: ContourGateIdentity,
  val classifierStatus: FishClassificationStatus,
  val speciesKey: String?,
  val displayNameZh: String?,
  val score: Float?,
  val classifierCropIdentity: String?,
  val timestampNs: Long,
)

/** A real Compose species Text draw and its hardware-frame presentation inside the status region. */
data class SpeciesRevealPresentationReceipt(
  val identity: ContourGateIdentity,
  val displayText: String,
  val textBoundsPx: Tab2RectPx,
  val statusRectPx: Tab2RectPx,
  val timestampNs: Long,
  val frameCommitTimestampNs: Long = 0L,
) {
  val visibleSinceTimestampNs: Long
    get() = frameCommitTimestampNs.takeIf { it >= timestampNs && it > 0L } ?: timestampNs
}

data class ContourDrawCompleteReceipt(
  val identity: ContourGateIdentity,
  val frameTimestampNs: Long,
)

data class ResultHandoffReceipt(
  val identity: ContourGateIdentity,
  val frameTimestampNs: Long,
)

/** A hardware-committed Compose draw of the actions shown after Result Handoff. */
data class ResultActionsPresentationReceipt(
  val identity: ContourGateIdentity,
  val drawTimestampNs: Long,
  val frameCommitTimestampNs: Long,
  val boundsPx: Tab2RectPx,
)

// Keep the real Chinese reveal visible long enough for the native-resolution display capture
// used by the production evidence flow, while exceeding the existing 1.25 s user-facing minimum.
internal const val SPECIES_REVEAL_MINIMUM_DWELL_NS = 2_500_000_000L

internal fun isSpeciesRevealDwellSatisfied(
  speciesRevealTimestampNs: Long,
  speciesTextVisibleTimestampNs: Long,
  resultHandoffTimestampNs: Long,
): Boolean {
  val visibleStartNs = maxOf(speciesRevealTimestampNs, speciesTextVisibleTimestampNs)
  return speciesRevealTimestampNs > 0L && speciesTextVisibleTimestampNs > 0L &&
    resultHandoffTimestampNs >= visibleStartNs &&
    resultHandoffTimestampNs - visibleStartNs >= SPECIES_REVEAL_MINIMUM_DWELL_NS
}

internal fun speciesRevealDisplayText(receipt: SpeciesRevealReceipt?): String? = when (receipt?.classifierStatus) {
  FishClassificationStatus.SUCCESS -> receipt.displayNameZh?.takeIf(String::isNotBlank)
  FishClassificationStatus.CONFIRM -> receipt.displayNameZh?.takeIf(String::isNotBlank)?.let { "疑似$it" } ?: "请确认鱼种"
  FishClassificationStatus.UNKNOWN -> "暂未识别出具体鱼种"
  FishClassificationStatus.ERROR -> "鱼种识别暂不可用"
  else -> null
}

internal fun isValidSpeciesRevealPresentationReceipt(
  receipt: SpeciesRevealPresentationReceipt?,
  revealReceipt: SpeciesRevealReceipt?,
  identity: ContourGateIdentity?,
): Boolean {
  val currentIdentity = identity ?: return false
  val reveal = revealReceipt ?: return false
  val presentation = receipt ?: return false
  if (!isValidSpeciesRevealReceipt(reveal, currentIdentity)) return false
  val text = presentation.textBoundsPx
  val status = presentation.statusRectPx
  return presentation.identity == currentIdentity &&
    presentation.displayText == speciesRevealDisplayText(reveal) &&
    presentation.timestampNs >= reveal.timestampNs &&
    (presentation.frameCommitTimestampNs == 0L ||
      presentation.frameCommitTimestampNs >= presentation.timestampNs) &&
    text.isValid() && status.isValid() &&
    text.leftPx >= status.leftPx - 1f && text.topPx >= status.topPx - 1f &&
    text.rightPx <= status.rightPx + 1f && text.bottomPx <= status.bottomPx + 1f
}

internal fun isValidContourStabilityReceipt(
  receipt: ContourStabilityReceipt?,
  identity: ContourGateIdentity?,
): Boolean = identity != null && receipt?.let {
  it.identity == identity && it.stableStartNs > 0L &&
    it.durationNs >= 1_000_000_000L && it.frameCount >= 8
} == true

internal fun isValidContourDrawCompleteReceipt(
  receipt: ContourDrawCompleteReceipt?,
  identity: ContourGateIdentity?,
): Boolean = identity != null && receipt?.let {
  it.identity == identity && it.frameTimestampNs > 0L
} == true

internal fun isValidSpeciesRevealReceipt(
  receipt: SpeciesRevealReceipt?,
  identity: ContourGateIdentity?,
): Boolean = identity != null && receipt?.let {
  it.identity == identity && it.timestampNs > 0L && when (it.classifierStatus) {
    FishClassificationStatus.SUCCESS, FishClassificationStatus.CONFIRM ->
      !it.speciesKey.isNullOrBlank() && !it.displayNameZh.isNullOrBlank() && it.score?.isFinite() == true
    FishClassificationStatus.UNKNOWN, FishClassificationStatus.ERROR ->
      it.speciesKey == null && it.displayNameZh == null && it.score == null
    else -> false
  }
} == true

internal fun isValidResultHandoffReceipt(
  receipt: ResultHandoffReceipt?,
  identity: ContourGateIdentity?,
): Boolean = identity != null && receipt?.let {
  it.identity == identity && it.frameTimestampNs > 0L
} == true

private fun ContourGateIdentity.durableKey(): String = listOf(
  sessionId,
  hostInstanceId,
  contextEpoch,
  photoGenerationId,
  taskId,
  replayToken,
  layoutRevision,
  contourIdentity,
  drawIdentity,
).joinToString(":")

class FishMaskViewModel internal constructor(
  application: Application,
  internal val yoloxDetector: YoloxFishDetector,
  internal val slimSamSegmenter: SlimSamSegmenter,
  internal val coordinator: RecognitionPipelineCoordinator = RecognitionPipelineCoordinator(
    yoloxDetector,
    slimSamSegmenter,
    performanceRecorder = RecognitionPerformanceRecorder(
      application,
      RuntimeDiagnosticsStore(application.applicationContext),
    ),
  ),
  internal val speciesClassifier: FishSpeciesClassifier = FishSpeciesClassifier(application.applicationContext),
) : AndroidViewModel(application) {

  constructor(application: Application) : this(
    application = application,
    yoloxDetector = YoloxFishDetector(application.applicationContext),
    slimSamSegmenter = SlimSamSegmenter(application.applicationContext),
  )

  private val _uiState = MutableStateFlow(FishMaskUiState())
  val uiState: StateFlow<FishMaskUiState> = _uiState.asStateFlow()

  private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val pendingCleanupJobs = Collections.synchronizedList(mutableListOf<Job>())
  private val shutdownLock = Any()
  private val firstFramePresented = AtomicBoolean(false)
  private val processObservationNs = SystemClock.elapsedRealtimeNanos()
  private var shutdownJob: Job? = null

  private val photoGenerationCounter = AtomicLong(0L)
  private val displayBitmapLeases = DisplayBitmapLeaseRegistry()
  private val resourceSampleLock = Any()
  private var workBitmap: Bitmap? = null
  @Volatile
  private var currentDetection: FishDetection? = null
  @Volatile private var activeTaskId: Long = 0L
  private var loadJob: Job? = null
  @Volatile
  private var classifierJob: Job? = null
  @Volatile
  private var classifierWarmupJob: Job? = null
  @Volatile
  private var currentClassifierIdentity: FishClassifierCacheIdentity? = null
  @Volatile
  private var cachedClassifierIdentity: FishClassifierCacheIdentity? = null
  @Volatile
  private var cachedClassifierResult: FishClassifierResult? = null
  @Volatile
  private var cachedClassifierStatus: FishClassificationStatus? = null
  private val classifierTrace = FishClassifierTrace()
  private val speciesRevealRecordedKeys = Collections.synchronizedSet(mutableSetOf<String>())
  private var latestShaderFps: Float? = null

  internal val performanceRecorder: RecognitionPerformanceRecorder?
    get() = coordinator.performanceRecorder

  private val diagnosticsStore: RuntimeDiagnosticsStore by lazy {
    performanceRecorder?.store ?: RuntimeDiagnosticsStore(getApplication<Application>().applicationContext)
  }

  init {
    performanceRecorder?.recordWarmupStageDuration(
      "APP_PROCESS_START",
      processObservationNs,
      processObservationNs,
      metrics = mapOf("capturePoint" to "viewmodel_initialized"),
    )

    viewModelScope.launch {
      coordinator.events.collect { event ->
        if (
          event is PipelineProgressEvent.StateChanged &&
          event.taskId == activeTaskId &&
          event.photoGenerationId == _uiState.value.photoGenerationId
        ) {
          _uiState.update { curr ->
            // Re-check the event identity inside the atomic update. A prior outer check can race
            // with photo replacement/reset, allowing an already queued PLAYING event to restore
            // stale UI state after the new generation has been published.
            if (
              event.taskId != activeTaskId ||
              event.photoGenerationId != curr.photoGenerationId
            ) {
              return@update curr
            }
            if (event.detection != null) {
              currentDetection = event.detection
            }
            val contourIdentity = when {
              event.state == PipelineState.ERROR -> null
              event.contourData != null -> "${event.photoGenerationId}:${event.taskId}"
              else -> curr.contourIdentity
            }
            val currentContourIsValid = (event.contourData ?: curr.contourData)?.traceClosed == true &&
              contourIdentity != null && contourIdentity == "${curr.photoGenerationId}:${event.taskId}"
            val fallbackRequired = curr.visualRuntimeStatus?.let {
              VisualRuntimeFallbackPolicy.requiresContourFallback(currentContourIsValid, it)
            } == true
            val resetVisualGates = event.state == PipelineState.ERROR ||
              (event.contourData != null && contourIdentity != curr.contourIdentity)
            curr.copy(
              pipelineState = event.state,
              taskId = event.taskId,
              contourData = if (event.state == PipelineState.ERROR) null else event.contourData ?: curr.contourData,
              contourIdentity = contourIdentity,
              fishBranchArrivalIdentity = if (
                event.state == PipelineState.ERROR ||
                (event.contourData != null && contourIdentity != curr.contourIdentity)
              ) null else curr.fishBranchArrivalIdentity,
              contourStableRevealKey = if (
                event.state == PipelineState.ERROR ||
                (event.contourData != null && contourIdentity != curr.contourIdentity)
              ) null else curr.contourStableRevealKey,
              activeContourGateIdentity = if (
                event.state == PipelineState.ERROR ||
                (event.contourData != null && contourIdentity != curr.contourIdentity)
              ) null else curr.activeContourGateIdentity,
              visualFallbackContourIdentity = if (
                event.state == PipelineState.ERROR || event.contourData == null
              ) null else if (fallbackRequired) contourIdentity else curr.visualFallbackContourIdentity,
              animationWindowComplete = if (resetVisualGates || contourIdentity != curr.contourIdentity) false else curr.animationWindowComplete,
              contourDrawComplete = if (resetVisualGates || contourIdentity != curr.contourIdentity) false else curr.contourDrawComplete,
              contourDrawReceipt = if (resetVisualGates || contourIdentity != curr.contourIdentity) null else curr.contourDrawReceipt,
              contourStable = if (resetVisualGates || contourIdentity != curr.contourIdentity) false else curr.contourStable,
              classificationTerminal = if (resetVisualGates || contourIdentity != curr.contourIdentity) false else curr.classificationTerminal,
              recognitionResultReady = if (resetVisualGates || contourIdentity != curr.contourIdentity) false else curr.recognitionResultReady,
              contourStabilityReceipt = if (resetVisualGates) null else curr.contourStabilityReceipt,
              speciesRevealReceipt = if (resetVisualGates) null else curr.speciesRevealReceipt,
              speciesRevealPresentationReceipt = if (resetVisualGates) null else curr.speciesRevealPresentationReceipt,
              resultHandoffReceipt = if (resetVisualGates) null else curr.resultHandoffReceipt,
              resultActionsPresentationReceipt = if (resetVisualGates) null else curr.resultActionsPresentationReceipt,
              errorReason = event.errorReason,
              diagnosticDetail = event.diagnosticMessage,
            )
          }
        }
      }
    }
  }

  /** Called after Compose has presented the first home frame. */
  fun onFirstFramePresented() {
    if (!firstFramePresented.compareAndSet(false, true)) return
    val firstFrameNs = SystemClock.elapsedRealtimeNanos()
    performanceRecorder?.recordWarmupStageDuration(
      "FIRST_FRAME_PRESENTED",
      processObservationNs,
      firstFrameNs,
      metrics = mapOf("durationBasis" to "from_viewmodel_initialization_observation"),
    )
    performanceRecorder?.captureResourceSample("first_frame_presented", 0L, 0L)
    coordinator.warmupInBackground()
    classifierTrace.record(
      name = "FISH_CLASSIFIER_MODEL_AUDIT_START",
      status = speciesClassifier.runtimeState.name,
    )
    classifierWarmupJob = viewModelScope.launch(Dispatchers.IO) {
      val startedNs = SystemClock.elapsedRealtimeNanos()
      try {
        val info = speciesClassifier.ensureReady()
        val readyNs = SystemClock.elapsedRealtimeNanos().coerceAtLeast(startedNs)
        classifierTrace.record(
          name = "FISH_CLASSIFIER_MODEL_AUDIT_PASS",
          timestampMonoNs = readyNs,
          status = "PASS",
          metrics = mapOf(
            "releaseId" to info.releaseId,
            "classCount" to info.classes.size,
            "inputShape" to info.inputShape.toString(),
            "outputShape" to info.outputShape.toString(),
            "inputDtype" to info.inputDtype,
          ),
        )
        classifierTrace.record(
          name = "FISH_CLASSIFIER_MODEL_READY",
          timestampMonoNs = readyNs,
          status = speciesClassifier.runtimeState.name,
          metrics = mapOf(
            "sessionCreateCount" to speciesClassifier.sessionCreateCount,
            "threads" to 1,
            "smokeTest" to "PASS",
            "warmupMs" to (speciesClassifier.warmupDurationMs ?: 0.0),
          ),
        )
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (error: Throwable) {
        classifierTrace.record(
          name = "FISH_CLASSIFIER_ERROR",
          timestampMonoNs = SystemClock.elapsedRealtimeNanos(),
          status = speciesClassifier.runtimeState.name,
          metrics = mapOf("stage" to "STARTUP_WARMUP", "reason" to (error.message ?: error.javaClass.simpleName)),
        )
      }
    }
  }

  fun openSourceSheet() {
    _uiState.update { it.copy(isSourceSheetVisible = true) }
  }

  fun dismissSourceSheet() {
    _uiState.update { it.copy(isSourceSheetVisible = false) }
  }

  fun openCamera() {
    _uiState.update {
      it.copy(
        isCameraOpen = true,
        isSourceSheetVisible = false,
        cameraPermissionDenied = false,
      )
    }
  }

  fun closeCamera() {
    _uiState.update { it.copy(isCameraOpen = false) }
  }

  fun onCameraPermissionDenied() {
    _uiState.update { it.copy(cameraPermissionDenied = true, isCameraOpen = false) }
  }

  fun dismissPermissionNotice() {
    _uiState.update { it.copy(cameraPermissionDenied = false) }
  }

  fun onPhotoPicked(uri: Uri) {
    val pickerReturnNs = SystemClock.elapsedRealtimeNanos()
    loadAndRecognize(pickerReturnNs) {
      ExifPhotoLoader.loadFromUri(getApplication(), uri, pickerReturnNs = pickerReturnNs)
    }
  }

  fun onPhotoCaptured(file: File) {
    _uiState.update { it.copy(isCameraOpen = false) }
    val captureReturnNs = SystemClock.elapsedRealtimeNanos()
    loadAndRecognize(captureReturnNs) {
      ExifPhotoLoader.loadFromFileAndDeleteTemp(file, captureReturnNs = captureReturnNs)
    }
  }

  internal fun loadPhotoWithLoaderForTest(loader: suspend () -> LoadedFishPhoto) {
    loadAndRecognize(SystemClock.elapsedRealtimeNanos(), loader)
  }

  private fun loadAndRecognize(
    photoPickStartNs: Long,
    loader: suspend () -> LoadedFishPhoto,
  ) {
    if (coordinator.isShutdownRequested()) return
    coordinator.recordAnimationCompletion(activeTaskId, latestShaderFps)
    val generationId = photoGenerationCounter.incrementAndGet()
    activeTaskId = 0L
    RuntimeBreadcrumbStore.record(
      event = "PHOTO_PICKER_RETURNED",
      status = "SUCCESS",
      module = "PhotoSource",
      photoGenerationId = generationId,
    )
    RuntimeBreadcrumbStore.record(
      event = "PHOTO_DECODE_START",
      status = "STARTED",
      module = "ExifPhotoLoader",
      photoGenerationId = generationId,
    )
    captureResourceSampleAsync("photo_decode_before", 0L, generationId)
    val prevJob = coordinator.cancelCurrentTask()
    val prevLoadJob = loadJob
    prevLoadJob?.cancel()
    val prevClassifierJob = classifierJob
    prevClassifierJob?.cancel()
    classifierJob = null
    currentClassifierIdentity = null
    cachedClassifierIdentity = null
    cachedClassifierResult = null
    cachedClassifierStatus = null
    speciesRevealRecordedKeys.clear()
    currentDetection = null

    val oldGenerationId = _uiState.value.photoGenerationId
    val oldWork = workBitmap
    workBitmap = null

    _uiState.update {
      it.copy(
        pipelineState = PipelineState.PHOTO_SELECTED,
        photoGenerationId = generationId,
        taskId = 0L,
        displayBitmap = null,
        uploadedPhotoGenerationId = null,
        coordinateMapper = null,
        contourData = null,
        contourIdentity = null,
        contourStableRevealKey = null,
        fishBranchArrivalIdentity = null,
        activeContourGateIdentity = null,
        visualHostInstanceId = null,
        visualRuntimeStatus = null,
        visualFallbackContourIdentity = null,
        animationWindowComplete = false,
        contourDrawComplete = false,
        contourDrawReceipt = null,
        contourStable = false,
        classificationTerminal = false,
        recognitionResultReady = false,
        contourStabilityReceipt = null,
        speciesRevealReceipt = null,
        speciesRevealPresentationReceipt = null,
        resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
        classifierStatus = FishClassificationStatus.IDLE,
        classifierResult = null,
        errorReason = null,
        diagnosticDetail = null,
        isSourceSheetVisible = false,
        cameraPermissionDenied = false,
      )
    }

    loadJob = viewModelScope.launch {
      // Wait for any cancelled load or native ORT job to finish before releasing cached embeddings & Bitmaps
      runCatching { prevLoadJob?.join() }
      runCatching { prevClassifierJob?.join() }
      runCatching { prevJob?.join() }
      slimSamSegmenter.clearPhotoEmbeddingCache()
      displayBitmapLeases.requestOwnerRelease(oldGenerationId)
      recycleSafely(oldWork)

      ensureActive()
      if (photoGenerationCounter.get() != generationId || coordinator.isShutdownRequested()) {
        return@launch
      }

      try {
        val loaded = loader()
        RuntimeBreadcrumbStore.record(
          event = "PHOTO_DECODE_END",
          status = "SUCCESS",
          module = "ExifPhotoLoader",
          photoGenerationId = generationId,
          metrics = mapOf(
            "displayWidth" to loaded.displayBitmap.width,
            "displayHeight" to loaded.displayBitmap.height,
            "workWidth" to loaded.workBitmap.width,
            "workHeight" to loaded.workBitmap.height,
          ),
        )
        captureResourceSampleAsync("photo_decode_after", 0L, generationId)
        if (!isActive || photoGenerationCounter.get() != generationId || coordinator.isShutdownRequested()) {
          recycleSafely(loaded.displayBitmap, loaded.workBitmap)
          return@launch
        }
        displayBitmapLeases.registerOwner(generationId, loaded.displayBitmap)
        workBitmap = loaded.workBitmap
        _uiState.update {
          it.copy(
            pipelineState = PipelineState.PHOTO_SELECTED,
            photoGenerationId = generationId,
            displayBitmap = loaded.displayBitmap,
            uploadedPhotoGenerationId = null,
            coordinateMapper = loaded.mapper,
            contourData = null,
            errorReason = null,
            diagnosticDetail = null,
            replayToken = it.replayToken + 1,
          )
        }
        val startedTaskId = coordinator.startRecognition(
          photoGenerationId = generationId,
          workBitmap = loaded.workBitmap,
          samBitmap = loaded.displayBitmap,
          mapper = loaded.mapper,
          tapPoint = null,
          existingDetection = null,
          photoPickStartNs = photoPickStartNs,
          photoLoadStageSpans = loaded.telemetry?.stages.orEmpty().map { stage ->
            RuntimeStageSpan(
              stageName = stage.stageName,
              startNs = stage.startNs,
              endNs = stage.endNs,
              metrics = mapOf("durationMs" to stage.durationMs),
            )
          },
          onDetectionReady = { callbackTaskId, callbackGenerationId, detection ->
            scheduleSpeciesClassification(callbackTaskId, callbackGenerationId, detection)
          },
        )
        if (startedTaskId < 0L) {
          workBitmap = null
          displayBitmapLeases.requestOwnerRelease(generationId)
          _uiState.update { curr -> curr.copy(displayBitmap = null, coordinateMapper = null, uploadedPhotoGenerationId = null) }
          recycleSafely(loaded.workBitmap)
          return@launch
        }
        activeTaskId = startedTaskId
        _uiState.update { current -> if (current.photoGenerationId == generationId) current.copy(taskId = startedTaskId) else current }
      } catch (e: Exception) {
        RuntimeBreadcrumbStore.record(
          event = "PHOTO_DECODE_FAILED",
          status = "FAILED",
          module = "ExifPhotoLoader",
          errorCode = e.javaClass.simpleName,
          photoGenerationId = generationId,
          metrics = mapOf("reason" to (e.message ?: "")),
        )
        recycleSafely(workBitmap)
        workBitmap = null
        if (isActive && photoGenerationCounter.get() == generationId && !coordinator.isShutdownRequested()) {
          _uiState.update {
            it.copy(
              pipelineState = PipelineState.ERROR,
              errorReason = RecognitionErrorReason.RECOGNITION_INCOMPLETE,
              diagnosticDetail = e.message,
            )
          }
        }
      }
    }
  }

  private fun captureResourceSampleAsync(
    phase: String,
    taskId: Long,
    photoGenerationId: Long,
    visualStatus: Tab2WaterWorldRuntimeStatus? = null,
    changedGlModule: String? = null,
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      synchronized(resourceSampleLock) {
        performanceRecorder?.captureResourceSample(
          phase = phase,
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          modelStage = phase.takeUnless { it.startsWith("gl_") } ?: "MODEL_STAGE_NOT_REPORTED",
          glStage = if (changedGlModule == null || visualStatus == null) null else
            "$changedGlModule:${visualStatus.moduleStatuses[changedGlModule]?.state?.name ?: "UNKNOWN"}",
          knownTextureCount = visualStatus?.knownTextureCount,
          knownFramebufferCount = visualStatus?.knownFramebufferCount,
          estimatedGpuBytes = visualStatus?.estimatedGpuBytes,
          gpuEstimateSemantics = visualStatus?.gpuEstimateSemantics ?: "NOT_CAPTURED",
        )
      }
    }
  }

  /** Acquires the current EXIF-corrected display Bitmap for one GL upload attempt. */
  fun createPhotoTextureUploadRequest(
    photoGenerationId: Long,
    layoutRevision: Long,
  ): PhotoTextureUploadRequest? {
    val current = _uiState.value
    if (current.photoGenerationId != photoGenerationId) return null
    val mapper = current.coordinateMapper ?: return null
    val bitmap = current.displayBitmap ?: return null
    val lease: DisplayBitmapUploadLease = displayBitmapLeases.acquire(photoGenerationId) ?: return null
    if (lease.bitmap !== bitmap || bitmap.isRecycled) {
      lease.close()
      return null
    }
    return PhotoTextureUploadRequest(
      photoGenerationId = photoGenerationId,
      lease = lease,
      coordinateMapper = mapper,
      originalWidth = mapper.origWidth,
      originalHeight = mapper.origHeight,
      layoutRevision = layoutRevision,
      requestTimestampNs = SystemClock.elapsedRealtimeNanos(),
    )
  }

  fun currentPhotoGenerationId(): Long = _uiState.value.photoGenerationId

  fun currentActiveTaskId(): Long = activeTaskId

  fun currentRecognitionSessionId(): String = coordinator.performanceSessionId(activeTaskId).orEmpty()

  fun onVisualHostCreated(hostInstanceId: String, photoGenerationId: Long) {
    if (hostInstanceId.isBlank()) return
    _uiState.update { current ->
      if (current.photoGenerationId != photoGenerationId) current
      else if (current.visualHostInstanceId == hostInstanceId) current
      else current.copy(
        visualHostInstanceId = hostInstanceId,
        visualRuntimeStatus = null,
        uploadedPhotoGenerationId = null,
        visualFallbackContourIdentity = null,
        fishBranchArrivalIdentity = null,
        activeContourGateIdentity = null,
        contourDrawComplete = false,
        contourStable = false,
        contourStableRevealKey = null,
        contourStabilityReceipt = null,
        speciesRevealReceipt = null,
        speciesRevealPresentationReceipt = null,
        resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
        recognitionResultReady = false,
      )
    }
  }

  fun onVisualRuntimeStatusChanged(status: Tab2WaterWorldRuntimeStatus) {
    val before = _uiState.value
    if (status.photoGenerationId != before.photoGenerationId || status.taskId != activeTaskId ||
      status.sessionId.isBlank() || status.sessionId != coordinator.performanceSessionId(activeTaskId) ||
      status.hostInstanceId != before.visualHostInstanceId || status.replayToken != before.replayToken.toLong() ||
      (before.visualRuntimeStatus?.glContextEpoch ?: 0L) > status.glContextEpoch
    ) return
    val oldModules = before.visualRuntimeStatus?.moduleStatuses.orEmpty()
    for ((module, newStatus) in status.moduleStatuses) {
      if (oldModules[module]?.state != newStatus.state && newStatus.state != VisualModuleState.NOT_STARTED) {
        captureResourceSampleAsync(
          phase = "gl_${module.lowercase()}_${newStatus.state.name.lowercase()}",
          taskId = status.taskId,
          photoGenerationId = status.photoGenerationId,
          visualStatus = status,
          changedGlModule = module,
        )
      }
    }
    _uiState.update { current ->
      if (status.photoGenerationId != current.photoGenerationId ||
        status.taskId != activeTaskId || status.sessionId.isBlank() ||
        status.sessionId != coordinator.performanceSessionId(activeTaskId) || status.hostInstanceId != current.visualHostInstanceId ||
        status.replayToken != current.replayToken.toLong() ||
        (current.visualRuntimeStatus?.glContextEpoch ?: 0L) > status.glContextEpoch
      ) return@update current
      val realContourReady = current.contourData?.traceClosed == true &&
        current.contourIdentity != null && current.contourIdentity == "${current.photoGenerationId}:${current.taskId}"
      val displayFailed = VisualRuntimeFallbackPolicy.requiresComposePhoto(status)
      val oldStatus = current.visualRuntimeStatus
      val renderIdentityChanged = oldStatus != null && (
        oldStatus.sessionId != status.sessionId || oldStatus.hostInstanceId != status.hostInstanceId ||
          oldStatus.glContextEpoch != status.glContextEpoch || oldStatus.layoutRevision != status.layoutRevision ||
          oldStatus.photoGenerationId != status.photoGenerationId || oldStatus.taskId != status.taskId ||
          oldStatus.replayToken != status.replayToken
        )
      current.copy(
        visualRuntimeStatus = status,
        uploadedPhotoGenerationId = if (displayFailed) null else current.uploadedPhotoGenerationId,
        fishBranchArrivalIdentity = if (renderIdentityChanged) null else current.fishBranchArrivalIdentity,
        activeContourGateIdentity = if (renderIdentityChanged) null else current.activeContourGateIdentity,
        contourDrawComplete = if (renderIdentityChanged) false else current.contourDrawComplete,
        contourDrawReceipt = if (renderIdentityChanged) null else current.contourDrawReceipt,
        contourStable = if (renderIdentityChanged) false else current.contourStable,
        contourStableRevealKey = if (renderIdentityChanged) null else current.contourStableRevealKey,
        contourStabilityReceipt = if (renderIdentityChanged) null else current.contourStabilityReceipt,
        speciesRevealReceipt = if (renderIdentityChanged) null else current.speciesRevealReceipt,
        speciesRevealPresentationReceipt = if (renderIdentityChanged) null else current.speciesRevealPresentationReceipt,
        resultHandoffReceipt = if (renderIdentityChanged) null else current.resultHandoffReceipt,
        resultActionsPresentationReceipt = if (renderIdentityChanged) null else current.resultActionsPresentationReceipt,
        recognitionResultReady = if (renderIdentityChanged) false else current.recognitionResultReady,
        visualFallbackContourIdentity = if (
          VisualRuntimeFallbackPolicy.requiresContourFallback(realContourReady, status)
        ) {
          current.contourIdentity
        } else null,
      )
    }
  }

  fun onPhotoTextureUploadReceipt(receipt: PhotoTextureUploadReceipt) {
    RuntimeBreadcrumbStore.record(
      event = if (receipt.success) "PHOTO_TEXTURE_DRAW_RECEIPT" else "PHOTO_TEXTURE_UPLOAD_FAILED",
      status = if (receipt.success) "SUCCESS" else "FAILED",
      module = "PhotoTextureRenderer",
      photoGenerationId = receipt.photoGenerationId,
      errorCode = receipt.failureReason,
      metrics = mapOf("textureId" to receipt.textureId, "width" to receipt.width, "height" to receipt.height),
    )
    _uiState.update { current ->
      if (current.photoGenerationId != receipt.photoGenerationId) current
      else current.copy(uploadedPhotoGenerationId = receipt.photoGenerationId.takeIf { receipt.success })
    }
  }

  fun onFishEnergyArrived(receipt: FishEnergyBranchDrawReceipt) {
    while (true) {
      val current = _uiState.value
      val status = current.visualRuntimeStatus
      val isValid = isValidFishEnergyBranchArrivalReceipt(
        receipt = receipt,
        hostInstanceId = current.visualHostInstanceId,
        sessionId = status?.sessionId.orEmpty(),
        contextEpoch = status?.glContextEpoch ?: -1L,
        photoGenerationId = current.photoGenerationId,
        taskId = current.taskId,
        layoutRevision = status?.layoutRevision ?: -1L,
        replayToken = current.replayToken.toLong(),
        contourIdentity = current.contourIdentity,
        contourTraceClosed = current.contourData?.traceClosed == true,
        branchModuleReady = status?.moduleStatuses?.get("FishEnergyBranch")?.state == VisualModuleState.READY,
      ) && status?.let {
        it.hostInstanceId == receipt.hostInstanceId &&
          it.sessionId == receipt.sessionId &&
          it.photoGenerationId == receipt.photoGenerationId &&
          it.taskId == receipt.taskId && it.replayToken == receipt.replayToken
      } == true
      if (!isValid || current.fishBranchArrivalIdentity == receipt.contourIdentity) return
      val updated = current.copy(
        fishBranchArrivalIdentity = receipt.contourIdentity,
        visualFallbackContourIdentity = null,
      )
      if (_uiState.compareAndSet(current, updated)) break
    }
    RuntimeBreadcrumbStore.record(
      event = "FISH_BRANCH_ARRIVAL_ACCEPTED",
      status = "SUCCESS",
      module = "FishEnergyBranch",
      sessionId = receipt.sessionId,
      hostInstanceId = receipt.hostInstanceId,
      contextEpoch = receipt.contextEpoch,
      photoGenerationId = receipt.photoGenerationId,
      taskId = receipt.taskId,
      layoutRevision = receipt.layoutRevision,
      replayToken = receipt.replayToken,
      durable = true,
      metrics = mapOf(
        "branchId" to receipt.branchId,
        "contourIdentity" to receipt.contourIdentity,
        "targetPositionPx" to listOf(receipt.targetPositionPx.x, receipt.targetPositionPx.y),
        "anchorErrorPx" to receipt.anchorErrorPx,
      ),
    )
  }

  private fun scheduleSpeciesClassification(
    taskId: Long,
    photoGenerationId: Long,
    detection: FishDetection,
  ) {
    currentDetection = detection
    val state = _uiState.value
    if (state.photoGenerationId != photoGenerationId) return
    val displayBitmap = state.displayBitmap ?: return
    val mapper = state.coordinateMapper ?: return
    if (displayBitmap.isRecycled ||
      displayBitmap.width != mapper.origWidth ||
      displayBitmap.height != mapper.origHeight
    ) {
      markClassifierError(
        taskId,
        photoGenerationId,
        null,
        "displayBitmap dimensions do not match detector coordinate mapper",
      )
      return
    }

    val cropRect = runCatching {
      FishClassifierPreprocessor.cropRect(detection.box, displayBitmap.width, displayBitmap.height)
    }.getOrElse { failure ->
      markClassifierError(taskId, photoGenerationId, null, failure.message ?: "invalid detection crop")
      return
    }
    val identity = FishClassifierCacheIdentity(
      photoGenerationId = photoGenerationId,
      cropRect = cropRect,
      displayBitmapWidth = displayBitmap.width,
      displayBitmapHeight = displayBitmap.height,
      modelVersion = FishClassifierAssetAudit.MODEL_ID,
      modelSha256 = FishClassifierAssetAudit.MODEL_SHA256,
    )

    classifierTrace.record(
      name = "FISH_CLASSIFIER_DETECTION_READY",
      taskId = taskId,
      photoGenerationId = photoGenerationId,
      cropIdentity = identity.stableKey,
      status = "READY",
      metrics = mapOf(
        "classifierDetectionReadyHandlerNs" to SystemClock.elapsedRealtimeNanos(),
        "cropLeft" to cropRect.left,
        "cropTop" to cropRect.top,
        "cropRight" to cropRect.right,
        "cropBottom" to cropRect.bottom,
        "cropWidth" to cropRect.width,
        "cropHeight" to cropRect.height,
      ),
    )

    if (cachedClassifierIdentity == identity && cachedClassifierStatus != null) {
      _uiState.update { current ->
        if (current.photoGenerationId == photoGenerationId) {
          current.copy(
            classifierStatus = cachedClassifierStatus ?: FishClassificationStatus.ERROR,
            classifierResult = cachedClassifierResult,
          )
        } else current
      }
      recordSpeciesRevealIfReady()
      classifierTrace.record(
        name = "FISH_CLASSIFIER_RESULT_CACHED",
        taskId = taskId,
        photoGenerationId = photoGenerationId,
        cropIdentity = identity.stableKey,
        status = cachedClassifierStatus?.name ?: "ERROR",
        metrics = mapOf("cacheHit" to true),
      )
      return
    }
    if (currentClassifierIdentity == identity && classifierJob?.isActive == true) return

    classifierJob?.cancel()
    currentClassifierIdentity = identity
    val scheduledNs = SystemClock.elapsedRealtimeNanos()
    _uiState.update { current ->
      if (current.photoGenerationId == photoGenerationId) {
        current.copy(
          classifierStatus = FishClassificationStatus.WAITING_MODEL,
          classifierResult = null,
        )
      } else current
    }
    classifierTrace.record(
      name = "FISH_CLASSIFIER_JOB_SCHEDULED",
      taskId = taskId,
      photoGenerationId = photoGenerationId,
      cropIdentity = identity.stableKey,
      status = "WAITING_MODEL",
      timestampMonoNs = scheduledNs,
      metrics = mapOf(
        "classifierJobScheduledNs" to scheduledNs,
        "displayBitmapWidth" to displayBitmap.width,
        "displayBitmapHeight" to displayBitmap.height,
      ),
    )
    coordinator.recordClassifierStageSpan(
      taskId,
      "classifier_job_scheduled",
      scheduledNs,
      scheduledNs,
      metrics = mapOf("cropIdentity" to identity.stableKey, "status" to "WAITING_MODEL"),
    )

    classifierJob = viewModelScope.launch(Dispatchers.Default) {
      val waitStartNs = SystemClock.elapsedRealtimeNanos()
      RuntimeBreadcrumbStore.record(
        event = "CLASSIFIER_START",
        status = "STARTED",
        module = "FishSpeciesClassifier",
        photoGenerationId = photoGenerationId,
        taskId = taskId,
        metrics = mapOf("cropIdentity" to identity.stableKey),
      )
      classifierTrace.record(
        name = "FISH_CLASSIFIER_MODEL_WAIT_START",
        taskId = taskId,
        photoGenerationId = photoGenerationId,
        cropIdentity = identity.stableKey,
        status = speciesClassifier.runtimeState.name,
        timestampMonoNs = waitStartNs,
      )
      try {
        val info = speciesClassifier.ensureReady()
        val waitEndNs = SystemClock.elapsedRealtimeNanos().coerceAtLeast(waitStartNs)
        coordinator.recordClassifierStageSpan(
          taskId,
          "classifier_model_wait",
          waitStartNs,
          waitEndNs,
          metrics = mapOf("ready" to true, "modelVersion" to info.modelId, "modelSha256" to info.modelSha256),
        )
        ensureActive()
        if (!isClassifierIdentityCurrent(identity, displayBitmap)) return@launch
        _uiState.update { current ->
          if (current.photoGenerationId == photoGenerationId) {
            current.copy(classifierStatus = FishClassificationStatus.CLASSIFYING)
          } else current
        }
        recordSpeciesRevealIfReady()
        classifierTrace.record(
          name = "FISH_CLASSIFIER_MODEL_WAIT_COMPLETE",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = speciesClassifier.runtimeState.name,
          timestampMonoNs = waitEndNs,
          metrics = mapOf("modelWaitMs" to (waitEndNs - waitStartNs) / 1_000_000.0),
        )
        val classifyStartNs = SystemClock.elapsedRealtimeNanos()
        classifierTrace.record(
          name = "FISH_CLASSIFIER_CROP_START",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = "STARTED",
          timestampMonoNs = classifyStartNs,
          metrics = mapOf(
            "cropLeft" to cropRect.left,
            "cropTop" to cropRect.top,
            "cropRight" to cropRect.right,
            "cropBottom" to cropRect.bottom,
          ),
        )
        val result = speciesClassifier.classify(
          displayBitmap = displayBitmap,
          detectionBox = detection.box,
          mapper = mapper,
          onInferenceStart = { inferenceStartNs ->
            performanceRecorder?.captureResourceSample("classifier_inference_start", taskId, photoGenerationId)
            RuntimeBreadcrumbStore.record(
              event = "CLASSIFIER_INFERENCE_START",
              status = "STARTED",
              module = "FishSpeciesClassifier",
              photoGenerationId = photoGenerationId,
              taskId = taskId,
              metrics = mapOf("cropIdentity" to identity.stableKey, "timestampMonoNs" to inferenceStartNs),
            )
            classifierTrace.record(
              name = "FISH_CLASSIFIER_INFERENCE_START",
              taskId = taskId,
              photoGenerationId = photoGenerationId,
              cropIdentity = identity.stableKey,
              status = "STARTED",
              timestampMonoNs = inferenceStartNs,
              metrics = mapOf("threads" to 1, "inputShape" to "[1,3,224,224]"),
            )
          },
        )
        performanceRecorder?.captureResourceSample("classifier_inference_end", taskId, photoGenerationId)
        RuntimeBreadcrumbStore.record(
          event = "CLASSIFIER_END",
          status = result.status.name,
          module = "FishSpeciesClassifier",
          photoGenerationId = photoGenerationId,
          taskId = taskId,
          metrics = mapOf(
            "cropIdentity" to identity.stableKey,
            "latencyMs" to result.latencyMs,
            "top1" to (result.top1?.speciesKey ?: "NONE"),
          ),
        )
        ensureActive()
        if (!isClassifierIdentityCurrent(identity, displayBitmap)) return@launch

        coordinator.recordClassifierStageSpan(
          taskId,
          "classifier_crop",
          result.cropStartNs,
          result.cropCompleteNs,
          metrics = mapOf(
            "left" to result.cropRect.left,
            "top" to result.cropRect.top,
            "right" to result.cropRect.right,
            "bottom" to result.cropRect.bottom,
            "width" to result.cropRect.width,
            "height" to result.cropRect.height,
          ),
        )
        coordinator.recordClassifierStageSpan(
          taskId,
          "classifier_preprocess",
          result.cropCompleteNs,
          result.preprocessCompleteNs,
          metrics = mapOf(
            "scale" to result.preprocess.scale,
            "drawWidth" to result.preprocess.drawWidth,
            "drawHeight" to result.preprocess.drawHeight,
            "padLeft" to result.preprocess.padLeft,
            "padTop" to result.preprocess.padTop,
            "inputShape" to result.preprocess.inputShape.toString(),
            "tensorLayout" to result.preprocess.tensorLayout,
            "tensorElements" to (224 * 224 * 3),
          ),
        )
        coordinator.recordClassifierStageSpan(
          taskId,
          "classifier_inference",
          result.inferenceStartNs,
          result.inferenceEndNs,
          metrics = mapOf(
            "latencyMs" to result.latencyMs,
            "top1" to (result.top1?.speciesKey ?: "NONE"),
            "top1Score" to (result.top1?.score ?: 0f),
            "top2" to (result.top3.getOrNull(1)?.speciesKey ?: "NONE"),
            "top3" to result.top3.joinToString { it.speciesKey + ":" + it.score },
            "status" to result.status.name,
          ),
        )

        cachedClassifierIdentity = identity
        cachedClassifierResult = result
        cachedClassifierStatus = result.status
        _uiState.update { current ->
          if (current.photoGenerationId == photoGenerationId) {
            current.copy(
              classifierStatus = result.status,
              classifierResult = result,
            )
          } else current
        }
        recordSpeciesRevealIfReady()
        classifierTrace.record(
          name = "FISH_CLASSIFIER_CROP_COMPLETE",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = "PASS",
          timestampMonoNs = result.cropCompleteNs,
          metrics = mapOf("cropWidth" to cropRect.width, "cropHeight" to cropRect.height),
        )
        classifierTrace.record(
          name = "FISH_CLASSIFIER_PREPROCESS_COMPLETE",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = result.preprocess.tensorLayout,
          timestampMonoNs = result.preprocessCompleteNs,
          metrics = mapOf(
            "scale" to result.preprocess.scale,
            "drawWidth" to result.preprocess.drawWidth,
            "drawHeight" to result.preprocess.drawHeight,
            "padLeft" to result.preprocess.padLeft,
            "padTop" to result.preprocess.padTop,
            "inputShape" to result.preprocess.inputShape.toString(),
          ),
        )
        classifierTrace.record(
          name = "FISH_CLASSIFIER_INFERENCE_COMPLETE",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = result.status.name,
          timestampMonoNs = result.inferenceEndNs,
          metrics = mapOf(
            "inferenceStartNs" to result.inferenceStartNs,
            "inferenceEndNs" to result.inferenceEndNs,
            "classifierLatencyMs" to result.latencyMs,
            "top1" to (result.top1?.speciesKey ?: "NONE"),
            "top2" to (result.top3.getOrNull(1)?.speciesKey ?: "NONE"),
            "top3" to result.top3.joinToString { it.speciesKey + ":" + it.score },
          ),
        )
        classifierTrace.record(
          name = "FISH_CLASSIFIER_RESULT_CACHED",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = result.status.name,
          metrics = mapOf("cacheHit" to false),
        )
      } catch (cancelled: CancellationException) {
        RuntimeBreadcrumbStore.record(
          event = "CLASSIFIER_CANCELLED",
          status = "CANCELLED",
          module = "FishSpeciesClassifier",
          photoGenerationId = photoGenerationId,
          taskId = taskId,
          errorCode = cancelled.javaClass.simpleName,
          metrics = mapOf("cropIdentity" to identity.stableKey),
        )
        classifierTrace.record(
          name = "FISH_CLASSIFIER_CANCELLED",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = "CANCELLED",
        )
        throw cancelled
      } catch (failure: Throwable) {
        RuntimeBreadcrumbStore.record(
          event = "CLASSIFIER_FAILED",
          status = "FAILED",
          module = "FishSpeciesClassifier",
          photoGenerationId = photoGenerationId,
          taskId = taskId,
          errorCode = failure.javaClass.simpleName,
          metrics = mapOf("cropIdentity" to identity.stableKey, "message" to (failure.message ?: "")),
        )
        if (isClassifierIdentityCurrent(identity, displayBitmap)) {
          cachedClassifierIdentity = identity
          cachedClassifierResult = null
          cachedClassifierStatus = FishClassificationStatus.ERROR
          _uiState.update { current ->
            if (current.photoGenerationId == photoGenerationId) {
              current.copy(classifierStatus = FishClassificationStatus.ERROR, classifierResult = null)
            } else current
          }
          recordSpeciesRevealIfReady()
        }
        val failedNs = SystemClock.elapsedRealtimeNanos()
        classifierTrace.record(
          name = "FISH_CLASSIFIER_ERROR",
          taskId = taskId,
          photoGenerationId = photoGenerationId,
          cropIdentity = identity.stableKey,
          status = "ERROR",
          timestampMonoNs = failedNs,
          metrics = mapOf("reason" to (failure.message ?: failure.javaClass.simpleName)),
        )
        coordinator.recordClassifierStageSpan(
          taskId,
          "classifier_inference",
          waitStartNs,
          failedNs,
          status = StageOutcome.FAILED,
          errorCode = failure.message ?: failure.javaClass.simpleName,
        )
      }
    }
  }

  private fun isClassifierIdentityCurrent(
    identity: FishClassifierCacheIdentity,
    displayBitmap: Bitmap,
  ): Boolean {
    val current = _uiState.value
    return currentClassifierIdentity == identity &&
      current.photoGenerationId == identity.photoGenerationId &&
      current.displayBitmap === displayBitmap &&
      !displayBitmap.isRecycled
  }

  private fun markClassifierError(
    taskId: Long,
    photoGenerationId: Long,
    cropIdentity: String?,
    detail: String,
  ) {
    if (_uiState.value.photoGenerationId == photoGenerationId) {
      _uiState.update {
        if (it.photoGenerationId == photoGenerationId) {
          it.copy(classifierStatus = FishClassificationStatus.ERROR, classifierResult = null)
        } else it
      }
    }
    classifierTrace.record(
      name = "FISH_CLASSIFIER_ERROR",
      taskId = taskId,
      photoGenerationId = photoGenerationId,
      cropIdentity = cropIdentity,
      status = "ERROR",
      metrics = mapOf("reason" to detail),
    )
  }

  /**
   * Handles user tap on the photo in RESULT/PLAYING state.
   * Ignores taps outside the fitted photo rect (blank margins) or outside the fish focus region,
   * and reuses the cached Encoder embedding + current FishDetection without re-running YOLOX/Encoder.
   */
  fun onTapViewport(tapX: Float, tapY: Float, viewportWidth: Float, viewportHeight: Float) {
    if (coordinator.isShutdownRequested()) return
    val state = _uiState.value
    if (!state.isResultVisible) return
    val mapper = state.coordinateMapper ?: return
    val display = state.displayBitmap ?: return
    val work = workBitmap ?: return
    if (display.isRecycled || work.isRecycled) return

    val origPoint: ContourPoint =
      mapper.viewportTapToOriginalPixel(tapX, tapY, viewportWidth, viewportHeight) ?: return

    val detection = currentDetection
    if (!MaskQualityGate.isTapWithinFishFocusRegion(origPoint, detection, mapper.origWidth, mapper.origHeight)) {
      return
    }

    val generationId = state.photoGenerationId
    coordinator.recordAnimationCompletion(activeTaskId, latestShaderFps)
    val startedTaskId = coordinator.startRecognition(
      photoGenerationId = generationId,
      workBitmap = work,
      samBitmap = display,
      mapper = mapper,
      tapPoint = origPoint,
      existingDetection = detection,
      onDetectionReady = { callbackTaskId, callbackGenerationId, readyDetection ->
        scheduleSpeciesClassification(callbackTaskId, callbackGenerationId, readyDetection)
      },
    )
    if (startedTaskId < 0L) return
    activeTaskId = startedTaskId
    _uiState.update {
      it.copy(
        pipelineState = PipelineState.PROMPT_BUILDING,
        taskId = startedTaskId,
        contourData = null,
        contourIdentity = null,
        fishBranchArrivalIdentity = null,
        contourStableRevealKey = null,
        visualFallbackContourIdentity = null,
        activeContourGateIdentity = null,
        animationWindowComplete = false,
        contourDrawComplete = false,
        contourDrawReceipt = null,
        contourStable = false,
        classificationTerminal = false,
        recognitionResultReady = false,
        contourStabilityReceipt = null,
        speciesRevealReceipt = null,
        speciesRevealPresentationReceipt = null,
        resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
        classifierStatus = FishClassificationStatus.IDLE,
        classifierResult = null,
        errorReason = null,
        diagnosticDetail = null,
        replayToken = it.replayToken + 1,
      )
    }
  }

  /**
   * Replays only the 0-2600ms+ visual animation timeline without re-running models or contour math.
   */
  fun onReplayClicked() {
    val state = _uiState.value
    if (!state.isResultVisible || state.contourData == null) return
    _uiState.update {
      it.copy(
        pipelineState = PipelineState.PLAYING,
        animationWindowComplete = false,
        contourDrawComplete = false,
        contourDrawReceipt = null,
        contourStable = false,
        classificationTerminal = false,
        recognitionResultReady = false,
        fishBranchArrivalIdentity = null,
        contourStableRevealKey = null,
        activeContourGateIdentity = null,
        contourStabilityReceipt = null,
        speciesRevealReceipt = null,
        speciesRevealPresentationReceipt = null,
        resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
        visualFallbackContourIdentity = if (
          it.visualRuntimeStatus?.moduleStatuses?.get("FishEnergyBranch")?.state == VisualModuleState.FAILED &&
          it.contourData?.traceClosed == true
        ) it.contourIdentity else null,
        replayToken = it.replayToken + 1,
      )
    }
  }

  private fun isCurrentContourGateSession(current: FishMaskUiState, identity: ContourGateIdentity): Boolean {
    val status = current.visualRuntimeStatus ?: return false
    return identity.sessionId.isNotBlank() && identity.hostInstanceId.isNotBlank() &&
      coordinator.performanceSessionId(identity.taskId) == identity.sessionId &&
      current.photoGenerationId == identity.photoGenerationId && current.taskId == identity.taskId &&
      current.taskId == activeTaskId && current.contourIdentity == identity.contourIdentity &&
      current.contourData?.traceClosed == true && current.replayToken.toLong() == identity.replayToken &&
      current.visualHostInstanceId == identity.hostInstanceId &&
      status.sessionId == identity.sessionId && status.hostInstanceId == identity.hostInstanceId &&
      status.glContextEpoch == identity.contextEpoch && status.layoutRevision == identity.layoutRevision &&
      status.photoGenerationId == identity.photoGenerationId && status.taskId == identity.taskId &&
      status.replayToken == identity.replayToken
  }

  private fun isCurrentContourGate(current: FishMaskUiState, identity: ContourGateIdentity): Boolean =
    isCurrentContourGateSession(current, identity) && current.activeContourGateIdentity == identity && current.isResultVisible

  fun onContourGateIdentityChanged(identity: ContourGateIdentity?) {
    if (identity != null) {
      val before = _uiState.value
      val acceptedBySession = isCurrentContourGateSession(before, identity)
      RuntimeBreadcrumbStore.record(
        event = if (acceptedBySession) "CONTOUR_GATE_IDENTITY_SESSION_VALID" else "CONTOUR_GATE_IDENTITY_REJECTED",
        status = if (acceptedBySession) "SESSION_VALID" else "SESSION_OR_VIEWMODEL_MISMATCH",
        module = "ContourGate",
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        sessionId = identity.sessionId,
        hostInstanceId = identity.hostInstanceId,
        contextEpoch = identity.contextEpoch,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        durable = true,
        metrics = mapOf(
          "sessionMappedToTask" to (coordinator.performanceSessionId(identity.taskId) == identity.sessionId),
          "photoGenerationMatches" to (before.photoGenerationId == identity.photoGenerationId),
          "taskMatches" to (before.taskId == identity.taskId && activeTaskId == identity.taskId),
          "contourIdentityMatches" to (before.contourIdentity == identity.contourIdentity),
          "contourTraceClosed" to (before.contourData?.traceClosed == true),
          "replayTokenMatches" to (before.replayToken.toLong() == identity.replayToken),
          "hostInstanceMatches" to (before.visualHostInstanceId == identity.hostInstanceId),
          "runtimeSessionMatches" to (before.visualRuntimeStatus?.sessionId == identity.sessionId),
          "runtimeHostMatches" to (before.visualRuntimeStatus?.hostInstanceId == identity.hostInstanceId),
          "runtimeContextMatches" to (before.visualRuntimeStatus?.glContextEpoch == identity.contextEpoch),
          "runtimeLayoutMatches" to (before.visualRuntimeStatus?.layoutRevision == identity.layoutRevision),
          "runtimePhotoMatches" to (before.visualRuntimeStatus?.photoGenerationId == identity.photoGenerationId),
          "runtimeTaskMatches" to (before.visualRuntimeStatus?.taskId == identity.taskId),
          "runtimeReplayMatches" to (before.visualRuntimeStatus?.replayToken == identity.replayToken),
        ),
      )
    }
    _uiState.update { current ->
      if (identity == null) {
        if (current.activeContourGateIdentity == null) current else current.copy(
          activeContourGateIdentity = null,
          contourDrawComplete = false,
          contourDrawReceipt = null,
          contourStable = false,
          contourStableRevealKey = null,
          contourStabilityReceipt = null,
          speciesRevealReceipt = null,
          speciesRevealPresentationReceipt = null,
          resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
          recognitionResultReady = false,
        )
      } else if (!isCurrentContourGateSession(current, identity) || current.activeContourGateIdentity == identity) {
        current
      } else current.copy(
        activeContourGateIdentity = identity,
        contourDrawComplete = false,
        contourDrawReceipt = null,
        contourStable = false,
        contourStableRevealKey = null,
        contourStabilityReceipt = null,
        speciesRevealReceipt = null,
        speciesRevealPresentationReceipt = null,
        resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
        recognitionResultReady = false,
      )
    }
    if (identity != null) {
      val accepted = _uiState.value.activeContourGateIdentity == identity
      RuntimeBreadcrumbStore.record(
        event = if (accepted) "CONTOUR_GATE_IDENTITY_ACTIVATED" else "CONTOUR_GATE_IDENTITY_NOT_ACTIVATED",
        status = if (accepted) "ACTIVE" else "REJECTED",
        module = "ContourGate",
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        sessionId = identity.sessionId,
        hostInstanceId = identity.hostInstanceId,
        contextEpoch = identity.contextEpoch,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        durable = true,
        metrics = mapOf("contourIdentity" to identity.contourIdentity, "drawIdentity" to identity.drawIdentity),
      )
    }
  }

  fun onContourFullyDrawn(identity: ContourGateIdentity, frameTimestampNs: Long) {
    if (frameTimestampNs <= 0L) return
    var cropIdentity: String? = null
    while (true) {
      val current = _uiState.value
      if (!isCurrentContourGate(current, identity) || current.contourDrawComplete) return
      val receipt = ContourDrawCompleteReceipt(identity, frameTimestampNs)
      if (_uiState.compareAndSet(current, current.copy(
          contourDrawComplete = true,
          contourDrawReceipt = receipt,
        ))) {
        cropIdentity = currentClassifierIdentity?.takeIf {
          it.photoGenerationId == identity.photoGenerationId
        }?.stableKey
        break
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "CONTOUR_DRAW_COMPLETE",
      status = "SUCCESS",
      module = "FishContourGlowCanvas",
      sessionId = identity.sessionId,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = identity.contextEpoch,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      metrics = mapOf("drawIdentity" to identity.drawIdentity, "frameTimestampNs" to frameTimestampNs),
    )
    classifierTrace.record(
      name = "FISH_CONTOUR_FULLY_DRAWN",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = cropIdentity,
      contourIdentity = identity.contourIdentity,
      status = "PASS",
      timestampMonoNs = frameTimestampNs,
      metrics = mapOf(
        "sessionId" to identity.sessionId,
        "drawIdentity" to identity.drawIdentity,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
        "contextEpoch" to identity.contextEpoch,
        "frameTimestampNs" to frameTimestampNs,
      ),
    )
    classifierTrace.record(
      name = "FISH_CONTOUR_STABLE_START",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = cropIdentity,
      contourIdentity = identity.contourIdentity,
      status = "STARTED",
      timestampMonoNs = frameTimestampNs,
      metrics = mapOf("sessionId" to identity.sessionId, "drawIdentity" to identity.drawIdentity),
    )
  }

  fun onContourStable(identity: ContourGateIdentity, stableStartNs: Long, stableEndNs: Long, frameCount: Int) {
    val durationNs = stableEndNs - stableStartNs
    if (stableStartNs <= 0L || durationNs < 1_000_000_000L || frameCount < 8) return
    val receipt = ContourStabilityReceipt(identity, stableStartNs, stableEndNs, frameCount)
    var cropIdentity: String? = null
    while (true) {
      val current = _uiState.value
      if (!isCurrentContourGate(current, identity) || !current.contourDrawComplete || current.contourStable ||
        !isValidContourDrawCompleteReceipt(current.contourDrawReceipt, identity)
      ) return
      if (_uiState.compareAndSet(current, current.copy(
          contourStableRevealKey = identity.contourIdentity,
          contourStable = true,
          contourStabilityReceipt = receipt,
        ))) {
        cropIdentity = currentClassifierIdentity?.takeIf {
          it.photoGenerationId == identity.photoGenerationId
        }?.stableKey
        break
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "CONTOUR_STABLE_1000MS",
      status = "SUCCESS",
      module = "ContourStabilityTracker",
      sessionId = identity.sessionId,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = identity.contextEpoch,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      durable = true,
      metrics = mapOf(
        "drawIdentity" to identity.drawIdentity,
        "stableStartNs" to stableStartNs,
        "stableEndNs" to stableEndNs,
        "stableDurationNs" to durationNs,
        "frameCount" to frameCount,
      ),
    )
    classifierTrace.record(
      name = "FISH_CONTOUR_STABLE_COMPLETE",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = cropIdentity,
      contourIdentity = identity.contourIdentity,
      status = "PASS",
      timestampMonoNs = stableEndNs,
      metrics = mapOf(
        "sessionId" to identity.sessionId,
        "stableStartNs" to stableStartNs,
        "stableEndNs" to stableEndNs,
        "stableDurationNs" to durationNs,
        "frameCount" to frameCount,
        "drawIdentity" to identity.drawIdentity,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
        "contextEpoch" to identity.contextEpoch,
      ),
    )
    coordinator.recordClassifierStageSpan(
      identity.taskId,
      "contour_stable_1000ms",
      stableStartNs,
      stableEndNs,
      metrics = mapOf(
        "sessionId" to identity.sessionId,
        "contourIdentity" to identity.contourIdentity,
        "drawIdentity" to identity.drawIdentity,
        "photoGenerationId" to identity.photoGenerationId,
        "taskId" to identity.taskId,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
        "contextEpoch" to identity.contextEpoch,
        "frameCount" to frameCount,
      ),
    )
    recordSpeciesRevealIfReady()
  }

  fun onContourGateTimeout(identity: ContourGateIdentity, gate: String) {
    val detail = when (gate) {
      "CONTOUR_DRAW_TIMEOUT" -> "Real contour drawing did not complete in the allowed foreground window. Retry photo recognition."
      "CONTOUR_STABILITY_TIMEOUT" -> "Real contour did not remain stable long enough for Reveal. Retry photo recognition."
      else -> "Visual gate $gate timed out. Retry photo recognition."
    }
    while (true) {
      val current = _uiState.value
      if (!isCurrentContourGate(current, identity) || current.contourStable) return
      if (_uiState.compareAndSet(
          current,
          current.copy(
            pipelineState = PipelineState.ERROR,
            errorReason = RecognitionErrorReason.RECOGNITION_INCOMPLETE,
            diagnosticDetail = detail,
            classificationTerminal = false,
            recognitionResultReady = false,
            contourStabilityReceipt = null,
            speciesRevealReceipt = null,
            speciesRevealPresentationReceipt = null,
            resultHandoffReceipt = null,
        resultActionsPresentationReceipt = null,
          ),
        )
      ) break
    }
    RuntimeBreadcrumbStore.record(
      event = "VISUAL_GATE_TIMEOUT",
      status = "FAILED",
      module = "FishContourGlowCanvas",
      sessionId = identity.sessionId,
      errorCode = gate,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = identity.contextEpoch,
      durable = true,
      metrics = mapOf("drawIdentity" to identity.drawIdentity),
    )
    coordinator.recordClassifierStageSpan(
      identity.taskId,
      gate.lowercase(),
      SystemClock.elapsedRealtimeNanos(),
      SystemClock.elapsedRealtimeNanos(),
      status = StageOutcome.FAILED,
      errorCode = gate,
    )
  }

  private fun recordSpeciesRevealIfReady() {
    var identity: ContourGateIdentity? = null
    var reveal: SpeciesRevealReceipt? = null
    while (true) {
      val current = _uiState.value
      val activeIdentity = current.activeContourGateIdentity ?: return
      if (!isCurrentContourGate(current, activeIdentity) ||
        current.contourStableRevealKey != activeIdentity.contourIdentity ||
        !isValidContourStabilityReceipt(current.contourStabilityReceipt, activeIdentity)
      ) return
      if (isValidSpeciesRevealReceipt(current.speciesRevealReceipt, activeIdentity)) return
      val status = current.classifierStatus
      if (status !in setOf(
          FishClassificationStatus.SUCCESS,
          FishClassificationStatus.CONFIRM,
          FishClassificationStatus.UNKNOWN,
          FishClassificationStatus.ERROR,
        )
      ) return
      val classifierResult = current.classifierResult
      if (classifierResult != null && classifierResult.status != status) return
      val candidate = if (status == FishClassificationStatus.SUCCESS || status == FishClassificationStatus.CONFIRM) {
        classifierResult?.top1 ?: return
      } else null
      if (candidate != null && (candidate.speciesKey.isBlank() || candidate.displayNameZh.isBlank() || !candidate.score.isFinite())) return
      val nowNs = SystemClock.elapsedRealtimeNanos()
      val candidateReceipt = SpeciesRevealReceipt(
        identity = activeIdentity,
        classifierStatus = status,
        speciesKey = candidate?.speciesKey,
        displayNameZh = candidate?.displayNameZh,
        score = candidate?.score,
        classifierCropIdentity = currentClassifierIdentity?.takeIf {
          it.photoGenerationId == current.photoGenerationId
        }?.stableKey,
        timestampNs = nowNs,
      )
      if (!isValidSpeciesRevealReceipt(candidateReceipt, activeIdentity)) return
      val updated = current.copy(
        classificationTerminal = true,
        recognitionResultReady = true,
        pipelineState = PipelineState.RESULT,
        speciesRevealReceipt = candidateReceipt,
        speciesRevealPresentationReceipt = null,
      )
      if (_uiState.compareAndSet(current, updated)) {
        identity = activeIdentity
        reveal = candidateReceipt
        break
      }
    }
    val currentIdentity = identity
    val receipt = reveal
    val revealKey = currentIdentity.durableKey()
    if (!speciesRevealRecordedKeys.add(revealKey)) return
    classifierTrace.record(
      name = "FISH_SPECIES_REVEAL",
      taskId = currentIdentity.taskId,
      photoGenerationId = currentIdentity.photoGenerationId,
      cropIdentity = receipt.classifierCropIdentity,
      contourIdentity = currentIdentity.contourIdentity,
      status = receipt.classifierStatus.name,
      timestampMonoNs = receipt.timestampNs,
      metrics = mapOf(
        "sessionId" to currentIdentity.sessionId,
        "hostInstanceId" to currentIdentity.hostInstanceId,
        "contextEpoch" to currentIdentity.contextEpoch,
        "layoutRevision" to currentIdentity.layoutRevision,
        "replayToken" to currentIdentity.replayToken,
        "speciesKey" to (receipt.speciesKey ?: "NONE"),
        "displayNameZh" to (receipt.displayNameZh ?: "NONE"),
        "score" to (receipt.score ?: 0f),
        "classifierCropIdentity" to (receipt.classifierCropIdentity ?: "UNAVAILABLE"),
        "revealedNs" to receipt.timestampNs,
      ),
    )
    RuntimeBreadcrumbStore.record(
      event = "FISH_SPECIES_REVEAL",
      status = receipt.classifierStatus.name,
      module = "FishSpeciesReveal",
      sessionId = currentIdentity.sessionId,
      hostInstanceId = currentIdentity.hostInstanceId,
      contextEpoch = currentIdentity.contextEpoch,
      photoGenerationId = currentIdentity.photoGenerationId,
      taskId = currentIdentity.taskId,
      replayToken = currentIdentity.replayToken,
      layoutRevision = currentIdentity.layoutRevision,
      durable = true,
      metrics = mapOf(
        "contourIdentity" to currentIdentity.contourIdentity,
        "drawIdentity" to currentIdentity.drawIdentity,
        "speciesKey" to (receipt.speciesKey ?: "NONE"),
        "displayNameZh" to (receipt.displayNameZh ?: "NONE"),
        "score" to (receipt.score ?: 0f),
        "classifierCropIdentity" to (receipt.classifierCropIdentity ?: "UNAVAILABLE"),
      ),
    )
    coordinator.recordClassifierStageSpan(
      currentIdentity.taskId,
      "fish_species_reveal",
      receipt.timestampNs,
      receipt.timestampNs,
      metrics = mapOf(
        "sessionId" to currentIdentity.sessionId,
        "contourIdentity" to currentIdentity.contourIdentity,
        "classificationStatus" to receipt.classifierStatus.name,
        "species" to (receipt.speciesKey ?: "NONE"),
      ),
    )
  }

  fun onResultHandoffPresented(identity: ContourGateIdentity, frameTimestampNs: Long) {
    if (frameTimestampNs <= 0L) return
    val receipt = ResultHandoffReceipt(identity, frameTimestampNs)
    var revealedSpecies: SpeciesRevealReceipt? = null
    while (true) {
      val current = _uiState.value
      if (!isCurrentContourGate(current, identity) || current.pipelineState != PipelineState.RESULT ||
        !current.recognitionResultReady || !current.classificationTerminal ||
        !isValidContourStabilityReceipt(current.contourStabilityReceipt, identity) ||
        !isValidSpeciesRevealReceipt(current.speciesRevealReceipt, identity) ||
        !isValidSpeciesRevealPresentationReceipt(
          current.speciesRevealPresentationReceipt,
          current.speciesRevealReceipt,
          identity,
        ) ||
        !isValidResultHandoffReceipt(receipt, identity)
      ) return
      val speciesRevealTimestampNs = current.speciesRevealReceipt?.timestampNs ?: return
      val speciesTextVisibleTimestampNs =
        current.speciesRevealPresentationReceipt?.visibleSinceTimestampNs ?: return
      if (!isSpeciesRevealDwellSatisfied(speciesRevealTimestampNs, speciesTextVisibleTimestampNs, frameTimestampNs)) return
      if (isValidResultHandoffReceipt(current.resultHandoffReceipt, identity)) return
      if (_uiState.compareAndSet(current, current.copy(resultHandoffReceipt = receipt))) {
        revealedSpecies = current.speciesRevealReceipt
        break
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "RESULT_HANDOFF_PRESENTED",
      status = "SUCCESS",
      module = "FishMaskHomeScreen",
      sessionId = identity.sessionId,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = identity.contextEpoch,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      durable = true,
      metrics = mapOf(
        "contourIdentity" to identity.contourIdentity,
        "drawIdentity" to identity.drawIdentity,
        "frameTimestampNs" to frameTimestampNs,
        "speciesKey" to (revealedSpecies?.speciesKey ?: "NONE"),
      ),
    )
    classifierTrace.record(
      name = "RESULT_HANDOFF_PRESENTED",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = revealedSpecies?.classifierCropIdentity,
      contourIdentity = identity.contourIdentity,
      status = "PASS",
      timestampMonoNs = frameTimestampNs,
      metrics = mapOf(
        "sessionId" to identity.sessionId,
        "hostInstanceId" to identity.hostInstanceId,
        "contextEpoch" to identity.contextEpoch,
        "layoutRevision" to identity.layoutRevision,
        "replayToken" to identity.replayToken,
      ),
    )
    coordinator.recordClassifierStageSpan(
      identity.taskId,
      "result_handoff_presented",
      frameTimestampNs,
      frameTimestampNs,
      metrics = mapOf("sessionId" to identity.sessionId, "contourIdentity" to identity.contourIdentity),
    )
  }

  fun onResultActionsFrameCommitted(receipt: ResultActionsPresentationReceipt) {
    if (receipt.drawTimestampNs <= 0L) return
    while (true) {
      val current = _uiState.value
      val identity = receipt.identity
      if (!isCurrentContourGate(current, identity) || current.pipelineState != PipelineState.RESULT ||
        !isValidResultActionsPresentationReceipt(
          receipt,
          current.resultHandoffReceipt,
          identity,
        )
      ) return
      if (isValidResultActionsPresentationReceipt(
          current.resultActionsPresentationReceipt,
          current.resultHandoffReceipt,
          identity,
        )
      ) return
      if (_uiState.compareAndSet(current, current.copy(resultActionsPresentationReceipt = receipt))) break
    }
    RuntimeBreadcrumbStore.record(
      event = "RESULT_ACTIONS_FRAME_COMMITTED",
      status = "VISIBLE_IN_RESULT_ACTION_REGION",
      module = "RecognitionSceneResultActions",
      sessionId = receipt.identity.sessionId,
      hostInstanceId = receipt.identity.hostInstanceId,
      contextEpoch = receipt.identity.contextEpoch,
      photoGenerationId = receipt.identity.photoGenerationId,
      taskId = receipt.identity.taskId,
      replayToken = receipt.identity.replayToken,
      layoutRevision = receipt.identity.layoutRevision,
      durable = true,
      metrics = mapOf(
        "contourIdentity" to receipt.identity.contourIdentity,
        "drawTimestampNs" to receipt.drawTimestampNs,
        "frameCommitTimestampNs" to receipt.frameCommitTimestampNs,
        "boundsPx" to listOf(
          receipt.boundsPx.leftPx,
          receipt.boundsPx.topPx,
          receipt.boundsPx.rightPx,
          receipt.boundsPx.bottomPx,
        ),
      ),
    )
  }

  fun onSpeciesRevealTextDrawn(receipt: SpeciesRevealPresentationReceipt) {
    if (receipt.timestampNs <= 0L) return
    while (true) {
      val current = _uiState.value
      val identity = receipt.identity
      if (!isCurrentContourGate(current, identity) || current.pipelineState != PipelineState.RESULT ||
        !current.recognitionResultReady || !current.classificationTerminal ||
        !isValidSpeciesRevealReceipt(current.speciesRevealReceipt, identity) ||
        !isValidSpeciesRevealPresentationReceipt(receipt, current.speciesRevealReceipt, identity)
      ) return
      if (isValidSpeciesRevealPresentationReceipt(
          current.speciesRevealPresentationReceipt,
          current.speciesRevealReceipt,
          identity,
        )
      ) return
      if (_uiState.compareAndSet(current, current.copy(speciesRevealPresentationReceipt = receipt))) break
    }
    RuntimeBreadcrumbStore.record(
      event = "FISH_SPECIES_NAME_DRAWN",
      status = "DRAWN_IN_STATUS_REGION",
      module = "FishSpeciesReveal",
      sessionId = receipt.identity.sessionId,
      hostInstanceId = receipt.identity.hostInstanceId,
      contextEpoch = receipt.identity.contextEpoch,
      photoGenerationId = receipt.identity.photoGenerationId,
      taskId = receipt.identity.taskId,
      replayToken = receipt.identity.replayToken,
      layoutRevision = receipt.identity.layoutRevision,
      durable = false,
      metrics = mapOf(
        "contourIdentity" to receipt.identity.contourIdentity,
        "drawIdentity" to receipt.identity.drawIdentity,
        "displayText" to receipt.displayText,
        "timestampNs" to receipt.timestampNs,
        "frameCommitTimestampNs" to receipt.frameCommitTimestampNs,
        "visibleSinceTimestampNs" to receipt.visibleSinceTimestampNs,
        "textBoundsPx" to listOf(
          receipt.textBoundsPx.leftPx,
          receipt.textBoundsPx.topPx,
          receipt.textBoundsPx.rightPx,
          receipt.textBoundsPx.bottomPx,
        ),
        "statusRectPx" to listOf(
          receipt.statusRectPx.leftPx,
          receipt.statusRectPx.topPx,
          receipt.statusRectPx.rightPx,
          receipt.statusRectPx.bottomPx,
        ),
      ),
    )
  }

  fun onResultHandoffTimedOut(identity: ContourGateIdentity, failureTimestampNs: Long) {
    if (failureTimestampNs <= 0L) return
    var revealTimestampNs = 0L
    var revealCropIdentity: String? = null
    while (true) {
      val current = _uiState.value
      if (!isCurrentContourGate(current, identity) || current.pipelineState != PipelineState.RESULT ||
        !current.recognitionResultReady || !current.classificationTerminal ||
        !isValidContourStabilityReceipt(current.contourStabilityReceipt, identity) ||
        !isValidSpeciesRevealReceipt(current.speciesRevealReceipt, identity) ||
        isValidResultHandoffReceipt(current.resultHandoffReceipt, identity)
      ) return
      val currentReveal = current.speciesRevealReceipt ?: return
      revealTimestampNs = currentReveal.timestampNs
      revealCropIdentity = currentReveal.classifierCropIdentity
      if (_uiState.compareAndSet(
          current,
          current.copy(
            pipelineState = PipelineState.ERROR,
            errorReason = RecognitionErrorReason.RECOGNITION_INCOMPLETE,
            diagnosticDetail = "The result page was not drawn in the foreground window. Retry photo recognition.",
            recognitionResultReady = false,
          ),
        )
      ) break
    }
    RuntimeBreadcrumbStore.record(
      event = "RESULT_HANDOFF_FAILED",
      status = "FAILED",
      module = "FishMaskHomeScreen",
      errorCode = "RESULT_HANDOFF_DRAW_TIMEOUT",
      sessionId = identity.sessionId,
      hostInstanceId = identity.hostInstanceId,
      contextEpoch = identity.contextEpoch,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      durable = true,
      metrics = mapOf(
        "contourIdentity" to identity.contourIdentity,
        "drawIdentity" to identity.drawIdentity,
        "revealTimestampNs" to revealTimestampNs,
        "failureTimestampNs" to failureTimestampNs,
        "foregroundFrameTimeoutNs" to 5_000_000_000L,
      ),
    )
    classifierTrace.record(
      name = "RESULT_HANDOFF_FAILED",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = revealCropIdentity,
      contourIdentity = identity.contourIdentity,
      status = "FAILED",
      timestampMonoNs = failureTimestampNs,
      metrics = mapOf(
        "sessionId" to identity.sessionId,
        "hostInstanceId" to identity.hostInstanceId,
        "contextEpoch" to identity.contextEpoch,
        "layoutRevision" to identity.layoutRevision,
        "replayToken" to identity.replayToken,
      ),
    )
    coordinator.recordClassifierStageSpan(
      identity.taskId,
      "result_handoff_presented",
      revealTimestampNs,
      failureTimestampNs.coerceAtLeast(revealTimestampNs),
      status = StageOutcome.FAILED,
      errorCode = "RESULT_HANDOFF_DRAW_TIMEOUT",
      metrics = mapOf("sessionId" to identity.sessionId, "contourIdentity" to identity.contourIdentity),
    )
  }

  fun onTimelineInitialWindowCompleted() {
    coordinator.recordAnimationWindowCompletion(activeTaskId, latestShaderFps)
    _uiState.update { curr -> curr.copy(animationWindowComplete = true) }
  }

  fun onFpsSampled(fps: Float) {
    latestShaderFps = fps
    RuntimeTelemetry.capture(taskId = activeTaskId, shaderFps = fps)
  }

  fun exportDiagnosticLogs(uri: Uri) {
    viewModelScope.launch(Dispatchers.IO) {
      val message = runCatching {
        val exportEntries = buildDiagnosticExtraEntries()
        val output = getApplication<Application>().contentResolver.openOutputStream(uri, "w")
          ?: error("系统文件选择器未能打开目标文件")
        val result = output.use {
          diagnosticsStore.exportDiagnosticZip(
            outputStream = it,
            currentWarmup = performanceRecorder?.currentWarmupRecord(),
            auditReport = coordinator.auditReport.value,
            resourceSamples = performanceRecorder?.resourceSamplesSnapshot().orEmpty(),
            extraEntries = exportEntries,
          )
        }
        "诊断 ZIP 已导出：${result.fileCount} 个文件，${result.totalBytes} bytes，SHA-256 ${result.zipSha256}"
      }.getOrElse { error ->
        "诊断 ZIP 导出失败：${error.message ?: error.javaClass.simpleName}"
      }
      _uiState.update { it.copy(diagnosticExportMessage = message) }
    }
  }

  private fun buildDiagnosticExtraEntries(): Map<String, ByteArray> {
    val current = _uiState.value
    val breadcrumbs = RuntimeBreadcrumbStore.snapshotJsonl()
    val lines = breadcrumbs.lineSequence().filter { it.isNotBlank() }.toList()
    fun contourGateIdentityJson(identity: ContourGateIdentity): JSONObject = JSONObject().apply {
      put("sessionId", identity.sessionId)
      put("hostInstanceId", identity.hostInstanceId)
      put("contextEpoch", identity.contextEpoch)
      put("photoGenerationId", identity.photoGenerationId)
      put("taskId", identity.taskId)
      put("replayToken", identity.replayToken)
      put("layoutRevision", identity.layoutRevision)
      put("contourIdentity", identity.contourIdentity)
      put("drawIdentity", identity.drawIdentity)
    }
    fun selectLines(predicate: (org.json.JSONObject) -> Boolean, name: String): ByteArray {
      val selected = lines.filter { line ->
        runCatching { predicate(org.json.JSONObject(line)) }.getOrDefault(false)
      }
      val content = if (selected.isEmpty()) {
        org.json.JSONObject().put("status", "NOT_CAPTURED").put("reason", "No $name events in this process session").toString()
      } else selected.joinToString("\n")
      return (content + "\n").toByteArray(Charsets.UTF_8)
    }

    val status = current.visualRuntimeStatus
    val moduleJson = org.json.JSONObject().apply {
      status?.moduleStatuses?.forEach { (name, module) ->
        put(name, org.json.JSONObject().apply {
          put("state", module.state.name)
          put("failureCode", module.failureCode ?: org.json.JSONObject.NULL)
          put("failureMessage", module.failureMessage ?: org.json.JSONObject.NULL)
          put("changedAtNs", module.changedAtNs)
        })
      }
    }
    val resourceSamples = performanceRecorder?.resourceSamplesSnapshot().orEmpty()
    val resourceCoordination = org.json.JSONObject().apply {
      put("status", if (status == null && resourceSamples.isEmpty()) "PARTIAL_NOT_CAPTURED" else "CAPTURED_WITH_LIMITATIONS")
      put("gpuEstimateSemantics", status?.gpuEstimateSemantics ?: "NOT_CAPTURED")
      put("estimatedGpuBytes", status?.estimatedGpuBytes ?: 0L)
      put("estimatedGpuResourceBreakdown", org.json.JSONObject().apply {
        status?.estimatedGpuResourceBreakdown?.forEach { (name, bytes) -> put(name, bytes) }
      })
      put("knownTextureCount", status?.knownTextureCount ?: 0)
      put("knownFramebufferCount", status?.knownFramebufferCount ?: 0)
      put("systemLowMemory", status?.systemLowMemory ?: org.json.JSONObject.NULL)
      put("systemAvailableMemoryBytes", status?.systemAvailableMemoryBytes ?: 0L)
      put("moduleStatuses", moduleJson)
      put("resourceSamples", org.json.JSONArray().apply { resourceSamples.forEach { put(it.toJson()) } })
      put("pssCapturedAtEachBoundary", true)
      put("continuousGpuMemoryMeasurement", "NOT_AVAILABLE_ON_ANDROID_APP_API")
      put("userEvidence", org.json.JSONObject().apply {
        put("classification", "SECONDARY_NATIVE_MEMORY_RISK")
        put("basis", "User-provided point samples; not a measured peak and not the confirmed shader crash cause")
        put("currentSessionConfirmation", false)
      })
    }
    val stage04_05Manifest = runCatching {
      getApplication<Application>().assets.open("stage04_05_waterlight/manifest.json")
        .bufferedReader(Charsets.UTF_8).use { org.json.JSONObject(it.readText()) }
    }.getOrNull()
    val allStage04_05ConsumptionEvents = lines.mapNotNull { line ->
      runCatching { org.json.JSONObject(line) }.getOrNull()
        ?.takeIf { it.optString("event") == "STAGE04_05_RESOURCE_CONSUMED" }
    }
    fun stage04_05EventIdentity(event: JSONObject): List<String> = listOf(
      event.optString("sessionId"),
      event.optString("hostInstanceId"),
      event.optLong("contextEpoch").toString(),
      event.optLong("photoGenerationId").toString(),
      event.optLong("taskId").toString(),
      event.optLong("layoutRevision").toString(),
      event.optLong("replayToken").toString(),
    )
    val currentStage04_05Identity = status?.takeIf {
      it.sessionId.isNotBlank() && it.hostInstanceId.isNotBlank() && it.hostInstanceId != "unknown" &&
        it.glContextEpoch > 0L && it.photoGenerationId > 0L && it.taskId > 0L
    }?.let {
      listOf(
        it.sessionId,
        it.hostInstanceId,
        it.glContextEpoch.toString(),
        it.photoGenerationId.toString(),
        it.taskId.toString(),
        it.layoutRevision.toString(),
        it.replayToken.toString(),
      )
    }
    // A live status scopes the ZIP to the current run. After process restart, retain the most
    // recent persisted stage session instead of mixing resource draws from different photos.
    val stage04_05EvidenceIdentity = currentStage04_05Identity
      ?: allStage04_05ConsumptionEvents.lastOrNull()?.let(::stage04_05EventIdentity)
    val stage04_05ConsumptionEvents = allStage04_05ConsumptionEvents.filter { event ->
      stage04_05EvidenceIdentity != null && stage04_05EventIdentity(event) == stage04_05EvidenceIdentity
    }
    val stage04_05ConsumptionByPath = stage04_05ConsumptionEvents.associateBy { event ->
      event.optJSONObject("metrics")?.optString("assetPath").orEmpty()
        .substringAfter("stage04_05_waterlight/")
    }
    val stage04_05ResourceEvidence = org.json.JSONObject().apply {
      put("captureStatus", when {
        stage04_05Manifest == null -> "PACKAGED_MANIFEST_UNAVAILABLE"
        stage04_05ConsumptionEvents.isEmpty() && currentStage04_05Identity != null -> "NO_RESOURCE_DRAW_CONSUMPTION_FOR_CURRENT_RUNTIME_IDENTITY"
        stage04_05ConsumptionEvents.isEmpty() -> "NO_PERSISTED_STAGE_RESOURCE_CONSUMPTION"
        currentStage04_05Identity != null -> "CURRENT_RUNTIME_IDENTITY_CONSUMPTION_CAPTURED"
        else -> "LATEST_PERSISTED_RUNTIME_IDENTITY_CONSUMPTION_CAPTURED"
      })
      put("captureIdentity", stage04_05EvidenceIdentity?.let { identity -> org.json.JSONObject().apply {
        put("sessionId", identity[0])
        put("hostInstanceId", identity[1])
        put("contextEpoch", identity[2].toLongOrNull() ?: 0L)
        put("photoGenerationId", identity[3].toLongOrNull() ?: 0L)
        put("taskId", identity[4].toLongOrNull() ?: 0L)
        put("layoutRevision", identity[5].toLongOrNull() ?: 0L)
        put("replayToken", identity[6].toLongOrNull() ?: 0L)
      } } ?: JSONObject.NULL)
      put("sourceDecision", stage04_05Manifest?.optJSONObject("sourceDecision") ?: JSONObject.NULL)
      put("runtimeEntries", org.json.JSONArray().apply {
        stage04_05Manifest?.optJSONArray("resources")?.let { resources ->
          for (index in 0 until resources.length()) {
            val resource = resources.optJSONObject(index) ?: continue
            val relativePath = resource.optString("assetPath")
            val event = stage04_05ConsumptionByPath[relativePath]
            val metrics = event?.optJSONObject("metrics")
            put(org.json.JSONObject().apply {
              put("resourceId", resource.optString("resourceId"))
              put("assetPath", relativePath)
              put("owner", resource.optString("owner"))
              put("consumer", resource.optString("consumer"))
              put("resourceType", resource.optString("resourceType"))
              put("loadStatus", metrics?.optString("loadStatus") ?: "PACKAGED_RUNTIME_LOAD_NOT_OBSERVED")
              put("decodedWidth", metrics?.optInt("decodedWidth") ?: resource.optInt("expectedWidth"))
              put("decodedHeight", metrics?.optInt("decodedHeight") ?: resource.optInt("expectedHeight"))
              put("channelFormat", metrics?.optString("channelFormat") ?: resource.optString("channelFormat"))
              put("textureUploadStatus", metrics?.optString("textureUploadStatus") ?: "NOT_OBSERVED")
              put("textureId", metrics?.opt("textureId") ?: JSONObject.NULL)
              put("shaderUniform", metrics?.optString("shaderUniform") ?: resource.optString("shaderUniform"))
              put("materialSlot", metrics?.optString("materialSlot") ?: resource.optString("materialSlot"))
              put("contextEpoch", event?.optLong("contextEpoch") ?: 0L)
              put("firstConsumedFrameId", metrics?.optLong("firstConsumedFrameId") ?: JSONObject.NULL)
              put("drawCount", metrics?.optLong("drawCount") ?: 0L)
              put("consumptionStatus", event?.optString("status") ?: "NOT_CONSUMED_IN_CAPTURED_SESSION")
              put("failureReason", metrics?.opt("failureReason") ?: JSONObject.NULL)
            })
          }
        }
      })
      put("consumptionEventCount", stage04_05ConsumptionEvents.size)
    }
    val perimeterReceipt = status?.perimeterActivationReceipt
    val branchSnapshot = status?.fishEnergyBranchSnapshot
    val branchReceipt = status?.fishEnergyBranchDrawReceipt
    val fishEnergyBranch = org.json.JSONObject().apply {
      put("status", status?.branchGateState ?: "NOT_CAPTURED")
      put("photoGenerationId", status?.photoGenerationId ?: current.photoGenerationId)
      put("taskId", status?.taskId ?: current.taskId)
      put("hostInstanceId", status?.hostInstanceId ?: JSONObject.NULL)
      put("sessionId", status?.sessionId ?: JSONObject.NULL)
      put("contextEpoch", status?.glContextEpoch ?: 0L)
      put("layoutRevision", status?.layoutRevision ?: 0L)
      put("replayToken", status?.replayToken ?: current.replayToken)
      put("perimeterActivationReceipt", perimeterReceipt?.let { receipt -> org.json.JSONObject().apply {
        put("sessionId", receipt.sessionId)
        put("drawStatus", receipt.drawStatus)
        put("drawCalls", receipt.drawCalls)
        put("leftActiveProgress", receipt.leftActiveProgress)
        put("rightActiveProgress", receipt.rightActiveProgress)
        put("timestampNs", receipt.timestampNs)
        put("snapshotElapsedMs", receipt.taskEnergySnapshot.elapsedMs)
      } } ?: JSONObject.NULL)
      put("perimeterFlowSequenceReceipt", status?.perimeterFlowSequenceReceipt?.let { receipt -> org.json.JSONObject().apply {
        put("identity", JSONObject().apply {
          put("sessionId", receipt.identity.sessionId)
          put("hostInstanceId", receipt.identity.hostInstanceId)
          put("contextEpoch", receipt.identity.contextEpoch)
          put("photoGenerationId", receipt.identity.photoGenerationId)
          put("taskId", receipt.identity.taskId)
          put("replayToken", receipt.identity.replayToken)
          put("layoutRevision", receipt.identity.layoutRevision)
        })
        put("firstFrameId", receipt.firstFrameId)
        put("lastFrameId", receipt.lastFrameId)
        put("frameCount", receipt.frameCount)
        put("durationNs", receipt.durationNs)
        put("flowTimeStartSec", receipt.flowTimeStartSec)
        put("flowTimeEndSec", receipt.flowTimeEndSec)
        put("activeLayerIds", org.json.JSONArray(receipt.activeLayerIds.toList()))
      } } ?: JSONObject.NULL)
      put("branchSnapshot", branchSnapshot?.let { branch -> org.json.JSONObject().apply {
        put("sessionId", branch.sessionId)
        put("branchId", branch.branchId)
        put("sourcePerimeterSide", branch.sourcePerimeterSide.name)
        put("sourcePerimeterFraction", branch.sourcePerimeterFraction)
        put("targetContourIndex", branch.targetContourIndex)
        put("targetSegmentIndex", branch.targetSegmentIndex)
        put("targetCurveT", branch.targetCurveT)
        put("targetPositionPx", org.json.JSONArray().put(branch.targetPositionPx.x).put(branch.targetPositionPx.y))
        put("anchorErrorPx", branch.anchorErrorPx)
        put("anchorSource", "FISH_CONTOUR_GLOW_CANVAS_BEZIER_PATH")
        put("branchProgress", branch.branchProgress)
        put("arrivalReached", branch.arrivalReached)
        put("motionPhase", branch.motionPhase.name)
        put("renderProgress", branch.renderProgress)
        put("curveControlPoints", org.json.JSONArray().apply {
          branch.curveControlPoints.forEach { p -> put(org.json.JSONArray().put(p.x).put(p.y)) }
        })
      } } ?: JSONObject.NULL)
      put("drawReceipt", branchReceipt?.let { receipt -> org.json.JSONObject().apply {
        put("branchId", receipt.branchId)
        put("contourIdentity", receipt.contourIdentity)
        put("hostInstanceId", receipt.hostInstanceId)
        put("sessionId", receipt.sessionId)
        put("photoGenerationId", receipt.photoGenerationId)
        put("vertexCount", receipt.vertexCount)
        put("drawCalls", receipt.drawCalls)
        put("branchProgress", receipt.branchProgress)
        put("sourcePositionPx", org.json.JSONArray().put(receipt.sourcePositionPx.x).put(receipt.sourcePositionPx.y))
        put("targetPositionPx", org.json.JSONArray().put(receipt.targetPositionPx.x).put(receipt.targetPositionPx.y))
        put("anchorErrorPx", receipt.anchorErrorPx)
        put("glError", receipt.glError)
        put("arrivedAtRealAnchor", receipt.arrivedAtRealAnchor)
        put("contextEpoch", receipt.contextEpoch)
        put("layoutRevision", receipt.layoutRevision)
        put("taskId", receipt.taskId)
        put("replayToken", receipt.replayToken)
        put("drawTimestampNs", receipt.drawTimestampNs)
        put("frameId", receipt.frameId)
        put("layerDrawCalls", JSONObject().apply {
          receipt.layerDrawCalls.forEach { (layer, calls) -> put(layer, calls) }
        })
        put("arrivalSparkDrawn", receipt.arrivalSparkDrawn)
        put("tessellationSegments", receipt.tessellationSegments)
        put("receiptSchemaVersion", receipt.receiptSchemaVersion)
        put("motionPhase", receipt.motionPhase.name)
        put("renderProgress", receipt.renderProgress)
        put("dropletDrawCount", receipt.dropletDrawCount)
      } } ?: JSONObject.NULL)
      put("visualFallbackContourIdentity", current.visualFallbackContourIdentity ?: JSONObject.NULL)
      put("fishBranchArrivalIdentity", current.fishBranchArrivalIdentity ?: JSONObject.NULL)
    }
    val energyFlowReceipts = JSONObject().apply {
      put("status", if (status == null) "NOT_CAPTURED" else "CAPTURED")
      put("identity", JSONObject().apply {
        put("hostInstanceId", status?.hostInstanceId ?: JSONObject.NULL)
        put("sessionId", status?.sessionId ?: JSONObject.NULL)
        put("contextEpoch", status?.glContextEpoch ?: 0L)
        put("photoGenerationId", status?.photoGenerationId ?: current.photoGenerationId)
        put("taskId", status?.taskId ?: current.taskId)
        put("replayToken", status?.replayToken ?: current.replayToken)
        put("layoutRevision", status?.layoutRevision ?: 0L)
      })
      put("layoutDegraded", status?.layoutDegraded ?: JSONObject.NULL)
      put("orbReadiness", status?.orbReadiness?.let { receipt -> JSONObject().apply {
        put("baseReady", receipt.baseReady)
        put("volumeUploaded", receipt.volumeUploaded)
        put("volumeDrawn", receipt.volumeDrawn)
        put("compositeReady", receipt.compositeReady)
        put("fullOrbReady", receipt.fullOrbReady)
      } } ?: JSONObject.NULL)
      put("orbEnergyOutputReceipt", status?.orbEnergyOutputReceipt?.let { receipt -> JSONObject().apply {
        put("orbFrameId", receipt.orbFrameId)
        put("volumeFrameId", receipt.volumeFrameId)
        put("compositeFrameId", receipt.compositeFrameId)
        put("energyFrameId", receipt.energyFrameId)
        put("originPx", org.json.JSONArray().put(receipt.originPx.x).put(receipt.originPx.y))
        put("photoTargetPx", org.json.JSONArray().put(receipt.photoTargetPx.x).put(receipt.photoTargetPx.y))
        put("releaseProgress", receipt.releaseProgress)
        put("vertexCount", receipt.vertexCount)
        put("drawCalls", receipt.drawCalls)
        put("timestampNs", receipt.timestampNs)
        put("glError", receipt.glError)
      } } ?: JSONObject.NULL)
      put("photoEnergyContactReceipt", status?.photoEnergyContactReceipt?.let { receipt -> JSONObject().apply {
        put("frameId", receipt.frameId)
        put("photoDrawFrameId", receipt.photoDrawFrameId)
        put("perimeterDrawFrameId", receipt.perimeterDrawFrameId)
        put("photoTargetPx", org.json.JSONArray().put(receipt.photoTargetPx.x).put(receipt.photoTargetPx.y))
        put("streamEndpointPx", org.json.JSONArray().put(receipt.streamEndpointPx.x).put(receipt.streamEndpointPx.y))
        put("endpointErrorPx", receipt.endpointErrorPx)
        put("releaseProgress", receipt.releaseProgress)
        put("contactEventObserved", receipt.contactEventObserved)
        put("perimeterContactHighlightCount", receipt.perimeterContactHighlightCount)
        put("perimeterContactDrawCalls", receipt.perimeterContactDrawCalls)
        put("vertexCount", receipt.vertexCount)
        put("drawCalls", receipt.drawCalls)
        put("timestampNs", receipt.timestampNs)
        put("glError", receipt.glError)
        put("refractionSnapshot", JSONObject().apply {
          val snapshot = receipt.refractionSnapshot
          put("identity", JSONObject().apply {
            put("hostInstanceId", snapshot.identity.hostInstanceId)
            put("sessionId", snapshot.identity.sessionId)
            put("contextEpoch", snapshot.identity.contextEpoch)
            put("photoGenerationId", snapshot.identity.photoGenerationId)
            put("taskId", snapshot.identity.taskId)
            put("replayToken", snapshot.identity.replayToken)
            put("layoutRevision", snapshot.identity.layoutRevision)
          })
          put("frameId", snapshot.frameId)
          put("sourcePhotoDrawFrameId", snapshot.sourcePhotoDrawFrameId)
          put("sourceFramebufferId", snapshot.sourceFramebufferId)
          put("textureId", snapshot.textureId)
          put("framebufferId", snapshot.framebufferId)
          put("widthPx", snapshot.widthPx)
          put("heightPx", snapshot.heightPx)
          put("timestampNs", snapshot.timestampNs)
          put("framebufferComplete", snapshot.framebufferComplete)
          put("textureValid", snapshot.textureValid)
          put("framebufferValid", snapshot.framebufferValid)
          put("glError", snapshot.glError)
        })
      } } ?: JSONObject.NULL)
      put("perimeterFlowDrawReceipt", status?.perimeterFlowDrawReceipt?.let { receipt -> JSONObject().apply {
        put("frameId", receipt.frameId)
        put("flowTimeSec", receipt.flowTimeSec)
        put("leftProgress", receipt.leftProgress)
        put("rightProgress", receipt.rightProgress)
        put("layerDrawCalls", JSONObject().apply { receipt.layerDrawCalls.forEach { (layer, calls) -> put(layer, calls) } })
        put("l4PerimeterDropletCount", receipt.l4PerimeterDropletCount)
        put("l4DrawCalls", receipt.l4DrawCalls)
        put("contactHighlightCount", receipt.contactHighlightCount)
        put("usedV2Material", receipt.usedV2Material)
        put("refractionTextureId", receipt.refractionTextureId)
        put("materialTextureIds", org.json.JSONArray(receipt.materialTextureIds))
        put("timestampNs", receipt.timestampNs)
        put("glError", receipt.glError)
      } } ?: JSONObject.NULL)
      put("perimeterFlowSequenceReceipt", status?.perimeterFlowSequenceReceipt?.let { receipt -> JSONObject().apply {
        put("firstFrameId", receipt.firstFrameId)
        put("lastFrameId", receipt.lastFrameId)
        put("frameCount", receipt.frameCount)
        put("durationNs", receipt.durationNs)
        put("flowTimeStartSec", receipt.flowTimeStartSec)
        put("flowTimeEndSec", receipt.flowTimeEndSec)
        put("activeLayerIds", org.json.JSONArray(receipt.activeLayerIds.toList()))
        put("lastFrameTimestampNs", receipt.lastFrameTimestampNs)
      } } ?: JSONObject.NULL)
    }

    val gateIdentity = current.activeContourGateIdentity
    val drawReceipt = current.contourDrawReceipt
    val stabilityReceipt = current.contourStabilityReceipt
    val revealReceipt = current.speciesRevealReceipt
    val revealPresentationReceipt = current.speciesRevealPresentationReceipt
    val handoffReceipt = current.resultHandoffReceipt
    val currentRuntimeIdentityMatches = gateIdentity != null && status?.let {
      it.sessionId == gateIdentity.sessionId && it.hostInstanceId == gateIdentity.hostInstanceId &&
        it.glContextEpoch == gateIdentity.contextEpoch && it.layoutRevision == gateIdentity.layoutRevision &&
        it.photoGenerationId == gateIdentity.photoGenerationId && it.taskId == gateIdentity.taskId &&
        it.replayToken == gateIdentity.replayToken
    } == true
    val validBranchReceipt = isValidFishEnergyBranchArrivalReceipt(
      receipt = branchReceipt,
      hostInstanceId = gateIdentity?.hostInstanceId,
      sessionId = gateIdentity?.sessionId.orEmpty(),
      contextEpoch = gateIdentity?.contextEpoch ?: -1L,
      photoGenerationId = gateIdentity?.photoGenerationId ?: -1L,
      taskId = gateIdentity?.taskId ?: -1L,
      layoutRevision = gateIdentity?.layoutRevision ?: -1L,
      replayToken = gateIdentity?.replayToken ?: -1L,
      contourIdentity = gateIdentity?.contourIdentity,
      contourTraceClosed = current.contourData?.traceClosed == true,
      branchModuleReady = status?.moduleStatuses?.get("FishEnergyBranch")?.state == VisualModuleState.READY,
    )
    val stableReceiptValid = isValidContourStabilityReceipt(stabilityReceipt, gateIdentity)
    val speciesReceiptValid = isValidSpeciesRevealReceipt(revealReceipt, gateIdentity)
    val speciesPresentationValid = isValidSpeciesRevealPresentationReceipt(
      revealPresentationReceipt,
      revealReceipt,
      gateIdentity,
    )
    val resultReceiptValid = isValidResultHandoffReceipt(handoffReceipt, gateIdentity)
    val resultActionsPresentationValid = isValidResultActionsPresentationReceipt(
      current.resultActionsPresentationReceipt,
      handoffReceipt,
      gateIdentity,
    )
    val fullFlowComplete = currentRuntimeIdentityMatches && status.orbReadiness.fullOrbReady &&
      status.orbEnergyOutputReceipt != null && status.photoEnergyContactReceipt?.contactEventObserved == true &&
      status.perimeterFlowSequenceReceipt?.let { sequence ->
        sequence.frameCount >= 24 && sequence.durationNs >= 250_000_000L &&
          sequence.activeLayerIds.containsAll(setOf("L1", "L2", "L3", "L4"))
      } == true && current.fishBranchArrivalIdentity == gateIdentity.contourIdentity && validBranchReceipt &&
      isValidContourDrawCompleteReceipt(drawReceipt, gateIdentity) && stableReceiptValid &&
      speciesReceiptValid && speciesPresentationValid && resultReceiptValid && resultActionsPresentationValid
    val fullFlowReceipts = JSONObject().apply {
      put("status", if (fullFlowComplete) "FULL_FLOW_CHAIN_CAPTURED" else "PARTIAL")
      put("identity", gateIdentity?.let { identity -> JSONObject().apply {
        put("sessionId", identity.sessionId)
        put("hostInstanceId", identity.hostInstanceId)
        put("contextEpoch", identity.contextEpoch)
        put("photoGenerationId", identity.photoGenerationId)
        put("taskId", identity.taskId)
        put("replayToken", identity.replayToken)
        put("layoutRevision", identity.layoutRevision)
        put("contourIdentity", identity.contourIdentity)
        put("drawIdentity", identity.drawIdentity)
      } } ?: JSONObject.NULL)
      put("currentRuntimeIdentityMatches", currentRuntimeIdentityMatches)
      put("contourGeometry", current.contourData?.let { contour -> JSONObject().apply {
        put("identity", gateIdentity?.let { contourGateIdentityJson(it) } ?: JSONObject.NULL)
        put("traceClosed", contour.traceClosed)
        put("terminationReason", contour.terminationReason.name)
        put("rawPointCount", contour.rawPointCount)
        put("simplifiedPointCount", contour.simplifiedPointCount)
        put("bezierSegmentCount", contour.bezierSegments.size)
        put("totalLength", contour.totalLength)
        put("extractionTimeMs", contour.extractionTimeMs)
      } } ?: JSONObject.NULL)
      put("orbEnergyAndPerimeter", energyFlowReceipts)
      put("fishBranch", fishEnergyBranch)
      put("contourDraw", drawReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", isValidContourDrawCompleteReceipt(receipt, gateIdentity))
        put("sessionId", receipt.identity.sessionId)
        put("hostInstanceId", receipt.identity.hostInstanceId)
        put("contextEpoch", receipt.identity.contextEpoch)
        put("photoGenerationId", receipt.identity.photoGenerationId)
        put("taskId", receipt.identity.taskId)
        put("replayToken", receipt.identity.replayToken)
        put("layoutRevision", receipt.identity.layoutRevision)
        put("drawIdentity", receipt.identity.drawIdentity)
        put("frameTimestampNs", receipt.frameTimestampNs)
      } } ?: JSONObject.NULL)
      put("contourStability", stabilityReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", stableReceiptValid)
        put("sessionId", receipt.identity.sessionId)
        put("hostInstanceId", receipt.identity.hostInstanceId)
        put("contextEpoch", receipt.identity.contextEpoch)
        put("photoGenerationId", receipt.identity.photoGenerationId)
        put("taskId", receipt.identity.taskId)
        put("replayToken", receipt.identity.replayToken)
        put("layoutRevision", receipt.identity.layoutRevision)
        put("drawIdentity", receipt.identity.drawIdentity)
        put("stableStartNs", receipt.stableStartNs)
        put("stableEndNs", receipt.stableEndNs)
        put("durationNs", receipt.durationNs)
        put("frameCount", receipt.frameCount)
      } } ?: JSONObject.NULL)
      put("speciesReveal", revealReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", speciesReceiptValid)
        put("identity", contourGateIdentityJson(receipt.identity))
        put("classifierStatus", receipt.classifierStatus.name)
        put("speciesKey", receipt.speciesKey ?: JSONObject.NULL)
        put("displayNameZh", receipt.displayNameZh ?: JSONObject.NULL)
        put("score", receipt.score ?: JSONObject.NULL)
        put("classifierCropIdentity", receipt.classifierCropIdentity ?: JSONObject.NULL)
        put("timestampNs", receipt.timestampNs)
      } } ?: JSONObject.NULL)
      put("speciesRevealPresentation", revealPresentationReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", speciesPresentationValid)
        put("identity", contourGateIdentityJson(receipt.identity))
        put("displayText", receipt.displayText)
        put("timestampNs", receipt.timestampNs)
        put("frameCommitTimestampNs", receipt.frameCommitTimestampNs)
        put("visibleSinceTimestampNs", receipt.visibleSinceTimestampNs)
        put("textBoundsPx", org.json.JSONArray(listOf(
          receipt.textBoundsPx.leftPx,
          receipt.textBoundsPx.topPx,
          receipt.textBoundsPx.rightPx,
          receipt.textBoundsPx.bottomPx,
        )))
        put("statusRectPx", org.json.JSONArray(listOf(
          receipt.statusRectPx.leftPx,
          receipt.statusRectPx.topPx,
          receipt.statusRectPx.rightPx,
          receipt.statusRectPx.bottomPx,
        )))
      } } ?: JSONObject.NULL)
      put("resultHandoff", handoffReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", resultReceiptValid)
        put("sessionId", receipt.identity.sessionId)
        put("hostInstanceId", receipt.identity.hostInstanceId)
        put("contextEpoch", receipt.identity.contextEpoch)
        put("photoGenerationId", receipt.identity.photoGenerationId)
        put("taskId", receipt.identity.taskId)
        put("replayToken", receipt.identity.replayToken)
        put("layoutRevision", receipt.identity.layoutRevision)
        put("frameTimestampNs", receipt.frameTimestampNs)
      } } ?: JSONObject.NULL)
      put("resultActionsPresentation", current.resultActionsPresentationReceipt?.let { receipt -> JSONObject().apply {
        put("accepted", resultActionsPresentationValid)
        put("identity", contourGateIdentityJson(receipt.identity))
        put("drawTimestampNs", receipt.drawTimestampNs)
        put("frameCommitTimestampNs", receipt.frameCommitTimestampNs)
        put("boundsPx", org.json.JSONArray(listOf(
          receipt.boundsPx.leftPx,
          receipt.boundsPx.topPx,
          receipt.boundsPx.rightPx,
          receipt.boundsPx.bottomPx,
        )))
      } } ?: JSONObject.NULL)
    }

    return mapOf(
      "fish_classifier_trace.json" to classifierTrace.toJson().toByteArray(Charsets.UTF_8),
      "gl_runtime_events.jsonl" to selectLines(
        { it.optString("module") in setOf("GLHost", "Background", "PhotoTexture", "PhotoDisplay", "LiveLayout", "TaskEnergy", "FishEnergyBranch", "Perimeter", "Refraction", "WaterWorld", "WaterWorldStaging", "SphereComposite", "OrbCoreVolume", "FrameCoordinator", "SurfaceResize") },
        "GL runtime",
      ),
      "bitmap_lifecycle.jsonl" to selectLines({ it.optString("module") == "DisplayBitmapLeaseRegistry" }, "Bitmap lifecycle"),
      "visual_gate_timeline.jsonl" to selectLines(
        { it.optString("event").contains("BRANCH") || it.optString("event").contains("CONTOUR") ||
          it.optString("event").contains("CLASSIFIER") || it.optString("event").contains("SPECIES") ||
          it.optString("event").contains("GATE") || it.optString("event").contains("HANDOFF") ||
          it.optString("event").contains("RESULT") },
        "visual gate",
      ),
      "resource_coordination.json" to resourceCoordination.toString(2).toByteArray(Charsets.UTF_8),
      "stage04_05_resource_manifest.json" to (stage04_05Manifest?.toString(2) ?: "{\"status\":\"NOT_CAPTURED\"}").toByteArray(Charsets.UTF_8),
      "stage04_05_resource_consumption.json" to stage04_05ResourceEvidence.toString(2).toByteArray(Charsets.UTF_8),
      "stage04_05_runtime_events.jsonl" to selectLines(
        {
          it.optString("event").startsWith("STAGE04_05_") ||
            (it.optString("event") == "ASSET_LOAD_FAILED" && it.optString("module") == "Stage04_05GpuAssets")
        },
        "Stage 04–05 resource and load",
      ),
      "fish_energy_branch.json" to fishEnergyBranch.toString(2).toByteArray(Charsets.UTF_8),
      "ai_orb_energy_flow.json" to energyFlowReceipts.toString(2).toByteArray(Charsets.UTF_8),
      "full_flow_receipts.json" to fullFlowReceipts.toString(2).toByteArray(Charsets.UTF_8),
    )
  }

  fun onDiagnosticExportMessageShown() {
    _uiState.update { it.copy(diagnosticExportMessage = null) }
  }

  fun cancelAndResetToEmpty() {
    captureResourceSampleAsync("photo_generation_cancel", activeTaskId, _uiState.value.photoGenerationId)
    photoGenerationCounter.incrementAndGet()
    coordinator.recordAnimationCompletion(activeTaskId, latestShaderFps)
    activeTaskId = 0L
    val prevJob = coordinator.cancelCurrentTask()
    val prevLoadJob = loadJob
    prevLoadJob?.cancel()
    loadJob = null
    val prevClassifierJob = classifierJob
    prevClassifierJob?.cancel()
    classifierJob = null
    currentClassifierIdentity = null
    cachedClassifierIdentity = null
    cachedClassifierResult = null
    cachedClassifierStatus = null
    currentDetection = null
    val oldGenerationId = _uiState.value.photoGenerationId
    val oldWork = workBitmap
    workBitmap = null

    _uiState.update {
      FishMaskUiState(
        contourConfig = it.contourConfig,
        effect02Config = it.effect02Config,
      )
    }

    if (coordinator.isShutdownRequested()) {
      return
    }

    val job = cleanupScope.launch {
      runCatching { prevLoadJob?.join() }
      runCatching { prevClassifierJob?.join() }
      runCatching { prevJob?.join() }
      slimSamSegmenter.clearPhotoEmbeddingCache()
      displayBitmapLeases.requestOwnerRelease(oldGenerationId)
      recycleSafely(oldWork)
    }
    pendingCleanupJobs.add(job)
    job.invokeOnCompletion { pendingCleanupJobs.remove(job) }
  }

  private val bitmapRecycleLock = Any()

  private fun recycleSafely(vararg bitmaps: Bitmap?) {
    synchronized(bitmapRecycleLock) {
      for (bmp in bitmaps) {
        if (bmp != null && !bmp.isRecycled) {
          bmp.recycle()
        }
      }
    }
  }

  internal fun shutdownAsync(): Job {
    synchronized(shutdownLock) {
      shutdownJob?.let { return it }
      photoGenerationCounter.incrementAndGet()
      coordinator.recordAnimationCompletion(activeTaskId, latestShaderFps)
      coordinator.beginShutdown()
      val pendingLoadJob = loadJob
      pendingLoadJob?.cancel()
      loadJob = null
      val pendingClassifierWarmup = classifierWarmupJob
      pendingClassifierWarmup?.cancel()
      classifierWarmupJob = null
      val pendingClassifierJob = classifierJob
      pendingClassifierJob?.cancel()
      classifierJob = null
      currentClassifierIdentity = null
      currentDetection = null
      val oldGenerationId = _uiState.value.photoGenerationId
      val oldWork = workBitmap
      workBitmap = null
      _uiState.update {
        it.copy(
          displayBitmap = null,
          coordinateMapper = null,
          contourData = null,
        )
      }

      val job = cleanupScope.launch {
        try {
          coordinator.awaitAllNativeOperations()
          val resetCleanups = synchronized(pendingCleanupJobs) {
            pendingCleanupJobs.toList().also { pendingCleanupJobs.clear() }
          }
          resetCleanups.forEach { runCatching { it.join() } }
          runCatching { pendingLoadJob?.join() }
          runCatching { pendingClassifierWarmup?.join() }
          runCatching { pendingClassifierJob?.join() }
          runCatching { speciesClassifier.closeAndAwait() }
          coordinator.recordPhase(ShutdownPhase.WAIT_VIEWMODEL_LOAD_JOB)
          coordinator.closeNativeResources(
            releaseBitmapReferences = {
              displayBitmapLeases.requestOwnerRelease(oldGenerationId)
              coordinator.recordPhase(ShutdownPhase.RELEASE_DISPLAY_BITMAP_OWNER)
              recycleSafely(oldWork)
              coordinator.recordPhase(ShutdownPhase.RECYCLE_WORK_BITMAP)
            },
          )
        } finally {
          cleanupScope.cancel()
        }
      }
      shutdownJob = job
      return job
    }
  }

  internal suspend fun clearForTestAndAwait() {
    onCleared()
    shutdownAsync().join()
  }

  override fun onCleared() {
    super.onCleared()
    shutdownAsync()
  }
}

internal fun isValidResultActionsPresentationReceipt(
  receipt: ResultActionsPresentationReceipt?,
  handoffReceipt: ResultHandoffReceipt?,
  identity: ContourGateIdentity?,
): Boolean {
  val currentIdentity = identity ?: return false
  val handoff = handoffReceipt ?: return false
  val actions = receipt ?: return false
  if (!isValidResultHandoffReceipt(handoff, currentIdentity)) return false
  return actions.identity == currentIdentity && actions.drawTimestampNs >= handoff.frameTimestampNs &&
    (actions.frameCommitTimestampNs == 0L || actions.frameCommitTimestampNs > actions.drawTimestampNs) &&
    actions.boundsPx.isValid()
}
