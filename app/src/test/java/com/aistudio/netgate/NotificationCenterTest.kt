package com.aistudio.netgate

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AppNotificationDao
import com.aistudio.netgate.data.local.AppNotificationEntity
import com.aistudio.netgate.data.local.NetGateDatabase
import com.aistudio.netgate.data.model.AppNotification
import com.aistudio.netgate.data.model.AppNotificationActionType
import com.aistudio.netgate.data.model.AppNotificationCategory
import com.aistudio.netgate.data.model.AppNotificationSeverity
import com.aistudio.netgate.data.model.ClassifiedNotification
import com.aistudio.netgate.data.model.NotificationBellState
import com.aistudio.netgate.data.model.NotificationClassifier
import com.aistudio.netgate.data.model.NotificationTimeGroup
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.filterNotifications
import com.aistudio.netgate.data.model.formatNotificationBadgeCount
import com.aistudio.netgate.data.model.groupNotificationsByDay
import com.aistudio.netgate.data.model.resolveNotificationBellState
import com.aistudio.netgate.data.model.sanitizeNotificationText
import com.aistudio.netgate.data.repository.NotificationRepository
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.NotificationCenter
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventKind
import com.aistudio.netgate.ui.components.NotificationBellButton
import com.aistudio.netgate.ui.components.NotificationCenterContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NotificationCenterTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var openDb: NetGateDatabase? = null

    @After
    fun tearDown() {
        NotificationCenter.installForTesting(null)
        openDb?.close()
        openDb = null
        context.deleteDatabase("notif_persist_test.db")
        context.deleteDatabase("notif_fresh_install.db")
    }

    @Test
    fun `persists notifications across database close and reopen`() = runTest {
        val dbName = "notif_persist_test.db"
        var now = 1_700_000_000_000L
        val db1 = Room.databaseBuilder(context, NetGateDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        openDb = db1
        val repo1 = NotificationRepository(db1.appNotificationDao(), clock = { now })
        val created = repo1.record(
            title = "Firewall stopped unexpectedly",
            description = "NetGate VPN permission was revoked.",
            severity = AppNotificationSeverity.CRITICAL,
            category = AppNotificationCategory.FIREWALL,
            actionType = AppNotificationActionType.OPEN_FIREWALL,
            deduplicationKey = "fw_stop"
        )
        assertFalse(created.isRead)
        db1.close()

        // Simulate app process restart by opening a fresh DB handle.
        val db2 = Room.databaseBuilder(context, NetGateDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        openDb = db2
        val repo2 = NotificationRepository(db2.appNotificationDao(), clock = { now })
        val loaded = repo2.notificationsFlow.first()
        assertEquals(1, loaded.size)
        assertEquals(created.id, loaded.first().id)
        assertEquals(AppNotificationSeverity.CRITICAL, loaded.first().severity)
        assertFalse(loaded.first().isRead)
    }

    @Test
    fun `read state mark all read clear read and delete work cleanly`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openDb = db
        var now = 10_000L
        val repo = NotificationRepository(db.appNotificationDao(), clock = { now++ })

        val a = repo.record("A", "desc A", AppNotificationSeverity.INFO, AppNotificationCategory.SYSTEM)
        val b = repo.record("B", "desc B", AppNotificationSeverity.WARNING, AppNotificationCategory.VPN)
        assertEquals(2, repo.unreadCountFlow.first())

        repo.markRead(a.id)
        assertEquals(1, repo.unreadCountFlow.first())

        repo.clearRead()
        val afterClear = repo.notificationsFlow.first()
        assertEquals(listOf(b.id), afterClear.map { it.id })

        repo.markAllRead()
        assertEquals(0, repo.unreadCountFlow.first())

        repo.delete(b.id)
        assertTrue(repo.notificationsFlow.first().isEmpty())
    }

    @Test
    fun `deduplication aggregates repeated events and escalates severity`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openDb = db
        var now = 1_000_000L
        val repo = NotificationRepository(
            dao = db.appNotificationDao(),
            clock = { now },
            dedupWindowMs = 60_000L
        )

        repo.record(
            title = "VPN dropped",
            description = "Attempt 1",
            severity = AppNotificationSeverity.WARNING,
            category = AppNotificationCategory.VPN,
            deduplicationKey = "vpn_recovery"
        )
        now += 15_000L
        repo.record(
            title = "Kill Switch failure",
            description = "Attempt 2 failed",
            severity = AppNotificationSeverity.CRITICAL,
            category = AppNotificationCategory.SECURITY,
            deduplicationKey = "vpn_recovery"
        )

        val all = repo.notificationsFlow.first()
        assertEquals(1, all.size)
        assertEquals(2, all.first().occurrenceCount)
        assertEquals(AppNotificationSeverity.CRITICAL, all.first().severity)
        assertEquals("Kill Switch failure", all.first().title)
        assertEquals("Attempt 2 failed", all.first().description)
        assertFalse(all.first().isRead)
    }

    @Test
    fun `retention policy caps history but never auto deletes unread CRITICAL alerts`() = runTest {
        val db = Room.inMemoryDatabaseBuilder(context, NetGateDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        openDb = db
        var now = 100_000L
        val repo = NotificationRepository(
            dao = db.appNotificationDao(),
            clock = { now },
            dedupWindowMs = 1_000L,
            maxNonCriticalHistory = 3,
            retentionMs = 5_000L
        )

        val critical = repo.record(
            title = "Kill Switch failure",
            description = "Critical alert must survive pruning",
            severity = AppNotificationSeverity.CRITICAL,
            category = AppNotificationCategory.SECURITY,
            deduplicationKey = "crit_1"
        )

        // Advance past retention window and add more non-critical items.
        now += 50_000L
        repeat(6) { idx ->
            now += 2_000L
            repo.record(
                title = "Info $idx",
                description = "Routine $idx",
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.SYSTEM,
                deduplicationKey = "info_$idx"
            )
        }

        val remaining = repo.notificationsFlow.first()
        assertTrue(remaining.any { it.id == critical.id })
        val nonCritical = remaining.filterNot { it.severity == AppNotificationSeverity.CRITICAL && !it.isRead }
        assertTrue("Expected non-critical count <= 3, got ${nonCritical.size}", nonCritical.size <= 3)
    }

    @Test
    fun `classifier maps migrated toasts and service events and sanitizes secrets`() {
        val perm = NotificationClassifier.classifyMessage("VPN permission is required to filter apps without root")
        assertEquals(AppNotificationSeverity.WARNING, perm.severity)
        assertEquals(AppNotificationCategory.SECURITY, perm.category)
        assertEquals(AppNotificationActionType.OPEN_PERMISSION_SETTINGS, perm.actionType)

        val fwActive = NotificationClassifier.classifyMessage("NetGate Firewall active")
        assertEquals(AppNotificationSeverity.SUCCESS, fwActive.severity)
        assertEquals(AppNotificationCategory.FIREWALL, fwActive.category)
        assertEquals(AppNotificationActionType.OPEN_FIREWALL, fwActive.actionType)

        val vpnConn = NotificationClassifier.classifyMessage("VPN Guard connected (WARP • Whole System)")
        assertEquals(AppNotificationSeverity.INFO, vpnConn.severity)
        assertEquals(AppNotificationCategory.VPN, vpnConn.category)
        assertEquals(AppNotificationActionType.OPEN_VPN, vpnConn.actionType)

        val vpnRestored = NotificationClassifier.classifyMessage("VPN Guard disconnected — NetGate Firewall restored")
        assertEquals(AppNotificationSeverity.SUCCESS, vpnRestored.severity)

        val ksFail = NotificationClassifier.classifyMessage("Kill switch tunnel could not start")
        assertEquals(AppNotificationSeverity.CRITICAL, ksFail.severity)

        val sanitized = sanitizeNotificationText("Error bearer abc123 https://example.com/path?token=xyz")
        assertFalse(sanitized.contains("abc123"))
        assertFalse(sanitized.contains("token=xyz"))

        // ServiceEventLog mapping: routine STARTED ignored, RECOVERY/ERROR persisted.
        assertNull(
            NotificationClassifier.classifyServiceEvent(
                ServiceEvent(LiveServiceId.FIREWALL, ServiceEventKind.STARTED, "started", 1L)
            )
        )
        val watchdog = NotificationClassifier.classifyServiceEvent(
            ServiceEvent(LiveServiceId.VPN_GUARD, ServiceEventKind.RECOVERY, "VPN Guard dropped; watchdog is recovering", 2L)
        )
        assertNotNull(watchdog)
        assertEquals(AppNotificationSeverity.WARNING, watchdog?.severity)
        assertEquals(AppNotificationActionType.OPEN_VPN, watchdog?.actionType)
    }

    @Test
    fun `grouping sorting and filtering behave correctly`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 21, 15, 0, 0, 0, zone).toInstant().toEpochMilli()
        val todayItem = sample("1", "Today", AppNotificationSeverity.INFO, AppNotificationCategory.VPN, now - 10_000L, false)
        val yesterdayItem = sample("2", "Yesterday", AppNotificationSeverity.WARNING, AppNotificationCategory.FIREWALL, now - 24L * 3600_000L, true)
        val earlierItem = sample("3", "Earlier", AppNotificationSeverity.CRITICAL, AppNotificationCategory.SECURITY, now - 72L * 3600_000L, false)

        val grouped = groupNotificationsByDay(listOf(earlierItem, todayItem, yesterdayItem), now, zone)
        assertEquals(
            listOf(NotificationTimeGroup.TODAY, NotificationTimeGroup.YESTERDAY, NotificationTimeGroup.EARLIER),
            grouped.map { it.group }
        )
        assertEquals(listOf("1", "3"), filterNotifications(listOf(todayItem, yesterdayItem, earlierItem), null, unreadOnly = true).map { it.id })
        assertEquals(listOf("2"), filterNotifications(listOf(todayItem, yesterdayItem, earlierItem), AppNotificationCategory.FIREWALL, unreadOnly = false).map { it.id })
    }

    @Test
    fun `bell badge states cover neutral unread 99plus and critical`() {
        assertEquals(NotificationBellState.NEUTRAL, resolveNotificationBellState(0, 0))
        assertEquals(NotificationBellState.UNREAD, resolveNotificationBellState(3, 0))
        assertEquals(NotificationBellState.CRITICAL, resolveNotificationBellState(2, 1))
        assertEquals("", formatNotificationBadgeCount(0))
        assertEquals("7", formatNotificationBadgeCount(7))
        assertEquals("99+", formatNotificationBadgeCount(142))

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK) {
                NotificationBellButton(unreadCount = 120, unreadCriticalCount = 2, onClick = {})
            }
        }
        composeRule.onNodeWithTag("notification_unread_badge", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithText("99+", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Notifications, 120 unread, 2 critical").assertIsDisplayed()
    }

    @Test
    fun `empty state shows caught up message in light theme`() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.LIGHT) {
                NotificationCenterContent(
                    notifications = emptyList(),
                    unreadCount = 0,
                    onMarkRead = {},
                    onMarkAllRead = {},
                    onClearRead = {},
                    onDeleteNotification = {},
                    onNavigateAction = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("notifications_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("You're all caught up.").assertIsDisplayed()
    }

    @Test
    fun `tapping item marks read opens detail and navigates action in dark theme`() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 12, 21, 15, 0, 0, 0, zone).toInstant().toEpochMilli()
        val item = sample(
            id = "n1",
            title = "VPN disconnected unexpectedly",
            severity = AppNotificationSeverity.CRITICAL,
            category = AppNotificationCategory.VPN,
            timestamp = now - 60_000L,
            isRead = false,
            actionType = AppNotificationActionType.OPEN_VPN
        )
        var markedReadId: String? = null
        var navigatedId: String? = null

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK) {
                NotificationCenterContent(
                    notifications = listOf(item),
                    unreadCount = 1,
                    onMarkRead = { markedReadId = it },
                    onMarkAllRead = {},
                    onClearRead = {},
                    onDeleteNotification = {},
                    onNavigateAction = { navigatedId = it.id },
                    onDismiss = {},
                    nowMillis = now
                )
            }
        }

        composeRule.onNodeWithTag("notifications_group_today").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_unread_dot_n1", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("notification_item_n1").performClick()

        assertEquals("n1", markedReadId)
        composeRule.onNodeWithTag("notification_detail_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("notification_detail_action_button").performClick()
        assertEquals("n1", navigatedId)
    }

    @Test
    fun `fresh database creation rapid repeated burst and DB level privacy sanitization work`() = runTest {
        val db = Room.databaseBuilder(context, NetGateDatabase::class.java, "notif_fresh_install.db")
            .allowMainThreadQueries()
            .build()
        openDb = db
        val readable = db.openHelper.readableDatabase
        assertEquals(14, readable.version)
        // Version 14 adds Family Protection policies; the migration must create the table.
        readable.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'family_protection_policies'"
        ).use { cursor ->
            assertTrue("Expected family_protection_policies table from migration 13 to 14", cursor.moveToFirst())
            assertEquals("family_protection_policies", cursor.getString(0))
        }

        var now = 2_000_000L
        val repo = NotificationRepository(db.appNotificationDao(), clock = { now })

        // Rapid burst of 25 identical events collapses into one record.
        repeat(25) { step ->
            now += 100L
            repo.record(
                title = "Network connection changed",
                description = "Bearer secretTokenValue https://api.example.com/status?auth=topsecret #$step",
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.NETWORK,
                deduplicationKey = "net_change"
            )
        }

        val rows = repo.notificationsFlow.first()
        assertEquals(1, rows.size)
        val saved = rows.first()
        assertEquals(25, saved.occurrenceCount)
        assertFalse(saved.description.contains("secretTokenValue"))
        assertFalse(saved.description.contains("auth=topsecret"))
        assertTrue(saved.description.contains("[redacted]"))
    }

    @Test
    fun `persistence failure preserves critical user error feedback via fallback buffer`() = runTest {
        val failingDao = object : AppNotificationDao {
            override fun observeAll(): Flow<List<AppNotificationEntity>> = flowOf(emptyList())
            override fun observeUnreadCount(): Flow<Int> = flowOf(0)
            override fun observeUnreadCriticalCount(): Flow<Int> = flowOf(0)
            override suspend fun findById(id: String): AppNotificationEntity? = null
            override suspend fun findLatestByDedupKey(key: String): AppNotificationEntity? = null
            override suspend fun insert(entity: AppNotificationEntity): Unit = error("Disk I/O failure")
            override suspend fun update(entity: AppNotificationEntity): Unit = error("Disk I/O failure")
            override suspend fun markRead(id: String): Int = 0
            override suspend fun markAllRead(): Int = 0
            override suspend fun clearRead(): Int = 0
            override suspend fun deleteById(id: String): Int = 0
            override suspend fun pruneOlderThanPreservingUnreadCritical(cutoffMillis: Long): Int = 0
            override suspend fun pruneExcessPreservingUnreadCritical(keepCount: Int): Int = 0
            override suspend fun countAll(): Int = 0
        }
        val failingRepo = NotificationRepository(failingDao)
        NotificationCenter.installForTesting(failingRepo)

        val preserved = NotificationCenter.persistOrFallback(
            ClassifiedNotification(
                title = "Kill Switch failure",
                description = "Emergency protection tunnel failed",
                severity = AppNotificationSeverity.CRITICAL,
                category = AppNotificationCategory.SECURITY,
                actionType = AppNotificationActionType.OPEN_VPN,
                deduplicationKey = "ks_fail"
            )
        )

        val list = NotificationCenter.notificationsFlow().first()
        assertEquals(1, list.size)
        assertEquals(preserved.id, list.first().id)
        assertEquals(1, NotificationCenter.unreadCountFlow().first())
        assertEquals(1, NotificationCenter.unreadCriticalCountFlow().first())
    }

    private fun sample(
        id: String,
        title: String,
        severity: AppNotificationSeverity,
        category: AppNotificationCategory,
        timestamp: Long,
        isRead: Boolean,
        actionType: AppNotificationActionType = AppNotificationActionType.NONE
    ) = AppNotification(
        id = id,
        title = title,
        description = "Details for $title",
        severity = severity,
        category = category,
        createdAt = timestamp,
        updatedAt = timestamp,
        isRead = isRead,
        actionType = actionType
    )
}
