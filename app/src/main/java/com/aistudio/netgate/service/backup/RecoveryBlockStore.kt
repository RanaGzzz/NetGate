package com.aistudio.netgate.service.backup

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantLock

/**
 * Durable, app-private marker for an unresolved recovery block.
 *
 * The marker lives in [android.content.Context.noBackupFilesDir], outside Room and DataStore.
 * Its presence means automatic settings recovery or VPN startup must stay blocked.
 * An unreadable or indeterminate marker is treated as blocked.
 */
class RecoveryBlockStore internal constructor(private val context: android.content.Context) {

    private val directory: File = context.noBackupFilesDir
    private val markerFile: File = File(directory, MARKER_NAME)
    private val tempFile: File = File(directory, TEMP_NAME)

    /**
     * In-memory cache. It starts unblocked and can only make the state more conservative.
     * File state and memory state are combined with OR semantics.
     */
    internal val inMemoryBlocked: AtomicBoolean = AtomicBoolean(false)

    private val lock = ReentrantLock()

    companion object {
        private const val MARKER_NAME = "netgate_recovery_block"
        private const val TEMP_NAME = "netgate_recovery_block.tmp"
        private const val MARKER_CONTENT = "blocked"

        private val instances = java.util.concurrent.ConcurrentHashMap<String, RecoveryBlockStore>()
        private val creationLock = Any()

        /** Shared lock for recovery marker transitions and VPN Guard slot claims. */
        val recoveryLock = kotlinx.coroutines.sync.Mutex()

        fun getInstance(context: android.content.Context): RecoveryBlockStore {
            val appContext = context.applicationContext
            val key = try {
                appContext.noBackupFilesDir.canonicalPath
            } catch (_: Throwable) {
                appContext.noBackupFilesDir.absolutePath
            }

            instances[key]?.let { return it }
            synchronized(creationLock) {
                instances[key]?.let { return it }
                val created = RecoveryBlockStore(appContext)
                instances[key] = created
                return created
            }
        }
    }

    enum class State {
        BLOCKED,
        UNBLOCKED
    }

    /**
     * Returns the current block state.
     *
     * A missing marker in an accessible directory is the only unblocked case.
     */
    fun state(): State = if (isBlocked()) State.BLOCKED else State.UNBLOCKED

    fun readState(): State = state()

    fun isBlocked(): Boolean {
        lock.lock()
        try {
            val fileBlocked = computeFileBlocked()
            if (fileBlocked) {
                inMemoryBlocked.set(true)
            }
            return inMemoryBlocked.get() || fileBlocked
        } finally {
            lock.unlock()
        }
    }

    /**
     * Publishes the marker atomically.
     *
     * A failed publication leaves the previous state unchanged.
     */
    fun activate(): Result<Unit> = runCatching {
        lock.lock()
        try {
            try {
                if (markerFile.exists() && markerFile.isFile) {
                    inMemoryBlocked.set(true)
                    return@runCatching Unit
                }
                if (!directory.exists() && !directory.mkdirs()) {
                    throw IOException("Recovery block directory is not available")
                }
                if (!directory.isDirectory || !directory.canWrite()) {
                    throw IOException("Recovery block directory is not writable")
                }

                tempFile.delete()
                FileOutputStream(tempFile).use { output ->
                    output.write(MARKER_CONTENT.toByteArray(Charsets.UTF_8))
                    output.flush()
                    output.fd.sync()
                }

                if (!tempFile.renameTo(markerFile)) {
                    tempFile.delete()
                    throw IOException("Recovery block marker rename failed")
                }

                inMemoryBlocked.set(true)
            } catch (throwable: Throwable) {
                inMemoryBlocked.set(true)
                throw throwable
            }
        } finally {
            lock.unlock()
        }
    }

    /**
     * Removes the marker.
     *
     * A failed deletion leaves the state blocked.
     */
    fun clear(): Result<Unit> = runCatching {
        lock.lock()
        try {
            try {
                if (markerFile.exists() && !markerFile.delete()) {
                    throw IOException("Recovery block marker deletion failed")
                }
                tempFile.delete()
                if (markerFile.exists()) {
                    throw IOException("Recovery block marker still exists")
                }
                inMemoryBlocked.set(false)
            } catch (throwable: Throwable) {
                inMemoryBlocked.set(true)
                throw throwable
            }
        } finally {
            lock.unlock()
        }
    }

    private fun computeFileBlocked(): Boolean {
        return try {
            if (!directory.exists()) {
                if (!directory.mkdirs()) {
                    return true
                }
            }
            if (!directory.isDirectory || !directory.canRead()) {
                return true
            }
            markerFile.exists()
        } catch (_: Throwable) {
            true
        }
    }

}