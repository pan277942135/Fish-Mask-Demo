package com.yujian.fishmasklab.runtime

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.view.View
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.BuildConfig
import com.example.MainActivity
import com.yujian.fishmasklab.app.FishMaskViewModel
import com.yujian.fishmasklab.app.ResultActionsPresentationReceipt
import com.yujian.fishmasklab.app.SpeciesRevealPresentationReceipt
import com.yujian.fishmasklab.app.isSpeciesRevealDwellSatisfied
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.integration.orb.task.Tab2WaterWorldRuntimeStatus
import com.yujian.fishmasklab.renderer.ContourGateIdentity
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Captures the actual MainActivity render path at receipt-gated stages on native Pixel resolution. */
@RunWith(AndroidJUnit4::class)
class FishMaskRecognitionSceneVisualInstrumentationTest {
  private data class VisualCheckpoint(
    val stage: String,
    val screenshot: File,
    val receipt: JSONObject,
  ) {
    val screenshotTimestampNs: Long get() = receipt.optLong("screenshotTimestampNs", 0L)
  }

  private data class ScreenshotCopyTask(
    val stage: String,
    val captureReturned: CountDownLatch,
    val finished: CountDownLatch,
    val failure: AtomicReference<Throwable?>,
  )

  private data class PendingContourMilestone(
    val progress: Int,
    val eventSequence: Long,
    val identity: ContourGateIdentity,
    val event: JSONObject,
  )

  private data class VisibleSpeciesText(
    val drawTimestampNs: Long,
    val frameCommitTimestampNs: Long,
    val boundsOnScreen: Rect,
    val statusRectOnScreen: Rect,
  )

  private class HardwareFrameCommitTracker {
    private val lock = ReentrantLock()
    private val committedFrameAvailable = lock.newCondition()
    private var latestCommittedFrameTimestampNs = 0L
    @Volatile private var hostDecorView: View? = null

    fun attach(decorView: View) {
      check(Build.VERSION.SDK_INT >= 29) { "Native visual evidence requires API 29+ frame-commit callbacks" }
      check(decorView.isHardwareAccelerated) { "RecognitionScene window is not hardware accelerated" }
      hostDecorView = decorView
      val initialObserver = decorView.viewTreeObserver
      check(initialObserver.isAlive) { "RecognitionScene ViewTreeObserver is not alive" }
      initialObserver.addOnDrawListener {
        val observer = decorView.viewTreeObserver
        if (observer.isAlive) {
          observer.registerFrameCommitCallback {
            val timestampNs = SystemClock.elapsedRealtimeNanos()
            lock.withLock {
              latestCommittedFrameTimestampNs = maxOf(latestCommittedFrameTimestampNs, timestampNs)
              committedFrameAvailable.signalAll()
            }
          }
        }
      }
    }

    fun awaitAfter(stage: String, receiptTimestampNs: Long, timeoutMs: Long): Long {
      val commitTimestampNs = tryAwaitAfter(stage, receiptTimestampNs, timeoutMs)
      check(commitTimestampNs != null) {
        val lastCommit = lock.withLock { latestCommittedFrameTimestampNs }
        "$stage did not observe a hardware frame committed after presentation receipt " +
          "$receiptTimestampNs within ${timeoutMs}ms (last=$lastCommit)"
      }
      return commitTimestampNs
    }

    fun tryAwaitAfter(stage: String, receiptTimestampNs: Long, timeoutMs: Long): Long? {
      var remainingNs = TimeUnit.MILLISECONDS.toNanos(timeoutMs)
      val needsHostFrame = lock.withLock {
        latestCommittedFrameTimestampNs <= receiptTimestampNs
      }
      if (needsHostFrame) {
        val decorView = checkNotNull(hostDecorView) { "$stage hardware frame tracker is not attached" }
        // A GL contour receipt can be newer than the last Compose/window commit when the window
        // contents are otherwise static. Request one host frame so the native screenshot gate
        // observes a real post-receipt commit; this does not advance or synthesize GL/business state.
        decorView.postInvalidateOnAnimation()
        Log.i(TAG, "REQUESTED_HOST_FRAME_AFTER_RECEIPT stage=$stage receiptTimestampNs=$receiptTimestampNs")
      }
      return lock.withLock {
        while (latestCommittedFrameTimestampNs <= receiptTimestampNs && remainingNs > 0L) {
          remainingNs = committedFrameAvailable.awaitNanos(remainingNs)
        }
        latestCommittedFrameTimestampNs.takeIf { it > receiptTimestampNs }
      }
    }
  }

  @Test
  fun productionRecognitionSceneRunsAtNativeResolutionAndCapturesReceiptGatedFrames() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val target = instrumentation.targetContext
    val fixtureBytes = instrumentation.context.assets.open(FIXTURE_NAME).use { it.readBytes() }
    assertEquals(FIXTURE_SHA256, sha256(fixtureBytes))

    val evidenceDirectory = File(target.filesDir, EVIDENCE_DIRECTORY).apply { mkdirs() }
    evidenceDirectory.listFiles()?.forEach { it.delete() }
    val fixture = File(target.cacheDir, "fishmask_visual_$FIXTURE_NAME").apply { writeBytes(fixtureBytes) }
    val diagnosticZip = File(evidenceDirectory, "fish-mask-api36-full-flow.zip")
    val reportFile = File(evidenceDirectory, "visual_runtime_report.json")
    val visualZip = File(target.filesDir, "api36_visual_full_resolution.zip")
    diagnosticZip.delete()
    reportFile.delete()
    visualZip.delete()

    val scenario: ActivityScenario<MainActivity> = ActivityScenario.launch(MainActivity::class.java)
    val frameCommitTracker = HardwareFrameCommitTracker()
    var viewModel: FishMaskViewModel? = null
    val checkpoints = mutableListOf<VisualCheckpoint>()
    val screenshotCopyTasks = mutableListOf<ScreenshotCopyTask>()
    val checkpointStages = mutableSetOf<String>()
    var flowIdentity: JSONObject? = null
    var lastPerimeterFlowTimeSec = Float.NEGATIVE_INFINITY
    var lastPerimeterFlowFrameId = 0L
    var nextPerimeterFrameSampleAtMs = 0L
    var nextContourBreadcrumbPollAtMs = 0L
    var nextHeartbeatAtMs = SystemClock.elapsedRealtime()
    var resultHandoffCapturedAtMs = 0L
    var screenshotCapturedThisIteration = false
    var lastProgressSequence = 0L
    var lastScannedProgressSequence = 0L
    var lastKnownContourGate: ContourGateIdentity? = null
    var pendingContourGate: ContourGateIdentity? = null
    val contourProgressStages = mutableSetOf<Int>()
    val pendingContourMilestones = mutableMapOf<Int, PendingContourMilestone>()
    var failure: Throwable? = null

    fun state() = checkNotNull(viewModel).uiState.value

    fun awaitScreenshotCopies() {
      val failures = mutableListOf<Throwable>()
      screenshotCopyTasks.forEach { task ->
        if (!task.finished.await(SCREENSHOT_COPY_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
          failures += IllegalStateException(
            "Native screenshot output did not finish for ${task.stage} within ${SCREENSHOT_COPY_TIMEOUT_MS}ms",
          )
        }
        task.failure.get()?.let { failures += AssertionError("Native screenshot capture/encoding failed at ${task.stage}", it) }
      }
      failures.firstOrNull()?.let { firstFailure ->
        throw AssertionError("${failures.size} native screenshot task(s) did not complete cleanly", firstFailure)
      }
    }

    fun awaitPreviousScreenshotCaptures() {
      screenshotCopyTasks.forEach { previous ->
        check(previous.captureReturned.await(SCREENSHOT_CAPTURE_TIMEOUT_MS, TimeUnit.MILLISECONDS)) {
          "${previous.stage} UiAutomation screenshot did not return before the next perimeter motion sample"
        }
        previous.failure.get()?.let { error ->
          throw AssertionError("${previous.stage} native screenshot capture failed before the next motion sample", error)
        }
      }
    }

    fun awaitComposeFrameCommit(stage: String, receiptTimestampNs: Long): Long {
      check(receiptTimestampNs > 0L) { "$stage presentation receipt timestamp is invalid" }
      return frameCommitTracker.awaitAfter(stage, receiptTimestampNs, FRAME_COMMIT_TIMEOUT_MS)
    }

    fun awaitResultActionsFrameCommit(
      stage: String,
      expectedIdentity: JSONObject,
      handoffTimestampNs: Long,
    ): ResultActionsPresentationReceipt {
      val deadlineMs = SystemClock.elapsedRealtime() + FRAME_COMMIT_TIMEOUT_MS
      var lastReceipt: ResultActionsPresentationReceipt? = null
      while (SystemClock.elapsedRealtime() < deadlineMs) {
        val currentState = state()
        val handoff = currentState.resultHandoffReceipt
        check(handoff != null && handoff.frameTimestampNs == handoffTimestampNs) {
          "$stage lost the matching Result Handoff while waiting for the actual Result Actions frame"
        }
        val presentation = currentState.resultActionsPresentationReceipt
        if (presentation != null) {
          lastReceipt = presentation
          assertSameIdentity(expectedIdentity, gateIdentityJson(presentation.identity), "$stage Result Actions frame")
          check(presentation.drawTimestampNs >= handoffTimestampNs &&
            presentation.frameCommitTimestampNs > presentation.drawTimestampNs
          ) {
            "$stage Result Actions receipt is not a post-handoff hardware-committed draw: $presentation"
          }
          return presentation
        }
        SystemClock.sleep(SPECIES_TEXT_POLL_INTERVAL_MS)
      }
      throw AssertionError(
        "$stage had no hardware-committed Compose Result Actions draw within ${FRAME_COMMIT_TIMEOUT_MS}ms; " +
          "lastReceipt=$lastReceipt",
      )
    }

    fun awaitSpeciesNameDrawnBeforeHandoff(stage: String, receipt: JSONObject): VisibleSpeciesText {
      val speciesName = receipt.optString("displayNameZh").trim()
      check(speciesName.isNotEmpty()) { "$stage has no Chinese species name to present" }
      val expectedStatusRect = requireNotNull(currentStatusRectOnScreen(state())) {
        "$stage has no status area for its current photo, task, host and layout revision"
      }
      val deadlineMs = SystemClock.elapsedRealtime() + SPECIES_TEXT_PRESENTATION_TIMEOUT_MS
      var lastPresentationReceipt: SpeciesRevealPresentationReceipt? = null
      while (SystemClock.elapsedRealtime() < deadlineMs) {
        val currentState = state()
        val presentation = currentState.speciesRevealPresentationReceipt
        if (presentation != null) {
          lastPresentationReceipt = presentation
          assertSameIdentity(receipt.getJSONObject("identity"), gateIdentityJson(presentation.identity), "$stage species Text draw")
          check(presentation.displayText == speciesName) {
            "$stage drawn species Text '${presentation.displayText}' does not match the classifier result '$speciesName'"
          }
          val bounds = presentation.textBoundsPx
          val status = presentation.statusRectPx
          val textBounds = Rect(
            floor(bounds.leftPx).toInt(), floor(bounds.topPx).toInt(),
            ceil(bounds.rightPx).toInt(), ceil(bounds.bottomPx).toInt(),
          )
          check(presentation.timestampNs >= receipt.optLong("timestampNs", Long.MAX_VALUE)) {
            "$stage species Text draw preceded its classifier reveal receipt"
          }
          check(presentation.frameCommitTimestampNs > presentation.timestampNs) {
            "$stage species Text has no hardware frame-commit receipt after its Compose draw"
          }
          check(
            abs(status.leftPx - expectedStatusRect.left) <= 1f &&
              abs(status.topPx - expectedStatusRect.top) <= 1f &&
              abs(status.rightPx - expectedStatusRect.right) <= 1f &&
              abs(status.bottomPx - expectedStatusRect.bottom) <= 1f &&
              !textBounds.isEmpty && expectedStatusRect.contains(textBounds.centerX(), textBounds.centerY())
          ) {
            "$stage actual Compose text draw is outside its current status area: " +
              "textBounds=$textBounds, statusRect=$expectedStatusRect, recordedStatus=$status"
          }
          check(currentState.resultHandoffReceipt == null) {
            "$stage Result Handoff occurred before its species Text draw was captured"
          }
          return VisibleSpeciesText(
            presentation.timestampNs,
            presentation.frameCommitTimestampNs,
            textBounds,
            expectedStatusRect,
          )
        }
        check(currentState.resultHandoffReceipt == null) {
          "$stage Result Handoff occurred before the species Text draw receipt; " +
            "statusRect=$expectedStatusRect, presentationReceipt=$lastPresentationReceipt"
        }
        SystemClock.sleep(SPECIES_TEXT_POLL_INTERVAL_MS)
      }
      throw AssertionError(
        "$stage species name '$speciesName' had no actual Compose draw receipt in the status area before Result Handoff " +
          "within ${SPECIES_TEXT_PRESENTATION_TIMEOUT_MS}ms",
      )
    }

    fun capture(stage: String, current: com.yujian.fishmasklab.app.FishMaskUiState, receipt: JSONObject): Boolean {
      if (stage in checkpointStages || screenshotCapturedThisIteration) return false
      val status = requireNotNull(current.visualRuntimeStatus) { "$stage has no GL runtime status" }
      val receiptIdentity = receipt.optJSONObject("identity") ?: runtimeIdentity(status)
      val existingIdentity = flowIdentity
      if (existingIdentity == null) {
        flowIdentity = JSONObject(receiptIdentity.toString())
      } else {
        assertSameIdentity(existingIdentity, receiptIdentity, stage)
      }

      val sceneBase = requireNotNull(status.sceneBaseDrawReceipt) { "$stage has no actual scene-base draw receipt" }
      assertTrue("$stage screenshot scene-base draw receipt is invalid", sceneBase.isValidFor(sceneBase.identity))
      assertSameIdentity(receiptIdentity, identityJson(sceneBase.identity), "$stage screenshot scene-base")

      Log.i(TAG, "VISUAL_CAPTURE_STARTED stage=$stage identity=$receiptIdentity")
      val frameCommitWaitStartedNs = SystemClock.elapsedRealtimeNanos()
      val contourReceiptTimestampNs = receipt.optJSONObject("contourProgressReceipt")?.optLong("timestampMonoNs", 0L) ?: 0L
      val speciesRevealTimestampNs = if (stage == "R01_SPECIES_REVEAL") receipt.optLong("timestampNs", 0L) else 0L
      val resultHandoffTimestampNs = if (stage == "R02_RESULT_HANDOFF") receipt.optLong("frameTimestampNs", 0L) else 0L
      val speciesTextObservation = if (stage == "R01_SPECIES_REVEAL") {
        awaitSpeciesNameDrawnBeforeHandoff(stage, receipt)
      } else {
        null
      }
      val presentationReceiptTimestampNs = maxOf(
        contourReceiptTimestampNs,
        speciesRevealTimestampNs,
        speciesTextObservation?.frameCommitTimestampNs ?: 0L,
      )
      var composeFrameCommitTimestampNs = if (presentationReceiptTimestampNs > 0L) {
        if (contourReceiptTimestampNs > 0L) {
          // The intermediate real-contour draw is already backed by a Compose draw receipt.
          // On the full-resolution llvmpipe runner, a static host window can omit a further
          // ViewRoot commit even though UiAutomation can capture its composed native pixels.
          // Probe briefly for the hardware commit, then let the timestamped native screenshot
          // plus the frozen image gates decide whether the visible contour matches the receipt.
          frameCommitTracker.tryAwaitAfter(
            stage,
            presentationReceiptTimestampNs,
            CONTOUR_FRAME_COMMIT_PROBE_MS,
          ) ?: 0L
        } else {
          awaitComposeFrameCommit(stage, presentationReceiptTimestampNs)
        }
      } else {
        0L
      }
      speciesTextObservation?.let { visibleText ->
        check(state().resultHandoffReceipt == null) {
          "$stage Result Handoff occurred before its species screenshot request"
        }
        composeFrameCommitTimestampNs = maxOf(
          composeFrameCommitTimestampNs,
          frameCommitTracker.awaitAfter(
            "$stage committed species text",
            visibleText.frameCommitTimestampNs,
            FRAME_COMMIT_TIMEOUT_MS,
          ),
        )
      }
      speciesTextObservation?.let { visibleText ->
        val earliestSpeciesScreenshotNs = visibleText.frameCommitTimestampNs + SPECIES_SCREENSHOT_SETTLE_NS
        while (SystemClock.elapsedRealtimeNanos() < earliestSpeciesScreenshotNs) {
          check(state().resultHandoffReceipt == null) {
            "$stage Result Handoff occurred before the pre-handoff screenshot window"
          }
          SystemClock.sleep(SPECIES_SCREENSHOT_POLL_INTERVAL_MS)
        }
      }
      var screenshotRequestTimestampNs = if (stage == "R02_RESULT_HANDOFF") 0L else SystemClock.elapsedRealtimeNanos()
      var speciesUiStateAtScreenshotRequest: JSONObject? = null
      speciesTextObservation?.let { visibleText ->
        val visibleState = state()
        check(visibleState.pipelineState == PipelineState.RESULT &&
          visibleState.recognitionResultReady && visibleState.classificationTerminal
        ) { "$stage lost its completed classifier result before the native screenshot request" }
        check(visibleState.resultHandoffReceipt == null) {
          "$stage Result Handoff occurred before the native screenshot request"
        }
        val visibleSpeciesReceipt = checkNotNull(visibleState.speciesRevealReceipt) {
          "$stage lost its species receipt before the native screenshot request"
        }
        check(visibleSpeciesReceipt.identity == visibleState.activeContourGateIdentity &&
          visibleSpeciesReceipt.displayNameZh == receipt.optString("displayNameZh")
        ) { "$stage current species result no longer matches the screenshot receipt" }
        val visiblePresentationReceipt = checkNotNull(visibleState.speciesRevealPresentationReceipt) {
          "$stage lost its Compose species draw receipt before the native screenshot request"
        }
        check(visiblePresentationReceipt.timestampNs == visibleText.drawTimestampNs) {
          "$stage current Compose species draw no longer matches the visible screenshot receipt"
        }
        speciesUiStateAtScreenshotRequest = JSONObject()
          .put("pipelineState", visibleState.pipelineState.name)
          .put("recognitionResultReady", visibleState.recognitionResultReady)
          .put("classificationTerminal", visibleState.classificationTerminal)
          .put("speciesDisplayNameZh", visibleSpeciesReceipt.displayNameZh)
          .put("speciesTextDrawTimestampNs", visiblePresentationReceipt.timestampNs)
          .put("speciesTextFrameCommitTimestampNs", visiblePresentationReceipt.frameCommitTimestampNs)
          .put("resultHandoffPresented", false)
          .put("screenshotRequestTimestampNs", screenshotRequestTimestampNs)
      }
      val screenshotFile = File(evidenceDirectory, "$stage.png")
      val stageFrameId = stageReceiptFrameId(receipt)
      val screenshotFrameId = if (stageFrameId > 0L) stageFrameId else sceneBase.frameId
      val screenshotReceipt = JSONObject(receipt.toString())
        .put("frameId", screenshotFrameId)
        .put("screenshotFrameId", sceneBase.frameId)
        .put("screenshotRequestTimestampNs", screenshotRequestTimestampNs)
        .put("screenshotCaptureMethod", "UiAutomation.takeScreenshot")
        .put("sceneBaseDrawReceipt", sceneBaseDrawJson(sceneBase))
      speciesTextObservation?.let { visibleText ->
        screenshotReceipt
          .put("speciesNameDrawObserved", true)
          .put("speciesNameDrawTimestampNs", visibleText.drawTimestampNs)
          .put("speciesNameFrameCommitTimestampNs", visibleText.frameCommitTimestampNs)
          .put("speciesNameDrawBoundsPx", JSONArray().apply {
            put(visibleText.boundsOnScreen.left)
            put(visibleText.boundsOnScreen.top)
            put(visibleText.boundsOnScreen.right)
            put(visibleText.boundsOnScreen.bottom)
          })
          .put("speciesNameDrawStatusRectPx", JSONArray().apply {
            put(visibleText.statusRectOnScreen.left)
            put(visibleText.statusRectOnScreen.top)
            put(visibleText.statusRectOnScreen.right)
            put(visibleText.statusRectOnScreen.bottom)
          })
          .put("speciesUiStateAtScreenshotRequest", speciesUiStateAtScreenshotRequest)
      }
      if (composeFrameCommitTimestampNs > 0L) {
        screenshotReceipt
          .put("presentationReceiptTimestampNs", presentationReceiptTimestampNs)
          .put("composeFrameCommitTimestampNs", composeFrameCommitTimestampNs)
          .put("composeFrameCommitWaitMs", (SystemClock.elapsedRealtimeNanos() - frameCommitWaitStartedNs) / 1_000_000L)
          .put("composeFrameCommitObserved", true)
      }
      if (contourReceiptTimestampNs > 0L) {
        screenshotReceipt
          .put("contourDrawReceiptTimestampNs", contourReceiptTimestampNs)
          .put("contourPostReceiptFrameCommitObserved", composeFrameCommitTimestampNs > contourReceiptTimestampNs)
          .put("contourCaptureEvidence", "REAL_DRAW_RECEIPT_AND_NATIVE_UIAUTOMATION_PIXELS")
      }
      var contourCaptureDelayFailure: String? = null
      receipt.optJSONObject("contourProgressReceipt")?.let { contourReceipt ->
        val eventTimestampNs = contourReceiptTimestampNs
        if (eventTimestampNs > 0L) {
          val delayMs = ((screenshotRequestTimestampNs - eventTimestampNs).coerceAtLeast(0L) / 1_000_000L)
          screenshotReceipt.put("contourReceiptToScreenshotRequestDelayMs", delayMs)
          if (delayMs > MAX_CONTOUR_CAPTURE_DELAY_MS) {
            contourCaptureDelayFailure =
              "$stage screenshot request lagged its actual contour draw receipt by ${delayMs}ms"
          }
        }
      }
      val copyFinished = CountDownLatch(1)
      val screenshotCaptureReturned = CountDownLatch(1)
      val copyFailure = AtomicReference<Throwable?>()
      screenshotCopyTasks += ScreenshotCopyTask(stage, screenshotCaptureReturned, copyFinished, copyFailure)
      Thread({
        var capturedScreenshotBitmap: Bitmap? = null
        try {
          if (stage == "R02_RESULT_HANDOFF") {
            check(resultHandoffTimestampNs > 0L) { "$stage has no Result Handoff receipt timestamp" }
            val resultActionsPresentation = awaitResultActionsFrameCommit(
              stage,
              receiptIdentity,
              resultHandoffTimestampNs,
            )
            val committedState = state()
            val committedHandoff = checkNotNull(committedState.resultHandoffReceipt) {
              "$stage lost the Result Handoff receipt before the committed result page was captured"
            }
            check(committedHandoff.frameTimestampNs == resultHandoffTimestampNs &&
              committedHandoff.identity == committedState.activeContourGateIdentity
            ) { "$stage committed page no longer matches the active Result Handoff identity" }
            screenshotReceipt
              .put("resultActionsDrawTimestampNs", resultActionsPresentation.drawTimestampNs)
              .put("resultActionsFrameCommitTimestampNs", resultActionsPresentation.frameCommitTimestampNs)
              .put("resultActionsBoundsPx", JSONArray().apply {
                put(resultActionsPresentation.boundsPx.leftPx)
                put(resultActionsPresentation.boundsPx.topPx)
                put(resultActionsPresentation.boundsPx.rightPx)
                put(resultActionsPresentation.boundsPx.bottomPx)
              })
              .put("resultActionsFrameCommitObserved", true)
            val resultActionsSettleUntilNs =
              resultActionsPresentation.frameCommitTimestampNs + RESULT_ACTIONS_SCREENSHOT_SETTLE_NS
            while (SystemClock.elapsedRealtimeNanos() < resultActionsSettleUntilNs) {
              check(state().resultHandoffReceipt?.frameTimestampNs == resultHandoffTimestampNs) {
                "$stage lost the Result Handoff before native capture of the committed Result Actions"
              }
              SystemClock.sleep(SPECIES_TEXT_POLL_INTERVAL_MS)
            }
            screenshotRequestTimestampNs = SystemClock.elapsedRealtimeNanos()
            screenshotReceipt
              .put("screenshotRequestTimestampNs", screenshotRequestTimestampNs)
          }
          val screenshotCaptureStartedTimestampNs = SystemClock.elapsedRealtimeNanos()
          if (stage == "R02_RESULT_HANDOFF") {
            check(screenshotCaptureStartedTimestampNs >=
              screenshotReceipt.optLong("resultActionsFrameCommitTimestampNs", Long.MAX_VALUE) + RESULT_ACTIONS_SCREENSHOT_SETTLE_NS
            ) { "$stage native capture started before the settled committed Result Actions frame" }
          }
          screenshotReceipt.put("screenshotCaptureStartedTimestampNs", screenshotCaptureStartedTimestampNs)
          val screenshotBitmap = requireNotNull(instrumentation.uiAutomation.takeScreenshot()) {
            "UiAutomation returned no native display image at $stage"
          }
          capturedScreenshotBitmap = screenshotBitmap
          val screenshotCaptureReturnedTimestampNs = SystemClock.elapsedRealtimeNanos()
          screenshotReceipt
            .put("screenshotTimestampNs", screenshotCaptureStartedTimestampNs)
            .put("screenshotCaptureReturnedTimestampNs", screenshotCaptureReturnedTimestampNs)
            .put(
              "screenshotCaptureRequestToStartMs",
              (screenshotCaptureStartedTimestampNs - screenshotRequestTimestampNs) / 1_000_000L,
            )
            .put(
              "screenshotCaptureLatencyMs",
              (screenshotCaptureReturnedTimestampNs - screenshotCaptureStartedTimestampNs) / 1_000_000L,
            )
          screenshotCaptureReturned.countDown()
          if (contourReceiptTimestampNs > 0L) {
            val captureStartDelayMs =
              ((screenshotCaptureStartedTimestampNs - contourReceiptTimestampNs).coerceAtLeast(0L) / 1_000_000L)
            screenshotReceipt.put("contourReceiptToScreenshotCaptureStartDelayMs", captureStartDelayMs)
            if (captureStartDelayMs > MAX_CONTOUR_CAPTURE_DELAY_MS) {
              copyFailure.compareAndSet(
                null,
                AssertionError("$stage native screenshot capture started ${captureStartDelayMs}ms after its contour draw receipt"),
              )
            }
          }
          FileOutputStream(screenshotFile).use { output ->
            check(screenshotBitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
              "UiAutomation could not encode the native screenshot at $stage"
            }
          }
          val screenshotCopyCompletedTimestampNs = SystemClock.elapsedRealtimeNanos()
          check(screenshotFile.length() > PNG_SIGNATURE.size) { "Native screenshot returned an empty image at $stage" }
          val screenshotSignature = ByteArray(PNG_SIGNATURE.size)
          screenshotFile.inputStream().use { input ->
            check(input.read(screenshotSignature) == PNG_SIGNATURE.size) { "Truncated native screenshot at $stage" }
          }
          check(screenshotSignature.contentEquals(PNG_SIGNATURE)) { "Native screenshot is not PNG at $stage" }
          screenshotReceipt.put("screenshotCopyCompletedTimestampNs", screenshotCopyCompletedTimestampNs)
          Log.i(TAG, "VISUAL_CAPTURE_COMPLETED stage=$stage screenshotFrameId=${sceneBase.frameId} " +
            "captureStartedTimestampNs=$screenshotCaptureStartedTimestampNs " +
            "captureReturnedTimestampNs=$screenshotCaptureReturnedTimestampNs " +
            "copyCompletedTimestampNs=$screenshotCopyCompletedTimestampNs")
        } catch (copyError: Throwable) {
          copyFailure.compareAndSet(null, copyError)
          Log.e(TAG, "Native screenshot capture/encoding failed at $stage", copyError)
        } finally {
          capturedScreenshotBitmap?.recycle()
          screenshotCaptureReturned.countDown()
          copyFinished.countDown()
        }
      }, "api36-screenshot-$stage").apply {
        isDaemon = true
        start()
      }
      checkpoints += VisualCheckpoint(stage, screenshotFile, screenshotReceipt)
      checkpointStages += stage
      screenshotCapturedThisIteration = true
      Log.i(TAG, "VISUAL_CAPTURE_DISPATCHED stage=$stage screenshotFrameId=${sceneBase.frameId} timestampNs=$screenshotRequestTimestampNs")
      contourCaptureDelayFailure?.let { throw AssertionError(it) }
      if (stage == "R02_RESULT_HANDOFF") resultHandoffCapturedAtMs = SystemClock.elapsedRealtime()
      return true
    }

    fun collectContourProgress(current: com.yujian.fishmasklab.app.FishMaskUiState) {
      val nowMs = SystemClock.elapsedRealtime()
      val contourGate = current.activeContourGateIdentity ?: lastKnownContourGate
      if (contourGate != pendingContourGate) {
        pendingContourMilestones.clear()
        pendingContourGate = contourGate
      }
      if (contourGate != null && contourProgressStages.size < 4 && nowMs >= nextContourBreadcrumbPollAtMs) {
        nextContourBreadcrumbPollAtMs = nowMs + CONTOUR_BREADCRUMB_POLL_INTERVAL_MS
        val events = RuntimeBreadcrumbStore.snapshotRecentJsonl().lineSequence()
          .filter(String::isNotBlank)
          .mapNotNull { line -> runCatching { JSONObject(line) }.getOrNull() }
          .filter { it.optString("event") == "CONTOUR_DRAW_PROGRESS_RECEIPT" }
          .sortedBy { it.optLong("eventSequence", 0L) }
        for (event in events) {
          val sequence = event.optLong("eventSequence", 0L)
          if (sequence <= lastScannedProgressSequence) continue
          lastScannedProgressSequence = maxOf(lastScannedProgressSequence, sequence)
          val metrics = event.optJSONObject("metrics") ?: continue
          val progress = metrics.optInt("milestonePercent", milestoneFromStatus(event.optString("status")))
          if (progress !in CONTOUR_PROGRESS_MILESTONES) continue
          val gate = contourGate
          if (event.optString("sessionId") != gate.sessionId ||
            event.optString("hostInstanceId") != gate.hostInstanceId ||
            event.optLong("contextEpoch") != gate.contextEpoch ||
            event.optLong("photoGenerationId") != gate.photoGenerationId ||
            event.optLong("taskId") != gate.taskId ||
            event.optLong("replayToken") != gate.replayToken ||
            event.optLong("layoutRevision") != gate.layoutRevision ||
            metrics.optString("drawIdentity") != gate.drawIdentity
          ) continue
          val drawnProgress = metrics.optDouble("drawnProgress", Double.NaN)
          val maximumProgress = MAX_DRAWN_PROGRESS_BY_MILESTONE[progress] ?: 1.0
          check(drawnProgress.isFinite() && drawnProgress >= progress / 100.0 && drawnProgress <= maximumProgress) {
            "Contour milestone $progress% was not drawn at a distinct visible progress: $drawnProgress " +
              "(frame=${metrics.optLong("frameId")})"
          }
          val stage = "C${progress.toString().padStart(2, '0')}_DRAW_PROGRESS"
          if (stage in checkpointStages) {
            contourProgressStages += progress
            lastProgressSequence = maxOf(lastProgressSequence, sequence)
            continue
          }
          if (progress !in pendingContourMilestones) {
            pendingContourMilestones[progress] = PendingContourMilestone(progress, sequence, gate, event)
          }
        }
      }

      // Give real contour milestones first use of the screenshot slot. A queued receipt must not
      // wait behind KF03 or result screenshots while the live contour continues to advance.
      if (current.visualRuntimeStatus != null && !screenshotCapturedThisIteration && pendingContourMilestones.isNotEmpty()) {
        val pending = pendingContourMilestones.values.minByOrNull { it.eventSequence }
        if (pending != null) {
          val stage = "C${pending.progress.toString().padStart(2, '0')}_DRAW_PROGRESS"
          if (stage in checkpointStages) {
            contourProgressStages += pending.progress
            lastProgressSequence = maxOf(lastProgressSequence, pending.eventSequence)
            pendingContourMilestones.remove(pending.progress)
          } else if (capture(
              stage,
              current,
              JSONObject()
                .put("identity", gateIdentityJson(pending.identity))
                .put("contourProgressReceipt", pending.event),
            )
          ) {
            contourProgressStages += pending.progress
            lastProgressSequence = maxOf(lastProgressSequence, pending.eventSequence)
            pendingContourMilestones.remove(pending.progress)
            Log.i(
              TAG,
              "VISUAL_CONTOUR_PROGRESS_CAPTURED percent=${pending.progress} " +
                "eventSequence=${pending.eventSequence}",
            )
          }
        }
      }
    }

    try {
      scenario.onActivity { activity ->
        frameCommitTracker.attach(activity.window.decorView)
        viewModel = ViewModelProvider(activity)[FishMaskViewModel::class.java]
        viewModel!!.onPhotoPicked(Uri.fromFile(fixture))
      }
      val deadlineMs = SystemClock.elapsedRealtime() + FLOW_TIMEOUT_MS
      while (SystemClock.elapsedRealtime() < deadlineMs) {
        screenshotCapturedThisIteration = false
        val current = state()
        val status = current.visualRuntimeStatus
        current.activeContourGateIdentity?.let { lastKnownContourGate = it }
        if (current.pipelineState == PipelineState.ERROR) {
          throw AssertionError("Production recognition failed: ${current.errorReason} ${current.diagnosticDetail}")
        }

        collectContourProgress(current)

        if (status != null) {
          val sceneBase = status.sceneBaseDrawReceipt
          val photoDraw = status.photoDrawReceipt
          val orbEnergy = status.orbEnergyOutputReceipt
          val contact = status.photoEnergyContactReceipt
          if (sceneBase != null && photoDraw != null && orbEnergy != null && contact?.contactEventObserved == true) {
            val frameIdentity = identityJson(sceneBase.identity)
            assertSameIdentity(frameIdentity, identityJson(photoDraw.identity), "KF01 photo draw")
            assertSameIdentity(frameIdentity, identityJson(orbEnergy.identity), "KF01 Orb energy")
            assertSameIdentity(frameIdentity, identityJson(contact.identity), "KF01 photo contact")
            capture(
              "KF01_ORB_CONTACT",
              current,
              JSONObject()
                .put("identity", frameIdentity)
                .put("sceneBaseFrameId", sceneBase.frameId)
                .put("photoDraw", photoDrawJson(photoDraw))
                .put("orbEnergyOutputFrameId", orbEnergy.energyFrameId)
                .put("photoEnergyContact", photoContactJson(contact)),
            )
          }

          val perimeterSequence = status.perimeterFlowSequenceReceipt
          if (perimeterSequence != null && status.perimeterFlowDrawReceipt != null) {
            capture(
              "KF02_PERIMETER_COMPLETE",
              current,
              JSONObject()
                .put("identity", identityJson(perimeterSequence.identity))
                .put("perimeterFlowSequence", perimeterSequenceJson(perimeterSequence))
                .put("perimeterDraw", perimeterDrawJson(requireNotNull(status.perimeterFlowDrawReceipt))),
            )
          }

          val perimeterDraw = status.perimeterFlowDrawReceipt
          if (perimeterDraw != null && "KF02_PERIMETER_COMPLETE" in checkpointStages) {
            val sampleNowMs = SystemClock.elapsedRealtime()
            if (lastPerimeterFlowFrameId == 0L) {
              // Start the motion series after the full-cover receipt; KF03 frames must represent
              // later actual GL draws rather than reusing KF02's completion draw.
              lastPerimeterFlowFrameId = perimeterDraw.frameId
              lastPerimeterFlowTimeSec = perimeterDraw.flowTimeSec
              nextPerimeterFrameSampleAtMs = sampleNowMs + FLOW_SAMPLE_INTERVAL_MS
            } else if (sampleNowMs >= nextPerimeterFrameSampleAtMs &&
              perimeterDraw.frameId > lastPerimeterFlowFrameId &&
              perimeterDraw.flowTimeSec > lastPerimeterFlowTimeSec
            ) {
              val sample = (1..3).firstOrNull { "KF03_A_FLOW_$it" !in checkpointStages }
              if (sample != null) {
                // UiAutomation can return the same compositor buffer when native captures overlap.
                // Wait for all earlier screenshot calls only while a motion sample is still needed,
                // then read the current GL receipt so the sample uses a later submitted frame.
                // Once KF03 is complete, leave the loop free to observe time-sensitive contour
                // milestones while prior screenshot calls finish asynchronously.
                awaitPreviousScreenshotCaptures()
                val refreshedState = state()
                val refreshedPerimeterDraw = refreshedState.visualRuntimeStatus?.perimeterFlowDrawReceipt
                if (refreshedPerimeterDraw == null ||
                  refreshedPerimeterDraw.frameId <= lastPerimeterFlowFrameId ||
                  refreshedPerimeterDraw.flowTimeSec <= lastPerimeterFlowTimeSec
                ) {
                  SystemClock.sleep(POLL_INTERVAL_MS)
                  continue
                }
                if (capture(
                    "KF03_A_FLOW_$sample",
                    refreshedState,
                    JSONObject()
                      .put("identity", identityJson(refreshedPerimeterDraw.identity))
                      .put("perimeterDraw", perimeterDrawJson(refreshedPerimeterDraw)),
                  )
                ) {
                  lastPerimeterFlowFrameId = refreshedPerimeterDraw.frameId
                  lastPerimeterFlowTimeSec = refreshedPerimeterDraw.flowTimeSec
                  nextPerimeterFrameSampleAtMs = SystemClock.elapsedRealtime() + FLOW_SAMPLE_INTERVAL_MS
                }
              }
            }
          }

          status.fishEnergyBranchDrawReceipt?.let { branchDraw ->
            capture(
              "KF03_B_BRANCH_ACTIVE",
              current,
              JSONObject().put("identity", branchIdentityJson(branchDraw)).put("branchDraw", branchDrawJson(branchDraw)),
            )
          }
          if (current.contourIdentity != null && current.fishBranchArrivalIdentity == current.contourIdentity) {
            val branchDraw = status.fishEnergyBranchDrawReceipt
            if (branchDraw?.arrivedAtRealAnchor == true) {
              capture(
                "KF04_BRANCH_ARRIVAL",
                current,
                JSONObject().put("identity", branchIdentityJson(branchDraw)).put("branchDraw", branchDrawJson(branchDraw)),
              )
            }
          }

          current.contourStabilityReceipt?.let { receipt ->
            capture(
              "S01_STABILITY_1000MS",
              current,
              JSONObject()
                .put("identity", gateIdentityJson(receipt.identity))
                .put("stableStartNs", receipt.stableStartNs)
                .put("stableEndNs", receipt.stableEndNs)
                .put("durationNs", receipt.durationNs)
                .put("frameCount", receipt.frameCount),
            )
          }
          current.speciesRevealReceipt?.let { receipt ->
            capture(
              "R01_SPECIES_REVEAL",
              current,
              JSONObject()
                .put("identity", gateIdentityJson(receipt.identity))
                .put("classifierStatus", receipt.classifierStatus.name)
                .put("speciesKey", receipt.speciesKey)
                .put("displayNameZh", receipt.displayNameZh)
                .put("timestampNs", receipt.timestampNs),
            )
          }
          current.resultHandoffReceipt?.let { receipt ->
            capture(
              "R02_RESULT_HANDOFF",
              current,
              JSONObject()
                .put("identity", gateIdentityJson(receipt.identity))
                .put("frameTimestampNs", receipt.frameTimestampNs),
            )
          }
        }

        if (SystemClock.elapsedRealtime() >= nextHeartbeatAtMs) {
          val heartbeatStatus = current.visualRuntimeStatus
          val moduleStates = JSONObject().apply {
            heartbeatStatus?.moduleStatuses?.toSortedMap()?.forEach { (name, moduleStatus) ->
              put(name, JSONObject()
                .put("state", moduleStatus.state.name)
                .put("failureCode", moduleStatus.failureCode ?: JSONObject.NULL)
                .put("failureMessage", moduleStatus.failureMessage ?: JSONObject.NULL))
            }
          }
          val runtimeSnapshot = JSONObject()
            .put("pipelineState", current.pipelineState.name)
            .put("pipelineError", current.errorReason ?: JSONObject.NULL)
            .put("diagnosticDetail", current.diagnosticDetail ?: JSONObject.NULL)
            .put("photoGenerationId", current.photoGenerationId)
            .put("taskId", current.taskId)
            .put("contourIdentity", current.contourIdentity ?: JSONObject.NULL)
            .put("fishBranchArrivalIdentity", current.fishBranchArrivalIdentity ?: JSONObject.NULL)
            .put("activeContourGateIdentity", current.activeContourGateIdentity?.let(::gateIdentityJson) ?: JSONObject.NULL)
            .put("contourDrawComplete", current.contourDrawComplete)
            .put("contourStable", current.contourStable)
            .put("speciesReveal", current.speciesRevealReceipt?.displayNameZh ?: JSONObject.NULL)
            .put("resultHandoff", current.resultHandoffReceipt != null)
            .put("perimeterMotionFramesCaptured", (1..3).count { "KF03_A_FLOW_$it" in checkpointStages })
            .put("lastPerimeterMotionFrameId", lastPerimeterFlowFrameId.takeIf { it > 0L } ?: JSONObject.NULL)
            .put("lastPerimeterMotionFlowTimeSec", lastPerimeterFlowTimeSec.takeIf { it.isFinite() } ?: JSONObject.NULL)
          if (heartbeatStatus != null) {
            runtimeSnapshot
              .put("runtimeIdentity", runtimeIdentity(heartbeatStatus))
              .put("runtimeReady", heartbeatStatus.isReady)
              .put("runtimePlaying", heartbeatStatus.isPlaying)
              .put("runtimeError", heartbeatStatus.errorMessage ?: JSONObject.NULL)
              .put("failureModule", heartbeatStatus.failureModule ?: JSONObject.NULL)
              .put("failureCode", heartbeatStatus.failureCode ?: JSONObject.NULL)
              .put("orbReadiness", JSONObject()
                .put("baseReady", heartbeatStatus.orbReadiness.baseReady)
                .put("volumeUploaded", heartbeatStatus.orbReadiness.volumeUploaded)
                .put("volumeDrawn", heartbeatStatus.orbReadiness.volumeDrawn)
                .put("compositeReady", heartbeatStatus.orbReadiness.compositeReady)
                .put("fullOrbReady", heartbeatStatus.orbReadiness.fullOrbReady))
              .put("sceneBaseFrameId", heartbeatStatus.sceneBaseDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("photoDrawFrameId", heartbeatStatus.photoDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("refractionFrameId", heartbeatStatus.photoRefractionSnapshotReceipt?.frameId ?: JSONObject.NULL)
              .put("orbEnergyFrameId", heartbeatStatus.orbEnergyOutputReceipt?.energyFrameId ?: JSONObject.NULL)
              .put("photoContactFrameId", heartbeatStatus.photoEnergyContactReceipt?.frameId ?: JSONObject.NULL)
              .put("perimeterFrameId", heartbeatStatus.perimeterFlowDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("perimeterProgress", heartbeatStatus.perimeterFlowDrawReceipt?.let { draw ->
                JSONObject()
                  .put("leftProgress", draw.leftProgress)
                  .put("rightProgress", draw.rightProgress)
                  .put("flowTimeSec", draw.flowTimeSec)
                  .put("frameId", draw.frameId)
              } ?: JSONObject.NULL)
              .put("perimeterSequence", heartbeatStatus.perimeterFlowSequenceReceipt?.let(::perimeterSequenceJson)
                ?: JSONObject.NULL)
              .put("branchDrawFrameId", heartbeatStatus.fishEnergyBranchDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("branchGateState", heartbeatStatus.branchGateState)
              .put("moduleStates", moduleStates)
          }
          android.util.Log.i(
            TAG,
            "VISUAL_FLOW_PROGRESS capturedStages=${checkpointStages.sorted()} snapshot=$runtimeSnapshot",
          )
          nextHeartbeatAtMs = SystemClock.elapsedRealtime() + HEARTBEAT_INTERVAL_MS
        }

        if ("R02_RESULT_HANDOFF" in checkpointStages) {
          val allPerimeterMotionFramesCaptured = (1..3).all { "KF03_A_FLOW_$it" in checkpointStages }
          val allContourProgressStagesCaptured = contourProgressStages.containsAll(CONTOUR_PROGRESS_MILESTONES)
          if (allPerimeterMotionFramesCaptured && allContourProgressStagesCaptured) break
          val waitAfterHandoffMs = SystemClock.elapsedRealtime() - resultHandoffCapturedAtMs
          if (resultHandoffCapturedAtMs > 0L && !allPerimeterMotionFramesCaptured &&
            waitAfterHandoffMs >= POST_HANDOFF_FLOW_SAMPLE_TIMEOUT_MS
          ) {
            val draw = state().visualRuntimeStatus?.perimeterFlowDrawReceipt
            throw AssertionError(
              "Result Handoff was captured, but only " +
                "${(1..3).count { "KF03_A_FLOW_$it" in checkpointStages }} of 3 distinct perimeter motion frames were captured " +
                "within ${POST_HANDOFF_FLOW_SAMPLE_TIMEOUT_MS}ms; latest draw frame=${draw?.frameId}, " +
                "flowTime=${draw?.flowTimeSec}, last sampled frame=$lastPerimeterFlowFrameId, " +
                "last sampled flowTime=$lastPerimeterFlowTimeSec"
            )
          }
          if (resultHandoffCapturedAtMs > 0L && !allContourProgressStagesCaptured &&
            waitAfterHandoffMs >= POST_HANDOFF_CONTOUR_EVIDENCE_TIMEOUT_MS
          ) {
            val missing = CONTOUR_PROGRESS_MILESTONES - contourProgressStages
            throw AssertionError(
              "Result Handoff was captured, but receipt-triggered contour screenshots are still missing " +
                "$missing after ${POST_HANDOFF_CONTOUR_EVIDENCE_TIMEOUT_MS}ms; " +
                "last scanned contour event sequence=$lastScannedProgressSequence, " +
                "last captured sequence=$lastProgressSequence, active gate=${state().activeContourGateIdentity != null}"
            )
          }
        }
        SystemClock.sleep(POLL_INTERVAL_MS)
      }

      awaitScreenshotCopies()
      assertTrue("The production flow did not reach RESULT HANDOFF", "R02_RESULT_HANDOFF" in checkpointStages)
      assertEquals(PipelineState.RESULT, state().pipelineState)
      assertTrue("A real Chinese species result was not revealed", state().speciesRevealReceipt?.displayNameZh
        ?.any { it.code in 0x4E00..0x9FFF } == true)
      assertTrue("Contour progress screenshot receipts are incomplete",
        contourProgressStages.containsAll(CONTOUR_PROGRESS_MILESTONES))
      assertTrue("At least three real perimeter motion frames were not captured",
        (1..3).all { "KF03_A_FLOW_$it" in checkpointStages })
      val requiredStages = setOf(
        "KF01_ORB_CONTACT", "KF02_PERIMETER_COMPLETE", "KF03_A_FLOW_1", "KF03_A_FLOW_2", "KF03_A_FLOW_3",
        "KF03_B_BRANCH_ACTIVE", "KF04_BRANCH_ARRIVAL", "C25_DRAW_PROGRESS", "C50_DRAW_PROGRESS",
        "C75_DRAW_PROGRESS", "C100_DRAW_PROGRESS", "S01_STABILITY_1000MS", "R01_SPECIES_REVEAL",
        "R02_RESULT_HANDOFF",
      )
      assertTrue("Receipt-triggered evidence stages are missing: ${requiredStages - checkpointStages}",
        checkpointStages.containsAll(requiredStages))

      val vm = checkNotNull(viewModel)
      vm.exportDiagnosticLogs(Uri.fromFile(diagnosticZip))
      val exportDeadlineMs = SystemClock.elapsedRealtime() + DIAGNOSTIC_EXPORT_TIMEOUT_MS
      while (SystemClock.elapsedRealtime() < exportDeadlineMs && state().diagnosticExportMessage == null) {
        SystemClock.sleep(100L)
      }
      val exportMessage = state().diagnosticExportMessage.orEmpty()
      assertTrue("Diagnostic ZIP export failed: $exportMessage", diagnosticZip.isFile && diagnosticZip.length() > 0L)

      val fullFlow = JSONObject()
      java.util.zip.ZipFile(diagnosticZip).use { zip ->
        val entry = checkNotNull(zip.getEntry("full_flow_receipts.json"))
        fullFlow.put("chain", JSONObject(zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) }))
        val breadcrumbs = zip.getEntry("runtime_breadcrumbs.jsonl")
        if (breadcrumbs != null) {
          fullFlow.put("runtimeBreadcrumbs", zip.getInputStream(breadcrumbs).use { it.readBytes().toString(Charsets.UTF_8) })
        }
      }
      validateFullFlowChain(fullFlow.getJSONObject("chain"))
      val finalState = state()
      val finalStatus = requireNotNull(finalState.visualRuntimeStatus)
      assertSameIdentity(checkNotNull(flowIdentity), runtimeIdentity(finalStatus), "Final GL runtime")
      val screenshotSize = checkpoints.firstOrNull()?.let { screenshotDimensions(it.screenshot) } ?: (0 to 0)
      val screenshotWidth = screenshotSize.first
      val screenshotHeight = screenshotSize.second
      val downloadedDiagnostic = publishFileToDownloads(target, diagnosticZip, "fish-mask-api36-full-flow.zip", "application/zip")
      val flowChain = fullFlow.getJSONObject("chain")
      val report = JSONObject()
        .put("status", "PASS")
        .put("executionMode", "MAIN_ACTIVITY_PRODUCTION_PIPELINE")
        .put("gitBuildSha", BuildConfig.GIT_BUILD_SHA)
        .put("applicationId", target.packageName)
        .put("androidApi", Build.VERSION.SDK_INT)
        .put("deviceModel", Build.MODEL)
        .put("deviceFingerprint", Build.FINGERPRINT)
        .put("fixtureId", FIXTURE_ID)
        .put("fixtureSha256", FIXTURE_SHA256)
        .put("receiptStatus", flowChain.optString("status"))
        .put("terminalStateReached", true)
        .put("pipelineState", finalState.pipelineState.name)
        .put("resultHandoffPresented", finalState.resultHandoffReceipt != null)
        .put("classifierStatus", finalState.speciesRevealReceipt?.classifierStatus?.name ?: "NOT_CAPTURED")
        .put("speciesKey", finalState.speciesRevealReceipt?.speciesKey ?: JSONObject.NULL)
        .put("displayNameZh", finalState.speciesRevealReceipt?.displayNameZh ?: JSONObject.NULL)
        .put("diagnosticZipExported", diagnosticZip.isFile && diagnosticZip.length() > 0L)
        .put("diagnosticZipPublishedToDownloads", downloadedDiagnostic != null)
        .put("diagnosticZipDownloadsPath", "Download/FishMaskApi36/fish-mask-api36-full-flow.zip")
        .put("diagnosticZipPath", "files/api36_visual_full_resolution/full_flow_diagnostics.zip")
        .put("diagnosticZipBytes", diagnosticZip.length())
        .put("diagnosticZipSha256", sha256(diagnosticZip.readBytes()))
        .put("contourProgressScreenshotPercents", JSONArray().apply {
          contourProgressStages.sorted().forEach { put(it) }
        })
        .put("lastContourEventSequence", lastProgressSequence)
        .put("lastScannedContourEventSequence", lastScannedProgressSequence)
        .put("screenshotWidthPx", screenshotWidth)
        .put("screenshotHeightPx", screenshotHeight)
        .put("gpuVendor", finalStatus.gpuVendor)
        .put("gpuRenderer", finalStatus.gpuRenderer)
        .put("glesVersion", finalStatus.glesVersion)
        .put("runtimeIdentity", runtimeIdentity(finalStatus))
        .put("sceneLayout", latestSceneLayoutMetrics())
        .put("receiptChain", flowChain)
        .put("screenshots", JSONArray().apply {
          checkpoints.forEach { item ->
            put(JSONObject()
              .put("stage", item.stage)
              .put("file", item.screenshot.name)
              .put("timestampMonoNs", item.screenshotTimestampNs)
              .put("receipt", item.receipt))
          }
        })
      reportFile.writeText(report.toString(2) + "\n")
      publishFileToDownloads(target, reportFile, "fish-mask-api36-visual-report.json", "application/json")
      createVisualEvidenceZip(evidenceDirectory, visualZip)
      publishFileToDownloads(target, visualZip, "fish-mask-api36-visual-evidence.zip", "application/zip")
      Log.i(TAG, "API36_VISUAL_FULL_RESOLUTION ${report}")
    } catch (caught: Throwable) {
      failure = caught
      runCatching { awaitScreenshotCopies() }
      runCatching {
        viewModel?.exportDiagnosticLogs(Uri.fromFile(diagnosticZip))
        val exportDeadlineMs = SystemClock.elapsedRealtime() + DIAGNOSTIC_EXPORT_TIMEOUT_MS
        while (SystemClock.elapsedRealtime() < exportDeadlineMs &&
          viewModel?.uiState?.value?.diagnosticExportMessage == null
        ) {
          SystemClock.sleep(100L)
        }
      }
      val partial = JSONObject()
        .put("status", "FAIL")
        .put("gitBuildSha", BuildConfig.GIT_BUILD_SHA)
        .put("androidApi", Build.VERSION.SDK_INT)
        .put("deviceModel", Build.MODEL)
        .put("fixtureId", FIXTURE_ID)
        .put("fixtureSha256", FIXTURE_SHA256)
        .put("capturedStages", JSONArray().apply { checkpointStages.forEach { put(it) } })
        .put("screenshots", JSONArray().apply {
          checkpoints.forEach { item ->
            put(JSONObject()
              .put("stage", item.stage)
              .put("file", item.screenshot.name)
              .put("timestampMonoNs", item.screenshotTimestampNs)
              .put("receipt", item.receipt))
          }
        })
        .put("contourProgressScreenshotPercents", JSONArray().apply {
          contourProgressStages.sorted().forEach { put(it) }
        })
        .put("lastContourEventSequence", lastProgressSequence)
        .put("lastScannedContourEventSequence", lastScannedProgressSequence)
        .put("diagnosticZip", diagnosticZip.takeIf { it.isFile }?.name)
        .put("diagnosticZipSha256", diagnosticZip.takeIf { it.isFile }?.let { sha256(it.readBytes()) })
        .put("failureType", caught.javaClass.name)
        .put("failureMessage", caught.message ?: "")
      runCatching {
        val failedState = state()
        partial
          .put("pipelineState", failedState.pipelineState.name)
          .put("pipelineError", failedState.errorReason ?: JSONObject.NULL)
          .put("diagnosticDetail", failedState.diagnosticDetail ?: JSONObject.NULL)
          .put("photoGenerationId", failedState.photoGenerationId)
          .put("taskId", failedState.taskId)
          .put("contourIdentity", failedState.contourIdentity ?: JSONObject.NULL)
          .put("fishBranchArrivalIdentity", failedState.fishBranchArrivalIdentity ?: JSONObject.NULL)
          .put("contourDrawComplete", failedState.contourDrawComplete)
          .put("contourStable", failedState.contourStable)
          .put("speciesReveal", failedState.speciesRevealReceipt?.displayNameZh ?: JSONObject.NULL)
          .put("resultHandoff", failedState.resultHandoffReceipt != null)
          .put("runtimeStatus", failedState.visualRuntimeStatus?.let { failedStatus ->
            JSONObject()
              .put("identity", runtimeIdentity(failedStatus))
              .put("isReady", failedStatus.isReady)
              .put("isPlaying", failedStatus.isPlaying)
              .put("errorMessage", failedStatus.errorMessage ?: JSONObject.NULL)
              .put("failureModule", failedStatus.failureModule ?: JSONObject.NULL)
              .put("failureCode", failedStatus.failureCode ?: JSONObject.NULL)
              .put("orbReadiness", JSONObject()
                .put("baseReady", failedStatus.orbReadiness.baseReady)
                .put("volumeUploaded", failedStatus.orbReadiness.volumeUploaded)
                .put("volumeDrawn", failedStatus.orbReadiness.volumeDrawn)
                .put("compositeReady", failedStatus.orbReadiness.compositeReady)
                .put("fullOrbReady", failedStatus.orbReadiness.fullOrbReady))
              .put("sceneBaseFrameId", failedStatus.sceneBaseDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("photoDrawFrameId", failedStatus.photoDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("refractionFrameId", failedStatus.photoRefractionSnapshotReceipt?.frameId ?: JSONObject.NULL)
              .put("orbEnergyFrameId", failedStatus.orbEnergyOutputReceipt?.energyFrameId ?: JSONObject.NULL)
              .put("photoContactFrameId", failedStatus.photoEnergyContactReceipt?.frameId ?: JSONObject.NULL)
              .put("perimeterFrameId", failedStatus.perimeterFlowDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("perimeterProgress", failedStatus.perimeterFlowDrawReceipt?.let { draw ->
                JSONObject()
                  .put("leftProgress", draw.leftProgress)
                  .put("rightProgress", draw.rightProgress)
                  .put("flowTimeSec", draw.flowTimeSec)
                  .put("frameId", draw.frameId)
              } ?: JSONObject.NULL)
              .put("perimeterSequence", failedStatus.perimeterFlowSequenceReceipt?.let(::perimeterSequenceJson)
                ?: JSONObject.NULL)
              .put("branchDrawFrameId", failedStatus.fishEnergyBranchDrawReceipt?.frameId ?: JSONObject.NULL)
              .put("branchGateState", failedStatus.branchGateState)
              .put("moduleStates", JSONObject().apply {
                failedStatus.moduleStatuses.toSortedMap().forEach { (name, moduleStatus) ->
                  put(name, JSONObject()
                    .put("state", moduleStatus.state.name)
                    .put("failureCode", moduleStatus.failureCode ?: JSONObject.NULL)
                    .put("failureMessage", moduleStatus.failureMessage ?: JSONObject.NULL))
                }
              })
          } ?: JSONObject.NULL)
          .put("runtimeIdentity", failedState.visualRuntimeStatus?.let(::runtimeIdentity) ?: JSONObject.NULL)
          .put("sceneLayout", latestSceneLayoutMetrics())
        evidenceDirectory.resolve("runtime_breadcrumbs.jsonl")
          .writeText(RuntimeBreadcrumbStore.snapshotJsonl())
      }
      reportFile.writeText(partial.toString(2) + "\n")
      runCatching { createVisualEvidenceZip(evidenceDirectory, visualZip) }
      runCatching { publishFileToDownloads(target, diagnosticZip, "fish-mask-api36-full-flow.zip", "application/zip") }
      runCatching { publishFileToDownloads(target, reportFile, "fish-mask-api36-visual-report.json", "application/json") }
      runCatching { publishFileToDownloads(target, visualZip, "fish-mask-api36-visual-evidence.zip", "application/zip") }
      Log.i(TAG, "API36_VISUAL_PARTIAL $partial")
      throw caught
    } finally {
      val scenarioCloseStatus = closeScenarioBounded(scenario)
      if (reportFile.isFile) {
        runCatching {
          val finalReport = JSONObject(reportFile.readText())
            .put("activityScenarioCloseStatus", scenarioCloseStatus)
          reportFile.writeText(finalReport.toString(2) + "\n")
          if (visualZip.parentFile?.isDirectory == true) createVisualEvidenceZip(evidenceDirectory, visualZip)
          publishFileToDownloads(target, reportFile, "fish-mask-api36-visual-report.json", "application/json")
          publishFileToDownloads(target, visualZip, "fish-mask-api36-visual-evidence.zip", "application/zip")
        }.onFailure { Log.e(TAG, "Unable to finalize evidence after ActivityScenario cleanup", it) }
      }
      fixture.delete()
      if (failure != null) android.util.Log.e(TAG, "Visual evidence capture failed", failure)
    }
  }

  private fun runtimeIdentity(status: Tab2WaterWorldRuntimeStatus) = JSONObject()
    .put("sessionId", status.sessionId)
    .put("hostInstanceId", status.hostInstanceId)
    .put("contextEpoch", status.glContextEpoch)
    .put("photoGenerationId", status.photoGenerationId)
    .put("taskId", status.taskId)
    .put("replayToken", status.replayToken)
    .put("layoutRevision", status.layoutRevision)

  private fun closeScenarioBounded(
    scenario: ActivityScenario<MainActivity>,
  ): String {
    val closeFinished = CountDownLatch(1)
    val closeFailure = AtomicReference<Throwable?>()
    Thread({
      try {
        scenario.close()
      } catch (failure: Throwable) {
        closeFailure.set(failure)
      } finally {
        closeFinished.countDown()
      }
    }, "api36-activity-scenario-close").apply {
      isDaemon = true
      start()
    }

    val closed = try {
      closeFinished.await(SCENARIO_CLOSE_TIMEOUT_MS, TimeUnit.MILLISECONDS)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
      false
    }
    if (closed) {
      val failure = closeFailure.get()
      return if (failure == null) {
        "CLOSED"
      } else {
        Log.e(TAG, "ActivityScenario.close failed", failure)
        "CLOSE_FAILED_${failure.javaClass.simpleName}"
      }
    }

    Log.e(TAG, "ActivityScenario.close exceeded ${SCENARIO_CLOSE_TIMEOUT_MS}ms; leaving emulator teardown to the runner")
    return "CLOSE_TIMEOUT_RUNNER_TEARDOWN"
  }

  private fun identityJson(identity: com.yujian.fishmasklab.integration.orb.task.OrbReceiptIdentity) = JSONObject()
    .put("sessionId", identity.sessionId)
    .put("hostInstanceId", identity.hostInstanceId)
    .put("contextEpoch", identity.contextEpoch)
    .put("photoGenerationId", identity.photoGenerationId)
    .put("taskId", identity.taskId)
    .put("replayToken", identity.replayToken)
    .put("layoutRevision", identity.layoutRevision)

  private fun gateIdentityJson(identity: com.yujian.fishmasklab.renderer.ContourGateIdentity) = JSONObject()
    .put("sessionId", identity.sessionId)
    .put("hostInstanceId", identity.hostInstanceId)
    .put("contextEpoch", identity.contextEpoch)
    .put("photoGenerationId", identity.photoGenerationId)
    .put("taskId", identity.taskId)
    .put("replayToken", identity.replayToken)
    .put("layoutRevision", identity.layoutRevision)
    .put("contourIdentity", identity.contourIdentity)
    .put("drawIdentity", identity.drawIdentity)

  private fun branchIdentityJson(receipt: com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt) = JSONObject()
    .put("sessionId", receipt.sessionId)
    .put("hostInstanceId", receipt.hostInstanceId)
    .put("contextEpoch", receipt.contextEpoch)
    .put("photoGenerationId", receipt.photoGenerationId)
    .put("taskId", receipt.taskId)
    .put("replayToken", receipt.replayToken)
    .put("layoutRevision", receipt.layoutRevision)

  private fun photoDrawJson(receipt: com.yujian.fishmasklab.integration.orb.task.PhotoDrawReceipt) = JSONObject()
    .put("identity", identityJson(receipt.identity))
    .put("frameId", receipt.frameId)
    .put("textureId", receipt.textureId)
    .put("sourceWidthPx", receipt.sourceWidthPx)
    .put("sourceHeightPx", receipt.sourceHeightPx)
    .put("drawCalls", receipt.drawCalls)
    .put("glError", receipt.glError)

  private fun photoContactJson(receipt: com.yujian.fishmasklab.integration.orb.task.PhotoEnergyContactReceipt) = JSONObject()
    .put("identity", identityJson(receipt.identity))
    .put("frameId", receipt.frameId)
    .put("photoDrawFrameId", receipt.photoDrawFrameId)
    .put("perimeterDrawFrameId", receipt.perimeterDrawFrameId)
    .put("endpointErrorPx", receipt.endpointErrorPx)
    .put("contactEventObserved", receipt.contactEventObserved)
    .put("perimeterContactHighlightCount", receipt.perimeterContactHighlightCount)
    .put("perimeterContactDrawCalls", receipt.perimeterContactDrawCalls)
    .put("drawCalls", receipt.drawCalls)
    .put("timestampNs", receipt.timestampNs)
    .put("glError", receipt.glError)
    .put("refractionSnapshot", JSONObject()
      .put("identity", identityJson(receipt.refractionSnapshot.identity))
      .put("frameId", receipt.refractionSnapshot.frameId)
      .put("sourcePhotoDrawFrameId", receipt.refractionSnapshot.sourcePhotoDrawFrameId)
      .put("sourceFramebufferId", receipt.refractionSnapshot.sourceFramebufferId)
      .put("textureId", receipt.refractionSnapshot.textureId)
      .put("framebufferId", receipt.refractionSnapshot.framebufferId)
      .put("widthPx", receipt.refractionSnapshot.widthPx)
      .put("heightPx", receipt.refractionSnapshot.heightPx)
      .put("timestampNs", receipt.refractionSnapshot.timestampNs)
      .put("framebufferComplete", receipt.refractionSnapshot.framebufferComplete)
      .put("textureValid", receipt.refractionSnapshot.textureValid)
      .put("framebufferValid", receipt.refractionSnapshot.framebufferValid)
      .put("glError", receipt.refractionSnapshot.glError))

  private fun perimeterSequenceJson(receipt: com.yujian.fishmasklab.integration.orb.task.PerimeterFlowSequenceReceipt) = JSONObject()
    .put("identity", identityJson(receipt.identity))
    .put("firstFrameId", receipt.firstFrameId)
    .put("lastFrameId", receipt.lastFrameId)
    .put("frameCount", receipt.frameCount)
    .put("durationNs", receipt.durationNs)
    .put("flowTimeStartSec", receipt.flowTimeStartSec)
    .put("flowTimeEndSec", receipt.flowTimeEndSec)
    .put("activeLayerIds", JSONArray(receipt.activeLayerIds.toList()))

  private fun perimeterDrawJson(receipt: com.yujian.fishmasklab.integration.orb.task.PerimeterFlowDrawReceipt) = JSONObject()
    .put("identity", identityJson(receipt.identity))
    .put("frameId", receipt.frameId)
    .put("flowTimeSec", receipt.flowTimeSec)
    .put("leftProgress", receipt.leftProgress)
    .put("rightProgress", receipt.rightProgress)
    .put("l4PerimeterDropletCount", receipt.l4PerimeterDropletCount)
    .put("layerDrawCalls", JSONObject().apply { receipt.layerDrawCalls.forEach { (layer, count) -> put(layer, count) } })
    .put("contactHighlightCount", receipt.contactHighlightCount)
    .put("l4DrawCalls", receipt.l4DrawCalls)
    .put("usedV2Material", receipt.usedV2Material)
    .put("refractionTextureId", receipt.refractionTextureId)
    .put("coverageComplete", receipt.coverageComplete)
    .put("independentMeshIds", JSONArray(receipt.independentMeshIds.sorted()))
    .put("geometryFingerprints", JSONObject().apply {
      receipt.geometryFingerprints.toSortedMap().forEach { (assetId, fingerprint) -> put(assetId, fingerprint) }
    })
    .put("glError", receipt.glError)

  private fun branchDrawJson(receipt: com.yujian.fishmasklab.integration.orb.task.FishEnergyBranchDrawReceipt) = JSONObject()
    .put("identity", branchIdentityJson(receipt))
    .put("branchId", receipt.branchId)
    .put("contourIdentity", receipt.contourIdentity)
    .put("frameId", receipt.frameId)
    .put("drawTimestampNs", receipt.drawTimestampNs)
    .put("branchProgress", receipt.branchProgress)
    .put("anchorErrorPx", receipt.anchorErrorPx)
    .put("drawCalls", receipt.drawCalls)
    .put("layerDrawCalls", JSONObject().apply { receipt.layerDrawCalls.forEach { (layer, count) -> put(layer, count) } })
    .put("arrivalSparkDrawn", receipt.arrivalSparkDrawn)
    .put("tessellationSegments", receipt.tessellationSegments)
    .put("arrivedAtRealAnchor", receipt.arrivedAtRealAnchor)
    .put("receiptSchemaVersion", receipt.receiptSchemaVersion)
    .put("motionPhase", receipt.motionPhase.name)
    .put("renderProgress", receipt.renderProgress)
    .put("dropletDrawCount", receipt.dropletDrawCount)
    .put("glError", receipt.glError)

  private fun sceneBaseDrawJson(receipt: com.yujian.fishmasklab.integration.orb.task.RecognitionSceneBaseDrawReceipt) = JSONObject()
    .put("identity", identityJson(receipt.identity))
    .put("frameId", receipt.frameId)
    .put("timestampNs", receipt.timestampNs)
    .put("drawCalls", receipt.backgroundDrawReceipt.drawCalls + receipt.orbVolumeDrawReceipt.drawCalls + receipt.orbCompositeDrawReceipt.drawCalls)
    .put("glError", maxOf(
      receipt.backgroundDrawReceipt.glError,
      receipt.orbVolumeDrawReceipt.glError,
      receipt.orbCompositeDrawReceipt.glError,
    ))
    .put("backgroundFrameId", receipt.backgroundDrawReceipt.frameId)
    .put("orbVolumeFrameId", receipt.orbVolumeDrawReceipt.frameId)
    .put("orbCompositeFrameId", receipt.orbCompositeDrawReceipt.frameId)

  private fun stageReceiptFrameId(receipt: JSONObject): Long {
    val candidates = listOf(
      receipt.optLong("sceneBaseFrameId"),
      receipt.optJSONObject("photoDraw")?.optLong("frameId") ?: 0L,
      receipt.optJSONObject("photoEnergyContact")?.optLong("frameId") ?: 0L,
      receipt.optJSONObject("perimeterDraw")?.optLong("frameId") ?: 0L,
      receipt.optJSONObject("branchDraw")?.optLong("frameId") ?: 0L,
      receipt.optJSONObject("contourProgressReceipt")?.optJSONObject("metrics")?.optLong("frameId") ?: 0L,
    )
    return candidates.firstOrNull { it > 0L } ?: 0L
  }

  private fun milestoneFromStatus(status: String): Int =
    Regex("DRAWN_(25|50|75|100)_PERCENT").find(status)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: -1

  private fun latestSceneLayoutMetrics(): JSONObject {
    RuntimeBreadcrumbStore.snapshotJsonl().lineSequence().filter(String::isNotBlank).forEachReversed { line ->
      val event = runCatching { JSONObject(line) }.getOrNull() ?: return@forEachReversed
      if (event.optString("event") == "RECOGNITION_SCENE_LAYOUT_READY") {
        return event.optJSONObject("metrics") ?: JSONObject()
      }
    }
    return JSONObject()
  }

  private fun currentStatusRectOnScreen(current: com.yujian.fishmasklab.app.FishMaskUiState): Rect? {
    val status = current.visualRuntimeStatus ?: return null
    val hostInstanceId = current.visualHostInstanceId ?: return null
    if (status.layoutRevision <= 0L || status.hostInstanceId != hostInstanceId) return null

    val matchingLayout = RuntimeBreadcrumbStore.snapshotJsonl()
      .lineSequence()
      .filter(String::isNotBlank)
      .toList()
      .asReversed()
      .firstNotNullOfOrNull { line ->
        val event = runCatching { JSONObject(line) }.getOrNull() ?: return@firstNotNullOfOrNull null
        event.takeIf {
          it.optString("event") == "RECOGNITION_SCENE_LAYOUT_READY" &&
            it.optString("status") == "READY" &&
            it.optString("hostInstanceId") == hostInstanceId &&
            it.optLong("photoGenerationId", -1L) == current.photoGenerationId &&
            it.optLong("taskId", -1L) == current.taskId &&
            it.optLong("layoutRevision", -1L) == status.layoutRevision &&
            it.optLong("replayToken", -1L) == current.replayToken.toLong()
        }
      } ?: return null

    val values = matchingLayout.optJSONObject("metrics")?.optJSONArray("statusRectPx") ?: return null
    check(values.length() == 4) { "Current RecognitionScene layout has malformed statusRectPx" }
    val rect = (0 until 4).map { values.getDouble(it) }
    check(rect.all(Double::isFinite) && rect[2] > rect[0] && rect[3] > rect[1]) {
      "Current RecognitionScene statusRectPx is invalid"
    }
    return Rect(
      floor(rect[0]).toInt(),
      floor(rect[1]).toInt(),
      ceil(rect[2]).toInt(),
      ceil(rect[3]).toInt(),
    )
  }

  private fun validateFullFlowChain(flow: JSONObject) {
    assertEquals("FULL_FLOW_CHAIN_CAPTURED", flow.optString("status"))
    assertTrue(flow.optBoolean("currentRuntimeIdentityMatches"))
    val identity = flow.getJSONObject("identity")
    for (field in IDENTITY_FIELDS) assertTrue("Missing identity $field", identity.has(field))
    assertTrue(identity.getString("sessionId").isNotBlank())
    assertTrue(identity.getString("hostInstanceId").isNotBlank())
    assertTrue(identity.getLong("contextEpoch") > 0L)
    val energy = flow.getJSONObject("orbEnergyAndPerimeter")
    val energyIdentity = energy.getJSONObject("identity")
    assertSameIdentity(identity, energyIdentity, "Orb/perimeter")
    assertTrue(energy.getJSONObject("orbReadiness").optBoolean("fullOrbReady"))
    assertTrue(energy.getJSONObject("orbEnergyOutputReceipt").optInt("drawCalls") > 0)
    val photoContact = energy.getJSONObject("photoEnergyContactReceipt")
    assertTrue(photoContact.optBoolean("contactEventObserved"))
    assertEquals(photoContact.optLong("frameId"), photoContact.optLong("photoDrawFrameId"))
    assertEquals(photoContact.optLong("frameId"), photoContact.optLong("perimeterDrawFrameId"))
    assertTrue(photoContact.optInt("perimeterContactHighlightCount") > 0)
    assertTrue(photoContact.optInt("perimeterContactDrawCalls") > 0)
    val refraction = photoContact.getJSONObject("refractionSnapshot")
    assertSameIdentity(identity, refraction.getJSONObject("identity"), "Photo refraction")
    assertEquals(photoContact.optLong("frameId"), refraction.optLong("frameId"))
    assertEquals(photoContact.optLong("frameId"), refraction.optLong("sourcePhotoDrawFrameId"))
    assertEquals(0, refraction.optInt("sourceFramebufferId"))
    assertTrue(refraction.optInt("textureId") > 0)
    assertTrue(refraction.optInt("framebufferId") > 0)
    assertTrue(refraction.optInt("widthPx") > 0 && refraction.optInt("heightPx") > 0)
    assertTrue(refraction.optBoolean("framebufferComplete"))
    assertTrue(refraction.optBoolean("textureValid"))
    assertTrue(refraction.optBoolean("framebufferValid"))
    assertEquals(0, refraction.optInt("glError"))
    assertTrue(energy.getJSONObject("perimeterFlowSequenceReceipt").optInt("frameCount") >= 24)
    assertEquals("REAL_BRANCH_ARRIVED", flow.getJSONObject("fishBranch").optString("status"))
    assertTrue(flow.getJSONObject("contourDraw").optBoolean("accepted"))
    assertTrue(flow.getJSONObject("contourStability").optLong("durationNs") >= 1_000_000_000L)
    assertTrue(flow.getJSONObject("speciesReveal").optBoolean("accepted"))
    val presentation = flow.getJSONObject("speciesRevealPresentation")
    assertTrue("Chinese species Text was not drawn in the status region", presentation.optBoolean("accepted"))
    assertSameIdentity(identity, presentation.getJSONObject("identity"), "Chinese species Text draw")
    assertTrue(presentation.optString("displayText").contains("黑鱼"))
    assertTrue(flow.getJSONObject("resultHandoff").optBoolean("accepted"))
    val speciesRevealTimestampNs = flow.getJSONObject("speciesReveal").optLong("timestampNs", 0L)
    val speciesTextFrameCommitTimestampNs = presentation.optLong("frameCommitTimestampNs", 0L)
    val resultHandoffTimestampNs = flow.getJSONObject("resultHandoff").optLong("frameTimestampNs", 0L)
    assertTrue(
      "Committed Chinese species Text was not visibly held for one second before Result Handoff",
      speciesTextFrameCommitTimestampNs > presentation.optLong("timestampNs", 0L) &&
        isSpeciesRevealDwellSatisfied(
          speciesRevealTimestampNs,
          speciesTextFrameCommitTimestampNs,
          resultHandoffTimestampNs,
        ),
    )
  }

  private fun assertSameIdentity(expected: JSONObject, actual: JSONObject, label: String) {
    IDENTITY_FIELDS.forEach { field ->
      assertTrue("$label is missing $field", actual.has(field))
      assertEquals("$label $field mismatch", expected.get(field).toString(), actual.get(field).toString())
    }
  }

  private fun createVisualEvidenceZip(directory: File, zip: File) {
    ZipOutputStream(FileOutputStream(zip)).use { output ->
      directory.listFiles()?.filter { it.isFile && it != zip }?.sortedBy(File::getName)?.forEach { file ->
        output.putNextEntry(ZipEntry(file.name))
        file.inputStream().use { it.copyTo(output) }
        output.closeEntry()
      }
    }
  }

  private fun publishFileToDownloads(context: android.content.Context, source: File, displayName: String, mimeType: String): Uri? {
    val existingUris = mutableListOf<Uri>()
    context.contentResolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      arrayOf(MediaStore.MediaColumns._ID),
      "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
      arrayOf(displayName),
      null,
    )?.use { cursor ->
      val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
      while (cursor.moveToNext()) {
        existingUris += android.content.ContentUris.withAppendedId(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI,
          cursor.getLong(idColumn),
        )
      }
    }
    existingUris.forEach { context.contentResolver.delete(it, null, null) }

    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
      put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
      put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/FishMaskApi36")
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
    return try {
      val stream = context.contentResolver.openOutputStream(uri, "w") ?: error("Downloads output is unavailable")
      stream.use { output -> source.inputStream().use { it.copyTo(output) } }
      val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      check(context.contentResolver.update(uri, published, null, null) == 1)
      uri
    } catch (_: Throwable) {
      context.contentResolver.delete(uri, null, null)
      null
    }
  }

  private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes)
    .joinToString("") { "%02x".format(it) }

  private fun screenshotDimensions(file: File): Pair<Int, Int> {
    val bitmap = requireNotNull(android.graphics.BitmapFactory.decodeFile(file.absolutePath)) {
      "Unable to read native-resolution screenshot ${file.name}"
    }
    return try {
      bitmap.width to bitmap.height
    } finally {
      bitmap.recycle()
    }
  }

  private inline fun Sequence<String>.forEachReversed(action: (String) -> Unit) {
    toList().asReversed().forEach(action)
  }

  companion object {
    const val EVIDENCE_DIRECTORY = "api36_visual_full_resolution"
    private const val TAG = "FishMaskVisualAPI36"
    private const val FIXTURE_ID = "preset_snakehead"
    private const val FIXTURE_NAME = "preset_snakehead.jpg"
    private const val FIXTURE_SHA256 = "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269"
    private const val FLOW_TIMEOUT_MS = 15 * 60 * 1000L
    private const val FLOW_SAMPLE_INTERVAL_MS = 500L
    private const val POST_HANDOFF_FLOW_SAMPLE_TIMEOUT_MS = 15_000L
    private const val POST_HANDOFF_CONTOUR_EVIDENCE_TIMEOUT_MS = 45_000L
    private const val SCENARIO_CLOSE_TIMEOUT_MS = 10_000L
    private const val POLL_INTERVAL_MS = 80L
    private const val CONTOUR_BREADCRUMB_POLL_INTERVAL_MS = 50L
    private const val MAX_CONTOUR_CAPTURE_DELAY_MS = 1_500L
    private const val FRAME_COMMIT_TIMEOUT_MS = 2_500L
    private const val CONTOUR_FRAME_COMMIT_PROBE_MS = 100L
    private const val SPECIES_TEXT_PRESENTATION_TIMEOUT_MS = 5_000L
    private const val SPECIES_TEXT_POLL_INTERVAL_MS = 16L
    private const val SPECIES_SCREENSHOT_SETTLE_NS = 100_000_000L
    private const val RESULT_ACTIONS_SCREENSHOT_SETTLE_NS = 100_000_000L
    private const val SPECIES_SCREENSHOT_POLL_INTERVAL_MS = 16L
    private const val SCREENSHOT_COPY_TIMEOUT_MS = 45_000L
    private const val SCREENSHOT_CAPTURE_TIMEOUT_MS = 10_000L
    private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
    private const val HEARTBEAT_INTERVAL_MS = 15_000L
    private const val DIAGNOSTIC_EXPORT_TIMEOUT_MS = 120_000L
    private val IDENTITY_FIELDS = listOf(
      "sessionId", "hostInstanceId", "contextEpoch", "photoGenerationId", "taskId", "replayToken", "layoutRevision",
    )
    private val CONTOUR_PROGRESS_MILESTONES = setOf(25, 50, 75, 100)
    private val MAX_DRAWN_PROGRESS_BY_MILESTONE = mapOf(
      25 to 0.45,
      50 to 0.65,
      75 to 0.90,
      100 to 1.0,
    )
  }
}
