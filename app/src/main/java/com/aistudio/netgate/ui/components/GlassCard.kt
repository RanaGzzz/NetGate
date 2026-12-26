package com.aistudio.netgate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors

fun Modifier.glassCard(
    hazeState: Any? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    backgroundColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
    blurRadius: Dp = 16.dp,
    showGlow: Boolean = false
): Modifier = composed {
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()

    if (isQuantumPrism) {
        val qpColors = resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.CARD,
            isDark = isDark,
            accent = if (borderColor == Color.Unspecified) null else borderColor,
            emphasized = showGlow,
            batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
            reduceTransparency = reduceTransparency
        )
        return@composed this
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(qpColors.fillTop, qpColors.fillBottom)
                ),
                shape = shape
            )
            .drawBehind {
                if (!reduceTransparency && qpColors.innerSheenTop.alpha > 0f) {
                    val sheenHeight = (size.height * 0.24f).coerceAtMost(48.dp.toPx())
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(qpColors.innerSheenTop, qpColors.innerSheenBottom),
                            startY = 0f,
                            endY = sheenHeight
                        )
                    )
                }
            }
            .border(
                width = if (showGlow) 1.25.dp else 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(qpColors.borderTop, qpColors.borderBottom)
                ),
                shape = shape
            )
    }

    val effectiveBgColor = if (backgroundColor == Color.Unspecified) {
        MaterialTheme.colorScheme.surface
    } else {
        backgroundColor
    }

    val effectiveOutlineColor = if (borderColor == Color.Unspecified) {
        MaterialTheme.colorScheme.outline
    } else {
        borderColor
    }

    this
        .background(
            color = effectiveBgColor.copy(alpha = 0.70f),
            shape = shape
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.22f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.03f)
                ),
            ),
            shape = shape
        )
        .then(
            if (showGlow) {
                Modifier.border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    shape = shape
                )
            } else {
                Modifier.border(
                    width = 1.dp,
                    color = effectiveOutlineColor.copy(alpha = 0.15f),
                    shape = shape
                )
            }
        )
}

@Composable
fun HeroTunnelCard(
    isConnected: Boolean,
    onToggleConnection: () -> Unit,
    hazeState: Any? = null
) {
    val cardGlowColor = if (isConnected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
    } else {
        Color.Transparent
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 40.dp)
    ) {
        Box(
            modifier = Modifier
                .size(280.dp, 180.dp)
                .offset(y = (-30).dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(cardGlowColor, Color.Transparent),
                        radius = 160f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassCard(
                    hazeState = hazeState,
                    shape = RoundedCornerShape(28.dp),
                    showGlow = isConnected
                )
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ConnectionOrb(
                isConnected = isConnected,
                onClick = onToggleConnection
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = if (isConnected) "CONNECTED" else "DISCONNECTED",
                style = MaterialTheme.typography.labelLarge,
                color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isConnected) "WireGuard" else "Tunnel inactive",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(24.dp))
            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DetailItem(label = "Duration", value = "03:12:45")
                DetailItem(label = "Server", value = "US West (LAX)")
            }
        }
    }
}

@Composable
fun ConnectionOrb(isConnected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.size(64.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = if (isConnected) "ON" else "OFF", color = if (isConnected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DetailItem(label: String, value: String, icon: ImageVector? = null) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (icon != null) {
            IconsaxTwoToneIcon(imageVector = icon, contentDescription = null, primaryColor = MaterialTheme.colorScheme.primary, secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), iconSize = 24.dp)
            Spacer(modifier = Modifier.height(4.dp))
        }
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}