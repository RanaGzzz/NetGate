package com.aistudio.netgate.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity

@Entity(
    tableName = "app_notifications",
    indices = [
        Index(value = ["createdAt"]),
        Index(value = ["isRead"]),
        Index(value = ["category"]),
        Index(value = ["deduplicationKey"])
    ]
)
data class AppNotificationEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val description: String,
    val severity: String,
    val category: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isRead: Boolean,
    val actionType: String,
    val actionTarget: String,
    val deduplicationKey: String,
    val occurrenceCount: Int = 1
) {
    fun toDomain(): AppNotification = AppNotification(
        id = id,
        title = title,
        description = description,
        severity = AppNotificationSeverity.fromName(severity),
        category = AppNotificationCategory.fromName(category),
        createdAt = createdAt,
        updatedAt = updatedAt,
        isRead = isRead,
        actionType = AppNotificationActionType.fromName(actionType),
        actionTarget = actionTarget,
        deduplicationKey = deduplicationKey,
        occurrenceCount = occurrenceCount.coerceAtLeast(1)
    )

    companion object {
        fun fromDomain(notification: AppNotification): AppNotificationEntity = AppNotificationEntity(
            id = notification.id,
            title = notification.title,
            description = notification.description,
            severity = notification.severity.name,
            category = notification.category.name,
            createdAt = notification.createdAt,
            updatedAt = notification.updatedAt,
            isRead = notification.isRead,
            actionType = notification.actionType.name,
            actionTarget = notification.actionTarget,
            deduplicationKey = notification.deduplicationKey,
            occurrenceCount = notification.occurrenceCount.coerceAtLeast(1)
        )
    }
}
