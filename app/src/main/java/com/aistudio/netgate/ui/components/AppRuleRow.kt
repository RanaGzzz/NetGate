package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraIceCyan
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.AuroraVioletGlow
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.auroraPillGlow
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.ui.theme.rememberIconAccent
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep

import androidx.compose.foundation.border
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.draw.scale
import com.aistudio.netgate.data.model.AppCountdownTimer
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRuleRow(
    app: ManagedApp,
    usageToday: (String) -> com.aistudio.netgate.data.model.AppUsageToday? = { null },
    activeNetworkType: ActiveNetworkType,
    isFirewallActive: Boolean,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
    clockMillisFlow: StateFlow<Long>? = null,
    loadIcon: suspend (String) -> ImageBitmap?,
    cachedIcon: (String) -> ImageBitmap? = { null },
    onToggleWifi: () -> Unit,
    onToggleData: () -> Unit,
    onRowClick: () -> Unit,
    onRowLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isFeatured: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val initialCached = remember(app.packageName) { cachedIcon(app.packageName) }
    val iconBitmap by produceState<ImageBitmap?>(initialValue = initialCached, key1 = app.packageName) {
        if (value == null) {
            value = loadIcon(app.packageName)
        }
    }

    val isBlockedRightNow = isFirewallActive && app.isBlockedOn(activeNetworkType)
    val activeTimer = app.activeTimer
    val redAccent = BlockedRed
    // The app's own accent: dominant colour of its icon (falls back to the theme accent).
    val greenAccent = rememberIconAccent(iconBitmap) ?: MaterialTheme.colorScheme.primary

    val borderBrushOverride: Brush? = remember(
        isAurora,
        isSelected,
        activeTimer,
        app.blockWifi,
        app.blockMobileData,
        isDark
    ) {
        when {
            isAurora -> null
            isSelected -> null
            activeTimer != null -> null
            app.blockWifi && app.blockMobileData -> {
                // Both blocked: red accent on both left and right edges
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.90f),
                        redAccent.copy(alpha = if (isDark) 0.30f else 0.35f),
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.90f)
                    )
                )
            }
            app.blockWifi -> {
                // Wi-Fi blocked: red accent starts from the right
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.10f else 0.08f),
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.92f)
                    )
                )
            }
            app.blockMobileData -> {
                // Data blocked: red accent starts from the left
                Brush.horizontalGradient(
                    colors = listOf(
                        redAccent.copy(alpha = if (isDark) 0.85f else 0.92f),
                        redAccent.copy(alpha = if (isDark) 0.10f else 0.08f)
                    )
                )
            }
            else -> {
                // Allowed / whitelisted: green color accent in the same style
                Brush.horizontalGradient(
                    colors = listOf(
                        greenAccent.copy(alpha = if (isDark) 0.70f else 0.80f),
                        greenAccent.copy(alpha = if (isDark) 0.28f else 0.35f)
                    )
                )
            }
        }
    }

    val borderAccent = when {
        isAurora -> null
        isSelected -> MaterialTheme.colorScheme.primary
        activeTimer != null -> WarningAmber
        app.isFullyBlocked -> redAccent
        app.isAnyBlocked -> redAccent
        else -> greenAccent
    }
    val glassTint = when {
        isAurora && isSelected -> AuroraVioletGlow.copy(alpha = if (isDark) 0.22f else 0.14f)
        isAurora -> null
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        app.isFullyBlocked -> redAccent.copy(alpha = if (isDark) 0.08f else 0.05f)
        app.isAnyBlocked -> redAccent.copy(alpha = if (isDark) 0.05f else 0.03f)
        else -> greenAccent.copy(alpha = if (isDark) 0.05f else 0.03f)
    }

    val rowShape = RoundedCornerShape(if (isAurora) 26.dp else 20.dp)
    val rowInteraction = remember { MutableInteractionSource() }

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    isAurora && isSelected -> Modifier.auroraConicRim(
                        shape = rowShape,
                        variant = AuroraRimVariant.FEATURED_CARD,
                        strokeWidth = 1.6.dp,
                        primaryOverride = AuroraVioletGlow
                    )
                    isAurora && isFeatured && !isSelectionMode -> Modifier.auroraConicRim(
                        shape = rowShape,
                        variant = AuroraRimVariant.FEATURED_CARD,
                        strokeWidth = 1.5.dp
                    )
                    isAurora -> Modifier.auroraSheenBorder(
                        shape = rowShape,
                        strokeWidth = 1.dp
                    )
                    else -> Modifier
                }
            )
            .clip(rowShape)
            .combinedClickable(
                interactionSource = rowInteraction,
                indication = ripple(),
                onClick = onRowClick,
                onLongClick = onRowLongClick
            )
            .testTag("app_row_${app.packageName}"),
        shape = rowShape,
        tintColor = glassTint,
        borderAccent = borderAccent,
        borderBrushOverride = borderBrushOverride,
        pressFeedback = true,
        enableBackdropBlur = true,
        publishDiagnostics = false,
        glowAccent = if (isSelected && !isAurora) MaterialTheme.colorScheme.primary else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconShape = RoundedCornerShape(if (isAurora) 14.dp else 12.dp)
            Box(
                modifier = Modifier
                    .size(if (isAurora) 48.dp else 44.dp)
                    .clip(iconShape)
                    .then(
                        if (isAurora) {
                            Modifier
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = if (isDark) {
                                            listOf(Color(0xFF3A3D52), Color(0xFF1B1C28))
                                        } else {
                                            listOf(Color.White, Color(0xFFE6EAF5))
                                        }
                                    )
                                )
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = if (isDark) 0.20f else 0.85f),
                                    iconShape
                                )
                        } else {
                            Modifier.background(
                                if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.8f)
                            )
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (iconBitmap != null) {
                    Image(
                        bitmap = iconBitmap!!,
                        contentDescription = "${app.appName} icon",
                        modifier = Modifier.size(38.dp)
                    )
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                        contentDescription = "${app.appName} icon",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isSystemApp) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
                        ) {
                            Text(
                                text = "SYS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val statusText = when {
                    app.isFullyBlocked -> "Wi-Fi & Data blocked"
                    app.blockWifi -> "Wi-Fi blocked • Data allowed"
                    app.blockMobileData -> "Wi-Fi allowed • Data blocked"
                    else -> "Full network access"
                }
                val usage = usageToday(app.packageName)
                val usageTotal = (usage?.wifiBytes ?: 0L) + (usage?.mobileBytes ?: 0L)
                val statusWithUsage = if (usage != null && usageTotal > 0L) {
                    "$statusText • ${stringResource(R.string.appusage_today, com.aistudio.netgate.data.model.formatDataBytes(usageTotal))}"
                } else {
                    statusText
                }
                val statusColor = when {
                    isAurora && (isBlockedRightNow || app.isFullyBlocked) ->
                        if (isDark) AuroraCoralBlocked else BlockedRed
                    isAurora && app.isAnyBlocked ->
                        if (isDark) Color(0xFFFFB4C4) else Color(0xFFC8287C)
                    isAurora ->
                        if (isDark) AuroraIceCyan else MaterialTheme.colorScheme.primary
                    isBlockedRightNow -> MaterialTheme.colorScheme.error
                    app.isAnyBlocked -> MaterialTheme.colorScheme.onSurface
                    else -> greenAccent
                }

                Text(
                    text = statusWithUsage,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (activeTimer != null) {
                    AppTimerBadge(
                        packageName = app.packageName,
                        activeTimer = activeTimer,
                        fallbackNowMillis = nowMillis,
                        clockMillisFlow = clockMillisFlow
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (isSelectionMode) {
                val selectionLabel = stringResource(
                    if (isSelected) R.string.cd_deselect_app else R.string.cd_select_app,
                    app.appName
                )
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onRowClick() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = selectionLabel }
                        .testTag("app_select_checkbox_${app.packageName}")
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val wifiActiveColor = if (isDark) WifiAccent else WifiAccentDeep
                    NetworkRuleToggleButton(
                        isBlocked = app.blockWifi,
                        label = "Wi-Fi",
                        contentDescription = if (app.blockWifi) {
                            "Unblock Wi-Fi for ${app.appName}"
                        } else {
                            "Block Wi-Fi for ${app.appName}"
                        },
                        onClick = onToggleWifi,
                        testTag = "wifi_toggle_${app.packageName}",
                        activeAccent = wifiActiveColor,
                        auroraActiveAccent = wifiActiveColor
                    )
                    NetworkRuleToggleButton(
                        isBlocked = app.blockMobileData,
                        label = "Data",
                        contentDescription = if (app.blockMobileData) {
                            "Unblock Mobile Data for ${app.appName}"
                        } else {
                            "Block Mobile Data for ${app.appName}"
                        },
                        onClick = onToggleData,
                        testTag = "data_toggle_${app.packageName}"
                    )
                }
            }
        }
    }
}

@Composable
private fun AppTimerBadge(
    packageName: String,
    activeTimer: AppCountdownTimer,
    fallbackNowMillis: Long,
    clockMillisFlow: StateFlow<Long>?
) {
    val nowMillis = clockMillisFlow?.collectAsStateWithLifecycle()?.value ?: fallbackNowMillis
    val remaining = activeTimer.remainingMillis(nowMillis)
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = WarningAmber.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.45f)),
        modifier = Modifier
            .padding(top = 4.dp)
            .testTag("app_timer_badge_$packageName")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                contentDescription = null,
                iconSize = 13.dp,
                primaryColor = WarningAmber, secondaryColor = WarningAmber.copy(alpha = 0.5f),
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "${formatCountdownTimer(remaining)} → ${activeTimer.targetLabel()} Off",
                style = MaterialTheme.typography.labelSmall,
                color = WarningAmber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NetworkRuleToggleButton(
    isBlocked: Boolean,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    activeAccent: Color = EmeraldPrimary,
    auroraActiveAccent: Color = AuroraTealAccent
) {
    // High-contrast states: label always uses the normal text colour (never tint-on-tint);
    // the state is carried by a status dot, a tinted fill/border and a strike-through when blocked.
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val stateColor = when {
        isAurora && !isBlocked -> auroraActiveAccent
        isAurora && isBlocked -> AuroraCoralBlocked
        !isBlocked -> activeAccent
        else -> BlockedRed
    }
    val containerColor = when {
        isAurora && isDark -> Color(0xFF232538).copy(alpha = if (!isBlocked) 0.62f else 0.52f)
        isAurora -> Color.White.copy(alpha = if (!isBlocked) 0.84f else 0.72f)
        else -> stateColor.copy(alpha = if (isDark) 0.22f else 0.14f)
    }
    val contentColor = if (isAurora) {
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (!isBlocked) 1f else 0.86f)
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = if (!isBlocked) 1f else 0.78f)
    }
    val borderColor = if (isAurora) {
        Color.White.copy(alpha = if (isDark) 0.16f else 0.75f)
    } else {
        stateColor.copy(alpha = 0.70f)
    }
    val pillShape = if (isAurora) CircleShape else RoundedCornerShape(10.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(pillShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                role = Role.Switch,
                onClick = onClick
            )
            .semantics { this.contentDescription = contentDescription }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .height(if (isAurora) 38.dp else 34.dp)
                .then(
                    if (isAurora && !isBlocked) {
                        Modifier.auroraPillGlow(shape = pillShape, enabled = true, accentColor = auroraActiveAccent)
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (isAurora) {
                        Modifier.auroraGlassDispersion(
                            shape = pillShape,
                            topSpecularAlpha = 0.44f,
                            cyanEdgeAlpha = 0.30f,
                            pinkEdgeAlpha = 0.30f
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(pillShape)
                .background(containerColor)
                .border(1.dp, borderColor, pillShape)
                .padding(horizontal = 10.dp)
        ) {
            if (isAurora) {
                AuroraGlowingDot(
                    color = stateColor,
                    dotSize = 8.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(stateColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isAurora) FontWeight.Medium else FontWeight.SemiBold,
                    textDecoration = if (!isAurora && isBlocked) TextDecoration.LineThrough else TextDecoration.None
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}
