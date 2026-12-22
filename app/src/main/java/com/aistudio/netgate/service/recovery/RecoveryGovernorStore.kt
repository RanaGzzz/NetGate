package com.aistudio.netgate.service.recovery

import com.aistudio.netgate.service.backup.RecoveryFileDurability
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class RecoveryGovernorStore internal constructor(
    private val directory: File,
    private val directorySync: (File) -> RecoveryFileDurability.DirectorySyncOutcome =
        RecoveryFileDurability::syncDirectory
) {
    private val stateFile: File = File(directory, "recovery_governor.json")
    private val tempFile: File = File(directory, "recovery_governor.tmp")

    companion object {
        private const val SCHEMA_VERSION = 1
        fun createDefault(context: android.content.Context): RecoveryGovernorStore {
            val dir = context.noBackupFilesDir
            if (!dir.exists()) dir.mkdirs()
            return RecoveryGovernorStore(dir)
        }
    }

    fun load(): RecoveryGovernor.Snapshot? {
        return try {
            if (!stateFile.exists() || !stateFile.isFile) return null
            if (!directory.exists() || !directory.isDirectory || !directory.canRead()) return null
            parseSnapshot(stateFile.readText(Charsets.UTF_8))
        } catch (_: Throwable) { null }
    }

    fun save(snapshot: RecoveryGovernor.Snapshot): Boolean {
        return try {
            if (!directory.exists() && !directory.mkdirs()) return false
            if (!directory.isDirectory || !directory.canWrite()) return false
            tempFile.delete()
            FileOutputStream(tempFile).use { output ->
                output.write(serializeSnapshot(snapshot).toByteArray(Charsets.UTF_8))
                output.flush(); output.fd.sync()
            }
            if (!tempFile.renameTo(stateFile)) { tempFile.delete(); return false }
            directorySync(directory) != RecoveryFileDurability.DirectorySyncOutcome.FAILED
        } catch (_: Throwable) { false }
    }

    fun isCorrupt(): Boolean {
        return try {
            if (!stateFile.exists()) return false
            if (!directory.canRead()) return true
            parseSnapshot(stateFile.readText(Charsets.UTF_8)) == null && stateFile.length() > 0
        } catch (_: Throwable) { true }
    }

    private fun parseSnapshot(text: String): RecoveryGovernor.Snapshot? {
        return try {
            val obj = JSONObject(text)
            if (obj.optInt("schemaVersion", 0) != SCHEMA_VERSION) return null
            val state = RecoveryGovernor.State.valueOf(obj.optString("governorState", "HEALTHY"))
            val failureRecords = mutableListOf<RecoveryGovernor.FailureRecord>()
            val arr = obj.optJSONArray("failureRecords") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val rec = arr.getJSONObject(i)
                failureRecords.add(RecoveryGovernor.FailureRecord(UUID.fromString(rec.getString("attemptId")), rec.getLong("timestampMillis"), rec.getString("reason")))
            }
            val finalizedIds = mutableSetOf<UUID>()
            val idsArr = obj.optJSONArray("finalizedAttemptIds") ?: JSONArray()
            for (i in 0 until idsArr.length()) finalizedIds.add(UUID.fromString(idsArr.getString(i)))
            RecoveryGovernor.Snapshot(
                state = state, failureRecords = failureRecords,
                cooldownExpiryMillis = obj.optLong("cooldownExpiryMillis", 0L),
                probeCount = obj.optInt("probeCount", 0),
                finalizedAttemptIds = finalizedIds,
                foregroundPromotionBlocked = obj.optBoolean("foregroundPromotionBlocked", false),
                lastSuccessMillis = if (obj.has("lastSuccessMillis")) obj.getLong("lastSuccessMillis") else null,
                lastFailureReason = obj.optString("lastFailureReason", "").ifEmpty { null },
                previousSessionId = if (obj.has("previousSessionId")) UUID.fromString(obj.getString("previousSessionId")) else null,
                previousCleanStopSessionId = if (obj.has("previousCleanStopSessionId")) UUID.fromString(obj.getString("previousCleanStopSessionId")) else null,
                attemptInProgress = obj.optBoolean("attemptInProgress", false),
                currentAttemptId = if (obj.has("currentAttemptId")) UUID.fromString(obj.getString("currentAttemptId")) else null,
                attemptStartedMillis = if (obj.has("attemptStartedMillis")) obj.getLong("attemptStartedMillis") else null
            )
        } catch (_: Throwable) { null }
    }

    private fun serializeSnapshot(snapshot: RecoveryGovernor.Snapshot): String {
        val obj = JSONObject()
        obj.put("schemaVersion", SCHEMA_VERSION)
        obj.put("governorState", snapshot.state.name)
        val failureArr = JSONArray()
        for (rec in snapshot.failureRecords) {
            val recObj = JSONObject()
            recObj.put("attemptId", rec.attemptId.toString())
            recObj.put("timestampMillis", rec.timestampMillis)
            recObj.put("reason", rec.reason)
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
        obj.put("attemptInProgress", snapshot.attemptInProgress)
        if (snapshot.currentAttemptId != null) obj.put("currentAttemptId", snapshot.currentAttemptId.toString())
        if (snapshot.attemptStartedMillis != null) obj.put("attemptStartedMillis", snapshot.attemptStartedMillis)
        return obj.toString()
    }
}
