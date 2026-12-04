package com.aistudio.netgate.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiProfilePolicyTest {

    private val profiles = listOf(
        WifiProfile(ssid = "Home", blockWifi = true),
        WifiProfile(ssid = "Cafe", blockWifi = false)
    )

    private fun decide(
        ssid: String?,
        locked: Boolean = false,
        timerActive: Boolean = false,
        applied: String? = null,
        suppressed: String? = null
    ) = WifiProfilePolicy.decide(
        profiles = profiles,
        connectedSsid = ssid,
        isGlobalWifiLocked = locked,
        hasActiveTimer = timerActive,
        appliedProfileSsid = applied,
        suppressedProfileSsid = suppressed
    )

    @Test
    fun `matching is case-insensitive and trimmed`() {
        assertEquals("Home", WifiProfilePolicy.resolve(profiles, " home ")?.ssid)
        assertEquals("Cafe", WifiProfilePolicy.resolve(profiles, "CAFE")?.ssid)
    }

    @Test
    fun `unknown or empty SSID has no profile`() {
        assertNull(WifiProfilePolicy.resolve(profiles, "Office"))
        assertNull(WifiProfilePolicy.resolve(profiles, null))
        assertNull(WifiProfilePolicy.resolve(profiles, "   "))
    }

    @Test
    fun `joining a blocking profile applies the lock`() {
        assertEquals(WifiProfileLockAction.APPLY, decide(ssid = "Home"))
    }

    @Test
    fun `non-blocking or unknown network does not lock`() {
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = "Cafe"))
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = "Office"))
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = null))
    }

    @Test
    fun `already applied profile is not re-applied`() {
        assertEquals(
            WifiProfileLockAction.NONE,
            decide(ssid = " home ", locked = true, applied = "Home")
        )
    }

    @Test
    fun `manual lock is never claimed by a profile`() {
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = "Home", locked = true))
    }

    @Test
    fun `active timer keeps ownership of the lock`() {
        assertEquals(
            WifiProfileLockAction.NONE,
            decide(ssid = "Home", timerActive = true)
        )
        // Even a previously applied profile must not release a lock while the timer is counting down.
        assertEquals(
            WifiProfileLockAction.NONE,
            decide(ssid = "Cafe", locked = true, timerActive = true, applied = "Home")
        )
    }

    @Test
    fun `leaving the profiled network restores the lock`() {
        assertEquals(
            WifiProfileLockAction.RELEASE,
            decide(ssid = "Cafe", locked = true, applied = "Home")
        )
        assertEquals(
            WifiProfileLockAction.RELEASE,
            decide(ssid = null, locked = true, applied = "Home")
        )
    }

    @Test
    fun `releasing after the user already unlocked only clears the marker`() {
        assertEquals(
            WifiProfileLockAction.RELEASE,
            decide(ssid = "Cafe", locked = false, applied = "Home")
        )
    }

    @Test
    fun `manual lock with no profile history is left alone on every change`() {
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = "Cafe", locked = true))
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = null, locked = true))
    }

    @Test
    fun `blank applied marker is treated as no profile lock`() {
        assertEquals(WifiProfileLockAction.NONE, decide(ssid = "Cafe", locked = true, applied = "   "))
    }

    @Test
    fun `manual restore on the profiled network is not re-applied`() {
        // The user restored Wi-Fi by hand on Home: every later capability callback must agree.
        repeat(3) {
            assertEquals(
                WifiProfileLockAction.NONE,
                decide(ssid = "Home", locked = false, suppressed = " home ")
            )
        }
    }

    @Test
    fun `suppression for another network does not stop a different profile`() {
        assertEquals(
            WifiProfileLockAction.APPLY,
            decide(ssid = "Home", suppressed = "Cafe")
        )
    }

    @Test
    fun `unknown SSID keeps the current lock state instead of releasing it`() {
        // Android reports this while associated without location permission, so the profile lock
        // must survive the callback rather than be dropped and re-applied.
        assertEquals(
            WifiProfileLockAction.NONE,
            decide(ssid = "<unknown ssid>", locked = true, applied = "Home")
        )
        assertEquals(
            WifiProfileLockAction.NONE,
            decide(ssid = "<unknown ssid>", locked = false)
        )
        assertNull(WifiProfilePolicy.normalizeSsid("<unknown ssid>"))
        assertNull(WifiProfilePolicy.resolve(profiles, "<unknown ssid>"))
        assertTrue(WifiProfilePolicy.isUnknownSsid(" \"<unknown ssid>\" "))
    }
}
