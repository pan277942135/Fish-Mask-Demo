package com.yujian.fishmasklab.runtime

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.os.Process
import androidx.annotation.RequiresApi
import com.example.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess
import org.json.JSONObject

/** Persists bounded process-exit evidence separately from recognition telemetry. */
class CrashDiagnosticsStore(
  context: Context,
  private val crashRecordsDir: File = File(context.applicationContext.filesDir, "runtime-diagnostics/crashes"),
  private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
  companion object {
    const val MAX_RETAINED_RECORDS = 10
    private const val EXIT_QUERY_LIMIT = 20
    private const val MAX_TRACE_BYTES = 512 * 1024
  }

  private val appContext = context.applicationContext
  private val appMetadata = JSONObject().apply {
    put("packageName", appContext.packageName)
    put("deviceModel", Build.MODEL.orEmpty())
    put("androidApi", Build.VERSION.SDK_INT)
  }
  private val installed = AtomicBoolean(false)
  private val writeLock = Any()
  private val traceExecutor = Executors.newSingleThreadExecutor(ThreadFactory { runnable ->
    Thread(runnable, "CrashTraceReader").apply { isDaemon = true }
  })

  /** Installs a synchronous, best-effort handler and then delegates to Android's prior handler. */
  fun installUncaughtExceptionHandler() {
    if (!installed.compareAndSet(false, true)) return
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    val writing = AtomicBoolean(false)
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      if (writing.compareAndSet(false, true)) {
        runCatching { persistJavaCrash(thread, throwable) }
      }
      if (previous != null) {
        previous.uncaughtException(thread, throwable)
      } else {
        Process.killProcess(Process.myPid())
        exitProcess(10)
      }
    }
  }

  /** Reads process exit metadata now and reads available traces later on a bounded worker. */
  fun captureHistoricalProcessExits(): Int {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
    return runCatching { Api30.capture(this, appContext) }.getOrDefault(0)
  }

  @Suppress("DEPRECATION")
  internal fun persistJavaCrash(thread: Thread, throwable: Throwable) {
    val timestampMs = clockMs()
    val stackTrace = StringWriter().also { writer ->
      PrintWriter(writer).use { throwable.printStackTrace(it) }
    }.toString()
    val record = JSONObject(appMetadata.toString()).apply {
      put("recordType", "UNCAUGHT_EXCEPTION")
      put("category", "JAVA_CRASH")
      put("appVersion", BuildConfig.VERSION_NAME)
      put("appVersionCode", BuildConfig.VERSION_CODE)
      put("buildSha", BuildConfig.GIT_BUILD_SHA)
      put("timestampMs", timestampMs)
      put("timestampUtc", formatUtc(timestampMs))
      put("threadName", thread.name)
      put("threadId", thread.id)
      put("exceptionType", throwable.javaClass.name)
      put("message", throwable.message ?: "")
      put("stackTrace", stackTrace)
    }
    persistRecord(timestampMs, "java_${thread.id}_${UUID.randomUUID()}", record)
  }

  @RequiresApi(Build.VERSION_CODES.R)
  internal fun persistHistoricalExit(info: ApplicationExitInfo) {
    val timestampMs = info.timestamp
    val reasonName = reasonName(info.reason)
    val stableId = stableExitId(info)
    val target = recordFile(timestampMs, "exit_$stableId")
    val existing = if (target.isFile) runCatching { JSONObject(target.readText(Charsets.UTF_8)) }.getOrNull() else null
    val shouldResumePendingRead = existing != null && (
      existing.optString("traceStatus") in setOf("READ_PENDING", "READ_NOT_SCHEDULED") ||
        existing.optString("buildAssociation") == "LOOKUP_PENDING"
      )
    if (existing != null && !shouldResumePendingRead) return
    if (existing == null) {
      val record = JSONObject(appMetadata.toString()).apply {
        put("recordType", "APPLICATION_EXIT_INFO")
        put("category", categoryFor(info.reason))
        put("observerAppVersion", BuildConfig.VERSION_NAME)
        put("observerAppVersionCode", BuildConfig.VERSION_CODE)
        put("observerBuildSha", BuildConfig.GIT_BUILD_SHA)
        put("buildSha", JSONObject.NULL)
        put("buildAssociation", "LOOKUP_PENDING")
        put("sameBuildAsObserver", JSONObject.NULL)
        put("timestampMs", timestampMs)
        put("timestampUtc", formatUtc(timestampMs))
        put("capturedAtUtc", formatUtc(clockMs()))
        put("processName", info.processName.orEmpty())
        put("pid", info.pid)
        put("reason", info.reason)
        put("reasonName", reasonName)
        put("description", info.description.orEmpty())
        put("importance", info.importance)
        put("status", info.status)
        put("pssKb", info.pss)
        put("rssKb", info.rss)
        put("traceAvailability", "READ_PENDING")
        put("traceStatus", "READ_PENDING")
        put("traceLimitBytes", MAX_TRACE_BYTES)
      }
      persistRecord(timestampMs, "exit_${stableId}", record)
    }
    try {
      traceExecutor.execute {
        val exitedBuildSha = RuntimeBreadcrumbStore.buildShaForHistoricalExit(info.pid, timestampMs)
        updateHistoricalBuildAssociation(target, exitedBuildSha)
        readHistoricalTrace(info, target, stableId)
      }
    } catch (_: java.util.concurrent.RejectedExecutionException) {
      updateHistoricalBuildAssociation(target, null)
      updateTraceMetadata(target, "READ_NOT_SCHEDULED", "EXECUTOR_REJECTED", 0, null, null)
    }
  }

  /** Returns only persisted JSON evidence, with privacy-sensitive paths and URIs redacted. */
  internal fun exportEntries(): Map<String, ByteArray> = synchronized(writeLock) {
    crashRecordsDir.listFiles()
      .orEmpty()
      .filter { it.isFile && it.name.startsWith("record_") && it.extension == "json" }
      .sortedBy { it.name }
      .takeLast(MAX_RETAINED_RECORDS)
      .mapNotNull { file ->
        runCatching {
          val safeText = DiagnosticPrivacySanitizer.sanitizeText(file.readText(Charsets.UTF_8))
          "crash_records/${file.name}" to safeText.toByteArray(Charsets.UTF_8)
        }.getOrNull()
      }
      .toMap(LinkedHashMap())
      .also { entries ->
        crashRecordsDir.listFiles().orEmpty()
          .filter { it.isFile && it.name.startsWith("trace_") && it.extension == "txt" }
          .sortedBy { it.name }
          .takeLast(MAX_RETAINED_RECORDS)
          .forEach { file ->
            runCatching {
              val safeText = DiagnosticPrivacySanitizer.sanitizeText(file.readText(Charsets.UTF_8))
              entries["exit_traces/${file.name}"] = safeText.toByteArray(Charsets.UTF_8)
            }
          }
      }
  }

  private fun persistRecord(timestampMs: Long, stableId: String, record: JSONObject): File {
    val target = recordFile(timestampMs, stableId)
    synchronized(writeLock) {
      if (!crashRecordsDir.exists() && !crashRecordsDir.mkdirs()) {
        throw IOException("Unable to create crash diagnostics directory")
      }
      if (target.exists()) return target
      val temporary = File(crashRecordsDir, ".${target.name}.${UUID.randomUUID()}.tmp")
      try {
        FileOutputStream(temporary).use { output ->
          output.write(record.toString(2).toByteArray(Charsets.UTF_8))
          output.fd.sync()
        }
        if (!temporary.renameTo(target)) throw IOException("Unable to atomically persist crash diagnostics")
        pruneLocked()
      } finally {
        if (temporary.exists()) temporary.delete()
      }
    }
    return target
  }

  private fun pruneLocked() {
    val records = crashRecordsDir.listFiles()
      .orEmpty()
      .filter { it.isFile && it.name.startsWith("record_") && it.extension == "json" }
      .sortedBy { it.name }
    records.dropLast(MAX_RETAINED_RECORDS).forEach { it.delete() }
  }

  private fun stableExitId(info: ApplicationExitInfo): String {
    val identity = "${info.timestamp}|${info.pid}|${info.reason}|${info.processName.orEmpty()}"
    return MessageDigest.getInstance("SHA-256")
      .digest(identity.toByteArray(Charsets.UTF_8))
      .take(12)
      .joinToString("") { "%02x".format(it) }
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private fun readHistoricalTrace(info: ApplicationExitInfo, recordFile: File, stableId: String) {
    try {
      val stream = info.traceInputStream
      if (stream == null) {
        updateTraceMetadata(recordFile, "UNAVAILABLE", "NO_TRACE_STREAM", 0, null, null)
        return
      }
      val (bytes, truncated) = stream.use(::readBounded)
      val digest = MessageDigest.getInstance("SHA-256")
        .digest(bytes)
        .joinToString("") { "%02x".format(it) }
      if (info.reason == ApplicationExitInfo.REASON_ANR) {
        val text = decodeStrictText(bytes)
        if (text == null) {
          updateTraceMetadata(recordFile, "NOT_EXPORTED", "ANR_TRACE_NOT_UTF8_TEXT", bytes.size, digest, null)
        } else {
          val traceFile = File(crashRecordsDir, "trace_${info.timestamp}_$stableId.txt")
          persistTextTrace(traceFile, DiagnosticPrivacySanitizer.sanitizeText(text))
          updateTraceMetadata(
            recordFile,
            if (truncated) "TEXT_EXPORTED_TRUNCATED" else "TEXT_EXPORTED",
            "ANR_TEXT",
            bytes.size,
            digest,
            "exit_traces/${traceFile.name}",
          )
        }
      } else if (info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
        updateTraceMetadata(
          recordFile,
          if (truncated) "BINARY_READ_TRUNCATED_NOT_EXPORTED" else "BINARY_READ_NOT_EXPORTED",
          "NATIVE_TRACE_BINARY_NOT_EXPORTED_AS_TEXT",
          bytes.size,
          digest,
          null,
        )
      } else {
        updateTraceMetadata(recordFile, "READ_NOT_EXPORTED", "EXIT_REASON_NOT_TRACE_EXPORTABLE", bytes.size, digest, null)
      }
    } catch (_: SecurityException) {
      updateTraceMetadata(recordFile, "ACCESS_DENIED", "TRACE_ACCESS_DENIED", 0, null, null)
    } catch (_: IOException) {
      updateTraceMetadata(recordFile, "READ_FAILED", "TRACE_IO_ERROR", 0, null, null)
    } catch (failure: Exception) {
      updateTraceMetadata(recordFile, "READ_FAILED", failure.javaClass.simpleName, 0, null, null)
    }
  }

  private fun readBounded(input: InputStream): Pair<ByteArray, Boolean> {
    val output = java.io.ByteArrayOutputStream(minOf(MAX_TRACE_BYTES, 16 * 1024))
    val buffer = ByteArray(8 * 1024)
    while (output.size() < MAX_TRACE_BYTES) {
      val count = input.read(buffer, 0, minOf(buffer.size, MAX_TRACE_BYTES - output.size()))
      if (count < 0) return output.toByteArray() to false
      if (count == 0) {
        val nextByte = input.read()
        if (nextByte < 0) return output.toByteArray() to false
        output.write(nextByte)
        continue
      }
      output.write(buffer, 0, count)
    }
    return output.toByteArray() to (input.read() >= 0)
  }

  private fun decodeStrictText(bytes: ByteArray): String? = try {
    StandardCharsets.UTF_8.newDecoder()
      .onMalformedInput(CodingErrorAction.REPORT)
      .onUnmappableCharacter(CodingErrorAction.REPORT)
      .decode(ByteBuffer.wrap(bytes))
      .toString()
  } catch (_: java.nio.charset.CharacterCodingException) {
    null
  }

  private fun persistTextTrace(file: File, text: String) {
    synchronized(writeLock) {
      if (!crashRecordsDir.exists() && !crashRecordsDir.mkdirs()) throw IOException("Unable to create trace directory")
      val temporary = File(crashRecordsDir, ".${file.name}.${UUID.randomUUID()}.tmp")
      try {
        FileOutputStream(temporary).use { output ->
          output.write(text.toByteArray(Charsets.UTF_8))
          output.fd.sync()
        }
        if (!temporary.renameTo(file)) throw IOException("Unable to persist bounded ANR trace")
      } finally {
        if (temporary.exists()) temporary.delete()
      }
    }
  }

  private fun updateTraceMetadata(
    recordFile: File,
    traceStatus: String,
    availability: String,
    bytesRead: Int,
    sha256: String?,
    exportPath: String?,
  ) {
    synchronized(writeLock) {
      if (!recordFile.isFile) return
      val record = JSONObject(recordFile.readText(Charsets.UTF_8)).apply {
        put("traceStatus", traceStatus)
        put("traceAvailability", availability)
        put("traceBytesRead", bytesRead)
        put("traceSha256", sha256 ?: JSONObject.NULL)
        put("traceExportPath", exportPath ?: JSONObject.NULL)
      }
      val temporary = File(crashRecordsDir, ".${recordFile.name}.${UUID.randomUUID()}.tmp")
      try {
        FileOutputStream(temporary).use { output ->
          output.write(record.toString(2).toByteArray(Charsets.UTF_8))
          output.fd.sync()
        }
        if (!temporary.renameTo(recordFile)) throw IOException("Unable to update trace metadata")
      } finally {
        if (temporary.exists()) temporary.delete()
      }
    }
  }

  private fun updateHistoricalBuildAssociation(recordFile: File, buildSha: String?) {
    synchronized(writeLock) {
      if (!recordFile.isFile) return
      val record = JSONObject(recordFile.readText(Charsets.UTF_8)).apply {
        put("buildSha", buildSha ?: JSONObject.NULL)
        put("buildAssociation", if (buildSha == null) "UNKNOWN" else "PERSISTED_PID_BREADCRUMB")
        put("sameBuildAsObserver", buildSha?.let { it == BuildConfig.GIT_BUILD_SHA } ?: JSONObject.NULL)
      }
      val temporary = File(crashRecordsDir, ".${recordFile.name}.${UUID.randomUUID()}.tmp")
      try {
        FileOutputStream(temporary).use { output ->
          output.write(record.toString(2).toByteArray(Charsets.UTF_8))
          output.fd.sync()
        }
        if (!temporary.renameTo(recordFile)) throw IOException("Unable to update historical build association")
      } finally {
        if (temporary.exists()) temporary.delete()
      }
    }
  }

  private fun recordFile(timestampMs: Long, stableId: String): File = File(
    crashRecordsDir,
    "record_${timestampMs.toString().padStart(13, '0')}_$stableId.json",
  )

  private fun categoryFor(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_CRASH -> "JAVA_CRASH"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
    ApplicationExitInfo.REASON_ANR -> "ANR"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
    else -> "OTHER_EXIT"
  }

  private fun reasonName(reason: Int): String = when (reason) {
    ApplicationExitInfo.REASON_CRASH -> "REASON_CRASH"
    ApplicationExitInfo.REASON_CRASH_NATIVE -> "REASON_CRASH_NATIVE"
    ApplicationExitInfo.REASON_ANR -> "REASON_ANR"
    ApplicationExitInfo.REASON_LOW_MEMORY -> "REASON_LOW_MEMORY"
    else -> "REASON_$reason"
  }

  private fun formatUtc(timestampMs: Long): String = SimpleDateFormat(
    "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
    Locale.US,
  ).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date(timestampMs))

  @RequiresApi(Build.VERSION_CODES.R)
  private object Api30 {
    fun capture(store: CrashDiagnosticsStore, context: Context): Int {
      val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0
      val exits = activityManager.getHistoricalProcessExitReasons(
        context.packageName,
        0,
        EXIT_QUERY_LIMIT,
      )
      var saved = 0
      for (exit in exits) {
        if (runCatching { store.persistHistoricalExit(exit) }.isSuccess) saved++
      }
      return saved
    }
  }
}
