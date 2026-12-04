package com.aistudio.netgate.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BiometricAreaSettingsTest {
    @Test
    fun defaultsAndPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(false, BiometricAreaSettings.isProtected(context, "app_lock"))
        assertEquals(true, BiometricAreaSettings.isProtected(context, "settings_import"))
        BiometricAreaSettings.setProtected(context, "app_lock", true)
        assertTrue(BiometricAreaSettings.isProtected(context, "app_lock"))
        BiometricAreaSettings.setProtected(context, "app_lock", false)
        assertFalse(BiometricAreaSettings.isProtected(context, "app_lock"))
    }

    @Test
    fun allAreasIncludesAppLock() {
        assertTrue(BiometricAreaSettings.allAreas().contains("app_lock"))
    }
}
