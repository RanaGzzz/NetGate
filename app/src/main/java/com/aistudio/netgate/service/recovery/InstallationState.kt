package com.aistudio.netgate.service.recovery

/**
 * Three-way installation-state result.
 *
 * CONFIRMED_FRESH_LOCAL_STATE does not prove first-ever installation.
 */
enum class InstallationState {
    CONFIRMED_FRESH_LOCAL_STATE,
    EXISTING_INSTALLATION,
    INDETERMINATE
}

/**
 * A durable-state signal used for installation-state detection.
 *
 * Existence alone is not proof of readability.
 */
data class StateSignal(
    val name: String,
    val exists: Boolean,
    val readable: Boolean,
    val readSucceeded: Boolean
)

object InstallationStateDetector {
    fun detect(signals: List<StateSignal>): InstallationState {
        if (signals.isEmpty()) return InstallationState.INDETERMINATE
        var anyExisting = false
        for (signal in signals) {
            if (!signal.readable || !signal.readSucceeded) {
                // Any failed or inconclusive check makes the whole result indeterminate.
                return InstallationState.INDETERMINATE
            }
            if (signal.exists) {
                anyExisting = true
            }
        }
        if (anyExisting) return InstallationState.EXISTING_INSTALLATION
        // All signals absent and readable.
        val allAbsentAndReadable = signals.all { !it.exists && it.readable && it.readSucceeded }
        return if (allAbsentAndReadable) InstallationState.CONFIRMED_FRESH_LOCAL_STATE else InstallationState.INDETERMINATE
    }
}