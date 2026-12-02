package com.yujian.fishmasklab.integration.orb.task

import android.graphics.Bitmap
import com.yujian.fishmasklab.runtime.RuntimeBreadcrumbStore
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Tracks the ViewModel-owned display Bitmap and short-lived GL upload readers.
 * Display bitmaps are also exposed to Compose/HWUI, whose last read has no synchronous completion
 * signal. This registry therefore never explicitly recycles them.
 */
class DisplayBitmapLeaseRegistry {
  private data class Entry(
    val generationId: Long,
    val bitmap: Bitmap,
    var readerCount: Int = 0,
    var ownerReleased: Boolean = false,
  )

  private val lock = Any()
  private val entries = mutableMapOf<Long, Entry>()

  fun registerOwner(photoGenerationId: Long, bitmap: Bitmap) {
    require(photoGenerationId > 0L) { "photoGenerationId must be positive" }
    require(!bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) { "Cannot register invalid Bitmap" }
    synchronized(lock) {
      check(photoGenerationId !in entries) { "Bitmap generation already registered: $photoGenerationId" }
      entries[photoGenerationId] = Entry(photoGenerationId, bitmap)
    }
    RuntimeBreadcrumbStore.record(
      event = "BITMAP_DISPLAY_OWNER_REGISTERED",
      status = "SUCCESS",
      module = "DisplayBitmapLeaseRegistry",
      photoGenerationId = photoGenerationId,
      metrics = mapOf("width" to bitmap.width, "height" to bitmap.height, "policy" to "GC_LAST_REFERENCE"),
    )
  }

  fun acquire(photoGenerationId: Long): DisplayBitmapUploadLease? {
    val lease = synchronized(lock) {
      val entry = entries[photoGenerationId] ?: return@synchronized null
      if (entry.ownerReleased || entry.bitmap.isRecycled) return@synchronized null
      entry.readerCount += 1
      Lease(entry, this)
    }
    if (lease != null) {
      RuntimeBreadcrumbStore.record(
        event = "BITMAP_GL_UPLOAD_LEASE_ACQUIRED",
        status = "SUCCESS",
        module = "DisplayBitmapLeaseRegistry",
        photoGenerationId = photoGenerationId,
        metrics = mapOf("activeReaders" to activeLeaseCount(photoGenerationId)),
      )
    }
    return lease
  }

  /** Prevents new GL readers and drops the registry reference once upload readers are done. */
  fun requestOwnerRelease(photoGenerationId: Long) {
    synchronized(lock) {
      val entry = entries[photoGenerationId] ?: return
      entry.ownerReleased = true
      if (entry.readerCount == 0) {
        entries.remove(photoGenerationId)
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "BITMAP_DISPLAY_OWNER_RELEASE_REQUESTED",
      status = "REFERENCE_RELEASED",
      module = "DisplayBitmapLeaseRegistry",
      photoGenerationId = photoGenerationId,
      metrics = mapOf("activeReaders" to activeLeaseCount(photoGenerationId), "explicitRecycle" to false),
    )
  }

  fun activeLeaseCount(photoGenerationId: Long): Int = synchronized(lock) {
    entries[photoGenerationId]?.readerCount ?: 0
  }

  private fun release(entry: Entry) {
    synchronized(lock) {
      val current = entries[entry.generationId]
      if (current !== entry) return
      check(entry.readerCount > 0) { "Bitmap lease count underflow for ${entry.generationId}" }
      entry.readerCount -= 1
      if (entry.ownerReleased && entry.readerCount == 0) {
        entries.remove(entry.generationId)
      }
    }
    RuntimeBreadcrumbStore.record(
      event = "BITMAP_GL_UPLOAD_LEASE_RELEASED",
      status = "SUCCESS",
      module = "DisplayBitmapLeaseRegistry",
      photoGenerationId = entry.generationId,
      metrics = mapOf("activeReaders" to activeLeaseCount(entry.generationId)),
    )
  }

  private class Lease(
    private val entry: Entry,
    private val registry: DisplayBitmapLeaseRegistry,
  ) : DisplayBitmapUploadLease {
    private val closed = AtomicBoolean(false)
    override val photoGenerationId: Long get() = entry.generationId
    override val bitmap: Bitmap get() = entry.bitmap
    override fun close() {
      if (closed.compareAndSet(false, true)) registry.release(entry)
    }
  }
}

interface DisplayBitmapUploadLease : AutoCloseable {
  val photoGenerationId: Long
  val bitmap: Bitmap
}
