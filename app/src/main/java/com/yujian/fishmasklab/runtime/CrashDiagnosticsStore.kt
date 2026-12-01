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
import java.io.IOException
import java.io.PrintWriter
import java.io.StringWriter
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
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
  }

  private val appContext = context.applicationContext
  private val appMetadata = JSONObject().apply {
    put("packageName", appContext.packageName)
    put("appVersion", BuildConfig.VERSION_NAME)
    put("appVersionCode", BuildConfig.VERSION_CODE)
    put("buildSha", BuildConfig.GIT_BUILD_SHA)
    put("deviceModel", Build.MODEL.orEmpty())
    put("androidApi", Build.VERSION.SDK_INT)
  }
  private val installed = AtomicBoolean(false)
  private val writeLock = Any()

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

  /** Reads metadata for this package only. Trace streams are checked and closed without reading. */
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
    val record = JSONObject(appMetadata.toString()).apply {
      put("recordType", "APPLICATION_EXIT_INFO")
      put("category", categoryFor(info.reason))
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
      put("traceAvailability", traceAvailability(info))
    }
    persistRecord(timestampMs, "exit_${stableId}", record)
  }

  /** Returns only persisted JSON evidence, with privacy-sensitive paths and URIs redacted. */
  internal fun exportEntries(): Map<String, ByteArray> = synchronized(writeLock) {
    crashRecordsDir.listFiles()
      .orEmpty()
      .filter { it.isFile && it.extension == "json" }
      .sortedBy { it.name }
      .takeLast(MAX_RETAINED_RECORDS)
      .mapNotNull { file ->
        runCatching {
          val safeText = DiagnosticPrivacySanitizer.sanitizeText(file.readText(Charsets.UTF_8))
          "crash_records/${file.name}" to safeText.toByteArray(Charsets.UTF_8)
        }.getOrNull()
      }
      .toMap(LinkedHashMap())
  }

  private fun persistRecord(timestampMs: Long, stableId: String, record: JSONObject) {
    val fileName = "record_${timestampMs.toString().padStart(13, '0')}_$stableId.json"
    synchronized(writeLock) {
      if (!crashRecordsDir.exists() && !crashRecordsDir.mkdirs()) {
        throw IOException("Unable to create crash diagnostics directory")
      }
      val target = File(crashRecordsDir, fileName)
      if (target.exists()) return
      val temporary = File(crashRecordsDir, ".${fileName}.${UUID.randomUUID()}.tmp")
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
  }

  private fun pruneLocked() {
    val records = crashRecordsDir.listFiles()
      .orEmpty()
      .filter { it.isFile && it.extension == "json" }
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
  private fun traceAvailability(info: ApplicationExitInfo): String = try {
    val stream = info.traceInputStream
    if (stream == null) {
      "UNAVAILABLE"
    } else {
      stream.close()
      "AVAILABLE_NOT_READ"
    }
  } catch (_: SecurityException) {
    "ACCESS_DENIED"
  } catch (_: IOException) {
    "UNAVAILABLE"
  } catch (_: Exception) {
    "CHECK_FAILED"
  }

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
