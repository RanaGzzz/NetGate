package com.aistudio.netgate.ui

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.system.SystemPerformanceMonitor
import com.aistudio.netgate.ui.theme.NetGateTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemPerformanceLowPowerPropagationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun lowPowerPreferencePropagatesToMonitorWhileScreenActive() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = SystemPerformanceMonitor(context)
        var uiState by mutableStateOf(
            FirewallUiState(preferences = FirewallPreferencesState(lowPowerMode = false))
        )

        composeRule.setContent {
            NetGateTheme {
                SystemPerformanceContent(
                    uiState = uiState,
                    monitorFactory = { monitor }
                )
            }
        }
        composeRule.waitForIdle()
        assertFalse(monitor.userLowPowerModeEnabled)

        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = true))
        }
        composeRule.waitForIdle()
        assertTrue(monitor.userLowPowerModeEnabled)

        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = false))
        }
        composeRule.waitForIdle()
        assertFalse(monitor.userLowPowerModeEnabled)

        // Rapid toggles must leave the latest value, not a stale observer.
        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = true))
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = false))
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = true))
        }
        composeRule.waitForIdle()
        assertTrue(monitor.userLowPowerModeEnabled)
    }

    @Test
    fun disposingScreenStopsPollingAndRecreationDoesNotDuplicateMonitor() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scheduler = TestCoroutineScheduler()
        val dispatcher = StandardTestDispatcher(scheduler)
        val created = mutableListOf<SystemPerformanceMonitor>()
        var showScreen by mutableStateOf(true)
        var uiState by mutableStateOf(
            FirewallUiState(preferences = FirewallPreferencesState(lowPowerMode = false))
        )

        composeRule.setContent {
            NetGateTheme {
                if (showScreen) {
                    SystemPerformanceContent(
                        uiState = uiState,
                        monitorFactory = { monitorContext ->
                            SystemPerformanceMonitor(monitorContext, dispatcher).also { created += it }
                        }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        scheduler.runCurrent()
        val monitor = created.single()

        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = true))
        }
        composeRule.waitForIdle()
        assertTrue(monitor.userLowPowerModeEnabled)

        scheduler.advanceTimeBy(1_000L); scheduler.runCurrent()
        val beforeDispose = monitor.state.value.history.size

        composeRule.runOnIdle { showScreen = false }
        composeRule.waitForIdle()
        assertFalse("disposal must stop the monitor", monitor.state.value.monitoringActive)
        scheduler.advanceTimeBy(60_000L); scheduler.runCurrent()
        assertEquals("disposal must stop polling", beforeDispose, monitor.state.value.history.size)

        // The canceled observer must not react to later preference changes.
        composeRule.runOnIdle {
            uiState = uiState.copy(preferences = uiState.preferences.copy(lowPowerMode = false))
        }
        composeRule.waitForIdle()
        assertTrue("a disposed screen must not keep an observer", monitor.userLowPowerModeEnabled)

        composeRule.runOnIdle { showScreen = true }
        composeRule.waitForIdle()
        scheduler.runCurrent()
        assertEquals("recreation must create exactly one monitor", 2, created.size)
        val recreated = created[1]
        assertNotSame(monitor, recreated)
        assertFalse("recreation must not inherit stale Low Power Mode", recreated.userLowPowerModeEnabled)

        val base = recreated.state.value.history.size
        scheduler.advanceTimeBy(1_000L); scheduler.runCurrent()
        assertEquals("one poll job only", base + 1, recreated.state.value.history.size)

        composeRule.runOnIdle { showScreen = false }
        composeRule.waitForIdle()
    }
}
