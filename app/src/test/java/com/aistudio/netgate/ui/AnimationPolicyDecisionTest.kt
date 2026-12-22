package com.aistudio.netgate.ui

import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.animationPolicyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationPolicyDecisionTest {

    @Test
    fun `reduced motion disables animation`() {
        val policy = animationPolicyFor(
            priority = VisualPerformancePriority.BALANCED,
            reducedMotion = true,
            motionActive = true
        )
        assertFalse(policy.canAnimate)
        assertEquals(0, com.aistudio.netgate.ui.theme.MotionTokens.screenDurationMillis(isReducedMotion = true))
    }

    @Test
    fun `motion inactive disables animation`() {
        val policy = animationPolicyFor(
            priority = VisualPerformancePriority.BALANCED,
            reducedMotion = false,
            motionActive = false
        )
        assertFalse(policy.canAnimate)
    }

    @Test
    fun `normal conditions allow animation`() {
        val policy = animationPolicyFor(
            priority = VisualPerformancePriority.BALANCED,
            reducedMotion = false,
            motionActive = true
        )
        assertTrue(policy.canAnimate)
    }
}
