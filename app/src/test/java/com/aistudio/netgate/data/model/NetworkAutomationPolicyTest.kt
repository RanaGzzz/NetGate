package com.aistudio.netgate.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkAutomationPolicyTest {

    private fun decide(
        networkType: ActiveNetworkType = ActiveNetworkType.WIFI,
        enabled: Boolean = true,
        locked: Boolean = false,
        automationOwned: Boolean = false,
        timerActive: Boolean = false,
        profileOwnsLock: Boolean = false,
        ssid: String? = "Home",
        suppressed: String? = null
    ) = NetworkAutomationPolicy.decide(
        enabled = enabled,
        networkType = networkType,
        isGlobalWifiLocked = locked,
        lockAppliedByAutomation = automationOwned,
        hasActiveTimer = timerActive,
        profileOwnsLock = profileOwnsLock,
        suppressedSsid = suppressed,
        connectedSsid = ssid
    )

    @Test
    fun `locks wifi when the rule is on and the device joins a network`() {
        assertEquals(NetworkAutomationAction.LOCK_WIFI, decide())
        assertEquals(NetworkAutomationAction.LOCK_WIFI, decide(networkType = ActiveNetworkType.WIFI))
    }

    @Test
    fun `does nothing while the rule is off`() {
        assertEquals(NetworkAutomationAction.NONE, decide(enabled = false))
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(enabled = false, networkType = ActiveNetworkType.MOBILE_DATA)
        )
    }

    @Test
    fun `releases only its own lock when leaving wifi`() {
        assertEquals(
            NetworkAutomationAction.UNLOCK_WIFI,
            decide(networkType = ActiveNetworkType.MOBILE_DATA, locked = true, automationOwned = true)
        )
        assertEquals(
            NetworkAutomationAction.UNLOCK_WIFI,
            decide(networkType = ActiveNetworkType.OTHER, locked = true, automationOwned = true)
        )
    }

    @Test
    fun `never releases a manual lock on leaving wifi`() {
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(networkType = ActiveNetworkType.MOBILE_DATA, locked = true, automationOwned = false)
        )
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(networkType = ActiveNetworkType.NONE, locked = true, automationOwned = false)
        )
    }

    @Test
    fun `manual lock is never claimed`() {
        assertEquals(NetworkAutomationAction.NONE, decide(locked = true, automationOwned = false))
    }

    @Test
    fun `already applied lock is not re-applied`() {
        assertEquals(NetworkAutomationAction.NONE, decide(locked = true, automationOwned = true))
    }

    @Test
    fun `active timer and profile lock take precedence`() {
        assertEquals(NetworkAutomationAction.NONE, decide(timerActive = true))
        assertEquals(NetworkAutomationAction.NONE, decide(timerActive = true, locked = true, automationOwned = true))
        assertEquals(NetworkAutomationAction.NONE, decide(profileOwnsLock = true))
        assertEquals(NetworkAutomationAction.NONE, decide(profileOwnsLock = true, locked = true))
    }

    @Test
    fun `manual restore on the current network keeps the rule dormant`() {
        assertEquals(NetworkAutomationAction.NONE, decide(suppressed = " home "))
        // Suppression is per network: another SSID still gets the rule.
        assertEquals(NetworkAutomationAction.LOCK_WIFI, decide(suppressed = "Cafe"))
        // Mobile data ignores suppression entirely.
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(suppressed = "Home", networkType = ActiveNetworkType.MOBILE_DATA)
        )
    }

    @Test
    fun `unknown SSID keeps the current state`() {
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(ssid = "<unknown ssid>", locked = true, automationOwned = true)
        )
        assertEquals(NetworkAutomationAction.NONE, decide(ssid = "<unknown ssid>"))
        assertEquals(NetworkAutomationAction.NONE, decide(ssid = null))
        assertEquals(NetworkAutomationAction.NONE, decide(ssid = "  "))
    }

    @Test
    fun `turning the rule off gives back only the automation lock`() {
        assertEquals(
            NetworkAutomationAction.UNLOCK_WIFI,
            decide(enabled = false, locked = true, automationOwned = true)
        )
        assertEquals(
            NetworkAutomationAction.NONE,
            decide(enabled = false, locked = true, automationOwned = false)
        )
    }
}
