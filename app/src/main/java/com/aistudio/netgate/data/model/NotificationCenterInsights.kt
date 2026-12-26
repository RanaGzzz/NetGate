package com.aistudio.netgate.data.model

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Immutable
data class NotificationPulseBucket(
    val hourIndex: Int, // 0 = oldest (23h ago), 23 = current hour
    val startMillis: Long,
    val endMillis: Long,
    val hourLabel: String,
    val criticalCount: Int,
    val warningCount: Int,
    val infoCount: Int
) {
    val totalCount: Int get() = criticalCount + warningCount + infoCount
}

@Immutable
sealed interface NotificationTimelineEntry {
    val key: String
    val latestTimestamp: Long

    data class Single(
        val notification: AppNotification
    ) : NotificationTimelineEntry {
        override val key: String get() = notification.id
        override val latestTimestamp: Long get() = notification.displayTimestamp
    }

    data class Thread(
        override val key: String,
        val title: String,
        val category: AppNotificationCategory,
        val highestSeverity: AppNotificationSeverity,
        val items: List<AppNotification>,
        val earliestTimestamp: Long,
        override val latestTimestamp: Long
    ) : NotificationTimelineEntry {
        val unreadCount: Int get() = items.count { !it.isRead }
        val durationMs: Long get() = (latestTimestamp - earliestTimestamp).coerceAtLeast(0L)
        val totalOccurrences: Int get() = items.sumOf { it.occurrenceCount.coerceAtLeast(1) }
    }
}

@Immutable
data class NotificationAwayDigest(
    val sinceMillis: Long,
    val totalEvents: Int,
    val criticalCount: Int,
    val warningCount: Int,
    val infoAndSuccessCount: Int,
    val topCategory: AppNotificationCategory?,
    val headline: String,
    val summary: String,
    val worstSeverity: AppNotificationSeverity
)

@Immutable
data class NotificationZenState(
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val autoDigestLowSeverity: Boolean = false,
    val mutedCategories: Set<AppNotificationCategory> = emptySet(),
    val pinnedIds: Set<String> = emptySet(),
    val snoozedUntilById: Map<String, Long> = emptyMap(),
    val lastOpenedAtMillis: Long = 0L,
    val digestDismissedUntilMillis: Long = 0L
) {
    val hasActiveRules: Boolean
        get() = quietHoursEnabled || autoDigestLowSeverity || mutedCategories.isNotEmpty()

    fun isInQuietHours(nowMillis: Long): Boolean {
        if (!quietHoursEnabled) return false
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        return if (quietStartHour <= quietEndHour) {
            hour in quietStartHour until quietEndHour
        } else {
            hour >= quietStartHour || hour < quietEndHour
        }
    }

    fun isSnoozed(id: String, nowMillis: Long): Boolean {
        val until = snoozedUntilById[id] ?: return false
        return until > nowMillis
    }

    fun isMutedByZen(notification: AppNotification, nowMillis: Long): Boolean {
        if (notification.severity == AppNotificationSeverity.CRITICAL) return false
        if (notification.category in mutedCategories) return true
        if (isInQuietHours(nowMillis) &&
            (notification.severity == AppNotificationSeverity.INFO ||
                notification.severity == AppNotificationSeverity.SUCCESS)
        ) {
            return true
        }
        return false
    }
}

/**
 * Builds 24 hourly buckets ending at the current hour for the interactive Time-Machine Pulse Strip.
 */
fun build24HourPulseBuckets(
    notifications: List<AppNotification>,
    nowMillis: Long = System.currentTimeMillis()
): List<NotificationPulseBucket> {
    val hourMs = 3_600_000L
    val currentHourStart = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val windowStart = currentHourStart - 23L * hourMs
    val cal = Calendar.getInstance()

    val critical = IntArray(24)
    val warning = IntArray(24)
    val info = IntArray(24)

    for (item in notifications) {
        val ts = item.displayTimestamp
        if (ts < windowStart || ts > currentHourStart + hourMs) continue
        val idx = ((ts - windowStart) / hourMs).toInt().coerceIn(0, 23)
        when (item.severity) {
            AppNotificationSeverity.CRITICAL -> critical[idx]++
            AppNotificationSeverity.WARNING -> warning[idx]++
            AppNotificationSeverity.INFO, AppNotificationSeverity.SUCCESS -> info[idx]++
        }
    }

    return (0 until 24).map { idx ->
        val start = windowStart + idx * hourMs
        cal.timeInMillis = start
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val label = when {
            h == 0 -> "12a"
            h < 12 -> "${h}a"
            h == 12 -> "12p"
            else -> "${h - 12}p"
        }
        NotificationPulseBucket(
            hourIndex = idx,
            startMillis = start,
            endMillis = start + hourMs,
            hourLabel = label,
            criticalCount = critical[idx],
            warningCount = warning[idx],
            infoCount = info[idx]
        )
    }
}

/**
 * Folds related bursts (same deduplication key or same category within a short window)
 * into expandable Smart Incident Thread bubbles while keeping single alerts untouched.
 */
fun buildNotificationTimelineEntries(
    notifications: List<AppNotification>,
    burstWindowMs: Long = 15L * 60L * 1000L
): List<NotificationTimelineEntry> {
    if (notifications.size < 2) {
        return notifications.map { NotificationTimelineEntry.Single(it) }
    }
    val sorted = notifications.sortedByDescending { it.displayTimestamp }
    val consumed = BooleanArray(sorted.size)
    val entries = mutableListOf<NotificationTimelineEntry>()

    for (i in sorted.indices) {
        if (consumed[i]) continue
        val anchor = sorted[i]
        consumed[i] = true

        val group = mutableListOf(anchor)
        for (j in (i + 1) until sorted.size) {
            if (consumed[j]) continue
            val candidate = sorted[j]
            val sameDedup = anchor.deduplicationKey.isNotBlank() &&
                anchor.deduplicationKey == candidate.deduplicationKey
            val sameBurst = anchor.category == candidate.category &&
                (anchor.displayTimestamp - candidate.displayTimestamp) in 0L..burstWindowMs &&
                anchor.severity != AppNotificationSeverity.CRITICAL &&
                candidate.severity != AppNotificationSeverity.CRITICAL
            if (sameDedup || (sameBurst && group.size < 6)) {
                group.add(candidate)
                consumed[j] = true
            }
        }

        if (group.size >= 2) {
            val highest = group.maxByOrNull { it.severity.priority }?.severity ?: anchor.severity
            val earliest = group.minOf { it.createdAt }
            val latest = group.maxOf { it.displayTimestamp }
            val leadTitle = when {
                anchor.deduplicationKey.isNotBlank() -> anchor.title
                else -> "${anchor.category.label} Activity Burst"
            }
            entries.add(
                NotificationTimelineEntry.Thread(
                    key = "thread_${anchor.id}_${group.size}",
                    title = leadTitle,
                    category = anchor.category,
                    highestSeverity = highest,
                    items = group,
                    earliestTimestamp = earliest,
                    latestTimestamp = latest
                )
            )
        } else {
            entries.add(NotificationTimelineEntry.Single(anchor))
        }
    }

    return entries.sortedByDescending { it.latestTimestamp }
}

/**
 * Computes a calm "While You Were Away" briefing card when meaningful recent events exist.
 */
fun buildAwayDigest(
    notifications: List<AppNotification>,
    lastOpenedAtMillis: Long,
    nowMillis: Long,
    digestDismissedUntilMillis: Long
): NotificationAwayDigest? {
    if (nowMillis < digestDismissedUntilMillis || notifications.isEmpty()) return null
    val fallbackWindow = 12L * 3_600_000L
    val since = if (lastOpenedAtMillis in 1L..(nowMillis - 30L * 60_000L)) {
        lastOpenedAtMillis
    } else {
        nowMillis - fallbackWindow
    }
    val recent = notifications.filter { it.displayTimestamp >= since }
    if (recent.size < 2) return null

    val critical = recent.count { it.severity == AppNotificationSeverity.CRITICAL }
    val warning = recent.count { it.severity == AppNotificationSeverity.WARNING }
    val infoSuccess = recent.size - critical - warning
    val topCategory = recent.groupingBy { it.category }.eachCount().maxByOrNull { it.value }?.key
    val worst = recent.maxByOrNull { it.severity.priority }?.severity ?: AppNotificationSeverity.INFO

    val headline = when {
        critical > 0 -> "$critical critical alert${if (critical == 1) "" else "s"} need attention"
        warning > 0 -> "$warning warning${if (warning == 1) "" else "s"} logged while away"
        else -> "All quiet while you were away"
    }
    val parts = buildList {
        add("${recent.size} event${if (recent.size == 1) "" else "s"}")
        if (critical > 0) add("$critical critical")
        if (warning > 0) add("$warning warning")
        if (infoSuccess > 0) add("$infoSuccess calm")
        if (topCategory != null) add("mostly ${topCategory.label}")
    }
    return NotificationAwayDigest(
        sinceMillis = since,
        totalEvents = recent.size,
        criticalCount = critical,
        warningCount = warning,
        infoAndSuccessCount = infoSuccess,
        topCategory = topCategory,
        headline = headline,
        summary = parts.joinToString(" • "),
        worstSeverity = worst
    )
}

fun formatBurstDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    return when {
        totalSeconds < 60L -> "${totalSeconds}s"
        totalSeconds < 3600L -> "${totalSeconds / 60L}m"
        else -> "${totalSeconds / 3600L}h"
    }
}

fun formatIncidentReport(
    notification: AppNotification,
    networkSnapshot: String
): String {
    val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault())
    return buildString {
        appendLine("NetGate Incident Report")
        appendLine("Title: ${notification.title}")
        appendLine("Severity: ${notification.severity.label}")
        appendLine("Category: ${notification.category.label}")
        appendLine("Occurrences: ${notification.occurrenceCount}")
        appendLine("First seen: ${fmt.format(Date(notification.createdAt))}")
        appendLine("Last seen: ${fmt.format(Date(notification.displayTimestamp))}")
        if (networkSnapshot.isNotBlank()) {
            appendLine("Network snapshot: $networkSnapshot")
        }
        appendLine("Details: ${notification.description}")
    }.trim()
}

fun exportNotificationsAsText(
    notifications: List<AppNotification>,
    networkSnapshot: String
): String {
    val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
    return buildString {
        appendLine("NetGate Signal Timeline Export (${notifications.size} events)")
        if (networkSnapshot.isNotBlank()) appendLine("Current state: $networkSnapshot")
        appendLine("----------------------------------------")
        notifications.take(150).forEach { item ->
            appendLine(
                "[${item.severity.label}] [${item.category.label}] ${fmt.format(Date(item.displayTimestamp))} — ${item.title}"
            )
            appendLine("  ${item.description}")
            if (item.occurrenceCount > 1) appendLine("  (Repeated ×${item.occurrenceCount})")
        }
    }.trim()
}

/**
 * Lightweight SharedPreferences store for Notification Center Zen rules, pins, snoozes, and digest tracking.
 * Keeps Room schema untouched while persisting all user preferences across restarts.
 */
object NotificationCenterPrefs {
    private const val PREFS_NAME = "netgate_notification_center_prefs"
    private const val KEY_QUIET_ENABLED = "quiet_enabled"
    private const val KEY_QUIET_START = "quiet_start_hour"
    private const val KEY_QUIET_END = "quiet_end_hour"
    private const val KEY_AUTO_DIGEST = "auto_digest_low"
    private const val KEY_MUTED_CATEGORIES = "muted_categories"
    private const val KEY_PINNED_IDS = "pinned_ids"
    private const val KEY_SNOOZED = "snoozed_map"
    private const val KEY_LAST_OPENED = "last_opened_at"
    private const val KEY_DIGEST_DISMISSED_UNTIL = "digest_dismissed_until"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context, nowMillis: Long = System.currentTimeMillis()): NotificationZenState {
        val p = prefs(context)
        val muted = p.getStringSet(KEY_MUTED_CATEGORIES, emptySet())
            .orEmpty()
            .mapNotNull { name -> AppNotificationCategory.entries.firstOrNull { it.name == name } }
            .toSet()
        val pinned = p.getStringSet(KEY_PINNED_IDS, emptySet()).orEmpty().toSet()
        val rawSnooze = p.getString(KEY_SNOOZED, "").orEmpty()
        val snoozed = rawSnooze.split(";")
            .mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) {
                    val until = parts[1].toLongOrNull()
                    if (until != null && until > nowMillis) parts[0] to until else null
                } else null
            }
            .toMap()

        return NotificationZenState(
            quietHoursEnabled = p.getBoolean(KEY_QUIET_ENABLED, false),
            quietStartHour = p.getInt(KEY_QUIET_START, 22).coerceIn(0, 23),
            quietEndHour = p.getInt(KEY_QUIET_END, 7).coerceIn(0, 23),
            autoDigestLowSeverity = p.getBoolean(KEY_AUTO_DIGEST, false),
            mutedCategories = muted,
            pinnedIds = pinned,
            snoozedUntilById = snoozed,
            lastOpenedAtMillis = p.getLong(KEY_LAST_OPENED, 0L),
            digestDismissedUntilMillis = p.getLong(KEY_DIGEST_DISMISSED_UNTIL, 0L)
        )
    }

    fun save(context: Context, state: NotificationZenState) {
        val serializedSnooze = state.snoozedUntilById.entries
            .joinToString(";") { "${it.key}=${it.value}" }
        prefs(context).edit()
            .putBoolean(KEY_QUIET_ENABLED, state.quietHoursEnabled)
            .putInt(KEY_QUIET_START, state.quietStartHour)
            .putInt(KEY_QUIET_END, state.quietEndHour)
            .putBoolean(KEY_AUTO_DIGEST, state.autoDigestLowSeverity)
            .putStringSet(KEY_MUTED_CATEGORIES, state.mutedCategories.map { it.name }.toSet())
            .putStringSet(KEY_PINNED_IDS, state.pinnedIds)
            .putString(KEY_SNOOZED, serializedSnooze)
            .putLong(KEY_LAST_OPENED, state.lastOpenedAtMillis)
            .putLong(KEY_DIGEST_DISMISSED_UNTIL, state.digestDismissedUntilMillis)
            .apply()
    }

    fun markOpened(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        prefs(context).edit().putLong(KEY_LAST_OPENED, nowMillis).apply()
    }
}
