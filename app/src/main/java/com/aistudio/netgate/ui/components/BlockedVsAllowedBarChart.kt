package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlockedRedBright
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import kotlin.math.roundToInt

/**
 * Redesigned v2 Firewall Traffic card featuring a glowing horizontal capsule split bar
 * paired with clickable Blocked and Allowed quadrant tiles showing Wi-Fi vs. Mobile micro-bars.
 * Preserves NetGate's Liquid Glass theme, Iconsax icons, pulsing animation, and test tags.
 */
@Composable
fun BlockedVsAllowedBarChart(
    summary: DataUsageSummary,
    chartMode: UsageChartMode,
    selectedCategory: UsageFilterCategory,
    periodLabel: String,
    onChartModeChange: (UsageChartMode) -> Unit,
    onSelectCategory: (UsageFilterCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val textMeasurer = rememberTextMeasurer()
    val animationPolicy = LocalAnimationPolicy.current
    val reducedMotion = LocalReducedMotion.current || !animationPolicy.canAnimate || !animationPolicy.infiniteAnimationsEnabled
    val barAnimationSpec: AnimationSpec<Float> = if (reducedMotion) {
        snap()
    } else {
        spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.80f)
    }

    val totalBytes = summary.grandTotalBytes
    val hasData = totalBytes > 0L

    val rawBlockedFraction = if (hasData) {
        (summary.blockedTotalBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val blockedPct = if (hasData) (rawBlockedFraction * 100f).roundToInt() else 0
    val allowedPct = if (hasData) (100 - blockedPct).coerceAtLeast(0) else 0

    val animBlockedFraction by animateFloatAsState(
        targetValue = rawBlockedFraction,
        animationSpec = barAnimationSpec,
        label = "firewall_blocked_fraction"
    )
    val wifiTotal = summary.blockedWifiBytes + summary.allowedWifiBytes
    val mobileTotal = summary.blockedMobileBytes + summary.allowedMobileBytes
    val animWifiBlockedFrac by animateFloatAsState(
        targetValue = if (wifiTotal > 0L) (summary.blockedWifiBytes.toFloat() / wifiTotal.toFloat()).coerceIn(0f, 1f) else 0f,
        animationSpec = barAnimationSpec,
        label = "firewall_wifi_blocked_fraction"
    )
    val animMobileBlockedFrac by animateFloatAsState(
        targetValue = if (mobileTotal > 0L) (summary.blockedMobileBytes.toFloat() / mobileTotal.toFloat()).coerceIn(0f, 1f) else 0f,
        animationSpec = barAnimationSpec,
        label = "firewall_mobile_blocked_fraction"
    )

    val pillTrackBg = if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
    val pillTrackBorder = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val barValueStyle = TextStyle(
        color = Color.White,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold
    )
    val splitLabelStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold
    )

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("blocked_vs_allowed_bar_chart_card"),
        shape = RoundedCornerShape(24.dp),
        borderAccent = if (isDark) EmeraldPrimary.copy(alpha = 0.24f) else EmeraldPrimary.copy(alpha = 0.30f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Single-line header with pulsing Iconsax shield icon and compact Total | Split toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val headingProgress = rememberLifecycleMotionProgress(
                    active = animationPolicy.infiniteAnimationsEnabled,
                    durationMillis = 2400,
                    label = "blocked_allowed_heading_icon"
                ).value
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = EmeraldPrimary.copy(alpha = if (isDark) 0.16f else 0.13f),
                        border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.34f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                                contentDescription = null,
                                iconSize = 18.dp,
                                primaryColor = EmeraldBright,
                                secondaryColor = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        val pulse = kotlin.math.sin(headingProgress * 2f * Math.PI).toFloat()
                                        scaleX = 1f + 0.05f * pulse
                                        scaleY = 1f + 0.05f * pulse
                                        alpha = 0.84f + 0.16f * ((pulse + 1f) / 2f)
                                    }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Firewall Traffic",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$periodLabel • Combined ${formatDataBytes(totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = pillTrackBg,
                    border = BorderStroke(1.dp, pillTrackBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UsageChartMode.entries.forEach { mode ->
                            val isSelected = chartMode == mode
                            val shortModeLabel = when (mode) {
                                UsageChartMode.TOTAL -> "Total"
                                UsageChartMode.SPLIT -> "Split"
                            }
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isSelected && isDark -> Color.White.copy(alpha = 0.15f)
                                    isSelected -> Color.White.copy(alpha = 0.92f)
                                    else -> Color.Transparent
                                },
                                border = if (isSelected) {
                                    BorderStroke(
                                        1.dp,
                                        if (isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.08f)
                                    )
                                } else null,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { selected = isSelected }
                                    .clip(CircleShape)
                                    .clickable(role = Role.RadioButton) { onChartModeChange(mode) }
                                    .testTag("chart_mode_${mode.name.lowercase()}")
                            ) {
                                Text(
                                    text = shortModeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        if (isDark) Color(0xFFF5F7FB) else MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!hasData) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .testTag("blocked_vs_allowed_canvas"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                            contentDescription = null,
                            iconSize = 36.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "No network traffic recorded in this window",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Try switching to 7D or 30D, or tap Sync.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Sleek glowing horizontal capsule split bar (Total or Wi-Fi vs Mobile Split)
                val barCanvasHeight = if (chartMode == UsageChartMode.TOTAL) 40.dp else 66.dp
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barCanvasHeight)
                        .testTag("blocked_vs_allowed_canvas")
                        .pointerInput(selectedCategory, rawBlockedFraction) {
                            detectTapGestures { offset ->
                                val splitX = (size.width * rawBlockedFraction).coerceIn(
                                    size.width * 0.22f,
                                    size.width * 0.78f
                                )
                                val tapped = if (offset.x < splitX) {
                                    UsageFilterCategory.BLOCKED
                                } else {
                                    UsageFilterCategory.ALLOWED
                                }
                                onSelectCategory(
                                    if (selectedCategory == tapped) UsageFilterCategory.ALL else tapped
                                )
                            }
                        }
                ) {
                    val trackBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
                    val trackRim = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
                    val blockedAlpha = if (selectedCategory == UsageFilterCategory.ALLOWED) 0.42f else 1f
                    val allowedAlpha = if (selectedCategory == UsageFilterCategory.BLOCKED) 0.42f else 1f

                    if (chartMode == UsageChartMode.TOTAL) {
                        val barH = 30.dp.toPx()
                        val barTop = (size.height - barH) / 2f
                        val radius = CornerRadius(barH / 2f, barH / 2f)

                        // Soft ambient outer glow halo
                        drawRoundRect(
                            color = EmeraldPrimary.copy(alpha = 0.18f * allowedAlpha),
                            topLeft = Offset(0f, barTop - 3.dp.toPx()),
                            size = Size(size.width, barH + 6.dp.toPx()),
                            cornerRadius = CornerRadius((barH + 6.dp.toPx()) / 2f, (barH + 6.dp.toPx()) / 2f)
                        )
                        drawRoundRect(
                            color = trackBg,
                            topLeft = Offset(0f, barTop),
                            size = Size(size.width, barH),
                            cornerRadius = radius
                        )

                        val gap = if (animBlockedFraction > 0.01f && animBlockedFraction < 0.99f) 3.dp.toPx() else 0f
                        val blockedW = if (summary.blockedTotalBytes > 0L) {
                            (size.width * animBlockedFraction).coerceAtLeast(18.dp.toPx()).coerceAtMost(size.width - gap)
                        } else 0f
                        val allowedStart = if (blockedW > 0f) blockedW + gap else 0f
                        val allowedW = (size.width - allowedStart).coerceAtLeast(0f)

                        if (blockedW > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        BlockedRedBright.copy(alpha = blockedAlpha),
                                        BlockedRed.copy(alpha = blockedAlpha)
                                    ),
                                    startX = 0f,
                                    endX = blockedW
                                ),
                                topLeft = Offset(0f, barTop),
                                size = Size(blockedW, barH),
                                cornerRadius = radius
                            )
                        } else {
                            // Subtle red cap indicator when 0% blocked so both semantics remain legible
                            drawRoundRect(
                                color = BlockedRed.copy(alpha = 0.55f * blockedAlpha),
                                topLeft = Offset(2.dp.toPx(), barTop + 5.dp.toPx()),
                                size = Size(4.dp.toPx(), barH - 10.dp.toPx()),
                                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                            )
                        }

                        if (allowedW > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        EmeraldPrimary.copy(alpha = allowedAlpha),
                                        EmeraldBright.copy(alpha = allowedAlpha)
                                    ),
                                    startX = allowedStart,
                                    endX = size.width
                                ),
                                topLeft = Offset(allowedStart, barTop),
                                size = Size(allowedW, barH),
                                cornerRadius = radius
                            )
                        }

                        // Subtle glass specular top glint
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                                startY = barTop,
                                endY = barTop + barH * 0.45f
                            ),
                            topLeft = Offset(0f, barTop),
                            size = Size(size.width, barH * 0.45f),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = trackRim,
                            topLeft = Offset(0f, barTop),
                            size = Size(size.width, barH),
                            cornerRadius = radius,
                            style = Stroke(width = 0.8.dp.toPx())
                        )

                        // Inline percentage labels
                        val blockedLabel = textMeasurer.measure("$blockedPct%", barValueStyle)
                        if (blockedW > blockedLabel.size.width + 14.dp.toPx()) {
                            drawText(
                                textLayoutResult = blockedLabel,
                                topLeft = Offset(
                                    x = (blockedW - blockedLabel.size.width) / 2f,
                                    y = barTop + (barH - blockedLabel.size.height) / 2f
                                )
                            )
                        }
                        val allowedText = "$allowedPct% Allowed"
                        val allowedLabel = textMeasurer.measure(
                            allowedText,
                            barValueStyle.copy(color = if (isDark) Color(0xFF062319) else Color.White)
                        )
                        if (allowedW > allowedLabel.size.width + 18.dp.toPx()) {
                            drawText(
                                textLayoutResult = allowedLabel,
                                topLeft = Offset(
                                    x = (size.width - allowedLabel.size.width - 14.dp.toPx())
                                        .coerceAtLeast(allowedStart + 8.dp.toPx()),
                                    y = barTop + (barH - allowedLabel.size.height) / 2f
                                )
                            )
                        }
                    } else {
                        // SPLIT mode: stacked Wi-Fi vs Mobile horizontal split capsules
                        val rows = listOf(
                            Triple("Wi-Fi", wifiTotal, animWifiBlockedFrac) to WifiAccent,
                            Triple("Mobile", mobileTotal, animMobileBlockedFrac) to DataAccent
                        )
                        val rowH = 26.dp.toPx()
                        val rowGap = 10.dp.toPx()
                        val labelColW = 48.dp.toPx()
                        val valueColW = 58.dp.toPx()
                        val trackLeft = labelColW
                        val trackW = (size.width - labelColW - valueColW).coerceAtLeast(40f)
                        val trackBarH = 14.dp.toPx()
                        val barRadius = CornerRadius(trackBarH / 2f, trackBarH / 2f)

                        rows.forEachIndexed { idx, (triple, accent) ->
                            val (name, rowTotal, blockedFrac) = triple
                            val rowTop = idx * (rowH + rowGap)
                            val barY = rowTop + (rowH - trackBarH) / 2f

                            val nameMeasured = textMeasurer.measure(name, splitLabelStyle.copy(color = accent))
                            drawText(
                                textLayoutResult = nameMeasured,
                                topLeft = Offset(0f, rowTop + (rowH - nameMeasured.size.height) / 2f)
                            )

                            drawRoundRect(
                                color = trackBg,
                                topLeft = Offset(trackLeft, barY),
                                size = Size(trackW, trackBarH),
                                cornerRadius = barRadius
                            )

                            if (rowTotal > 0L) {
                                val bW = (trackW * blockedFrac).coerceIn(0f, trackW)
                                if (bW > 0f) {
                                    drawRoundRect(
                                        color = BlockedRed.copy(alpha = blockedAlpha),
                                        topLeft = Offset(trackLeft, barY),
                                        size = Size(bW.coerceAtLeast(6.dp.toPx()), trackBarH),
                                        cornerRadius = barRadius
                                    )
                                }
                                val aStart = if (bW > 0f) trackLeft + bW + 2.dp.toPx() else trackLeft
                                val aW = (trackLeft + trackW - aStart).coerceAtLeast(0f)
                                if (aW > 0f) {
                                    drawRoundRect(
                                        color = accent.copy(alpha = allowedAlpha),
                                        topLeft = Offset(aStart, barY),
                                        size = Size(aW, trackBarH),
                                        cornerRadius = barRadius
                                    )
                                }
                            }

                            val valMeasured = textMeasurer.measure(formatDataBytes(rowTotal), splitLabelStyle)
                            drawText(
                                textLayoutResult = valMeasured,
                                topLeft = Offset(
                                    x = (size.width - valMeasured.size.width).coerceAtLeast(trackLeft + trackW + 4.dp.toPx()),
                                    y = rowTop + (rowH - valMeasured.size.height) / 2f
                                )
                            )
                        }
                    }
                }

                // Side-by-side clickable Blocked & Allowed glass quadrant tiles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FirewallQuadrantTile(
                        title = "Blocked",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_slash),
                        totalBytes = summary.blockedTotalBytes,
                        wifiBytes = summary.blockedWifiBytes,
                        mobileBytes = summary.blockedMobileBytes,
                        appsCount = summary.blockedAppsCount,
                        accent = BlockedRed,
                        brightAccent = BlockedRedBright,
                        isSelected = selectedCategory == UsageFilterCategory.BLOCKED,
                        isDimmed = selectedCategory == UsageFilterCategory.ALLOWED,
                        barSpec = barAnimationSpec,
                        onClick = {
                            onSelectCategory(
                                if (selectedCategory == UsageFilterCategory.BLOCKED) {
                                    UsageFilterCategory.ALL
                                } else {
                                    UsageFilterCategory.BLOCKED
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("firewall_blocked_tile")
                    )

                    FirewallQuadrantTile(
                        title = "Allowed",
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                        totalBytes = summary.allowedTotalBytes,
                        wifiBytes = summary.allowedWifiBytes,
                        mobileBytes = summary.allowedMobileBytes,
                        appsCount = summary.allowedAppsCount,
                        accent = EmeraldPrimary,
                        brightAccent = EmeraldBright,
                        isSelected = selectedCategory == UsageFilterCategory.ALLOWED,
                        isDimmed = selectedCategory == UsageFilterCategory.BLOCKED,
                        barSpec = barAnimationSpec,
                        onClick = {
                            onSelectCategory(
                                if (selectedCategory == UsageFilterCategory.ALLOWED) {
                                    UsageFilterCategory.ALL
                                } else {
                                    UsageFilterCategory.ALLOWED
                                }
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("firewall_allowed_tile")
                    )
                }
            }
        }
    }
}

@Composable
private fun FirewallQuadrantTile(
    title: String,
    icon: ImageVector,
    totalBytes: Long,
    wifiBytes: Long,
    mobileBytes: Long,
    appsCount: Int,
    accent: Color,
    brightAccent: Color,
    isSelected: Boolean,
    isDimmed: Boolean,
    barSpec: AnimationSpec<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val alphaFactor = if (isDimmed) 0.55f else 1f
    val borderAlpha = when {
        isSelected -> 0.85f
        isDark -> 0.42f
        else -> 0.36f
    }
    val fillAlpha = when {
        isSelected -> if (isDark) 0.18f else 0.16f
        else -> if (isDark) 0.09f else 0.08f
    }
    val rawWifiFrac = if (totalBytes > 0L) (wifiBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val animWifiFrac by animateFloatAsState(
        targetValue = rawWifiFrac,
        animationSpec = barSpec,
        label = "quadrant_wifi_frac_$title"
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = fillAlpha),
        border = BorderStroke(if (isSelected) 1.4.dp else 1.dp, accent.copy(alpha = borderAlpha)),
        modifier = modifier
            .graphicsLayer { alpha = alphaFactor }
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                    iconSize = 15.dp,
                    primaryColor = brightAccent,
                    secondaryColor = accent.copy(alpha = 0.55f),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = brightAccent,
                    maxLines = 1
                )
            }

            Text(
                text = formatDataBytes(totalBytes),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )

            Text(
                text = "$appsCount app${if (appsCount == 1) "" else "s"} • tap to filter",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(2.dp))

            // Slim glowing Wi-Fi (cyan) vs Mobile (violet) micro-bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
            ) {
                if (totalBytes > 0L) {
                    val safeWifi = animWifiFrac.coerceIn(0f, 1f)
                    val safeMobile = (1f - safeWifi).coerceAtLeast(0f)
                    Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                        if (safeWifi > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(safeWifi.coerceAtLeast(0.02f))
                                    .fillMaxHeight()
                                    .background(WifiAccent)
                            )
                        }
                        if (safeMobile > 0f) {
                            Box(
                                modifier = Modifier
                                    .weight(safeMobile.coerceAtLeast(0.02f))
                                    .fillMaxHeight()
                                    .background(DataAccent)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Wi-Fi ${formatDataBytes(wifiBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = WifiAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDataBytes(mobileBytes),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = DataAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
