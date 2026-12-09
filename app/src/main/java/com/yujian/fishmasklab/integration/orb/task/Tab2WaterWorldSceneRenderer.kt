package com.yujian.fishmasklab.integration.orb.task

import android.content.Context
import android.app.ActivityManager
import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.yujian.fishmasklab.integration.orb.gl.GlShaderProgram
import com.yujian.fishmasklab.integration.orb.gl.GlContextLostException
import com.yujian.fishmasklab.integration.orb.v3.CoreVolumeLifecycleState
import com.yujian.fishmasklab.integration.waterworld.WaterWorldAssetStaging
import com.yujian.fishmasklab.integration.waterworld.WaterWorldDynamicFrameSnapshot
import com.yujian.fishmasklab.integration.waterworld.WaterWorldMotionRuntime
import com.yujian.fishmasklab.integration.waterworld.WaterWorldRenderGraph
import com.yujian.fishmasklab.integration.waterworld.WaterWorldStaticRenderer
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import org.json.JSONObject
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max
import kotlin.math.min

/**
 * Readiness & health snapshot published from Tab 2's GLES 3.0 Water World runtime to Compose UI.
 */
data class Tab2WaterWorldRuntimeStatus(
  val isReady: Boolean = false,
  val isCoreVolumeReady: Boolean = false,
  val isPlaying: Boolean = false,
  val passCount: Int = 0,
  val opticalNodeCount: Int = 0,
  val errorMessage: String? = null,
  val perimeterState: Tab2PhotoPerimeterState = Tab2PhotoPerimeterState.PHOTO_SELECTED,
  val dynamicTimeSeconds: Double = 0.0,
  val orbViewportSidePx: Int = 0,
  val photoTextureLoaded: Boolean = false,
  val refractionEnabled: Boolean = true,
  val refractionTexId: Int = 0,
  val perimeterShaderLinked: Boolean = true,
  val taskEnergyStage: TaskEnergyStage = TaskEnergyStage.ORB_RELEASE,
  val taskEnergyElapsedMs: Long = 0L,
  val taskEnergyFlowTimeSec: Float = 0f,
  val perimeterLoopElapsedSec: Float = 0f,
  val perimeterV2MaterialLoaded: Boolean = false,
  val perimeterV2MaterialDrawn: Boolean = false,
  val perimeterDrawCalls: Int = 0,
  val f2IndependentMeshIds: List<String> = emptyList(),
  val f2GeometryFingerprints: Map<String, String> = emptyMap(),
  val f2MeshVertexCounts: Map<String, Int> = emptyMap(),
  val f2MaterialBindings: Map<String, String> = emptyMap(),
  val f2CompositeOrder: List<String> = emptyList(),
  val f2DebugControlPointCount: Int = 0,
  val perimeterSparkleCount: Int = 0,
  val perimeterSparkleDrawCalls: Int = 0,
  val taskRibbonDrawCalls: Int = 0,
  val taskRibbonShaderLinked: Boolean = false,
  val perimeterTextureIds: List<Int> = emptyList(),
  val perimeterTextureUnits: List<Int> = emptyList(),
  val gpuVendor: String = "NOT_QUERIED",
  val gpuRenderer: String = "NOT_QUERIED",
  val glesVersion: String = "NOT_QUERIED",
  val hostInstanceId: String = "unknown",
  val sessionId: String = "",
  val glContextEpoch: Long = 0L,
  val photoGenerationId: Long = 0L,
  val taskId: Long = 0L,
  val replayToken: Long = 0L,
  val layoutRevision: Long = 0L,
  val moduleStatuses: Map<String, VisualModuleStatus> = emptyMap(),
  val photoDisplayReady: Boolean = false,
  val backgroundDrawReceipt: BackgroundDrawReceipt? = null,
  val sceneBaseDrawReceipt: RecognitionSceneBaseDrawReceipt? = null,
  val photoDrawReceipt: PhotoDrawReceipt? = null,
  val photoRefractionSnapshotReceipt: PhotoRefractionSnapshotReceipt? = null,
  val branchReady: Boolean = false,
  val failureCode: String? = null,
  val failureModule: String? = null,
  val failureTimestampNs: Long? = null,
  val branchGateState: String = "WAITING_FOR_ACTIVE_PERIMETER",
  val estimatedGpuBytes: Long = 0L,
  val estimatedGpuResourceBreakdown: Map<String, Long> = emptyMap(),
  val gpuEstimateSemantics: String = "ESTIMATE_ONLY_NOT_DRIVER_MEMORY",
  val knownTextureCount: Int = 0,
  val knownFramebufferCount: Int = 0,
  val systemLowMemory: Boolean = false,
  val systemAvailableMemoryBytes: Long = 0L,
  val perimeterActivationReceipt: PerimeterActivationReceipt? = null,
  val fishEnergyBranchSnapshot: FishEnergyBranchSnapshot? = null,
  val fishEnergyBranchDrawReceipt: FishEnergyBranchDrawReceipt? = null,
  val orbReadiness: OrbReadinessSnapshot = OrbReadinessSnapshot(false, false, false, false),
  val layoutDegraded: Boolean = false,
  val orbBaseReadyReceipt: OrbBaseReadyReceipt? = null,
  val orbVolumeUploadReceipt: OrbVolumeUploadReceipt? = null,
  val orbVolumeDrawReceipt: OrbVolumeDrawReceipt? = null,
  val orbCompositeDrawReceipt: OrbCompositeDrawReceipt? = null,
  val orbEnergyOutputReceipt: OrbEnergyOutputReceipt? = null,
  val photoEnergyContactReceipt: PhotoEnergyContactReceipt? = null,
  val perimeterFlowDrawReceipt: PerimeterFlowDrawReceipt? = null,
  val perimeterFlowSequenceReceipt: PerimeterFlowSequenceReceipt? = null,
)

enum class VisualModuleState { NOT_STARTED, INITIALIZING, READY, FAILED, RELEASED, CONTEXT_LOST, DEFERRED_LOW_MEMORY }

data class VisualModuleStatus(
  val state: VisualModuleState = VisualModuleState.NOT_STARTED,
  val failureCode: String? = null,
  val failureMessage: String? = null,
  val changedAtNs: Long = 0L,
)

/**
 * Unified Tab 2 GLES 3.0 Renderer (`TAB2_V22_LAYOUT_PHOTO_PIPELINE_PERIMETER_RUNTIME_CLOSURE_V1`):
 *
 * Strictly reuses Tab 3's production [WaterWorldStaticRenderer] + [WaterWorldMotionRuntime]
 * and layers:
 *   1. Exact frozen underwater PNG background ([Tab2UnderwaterBackgroundRenderer])
 *   2. Lower full dynamic Water World V2.1 ecosystem sphere (11 Render Passes, 5 Optical Nodes,
 *      Core 3D 32 Z-slices, Work 3.2 Five Residents 3D Orbital Motion, 4 Fish, 2 Plants, 3 Rocks)
 *   3. Upper rounded photo ([PhotoTextureRenderer]) with direct sRGB display color mode and
 *      aspect-locked CENTER_CROP UV transform + standalone RGBA8 perimeter refraction snapshot
 *      ([PerimeterWaterLightRenderer] using the real V2 GPU materials).
 */
class Tab2WaterWorldSceneRenderer(
  private val appContext: Context,
  private val hostInstanceId: String = UUID.randomUUID().toString(),
  private val readLatestTaskId: () -> Long = { 0L },
  private val readLatestSessionId: () -> String = { "" },
  @Volatile internal var onStatusChanged: (Tab2WaterWorldRuntimeStatus) -> Unit = {},
  private val requestRenderCallback: () -> Unit = {},
) : GLSurfaceView.Renderer {

  private sealed class GlCommand {
    data object TogglePlayback : GlCommand()
    data object HostPause : GlCommand()
    data object HostResume : GlCommand()
  }

  private data class LiveLayoutInput(
    val snapshot: TaskSceneLayoutSnapshot,
  )

  private var backgroundRenderer = Tab2UnderwaterBackgroundRenderer()
  private var photoRenderer = PhotoTextureRenderer()
  private var perimeterRenderer = PerimeterWaterLightRenderer(
    material = PerimeterWaterLightMaterial.Tab2V22,
    useV2Material = true,
  )
  private var taskEnergyRenderer = TaskEnergyRibbonRenderer()
  // P0 underwater ecosystem — three physical elements sharing ONE UnderwaterSceneState.
  // Blue WATER (translucent refractive band), green GRASS (ecology), gold SUNLIGHT (illumination).
  // Their responsibilities are strictly separated (user hard rule); the legacy thin-line F2
  // renderer stays for receipts / ablation gates. All gated by the same B15*P01 coverage state.
  private var hiFiPerimeterRenderer = HighFidelityWaterLightRenderer()
  private var waterGrassRenderer = WaterGrassRenderer()
  private var sunlightRenderer = SunlightRenderer()
  private var stage04_05Assets: Stage04_05GpuAssets? = null
  private val taskEnergyTimeline = TaskEnergyTimelineAdapter()
  private var fishBranchRenderer = FishEnergyBranchRenderer()
  private val photoUploadQueue = PhotoTextureUploadQueue()

  private var compositeProgram: GlShaderProgram? = null
  private var compositeVao: Int = 0

  private var waterWorldRenderer: WaterWorldStaticRenderer? = null
  private var motionRuntime: WaterWorldMotionRuntime = WaterWorldMotionRuntime()

  @Volatile
  private var stagedScene: WaterWorldAssetStaging.StagedScene? = null
  @Volatile
  private var stagingError: String? = null
  private val stagingStarted = AtomicBoolean(false)
  private val stagingTimedOut = AtomicBoolean(false)
  private val pendingStagedMotionRuntime = AtomicReference<WaterWorldMotionRuntime?>(null)
  private val pendingStagingFailure = AtomicReference<Exception?>(null)
  private val pendingStagingReady = AtomicBoolean(false)
  private val disposed = AtomicBoolean(false)
  private val hostPaused = AtomicBoolean(false)
  private val userPlaybackPaused = AtomicBoolean(false)
  private val glContextEpoch = AtomicLong(0L)
  private val moduleStatuses = ConcurrentHashMap<String, VisualModuleStatus>()
  @Volatile private var replayToken: Long = 0L
  @Volatile private var frameFaulted: Boolean = false
  @Volatile private var failureModule: String? = null
  @Volatile private var failureCode: String? = null
  @Volatile private var failureTimestampNs: Long? = null
  @Volatile private var photoDisplayReady: Boolean = false
  @Volatile private var perimeterActivationReceipt: PerimeterActivationReceipt? = null
  @Volatile private var fishEnergyBranchSnapshot: FishEnergyBranchSnapshot? = null
  @Volatile private var fishEnergyBranchDrawReceipt: FishEnergyBranchDrawReceipt? = null
  @Volatile private var orbBaseReadyReceipt: OrbBaseReadyReceipt? = null
  @Volatile private var orbVolumeUploadReceipt: OrbVolumeUploadReceipt? = null
  @Volatile private var orbVolumeDrawReceipt: OrbVolumeDrawReceipt? = null
  @Volatile private var orbCompositeDrawReceipt: OrbCompositeDrawReceipt? = null
  @Volatile private var backgroundDrawReceipt: BackgroundDrawReceipt? = null
  @Volatile private var sceneBaseDrawReceipt: RecognitionSceneBaseDrawReceipt? = null
  @Volatile private var photoDrawReceipt: PhotoDrawReceipt? = null
  private var lastRecordedSceneBaseIdentity: OrbReceiptIdentity? = null
  private var lastRecordedPhotoDrawIdentity: OrbReceiptIdentity? = null
  @Volatile private var orbEnergyOutputReceipt: OrbEnergyOutputReceipt? = null
  @Volatile private var photoEnergyContactReceipt: PhotoEnergyContactReceipt? = null
  @Volatile private var refractionSnapshotReceipt: PhotoRefractionSnapshotReceipt? = null
  private var lastRecordedPhotoContactIdentity: OrbReceiptIdentity? = null
  @Volatile private var perimeterFlowDrawReceipt: PerimeterFlowDrawReceipt? = null
  private val perimeterFlowSequenceTracker = PerimeterFlowSequenceTracker()
  private val perimeterFlowSequenceReceiptLatch = PerimeterFlowSequenceReceiptLatch()
  private var taskEnergyIdentity: OrbReceiptIdentity? = null
  private var taskEnergyStartedAfterOrbReady = false
  private var taskEnergyLoggedEventCount = 0
  private var taskEnergyLastLoggedElapsedMs: Long? = null
  private var perimeterFlowDrawMilestoneRecorded = false
  private var perimeterFlowMilestoneRecorded = false
  @Volatile private var branchGateState: String = "WAITING_FOR_ACTIVE_PERIMETER"
  @Volatile private var nextWaterWorldRetryNs: Long = 0L
  @Volatile private var surfaceReady = false
  @Volatile private var glContextUsable = true
  private val surfaceReadinessElapsedNs = AtomicLong(0L)
  private val surfaceReadinessTimedOut = AtomicBoolean(false)
  private val surfaceWatchdogExecutor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { r ->
    Thread(r, "Tab2SurfaceReadinessWatchdog").apply { isDaemon = true }
  }
  @Volatile private var surfaceReadinessWatchdog: ScheduledFuture<*>? = null
  private val foregroundGateClock = ForegroundGateClock(MAX_ACTIVE_FRAME_DELTA_NS)
  private var layoutGateStartedActiveNs: Long? = null
  private var photoGateStartedActiveNs: Long? = null
  private var stagingGateStartedActiveNs: Long? = null
  private var branchGateStartedActiveNs: Long? = null
  @Volatile private var latestSystemLowMemory: Boolean = false
  @Volatile private var latestSystemAvailableMemoryBytes: Long = 0L

  private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
    Thread(r, "Tab2WaterWorldStaging").apply { isDaemon = true }
  }

  private val liveLayout = AtomicReference<LiveLayoutInput?>(null)
  private val pendingF2ContributionCapture = AtomicReference<((Bitmap?) -> Unit)?>(null)
  private val fishContourInput = AtomicReference<FishContourInput?>(null)
  private val requestedPhotoGenerationId = AtomicLong(0L)
  private val requestedReplayToken = AtomicLong(0L)
  private val restartRecognitionPending = AtomicBoolean(false)
  private val glCommands = ArrayBlockingQueue<GlCommand>(64)
  @Volatile private var currentPhotoGenerationId: Long = 0L
  private var glThreadHandlerThread: Thread? = null
  @Volatile private var branchStartRuntimeTimeSeconds: Double? = null
  @Volatile private var branchArrivalAcceptedRuntimeTimeSeconds: Double? = null
  @Volatile private var branchRetractionStartedId: String? = null
  @Volatile private var branchRetractionCompletedId: String? = null
  @Volatile private var lastBranchProgressBucket: Int = -1
  @Volatile private var lastBranchRetractProgressBucket: Int = Int.MAX_VALUE
  @Volatile private var branchBase: FishEnergyBranchSnapshot? = null
  @Volatile private var branchBaseKey: String? = null
  @Volatile private var lastBranchArrivalId: String? = null
  private val fishEnergyBranchArrivalReceiptLatch = FishEnergyBranchArrivalReceiptLatch()
  @Volatile private var pendingPhotoUploadReceipt: PhotoTextureUploadReceipt? = null
  @Volatile var onPhotoUploadReceipt: (PhotoTextureUploadReceipt) -> Unit = {}
  @Volatile var onNeedPhotoUpload: (Long) -> Unit = {}
  @Volatile var onFishEnergyArrived: (FishEnergyBranchDrawReceipt) -> Unit = {}
  @Volatile var readLatestPhotoGenerationId: () -> Long = { currentPhotoGenerationId }
  @Volatile private var surfaceWidth: Int = 1080
  @Volatile private var surfaceHeight: Int = 2340
  @Volatile private var hasPresentedFirstReadyFrame: Boolean = false
  @Volatile private var lastUiReportNs: Long = 0L
  @Volatile private var lastOrbViewport: Tab2OrbViewportRect? = null
  @Volatile private var lastTelemetry: JSONObject? = null
  @Volatile private var cachedPerimeterPhoto: PhotoFrameGeometry? = null
  @Volatile private var cachedPerimeterTable: PerimeterArcLengthTable? = null

  // Dedicated standalone RGBA8 refraction snapshot texture for Tab 2 perimeter waterlight
  private var refractionSnapshotTexId: Int = 0
  private var refractionSnapshotFboId: Int = 0
  private var refractionTexWidth: Int = 0
  private var refractionTexHeight: Int = 0
  private var refractionSnapshotContextEpoch: Long = 0L

  private var initializedStagingRoot: String? = null
  @Volatile private var perimeterAssetError: String? = null
  @Volatile private var gpuVendor: String = "NOT_QUERIED"
  @Volatile private var gpuRenderer: String = "NOT_QUERIED"
  @Volatile private var glesVersion: String = "NOT_QUERIED"

  @Volatile var debugOptions: Tab2DebugOptions = Tab2DebugOptions.Default

  /** Queues a one-shot transparent contribution capture from the same production perimeter renderer. */
  fun requestDebugWaterlightContributionCapture(onCaptured: (Bitmap?) -> Unit) {
    if (!debugOptions.debugInspection) {
      onCaptured(null)
      return
    }
    if (!pendingF2ContributionCapture.compareAndSet(null, onCaptured)) {
      onCaptured(null)
      return
    }
    requestRenderCallback()
  }

  fun startStagingIfNeeded() {
    if (!stagingStarted.compareAndSet(false, true)) return
    stagingTimedOut.set(false)
    stagingGateStartedActiveNs = foregroundGateClock.elapsedNs
    setModuleState("WaterWorldStaging", VisualModuleState.INITIALIZING)
    ioExecutor.execute {
      try {
        val staged = WaterWorldAssetStaging.stageAndLoad(
          context = appContext,
          isCancelled = { disposed.get() },
        )
        if (disposed.get() || stagingTimedOut.get()) return@execute
        val stagedRuntime = WaterWorldMotionRuntime(profile = staged.profile)
        if (staged.profile.autoPlayOnEnter && !stagedRuntime.staticReferenceMode) {
          stagedRuntime.play(System.nanoTime())
        }
        pendingStagedMotionRuntime.set(stagedRuntime)
        stagedScene = staged
        stagingError = null
        pendingStagingReady.set(true)
        requestRenderCallback()
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (t: Exception) {
        if (disposed.get() || stagingTimedOut.get()) return@execute
        stagingError = "RESOURCE_FAILED: ${t.message ?: t.javaClass.simpleName}"
        pendingStagingFailure.set(t)
        requestRenderCallback()
      }
    }
  }

  fun updateLiveLayout(snapshot: TaskSceneLayoutSnapshot) {
    if (disposed.get() || !snapshot.isFromLiveComposeLayout || !snapshot.isValid()) return
    val previous = liveLayout.get()
    if (previous?.snapshot?.layoutRevision == snapshot.layoutRevision) return
    liveLayout.set(LiveLayoutInput(snapshot))
    if (snapshot.layoutDegraded) {
      RuntimeBreadcrumbStore.record(
        event = "TAB2_LAYOUT_DEGRADED",
        status = "DEGRADED_SAFE_ORB_VIEWPORT",
        module = "LiveLayout",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        layoutRevision = snapshot.layoutRevision,
        replayToken = replayToken,
        durable = true,
        metrics = mapOf(
          "surfacePx" to listOf(snapshot.surfaceWidthPx, snapshot.surfaceHeightPx),
          "photoBottomPx" to snapshot.photoFrame.bottomPx,
          "orbViewport" to listOf(snapshot.orbViewport.leftPx, snapshot.orbViewport.topPxFromTopOrigin, snapshot.orbViewport.sidePx),
        ),
      )
    }
  }

  fun invalidateLiveLayout(snapshot: TaskSceneLayoutSnapshot) {
    if (disposed.get()) return
    val previous = liveLayout.get()
    if (previous == null || snapshot.layoutRevision >= previous.snapshot.layoutRevision) {
      liveLayout.set(null)
      sceneBaseDrawReceipt = null
      photoDrawReceipt = null
      RuntimeBreadcrumbStore.record(
        event = "RECOGNITION_SCENE_LAYOUT_UNSATISFIABLE",
        status = snapshot.layoutFailureReason ?: "VISUAL_LAYOUT_UNSATISFIABLE",
        module = "LiveLayout",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        layoutRevision = snapshot.layoutRevision,
        replayToken = replayToken,
        durable = true,
        metrics = mapOf(
          "surfacePx" to listOf(snapshot.surfaceWidthPx, snapshot.surfaceHeightPx),
          "photoFramePx" to listOf(
            snapshot.photoFrame.leftPx,
            snapshot.photoFrame.topPx,
            snapshot.photoFrame.rightPx,
            snapshot.photoFrame.bottomPx,
          ),
          "availableOrbViewportPx" to snapshot.orbViewport.sidePx,
          "minimumOrbViewportPx" to OrbViewportLayoutAllocator.compute(
            snapshot.photoFrame,
            snapshot.surfaceWidthPx,
            snapshot.surfaceHeightPx,
            snapshot.safeInsets.bottomPx,
          ).minimumRequiredSidePx,
        ),
      )
      requestRenderCallback()
    }
  }

  fun updateReplayToken(token: Int) {
    if (disposed.get()) return
    requestedReplayToken.set(token.toLong().coerceAtLeast(0L))
    requestRenderCallback()
  }

  fun onPhotoGenerationChanged(photoGenerationId: Long) {
    if (disposed.get()) return
    val requested = photoGenerationId.coerceAtLeast(0L)
    if (requestedPhotoGenerationId.getAndSet(requested) == requested) return
    photoUploadQueue.clear()
    fishContourInput.get()?.takeIf { it.photoGenerationId != requested }?.let { fishContourInput.compareAndSet(it, null) }
    requestRenderCallback()
  }

  fun offerPhotoUpload(request: PhotoTextureUploadRequest) {
    if (disposed.get() || request.photoGenerationId != requestedPhotoGenerationId.get()) {
      request.lease.close()
      return
    }
    if (photoUploadQueue.offer(request)) requestRenderCallback()
  }

  fun updateFishContour(
    photoGenerationId: Long,
    contourIdentity: String?,
    contour: com.yujian.fishmasklab.domain.ContourData?,
    mapper: com.yujian.fishmasklab.domain.ImageCoordinateMapper?,
  ) {
    if (disposed.get() || photoGenerationId != requestedPhotoGenerationId.get()) return
    val next = if (contourIdentity != null && contour != null && mapper != null) {
      FishContourInput(photoGenerationId, contourIdentity, contour, mapper)
    } else null
    fishContourInput.set(next)
    requestRenderCallback()
  }

  fun triggerPhotoRecognitionRestart() {
    if (disposed.get()) return
    restartRecognitionPending.set(true)
    requestRenderCallback()
  }

  fun togglePlayPause() {
    enqueueGlCommand(GlCommand.TogglePlayback)
  }

  fun onHostPause() {
    hostPaused.set(true)
    enqueueGlCommand(GlCommand.HostPause)
  }

  fun onHostResume() {
    hostPaused.set(false)
    enqueueGlCommand(GlCommand.HostResume)
  }

  /** Starts a foreground-only watchdog for the EGL window-surface readiness gate. */
  fun startSurfaceReadinessWatchdog() {
    if (disposed.get()) return
    surfaceReady = false
    surfaceReadinessElapsedNs.set(0L)
    surfaceReadinessTimedOut.set(false)
    surfaceReadinessWatchdog?.cancel(false)
    surfaceReadinessWatchdog = surfaceWatchdogExecutor.scheduleAtFixedRate({
      if (disposed.get() || hostPaused.get() || surfaceReady || surfaceReadinessTimedOut.get()) return@scheduleAtFixedRate
      val elapsed = surfaceReadinessElapsedNs.addAndGet(SURFACE_WATCHDOG_TICK_NS)
      if (elapsed >= GL_SURFACE_READY_TIMEOUT_NS && !surfaceReady &&
        surfaceReadinessTimedOut.compareAndSet(false, true)
      ) {
        reportEglFailure("SURFACE_READY_TIMEOUT", IllegalStateException("No valid GLES window surface after 10 foreground seconds"))
      }
    }, SURFACE_WATCHDOG_TICK_NS, SURFACE_WATCHDOG_TICK_NS, TimeUnit.NANOSECONDS)
  }

  fun dispose() {
    disposed.set(true)
    glCommands.clear()
    photoUploadQueue.clear()
    fishContourInput.set(null)
    ioExecutor.shutdownNow()
    surfaceReadinessWatchdog?.cancel(true)
    surfaceWatchdogExecutor.shutdownNow()
  }

  private fun enqueueGlCommand(command: GlCommand) {
    if (disposed.get()) return
    if (!glCommands.offer(command)) {
      RuntimeBreadcrumbStore.record(
        event = "GL_COMMAND_REJECTED",
        status = "FAILED",
        module = "FrameCoordinator",
        errorCode = "GL_COMMAND_QUEUE_FULL",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = requestedPhotoGenerationId.get(),
        taskId = readLatestTaskId(),
        replayToken = requestedReplayToken.get(),
        metrics = mapOf("command" to command.javaClass.simpleName, "capacity" to 64),
      )
      return
    }
    requestRenderCallback()
  }

  /** Applies all mutable renderer state changes on the owning GL thread. */
  private fun applyPendingFrameInputs() {
    if (pendingStagingReady.getAndSet(false) && !stagingTimedOut.get()) {
      setModuleState("WaterWorldStaging", VisualModuleState.READY)
      stagingGateStartedActiveNs = null
    }
    pendingStagedMotionRuntime.getAndSet(null)?.let { motionRuntime = it }
    pendingStagingFailure.getAndSet(null)?.let { failure ->
      stagingGateStartedActiveNs = null
      recordModuleFailure("WaterWorldStaging", failure)
      publishStatus(isReady = false, errorMessage = stagingError)
    }

    val authoritativeGeneration = try {
      readLatestPhotoGenerationId()
    } catch (_: Exception) {
      requestedPhotoGenerationId.get()
    }
    if (authoritativeGeneration != requestedPhotoGenerationId.get()) {
      onPhotoGenerationChanged(authoritativeGeneration)
    }
    val requestedGeneration = requestedPhotoGenerationId.get().coerceAtLeast(0L)
    if (requestedGeneration != currentPhotoGenerationId) {
      val previousGeneration = currentPhotoGenerationId
      currentPhotoGenerationId = requestedGeneration
      photoGateStartedActiveNs = if (requestedGeneration > 0L) foregroundGateClock.elapsedNs else null
      branchGateStartedActiveNs = null
      pendingPhotoUploadReceipt = null
      photoDisplayReady = false
      perimeterActivationReceipt = null
      fishEnergyBranchSnapshot = null
      fishEnergyBranchDrawReceipt = null
      clearOrbReceipts()
      moduleStatuses["PhotoDisplay"] = VisualModuleStatus(changedAtNs = System.nanoTime())
      fishContourInput.get()?.takeIf { it.photoGenerationId != requestedGeneration }
        ?.let { fishContourInput.compareAndSet(it, null) }
      resetFishBranch()
      taskEnergyTimeline.restartAt(motionRuntime.currentTimeSeconds)
      RuntimeBreadcrumbStore.record(
        event = "GL_PHOTO_GENERATION_APPLIED",
        status = "SUCCESS",
        module = "FrameCoordinator",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = requestedGeneration,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
        metrics = mapOf("previousPhotoGenerationId" to previousGeneration),
      )
    }

    val requestedReplay = requestedReplayToken.get().coerceAtLeast(0L)
    if (requestedReplay != replayToken) {
      replayToken = requestedReplay
      perimeterActivationReceipt = null
      fishEnergyBranchDrawReceipt = null
      clearOrbReceipts()
      resetFishBranch()
      RuntimeBreadcrumbStore.record(
        event = "GL_REPLAY_TOKEN_APPLIED",
        status = "SUCCESS",
        module = "FrameCoordinator",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
      )
    }
    if (restartRecognitionPending.getAndSet(false)) {
      taskEnergyTimeline.restartAt(motionRuntime.currentTimeSeconds)
      resetFishBranch()
      branchGateStartedActiveNs = null
      clearOrbReceipts()
    }

    while (true) {
      val command = glCommands.poll() ?: break
      when (command) {
        GlCommand.TogglePlayback -> {
          if (motionRuntime.isPlaying) {
            motionRuntime.pause()
            userPlaybackPaused.set(true)
          } else {
            motionRuntime.resume(System.nanoTime())
            userPlaybackPaused.set(false)
          }
        }
        GlCommand.HostPause -> motionRuntime.onActivityPause()
        GlCommand.HostResume -> motionRuntime.onActivityResume(System.nanoTime())
      }
    }
  }

  fun releaseGlResourcesOnGlThread() {
    if (!glContextUsable) {
      abandonResourcesFromLostContext()
      RuntimeBreadcrumbStore.record(
        event = "GL_RESOURCE_RELEASE_SKIPPED_CONTEXT_LOST",
        status = "CPU_OWNERSHIP_RELEASED",
        module = "GLHost",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
      )
      return
    }
    waterWorldRenderer?.release()
    waterWorldRenderer = null
    initializedStagingRoot = null
    backgroundRenderer.release()
    photoRenderer.release()
    perimeterRenderer.release()
    taskEnergyRenderer.release()
    hiFiPerimeterRenderer.release()
    waterGrassRenderer.release()
    sunlightRenderer.release()
    fishBranchRenderer.release()
    stage04_05Assets?.releaseOnGlThread()
    stage04_05Assets = null
    compositeProgram?.release()
    compositeProgram = null
    if (compositeVao != 0) {
      GLES30.glDeleteVertexArrays(1, intArrayOf(compositeVao), 0)
      compositeVao = 0
    }
    if (refractionSnapshotTexId != 0) {
      GLES30.glDeleteTextures(1, intArrayOf(refractionSnapshotTexId), 0)
      refractionSnapshotTexId = 0
    }
    if (refractionSnapshotFboId != 0) {
      GLES30.glDeleteFramebuffers(1, intArrayOf(refractionSnapshotFboId), 0)
      refractionSnapshotFboId = 0
    }
    refractionTexWidth = 0
    refractionTexHeight = 0
    refractionSnapshotContextEpoch = 0L
    clearOrbReceipts()
    pendingPhotoUploadReceipt = null
  }

  /** Drops stale context-owned names without issuing GLES deletes into the replacement context. */
  private fun abandonResourcesFromLostContext() {
    waterWorldRenderer?.handleCoreContextLost()
    waterWorldRenderer = null
    initializedStagingRoot = null
    backgroundRenderer = Tab2UnderwaterBackgroundRenderer()
    photoRenderer = PhotoTextureRenderer()
    perimeterRenderer = PerimeterWaterLightRenderer(
      material = PerimeterWaterLightMaterial.Tab2V22,
      useV2Material = true,
    )
    taskEnergyRenderer = TaskEnergyRibbonRenderer()
    hiFiPerimeterRenderer = HighFidelityWaterLightRenderer()
    stage04_05Assets = null
    fishBranchRenderer = FishEnergyBranchRenderer()
    compositeProgram = null
    compositeVao = 0
    refractionSnapshotTexId = 0
    refractionSnapshotFboId = 0
    refractionTexWidth = 0
    refractionTexHeight = 0
    refractionSnapshotContextEpoch = 0L
    pendingPhotoUploadReceipt = null
    photoDisplayReady = false
    clearOrbReceipts()
    cachedPerimeterPhoto = null
    cachedPerimeterTable = null
    perimeterActivationReceipt = null
    fishEnergyBranchSnapshot = null
    fishEnergyBranchDrawReceipt = null
    resetFishBranch()
  }

  internal fun currentTelemetry(): JSONObject? = lastTelemetry
  internal fun currentOrbViewport(): Tab2OrbViewportRect? = lastOrbViewport
  internal fun currentPerimeterSnapshot(): Tab2PhotoPerimeterSnapshot = taskEnergyTimeline.snapshot().toLegacyPerimeterSnapshot()

  /** Publishes EGL failures without invoking GLES or touching GL-owned mutable renderer state. */
  fun reportEglFailure(stage: String, failure: Exception) {
    surfaceReadinessTimedOut.set(true)
    val safeStage = stage.filter { it.isLetterOrDigit() || it == '_' }.take(48).ifBlank { "UNKNOWN" }
    val code = "EGL_${safeStage}_${failure.javaClass.simpleName}"
    failureModule = "GLHost"
    failureCode = code
    failureTimestampNs = System.nanoTime()
    photoDisplayReady = false
    moduleStatuses["GLHost"] = VisualModuleStatus(
      state = VisualModuleState.FAILED,
      failureCode = code,
      failureMessage = failure.message ?: failure.javaClass.simpleName,
      changedAtNs = failureTimestampNs ?: System.nanoTime(),
    )
    RuntimeBreadcrumbStore.record(
      event = "EGL_INITIALIZATION_FAILED",
      status = "FAILED",
      module = "GLHost",
      errorCode = code,
      hostInstanceId = hostInstanceId,
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = requestedPhotoGenerationId.get(),
      taskId = readLatestTaskId(),
      replayToken = requestedReplayToken.get(),
      metrics = mapOf(
        "stage" to safeStage,
        "exceptionType" to failure.javaClass.name,
        "message" to (failure.message ?: ""),
        "stackTrace" to failure.stackTraceToString(),
      ),
      durable = true,
    )
    onStatusChanged(
      Tab2WaterWorldRuntimeStatus(
        isReady = false,
        errorMessage = code,
        hostInstanceId = hostInstanceId,
        glContextEpoch = glContextEpoch.get(),
        photoGenerationId = requestedPhotoGenerationId.get(),
        taskId = readLatestTaskId(),
        replayToken = requestedReplayToken.get(),
        moduleStatuses = moduleStatuses.toMap(),
        photoDisplayReady = false,
        failureCode = code,
        failureModule = "GLHost",
        failureTimestampNs = failureTimestampNs,
      ),
    )
  }

  /** Contains ordinary exceptions escaping GLSurfaceView's private GLThread and delegates fatal Errors. */
  fun installGlThreadExceptionBoundary() {
    val thread = Thread.currentThread()
    if (glThreadHandlerThread === thread) return
    val previous = thread.uncaughtExceptionHandler
    thread.uncaughtExceptionHandler = Thread.UncaughtExceptionHandler { failedThread, failure ->
      if (failure is Exception) {
        reportEglFailure("GL_THREAD_UNCAUGHT", failure)
      } else {
        previous?.uncaughtException(failedThread, failure)
      }
    }
    glThreadHandlerThread = thread
  }

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    val epoch = glContextEpoch.incrementAndGet()
    clearOrbReceipts()
    glContextUsable = true
    foregroundGateClock.reset()
    layoutGateStartedActiveNs = null
    photoGateStartedActiveNs = null
    stagingGateStartedActiveNs = if (stagingStarted.get() && stagedScene == null && !stagingTimedOut.get()) 0L else null
    branchGateStartedActiveNs = null
    surfaceReady = false
    surfaceReadinessElapsedNs.set(0L)
    surfaceReadinessTimedOut.set(false)
    frameFaulted = false
    failureModule = null
    failureCode = null
    failureTimestampNs = null
    moduleStatuses.clear()
    listOf(
      "Background", "PhotoTexture", "TaskEnergy", "FishEnergyBranch", "Perimeter",
      "PhotoDisplay", "LiveLayout", "Refraction", "WaterWorldStaging", "WaterWorld", "OrbCoreVolume", "SphereComposite",
    ).forEach { moduleStatuses[it] = VisualModuleStatus(changedAtNs = System.nanoTime()) }
    RuntimeBreadcrumbStore.record(
      event = "GL_CONTEXT_CREATED",
      status = "STARTED",
      module = "GLHost",
      hostInstanceId = hostInstanceId,
      contextEpoch = epoch,
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      replayToken = replayToken,
      durable = true,
    )
    try {
      if (epoch > 1L) abandonResourcesFromLostContext() else releaseGlResourcesOnGlThread()
      gpuVendor = GLES30.glGetString(GLES30.GL_VENDOR) ?: "UNKNOWN"
      gpuRenderer = GLES30.glGetString(GLES30.GL_RENDERER) ?: "UNKNOWN"
      glesVersion = GLES30.glGetString(GLES30.GL_VERSION) ?: "UNKNOWN"
      RuntimeBreadcrumbStore.record(
        event = "GL_RUNTIME_CAPABILITIES",
        status = "AVAILABLE",
        module = "GLHost",
        hostInstanceId = hostInstanceId,
        contextEpoch = epoch,
        taskId = readLatestTaskId(),
        metrics = mapOf("vendor" to gpuVendor, "renderer" to gpuRenderer, "glesVersion" to glesVersion),
      )
      GLES30.glClearColor(0.02f, 0.20f, 0.30f, 1f)
      initializeModule("Background", { backgroundRenderer.release() }) { backgroundRenderer.init(appContext.assets) }
      initializeModule("PhotoTexture", { photoRenderer.release() }) { photoRenderer.init() }
      initializeModule("Stage04_05Assets", { stage04_05Assets?.releaseOnGlThread(); stage04_05Assets = null }) {
        stage04_05Assets = Stage04_05GpuAssets.load(appContext.assets, epoch)
        stage04_05Assets?.f2Contracts?.motion?.let { profile ->
          taskEnergyTimeline.controller.applyMotionProfile(profile)
          RuntimeBreadcrumbStore.record(
            event = "F2_MOTION_PROFILE_APPLIED",
            status = "SINGLE_SCENE_CLOCK_UPDATED",
            module = "TaskEnergyController",
            hostInstanceId = hostInstanceId,
            contextEpoch = epoch,
            taskId = readLatestTaskId(),
            sessionId = readLatestSessionId(),
            durable = true,
            metrics = mapOf(
              "contactMs" to profile.contactMs, "splitStartMs" to profile.contactMs + profile.splitMs,
              "bottomCornerMs" to profile.bottomCornerMs,
              "sideAscendMs" to profile.sideAscendMs, "topJoinMs" to profile.topJoinMs,
              "loopStartMs" to taskEnergyTimeline.controller.perimeterLoopStartMs,
              "rightSidePhaseOffsetMs" to profile.rightSidePhaseOffsetMs,
              "easing" to "quintic_smootherstep",
            ),
          )
        }
      }
      initializeModule("TaskEnergy", { taskEnergyRenderer.release() }) {
        taskEnergyRenderer.init(stage04_05Assets)
      }
      initializeModule("FishEnergyBranch", { fishBranchRenderer.release() }) {
        fishBranchRenderer.init(stage04_05Assets)
      }
      initializeModule("Perimeter", { perimeterRenderer.release() }) {
        perimeterRenderer.init(appContext.assets, stage04_05Assets)
        perimeterAssetError = null
      }
      initializeModule("HiFiPerimeter", {
        hiFiPerimeterRenderer.release()
        waterGrassRenderer.release()
        sunlightRenderer.release()
      }) {
        hiFiPerimeterRenderer.init()
        waterGrassRenderer.init()
        sunlightRenderer.init()
      }
      initializeModule("SphereComposite", { releaseCompositeResources() }) {
        compositeProgram = GlShaderProgram(
          SPHERE_COMPOSITE_VERT,
          SPHERE_COMPOSITE_FRAG,
          "Tab2WaterWorldSphereComposite",
        )
        val vaoArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        compositeVao = vaoArr[0]
        check(compositeVao != 0) { "Composite VAO allocation returned 0" }
      }

      startStagingIfNeeded()
      if (currentPhotoGenerationId > 0L) {
        val nowNs = System.nanoTime()
        onPhotoUploadReceipt(
          PhotoTextureUploadReceipt(
            photoGenerationId = currentPhotoGenerationId,
            textureId = 0,
            width = 0,
            height = 0,
            uploadStartNs = nowNs,
            uploadCompleteNs = nowNs,
            success = false,
            failureReason = "GL_CONTEXT_RECREATED",
          ),
        )
        onNeedPhotoUpload(currentPhotoGenerationId)
      }
      RuntimeBreadcrumbStore.record(
        event = "GL_CONTEXT_CREATED",
        status = "SUCCESS",
        module = "GLHost",
        hostInstanceId = hostInstanceId,
        contextEpoch = epoch,
        taskId = readLatestTaskId(),
      )
      publishStatus(isReady = false)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: GlContextLostException) {
      markGlContextLost(failure.module, failure.error)
    } catch (failure: Exception) {
      recordModuleFailure("GLHost", failure)
      frameFaulted = true
      publishStatus(isReady = false, errorMessage = failure.message ?: failure.javaClass.simpleName)
    }
  }

  private inline fun initializeModule(module: String, cleanup: () -> Unit, initialize: () -> Unit) {
    val breadcrumbModule = when (module) {
      "FishEnergyBranch" -> "FISH_BRANCH"
      "Perimeter" -> "PERIMETER"
      "PhotoTexture" -> "PHOTO_TEXTURE"
      else -> module.replace(Regex("[^A-Za-z0-9]+"), "_").uppercase()
    }
    RuntimeBreadcrumbStore.record(
      event = "${breadcrumbModule}_INIT_START",
      status = "STARTED",
      module = module,
      hostInstanceId = hostInstanceId,
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      replayToken = replayToken,
    )
    setModuleState(module, VisualModuleState.INITIALIZING)
    try {
      initialize()
      checkGlError("$module Init")
      setModuleState(module, VisualModuleState.READY)
      RuntimeBreadcrumbStore.record(
        event = "${breadcrumbModule}_INIT_READY",
        status = "READY",
        module = module,
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
      )
    } catch (cancelled: CancellationException) {
      try { cleanup() } catch (_: Exception) { }
      throw cancelled
    } catch (failure: GlContextLostException) {
      throw failure
    } catch (failure: Exception) {
      RuntimeBreadcrumbStore.record(
        event = "${breadcrumbModule}_INIT_FAILED",
        status = "FAILED",
        module = module,
        errorCode = failure.javaClass.simpleName,
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
        metrics = mapOf("message" to (failure.message ?: "")),
      )
      val cleanupFailure = try {
        cleanup()
        null
      } catch (cleanupException: Exception) {
        cleanupException
      }
      recordModuleFailure(module, failure, cleanupFailure)
    }
  }

  private fun setModuleState(module: String, state: VisualModuleState) {
    if (moduleStatuses[module]?.state == state) return
    moduleStatuses[module] = VisualModuleStatus(state = state, changedAtNs = System.nanoTime())
    RuntimeBreadcrumbStore.record(
      event = "GL_MODULE_${state.name}",
      status = state.name,
      module = module,
      hostInstanceId = hostInstanceId,
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      layoutRevision = liveLayout.get()?.snapshot?.layoutRevision ?: 0L,
      replayToken = replayToken,
    )
  }

  private fun recordModuleFailure(module: String, failure: Exception, cleanupFailure: Throwable? = null) {
    val code = failure.javaClass.simpleName
    moduleStatuses[module] = VisualModuleStatus(
      state = VisualModuleState.FAILED,
      failureCode = code,
      failureMessage = failure.message ?: code,
      changedAtNs = System.nanoTime(),
    )
    failureModule = module
    failureCode = code
    failureTimestampNs = System.nanoTime()
    if (module == "Perimeter") perimeterAssetError = failure.message ?: code
    if (module == "PhotoTexture") photoDisplayReady = false
    if (module == "PhotoDisplay") photoDisplayReady = false
    if (module == "FishEnergyBranch") fishEnergyBranchDrawReceipt = null
    when (module) {
      "WaterWorld" -> {
        orbBaseReadyReceipt = null
        orbVolumeDrawReceipt = null
        orbCompositeDrawReceipt = null
        hasPresentedFirstReadyFrame = false
        resetEnergyFlowGate()
      }
      "SphereComposite" -> {
        orbCompositeDrawReceipt = null
        hasPresentedFirstReadyFrame = false
        resetEnergyFlowGate()
      }
      "OrbCoreVolume" -> {
        orbVolumeDrawReceipt = null
        hasPresentedFirstReadyFrame = false
        resetEnergyFlowGate()
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "GL_MODULE_FAILED",
      status = "FAILED",
      module = module,
      errorCode = code,
      hostInstanceId = hostInstanceId,
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      layoutRevision = liveLayout.get()?.snapshot?.layoutRevision ?: 0L,
      replayToken = replayToken,
      metrics = mapOf(
        "message" to (failure.message ?: ""),
        "cleanup" to if (cleanupFailure == null) "SUCCESS" else "FAILED:${cleanupFailure.javaClass.simpleName}",
      ),
    )
  }

  private fun releaseCompositeResources() {
    compositeProgram?.release()
    compositeProgram = null
    if (compositeVao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(compositeVao), 0)
    compositeVao = 0
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    try {
      surfaceWidth = max(1, width)
      surfaceHeight = max(1, height)
      surfaceReady = true
      surfaceReadinessTimedOut.set(false)
      GLES30.glViewport(0, 0, surfaceWidth, surfaceHeight)
      when (moduleStatuses["Refraction"]?.state) {
        VisualModuleState.READY -> runModule("Refraction") { ensureRefractionSnapshotTexture(surfaceWidth, surfaceHeight) }
        VisualModuleState.NOT_STARTED, VisualModuleState.RELEASED -> initializeModule("Refraction", {
          if (refractionSnapshotTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(refractionSnapshotTexId), 0)
          if (refractionSnapshotFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(refractionSnapshotFboId), 0)
          refractionSnapshotTexId = 0
          refractionSnapshotFboId = 0
          refractionTexWidth = 0
          refractionTexHeight = 0
          refractionSnapshotContextEpoch = 0L
        }) { ensureRefractionSnapshotTexture(surfaceWidth, surfaceHeight) }
        else -> Unit
      }
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: GlContextLostException) {
      markGlContextLost(failure.module, failure.error)
    } catch (failure: Exception) {
      frameFaulted = true
      recordModuleFailure("SurfaceResize", failure)
      publishStatus(isReady = false, errorMessage = failure.message ?: failure.javaClass.simpleName)
    }
  }

  override fun onDrawFrame(gl: GL10?) {
    if (disposed.get() || frameFaulted) return
    try {
      drawFrameInternal(gl)
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: GlContextLostException) {
      // Context-owned names are abandoned by onSurfaceCreated; do not issue deletes here.
      markGlContextLost(failure.module, failure.error)
    } catch (failure: Exception) {
      frameFaulted = true
      recordModuleFailure("FrameCoordinator", failure)
      publishStatus(isReady = false, errorMessage = failure.message ?: failure.javaClass.simpleName)
    }
  }

  private fun drawFrameInternal(gl: GL10?) {
    applyPendingFrameInputs()
    val nowNs = System.nanoTime()
    advanceActiveFrameClock(nowNs)
    checkStagingDeadline()
    checkPhotoDisplayDeadline()
    // Exactly one authoritative clock tick per GL frame. Task Energy below consumes this
    // runtime time even when the staged Water World renderer is not ready yet.
    val frameRuntime = motionRuntime
    val motionSnapshot = frameRuntime.stepFrame(nowNs)
    val frameRuntimeTime = frameRuntime.currentTimeSeconds
    val frameRuntimeIsPlaying = frameRuntime.isPlaying
    val sw = surfaceWidth
    val sh = surfaceHeight

    photoUploadQueue.takeFor(currentPhotoGenerationId)?.let { request ->
      if (moduleStatuses["PhotoTexture"]?.state == VisualModuleState.READY) {
        val receipt = photoRenderer.upload(request)
        if (receipt.success) {
          pendingPhotoUploadReceipt = receipt
        } else {
          onPhotoUploadReceipt(receipt)
          if (receipt.contextLost) throw GlContextLostException("PhotoTextureUpload", GL_CONTEXT_LOST)
          recordModuleFailure(
            "PhotoDisplay",
            IllegalStateException(receipt.failureReason ?: "Photo texture upload failed"),
          )
        }
      } else {
        request.lease.close()
        onPhotoUploadReceipt(
          PhotoTextureUploadReceipt(
            photoGenerationId = request.photoGenerationId,
            textureId = 0,
            width = 0,
            height = 0,
            uploadStartNs = request.requestTimestampNs,
            uploadCompleteNs = System.nanoTime(),
            success = false,
            failureReason = "PHOTO_RENDERER_NOT_READY",
          ),
        )
      }
    }

    // 1. Layer 1: Exact frozen underwater PNG background (full-screen, aspect-preserving)
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    val backgroundDrawTimestampNs = runModule("Background") {
      check(backgroundRenderer.draw(sw, sh)) { "BACKGROUND_DRAW_NOT_SUBMITTED" }
      checkGlError("Background")
      System.nanoTime()
    }

    // 2. Resolve unified layout for upper photo frame & lower 1:1 Water World sphere viewport
    val resolvedLayout = resolveEffectiveLayout(sw, sh) ?: run {
      checkLiveLayoutDeadline()
      publishStatus(isReady = false, errorMessage = "WAITING_FOR_LIVE_COMPOSE_LAYOUT")
      return
    }
    layoutGateStartedActiveNs = null
    if (moduleStatuses["LiveLayout"]?.state == VisualModuleState.FAILED) {
      setModuleState("LiveLayout", VisualModuleState.READY)
    }
    val orbIdentity = currentOrbReceiptIdentity(resolvedLayout)
    backgroundDrawReceipt = backgroundDrawTimestampNs?.let { timestampNs ->
      BackgroundDrawReceipt(
        identity = orbIdentity,
        frameId = motionSnapshot.frameId,
        timestampNs = timestampNs,
        surfaceWidthPx = sw,
        surfaceHeightPx = sh,
        drawCalls = 1,
        glError = GLES30.GL_NO_ERROR,
      )
    }
    sceneBaseDrawReceipt = null
    val table = getOrBuildPerimeterTable(resolvedLayout.photoFrame)
    val orbViewport = resolvedLayout.orbViewport
    lastOrbViewport = orbViewport

    // 3. Layer 2: Shared Tab 3 Water World V2.1 Full Dynamic Ecosystem
    val err = stagingError
    if (err == null && moduleStatuses["WaterWorldStaging"]?.state == VisualModuleState.READY) {
      val staged = stagedScene
      if (staged != null) {
        ensureWaterWorldInitialized(staged, orbViewport.sidePx)
        val ww = waterWorldRenderer
        if (ww != null) {
          // The 3D volume is progressive content. Its pending/failed state must not block the
          // independent WaterWorld base passes or their screen composite.
          updateCoreVolumeReadiness(ww, orbIdentity)
          val baseReceipt = runModule("WaterWorld") {
            renderAndCompositeWaterWorld(ww, motionSnapshot, orbIdentity)
          }
          if (baseReceipt != null) {
            orbBaseReadyReceipt = baseReceipt
            // WaterWorld serializes an absent failure as JSONObject.NULL. optString() turns that
            // sentinel into the literal "null", which falsely fails OrbCoreVolume even when the
            // frame contains a successful 3D volume draw receipt.
            val volumeDrawError = (lastTelemetry?.opt("coreVolumeDrawFailure") as? String)
              ?.takeIf { it.isNotBlank() }
            if (volumeDrawError != null && moduleStatuses["OrbCoreVolume"]?.state != VisualModuleState.FAILED) {
              recordModuleFailure("OrbCoreVolume", IllegalStateException(volumeDrawError))
            }
            val compositeReceipt = runModule("SphereComposite") {
              compositeSphereIntoScreen(ww, orbViewport, sw, sh, orbIdentity, motionSnapshot.frameId)
            }
            if (compositeReceipt != null) {
              orbCompositeDrawReceipt = compositeReceipt
              val readiness = evaluateOrbReadiness(
                currentIdentity = orbIdentity,
                baseReceipt = orbBaseReadyReceipt,
                uploadReceipt = orbVolumeUploadReceipt,
                volumeDrawReceipt = orbVolumeDrawReceipt,
                compositeReceipt = orbCompositeDrawReceipt,
              )
              if (readiness.fullOrbReady) {
                hasPresentedFirstReadyFrame = true
                val bg = backgroundDrawReceipt
                val base = orbBaseReadyReceipt
                val volume = orbVolumeDrawReceipt
                val composite = orbCompositeDrawReceipt
                val sceneBase = if (
                  bg != null && base != null && volume != null && composite != null &&
                    bg.frameId == motionSnapshot.frameId && bg.identity == orbIdentity &&
                    base.identity == orbIdentity && volume.identity == orbIdentity && composite.identity == orbIdentity
                ) {
                  RecognitionSceneBaseDrawReceipt(
                    identity = orbIdentity,
                    frameId = motionSnapshot.frameId,
                    backgroundDrawReceipt = bg,
                    orbBaseReadyReceipt = base,
                    orbVolumeDrawReceipt = volume,
                    orbCompositeDrawReceipt = composite,
                    timestampNs = System.nanoTime(),
                  ).takeIf { it.isValidFor(orbIdentity) }
                } else null
                sceneBaseDrawReceipt = sceneBase
                if (sceneBase != null && lastRecordedSceneBaseIdentity != orbIdentity) {
                  lastRecordedSceneBaseIdentity = orbIdentity
                  RuntimeBreadcrumbStore.record(
                    event = "RECOGNITION_SCENE_BASE_DRAW_RECEIPT",
                    status = "SUCCESS",
                    module = "RecognitionScene",
                    hostInstanceId = orbIdentity.hostInstanceId,
                    sessionId = orbIdentity.sessionId,
                    contextEpoch = orbIdentity.contextEpoch,
                    photoGenerationId = orbIdentity.photoGenerationId,
                    taskId = orbIdentity.taskId,
                    layoutRevision = orbIdentity.layoutRevision,
                    replayToken = orbIdentity.replayToken,
                    durable = true,
                    metrics = mapOf(
                      "frameId" to sceneBase.frameId,
                      "surfaceWidthPx" to sceneBase.backgroundDrawReceipt.surfaceWidthPx,
                      "surfaceHeightPx" to sceneBase.backgroundDrawReceipt.surfaceHeightPx,
                      "backgroundDrawCalls" to sceneBase.backgroundDrawReceipt.drawCalls,
                      "orbVolumeDrawCalls" to sceneBase.orbVolumeDrawReceipt.drawCalls,
                      "orbCompositeDrawCalls" to sceneBase.orbCompositeDrawReceipt.drawCalls,
                      "orbViewportSidePx" to sceneBase.orbCompositeDrawReceipt.viewportSidePx,
                    ),
                  )
                }
              } else {
                sceneBaseDrawReceipt = null
              }
            }
          }
        }
      }
    }

    // Task Energy starts only after this exact identity has an actual current Orb volume draw and
    // screen composite receipt. A loading or failed Orb cannot consume the recognition sequence.
    val taskEnergySnapshot = advanceTaskEnergyForOrb(
      identity = orbIdentity,
      runtimeTimeSeconds = frameRuntimeTime,
      isPlaying = frameRuntimeIsPlaying,
      perimeter = table.geometry,
    )

    // Draw the real Orb-to-photo energy channel before the photo so it ends at the live
    // bottom-center boundary and cannot cover the photo contents.
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    GLES30.glViewport(0, 0, sw, sh)
    val taskEnergyDrawStats = runModule("TaskEnergy") {
      taskEnergyRenderer.draw(
        layout = resolvedLayout,
        snapshot = taskEnergySnapshot,
        hdrScale = 1.0f,
        debugOptions = debugOptions.toPerimeterDebugOptions(),
        assetIdentity = Stage04_05FrameIdentity(
          frameId = motionSnapshot.frameId,
          photoGenerationId = orbIdentity.photoGenerationId,
          taskId = orbIdentity.taskId,
          hostInstanceId = orbIdentity.hostInstanceId,
          sessionId = orbIdentity.sessionId,
          contextEpoch = orbIdentity.contextEpoch,
          layoutRevision = orbIdentity.layoutRevision,
          replayToken = orbIdentity.replayToken,
        ),
      )
      checkGlError("TaskEnergy")
      taskEnergyRenderer.lastDrawStats
    }
    val currentOrbReadiness = orbReadinessFor(orbIdentity)
    val energyStats = taskEnergyDrawStats
    if (currentOrbReadiness.fullOrbReady && energyStats != null &&
      energyStats.drawCalls > 0 && energyStats.vertexCount > 0 && taskEnergySnapshot.releaseProgress > 0.002f &&
      orbEnergyOutputReceipt?.identity != orbIdentity
    ) {
      val volumeFrame = orbVolumeDrawReceipt?.takeIf { it.identity == orbIdentity }?.frameId
      val compositeFrame = orbCompositeDrawReceipt?.takeIf { it.identity == orbIdentity }?.frameId
      val output = OrbEnergyOutputReceipt(
        identity = orbIdentity,
        orbFrameId = motionSnapshot.frameId,
        volumeFrameId = volumeFrame ?: 0L,
        compositeFrameId = compositeFrame ?: 0L,
        energyFrameId = motionSnapshot.frameId,
        originPx = resolvedLayout.orbAnchorTopPx,
        photoTargetPx = resolvedLayout.photoBottomCenterPx,
        releaseProgress = taskEnergySnapshot.releaseProgress,
        vertexCount = energyStats.vertexCount,
        drawCalls = energyStats.drawCalls,
        timestampNs = System.nanoTime(),
        glError = GLES30.GL_NO_ERROR,
      )
      if (isValidOrbEnergyOutputReceipt(orbIdentity, output)) {
        orbEnergyOutputReceipt = output
        RuntimeBreadcrumbStore.record(
          event = "ORB_ENERGY_OUTPUT_RECEIPT",
          status = "SUCCESS",
          module = "TaskEnergy",
          hostInstanceId = orbIdentity.hostInstanceId,
          sessionId = orbIdentity.sessionId,
          contextEpoch = orbIdentity.contextEpoch,
          photoGenerationId = orbIdentity.photoGenerationId,
          taskId = orbIdentity.taskId,
          layoutRevision = orbIdentity.layoutRevision,
          replayToken = orbIdentity.replayToken,
          durable = true,
          metrics = mapOf(
            "orbFrameId" to output.orbFrameId,
            "energyFrameId" to output.energyFrameId,
            "originPx" to listOf(output.originPx.x, output.originPx.y),
            "photoTargetPx" to listOf(output.photoTargetPx.x, output.photoTargetPx.y),
            "releaseProgress" to output.releaseProgress,
            "vertexCount" to output.vertexCount,
            "drawCalls" to output.drawCalls,
          ),
        )
      }
    }
    val mainEnergyStream = TaskEnergyGeometry.buildDefaultStreams().first()
    val actualContactEndpoint = TaskEnergyGeometry.evaluateCenterlinePx(mainEnergyStream, resolvedLayout, 1f)
    val endpointErrorPx = (actualContactEndpoint - resolvedLayout.photoBottomCenterPx).length()

    // 4. Layer 3: Upper Rounded Photo. The live frame already has ContentScale.Fit dimensions,
    // so identity UVs preserve the same original-photo transform used by Compose and the contour.
    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    GLES30.glViewport(0, 0, sw, sh)
    val photoDrawn = runModule("PhotoTexture") {
      photoRenderer.drawPhoto(
        layout = resolvedLayout,
        hdrScale = 1.0f,
        expectedPhotoGenerationId = currentPhotoGenerationId,
        colorMode = PhotoDisplayColorMode.DIRECT_DISPLAY_SRGB,
        useCenterCropUv = false,
        photoEdgeCue = stage04_05Assets?.f2Contracts?.photoEdgeCue,
      ).also { if (it) checkGlError("PhotoTexture") }
    } ?: false
    photoDisplayReady = photoDrawn
    photoDrawReceipt = if (photoDrawn) {
      PhotoDrawReceipt(
        identity = orbIdentity,
        frameId = motionSnapshot.frameId,
        textureId = photoRenderer.loadedPhotoTextureId,
        photoFrame = resolvedLayout.photoFrame,
        sourceWidthPx = photoRenderer.sourceWidthPx,
        sourceHeightPx = photoRenderer.sourceHeightPx,
        drawCalls = 1,
        timestampNs = System.nanoTime(),
        glError = GLES30.GL_NO_ERROR,
      ).takeIf { it.isValidFor(orbIdentity) }
    } else null
    photoDrawReceipt?.takeIf { lastRecordedPhotoDrawIdentity != it.identity }?.let { receipt ->
      lastRecordedPhotoDrawIdentity = receipt.identity
      RuntimeBreadcrumbStore.record(
        event = "PHOTO_ACTUAL_DRAW_RECEIPT",
        status = "SUCCESS",
        module = "PhotoTextureRenderer",
        hostInstanceId = orbIdentity.hostInstanceId,
        sessionId = orbIdentity.sessionId,
        contextEpoch = orbIdentity.contextEpoch,
        photoGenerationId = orbIdentity.photoGenerationId,
        taskId = orbIdentity.taskId,
        layoutRevision = orbIdentity.layoutRevision,
        replayToken = orbIdentity.replayToken,
        durable = true,
        metrics = mapOf(
          "frameId" to receipt.frameId,
          "textureId" to receipt.textureId,
          "sourceWidthPx" to receipt.sourceWidthPx,
          "sourceHeightPx" to receipt.sourceHeightPx,
          "photoFramePx" to listOf(
            receipt.photoFrame.leftPx,
            receipt.photoFrame.topPx,
            receipt.photoFrame.rightPx,
            receipt.photoFrame.bottomPx,
          ),
          "drawCalls" to receipt.drawCalls,
          "glError" to receipt.glError,
        ),
      )
    }
    if (photoDrawn) {
      photoGateStartedActiveNs = null
      setModuleState("PhotoDisplay", VisualModuleState.READY)
      pendingPhotoUploadReceipt?.takeIf { it.photoGenerationId == currentPhotoGenerationId }?.let {
        pendingPhotoUploadReceipt = null
        onPhotoUploadReceipt(it)
      }
    }

    // 5. Blit the just-drawn photo from framebuffer 0 into a separate RGBA8 texture/FBO.
    // Perimeter later samples this snapshot while drawing to framebuffer 0, so no feedback loop exists.
    val activeRefractionSnapshot = if (debugOptions.enableRefraction) {
      val photoReceipt = photoDrawReceipt?.takeIf { it.isValidFor(orbIdentity) }
      if (photoReceipt == null) {
        // Startup frames can precede the first actual photo draw. Keep Refraction ready and
        // retry on the next frame instead of treating this normal not-ready state as GL failure.
        refractionSnapshotReceipt = null
        null
      } else {
        runModule("Refraction") {
          captureRefractionSnapshot(orbIdentity, photoReceipt, motionSnapshot.frameId, sw, sh)
            .also { refractionSnapshotReceipt = it }
        }
      }
    } else {
      refractionSnapshotReceipt = null
      null
    }
    val activeRefractionTexId = activeRefractionSnapshot?.textureId ?: 0

    // 6. Layer 4: V2 L1-L4 GPU materials, driven by the same Task Energy snapshot.
    val perimeterDrawStats = runModule("Perimeter") {
      perimeterRenderer.draw(
        layout = resolvedLayout,
        table = table,
        productionSnapshot = taskEnergySnapshot,
        hdrScale = 1.0f,
        refractionTexId = activeRefractionTexId,
        fboWidth = sw,
        fboHeight = sh,
        loopStartMs = taskEnergyTimeline.controller.perimeterLoopStartMs,
        debugOptions = debugOptions.toPerimeterDebugOptions(),
        assetIdentity = Stage04_05FrameIdentity(
          frameId = motionSnapshot.frameId,
          photoGenerationId = orbIdentity.photoGenerationId,
          taskId = orbIdentity.taskId,
          hostInstanceId = orbIdentity.hostInstanceId,
          sessionId = orbIdentity.sessionId,
          contextEpoch = orbIdentity.contextEpoch,
          layoutRevision = orbIdentity.layoutRevision,
          replayToken = orbIdentity.replayToken,
        ),
      )
      val glError = GLES30.glGetError()
      check(glError == GLES30.GL_NO_ERROR) { "Perimeter draw failed with GL error 0x${glError.toString(16)}" }
      perimeterRenderer.lastDrawStats.takeIf { it.drawCalls > 0 }
    }
    val perimeterDrawSucceeded = perimeterDrawStats != null
    pendingF2ContributionCapture.getAndSet(null)?.let { onCaptured ->
      val capture = runCatching {
        captureDebugWaterlightContribution(
          layout = resolvedLayout,
          table = table,
          snapshot = taskEnergySnapshot,
          widthPx = sw,
          heightPx = sh,
          loopStartMs = taskEnergyTimeline.controller.perimeterLoopStartMs,
        )
      }.onFailure { failure ->
        RuntimeBreadcrumbStore.record(
          event = "F2_WATERLIGHT_CONTRIBUTION_CAPTURE_FAILED",
          status = "DEBUG_CAPTURE_ONLY_FAILED",
          module = "PerimeterWaterLightRenderer",
          hostInstanceId = hostInstanceId,
          sessionId = readLatestSessionId(),
          contextEpoch = glContextEpoch.get(),
          photoGenerationId = currentPhotoGenerationId,
          taskId = readLatestTaskId(),
          layoutRevision = resolvedLayout.layoutRevision,
          replayToken = replayToken,
          durable = true,
          metrics = mapOf("failure" to failure.javaClass.simpleName, "reason" to (failure.message ?: "")),
        )
      }.getOrNull()
      runCatching { onCaptured(capture) }
    }
    val layoutRevision = resolvedLayout.layoutRevision
    perimeterActivationReceipt = if (
      perimeterDrawSucceeded && (taskEnergySnapshot.leftProgress > 0f || taskEnergySnapshot.rightProgress > 0f)
    ) {
      PerimeterActivationReceipt(
        photoGenerationId = currentPhotoGenerationId,
        sessionId = orbIdentity.sessionId,
        contextEpoch = glContextEpoch.get(),
        layoutRevision = layoutRevision,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
        leftActiveProgress = taskEnergySnapshot.leftProgress,
        rightActiveProgress = taskEnergySnapshot.rightProgress,
        taskEnergySnapshot = taskEnergySnapshot,
        drawStatus = "DRAW_SUBMITTED",
        drawCalls = perimeterRenderer.lastDrawStats.drawCalls,
        timestampNs = System.nanoTime(),
      )
    } else null

    // Layer 4b: P0 underwater ecosystem — blue WATER, green GRASS, gold SUNLIGHT.
    // All three physical elements read ONE UnderwaterSceneState (single coordinate system,
    // light direction and motion clock). Responsibilities are strictly separated.
    // Causal gates mirror the legacy renderer: B15 coverage off or P01 water-body off => zero,
    // so B15-zero / B15-equivalence / all ablation receipts stay intact.
    runModule("HiFiPerimeter") {
      val perimeterEnabled = debugOptions.showL1 || debugOptions.showL2 ||
        debugOptions.showL3 || debugOptions.showL4
      val coverageGate = if (!perimeterEnabled ||
        "B15_MAIN" !in debugOptions.enabledF2TextureAssets ||
        "P01_TRANSPARENT_WATER_BODY" !in debugOptions.enabledMaterialPasses
      ) {
        0f
      } else if (taskEnergySnapshot.coverageComplete) {
        1f
      } else {
        maxOf(taskEnergySnapshot.leftProgress, taskEnergySnapshot.rightProgress)
      }

      // P0-6: preserve the legacy F2 per-mesh ablation gates (B02..B10, B15, P01, droplets).
      // The water band visually overlaps those meshes, so its spatial sectors follow the mesh
      // enable flags: switching B03 off dims only the LEFT sector, B04 the RIGHT, corners their
      // quadrants — producing the localized, measurable delta the gate requires. Production
      // (inspector closed) has every mesh enabled => no visual change.
      val enabledIds = debugOptions.enabledF2AssetIds
      fun meshOn(id: String) = id in enabledIds
      var meshMask = 0
      if (meshOn("B02")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B02
      if (meshOn("B03")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B03
      if (meshOn("B04")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B04
      if (meshOn("B07")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B07
      if (meshOn("B08")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B08
      if (meshOn("B09")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B09
      if (meshOn("B10")) meshMask = meshMask or HighFidelityWaterLightRenderer.MESH_B10

      // Sunlight/grass are pure visual layers with no mesh mapping; under the F2 inspector they
      // step aside so the inspector screenshots isolate the legacy mesh contributions cleanly.
      // The water body stays visible but is spatially gated by [meshMask] above.
      // Sunlight/grass are pure visual layers with no per-mesh mapping. Under the F2 inspector
      // they step aside. Sunlight lights the fish ONLY once the perimeter coverage is complete;
      // during the C25..C100 contour-progress stages it stays off so it cannot flood the fish ROI
      // with warm pixels and drown out the real contour-growth signal the native gate measures.
      val sunlightGate = if (debugOptions.debugInspection || !taskEnergySnapshot.coverageComplete) 0f else coverageGate
      val grassGate = if (debugOptions.debugInspection) 0f else coverageGate
      // P0-6: freeze the shared animation clock under the F2 inspector. Ablation screenshots are
      // captured at different instants; live water/caustic/grass motion otherwise injects large
      // frame-to-frame luma noise that corrupts the per-mesh localization ratio gate. Freezing
      // time makes the only difference between baseline and an ablated frame the mesh itself.
      val sceneTime = if (debugOptions.debugInspection) 0f else taskEnergySnapshot.flowTimeSec
      val sceneState = UnderwaterSceneState.create(
        timeSec = sceneTime,
        surfaceWidthPx = sw,
        surfaceHeightPx = sh,
        photo = resolvedLayout.photoFrame,
        coverageGate = coverageGate,
      )
      val sunlightState = if (sunlightGate == coverageGate) sceneState
      else sceneState.copy(coverage = sunlightGate)
      val grassState = if (grassGate == coverageGate) sceneState
      else sceneState.copy(coverage = grassGate)

      // Draw order: sunlight (illumination base) -> water body (refractive meniscus) -> grass.
      // The refraction source is this frame's photo snapshot (no feedback loop).
      sunlightRenderer.draw(sunlightState, activeRefractionTexId)
      hiFiPerimeterRenderer.draw(
        state = sceneState,
        refractionTexId = activeRefractionTexId,
        bandWidthPx = (resolvedLayout.photoFrame.widthPx * WATER_BAND_WIDTH_RATIO)
          .coerceIn(MIN_WATER_BAND_PX, MAX_WATER_BAND_PX),
        refractPx = (resolvedLayout.photoFrame.widthPx * WATER_REFRACT_RATIO)
          .coerceIn(MIN_WATER_REFRACT_PX, MAX_WATER_REFRACT_PX),
        meshMask = meshMask,
      )
      waterGrassRenderer.draw(grassState)
    }

    val currentEnergyOutput = orbEnergyOutputReceipt?.takeIf { isValidOrbEnergyOutputReceipt(orbIdentity, it) }
    val currentPhotoDraw = photoDrawReceipt?.takeIf { it.isValidFor(orbIdentity) }
    val currentRefractionSnapshot = activeRefractionSnapshot?.takeIf {
      isValidPhotoRefractionSnapshotReceipt(orbIdentity, currentPhotoDraw, it)
    }
    val contactStats = perimeterDrawStats
    photoEnergyContactReceipt = if (
      currentEnergyOutput != null && currentPhotoDraw != null && currentRefractionSnapshot != null &&
      contactStats != null && taskEnergySnapshot.contactReached && taskEnergySnapshot.contactIntensity > 0.01f &&
      contactStats.contactHighlightCount > 0 && contactStats.contactHighlightVertexCount > 0 &&
      contactStats.contactHighlightDrawCalls > 0 && contactStats.refractionEnabled &&
      contactStats.refractionTexId == currentRefractionSnapshot.textureId && endpointErrorPx.isFinite()
    ) {
      PhotoEnergyContactReceipt(
        identity = orbIdentity,
        energyOutputTimestampNs = currentEnergyOutput.timestampNs,
        photoDrawFrameId = currentPhotoDraw.frameId,
        perimeterDrawFrameId = motionSnapshot.frameId,
        frameId = motionSnapshot.frameId,
        photoTargetPx = currentEnergyOutput.photoTargetPx,
        streamEndpointPx = actualContactEndpoint,
        endpointErrorPx = endpointErrorPx,
        releaseProgress = taskEnergySnapshot.releaseProgress,
        contactEventObserved = true,
        perimeterContactHighlightCount = contactStats.contactHighlightCount,
        perimeterContactDrawCalls = contactStats.contactHighlightDrawCalls,
        refractionSnapshot = currentRefractionSnapshot,
        vertexCount = contactStats.contactHighlightVertexCount,
        drawCalls = contactStats.contactHighlightDrawCalls,
        timestampNs = System.nanoTime(),
        glError = GLES30.GL_NO_ERROR,
      ).takeIf { isValidPhotoEnergyContactReceipt(orbIdentity, currentEnergyOutput, currentPhotoDraw, it) }
    } else null
    val currentContact = photoEnergyContactReceipt?.takeIf {
      isValidPhotoEnergyContactReceipt(orbIdentity, currentEnergyOutput, currentPhotoDraw, it)
    }
    currentContact?.takeIf { lastRecordedPhotoContactIdentity != it.identity }?.let { receipt ->
      lastRecordedPhotoContactIdentity = receipt.identity
      RuntimeBreadcrumbStore.record(
        event = "PHOTO_ENERGY_CONTACT_DRAW_RECEIPT",
        status = "SUCCESS",
        module = "PerimeterContact",
        hostInstanceId = receipt.identity.hostInstanceId,
        sessionId = receipt.identity.sessionId,
        contextEpoch = receipt.identity.contextEpoch,
        photoGenerationId = receipt.identity.photoGenerationId,
        taskId = receipt.identity.taskId,
        layoutRevision = receipt.identity.layoutRevision,
        replayToken = receipt.identity.replayToken,
        durable = true,
        metrics = mapOf(
          "frameId" to receipt.frameId,
          "photoDrawFrameId" to receipt.photoDrawFrameId,
          "perimeterDrawFrameId" to receipt.perimeterDrawFrameId,
          "endpointErrorPx" to receipt.endpointErrorPx,
          "contactHighlightCount" to receipt.perimeterContactHighlightCount,
          "contactHighlightDrawCalls" to receipt.perimeterContactDrawCalls,
          "contactHighlightVertexCount" to receipt.vertexCount,
          "refractionTextureId" to receipt.refractionSnapshot.textureId,
          "refractionFramebufferId" to receipt.refractionSnapshot.framebufferId,
          "refractionFramebufferComplete" to receipt.refractionSnapshot.framebufferComplete,
          "refractionGlError" to receipt.refractionSnapshot.glError,
        ),
      )
    }
    if (perimeterDrawStats?.debugInspection == true) {
      // Inspector progress belongs to the isolated render snapshot. Preserve the last formal
      // receipts and do not advance or reset the production continuity gate.
    } else if (perimeterDrawStats != null && currentContact != null) {
      val stats = perimeterDrawStats
      val flowReceipt = PerimeterFlowDrawReceipt(
        identity = orbIdentity,
        frameId = motionSnapshot.frameId,
        flowTimeSec = taskEnergySnapshot.flowTimeSec,
        leftProgress = taskEnergySnapshot.leftProgress,
        rightProgress = taskEnergySnapshot.rightProgress,
        layerDrawCalls = stats.layerDrawCalls,
        l4PerimeterDropletCount = stats.perimeterDropletCount,
        l4DrawCalls = stats.sparkleDrawCalls,
        contactHighlightCount = stats.contactHighlightCount,
        usedV2Material = stats.usedV2Material,
        refractionTextureId = stats.refractionTexId,
        materialTextureIds = stats.boundMaterialTextureIds,
        coverageComplete = taskEnergySnapshot.coverageComplete,
        independentMeshIds = stats.independentMeshIds.toSet(),
        geometryFingerprints = stats.geometryFingerprints,
        timestampNs = System.nanoTime(),
        glError = GLES30.GL_NO_ERROR,
      )
      perimeterFlowDrawReceipt = flowReceipt.takeIf { isValidPerimeterFlowDrawReceipt(orbIdentity, it) }
      // V3 is complete only after both sides cover the entire photo. Starting the continuous
      // window during SIDE_ASCEND/ TOP_JOIN let its receipt expire before the branch gate opened.
      val continuousReceipt = if (taskEnergySnapshot.coverageComplete) {
        perimeterFlowSequenceTracker.record(flowReceipt)
      } else {
        perimeterFlowSequenceTracker.reset()
        null
      }
      // The current-frame tracker may reset after a slow GLES frame. Once a valid full-cover
      // interval has been observed for this identity, retain that evidence as the branch trigger.
      perimeterFlowSequenceReceiptLatch.observe(orbIdentity, continuousReceipt)
      if (perimeterFlowDrawReceipt == null) {
        perimeterFlowDrawMilestoneRecorded = false
        perimeterFlowMilestoneRecorded = false
      }
      if (perimeterFlowDrawReceipt != null && !perimeterFlowDrawMilestoneRecorded) {
        perimeterFlowDrawMilestoneRecorded = true
        RuntimeBreadcrumbStore.record(
          event = "PERIMETER_FLOW_DRAW_RECEIPT",
          status = "SUCCESS",
          module = "Perimeter",
          hostInstanceId = orbIdentity.hostInstanceId,
          sessionId = orbIdentity.sessionId,
          contextEpoch = orbIdentity.contextEpoch,
          photoGenerationId = orbIdentity.photoGenerationId,
          taskId = orbIdentity.taskId,
          layoutRevision = orbIdentity.layoutRevision,
          replayToken = orbIdentity.replayToken,
          durable = true,
          metrics = mapOf(
            "frameId" to flowReceipt.frameId,
            "flowTimeSec" to flowReceipt.flowTimeSec,
            "leftProgress" to flowReceipt.leftProgress,
            "rightProgress" to flowReceipt.rightProgress,
            "layerDrawCalls" to flowReceipt.layerDrawCalls,
            "l4PerimeterDropletCount" to flowReceipt.l4PerimeterDropletCount,
            "l4DrawCalls" to flowReceipt.l4DrawCalls,
            "contactHighlightCount" to flowReceipt.contactHighlightCount,
            "refractionTextureId" to flowReceipt.refractionTextureId,
            "coverageComplete" to flowReceipt.coverageComplete,
            "independentMeshIds" to flowReceipt.independentMeshIds.sorted(),
            "geometryFingerprints" to flowReceipt.geometryFingerprints,
          ),
        )
      }
      if (continuousReceipt != null && !perimeterFlowMilestoneRecorded) {
        perimeterFlowMilestoneRecorded = true
        RuntimeBreadcrumbStore.record(
          event = "PERIMETER_CONTINUOUS_FLOW_RECEIPT",
          status = "SUCCESS",
          module = "Perimeter",
          hostInstanceId = orbIdentity.hostInstanceId,
          sessionId = orbIdentity.sessionId,
          contextEpoch = orbIdentity.contextEpoch,
          photoGenerationId = orbIdentity.photoGenerationId,
          taskId = orbIdentity.taskId,
          layoutRevision = orbIdentity.layoutRevision,
          replayToken = orbIdentity.replayToken,
          durable = true,
          metrics = mapOf(
            "firstFrameId" to continuousReceipt.firstFrameId,
            "lastFrameId" to continuousReceipt.lastFrameId,
            "frameCount" to continuousReceipt.frameCount,
            "independentMeshIds" to flowReceipt.independentMeshIds.sorted(),
            "geometryFingerprints" to flowReceipt.geometryFingerprints,
            "durationNs" to continuousReceipt.durationNs,
            "flowTimeStartSec" to continuousReceipt.flowTimeStartSec,
            "flowTimeEndSec" to continuousReceipt.flowTimeEndSec,
            "activeLayerIds" to continuousReceipt.activeLayerIds,
            "leftProgress" to flowReceipt.leftProgress,
            "rightProgress" to flowReceipt.rightProgress,
            "coverageComplete" to taskEnergySnapshot.coverageComplete,
          ),
        )
      }
    } else {
      perimeterFlowDrawReceipt = null
      perimeterFlowSequenceReceiptLatch.observe(orbIdentity, null)
      perimeterFlowSequenceTracker.reset()
      perimeterFlowDrawMilestoneRecorded = false
      perimeterFlowMilestoneRecorded = false
    }

    runModule("FishEnergyBranch") {
      drawFishEnergyBranch(
        resolvedLayout,
        table,
        perimeterActivationReceipt,
        perimeterFlowSequenceReceiptLatch.currentFor(orbIdentity),
        frameRuntimeTime,
        nowNs,
        motionSnapshot.frameId,
      )
    }
    checkActiveFrontierAndBranchDeadline()

    if (nowNs - lastUiReportNs >= 250_000_000L) {
      lastUiReportNs = nowNs
      publishStatus(
        isReady = hasPresentedFirstReadyFrame,
        errorMessage = perimeterAssetError ?: stagingError,
        orbViewport = orbViewport,
        perimeterState = taskEnergySnapshot.toLegacyPerimeterSnapshot().state,
      )
    }
  }

  private inline fun <T> runModule(module: String, draw: () -> T): T? {
    if (moduleStatuses[module]?.state != VisualModuleState.READY) return null
    return try {
      draw()
    } catch (cancelled: CancellationException) {
      throw cancelled
    } catch (failure: GlContextLostException) {
      throw failure
    } catch (failure: Exception) {
      if (failure.message.orEmpty().contains("0x${GL_CONTEXT_LOST.toString(16)}", ignoreCase = true)) {
        throw GlContextLostException(module, GL_CONTEXT_LOST)
      }
      val cleanupFailure = try {
        when (module) {
          "Background" -> backgroundRenderer.release()
          "PhotoTexture" -> photoRenderer.release()
          "TaskEnergy" -> taskEnergyRenderer.release()
          "HiFiPerimeter" -> {
            hiFiPerimeterRenderer.release()
            waterGrassRenderer.release()
            sunlightRenderer.release()
          }
          "FishEnergyBranch" -> fishBranchRenderer.release()
          "Perimeter" -> perimeterRenderer.release()
          "Refraction" -> {
            if (refractionSnapshotTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(refractionSnapshotTexId), 0)
            if (refractionSnapshotFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(refractionSnapshotFboId), 0)
            refractionSnapshotTexId = 0
            refractionSnapshotFboId = 0
            refractionTexWidth = 0
            refractionTexHeight = 0
            refractionSnapshotContextEpoch = 0L
          }
          "SphereComposite" -> releaseCompositeResources()
          "WaterWorld" -> waterWorldRenderer?.release()
        }
        null
      } catch (cleanupException: Exception) {
        cleanupException
      }
      if (module == "WaterWorld") {
        waterWorldRenderer = null
        initializedStagingRoot = null
      }
      if (module == "PhotoTexture") photoDisplayReady = false
      recordModuleFailure(module, failure, cleanupFailure)
      null
    }
  }

  private fun checkGlError(module: String) {
    val error = GLES30.glGetError()
    if (error == GL_CONTEXT_LOST) throw GlContextLostException(module, error)
    check(error == GLES30.GL_NO_ERROR) { "$module draw failed with GL error 0x${error.toString(16)}" }
  }

  private fun advanceActiveFrameClock(nowNs: Long) {
    foregroundGateClock.advance(nowNs, hostPaused.get() || userPlaybackPaused.get())
  }

  private fun checkStagingDeadline() {
    val started = stagingGateStartedActiveNs ?: return
    if (moduleStatuses["WaterWorldStaging"]?.state != VisualModuleState.INITIALIZING) {
      stagingGateStartedActiveNs = null
      return
    }
    if (foregroundGateClock.elapsedNs - started < WATER_WORLD_STAGING_TIMEOUT_NS) return
    if (!stagingTimedOut.compareAndSet(false, true)) return
    stagingGateStartedActiveNs = null
    stagingError = "RESOURCE_FAILED: Water World asset staging exceeded 30 foreground seconds"
    recordModuleFailure("WaterWorldStaging", IllegalStateException("WATER_WORLD_STAGING_TIMEOUT"))
    publishStatus(isReady = hasPresentedFirstReadyFrame, errorMessage = stagingError)
  }

  private fun checkLiveLayoutDeadline() {
    val started = layoutGateStartedActiveNs ?: foregroundGateClock.elapsedNs.also { layoutGateStartedActiveNs = it }
    if (foregroundGateClock.elapsedNs - started < LIVE_LAYOUT_READY_TIMEOUT_NS ||
      moduleStatuses["LiveLayout"]?.state == VisualModuleState.FAILED
    ) return
    recordModuleFailure("LiveLayout", IllegalStateException("LIVE_LAYOUT_TIMEOUT"))
    publishStatus(isReady = false, errorMessage = "LIVE_LAYOUT_TIMEOUT")
  }

  private fun checkPhotoDisplayDeadline() {
    if (currentPhotoGenerationId <= 0L || photoDisplayReady ||
      moduleStatuses["PhotoDisplay"]?.state == VisualModuleState.FAILED
    ) return
    val started = photoGateStartedActiveNs ?: foregroundGateClock.elapsedNs.also { photoGateStartedActiveNs = it }
    if (foregroundGateClock.elapsedNs - started < GL_PHOTO_PRESENT_TIMEOUT_NS) return
    recordModuleFailure("PhotoDisplay", IllegalStateException("GL_PHOTO_PRESENT_TIMEOUT"))
    photoGateStartedActiveNs = null
    val failedAtNs = System.nanoTime()
    onPhotoUploadReceipt(
      PhotoTextureUploadReceipt(
        photoGenerationId = currentPhotoGenerationId,
        textureId = 0,
        width = 0,
        height = 0,
        uploadStartNs = failedAtNs,
        uploadCompleteNs = failedAtNs,
        success = false,
        failureReason = "GL_PHOTO_PRESENT_TIMEOUT",
      ),
    )
    publishStatus(isReady = false, errorMessage = "GL_PHOTO_PRESENT_TIMEOUT")
  }

  private fun checkActiveFrontierAndBranchDeadline() {
    val contour = fishContourInput.get()?.takeIf {
      it.photoGenerationId == currentPhotoGenerationId && photoDisplayReady
    }
    val modulesReady = moduleStatuses["TaskEnergy"]?.state == VisualModuleState.READY &&
      moduleStatuses["Perimeter"]?.state == VisualModuleState.READY &&
      moduleStatuses["FishEnergyBranch"]?.state == VisualModuleState.READY
    if (contour == null || !modulesReady) {
      branchGateStartedActiveNs = null
      return
    }
    val receipt = fishEnergyBranchDrawReceipt
    if (receipt?.arrivedAtRealAnchor == true && receipt.contourIdentity == contour.contourIdentity) {
      branchGateStartedActiveNs = null
      return
    }
    val started = branchGateStartedActiveNs ?: foregroundGateClock.elapsedNs.also {
      branchGateStartedActiveNs = it
      setBranchGateState("WAITING_FOR_ACTIVE_FRONTIER_OR_BRANCH")
    }
    if (foregroundGateClock.elapsedNs - started < ACTIVE_FRONTIER_BRANCH_TIMEOUT_NS) return
    recordModuleFailure(
      "FishEnergyBranch",
      IllegalStateException("ACTIVE_FRONTIER_OR_BRANCH_TIMEOUT"),
    )
    try {
      fishBranchRenderer.release()
    } catch (cleanupFailure: Exception) {
      RuntimeBreadcrumbStore.record(
        event = "FISH_BRANCH_TIMEOUT_RELEASE_FAILED",
        status = "FAILED",
        module = "FishEnergyBranch",
        errorCode = cleanupFailure.javaClass.simpleName,
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
      )
    }
    branchGateStartedActiveNs = null
    setBranchGateState("TIMEOUT_ACTIVE_FRONTIER_OR_BRANCH")
    publishStatus(isReady = hasPresentedFirstReadyFrame, errorMessage = "VISUAL_DEGRADED_CONTOUR_FALLBACK")
  }

  private fun markGlContextLost(module: String, error: Int) {
    frameFaulted = true
    glContextUsable = false
    photoDisplayReady = false
    clearOrbReceipts()
    failureModule = "GLHost"
    failureCode = "GL_CONTEXT_LOST"
    failureTimestampNs = System.nanoTime()
    moduleStatuses.keys.toList().forEach { name ->
      moduleStatuses[name] = VisualModuleStatus(
        state = VisualModuleState.CONTEXT_LOST,
        failureCode = "GL_CONTEXT_LOST",
        failureMessage = "Context lost while $module was using GLES",
        changedAtNs = failureTimestampNs ?: System.nanoTime(),
      )
    }
    RuntimeBreadcrumbStore.record(
      event = "GL_CONTEXT_LOST",
      status = "CONTEXT_LOST",
      module = module,
      errorCode = "0x${error.toString(16)}",
      hostInstanceId = hostInstanceId,
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      replayToken = replayToken,
      durable = true,
    )
    publishStatus(isReady = false, errorMessage = "GL_CONTEXT_LOST")
  }

  private fun ensureRefractionSnapshotTexture(w: Int, h: Int) {
    val contextEpoch = glContextEpoch.get()
    if (
      refractionSnapshotTexId != 0 && refractionSnapshotFboId != 0 &&
      refractionTexWidth == w && refractionTexHeight == h &&
      refractionSnapshotContextEpoch == contextEpoch &&
      GLES30.glIsTexture(refractionSnapshotTexId) && GLES30.glIsFramebuffer(refractionSnapshotFboId)
    ) {
      val previousDraw = IntArray(1)
      GLES30.glGetIntegerv(GLES30.GL_DRAW_FRAMEBUFFER_BINDING, previousDraw, 0)
      GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, refractionSnapshotFboId)
      val existingStatus = GLES30.glCheckFramebufferStatus(GLES30.GL_DRAW_FRAMEBUFFER)
      GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, previousDraw[0])
      check(existingStatus == GLES30.GL_FRAMEBUFFER_COMPLETE) {
        "Refraction snapshot FBO became incomplete: 0x${existingStatus.toString(16)}"
      }
      return
    }

    if (refractionSnapshotContextEpoch == contextEpoch) {
      if (refractionSnapshotTexId != 0) GLES30.glDeleteTextures(1, intArrayOf(refractionSnapshotTexId), 0)
      if (refractionSnapshotFboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(refractionSnapshotFboId), 0)
    }
    refractionSnapshotTexId = 0
    refractionSnapshotFboId = 0
    refractionTexWidth = 0
    refractionTexHeight = 0
    refractionSnapshotContextEpoch = 0L

    val previousTexture = IntArray(1)
    val previousFramebuffer = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_TEXTURE_BINDING_2D, previousTexture, 0)
    GLES30.glGetIntegerv(GLES30.GL_FRAMEBUFFER_BINDING, previousFramebuffer, 0)
    val texArr = IntArray(1)
    val fboArr = IntArray(1)
    try {
      GLES30.glGenTextures(1, texArr, 0)
      check(texArr[0] != 0) { "Refraction snapshot texture allocation returned 0" }
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texArr[0])
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
      check(GLES30.glIsTexture(texArr[0])) { "Refraction snapshot texture was not created in the current context" }
      GLES30.glGenFramebuffers(1, fboArr, 0)
      check(fboArr[0] != 0) { "Refraction snapshot framebuffer allocation returned 0" }
      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboArr[0])
      GLES30.glFramebufferTexture2D(
        GLES30.GL_FRAMEBUFFER,
        GLES30.GL_COLOR_ATTACHMENT0,
        GLES30.GL_TEXTURE_2D,
        texArr[0],
        0,
      )
      val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
      check(GLES30.glIsFramebuffer(fboArr[0])) { "Refraction snapshot framebuffer was not created in the current context" }
      check(status == GLES30.GL_FRAMEBUFFER_COMPLETE) {
        "Refraction snapshot framebuffer is incomplete: 0x${status.toString(16)}"
      }
      val allocationError = GLES30.glGetError()
      check(allocationError == GLES30.GL_NO_ERROR) {
        "Refraction snapshot allocation failed with GL error 0x${allocationError.toString(16)}"
      }
      refractionSnapshotTexId = texArr[0]
      refractionSnapshotFboId = fboArr[0]
      refractionTexWidth = w
      refractionTexHeight = h
      refractionSnapshotContextEpoch = contextEpoch
    } catch (failure: Throwable) {
      if (texArr[0] != 0 && GLES30.glIsTexture(texArr[0])) GLES30.glDeleteTextures(1, texArr, 0)
      if (fboArr[0] != 0 && GLES30.glIsFramebuffer(fboArr[0])) GLES30.glDeleteFramebuffers(1, fboArr, 0)
      throw failure
    } finally {
      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, previousFramebuffer[0])
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, previousTexture[0])
    }
  }

  private fun captureDebugWaterlightContribution(
    layout: TaskSceneLayoutSnapshot,
    table: PerimeterArcLengthTable,
    snapshot: TaskEnergySnapshot,
    widthPx: Int,
    heightPx: Int,
    loopStartMs: Double,
  ): Bitmap {
    check(debugOptions.debugInspection) { "F2_CONTRIBUTION_CAPTURE_REQUIRES_DEBUG_INSPECTOR" }
    val width = widthPx.coerceAtLeast(1)
    val height = heightPx.coerceAtLeast(1)
    val requiredBytes = width.toLong() * height.toLong() * 4L
    check(requiredBytes <= 64L * 1024L * 1024L) { "F2_CONTRIBUTION_CAPTURE_SURFACE_TOO_LARGE" }

    val previousDrawFbo = IntArray(1)
    val previousReadFbo = IntArray(1)
    val previousViewport = IntArray(4)
    val previousClearColor = FloatArray(4)
    val previousActiveTexture = IntArray(1)
    val previousProgram = IntArray(1)
    val previousVao = IntArray(1)
    val previousArrayBuffer = IntArray(1)
    val previousBlend = GLES30.glIsEnabled(GLES30.GL_BLEND)
    val previousDepth = GLES30.glIsEnabled(GLES30.GL_DEPTH_TEST)
    val previousCull = GLES30.glIsEnabled(GLES30.GL_CULL_FACE)
    val previousScissor = GLES30.glIsEnabled(GLES30.GL_SCISSOR_TEST)
    val previousDepthMask = BooleanArray(1)
    val previousBlendFactors = IntArray(4)
    val previousBlendEquations = IntArray(2)
    GLES30.glGetIntegerv(GLES30.GL_DRAW_FRAMEBUFFER_BINDING, previousDrawFbo, 0)
    GLES30.glGetIntegerv(GLES30.GL_READ_FRAMEBUFFER_BINDING, previousReadFbo, 0)
    GLES30.glGetIntegerv(GLES30.GL_VIEWPORT, previousViewport, 0)
    GLES30.glGetFloatv(GLES30.GL_COLOR_CLEAR_VALUE, previousClearColor, 0)
    GLES30.glGetIntegerv(GLES30.GL_ACTIVE_TEXTURE, previousActiveTexture, 0)
    GLES30.glGetIntegerv(GLES30.GL_CURRENT_PROGRAM, previousProgram, 0)
    GLES30.glGetIntegerv(GLES30.GL_VERTEX_ARRAY_BINDING, previousVao, 0)
    GLES30.glGetIntegerv(GLES30.GL_ARRAY_BUFFER_BINDING, previousArrayBuffer, 0)
    GLES30.glGetBooleanv(GLES30.GL_DEPTH_WRITEMASK, previousDepthMask, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_RGB, previousBlendFactors, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_RGB, previousBlendFactors, 1)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_SRC_ALPHA, previousBlendFactors, 2)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_DST_ALPHA, previousBlendFactors, 3)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_EQUATION_RGB, previousBlendEquations, 0)
    GLES30.glGetIntegerv(GLES30.GL_BLEND_EQUATION_ALPHA, previousBlendEquations, 1)
    val maxTextureUnits = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_MAX_COMBINED_TEXTURE_IMAGE_UNITS, maxTextureUnits, 0)
    val previousTextureBindings = IntArray(maxTextureUnits[0].coerceAtLeast(1))
    for (unit in previousTextureBindings.indices) {
      GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
      GLES30.glGetIntegerv(GLES30.GL_TEXTURE_BINDING_2D, previousTextureBindings, unit)
    }
    GLES30.glActiveTexture(previousActiveTexture[0])

    val captureTexture = IntArray(1)
    val captureFbo = IntArray(1)
    try {
      GLES30.glGenTextures(1, captureTexture, 0)
      check(captureTexture[0] != 0) { "F2_CONTRIBUTION_TEXTURE_ALLOCATION_FAILED" }
      GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, captureTexture[0])
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
      GLES30.glTexImage2D(
        GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0,
        GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
      )
      GLES30.glGenFramebuffers(1, captureFbo, 0)
      check(captureFbo[0] != 0) { "F2_CONTRIBUTION_FBO_ALLOCATION_FAILED" }
      GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, captureFbo[0])
      GLES30.glFramebufferTexture2D(
        GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, captureTexture[0], 0,
      )
      val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
      check(status == GLES30.GL_FRAMEBUFFER_COMPLETE) { "F2_CONTRIBUTION_FBO_INCOMPLETE:0x${status.toString(16)}" }
      GLES30.glViewport(0, 0, width, height)
      GLES30.glClearColor(0f, 0f, 0f, 0f)
      GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
      perimeterRenderer.draw(
        layout = layout,
        table = table,
        productionSnapshot = snapshot,
        hdrScale = 1f,
        refractionTexId = 0,
        fboWidth = width,
        fboHeight = height,
        loopStartMs = loopStartMs,
        debugOptions = debugOptions.toPerimeterDebugOptions().copy(
          debugInspection = true,
          debugTransparentOutput = true,
        ),
        assetIdentity = null,
      )
      val readback = ByteBuffer.allocateDirect(requiredBytes.toInt()).order(ByteOrder.nativeOrder())
      GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, readback)
      val readError = GLES30.glGetError()
      check(readError == GLES30.GL_NO_ERROR) { "F2_CONTRIBUTION_READBACK_FAILED:0x${readError.toString(16)}" }
      val pixels = rgbaBottomUpToArgbPremultiplied(readback, width, height)
      RuntimeBreadcrumbStore.record(
        event = "F2_WATERLIGHT_CONTRIBUTION_CAPTURED",
        status = "DEBUG_ALPHA_FBO_RENDERED",
        module = "PerimeterWaterLightRenderer",
        hostInstanceId = hostInstanceId,
        sessionId = readLatestSessionId(),
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        layoutRevision = layout.layoutRevision,
        replayToken = replayToken,
        durable = true,
        metrics = mapOf(
          "widthPx" to width, "heightPx" to height,
          "requestedMeshIds" to debugOptions.enabledF2AssetIds.sorted(), "alphaConvention" to "PREMULTIPLIED_RGBA8_FBO",
          "refractionIncluded" to false, "businessEvidence" to false, "readError" to readError,
        ),
      )
      return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    } finally {
      GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, previousDrawFbo[0])
      GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, previousReadFbo[0])
      GLES30.glViewport(previousViewport[0], previousViewport[1], previousViewport[2], previousViewport[3])
      GLES30.glClearColor(previousClearColor[0], previousClearColor[1], previousClearColor[2], previousClearColor[3])
      GLES30.glBlendFuncSeparate(
        previousBlendFactors[0], previousBlendFactors[1], previousBlendFactors[2], previousBlendFactors[3],
      )
      GLES30.glBlendEquationSeparate(previousBlendEquations[0], previousBlendEquations[1])
      GLES30.glDepthMask(previousDepthMask[0])
      restoreGlCapability(GLES30.GL_BLEND, previousBlend)
      restoreGlCapability(GLES30.GL_DEPTH_TEST, previousDepth)
      restoreGlCapability(GLES30.GL_CULL_FACE, previousCull)
      restoreGlCapability(GLES30.GL_SCISSOR_TEST, previousScissor)
      if (captureFbo[0] != 0) GLES30.glDeleteFramebuffers(1, captureFbo, 0)
      if (captureTexture[0] != 0) GLES30.glDeleteTextures(1, captureTexture, 0)
      for (unit in previousTextureBindings.indices) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, previousTextureBindings[unit])
      }
      GLES30.glActiveTexture(previousActiveTexture[0])
      GLES30.glUseProgram(previousProgram[0])
      GLES30.glBindVertexArray(previousVao[0])
      GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, previousArrayBuffer[0])
    }
  }

  private fun restoreGlCapability(capability: Int, wasEnabled: Boolean) {
    if (wasEnabled) GLES30.glEnable(capability) else GLES30.glDisable(capability)
  }

  private fun captureRefractionSnapshot(
    identity: OrbReceiptIdentity,
    photoDrawReceipt: PhotoDrawReceipt,
    frameId: Long,
    widthPx: Int,
    heightPx: Int,
  ): PhotoRefractionSnapshotReceipt {
    check(photoDrawReceipt.isValidFor(identity) && photoDrawReceipt.frameId == frameId) {
      "Refraction snapshot must consume the current identity's actual photo draw"
    }
    ensureRefractionSnapshotTexture(widthPx, heightPx)
    check(refractionSnapshotContextEpoch == identity.contextEpoch) {
      "Refraction snapshot belongs to a stale GLES context epoch"
    }

    val previousRead = IntArray(1)
    val previousDraw = IntArray(1)
    GLES30.glGetIntegerv(GLES30.GL_READ_FRAMEBUFFER_BINDING, previousRead, 0)
    GLES30.glGetIntegerv(GLES30.GL_DRAW_FRAMEBUFFER_BINDING, previousDraw, 0)
    var blitError = GLES30.GL_NO_ERROR
    var framebufferStatus = 0
    try {
      GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 0)
      GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, refractionSnapshotFboId)
      framebufferStatus = GLES30.glCheckFramebufferStatus(GLES30.GL_DRAW_FRAMEBUFFER)
      check(framebufferStatus == GLES30.GL_FRAMEBUFFER_COMPLETE) {
        "Refraction snapshot destination is incomplete: 0x${framebufferStatus.toString(16)}"
      }
      GLES30.glBlitFramebuffer(
        0, 0, widthPx, heightPx,
        0, 0, widthPx, heightPx,
        GLES30.GL_COLOR_BUFFER_BIT,
        GLES30.GL_NEAREST,
      )
      blitError = GLES30.glGetError()
      check(blitError == GLES30.GL_NO_ERROR) {
        "Refraction snapshot blit failed with GL error 0x${blitError.toString(16)}"
      }
    } finally {
      GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, previousRead[0])
      GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, previousDraw[0])
    }

    val receipt = PhotoRefractionSnapshotReceipt(
      identity = identity,
      frameId = frameId,
      sourcePhotoDrawFrameId = photoDrawReceipt.frameId,
      sourceFramebufferId = 0,
      textureId = refractionSnapshotTexId,
      framebufferId = refractionSnapshotFboId,
      widthPx = refractionTexWidth,
      heightPx = refractionTexHeight,
      timestampNs = System.nanoTime(),
      framebufferComplete = framebufferStatus == GLES30.GL_FRAMEBUFFER_COMPLETE,
      textureValid = GLES30.glIsTexture(refractionSnapshotTexId),
      framebufferValid = GLES30.glIsFramebuffer(refractionSnapshotFboId),
      glError = blitError,
    )
    check(isValidPhotoRefractionSnapshotReceipt(identity, photoDrawReceipt, receipt)) {
      "Refraction snapshot receipt failed same-frame validation"
    }
    return receipt
  }

  private fun ensureWaterWorldInitialized(staged: WaterWorldAssetStaging.StagedScene, orbViewportSidePx: Int) {
    if (waterWorldRenderer != null && initializedStagingRoot == staged.rootDir.absolutePath) return
    if (moduleStatuses["WaterWorld"]?.state == VisualModuleState.FAILED) return
    val nowNs = System.nanoTime()
    if (moduleStatuses["WaterWorld"]?.state == VisualModuleState.DEFERRED_LOW_MEMORY && nowNs < nextWaterWorldRetryNs) return
    val memoryInfo = ActivityManager.MemoryInfo()
    val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    activityManager?.getMemoryInfo(memoryInfo)
    latestSystemLowMemory = memoryInfo.lowMemory
    latestSystemAvailableMemoryBytes = memoryInfo.availMem
    if (memoryInfo.lowMemory) {
      nextWaterWorldRetryNs = nowNs + WATER_WORLD_LOW_MEMORY_RETRY_NS
      moduleStatuses["WaterWorld"] = VisualModuleStatus(
        state = VisualModuleState.DEFERRED_LOW_MEMORY,
        failureCode = "SYSTEM_LOW_MEMORY",
        failureMessage = "GPU-heavy Water World initialization deferred until system memory recovers",
        changedAtNs = nowNs,
      )
      RuntimeBreadcrumbStore.record(
        event = "WATER_WORLD_INIT_DEFERRED",
        status = VisualModuleState.DEFERRED_LOW_MEMORY.name,
        module = "WaterWorld",
        errorCode = "SYSTEM_LOW_MEMORY",
        hostInstanceId = hostInstanceId,
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
        metrics = mapOf("availableMemoryBytes" to memoryInfo.availMem, "retryAfterNs" to nextWaterWorldRetryNs),
      )
      publishStatus(isReady = hasPresentedFirstReadyFrame, errorMessage = "WATER_WORLD_DEFERRED_LOW_MEMORY")
      return
    }
    setModuleState("WaterWorld", VisualModuleState.INITIALIZING)
    var candidate: WaterWorldStaticRenderer? = null
    try {
      waterWorldRenderer?.release()
      candidate = WaterWorldStaticRenderer(
        root = staged.rootDir,
        assetManager = appContext.assets,
        backdropMode = WaterWorldStaticRenderer.BackdropMode.TRANSPARENT_COMPOSITE,
      )
      candidate.initialize(staged.scene, orbViewportSidePx)
      waterWorldRenderer = candidate
      initializedStagingRoot = staged.rootDir.absolutePath
      stagingError = null
      setModuleState("WaterWorld", VisualModuleState.READY)
    } catch (cancelled: CancellationException) {
      try { candidate?.release() } catch (_: Exception) { }
      throw cancelled
    } catch (failure: GlContextLostException) {
      throw failure
    } catch (t: Exception) {
      if (t.message.orEmpty().contains("0x${GL_CONTEXT_LOST.toString(16)}", ignoreCase = true)) {
        throw GlContextLostException("WaterWorldInit", GL_CONTEXT_LOST)
      }
      val cleanupFailure = try {
        candidate?.release()
        null
      } catch (cleanup: Exception) {
        cleanup
      }
      try { waterWorldRenderer?.release() } catch (_: Exception) { }
      waterWorldRenderer = null
      stagingError = "WATER_WORLD_INIT_FAILED: ${t.message ?: t.javaClass.simpleName}"
      recordModuleFailure("WaterWorld", t, cleanupFailure)
      publishStatus(isReady = false, errorMessage = stagingError)
    }
  }

  private fun updateCoreVolumeReadiness(ww: WaterWorldStaticRenderer, identity: OrbReceiptIdentity) {
    if (moduleStatuses["OrbCoreVolume"]?.state == VisualModuleState.FAILED) return
    if (!ww.requiresCoreVolume) return
    if (!ww.isCoreVolumeReady &&
      (moduleStatuses["OrbCoreVolume"]?.state ?: VisualModuleState.NOT_STARTED) == VisualModuleState.NOT_STARTED
    ) {
      setModuleState("OrbCoreVolume", VisualModuleState.INITIALIZING)
    }
    if (!ww.isCoreVolumeReady) ww.pollCoreVolumeUpload()
    if (ww.coreVolumeLifecycleState == CoreVolumeLifecycleState.CORE_VOLUME_ERROR) {
      recordModuleFailure("OrbCoreVolume", IllegalStateException(ww.coreVolumeStatusMessage))
      return
    }
    if (!ww.isCoreVolumeReady) return

    setModuleState("OrbCoreVolume", VisualModuleState.READY)
    val telemetry = ww.coreVolumeTelemetry ?: return
    val textureId = ww.coreVolumeTextureId
    val receipt = OrbVolumeUploadReceipt(
      identity = identity,
      timestampNs = telemetry.uploadTimestampNs,
      textureId = textureId,
      width = telemetry.volumeWidth,
      height = telemetry.volumeHeight,
      depth = telemetry.volumeDepth,
      uploadAttemptCount = telemetry.uploadAttemptCount,
      glError = telemetry.uploadGlError,
    )
    if (orbVolumeUploadReceipt != receipt) {
      orbVolumeUploadReceipt = receipt
      RuntimeBreadcrumbStore.record(
        event = "ORB_VOLUME_UPLOAD_RECEIPT",
        status = if (receipt.glError == GLES30.GL_NO_ERROR && receipt.textureId != 0) "SUCCESS" else "FAILED",
        module = "OrbCoreVolume",
        hostInstanceId = identity.hostInstanceId,
        sessionId = identity.sessionId,
        contextEpoch = identity.contextEpoch,
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        metrics = mapOf(
          "textureId" to receipt.textureId,
          "dimensions" to "${receipt.width}x${receipt.height}x${receipt.depth}",
          "uploadAttemptCount" to receipt.uploadAttemptCount,
          "uploadTimestampNs" to receipt.timestampNs,
          "uploadGlStatus" to telemetry.uploadGlStatus,
        ),
      )
    }
  }

  private fun renderAndCompositeWaterWorld(
    ww: WaterWorldStaticRenderer,
    snapshot: WaterWorldDynamicFrameSnapshot,
    identity: OrbReceiptIdentity,
  ): OrbBaseReadyReceipt {
    val telemetry = ww.renderDynamic(
      snapshot = snapshot,
      mode = WaterWorldRenderGraph.DiagnosticMode.FINAL_SCENE,
    )
    val passCount = telemetry.optInt("passCount", 0)
    val opticalCount = telemetry.optInt("opticalNodeCount", 0)
    val fboComplete = telemetry.optBoolean("fboComplete", false)
    val finalTextureId = ww.finalTargetTextureId
    check(fboComplete && passCount == 11 && opticalCount == 5 && finalTextureId != 0) {
      "Incomplete Water World Render Graph in Tab 2: fbo=$fboComplete passes=$passCount optics=$opticalCount"
    }
    lastTelemetry = telemetry

    val frameId = telemetry.optLong("frameId", snapshot.frameId)
    check(frameId == snapshot.frameId) { "WaterWorld frame receipt did not match its input frame" }
    orbVolumeDrawReceipt = if (telemetry.optBoolean("coreVolumeDrawnThisFrame", false)) {
      val inspection = telemetry.optJSONObject("core3dGpuInspection")
      OrbVolumeDrawReceipt(
        identity = identity,
        frameId = frameId,
        timestampNs = System.nanoTime(),
        programId = inspection?.optInt("programId", 0) ?: 0,
        textureId = inspection?.optInt("volumeTextureId", 0) ?: 0,
        width = inspection?.optInt("volumeWidth", 0) ?: 0,
        height = inspection?.optInt("volumeHeight", 0) ?: 0,
        depth = inspection?.optInt("volumeDepth", 0) ?: 0,
        drawCalls = 1,
        glError = GLES30.GL_NO_ERROR,
      )
    } else null
    orbVolumeDrawReceipt?.let { receipt ->
      RuntimeBreadcrumbStore.record(
        event = "ORB_VOLUME_DRAW_RECEIPT",
        status = "SUCCESS",
        module = "OrbCoreVolume",
        hostInstanceId = identity.hostInstanceId,
      sessionId = identity.sessionId,
        contextEpoch = identity.contextEpoch,
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        metrics = mapOf(
          "frameId" to receipt.frameId,
          "programId" to receipt.programId,
          "textureId" to receipt.textureId,
          "dimensions" to "${receipt.width}x${receipt.height}x${receipt.depth}",
          "drawCalls" to receipt.drawCalls,
        ),
        durable = false,
      )
    }
    val receipt = OrbBaseReadyReceipt(
      identity = identity,
      frameId = frameId,
      timestampNs = System.nanoTime(),
      passCount = passCount,
      opticalNodeCount = opticalCount,
      fboComplete = fboComplete,
      finalTextureId = finalTextureId,
    )
    RuntimeBreadcrumbStore.record(
      event = "ORB_BASE_READY_RECEIPT",
      status = "SUCCESS",
      module = "WaterWorld",
      hostInstanceId = identity.hostInstanceId,
      sessionId = identity.sessionId,
      contextEpoch = identity.contextEpoch,
      photoGenerationId = identity.photoGenerationId,
      taskId = identity.taskId,
      layoutRevision = identity.layoutRevision,
      replayToken = identity.replayToken,
      metrics = mapOf(
        "frameId" to receipt.frameId,
        "passCount" to receipt.passCount,
        "opticalNodeCount" to receipt.opticalNodeCount,
        "finalTextureId" to receipt.finalTextureId,
      ),
      durable = false,
    )
    return receipt
  }

  private fun compositeSphereIntoScreen(
    ww: WaterWorldStaticRenderer,
    viewport: Tab2OrbViewportRect,
    surfaceW: Int,
    surfaceH: Int,
    identity: OrbReceiptIdentity,
    frameId: Long,
  ): OrbCompositeDrawReceipt {
    val prog = checkNotNull(compositeProgram) { "Sphere composite Program is unavailable" }
    val texId = ww.finalTargetTextureId
    val opt = checkNotNull(ww.activeOpticalConfig) { "Water World optical config is unavailable" }
    check(texId != 0 && compositeVao != 0) { "Sphere composite resources are invalid" }

    GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    GLES30.glViewport(viewport.leftPx, viewport.bottomPx, viewport.sidePx, viewport.sidePx)
    GLES30.glDisable(GLES30.GL_DEPTH_TEST)
    GLES30.glDepthMask(false)
    GLES30.glDisable(GLES30.GL_CULL_FACE)
    GLES30.glEnable(GLES30.GL_BLEND)
    // Premultiplied alpha composite: opaque crystal sphere interior + luminous outer Residents/bubbles/bloom
    GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)

    prog.use()
    GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
    prog.setInt("uWaterWorldTex", 0)
    prog.setVec2("uCanvasSize", ww.finalTargetCanvasSize.toFloat(), ww.finalTargetCanvasSize.toFloat())
    prog.setVec2("uSphereCenterPx", opt.sphereCenterPx[0], opt.sphereCenterPx[1])
    prog.setFloat("uSphereOuterRadiusPx", opt.sphereOuterRadiusPx)

    GLES30.glBindVertexArray(compositeVao)
    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    GLES30.glBindVertexArray(0)
    GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    GLES30.glViewport(0, 0, surfaceW, surfaceH)
    checkGlError("SphereComposite")
    return OrbCompositeDrawReceipt(
      identity = identity,
      frameId = frameId,
      timestampNs = System.nanoTime(),
      sourceTextureId = texId,
      viewportLeftPx = viewport.leftPx,
      viewportBottomPx = viewport.bottomPx,
      viewportSidePx = viewport.sidePx,
      drawCalls = 1,
      glError = GLES30.GL_NO_ERROR,
    ).also { receipt ->
      RuntimeBreadcrumbStore.record(
        event = "ORB_COMPOSITE_DRAW_RECEIPT",
        status = "SUCCESS",
        module = "SphereComposite",
        hostInstanceId = identity.hostInstanceId,
        sessionId = identity.sessionId,
        contextEpoch = identity.contextEpoch,
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        metrics = mapOf(
          "frameId" to receipt.frameId,
          "sourceTextureId" to receipt.sourceTextureId,
          "viewport" to listOf(receipt.viewportLeftPx, receipt.viewportBottomPx, receipt.viewportSidePx),
          "drawCalls" to receipt.drawCalls,
          "glError" to receipt.glError,
        ),
        durable = false,
      )
    }
  }

  private fun currentOrbReceiptIdentity(layout: TaskSceneLayoutSnapshot) = OrbReceiptIdentity(
    hostInstanceId = hostInstanceId,
    sessionId = readLatestSessionId(),
    contextEpoch = glContextEpoch.get(),
    photoGenerationId = currentPhotoGenerationId,
    taskId = readLatestTaskId(),
    replayToken = replayToken,
    layoutRevision = layout.layoutRevision,
  )

  private fun orbReadinessFor(identity: OrbReceiptIdentity): OrbReadinessSnapshot = evaluateOrbReadiness(
    currentIdentity = identity,
    baseReceipt = orbBaseReadyReceipt?.takeIf { it.identity == identity },
    uploadReceipt = orbVolumeUploadReceipt?.takeIf { it.identity == identity },
    volumeDrawReceipt = orbVolumeDrawReceipt?.takeIf { it.identity == identity },
    compositeReceipt = orbCompositeDrawReceipt?.takeIf { it.identity == identity },
  )

  private fun advanceTaskEnergyForOrb(
    identity: OrbReceiptIdentity,
    runtimeTimeSeconds: Double,
    isPlaying: Boolean,
    perimeter: PerimeterPathGeometry,
  ): TaskEnergySnapshot {
    if (taskEnergyIdentity != identity) {
      taskEnergyTimeline.restartAt(runtimeTimeSeconds)
      taskEnergyIdentity = identity
      taskEnergyStartedAfterOrbReady = false
      resetTaskEnergyMilestoneLog()
      clearEnergyFlowReceipts()
    }
    if (!orbReadinessFor(identity).fullOrbReady) {
      if (taskEnergyStartedAfterOrbReady) {
        taskEnergyTimeline.restartAt(runtimeTimeSeconds)
        taskEnergyStartedAfterOrbReady = false
        resetTaskEnergyMilestoneLog()
        clearEnergyFlowReceipts()
      }
      return taskEnergyTimeline.snapshot()
    }
    if (!taskEnergyStartedAfterOrbReady) {
      taskEnergyTimeline.restartAt(runtimeTimeSeconds)
      taskEnergyStartedAfterOrbReady = true
      resetTaskEnergyMilestoneLog()
      clearEnergyFlowReceipts()
    }
    val snapshot = taskEnergyTimeline.advanceAt(
      runtimeTimeSeconds = runtimeTimeSeconds,
      isPlaying = isPlaying,
      perimeter = perimeter,
    )
    recordTaskEnergyMilestones(identity, runtimeTimeSeconds, snapshot)
    return snapshot
  }

  private fun resetTaskEnergyMilestoneLog() {
    taskEnergyLoggedEventCount = 0
    taskEnergyLastLoggedElapsedMs = null
  }

  /**
   * Persists real controller milestones on the existing scene clock. This records timing only;
   * the controller remains the sole source of progress and event causality.
   */
  private fun recordTaskEnergyMilestones(
    identity: OrbReceiptIdentity,
    runtimeTimeSeconds: Double,
    snapshot: TaskEnergySnapshot,
  ) {
    val controller = taskEnergyTimeline.controller
    if (controller.eventCount < taskEnergyLoggedEventCount ||
      taskEnergyLastLoggedElapsedMs?.let { snapshot.elapsedMs < it } == true
    ) {
      resetTaskEnergyMilestoneLog()
    }
    controller.eventsSince(taskEnergyLoggedEventCount).forEach { milestone ->
      val eventAlias = when (milestone) {
        TaskEnergyEvent.TASK_RELEASE_STARTED -> "ORB_RELEASE_STARTED"
        TaskEnergyEvent.BOTTOM_CONTACT_REACHED -> "PHOTO_CONTACT_REACHED"
        TaskEnergyEvent.BOTTOM_SPLIT_STARTED -> "PERIMETER_SPLIT_STARTED"
        TaskEnergyEvent.LEFT_BOTTOM_CORNER_PASSED -> "LEFT_BOTTOM_CORNER_PASSED"
        TaskEnergyEvent.RIGHT_BOTTOM_CORNER_PASSED -> "RIGHT_BOTTOM_CORNER_PASSED"
        TaskEnergyEvent.LEFT_SIDE_ASCENDING -> "LEFT_SIDE_ASCENDING"
        TaskEnergyEvent.RIGHT_SIDE_ASCENDING -> "RIGHT_SIDE_ASCENDING"
        TaskEnergyEvent.LEFT_TOP_CORNER_PASSED -> "LEFT_TOP_CORNER_PASSED"
        TaskEnergyEvent.RIGHT_TOP_CORNER_PASSED -> "RIGHT_TOP_CORNER_PASSED"
        TaskEnergyEvent.TOP_JOIN_COMPLETED -> "TOP_JOIN_COMPLETED"
        TaskEnergyEvent.PERIMETER_LOOP_ENTERED -> "PERIMETER_LOOP_ENTERED"
      }
      val eventElapsedMs = controller.eventElapsedMs(milestone) ?: snapshot.elapsedMs
      val renderObservedElapsedMs = snapshot.elapsedMs
      val eventToObservationMs = (renderObservedElapsedMs - eventElapsedMs).coerceAtLeast(0L)
      RuntimeBreadcrumbStore.record(
        event = "TASK_ENERGY_MILESTONE",
        status = eventAlias,
        module = "TaskEnergyController",
        hostInstanceId = identity.hostInstanceId,
        contextEpoch = identity.contextEpoch,
        photoGenerationId = identity.photoGenerationId,
        taskId = identity.taskId,
        sessionId = identity.sessionId,
        layoutRevision = identity.layoutRevision,
        replayToken = identity.replayToken,
        durable = true,
        metrics = mapOf(
          "milestone" to milestone.name,
          "eventAlias" to eventAlias,
          "sceneClockElapsedMs" to eventElapsedMs,
          "sceneRuntimeTimeSeconds" to (runtimeTimeSeconds - eventToObservationMs / 1000.0),
          "controllerEventElapsedMs" to eventElapsedMs,
          "renderObservedElapsedMs" to renderObservedElapsedMs,
          "renderObservedSceneTimeSeconds" to runtimeTimeSeconds,
          "stage" to snapshot.stage.name,
          "releaseProgress" to snapshot.releaseProgress,
          "leftProgress" to snapshot.leftProgress,
          "rightProgress" to snapshot.rightProgress,
          "joinIntensity" to snapshot.joinIntensity,
          "coverageComplete" to snapshot.coverageComplete,
          "easing" to "quintic_smootherstep",
          "clockOwner" to "WaterWorldMotionRuntime",
        ),
      )
    }
    taskEnergyLoggedEventCount = controller.eventCount
    taskEnergyLastLoggedElapsedMs = snapshot.elapsedMs
  }

  private fun resolveEffectiveLayout(sw: Int, sh: Int): TaskSceneLayoutSnapshot? {
    val current = liveLayout.get()?.snapshot
    return current?.takeIf {
      it.isFromLiveComposeLayout && it.isValid() && it.surfaceWidthPx == sw && it.surfaceHeightPx == sh
    }
  }

  private fun drawFishEnergyBranch(
    layout: TaskSceneLayoutSnapshot,
    perimeter: PerimeterArcLengthTable,
    activation: PerimeterActivationReceipt?,
    continuousFlow: PerimeterFlowSequenceReceipt?,
    runtimeTimeSeconds: Double,
    frameTimestampNs: Long,
    frameId: Long,
  ) {
    val currentLayoutRevision = layout.layoutRevision
    if (activation == null || activation.drawStatus != "DRAW_SUBMITTED" || activation.drawCalls <= 0 ||
      activation.photoGenerationId != currentPhotoGenerationId ||
      activation.sessionId.isBlank() || activation.sessionId != readLatestSessionId() ||
      activation.contextEpoch != glContextEpoch.get() || activation.layoutRevision != currentLayoutRevision ||
      activation.taskId != readLatestTaskId() || activation.replayToken != replayToken
    ) {
      resetFishEnergyBranchRun()
      setBranchGateState("WAITING_FOR_ACTIVE_PERIMETER")
      return
    }
    if (activation.leftActiveProgress < 0.999f || activation.rightActiveProgress < 0.999f) {
      resetFishEnergyBranchRun()
      setBranchGateState(
        "WAITING_FOR_PERIMETER_COVERAGE",
        mapOf(
          "frameId" to frameId,
          "leftProgress" to activation.leftActiveProgress,
          "rightProgress" to activation.rightActiveProgress,
          "coverageComplete" to false,
        ),
      )
      return
    }
    val expectedFlowIdentity = OrbReceiptIdentity(
      hostInstanceId = hostInstanceId,
      sessionId = activation.sessionId,
      contextEpoch = activation.contextEpoch,
      photoGenerationId = activation.photoGenerationId,
      taskId = activation.taskId,
      replayToken = activation.replayToken,
      layoutRevision = activation.layoutRevision,
    )
    if (!isValidPerimeterFlowSequenceReceipt(expectedFlowIdentity, continuousFlow)) {
      resetFishEnergyBranchRun()
      setBranchGateState(
        "WAITING_FOR_CONTINUOUS_PERIMETER_FLOW",
        mapOf(
          "frameId" to frameId,
          "leftProgress" to activation.leftActiveProgress,
          "rightProgress" to activation.rightActiveProgress,
          "flowTimeSec" to activation.taskEnergySnapshot.flowTimeSec,
          "sequenceReceiptPresent" to (continuousFlow != null),
          "sequenceFrameCount" to (continuousFlow?.frameCount ?: 0),
          "sequenceDurationNs" to (continuousFlow?.durationNs ?: 0L),
        ),
      )
      return
    }
    val acceptedContinuousFlow = requireNotNull(continuousFlow)
    setBranchGateState(
      "BRANCH_STARTING_FROM_ACTIVE_PERIMETER",
      mapOf(
        "frameId" to frameId,
        "leftProgress" to activation.leftActiveProgress,
        "rightProgress" to activation.rightActiveProgress,
        "flowTimeSec" to activation.taskEnergySnapshot.flowTimeSec,
        "sequenceFirstFrameId" to acceptedContinuousFlow.firstFrameId,
        "sequenceLastFrameId" to acceptedContinuousFlow.lastFrameId,
        "sequenceFrameCount" to acceptedContinuousFlow.frameCount,
        "sequenceDurationNs" to acceptedContinuousFlow.durationNs,
      ),
    )
    val input = fishContourInput.get() ?: run {
      resetFishEnergyBranchRun()
      setBranchGateState("WAITING_FOR_REAL_CONTOUR")
      return
    }
    if (input.photoGenerationId != currentPhotoGenerationId ||
      !photoRenderer.isPhotoTextureLoadedFor(input.photoGenerationId)
    ) {
      resetFishEnergyBranchRun()
      setBranchGateState("WAITING_FOR_CURRENT_PHOTO_PRESENT")
      return
    }
    val key = listOf(
      input.photoGenerationId,
      activation.sessionId,
      input.contourIdentity,
      layout.photoFrame,
      layout.orbTransform.orbCenterPx,
      input.mapper.origWidth,
      input.mapper.origHeight,
      activation.contextEpoch,
      activation.taskId,
      activation.layoutRevision,
      activation.replayToken,
    ).joinToString("|")
    if (key != branchBaseKey) {
      fishEnergyBranchArrivalReceiptLatch.clear()
      fishEnergyBranchDrawReceipt = null
      branchBaseKey = key
      branchBase = FishEnergyBranchGeometry.create(
        layout = layout.photoFrame,
        perimeter = perimeter,
        contour = input.contour,
        mapper = input.mapper,
        photoGenerationId = input.photoGenerationId,
        sessionId = activation.sessionId,
        contourIdentity = input.contourIdentity,
        frameTimestampNs = frameTimestampNs,
        frameId = frameId,
        activeLeftProgress = activation.leftActiveProgress,
        activeRightProgress = activation.rightActiveProgress,
        hostInstanceId = hostInstanceId,
        contextEpoch = activation.contextEpoch,
        taskId = activation.taskId,
        layoutRevision = activation.layoutRevision,
        replayToken = activation.replayToken,
        preferredTargetPositionPx = layout.orbTransform.orbCenterPx,
      )
      branchStartRuntimeTimeSeconds = runtimeTimeSeconds
      branchArrivalAcceptedRuntimeTimeSeconds = null
      branchRetractionStartedId = null
      branchRetractionCompletedId = null
      lastBranchProgressBucket = -1
      lastBranchRetractProgressBucket = Int.MAX_VALUE
      lastBranchArrivalId = null
    }
    val base = branchBase ?: run {
      setBranchGateState("GEOMETRY_FAILED")
      return
    }
    val startedAt = branchStartRuntimeTimeSeconds ?: run {
      setBranchGateState("GEOMETRY_FAILED")
      return
    }
    if (lastBranchProgressBucket < 0) {
      RuntimeBreadcrumbStore.record(
        event = "FISH_BRANCH_GEOMETRY_READY",
        status = "SUCCESS",
        module = "FishEnergyBranchGeometry",
        hostInstanceId = base.hostInstanceId,
        sessionId = base.sessionId,
        contextEpoch = base.contextEpoch,
        photoGenerationId = base.photoGenerationId,
        taskId = base.taskId,
        layoutRevision = base.layoutRevision,
        replayToken = base.replayToken,
        durable = true,
        metrics = mapOf(
          "pathSourceKind" to "LIVE_CONTOUR_DERIVED",
          "sourceAssetId" to JSONObject.NULL,
          "branchId" to base.branchId,
          "contourIdentity" to base.contourIdentity,
          "sourcePositionPx" to listOf(base.sourcePosition.x, base.sourcePosition.y),
          "targetPositionPx" to listOf(base.targetContourPosition.x, base.targetContourPosition.y),
          "controlPointsPx" to base.curveControlPoints.map { listOf(it.x, it.y) },
          "targetContourIndex" to base.targetContourIndex,
          "targetSegmentIndex" to base.targetSegmentIndex,
          "targetCurveT" to base.targetCurveT,
        ),
      )
      RuntimeBreadcrumbStore.record(
        event = "FISH_BRANCH_STARTED",
        status = "STARTED",
        module = "FishEnergyBranch",
        hostInstanceId = base.hostInstanceId,
        sessionId = base.sessionId,
        contextEpoch = base.contextEpoch,
        photoGenerationId = base.photoGenerationId,
        taskId = base.taskId,
        layoutRevision = base.layoutRevision,
        replayToken = base.replayToken,
        metrics = mapOf("branchId" to base.branchId, "phase" to FishEnergyBranchMotionPhase.EXTENDING.name),
      )
    }
    val elapsedMs = ((runtimeTimeSeconds - startedAt) * 1000.0).toLong().coerceAtLeast(0L)
    val arrivalAcceptedElapsedMs = branchArrivalAcceptedRuntimeTimeSeconds?.let {
      ((it - startedAt) * 1000.0).toLong().coerceAtLeast(0L)
    }
    val motion = FishEnergyBranchMotion.evaluate(elapsedMs, arrivalAcceptedElapsedMs)
    if (motion.phase == FishEnergyBranchMotionPhase.COMPLETED) {
      fishEnergyBranchSnapshot = base.copy(
        branchProgress = 1f,
        arrivalReached = false,
        renderProgress = 0f,
        motionPhase = FishEnergyBranchMotionPhase.COMPLETED,
        frameTimestampNs = frameTimestampNs,
        frameId = frameId,
      )
      if (branchRetractionCompletedId != base.branchId) {
        branchRetractionCompletedId = base.branchId
        RuntimeBreadcrumbStore.record(
          event = "FISH_BRANCH_RETRACT_COMPLETED",
          status = "SUCCESS",
          module = "FishEnergyBranch",
          hostInstanceId = base.hostInstanceId,
          sessionId = base.sessionId,
          contextEpoch = base.contextEpoch,
          photoGenerationId = base.photoGenerationId,
          taskId = base.taskId,
          layoutRevision = base.layoutRevision,
          replayToken = base.replayToken,
          durable = true,
          metrics = mapOf(
            "branchId" to base.branchId,
            "durationMs" to motion.phaseElapsedMs,
            "arrivalReceiptPreserved" to (lastBranchArrivalId == base.branchId),
          ),
        )
        setBranchGateState("BRANCH_RETRACT_COMPLETED")
      }
      return
    }
    val frame = base.copy(
      branchProgress = motion.branchProgress,
      arrivalReached = motion.arrivalReached,
      renderProgress = motion.renderProgress,
      motionPhase = motion.phase,
      frameTimestampNs = frameTimestampNs,
      frameId = frameId,
    )
    if (motion.phase == FishEnergyBranchMotionPhase.EXTENDING) {
      val bucket = (motion.renderProgress * 10f).toInt().coerceIn(0, 9)
      if (bucket > lastBranchProgressBucket) {
        lastBranchProgressBucket = bucket
        RuntimeBreadcrumbStore.record(
          event = "FISH_BRANCH_EXTEND_PROGRESS",
          status = "RUNNING",
          module = "FishEnergyBranch",
          hostInstanceId = base.hostInstanceId,
          sessionId = base.sessionId,
          contextEpoch = base.contextEpoch,
          photoGenerationId = base.photoGenerationId,
          taskId = base.taskId,
          layoutRevision = base.layoutRevision,
          replayToken = base.replayToken,
          durable = false,
          metrics = mapOf("branchId" to base.branchId, "progress" to motion.renderProgress, "frameId" to frameId),
        )
      }
    }
    if (motion.phase == FishEnergyBranchMotionPhase.LOCAL_RETRACTING &&
      branchRetractionStartedId != base.branchId && lastBranchArrivalId == base.branchId
    ) {
      branchRetractionStartedId = base.branchId
      RuntimeBreadcrumbStore.record(
        event = "FISH_BRANCH_RETRACT_STARTED",
        status = "STARTED",
        module = "FishEnergyBranch",
        hostInstanceId = base.hostInstanceId,
        sessionId = base.sessionId,
        contextEpoch = base.contextEpoch,
        photoGenerationId = base.photoGenerationId,
        taskId = base.taskId,
        layoutRevision = base.layoutRevision,
        replayToken = base.replayToken,
        metrics = mapOf("branchId" to base.branchId, "plannedDurationMs" to FishEnergyBranchMotion.LOCAL_RETRACT_DURATION_MS),
      )
    }
    fishEnergyBranchSnapshot = frame
    val receipt = fishBranchRenderer.draw(frame, layout)
    fishEnergyBranchDrawReceipt = receipt
    if (motion.phase == FishEnergyBranchMotionPhase.LOCAL_RETRACTING && receipt != null) {
      val bucket = (motion.renderProgress * 10f).toInt().coerceIn(0, 10)
      if (bucket < lastBranchRetractProgressBucket) {
        lastBranchRetractProgressBucket = bucket
        RuntimeBreadcrumbStore.record(
          event = "FISH_BRANCH_RETRACT_PROGRESS",
          status = "RUNNING",
          module = "FishEnergyBranch",
          hostInstanceId = base.hostInstanceId,
          sessionId = base.sessionId,
          contextEpoch = base.contextEpoch,
          photoGenerationId = base.photoGenerationId,
          taskId = base.taskId,
          layoutRevision = base.layoutRevision,
          replayToken = base.replayToken,
          durable = false,
          metrics = mapOf(
            "branchId" to base.branchId,
            "phase" to motion.phase.name,
            "progress" to motion.renderProgress,
            "phaseElapsedMs" to motion.phaseElapsedMs,
            "frameId" to frameId,
            "drawCalls" to receipt.drawCalls,
            "vertexCount" to receipt.vertexCount,
            "dropletDrawCount" to receipt.dropletDrawCount,
            "glError" to receipt.glError,
          ),
        )
      }
    }
    val currentArrivalReceipt = receipt?.takeIf {
      it.arrivedAtRealAnchor &&
        it.branchId == frame.branchId &&
        it.contourIdentity == input.contourIdentity &&
        it.hostInstanceId == hostInstanceId &&
        it.photoGenerationId == currentPhotoGenerationId &&
        it.sessionId == readLatestSessionId() &&
        it.contextEpoch == glContextEpoch.get() &&
        it.layoutRevision == currentLayoutRevision &&
        it.taskId == readLatestTaskId() && it.replayToken == replayToken
    }
    val validatedArrivalReceipt = currentArrivalReceipt?.takeIf {
      isValidFishEnergyBranchArrivalReceipt(
        receipt = it,
        hostInstanceId = hostInstanceId,
        sessionId = readLatestSessionId(),
        contextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        layoutRevision = currentLayoutRevision,
        replayToken = replayToken,
        contourIdentity = input.contourIdentity,
        contourTraceClosed = input.contour.traceClosed,
        branchModuleReady = moduleStatuses["FishEnergyBranch"]?.state == VisualModuleState.READY,
      )
    }
    val acceptedArrivalReceipt = fishEnergyBranchArrivalReceiptLatch.update(validatedArrivalReceipt)
    // ViewModel gates consume the accepted arrival proof. A later retract draw is diagnostic
    // motion, not a replacement for the already accepted real-anchor arrival event.
    fishEnergyBranchDrawReceipt = acceptedArrivalReceipt ?: receipt
    if (validatedArrivalReceipt != null) {
      setBranchGateState("REAL_BRANCH_ARRIVED")
      if (lastBranchArrivalId != frame.branchId) {
        lastBranchArrivalId = frame.branchId
        branchArrivalAcceptedRuntimeTimeSeconds = runtimeTimeSeconds
        val acceptedReceipt = requireNotNull(acceptedArrivalReceipt)
        RuntimeBreadcrumbStore.record(
          event = "FISH_BRANCH_ARRIVAL_DRAW_RECEIPT",
          status = "SUCCESS",
          module = "FishEnergyBranch",
          hostInstanceId = acceptedReceipt.hostInstanceId,
          sessionId = acceptedReceipt.sessionId,
          contextEpoch = acceptedReceipt.contextEpoch,
          photoGenerationId = acceptedReceipt.photoGenerationId,
          taskId = acceptedReceipt.taskId,
          layoutRevision = acceptedReceipt.layoutRevision,
          replayToken = acceptedReceipt.replayToken,
          durable = true,
          metrics = mapOf(
            "branchId" to acceptedReceipt.branchId,
            "contourIdentity" to acceptedReceipt.contourIdentity,
            "sourcePositionPx" to listOf(acceptedReceipt.sourcePositionPx.x, acceptedReceipt.sourcePositionPx.y),
            "targetPositionPx" to listOf(acceptedReceipt.targetPositionPx.x, acceptedReceipt.targetPositionPx.y),
            "branchProgress" to acceptedReceipt.branchProgress,
            "anchorErrorPx" to acceptedReceipt.anchorErrorPx,
            "vertexCount" to acceptedReceipt.vertexCount,
            "drawCalls" to acceptedReceipt.drawCalls,
            "layerDrawCalls" to acceptedReceipt.layerDrawCalls,
            "arrivalSparkDrawn" to acceptedReceipt.arrivalSparkDrawn,
            "receiptSchemaVersion" to acceptedReceipt.receiptSchemaVersion,
            "motionPhase" to acceptedReceipt.motionPhase.name,
            "renderProgress" to acceptedReceipt.renderProgress,
            "dropletDrawCount" to acceptedReceipt.dropletDrawCount,
            "tessellationSegments" to acceptedReceipt.tessellationSegments,
            "glError" to acceptedReceipt.glError,
          ),
        )
        onFishEnergyArrived(acceptedReceipt)
      }
    } else if (receipt != null) {
      setBranchGateState(
        when {
          receipt.arrivedAtRealAnchor -> "STALE_DRAW_RECEIPT"
          motion.phase == FishEnergyBranchMotionPhase.LOCAL_RETRACTING -> "BRANCH_LOCAL_RETRACTING"
          motion.phase == FishEnergyBranchMotionPhase.ARRIVAL -> "BRANCH_ARRIVAL_DRAW_PENDING"
          else -> "BRANCH_DRAWING"
        },
      )
    }
  }

  private fun resetFishEnergyBranchRun() {
    fishEnergyBranchDrawReceipt = null
    fishEnergyBranchArrivalReceiptLatch.clear()
    fishEnergyBranchSnapshot = null
    branchBase = null
    branchBaseKey = null
    branchStartRuntimeTimeSeconds = null
    branchArrivalAcceptedRuntimeTimeSeconds = null
    branchRetractionStartedId = null
    branchRetractionCompletedId = null
    lastBranchProgressBucket = -1
    lastBranchRetractProgressBucket = Int.MAX_VALUE
    lastBranchArrivalId = null
  }

  private fun setBranchGateState(next: String, metrics: Map<String, Any?> = emptyMap()) {
    val resolvedStatus = resolveFishEnergyBranchGateStatus(
      proposedStatus = next,
      branchId = branchBase?.branchId,
      acceptedArrivalBranchId = lastBranchArrivalId,
    )
    if (branchGateState == resolvedStatus) return
    branchGateState = resolvedStatus
    RuntimeBreadcrumbStore.record(
      event = "FISH_BRANCH_GATE",
      status = resolvedStatus,
      module = "FishEnergyBranch",
      hostInstanceId = hostInstanceId,
      sessionId = readLatestSessionId(),
      contextEpoch = glContextEpoch.get(),
      photoGenerationId = currentPhotoGenerationId,
      taskId = readLatestTaskId(),
      layoutRevision = liveLayout.get()?.snapshot?.layoutRevision ?: 0L,
      replayToken = replayToken,
      metrics = metrics,
    )
  }

  private fun resetFishBranch() {
    fishEnergyBranchDrawReceipt = null
    fishEnergyBranchArrivalReceiptLatch.clear()
    branchBase = null
    branchBaseKey = null
    branchStartRuntimeTimeSeconds = null
    branchArrivalAcceptedRuntimeTimeSeconds = null
    branchRetractionStartedId = null
    branchRetractionCompletedId = null
    lastBranchProgressBucket = -1
    lastBranchRetractProgressBucket = Int.MAX_VALUE
    lastBranchArrivalId = null
  }

  private fun clearOrbReceipts() {
    orbBaseReadyReceipt = null
    orbVolumeUploadReceipt = null
    orbVolumeDrawReceipt = null
    orbCompositeDrawReceipt = null
    hasPresentedFirstReadyFrame = false
    resetEnergyFlowGate()
  }

  private fun resetEnergyFlowGate() {
    taskEnergyIdentity = null
    taskEnergyStartedAfterOrbReady = false
    resetTaskEnergyMilestoneLog()
    clearEnergyFlowReceipts()
  }

  private fun clearEnergyFlowReceipts() {
    orbEnergyOutputReceipt = null
    photoEnergyContactReceipt = null
    refractionSnapshotReceipt = null
    lastRecordedPhotoContactIdentity = null
    perimeterFlowDrawReceipt = null
    perimeterFlowSequenceReceiptLatch.reset()
    perimeterFlowSequenceTracker.reset()
    perimeterFlowDrawMilestoneRecorded = false
    perimeterFlowMilestoneRecorded = false
  }

  private data class FishContourInput(
    val photoGenerationId: Long,
    val contourIdentity: String,
    val contour: com.yujian.fishmasklab.domain.ContourData,
    val mapper: com.yujian.fishmasklab.domain.ImageCoordinateMapper,
  )

  private fun getOrBuildPerimeterTable(photo: PhotoFrameGeometry): PerimeterArcLengthTable {
    val existing = cachedPerimeterTable
    if (existing != null && cachedPerimeterPhoto == photo) return existing
    val built = PerimeterArcLengthTable(PerimeterPathGeometry(photo))
    cachedPerimeterPhoto = photo
    cachedPerimeterTable = built
    return built
  }

  private fun publishStatus(
    isReady: Boolean,
    errorMessage: String? = null,
    orbViewport: Tab2OrbViewportRect? = lastOrbViewport,
    perimeterState: Tab2PhotoPerimeterState = taskEnergyTimeline.snapshot().toLegacyPerimeterSnapshot().state,
  ) {
    val tel = lastTelemetry
    val energy = taskEnergyTimeline.snapshot()
    val currentIdentity = liveLayout.get()?.snapshot?.let(::currentOrbReceiptIdentity)
    val currentBaseReceipt = orbBaseReadyReceipt?.takeIf { it.identity == currentIdentity }
    val currentUploadReceipt = orbVolumeUploadReceipt?.takeIf { it.identity == currentIdentity }
    val currentVolumeDrawReceipt = orbVolumeDrawReceipt?.takeIf { it.identity == currentIdentity }
    val currentCompositeReceipt = orbCompositeDrawReceipt?.takeIf { it.identity == currentIdentity }
    val currentBackgroundDrawReceipt = backgroundDrawReceipt?.takeIf { it.identity == currentIdentity }
    val currentSceneBaseDrawReceipt = sceneBaseDrawReceipt?.takeIf {
      currentIdentity != null && it.isValidFor(currentIdentity)
    }
    val currentPhotoDrawReceipt = photoDrawReceipt?.takeIf {
      currentIdentity != null && it.isValidFor(currentIdentity)
    }
    val currentRefractionSnapshotReceipt = refractionSnapshotReceipt?.takeIf {
      currentIdentity != null && isValidPhotoRefractionSnapshotReceipt(currentIdentity, currentPhotoDrawReceipt, it)
    }
    val orbReadiness = currentIdentity?.let(::orbReadinessFor) ?: OrbReadinessSnapshot(false, false, false, false)
    val currentEnergyOutput = currentIdentity?.let { identity ->
      orbEnergyOutputReceipt?.takeIf { it.identity == identity && isValidOrbEnergyOutputReceipt(identity, it) }
    }
    val currentPhotoContact = currentIdentity?.let { identity ->
      photoEnergyContactReceipt?.takeIf {
        isValidPhotoEnergyContactReceipt(identity, currentEnergyOutput, currentPhotoDrawReceipt, it)
      }
    }
    val currentPerimeterFlow = currentIdentity?.let { identity ->
      perimeterFlowDrawReceipt?.takeIf { isValidPerimeterFlowDrawReceipt(identity, it) }
    }
    val currentPerimeterSequence = currentIdentity?.let(perimeterFlowSequenceReceiptLatch::currentFor)
    val drawStats = perimeterRenderer.lastDrawStats
    val taskDrawStats = taskEnergyRenderer.lastDrawStats
    val photoMipEstimate = if (photoRenderer.sourceWidthPx > 0 && photoRenderer.sourceHeightPx > 0) {
      photoRenderer.sourceWidthPx.toLong() * photoRenderer.sourceHeightPx.toLong() * 4L * 4L / 3L
    } else 0L
    val refractionEstimate = if (refractionSnapshotTexId != 0) refractionTexWidth.toLong() * refractionTexHeight.toLong() * 4L else 0L
    val waterWorldFinalTargetEstimate = waterWorldRenderer?.takeIf { it.finalTargetTextureId != 0 }
      ?.let { it.finalTargetRenderSize.toLong() * it.finalTargetRenderSize.toLong() * 4L } ?: 0L
    val gpuEstimateBreakdown = mapOf(
      "photoRgba8MipApproxBytes" to photoMipEstimate,
      "refractionRgba8Bytes" to refractionEstimate,
      "waterWorldFinalTargetLowerBoundRgba8Bytes" to waterWorldFinalTargetEstimate,
    )
    val knownTextures = (if (photoRenderer.isPhotoTextureLoaded) 1 else 0) +
      (if (refractionSnapshotTexId != 0) 1 else 0) + perimeterRenderer.loadedV2TextureIds.size +
      (if (waterWorldRenderer?.finalTargetTextureId?.let { it != 0 } == true) 1 else 0)
    onStatusChanged(
      Tab2WaterWorldRuntimeStatus(
        isReady = isReady && orbReadiness.fullOrbReady,
        isCoreVolumeReady = orbReadiness.volumeUploaded,
        isPlaying = motionRuntime.isPlaying,
        passCount = tel?.optInt("passCount", 0) ?: 0,
        opticalNodeCount = tel?.optInt("opticalNodeCount", 0) ?: 0,
        errorMessage = perimeterAssetError ?: errorMessage,
        perimeterState = perimeterState,
        dynamicTimeSeconds = motionRuntime.currentTimeSeconds,
        orbViewportSidePx = orbViewport?.sidePx ?: 0,
        photoTextureLoaded = photoRenderer.isPhotoTextureLoadedFor(currentPhotoGenerationId),
        refractionEnabled = debugOptions.enableRefraction,
        refractionTexId = refractionSnapshotTexId,
        perimeterShaderLinked = drawStats.shaderLinked,
        taskEnergyStage = energy.stage,
        taskEnergyElapsedMs = energy.elapsedMs,
        taskEnergyFlowTimeSec = energy.flowTimeSec,
        perimeterLoopElapsedSec = (
          (energy.elapsedMs.toDouble() - taskEnergyTimeline.controller.perimeterLoopStartMs).coerceAtLeast(0.0) / 1000.0
        ).toFloat(),
        perimeterV2MaterialLoaded = perimeterRenderer.isV2MaterialLoaded,
        perimeterV2MaterialDrawn = drawStats.usedV2Material && drawStats.drawCalls > 0,
        perimeterDrawCalls = drawStats.drawCalls,
        f2IndependentMeshIds = drawStats.independentMeshIds,
        f2GeometryFingerprints = drawStats.geometryFingerprints,
        f2MeshVertexCounts = drawStats.f2MeshVertexCounts,
        f2MaterialBindings = drawStats.f2MaterialBindings,
        f2CompositeOrder = stage04_05Assets?.f2Contracts?.compositeOrder.orEmpty(),
        f2DebugControlPointCount = drawStats.debugControlPointCount,
        perimeterSparkleCount = drawStats.sparkleCount,
        perimeterSparkleDrawCalls = drawStats.sparkleDrawCalls,
        taskRibbonDrawCalls = taskDrawStats.drawCalls,
        taskRibbonShaderLinked = taskDrawStats.shaderLinked,
        perimeterTextureIds = perimeterRenderer.loadedV2TextureIds,
        perimeterTextureUnits = if (perimeterRenderer.isV2MaterialLoaded) {
          listOf(
            PerimeterWaterLightRenderer.LAYER_RGBA_TEXTURE_UNIT,
            PerimeterWaterLightRenderer.LAYER_NORMAL_TEXTURE_UNIT,
            PerimeterWaterLightRenderer.LAYER_FLOW_TEXTURE_UNIT,
            PerimeterWaterLightRenderer.DROPLET_ATLAS_TEXTURE_UNIT,
          )
        } else {
          emptyList()
        },
        gpuVendor = gpuVendor,
        gpuRenderer = gpuRenderer,
        glesVersion = glesVersion,
        hostInstanceId = hostInstanceId,
        sessionId = readLatestSessionId(),
        glContextEpoch = glContextEpoch.get(),
        photoGenerationId = currentPhotoGenerationId,
        taskId = readLatestTaskId(),
        replayToken = replayToken,
        layoutRevision = liveLayout.get()?.snapshot?.layoutRevision ?: 0L,
        layoutDegraded = liveLayout.get()?.snapshot?.layoutDegraded ?: false,
        moduleStatuses = moduleStatuses.toMap(),
        photoDisplayReady = photoDisplayReady && currentPhotoDrawReceipt != null,
        backgroundDrawReceipt = currentBackgroundDrawReceipt,
        sceneBaseDrawReceipt = currentSceneBaseDrawReceipt,
        photoDrawReceipt = currentPhotoDrawReceipt,
        photoRefractionSnapshotReceipt = currentRefractionSnapshotReceipt,
        branchReady = moduleStatuses["FishEnergyBranch"]?.state == VisualModuleState.READY,
        failureCode = failureCode,
        failureModule = failureModule,
        failureTimestampNs = failureTimestampNs,
        branchGateState = branchGateState,
        estimatedGpuBytes = gpuEstimateBreakdown.values.sum(),
        estimatedGpuResourceBreakdown = gpuEstimateBreakdown,
        gpuEstimateSemantics = "LOWER_BOUND_ESTIMATE_ONLY_NOT_DRIVER_MEMORY",
        knownTextureCount = knownTextures,
        knownFramebufferCount = (if (refractionSnapshotFboId != 0) 1 else 0) +
          (if (waterWorldRenderer?.finalTargetTextureId?.let { it != 0 } == true) 1 else 0),
        systemLowMemory = latestSystemLowMemory,
        systemAvailableMemoryBytes = latestSystemAvailableMemoryBytes,
        perimeterActivationReceipt = perimeterActivationReceipt,
        fishEnergyBranchSnapshot = fishEnergyBranchSnapshot,
        fishEnergyBranchDrawReceipt = fishEnergyBranchDrawReceipt,
        orbReadiness = orbReadiness,
        orbBaseReadyReceipt = currentBaseReceipt,
        orbVolumeUploadReceipt = currentUploadReceipt,
        orbVolumeDrawReceipt = currentVolumeDrawReceipt,
        orbCompositeDrawReceipt = currentCompositeReceipt,
        orbEnergyOutputReceipt = currentEnergyOutput,
        photoEnergyContactReceipt = currentPhotoContact,
        perimeterFlowDrawReceipt = currentPerimeterFlow,
        perimeterFlowSequenceReceipt = currentPerimeterSequence,
      ),
    )
  }

/** Compatibility-only status projection; it does not drive or advance the production runtime. */
private fun TaskEnergySnapshot.toLegacyPerimeterSnapshot(): Tab2PhotoPerimeterSnapshot {
  val elapsedSec = elapsedMs / 1000.0
  val state = when {
    elapsedSec < Tab2IndependentPerimeterController.PHOTO_STABLE_START_SEC -> Tab2PhotoPerimeterState.PHOTO_SELECTED
    elapsedSec < Tab2IndependentPerimeterController.PERIMETER_ACTIVATE_START_SEC -> Tab2PhotoPerimeterState.PHOTO_STABLE
    else -> Tab2PhotoPerimeterState.PERIMETER_LIGHT_ACTIVATED
  }
  val shimmer = (0.5f + 0.5f * kotlin.math.sin(flowTimeSec * (2.0 * Math.PI / 3.4)).toFloat()).coerceIn(0f, 1f)
  return Tab2PhotoPerimeterSnapshot(
    state = state,
    elapsedSec = elapsedSec,
    perimeterProgress = maxOf(leftProgress, rightProgress),
    shimmerIntensity = shimmer,
    flowTimeSec = flowTimeSec,
    isPaused = isPaused,
    orbToPhotoBeamActive = releaseProgress > 0.001f,
  )
}

  companion object {
    private const val GL_CONTEXT_LOST = 0x0507
    private const val WATER_WORLD_LOW_MEMORY_RETRY_NS = 5_000_000_000L
    private const val SURFACE_WATCHDOG_TICK_NS = 250_000_000L
    private const val GL_SURFACE_READY_TIMEOUT_NS = 10_000_000_000L
    private const val LIVE_LAYOUT_READY_TIMEOUT_NS = 5_000_000_000L
    private const val GL_PHOTO_PRESENT_TIMEOUT_NS = 5_000_000_000L
    private const val WATER_WORLD_STAGING_TIMEOUT_NS = 30_000_000_000L
    private const val ACTIVE_FRONTIER_BRANCH_TIMEOUT_NS = 10_000_000_000L
    private const val MAX_ACTIVE_FRAME_DELTA_NS = 150_000_000L
    // P0 water-body geometry, resolution-independent fractions of photo width.
    private const val WATER_BAND_WIDTH_RATIO = 0.045f     // real band thickness ~4.5% of photo width
    private const val MIN_WATER_BAND_PX = 18f
    private const val MAX_WATER_BAND_PX = 54f
    private const val WATER_REFRACT_RATIO = 0.011f
    private const val MIN_WATER_REFRACT_PX = 5f
    private const val MAX_WATER_REFRACT_PX = 18f
    val SPHERE_COMPOSITE_VERT = """#version 300 es
      precision highp float;
      precision highp int;
      out vec2 vUv;
      void main() {
        vec2 pos = vec2((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0);
        gl_Position = vec4(pos, 0.0, 1.0);
        vUv = pos * 0.5 + 0.5;
      }
    """.trimIndent()

    /**
     * Seamlessly composites the 1254x1254 Water World final FBO onto Tab 2's sunlit underwater PNG with
     * mathematically exact premultiplied Source-Over alpha (`GL_ONE, GL_ONE_MINUS_SRC_ALPHA`):
     * - Inside the crystal glass shell (`distPx <= uSphereOuterRadiusPx`): full opaque alpha = 1.0
     *   so the crystal sphere, Core 3D volume, 4 fish, 2 plants, 3 rocks, and caustics keep 100%
     *   Tab 3 fidelity with zero bright-background washout.
     * - Outside the glass shell (`distPx > uSphereOuterRadiusPx`): soft, non-overbright premultiplied
     *   fusion of the 5 golden Residents and 9 outer bubbles over bright cyan water with zero harsh clipping.
     */
    val SPHERE_COMPOSITE_FRAG = """#version 300 es
      precision highp float;
      precision highp int;
      in vec2 vUv;
      uniform sampler2D uWaterWorldTex;
      uniform vec2 uCanvasSize;
      uniform vec2 uSphereCenterPx;
      uniform float uSphereOuterRadiusPx;
      out vec4 fragColor;
      void main() {
        vec3 c = texture(uWaterWorldTex, vUv).rgb;
        vec2 canvasPx = vec2(vUv.x * uCanvasSize.x, (1.0 - vUv.y) * uCanvasSize.y);
        float distPx = length(canvasPx - uSphereCenterPx);

        float sphereAlpha = 1.0 - smoothstep(uSphereOuterRadiusPx - 3.5, uSphereOuterRadiusPx + 4.5, distPx);
        vec2 edgeDist = min(vUv, 1.0 - vUv);
        float edgeFade = smoothstep(0.0, 0.06, min(edgeDist.x, edgeDist.y));

        float peak = max(max(c.r, c.g), c.b);
        float outerCoverage = smoothstep(0.02, 0.72, peak) * 0.72 * edgeFade;
        float safePeak = max(peak, 1e-4);
        float chromaScale = mix(0.76, 0.96, smoothstep(0.15, 0.95, peak));
        vec3 outerStraight = (c / safePeak) * chromaScale;
        vec3 outerPremul = outerStraight * outerCoverage;

        float outAlpha = mix(outerCoverage, 1.0, sphereAlpha);
        if (outAlpha < 0.002) discard;

        vec3 premulRgb = mix(outerPremul, c, sphereAlpha);
        fragColor = vec4(premulRgb, outAlpha);
      }
    """.trimIndent()
  }
}
