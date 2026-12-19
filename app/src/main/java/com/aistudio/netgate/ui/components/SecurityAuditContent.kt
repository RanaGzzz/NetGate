package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveSocketInfo
import com.aistudio.netgate.data.model.DeviceSecurityAuditReport
import com.aistudio.netgate.data.model.SecurityAuditAction
import com.aistudio.netgate.data.model.SecurityAuditCheckItem
import com.aistudio.netgate.data.model.SecurityAuditStatus
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WarningAmber
import java.text.DateFormat
import java.util.Date

@Composable
fun SecurityAuditContent(
    report: DeviceSecurityAuditReport,
    flaggedSitesCount: Int,
    onRunAudit: () -> Unit,
    onSecurityAction: (SecurityAuditAction) -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val heroAccent = when (report.overallStatus) {
        SecurityAuditStatus.SECURE -> EmeraldPrimary
        SecurityAuditStatus.NOTICE -> WarningAmber
        SecurityAuditStatus.WARNING -> BlockedRed
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .align(Alignment.TopCenter)
                .testTag("security_audit_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 6.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "security_hero_card") {
                FrostedSurface(
                    shape = RoundedCornerShape(24.dp),
                    borderAccent = heroAccent.copy(alpha = 0.6f),
                    tintColor = heroAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("security_audit_hero_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = heroAccent.copy(alpha = 0.2f),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        val heroPolicy = LocalAnimationPolicy.current
                                        val heroProgress = rememberLifecycleMotionProgress(
                                            active = heroPolicy.infiniteAnimationsEnabled,
                                            durationMillis = when (report.overallStatus) {
                                                SecurityAuditStatus.WARNING -> 1200
                                                SecurityAuditStatus.NOTICE -> 2000
                                                SecurityAuditStatus.SECURE -> 3000
                                            },
                                            label = "security_audit_hero_icon"
                                        ).value
                                        IconsaxTwoToneIcon(
                                            imageVector = when (report.overallStatus) {
                                                SecurityAuditStatus.SECURE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_verify)
                                                SecurityAuditStatus.NOTICE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
                                                SecurityAuditStatus.WARNING -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
                                            },
                                            contentDescription = report.verdictLabel,
                iconSize = 24.dp,
                                            primaryColor = heroAccent, secondaryColor = heroAccent.copy(alpha = 0.5f),
                                            modifier = Modifier
                                                .size(24.dp)
                                                .drawWithContent {
                                                    val center = Offset(size.width / 2f, size.height / 2f)
                                                    val radius = size.minDimension * 0.72f
                                                    // Verdict scan: a rotating wedge sweeps around the icon, faster for warnings.
                                                    val sweepStart = heroProgress * 360f
                                                    val sweep = when (report.overallStatus) {
                                                        SecurityAuditStatus.WARNING -> 95f
                                                        SecurityAuditStatus.NOTICE -> 70f
                                                        SecurityAuditStatus.SECURE -> 40f
                                                    }
                                                    drawArc(
                                                        color = heroAccent.copy(alpha = 0.90f),
                                                        startAngle = sweepStart,
                                                        sweepAngle = sweep,
                                                        useCenter = false,
                                                        topLeft = Offset(center.x - radius, center.y - radius),
                                                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                                                        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                                                    )
                                                    if (report.isScanning) {
                                                        val angle = (heroProgress * 2f * Math.PI).toFloat()
                                                        drawCircle(
                                                            color = heroAccent.copy(alpha = 0.9f),
                                                            radius = 1.8.dp.toPx(),
                                                            center = Offset(
                                                                center.x + radius * kotlin.math.cos(angle),
                                                                center.y + radius * kotlin.math.sin(angle)
                                                            )
                                                        )
                                                    }
                                                    drawContent()
                                                }
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = report.verdictLabel,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (report.lastScannedAt > 0L) {
                                            val timeText = DateFormat.getTimeInstance(DateFormat.SHORT)
                                                .format(Date(report.lastScannedAt))
                                            "Last audited at $timeText"
                                        } else {
                                            "Intrusion & Remote Access Audit"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = heroAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, heroAccent.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "${report.securityScore}",
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = heroAccent
                                    )
                                    Text(
                                        text = "SCORE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = heroAccent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = report.summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = (if (flaggedSitesCount > 0) BlockedRed else EmeraldPrimary).copy(alpha = 0.12f),
                                border = BorderStroke(
                                    1.dp,
                                    (if (flaggedSitesCount > 0) BlockedRed else EmeraldPrimary).copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "$flaggedSitesCount suspicious endpoint${if (flaggedSitesCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (flaggedSitesCount > 0) BlockedRed else EmeraldPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${report.checks.size} security checks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        if (report.isScanning) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = onRunAudit,
                            enabled = !report.isScanning,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = heroAccent,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_security_audit_button")
                        ) {
                            Icon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (report.isScanning) "Scanning Device…" else "Scan Device Now")
                        }
                    }
                }
            }

            if (report.checks.isNotEmpty()) {
                item(key = "checks_header") {
                    Text(
                        text = "System & Intrusion Checks",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                items(
                    items = report.checks,
                    key = { it.id }
                ) { check ->
                    SecurityCheckCard(
                        item = check,
                        onAction = onSecurityAction
                    )
                }
            }

            if (report.activeSockets.isNotEmpty()) {
                item(key = "sockets_header") {
                    Text(
                        text = "Kernel Active & Listening Sockets (${report.activeSockets.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(
                    items = report.activeSockets.take(30),
                    key = { "${it.protocol}_${it.localAddress}_${it.localPort}_${it.remoteAddress}_${it.remotePort}_${it.uid}" }
                ) { socket ->
                    ActiveSocketRowCard(socket = socket)
                }
            }
        }
    }
}

@Composable
private fun SecurityCheckCard(
    item: SecurityAuditCheckItem,
    onAction: (SecurityAuditAction) -> Unit
) {
    val accent = when (item.status) {
        SecurityAuditStatus.SECURE -> EmeraldPrimary
        SecurityAuditStatus.NOTICE -> WarningAmber
        SecurityAuditStatus.WARNING -> BlockedRed
    }
    val icon = when (item.status) {
        SecurityAuditStatus.SECURE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
        SecurityAuditStatus.NOTICE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
        SecurityAuditStatus.WARNING -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_warning_2)
    }

    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        borderAccent = when (item.status) {
            SecurityAuditStatus.WARNING -> BlockedRed.copy(alpha = 0.55f)
            SecurityAuditStatus.NOTICE -> WarningAmber.copy(alpha = 0.45f)
            SecurityAuditStatus.SECURE -> null
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("security_check_${item.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(22.dp)) {
                    val checkPolicy = LocalAnimationPolicy.current
                    val checkProgress = rememberLifecycleMotionProgress(
                        active = checkPolicy.infiniteAnimationsEnabled,
                        durationMillis = when (item.status) {
                            SecurityAuditStatus.WARNING -> 1200
                            SecurityAuditStatus.NOTICE -> 2000
                            SecurityAuditStatus.SECURE -> 3000
                        },
                        label = "security_check_icon"
                    ).value
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension / 2f * 0.85f
                        // Status ring stays static as a shape; a moving sweep and marker show the check state.
                        drawCircle(
                            color = accent.copy(alpha = 0.30f),
                            radius = radius,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.3.dp.toPx())
                        )
                        val sweep = when (item.status) {
                            SecurityAuditStatus.WARNING -> 100f
                            SecurityAuditStatus.NOTICE -> 75f
                            SecurityAuditStatus.SECURE -> 50f
                        }
                        drawArc(
                            color = accent.copy(alpha = 0.95f),
                            startAngle = checkProgress * 360f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - radius, center.y - radius),
                            size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    IconsaxTwoToneIcon(
                        imageVector = icon,
                        contentDescription = item.status.name,
                iconSize = 22.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = accent
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (item.actionLabel != null && item.actionType != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onAction(item.actionType) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = accent),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("audit_action_${item.id}")
                ) {
                    Text(item.actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ActiveSocketRowCard(socket: ActiveSocketInfo) {
    val accent = if (socket.isSuspicious) BlockedRed else EmeraldPrimary
    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = if (socket.isSuspicious) BlockedRed.copy(alpha = 0.55f) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
                val socketPolicy = LocalAnimationPolicy.current
                val socketProgress = rememberLifecycleMotionProgress(
                    active = socketPolicy.infiniteAnimationsEnabled,
                    durationMillis = when {
                        socket.isSuspicious -> 900
                        socket.isListening -> 2200
                        else -> 1500
                    },
                    label = "active_socket_orbit"
                ).value
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_devices),
                    contentDescription = null,
                iconSize = 20.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val orbitRadius = size.minDimension * 0.40f
                    val headAngle = socketProgress * 2f * kotlin.math.PI.toFloat()
                    val tailAngle = headAngle - 1.15f
                    val head = Offset(
                        center.x + orbitRadius * kotlin.math.cos(headAngle),
                        center.y + orbitRadius * kotlin.math.sin(headAngle)
                    )
                    val tail = Offset(
                        center.x + orbitRadius * kotlin.math.cos(tailAngle),
                        center.y + orbitRadius * kotlin.math.sin(tailAngle)
                    )
                    drawLine(
                        color = accent.copy(alpha = if (socket.isSuspicious) 0.95f else 0.85f),
                        start = tail,
                        end = head,
                        strokeWidth = 1.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = accent,
                        radius = 2.0.dp.toPx(),
                        center = head
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = socket.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${socket.protocol} • ${socket.stateLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                Text(
                    text = if (socket.isListening) {
                        "Listening on ${socket.localAddress}:${socket.localPort}"
                    } else {
                        "${socket.countryFlag} ${socket.remoteAddress}:${socket.remotePort} (${socket.countryName})"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = socket.reason,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (socket.isSuspicious) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
