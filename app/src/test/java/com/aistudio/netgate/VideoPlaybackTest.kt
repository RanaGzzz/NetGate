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
import com.aistudio.netgate.data.network.GameLatencyCatalog
import com.aistudio.netgate.data.network.SpeedTestPhase
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.data.network.VideoPlaybackEvaluator
import com.aistudio.netgate.data.network.VideoPlaybackVerdict
import com.aistudio.netgate.data.network.VideoResolutionTier
import com.aistudio.netgate.ui.components.GameLogoBadge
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
            jitterMs = 8,
            downloadMbps = 15.0,
            uploadMbps = 9.2,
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
        composeRule.onNodeWithTag("speed_test_action_button").assertIsDisplayed()
        composeRule.onNodeWithTag("speed_test_metrics_bar").assertIsDisplayed()
        composeRule.onNodeWithText("DL").assertIsDisplayed()
        composeRule.onNodeWithText("UL").assertIsDisplayed()
        composeRule.onNodeWithText("PING").assertIsDisplayed()
        composeRule.onNodeWithText("JITTER").assertIsDisplayed()
        composeRule.onNodeWithText("LOSS").assertIsDisplayed()

        composeRule.onNodeWithTag("game_latency_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("GAME LATENCY").assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_valorant").assertDoesNotExist()
        composeRule.onNodeWithTag("game_latency_header").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_valorant").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_league").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_cod").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_card_fortnite").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("game_latency_header").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("game_latency_card_valorant").assertDoesNotExist()

        composeRule.onNodeWithTag("video_playback_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Video Playback Test").assertIsDisplayed()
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

        composeRule.onNodeWithTag("game_latency_header").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Default "All" shows games across PC, Mobile, and Console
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
}
