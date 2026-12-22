package com.aistudio.netgate.service.recovery

/**
 * Descriptive classification of how a process or service session ended.
 *
 * This enum is a data model only. It does not change recovery policy,
 * retry budgets, cooldowns, or foreground-service behavior.
 */
enum class TerminationClassification {
    CONFIRMED_ABNORMAL_TERMINATION,
    SUSPECTED_ABNORMAL_TERMINATION,
    RECOVERABLE_SERVICE_FAILURE,
    INTENTIONAL_SHUTDOWN,
    USER_DISABLED,
    PERMISSION_TRANSITION,
    NETWORK_TRANSITION,
    STALE_LIFECYCLE_OPERATION,
    REBOOT_INTERRUPTION,
    UNKNOWN_TERMINATION
}