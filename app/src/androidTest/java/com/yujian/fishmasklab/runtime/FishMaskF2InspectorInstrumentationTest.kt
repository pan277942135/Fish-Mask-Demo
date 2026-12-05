package com.yujian.fishmasklab.runtime

import android.net.Uri
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.content.IntentFilter
import android.os.Environment
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.swipe
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.BuildConfig
import com.example.MainActivity
import com.yujian.fishmasklab.app.FishMaskUiState
import com.yujian.fishmasklab.app.FishMaskViewModel
import com.yujian.fishmasklab.domain.PipelineState
import com.yujian.fishmasklab.integration.orb.task.PhotoFrameGeometry
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises the Debug Inspector over the real MainActivity result and production renderer. */
@RunWith(AndroidJUnit4::class)
class FishMaskF2InspectorInstrumentationTest {
  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun realResultOpensInspectorAndDebugControlsLeaveProductionHandoffUnchanged() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val target = instrumentation.targetContext
    val fixtureBytes = instrumentation.context.assets.open(FIXTURE_NAME).use { it.readBytes() }
    val fixture = File(target.cacheDir, "fishmask_f2_inspector_$FIXTURE_NAME").apply { writeBytes(fixtureBytes) }
    val reportFile = File(target.filesDir, "api36_f2_inspector/f2_inspector_runtime_report.json")
    reportFile.parentFile?.mkdirs()
    reportFile.delete()
    val viewModel = ViewModelProvider(composeRule.activity)[FishMaskViewModel::class.java]
    val startedAtMs = SystemClock.elapsedRealtime()
    var actions: JSONObject? = null
    var handoffReport: JSONObject? = null
    var gpuFramebufferAblations: JSONObject? = null

    try {
      // The Compose test rule installs a test MonotonicFrameClock. Advance it explicitly while
      // production inference runs on its real worker threads, so the photo/result timeline is not
      // left in PLAYING while this test thread polls with Thread.sleep.
      composeRule.mainClock.autoAdvance = false
      instrumentation.runOnMainSync { viewModel.onPhotoPicked(Uri.fromFile(fixture)) }
      val deadlineMs = startedAtMs + FLOW_TIMEOUT_MS
      var resultState: FishMaskUiState? = null
      while (SystemClock.elapsedRealtime() < deadlineMs) {
        val state = viewModel.uiState.value
        if (state.pipelineState == PipelineState.ERROR) {
          throw AssertionError("Real fixture recognition failed: ${state.errorReason} ${state.diagnosticDetail}")
        }
        if (state.pipelineState == PipelineState.RESULT && state.resultHandoffReceipt != null &&
          state.resultActionsPresentationReceipt != null
        ) {
          resultState = state
          break
        }
        composeRule.mainClock.advanceTimeByFrame()
        Thread.sleep(POLL_INTERVAL_MS)
      }
      val before = requireNotNull(resultState) {
        "Production recognition did not reach a hardware-presented Result Handoff within ${FLOW_TIMEOUT_MS}ms; " +
          "lastState=${viewModel.uiState.value.pipelineState}"
      }
      assertEquals(PipelineState.RESULT, before.pipelineState)
      val handoffBefore = requireNotNull(before.resultHandoffReceipt)
      assertNotNull(before.resultActionsPresentationReceipt)
      assertEquals("snakehead", before.speciesRevealReceipt?.speciesKey)
      assertEquals("黑鱼", before.speciesRevealReceipt?.displayNameZh)
      val photoFrame = requireNotNull(before.visualRuntimeStatus?.photoDrawReceipt?.photoFrame) {
        "F2_GPU_ABLATION_REQUIRES_REAL_PHOTO_DRAW_FRAME"
      }

      composeRule.onNodeWithTag("result_photo_viewport").performTouchInput { longClick() }
      composeRule.mainClock.advanceTimeByFrame()
      instrumentation.waitForIdleSync()
      SystemClock.sleep(120L)
      composeRule.onNodeWithTag("f2_renderer_inspector").assertIsDisplayed()
      val baselineScreen = captureAblationScreen(
        instrumentation, reportFile.parentFile!!, "f2_inspector_baseline_screen.png",
      )

      assertToggleRoundTrip(
        tag = "f2_inspector_chip_b02",
        selectedText = "✓ B02",
        unselectedText = "· B02",
      )
      assertToggleRoundTrip(
        tag = "f2_inspector_pass_P01_TRANSPARENT_WATER_BODY",
        selectedText = "✓ 1 WATER BODY",
        unselectedText = "· 1 WATER BODY",
      )

      val wireframe = composeRule.onNodeWithTag("f2_inspector_chip_wireframe")
      clickAndAdvance("f2_inspector_chip_wireframe")
      try {
        wireframe.assertTextContains("✓ Wireframe")
      } catch (failure: Throwable) {
        val node = wireframe.fetchSemanticsNode()
        val screenshot = captureScreen(
          instrumentation,
          reportFile.parentFile!!,
          "f2_inspector_wireframe_click_failure.png",
        )
        throw AssertionError(
          "Wireframe click did not update selected state; clippedBounds=${node.boundsInRoot}, " +
            "layoutPosition=${node.positionInRoot}, layoutSize=${node.size}, screenshot=$screenshot",
          failure,
        )
      }
      val wireframeScreen = captureAblationScreen(
        instrumentation,
        reportFile.parentFile!!,
        "f2_inspector_wireframe_selected.png",
      )

      val complete = composeRule.onNodeWithTag("f2_inspector_chip_complete")
      clickAndAdvance("f2_inspector_chip_complete")
      complete.assertTextContains("✓ Complete")
      composeRule.onNodeWithTag("f2_inspector_slider_Propagation").assertIsDisplayed()

      val mainWidth = composeRule.onNodeWithTag("f2_inspector_slider_Main")
      scrollToTag("f2_inspector_slider_Main")
      mainWidth.performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
        assertTrue("Inspector must apply an in-range width adjustment", setProgress(1.8f))
      }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Main width 1.80×").assertIsDisplayed()
      scrollToTag("f2_inspector_slider_Water")
      composeRule.onNodeWithTag("f2_inspector_slider_Water")
        .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range body-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Water alpha 1.50×").assertIsDisplayed()
      scrollToTag("f2_inspector_slider_Emerald")
      composeRule.onNodeWithTag("f2_inspector_slider_Emerald")
        .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range emerald-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Emerald alpha 1.50×").assertIsDisplayed()
      scrollToTag("f2_inspector_slider_Gold")
      composeRule.onNodeWithTag("f2_inspector_slider_Gold")
        .performSemanticsAction(SemanticsActions.SetProgress) { setProgress ->
          assertTrue("Inspector must apply an in-range gold-alpha adjustment", setProgress(1.5f))
        }
      composeRule.mainClock.advanceTimeByFrame()
      composeRule.onNodeWithText("Gold alpha 1.50×").assertIsDisplayed()
      val tunedScreen = captureAblationScreen(
        instrumentation, reportFile.parentFile!!, "f2_inspector_tuned_screen.png",
      )

      clickAndAdvance("f2_inspector_chip_reset_default")
      composeRule.onNodeWithTag("f2_inspector_chip_b02").assertTextContains("✓ B02")
      composeRule.onNodeWithTag("f2_inspector_chip_wireframe").assertTextContains("· Wireframe")
      scrollToTag("f2_inspector_slider_Main")
      composeRule.onNodeWithText("Main width 1.00×").assertIsDisplayed()

      val ablationReport = JSONObject()
        .put("sessionId", handoffBefore.identity.sessionId)
        .put("hostInstanceId", handoffBefore.identity.hostInstanceId)
        .put("taskId", handoffBefore.identity.taskId)
        .put("photoGenerationId", handoffBefore.identity.photoGenerationId)
        .put("layoutRevision", handoffBefore.identity.layoutRevision)
      gpuFramebufferAblations = ablationReport
      runGpuFramebufferAblations(
        instrumentation = instrumentation,
        outputDirectory = reportFile.parentFile!!,
        photoFrame = photoFrame,
        gpuRenderer = before.visualRuntimeStatus?.gpuRenderer ?: "NOT_REPORTED",
        report = ablationReport,
      )
      clickAndAdvance("f2_inspector_chip_reset_default")
      composeRule.onNodeWithTag("f2_inspector_chip_b02").assertTextContains("✓ B02")
      composeRule.onNodeWithTag("f2_inspector_chip_b03").assertTextContains("✓ B03")

      val profileUri = requireNotNull(target.contentResolver.insert(
        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
        ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, "f2_profile_test_${SystemClock.elapsedRealtime()}.json")
          put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
          put(
            MediaStore.MediaColumns.RELATIVE_PATH,
            "${Environment.DIRECTORY_DOWNLOADS}/FishMaskApi36",
          )
        },
      )) { "F2_PROFILE_TEST_OUTPUT_URI_UNAVAILABLE" }
      val createDocumentFilter = IntentFilter(Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        addDataType("application/json")
      }
      val profileExportMonitor = Instrumentation.ActivityMonitor(
        createDocumentFilter,
        Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(profileUri)),
        true,
      )
      instrumentation.addMonitor(profileExportMonitor)
      try {
        clickAndAdvance("f2_inspector_chip_export_current_profile")
        instrumentation.waitForIdleSync()
        val profileText = target.contentResolver.openInputStream(profileUri)
          ?.bufferedReader()
          ?.use { it.readText() }
          .orEmpty()
        check(profileText.isNotBlank()) { "F2_PROFILE_EXPORT_WROTE_EMPTY_DOCUMENT" }
        val profile = JSONObject(profileText)
        assertEquals("fish-mask-f2-debug-profile-v1.2", profile.getString("schemaVersion"))
        assertEquals("DEBUG_INSPECTION", profile.getString("debugMode"))
        assertEquals(BuildConfig.GIT_BUILD_SHA, profile.getString("sourceCommitSha"))
        assertTrue(profile.getJSONObject("parameterValues").getDouble("mainWidthScale") in 0.3..1.8)
      } finally {
        instrumentation.removeMonitor(profileExportMonitor)
        target.contentResolver.delete(profileUri, null, null)
      }

      clickAndAdvance("f2_inspector_chip_close")
      val after = viewModel.uiState.value
      assertEquals(PipelineState.RESULT, after.pipelineState)
      assertEquals("Closing the render-only Inspector must not mutate Result Handoff", handoffBefore,
        after.resultHandoffReceipt)
      assertEquals(before.activeContourGateIdentity, after.activeContourGateIdentity)
      assertTrue("Production result identity must survive Inspector use",
        after.resultHandoffReceipt?.identity == handoffBefore.identity)
      handoffReport = JSONObject()
        .put("frameTimestampNs", handoffBefore.frameTimestampNs)
        .put("sessionId", handoffBefore.identity.sessionId)
        .put("hostInstanceId", handoffBefore.identity.hostInstanceId)
        .put("contextEpoch", handoffBefore.identity.contextEpoch)
        .put("photoGenerationId", handoffBefore.identity.photoGenerationId)
        .put("taskId", handoffBefore.identity.taskId)
        .put("replayToken", handoffBefore.identity.replayToken)
        .put("layoutRevision", handoffBefore.identity.layoutRevision)

      actions = JSONObject()
        .put("openedFromRealResultPhoto", true)
        .put("renderer", "PerimeterWaterLightRenderer")
        .put("glesHost", "Tab2WaterWorldCanvas")
        .put("independentMeshToggleB02", true)
        .put("independentMaterialToggleP01", true)
        .put("wireframeToggle", true)
        .put("deterministicCompletePhase", true)
        .put("mainWidthParameterAdjusted", true)
        .put("waterAlphaParameterAdjusted", true)
        .put("emeraldAlphaParameterAdjusted", true)
        .put("goldAlphaParameterAdjusted", true)
        .put("resetDefault", true)
        .put("wireframeScreenshot", wireframeScreen)
        .put("profileExportDocument", true)
        .put("baselineScreenshot", baselineScreen)
        .put("tunedScreenshot", tunedScreen)
        .put("gpuFramebufferAblations", ablationReport)
        .put("formalResultHandoffUnchanged", after.resultHandoffReceipt == handoffBefore)
        .put("productionReceiptMutation", false)
        .put("businessEvidence", false)
    } catch (failure: Throwable) {
      gpuFramebufferAblations?.put("status", "FAIL")?.put("failureMessage", failure.message ?: "")
      reportFile.writeText(
        JSONObject()
          .put("status", "FAIL")
          .put("executionMode", "DEBUG_INSPECTION_ON_REAL_PRODUCTION_RESULT")
          .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
          .put("failureType", failure.javaClass.name)
          .put("failureMessage", failure.message ?: "")
          .put("elapsedMs", SystemClock.elapsedRealtime() - startedAtMs)
          .put("gpuFramebufferAblations", gpuFramebufferAblations ?: JSONObject.NULL)
          .toString(2) + "\n",
      )
      gpuFramebufferAblations?.let { report ->
        val ablationFile = File(reportFile.parentFile!!, "f2_gpu_framebuffer_ablation_report.json")
        ablationFile.writeText(report.toString(2) + "\n")
        runCatching { publishFileToDownloads(target, ablationFile, "f2-gpu-framebuffer-ablation-report.json", "application/json") }
      }
      runCatching {
        publishFileToDownloads(target, reportFile, "f2-inspector-runtime-report.json", "application/json")
      }
      listOf(
        "f2_inspector_baseline_screen.png", "f2_inspector_tuned_screen.png",
        "f2_inspector_wireframe_click_failure.png", "f2_inspector_wireframe_selected.png",
        "f2_inspector_scroll_failure.png",
        "f2_ablation_B02_BASELINE.png", "f2_ablation_B15_ZERO.png", "f2_ablation_P01_ZERO.png",
        "f2_ablation_P01_OFF.png",
        "f2_ablation_B13_OFF.png", "f2_ablation_B14_OFF.png", "f2_ablation_B17_OFF.png",
        "f2_ablation_B12_ON.png", "f2_ablation_B12_OFF.png", "f2_ablation_B02_OFF.png",
      ).forEach { name ->
        val screenshot = File(reportFile.parentFile!!, name)
        if (screenshot.isFile) {
          runCatching { publishFileToDownloads(target, screenshot, name, "image/png") }
        }
      }
      throw failure
    } finally {
      fixture.delete()
    }

    val result = requireNotNull(actions)
    reportFile.writeText(
      JSONObject()
        .put("status", "PASS")
        .put("executionMode", "DEBUG_INSPECTION_ON_REAL_PRODUCTION_RESULT")
        .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
        .put("androidApi", android.os.Build.VERSION.SDK_INT)
        .put("deviceModel", android.os.Build.MODEL)
        .put("fixture", FIXTURE_NAME)
        .put("productionFlowElapsedMs", SystemClock.elapsedRealtime() - startedAtMs)
        .put("resultHandoff", requireNotNull(handoffReport))
        .put("inspectorActions", result)
        .toString(2) + "\n",
    )
    gpuFramebufferAblations?.let { report ->
      val ablationFile = File(reportFile.parentFile!!, "f2_gpu_framebuffer_ablation_report.json")
      ablationFile.writeText(report.toString(2) + "\n")
      check(publishFileToDownloads(target, ablationFile, "f2-gpu-framebuffer-ablation-report.json", "application/json") != null) {
        "F2_GPU_ABLATION_REPORT_DOWNLOAD_EXPORT_FAILED"
      }
    }
    check(publishFileToDownloads(target, reportFile, "f2-inspector-runtime-report.json", "application/json") != null) {
      "F2_INSPECTOR_REPORT_DOWNLOAD_EXPORT_FAILED"
    }
  }

  companion object {
    private const val FIXTURE_NAME = "preset_snakehead.jpg"
    private const val FLOW_TIMEOUT_MS = 3 * 60 * 1000L
    private const val POLL_INTERVAL_MS = 16L
    private const val MIN_ABLATION_CHANGED_PIXELS = 24
    private const val MIN_MESH_TARGET_CHANGED_FRACTION = 0.005
    private const val MIN_MESH_LOCALIZATION_RATIO = 2.0
    private const val MAX_ZERO_BODY_CHANGED_PIXELS = 6
    private const val MIN_ABLATION_LUMA_DELTA = 2.0
    private const val MIN_COVERAGE_GAP_SAMPLES = 24
    private const val ZERO_COVERAGE_EPSILON = 1f / 255f
    private val F2_PASS_LABELS = mapOf(
      "P01_TRANSPARENT_WATER_BODY" to "1 WATER BODY",
      "P02_LOCAL_REFRACTION" to "2 REFRACTION",
      "P03_INTERNAL_FLOW" to "3 FLOW",
      "P04_FRESNEL_HIGHLIGHT" to "4 FRESNEL",
      "P05_EMERALD_FILAMENT" to "5 EMERALD",
      "P06_GOLD_FILAMENT" to "6 GOLD",
      "P07_DROPLET_SPARKLE" to "7 DROPLETS",
      "P08_EVENT_LOCAL_BLOOM" to "8 EVENT GLOW",
    )
  }

  private fun captureScreen(
    instrumentation: Instrumentation,
    outputDirectory: File,
    filename: String,
  ): JSONObject {
    val destination = File(outputDirectory, filename)
    val bitmap = instrumentation.uiAutomation.takeScreenshot()
    FileOutputStream(destination).use { output ->
      check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) { "INSPECTOR_SCREENSHOT_ENCODE_FAILED" }
    }
    val result = JSONObject()
      .put("file", filename)
      .put("widthPx", bitmap.width)
      .put("heightPx", bitmap.height)
      .put("bytes", destination.length())
    bitmap.recycle()
    check(publishFileToDownloads(instrumentation.targetContext, destination, filename, "image/png") != null) {
      "F2_INSPECTOR_SCREENSHOT_DOWNLOAD_EXPORT_FAILED:$filename"
    }
    return result
  }

  private fun assertToggleRoundTrip(tag: String, selectedText: String, unselectedText: String) {
    composeRule.onNodeWithTag(tag).assertTextContains(selectedText)
    clickAndAdvance(tag)
    composeRule.onNodeWithTag(tag).assertTextContains(unselectedText)
    clickAndAdvance(tag)
    composeRule.onNodeWithTag(tag).assertTextContains(selectedText)
  }

  private fun runGpuFramebufferAblations(
    instrumentation: Instrumentation,
    outputDirectory: File,
    photoFrame: PhotoFrameGeometry,
    gpuRenderer: String,
    report: JSONObject,
  ) {
    report.put("schemaVersion", "fish-mask-f2-gpu-framebuffer-ablation-v1.1")
      .put("status", "RUNNING")
      .put("sourceCommitSha", BuildConfig.GIT_BUILD_SHA)
      .put("renderMode", "DEBUG_INSPECTION")
      .put("captureMethod", "Android UiAutomation screen framebuffer after production GLES surface composition")
      .put("renderer", "PerimeterWaterLightRenderer")
      .put("glesHost", "Tab2WaterWorldCanvas")
      .put("sessionLinked", true)
      .put("gpuRenderer", gpuRenderer)
      .put("photoFramePx", JSONObject()
        .put("left", photoFrame.leftPx).put("top", photoFrame.topPx)
        .put("right", photoFrame.rightPx).put("bottom", photoFrame.bottomPx)
        .put("cornerRadius", photoFrame.cornerRadiusPx))
      .put("businessEvidence", false)

    setChipSelection("f2_inspector_chip_complete", "Complete", wantSelected = true)
    setChipSelection("f2_inspector_chip_freeze_material_phase", "Freeze Material Phase", wantSelected = true)
    (3..10).forEach { index ->
      val assetId = "B" + index.toString().padStart(2, '0')
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = false)
    }
    listOf("B11", "B12", "B15_SECONDARY", "B15_EMERALD", "B15_GOLD", "B16").forEach { assetId ->
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = false)
    }
    listOf("B13", "B14", "B15_MAIN", "B17").forEach { assetId ->
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = true)
    }
    val passes = listOf(
      "P01_TRANSPARENT_WATER_BODY" to "1 WATER BODY",
      "P02_LOCAL_REFRACTION" to "2 REFRACTION",
      "P03_INTERNAL_FLOW" to "3 FLOW",
      "P04_FRESNEL_HIGHLIGHT" to "4 FRESNEL",
      "P05_EMERALD_FILAMENT" to "5 EMERALD",
      "P06_GOLD_FILAMENT" to "6 GOLD",
      "P07_DROPLET_SPARKLE" to "7 DROPLETS",
      "P08_EVENT_LOCAL_BLOOM" to "8 EVENT GLOW",
    )
    passes.forEach { (passId, label) ->
      setChipSelection(
        "f2_inspector_pass_$passId", label,
        wantSelected = passId in setOf(
          "P01_TRANSPARENT_WATER_BODY", "P02_LOCAL_REFRACTION", "P03_INTERNAL_FLOW", "P04_FRESNEL_HIGHLIGHT",
        ),
      )
    }
    settleInspectorRenderer(instrumentation)

    val baselineName = "f2_ablation_B02_BASELINE.png"
    captureAblationScreen(instrumentation, outputDirectory, baselineName)
    val baseline = File(outputDirectory, baselineName)

    setChipSelection("f2_inspector_chip_b15_main", "B15_MAIN", wantSelected = false)
    val coverageZeroName = "f2_ablation_B15_ZERO.png"
    captureAblationScreen(instrumentation, outputDirectory, coverageZeroName)
    val coverageZero = File(outputDirectory, coverageZeroName)
    val coverageDelta = photoLeftEdgeDelta(baseline, coverageZero, photoFrame)
    val coveragePassed = coverageDelta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS
    report.put("V06_B15_zero_coverage", JSONObject()
      .put("baseline", baselineName).put("ablation", coverageZeroName)
      .put("photoLeftEdgeDelta", coverageDelta).put("result", if (coveragePassed) "PASS" else "FAIL"))
    assertTrue("B15 zero coverage must remove isolated B02 water-body pixels: $coverageDelta",
      coverageDelta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS)

    setChipSelection("f2_inspector_pass_P01_TRANSPARENT_WATER_BODY", "1 WATER BODY", wantSelected = false)
    val bodyZeroName = "f2_ablation_P01_ZERO.png"
    captureAblationScreen(instrumentation, outputDirectory, bodyZeroName)
    val zeroEquivalence = photoLeftEdgeDelta(coverageZero, File(outputDirectory, bodyZeroName), photoFrame)
    val gapPassed = zeroEquivalence.getInt("changedPixels") <= MAX_ZERO_BODY_CHANGED_PIXELS
    report.put("B15_zero_coverage_equivalence", JSONObject()
      .put("zeroCoverageFrame", coverageZeroName).put("bodyPassOffFrame", bodyZeroName)
      .put("photoLeftEdgeDelta", zeroEquivalence).put("result", if (gapPassed) "PASS" else "FAIL"))
    assertTrue("B15 zero coverage and P01-off must leave no B02 water-body difference: $zeroEquivalence",
      zeroEquivalence.getInt("changedPixels") <= MAX_ZERO_BODY_CHANGED_PIXELS)
    setChipSelection("f2_inspector_chip_b15_main", "B15_MAIN", wantSelected = true)
    val bodyPassOffName = "f2_ablation_P01_OFF.png"
    captureAblationScreen(instrumentation, outputDirectory, bodyPassOffName)
    val coverageGaps = photoCoverageGapAblation(
      context = instrumentation.targetContext,
      bodyOnFrame = baseline,
      bodyOffFrame = File(outputDirectory, bodyPassOffName),
      photoFrame = photoFrame,
    )
    report.put("V10_completed_lane_gaps", JSONObject()
      .put("bodyOnFrame", baselineName).put("bodyOffFrame", bodyPassOffName)
      .put("coverageMappedPhotoLeftEdge", coverageGaps)
      .put("result", if (coverageGaps.getBoolean("passesGapGate")) "PASS" else "FAIL"))
    assertTrue("Zero B15 samples must remain unchanged while supported samples contribute: $coverageGaps",
      coverageGaps.getBoolean("passesGapGate"))
    setChipSelection("f2_inspector_pass_P01_TRANSPARENT_WATER_BODY", "1 WATER BODY", wantSelected = true)
    setChipSelection("f2_inspector_chip_b15_main", "B15_MAIN", wantSelected = true)

    for (assetId in listOf("B13", "B14", "B17")) {
      val tag = "f2_inspector_chip_${assetId.lowercase()}"
      setChipSelection(tag, assetId, wantSelected = false)
      val ablationName = "f2_ablation_${assetId}_OFF.png"
      captureAblationScreen(instrumentation, outputDirectory, ablationName)
      val delta = photoLeftEdgeDelta(baseline, File(outputDirectory, ablationName), photoFrame)
      val materialPassed = delta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS
      val gateKey = when (assetId) {
        "B13" -> "V07_B13_flow_ablation"
        "B14" -> "V08_B14_normal_ablation"
        else -> "V09_B17_color_lut_ablation"
      }
      report.put(gateKey, JSONObject()
        .put("baseline", baselineName).put("ablation", ablationName)
        .put("photoLeftEdgeDelta", delta).put("result", if (materialPassed) "PASS" else "FAIL"))
      assertTrue("$assetId must change the real F2 GLES framebuffer: $delta",
        delta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS)
      setChipSelection(tag, assetId, wantSelected = true)
    }

    setChipSelection("f2_inspector_pass_P07_DROPLET_SPARKLE", "7 DROPLETS", wantSelected = true)
    setChipSelection("f2_inspector_chip_b12", "B12", wantSelected = true)
    val dropletsOnName = "f2_ablation_B12_ON.png"
    captureAblationScreen(instrumentation, outputDirectory, dropletsOnName)
    setChipSelection("f2_inspector_chip_b12", "B12", wantSelected = false)
    val dropletsOffName = "f2_ablation_B12_OFF.png"
    captureAblationScreen(instrumentation, outputDirectory, dropletsOffName)
    val dropletDelta = photoPerimeterDelta(File(outputDirectory, dropletsOnName), File(outputDirectory, dropletsOffName), photoFrame)
    val dropletsPassed = dropletDelta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS
    report.put("V11_droplet_resource_ablation", JSONObject()
      .put("enabledFrame", dropletsOnName).put("disabledFrame", dropletsOffName)
      .put("photoPerimeterDelta", dropletDelta).put("result", if (dropletsPassed) "PASS" else "FAIL"))
    assertTrue("B12 must change the real perimeter droplet framebuffer contribution: $dropletDelta",
      dropletDelta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS)
    setChipSelection("f2_inspector_pass_P07_DROPLET_SPARKLE", "7 DROPLETS", wantSelected = false)

    (2..10).forEach { index ->
      val assetId = "B" + index.toString().padStart(2, '0')
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = true)
    }
    listOf("B15_SECONDARY", "B15_EMERALD", "B15_GOLD").forEach { assetId ->
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = true)
    }
    listOf(
      "P01_TRANSPARENT_WATER_BODY", "P02_LOCAL_REFRACTION", "P03_INTERNAL_FLOW", "P04_FRESNEL_HIGHLIGHT",
      "P05_EMERALD_FILAMENT", "P06_GOLD_FILAMENT",
    ).forEach { passId ->
      setChipSelection("f2_inspector_pass_$passId", F2_PASS_LABELS.getValue(passId), wantSelected = true)
    }
    setChipSelection("f2_inspector_chip_wireframe", "Wireframe", wantSelected = false)
    setChipSelection("f2_inspector_chip_source_controls", "Source Controls", wantSelected = false)
    setChipSelection("f2_inspector_chip_mapped_controls", "Mapped Controls", wantSelected = false)
    val allMeshBaselineName = "f2_ablation_B02_B10_BASELINE.png"
    captureAblationScreen(instrumentation, outputDirectory, allMeshBaselineName)
    val allMeshBaseline = File(outputDirectory, allMeshBaselineName)
    val meshReport = JSONObject()
    for (assetId in (2..10).map { "B" + it.toString().padStart(2, '0') }) {
      val tag = "f2_inspector_chip_${assetId.lowercase()}"
      setChipSelection(tag, assetId, wantSelected = false)
      val ablationName = "f2_ablation_${assetId}_OFF.png"
      captureAblationScreen(instrumentation, outputDirectory, ablationName)
      val delta = photoMeshRegionDelta(
        allMeshBaseline,
        File(outputDirectory, ablationName),
        photoFrame,
        assetId,
      )
      val passed = delta.getInt("targetChangedPixels") >= MIN_ABLATION_CHANGED_PIXELS &&
        delta.getDouble("targetChangedFraction") >= MIN_MESH_TARGET_CHANGED_FRACTION &&
        delta.getDouble("targetChangedFraction") >
        delta.getDouble("otherPerimeterChangedFraction") * MIN_MESH_LOCALIZATION_RATIO
      meshReport.put(assetId, JSONObject()
        .put("baseline", allMeshBaselineName)
        .put("ablation", ablationName)
        .put("delta", delta)
        .put("result", if (passed) "PASS" else "FAIL"))
      assertTrue("$assetId must have an individually measurable, localized production GLES contribution: $delta", passed)
      setChipSelection(tag, assetId, wantSelected = true)
    }
    report.put("V12_independent_mesh_ablation", meshReport)

    setChipSelection("f2_inspector_chip_wireframe", "Wireframe", wantSelected = true)
    val wireframeName = "f2_ablation_ALL_MESH_WIREFRAME.png"
    captureAblationScreen(instrumentation, outputDirectory, wireframeName)
    setChipSelection("f2_inspector_chip_wireframe", "Wireframe", wantSelected = false)
    setChipSelection("f2_inspector_chip_source_controls", "Source Controls", wantSelected = true)
    setChipSelection("f2_inspector_chip_mapped_controls", "Mapped Controls", wantSelected = true)
    val controlsName = "f2_ablation_SOURCE_MAPPED_CONTROL_POINTS.png"
    captureAblationScreen(instrumentation, outputDirectory, controlsName)
    setChipSelection("f2_inspector_chip_source_controls", "Source Controls", wantSelected = false)
    setChipSelection("f2_inspector_chip_mapped_controls", "Mapped Controls", wantSelected = false)
    report.put("wireframeEvidence", JSONObject().put("image", wireframeName).put("result", "CAPTURED"))
      .put("controlPointEvidence", JSONObject().put("image", controlsName).put("result", "CAPTURED"))

    listOf("B11", "B12", "B16").forEach { assetId ->
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = true)
    }
    setChipSelection("f2_inspector_pass_P07_DROPLET_SPARKLE", "7 DROPLETS", wantSelected = true)
    setChipSelection("f2_inspector_pass_P08_EVENT_LOCAL_BLOOM", "8 EVENT GLOW", wantSelected = true)
    val allPassBaselineName = "f2_ablation_ALL_PASSES_BASELINE.png"
    captureAblationScreen(instrumentation, outputDirectory, allPassBaselineName)
    val allPassBaseline = File(outputDirectory, allPassBaselineName)
    val passReports = JSONObject()
    for (passId in F2_PASS_LABELS.keys) {
      val label = F2_PASS_LABELS.getValue(passId)
      setChipSelection("f2_inspector_pass_$passId", label, wantSelected = false)
      val imageName = "f2_ablation_${passId.removePrefix("P").take(2)}_OFF.png"
      captureAblationScreen(instrumentation, outputDirectory, imageName)
      val delta = photoPerimeterDelta(allPassBaseline, File(outputDirectory, imageName), photoFrame)
      val passed = delta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS
      passReports.put(passId, JSONObject()
        .put("baseline", allPassBaselineName)
        .put("ablation", imageName)
        .put("delta", delta)
        .put("result", if (passed) "PASS" else "FAIL"))
      assertTrue("$passId must independently alter the production GLES framebuffer: $delta", passed)
      setChipSelection("f2_inspector_pass_$passId", label, wantSelected = true)
    }
    report.put("passContributionAblations", passReports)

    val textureReports = JSONObject()
    for (assetId in listOf("B11", "B12", "B16")) {
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = false)
      val imageName = "f2_ablation_${assetId}_OFF_ALL_PASSES.png"
      captureAblationScreen(instrumentation, outputDirectory, imageName)
      val delta = photoPerimeterDelta(allPassBaseline, File(outputDirectory, imageName), photoFrame)
      val passed = delta.getInt("changedPixels") >= MIN_ABLATION_CHANGED_PIXELS
      textureReports.put(assetId, JSONObject()
        .put("baseline", allPassBaselineName)
        .put("ablation", imageName)
        .put("delta", delta)
        .put("result", if (passed) "PASS" else "FAIL"))
      assertTrue("$assetId must independently alter its production GLES contribution: $delta", passed)
      setChipSelection("f2_inspector_chip_${assetId.lowercase()}", assetId, wantSelected = true)
    }
    report.put("eventTextureAblations", textureReports)

    report.put("status", "PASS")
      .put("measuresDisplay", true)
      .put("mainLaneTransparency", true)
  }

  private fun setChipSelection(tag: String, label: String, wantSelected: Boolean) {
    val node = composeRule.onNodeWithTag(tag)
    scrollToTag(tag)
    val selectedText = "✓ $label"
    val unselectedText = "· $label"
    val selected = runCatching { node.assertTextContains(selectedText) }.isSuccess
    if (selected != wantSelected) clickAndAdvance(tag)
    composeRule.onNodeWithTag(tag).assertTextContains(if (wantSelected) selectedText else unselectedText)
  }

  private fun settleInspectorRenderer(instrumentation: Instrumentation) {
    composeRule.mainClock.advanceTimeByFrame()
    instrumentation.waitForIdleSync()
    SystemClock.sleep(160L)
  }

  private fun captureAblationScreen(
    instrumentation: Instrumentation,
    outputDirectory: File,
    filename: String,
  ): JSONObject {
    settleInspectorRenderer(instrumentation)
    clickAndAdvance("f2_inspector_chip_hide_panel")
    // GPU ablation screenshots are compared pixel-for-pixel. A missed hide action leaves a
    // translucent Inspector over the photo and makes every out-of-target ROI look changed.
    // Require the Compose overlay to be removed before asking UiAutomation for the framebuffer.
    repeat(2) {
      composeRule.mainClock.advanceTimeByFrame()
      instrumentation.waitForIdleSync()
    }
    val overlayPresent = composeRule.onAllNodesWithTag("f2_renderer_inspector").fetchSemanticsNodes().isNotEmpty()
    if (overlayPresent) {
      val failureFrame = captureScreen(instrumentation, outputDirectory, "f2_inspector_hide_state_failure.png")
      throw AssertionError("Inspector overlay remained in the ablation framebuffer: $failureFrame")
    }
    val hiddenFrameCommitNs = awaitHardwareFrameCommit(instrumentation, "$filename-hidden")
    instrumentation.waitForIdleSync()
    SystemClock.sleep(80L)
    val screenshot = captureScreen(instrumentation, outputDirectory, filename)
      .put("inspectorPanelHidden", true)
      .put("hiddenStateFrameCommitTimestampNs", hiddenFrameCommitNs)
    composeRule.onNodeWithTag("result_photo_viewport").performTouchInput { longClick() }
    composeRule.mainClock.advanceTimeByFrame()
    instrumentation.waitForIdleSync()
    composeRule.onNodeWithTag("f2_renderer_inspector").assertIsDisplayed()
    return screenshot
  }

  /** Wait until Android has committed a frame after the panel-removal state reached Compose. */
  private fun awaitHardwareFrameCommit(instrumentation: Instrumentation, stage: String): Long {
    check(Build.VERSION.SDK_INT >= 29) { "Inspector framebuffer evidence requires API 29 frame-commit callbacks" }
    val latch = CountDownLatch(1)
    val committedAtNs = AtomicLong(0L)
    instrumentation.runOnMainSync {
      val decorView = composeRule.activity.window.decorView
      decorView.viewTreeObserver.registerFrameCommitCallback {
        committedAtNs.set(SystemClock.elapsedRealtimeNanos())
        latch.countDown()
      }
      decorView.postInvalidateOnAnimation()
    }
    check(latch.await(5, TimeUnit.SECONDS)) { "$stage did not produce a committed hidden-Inspector frame" }
    return committedAtNs.get().also { check(it > 0L) { "$stage returned an invalid frame-commit timestamp" } }
  }

  private fun photoLeftEdgeDelta(beforeFile: File, afterFile: File, photoFrame: PhotoFrameGeometry): JSONObject =
    photoRegionDelta(beforeFile, afterFile, photoFrame, includeBottomLeft = false)

  private fun photoCoverageGapAblation(
    context: android.content.Context,
    bodyOnFrame: File,
    bodyOffFrame: File,
    photoFrame: PhotoFrameGeometry,
  ): JSONObject {
    val maskPath = "stage04_05_waterlight/photo_perimeter/textures/B15_alpha_coverage_main_l.png"
    val mask = requireNotNull(context.assets.open(maskPath).use(BitmapFactory::decodeStream)) {
      "F2_B15_COVERAGE_SOURCE_MASK_DECODE_FAILED"
    }
    val bodyOn = requireNotNull(BitmapFactory.decodeFile(bodyOnFrame.absolutePath)) { "F2_BODY_ON_SCREEN_DECODE_FAILED" }
    val bodyOff = requireNotNull(BitmapFactory.decodeFile(bodyOffFrame.absolutePath)) { "F2_BODY_OFF_SCREEN_DECODE_FAILED" }
    try {
      check(bodyOn.width == bodyOff.width && bodyOn.height == bodyOff.height) { "F2_COVERAGE_GAP_SCREEN_SIZE_CHANGED" }
      val contract = context.assets.open("stage04_05_waterlight/f2/F2_SHADER_MATERIAL_CONTRACT.json")
        .bufferedReader().use { JSONObject(it.readText()) }
      val frameScale = contract.getJSONObject("textureCoordinates").getJSONObject("coverageSampling")
        .getJSONArray("photoFrameScale")
      val scaleX = frameScale.getDouble(0).toFloat()
      val scaleY = frameScale.getDouble(1).toFloat()
      val left = photoFrame.leftPx.toInt().coerceIn(0, bodyOn.width - 1)
      val right = photoFrame.rightPx.toInt().coerceIn(left + 1, bodyOn.width)
      val top = photoFrame.topPx.toInt().coerceIn(0, bodyOn.height - 1)
      val bottom = photoFrame.bottomPx.toInt().coerceIn(top + 1, bodyOn.height)
      val band = (photoFrame.widthPx * 0.065f).toInt().coerceIn(24, 72)
      val radius = photoFrame.cornerRadiusPx.toInt().coerceAtLeast(band)
      val yStart = (top + radius + 12).coerceAtMost(bottom - 1)
      val yEnd = (bottom - radius - 12).coerceAtLeast(yStart + 1)
      val xEnd = (left + band).coerceAtMost(right)
      val onPixels = IntArray(bodyOn.width * bodyOn.height)
      val offPixels = IntArray(bodyOff.width * bodyOff.height)
      val maskPixels = IntArray(mask.width * mask.height)
      bodyOn.getPixels(onPixels, 0, bodyOn.width, 0, 0, bodyOn.width, bodyOn.height)
      bodyOff.getPixels(offPixels, 0, bodyOff.width, 0, 0, bodyOff.width, bodyOff.height)
      mask.getPixels(maskPixels, 0, mask.width, 0, 0, mask.width, mask.height)
      var zeroSamples = 0
      var supportedSamples = 0
      var zeroCoverageChangedPixels = 0
      var supportedChangedPixels = 0
      var zeroCoverageAbsLuma = 0.0
      var supportedAbsLuma = 0.0

      fun maskSample(u: Float, v: Float): Float {
        val x = (u * mask.width - 0.5f).coerceIn(0f, (mask.width - 1).toFloat())
        val y = (v * mask.height - 0.5f).coerceIn(0f, (mask.height - 1).toFloat())
        val x0 = x.toInt()
        val y0 = y.toInt()
        val x1 = (x0 + 1).coerceAtMost(mask.width - 1)
        val y1 = (y0 + 1).coerceAtMost(mask.height - 1)
        val tx = x - x0
        val ty = y - y0
        fun red(px: Int, py: Int) = android.graphics.Color.red(maskPixels[py * mask.width + px]) / 255f
        val topBlend = red(x0, y0) + (red(x1, y0) - red(x0, y0)) * tx
        val bottomBlend = red(x0, y1) + (red(x1, y1) - red(x0, y1)) * tx
        return topBlend + (bottomBlend - topBlend) * ty
      }
      for (y in yStart until yEnd) for (x in left until xEnd) {
        val photoU = (x + 0.5f - photoFrame.leftPx) / photoFrame.widthPx
        val photoV = (y + 0.5f - photoFrame.topPx) / photoFrame.heightPx
        val coverageU = (0.5f + (photoU - 0.5f) * scaleX).coerceIn(0f, 1f)
        val coverageV = (0.5f + (photoV - 0.5f) * scaleY).coerceIn(0f, 1f)
        val coverage = maskSample(coverageU, coverageV)
        val index = y * bodyOn.width + x
        val a = onPixels[index]
        val b = offPixels[index]
        val lumaA = 0.2126 * android.graphics.Color.red(a) + 0.7152 * android.graphics.Color.green(a) +
          0.0722 * android.graphics.Color.blue(a)
        val lumaB = 0.2126 * android.graphics.Color.red(b) + 0.7152 * android.graphics.Color.green(b) +
          0.0722 * android.graphics.Color.blue(b)
        val delta = kotlin.math.abs(lumaA - lumaB)
        if (coverage <= ZERO_COVERAGE_EPSILON) {
          zeroSamples++
          zeroCoverageAbsLuma += delta
          if (delta >= MIN_ABLATION_LUMA_DELTA) zeroCoverageChangedPixels++
        } else {
          supportedSamples++
          supportedAbsLuma += delta
          if (delta >= MIN_ABLATION_LUMA_DELTA) supportedChangedPixels++
        }
      }
      val passes = zeroSamples >= MIN_COVERAGE_GAP_SAMPLES &&
        supportedSamples >= MIN_COVERAGE_GAP_SAMPLES &&
        zeroCoverageChangedPixels <= MAX_ZERO_BODY_CHANGED_PIXELS &&
        supportedChangedPixels >= MIN_ABLATION_CHANGED_PIXELS
      return JSONObject()
        .put("sourceMask", maskPath)
        .put("coverageMapping", "0.5 + (livePhotoFrameUv - 0.5) * photoFrameScale")
        .put("frameScale", listOf(scaleX, scaleY))
        .put("zeroCoverageEpsilon", ZERO_COVERAGE_EPSILON)
        .put("sampleCount", zeroSamples + supportedSamples)
        .put("zeroCoverageSamples", zeroSamples)
        .put("supportedSamples", supportedSamples)
        .put("changedPixelsAtZeroCoverage", zeroCoverageChangedPixels)
        .put("changedPixelsAtSupportedCoverage", supportedChangedPixels)
        .put("meanLumaDeltaAtZeroCoverage", zeroCoverageAbsLuma / zeroSamples.coerceAtLeast(1))
        .put("meanLumaDeltaAtSupportedCoverage", supportedAbsLuma / supportedSamples.coerceAtLeast(1))
        .put("passesGapGate", passes)
    } finally {
      mask.recycle()
      bodyOn.recycle()
      bodyOff.recycle()
    }
  }

  private fun photoPerimeterDelta(beforeFile: File, afterFile: File, photoFrame: PhotoFrameGeometry): JSONObject =
    photoMeshRegionDelta(beforeFile, afterFile, photoFrame, "B02")

  private fun photoMeshRegionDelta(
    beforeFile: File,
    afterFile: File,
    photoFrame: PhotoFrameGeometry,
    assetId: String,
  ): JSONObject {
    val before = requireNotNull(BitmapFactory.decodeFile(beforeFile.absolutePath)) { "F2_MESH_BASELINE_DECODE_FAILED" }
    val after = requireNotNull(BitmapFactory.decodeFile(afterFile.absolutePath)) { "F2_MESH_ABLATION_DECODE_FAILED" }
    try {
      check(before.width == after.width && before.height == after.height) { "F2_MESH_ABLATION_SCREEN_SIZE_CHANGED" }
      val left = photoFrame.leftPx.toInt()
      val right = photoFrame.rightPx.toInt()
      val top = photoFrame.topPx.toInt()
      val bottom = photoFrame.bottomPx.toInt()
      val band = (photoFrame.widthPx * 0.065f).toInt().coerceIn(24, 72)
      val radius = photoFrame.cornerRadiusPx.toInt().coerceAtLeast(band)
      data class Region(val name: String, val bounds: IntArray)
      fun region(name: String, x0: Int, y0: Int, x1: Int, y1: Int) = Region(
        name,
        intArrayOf(x0.coerceIn(0, before.width - 1), y0.coerceIn(0, before.height - 1),
          x1.coerceIn(1, before.width), y1.coerceIn(1, before.height)),
      )
      val corners = listOf(
        region("topLeft", left - band, top - band, left + radius + band, top + radius + band),
        region("topRight", right - radius - band, top - band, right + band, top + radius + band),
        region("bottomLeft", left - band, bottom - radius - band, left + radius + band, bottom + band),
        region("bottomRight", right - radius - band, bottom - radius - band, right + band, bottom + band),
      )
      val sides = listOf(
        region("leftSide", left - band, top + radius, left + band, bottom - radius),
        region("rightSide", right - band, top + radius, right + band, bottom - radius),
        region("topSide", left + radius, top - band, right - radius, top + band),
      )
      // The lower accent meshes start from opposite halves of the bottom edge. Keep
      // these ROIs separate so pixels from the unrelated half cannot satisfy a lane gate.
      val centerX = (left + right) / 2
      val bottomLanes = listOf(
        region("bottomSideLeft", left + radius, bottom - band, centerX, bottom + band),
        region("bottomSideRight", centerX, bottom - band, right - radius, bottom + band),
      )
      val all = sides + bottomLanes + corners
      val targetNames = when (assetId) {
        "B02" -> all.map { it.name }.toSet()
        // B05/B06 are admitted lower-half accent lanes, with a source segment on their
        // corresponding half of the bottom edge.
        "B03" -> setOf("leftSide", "bottomLeft")
        "B04" -> setOf("rightSide", "bottomRight")
        "B05" -> setOf("leftSide", "bottomLeft", "bottomSideLeft")
        "B06" -> setOf("rightSide", "bottomRight", "bottomSideRight")
        "B07" -> setOf("topLeft")
        "B08" -> setOf("topRight")
        "B09" -> setOf("bottomLeft")
        "B10" -> setOf("bottomRight")
        else -> error("F2_UNKNOWN_MESH_ABLATION_ASSET:$assetId")
      }
      val target = all.filter { it.name in targetNames }
      val other = all.filterNot { it.name in targetNames }
      val beforePixels = IntArray(before.width * before.height)
      val afterPixels = IntArray(after.width * after.height)
      before.getPixels(beforePixels, 0, before.width, 0, 0, before.width, before.height)
      after.getPixels(afterPixels, 0, after.width, 0, 0, after.width, after.height)
      data class Delta(var samples: Int = 0, var changed: Int = 0, var sum: Double = 0.0, var maximum: Double = 0.0)
      fun measure(regions: List<Region>): Delta {
        val result = Delta()
        regions.forEach { rect ->
          val b = rect.bounds
          for (y in b[1] until b[3]) for (x in b[0] until b[2]) {
            val index = y * before.width + x
            val a = beforePixels[index]
            val z = afterPixels[index]
            val lumaA = 0.2126 * android.graphics.Color.red(a) + 0.7152 * android.graphics.Color.green(a) +
              0.0722 * android.graphics.Color.blue(a)
            val lumaB = 0.2126 * android.graphics.Color.red(z) + 0.7152 * android.graphics.Color.green(z) +
              0.0722 * android.graphics.Color.blue(z)
            val difference = kotlin.math.abs(lumaA - lumaB)
            result.samples++
            result.sum += difference
            result.maximum = maxOf(result.maximum, difference)
            if (difference >= MIN_ABLATION_LUMA_DELTA) result.changed++
          }
        }
        return result
      }
      val targetDelta = measure(target)
      val otherDelta = measure(other)
      return JSONObject()
        .put("targetRegions", targetNames.sorted())
        .put("targetSamples", targetDelta.samples)
        .put("targetChangedPixels", targetDelta.changed)
        .put("changedPixels", targetDelta.changed)
        .put("targetChangedFraction", targetDelta.changed.toDouble() / targetDelta.samples.coerceAtLeast(1))
        .put("targetMeanAbsoluteLumaDelta", targetDelta.sum / targetDelta.samples.coerceAtLeast(1))
        .put("targetMaxLumaDelta", targetDelta.maximum)
        .put("otherPerimeterChangedPixels", otherDelta.changed)
        .put("otherPerimeterSamples", otherDelta.samples)
        .put("otherPerimeterChangedFraction", otherDelta.changed.toDouble() / otherDelta.samples.coerceAtLeast(1))
        .put("otherPerimeterMeanAbsoluteLumaDelta", otherDelta.sum / otherDelta.samples.coerceAtLeast(1))
        .put("changedPixelLumaThreshold", MIN_ABLATION_LUMA_DELTA)
    } finally {
      before.recycle()
      after.recycle()
    }
  }

  private fun photoRegionDelta(
    beforeFile: File,
    afterFile: File,
    photoFrame: PhotoFrameGeometry,
    includeBottomLeft: Boolean,
  ): JSONObject {
    val before = requireNotNull(BitmapFactory.decodeFile(beforeFile.absolutePath)) { "F2_ABLATION_BASELINE_DECODE_FAILED" }
    val after = requireNotNull(BitmapFactory.decodeFile(afterFile.absolutePath)) { "F2_ABLATION_TARGET_DECODE_FAILED" }
    try {
      check(before.width == after.width && before.height == after.height) { "F2_ABLATION_SCREEN_SIZE_CHANGED" }
      val left = photoFrame.leftPx.toInt().coerceIn(0, before.width - 1)
      val top = photoFrame.topPx.toInt().coerceIn(0, before.height - 1)
      val right = photoFrame.rightPx.toInt().coerceIn(left + 1, before.width)
      val bottom = photoFrame.bottomPx.toInt().coerceIn(top + 1, before.height)
      val band = (photoFrame.widthPx * 0.065f).toInt().coerceIn(24, 72)
      val radius = photoFrame.cornerRadiusPx.toInt().coerceAtLeast(band)
      val yStart = (top + radius + 12).coerceAtMost(bottom - 1)
      val yEnd = (bottom - radius - 12).coerceAtLeast(yStart + 1)
      val xEnd = (left + band).coerceAtMost(right)
      val beforePixels = IntArray(before.width * before.height)
      val afterPixels = IntArray(after.width * after.height)
      before.getPixels(beforePixels, 0, before.width, 0, 0, before.width, before.height)
      after.getPixels(afterPixels, 0, after.width, 0, 0, after.width, after.height)
      var samples = 0
      var changed = 0
      var absoluteLumaSum = 0.0
      var maxAbsoluteLumaDelta = 0.0
      fun sample(x: Int, y: Int) {
        val index = y * before.width + x
        val a = beforePixels[index]
        val b = afterPixels[index]
        val lumaA = 0.2126 * android.graphics.Color.red(a) + 0.7152 * android.graphics.Color.green(a) +
          0.0722 * android.graphics.Color.blue(a)
        val lumaB = 0.2126 * android.graphics.Color.red(b) + 0.7152 * android.graphics.Color.green(b) +
          0.0722 * android.graphics.Color.blue(b)
        val delta = kotlin.math.abs(lumaA - lumaB)
        samples++
        absoluteLumaSum += delta
        maxAbsoluteLumaDelta = maxOf(maxAbsoluteLumaDelta, delta)
        if (delta >= MIN_ABLATION_LUMA_DELTA) changed++
      }
      for (y in yStart until yEnd) for (x in left until xEnd) sample(x, y)
      if (includeBottomLeft) {
        val xStart = (left + radius + 12).coerceAtMost(right - 1)
        val xStop = ((left + right) / 2).coerceIn(xStart + 1, right)
        val yStartBottom = (bottom - band).coerceAtLeast(top)
        for (y in yStartBottom until bottom) for (x in xStart until xStop) sample(x, y)
      }
      check(samples > 0) { "F2_ABLATION_PHOTO_ROI_EMPTY" }
      return JSONObject()
        .put("photoLeftEdgeBandPx", listOf(left, yStart, xEnd, yEnd))
        .put("sampleCount", samples)
        .put("changedPixelThresholdLuma", MIN_ABLATION_LUMA_DELTA)
        .put("changedPixels", changed)
        .put("changedFraction", changed.toDouble() / samples)
        .put("meanAbsoluteLumaDelta", absoluteLumaSum / samples)
        .put("maxAbsoluteLumaDelta", maxAbsoluteLumaDelta)
        .put("includedBottomLeftPerimeterBand", includeBottomLeft)
    } finally {
      before.recycle()
      after.recycle()
    }
  }

  private fun clickAndAdvance(tag: String) {
    scrollToTag(tag)
    val node = composeRule.onNodeWithTag(tag)
    node.performSemanticsAction(SemanticsActions.OnClick) { onClick ->
      assertTrue("Inspector control '$tag' did not expose an accepted OnClick action", onClick())
    }
    repeat(2) {
      composeRule.mainClock.advanceTimeByFrame()
      InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
  }

  /**
   * Move the requested Inspector control into a stable, central interaction area with slow,
   * bounded drags in the actual visible panel. ScrollBy semantics accepted deltas but stalled
   * near the panel edge on API36 before placing the P01 control in the safe area. The earlier
   * root-space swipes did scroll, but stopping at first visibility put Wireframe under the
   * status bar. Use unclipped layout coordinates for direction and require the whole chip to
   * settle inside the safe area before interacting.
   */
  private fun scrollToTag(tag: String) {
    val target = composeRule.onNodeWithTag(tag)
    val inspector = composeRule.onNodeWithTag("f2_renderer_inspector")
    val sceneRoot = composeRule.onNodeWithTag("recognition_scene_root")
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val outputDirectory = File(instrumentation.targetContext.filesDir, "api36_f2_inspector").apply { mkdirs() }
    var lastBounds = "unavailable"
    repeat(24) {
      val rootBounds = sceneRoot.fetchSemanticsNode().boundsInRoot
      val viewport = inspector.fetchSemanticsNode().boundsInRoot
      val targetNode = target.fetchSemanticsNode()
      val targetBounds = targetNode.boundsInRoot
      val targetPosition = targetNode.positionInRoot
      val targetSize = targetNode.size
      val visibleTop = maxOf(rootBounds.top, viewport.top)
      val visibleBottom = minOf(rootBounds.bottom, viewport.bottom)
      val visibleHeight = (visibleBottom - visibleTop).coerceAtLeast(1f)
      // Keep the full chip clear of system bars while allowing controls at the end of the
      // scrollable panel to settle. A half-chip margin can demand an impossible extra scroll
      // when the control already has a safe 37px gap to the navigation area.
      val safeMargin = maxOf(16f, targetSize.height * 0.25f)
      val safeTop = visibleTop + safeMargin
      val safeBottom = visibleBottom - safeMargin
      val safeCenter = (safeTop + safeBottom) / 2f
      // boundsInRoot is clipped by the scroll viewport and can be Rect.Zero. positionInRoot
      // plus size preserves the target's actual layout location outside the visible viewport.
      val targetCenter = when {
        targetSize.height > 0 -> targetPosition.y + targetSize.height * 0.5f
        targetBounds.height > 0f -> (targetBounds.top + targetBounds.bottom) / 2f
        tag in setOf("f2_inspector_chip_reset_default", "f2_inspector_chip_close", "f2_inspector_chip_hide_panel") -> safeTop - 1f
        else -> safeBottom + 1f
      }
      val targetTop = if (targetSize.height > 0) targetPosition.y else targetBounds.top
      val targetBottom = if (targetSize.height > 0) targetPosition.y + targetSize.height else targetBounds.bottom
      val fullyVisibleInSafeArea = targetBounds.height > 0f && targetTop >= safeTop && targetBottom <= safeBottom
      lastBounds = "attempt=$it root=$rootBounds viewport=$viewport targetVisibleBounds=$targetBounds " +
        "targetLayoutPosition=$targetPosition targetLayoutSize=$targetSize targetCenter=$targetCenter " +
        "safeArea=[$safeTop,$safeBottom]"
      if (fullyVisibleInSafeArea) {
        target.assertIsDisplayed()
        return
      }

      val offsetToSafeArea = targetCenter - safeCenter
      check(kotlin.math.abs(offsetToSafeArea) >= 1f) { "Inspector target could not enter safe area; $lastBounds" }
      val dragDistance = kotlin.math.abs(offsetToSafeArea)
        .coerceIn(48f, visibleHeight * 0.34f)
      val halfDrag = dragDistance * 0.5f
      val startY = if (offsetToSafeArea > 0f) safeCenter + halfDrag else safeCenter - halfDrag
      val endY = if (offsetToSafeArea > 0f) safeCenter - halfDrag else safeCenter + halfDrag
      val localX = (((viewport.left + viewport.right) * 0.5f) - rootBounds.left)
        .coerceIn(8f, (rootBounds.width - 8f).coerceAtLeast(8f))
      sceneRoot.performTouchInput {
        swipe(
          start = Offset(localX, startY - rootBounds.top),
          end = Offset(localX, endY - rootBounds.top),
          durationMillis = 650L,
        )
      }
      composeRule.mainClock.advanceTimeBy(240L)
    }
    val screenshot = captureScreen(instrumentation, outputDirectory, "f2_inspector_scroll_failure.png")
    throw AssertionError(
      "Inspector control '$tag' did not settle in the safe interaction area; $lastBounds; screenshot=$screenshot",
    )
  }

  private fun publishFileToDownloads(
    context: android.content.Context,
    source: File,
    displayName: String,
    mimeType: String,
  ): Uri? {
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
      val output = context.contentResolver.openOutputStream(uri, "w") ?: error("Downloads output is unavailable")
      output.use { stream -> source.inputStream().use { it.copyTo(stream) } }
      val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
      check(context.contentResolver.update(uri, published, null, null) == 1)
      uri
    } catch (failure: Throwable) {
      android.util.Log.e(
        "FishMaskF2Evidence",
        "Failed to publish $displayName through MediaStore",
        failure,
      )
      context.contentResolver.delete(uri, null, null)
      null
    }
  }

}
