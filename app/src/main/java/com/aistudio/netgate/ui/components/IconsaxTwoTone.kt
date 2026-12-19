package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.eyram.iconsax.R as IconsaxR
import kotlin.math.min

object IconsaxTwoTone {
    @Composable
    fun bottomNavIcon(tabId: BottomNavTabId): ImageVector = ImageVector.vectorResource(
        id = when (tabId) {
            BottomNavTabId.FIREWALL -> IconsaxR.drawable.twotone_shield_security
            BottomNavTabId.AD_BLOCKER -> IconsaxR.drawable.twotone_forbidden
            BottomNavTabId.SNI_DPI -> IconsaxR.drawable.twotone_flash
            BottomNavTabId.VPN -> IconsaxR.drawable.twotone_shield_tick
            BottomNavTabId.DNS -> IconsaxR.drawable.twotone_global_search
            BottomNavTabId.HOTSPOT -> IconsaxR.drawable.twotone_wifi_square
            BottomNavTabId.USAGE -> IconsaxR.drawable.twotone_chart
            BottomNavTabId.WIFI -> IconsaxR.drawable.twotone_wifi
            BottomNavTabId.SPEED_TEST -> IconsaxR.drawable.twotone_speedometer
            BottomNavTabId.SYSTEM_PERF -> IconsaxR.drawable.twotone_cpu_setting
            BottomNavTabId.TOOLS -> IconsaxR.drawable.twotone_setting
        }
    )
}

private fun VectorGroup.flattenPaths(): List<VectorPath> = buildList {
    for (node in this@flattenPaths) {
        when (node) {
            is VectorPath -> add(node)
            is VectorGroup -> addAll(node.flattenPaths())
        }
    }
}

private fun isSecondary(path: VectorPath): Boolean {
    val fillVisible = path.fill != null && path.fillAlpha > 0f
    val strokeVisible = path.stroke != null && path.strokeAlpha > 0f
    if (!fillVisible && !strokeVisible) return false
    return if (strokeVisible) path.strokeAlpha < 0.99f else path.fillAlpha < 0.99f
}

/**
 * Builds a single-layer ImageVector containing only the primary or only the secondary
 * paths of the original two-tone vector. Stroke/fill alpha is normalized to 1 so the
 * supplied tint color controls opacity. This lets Material's Icon rendering (which
 * is proven to redraw on tint change) drive both layers.
 */
private fun buildLayerVector(source: ImageVector, secondary: Boolean): ImageVector {
    val builder = ImageVector.Builder(
        name = source.name + if (secondary) "_sec" else "_pri",
        defaultWidth = source.defaultWidth,
        defaultHeight = source.defaultHeight,
        viewportWidth = source.viewportWidth,
        viewportHeight = source.viewportHeight
    )
    for (vp in source.root.flattenPaths()) {
        if (isSecondary(vp) != secondary) continue
        val pathNodes = vp.pathData
        if (pathNodes.isEmpty()) continue
        val fillBrush = if (vp.fill != null && vp.fillAlpha > 0f) SolidColor(Color.Black) else null
        val strokeBrush = if (vp.stroke != null && vp.strokeAlpha > 0f) SolidColor(Color.Black) else null
        builder.addPath(
            pathData = pathNodes,
            pathFillType = vp.pathFillType,
            name = vp.name,
            fill = fillBrush,
            fillAlpha = 1f,
            stroke = strokeBrush,
            strokeAlpha = 1f,
            strokeLineWidth = if (vp.strokeLineWidth > 0f) vp.strokeLineWidth else 1.5f,
            strokeLineCap = vp.strokeLineCap,
            strokeLineJoin = vp.strokeLineJoin,
            strokeLineMiter = vp.strokeLineMiter
        )
    }
    return builder.build()
}

internal fun twoToneNavSecondaryColor(
    themeSecondary: Color,
    onSurface: Color,
    inactiveContentColor: Color,
    selected: Boolean
): Color = if (selected) {
    // Lighter, clearly distinguishable secondary derived from theme secondary + on-surface.
    androidx.compose.ui.graphics.lerp(themeSecondary, onSurface, 0.45f).copy(alpha = 0.9f)
} else {
    inactiveContentColor.copy(alpha = 0.48f)
}

@Composable
fun IconsaxTwoToneIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp
) {
    val primaryVector = remember(imageVector) { buildLayerVector(imageVector, secondary = false) }
    val secondaryVector = remember(imageVector) { buildLayerVector(imageVector, secondary = true) }

    Box(modifier = modifier.size(iconSize)) {
        // Secondary layer drawn first (behind).
        Icon(
            imageVector = secondaryVector,
            contentDescription = null,
            tint = secondaryColor,
            modifier = Modifier.size(iconSize)
        )
        // Primary layer on top.
        Icon(
            imageVector = primaryVector,
            contentDescription = contentDescription,
            tint = primaryColor,
            modifier = Modifier.size(iconSize)
        )
    }
}
