package com.aistudio.netgate

import androidx.compose.foundation.layout.Row
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.network.BufferbloatGrader
import com.aistudio.netgate.data.network.DownSitesCatalog
import com.aistudio.netgate.data.network.DownSitesProber
import com.aistudio.netgate.data.network.GameLatencyCatalog
import com.aistudio.netgate.data.network.ServiceStatusKind
import com.aistudio.netgate.data.network.ServiceStatusResult
import com.aistudio.netgate.data.network.SpeedTestHistoryEntry
import com.aistudio.netgate.data.network.SpeedTestHistoryStore
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.data.network.VideoPlaybackEvaluator
import com.aistudio.netgate.data.network.VideoPlaybackVerdict
import com.aistudio.netgate.data.network.VideoResolutionTier
import com.aistudio.netgate.ui.components.GameLogoBadge
import com.aistudio.netgate.ui.components.ServiceLogoBadge
import com.aistudio.netgate.ui.components.SpeedTestContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VideoPlaybackTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `4K fiber connection marks all tiers smooth`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 65.0,
            sustainedFloorMbps = 55.0,
            pingMs = 12,
            jitterMs = 4,
            videoStartupMs = 45
        )

        assertEquals(VideoResolutionTier.ULTRA_HD_4K, report.maxSmoothTier)
        assertEquals(5, report.tiers.size)
        assertTrue(report.tiers.all { it.verdict == VideoPlaybackVerdict.SMOOTH })
        assertEquals(45, report.videoStartupMs)
        assertTrue(report.stabilityPercent >= 85)
    }

    @Test
    fun `mid tier connection marks 1080p smooth and 2K borderline`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 15.0,
            sustainedFloorMbps = 11.5,
            pingMs = 24,
            jitterMs = 8,
            videoStartupMs = 95
        )

        assertEquals(VideoResolutionTier.FHD_1080P, report.maxSmoothTier)
        val byTier = report.tiers.associateBy { it.tier }
        assertEquals(VideoPlaybackVerdict.BUFFERING, byTier[VideoResolutionTier.ULTRA_HD_4K]?.verdict)
        assertEquals(VideoPlaybackVerdict.BORDERLINE, byTier[VideoResolutionTier.QHD_2K]?.verdict)
        assertEquals(VideoPlaybackVerdict.SMOOTH, byTier[VideoResolutionTier.FHD_1080P]?.verdict)
        assertEquals(VideoPlaybackVerdict.SMOOTH, byTier[VideoResolutionTier.HD_720P]?.verdict)
        assertEquals(VideoPlaybackVerdict.SMOOTH, byTier[VideoResolutionTier.SD_420P]?.verdict)
    }

    @Test
    fun `slow connection marks 420p smooth and 720p borderline`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 3.5,
            sustainedFloorMbps = 2.4,
            pingMs = 40,
            jitterMs = 15,
            videoStartupMs = 160
        )

        assertEquals(VideoResolutionTier.SD_420P, report.maxSmoothTier)
        val byTier = report.tiers.associateBy { it.tier }
        assertEquals(VideoPlaybackVerdict.BORDERLINE, byTier[VideoResolutionTier.HD_720P]?.verdict)
        assertEquals(VideoPlaybackVerdict.SMOOTH, byTier[VideoResolutionTier.SD_420P]?.verdict)
        assertEquals(VideoPlaybackVerdict.BUFFERING, byTier[VideoResolutionTier.FHD_1080P]?.verdict)
    }

    @Test
    fun `ultra slow connection returns null max smooth tier`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 0.7,
            sustainedFloorMbps = 0.5,
            pingMs = 110,
            jitterMs = 35,
            videoStartupMs = 320
        )

        assertNull(report.maxSmoothTier)
        assertTrue(report.tiers.all { it.verdict == VideoPlaybackVerdict.BUFFERING })
    }

    @Test
    fun `high jitter downgrades 4K and 2K to borderline despite fast download`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 50.0,
            sustainedFloorMbps = 45.0,
            pingMs = 30,
            jitterMs = 70,
            videoStartupMs = 120
        )

        assertEquals(VideoResolutionTier.FHD_1080P, report.maxSmoothTier)
        val byTier = report.tiers.associateBy { it.tier }
        assertEquals(VideoPlaybackVerdict.BORDERLINE, byTier[VideoResolutionTier.ULTRA_HD_4K]?.verdict)
        assertTrue(byTier[VideoResolutionTier.ULTRA_HD_4K]?.note?.contains("high jitter") == true)
        assertEquals(VideoPlaybackVerdict.BORDERLINE, byTier[VideoResolutionTier.QHD_2K]?.verdict)
        assertEquals(VideoPlaybackVerdict.SMOOTH, byTier[VideoResolutionTier.FHD_1080P]?.verdict)
    }

    @Test
    fun `speed test content displays all five video resolution tiers and badge`() {
        val report = VideoPlaybackEvaluator.evaluate(
            downloadMbps = 15.0,
            sustainedFloorMbps = 11.5,
            pingMs = 24,
            jitterMs = 8,
            videoStartupMs = 95
        )
        val state = SpeedTestState(
            phase = SpeedTestPhase.COMPLETED,
            progress = 1f,
            liveSpeedMbps = 15.0,
            pingMs = 24,
            loadedPingMs = 31,
            jitterMs = 8,
            packetLossPercent = 0.0,
            bufferbloatGrade = "A",
            downloadMbps = 15.0,
            uploadMbps = 9.2,
            downloadSamples = listOf(8.0, 12.0, 15.0, 14.5),
            uploadSamples = listOf(4.0, 7.5, 9.2),
            videoPlaybackReport = report,
            testedNetworkLabel = "Wi-Fi"
        )

        composeRule.setContent {
            NetGateTheme {
                SpeedTestContent(
                    state = state,
                    activeNetworkLabel = "Wi-Fi",
                    onStartTest = {},
                    onStopTest = {},
                    onRunVideoTest = {}
                )
            }
        }

        composeRule.onNodeWithTag("speed_test_country_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_readiness_pill").assertTextContains("Grade A", substring = true)
        composeRule.onNodeWithTag("speed_test_action_button").assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_metrics_bar").assertIsDisplayed()
        composeRule.onNodeWithText("DL").assertIsDisplayed()
        composeRule.onNodeWithText("UL").assertIsDisplayed()
        composeRule.onNodeWithText("PING").assertIsDisplayed()
        composeRule.onNodeWithText("LOADED").assertIsDisplayed()
        composeRule.onNodeWithText("LOSS").assertIsDisplayed()

        // Game Pings tab is active and expanded by default
        composeRule.onNodeWithTag("speed_test_tab_game_pings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_tab_down_sites").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_tab_history").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("GAME LATENCY").assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_valorant").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_league").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_cod").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_fortnite").performScrollTo().assertIsDisplayed()
        // Collapse & re-expand check
        composeRule.onNodeWithTag("game_latency_header").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_valorant").assertDoesNotExist()
        composeRule.onNodeWithTag("game_latency_header").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_valorant").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("video_playback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Video Playback Test").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("video_max_resolution_badge").assertTextContains("Up to 1080p")

        VideoResolutionTier.entries.forEach { tier ->
            composeRule.onNodeWithTag("video_tier_${tier.shortLabel.lowercase()}")
                .performScrollTo()
                .assertIsDisplayed()
            composeRule.onNodeWithText(tier.shortLabel).assertIsDisplayed()
        }

        composeRule.onNodeWithTag("video_details_toggle").performScrollTo().performClick()
        composeRule.onNodeWithText("Show Details").assertIsDisplayed()
        composeRule.onNodeWithTag("video_details_toggle").performClick()
        composeRule.onNodeWithText("Hide Details").assertIsDisplayed()

        composeRule.onNodeWithTag("video_test_action_button")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `all 25 catalog games render bespoke badges with specific accessibility labels`() {
        composeRule.setContent {
            NetGateTheme {
                Row {
                    GameLatencyCatalog.ALL_GAMES.forEach { spec ->
                        GameLogoBadge(gameId = spec.id)
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Game logo").assertCountEquals(0)

        val expectedDescriptions = mapOf(
            "valorant" to "Valorant logo",
            "league" to "League of Legends logo",
            "cod" to "Call of Duty logo",
            "codm" to "Call of Duty Mobile logo",
            "fortnite" to "Fortnite logo",
            "fortnite_c" to "Fortnite logo",
            "cs2" to "Counter-Strike 2 logo",
            "dota2" to "Dota 2 logo",
            "apex" to "Apex Legends logo",
            "overwatch" to "Overwatch 2 logo",
            "rocket" to "Rocket League logo",
            "minecraft" to "Minecraft logo",
            "pubgm" to "PUBG Mobile logo",
            "freefire" to "Free Fire logo",
            "mlbb" to "Mobile Legends logo",
            "genshin" to "Genshin Impact logo",
            "clash" to "Clash Royale logo",
            "brawl" to "Brawl Stars logo",
            "wildrift" to "Wild Rift logo",
            "fc" to "EA Sports FC logo",
            "gta" to "GTA Online logo",
            "warzone_c" to "Warzone logo",
            "r6" to "Rainbow Six Siege logo",
            "nba2k" to "NBA 2K logo",
            "destiny" to "Destiny 2 logo"
        )

        assertEquals(GameLatencyCatalog.ALL_GAMES.size, expectedDescriptions.size)
        expectedDescriptions.values.groupingBy { it }.eachCount().forEach { (label, expectedCount) ->
            val nodes = composeRule.onAllNodesWithContentDescription(label)
            nodes.assertCountEquals(expectedCount)
            val desc = nodes[0].fetchSemanticsNode().config[SemanticsProperties.ContentDescription].first()
            assertEquals(label, desc)
        }
    }

    @Test
    fun `game latency section filters across PC Mobile and Console with matching icons`() {
        val state = SpeedTestState(
            phase = SpeedTestPhase.IDLE,
            testedNetworkLabel = "Wi-Fi"
        )

        composeRule.setContent {
            NetGateTheme {
                SpeedTestContent(
                    state = state,
                    activeNetworkLabel = "Wi-Fi",
                    onStartTest = {},
                    onStopTest = {},
                    onRunVideoTest = {}
                )
            }
        }

        // Default "All" shows games expanded immediately inside Game Pings tab
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_valorant").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_pubgm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_destiny").performScrollTo().assertIsDisplayed()

        // Filter to Mobile
        composeRule.onNodeWithTag("game_platform_mobile").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_pubgm").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_mlbb").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_valorant").assertDoesNotExist()

        // Filter to Console
        composeRule.onNodeWithTag("game_platform_console").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_fc").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_r6").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_nba2k").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_pubgm").assertDoesNotExist()

        // Filter to PC
        composeRule.onNodeWithTag("game_platform_pc").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_cs2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_minecraft").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_fc").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Minecraft logo").assertExists()
    }

    @Test
    fun `bufferbloat grader and history summary compute accurate ratings`() {
        assertEquals("A+", BufferbloatGrader.grade(idlePingMs = 14, loadedPingMs = 18))
        assertEquals("A", BufferbloatGrader.grade(idlePingMs = 14, loadedPingMs = 26))
        assertEquals("B", BufferbloatGrader.grade(idlePingMs = 14, loadedPingMs = 42))
        assertEquals("F", BufferbloatGrader.grade(idlePingMs = 14, loadedPingMs = 150))

        val label = BufferbloatGrader.readinessLabel(
            downloadMbps = 120.0,
            idlePingMs = 16,
            loadedPingMs = 22,
            maxSmoothVideo = VideoResolutionTier.ULTRA_HD_4K
        )
        assertEquals("Grade A • 4K & Gaming", label)

        val entries = listOf(
            SpeedTestHistoryEntry("r2", 2000L, "Wi-Fi", "United States", 120.0, 40.0, 15, 21, 3, 0.0, "A"),
            SpeedTestHistoryEntry("r1", 1000L, "Wi-Fi", "United States", 100.0, 20.0, 20, 35, 5, 0.0, "B")
        )
        val summary = SpeedTestHistoryStore.summarize(entries)
        assertEquals(110.0, summary.avgDownloadMbps, 0.01)
        assertEquals(30.0, summary.avgUploadMbps, 0.01)
        assertEquals(15, summary.bestPingMs)
        assertEquals(20, summary.deltaPercentVsPrevious)
    }

    @Test
    fun `down sites catalog has 12 unique services and bespoke accessible logos`() {
        val ids = DownSitesCatalog.ALL_SERVICES.map { it.id }
        assertEquals(12, ids.size)
        assertEquals(12, ids.toSet().size)

        composeRule.setContent {
            NetGateTheme {
                Row {
                    DownSitesCatalog.ALL_SERVICES.forEach { spec ->
                        ServiceLogoBadge(serviceId = spec.id)
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription("Service logo").assertCountEquals(0)
        composeRule.onNodeWithContentDescription("YouTube logo").assertExists()
        composeRule.onNodeWithContentDescription("Cloudflare logo").assertExists()
        composeRule.onNodeWithContentDescription("WhatsApp logo").assertExists()
        composeRule.onNodeWithContentDescription("GitHub logo").assertExists()
        composeRule.onNodeWithContentDescription("X logo").assertExists()
    }

    @Test
    fun `speed test switches cleanly between Down Sites and History tabs`() {
        val sampleServices = listOf(
            ServiceStatusResult(DownSitesCatalog.ALL_SERVICES[0], ServiceStatusKind.UP, 24, "Video • Operational"),
            ServiceStatusResult(DownSitesCatalog.ALL_SERVICES[1], ServiceStatusKind.BLOCKED, null, "Blocked by DNS / Firewall"),
            ServiceStatusResult(DownSitesCatalog.ALL_SERVICES[5], ServiceStatusKind.DOWN, null, "Unreachable • Timeout")
        )
        DownSitesProber.setResultsForTest(sampleServices)

        SpeedTestHistoryStore.replaceAllForTest(
            listOf(
                SpeedTestHistoryEntry("h2", 1_700_000_000_000L, "Wi-Fi", "Germany", 240.0, 88.0, 12, 18, 2, 0.0, "A+"),
                SpeedTestHistoryEntry("h1", 1_699_990_000_000L, "Mobile Data", "Germany", 120.0, 34.0, 28, 49, 6, 0.5, "B")
            )
        )

        composeRule.setContent {
            NetGateTheme {
                SpeedTestContent(
                    state = SpeedTestState(phase = SpeedTestPhase.IDLE, testedNetworkLabel = "Wi-Fi"),
                    activeNetworkLabel = "Wi-Fi",
                    onStartTest = {},
                    onStopTest = {},
                    onRunVideoTest = {}
                )
            }
        }

        // Video Playback sits above the tab bar, independent of Game Pings
        val videoTop = composeRule.onNodeWithTag("video_playback_card").fetchSemanticsNode().positionInRoot.y
        val tabBarTop = composeRule.onNodeWithTag("speed_test_tab_bar").fetchSemanticsNode().positionInRoot.y
        assertTrue("Video playback card ($videoTop) should sit above the 3-tab bar ($tabBarTop)", videoTop < tabBarTop)

        // Switch to Down Sites tab
        composeRule.onNodeWithTag("speed_test_tab_down_sites").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_playback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("down_sites_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("down_sites_summary_pill").assertTextContains("1 Up • 0 Slow • 1 Down • 1 Blocked")
        composeRule.onNodeWithTag("down_site_card_youtube").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("down_site_card_cloudflare").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("down_site_card_playstation").performScrollTo().assertIsDisplayed()

        // Switch to History tab
        composeRule.onNodeWithTag("speed_test_tab_history").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_playback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_history_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("history_delta_pill").assertTextContains("+100% vs last run")
        composeRule.onNodeWithTag("history_run_row_h2").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("history_filter_wifi").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_run_row_h2").assertIsDisplayed()
        composeRule.onNodeWithTag("history_run_row_h1").assertDoesNotExist()
    }
}
