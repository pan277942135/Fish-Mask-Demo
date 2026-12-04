package com.yujian.fishmasklab.runtime

import android.content.Context
import android.os.Process
import android.os.SystemClock
import com.example.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import org.json.JSONObject

/**
 * Bounded event journal. High-frequency render receipts stay in process memory and are merged into
 * diagnostic exports; durable lifecycle and failure events remain synchronously persisted.
 */
object RuntimeBreadcrumbStore {
  private const val MAX_FILE_BYTES = 512 * 1024L
  private const val MAX_MEMORY_RECORDS = 256
  private const val MAX_VOLATILE_RECORDS = 8_192
  private val lock = Any()
  private val processSessionId = UUID.randomUUID().toString()
  private val eventSequence = AtomicLong(0L)
  private val memoryRecords = ArrayDeque<String>()
  private val volatileRecords = ArrayDeque<String>()
  @Volatile private var directory: File? = null
  @Volatile private var lastWriteFailure: String? = null
  private var volatileDroppedRecordCount = 0L

  fun initialize(context: Context) {
    val root = File(context.applicationContext.filesDir, "runtime_diagnostics")
    synchronized(lock) {
      if (!root.exists() && !root.mkdirs()) {
        lastWriteFailure = "Unable to create runtime diagnostics directory"
        return
      }
      directory = root
    }
  }

  /**
   * Durable events are synchronously appended so lifecycle boundaries and failures survive a
   * process exit. Non-durable high-frequency render events are buffered in bounded memory and are
   * included in [snapshotJsonl] while this process remains alive.
   */
  fun record(
    event: String,
    status: String,
    module: String,
    errorCode: String? = null,
    photoGenerationId: Long = 0L,
    taskId: Long = 0L,
    sessionId: String? = null,
    hostInstanceId: String = "unknown",
    contextEpoch: Long = 0L,
    layoutRevision: Long = 0L,
    replayToken: Long = 0L,
    metrics: Map<String, Any?> = emptyMap(),
    durable: Boolean = true,
  ) {
    val nowMs = System.currentTimeMillis()
    val nowMonoNs = SystemClock.elapsedRealtimeNanos()
    val values = DiagnosticPrivacySanitizer.sanitizeMap(metrics.filterValues { it != null }.mapValues { it.value!! })
    val sequence = eventSequence.incrementAndGet()
    val safeFailureCode = errorCode?.let(DiagnosticPrivacySanitizer::sanitizeText)
      ?: values["failureCode"] ?: JSONObject.NULL
    val line = JSONObject().apply {
      put("processSessionId", processSessionId)
      put("buildSha", BuildConfig.GIT_BUILD_SHA)
      put("eventId", "$processSessionId:$sequence")
      put("eventSequence", sequence)
      put("eventType", DiagnosticPrivacySanitizer.sanitizeText(event))
      put("timestampEpochMs", nowMs)
      put("timestampUtc", formatUtc(nowMs))
      put("timestampMonoNs", nowMonoNs)
      put("timestampMonotonicNs", nowMonoNs)
      put("pid", Process.myPid())
      put("threadName", Thread.currentThread().name)
      put("frameId", values["frameId"] ?: JSONObject.NULL)
      put("contourIdentity", values["contourIdentity"] ?: JSONObject.NULL)
      put("branchId", values["branchId"] ?: JSONObject.NULL)
      put("sourceOwner", values["sourceOwner"] ?: DiagnosticPrivacySanitizer.sanitizeText(module))
      put("targetOwner", values["targetOwner"] ?: JSONObject.NULL)
      put("durationMs", values["durationMs"] ?: JSONObject.NULL)
      put("failureCode", safeFailureCode)
      put("failureReason", values["failureReason"] ?: values["message"] ?: JSONObject.NULL)
      put("photoGenerationId", photoGenerationId)
      put("taskId", taskId)
      put("sessionId", sessionId?.let(DiagnosticPrivacySanitizer::sanitizeText) ?: JSONObject.NULL)
      put("hostInstanceId", hostInstanceId)
      put("contextEpoch", contextEpoch)
      put("layoutRevision", layoutRevision)
      put("replayToken", replayToken)
      put("module", DiagnosticPrivacySanitizer.sanitizeText(module))
      put("event", DiagnosticPrivacySanitizer.sanitizeText(event))
      put("status", DiagnosticPrivacySanitizer.sanitizeText(status))
      put("errorCode", errorCode?.let(DiagnosticPrivacySanitizer::sanitizeText) ?: JSONObject.NULL)
      put("metrics", DiagnosticPrivacySanitizer.sanitizeMapToJson(values))
    }.toString()
    synchronized(lock) {
      memoryRecords.addLast(line)
      while (memoryRecords.size > MAX_MEMORY_RECORDS) memoryRecords.removeFirst()
      if (!durable) {
        volatileRecords.addLast(line)
        while (volatileRecords.size > MAX_VOLATILE_RECORDS) {
          volatileRecords.removeFirst()
          volatileDroppedRecordCount++
        }
        return
      }
      val root = directory ?: return
      try {
        val target = File(root, "runtime_breadcrumbs.jsonl")
        val encoded = (line + "\n").toByteArray(Charsets.UTF_8)
        if (target.length() + encoded.size > MAX_FILE_BYTES) rotateLocked(root, target)
        FileOutputStream(target, true).use { output ->
          output.write(encoded)
          output.fd.sync()
        }
        lastWriteFailure = null
      } catch (failure: Exception) {
        lastWriteFailure = "${failure.javaClass.simpleName}: ${failure.message.orEmpty()}"
      }
    }
  }

  fun snapshotJsonl(): String = synchronized(lock) {
    val root = directory
    if (root == null) return@synchronized memoryRecords.joinToString(separator = "", postfix = if (memoryRecords.isEmpty()) "" else "\n") { "$it\n" }
    val rotated = File(root, "runtime_breadcrumbs.jsonl.1")
    val current = File(root, "runtime_breadcrumbs.jsonl")
    val records = buildList {
      if (rotated.isFile) addAll(rotated.readLines(Charsets.UTF_8))
      if (current.isFile) addAll(current.readLines(Charsets.UTF_8))
      addAll(volatileRecords)
    }.filter(String::isNotBlank)
    if (records.isEmpty()) {
      return@synchronized memoryRecords.joinToString(separator = "", postfix = if (memoryRecords.isEmpty()) "" else "\n") { "$it\n" }
    }
    records.mapIndexed { index, line ->
      val json = runCatching { JSONObject(line) }.getOrNull()
      SnapshotRecord(
        line = line,
        timestampEpochMs = json?.optLong("timestampEpochMs", Long.MAX_VALUE) ?: Long.MAX_VALUE,
        timestampMonoNs = json?.optLong("timestampMonoNs", Long.MAX_VALUE) ?: Long.MAX_VALUE,
        eventSequence = json?.optLong("eventSequence", Long.MAX_VALUE) ?: Long.MAX_VALUE,
        insertionIndex = index,
      )
    }.sortedWith(
      compareBy<SnapshotRecord> { it.timestampEpochMs }
        .thenBy { it.timestampMonoNs }
        .thenBy { it.eventSequence }
        .thenBy { it.insertionIndex },
    ).joinToString(separator = "", postfix = "\n") { "${it.line}\n" }
  }

  /**
   * Returns a bounded in-memory tail for live observers. Copy under the writer lock, but leave
   * JSONL formatting to the caller so instrumentation does not hold the GL writer lock while
   * rereading, parsing, and sorting the durable event history.
   */
  fun snapshotRecentJsonl(): String {
    val recent = synchronized(lock) { memoryRecords.toList() }
    return recent.joinToString(separator = "", postfix = if (recent.isEmpty()) "" else "\n") { "$it\n" }
  }

  /** Returns the build SHA recorded by this pid before a historical system exit timestamp. */
  fun buildShaForHistoricalExit(pid: Int, exitTimestampMs: Long): String? = synchronized(lock) {
    val root = directory ?: return@synchronized null
    val candidates = listOf(
      File(root, "runtime_breadcrumbs.jsonl.1"),
      File(root, "runtime_breadcrumbs.jsonl"),
    )
    candidates.asSequence()
      .filter { it.isFile }
      .flatMap { file ->
        runCatching { file.readLines(Charsets.UTF_8).asSequence() }.getOrDefault(emptySequence())
      }
      .mapNotNull { line ->
        runCatching { JSONObject(line) }.getOrNull()?.let { json ->
          val timestamp = json.optLong("timestampEpochMs", Long.MAX_VALUE)
          if (json.optInt("pid", -1) == pid && timestamp <= exitTimestampMs) {
            timestamp to json.optString("buildSha").takeIf(String::isNotBlank)
          } else null
        }
      }
      .filter { it.second != null }
      .maxByOrNull { it.first }
      ?.second
  }

  fun statusJson(): JSONObject = JSONObject().apply {
    put("status", if (lastWriteFailure == null) "AVAILABLE" else "WRITE_FAILED")
    put("path", "runtime_diagnostics/runtime_breadcrumbs.jsonl")
    put("rotatedPath", "runtime_diagnostics/runtime_breadcrumbs.jsonl.1")
    put("lastWriteFailure", lastWriteFailure ?: JSONObject.NULL)
    put("processSessionId", processSessionId)
    put("eventSequence", eventSequence.get())
    put("volatileBufferedRecordCount", synchronized(lock) { volatileRecords.size })
    put("volatileDroppedRecordCount", synchronized(lock) { volatileDroppedRecordCount })
    put("retentionBytesPerFile", MAX_FILE_BYTES)
  }

  private data class SnapshotRecord(
    val line: String,
    val timestampEpochMs: Long,
    val timestampMonoNs: Long,
    val eventSequence: Long,
    val insertionIndex: Int,
  )

  private fun rotateLocked(root: File, target: File) {
    val rotated = File(root, "runtime_breadcrumbs.jsonl.1")
    if (rotated.exists() && !rotated.delete()) throw IOException("Unable to remove previous breadcrumb segment")
    if (target.exists() && !target.renameTo(rotated)) throw IOException("Unable to rotate breadcrumb segment")
  }

  private fun formatUtc(timestampMs: Long): String = SimpleDateFormat(
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    Locale.US,
  ).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(timestampMs))
}
