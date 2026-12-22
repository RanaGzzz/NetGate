package com.aistudio.netgate.data.repository

import com.aistudio.netgate.data.local.AppNotificationDao
import com.aistudio.netgate.data.local.AppNotificationEntity
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.ClassifiedNotification
import com.aistudio.netgate.data.model.sanitizeNotificationText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/**
 * Persistent Notification Center repository backed by Room.
 *
 * Handles smart deduplication/aggregation within a configurable window and enforces a bounded
 * retention policy that NEVER auto-deletes unread CRITICAL notifications.
 */
class NotificationRepository(
    private val dao: AppNotificationDao,
    private val clock: () -> Long = System::currentTimeMillis,
    private val dedupWindowMs: Long = DEFAULT_DEDUP_WINDOW_MS,
    private val maxNonCriticalHistory: Int = DEFAULT_MAX_HISTORY_COUNT,
    private val retentionMs: Long = DEFAULT_RETENTION_MS
) {
    private val writeMutex = Mutex()

    val notificationsFlow: Flow<List<AppNotification>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    val unreadCountFlow: Flow<Int> = dao.observeUnreadCount()

    val unreadCriticalCountFlow: Flow<Int> = dao.observeUnreadCriticalCount()

    suspend fun record(notification: ClassifiedNotification): AppNotification = record(
        title = notification.title,
        description = notification.description,
        severity = notification.severity,
        category = notification.category,
        actionType = notification.actionType,
        actionTarget = notification.actionTarget,
        deduplicationKey = notification.deduplicationKey
    )

    suspend fun record(
        title: String,
        description: String,
        severity: AppNotificationSeverity,
        category: AppNotificationCategory,
        actionType: AppNotificationActionType = AppNotificationActionType.NONE,
        actionTarget: String = "",
        deduplicationKey: String = ""
    ): AppNotification = writeMutex.withLock {
        val now = clock()
        val safeTitle = sanitizeNotificationText(title, maxLength = 90).ifBlank { "NetGate update" }
        val safeDescription = sanitizeNotificationText(description, maxLength = 320).ifBlank { safeTitle }
        val normalizedKey = deduplicationKey.trim().take(80)

        if (normalizedKey.isNotEmpty()) {
            val existing = dao.findLatestByDedupKey(normalizedKey)
            if (existing != null && shouldAggregate(existing, severity, now)) {
                val existingSeverity = AppNotificationSeverity.fromName(existing.severity)
                val mergedSeverity = if (severity.priority >= existingSeverity.priority) {
                    severity
                } else {
                    existingSeverity
                }
                val updated = existing.copy(
                    title = if (severity.priority >= existingSeverity.priority) safeTitle else existing.title,
                    description = safeDescription,
                    severity = mergedSeverity.name,
                    category = category.name,
                    updatedAt = now,
                    isRead = false,
                    actionType = actionType.takeIf { it != AppNotificationActionType.NONE }?.name
                        ?: existing.actionType,
                    actionTarget = actionTarget.ifBlank { existing.actionTarget },
                    occurrenceCount = (existing.occurrenceCount + 1).coerceAtLeast(2)
                )
                dao.update(updated)
                enforceRetentionPolicy(now)
                return@withLock updated.toDomain()
            }
        }

        val entity = AppNotificationEntity(
            id = UUID.randomUUID().toString(),
            title = safeTitle,
            description = safeDescription,
            severity = severity.name,
            category = category.name,
            createdAt = now,
            updatedAt = now,
            isRead = false,
            actionType = actionType.name,
            actionTarget = actionTarget,
            deduplicationKey = normalizedKey,
            occurrenceCount = 1
        )
        dao.insert(entity)
        enforceRetentionPolicy(now)
        entity.toDomain()
    }

    suspend fun markRead(id: String) {
        if (id.isBlank()) return
        dao.markRead(id)
    }

    suspend fun markAllRead() {
        dao.markAllRead()
    }

    suspend fun clearRead() {
        dao.clearRead()
    }

    suspend fun delete(id: String) {
        if (id.isBlank()) return
        dao.deleteById(id)
    }

    suspend fun enforceRetentionPolicy(nowMillis: Long = clock()) {
        val cutoff = (nowMillis - retentionMs).coerceAtLeast(0L)
        dao.pruneOlderThanPreservingUnreadCritical(cutoff)
        dao.pruneExcessPreservingUnreadCritical(maxNonCriticalHistory.coerceAtLeast(1))
    }

    private fun shouldAggregate(
        existing: AppNotificationEntity,
        incomingSeverity: AppNotificationSeverity,
        nowMillis: Long
    ): Boolean {
        val ageMs = nowMillis - existing.updatedAt
        if (ageMs < 0L) return false
        val isUnreadCritical = !existing.isRead && existing.severity == AppNotificationSeverity.CRITICAL.name
        // Keep aggregating ongoing critical alerts even across longer recovery loops,
        // and collapse identical events within the dedup window.
        return ageMs <= dedupWindowMs || (isUnreadCritical && incomingSeverity == AppNotificationSeverity.CRITICAL)
    }

    companion object {
        const val DEFAULT_DEDUP_WINDOW_MS = 10L * 60L * 1000L
        const val DEFAULT_MAX_HISTORY_COUNT = 200
        const val DEFAULT_RETENTION_MS = 30L * 24L * 60L * 60L * 1000L
    }
}
