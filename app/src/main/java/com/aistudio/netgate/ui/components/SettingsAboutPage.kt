package com.aistudio.netgate.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AppUpdateStatus
import com.aistudio.netgate.data.model.AppUpdateUiState
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WifiAccent
import io.eyram.iconsax.R as IconsaxR
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Dedicated About NetGate showcase page with animated glowing shield medallion, live update
 * status card, moved Update Channel toggle, 2x2 runtime info bento grid, and transparency rows.
 */
@Composable
internal fun AboutNetGatePage(
    context: Context,
    includeBetaUpdates: Boolean,
    onToggleIncludeBetaUpdates: (Boolean) -> Unit,
    appUpdateState: AppUpdateUiState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenChangelog: () -> Unit,
    onShareDiagnostics: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    var showLicensesDialog by remember { mutableStateOf(false) }

    val channelLabel = if (includeBetaUpdates) "Beta" else "Stable"
    val updateAccent = when (appUpdateState.status) {
        AppUpdateStatus.UPDATE_AVAILABLE -> EmeraldPrimary
        AppUpdateStatus.UP_TO_DATE -> WifiAccent
        AppUpdateStatus.ERROR -> BlockedRed
        else -> EmeraldPrimary
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_about_page"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SettingsBentoTopBar(
            title = "About NetGate",
            onBack = onBack,
            backContentDescription = "Back to Settings",
            backTestTag = "settings_about_back_button"
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Glowing Liquid Glass Shield Medallion with Orbiting Ring
        AboutShieldMedallionHero(accent = updateAccent)

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            ),
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
            modifier = Modifier.testTag("settings_app_version")
        ) {
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} • $channelLabel",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Next-Gen Local Firewall & Privacy Shield",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Live Update Status Card
        AboutUpdateStatusCard(
            context = context,
            appUpdateState = appUpdateState,
            updateAccent = updateAccent,
            onCheckForUpdates = onCheckForUpdates,
            onDownloadUpdate = onDownloadUpdate
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Update Channel (moved from Background & System)
        UpdateChannelCard(
            includeBetaUpdates = includeBetaUpdates,
            onToggleIncludeBetaUpdates = onToggleIncludeBetaUpdates
        )

        Spacer(modifier = Modifier.height(14.dp))

        // 2x2 System Info Bento Grid (live runtime values)
        val buildLabel = if (BuildConfig.DEBUG) "Debug" else "Release"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AboutInfoBentoTile(
                title = "Build",
                value = buildLabel,
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                accent = Color(0xFFB8F27C),
                modifier = Modifier.weight(1f)
            )
            AboutInfoBentoTile(
                title = "Engine",
                value = "VPN + DNS",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                accent = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AboutInfoBentoTile(
                title = "Android",
                value = "API ${Build.VERSION.SDK_INT}",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                accent = Color(0xFF7BE8A8),
                modifier = Modifier.weight(1f)
            )
            AboutInfoBentoTile(
                title = "Security",
                value = "AES-256",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick),
                accent = WifiAccent,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Support & Transparency Grouped Card
        SettingsGroupedCard {
            SettingsGroupedRow(
                title = "What’s New / Changelog",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                iconAccent = MaterialTheme.colorScheme.primary,
                onClick = onOpenChangelog,
                modifier = Modifier.testTag("settings_open_changelog_button")
            )
            SettingsGroupedDivider()
            SettingsGroupedRow(
                title = "Open Source Licenses",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_code),
                iconAccent = Color(0xFF8BE9FD),
                onClick = { showLicensesDialog = true },
                modifier = Modifier.testTag("settings_open_licenses_button")
            )
            SettingsGroupedDivider()
            SettingsGroupedRow(
                title = "Share Diagnostics",
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_share),
                iconAccent = EmeraldPrimary,
                onClick = onShareDiagnostics,
                modifier = Modifier.testTag("settings_about_share_diagnostics_button")
            )
            SettingsGroupedDivider()
            SettingsGroupedRow(
                title = stringResource(R.string.firewall_settings_github_repository),
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                iconAccent = MaterialTheme.colorScheme.secondary,
                onClick = { openAboutUrl(context, "https://github.com/RanaGzzz/NetGate") },
                modifier = Modifier.testTag("settings_github_link")
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Crafted for privacy • Local-first",
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.2.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.80f),
            textAlign = TextAlign.Center
        )

        aboutBuildIdentityText()?.let { identity ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = identity,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("settings_build_identity")
            )
        }
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
    }
}

@Composable
private fun AboutShieldMedallionHero(accent: Color) {
    val reducedMotion = LocalReducedMotion.current
    val orbitAngle: Float
    val glowPulse: Float
    if (reducedMotion) {
        orbitAngle = -18f
        glowPulse = 0.8f
    } else {
        val transition = rememberInfiniteTransition(label = "aboutShieldOrbit")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbitAngle"
        )
        val pulse by transition.animateFloat(
            initialValue = 0.62f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowPulse"
        )
        orbitAngle = angle
        glowPulse = pulse
    }

    val isDark = LocalIsDarkTheme.current
    val glyphColor = if (isDark) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.onSurface
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(164.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val rx = size.width * 0.45f
            val ry = size.height * 0.17f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = (if (isDark) 0.34f else 0.18f) * glowPulse),
                        Color(0xFF8BE9FD).copy(alpha = (if (isDark) 0.14f else 0.08f) * glowPulse),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.5f
                ),
                center = center,
                radius = size.minDimension * 0.5f
            )

            // Tilted luminous orbital ring
            rotate(degrees = -24f, pivot = center) {
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.18f),
                            accent.copy(alpha = 0.85f),
                            Color(0xFF8BE9FD).copy(alpha = 0.90f),
                            Color.White.copy(alpha = 0.25f)
                        ),
                        start = Offset(center.x - rx, center.y),
                        end = Offset(center.x + rx, center.y)
                    ),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )

                val rad = (orbitAngle * PI / 180.0)
                val dotX = center.x + (rx * cos(rad)).toFloat()
                val dotY = center.y + (ry * sin(rad)).toFloat()
                drawCircle(
                    color = Color.White.copy(alpha = 0.95f),
                    radius = 3.2.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.45f),
                    radius = 7.dp.toPx(),
                    center = Offset(dotX, dotY)
                )
            }

            // Frosted Liquid Glass Shield Emblem
            val sw = size.width * 0.48f
            val sh = size.height * 0.56f
            val top = center.y - sh / 2f
            val shieldPath = Path().apply {
                moveTo(center.x, top)
                lineTo(center.x + sw * 0.50f, top + sh * 0.16f)
                cubicTo(
                    center.x + sw * 0.50f, top + sh * 0.62f,
                    center.x + sw * 0.26f, top + sh * 0.86f,
                    center.x, top + sh
                )
                cubicTo(
                    center.x - sw * 0.26f, top + sh * 0.86f,
                    center.x - sw * 0.50f, top + sh * 0.62f,
                    center.x - sw * 0.50f, top + sh * 0.16f
                )
                close()
            }

            drawPath(
                path = shieldPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.72f),
                        accent.copy(alpha = if (isDark) 0.30f else 0.22f),
                        Color(0xFF1F3834).copy(alpha = if (isDark) 0.72f else 0.18f)
                    ),
                    startY = top,
                    endY = top + sh
                )
            )
            drawPath(
                path = shieldPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.78f),
                        accent.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.25f)
                    ),
                    startY = top,
                    endY = top + sh
                ),
                style = Stroke(width = 1.6.dp.toPx(), join = StrokeJoin.Round)
            )

            // Stylized geometric "N" glyph inside the shield
            val nw = sw * 0.38f
            val nh = sh * 0.34f
            val nLeft = center.x - nw / 2f
            val nRight = center.x + nw / 2f
            val nTop = center.y - nh / 2f + 1.dp.toPx()
            val nBottom = nTop + nh
            val nPath = Path().apply {
                moveTo(nLeft, nBottom)
                lineTo(nLeft, nTop)
                lineTo(nRight, nBottom)
                lineTo(nRight, nTop)
            }
            drawPath(
                path = nPath,
                color = glyphColor,
                style = Stroke(
                    width = 5.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
internal fun AboutUpdateStatusCard(
    context: Context,
    appUpdateState: AppUpdateUiState,
    updateAccent: Color,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenChangelog: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val headline = when (appUpdateState.status) {
        AppUpdateStatus.CHECKING -> stringResource(R.string.firewall_settings_checking)
        AppUpdateStatus.UP_TO_DATE -> stringResource(R.string.firewall_settings_up_to_date)
        AppUpdateStatus.UPDATE_AVAILABLE -> "Update available"
        AppUpdateStatus.ERROR -> stringResource(R.string.firewall_settings_check_failed)
        AppUpdateStatus.IDLE -> "Check for updates"
    }
    val subline = when {
        appUpdateState.status == AppUpdateStatus.ERROR && !appUpdateState.errorMessage.isNullOrBlank() ->
            appUpdateState.errorMessage
        appUpdateState.lastCheckedAtMs > 0L ->
            stringResource(R.string.firewall_settings_last_checked, formatAboutCheckedTime(appUpdateState.lastCheckedAtMs))
        else -> "GitHub releases • Tap Check Now"
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) {
            EmeraldPrimary.copy(alpha = 0.50f)
        } else {
            null
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(updateAccent.copy(alpha = if (isDark) 0.24f else 0.16f))
                        .border(0.9.dp, updateAccent.copy(alpha = 0.50f), CircleShape)
                ) {
                    if (appUpdateState.status == AppUpdateStatus.CHECKING) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = updateAccent
                        )
                    } else {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(
                                id = when (appUpdateState.status) {
                                    AppUpdateStatus.UPDATE_AVAILABLE -> IconsaxR.drawable.twotone_magic_star
                                    AppUpdateStatus.ERROR -> IconsaxR.drawable.twotone_warning_2
                                    else -> IconsaxR.drawable.twotone_tick_circle
                                }
                            ),
                            contentDescription = null,
                            primaryColor = updateAccent,
                            secondaryColor = updateAccent.copy(alpha = 0.5f),
                            iconSize = 20.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subline,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (appUpdateState.status == AppUpdateStatus.ERROR) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                LiquidGlassPillButton(
                    text = if (appUpdateState.status == AppUpdateStatus.CHECKING) "Checking…" else "Check Now",
                    onClick = onCheckForUpdates,
                    enabled = appUpdateState.status != AppUpdateStatus.CHECKING,
                    isPrimary = false,
                    modifier = Modifier.testTag("settings_check_updates_button")
                )
            }

            // Latest release summary & install actions when available
            appUpdateState.latestRelease?.let { release ->
                if (appUpdateState.status == AppUpdateStatus.UPDATE_AVAILABLE) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = updateAccent.copy(alpha = 0.10f),
                        border = BorderStroke(0.9.dp, updateAccent.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_latest_release_summary")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.firewall_settings_release_title,
                                        release.title,
                                        release.tagName
                                    ),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                SettingsStatusPill(
                                    label = release.tagName.ifBlank { stringResource(R.string.firewall_settings_update) },
                                    accent = updateAccent,
                                    modifier = Modifier.testTag("settings_update_status_badge")
                                )
                            }
                            val metaParts = buildList {
                                if (release.publishedAt.isNotBlank()) {
                                    add(stringResource(R.string.firewall_settings_released_on, release.publishedAt))
                                }
                                if (!release.apkName.isNullOrBlank()) {
                                    val size = if (release.apkSizeBytes > 0L) " (${formatDataBytes(release.apkSizeBytes)})" else ""
                                    add("${release.apkName}$size")
                                }
                            }
                            if (metaParts.isNotEmpty()) {
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { openAboutUrl(context, release.preferredOpenUrl) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_download_update_button")
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (!release.apkName.isNullOrBlank()) {
                                    stringResource(R.string.firewall_settings_download_apk, release.tagName)
                                } else {
                                    stringResource(R.string.firewall_settings_open_release, release.tagName)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (onOpenChangelog != null) {
                            LiquidGlassPillButton(
                                text = stringResource(R.string.firewall_settings_changelog),
                                onClick = onOpenChangelog,
                                isPrimary = false,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("settings_open_changelog_button")
                            )
                        }
                    }
                }
            }

            if (appUpdateState.canInstallDirectly) {
                Button(
                    onClick = onDownloadUpdate,
                    enabled = !appUpdateState.isDownloadingUpdate,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_download_update")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (appUpdateState.isDownloadingUpdate) {
                            stringResource(R.string.firewall_settings_downloading, appUpdateState.downloadProgress)
                        } else {
                            stringResource(R.string.firewall_settings_download_install)
                        }
                    )
                }
            }
        }
    }
}

/**
 * Update Channel control moved into About NetGate so all release & update controls live together.
 */
@Composable
private fun UpdateChannelCard(
    includeBetaUpdates: Boolean,
    onToggleIncludeBetaUpdates: (Boolean) -> Unit
) {
    val haptics = LocalNetGateHaptics.current
    val accent = if (includeBetaUpdates) MaterialTheme.colorScheme.primary else EmeraldPrimary

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (includeBetaUpdates) accent.copy(alpha = 0.38f) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_update_channel_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clickable(
                    role = Role.Switch,
                    onClick = {
                        haptics.performToggle(!includeBetaUpdates)
                        onToggleIncludeBetaUpdates(!includeBetaUpdates)
                    }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("settings_update_channel_header"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsFrostedIconOrb(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                accent = accent,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Update Channel",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SettingsStatusPill(
                        label = if (includeBetaUpdates) "Beta" else "Stable",
                        accent = accent
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (includeBetaUpdates) {
                        "Includes pre-release beta builds from GitHub"
                    } else {
                        "Stable releases only"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            NetGateSwitch(
                checked = includeBetaUpdates,
                onCheckedChange = { next ->
                    haptics.performToggle(next)
                    onToggleIncludeBetaUpdates(next)
                },
                compact = true,
                modifier = Modifier.testTag("settings_update_channel_switch")
            )
        }
    }
}

@Composable
private fun AboutInfoBentoTile(
    title: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        enableBackdropBlur = true,
        modifier = modifier.heightIn(min = 76.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SettingsFrostedIconOrb(
                icon = icon,
                accent = accent,
                size = 38.dp,
                iconSize = 19.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    val licenses = remember {
        listOf(
            "Jetpack Compose & Material 3" to "Apache License 2.0",
            "AndroidX (Core, Lifecycle, Biometric, Room, Work, DataStore)" to "Apache License 2.0",
            "Kotlin Coroutines" to "Apache License 2.0",
            "WireGuard Android Tunnel" to "Apache License 2.0",
            "OpenVPN Protocol Library" to "GPL-2.0 / Apache",
            "OkHttp" to "Apache License 2.0",
            "Fletchmckee Liquid Glass" to "Apache License 2.0",
            "ZXing Core" to "Apache License 2.0",
            "Iconsax Android" to "MIT License"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Open Source Licenses",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                licenses.forEachIndexed { index, (name, license) ->
                    Column {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = license,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index < licenses.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

internal fun openAboutUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun formatAboutCheckedTime(millis: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}

private fun aboutBuildIdentityText(): String? {
    val sha = BuildConfig.GIT_COMMIT_SHA.trim()
    val timestamp = BuildConfig.BUILD_TIMESTAMP.trim()
    val parts = buildList {
        if (sha.isNotEmpty()) add("commit ${sha.take(7)}")
        if (timestamp.length >= 16) add("built ${timestamp.substring(0, 16).replace('T', ' ')} UTC")
    }
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
}
