package com.aistudio.netgate.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp

/**
 * Depth tiers for Quantum Prism surfaces:
 * - [PANEL]: Quiet integrated glass surfaces for grouped settings and inline drawers.
 * - [CARD]: Translucent midnight glass with subtle cyan edge illumination and violet reflections.
 * - [ELEVATED_OVERLAY]: Deeper glass with refined cyan/blue rim reflections for sheets and dialogs.
 */
enum class QuantumPrismSurfaceLevel {
    PANEL,
    CARD,
    ELEVATED_OVERLAY
}

/**
 * Semantic notification and status treatments for Quantum Prism.
 */
enum class QuantumPrismNotificationSeverity {
    SUCCESS,
    WARNING,
    ERROR,
    INFO
}

@Immutable
data class QuantumPrismSurfaceColors(
    val fillTop: Color,
    val fillBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val innerSheenTop: Color,
    val innerSheenBottom: Color,
    val edgeGlowColor: Color,
    val dividerColor: Color,
    val titleColor: Color,
    val bodyColor: Color,
    val metaColor: Color,
    val actionColor: Color,
    val scrimColor: Color
)

@Immutable
data class QuantumPrismNotificationColors(
    val accent: Color,
    val containerFillTop: Color,
    val containerFillBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val indicatorColor: Color,
    val titleColor: Color,
    val bodyColor: Color,
    val badgeFill: Color,
    val badgeTextColor: Color
)

// Isolated Phase 4 semantic status accents (WCAG AA >= 4.5:1 against dark/light Quantum Prism containers)
val QuantumPrismStatusSuccessDark = Color(0xFF34E8A8)
val QuantumPrismStatusWarningDark = Color(0xFFFFBE4D)
val QuantumPrismStatusErrorDark = Color(0xFFFF6B86)
val QuantumPrismStatusInfoDark = QuantumPrismGlacialCyan

val QuantumPrismStatusSuccessLight = Color(0xFF047857)
val QuantumPrismStatusWarningLight = Color(0xFF9A4205)
val QuantumPrismStatusErrorLight = Color(0xFFC9184A)
val QuantumPrismStatusInfoLight = Color(0xFF006D92)

/**
 * Resolves isolated Quantum Prism colors for cards, panels, dialogs, and bottom sheets.
 */
fun resolveQuantumPrismSurfaceColors(
    level: QuantumPrismSurfaceLevel,
    isDark: Boolean,
    accent: Color? = null,
    emphasized: Boolean = false,
    enabled: Boolean = true,
    batteryEfficiency: Boolean = false,
    reduceTransparency: Boolean = false
): QuantumPrismSurfaceColors {
    val primaryCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val secondaryViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    val glacierBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val actionCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismStatusInfoLight

    val (rawTopAlpha, rawBottomAlpha) = when (level) {
        QuantumPrismSurfaceLevel.PANEL -> if (isDark) 0.80f to 0.88f else 0.88f to 0.93f
        QuantumPrismSurfaceLevel.CARD -> if (isDark) 0.88f to 0.945f else 0.925f to 0.965f
        QuantumPrismSurfaceLevel.ELEVATED_OVERLAY -> if (isDark) 0.945f to 0.98f else 0.965f to 0.992f
    }

    val topAlpha = when {
        reduceTransparency -> 0.985f
        batteryEfficiency -> (rawTopAlpha + 0.08f).coerceAtMost(0.97f)
        else -> rawTopAlpha
    }
    val bottomAlpha = when {
        reduceTransparency -> 0.992f
        batteryEfficiency -> (rawBottomAlpha + 0.06f).coerceAtMost(0.99f)
        else -> rawBottomAlpha
    }

    val baseTop = when (level) {
        QuantumPrismSurfaceLevel.PANEL ->
            if (isDark) lerp(QuantumPrismMidnightInk, QuantumPrismPurpleIndigo, 0.72f) else Color.White
        QuantumPrismSurfaceLevel.CARD ->
            if (isDark) QuantumPrismPurpleIndigo else Color.White
        QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
            if (isDark) lerp(QuantumPrismPurpleIndigo, QuantumPrismDeepVioletIndigo, 0.52f) else Color.White
    }
    val baseBottom = when (level) {
        QuantumPrismSurfaceLevel.PANEL -> if (isDark) QuantumPrismDarkSurfaceLow else QuantumPrismLightSurfaceLow
        QuantumPrismSurfaceLevel.CARD ->
            if (isDark) lerp(QuantumPrismDeepIndigo, QuantumPrismPurpleIndigo, 0.55f) else QuantumPrismLightSurfaceContainer
        QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
            if (isDark) lerp(QuantumPrismDeepIndigo, QuantumPrismDeepVioletIndigo, 0.42f) else QuantumPrismLightSurfaceContainer
    }

    val resolvedBaseTop = if (isDark && level == QuantumPrismSurfaceLevel.ELEVATED_OVERLAY) {
        lerp(baseTop, QuantumPrismDeepVioletIndigo, 0.24f)
    } else {
        baseTop
    }

    val fillTop = if (accent != null && emphasized) {
        accent.copy(alpha = if (isDark) 0.11f else 0.07f).compositeOver(resolvedBaseTop.copy(alpha = topAlpha))
    } else {
        resolvedBaseTop.copy(alpha = topAlpha)
    }
    val fillBottom = if (accent != null && emphasized) {
        accent.copy(alpha = if (isDark) 0.07f else 0.04f).compositeOver(baseBottom.copy(alpha = bottomAlpha))
    } else {
        baseBottom.copy(alpha = bottomAlpha)
    }

    val borderStrengthScale = when {
        !enabled -> 0.42f
        reduceTransparency -> 1.25f
        batteryEfficiency -> 0.85f
        else -> 1.0f
    }

    val neutralTop = if (isDark) QuantumPrismDarkOutline else QuantumPrismLightOutline
    val neutralBottom = if (isDark) QuantumPrismDarkOutlineVariant else QuantumPrismLightOutlineVariant

    val baseBorderTop = when {
        emphasized -> when (level) {
            QuantumPrismSurfaceLevel.PANEL ->
                primaryCyan.copy(alpha = ((if (isDark) 0.22f else 0.19f) * borderStrengthScale).coerceAtMost(0.70f))
            QuantumPrismSurfaceLevel.CARD ->
                lerp(primaryCyan, secondaryViolet, 0.20f).copy(
                    alpha = ((if (isDark) 0.30f else 0.25f) * borderStrengthScale).coerceAtMost(0.75f)
                )
            QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
                lerp(primaryCyan, secondaryViolet, 0.28f).copy(
                    alpha = ((if (isDark) 0.36f else 0.30f) * borderStrengthScale).coerceAtMost(0.80f)
                )
        }
        else -> when (level) {
            QuantumPrismSurfaceLevel.PANEL ->
                neutralTop.copy(alpha = ((if (isDark) 0.14f else 0.17f) * borderStrengthScale).coerceAtMost(0.50f))
            QuantumPrismSurfaceLevel.CARD ->
                lerp(neutralTop, secondaryViolet, 0.22f).copy(
                    alpha = ((if (isDark) 0.21f else 0.24f) * borderStrengthScale).coerceAtMost(0.60f)
                )
            QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
                lerp(neutralTop, lerp(secondaryViolet, primaryCyan, 0.45f), 0.26f).copy(
                    alpha = ((if (isDark) 0.28f else 0.31f) * borderStrengthScale).coerceAtMost(0.68f)
                )
        }
    }
    val baseBorderBottom = when {
        emphasized -> when (level) {
            QuantumPrismSurfaceLevel.PANEL ->
                secondaryViolet.copy(alpha = ((if (isDark) 0.11f else 0.09f) * borderStrengthScale).coerceAtMost(0.55f))
            QuantumPrismSurfaceLevel.CARD ->
                secondaryViolet.copy(alpha = ((if (isDark) 0.17f else 0.13f) * borderStrengthScale).coerceAtMost(0.60f))
            QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
                lerp(secondaryViolet, glacierBlue, 0.30f).copy(
                    alpha = ((if (isDark) 0.21f else 0.16f) * borderStrengthScale).coerceAtMost(0.65f)
                )
        }
        else -> when (level) {
            QuantumPrismSurfaceLevel.PANEL ->
                neutralBottom.copy(alpha = ((if (isDark) 0.09f else 0.12f) * borderStrengthScale).coerceAtMost(0.42f))
            QuantumPrismSurfaceLevel.CARD ->
                lerp(neutralBottom, secondaryViolet, 0.18f).copy(
                    alpha = ((if (isDark) 0.14f else 0.16f) * borderStrengthScale).coerceAtMost(0.50f)
                )
            QuantumPrismSurfaceLevel.ELEVATED_OVERLAY ->
                lerp(neutralBottom, secondaryViolet, 0.24f).copy(
                    alpha = ((if (isDark) 0.20f else 0.22f) * borderStrengthScale).coerceAtMost(0.55f)
                )
        }
    }

    val borderTop = if (accent != null) {
        val targetAlpha = if (emphasized) {
            if (isDark) 0.34f else 0.28f
        } else {
            if (isDark) 0.22f else 0.20f
        }
        lerp(baseBorderTop, accent.copy(alpha = targetAlpha * borderStrengthScale), if (emphasized) 0.42f else 0.26f)
    } else {
        baseBorderTop
    }
    val borderBottom = if (accent != null) {
        val targetAlpha = if (emphasized) 0.16f else 0.11f
        lerp(baseBorderBottom, accent.copy(alpha = targetAlpha * borderStrengthScale), if (emphasized) 0.24f else 0.16f)
    } else {
        baseBorderBottom
    }

    val sheenAlpha = when {
        reduceTransparency -> 0f
        batteryEfficiency -> if (isDark) 0.015f else 0.06f
        level == QuantumPrismSurfaceLevel.PANEL -> if (isDark) 0.022f else 0.085f
        level == QuantumPrismSurfaceLevel.CARD -> if (isDark) 0.036f else 0.12f
        else -> if (isDark) 0.048f else 0.15f
    }
    val innerSheenTop = if (isDark) {
        lerp(QuantumPrismCoolIce, lerp(glacierBlue, secondaryViolet, 0.45f), 0.34f).copy(alpha = sheenAlpha)
    } else {
        Color.White.copy(alpha = sheenAlpha)
    }
    val innerSheenBottom = Color.Transparent

    val edgeGlowColor = accent?.copy(alpha = 0.56f) ?: when (level) {
        QuantumPrismSurfaceLevel.PANEL -> secondaryViolet.copy(alpha = 0.10f)
        QuantumPrismSurfaceLevel.CARD -> lerp(glacierBlue, secondaryViolet, 0.42f).copy(alpha = 0.48f)
        QuantumPrismSurfaceLevel.ELEVATED_OVERLAY -> lerp(glacierBlue, secondaryViolet, 0.48f).copy(alpha = 0.56f)
    }

    val dividerColor = if (isDark) {
        QuantumPrismDarkOutlineVariant.copy(alpha = 0.48f)
    } else {
        QuantumPrismLightOutlineVariant.copy(alpha = 0.58f)
    }

    val titleAlpha = if (enabled) 1f else 0.45f
    val bodyAlpha = if (enabled) 1f else 0.42f
    val metaAlpha = if (enabled) 0.86f else 0.38f

    val titleColor = (if (isDark) QuantumPrismDarkInk else QuantumPrismLightInk).copy(alpha = titleAlpha)
    val bodyColor = (if (isDark) QuantumPrismDarkInkSecondary else QuantumPrismLightInkSecondary).copy(alpha = bodyAlpha)
    val metaColor = (if (isDark) QuantumPrismDarkInkSecondary else QuantumPrismLightInkSecondary).copy(alpha = metaAlpha)
    val actionColor = if (enabled) actionCyan else actionCyan.copy(alpha = 0.40f)

    val scrimAlpha = when {
        reduceTransparency -> if (isDark) 0.80f else 0.62f
        batteryEfficiency -> if (isDark) 0.70f else 0.48f
        else -> if (isDark) 0.64f else 0.44f
    }
    val scrimColor = (if (isDark) QuantumPrismDeepIndigo else QuantumPrismMidnightInk).copy(alpha = scrimAlpha)

    return QuantumPrismSurfaceColors(
        fillTop = fillTop,
        fillBottom = fillBottom,
        borderTop = borderTop,
        borderBottom = borderBottom,
        innerSheenTop = innerSheenTop,
        innerSheenBottom = innerSheenBottom,
        edgeGlowColor = edgeGlowColor,
        dividerColor = dividerColor,
        titleColor = titleColor,
        bodyColor = bodyColor,
        metaColor = metaColor,
        actionColor = actionColor,
        scrimColor = scrimColor
    )
}

/**
 * Resolves accessible, distinct Quantum Prism colors for success, warning, error, and info notifications.
 */
fun resolveQuantumPrismNotificationColors(
    severity: QuantumPrismNotificationSeverity,
    isDark: Boolean,
    reduceTransparency: Boolean = false
): QuantumPrismNotificationColors {
    val accent = when (severity) {
        QuantumPrismNotificationSeverity.SUCCESS ->
            if (isDark) QuantumPrismStatusSuccessDark else QuantumPrismStatusSuccessLight
        QuantumPrismNotificationSeverity.WARNING ->
            if (isDark) QuantumPrismStatusWarningDark else QuantumPrismStatusWarningLight
        QuantumPrismNotificationSeverity.ERROR ->
            if (isDark) QuantumPrismStatusErrorDark else QuantumPrismStatusErrorLight
        QuantumPrismNotificationSeverity.INFO ->
            if (isDark) QuantumPrismStatusInfoDark else QuantumPrismStatusInfoLight
    }
    val secondaryReflection = when (severity) {
        QuantumPrismNotificationSeverity.INFO -> if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
        QuantumPrismNotificationSeverity.ERROR -> if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
        else -> if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    }

    val fillAlphaTop = if (reduceTransparency) 0.985f else if (isDark) 0.84f else 0.92f
    val fillAlphaBottom = if (reduceTransparency) 0.992f else if (isDark) 0.92f else 0.96f
    val washAlphaTop = if (reduceTransparency) 0.14f else if (isDark) 0.14f else 0.10f
    val washAlphaBottom = if (reduceTransparency) 0.08f else if (isDark) 0.07f else 0.04f

    val baseTop = if (isDark) QuantumPrismPurpleIndigo.copy(alpha = fillAlphaTop) else Color.White.copy(alpha = fillAlphaTop)
    val baseBottom = if (isDark) {
        lerp(QuantumPrismDeepIndigo, QuantumPrismDeepVioletIndigo, 0.28f).copy(alpha = fillAlphaBottom)
    } else {
        QuantumPrismLightSurfaceContainer.copy(alpha = fillAlphaBottom)
    }

    val containerFillTop = accent.copy(alpha = washAlphaTop).compositeOver(baseTop)
    val containerFillBottom = secondaryReflection.copy(alpha = washAlphaBottom).compositeOver(baseBottom)

    val borderTop = accent.copy(alpha = if (reduceTransparency) 0.72f else if (isDark) 0.48f else 0.40f)
    val borderBottom = secondaryReflection.copy(alpha = if (reduceTransparency) 0.42f else if (isDark) 0.22f else 0.18f)

    return QuantumPrismNotificationColors(
        accent = accent,
        containerFillTop = containerFillTop,
        containerFillBottom = containerFillBottom,
        borderTop = borderTop,
        borderBottom = borderBottom,
        indicatorColor = accent,
        titleColor = if (isDark) QuantumPrismDarkInk else QuantumPrismLightInk,
        bodyColor = if (isDark) QuantumPrismDarkInkSecondary else QuantumPrismLightInkSecondary,
        badgeFill = accent.copy(alpha = if (isDark) 0.18f else 0.13f),
        badgeTextColor = accent
    )
}
