package com.aistudio.netgate.ui.visual.engine

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

// ---------------------------------------------------------------------------
// Native (non-liquid) backdrop capture.
//
// Liquid Glass uses FletchMcKee's own capture. The five native materials previously applied a
// RenderEffect to their own composed layer, which only blurred the glass surface itself. To blur
// the actual content behind a native glass surface we capture the shared background into a
// Compose GraphicsLayer and let each surface draw that layer (cropped to its own bounds) with a
// blur RenderEffect. This is genuine backdrop sampling rather than self-blur.
// ---------------------------------------------------------------------------

/** CompositionLocal carrying the shared native backdrop layer, or null when capture is disabled. */
val LocalNativeBackdropLayer = compositionLocalOf<GraphicsLayer?> { null }

/** CompositionLocal carrying the window-space origin of the backdrop capture root. */
val LocalNativeBackdropOrigin = compositionLocalOf { Offset.Zero }

/**
 * Creates a native backdrop layer only when [enabled] (a native material is active and the
 * performance budget allows capture). Returns null otherwise, so no GPU work is registered.
 */
@Composable
fun rememberNativeBackdrop(enabled: Boolean): GraphicsLayer? =
    if (enabled) rememberGraphicsLayer() else null

/** Composable modifier that records this node's content into [layer]. No-op when null. */
@Composable
fun nativeBackdropSourceModifier(layer: GraphicsLayer?): Modifier {
    if (layer == null) return Modifier
    val density = androidx.compose.ui.platform.LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    return Modifier.drawWithContent {
        layer.record(density, layoutDirection, androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())) {
            this@drawWithContent.drawContent()
        }
        drawContent()
    }
}

/**
 * Draws the shared native backdrop behind this surface, cropped to its own bounds and blurred.
 *
 * [relativeOffset] is the surface's position relative to the backdrop root (in px). The backdrop
 * layer is translated by the negative of that offset so the correct region shows through.
 *
 * Falls back to a no-op when no layer is available, leaving the existing self-blur path in place.
 */
@SuppressLint("NewApi")
fun Modifier.nativeBackdropBlur(
    layer: GraphicsLayer?,
    relativeOffset: Offset,
    radiusPx: Float
): Modifier = if (layer == null || radiusPx <= 0f ||
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
) this else this.composed {
    // Per-surface owned layer: the shared capture layer is never mutated by consumers.
    val surfaceLayer = rememberGraphicsLayer().apply { clip = true }
    val localDensity = LocalDensity.current
    val localLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    this.drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        surfaceLayer.record(
            localDensity,
            localLayoutDirection,
            androidx.compose.ui.unit.IntSize(w, h)
        ) {
            translate(-relativeOffset.x, -relativeOffset.y) {
                drawLayer(layer)
            }
        }
        surfaceLayer.renderEffect = android.graphics.RenderEffect.createBlurEffect(
            radiusPx, radiusPx, android.graphics.Shader.TileMode.CLAMP
        ).asComposeRenderEffect()
        drawLayer(surfaceLayer)
    }
}
