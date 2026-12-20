package com.aistudio.netgate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.DpiTelemetry
import com.aistudio.netgate.service.DpiTelemetryProtocol
import com.aistudio.netgate.service.DpiTelemetrySample
import com.aistudio.netgate.service.DpiTelemetrySnapshot
import com.aistudio.netgate.service.DpiTelemetryTraffic
import com.aistudio.netgate.service.DpiWaveModel
import com.aistudio.netgate.service.DpiWaveState
import com.aistudio.netgate.ui.SniDpiContent
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.components.DpiBypassShieldCard
import com.aistudio.netgate.ui.components.DpiWaveAnimateMotionKey
import com.aistudio.netgate.ui.components.DpiWaveArrivalPulseKey
import com.aistudio.netgate.ui.components.DpiWaveChartLayoutKey
import com.aistudio.netgate.ui.components.DpiWaveChartMapper
import com.aistudio.netgate.ui.components.buildDpiWaveChartLayout
import com.aistudio.netgate.ui.components.drawDpiWaveChartCanvas
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.GoogleDnsBlue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.math.sqrt

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DpiWaveChartTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        DpiTelemetry.resetForTest()
    }

    @After
    fun tearDown() {
        composeRule.mainClock.autoAdvance = true
        DpiTelemetry.resetForTest()
    }

    @Test
    fun `irregular timestamps preserve proportional spacing and gap without fake lanes`() {
        DpiTelemetry.onServiceStarted(DpiBypassMode.AUTOPILOT)
        // t0: SPLIT 120B
        ShadowSystemClock.advanceBy(Duration.ofMillis(1_000L))
        DpiTelemetry.record(
            protocol = DpiTelemetryProtocol.TLS,
            strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
            traffic = DpiTelemetryTraffic.SPLIT,
            bytes = 120,
            segmentCount = 2,
            minSegmentBytes = 40,
            maxSegmentBytes = 80
        )
        // t1 = t0 + 250ms: SPLIT 120B (adjacent bucket)
        ShadowSystemClock.advanceBy(Duration.ofMillis(250L))
        DpiTelemetry.record(
            protocol = DpiTelemetryProtocol.TLS,
            strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
            traffic = DpiTelemetryTraffic.SPLIT,
            bytes = 120,
            segmentCount = 2,
            minSegmentBytes = 50,
            maxSegmentBytes = 70
        )
        // t2 = t1 + 1250ms: ORIGINAL 240B after a 1000ms telemetry gap
        ShadowSystemClock.advanceBy(Duration.ofMillis(1_250L))
        DpiTelemetry.record(
            protocol = DpiTelemetryProtocol.TLS,
            strategy = DpiStrategy.DIRECT,
            traffic = DpiTelemetryTraffic.ORIGINAL,
            bytes = 240,
            segmentCount = 1,
            minSegmentBytes = 240,
            maxSegmentBytes = 240
        )

        composeRule.setContent {
            NetGateTheme {
                SniDpiContent(
                    state = WebsiteBlockerUiState(
                        dpiBypassMode = DpiBypassMode.AUTOPILOT,
                        dpiFragmentChunkSize = 4
                    ),
                    isFirewallActive = true,
                    onToggleHttpsProxy = {},
                    onSelectProxyPort = {},
                    onToggleProxyStripTracking = {},
                    onSelectSniPreset = {},
                    onSaveCustomSniProxy = { _, _ -> },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onCopiedProxyEndpoint = {},
                    onClearDnsLogs = {},
                    onRequestEnableFirewall = {},
                    onOpenDpiLogs = {},
                    onAllowDomainTemporarily = { _, _ -> },
                    onAllowDomainPermanently = {},
                    onBlockDomainPermanently = {},
                    onReportFalsePositive = {},
                    onNotifyCopied = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sni_dpi_settings_list")
            .performScrollToNode(hasTestTag("dpi_bypass_card"))
        composeRule.waitForIdle()

        val chartNode = composeRule.onNodeWithTag("dpi_wave_chart")
        chartNode.assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_split").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_original").assertIsDisplayed()
        composeRule.onNodeWithText(DpiWaveChartMapper.VERTICAL_SCALE_LABEL).assertIsDisplayed()

        val semantics = chartNode.fetchSemanticsNode().config
        val stateDesc = semantics.getOrNull(SemanticsProperties.StateDescription).orEmpty()
        assertTrue(
            "Expected chart stateDescription to preserve 2 disjoint segments across telemetry gap, got: $stateDesc",
            stateDesc.contains("2 segments")
        )

        val layout = semantics.getOrNull(DpiWaveChartLayoutKey)
        assertNotNull("Expected rendered chart layout geometry in semantics", layout)
        layout!!
        assertFalse(layout.isEmpty)
        assertEquals(1, layout.splitSegments.size)
        assertEquals(2, layout.splitSegments.single().nodes.size)
        assertEquals(1, layout.originalSegments.size)
        assertEquals(1, layout.originalSegments.single().nodes.size)

        val p0 = layout.splitSegments.single().nodes[0]
        val p1 = layout.splitSegments.single().nodes[1]
        val p2 = layout.originalSegments.single().nodes[0]
        val delta01 = p1.xPx - p0.xPx
        val delta12 = p2.xPx - p1.xPx
        assertTrue("Expected positive spacing between consecutive buckets", delta01 > 0f)
        // t1-t0 = 250ms, t2-t1 = 1250ms (5x larger) -> never redistributed into equal visual lanes
        assertEquals(5.0f, delta12 / delta01, 0.05f)
    }

    @Test
    fun `telemetry gaps break series paths and preserve gap width`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60),
                sample(1_250L, DpiTelemetryTraffic.SPLIT, 140, 2, 60, 80),
                // Missing 1500ms & 1750ms windows (500ms blank gap -> 750ms start-to-start jump)
                sample(2_000L, DpiTelemetryTraffic.SPLIT, 120, 2, 50, 70),
                sample(2_250L, DpiTelemetryTraffic.SPLIT, 160, 2, 80, 80)
            )
        )

        renderShieldCard(waveState = waveState)

        val layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!

        assertEquals(2, layout.splitSegments.size)
        assertEquals(0, layout.originalSegments.size)
        assertEquals(2, layout.splitSegments[0].nodes.size)
        assertEquals(2, layout.splitSegments[1].nodes.size)

        val seg0Delta = layout.splitSegments[0].nodes[1].xPx - layout.splitSegments[0].nodes[0].xPx
        val gapDelta = layout.splitSegments[1].nodes[0].xPx - layout.splitSegments[0].nodes[1].xPx
        assertEquals(3.0f, gapDelta / seg0Delta, 0.05f)

        composeRule.onNodeWithTag("dpi_wave_legend_split").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_original").assertDoesNotExist()
    }

    @Test
    fun `shared vertical scale keeps split and original comparable`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 50, 50),
                sample(1_000L, DpiTelemetryTraffic.ORIGINAL, 10_000, 1, 10_000, 10_000)
            )
        )

        renderShieldCard(waveState = waveState)

        val layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!

        assertTrue(layout.isSinglePoint)
        val splitNode = layout.allSplitNodes.single()
        val origNode = layout.allOriginalNodes.single()
        assertEquals(0.5f, splitNode.xFraction, 0.0001f)
        assertEquals(0.5f, origNode.xFraction, 0.0001f)
        assertEquals(splitNode.xPx, origNode.xPx, 0.5f)
        assertEquals(sqrt(0.01f), splitNode.valueFraction, 0.0001f)
        assertEquals(1.0f, origNode.valueFraction, 0.0001f)
        assertTrue(
            "Expected higher byte count to render higher (smaller yPx) on shared baseline",
            origNode.yPx < splitNode.yPx
        )
    }

    @Test
    fun `missing split series renders only original series and empty state renders standby`() {
        val onlyOriginal = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.ORIGINAL, 80, 1, 80, 80),
                sample(1_250L, DpiTelemetryTraffic.ORIGINAL, 160, 1, 160, 160)
            )
        )
        var currentWave by mutableStateOf(onlyOriginal)

        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DpiBypassShieldCard(
                        dpiBypassMode = DpiBypassMode.AUTOPILOT,
                        dpiFragmentChunkSize = 4,
                        dpiIdleKeepAliveEnabled = true,
                        blockQuicForDpiBypass = true,
                        antiDnsPoisonEnabled = true,
                        dnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
                        dpiBypassedConnectionsCount = 2L,
                        dpiAutopilotLearnedCount = 1,
                        antiDnsPoisonBlockedCount = 0L,
                        quicStrippedCount = 0L,
                        isFirewallActive = true,
                        waveState = currentWave,
                        onSelectDpiMode = {},
                        onSelectChunkSize = {},
                        onToggleIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushCache = {},
                        onRequestEnableFirewall = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("dpi_wave_chart").performScrollTo()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dpi_wave_legend_original").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_split").assertDoesNotExist()
        var layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!
        assertTrue(layout.splitSegments.isEmpty())
        assertEquals(1, layout.originalSegments.size)

        currentWave = DpiWaveState.EMPTY
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dpi_wave_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_original").assertDoesNotExist()
        layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!
        assertTrue(layout.isEmpty)
    }

    @Test
    fun `dpi off does not display stale telemetry`() {
        val staleWave = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 120, 2, 40, 80),
                sample(1_250L, DpiTelemetryTraffic.ORIGINAL, 90, 1, 90, 90)
            )
        )
        var mode by mutableStateOf(DpiBypassMode.AUTOPILOT)

        composeRule.setContent {
            NetGateTheme {
                SniDpiContent(
                    state = WebsiteBlockerUiState(
                        dpiBypassMode = mode,
                        dpiFragmentChunkSize = 4
                    ),
                    isFirewallActive = true,
                    waveState = staleWave,
                    onToggleHttpsProxy = {},
                    onSelectProxyPort = {},
                    onToggleProxyStripTracking = {},
                    onSelectSniPreset = {},
                    onSaveCustomSniProxy = { _, _ -> },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onCopiedProxyEndpoint = {},
                    onClearDnsLogs = {},
                    onRequestEnableFirewall = {},
                    onOpenDpiLogs = {},
                    onAllowDomainTemporarily = { _, _ -> },
                    onAllowDomainPermanently = {},
                    onBlockDomainPermanently = {},
                    onReportFalsePositive = {},
                    onNotifyCopied = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sni_dpi_settings_list")
            .performScrollToNode(hasTestTag("dpi_bypass_card"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dpi_wave_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_split").assertIsDisplayed()

        mode = DpiBypassMode.OFF
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dpi_wave_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("dpi_wave_legend_split").assertDoesNotExist()
        composeRule.onNodeWithTag("dpi_wave_legend_original").assertDoesNotExist()
        val layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!
        assertTrue(layout.isEmpty)
    }

    @Test
    fun `arrival animation runs finitely only on new telemetry and honors reduced motion`() {
        val initialWave = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60)
            )
        )
        val nextWave = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60),
                sample(1_250L, DpiTelemetryTraffic.SPLIT, 160, 2, 70, 90)
            )
        )
        val thirdWave = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60),
                sample(1_250L, DpiTelemetryTraffic.SPLIT, 160, 2, 70, 90),
                sample(1_500L, DpiTelemetryTraffic.SPLIT, 180, 2, 80, 100)
            )
        )

        var wave by mutableStateOf(initialWave)
        var reducedMotion by mutableStateOf(false)
        var priority by mutableStateOf(VisualPerformancePriority.BALANCED)

        composeRule.setContent {
            NetGateTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides reducedMotion,
                    LocalEffectivePerformancePriority provides priority
                ) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        DpiBypassShieldCard(
                            dpiBypassMode = DpiBypassMode.AUTOPILOT,
                            dpiFragmentChunkSize = 4,
                            dpiIdleKeepAliveEnabled = true,
                            blockQuicForDpiBypass = true,
                            antiDnsPoisonEnabled = true,
                            dnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
                            dpiBypassedConnectionsCount = 3L,
                            dpiAutopilotLearnedCount = 1,
                            antiDnsPoisonBlockedCount = 0L,
                            quicStrippedCount = 0L,
                            isFirewallActive = true,
                            waveState = wave,
                            onSelectDpiMode = {},
                            onSelectChunkSize = {},
                            onToggleIdleKeepAlive = {},
                            onToggleBlockQuic = {},
                            onToggleAntiDnsPoison = {},
                            onSelectDnsTransportMode = {},
                            onFlushCache = {},
                            onRequestEnableFirewall = {}
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        fun currentPulse(): Float = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveArrivalPulseKey) ?: -1f

        fun isAnimateMotionEnabled(): Boolean? = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveAnimateMotionKey)

        // Static initial data does not animate
        assertTrue("Expected animateMotion=true in default resumed state", isAnimateMotionEnabled() == true)
        assertEquals(0f, currentPulse(), 0.001f)

        // New genuine telemetry triggers subtle finite pulse, then settles at 0
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                wave = nextWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertTrue(
            "Expected subtle arrival pulse while animating (animateMotion=${isAnimateMotionEnabled()}), got ${currentPulse()}",
            currentPulse() > 0f
        )
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(0f, currentPulse(), 0.001f)

        // Reduced motion suppresses animation even when new telemetry arrives
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                reducedMotion = true
                wave = thirdWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertEquals(false, isAnimateMotionEnabled())
        assertEquals(0f, currentPulse(), 0.001f)

        // Battery efficiency mode also suppresses animation
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                reducedMotion = false
                priority = VisualPerformancePriority.BATTERY_EFFICIENCY
                wave = initialWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertEquals(false, isAnimateMotionEnabled())
        assertEquals(0f, currentPulse(), 0.001f)
    }

    @Test
    fun `idle sample expiration does not pulse while concurrent expiration and new sample does`() {
        val fullSamples = listOf(
            sample(1_000L, DpiTelemetryTraffic.SPLIT, 400, 2, 150, 250),
            sample(1_250L, DpiTelemetryTraffic.SPLIT, 400, 2, 150, 250),
            sample(50_000L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60),
            sample(50_100L, DpiTelemetryTraffic.SPLIT, 120, 2, 50, 70)
        )
        val initialWave = DpiWaveModel.fromSnapshot(
            DpiTelemetrySnapshot(
                nowMs = 60_500L,
                samples = fullSamples,
                totalRecorded = 4L,
                evictedSamples = 0L,
                capacity = 1024
            )
        )
        // Old buckets (1_000L, 1_250L) expire past 60s retention window; no new sample arrives.
        val oldBucketsExpiredWave = DpiWaveModel.fromSnapshot(
            DpiTelemetrySnapshot(
                nowMs = 62_000L,
                samples = fullSamples,
                totalRecorded = 4L,
                evictedSamples = 0L,
                capacity = 1024
            )
        )
        // Earlier sample in latest bucket (50_000L) expires while 50_100L remains; still idle.
        val intraBucketExpiredWave = DpiWaveModel.fromSnapshot(
            DpiTelemetrySnapshot(
                nowMs = 110_050L,
                samples = fullSamples,
                totalRecorded = 4L,
                evictedSamples = 0L,
                capacity = 1024
            )
        )
        // Reset to a state with heavy older samples + latest at 50_500L, then expire old ones while adding 51_000L.
        val heavyBeforeExpiry = listOf(
            sample(2_000L, DpiTelemetryTraffic.SPLIT, 500, 2, 200, 300),
            sample(2_250L, DpiTelemetryTraffic.SPLIT, 500, 2, 200, 300),
            sample(50_500L, DpiTelemetryTraffic.SPLIT, 100, 2, 40, 60)
        )
        val preExpiryArrivalWave = DpiWaveModel.fromSnapshot(
            DpiTelemetrySnapshot(
                nowMs = 61_000L,
                samples = heavyBeforeExpiry,
                totalRecorded = 3L,
                evictedSamples = 0L,
                capacity = 1024
            )
        )
        val expiryPlusNewArrivalWave = DpiWaveModel.fromSnapshot(
            DpiTelemetrySnapshot(
                nowMs = 63_000L,
                samples = heavyBeforeExpiry + sample(51_000L, DpiTelemetryTraffic.SPLIT, 90, 2, 40, 50),
                totalRecorded = 4L,
                evictedSamples = 0L,
                capacity = 1024
            )
        )

        var wave by mutableStateOf(initialWave)
        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DpiBypassShieldCard(
                        dpiBypassMode = DpiBypassMode.AUTOPILOT,
                        dpiFragmentChunkSize = 4,
                        dpiIdleKeepAliveEnabled = true,
                        blockQuicForDpiBypass = true,
                        antiDnsPoisonEnabled = true,
                        dnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
                        dpiBypassedConnectionsCount = 4L,
                        dpiAutopilotLearnedCount = 1,
                        antiDnsPoisonBlockedCount = 0L,
                        quicStrippedCount = 0L,
                        isFirewallActive = true,
                        waveState = wave,
                        onSelectDpiMode = {},
                        onSelectChunkSize = {},
                        onToggleIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushCache = {},
                        onRequestEnableFirewall = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        fun currentPulse(): Float = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveArrivalPulseKey) ?: -1f

        assertEquals(0f, currentPulse(), 0.001f)

        // Idle bucket expiration: sampleCount and bytes drop, but latestTimestampMs is unchanged -> no pulse.
        assertTrue(oldBucketsExpiredWave.sampleCount < initialWave.sampleCount)
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                wave = oldBucketsExpiredWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertEquals(0f, currentPulse(), 0.001f)

        // Intra-bucket sample expiration: latest bucket loses an older sample while idle -> no pulse.
        assertTrue(intraBucketExpiredWave.sampleCount < oldBucketsExpiredWave.sampleCount)
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                wave = intraBucketExpiredWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertEquals(0f, currentPulse(), 0.001f)

        // Genuinely newer sample arrives (50_500L > 50_100L) -> pulse occurs and settles.
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                wave = preExpiryArrivalWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertTrue("Expected pulse on newer sample arrival", currentPulse() > 0f)
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(0f, currentPulse(), 0.001f)

        // Concurrent expiration + new arrival: total sampleCount & bytes decrease, yet latestTimestampMs advances -> pulse occurs.
        assertTrue(expiryPlusNewArrivalWave.sampleCount < preExpiryArrivalWave.sampleCount)
        assertTrue(expiryPlusNewArrivalWave.splitBytes < preExpiryArrivalWave.splitBytes)
        composeRule.runOnUiThread {
            androidx.compose.runtime.snapshots.Snapshot.withMutableSnapshot {
                wave = expiryPlusNewArrivalWave
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(80L)
        assertTrue(
            "Expected pulse when genuine new telemetry arrives alongside old sample expiration",
            currentPulse() > 0f
        )
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(0f, currentPulse(), 0.001f)
    }

    @Test
    fun `lifecycle below resumed stops telemetry polling and settles arrival animation`() {
        DpiTelemetry.onServiceStarted(DpiBypassMode.AUTOPILOT)
        ShadowSystemClock.advanceBy(Duration.ofMillis(1_000L))
        DpiTelemetry.record(
            protocol = DpiTelemetryProtocol.TLS,
            strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
            traffic = DpiTelemetryTraffic.SPLIT,
            bytes = 120,
            segmentCount = 2,
            minSegmentBytes = 40,
            maxSegmentBytes = 80
        )

        val lifecycleOwner = TestLifecycleOwner(Lifecycle.State.RESUMED)

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                NetGateTheme {
                    SniDpiContent(
                        state = WebsiteBlockerUiState(
                            dpiBypassMode = DpiBypassMode.AUTOPILOT,
                            dpiFragmentChunkSize = 4
                        ),
                        isFirewallActive = true,
                        onToggleHttpsProxy = {},
                        onSelectProxyPort = {},
                        onToggleProxyStripTracking = {},
                        onSelectSniPreset = {},
                        onSaveCustomSniProxy = { _, _ -> },
                        onSelectDpiMode = {},
                        onSelectDpiChunkSize = {},
                        onToggleDpiIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushDpiCache = {},
                        onCopiedProxyEndpoint = {},
                        onClearDnsLogs = {},
                        onRequestEnableFirewall = {},
                        onOpenDpiLogs = {},
                        onAllowDomainTemporarily = { _, _ -> },
                        onAllowDomainPermanently = {},
                        onBlockDomainPermanently = {},
                        onReportFalsePositive = {},
                        onNotifyCopied = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sni_dpi_settings_list")
            .performScrollToNode(hasTestTag("dpi_bypass_card"))
        composeRule.waitForIdle()

        fun nodeCount(): Int = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!
            .allSplitNodes
            .size

        fun currentPulse(): Float = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveArrivalPulseKey) ?: -1f

        fun animateMotionEnabled(): Boolean? = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveAnimateMotionKey)

        assertEquals(1, nodeCount())
        assertEquals(true, animateMotionEnabled())

        // Drop below RESUMED (STARTED): polling stops so telemetry recorded in background is not polled.
        composeRule.runOnUiThread { lifecycleOwner.setState(Lifecycle.State.STARTED) }
        composeRule.waitForIdle()

        ShadowSystemClock.advanceBy(Duration.ofMillis(500L))
        DpiTelemetry.record(
            protocol = DpiTelemetryProtocol.TLS,
            strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
            traffic = DpiTelemetryTraffic.SPLIT,
            bytes = 220,
            segmentCount = 2,
            minSegmentBytes = 100,
            maxSegmentBytes = 120
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1_500L)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(1, nodeCount())
        assertEquals(false, animateMotionEnabled())
        assertEquals(0f, currentPulse(), 0.001f)

        // Returning to RESUMED restarts polling, picks up new sample, triggers pulse, then pausing settles pulse to 0.
        composeRule.runOnUiThread { lifecycleOwner.setState(Lifecycle.State.RESUMED) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(2, nodeCount())
        assertEquals(true, animateMotionEnabled())
        composeRule.mainClock.advanceTimeBy(80L)
        assertTrue("Expected pulse upon resumed telemetry update", currentPulse() > 0f)

        composeRule.runOnUiThread { lifecycleOwner.setState(Lifecycle.State.STARTED) }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals(false, animateMotionEnabled())
        assertEquals(0f, currentPulse(), 0.001f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `zero-byte intervals do not create baseline segments and canvas renders real series colors`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 140, 2, 60, 80),
                sample(1_250L, DpiTelemetryTraffic.SPLIT, 180, 2, 80, 100),
                sample(1_500L, DpiTelemetryTraffic.ORIGINAL, 200, 1, 200, 200),
                sample(1_750L, DpiTelemetryTraffic.ORIGINAL, 240, 1, 240, 240),
                sample(2_000L, DpiTelemetryTraffic.SPLIT, 160, 2, 70, 90)
            )
        )

        renderShieldCard(waveState = waveState)

        val layout = composeRule.onNodeWithTag("dpi_wave_chart")
            .fetchSemanticsNode()
            .config
            .getOrNull(DpiWaveChartLayoutKey)!!

        // SPLIT was active at [1000, 1250] and [2000], separated by ORIGINAL-only [1500, 1750].
        assertEquals(2, layout.splitSegments.size)
        assertEquals(listOf(1_000L, 1_250L), layout.splitSegments[0].nodes.map { it.startMs })
        assertEquals(listOf(2_000L), layout.splitSegments[1].nodes.map { it.startMs })
        // ORIGINAL was active only at [1500, 1750] without leading/trailing 0B baseline nodes.
        assertEquals(1, layout.originalSegments.size)
        assertEquals(listOf(1_500L, 1_750L), layout.originalSegments[0].nodes.map { it.startMs })
        assertTrue(layout.allSplitNodes.all { it.bytes > 0L && it.yPx < layout.baselineYPx })
        assertTrue(layout.allOriginalNodes.all { it.bytes > 0L && it.yPx < layout.baselineYPx })

        // Verify actual Canvas drawing produces teal for SPLIT, blue for ORIGINAL, and clean baseline in inactive spans.
        val chartData = DpiWaveChartMapper.map(waveState)
        val width = 320
        val height = 96
        val pad = 8f
        val drawLayout = buildDpiWaveChartLayout(
            chartData = chartData,
            widthPx = width.toFloat(),
            heightPx = height.toFloat(),
            padXPx = pad,
            padTopPx = pad,
            padBottomPx = pad
        )
        val imageBitmap = ImageBitmap(width = width, height = height)
        val canvas = ComposeCanvas(imageBitmap)
        val gridColor = Color(0xFF475569).copy(alpha = 0.25f)

        CanvasDrawScope().draw(
            density = Density(2f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(width.toFloat(), height.toFloat())
        ) {
            drawDpiWaveChartCanvas(
                chartData = chartData,
                cachedLayout = drawLayout,
                padXPx = pad,
                padTopPx = pad,
                padBottomPx = pad,
                isEnabled = true,
                isDark = true,
                accentColor = AuroraTealAccent,
                gridColor = gridColor,
                splitColor = AuroraTealAccent,
                originalColor = GoogleDnsBlue,
                pulse = 0f
            )
        }

        val pixels = imageBitmap.toPixelMap()
        val splitNode = drawLayout.splitSegments[0].nodes[0]
        val splitPixel = pixels[splitNode.xPx.toInt().coerceIn(0, width - 1), splitNode.yPx.toInt().coerceIn(0, height - 1)]
        assertTrue(
            "Expected SPLIT series point to render in teal ($AuroraTealAccent), got $splitPixel",
            splitPixel.alpha > 0.7f && splitPixel.green > splitPixel.red + 0.35f && splitPixel.blue > 0.55f
        )

        val origNode = drawLayout.originalSegments[0].nodes[1]
        val origPixel = pixels[origNode.xPx.toInt().coerceIn(0, width - 1), origNode.yPx.toInt().coerceIn(0, height - 1)]
        assertTrue(
            "Expected ORIGINAL series point to render in blue ($GoogleDnsBlue), got $origPixel",
            origPixel.alpha > 0.7f && origPixel.blue > origPixel.green + 0.2f && origPixel.blue > origPixel.red + 0.4f
        )

        // Baseline pixel under ORIGINAL-only span (1500..1750) must NOT carry teal stroke from SPLIT.
        val inactiveSplitMidX = ((drawLayout.originalSegments[0].nodes[0].xPx + drawLayout.originalSegments[0].nodes[1].xPx) / 2f)
            .toInt()
            .coerceIn(0, width - 1)
        val baselineY = drawLayout.baselineYPx.toInt().coerceIn(0, height - 1)
        val baselinePixel = pixels[inactiveSplitMidX, baselineY]
        assertFalse(
            "Expected no misleading teal baseline stroke during ORIGINAL-only interval, got $baselinePixel",
            baselinePixel.green > baselinePixel.red + 0.2f && baselinePixel.alpha > 0.4f
        )
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `canvas drawing breaks across telemetry gaps without colored fill or stroke`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 200, 2, 100, 100),
                sample(1_250L, DpiTelemetryTraffic.SPLIT, 200, 2, 100, 100),
                // 750ms blank gap
                sample(2_250L, DpiTelemetryTraffic.ORIGINAL, 200, 1, 200, 200),
                sample(2_500L, DpiTelemetryTraffic.ORIGINAL, 200, 1, 200, 200)
            )
        )
        val chartData = DpiWaveChartMapper.map(waveState)
        val width = 320
        val height = 96
        val pad = 8f
        val drawLayout = buildDpiWaveChartLayout(
            chartData = chartData,
            widthPx = width.toFloat(),
            heightPx = height.toFloat(),
            padXPx = pad,
            padTopPx = pad,
            padBottomPx = pad
        )
        val imageBitmap = ImageBitmap(width = width, height = height)
        CanvasDrawScope().draw(
            density = Density(2f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(imageBitmap),
            size = Size(width.toFloat(), height.toFloat())
        ) {
            drawDpiWaveChartCanvas(
                chartData = chartData,
                cachedLayout = drawLayout,
                padXPx = pad,
                padTopPx = pad,
                padBottomPx = pad,
                isEnabled = true,
                isDark = true,
                accentColor = AuroraTealAccent,
                gridColor = Color(0xFF475569).copy(alpha = 0.25f),
                splitColor = AuroraTealAccent,
                originalColor = GoogleDnsBlue,
                pulse = 0f
            )
        }

        val pixels = imageBitmap.toPixelMap()
        val gapStartX = drawLayout.splitSegments.single().nodes.last().xPx
        val gapEndX = drawLayout.originalSegments.single().nodes.first().xPx
        val gapMidX = ((gapStartX + gapEndX) / 2f).toInt().coerceIn(0, width - 1)
        val seriesY = drawLayout.splitSegments.single().nodes.last().yPx.toInt().coerceIn(0, height - 1)
        val gapPixel = pixels[gapMidX, seriesY]
        assertTrue(
            "Expected telemetry gap to leave blank pixels between disjoint segments, got $gapPixel",
            gapPixel.alpha == 0f
        )

        // Single-point vertical stem + dot check.
        val singleWave = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(1_000L, DpiTelemetryTraffic.SPLIT, 200, 2, 100, 100)
            )
        )
        val singleData = DpiWaveChartMapper.map(singleWave)
        val singleLayout = buildDpiWaveChartLayout(
            chartData = singleData,
            widthPx = width.toFloat(),
            heightPx = height.toFloat(),
            padXPx = pad,
            padTopPx = pad,
            padBottomPx = pad
        )
        val singleBitmap = ImageBitmap(width = width, height = height)
        CanvasDrawScope().draw(
            density = Density(2f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = ComposeCanvas(singleBitmap),
            size = Size(width.toFloat(), height.toFloat())
        ) {
            drawDpiWaveChartCanvas(
                chartData = singleData,
                cachedLayout = singleLayout,
                padXPx = pad,
                padTopPx = pad,
                padBottomPx = pad,
                isEnabled = true,
                isDark = true,
                accentColor = AuroraTealAccent,
                gridColor = Color(0xFF475569).copy(alpha = 0.25f),
                splitColor = AuroraTealAccent,
                originalColor = GoogleDnsBlue,
                pulse = 0f
            )
        }
        val singlePixels = singleBitmap.toPixelMap()
        val singleNode = singleLayout.allSplitNodes.single()
        val stemMidY = ((singleNode.yPx + singleLayout.baselineYPx) / 2f).toInt().coerceIn(0, height - 1)
        val stemPixel = singlePixels[singleNode.xPx.toInt().coerceIn(0, width - 1), stemMidY]
        assertTrue(
            "Expected single-point vertical stem to render teal pixel, got $stemPixel",
            stemPixel.alpha > 0.35f && stemPixel.green > stemPixel.red + 0.2f
        )
    }

    private class TestLifecycleOwner(initialState: Lifecycle.State) : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply {
            currentState = initialState
        }

        override val lifecycle: Lifecycle
            get() = registry

        fun setState(state: Lifecycle.State) {
            registry.currentState = state
        }
    }

    private fun renderShieldCard(waveState: DpiWaveState) {
        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DpiBypassShieldCard(
                        dpiBypassMode = DpiBypassMode.AUTOPILOT,
                        dpiFragmentChunkSize = 4,
                        dpiIdleKeepAliveEnabled = true,
                        blockQuicForDpiBypass = true,
                        antiDnsPoisonEnabled = true,
                        dnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
                        dpiBypassedConnectionsCount = 5L,
                        dpiAutopilotLearnedCount = 2,
                        antiDnsPoisonBlockedCount = 0L,
                        quicStrippedCount = 0L,
                        isFirewallActive = true,
                        waveState = waveState,
                        onSelectDpiMode = {},
                        onSelectChunkSize = {},
                        onToggleIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushCache = {},
                        onRequestEnableFirewall = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("dpi_wave_chart").performScrollTo()
        composeRule.waitForIdle()
    }

    private fun sample(
        timestampMs: Long,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) = DpiTelemetrySample(
        timestampMs = timestampMs,
        protocol = DpiTelemetryProtocol.TLS,
        strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
        traffic = traffic,
        bytes = bytes,
        segmentCount = segmentCount,
        minSegmentBytes = minSegmentBytes,
        maxSegmentBytes = maxSegmentBytes
    )

    private fun snapshot(nowMs: Long, vararg samples: DpiTelemetrySample) =
        DpiTelemetrySnapshot(
            nowMs = nowMs,
            samples = samples.toList(),
            totalRecorded = samples.size.toLong(),
            evictedSamples = 0L,
            capacity = 1024
        )
}
