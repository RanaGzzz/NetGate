package com.aistudio.netgate.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AppNotificationDao {

    @Query("SELECT * FROM app_notifications ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<AppNotificationEntity>>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM app_notifications WHERE isRead = 0 AND severity = 'CRITICAL'")
    fun observeUnreadCriticalCount(): Flow<Int>

    @Query("SELECT * FROM app_notifications WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): AppNotificationEntity?

    @Query(
        "SELECT * FROM app_notifications " +
            "WHERE deduplicationKey = :key AND deduplicationKey != '' " +
            "ORDER BY updatedAt DESC LIMIT 1"
    )
    suspend fun findLatestByDedupKey(key: String): AppNotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: AppNotificationEntity)

    @Update
    suspend fun update(entity: AppNotificationEntity)

    @Query("UPDATE app_notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String): Int

    @Query("UPDATE app_notifications SET isRead = 1 WHERE isRead = 0")
    suspend fun markAllRead(): Int

    @Query("DELETE FROM app_notifications WHERE isRead = 1")
    suspend fun clearRead(): Int

    @Query("DELETE FROM app_notifications WHERE id = :id")
    suspend fun deleteById(id: String): Int

    /**
     * Deletes expired notifications while NEVER automatically removing unread CRITICAL alerts.
     */
    @Query(
        "DELETE FROM app_notifications " +
            "WHERE updatedAt < :cutoffMillis AND NOT (isRead = 0 AND severity = 'CRITICAL')"
    )
    suspend fun pruneOlderThanPreservingUnreadCritical(cutoffMillis: Long): Int

    /**
     * Caps non-critical / already-read history so the table stays bounded without ever
     * automatically deleting unread CRITICAL alerts.
     */
    @Query(
        "DELETE FROM app_notifications WHERE id IN (" +
            "SELECT id FROM app_notifications " +
            "WHERE NOT (isRead = 0 AND severity = 'CRITICAL') " +
            "ORDER BY updatedAt DESC, createdAt DESC " +
            "LIMIT -1 OFFSET :keepCount" +
            ")"
    )
    suspend fun pruneExcessPreservingUnreadCritical(keepCount: Int): Int

    @Query("SELECT COUNT(*) FROM app_notifications")
    suspend fun countAll(): Int
}
