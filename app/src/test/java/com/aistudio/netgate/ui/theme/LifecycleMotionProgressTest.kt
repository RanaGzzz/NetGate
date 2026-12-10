package com.aistudio.netgate.ui.theme

import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Contract tests for the phase [State] returned by [rememberLifecycleMotionProgress].
 *
 * These tests use the Compose test clock. They prove value progression, freezing and resume
 * continuity. They do not prove that frame callbacks stop in a real process, nor do they measure
 * GPU or battery cost.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LifecycleMotionProgressTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun progressAdvanceMatchesConfiguredDuration() {
        composeRule.mainClock.autoAdvance = false
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = true,
                durationMillis = 10_000,
                initialPhase = 0f
            )
        }
        composeRule.mainClock.advanceTimeByFrame()

        val start = progress.value
        composeRule.mainClock.advanceTimeBy(1_000L)
        val afterOneSecond = progress.value
        val delta = (afterOneSecond - start + 1f) % 1f
        assertEquals("1 s of 10 s must advance by 0.1", 0.1f, delta, 0.03f)
    }

    @Test
    fun initialPhaseIsRespected() {
        composeRule.mainClock.autoAdvance = false
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = true,
                durationMillis = 10_000,
                initialPhase = 0.42f
            )
        }
        assertEquals(0.42f, progress.value, 0.01f)
    }

    @Test
    fun progressFreezesWhileInactive() {
        composeRule.mainClock.autoAdvance = false
        var active by mutableStateOf(true)
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = active,
                durationMillis = 10_000,
                initialPhase = 0f
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(900L)

        composeRule.runOnUiThread { active = false }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        val frozen = progress.value

        composeRule.mainClock.advanceTimeBy(5_000L)
        assertEquals("inactive time must not change the returned phase", frozen, progress.value, 0.0001f)
    }

    @Test
    fun resumeContinuesFromFrozenPhase() {
        composeRule.mainClock.autoAdvance = false
        var active by mutableStateOf(true)
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = active,
                durationMillis = 10_000,
                initialPhase = 0f
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(1_200L)

        composeRule.runOnUiThread { active = false }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()
        val frozen = progress.value

        composeRule.mainClock.advanceTimeBy(4_000L)
        composeRule.runOnUiThread { active = true }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()

        val resumed = progress.value
        assertEquals("resume must start from the frozen phase", frozen, resumed, 0.02f)
        val inactiveShare = 4_000f / 10_000f
        val wrongResume = (frozen + inactiveShare) % 1f
        assertTrue("inactive time must be excluded", kotlin.math.abs(resumed - wrongResume) > 0.05f)
    }

    @Test
    fun rapidTogglesKeepPhaseValidAndDoNotReset() {
        composeRule.mainClock.autoAdvance = false
        var active by mutableStateOf(true)
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = active,
                durationMillis = 10_000,
                initialPhase = 0.3f
            )
        }
        composeRule.mainClock.advanceTimeByFrame()

        repeat(30) { index ->
            composeRule.runOnUiThread { active = index % 2 == 0 }
            composeRule.mainClock.advanceTimeBy(40L)
        }
        composeRule.runOnUiThread { active = true }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()

        val phase = progress.value
        assertTrue("phase must stay normalized", phase in 0f..1f)
        assertTrue("phase must be finite", phase.isFinite())
        assertTrue("rapid toggles must not reset to the initial phase", kotlin.math.abs(phase - 0.3f) > 0.001f)
    }

    @Test
    fun disposalStopsProgressionWithoutError() {
        composeRule.mainClock.autoAdvance = false
        var show by mutableStateOf(true)
        lateinit var progress: State<Float>
        composeRule.setContent {
            if (show) {
                progress = rememberLifecycleMotionProgress(
                    active = true,
                    durationMillis = 10_000,
                    initialPhase = 0.1f
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(600L)
        val beforeDispose = progress.value

        composeRule.runOnUiThread { show = false }
        // Let the disposal frame settle before measuring the frozen value.
        composeRule.mainClock.advanceTimeByFrame()
        val afterDispose = progress.value
        composeRule.mainClock.advanceTimeBy(1_500L)
        assertEquals("a disposed composable must not keep advancing", afterDispose, progress.value, 0.0001f)
        assertTrue("disposal must not reset the last phase", kotlin.math.abs(afterDispose - beforeDispose) < 0.01f)
    }

    @Test
    fun durationChangeDoesNotJumpOrReset() {
        composeRule.mainClock.autoAdvance = false
        var duration by mutableStateOf(2_000)
        lateinit var progress: State<Float>
        composeRule.setContent {
            progress = rememberLifecycleMotionProgress(
                active = true,
                durationMillis = duration,
                initialPhase = 0f
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(500L)
        val beforeChange = progress.value

        composeRule.runOnUiThread { duration = 4_000 }
        composeRule.mainClock.advanceTimeByFrame()
        val afterChange = progress.value
        assertTrue("phase must stay normalized after a duration change", afterChange in 0f..1f)
        assertTrue(
            "a live duration change must not cause a phase jump or reset",
            kotlin.math.abs(afterChange - beforeChange) < 0.02f
        )
    }
}
