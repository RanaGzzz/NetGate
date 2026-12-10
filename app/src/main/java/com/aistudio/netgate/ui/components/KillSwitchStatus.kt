package com.aistudio.netgate.ui.components

enum class KillSwitchStatus {
    DISABLED,
    READY,
    PROTECTION_ACTIVE,
    PROTECTION_UNAVAILABLE,
    RECOVERY_IN_PROGRESS,
    RECOVERY_REQUIRED
}

val KillSwitchStatus.label: String
    get() = when (this) {
        KillSwitchStatus.DISABLED -> "Kill switch is disabled."
        KillSwitchStatus.READY -> "Kill switch is ready."
        KillSwitchStatus.PROTECTION_ACTIVE -> "Kill switch is engaged: traffic is blocked while the tunnel recovers."
        KillSwitchStatus.PROTECTION_UNAVAILABLE -> "Kill switch is engaged, but protection is unavailable."
        KillSwitchStatus.RECOVERY_IN_PROGRESS -> "Kill switch recovery is in progress."
        KillSwitchStatus.RECOVERY_REQUIRED -> "Kill switch recovery is required."
    }

fun resolveKillSwitchStatus(
    killSwitchEnabled: Boolean,
    killSwitchEngaged: Boolean,
    isServiceRunning: Boolean,
    isKillSwitchActive: Boolean,
    recoveryPending: Boolean
): KillSwitchStatus {
    if (!killSwitchEnabled) return KillSwitchStatus.DISABLED
    if (!killSwitchEngaged) return KillSwitchStatus.READY
    if (isServiceRunning && isKillSwitchActive) return KillSwitchStatus.PROTECTION_ACTIVE
    if (recoveryPending) return KillSwitchStatus.RECOVERY_IN_PROGRESS
    if (isServiceRunning && !isKillSwitchActive) return KillSwitchStatus.PROTECTION_UNAVAILABLE
    return KillSwitchStatus.RECOVERY_REQUIRED
}