package com.aistudio.netgate.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.rememberAuroraMotionActive
import com.aistudio.netgate.ui.theme.rememberAuroraMotionPhase
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Minimalist geometric thin-line icons matching the Aurora Bubble + Liquid Glass v2 design language.
 * Uniform rounded 1.85dp strokes across all 11 navigation tabs and primary UI actions.
 */
object AuroraBubbleIcons {

    private fun thinStrokeIcon(
        name: String,
        strokeWidth: Float = 1.85f,
        builder: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(builder).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.85f,
        fill: Color? = null,
        block: PathBuilder.() -> Unit
    ) {
        path(
            fill = fill?.let { SolidColor(it) },
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    /** Matches Settings slider icon in mockup top bar. */
    val SlidersTune: ImageVector by lazy {
        thinStrokeIcon("AuroraSlidersTune") {
            strokePath {
                moveTo(4f, 8f); lineTo(12f, 8f)
                moveTo(16f, 8f); lineTo(20f, 8f)
                moveTo(4f, 16f); lineTo(8f, 16f)
                moveTo(12f, 16f); lineTo(20f, 16f)
            }
            strokePath {
                moveTo(14f, 6f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.99f, 6f)
                close()
                moveTo(10f, 14f)
                arcTo(2f, 2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.99f, 14f)
                close()
            }
        }
    }

    /** Firewall hero orb shield + check (matches mockup SVG). */
    val ShieldCheck: ImageVector by lazy {
        thinStrokeIcon("AuroraShieldCheck", strokeWidth = 1.95f) {
            strokePath(strokeWidth = 1.95f) {
                moveTo(12f, 2.5f)
                lineTo(19f, 5.5f)
                verticalLineTo(11f)
                curveTo(19f, 16.2f, 15.9f, 20f, 12f, 21.5f)
                curveTo(8.1f, 20f, 5f, 16.2f, 5f, 11f)
                verticalLineTo(5.5f)
                close()
                moveTo(9f, 12f)
                lineTo(11.1f, 14.1f)
                lineTo(15.2f, 9.8f)
            }
        }
    }

    /** Filled solid shield for active Firewall bottom-nav pill (matches mockup SVG). */
    val FirewallSolid: ImageVector by lazy {
        ImageVector.Builder(
            name = "AuroraFirewallSolid",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(19f, 6f)
                verticalLineTo(11f)
                curveTo(19f, 16f, 16f, 19f, 12f, 21f)
                curveTo(8f, 19f, 5f, 16f, 5f, 11f)
                verticalLineTo(6f)
                close()
            }
        }.build()
    }

    /** Firewall tab shield (outline when inactive). */
    val Firewall: ImageVector by lazy {
        thinStrokeIcon("AuroraFirewall") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(19f, 6f)
                verticalLineTo(11.4f)
                curveTo(19f, 16.2f, 15.9f, 19.8f, 12f, 21f)
                curveTo(8.1f, 19.8f, 5f, 16.2f, 5f, 11.4f)
                verticalLineTo(6f)
                close()
                moveTo(12f, 8.2f)
                verticalLineTo(15.4f)
                moveTo(8.8f, 11.4f)
                horizontalLineTo(15.2f)
            }
        }
    }

    /** Ad Block tab icon: octagonal blocker shield with crisp slash. */
    val AdBlock: ImageVector by lazy {
        thinStrokeIcon("AuroraAdBlock") {
            strokePath {
                moveTo(7.86f, 2.5f)
                horizontalLineTo(16.14f)
                lineTo(21.5f, 7.86f)
                verticalLineTo(16.14f)
                lineTo(16.14f, 21.5f)
                horizontalLineTo(7.86f)
                lineTo(2.5f, 16.14f)
                verticalLineTo(7.86f)
                close()
                moveTo(7.2f, 16.8f)
                lineTo(16.8f, 7.2f)
            }
        }
    }

    /** DPI Bypass bolt icon (matches mockup SVG). */
    val DpiBypass: ImageVector by lazy {
        thinStrokeIcon("AuroraDpiBypass") {
            strokePath {
                moveTo(13f, 2.5f)
                lineTo(4.5f, 13.5f)
                horizontalLineTo(11.5f)
                lineTo(10.5f, 21.5f)
                lineTo(19.5f, 10.5f)
                horizontalLineTo(12.5f)
                close()
            }
        }
    }

    /** VPN shield keyhole icon. */
    val Vpn: ImageVector by lazy {
        thinStrokeIcon("AuroraVpn") {
            strokePath {
                moveTo(12f, 3f)
                lineTo(19f, 6f)
                verticalLineTo(11.5f)
                curveTo(19f, 16.2f, 15.9f, 19.7f, 12f, 21f)
                curveTo(8.1f, 19.7f, 5f, 16.2f, 5f, 11.5f)
                verticalLineTo(6f)
                close()
                moveTo(12f, 12.2f)
                verticalLineTo(15.2f)
            }
            strokePath {
                moveTo(12f, 9f)
                arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 9f)
                close()
            }
        }
    }

    /** Tools wrench icon (matches mockup SVG). */
    val Tools: ImageVector by lazy {
        thinStrokeIcon("AuroraTools") {
            strokePath {
                moveTo(14.7f, 6.3f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14.7f, 7.7f)
                lineTo(16.3f, 9.3f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 17.7f, 9.3f)
                lineTo(21.47f, 5.53f)
                arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.53f, 13.47f)
                lineTo(6.62f, 20.38f)
                arcTo(2.12f, 2.12f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.62f, 17.38f)
                lineTo(10.53f, 10.47f)
                arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.47f, 2.53f)
                close()
            }
        }
    }

    /** DNS stacked resolver planes. */
    val Dns: ImageVector by lazy {
        thinStrokeIcon("AuroraDns") {
            strokePath {
                moveTo(4f, 7.5f)
                arcTo(8f, 2.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20f, 7.5f)
                arcTo(8f, 2.6f, 0f, isMoreThanHalf = true, isPositiveArc = true, 4f, 7.5f)
                close()
                moveTo(4f, 7.5f)
                verticalLineTo(16.5f)
                arcTo(8f, 2.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 16.5f)
                verticalLineTo(7.5f)
                moveTo(4f, 12f)
                arcTo(8f, 2.6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 12f)
            }
        }
    }

    /** Hotspot tethering node + upper arcs. */
    val Hotspot: ImageVector by lazy {
        thinStrokeIcon("AuroraHotspot") {
            strokePath {
                moveTo(12f, 12.5f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 12.5f)
                close()
                moveTo(8.5f, 15.8f)
                arcTo(5f, 5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.5f, 15.8f)
                moveTo(5.8f, 18.5f)
                arcTo(8.8f, 8.8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.2f, 18.5f)
                moveTo(12f, 14f)
                lineTo(9.5f, 20f)
                moveTo(12f, 14f)
                lineTo(14.5f, 20f)
            }
        }
    }

    /** Data Usage 3-bar minimal telemetry lines. */
    val Usage: ImageVector by lazy {
        thinStrokeIcon("AuroraUsage") {
            strokePath {
                moveTo(6f, 19.5f); verticalLineTo(12.5f)
                moveTo(12f, 19.5f); verticalLineTo(4.5f)
                moveTo(18f, 19.5f); verticalLineTo(8.5f)
            }
        }
    }

    /** Minimalist Wi-Fi arcs + dot (matches mockup SVG). */
    val Wifi: ImageVector by lazy {
        thinStrokeIcon("AuroraWifi") {
            strokePath {
                moveTo(3f, 8.5f); curveTo(8f, 3.8f, 16f, 3.8f, 21f, 8.5f)
                moveTo(6.2f, 12f); curveTo(9.4f, 9f, 14.6f, 9f, 17.8f, 12f)
                moveTo(9.5f, 15.5f); curveTo(10.9f, 14.2f, 13.1f, 14.2f, 14.5f, 15.5f)
            }
            strokePath(fill = Color.Black, strokeWidth = 1f) {
                moveTo(12f, 18.2f)
                arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 18.2f)
                close()
            }
        }
    }

    /** Speed Test minimalist dial + needle. */
    val SpeedTest: ImageVector by lazy {
        thinStrokeIcon("AuroraSpeedTest") {
            strokePath {
                moveTo(4.2f, 17.5f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.8f, 17.5f)
                moveTo(12f, 13.5f)
                lineTo(16.2f, 9.3f)
                moveTo(12f, 13.5f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 13.5f)
            }
        }
    }

    /** System & Performance microchip / vitals icon. */
    val SystemPerf: ImageVector by lazy {
        thinStrokeIcon("AuroraSystemPerf") {
            strokePath {
                moveTo(6.5f, 6.5f)
                horizontalLineTo(17.5f)
                verticalLineTo(17.5f)
                horizontalLineTo(6.5f)
                close()
                moveTo(9.5f, 12f)
                lineTo(11f, 9.8f)
                lineTo(13f, 14.2f)
                lineTo(14.5f, 12f)
                moveTo(9.5f, 3.5f); verticalLineTo(6.5f)
                moveTo(14.5f, 3.5f); verticalLineTo(6.5f)
                moveTo(9.5f, 17.5f); verticalLineTo(20.5f)
                moveTo(14.5f, 17.5f); verticalLineTo(20.5f)
                moveTo(3.5f, 9.5f); horizontalLineTo(6.5f)
                moveTo(3.5f, 14.5f); horizontalLineTo(6.5f)
                moveTo(17.5f, 9.5f); horizontalLineTo(20.5f)
                moveTo(17.5f, 14.5f); horizontalLineTo(20.5f)
            }
        }
    }

    /** 3x3 minimal outline grid (matches mockup All Apps tab SVG). */
    val AllAppsGrid: ImageVector by lazy {
        thinStrokeIcon("AuroraAllAppsGrid", strokeWidth = 1.65f) {
            strokePath(strokeWidth = 1.65f) {
                moveTo(4f, 4f); horizontalLineTo(8f); verticalLineTo(8f); horizontalLineTo(4f); close()
                moveTo(10f, 4f); horizontalLineTo(14f); verticalLineTo(8f); horizontalLineTo(10f); close()
                moveTo(16f, 4f); horizontalLineTo(20f); verticalLineTo(8f); horizontalLineTo(16f); close()
                moveTo(4f, 10f); horizontalLineTo(8f); verticalLineTo(14f); horizontalLineTo(4f); close()
                moveTo(10f, 10f); horizontalLineTo(14f); verticalLineTo(14f); horizontalLineTo(10f); close()
                moveTo(16f, 10f); horizontalLineTo(20f); verticalLineTo(14f); horizontalLineTo(16f); close()
                moveTo(4f, 16f); horizontalLineTo(8f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(10f, 16f); horizontalLineTo(14f); verticalLineTo(20f); horizontalLineTo(10f); close()
                moveTo(16f, 16f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(16f); close()
            }
        }
    }

    /** Minimalist globe (matches mockup Websites tab SVG). */
    val GlobeWeb: ImageVector by lazy {
        thinStrokeIcon("AuroraGlobeWeb") {
            strokePath {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3f)
                close()
                moveTo(3.5f, 12f); horizontalLineTo(20.5f)
                moveTo(12f, 3f)
                curveTo(14.8f, 6.2f, 14.8f, 17.8f, 12f, 21f)
                curveTo(9.2f, 17.8f, 9.2f, 6.2f, 12f, 3f)
            }
        }
    }

    /** Minimalist magnifier (matches mockup Search bar SVG). */
    val SearchGlass: ImageVector by lazy {
        thinStrokeIcon("AuroraSearchGlass") {
            strokePath {
                moveTo(11f, 4f)
                arcTo(7f, 7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.99f, 4f)
                close()
                moveTo(16.2f, 16.2f)
                lineTo(20.5f, 20.5f)
            }
        }
    }

    /** Minimalist bidirectional arrows for mobile data. */
    val MobileDataArrows: ImageVector by lazy {
        thinStrokeIcon("AuroraMobileDataArrows") {
            strokePath {
                moveTo(8f, 5f); verticalLineTo(19f)
                moveTo(5f, 8f); lineTo(8f, 5f); lineTo(11f, 8f)
                moveTo(16f, 19f); verticalLineTo(5f)
                moveTo(13f, 16f); lineTo(16f, 19f); lineTo(19f, 16f)
            }
        }
    }

    fun forTab(tabId: BottomNavTabId): ImageVector = when (tabId) {
        BottomNavTabId.FIREWALL -> Firewall
        BottomNavTabId.AD_BLOCKER -> AdBlock
        BottomNavTabId.SNI_DPI -> DpiBypass
        BottomNavTabId.VPN -> Vpn
        BottomNavTabId.DNS -> Dns
        BottomNavTabId.HOTSPOT -> Hotspot
        BottomNavTabId.USAGE -> Usage
        BottomNavTabId.WIFI -> Wifi
        BottomNavTabId.SPEED_TEST -> SpeedTest
        BottomNavTabId.SYSTEM_PERF -> SystemPerf
        BottomNavTabId.TOOLS -> Tools
    }

    fun forTabActive(tabId: BottomNavTabId): ImageVector = when (tabId) {
        BottomNavTabId.FIREWALL -> FirewallSolid
        else -> forTab(tabId)
    }
}

/**
 * Renders a crisp [ImageVector] enhanced with micro-animations (subtle breathing scale, rotation sway,
 * or concentric ripple ring) when the Aurora Bubble theme is selected and motion is enabled.
 */
@Composable
fun AuroraAnimatedIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color = LocalContentColor.current,
    size: Dp = 20.dp,
    animate: Boolean = false,
    pulseHalo: Boolean = false,
    rotationAmplitudeDeg: Float = 0f,
    scaleAmplitude: Float = 0.09f,
    modifier: Modifier = Modifier
) {
    val auroraActive = LocalRawThemeStyle.current.isAuroraBubble && animate && rememberAuroraMotionActive()
    if (!auroraActive) {
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
        return
    }

    val phase = rememberAuroraMotionPhase(durationMillis = 2800, label = "auroraIcon_${imageVector.name}")
    val wave = sin(phase.value * 2.0 * PI).toFloat()
    val pulse01 = (wave * 0.5f + 0.5f)
    val iconScale = 1f + scaleAmplitude * pulse01
    val iconRot = rotationAmplitudeDeg * wave

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        if (pulseHalo) {
            Canvas(modifier = Modifier.size(size * 1.45f)) {
                val r = (size.toPx() * 0.48f) * (0.85f + 0.35f * pulse01)
                drawCircle(
                    color = tint.copy(alpha = (0.28f * (1f - pulse01 * 0.7f)).coerceIn(0f, 0.32f)),
                    radius = r,
                    center = Offset(this.size.width * 0.5f, this.size.height * 0.5f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
        Icon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                    rotationZ = iconRot
                }
        )
    }
}

/**
 * Animates a bottom-nav tab icon with motion tailored to each destination when selected under Aurora Bubble.
 */
@Composable
fun AuroraAnimatedTabIcon(
    tabId: BottomNavTabId?,
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    size: Dp,
    selected: Boolean,
    modifier: Modifier = Modifier
) {
    val rotDeg = when (tabId) {
        BottomNavTabId.TOOLS -> 7f
        BottomNavTabId.SPEED_TEST -> 8f
        BottomNavTabId.SNI_DPI -> 5f
        else -> 0f
    }
    val hasRippleHalo = tabId == BottomNavTabId.HOTSPOT ||
        tabId == BottomNavTabId.WIFI ||
        tabId == BottomNavTabId.FIREWALL ||
        tabId == BottomNavTabId.VPN ||
        tabId == BottomNavTabId.DNS
    val amp = when (tabId) {
        BottomNavTabId.USAGE, BottomNavTabId.SYSTEM_PERF -> 0.11f
        BottomNavTabId.AD_BLOCKER -> 0.08f
        else -> 0.07f
    }
    AuroraAnimatedIcon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        size = size,
        animate = selected,
        pulseHalo = selected && hasRippleHalo,
        rotationAmplitudeDeg = if (selected) rotDeg else 0f,
        scaleAmplitude = if (selected) abs(amp) else 0f,
        modifier = modifier
    )
}

/**
 * Renders an Iconsax Two Tone icon with the same micro-animations as [AuroraAnimatedIcon].
 * Primary and secondary layers are drawn by [IconsaxTwoToneIcon]; the whole icon is
 * scaled/rotated together so the two-tone identity is preserved while animating.
 */
@Composable
fun AuroraAnimatedTwoToneIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    primaryColor: Color,
    secondaryColor: Color,
    size: Dp = 20.dp,
    animate: Boolean = false,
    pulseHalo: Boolean = false,
    rotationAmplitudeDeg: Float = 0f,
    scaleAmplitude: Float = 0.09f,
    modifier: Modifier = Modifier
) {
    val auroraActive = LocalRawThemeStyle.current.isAuroraBubble && animate && rememberAuroraMotionActive()
    if (!auroraActive) {
        IconsaxTwoToneIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            iconSize = size,
            modifier = modifier
        )
        return
    }

    val phase = rememberAuroraMotionPhase(durationMillis = 2800, label = "auroraTwoTone_${imageVector.name}")
    val wave = sin(phase.value * 2.0 * PI).toFloat()
    val pulse01 = (wave * 0.5f + 0.5f)
    val iconScale = 1f + scaleAmplitude * pulse01
    val iconRot = rotationAmplitudeDeg * wave

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        if (pulseHalo) {
            Canvas(modifier = Modifier.size(size * 1.45f)) {
                val r = (size.toPx() * 0.48f) * (0.85f + 0.35f * pulse01)
                drawCircle(
                    color = primaryColor.copy(alpha = (0.28f * (1f - pulse01 * 0.7f)).coerceIn(0f, 0.32f)),
                    radius = r,
                    center = Offset(this.size.width * 0.5f, this.size.height * 0.5f),
                    style = Stroke(width = 1.2.dp.toPx())
                )
            }
        }
        IconsaxTwoToneIcon(
            imageVector = imageVector,
            contentDescription = contentDescription,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            iconSize = size,
            modifier = Modifier.graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
                rotationZ = iconRot
            }
        )
    }
}
