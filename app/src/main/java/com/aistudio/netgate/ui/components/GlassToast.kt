package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.QuantumPrismNotificationSeverity
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveQuantumPrismNotificationColors
import kotlinx.coroutines.delay

enum class GlassToastSeverity {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

private fun GlassToastSeverity.toQuantumPrismSeverity(): QuantumPrismNotificationSeverity = when (this) {
    GlassToastSeverity.SUCCESS -> QuantumPrismNotificationSeverity.SUCCESS
    GlassToastSeverity.WARNING -> QuantumPrismNotificationSeverity.WARNING
    GlassToastSeverity.ERROR -> QuantumPrismNotificationSeverity.ERROR
    GlassToastSeverity.INFO -> QuantumPrismNotificationSeverity.INFO
}

object GlassToast {
    internal var text by mutableStateOf<String?>(null)
    internal var severity by mutableStateOf(GlassToastSeverity.INFO)
    internal var serial by mutableIntStateOf(0)

    fun show(
        message: String,
        severity: GlassToastSeverity = GlassToastSeverity.INFO
    ) {
        text = message
        this.severity = severity
        serial++
        com.aistudio.netgate.service.NotificationCenter.recordMessage(message)
    }
}

@Composable
fun GlassToastHost(modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(false) }
    val serial = GlassToast.serial
    val toastSeverity = GlassToast.severity
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val isDark = LocalIsDarkTheme.current
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val reduceTransparency by rememberReduceTransparencyState()
    val primaryColor = MaterialTheme.colorScheme.primary
    val qpNotificationColors = if (isQuantumPrism) {
        resolveQuantumPrismNotificationColors(
            severity = toastSeverity.toQuantumPrismSeverity(),
            isDark = isDark,
            reduceTransparency = reduceTransparency
        )
    } else {
        null
    }
    val indicatorColor = qpNotificationColors?.indicatorColor ?: primaryColor
    val dismissCd = stringResource(id = R.string.cd_dismiss_notification)

    LaunchedEffect(serial) {
        if (serial == 0) return@LaunchedEffect
        visible = true
        val message = GlassToast.text.orEmpty()
        val delayMs = if (message.length < 40) 2500L else 3000L
        delay(delayMs)
        visible = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 4.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(MotionTokens.cleanTween(170, effectivePriority, reducedMotion)) +
                slideInVertically(MotionTokens.emphasisSpring(effectivePriority, 0.74f, 480f, reducedMotion)) { -it / 3 } +
                scaleIn(MotionTokens.emphasisSpring(effectivePriority, 0.74f, 480f, reducedMotion), initialScale = 0.96f),
            exit = fadeOut(MotionTokens.cleanTween(150, effectivePriority, reducedMotion)) +
                slideOutVertically(MotionTokens.cleanTween(180, effectivePriority, reducedMotion)) { -it / 3 }
        ) {
            val shape = RoundedCornerShape(18.dp)
            FrostedSurface(
                shape = shape,
                surfaceLevel = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
                tintColor = qpNotificationColors?.containerFillTop,
                borderAccent = qpNotificationColors?.accent?.copy(alpha = 0.56f) ?: primaryColor.copy(alpha = 0.35f),
                elevation = 4.dp,
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "$dismissCd: ${GlassToast.text.orEmpty()}"
                    }
                    .clickable(role = Role.Button) { visible = false }
                    .testTag("glass_toast_banner")
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        text = GlassToast.text.orEmpty(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (qpNotificationColors != null) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = qpNotificationColors?.titleColor ?: MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
