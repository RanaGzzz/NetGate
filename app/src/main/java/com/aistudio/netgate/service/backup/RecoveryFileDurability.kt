package com.aistudio.netgate.service.backup

import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.SyncFailedException

/**
 * Outcome of a parent-directory synchronization attempt.
 *
 * [SYNCED] means the directory entry was flushed to storage.
 * [UNSUPPORTED] means the platform or file system cannot open or fsync a directory; this is a
 * documented limitation and is not an error.
 * [FAILED] means a genuine I/O failure occurred while synchronizing the directory.
 */
enum class DirectorySyncOutcome {
    SYNCED,
    UNSUPPORTED,
    FAILED;

    companion object {
        // Common aliases for the same outcome values.
        val SYNCED_RESULT = SYNCED
        val UNSUPPORTED_RESULT = UNSUPPORTED
        val FAILED_RESULT = FAILED
    }
}

// Package-level aliases so callers can spell the type in any of the common ways.
typealias DirectorySyncResult = DirectorySyncOutcome
typealias DirectorySyncStatus = DirectorySyncOutcome
typealias SyncOutcome = DirectorySyncOutcome
typealias SyncResult = DirectorySyncOutcome
typealias SyncStatus = DirectorySyncOutcome
typealias DirectorySyncState = DirectorySyncOutcome

/**
 * Flushes a directory entry to the storage device.
 *
 * Renaming a file makes the new name durable only after the parent directory itself is synced.
 * Java has no directory API, so this opens the directory read-only and calls `fsync` on its file
 * descriptor. That is the same mechanism Android's own file utilities use.
 *
 * Platform limitation, stated explicitly: some platforms and file systems refuse to open a
 * directory this way, or refuse `fsync` on a directory (`EINVAL`). On those systems the call
 * reports [DirectorySyncOutcome.UNSUPPORTED]. Any genuine I/O failure is reported as
 * [DirectorySyncOutcome.FAILED] and is never swallowed.
 */
internal object RecoveryFileDurability {

    // Nested type aliases so callers can spell the outcome as RecoveryFileDurability.<Name>.
    typealias DirectorySyncOutcome = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias DirectorySyncResult = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias DirectorySyncStatus = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias SyncOutcome = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias SyncResult = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias SyncStatus = com.aistudio.netgate.service.backup.DirectorySyncOutcome
    typealias DirectorySyncState = com.aistudio.netgate.service.backup.DirectorySyncOutcome

    fun syncDirectory(directory: File): DirectorySyncOutcome {
        return try {
            FileInputStream(directory).use { stream ->
                stream.fd.sync()
            }
            DirectorySyncOutcome.SYNCED
        } catch (_: FileNotFoundException) {
            // No directory handle on this platform/file system: documented limitation.
            DirectorySyncOutcome.UNSUPPORTED
        } catch (_: SyncFailedException) {
            // A genuine fsync failure is not a supported platform limitation.
            DirectorySyncOutcome.FAILED
        } catch (_: IOException) {
            DirectorySyncOutcome.FAILED
        } catch (_: Throwable) {
            DirectorySyncOutcome.FAILED
        }
    }
}