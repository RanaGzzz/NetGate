package com.aistudio.netgate.security

import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BiometricEnrollmentCheckerTest {

    @Test
    fun doesNotThrowWhenKeystoreUnavailable() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(BiometricEnrollmentChecker.hasEnrollmentChanged(context))
    }
}