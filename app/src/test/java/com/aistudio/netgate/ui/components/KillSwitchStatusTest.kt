package com.aistudio.netgate.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class KillSwitchStatusTest {

    @Test
    fun `disabled when kill switch disabled`() {
        assertEquals(
            KillSwitchStatus.DISABLED,
            resolveKillSwitchStatus(
                killSwitchEnabled = false,
                killSwitchEngaged = true,
                isServiceRunning = true,
                isKillSwitchActive = true,
                recoveryPending = false
            )
        )
    }

    @Test
    fun `ready when enabled but not engaged`() {
        assertEquals(
            KillSwitchStatus.READY,
            resolveKillSwitchStatus(
                killSwitchEnabled = true,
                killSwitchEngaged = false,
                isServiceRunning = true,
                isKillSwitchActive = false,
                recoveryPending = false
            )
        )
    }

    @Test
    fun `protection active only when service and active`() {
        assertEquals(
            KillSwitchStatus.PROTECTION_ACTIVE,
            resolveKillSwitchStatus(
                killSwitchEnabled = true,
                killSwitchEngaged = true,
                isServiceRunning = true,
                isKillSwitchActive = true,
                recoveryPending = false
            )
        )
    }

    @Test
    fun `recovery in progress when pending`() {
        assertEquals(
            KillSwitchStatus.RECOVERY_IN_PROGRESS,
            resolveKillSwitchStatus(
                killSwitchEnabled = true,
                killSwitchEngaged = true,
                isServiceRunning = false,
                isKillSwitchActive = false,
                recoveryPending = true
            )
        )
    }

    @Test
    fun `recovery required after exhaustion`() {
        assertEquals(
            KillSwitchStatus.RECOVERY_REQUIRED,
            resolveKillSwitchStatus(
                killSwitchEnabled = true,
                killSwitchEngaged = true,
                isServiceRunning = false,
                isKillSwitchActive = false,
                recoveryPending = false
            )
        )
    }

    @Test
    fun `protection unavailable when service up but not active`() {
        assertEquals(
            KillSwitchStatus.PROTECTION_UNAVAILABLE,
            resolveKillSwitchStatus(
                killSwitchEnabled = true,
                killSwitchEngaged = true,
                isServiceRunning = true,
                isKillSwitchActive = false,
                recoveryPending = false
            )
        )
    }
}