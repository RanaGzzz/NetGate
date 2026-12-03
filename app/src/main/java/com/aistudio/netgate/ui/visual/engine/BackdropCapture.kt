package com.aistudio.netgate.ui.visual.engine

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState

/**
 * Backdrop capture used by Liquid Glass. One state per capture root; the root must wrap both the
 * background and the glass surfaces that sample it (otherwise a surface samples nothing and the
 * library cannot produce refraction).
 *
 * States are created conditionally exactly as the previous inline code did, keeping lifecycle
 * behaviour: when liquid is disabled the state is null and no capture/GPU work is registered.
 */
@Composable
fun rememberBackdropCapture(enabled: Boolean): LiquidState? =
    if (enabled) rememberLiquidState() else null

/** Marks this node as a capture root for [LiquidState]; no-op when capture is disabled. */
fun Modifier.glassCaptureRoot(state: LiquidState?): Modifier =
    if (state != null) this.liquefiable(state) else this
