package com.aistudio.netgate.service.recovery

import com.aistudio.netgate.service.backup.RecoveryFileDurability
import org.json.JSONArray
import org.json.JSONObject
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID

class RecoveryGovernorStore internal constructor(
    private val directory: File,
    private val directorySync: (File) -> RecoveryFileDurability.DirectorySyncOutcome =
        RecoveryFileDurability::syncDirectory
) {
    private val stateFile: File = File(directory, "recovery_governor.json")
    private val tempFile: File = File(directory, "recovery_governor.tmp")
    private val backupFile: File = File(directory, "recovery_governor.v1.bak")
    private val restoreTempFile: File = File(directory, "recovery_governor.restore.tmp")

    companion object {
        private const val SCHEMA_VERSION_V1 = 1
        private const val SCHEMA_VERSION_V2 = 2

        fun createDefault(context: android.content.Context): RecoveryGovernorStore {
            val dir = context.noBackupFilesDir
            if (!dir.exists()) dir.mkdirs()
            return RecoveryGovernorStore(dir)
        }
    }

    fun load(): RecoveryGovernor.Snapshot? {
        val result = loadWithResult()
        // A failed migration is not a usable initialized state.
        if (result.outcome == StoreLoadOutcome.MIGRATION_FAILED) return null
        return result.snapshot
    }

    fun loadWithResult(): StoreLoadResult {
        // No state file present.
        if (!stateFile.exists()) {
            // If a backup exists, attempt restoration.
            if (backupFile.exists() && backupFile.canRead()) {
                val restored = restoreFromBackup()
                if (restored != null) {
                    return StoreLoadResult(StoreLoadOutcome.MIGRATED_V1, restored, "restored from backup")
                }
            }
            return StoreLoadResult(StoreLoadOutcome.MISSING, null, "state file missing")
        }

        if (!stateFile.canRead()) {
            return StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "state file unreadable")
        }

        val text = try {
            stateFile.readText(Charsets.UTF_8)
        } catch (_: Throwable) {
            return StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "state file read failed")
        }

        val obj = try {
            JSONObject(text)
        } catch (_: Throwable) {
            // Try backup restoration.
            val restored = restoreFromBackup()
            if (restored != null) {
                return StoreLoadResult(StoreLoadOutcome.MIGRATED_V1, restored, "restored from backup after parse failure")
            }
            return StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "state file not valid JSON")
        }

        val version = obj.optInt("schemaVersion", 0)
        return when (version) {
            SCHEMA_VERSION_V2 -> {
                val snap = parseV2(obj)
                if (snap != null) {
                    StoreLoadResult(StoreLoadOutcome.LOADED_V2, snap, null)
                } else {
                    val restored = restoreFromBackup()
                    if (restored != null) {
                        StoreLoadResult(StoreLoadOutcome.MIGRATED_V1, restored, "restored from backup after v2 parse failure")
                    } else {
                        StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "v2 snapshot invalid")
                    }
                }
            }
            SCHEMA_VERSION_V1 -> {
                val snap = parseV1(obj)
                if (snap == null) {
                    return StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "v1 snapshot invalid")
                }
                // Migrate to v2.
                val migrated = migrateV1ToV2(snap, text)
                if (migrated != null) {
                    StoreLoadResult(StoreLoadOutcome.MIGRATED_V1, migrated, null)
                } else {
                    StoreLoadResult(StoreLoadOutcome.MIGRATION_FAILED, snap, "migration failed")
                }
            }
            else -> {
                if (version > SCHEMA_VERSION_V2) {
                    StoreLoadResult(StoreLoadOutcome.UNSUPPORTED_VERSION, null, "unsupported schema version $version")
                } else {
                    StoreLoadResult(StoreLoadOutcome.CORRUPT, null, "unknown schema version $version")
                }
            }
        }
    }

    fun save(snapshot: RecoveryGovernor.Snapshot): Boolean {
        return try {
            if (!directory.exists() && !directory.mkdirs()) return false
            if (!directory.isDirectory || !directory.canWrite()) return false
            tempFile.delete()
            FileOutputStream(tempFile).use { output ->
                output.write(serializeV2(snapshot).toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!atomicReplace(tempFile, stateFile)) {
                tempFile.delete()
                return false
            }
            directorySync(directory) != RecoveryFileDurability.DirectorySyncOutcome.FAILED
        } catch (_: Throwable) {
            false
        }
    }

    fun isCorrupt(): Boolean {
        return try {
            if (!stateFile.exists()) return false
            if (!directory.canRead()) return true
            val text = stateFile.readText(Charsets.UTF_8)
            val obj = JSONObject(text)
            val version = obj.optInt("schemaVersion", 0)
            if (version == SCHEMA_VERSION_V1) {
                parseV1(obj) == null && stateFile.length() > 0
            } else if (version == SCHEMA_VERSION_V2) {
                parseV2(obj) == null && stateFile.length() > 0
            } else {
                true
            }
        } catch (_: Throwable) {
            true
        }
    }

    // --- parsing ---

    private fun parseV1(obj: JSONObject): RecoveryGovernor.Snapshot? {
        return try {
            val state = RecoveryGovernor.State.valueOf(obj.optString("governorState", "HEALTHY"))
            val failureRecords = mutableListOf<RecoveryGovernor.FailureRecord>()
            val arr = obj.optJSONArray("failureRecords") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val rec = arr.getJSONObject(i)
                failureRecords.add(
                    RecoveryGovernor.FailureRecord(
                        UUID.fromString(rec.getString("attemptId")),
                        rec.getLong("timestampMillis"),
                        rec.getString("reason"),
                        null
                    )
                )
            }
            val finalizedIds = mutableSetOf<UUID>()
            val idsArr = obj.optJSONArray("finalizedAttemptIds") ?: JSONArray()
            for (i in 0 until idsArr.length()) finalizedIds.add(UUID.fromString(idsArr.getString(i)))
            RecoveryGovernor.Snapshot(
                state = state,
                failureRecords = failureRecords,
                cooldownExpiryMillis = obj.optLong("cooldownExpiryMillis", 0L),
                probeCount = obj.optInt("probeCount", 0),
                finalizedAttemptIds = finalizedIds,
                foregroundPromotionBlocked = obj.optBoolean("foregroundPromotionBlocked", false),
                lastSuccessMillis = if (obj.has("lastSuccessMillis")) obj.getLong("lastSuccessMillis") else null,
                lastFailureReason = obj.optString("lastFailureReason", "").ifEmpty { null },
                previousSessionId = if (obj.has("previousSessionId")) UUID.fromString(obj.getString("previousSessionId")) else null,
                previousCleanStopSessionId = if (obj.has("previousCleanStopSessionId")) UUID.fromString(obj.getString("previousCleanStopSessionId")) else null,
                bootIdentity = null,
                attemptInProgress = obj.optBoolean("attemptInProgress", false),
                currentAttemptId = if (obj.has("currentAttemptId")) UUID.fromString(obj.getString("currentAttemptId")) else null,
                attemptStartedMillis = if (obj.has("attemptStartedMillis")) obj.getLong("attemptStartedMillis") else null
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseV2(obj: JSONObject): RecoveryGovernor.Snapshot? {
        return try {
            val state = RecoveryGovernor.State.valueOf(obj.optString("governorState", "HEALTHY"))
            val failureRecords = mutableListOf<RecoveryGovernor.FailureRecord>()
            val arr = obj.optJSONArray("failureRecords") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val rec = arr.getJSONObject(i)
                val evidence = parseEvidence(rec.optJSONObject("evidence"))
                failureRecords.add(
                    RecoveryGovernor.FailureRecord(
                        UUID.fromString(rec.getString("attemptId")),
                        rec.getLong("timestampMillis"),
                        rec.getString("reason"),
                        evidence
                    )
                )
            }
            val finalizedIds = mutableSetOf<UUID>()
            val idsArr = obj.optJSONArray("finalizedAttemptIds") ?: JSONArray()
            for (i in 0 until idsArr.length()) finalizedIds.add(UUID.fromString(idsArr.getString(i)))
            RecoveryGovernor.Snapshot(
                state = state,
                failureRecords = failureRecords,
                cooldownExpiryMillis = obj.optLong("cooldownExpiryMillis", 0L),
                probeCount = obj.optInt("probeCount", 0),
                finalizedAttemptIds = finalizedIds,
                foregroundPromotionBlocked = obj.optBoolean("foregroundPromotionBlocked", false),
                lastSuccessMillis = if (obj.has("lastSuccessMillis")) obj.getLong("lastSuccessMillis") else null,
                lastFailureReason = obj.optString("lastFailureReason", "").ifEmpty { null },
                previousSessionId = if (obj.has("previousSessionId")) UUID.fromString(obj.getString("previousSessionId")) else null,
                previousCleanStopSessionId = if (obj.has("previousCleanStopSessionId")) UUID.fromString(obj.getString("previousCleanStopSessionId")) else null,
                bootIdentity = obj.optString("bootIdentity", "").ifEmpty { null },
                attemptInProgress = obj.optBoolean("attemptInProgress", false),
                currentAttemptId = if (obj.has("currentAttemptId")) UUID.fromString(obj.getString("currentAttemptId")) else null,
                attemptStartedMillis = if (obj.has("attemptStartedMillis")) obj.getLong("attemptStartedMillis") else null
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun parseEvidence(obj: JSONObject?): TerminationEvidence? {
        if (obj == null) return null
        return try {
            TerminationEvidence(
                classification = TerminationClassification.valueOf(obj.getString("classification")),
                confidence = TerminationConfidence.valueOf(obj.getString("confidence")),
                reason = obj.getString("reason"),
                timestampMillis = obj.getLong("timestampMillis"),
                bootIdentity = obj.optString("bootIdentity", "").ifEmpty { null }
            )
        } catch (_: Throwable) {
            null
        }
    }

    // --- serialization ---

    private fun serializeV2(snapshot: RecoveryGovernor.Snapshot): String {
        val obj = JSONObject()
        obj.put("schemaVersion", SCHEMA_VERSION_V2)
        obj.put("governorState", snapshot.state.name)
        val failureArr = JSONArray()
        for (rec in snapshot.failureRecords) {
            val recObj = JSONObject()
            recObj.put("attemptId", rec.attemptId.toString())
            recObj.put("timestampMillis", rec.timestampMillis)
            recObj.put("reason", rec.reason)
            if (rec.evidence != null) {
                val ev = JSONObject()
                ev.put("classification", rec.evidence.classification.name)
                ev.put("confidence", rec.evidence.confidence.name)
                ev.put("reason", rec.evidence.reason)
                ev.put("timestampMillis", rec.evidence.timestampMillis)
                if (rec.evidence.bootIdentity != null) ev.put("bootIdentity", rec.evidence.bootIdentity)
                recObj.put("evidence", ev)
            }
            failureArr.put(recObj)
        }
        obj.put("failureRecords", failureArr)
        obj.put("cooldownExpiryMillis", snapshot.cooldownExpiryMillis)
        obj.put("probeCount", snapshot.probeCount)
        val idsArr = JSONArray()
        for (id in snapshot.finalizedAttemptIds) idsArr.put(id.toString())
        obj.put("finalizedAttemptIds", idsArr)
        obj.put("foregroundPromotionBlocked", snapshot.foregroundPromotionBlocked)
        if (snapshot.lastSuccessMillis != null) obj.put("lastSuccessMillis", snapshot.lastSuccessMillis)
        if (snapshot.lastFailureReason != null) obj.put("lastFailureReason", snapshot.lastFailureReason)
        if (snapshot.previousSessionId != null) obj.put("previousSessionId", snapshot.previousSessionId.toString())
        if (snapshot.previousCleanStopSessionId != null) obj.put("previousCleanStopSessionId", snapshot.previousCleanStopSessionId.toString())
        if (snapshot.bootIdentity != null) obj.put("bootIdentity", snapshot.bootIdentity)
        obj.put("attemptInProgress", snapshot.attemptInProgress)
        if (snapshot.currentAttemptId != null) obj.put("currentAttemptId", snapshot.currentAttemptId.toString())
        if (snapshot.attemptStartedMillis != null) obj.put("attemptStartedMillis", snapshot.attemptStartedMillis)
        return obj.toString()
    }

    // --- migration / restoration ---

    private fun migrateV1ToV2(v1: RecoveryGovernor.Snapshot, originalText: String): RecoveryGovernor.Snapshot? {
        return try {
            // Create backup if not present.
            if (!backupFile.exists()) {
                backupFile.writeText(originalText, Charsets.UTF_8)
                FileOutputStream(backupFile, true).use { it.fd.sync() }
                if (directorySync(directory) == RecoveryFileDurability.DirectorySyncOutcome.FAILED) {
                    return null
                }
            }
            // Write v2 to temp.
            tempFile.delete()
            FileOutputStream(tempFile).use { output ->
                output.write(serializeV2(v1).toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!atomicReplace(tempFile, stateFile)) {
                tempFile.delete()
                return null
            }
            if (directorySync(directory) == RecoveryFileDurability.DirectorySyncOutcome.FAILED) {
                return null
            }
            v1
        } catch (_: Throwable) {
            null
        }
    }

    private fun restoreFromBackup(): RecoveryGovernor.Snapshot? {
        if (!backupFile.exists() || !backupFile.canRead()) return null
        return try {
            val text = backupFile.readText(Charsets.UTF_8)
            val obj = JSONObject(text)
            val version = obj.optInt("schemaVersion", 0)
            val snap = if (version == SCHEMA_VERSION_V1) parseV1(obj) else if (version == SCHEMA_VERSION_V2) parseV2(obj) else null
            if (snap == null) return null
            // Restore via separate temp file.
            restoreTempFile.delete()
            FileOutputStream(restoreTempFile).use { output ->
                val serialized = if (version == SCHEMA_VERSION_V1) {
                    // migrate to v2 on restore
                    serializeV2(snap)
                } else {
                    backupFile.readText(Charsets.UTF_8)
                }
                output.write(serialized.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!atomicReplace(restoreTempFile, stateFile)) {
                restoreTempFile.delete()
                return null
            }
            if (directorySync(directory) == RecoveryFileDurability.DirectorySyncOutcome.FAILED) {
                return null
            }
            snap
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Best-effort atomic replacement of [destination] with [source].
     *
     * Uses ATOMIC_MOVE when the platform supports it; otherwise falls back
     * to a non-atomic replace. The original destination is not deleted first.
     */
    private fun atomicReplace(source: File, destination: File): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Files.move(source.toPath(), destination.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } else {
                if (destination.exists()) destination.delete()
                source.renameTo(destination)
            }
            true
        } catch (_: Throwable) {
            try {
                if (destination.exists()) destination.delete()
                source.renameTo(destination)
            } catch (_: Throwable) {
                false
            }
        }
    }
}