package com.aistudio.netgate

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.BackgroundPowerHelper
import com.aistudio.netgate.service.BackgroundPowerHelper.BatterySettingsOpenResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BatteryOptimizationNavigationTest {

    private val baseContext: Context = ApplicationProvider.getApplicationContext<Application>()

    private class RecordingContext(
        base: Context,
        private val failPreferred: Boolean = false,
        private val failAll: Boolean = false
    ) : ContextWrapper(base) {
        val startedIntents = mutableListOf<Intent>()

        override fun startActivity(intent: Intent) {
            if (failAll || (failPreferred && intent.action == Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) {
                throw ActivityNotFoundException("No activity for ${intent.action}")
            }
            startedIntents += intent
        }
    }

    @Test
    fun `Manage Battery Optimization opens preferred battery settings screen`() {
        val context = RecordingContext(baseContext)

        val result = BackgroundPowerHelper.openBatteryOptimizationSettings(context)

        assertEquals(BatterySettingsOpenResult.OPENED_BATTERY_SETTINGS, result)
        assertEquals(1, context.startedIntents.size)
        assertEquals(
            Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
            context.startedIntents.single().action
        )
    }

    @Test
    fun `Manage Battery Optimization falls back to App Info when preferred screen is unavailable`() {
        val context = RecordingContext(baseContext, failPreferred = true)

        val result = BackgroundPowerHelper.openBatteryOptimizationSettings(context)

        assertEquals(BatterySettingsOpenResult.OPENED_APP_DETAILS, result)
        assertEquals(1, context.startedIntents.size)
        val fallback = context.startedIntents.single()
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, fallback.action)
        assertEquals("package:${context.packageName}", fallback.dataString)
    }

    @Test
    fun `Manage Battery Optimization returns failure safely when both destinations fail`() {
        val context = RecordingContext(baseContext, failAll = true)

        val result = BackgroundPowerHelper.openBatteryOptimizationSettings(context)

        assertEquals(BatterySettingsOpenResult.FAILED, result)
        assertEquals(0, context.startedIntents.size)
    }

    @Test
    fun `Manage Battery Optimization never requests battery exemption automatically`() {
        val preferredContext = RecordingContext(baseContext)
        BackgroundPowerHelper.openBatteryOptimizationSettings(preferredContext)
        assertNotEquals(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            preferredContext.startedIntents.first().action
        )

        val fallbackContext = RecordingContext(baseContext, failPreferred = true)
        BackgroundPowerHelper.openBatteryOptimizationSettings(fallbackContext)
        assertNotEquals(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            fallbackContext.startedIntents.first().action
        )
    }
}
