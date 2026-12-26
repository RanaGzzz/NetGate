package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import com.aistudio.netgate.R
import androidx.compose.ui.res.stringResource
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.AppCountdownTimer
import com.aistudio.netgate.data.model.AppUsageBreakdownItem
import com.aistudio.netgate.data.model.ManagedApp
import com.aistudio.netgate.data.model.TimerTargetNetwork
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress

private val PRESET_MINUTES = listOf(5, 15, 30, 60, 120)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDetailBottomSheet(
    app: ManagedApp,
    activeNetworkType: ActiveNetworkType,
    isFirewallActive: Boolean,
    nowMillis: Long,
    usage: AppUsageBreakdownItem? = null,
    loadIcon: suspend (String) -> ImageBitmap?,
    onUpdateRule: (blockWifi: Boolean, blockMobileData: Boolean) -> Unit,
    onScheduleTimer: (durationMinutes: Int, target: TimerTargetNetwork) -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = loadIcon(app.packageName)
    }

    val isBlockedActive = isFirewallActive && app.isBlockedOn(activeNetworkType)
    val sheetAccent = when {
        isBlockedActive -> BlockedRed
        !isFirewallActive -> WarningAmber
        else -> WifiAccent
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer(accentColor = sheetAccent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp)
                    .testTag("app_detail_sheet")
            ) {
                FrostedSheetDragHandle(sheetState = sheetState)

                // App Identity Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f),
                        border = BorderStroke(
                            1.dp,
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.42f else 0.90f),
                                    sheetAccent.copy(alpha = 0.45f)
                                )
                            )
                        ),
                        modifier = Modifier.size(54.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (iconBitmap != null) {
                                Image(
                                    bitmap = iconBitmap!!,
                                    contentDescription = "${app.appName} icon",
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                                    contentDescription = "${app.appName} icon",
                                    primaryColor = sheetAccent,
                                    secondaryColor = sheetAccent.copy(alpha = 0.45f),
                                    iconSize = 28.dp
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.appName,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = app.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Firewall Status Pill
                val liveStatus = when {
                    !isFirewallActive -> "Firewall is paused — rules & timers will apply once active"
                    app.isBlockedOn(activeNetworkType) -> "Currently blocked on active network"
                    else -> "Currently allowed on active network"
                }
                FrostedSurface(
                    shape = RoundedCornerShape(16.dp),
                    borderAccent = sheetAccent.copy(alpha = 0.38f),
                    tintColor = sheetAccent.copy(alpha = 0.10f),
                    pressFeedback = false,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(sheetAccent)
                        )
                        Text(
                            text = liveStatus,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Peek-First Side-by-Side Bento Toggle Cards for Wi-Fi & Mobile Data
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoRuleToggleCard(
                        title = "Disable Wi-Fi",
                        subtitle = if (app.blockWifi) "Blocked on Wi-Fi" else "Wi-Fi allowed",
                        checked = app.blockWifi,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                        accent = if (app.blockWifi) BlockedRed else WifiAccent,
                        onCheckedChange = { blocked -> onUpdateRule(blocked, app.blockMobileData) },
                        testTag = "detail_block_wifi_switch",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    BentoRuleToggleCard(
                        title = "Disable Mobile Data",
                        subtitle = if (app.blockMobileData) "Blocked on 4G/5G" else "Cellular allowed",
                        checked = app.blockMobileData,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                        accent = if (app.blockMobileData) BlockedRed else DataAccent,
                        onCheckedChange = { blocked -> onUpdateRule(app.blockWifi, blocked) },
                        testTag = "detail_block_data_switch",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                if (usage != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    AppUsageSummaryCard(usage)
                }

                Spacer(modifier = Modifier.height(12.dp))

                AutoDisableTimerCard(
                    activeTimer = app.activeTimer,
                    nowMillis = nowMillis,
                    onScheduleTimer = onScheduleTimer,
                    onCancelTimer = onCancelTimer
                )

                Spacer(modifier = Modifier.height(14.dp))

                LiquidGlassPillButton(
                    text = stringResource(R.string.open_system_app_info),
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                    accent = WifiAccent,
                    isPrimary = false,
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", app.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_system_app_info_button")
                )
            }
        }
    }
}

@Composable
private fun BentoRuleToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    icon: ImageVector,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val reducedMotion = com.aistudio.netgate.ui.theme.LocalReducedMotion.current
    val colorSpec = if (reducedMotion) snap<Color>() else tween<Color>(durationMillis = 260)
    val animatedAccent by animateColorAsState(accent, colorSpec, label = "bentoToggleAccent")
    val animatedTint by animateColorAsState(
        accent.copy(alpha = if (checked) 0.16f else 0.10f),
        colorSpec,
        label = "bentoToggleTint"
    )
    val animatedBorder by animateColorAsState(
        accent.copy(alpha = if (checked) 0.62f else 0.36f),
        colorSpec,
        label = "bentoToggleBorder"
    )
    val pulseScale = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (!reducedMotion) {
            pulseScale.snapTo(0.97f)
            pulseScale.animateTo(1f, spring(dampingRatio = 0.60f, stiffness = 420f))
        } else {
            pulseScale.snapTo(1f)
        }
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        tintColor = animatedTint,
        borderAccent = animatedBorder,
        glowAccent = animatedAccent,
        pressFeedback = false,
        modifier = modifier.graphicsLayer {
            scaleX = pulseScale.value
            scaleY = pulseScale.value
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassIconOrb(
                    icon = icon,
                    contentDescription = null,
                    accent = animatedAccent,
                    size = 36.dp,
                    iconSize = 18.dp,
                    glowEnabled = checked
                )
                NetGateSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    compact = true,
                    modifier = Modifier.testTag(testTag)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = animatedAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AutoDisableTimerCard(
    activeTimer: AppCountdownTimer?,
    nowMillis: Long,
    onScheduleTimer: (durationMinutes: Int, target: TimerTargetNetwork) -> Unit,
    onCancelTimer: () -> Unit
) {
    var selectedTarget by rememberSaveable { mutableStateOf(TimerTargetNetwork.BOTH) }
    var selectedMinutes by rememberSaveable { mutableIntStateOf(15) }
    val timerAccent = if (activeTimer != null) WarningAmber else EmeraldPrimary

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = if (activeTimer != null) WarningAmber.copy(alpha = 0.65f) else WifiAccent.copy(alpha = 0.30f),
        tintColor = if (activeTimer != null) WarningAmber.copy(alpha = 0.12f) else null,
        glowAccent = if (activeTimer != null) WarningAmber else null,
        pressFeedback = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_timer_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = timerAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, timerAccent.copy(alpha = 0.40f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val hasActiveTimer = activeTimer != null
                        val animationPolicy = LocalAnimationPolicy.current
                        val progress = rememberLifecycleMotionProgress(
                            active = animationPolicy.infiniteAnimationsEnabled,
                            durationMillis = if (hasActiveTimer) 1000 else 3000,
                            label = "auto_disable_timer_icon"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val radius = size.minDimension / 2f * 0.64f
                            if (hasActiveTimer) {
                                val remaining = if (activeTimer!!.durationMillis > 0L) {
                                    (activeTimer.remainingMillis(nowMillis).toFloat() / activeTimer.durationMillis.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                drawArc(
                                    color = WarningAmber.copy(alpha = 0.85f),
                                    startAngle = -90f,
                                    sweepAngle = 360f * remaining,
                                    useCenter = false,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f)
                                )
                            } else {
                                val pulse = 0.25f + 0.15f * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                                drawCircle(
                                    color = timerAccent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                    radius = radius * 0.55f,
                                    center = center,
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                )
                            }
                        }
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                            contentDescription = null,
                            iconSize = 18.dp,
                            primaryColor = timerAccent,
                            secondaryColor = timerAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Disable Countdown Timer",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (activeTimer != null) {
                            "Blocking ${activeTimer.targetLabel()} when timer finishes"
                        } else {
                            "Automatically disable Wi-Fi / Mobile Data at 00:00"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (activeTimer != null) {
                val remaining = activeTimer.remainingMillis(nowMillis)
                val progress = if (activeTimer.durationMillis > 0L) {
                    (remaining.toFloat() / activeTimer.durationMillis.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = formatCountdownTimer(remaining),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = WarningAmber,
                            modifier = Modifier.testTag("active_timer_countdown_text")
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        if (LocalRawThemeStyle.current.isQuantumPrism) {
                            NetGateLinearProgressIndicator(
                                progress = progress,
                                height = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(
                                progress = { progress },
                                color = WarningAmber,
                                trackColor = WarningAmber.copy(alpha = 0.2f),
                                strokeCap = StrokeCap.Round,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onCancelTimer,
                    shape = CircleShape,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = BlockedRed
                    ),
                    border = BorderStroke(1.dp, BlockedRed.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cancel_app_timer_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Cancel Countdown")
                }
            } else {
                Text(
                    text = "Network to disable at 00:00",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                val timerTargets = TimerTargetNetwork.entries
                GlassTabs(
                    items = timerTargets.map { target ->
                        GlassTabItem(
                            label = target.label,
                            testTag = "timer_target_${target.name.lowercase()}"
                        )
                    },
                    selectedIndex = timerTargets.indexOf(selectedTarget),
                    onSelect = { index -> selectedTarget = timerTargets[index] },
                    variant = GlassTabVariant.TOP_SEGMENTED,
                    forceEqualWidth = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Countdown Duration",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                GlassChipFlowGroup(
                    items = PRESET_MINUTES.map { mins ->
                        val label = if (mins >= 60) "${mins / 60}h" else "${mins}m"
                        GlassTabItem(
                            label = label,
                            testTag = "timer_preset_${mins}m"
                        )
                    },
                    selectedIndex = PRESET_MINUTES.indexOf(selectedMinutes).takeIf { it >= 0 },
                    onSelect = { index -> selectedMinutes = PRESET_MINUTES[index] },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val step = if (selectedMinutes > 15) 5 else 1
                            selectedMinutes = (selectedMinutes - step).coerceAtLeast(1)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_decrease_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = "Decrease countdown minutes"
                        )
                    }

                    Text(
                        text = "$selectedMinutes min${if (selectedMinutes == 1) "" else "s"}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("timer_selected_minutes_text")
                    )

                    IconButton(
                        onClick = {
                            val step = if (selectedMinutes >= 15) 5 else 1
                            selectedMinutes = (selectedMinutes + step).coerceAtMost(480)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("timer_increase_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_add),
                            contentDescription = "Increase countdown minutes"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LiquidGlassPillButton(
                    text = "Start ${selectedMinutes}m Countdown",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                    accent = WifiAccent,
                    isPrimary = true,
                    onClick = { onScheduleTimer(selectedMinutes, selectedTarget) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("start_app_timer_button")
                )
            }
        }
    }
}

@Composable
private fun AppUsageSummaryCard(usage: AppUsageBreakdownItem) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = WifiAccent.copy(alpha = 0.28f),
        pressFeedback = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_detail_usage_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Measured data usage",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LiquidGlassBentoTile(
                    label = "Wi-Fi",
                    value = "↓ ${formatDataBytes(usage.wifiRxBytes)}",
                    subtitle = "↑ ${formatDataBytes(usage.wifiTxBytes)}",
                    accent = WifiAccent,
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassBentoTile(
                    label = "Mobile",
                    value = "↓ ${formatDataBytes(usage.mobileRxBytes)}",
                    subtitle = "↑ ${formatDataBytes(usage.mobileTxBytes)}",
                    accent = DataAccent,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = "Android reports per-UID totals through NetworkStatsManager. Apps sharing a UID are counted once, and traffic carried inside a VPN tunnel may be attributed to the VPN rather than the app.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
