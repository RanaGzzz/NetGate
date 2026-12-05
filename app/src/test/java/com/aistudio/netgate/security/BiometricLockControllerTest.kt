package com.aistudio.netgate.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BiometricLockControllerTest {

    @Test
    fun unavailableAuthenticationDoesNotSucceed() {
        val activity = Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java)
            .setup()
            .get()

        var result: Boolean? = null
        BiometricLockController.authenticate(
            activity,
            "Unlock NetGate",
            availabilityOverride = false
        ) { success -> result = success }

        assertEquals(false, result)
    }

    @Test
    fun duplicatePromptIsRejectedWhileFirstIsPending() {
        val activity = Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java)
            .setup()
            .get()

        var first: Boolean? = null
        var second: Boolean? = null
        BiometricLockController.authenticate(activity, "Unlock NetGate") { first = it }
        BiometricLockController.authenticate(activity, "Unlock NetGate") { second = it }

        assertNull(first)
        assertEquals(false, second)
    }

    
    fun authenticationCanBeRetriedAfterCompletion() {
        val activity = Robolectric.buildActivity(androidx.fragment.app.FragmentActivity::class.java)
            .setup()
            .get()

        var first: Boolean? = null
        var second: Boolean? = null
        BiometricLockController.authenticate(
            activity,
            "Unlock NetGate",
            availabilityOverride = false
        ) { first = it }
        BiometricLockController.authenticate(
            activity,
            "Unlock NetGate",
            availabilityOverride = false
        ) { second = it }

        assertEquals(false, first)
        assertEquals(false, second)
    }
}

