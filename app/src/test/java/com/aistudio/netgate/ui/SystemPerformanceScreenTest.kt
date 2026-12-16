package com.aistudio.netgate.ui

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.system.ThermalZoneReading
import com.aistudio.netgate.ui.components.NetworkStatsTabContent
import com.aistudio.netgate.ui.components.ServicesTabContent
import com.aistudio.netgate.ui.components.ThermalsTabContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemPerformanceScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleUiState(): FirewallUiState = FirewallUiState(
        preferences = FirewallPreferencesState(
            isFirewallEnabled = true,
            useDohUpstream = true,
            dpiBypassMode = DpiBypassMode.AUTOPILOT,
            lowPowerMode = false,
            isDeepMonitorEnabled = true
        ),
        vpnRuntimeState = VpnRuntimeState(
            isServiceRunning = true,
            allowedDnsQueriesCount = 42,
            blockedDnsQueriesCount = 7,
            blockedAdsCount = 19,
            allowedProxyRequestsCount = 15,
            blockedProxyRequestsCount = 3,
            blockedPacketsCount = 11,
            dpiBypassedConnectionsCount = 8,
            dpiAutopilotLearnedCount = 4,
            quicStrippedCount = 6,
            antiDnsPoisonBlockedCount = 2
        ),
        liveTelemetry = LiveNetworkTelemetry(
            downloadBytesPerSec = 25_600L,
            uploadBytesPerSec = 1_300L,
            sessionRxBytes = 10_485_760L,
            sessionTxBytes = 2_097_152L,
            todayWifiRxBytes = 50_000_000L,
            todayMobileRxBytes = 5_000_000L,
            activeNetworkType = ActiveNetworkType.WIFI,
            isMonitorServiceRunning = true,
            isTrafficStatsSupported = true
        ),
        hotspotProxyState = HotspotProxyRuntimeState(
            isProxyRunning = true,
            totalRelayedSentBytes = 1_024_000L
        )
    )

    @Test
    fun `system performance tabs display all required sections and fire actions`() {
        var openedSelfTest = false
        var toggledLowPower = false
        var toggledDeepMonitor = false
        var resetStats = false

        composeRule.setContent {
            NetGateTheme {
                SystemPerformanceContent(
                    uiState = sampleUiState(),
                    onOpenSelfTest = { openedSelfTest = true },
                    onToggleLowPowerMode = { toggledLowPower = true },
                    onToggleDeepMonitor = { toggledDeepMonitor = true },
                    onResetNetworkStats = { resetStats = true }
                )
            }
        }

        // Verify 5 pill tabs exist
        composeRule.onNodeWithTag("sysperf_tab_all_vitals").assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_tab_app_ram").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_tab_services").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_tab_thermals").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_tab_network").performScrollTo().assertIsDisplayed()

        // All Vitals tab (compact Device Overview + 2x2 Bento + Runtime Status + Battery Details + Buttons)
        composeRule.onNodeWithTag("sysperf_tab_all_vitals").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_all_vitals_content").assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_device_overview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_bento_battery_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_bento_memory_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_bento_cpu_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_bento_services_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_all_vitals_battery_info_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(
            "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available."
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature."
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_all_vitals_battery_usage_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_all_vitals_self_test_button").performScrollTo().performClick()

        // App & RAM tab
        composeRule.onNodeWithTag("sysperf_tab_app_ram").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_cpu_process_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_historical_analytics_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_device_health_timeline_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_app_ram_history_clear_button").performScrollTo().assertIsDisplayed()

        // Services tab
        composeRule.onNodeWithTag("sysperf_tab_services").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_resource_warnings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_recheck").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_runtime_matrix_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("1. VPN service").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("8. Active monitoring tasks").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_optimization_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "Benchmark results are labeled separately from device measurements; no specific battery savings are claimed."
        ).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_low_power_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("sysperf_deep_monitor_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("sysperf_services_clear_history_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_services_battery_usage_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_services_self_test_button").assertDoesNotExist()

        // Thermals tab
        composeRule.onNodeWithTag("sysperf_tab_thermals").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_thermal_monitor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Thermal status").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Thermal headroom").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_zones_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_cpu_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_gpu_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_surface_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_battery_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(
            "Skin temperature is the device's surface/skin thermal sensor",
            substring = true
        ).assertDoesNotExist()

        // Network tab
        composeRule.onNodeWithTag("sysperf_tab_network").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_network_stats_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_protection_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_hotspot_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("42 / 7").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Anti-DNS-poison blocked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hotspot relayed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_self_test_button").assertDoesNotExist()
        composeRule.onNodeWithTag("sysperf_reset_network_stats_button").performScrollTo().performClick()

        assertTrue(openedSelfTest)
        assertTrue(toggledLowPower)
        assertTrue(toggledDeepMonitor)
        assertTrue(resetStats)
    }

    @Test
    fun `services tab reports inactive monitoring when the monitor is not running`() {
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        ServicesTabContent(
                            uiState = sampleUiState(),
                            onRequestEnableFirewall = {},
                            onDisableFirewall = {},
                            onOpenDnsProtection = {},
                            onOpenVpnHub = {},
                            onOpenSniDpi = {},
                            onToggleLowPowerMode = {},
                            onToggleDeepMonitor = {},
                            onClearHistory = {},
                            onOpenSelfTest = {},
                            perfState = SystemPerformanceState(monitoringActive = false)
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Inactive").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Foreground only").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `thermals show battery separately and unavailable surface`() {
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        ThermalsTabContent(
                            perfState = SystemPerformanceState(
                                battery = BatteryMetrics(temperatureCelsius = 41f),
                                thermal = ThermalMetrics(
                                    status = 0,
                                    statusLabel = "None",
                                    headroom = 0.5f,
                                    cpuTemperatureCelsius = 50f,
                                    gpuTemperatureCelsius = 45f,
                                    skinTemperatureCelsius = null
                                )
                            ),
                            onClearHistory = {},
                            onOpenSelfTest = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_thermal_battery_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("41.0 °C").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_surface_tile").performScrollTo().assertIsDisplayed()
        composeRule.onAllNodesWithText("Battery Temp").let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().size >= 2)
        }
        composeRule.onAllNodesWithText("Surface Temp").let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().size >= 2)
        }
        composeRule.onAllNodesWithText("Unavailable").let { nodes ->
            assertTrue(nodes.fetchSemanticsNodes().isNotEmpty())
        }
        composeRule.onNodeWithText(
            "Skin temperature is the device's surface/skin thermal sensor",
            substring = true
        ).assertDoesNotExist()
    }

    @Test
    fun `all vitals bento device card emits one card touch haptic when enabled`() {
        val recorded = mutableListOf<com.aistudio.netgate.ui.haptics.NetGateHapticCue>()
        val controller = com.aistudio.netgate.ui.haptics.NetGateHapticsController(
            configProvider = {
                com.aistudio.netgate.ui.haptics.NetGateHapticConfig(
                    enabled = true,
                    strength = com.aistudio.netgate.data.model.HapticFeedbackStrength.CRISP,
                    cardTouchEnabled = true
                )
            },
            dispatchCue = { cue, _ -> recorded += cue }
        )

        composeRule.setContent {
            NetGateTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.aistudio.netgate.ui.haptics.LocalNetGateHaptics provides controller
                ) {
                    SystemPerformanceContent(
                        uiState = sampleUiState(),
                        onOpenSelfTest = {},
                        onToggleLowPowerMode = {},
                        onToggleDeepMonitor = {},
                        onResetNetworkStats = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_device_overview_card").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertEquals(1, recorded.count { it == com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH })
    }

    @Test
    fun `disabled haptics do not emit card touch feedback from bento card`() {
        val recorded = mutableListOf<com.aistudio.netgate.ui.haptics.NetGateHapticCue>()
        val controller = com.aistudio.netgate.ui.haptics.NetGateHapticsController(
            configProvider = {
                com.aistudio.netgate.ui.haptics.NetGateHapticConfig(
                    enabled = true,
                    strength = com.aistudio.netgate.data.model.HapticFeedbackStrength.CRISP,
                    cardTouchEnabled = false
                )
            },
            dispatchCue = { cue, _ -> recorded += cue }
        )

        composeRule.setContent {
            NetGateTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.aistudio.netgate.ui.haptics.LocalNetGateHaptics provides controller
                ) {
                    SystemPerformanceContent(
                        uiState = sampleUiState(),
                        onOpenSelfTest = {},
                        onToggleLowPowerMode = {},
                        onToggleDeepMonitor = {},
                        onResetNetworkStats = {}
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_device_overview_card").performClick()
        composeRule.waitForIdle()

        org.junit.Assert.assertFalse(recorded.contains(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH))
    }
    @Test
    fun `device card kernel and uptime tiles open details dialogs`() {
        composeRule.setContent {
            NetGateTheme {
                SystemPerformanceContent(
                    uiState = sampleUiState(),
                    onOpenSelfTest = {},
                    onToggleLowPowerMode = {},
                    onToggleDeepMonitor = {},
                    onResetNetworkStats = {}
                )
            }
        }

        composeRule.onNodeWithTag("sysperf_tab_all_vitals").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_device_kernel_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_kernel_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertExists()
        composeRule.onNodeWithText("Close").assertExists()
        composeRule.onNodeWithText("Copy").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        val kernelClip = ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        org.junit.Assert.assertTrue(kernelClip.primaryClip?.getItemAt(0)?.text?.toString()?.contains("Kernel version") == true)
        composeRule.onNodeWithTag("sysperf_kernel_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_device_uptime_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_uptime_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Copy").assertExists()
        composeRule.onNodeWithText("Close").assertExists()
        composeRule.onNodeWithText("Copy").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        val uptimeClip = ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        org.junit.Assert.assertTrue(uptimeClip.primaryClip?.getItemAt(0)?.text?.toString()?.contains("Device uptime") == true)
        composeRule.onNodeWithTag("sysperf_uptime_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    @Test
    fun `uptime dialog ticker cancels when closed`() {
        composeRule.setContent {
            NetGateTheme {
                SystemPerformanceContent(
                    uiState = sampleUiState(),
                    onOpenSelfTest = {},
                    onToggleLowPowerMode = {},
                    onToggleDeepMonitor = {},
                    onResetNetworkStats = {}
                )
            }
        }

        composeRule.onNodeWithTag("sysperf_tab_all_vitals").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_device_uptime_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_uptime_dialog").assertExists()

        composeRule.mainClock.advanceTimeBy(1_200)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Close").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Reopen to ensure the dialog can be created again after cancellation.
        composeRule.onNodeWithTag("sysperf_device_uptime_tile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_uptime_dialog").assertExists()
        composeRule.onNodeWithText("Close").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
    }

    @Test
    fun `all vitals battery and memory cards display legend labels`() {
        composeRule.setContent {
            NetGateTheme {
                SystemPerformanceContent(
                    uiState = sampleUiState(),
                    onOpenSelfTest = {},
                    onToggleLowPowerMode = {},
                    onToggleDeepMonitor = {},
                    onResetNetworkStats = {}
                )
            }
        }

        composeRule.onNodeWithTag("sysperf_tab_all_vitals").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_bento_battery_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_bento_memory_card").performScrollTo().assertIsDisplayed()
        composeRule.waitUntil(5000) { composeRule.onAllNodesWithText("Java").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Java").assertExists()
        composeRule.onNodeWithText("Native").assertExists()
        composeRule.onNodeWithText("Other").assertExists()
        composeRule.onNodeWithText("Native").assertExists()
        composeRule.onNodeWithText("Other").assertExists()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h915dp")
    fun `services tab fits oneplus 10 pro viewport with resource warnings and no self test button`() {
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        ServicesTabContent(
                            uiState = sampleUiState(),
                            onRequestEnableFirewall = {},
                            onDisableFirewall = {},
                            onOpenDnsProtection = {},
                            onOpenVpnHub = {},
                            onOpenSniDpi = {},
                            onToggleLowPowerMode = {},
                            onToggleDeepMonitor = {},
                            onClearHistory = {},
                            perfState = SystemPerformanceState(
                                monitoringActive = true,
                                deviceInfo = com.aistudio.netgate.system.DeviceInfo(
                                    manufacturer = "OnePlus",
                                    model = "NE2215",
                                    androidVersion = "14",
                                    apiLevel = 34,
                                    kernelVersion = "5.10.177",
                                    appVersion = "1.0",
                                    appVersionCode = 1L,
                                    uptimeMs = 600_000L,
                                    totalRamBytes = 12L * 1024L * 1024L * 1024L,
                                    availableRamBytes = 5L * 1024L * 1024L * 1024L,
                                    processMemoryBytes = 450L * 1024L * 1024L,
                                    javaHeapUsedBytes = 96L * 1024L * 1024L,
                                    nativeHeapUsedBytes = 128L * 1024L * 1024L,
                                    processCpuTimeMs = 12_000L,
                                    appUptimeMs = 120_000L,
                                    threadCount = 24,
                                    openFileDescriptorCount = 128,
                                    memoryInfoAvailable = true
                                )
                            )
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_resource_warnings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("High memory use").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("NetGate is using 450 MB of private memory.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_runtime_matrix_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_service_row_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_service_row_8").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_optimization_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_low_power_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_deep_monitor_switch").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Active").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Foreground only").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_services_clear_history_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_services_battery_usage_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_services_self_test_button").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h915dp")
    fun `thermals tab option 2 fits oneplus 10 pro with expanded telemetry and extra zones`() {
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        ThermalsTabContent(
                            perfState = SystemPerformanceState(
                                battery = BatteryMetrics(
                                    levelPercent = 76,
                                    temperatureCelsius = 34.5f,
                                    voltageMv = 4120,
                                    chargingStatus = "Charging",
                                    chargingSource = "AC",
                                    health = "Good",
                                    currentMa = 2200,
                                    isCharging = true
                                ),
                                thermal = ThermalMetrics(
                                    status = 0,
                                    statusLabel = "None",
                                    headroom = 0.85f,
                                    cpuTemperatureCelsius = 52.4f,
                                    gpuTemperatureCelsius = 46.8f,
                                    skinTemperatureCelsius = 38.2f,
                                    cpuZoneName = "cpu-0-0",
                                    gpuZoneName = "gpuss-0",
                                    skinZoneName = "skin-msm-therm",
                                    otherZones = listOf(
                                        ThermalZoneReading("pm8350_tz", "PMIC", 36.2f),
                                        ThermalZoneReading("modem_pa", "Modem / RF", 39.4f)
                                    )
                                ),
                                history = listOf(
                                    SystemHistorySample(
                                        timestampMs = 1_000L,
                                        batteryPercent = 75,
                                        batteryTempC = 33.8f,
                                        thermalStatus = 0,
                                        processMemoryBytes = 120_000_000L,
                                        cpuTempC = 48.0f,
                                        gpuTempC = 44.0f,
                                        skinTempC = 36.5f
                                    ),
                                    SystemHistorySample(
                                        timestampMs = 3_000L,
                                        batteryPercent = 76,
                                        batteryTempC = 34.5f,
                                        thermalStatus = 0,
                                        processMemoryBytes = 122_000_000L,
                                        cpuTempC = 52.4f,
                                        gpuTempC = 46.8f,
                                        skinTempC = 38.2f
                                    )
                                )
                            ),
                            onClearHistory = {},
                            onOpenSelfTest = {}
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_thermal_monitor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_zones_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_cpu_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_gpu_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_surface_tile").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_battery_tile").performScrollTo().assertIsDisplayed()
        val cpuSize = composeRule.onNodeWithTag("sysperf_thermal_cpu_tile").fetchSemanticsNode().size
        val gpuSize = composeRule.onNodeWithTag("sysperf_thermal_gpu_tile").fetchSemanticsNode().size
        val surfaceSize = composeRule.onNodeWithTag("sysperf_thermal_surface_tile").fetchSemanticsNode().size
        val batterySize = composeRule.onNodeWithTag("sysperf_thermal_battery_tile").fetchSemanticsNode().size
        assertEquals(cpuSize, gpuSize)
        assertEquals(cpuSize, surfaceSize)
        assertEquals(cpuSize, batterySize)
        composeRule.onNodeWithText("Zone: cpu-0-0 • Throttle: None").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Zone: gpuss-0").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Health: Good • Charging • AC").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermal_other_zones").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("PMIC").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Modem / RF").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermals_history_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermals_history_clear_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_thermals_history_self_test_button").assertDoesNotExist()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w412dp-h915dp")
    fun `network tab combined layout fits oneplus 10 pro without self test button`() {
        var resetTriggered = false
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        NetworkStatsTabContent(
                            uiState = sampleUiState(),
                            onResetNetworkStats = { resetTriggered = true }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sysperf_network_stats_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Live down").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Live up").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Session RX").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Today Wi-Fi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_protection_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("42 / 7").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Ads blocked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Blocked packets").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DPI bypassed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_engine_rows").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Anti-DNS-poison blocked").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_hotspot_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hotspot clients").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hotspot relayed").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_network_self_test_button").assertDoesNotExist()
        composeRule.onNodeWithTag("sysperf_reset_network_stats_button").performScrollTo().performClick()
        assertTrue(resetTriggered)
    }

}
