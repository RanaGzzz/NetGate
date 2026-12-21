package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

enum class AppNotificationSeverity(val label: String, val priority: Int) {
    CRITICAL("Critical", 4),
    WARNING("Warning", 3),
    INFO("Info", 2),
    SUCCESS("Success", 1);

    companion object {
        fun fromName(raw: String): AppNotificationSeverity =
            entries.firstOrNull { it.name == raw } ?: INFO
    }
}

enum class AppNotificationCategory(val label: String) {
    SECURITY("Security"),
    FIREWALL("Firewall"),
    VPN("VPN"),
    NETWORK("Network"),
    SYSTEM("System");

    companion object {
        fun fromName(raw: String): AppNotificationCategory =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class AppNotificationActionType(val label: String) {
    NONE(""),
    OPEN_FIREWALL("Open Firewall"),
    OPEN_VPN("Open VPN Command Center"),
    OPEN_WEBSITES("Open website rules"),
    OPEN_DPI_BYPASS("Open DPI Bypass"),
    OPEN_DNS("Open DNS"),
    OPEN_HOTSPOT("Open Hotspot & Wi-Fi"),
    OPEN_DATA_USAGE("Open Data Usage"),
    OPEN_WIFI("Open Wi-Fi analysis"),
    OPEN_SPEED_TEST("Open Speed Test"),
    OPEN_SYSTEM_PERFORMANCE("Open System & Performance"),
    OPEN_TOOLS("Open Tools"),
    OPEN_SETTINGS("Open Settings"),
    OPEN_DIAGNOSTICS("Open diagnostics"),
    OPEN_PERMISSION_SETTINGS("Open permission settings");

    companion object {
        fun fromName(raw: String): AppNotificationActionType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class NotificationTimeGroup(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    EARLIER("Earlier")
}

enum class NotificationBellState {
    NEUTRAL,
    UNREAD,
    CRITICAL
}

data class AppNotification(
    val id: String,
    val title: String,
    val description: String,
    val severity: AppNotificationSeverity,
    val category: AppNotificationCategory,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val isRead: Boolean = false,
    val actionType: AppNotificationActionType = AppNotificationActionType.NONE,
    val actionTarget: String = "",
    val deduplicationKey: String = "",
    val occurrenceCount: Int = 1
) {
    val hasAction: Boolean get() = actionType != AppNotificationActionType.NONE
    val displayTimestamp: Long get() = maxOf(createdAt, updatedAt)
}

data class ClassifiedNotification(
    val title: String,
    val description: String,
    val severity: AppNotificationSeverity,
    val category: AppNotificationCategory,
    val actionType: AppNotificationActionType = AppNotificationActionType.NONE,
    val actionTarget: String = "",
    val deduplicationKey: String = ""
)

data class NotificationGroupSection(
    val group: NotificationTimeGroup,
    val items: List<AppNotification>
)

fun resolveNotificationBellState(
    unreadCount: Int,
    unreadCriticalCount: Int
): NotificationBellState = when {
    unreadCriticalCount > 0 -> NotificationBellState.CRITICAL
    unreadCount > 0 -> NotificationBellState.UNREAD
    else -> NotificationBellState.NEUTRAL
}

fun formatNotificationBadgeCount(unreadCount: Int): String = when {
    unreadCount <= 0 -> ""
    unreadCount > 99 -> "99+"
    else -> unreadCount.toString()
}

fun groupNotificationsByDay(
    notifications: List<AppNotification>,
    nowMillis: Long = System.currentTimeMillis(),
    zoneId: ZoneId = ZoneId.systemDefault()
): List<NotificationGroupSection> {
    if (notifications.isEmpty()) return emptyList()
    val today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val yesterday: LocalDate = today.minusDays(1)
    val sorted = notifications.sortedWith(
        compareByDescending<AppNotification> { it.displayTimestamp }
            .thenByDescending { it.createdAt }
            .thenBy { it.id }
    )
    val buckets = linkedMapOf<NotificationTimeGroup, MutableList<AppNotification>>()
    for (item in sorted) {
        val date = Instant.ofEpochMilli(item.displayTimestamp).atZone(zoneId).toLocalDate()
        val group = when {
            !date.isBefore(today) -> NotificationTimeGroup.TODAY
            date == yesterday -> NotificationTimeGroup.YESTERDAY
            else -> NotificationTimeGroup.EARLIER
        }
        buckets.getOrPut(group) { mutableListOf() }.add(item)
    }
    return buckets.map { (group, items) -> NotificationGroupSection(group, items) }
}

fun filterNotifications(
    notifications: List<AppNotification>,
    category: AppNotificationCategory?,
    unreadOnly: Boolean
): List<AppNotification> = notifications.filter { item ->
    (category == null || item.category == category) && (!unreadOnly || !item.isRead)
}

fun formatRelativeNotificationTime(
    timestampMs: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val diffMs = (nowMillis - timestampMs).coerceAtLeast(0L)
    val seconds = diffMs / 1000L
    val minutes = seconds / 60L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        seconds < 45L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        days == 1L -> "1d ago"
        days < 30L -> "${days}d ago"
        else -> "${abs(days / 30L).coerceAtLeast(1L)}mo ago"
    }
}

/**
 * Redacts potential secrets, bearer tokens, private keys, or URL query parameters before storing
 * notification text so the Notification Center never exposes sensitive credentials or traffic data.
 */
fun sanitizeNotificationText(raw: String, maxLength: Int = 280): String {
    var cleaned = raw.trim().replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty()) return ""
    cleaned = cleaned.replace(
        Regex("(?i)(bearer\\s+|token[=:]\\s*|password[=:]\\s*|privatekey\\s*=\\s*|secret[=:]\\s*)[^\\s,;]+"),
        "$1[redacted]"
    )
    cleaned = cleaned.replace(
        Regex("(https?://[^\\s?]+)\\?[^\\s]+"),
        "$1"
    )
    return if (cleaned.length > maxLength) cleaned.take(maxLength - 1).trimEnd() + "…" else cleaned
}

object NotificationClassifier {

    /**
     * Classifies legacy in-app toast/snackbar messages into structured notifications while
     * assigning appropriate severity, category, navigation target, and deduplication key.
     */
    fun classifyMessage(rawMessage: String): ClassifiedNotification {
        val message = sanitizeNotificationText(rawMessage, maxLength = 320)
        val lower = message.lowercase(Locale.US)

        // Clipboard / micro confirmations
        if (lower == "copied" || lower.startsWith("copied ")) {
            return ClassifiedNotification(
                title = "Copied to clipboard",
                description = message,
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.SYSTEM,
                deduplicationKey = "clipboard_copy"
            )
        }
        if (lower.contains("clipboard unavailable")) {
            return ClassifiedNotification(
                title = "Clipboard unavailable",
                description = message,
                severity = AppNotificationSeverity.WARNING,
                category = AppNotificationCategory.SYSTEM,
                deduplicationKey = "clipboard_unavailable"
            )
        }

        // Permission errors
        if (lower.contains("permission is required") || lower.contains("without battery restrictions") ||
            lower.contains("permission revoked") || lower.contains("permission denied")
        ) {
            val isBattery = lower.contains("battery")
            return ClassifiedNotification(
                title = if (isBattery) "Battery exemption needed" else "Permission required",
                description = message,
                severity = AppNotificationSeverity.WARNING,
                category = AppNotificationCategory.SECURITY,
                actionType = AppNotificationActionType.OPEN_PERMISSION_SETTINGS,
                actionTarget = if (isBattery) "battery" else "permission",
                deduplicationKey = if (isBattery) "perm_battery" else "perm_${stableSlug(lower)}"
            )
        }

        // Kill switch & critical security failures
        if (lower.contains("kill switch") && (lower.contains("fail") || lower.contains("error") || lower.contains("could not"))) {
            return ClassifiedNotification(
                title = "Kill Switch failure",
                description = message,
                severity = AppNotificationSeverity.CRITICAL,
                category = AppNotificationCategory.SECURITY,
                actionType = AppNotificationActionType.OPEN_VPN,
                deduplicationKey = "kill_switch_failed"
            )
        }

        // VPN Guard events
        if (lower.contains("vpn guard") || lower.contains("wireguard") || lower.contains("openvpn") ||
            lower.contains("warp") || lower.contains("vpngate") || lower.contains("riseupvpn") ||
            lower.contains("public openvpn") || lower.contains("keypair profile") ||
            lower.contains("routing updated") || lower.contains("pick at least one app") ||
            lower.contains("select at least 1 app") || lower.contains("profile not found") ||
            lower.contains("profile configuration updated") || lower.contains("credentials updated")
        ) {
            val isFailure = lower.contains("failed") || lower.contains("invalid") ||
                lower.contains("unable to") || lower.contains("not found")
            val isWarning = lower.contains("pick at least") || lower.contains("select at least") ||
                lower.contains("reconnecting") || lower.contains("dropped")
            val isConnected = lower.contains("connected") && !lower.contains("disconnected")
            val isRestored = lower.contains("restored") || lower.contains("reconnected")
            val severity = when {
                isFailure -> AppNotificationSeverity.WARNING
                isWarning -> AppNotificationSeverity.WARNING
                isRestored -> AppNotificationSeverity.SUCCESS
                isConnected -> AppNotificationSeverity.INFO
                else -> AppNotificationSeverity.INFO
            }
            val title = when {
                isFailure -> "VPN configuration issue"
                isRestored -> "VPN protection restored"
                lower.contains("disconnected") -> "VPN Guard disconnected"
                isConnected -> "VPN Guard connected"
                lower.contains("loaded ") -> "VPN servers updated"
                lower.contains("generated cloudflare warp") -> "WARP profile ready"
                lower.contains("saved ") -> "VPN profile saved"
                lower.contains("removed ") -> "VPN profile removed"
                isWarning -> "VPN routing setup needed"
                else -> "VPN Guard update"
            }
            return ClassifiedNotification(
                title = title,
                description = message,
                severity = severity,
                category = AppNotificationCategory.VPN,
                actionType = AppNotificationActionType.OPEN_VPN,
                deduplicationKey = "vpn_${stableSlug(title)}"
            )
        }

        // Firewall core & app rules
        if (lower.contains("netgate firewall active")) {
            return ClassifiedNotification(
                title = "Firewall active",
                description = message,
                severity = AppNotificationSeverity.SUCCESS,
                category = AppNotificationCategory.FIREWALL,
                actionType = AppNotificationActionType.OPEN_FIREWALL,
                deduplicationKey = "firewall_state_active"
            )
        }
        if (lower.contains("netgate firewall paused")) {
            return ClassifiedNotification(
                title = "Firewall paused",
                description = message,
                severity = AppNotificationSeverity.WARNING,
                category = AppNotificationCategory.FIREWALL,
                actionType = AppNotificationActionType.OPEN_FIREWALL,
                deduplicationKey = "firewall_state_paused"
            )
        }
        if (lower.contains("blocked app") || lower.contains("app unblocked") ||
            lower.contains("per-app network rules") || lower.contains("app(s) in scope") ||
            lower.contains("countdown timer")
        ) {
            return ClassifiedNotification(
                title = when {
                    lower.contains("unblocked") -> "App unblocked"
                    lower.contains("blocked app") -> "App blocked"
                    lower.contains("cleared all per-app") -> "App rules cleared"
                    lower.contains("countdown timer") -> "App timer updated"
                    else -> "Firewall rule updated"
                },
                description = message,
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.FIREWALL,
                actionType = AppNotificationActionType.OPEN_FIREWALL,
                deduplicationKey = "firewall_rule_${stableSlug(message.take(40))}"
            )
        }

        // Websites & Ad Block
        if (lower.contains("domain") || lower.contains("website") || lower.contains("ad filter") ||
            lower.contains("filter list") || lower.contains("whitelist") || lower.contains("blocklist") ||
            lower.contains("false positive") || lower.contains("smart protection") ||
            lower.contains("permanently allowed") || lower.contains("permanently blocked") ||
            lower.contains("temporarily allowed") || lower.contains("adblock backup")
        ) {
            val isError = lower.contains("unable to") || lower.contains("failed") ||
                lower.contains("invalid") || lower.contains("enter a valid")
            val isExpired = lower.contains("expired")
            return ClassifiedNotification(
                title = when {
                    isError -> "Website rule error"
                    isExpired -> "Temporary allow expired"
                    lower.contains("synced ad filter") -> "Ad filter lists synced"
                    lower.contains("permanently blocked") -> "Website blocked"
                    lower.contains("permanently allowed") || lower.contains("whitelist") -> "Website allowed"
                    lower.contains("temporarily allowed") -> "Website temporarily allowed"
                    lower.contains("filter list") -> "Filter list updated"
                    lower.contains("smart protection") -> "Protection profile updated"
                    else -> "Website rules updated"
                },
                description = message,
                severity = if (isError || isExpired) AppNotificationSeverity.WARNING else AppNotificationSeverity.INFO,
                category = AppNotificationCategory.FIREWALL,
                actionType = AppNotificationActionType.OPEN_WEBSITES,
                deduplicationKey = "websites_${if (isError) "error" else stableSlug(message.take(36))}"
            )
        }

        // DPI Bypass & SNI Proxy
        if (lower.contains("sni proxy") || lower.contains("tls fragment") || lower.contains("https proxy port")) {
            val isError = lower.contains("enter a valid") || lower.contains("pick another")
            return ClassifiedNotification(
                title = if (isError) "DPI proxy configuration issue" else "DPI Bypass updated",
                description = message,
                severity = if (isError) AppNotificationSeverity.WARNING else AppNotificationSeverity.INFO,
                category = AppNotificationCategory.SECURITY,
                actionType = AppNotificationActionType.OPEN_DPI_BYPASS,
                deduplicationKey = "dpi_${if (isError) "config_error" else stableSlug(message.take(32))}"
            )
        }

        // DNS events
        if (lower.contains("dns") || lower.contains("autopilot strategy")) {
            val isIssue = lower.contains("issue") || lower.contains("fail") || lower.contains("error")
            return ClassifiedNotification(
                title = if (isIssue) "DNS protection issue" else "DNS settings updated",
                description = message,
                severity = if (isIssue) AppNotificationSeverity.WARNING else AppNotificationSeverity.INFO,
                category = AppNotificationCategory.NETWORK,
                actionType = AppNotificationActionType.OPEN_DNS,
                deduplicationKey = "dns_${stableSlug(message.take(32))}"
            )
        }

        // Hotspot & Wi-Fi events
        if (lower.contains("hotspot") || lower.contains("pac url") || lower.contains("wi-fi") ||
            lower.contains("wifi") || lower.contains("wep")
        ) {
            val isError = lower.contains("failed") || lower.contains("unable") ||
                lower.contains("unsupported") || lower.contains("pick another")
            val isLocked = lower.contains("locked") || lower.contains("auto-lock")
            return ClassifiedNotification(
                title = when {
                    isError -> "Wi-Fi or Hotspot issue"
                    isLocked -> "Wi-Fi traffic locked"
                    lower.contains("hotspot proxy stopped") -> "Hotspot Proxy stopped"
                    lower.contains("hotspot") -> "Hotspot updated"
                    else -> "Network connection update"
                },
                description = message,
                severity = if (isError || isLocked) AppNotificationSeverity.WARNING else AppNotificationSeverity.INFO,
                category = AppNotificationCategory.NETWORK,
                actionType = if (lower.contains("wi-fi") && !lower.contains("timer") && !lower.contains("hotspot")) {
                    AppNotificationActionType.OPEN_WIFI
                } else {
                    AppNotificationActionType.OPEN_HOTSPOT
                },
                deduplicationKey = "net_${stableSlug(message.take(36))}"
            )
        }

        // Diagnostics, backup, import/export, update & settings
        if (lower.contains("diagnostics") || lower.contains("filter log")) {
            val isError = lower.contains("unable") || lower.contains("failed")
            return ClassifiedNotification(
                title = if (isError) "Diagnostics export failed" else "Diagnostics updated",
                description = message,
                severity = if (isError) AppNotificationSeverity.WARNING else AppNotificationSeverity.INFO,
                category = AppNotificationCategory.SYSTEM,
                actionType = AppNotificationActionType.OPEN_DIAGNOSTICS,
                deduplicationKey = "diagnostics_${if (isError) "export_failed" else "updated"}"
            )
        }

        if (lower.contains("backup") || lower.contains("settings import") || lower.contains("settings file") ||
            lower.contains("could not be read") || lower.contains("imported ")
        ) {
            val isError = lower.contains("failed") || lower.contains("could not") || lower.contains("invalid")
            return ClassifiedNotification(
                title = if (isError) "Backup or import failed" else "Settings updated",
                description = message,
                severity = if (isError) AppNotificationSeverity.WARNING else AppNotificationSeverity.SUCCESS,
                category = AppNotificationCategory.SYSTEM,
                actionType = AppNotificationActionType.OPEN_SETTINGS,
                deduplicationKey = "backup_${if (isError) "error" else "update"}"
            )
        }

        if (lower.contains("data usage") || lower.contains("traffic records") ||
            lower.contains("speed icon") || lower.contains("speed & byte") || lower.contains("status bar style")
        ) {
            return ClassifiedNotification(
                title = "Data & speed monitor updated",
                description = message,
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.NETWORK,
                actionType = AppNotificationActionType.OPEN_DATA_USAGE,
                deduplicationKey = "usage_${stableSlug(message.take(30))}"
            )
        }

        if (lower.contains("browser")) {
            return ClassifiedNotification(
                title = "Unable to open browser",
                description = message,
                severity = AppNotificationSeverity.WARNING,
                category = AppNotificationCategory.SYSTEM,
                deduplicationKey = "browser_open_failed"
            )
        }

        if (lower.contains("theme") || lower.contains("blur engine") || lower.contains("performance priority") ||
            lower.contains("background animation") || lower.contains("app icon") || lower.contains("haptic") ||
            lower.contains("navigation tab")
        ) {
            return ClassifiedNotification(
                title = "Appearance & system updated",
                description = message,
                severity = AppNotificationSeverity.INFO,
                category = AppNotificationCategory.SYSTEM,
                actionType = AppNotificationActionType.OPEN_SETTINGS,
                deduplicationKey = "appearance_${stableSlug(message.take(26))}"
            )
        }

        val fallbackSeverity = when {
            lower.contains("critical") || lower.contains("crash") -> AppNotificationSeverity.CRITICAL
            lower.contains("failed") || lower.contains("error") || lower.contains("unable") ||
                lower.contains("invalid") -> AppNotificationSeverity.WARNING
            lower.contains("restored") || lower.contains("completed") || lower.contains("success") ->
                AppNotificationSeverity.SUCCESS
            else -> AppNotificationSeverity.INFO
        }
        return ClassifiedNotification(
            title = when (fallbackSeverity) {
                AppNotificationSeverity.CRITICAL -> "Security alert"
                AppNotificationSeverity.WARNING -> "Action needed"
                AppNotificationSeverity.SUCCESS -> "Operation completed"
                AppNotificationSeverity.INFO -> "NetGate update"
            },
            description = message,
            severity = fallbackSeverity,
            category = AppNotificationCategory.SYSTEM,
            deduplicationKey = "misc_${stableSlug(message.take(40))}"
        )
    }

    /**
     * Maps discrete background lifecycle transitions from [ServiceEventLog] into persistent
     * notifications. Returns null for low-signal routine service chatter to avoid spam.
     */
    fun classifyServiceEvent(event: ServiceEvent): ClassifiedNotification? {
        val message = sanitizeNotificationText(event.message, maxLength = 260)
        val lower = message.lowercase(Locale.US)

        return when (event.service) {
            LiveServiceId.FIREWALL, LiveServiceId.VPN_SERVICE -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = if (lower.contains("kill switch")) "Kill Switch failure" else "Firewall protection error",
                    description = message,
                    severity = AppNotificationSeverity.CRITICAL,
                    category = if (lower.contains("kill switch")) AppNotificationCategory.SECURITY else AppNotificationCategory.FIREWALL,
                    actionType = AppNotificationActionType.OPEN_FIREWALL,
                    deduplicationKey = "svc_firewall_error"
                )
                ServiceEventKind.STOPPED -> {
                    val unexpected = lower.contains("unexpected") || lower.contains("revoked") ||
                        lower.contains("killed") || lower.contains("error")
                    ClassifiedNotification(
                        title = if (unexpected) "Firewall stopped unexpectedly" else "Firewall stopped",
                        description = message,
                        severity = if (unexpected) AppNotificationSeverity.CRITICAL else AppNotificationSeverity.INFO,
                        category = AppNotificationCategory.FIREWALL,
                        actionType = if (lower.contains("revoked")) {
                            AppNotificationActionType.OPEN_PERMISSION_SETTINGS
                        } else {
                            AppNotificationActionType.OPEN_FIREWALL
                        },
                        deduplicationKey = if (unexpected) "svc_firewall_unexpected_stop" else "svc_firewall_stopped"
                    )
                }
                ServiceEventKind.RECOVERY -> ClassifiedNotification(
                    title = if (lower.contains("restored") || lower.contains("recovered") || lower.contains("complete")) {
                        "Firewall recovery completed"
                    } else {
                        "Firewall recovery underway"
                    },
                    description = message,
                    severity = if (lower.contains("restored") || lower.contains("recovered") || lower.contains("complete")) {
                        AppNotificationSeverity.SUCCESS
                    } else {
                        AppNotificationSeverity.WARNING
                    },
                    category = AppNotificationCategory.FIREWALL,
                    actionType = AppNotificationActionType.OPEN_FIREWALL,
                    deduplicationKey = "svc_firewall_recovery"
                )
                ServiceEventKind.STARTED -> null
                ServiceEventKind.INFO -> if (lower.contains("revoked") || lower.contains("fail")) {
                    ClassifiedNotification(
                        title = "Firewall notice",
                        description = message,
                        severity = AppNotificationSeverity.WARNING,
                        category = AppNotificationCategory.FIREWALL,
                        actionType = AppNotificationActionType.OPEN_FIREWALL,
                        deduplicationKey = "svc_firewall_info"
                    )
                } else {
                    null
                }
            }

            LiveServiceId.VPN_GUARD -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = if (lower.contains("kill switch")) "Kill Switch failure" else "VPN protection error",
                    description = message,
                    severity = AppNotificationSeverity.CRITICAL,
                    category = AppNotificationCategory.VPN,
                    actionType = AppNotificationActionType.OPEN_VPN,
                    deduplicationKey = "svc_vpn_error"
                )
                ServiceEventKind.RECOVERY -> ClassifiedNotification(
                    title = if (lower.contains("restored") || lower.contains("reconnected")) {
                        "VPN recovery completed"
                    } else {
                        "VPN dropped — recovering"
                    },
                    description = message,
                    severity = if (lower.contains("restored") || lower.contains("reconnected")) {
                        AppNotificationSeverity.SUCCESS
                    } else {
                        AppNotificationSeverity.WARNING
                    },
                    category = AppNotificationCategory.VPN,
                    actionType = AppNotificationActionType.OPEN_VPN,
                    deduplicationKey = "svc_vpn_recovery"
                )
                ServiceEventKind.STOPPED -> {
                    if (lower.contains("unexpected") || lower.contains("dropped") || lower.contains("revoked")) {
                        ClassifiedNotification(
                            title = "VPN disconnected unexpectedly",
                            description = message,
                            severity = AppNotificationSeverity.CRITICAL,
                            category = AppNotificationCategory.VPN,
                            actionType = AppNotificationActionType.OPEN_VPN,
                            deduplicationKey = "svc_vpn_unexpected_stop"
                        )
                    } else {
                        null
                    }
                }
                ServiceEventKind.STARTED, ServiceEventKind.INFO -> null
            }

            LiveServiceId.DNS -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = "DNS protection issue",
                    description = message,
                    severity = AppNotificationSeverity.WARNING,
                    category = AppNotificationCategory.NETWORK,
                    actionType = AppNotificationActionType.OPEN_DNS,
                    deduplicationKey = "svc_dns_error"
                )
                ServiceEventKind.RECOVERY -> ClassifiedNotification(
                    title = "DNS protection restored",
                    description = message,
                    severity = AppNotificationSeverity.SUCCESS,
                    category = AppNotificationCategory.NETWORK,
                    actionType = AppNotificationActionType.OPEN_DNS,
                    deduplicationKey = "svc_dns_recovery"
                )
                else -> null
            }

            LiveServiceId.HOTSPOT -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = "Hotspot proxy error",
                    description = message,
                    severity = AppNotificationSeverity.WARNING,
                    category = AppNotificationCategory.NETWORK,
                    actionType = AppNotificationActionType.OPEN_HOTSPOT,
                    deduplicationKey = "svc_hotspot_error"
                )
                else -> null
            }

            LiveServiceId.DPI -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = "DPI Bypass error",
                    description = message,
                    severity = AppNotificationSeverity.WARNING,
                    category = AppNotificationCategory.SECURITY,
                    actionType = AppNotificationActionType.OPEN_DPI_BYPASS,
                    deduplicationKey = "svc_dpi_error"
                )
                else -> null
            }

            LiveServiceId.AUTOMATION -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = "Scheduled action failed",
                    description = message,
                    severity = AppNotificationSeverity.WARNING,
                    category = AppNotificationCategory.SYSTEM,
                    actionType = AppNotificationActionType.OPEN_HOTSPOT,
                    deduplicationKey = "svc_automation_error"
                )
                ServiceEventKind.INFO, ServiceEventKind.STARTED, ServiceEventKind.STOPPED -> ClassifiedNotification(
                    title = "Scheduled action update",
                    description = message,
                    severity = AppNotificationSeverity.INFO,
                    category = AppNotificationCategory.NETWORK,
                    actionType = AppNotificationActionType.OPEN_HOTSPOT,
                    deduplicationKey = "svc_automation_event"
                )
                ServiceEventKind.RECOVERY -> null
            }

            LiveServiceId.NETWORK_MONITOR -> when (event.kind) {
                ServiceEventKind.ERROR -> ClassifiedNotification(
                    title = "Network monitor error",
                    description = message,
                    severity = AppNotificationSeverity.WARNING,
                    category = AppNotificationCategory.NETWORK,
                    actionType = AppNotificationActionType.OPEN_DIAGNOSTICS,
                    deduplicationKey = "svc_netmon_error"
                )
                else -> null
            }
        }
    }

    private fun stableSlug(raw: String): String = raw
        .lowercase(Locale.US)
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
        .take(32)
        .ifBlank { "event" }
}
