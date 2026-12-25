package com.aistudio.netgate.diagnostics

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Local export workflow for already-redacted diagnostic export batches.
 *
 * This component never performs redaction. Callers must provide a
 * [DiagnosticExportBatch] produced by [DiagnosticExportRedactor].
 */
object DiagnosticExportFileManager {
    const val DEFAULT_MAX_EXPORT_BYTES: Long = 5L * 1024L * 1024L
    const val EXPORT_DIRECTORY_NAME: String = "diagnostics"
    const val EXPORT_FILE_PREFIX: String = "netgate-diagnostic-export-"
    const val EXPORT_FILE_SUFFIX: String = ".json"
    const val MIME_TYPE: String = "application/json"

    /**
     * Retention policy for diagnostics exports in the app-private cache directory.
     *
     * Exports older than this age are eligible for cleanup. Recently written or
     * shared files are protected by an additional grace period so active shares
     * are not removed while another app may still read them.
     */
    const val DEFAULT_RETENTION_MAX_AGE_MS: Long = 24L * 60L * 60L * 1000L

    /** Maximum number of published diagnostics exports retained after cleanup. */
    const val DEFAULT_RETENTION_MAX_FILES: Int = 10

    /** Files newer than this grace period are never removed by cleanup. */
    const val ACTIVE_FILE_GRACE_MS: Long = 60L * 1000L

    /**
     * Maximum number of shared exports tracked for active-share protection.
     *
     * Share completion and chooser cancellation cannot be observed reliably, so
     * tracking is intentionally bounded. Older entries are evicted first.
     */
    const val MAX_TRACKED_SHARED_EXPORTS: Int = DEFAULT_RETENTION_MAX_FILES

    private val exportLock = Any()

    /**
     * Temporary files that are currently being written. These are protected from
     * cleanup until the write completes or fails. This set is bounded by the
     * number of in-flight writes, which is serialized by [exportLock].
     */
    private val activeWrites = java.util.LinkedHashSet<File>()

    /**
     * Shared exports that may still be in use by another app. Values are the time
     * at which protection started. Entries are removed after
     * [ACTIVE_FILE_GRACE_MS] or when the bounded capacity is exceeded. This is a
     * best-effort, conservative strategy because share completion cannot be
     * observed reliably.
     */
    private val sharedExports = object : LinkedHashMap<File, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<File, Long>?): Boolean =
            size > MAX_TRACKED_SHARED_EXPORTS
    }

    fun export(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File = writeExportFile(context, batch, maxBytes)

    fun export(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Int
    ): File = writeExportFile(context, batch, maxBytes.toLong())

    fun exportOrNull(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File? = runCatching { writeExportFile(context, batch, maxBytes) }.getOrNull()

    fun exportResult(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): Result<File> = runCatching { writeExportFile(context, batch, maxBytes) }

    fun writeExportFile(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File = synchronized(exportLock) {
        runCatching { cleanupStaleExports(context) }
        val json = DiagnosticExportJsonSerializer.serialize(batch)
        val bytes = json.toByteArray(Charsets.UTF_8)
        if (bytes.size.toLong() > maxBytes) {
            throw IllegalArgumentException("Diagnostic export exceeds the maximum allowed size")
        }

        val directory = File(context.cacheDir, EXPORT_DIRECTORY_NAME).apply { mkdirs() }
        if (!directory.isDirectory) {
            throw IOException("Diagnostic export directory is unavailable")
        }

        val temporaryFile = File(directory, ".${UUID.randomUUID()}$EXPORT_FILE_SUFFIX.tmp")
        val finalFile = File(directory, "$EXPORT_FILE_PREFIX${UUID.randomUUID()}$EXPORT_FILE_SUFFIX")
        activeWrites.add(temporaryFile.absoluteFile)
        try {
            temporaryFile.writeBytes(bytes)
            if (temporaryFile.length() > maxBytes) {
                throw IllegalArgumentException("Diagnostic export exceeds the maximum allowed size")
            }
            if (finalFile.exists() && !finalFile.delete()) {
                throw IOException("Unable to replace an existing diagnostic export file")
            }
            if (!temporaryFile.renameTo(finalFile)) {
                temporaryFile.copyTo(finalFile, overwrite = true)
                if (!temporaryFile.delete()) {
                    // Best effort cleanup; the published file is already complete.
                }
            }
            if (!finalFile.isFile || finalFile.length() != bytes.size.toLong()) {
                throw IOException("Diagnostic export file is incomplete")
            }
            // Completed exports are not retained as permanently protected. They rely
            // on the normal retention age policy and the short active-file grace.
            return finalFile
        } catch (throwable: Throwable) {
            temporaryFile.delete()
            finalFile.delete()
            throw throwable
        } finally {
            activeWrites.remove(temporaryFile.absoluteFile)
        }
    }

    fun writeExportFile(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Int
    ): File = writeExportFile(context, batch, maxBytes.toLong())

    fun createExportFile(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File = writeExportFile(context, batch, maxBytes)

    fun exportToCacheFile(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File = writeExportFile(context, batch, maxBytes)

    fun exportBatch(
        context: Context,
        batch: DiagnosticExportBatch,
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): File = writeExportFile(context, batch, maxBytes)

    fun exportAndShare(
        context: Context,
        batch: DiagnosticExportBatch,
        chooserTitle: String = "Export Diagnostic Report",
        maxBytes: Long = DEFAULT_MAX_EXPORT_BYTES
    ): Boolean {
        val file = exportOrNull(context, batch, maxBytes) ?: return false
        return share(context, file, chooserTitle)
    }

    fun cleanupStaleExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = synchronized(exportLock) {
        try {
            val directory = File(context.cacheDir, EXPORT_DIRECTORY_NAME)
            if (!directory.isDirectory) return 0
            val files = directory.listFiles() ?: return 0
            pruneTracking(nowMs)
            val protected = protectedFiles.map { it.absoluteFile }.toSet() +
                activeWrites.map { it.absoluteFile }.toSet() +
                sharedExports.keys.map { it.absoluteFile }.toSet()
            var deleted = 0

            val published = files.filter { file ->
                file.isFile && file.name.startsWith(EXPORT_FILE_PREFIX) && file.name.endsWith(EXPORT_FILE_SUFFIX)
            }
            val temporary = files.filter { file ->
                file.isFile && file.name.startsWith(".") && file.name.endsWith(".tmp")
            }

            fun isProtected(file: File): Boolean =
                file.absoluteFile in protected || nowMs - file.lastModified() < ACTIVE_FILE_GRACE_MS

            fun deleteIfEligible(file: File): Boolean {
                if (isProtected(file)) return false
                return if (file.delete()) {
                    deleted++
                    true
                } else {
                    false
                }
            }

            val cutoff = nowMs - maxAgeMs
            for (file in temporary) {
                if (!isProtected(file) && file.lastModified() < cutoff) {
                    deleteIfEligible(file)
                }
            }
            for (file in published) {
                if (!isProtected(file) && file.lastModified() < cutoff) {
                    deleteIfEligible(file)
                }
            }

            val remainingPublished = published.filter { it.exists() && !isProtected(it) }
            if (remainingPublished.size > maxFiles) {
                val overflow = remainingPublished.size - maxFiles
                remainingPublished
                    .sortedBy { it.lastModified() }
                    .take(overflow)
                    .forEach { deleteIfEligible(it) }
            }
            deleted
        } catch (exception: Exception) {
            // Cleanup is best-effort and must not expose filesystem failures or
            // interfere with an export that has already been created.
            0
        }
    }

    private fun pruneTracking(nowMs: Long) {
        activeWrites.removeIf { !it.exists() }
        val expired = sharedExports.entries.filter { nowMs - it.value >= ACTIVE_FILE_GRACE_MS }.map { it.key }
        expired.forEach { sharedExports.remove(it) }
        sharedExports.entries.removeIf { !it.key.exists() }
    }

    fun cleanupExpiredExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun pruneStaleExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun pruneExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun cleanupExports(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun cleanupExportCache(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun pruneExportCache(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun cleanup(
        context: Context,
        maxAgeMs: Long = DEFAULT_RETENTION_MAX_AGE_MS,
        maxFiles: Int = DEFAULT_RETENTION_MAX_FILES,
        nowMs: Long = System.currentTimeMillis(),
        protectedFiles: Set<File> = emptySet()
    ): Int = cleanupStaleExports(context, maxAgeMs, maxFiles, nowMs, protectedFiles)

    fun markActiveWrite(file: File) = synchronized(exportLock) {
        activeWrites.add(file.absoluteFile)
    }

    fun clearActiveWrite(file: File) = synchronized(exportLock) {
        activeWrites.remove(file.absoluteFile)
    }

    fun activeWriteCount(): Int = synchronized(exportLock) { activeWrites.size }

    fun markSharedExport(file: File) = synchronized(exportLock) {
        sharedExports[file.absoluteFile] = System.currentTimeMillis()
    }

    fun clearSharedExport(file: File) = synchronized(exportLock) {
        sharedExports.remove(file.absoluteFile)
    }

    fun sharedExportCount(): Int = synchronized(exportLock) { sharedExports.size }

    fun createShareIntent(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Intent {
        clearFileProviderCache()
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun buildShareIntent(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Intent = createShareIntent(context, file, chooserTitle)

    fun share(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Boolean = synchronized(exportLock) {
        sharedExports[file.absoluteFile] = System.currentTimeMillis()
        while (sharedExports.size > MAX_TRACKED_SHARED_EXPORTS) {
            val oldest = sharedExports.keys.firstOrNull() ?: break
            sharedExports.remove(oldest)
        }
        val shareIntent = createShareIntent(context, file, chooserTitle)
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun shareExport(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Boolean = share(context, file, chooserTitle)

    fun shareFile(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Boolean = share(context, file, chooserTitle)

    fun launchShare(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Boolean = share(context, file, chooserTitle)

    fun shareExportFile(
        context: Context,
        file: File,
        chooserTitle: String = "Export Diagnostic Report"
    ): Boolean = share(context, file, chooserTitle)

    private fun clearFileProviderCache() {
        runCatching {
            val field = FileProvider::class.java.getDeclaredField("sCache")
            field.isAccessible = true
            (field.get(null) as? MutableMap<*, *>)?.clear()
        }
    }
}