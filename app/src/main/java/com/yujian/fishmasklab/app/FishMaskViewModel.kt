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
import com.yujian.fishmasklab.integration.orb.task.DisplayBitmapLeaseRegistry
import com.yujian.fishmasklab.integration.orb.task.DisplayBitmapUploadLease
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadReceipt
import com.yujian.fishmasklab.integration.orb.task.PhotoTextureUploadRequest
import com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus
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
  val activeContourGateIdentity: ContourGateIdentity? = null,
  val contourStable: Boolean = false,
  val classificationTerminal: Boolean = false,
  val recognitionResultReady: Boolean = false,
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
              animationWindowComplete = if (event.contourData != null && contourIdentity != curr.contourIdentity) false else curr.animationWindowComplete,
              contourDrawComplete = if (event.contourData != null && contourIdentity != curr.contourIdentity) false else curr.contourDrawComplete,
              contourStable = if (event.contourData != null && contourIdentity != curr.contourIdentity) false else curr.contourStable,
              classificationTerminal = if (event.contourData != null && contourIdentity != curr.contourIdentity) false else curr.classificationTerminal,
              recognitionResultReady = if (event.contourData != null && contourIdentity != curr.contourIdentity) false else curr.recognitionResultReady,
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
        contourStable = false,
        classificationTerminal = false,
        recognitionResultReady = false,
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
      )
    }
  }

  fun onVisualRuntimeStatusChanged(status: Tab2WaterWorldRuntimeStatus) {
    val before = _uiState.value
    if (status.photoGenerationId != before.photoGenerationId || status.taskId != activeTaskId ||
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
        status.taskId != activeTaskId || status.hostInstanceId != current.visualHostInstanceId ||
        status.replayToken != current.replayToken.toLong() ||
        (current.visualRuntimeStatus?.glContextEpoch ?: 0L) > status.glContextEpoch
      ) return@update current
      val realContourReady = current.contourData?.traceClosed == true &&
        current.contourIdentity != null && current.contourIdentity == "${current.photoGenerationId}:${current.taskId}"
      val displayFailed = VisualRuntimeFallbackPolicy.requiresComposePhoto(status)
      current.copy(
        visualRuntimeStatus = status,
        uploadedPhotoGenerationId = if (displayFailed) null else current.uploadedPhotoGenerationId,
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
    _uiState.update { current ->
      val status = current.visualRuntimeStatus
      if (!receipt.arrivedAtRealAnchor || receipt.glError != 0 || receipt.vertexCount <= 0 ||
        receipt.drawTimestampNs <= 0L || receipt.contourIdentity.isBlank() ||
        current.photoGenerationId != receipt.photoGenerationId || current.taskId != receipt.taskId ||
        current.contourIdentity != receipt.contourIdentity || current.contourData?.traceClosed != true ||
        current.visualHostInstanceId == null || status?.hostInstanceId != current.visualHostInstanceId ||
        status.glContextEpoch != receipt.contextEpoch || status.layoutRevision != receipt.layoutRevision ||
        status.taskId != receipt.taskId || status.replayToken != receipt.replayToken ||
        status.moduleStatuses["FishEnergyBranch"]?.state != VisualModuleState.READY ||
        receipt.replayToken != current.replayToken.toLong()
      ) {
        current
      } else {
        current.copy(
          fishBranchArrivalIdentity = receipt.contourIdentity,
          visualFallbackContourIdentity = null,
        )
      }
    }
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
        contourStableRevealKey = null,
        activeContourGateIdentity = null,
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
        contourStable = false,
        classificationTerminal = false,
        recognitionResultReady = false,
        fishBranchArrivalIdentity = null,
        contourStableRevealKey = null,
        activeContourGateIdentity = null,
        visualFallbackContourIdentity = if (
          it.visualRuntimeStatus?.moduleStatuses?.get("FishEnergyBranch")?.state == VisualModuleState.FAILED &&
          it.contourData?.traceClosed == true
        ) it.contourIdentity else null,
        replayToken = it.replayToken + 1,
      )
    }
  }

  fun onContourGateIdentityChanged(identity: ContourGateIdentity?) {
    _uiState.update { current ->
      if (identity == null) current
      else if (
        identity.photoGenerationId == current.photoGenerationId &&
        identity.taskId == activeTaskId && identity.contourIdentity == current.contourIdentity &&
        identity.replayToken == current.replayToken.toLong()
      ) current.copy(activeContourGateIdentity = identity) else current
    }
  }

  fun onContourFullyDrawn(identity: ContourGateIdentity, frameTimestampNs: Long) {
    val state = _uiState.value
    if (state.activeContourGateIdentity != identity || state.contourIdentity != identity.contourIdentity ||
      state.photoGenerationId != identity.photoGenerationId || state.taskId != identity.taskId ||
      state.replayToken.toLong() != identity.replayToken || !state.isResultVisible || frameTimestampNs <= 0L
    ) return
    _uiState.update { current ->
      if (current.activeContourGateIdentity == identity && current.contourIdentity == identity.contourIdentity &&
        current.photoGenerationId == identity.photoGenerationId && current.taskId == identity.taskId
      ) current.copy(contourDrawComplete = true) else current
    }
    RuntimeBreadcrumbStore.record(
      event = "CONTOUR_DRAW_COMPLETE",
      status = "SUCCESS",
      module = "FishContourGlowCanvas",
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      metrics = mapOf("drawIdentity" to identity.drawIdentity),
    )
    classifierTrace.record(
      name = "FISH_CONTOUR_FULLY_DRAWN",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = currentClassifierIdentity?.stableKey,
      contourIdentity = identity.contourIdentity,
      status = "PASS",
      timestampMonoNs = frameTimestampNs,
      metrics = mapOf(
        "drawIdentity" to identity.drawIdentity,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
        "frameTimestampNs" to frameTimestampNs,
      ),
    )
    classifierTrace.record(
      name = "FISH_CONTOUR_STABLE_START",
      taskId = identity.taskId,
      photoGenerationId = identity.photoGenerationId,
      cropIdentity = currentClassifierIdentity?.stableKey,
      contourIdentity = identity.contourIdentity,
      status = "STARTED",
      timestampMonoNs = frameTimestampNs,
    )
  }

  fun onContourStable(identity: ContourGateIdentity, stableStartNs: Long, stableEndNs: Long) {
    val state = _uiState.value
    if (state.activeContourGateIdentity != identity || state.contourIdentity != identity.contourIdentity ||
      state.photoGenerationId != identity.photoGenerationId || state.taskId != identity.taskId ||
      state.replayToken.toLong() != identity.replayToken || !state.isResultVisible ||
      stableStartNs <= 0L || stableEndNs - stableStartNs < 1_000_000_000L
    ) return
    _uiState.update { current ->
      if (current.activeContourGateIdentity == identity && current.contourIdentity == identity.contourIdentity &&
        current.photoGenerationId == identity.photoGenerationId && current.taskId == identity.taskId &&
        current.replayToken.toLong() == identity.replayToken && current.isResultVisible
      ) current.copy(
        contourStableRevealKey = identity.contourIdentity,
        contourStable = true,
      ) else current
    }
    RuntimeBreadcrumbStore.record(
      event = "CONTOUR_STABLE_1000MS",
      status = "SUCCESS",
      module = "ContourStabilityTracker",
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
      metrics = mapOf("drawIdentity" to identity.drawIdentity, "stableDurationNs" to stableEndNs - stableStartNs),
    )
    val currentState = _uiState.value
    classifierTrace.record(
      name = "FISH_CONTOUR_STABLE_COMPLETE",
      taskId = identity.taskId,
      photoGenerationId = currentState.photoGenerationId,
      cropIdentity = currentClassifierIdentity?.stableKey,
      contourIdentity = identity.contourIdentity,
      status = "PASS",
      timestampMonoNs = stableEndNs,
      metrics = mapOf(
        "stableStartNs" to stableStartNs,
        "stableEndNs" to stableEndNs,
        "stableDurationNs" to (stableEndNs - stableStartNs).coerceAtLeast(0L),
        "drawIdentity" to identity.drawIdentity,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
      ),
    )
    coordinator.recordClassifierStageSpan(
      identity.taskId,
      "contour_stable_1000ms",
      stableStartNs,
      stableEndNs,
      metrics = mapOf(
        "contourIdentity" to identity.contourIdentity,
        "drawIdentity" to identity.drawIdentity,
        "photoGenerationId" to identity.photoGenerationId,
        "taskId" to identity.taskId,
        "replayToken" to identity.replayToken,
        "layoutRevision" to identity.layoutRevision,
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
    val current = _uiState.value
    if (current.activeContourGateIdentity != identity || current.contourIdentity != identity.contourIdentity ||
      current.photoGenerationId != identity.photoGenerationId || current.taskId != identity.taskId ||
      current.replayToken.toLong() != identity.replayToken || current.contourStable || !current.isResultVisible
    ) return
    if (!_uiState.compareAndSet(
        current,
        current.copy(
          pipelineState = PipelineState.ERROR,
          errorReason = RecognitionErrorReason.RECOGNITION_INCOMPLETE,
          diagnosticDetail = detail,
          classificationTerminal = false,
          recognitionResultReady = false,
        ),
      )
    ) return
    RuntimeBreadcrumbStore.record(
      event = "VISUAL_GATE_TIMEOUT",
      status = "FAILED",
      module = "FishContourGlowCanvas",
      errorCode = gate,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      replayToken = identity.replayToken,
      layoutRevision = identity.layoutRevision,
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
    val current = _uiState.value
    val revealKey = current.contourIdentity ?: return
    if (current.contourStableRevealKey != revealKey) return
    if (current.classifierStatus !in setOf(
        FishClassificationStatus.SUCCESS,
        FishClassificationStatus.CONFIRM,
        FishClassificationStatus.UNKNOWN,
        FishClassificationStatus.ERROR,
      )
    ) return
    _uiState.update { state ->
      if (state.contourIdentity == revealKey && state.contourStableRevealKey == revealKey &&
        state.classifierStatus in setOf(
          FishClassificationStatus.SUCCESS,
          FishClassificationStatus.CONFIRM,
          FishClassificationStatus.UNKNOWN,
          FishClassificationStatus.ERROR,
        )
      ) state.copy(
        classificationTerminal = true,
        recognitionResultReady = true,
        pipelineState = PipelineState.RESULT,
      ) else state
    }
    if (!speciesRevealRecordedKeys.add(revealKey)) return
    val result = current.classifierResult
    val revealedNs = SystemClock.elapsedRealtimeNanos()
    classifierTrace.record(
      name = "FISH_SPECIES_REVEAL",
      taskId = activeTaskId,
      photoGenerationId = current.photoGenerationId,
      cropIdentity = currentClassifierIdentity?.stableKey,
      contourIdentity = revealKey,
      status = current.classifierStatus.name,
      timestampMonoNs = revealedNs,
      metrics = mapOf(
        "top1" to (result?.top1?.speciesKey ?: "NONE"),
        "top1Score" to (result?.top1?.score ?: 0f),
        "revealedNs" to revealedNs,
      ),
    )
    coordinator.recordClassifierStageSpan(
      activeTaskId,
      "fish_species_reveal",
      revealedNs,
      revealedNs,
      metrics = mapOf(
        "contourIdentity" to revealKey,
        "classificationStatus" to current.classifierStatus.name,
        "species" to (result?.top1?.speciesKey ?: "NONE"),
      ),
    )
  }

  fun onTimelineInitialWindowCompleted() {
    coordinator.recordAnimationCompletion(activeTaskId, latestShaderFps)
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
    val perimeterReceipt = status?.perimeterActivationReceipt
    val branchSnapshot = status?.fishEnergyBranchSnapshot
    val branchReceipt = status?.fishEnergyBranchDrawReceipt
    val fishEnergyBranch = org.json.JSONObject().apply {
      put("status", status?.branchGateState ?: "NOT_CAPTURED")
      put("photoGenerationId", status?.photoGenerationId ?: current.photoGenerationId)
      put("taskId", status?.taskId ?: current.taskId)
      put("hostInstanceId", status?.hostInstanceId ?: JSONObject.NULL)
      put("contextEpoch", status?.glContextEpoch ?: 0L)
      put("layoutRevision", status?.layoutRevision ?: 0L)
      put("replayToken", status?.replayToken ?: current.replayToken)
      put("perimeterActivationReceipt", perimeterReceipt?.let { receipt -> org.json.JSONObject().apply {
        put("drawStatus", receipt.drawStatus)
        put("drawCalls", receipt.drawCalls)
        put("leftActiveProgress", receipt.leftActiveProgress)
        put("rightActiveProgress", receipt.rightActiveProgress)
        put("timestampNs", receipt.timestampNs)
        put("snapshotElapsedMs", receipt.taskEnergySnapshot.elapsedMs)
      } } ?: JSONObject.NULL)
      put("branchSnapshot", branchSnapshot?.let { branch -> org.json.JSONObject().apply {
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
        put("curveControlPoints", org.json.JSONArray().apply {
          branch.curveControlPoints.forEach { p -> put(org.json.JSONArray().put(p.x).put(p.y)) }
        })
      } } ?: JSONObject.NULL)
      put("drawReceipt", branchReceipt?.let { receipt -> org.json.JSONObject().apply {
        put("branchId", receipt.branchId)
        put("contourIdentity", receipt.contourIdentity)
        put("vertexCount", receipt.vertexCount)
        put("glError", receipt.glError)
        put("arrivedAtRealAnchor", receipt.arrivedAtRealAnchor)
        put("contextEpoch", receipt.contextEpoch)
        put("layoutRevision", receipt.layoutRevision)
        put("taskId", receipt.taskId)
        put("replayToken", receipt.replayToken)
        put("drawTimestampNs", receipt.drawTimestampNs)
      } } ?: JSONObject.NULL)
      put("visualFallbackContourIdentity", current.visualFallbackContourIdentity ?: JSONObject.NULL)
      put("fishBranchArrivalIdentity", current.fishBranchArrivalIdentity ?: JSONObject.NULL)
    }
    val energyFlowReceipts = JSONObject().apply {
      put("status", if (status == null) "NOT_CAPTURED" else "CAPTURED")
      put("identity", JSONObject().apply {
        put("hostInstanceId", status?.hostInstanceId ?: JSONObject.NULL)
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
        put("photoTargetPx", org.json.JSONArray().put(receipt.photoTargetPx.x).put(receipt.photoTargetPx.y))
        put("streamEndpointPx", org.json.JSONArray().put(receipt.streamEndpointPx.x).put(receipt.streamEndpointPx.y))
        put("endpointErrorPx", receipt.endpointErrorPx)
        put("releaseProgress", receipt.releaseProgress)
        put("contactEventObserved", receipt.contactEventObserved)
        put("vertexCount", receipt.vertexCount)
        put("drawCalls", receipt.drawCalls)
        put("timestampNs", receipt.timestampNs)
        put("glError", receipt.glError)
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

    return mapOf(
      "fish_classifier_trace.json" to classifierTrace.toJson().toByteArray(Charsets.UTF_8),
      "gl_runtime_events.jsonl" to selectLines(
        { it.optString("module") in setOf("GLHost", "Background", "PhotoTexture", "PhotoDisplay", "LiveLayout", "TaskEnergy", "FishEnergyBranch", "Perimeter", "Refraction", "WaterWorld", "WaterWorldStaging", "SphereComposite", "OrbCoreVolume", "FrameCoordinator", "SurfaceResize") },
        "GL runtime",
      ),
      "bitmap_lifecycle.jsonl" to selectLines({ it.optString("module") == "DisplayBitmapLeaseRegistry" }, "Bitmap lifecycle"),
      "visual_gate_timeline.jsonl" to selectLines(
        { it.optString("event").contains("BRANCH") || it.optString("event").contains("CONTOUR") || it.optString("event").contains("CLASSIFIER") || it.optString("event").contains("SPECIES") || it.optString("event").contains("GATE") },
        "visual gate",
      ),
      "resource_coordination.json" to resourceCoordination.toString(2).toByteArray(Charsets.UTF_8),
      "fish_energy_branch.json" to fishEnergyBranch.toString(2).toByteArray(Charsets.UTF_8),
      "ai_orb_energy_flow.json" to energyFlowReceipts.toString(2).toByteArray(Charsets.UTF_8),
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
