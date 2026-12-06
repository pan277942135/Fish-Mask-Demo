package com.yujian.fishmasklab.runtime

import android.content.ContentValues
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.BuildConfig
import com.example.MainActivity
import com.yujian.fishmasklab.app.FishMaskUiState
import com.yujian.fishmasklab.app.FishMaskViewModel
import com.yujian.fishmasklab.app.LoadedFishPhoto
import com.yujian.fishmasklab.app.ExifPhotoLoader
import com.yujian.fishmasklab.domain.PipelineState
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipFile
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Real Android ONNX YOLOX detection followed by official native TFLite inference. */
@RunWith(AndroidJUnit4::class)
class FishClassifierFourPhotoInstrumentationTest {
  private data class Fixture(val id: String, val filename: String, val sha256: String)

  @Test
  fun allFourFrozenPhotosRunRealYoloxAndOfficialTfliteClassifier() = runBlocking {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val targetContext: Context = instrumentation.targetContext
    val fixtureContext = instrumentation.context
    val fixtures = listOf(
      Fixture("preset_fish", "preset_fish.jpg", "4f0bda4d423239352ccc6f453ec7c02349203929e9ffde15cb547c6572bb7933"),
      Fixture("preset_catfish", "preset_catfish.jpg", "386bb6ac75cade6043c7b2a3cb965d779c7ca96efe703db9d1120a097d8ed763"),
      Fixture("preset_snakehead", "preset_snakehead.jpg", "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269"),
      Fixture("fish_crop", "fish_crop.jpg", "fb4470a4ec1e330c312adc7c13220b75e80a1891ce612dc424df553ad635cf6a"),
    )
    val results = JSONArray()
    var detectedCount = 0
    var classifiedCount = 0
    val reportFile = File(targetContext.filesDir, "fish_classifier_regression/four_photo_results.json")
    reportFile.parentFile?.mkdirs()
    val detector = YoloxFishDetector(targetContext)
    val classifier = FishSpeciesClassifier(targetContext)
    var reportPublishedToDownloads = false

    try {
      assertTrue("Real YOLOX session must load", detector.ensureLoaded())
      val modelInfos = coroutineScope {
        List(4) { async(Dispatchers.Default) { classifier.ensureReady() } }.awaitAll()
      }
      val modelInfo = modelInfos.first()
      assertTrue(modelInfos.all { it.modelSha256 == FishClassifierAssetAudit.MODEL_SHA256 })
      assertEquals(1, classifier.sessionCreateCount)
      assertEquals(15, modelInfo.classes.size)
      assertEquals(listOf(1, 3, 224, 224), modelInfo.inputShape)
      assertEquals(listOf(1, 15), modelInfo.outputShape)

      for (fixture in fixtures) {
        val record = JSONObject().put("fixtureId", fixture.id).put("filename", fixture.filename)
        var photo: LoadedFishPhoto? = null
        try {
          val fixtureBytes = fixtureContext.assets.open(fixture.filename).use { it.readBytes() }
          val fixtureSha = sha256(fixtureBytes)
          record.put("fixtureSha256", fixtureSha)
          check(fixtureSha == fixture.sha256) { "Frozen fixture SHA mismatch: ${fixture.id}=$fixtureSha" }
          val photoFile = File.createTempFile("fish_classifier_${fixture.id}_", ".jpg", targetContext.cacheDir)
          photoFile.writeBytes(fixtureBytes)
          val loadStartNs = SystemClock.elapsedRealtimeNanos()
          val loaded = ExifPhotoLoader.loadFromFileAndDeleteTemp(photoFile, loadStartNs)
          photo = loaded
          record.put("displayWidth", loaded.displayBitmap.width).put("displayHeight", loaded.displayBitmap.height)

          val detection = detector.detectDetailed(loaded.displayBitmap, loaded.mapper)
          record.put("yoloxDurationMs", detection.totalDurationMs)
          record.put("rawCandidateCount", detection.rawCandidateCount)
          record.put("postNmsCandidateCount", detection.postNmsCandidateCount)
          val fish = detection.detection
          if (fish == null) {
            record.put("status", "NO_DETECTION")
            results.put(record)
            Log.e(TAG, "FISH_CLASSIFIER_FIXTURE_RESULT ${record}")
            continue
          }
          detectedCount++
          record.put("detectionConfidence", fish.confidence)
            .put("detectionBox", JSONArray().put(fish.box.x1).put(fish.box.y1).put(fish.box.x2).put(fish.box.y2))

          val classifyStartNs = SystemClock.elapsedRealtimeNanos()
          val classified = classifier.classify(loaded.displayBitmap, fish.box, loaded.mapper)
          val elapsedMs = (SystemClock.elapsedRealtimeNanos() - classifyStartNs).coerceAtLeast(0L) / 1_000_000L
          assertEquals(FishClassifierAssetAudit.MODEL_SHA256, classified.modelSha256)
          assertEquals(15, classified.logits.size)
          assertEquals(15, classified.probabilities.size)
          assertEquals(3, classified.top3.size)
          assertTrue(classified.logits.all(Float::isFinite))
          assertTrue(classified.probabilities.all { it.isFinite() && it in 0f..1f })
          assertEquals(1f, classified.probabilities.sum(), 1e-5f)
          assertNotNull(classified.top1)
          assertTrue(classified.top3.all { it.displayNameZh.isNotBlank() })
          classifiedCount++
          record.put("status", classified.status.name)
            .put("modelSha256", classified.modelSha256)
            .put("crop", JSONArray().put(classified.cropRect.left).put(classified.cropRect.top)
              .put(classified.cropRect.right).put(classified.cropRect.bottom))
            .put("classifierDurationMs", classified.latencyMs)
            .put("endToEndClassifierMs", elapsedMs)
            .put("top1", candidateJson(classified.top3[0]))
            .put("top2", candidateJson(classified.top3[1]))
            .put("top3", candidateJson(classified.top3[2]))
            .put("logits", floatArrayJson(classified.logits))
            .put("probabilities", floatArrayJson(classified.probabilities))
            .put("displayBitmapAliveAfterInference", !loaded.displayBitmap.isRecycled)
          results.put(record)
          Log.i(TAG, "FISH_CLASSIFIER_FIXTURE_RESULT ${record}")
        } catch (failure: Throwable) {
          record.put("status", "ERROR")
            .put("error", failure.message ?: failure.javaClass.simpleName)
          results.put(record)
          Log.e(TAG, "FISH_CLASSIFIER_FIXTURE_RESULT ${record}", failure)
        } finally {
          photo?.let { loadedPhoto ->
            if (!loadedPhoto.displayBitmap.isRecycled) loadedPhoto.displayBitmap.recycle()
            if (loadedPhoto.workBitmap !== loadedPhoto.displayBitmap && !loadedPhoto.workBitmap.isRecycled) {
              loadedPhoto.workBitmap.recycle()
            }
          }
        }
      }
    } finally {
      reportFile.writeText(
        JSONObject().put("modelSha256", FishClassifierAssetAudit.MODEL_SHA256)
          .put("expectedFixtureCount", fixtures.size)
          .put("detectedCount", detectedCount)
          .put("classifiedCount", classifiedCount)
          .put("results", results)
          .toString(2),
      )
      reportPublishedToDownloads = runCatching {
        publishFileToDownloads(
          context = targetContext,
          source = reportFile,
          displayName = "fish-mask-api36-four-photo-results.json",
          mimeType = "application/json",
        )
        true
      }.getOrDefault(false)
      runCatching { classifier.closeAndAwait() }
      detector.close()
    }

    assertTrue("Four-photo results were not persisted to emulator Downloads", reportPublishedToDownloads)
    assertEquals("Every frozen real photo must yield a real YOLOX box", fixtures.size, detectedCount)
    assertEquals("Every real YOLOX detection must be classified by TFLite", fixtures.size, classifiedCount)
  }

  @Test
  fun classifierInferenceStartsFromDetectionReadyBeforeSlimSamPreprocessing() = runBlocking<Unit> {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val targetContext = instrumentation.targetContext
    val fixtureBytes = instrumentation.context.assets.open("preset_fish.jpg").use { it.readBytes() }
    val expectedSha = "4f0bda4d423239352ccc6f453ec7c02349203929e9ffde15cb547c6572bb7933"
    assertEquals(expectedSha, sha256(fixtureBytes))
    val photoFile = File.createTempFile("fish_classifier_parallel_", ".jpg", targetContext.cacheDir)
    photoFile.writeBytes(fixtureBytes)
    val loaded: LoadedFishPhoto = ExifPhotoLoader.loadFromFileAndDeleteTemp(photoFile)
    val detector = YoloxFishDetector(targetContext)
    val segmenter = SlimSamSegmenter(targetContext)
    val coordinator = RecognitionPipelineCoordinator(detector, segmenter)
    val classifier = FishSpeciesClassifier(targetContext)
    val generationId = 77_021L
    val detectionCallbackNs = AtomicLong(0L)
    val samPreprocessNs = CompletableDeferred<Long>()
    val classifierResult = CompletableDeferred<FishClassifierResult>()
    val classifierScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    var classifierJob: Job? = null
    try {
      assertTrue(detector.ensureLoaded())
      classifier.ensureReady()
      val taskId = coordinator.startRecognition(
        photoGenerationId = generationId,
        workBitmap = loaded.workBitmap,
        samBitmap = loaded.displayBitmap,
        mapper = loaded.mapper,
        onDetectionReady = { _, _, detection ->
          detectionCallbackNs.set(SystemClock.elapsedRealtimeNanos())
          classifierJob = classifierScope.launch {
            runCatching {
              classifier.classify(loaded.displayBitmap, detection.box, loaded.mapper)
            }.onSuccess { classifierResult.complete(it) }
              .onFailure { classifierResult.completeExceptionally(it) }
          }
        },
        onSlimSamPreprocessingStarted = { timestampNs ->
          samPreprocessNs.complete(timestampNs)
        },
      )
      assertTrue("Recognition task should be accepted", taskId > 0L)
      val realClassifierResult = withTimeout(45_000L) { classifierResult.await() }
      val realSamPreprocessNs = withTimeout(90_000L) { samPreprocessNs.await() }
      assertTrue("Detection Ready callback must run before SlimSAM preprocess", detectionCallbackNs.get() in 1L until realSamPreprocessNs)
      assertTrue(
        "TFLite inference must begin before SlimSAM preprocessing starts",
        realClassifierResult.inferenceStartNs < realSamPreprocessNs,
      )
      assertEquals(15, realClassifierResult.logits.size)
      Log.i(
        TAG,
        "FISH_CLASSIFIER_PARALLEL_TIMELINE callbackNs=${detectionCallbackNs.get()} " +
          "classifierInferenceStartNs=${realClassifierResult.inferenceStartNs} " +
          "classifierInferenceEndNs=${realClassifierResult.inferenceEndNs} " +
          "slimSamPreprocessNs=$realSamPreprocessNs",
      )
    } finally {
      classifierJob?.cancelAndJoin()
      classifierScope.coroutineContext[Job]?.cancel()
      runCatching { coordinator.shutdown() }
      runCatching { classifier.closeAndAwait() }
      if (!loaded.displayBitmap.isRecycled) loaded.displayBitmap.recycle()
      if (loaded.workBitmap !== loaded.displayBitmap && !loaded.workBitmap.isRecycled) loaded.workBitmap.recycle()
    }
  }

  @Test
  fun productionMainActivityCompletesRealPhotoFlowAndExportsRuntimeReceipts() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val targetContext = instrumentation.targetContext
    val fixtureId = "preset_snakehead"
    val fixtureBytes = instrumentation.context.assets.open("$fixtureId.jpg").use { it.readBytes() }
    val expectedFixtureSha = "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269"
    assertEquals(expectedFixtureSha, sha256(fixtureBytes))

    val fixtureFile = File(targetContext.cacheDir, "fishmask_api36_${fixtureId}.jpg")
    fixtureFile.writeBytes(fixtureBytes)
    val evidenceDirectory = File(targetContext.filesDir, "api36_full_flow").apply { mkdirs() }
    val diagnosticZip = File(evidenceDirectory, "full_flow_diagnostics.zip")
    val runtimeReportFile = File(evidenceDirectory, "runtime_run_report.json")
    val interactionReportFile = File(evidenceDirectory, "recognition_session_regression.json")
    diagnosticZip.delete()
    runtimeReportFile.delete()
    interactionReportFile.delete()
    val scenario: ActivityScenario<MainActivity> = ActivityScenario.launch(MainActivity::class.java)
    var productionViewModel: FishMaskViewModel? = null

    try {
      scenario.onActivity { activity ->
        productionViewModel = ViewModelProvider(activity).get(FishMaskViewModel::class.java)
        productionViewModel!!.onPhotoPicked(Uri.fromFile(fixtureFile))
      }
      val viewModel = checkNotNull(productionViewModel) { "MainActivity did not expose its production ViewModel" }
      val flowStartedAtMs = SystemClock.elapsedRealtime()
      val flowDeadlineMs = flowStartedAtMs + FULL_FLOW_TIMEOUT_MS
      var nextProgressLogAtMs = flowStartedAtMs
      var reachedTerminalState = false
      while (SystemClock.elapsedRealtime() < flowDeadlineMs) {
        val state = viewModel.uiState.value
        val nowMs = SystemClock.elapsedRealtime()
        if (nowMs >= nextProgressLogAtMs) {
          val identity = state.activeContourGateIdentity
          val visualIdentity = state.visualRuntimeStatus
          Log.i(
            TAG,
            "API36_FLOW_PROGRESS elapsedMs=${nowMs - flowStartedAtMs} " +
              "pipeline=${state.pipelineState.name} taskId=${state.taskId} " +
              "photoGenerationId=${state.photoGenerationId} sessionId=${identity?.sessionId.orEmpty()} " +
              "runtimeSessionId=${visualIdentity?.sessionId.orEmpty()} mappedSessionId=${viewModel.currentRecognitionSessionId()} " +
              "runtimeHostId=${visualIdentity?.hostInstanceId.orEmpty()} runtimeContextEpoch=${visualIdentity?.glContextEpoch ?: 0L} " +
              "runtimeLayoutRevision=${visualIdentity?.layoutRevision ?: 0L} " +
              "runtimeReplayToken=${visualIdentity?.replayToken ?: -1L} " +
              "contour=${state.contourData != null} branch=${state.fishBranchArrivalIdentity.orEmpty()} " +
              "animationWindow=${state.animationWindowComplete} contourDraw=${state.contourDrawReceipt != null} " +
              "contourStable=${state.contourStabilityReceipt != null} classifier=${state.classifierStatus.name} " +
              "speciesReveal=${state.speciesRevealReceipt != null} resultHandoff=${state.resultHandoffReceipt != null} " +
              "resultActionsFrame=${state.resultActionsPresentationReceipt != null}",
          )
          nextProgressLogAtMs = nowMs + FLOW_PROGRESS_LOG_INTERVAL_MS
        }
        if (state.pipelineState == PipelineState.RESULT && state.resultHandoffReceipt != null &&
          state.resultActionsPresentationReceipt != null
        ) {
          reachedTerminalState = true
          break
        }
        if (state.pipelineState == PipelineState.ERROR) {
          reachedTerminalState = true
          break
        }
        Thread.sleep(200L)
      }

      viewModel.exportDiagnosticLogs(Uri.fromFile(diagnosticZip))
      val exportDeadlineMs = SystemClock.elapsedRealtime() + DIAGNOSTIC_EXPORT_TIMEOUT_MS
      while (SystemClock.elapsedRealtime() < exportDeadlineMs &&
        viewModel.uiState.value.diagnosticExportMessage == null
      ) {
        Thread.sleep(100L)
      }

      val state = viewModel.uiState.value
      val exportMessage = state.diagnosticExportMessage.orEmpty()
      val exportSucceeded = exportMessage.startsWith("诊断 ZIP 已导出：") &&
        diagnosticZip.isFile && diagnosticZip.length() > 0L
      var flowReceipts: JSONObject? = null
      if (exportSucceeded) {
        ZipFile(diagnosticZip).use { zip ->
          val entry = checkNotNull(zip.getEntry("full_flow_receipts.json")) {
            "Runtime diagnostic ZIP is missing full_flow_receipts.json"
          }
          flowReceipts = JSONObject(zip.getInputStream(entry).use { it.readBytes().toString(Charsets.UTF_8) })
        }
      }

      val downloadedDiagnosticZip = if (exportSucceeded) {
        publishFileToDownloads(
          context = targetContext,
          source = diagnosticZip,
          displayName = "fish-mask-api36-full-flow.zip",
          mimeType = "application/zip",
        )
      } else {
        null
      }
      val receiptStatus = flowReceipts?.optString("status", "MISSING") ?: "MISSING"
      val runtimeReport = JSONObject()
        .put("status", "FAIL")
        .put("executionMode", "MAIN_ACTIVITY_PRODUCTION_PIPELINE")
        .put("gitBuildSha", BuildConfig.GIT_BUILD_SHA)
        .put("applicationId", targetContext.packageName)
        .put("androidApi", Build.VERSION.SDK_INT)
        .put("deviceModel", Build.MODEL)
        .put("deviceFingerprint", Build.FINGERPRINT)
        .put("fixtureId", fixtureId)
        .put("fixtureSha256", expectedFixtureSha)
        .put("terminalStateReached", reachedTerminalState)
        .put("pipelineState", state.pipelineState.name)
        .put("resultHandoffPresented", state.resultHandoffReceipt != null)
        .put("resultActionsFrameCommitted", state.resultActionsPresentationReceipt != null)
        .put("classifierStatus", state.speciesRevealReceipt?.classifierStatus?.name ?: "NOT_CAPTURED")
        .put("speciesKey", state.speciesRevealReceipt?.speciesKey ?: JSONObject.NULL)
        .put("displayNameZh", state.speciesRevealReceipt?.displayNameZh ?: JSONObject.NULL)
        .put("speciesScore", state.speciesRevealReceipt?.score ?: JSONObject.NULL)
        .put("receiptStatus", receiptStatus)
        .put("diagnosticZipExported", exportSucceeded)
        .put("diagnosticZipPublishedToDownloads", downloadedDiagnosticZip != null)
        .put("diagnosticZipDownloadsPath", "Download/FishMaskApi36/fish-mask-api36-full-flow.zip")
        .put("diagnosticZipPath", "files/api36_full_flow/full_flow_diagnostics.zip")
        .put("diagnosticZipBytes", diagnosticZip.takeIf { it.isFile }?.length() ?: 0L)
        .put("diagnosticZipSha256", diagnosticZip.takeIf { it.isFile }?.let { sha256(it.readBytes()) } ?: JSONObject.NULL)
        .put("diagnosticExportMessage", exportMessage)
      runtimeReportFile.writeText(runtimeReport.toString(2) + "\n")

      assertTrue("The production pipeline did not reach RESULT or ERROR", reachedTerminalState)
      assertEquals("Production flow failed: ${state.errorReason} ${state.diagnosticDetail}", PipelineState.RESULT, state.pipelineState)
      assertTrue("The production result handoff receipt is missing", state.resultHandoffReceipt != null)
      assertTrue("The result actions were not drawn and frame-committed", state.resultActionsPresentationReceipt != null)
      assertTrue("The actual species result was not revealed in Chinese", state.speciesRevealReceipt?.displayNameZh
        ?.any { it.code in 0x4E00..0x9FFF } == true)
      assertTrue("The classifier did not produce a real successful species result", state.speciesRevealReceipt
        ?.classifierStatus?.let { it == FishClassificationStatus.SUCCESS || it == FishClassificationStatus.CONFIRM } == true)
      assertEquals("Real model result does not match the frozen snakehead fixture", "snakehead", state.speciesRevealReceipt?.speciesKey)
      assertEquals("Real Chinese species name does not match the frozen snakehead fixture", "黑鱼", state.speciesRevealReceipt?.displayNameZh)
      assertTrue("Diagnostic ZIP export failed: $exportMessage", exportSucceeded)
      assertNotNull("Diagnostic ZIP was not persisted to emulator Downloads", downloadedDiagnosticZip)
      assertEquals("The runtime receipt chain is incomplete", "FULL_FLOW_CHAIN_CAPTURED", receiptStatus)
      assertRuntimeReceiptChain(checkNotNull(flowReceipts))
      runtimeReport.put("status", "PASS")
      runtimeReportFile.writeText(runtimeReport.toString(2) + "\n")
      publishFileToDownloads(
        context = targetContext,
        source = runtimeReportFile,
        displayName = "fish-mask-api36-runtime-flow-report.json",
        mimeType = "application/json",
      )
      Log.i(TAG, "API36_FULL_FLOW_RECEIPTS_PASS session=${state.activeContourGateIdentity?.sessionId.orEmpty()}")
      val interactionRegression = runInteractionRegression(
        viewModel = viewModel,
        targetContext = targetContext,
        fixtureContext = instrumentation.context,
        firstPhotoState = state,
      )
      interactionReportFile.writeText(interactionRegression.toString(2) + "\n")
      runtimeReport.put("interactionRegression", interactionRegression)
      publishFileToDownloads(
        context = targetContext,
        source = interactionReportFile,
        displayName = "fish-mask-api36-session-regression.json",
        mimeType = "application/json",
      )
      runtimeReport.put("status", "PASS")
      runtimeReportFile.writeText(runtimeReport.toString(2) + "\n")
      publishFileToDownloads(
        context = targetContext,
        source = runtimeReportFile,
        displayName = "fish-mask-api36-runtime-report.json",
        mimeType = "application/json",
      )
      Log.i(TAG, "API36_PRODUCTION_FULL_FLOW ${runtimeReport}")
    } catch (failure: Throwable) {
      val failureReport = runCatching {
        if (runtimeReportFile.isFile) JSONObject(runtimeReportFile.readText()) else JSONObject()
      }.getOrDefault(JSONObject())
        .put("executionMode", "MAIN_ACTIVITY_PRODUCTION_PIPELINE")
        .put("gitBuildSha", BuildConfig.GIT_BUILD_SHA)
        .put("applicationId", targetContext.packageName)
        .put("androidApi", Build.VERSION.SDK_INT)
        .put("fixtureId", fixtureId)
        .put("fixtureSha256", expectedFixtureSha)
        .put("failureType", failure.javaClass.name)
        .put("failureMessage", failure.message ?: "")
      val fullFlowAlreadyPassed = failureReport.optString("receiptStatus") == "FULL_FLOW_CHAIN_CAPTURED" &&
        failureReport.optString("status") == "PASS"
      failureReport.put("status", if (fullFlowAlreadyPassed) "PASS" else "FAIL")
      if (fullFlowAlreadyPassed) {
        failureReport.put("interactionRegression", JSONObject()
          .put("status", "FAIL")
          .put("failureType", failure.javaClass.name)
          .put("failureMessage", failure.message ?: ""))
      }
      runtimeReportFile.writeText(failureReport.toString(2) + "\n")
      runCatching {
        publishFileToDownloads(
          context = targetContext,
          source = runtimeReportFile,
          displayName = "fish-mask-api36-runtime-report.json",
          mimeType = "application/json",
        )
      }
      Log.e(TAG, "API36 production full-flow instrumentation failed", failure)
      throw failure
    } finally {
      scenario.close()
      fixtureFile.delete()
    }
  }

  private fun runInteractionRegression(
    viewModel: FishMaskViewModel,
    targetContext: Context,
    fixtureContext: Context,
    firstPhotoState: FishMaskUiState,
  ): JSONObject {
    val sessions = JSONArray()
      .put(sessionRecord("photo_session_1", "preset_snakehead", firstPhotoState))
    val firstIdentity = checkNotNull(firstPhotoState.activeContourGateIdentity) {
      "First photo result has no current contour gate identity"
    }

    Log.i(TAG, "API36_INTERACTION replay request task=${firstIdentity.taskId} token=${firstIdentity.replayToken}")
    InstrumentationRegistry.getInstrumentation().runOnMainSync { viewModel.onReplayClicked() }
    val replayState = awaitSuccessfulResult(
      viewModel = viewModel,
      label = "replay",
      minimumReplayToken = firstPhotoState.replayToken + 1,
    )
    val replayIdentity = checkNotNull(replayState.activeContourGateIdentity) {
      "Replay did not restore a current contour gate identity"
    }
    Log.i(TAG, "API36_INTERACTION replay result task=${replayIdentity.taskId} token=${replayIdentity.replayToken}")
    assertEquals("Replay changed the photo generation", firstIdentity.photoGenerationId, replayIdentity.photoGenerationId)
    assertEquals("Replay changed the recognition task", firstIdentity.taskId, replayIdentity.taskId)
    assertEquals("Replay changed the recognition session", firstIdentity.sessionId, replayIdentity.sessionId)
    assertTrue("Replay did not advance the replay token", replayIdentity.replayToken > firstIdentity.replayToken)
    val replay = JSONObject()
      .put("status", "PASS")
      .put("fromReplayToken", firstIdentity.replayToken)
      .put("toReplayToken", replayIdentity.replayToken)
      .put("samePhotoGeneration", replayIdentity.photoGenerationId == firstIdentity.photoGenerationId)
      .put("sameTask", replayIdentity.taskId == firstIdentity.taskId)
      .put("sameRecognitionSession", replayIdentity.sessionId == firstIdentity.sessionId)
      .put("resultHandoffPresented", replayState.resultHandoffReceipt != null)

    var previous = replayState
    for ((index, fixtureId) in listOf("preset_catfish", "fish_crop").withIndex()) {
      val fixtureFile = File(targetContext.cacheDir, "fishmask_api36_interaction_" + fixtureId + ".jpg")
      fixtureContext.assets.open(fixtureId + ".jpg").use { input -> fixtureFile.writeBytes(input.readBytes()) }
      val previousIdentity = checkNotNull(previous.activeContourGateIdentity)
      Log.i(TAG, "API36_INTERACTION replacement request fixture=$fixtureId generation=${previousIdentity.photoGenerationId}")
      InstrumentationRegistry.getInstrumentation().runOnMainSync {
        viewModel.onPhotoPicked(Uri.fromFile(fixtureFile))
      }
      val next = awaitSuccessfulResult(
        viewModel = viewModel,
        label = "replacement " + fixtureId,
        minimumReplayToken = previous.replayToken + 1,
      )
      fixtureFile.delete()
      val nextIdentity = checkNotNull(next.activeContourGateIdentity) {
        "Replacement photo has no current contour gate identity"
      }
      Log.i(TAG, "API36_INTERACTION replacement result fixture=$fixtureId generation=${nextIdentity.photoGenerationId} task=${nextIdentity.taskId}")
      assertTrue("Replacement photo generation did not advance", nextIdentity.photoGenerationId > previousIdentity.photoGenerationId)
      assertTrue("Replacement recognition task did not advance", nextIdentity.taskId > previousIdentity.taskId)
      assertTrue("Replacement reused a stale performance session", nextIdentity.sessionId != previousIdentity.sessionId)
      sessions.put(sessionRecord("photo_session_" + (index + 2), fixtureId, next))
      previous = next
    }

    val photoSessionIds = (0 until sessions.length()).map {
      sessions.getJSONObject(it).getJSONObject("identity").getString("sessionId")
    }
    assertEquals("The API36 scenario did not run three distinct photo sessions", 3, photoSessionIds.toSet().size)

    var stateDuringCancel = viewModel.uiState.value
    Log.i(TAG, "API36_INTERACTION cancel request state=${stateDuringCancel.pipelineState.name}")
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
      viewModel.onReplayClicked()
      stateDuringCancel = viewModel.uiState.value
      viewModel.cancelAndResetToEmpty()
    }
    val cancelledState = viewModel.uiState.value
    assertEquals("Cancel regression did not enter active replay", PipelineState.PLAYING, stateDuringCancel.pipelineState)
    assertEquals("Cancel did not return the production pipeline to EMPTY", PipelineState.EMPTY, cancelledState.pipelineState)
    assertTrue("Cancel retained the selected display bitmap", cancelledState.displayBitmap == null)
    assertTrue("Cancel retained stale contour or result receipts",
      cancelledState.activeContourGateIdentity == null &&
        cancelledState.contourDrawReceipt == null &&
        cancelledState.contourStabilityReceipt == null &&
        cancelledState.speciesRevealReceipt == null &&
        cancelledState.resultHandoffReceipt == null)

    return JSONObject()
      .put("status", "PASS")
      .put("fullPhotoRecognitionSessionCount", sessions.length())
      .put("sessions", sessions)
      .put("replay", replay)
      .put("cancellation", JSONObject()
        .put("status", "PASS")
        .put("startedFromPipelineState", stateDuringCancel.pipelineState.name)
        .put("pipelineStateAfterCancel", cancelledState.pipelineState.name)
        .put("displayBitmapCleared", cancelledState.displayBitmap == null)
        .put("staleReceiptsCleared", cancelledState.activeContourGateIdentity == null &&
          cancelledState.contourDrawReceipt == null &&
          cancelledState.contourStabilityReceipt == null &&
          cancelledState.speciesRevealReceipt == null &&
          cancelledState.resultHandoffReceipt == null))
  }

  private fun awaitSuccessfulResult(
    viewModel: FishMaskViewModel,
    label: String,
    minimumReplayToken: Int,
  ): FishMaskUiState {
    val startedAtMs = SystemClock.elapsedRealtime()
    val deadlineMs = startedAtMs + ADDITIONAL_FLOW_TIMEOUT_MS
    var nextProgressLogAtMs = startedAtMs
    while (SystemClock.elapsedRealtime() < deadlineMs) {
      val state = viewModel.uiState.value
      val species = state.speciesRevealReceipt
      val nowMs = SystemClock.elapsedRealtime()
      if (nowMs >= nextProgressLogAtMs) {
        Log.i(
          TAG,
          "API36_INTERACTION_PROGRESS label=$label elapsedMs=${nowMs - startedAtMs} " +
            "pipeline=${state.pipelineState.name} generation=${state.photoGenerationId} task=${state.taskId} " +
            "replayToken=${state.replayToken} classifier=${state.classifierStatus.name} " +
            "handoff=${state.resultHandoffReceipt != null} actionsFrame=${state.resultActionsPresentationReceipt != null}",
        )
        nextProgressLogAtMs = nowMs + FLOW_PROGRESS_LOG_INTERVAL_MS
      }
      if (state.pipelineState == PipelineState.ERROR) {
        throw AssertionError(label + " failed: " + state.errorReason + " " + state.diagnosticDetail)
      }
      if (state.pipelineState == PipelineState.RESULT &&
        state.replayToken >= minimumReplayToken &&
        species != null &&
        state.resultHandoffReceipt != null &&
        state.resultActionsPresentationReceipt != null &&
        state.activeContourGateIdentity != null
      ) {
        assertTrue(label + " did not produce a real classifier result",
          species.classifierStatus == FishClassificationStatus.SUCCESS ||
            species.classifierStatus == FishClassificationStatus.CONFIRM)
        assertTrue(label + " did not reveal a Chinese species name",
          species.displayNameZh.orEmpty().any { it.code in 0x4E00..0x9FFF })
        return state
      }
      Thread.sleep(200L)
    }
    throw AssertionError(label + " did not reach a complete RESULT handoff within " + ADDITIONAL_FLOW_TIMEOUT_MS + " ms")
  }

  private fun sessionRecord(label: String, fixtureId: String, state: FishMaskUiState): JSONObject {
    val identity = checkNotNull(state.activeContourGateIdentity) {
      label + " has no current contour gate identity"
    }
    val species = checkNotNull(state.speciesRevealReceipt) {
      label + " has no classifier reveal receipt"
    }
    return JSONObject()
      .put("label", label)
      .put("fixtureId", fixtureId)
      .put("pipelineState", state.pipelineState.name)
      .put("classifierStatus", species.classifierStatus.name)
      .put("speciesKey", species.speciesKey)
      .put("displayNameZh", species.displayNameZh)
      .put("resultHandoffPresented", state.resultHandoffReceipt != null)
      .put("identity", JSONObject()
        .put("sessionId", identity.sessionId)
        .put("hostInstanceId", identity.hostInstanceId)
        .put("contextEpoch", identity.contextEpoch)
        .put("photoGenerationId", identity.photoGenerationId)
        .put("taskId", identity.taskId)
        .put("replayToken", identity.replayToken)
        .put("layoutRevision", identity.layoutRevision))
  }

  private fun assertRuntimeReceiptChain(receipts: JSONObject) {
    assertEquals("FULL_FLOW_CHAIN_CAPTURED", receipts.getString("status"))
    assertTrue(receipts.getBoolean("currentRuntimeIdentityMatches"))
    val identity = receipts.getJSONObject("identity")
    for (field in RECEIPT_IDENTITY_FIELDS) {
      assertTrue("Flow identity field is missing: $field", identity.has(field))
    }
    assertTrue("Recognition session ID is empty", identity.getString("sessionId").isNotBlank())
    assertTrue("GL host ID is empty", identity.getString("hostInstanceId").isNotBlank())
    assertTrue("GL context epoch is invalid", identity.getLong("contextEpoch") > 0L)
    assertTrue("Photo generation is invalid", identity.getLong("photoGenerationId") > 0L)
    assertTrue("Recognition task ID is invalid", identity.getLong("taskId") > 0L)
    assertTrue("Scene layout revision is invalid", identity.getLong("layoutRevision") > 0L)
    assertTrue("Contour identity is empty", identity.getString("contourIdentity").isNotBlank())
    assertTrue("Contour draw identity is empty", identity.getString("drawIdentity").isNotBlank())

    val energy = receipts.getJSONObject("orbEnergyAndPerimeter")
    assertIdentityBinding(identity, energy.getJSONObject("identity"))
    val orb = energy.getJSONObject("orbReadiness")
    assertTrue("WaterWorld base Orb was not drawn", orb.getBoolean("baseReady"))
    assertTrue("Real 3D fluid volume was not uploaded", orb.getBoolean("volumeUploaded"))
    assertTrue("Real 3D fluid volume was not drawn", orb.getBoolean("volumeDrawn"))
    assertTrue("Orb screen composite receipt is missing", orb.getBoolean("compositeReady"))
    assertTrue("Orb readiness is incomplete", orb.getBoolean("fullOrbReady"))

    val orbEnergy = energy.getJSONObject("orbEnergyOutputReceipt")
    assertTrue("Orb energy has no vertices", orbEnergy.getInt("vertexCount") > 0)
    assertTrue("Orb energy has no draw calls", orbEnergy.getInt("drawCalls") > 0)
    assertEquals("Orb energy GLES call failed", 0, orbEnergy.getInt("glError"))
    val contact = energy.getJSONObject("photoEnergyContactReceipt")
    assertTrue("Orb energy did not contact the photo", contact.getBoolean("contactEventObserved"))
    assertTrue("Photo contact has no real draw call", contact.getInt("drawCalls") > 0)
    assertEquals("Photo contact GLES call failed", 0, contact.getInt("glError"))
    val perimeter = energy.getJSONObject("perimeterFlowSequenceReceipt")
    assertTrue("L1–L4 perimeter sequence is too short", perimeter.getInt("frameCount") >= 24)
    assertTrue("L1–L4 perimeter sequence did not run for 250ms", perimeter.getLong("durationNs") >= 250_000_000L)
    val layers = perimeter.getJSONArray("activeLayerIds")
    val layerIds = (0 until layers.length()).map(layers::getString).toSet()
    assertTrue("Perimeter receipt does not contain all four real layers", layerIds.containsAll(setOf("L1", "L2", "L3", "L4")))

    val branch = receipts.getJSONObject("fishBranch")
    assertIdentityBinding(identity, branch)
    assertEquals("The current fish branch receipt is not accepted", "REAL_BRANCH_ARRIVED", branch.getString("status"))
    assertEquals(identity.getString("contourIdentity"), branch.getString("fishBranchArrivalIdentity"))
    val branchDraw = branch.getJSONObject("drawReceipt")
    assertIdentityBinding(identity, branchDraw)
    assertEquals("Fish branch was drawn for a different contour", identity.getString("contourIdentity"), branchDraw.getString("contourIdentity"))
    assertTrue("Fish energy did not arrive at the real contour anchor", branchDraw.getBoolean("arrivedAtRealAnchor"))
    assertTrue("Fish branch has no GPU vertices", branchDraw.getInt("vertexCount") > 0)
    assertTrue("Fish branch has no GLES draw calls", branchDraw.getInt("drawCalls") > 0)
    assertEquals("Fish branch GLES call failed", 0, branchDraw.getInt("glError"))
    assertTrue("Fish branch endpoint is not on the real anchor", branchDraw.getDouble("anchorErrorPx") <= 1.0)

    val contour = receipts.getJSONObject("contourGeometry")
    assertIdentityBinding(identity, contour.getJSONObject("identity"))
    assertTrue("Mask-derived contour is not closed", contour.getBoolean("traceClosed"))
    assertEquals("Contour extraction did not return to its start", "RETURNED_TO_START", contour.getString("terminationReason"))
    assertTrue("Mask-derived contour has too few raw points", contour.getInt("rawPointCount") >= 20)
    assertTrue("Mask-derived Bezier contour is empty", contour.getInt("bezierSegmentCount") > 0)

    val draw = receipts.getJSONObject("contourDraw")
    assertIdentityBinding(identity, draw)
    assertTrue("Real contour draw receipt is invalid", draw.getBoolean("accepted"))
    val stable = receipts.getJSONObject("contourStability")
    assertIdentityBinding(identity, stable)
    assertTrue("Contour stability receipt is invalid", stable.getBoolean("accepted"))
    assertTrue("Contour was not stable for 1000ms", stable.getLong("durationNs") >= 1_000_000_000L)
    assertTrue("Contour stability requires more than 8 frames", stable.getInt("frameCount") >= 8)

    val species = receipts.getJSONObject("speciesReveal")
    assertIdentityBinding(identity, species.getJSONObject("identity"))
    assertTrue("Chinese species reveal receipt is invalid", species.getBoolean("accepted"))
    assertTrue("Classifier did not produce SUCCESS or CONFIRM", species.getString("classifierStatus") in setOf("SUCCESS", "CONFIRM"))
    assertTrue("Species key is missing", species.getString("speciesKey").isNotBlank())
    assertTrue("Chinese species name is missing", species.getString("displayNameZh").any { it.code in 0x4E00..0x9FFF })
    assertTrue("Species confidence is invalid", species.getDouble("score").isFinite())

    val handoff = receipts.getJSONObject("resultHandoff")
    assertIdentityBinding(identity, handoff)
    assertTrue("Result handoff receipt is invalid", handoff.getBoolean("accepted"))
    val actions = receipts.getJSONObject("resultActionsPresentation")
    assertIdentityBinding(identity, actions.getJSONObject("identity"))
    assertTrue("Result Actions frame receipt is invalid", actions.getBoolean("accepted"))
    assertTrue("Result Actions draw preceded the handoff", actions.getLong("drawTimestampNs") >= handoff.getLong("frameTimestampNs"))
    assertTrue("Result Actions frame was not committed after its draw",
      actions.getLong("frameCommitTimestampNs") > actions.getLong("drawTimestampNs"))
    val actionBounds = actions.getJSONArray("boundsPx")
    assertEquals(4, actionBounds.length())
    assertTrue("Result Actions bounds are empty",
      actionBounds.getDouble(2) > actionBounds.getDouble(0) && actionBounds.getDouble(3) > actionBounds.getDouble(1))
  }

  private fun assertIdentityBinding(expected: JSONObject, actual: JSONObject) {
    RECEIPT_IDENTITY_FIELDS.forEach { field ->
      assertTrue("Receipt is missing identity field $field", actual.has(field))
      assertEquals("Receipt identity mismatch for $field", expected.get(field).toString(), actual.get(field).toString())
    }
  }

  private fun candidateJson(candidate: FishSpeciesCandidate) = JSONObject()
    .put("classIndex", candidate.classIndex)
    .put("speciesKey", candidate.speciesKey)
    .put("displayNameZh", candidate.displayNameZh)
    .put("score", candidate.score)

  private fun floatArrayJson(values: List<Float>) = JSONArray().apply {
    values.forEach { put(it.toDouble()) }
  }

  private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
    .digest(bytes)
    .joinToString("") { "%02x".format(it) }

  private fun publishFileToDownloads(
    context: Context,
    source: File,
    displayName: String,
    mimeType: String,
  ): Uri {
    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/FishMaskApi36"
    val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND " +
      "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND " +
      "${MediaStore.MediaColumns.OWNER_PACKAGE_NAME} = ?"
    val existingUris = mutableListOf<Uri>()
    context.contentResolver.query(
      MediaStore.Downloads.EXTERNAL_CONTENT_URI,
      arrayOf(MediaStore.MediaColumns._ID),
      selection,
      arrayOf(displayName, relativePath, context.packageName),
      "${MediaStore.MediaColumns.DATE_MODIFIED} DESC",
    )?.use { cursor ->
      val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
      while (cursor.moveToNext()) {
        existingUris += ContentUris.withAppendedId(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI,
          cursor.getLong(idColumn),
        )
      }
    }
    val uri = existingUris.firstOrNull()
    existingUris.drop(1).forEach { context.contentResolver.delete(it, null, null) }
    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
      put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
      put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val destination = uri ?: requireNotNull(
      context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values),
    ) {
      "Android Downloads could not create $displayName"
    }
    try {
      if (uri != null) {
        check(context.contentResolver.update(uri, values, null, null) == 1) {
          "Android Downloads could not stage $displayName for replacement"
        }
      }
      val output = requireNotNull(context.contentResolver.openOutputStream(destination, "w")) {
        "Android Downloads could not open $displayName"
      }
      output.use { stream -> source.inputStream().use { input -> input.copyTo(stream) } }
      val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      check(context.contentResolver.update(destination, published, null, null) == 1) {
        "Android Downloads could not publish $displayName"
      }
      return destination
    } catch (failure: Throwable) {
      context.contentResolver.delete(destination, null, null)
      throw failure
    }
  }

  companion object {
    private const val TAG = "FishClassifierFourPhoto"
    private const val FULL_FLOW_TIMEOUT_MS = 15 * 60 * 1000L
    private const val ADDITIONAL_FLOW_TIMEOUT_MS = 5 * 60 * 1000L
    private const val FLOW_PROGRESS_LOG_INTERVAL_MS = 15_000L
    private const val DIAGNOSTIC_EXPORT_TIMEOUT_MS = 120_000L
    private val RECEIPT_IDENTITY_FIELDS = listOf(
      "sessionId",
      "hostInstanceId",
      "contextEpoch",
      "photoGenerationId",
      "taskId",
      "replayToken",
      "layoutRevision",
    )
  }
}
