package com.aistudio.netgate.ui.haptics

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import com.aistudio.netgate.data.model.HapticFeedbackStrength
import kotlin.math.roundToInt

enum class NetGateHapticCategory {
    NAVIGATION,
    CONTROLS,
    ALERTS
}

enum class NetGateHapticCue(
    val category: NetGateHapticCategory,
    val title: String
) {
    NAV_TAB(NetGateHapticCategory.NAVIGATION, "Navigation Tab"),
    CHIP_SELECT(NetGateHapticCategory.NAVIGATION, "Chip Selection"),
    TOGGLE_ON(NetGateHapticCategory.CONTROLS, "Toggle Enabled"),
    TOGGLE_OFF(NetGateHapticCategory.CONTROLS, "Toggle Disabled"),
    SLIDER_STEP(NetGateHapticCategory.CONTROLS, "Slider Tick"),
    CARD_TOUCH(NetGateHapticCategory.CONTROLS, "Card Touch"),
    REORDER_STEP(NetGateHapticCategory.CONTROLS, "Reorder Detent"),
    FIREWALL_POWER(NetGateHapticCategory.CONTROLS, "Firewall Power Pulse"),
    SUCCESS(NetGateHapticCategory.ALERTS, "Success Confirmation"),
    WARNING_REJECT(NetGateHapticCategory.ALERTS, "Warning Alert")
}

@Immutable
data class NetGateHapticConfig(
    val enabled: Boolean = true,
    val strength: HapticFeedbackStrength = HapticFeedbackStrength.CRISP,
    val navEnabled: Boolean = true,
    val controlsEnabled: Boolean = true,
    val alertsEnabled: Boolean = true,
    val cardTouchEnabled: Boolean = true
) {
    fun isCueAllowed(cue: NetGateHapticCue): Boolean {
        if (!enabled || strength == HapticFeedbackStrength.OFF) return false
        if (cue == NetGateHapticCue.CARD_TOUCH && !cardTouchEnabled) return false
        return when (cue.category) {
            NetGateHapticCategory.NAVIGATION -> navEnabled
            NetGateHapticCategory.CONTROLS -> controlsEnabled
            NetGateHapticCategory.ALERTS -> alertsEnabled
        }
    }
}

data class HapticWaveformSpec(
    val timingsMs: LongArray,
    val amplitudes: IntArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HapticWaveformSpec) return false
        return timingsMs.contentEquals(other.timingsMs) && amplitudes.contentEquals(other.amplitudes)
    }

    override fun hashCode(): Int {
        var result = timingsMs.contentHashCode()
        result = 31 * result + amplitudes.contentHashCode()
        return result
    }
}

@Stable
class NetGateHapticsController(
    private val configProvider: () -> NetGateHapticConfig,
    private val dispatchCue: (NetGateHapticCue, HapticFeedbackStrength) -> Unit,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    private var lastSliderStepAtMs: Long = 0L

    fun perform(cue: NetGateHapticCue, ignoreMasterToggleForPreview: Boolean = false): Boolean {
        val currentConfig = configProvider()
        val effectiveStrength = currentConfig.strength
        if (effectiveStrength == HapticFeedbackStrength.OFF) return false
        if (!ignoreMasterToggleForPreview && !currentConfig.isCueAllowed(cue)) {
            return false
        }
        if (cue == NetGateHapticCue.SLIDER_STEP) {
            val now = nowMillis()
            if (now - lastSliderStepAtMs < SLIDER_THROTTLE_MS) {
                return false
            }
            lastSliderStepAtMs = now
        }
        dispatchCue(cue, effectiveStrength)
        return true
    }

    fun performToggle(checked: Boolean) {
        perform(if (checked) NetGateHapticCue.TOGGLE_ON else NetGateHapticCue.TOGGLE_OFF)
    }

    companion object {
        const val SLIDER_THROTTLE_MS = 28L

        val NoOp = NetGateHapticsController(
            configProvider = { NetGateHapticConfig(enabled = false) },
            dispatchCue = { _, _ -> }
        )

        fun resolveWaveformSpec(
            cue: NetGateHapticCue,
            strength: HapticFeedbackStrength
        ): HapticWaveformSpec {
            val scale = strength.amplitudeScale.coerceAtLeast(0f)
            fun amp(base: Int): Int {
                if (scale <= 0f) return 0
                return (base * scale).roundToInt().coerceIn(50, 255)
            }
            fun dur(baseMs: Long): Long =
                (baseMs * if (strength == HapticFeedbackStrength.DYNAMIC) 1.15f else 1f)
                    .roundToInt()
                    .coerceAtLeast(4)
                    .toLong()

            return when (cue) {
                NetGateHapticCue.NAV_TAB -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(16L)),
                    amplitudes = intArrayOf(0, amp(220))
                )
                NetGateHapticCue.CHIP_SELECT -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(9L)),
                    amplitudes = intArrayOf(0, amp(135))
                )
                NetGateHapticCue.TOGGLE_ON -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(10L), 18L, dur(14L)),
                    amplitudes = intArrayOf(0, amp(140), 0, amp(215))
                )
                NetGateHapticCue.TOGGLE_OFF -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(12L), 16L, dur(9L)),
                    amplitudes = intArrayOf(0, amp(180), 0, amp(90))
                )
                NetGateHapticCue.SLIDER_STEP -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(7L)),
                    amplitudes = intArrayOf(0, amp(100))
                )
                NetGateHapticCue.CARD_TOUCH -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(15L)),
                    amplitudes = intArrayOf(0, amp(130))
                )
                NetGateHapticCue.REORDER_STEP -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(11L)),
                    amplitudes = intArrayOf(0, amp(160))
                )
                NetGateHapticCue.FIREWALL_POWER -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(15L), 24L, dur(19L), 20L, dur(13L)),
                    amplitudes = intArrayOf(0, amp(195), 0, amp(255), 0, amp(155))
                )
                NetGateHapticCue.SUCCESS -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(11L), 24L, dur(17L)),
                    amplitudes = intArrayOf(0, amp(170), 0, amp(255))
                )
                NetGateHapticCue.WARNING_REJECT -> HapticWaveformSpec(
                    timingsMs = longArrayOf(0L, dur(15L), 26L, dur(19L)),
                    amplitudes = intArrayOf(0, amp(200), 0, amp(245))
                )
            }
        }
    }
}

val LocalNetGateHaptics = staticCompositionLocalOf { NetGateHapticsController.NoOp }

fun triggerCardTouchHaptic(
    controller: NetGateHapticsController,
    enabled: Boolean = true
): Boolean {
    return if (enabled) controller.perform(NetGateHapticCue.CARD_TOUCH) else false
}

@Composable
fun rememberNetGateHaptics(config: NetGateHapticConfig): NetGateHapticsController {
    val context = LocalContext.current
    val composeHaptic = LocalHapticFeedback.current
    val view = LocalView.current
    val latestConfig = androidx.compose.runtime.rememberUpdatedState(config)
    val vibrator = remember(context) { resolveVibrator(context) }

    return remember(vibrator, composeHaptic, view) {
        NetGateHapticsController(
            configProvider = { latestConfig.value },
            dispatchCue = { cue, strength ->
                dispatchPlatformHaptic(
                    context = context,
                    vibrator = vibrator,
                    composeHaptic = composeHaptic,
                    view = view,
                    cue = cue,
                    strength = strength
                )
            }
        )
    }
}

private fun resolveVibrator(context: Context): Vibrator? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(VibratorManager::class.java)
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
}.getOrNull()

private fun isSystemHapticFeedbackEnabled(context: Context): Boolean = runCatching {
    Settings.System.getInt(
        context.contentResolver,
        Settings.System.HAPTIC_FEEDBACK_ENABLED,
        1
    ) == 1
}.getOrDefault(true)

private fun dispatchPlatformHaptic(
    context: Context,
    vibrator: Vibrator?,
    composeHaptic: HapticFeedback,
    view: View,
    cue: NetGateHapticCue,
    strength: HapticFeedbackStrength
) {
    if (!isSystemHapticFeedbackEnabled(context)) return
    val hasHardwareVibrator = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    if (vibrator != null && hasHardwareVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val playedRich = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val compositionEffect = buildCompositionEffect(vibrator, cue, strength)
                if (compositionEffect != null) {
                    vibrator.vibrate(compositionEffect)
                    return@runCatching true
                }
            }
            val spec = NetGateHapticsController.resolveWaveformSpec(cue, strength)
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(spec.timingsMs, spec.amplitudes, -1)
            } else {
                val totalMs = spec.timingsMs.sum().coerceIn(8L, 65L)
                VibrationEffect.createOneShot(totalMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            vibrator.vibrate(effect)
            true
        }.getOrDefault(false)
        if (playedRich) return
    }

    // Fallback for legacy devices or devices without Vibrator hardware
    val feedbackConstant = when (cue) {
        NetGateHapticCue.FIREWALL_POWER,
        NetGateHapticCue.WARNING_REJECT,
        NetGateHapticCue.NAV_TAB,
        NetGateHapticCue.CARD_TOUCH -> android.view.HapticFeedbackConstants.LONG_PRESS
        else -> android.view.HapticFeedbackConstants.KEYBOARD_TAP
    }
    val performedView = runCatching { view.performHapticFeedback(feedbackConstant) }.getOrDefault(false)
    if (!performedView) {
        val type = when (cue) {
            NetGateHapticCue.FIREWALL_POWER,
            NetGateHapticCue.WARNING_REJECT -> HapticFeedbackType.LongPress
            else -> HapticFeedbackType.TextHandleMove
        }
        runCatching { composeHaptic.performHapticFeedback(type) }
    }
}

@SuppressLint("WrongConstant")
@RequiresApi(Build.VERSION_CODES.R)
private fun buildCompositionEffect(
    vibrator: Vibrator,
    cue: NetGateHapticCue,
    strength: HapticFeedbackStrength
): VibrationEffect? {
    val scale = when (strength) {
        HapticFeedbackStrength.OFF -> return null
        HapticFeedbackStrength.SUBTLE -> 0.45f
        HapticFeedbackStrength.CRISP -> 0.85f
        HapticFeedbackStrength.DYNAMIC -> 1.0f
    }
    fun amp(base: Float): Float = (base * scale).coerceIn(0.18f, 1.0f)

    val steps: List<Triple<Int, Float, Int>> = when (cue) {
        NetGateHapticCue.NAV_TAB -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, amp(1.0f), 0)
        )
        NetGateHapticCue.CHIP_SELECT -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, amp(0.70f), 0)
        )
        NetGateHapticCue.TOGGLE_ON -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, amp(0.70f), 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, amp(0.95f), 14)
        )
        NetGateHapticCue.TOGGLE_OFF -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, amp(0.78f), 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, amp(0.58f), 12)
        )
        NetGateHapticCue.SLIDER_STEP -> {
            val prim = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                VibrationEffect.Composition.PRIMITIVE_TICK
            }
            listOf(Triple(prim, amp(0.58f), 0))
        }
        NetGateHapticCue.CARD_TOUCH -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, amp(1.0f), 0)
        )
        NetGateHapticCue.REORDER_STEP -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, amp(0.82f), 0)
        )
        NetGateHapticCue.FIREWALL_POWER -> {
            val primaryBeat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_THUD
            } else {
                VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
            }
            listOf(
                Triple(primaryBeat, amp(0.90f), 0),
                Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, amp(1.0f), 22)
            )
        }
        NetGateHapticCue.SUCCESS -> listOf(
            Triple(VibrationEffect.Composition.PRIMITIVE_TICK, amp(0.80f), 0),
            Triple(VibrationEffect.Composition.PRIMITIVE_CLICK, amp(1.0f), 26)
        )
        NetGateHapticCue.WARNING_REJECT -> {
            val endBeat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_THUD
            } else {
                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
            }
            listOf(
                Triple(VibrationEffect.Composition.PRIMITIVE_TICK, amp(0.88f), 0),
                Triple(endBeat, amp(1.0f), 32)
            )
        }
    }

    val primitiveIds = steps.map { it.first }.distinct().toIntArray()
    val supported = runCatching { vibrator.areAllPrimitivesSupported(*primitiveIds) }.getOrDefault(false)
    if (!supported) return null

    val composition = VibrationEffect.startComposition()
    steps.forEach { (primitiveId, magnitude, delayMs) ->
        composition.addPrimitive(primitiveId, magnitude, delayMs)
    }
    return composition.compose()
}
