package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.NotificationBellState
import com.aistudio.netgate.data.model.formatNotificationBadgeCount
import com.aistudio.netgate.data.model.resolveNotificationBellState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import io.eyram.iconsax.R as IconsaxR
import kotlinx.coroutines.delay

/**
 * Global toolbar notification bell using NetGate's Iconsax Two Tone icon language.
 *
 * Visual states:
 * - No unread: neutral bell.
 * - Unread: theme accent tint + compact badge count (capped at 99+).
 * - Critical unread: noticeable red indicator without aggressive continuous flashing.
 */
@Composable
fun NotificationBellButton(
    unreadCount: Int,
    unreadCriticalCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val bellState = resolveNotificationBellState(unreadCount, unreadCriticalCount)
    val badgeText = formatNotificationBadgeCount(unreadCount)

    val criticalColor = if (isDark) BlockedRed else MaterialTheme.colorScheme.error
    val targetIconPrimary by animateColorAsState(
        targetValue = when (bellState) {
            NotificationBellState.CRITICAL -> criticalColor
            NotificationBellState.UNREAD -> MaterialTheme.colorScheme.primary
            NotificationBellState.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "notification_bell_tint"
    )
    val badgeColor = when (bellState) {
        NotificationBellState.CRITICAL -> criticalColor
        NotificationBellState.UNREAD -> MaterialTheme.colorScheme.primary
        NotificationBellState.NEUTRAL -> Color.Transparent
    }
    val badgeContentColor = when (bellState) {
        NotificationBellState.CRITICAL -> Color.White
        NotificationBellState.UNREAD -> MaterialTheme.colorScheme.onPrimary
        NotificationBellState.NEUTRAL -> Color.Transparent
    }

    var pulseActive by remember { mutableStateOf(false) }
    LaunchedEffect(unreadCount, unreadCriticalCount) {
        if (unreadCount > 0 && !reducedMotion) {
            pulseActive = true
            delay(220L)
            pulseActive = false
        }
    }
    val iconScale by animateFloatAsState(
        targetValue = if (pulseActive) 1.12f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "notification_bell_scale"
    )

    val cdText = when {
        unreadCriticalCount > 0 -> stringResource(
            R.string.cd_notifications_critical,
            unreadCount,
            unreadCriticalCount
        )
        unreadCount > 0 -> stringResource(R.string.cd_notifications_unread, unreadCount)
        else -> stringResource(R.string.cd_notifications_empty)
    }

    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = cdText }
            .testTag("open_notifications_button")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(34.dp)
        ) {
            val bellResId = if (bellState == NotificationBellState.CRITICAL) {
                IconsaxR.drawable.twotone_notification_bing
            } else {
                IconsaxR.drawable.twotone_notification
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = bellResId),
                contentDescription = null,
                primaryColor = targetIconPrimary,
                secondaryColor = targetIconPrimary.copy(alpha = if (bellState == NotificationBellState.NEUTRAL) 0.5f else 0.72f),
                iconSize = 24.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                }
            )

            AnimatedContent(
                targetState = badgeText,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn() togetherWith fadeOut()
                    } else {
                        (fadeIn() + scaleIn(initialScale = 0.72f)) togetherWith
                            (fadeOut() + scaleOut(targetScale = 0.72f))
                    }
                },
                label = "notification_badge_transition",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 4.dp, y = (-1).dp)
            ) { text ->
                if (text.isNotEmpty()) {
                    val isSingleChar = text.length == 1
                    val badgeShape = if (isSingleChar) CircleShape else RoundedCornerShape(999.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                            .clip(badgeShape)
                            .background(badgeColor)
                            .border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.background,
                                shape = badgeShape
                            )
                            .padding(horizontal = if (isSingleChar) 0.dp else 4.dp)
                            .testTag("notification_unread_badge")
                    ) {
                        Text(
                            text = text,
                            color = badgeContentColor,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 10.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
