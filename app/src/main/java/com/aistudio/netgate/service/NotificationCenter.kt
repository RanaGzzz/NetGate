package com.aistudio.netgate.service

import android.content.Context
import android.util.Log
import com.aistudio.netgate.AppLog
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.ClassifiedNotification
import com.aistudio.netgate.data.model.NotificationClassifier
import com.aistudio.netgate.data.model.sanitizeNotificationText
import com.aistudio.netgate.data.repository.NotificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Process-wide bridge into the persistent Room-backed Notification Center.
 *
 * All writes dispatch asynchronously on [Dispatchers.IO] so callers on the main thread or service
 * lifecycle hooks never block UI rendering or touch packet-processing hot paths. If Room persistence
 * ever fails (e.g., storage/DB error), the notification is retained in an in-memory fallback buffer
 * and logged so important user-facing error feedback is never silently discarded.
 */
object NotificationCenter {
    private const val TAG = "NotificationCenter"
    private const val MAX_FALLBACK_ITEMS = 50
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Unhandled Notification Center coroutine failure", throwable)
        }
    )

    @Volatile
    private var repository: NotificationRepository? = null
    private val repositoryFlow = MutableStateFlow<NotificationRepository?>(null)

    private val fallbackNotifications = MutableStateFlow<List<AppNotification>>(emptyList())

    fun install(context: Context) {
        if (repository != null) return
        synchronized(this) {
            if (repository != null) return
            val db = NetGateDatabase.getInstance(context.applicationContext)
            val created = NotificationRepository(db.appNotificationDao())
            repository = created
            repositoryFlow.value = created
        }
    }

    /** Replaces the active repository (used by tests to wire an in-memory database or fault injector). */
    internal fun installForTesting(testRepository: NotificationRepository?) {
        synchronized(this) {
            repository = testRepository
            repositoryFlow.value = testRepository
            fallbackNotifications.value = emptyList()
        }
    }

    fun repositoryOrNull(): NotificationRepository? = repository

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun notificationsFlow(): Flow<List<AppNotification>> {
        val dbFlow = repositoryFlow.flatMapLatest { repo ->
            repo?.notificationsFlow ?: flowOf(emptyList())
        }
        return combine(dbFlow, fallbackNotifications) { persisted, fallback ->
            if (fallback.isEmpty()) {
                persisted
            } else {
                (fallback + persisted)
                    .distinctBy { it.id }
                    .sortedWith(
                        compareByDescending<AppNotification> { it.displayTimestamp }
                            .thenByDescending { it.createdAt }
                    )
            }
        }
    }

    fun unreadCountFlow(): Flow<Int> =
        notificationsFlow().map { list -> list.count { !it.isRead } }

    fun unreadCriticalCountFlow(): Flow<Int> =
        notificationsFlow().map { list ->
            list.count { !it.isRead && it.severity == AppNotificationSeverity.CRITICAL }
        }

    fun recordMessage(message: String, context: Context? = null) {
        if (message.isBlank()) return
        if (context != null) install(context)
        val classified = NotificationClassifier.classifyMessage(message)
        scope.launch {
            persistOrFallback(classified)
        }
    }

    fun recordServiceEvent(event: ServiceEvent, context: Context? = null) {
        if (context != null) install(context)
        val classified = NotificationClassifier.classifyServiceEvent(event) ?: return
        scope.launch {
            persistOrFallback(classified)
        }
    }

    fun record(
        title: String,
        description: String,
        severity: AppNotificationSeverity,
        category: AppNotificationCategory,
        actionType: AppNotificationActionType = AppNotificationActionType.NONE,
        actionTarget: String = "",
        deduplicationKey: String = "",
        context: Context? = null
    ) {
        if (context != null) install(context)
        val classified = ClassifiedNotification(
            title = title,
            description = description,
            severity = severity,
            category = category,
            actionType = actionType,
            actionTarget = actionTarget,
            deduplicationKey = deduplicationKey
        )
        scope.launch {
            persistOrFallback(classified)
        }
    }

    internal suspend fun persistOrFallback(classified: ClassifiedNotification): AppNotification {
        val repo = repository
        if (repo != null) {
            try {
                return repo.record(classified)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e(TAG, "Failed to persist notification: ${classified.title}", error)
                runCatching {
                    AppLog.error(TAG, "Notification persistence failed: ${classified.title}", error)
                }
            }
        }
        return pushFallbackNotification(classified)
    }

    suspend fun markRead(id: String) {
        if (id.isBlank()) return
        fallbackNotifications.update { list ->
            list.map { item -> if (item.id == id) item.copy(isRead = true) else item }
        }
        runCatching { repository?.markRead(id) }
            .onFailure { Log.e(TAG, "Failed to mark notification read", it) }
    }

    suspend fun markAllRead() {
        fallbackNotifications.update { list ->
            list.map { item -> if (item.isRead) item else item.copy(isRead = true) }
        }
        runCatching { repository?.markAllRead() }
            .onFailure { Log.e(TAG, "Failed to mark all notifications read", it) }
    }

    suspend fun clearRead() {
        fallbackNotifications.update { list -> list.filterNot { it.isRead } }
        runCatching { repository?.clearRead() }
            .onFailure { Log.e(TAG, "Failed to clear read notifications", it) }
    }

    suspend fun delete(id: String) {
        if (id.isBlank()) return
        fallbackNotifications.update { list -> list.filterNot { it.id == id } }
        runCatching { repository?.delete(id) }
            .onFailure { Log.e(TAG, "Failed to delete notification", it) }
    }

    private fun pushFallbackNotification(classified: ClassifiedNotification): AppNotification {
        val now = System.currentTimeMillis()
        val safeTitle = sanitizeNotificationText(classified.title, maxLength = 90).ifBlank { "NetGate update" }
        val safeDescription = sanitizeNotificationText(classified.description, maxLength = 320).ifBlank { safeTitle }
        val fallbackItem = AppNotification(
            id = "fallback-${UUID.randomUUID()}",
            title = safeTitle,
            description = safeDescription,
            severity = classified.severity,
            category = classified.category,
            createdAt = now,
            updatedAt = now,
            isRead = false,
            actionType = classified.actionType,
            actionTarget = classified.actionTarget,
            deduplicationKey = classified.deduplicationKey,
            occurrenceCount = 1
        )
        fallbackNotifications.update { current ->
            (listOf(fallbackItem) + current).take(MAX_FALLBACK_ITEMS)
        }
        return fallbackItem
    }
}
