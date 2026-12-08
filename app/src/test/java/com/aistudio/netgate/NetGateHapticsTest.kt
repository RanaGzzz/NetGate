package com.aistudio.netgate

import com.aistudio.netgate.data.model.HapticFeedbackStrength
import com.aistudio.netgate.ui.haptics.NetGateHapticConfig
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.haptics.NetGateHapticsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetGateHapticsTest {

    @Test
    fun `amplitude selection increases with haptic strength`() {
        val subtle = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.CARD_TOUCH,
            HapticFeedbackStrength.SUBTLE
        )
        val crisp = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.CARD_TOUCH,
            HapticFeedbackStrength.CRISP
        )
        val dynamic = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.CARD_TOUCH,
            HapticFeedbackStrength.DYNAMIC
        )

        assertTrue(crisp.amplitudes.max() > subtle.amplitudes.max())
        assertTrue(dynamic.amplitudes.max() > crisp.amplitudes.max())
        assertTrue(dynamic.amplitudes.max() <= 255)
    }

    @Test
    fun `important actions produce stronger feedback than ordinary taps`() {
        val cardTouch = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.CARD_TOUCH,
            HapticFeedbackStrength.CRISP
        )
        val firewallPower = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.FIREWALL_POWER,
            HapticFeedbackStrength.CRISP
        )

        assertTrue(firewallPower.amplitudes.max() > cardTouch.amplitudes.max())
    }

    @Test
    fun `waveform fallback duration stays bounded`() {
        val spec = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.WARNING_REJECT,
            HapticFeedbackStrength.DYNAMIC
        )

        val totalMs = spec.timingsMs.sum()
        assertTrue(totalMs in 8L..65L)
    }

    @Test
    fun `disabled haptics do not dispatch`() {
        var config = NetGateHapticConfig(
            enabled = true,
            strength = HapticFeedbackStrength.CRISP
        )
        val dispatched = mutableListOf<NetGateHapticCue>()
        val controller = NetGateHapticsController(
            configProvider = { config },
            dispatchCue = { cue, _ -> dispatched.add(cue) }
        )

        config = config.copy(enabled = false)
        assertFalse(controller.perform(NetGateHapticCue.CARD_TOUCH))
        assertEquals(0, dispatched.size)

        config = config.copy(enabled = true, strength = HapticFeedbackStrength.OFF)
        assertFalse(controller.perform(NetGateHapticCue.CARD_TOUCH))
        assertEquals(0, dispatched.size)
    }

    @Test
    fun `off strength produces zero amplitude`() {
        val spec = NetGateHapticsController.resolveWaveformSpec(
            NetGateHapticCue.SUCCESS,
            HapticFeedbackStrength.OFF
        )

        assertEquals(0, spec.amplitudes.max())
    }
}