package com.aistudio.netgate.ui.theme

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MotionActiveLifecycleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun motionGateStopsOnStopAndResumesOnResume() {
        val owner = TestOwner()
        owner.registry.currentState = Lifecycle.State.RESUMED
        lateinit var motion: State<Boolean>

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                motion = rememberMotionActive(true)
            }
        }
        composeRule.waitForIdle()
        assertTrue(motion.value)

        composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
        composeRule.waitForIdle()
        assertFalse("motion must pause when the screen is not active", motion.value)

        composeRule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        composeRule.waitForIdle()
        assertTrue("motion must resume with the screen", motion.value)
    }

    @Test
    fun disabledMotionStaysOffWhileResumed() {
        val owner = TestOwner()
        owner.registry.currentState = Lifecycle.State.RESUMED
        lateinit var motion: State<Boolean>

        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                motion = rememberMotionActive(false)
            }
        }
        composeRule.waitForIdle()
        assertFalse(motion.value)
    }
}
