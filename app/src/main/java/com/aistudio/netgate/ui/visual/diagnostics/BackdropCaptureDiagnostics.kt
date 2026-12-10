package com.aistudio.netgate.ui.visual.diagnostics

import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.ui.visual.engine.BackdropCaptureSnapshot
import com.aistudio.netgate.ui.visual.engine.BackdropCaptureStats
import com.aistudio.netgate.ui.visual.engine.NativeBackdropBlurHolder
import java.util.concurrent.atomic.AtomicLong

/**
 * Pull-based, debug-only registry of backdrop capture stats.
 *
 * This object only observes. It never schedules work, never polls and never touches rendering.
 * [snapshotNow] samples the registered holders when it is called.
 */
object BackdropCaptureDiagnostics {

    data class BackdropCaptureEntry(
        val holderId: String,
        val snapshot: BackdropCaptureSnapshot,
        val sampledAtMs: Long
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, BackdropCaptureStats>()
    private val idCounter = AtomicLong(0L)

    private const val MAX_ENTRIES = 8

    fun register(stats: BackdropCaptureStats): String {
        if (!BuildConfig.DEBUG) return ""
        val id = "backdrop-${idCounter.incrementAndGet()}"
        register(id, stats)
        return id
    }

    fun register(holderId: String, stats: BackdropCaptureStats) {
        if (!BuildConfig.DEBUG) return
        synchronized(lock) {
            // Reinsert so the most recently registered entry is treated as newest.
            entries.remove(holderId)
            entries[holderId] = stats
            pruneLocked()
        }
    }

    fun register(holder: NativeBackdropBlurHolder): String = register(holder.stats)

    fun unregister(stats: BackdropCaptureStats) {
        if (!BuildConfig.DEBUG) return
        synchronized(lock) {
            val keys = entries.entries.filter { it.value === stats }.map { it.key }.toList()
            keys.forEach { entries.remove(it) }
        }
    }

    fun unregister(holder: NativeBackdropBlurHolder) = unregister(holder.stats)

    fun unregister(holderId: String) {
        if (!BuildConfig.DEBUG) return
        synchronized(lock) { entries.remove(holderId) }
    }

    fun clearAll() {
        synchronized(lock) { entries.clear() }
    }

    fun snapshotNow(): List<BackdropCaptureEntry> {
        if (!BuildConfig.DEBUG) return emptyList()
        val sampledAtMs = System.currentTimeMillis()
        synchronized(lock) {
            pruneLocked()
            return entries.map { (id, stats) ->
                BackdropCaptureEntry(id, stats.snapshot(), sampledAtMs)
            }
        }
    }

    fun summaryText(): String? {
        if (!BuildConfig.DEBUG) return null
        val entries = snapshotNow()
        if (entries.isEmpty()) return null
        return buildString {
            appendLine("Backdrop capture: ${entries.size} holder(s)")
            entries.forEach { entry ->
                val s = entry.snapshot
                append("holder=${entry.holderId}")
                append(" sourceRecords=${s.sourceRecordCount}")
                append(" bucketRecords=${s.bucketRecordCount}")
                append(" contentRecords=${s.contentRecordCount}")
                append(" consumerInvalidations=${s.consumerInvalidationCount}")
                append(" sourceInvalidations=${s.sourceInvalidationCount}")
                append(" contentInvalidations=${s.contentInvalidationCount}")
                append(" scrollInvalidations=${s.scrollInvalidationCount}")
                append(" activeBuckets=${s.activeBucketCount}")
                append(" recordingTimeMs=${s.recordingTimeMillis}")
                append(" released=${s.released}")
                appendLine()
            }
        }.trimEnd()
    }

    private fun pruneLocked() {
        // Remove released entries first, oldest first.
        while (entries.size > MAX_ENTRIES) {
            val releasedKey = entries.keys.firstOrNull { key ->
                runCatching { entries[key]?.snapshot()?.released == true }.getOrDefault(false)
            }
            val keyToRemove = releasedKey ?: entries.keys.firstOrNull()
            if (keyToRemove == null) break
            entries.remove(keyToRemove)
        }
    }
}