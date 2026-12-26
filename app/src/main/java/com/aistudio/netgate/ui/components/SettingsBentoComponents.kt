package com.aistudio.netgate.ui.components

import android.content.Context
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import io.eyram.iconsax.R as IconsaxR
import java.util.Locale

private const val PROFILE_PREFS_NAME = "netgate_profile_prefs"
private const val KEY_PROFILE_DISPLAY_NAME = "display_name"
private const val KEY_PROFILE_AVATAR_INDEX = "avatar_index"

internal data class SettingsLocalProfile(
    val displayName: String,
    val avatarIndex: Int
)

internal object SettingsLocalProfileStore {
    fun load(context: Context): SettingsLocalProfile {
        val prefs = context.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)
        val savedName = prefs.getString(KEY_PROFILE_DISPLAY_NAME, null)?.trim().orEmpty()
        val avatarIndex = prefs.getInt(KEY_PROFILE_AVATAR_INDEX, 0).coerceIn(0, profileAvatarOptions().lastIndex)
        return SettingsLocalProfile(
            displayName = savedName.ifBlank { defaultDeviceDisplayName() },
            avatarIndex = avatarIndex
        )
    }

    fun save(context: Context, profile: SettingsLocalProfile) {
        val prefs = context.getSharedPreferences(PROFILE_PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PROFILE_DISPLAY_NAME, profile.displayName.trim().take(32))
            .putInt(KEY_PROFILE_AVATAR_INDEX, profile.avatarIndex.coerceIn(0, profileAvatarOptions().lastIndex))
            .apply()
    }

    fun defaultDeviceDisplayName(): String = "NetGate User"

    fun deviceModelLabel(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        val formatted = when {
            model.isBlank() -> "Android Device"
            manufacturer.isBlank() || model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "${manufacturer.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }} $model"
        }
        return formatted.ifBlank { "Android Device" }
    }
}

internal fun profileAvatarOptions(): List<Pair<String, Int>> = listOf(
    "Shield" to IconsaxR.drawable.twotone_shield_security,
    "Profile" to IconsaxR.drawable.twotone_people,
    "Biometric" to IconsaxR.drawable.twotone_finger_scan,
    "Pulse" to IconsaxR.drawable.twotone_flash,
    "Core" to IconsaxR.drawable.twotone_cpu
)

/**
 * Shared frosted circular icon orb matching NetGate's rounded two-tone Iconsax iconography.
 */
@Composable
internal fun SettingsFrostedIconOrb(
    icon: ImageVector,
    accent: Color,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    active: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val resolvedAccent = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant
    val rimColor = if (active) {
        resolvedAccent.copy(alpha = if (isDark) 0.42f else 0.34f)
    } else {
        if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        resolvedAccent.copy(alpha = if (isDark) 0.28f else 0.20f),
                        resolvedAccent.copy(alpha = if (isDark) 0.10f else 0.08f)
                    )
                )
            )
            .border(width = 0.9.dp, color = rimColor, shape = CircleShape)
    ) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            primaryColor = resolvedAccent,
            secondaryColor = resolvedAccent.copy(alpha = 0.48f),
            iconSize = iconSize,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Top bar used by both Settings Bento Hub and the dedicated About NetGate page.
 */
@Composable
internal fun SettingsBentoTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    backContentDescription: String = "Back",
    backTestTag: String = "settings_back_button",
    trailingContent: (@Composable () -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val hairline = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onBack()
                },
                modifier = Modifier.testTag(backTestTag)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDark) Color.White.copy(alpha = 0.08f)
                            else Color.Black.copy(alpha = 0.05f)
                        )
                        .border(0.85.dp, hairline, CircleShape)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                        contentDescription = backContentDescription,
                        primaryColor = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                        iconSize = 18.dp,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer { scaleX = -1f }
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
internal fun SettingsSearchToggleButton(
    isSearchOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val activeAccent = MaterialTheme.colorScheme.primary
    val hairline = if (isSearchOpen) {
        activeAccent.copy(alpha = 0.48f)
    } else if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

    IconButton(
        onClick = {
            haptics.perform(NetGateHapticCue.CHIP_SELECT)
            onClick()
        },
        modifier = modifier.testTag("settings_search_toggle")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (isSearchOpen) activeAccent.copy(alpha = if (isDark) 0.22f else 0.14f)
                    else if (isDark) Color.White.copy(alpha = 0.08f)
                    else Color.Black.copy(alpha = 0.05f)
                )
                .border(0.85.dp, hairline, CircleShape)
        ) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(
                    id = if (isSearchOpen) IconsaxR.drawable.twotone_close_circle
                    else IconsaxR.drawable.twotone_search_normal
                ),
                contentDescription = if (isSearchOpen) "Close settings search" else "Search settings",
                primaryColor = if (isSearchOpen) activeAccent else MaterialTheme.colorScheme.onSurface,
                secondaryColor = (if (isSearchOpen) activeAccent else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.45f),
                iconSize = 18.dp,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Compact top-bar local profile pill reclaiming vertical space so tabs & controls sit above the fold.
 */
@Composable
internal fun SettingsProfilePillButton(
    profile: SettingsLocalProfile,
    isProtectionActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val statusColor = if (isProtectionActive) EmeraldPrimary else WarningAmber
    val avatarDrawable = profileAvatarOptions().getOrNull(profile.avatarIndex)?.second
        ?: IconsaxR.drawable.twotone_shield_security
    val initial = profile.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "N"

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    onClick()
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "Edit local profile ${profile.displayName}, firewall ${if (isProtectionActive) "Active" else "Standby"}"
            }
            .testTag("settings_profile_hero_card")
    ) {
        Surface(
            shape = CircleShape,
            color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
            border = BorderStroke(0.9.dp, statusColor.copy(alpha = if (isDark) 0.45f else 0.36f))
        ) {
            Row(
                modifier = Modifier.padding(start = 6.dp, end = 9.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(modifier = Modifier.size(26.dp)) {
                    SettingsFrostedIconOrb(
                        icon = ImageVector.vectorResource(id = avatarDrawable),
                        accent = statusColor,
                        size = 26.dp,
                        iconSize = 14.dp
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                            .border(1.dp, if (isDark) Color(0xFF0A1015) else Color.White, CircleShape)
                    )
                }
                Text(
                    text = initial,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
internal fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) + fadeIn(),
        exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(),
        modifier = modifier
    ) {
        FrostedSurface(
            shape = CircleShape,
            enableBackdropBlur = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                    contentDescription = null,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    iconSize = 18.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search settings, themes, logs…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input")
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("settings_search_clear")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = "Clear search",
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                            iconSize = 18.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Top User Profile Hero Card with animated breathing aura ring, live protection subtitle,
 * and animated Active/Standby pulse badge.
 */
@Composable
internal fun SettingsProfileHeroCard(
    profile: SettingsLocalProfile,
    deviceModel: String,
    isProtectionActive: Boolean,
    onEditProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "profileCardScale"
    )

    val statusColor = if (isProtectionActive) EmeraldPrimary else WarningAmber
    val statusText = if (isProtectionActive) "Active" else "Standby"
    val subtitleText = if (isProtectionActive) {
        "Protected • $deviceModel"
    } else {
        "Paused • $deviceModel"
    }

    val auraAngle: Float
    val pulseAlpha: Float
    if (reducedMotion) {
        auraAngle = 45f
        pulseAlpha = 0.85f
    } else {
        val transition = rememberInfiniteTransition(label = "profileAuraTransition")
        val animatedAngle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "profileAuraAngle"
        )
        val animatedPulse by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "profileStatusPulse"
        )
        auraAngle = animatedAngle
        pulseAlpha = animatedPulse
    }

    val avatarDrawable = profileAvatarOptions().getOrNull(profile.avatarIndex)?.second
        ?: IconsaxR.drawable.twotone_shield_security

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        enableBackdropBlur = true,
        borderAccent = statusColor.copy(alpha = if (isDark) 0.24f else 0.20f),
        glowAccent = statusColor.copy(alpha = 0.25f),
        modifier = modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    onEditProfile()
                }
            )
            .testTag("settings_profile_hero_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Animated aura ring around avatar orb
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokePx = 2.6.dp.toPx()
                    val inset = strokePx / 2f + 1.dp.toPx()
                    // Subtle ambient halo
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                statusColor.copy(alpha = (if (isDark) 0.30f else 0.18f) * pulseAlpha),
                                Color.Transparent
                            )
                        )
                    )
                    // Rotating luminous sweep ring
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to statusColor.copy(alpha = 0.18f),
                            0.35f to statusColor.copy(alpha = 0.92f),
                            0.62f to Color(0xFFB8F27C).copy(alpha = if (isProtectionActive) 0.85f else 0.45f),
                            1f to statusColor.copy(alpha = 0.18f)
                        ),
                        startAngle = auraAngle,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - inset * 2f,
                            size.height - inset * 2f
                        ),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }
                SettingsFrostedIconOrb(
                    icon = ImageVector.vectorResource(id = avatarDrawable),
                    accent = statusColor,
                    size = 50.dp,
                    iconSize = 24.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = CircleShape,
                color = statusColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                border = BorderStroke(0.9.dp, statusColor.copy(alpha = 0.42f)),
                modifier = Modifier.semantics {
                    contentDescription = "Firewall status $statusText"
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        ),
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = pulseAlpha))
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsProfileEditorDialog(
    profile: SettingsLocalProfile,
    onDismiss: () -> Unit,
    onSave: (SettingsLocalProfile) -> Unit
) {
    var nameInput by remember(profile) { mutableStateOf(profile.displayName) }
    var selectedAvatar by remember(profile) { mutableIntStateOf(profile.avatarIndex) }
    val avatarOptions = remember { profileAvatarOptions() }

    FrostedAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Local Profile",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Stored only on this device for your NetGate header.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NetGateTextField(
                    value = nameInput,
                    onValueChange = { if (it.length <= 32) nameInput = it },
                    label = "Display name",
                    singleLine = true,
                    testTag = "settings_profile_name_input",
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Avatar Icon",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    avatarOptions.forEachIndexed { index, (label, drawableId) ->
                        val isSelected = selectedAvatar == index
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.RadioButton,
                                    onClick = { selectedAvatar = index }
                                )
                                .semantics {
                                    selected = isSelected
                                    contentDescription = "$label avatar"
                                }
                                .testTag("settings_profile_avatar_$index")
                        ) {
                            SettingsFrostedIconOrb(
                                icon = ImageVector.vectorResource(id = drawableId),
                                accent = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                size = if (isSelected) 44.dp else 38.dp,
                                iconSize = if (isSelected) 21.dp else 18.dp,
                                active = isSelected
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleaned = nameInput.trim().ifBlank { SettingsLocalProfileStore.defaultDeviceDisplayName() }
                    onSave(SettingsLocalProfile(displayName = cleaned, avatarIndex = selectedAvatar))
                },
                modifier = Modifier.testTag("settings_profile_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private data class ThemePreviewOption(
    val id: String,
    val label: String,
    val isLightCard: Boolean,
    val orbBrush: Brush,
    val rimColor: Color,
    val filamentColor: Color
)

/**
 * Horizontal live Theme Preview swatch strip with tactile spring selection and glowing
 * bottom filament strictly on the active tile.
 */
@Composable
internal fun SettingsThemePreviewStrip(
    currentThemeMode: ThemeMode,
    currentThemeStyle: NetGateThemeStyle,
    onSelectLiquid: () -> Unit,
    onSelectAurora: () -> Unit,
    onSelectObsidian: () -> Unit,
    onSelectLight: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current

    val selectedId = when {
        currentThemeMode == ThemeMode.LIGHT -> "light"
        currentThemeStyle == NetGateThemeStyle.QUANTUM_PRISM -> "quantum_prism"
        currentThemeStyle == NetGateThemeStyle.AURORA_BUBBLE -> "aurora"
        currentThemeStyle == NetGateThemeStyle.MIDNIGHT_GLASS -> "obsidian"
        currentThemeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN -> "liquid"
        else -> ""
    }

    val options = remember {
        listOf(
            ThemePreviewOption(
                id = "liquid",
                label = "Liquid",
                isLightCard = false,
                orbBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1F3831), Color(0xFF47C78E).copy(alpha = 0.65f))
                ),
                rimColor = Color(0xFFA7EF73),
                filamentColor = Color(0xFFA7EF73)
            ),
            ThemePreviewOption(
                id = "aurora",
                label = "Aurora",
                isLightCard = false,
                orbBrush = Brush.sweepGradient(
                    colors = listOf(
                        Color(0xFF8BE9FD),
                        Color(0xFFD6ACFF),
                        Color(0xFFFFB8D9),
                        Color(0xFF9DF0B8),
                        Color(0xFF8BE9FD)
                    )
                ),
                rimColor = Color(0xFFD6ACFF),
                filamentColor = Color(0xFF8BE9FD)
            ),
            ThemePreviewOption(
                id = "obsidian",
                label = "Obsidian",
                isLightCard = false,
                orbBrush = Brush.radialGradient(
                    colors = listOf(Color(0xFF283440), Color(0xFF0A0F14))
                ),
                rimColor = Color(0xFF64B5F6),
                filamentColor = Color(0xFF64B5F6)
            ),
            ThemePreviewOption(
                id = "light",
                label = "Light",
                isLightCard = true,
                orbBrush = Brush.radialGradient(
                    colors = listOf(Color.White, Color(0xFFD9E3EC))
                ),
                rimColor = Color(0xFFB5C7D8),
                filamentColor = Color(0xFF3978F6)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_theme_preview_strip"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "THEME PREVIEW",
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                fontSize = 11.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { option ->
                val isSelected = selectedId == option.id
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                val scale by animateFloatAsState(
                    targetValue = if (pressed) 0.94f else if (isSelected) 1.02f else 1f,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
                    label = "themePreviewScale_${option.id}"
                )
                val borderColor by animateColorAsState(
                    targetValue = when {
                        isSelected -> option.rimColor.copy(alpha = 0.85f)
                        option.isLightCard -> Color(0xFFD2DCE6).copy(alpha = if (isDark) 0.55f else 0.90f)
                        isDark -> Color.White.copy(alpha = 0.14f)
                        else -> Color.Black.copy(alpha = 0.10f)
                    },
                    label = "themePreviewBorder_${option.id}"
                )

                val cardSurfaceColor = when {
                    option.isLightCard -> Color(0xFFF3F6FA)
                    isDark -> Color.White.copy(alpha = if (isSelected) 0.11f else 0.06f)
                    else -> Color(0xFF17202A).copy(alpha = 0.92f)
                }
                val labelColor = if (option.isLightCard) Color(0xFF121820) else Color.White.copy(alpha = 0.92f)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 94.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardSurfaceColor)
                        .border(width = if (isSelected) 1.4.dp else 0.85.dp, color = borderColor, shape = RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.RadioButton,
                            onClick = {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                when (option.id) {
                                    "liquid" -> onSelectLiquid()
                                    "aurora" -> onSelectAurora()
                                    "obsidian" -> onSelectObsidian()
                                    "light" -> onSelectLight()
                                }
                            }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = "${option.label} theme preview"
                        }
                        .testTag("settings_theme_preview_${option.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(option.orbBrush)
                                .border(
                                    width = if (option.id == "liquid" || option.id == "aurora") 1.5.dp else 1.dp,
                                    color = option.rimColor.copy(alpha = if (isSelected) 0.95f else 0.55f),
                                    shape = CircleShape
                                )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            ),
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Active bottom glowing filament (only shown on the selected swatch)
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 5.dp)
                                .width(34.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(option.filamentColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Spacious 2x2 Status Bento Tile with centered frosted icon orb, crisp title,
 * and live status pill/summary.
 */
@Composable
internal fun SettingsBentoGridTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    usePillBadge: Boolean = false
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMedium),
        label = "bentoTileScale_$title"
    )

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        enableBackdropBlur = true,
        borderAccent = if (isExpanded) accent.copy(alpha = 0.55f) else null,
        glowAccent = if (isExpanded) accent.copy(alpha = 0.30f) else null,
        modifier = modifier
            .heightIn(min = 128.dp)
            .scale(scale)
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SettingsFrostedIconOrb(
                icon = icon,
                accent = accent,
                size = 48.dp,
                iconSize = 23.dp
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            if (usePillBadge) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = if (isDark) 0.16f else 0.12f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.38f))
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        ),
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            } else {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Cohesive Liquid Glass container for the grouped settings list rows.
 */
@Composable
internal fun SettingsGroupedCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        surfaceLevel = QuantumPrismSurfaceLevel.PANEL,
        enableBackdropBlur = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
internal fun SettingsGroupedDivider() {
    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val isDark = LocalIsDarkTheme.current
    val dividerColor = if (isQuantumPrism) {
        resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.PANEL,
            isDark = isDark
        ).dividerColor
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = dividerColor
    )
}

/**
 * Single row inside a [SettingsGroupedCard] with frosted circular icon orb, title,
 * live trailing summary, and right/down chevron.
 */
@Composable
internal fun SettingsGroupedRow(
    title: String,
    trailingSummary: String? = null,
    icon: ImageVector,
    iconAccent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean? = null,
    trailingBadgeColor: Color? = null,
    showChevron: Boolean = true
) {
    val haptics = LocalNetGateHaptics.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded == true) 90f else 0f,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.8f,
            stiffness = Spring.StiffnessMedium,
            isReducedMotion = reducedMotion
        ),
        label = "groupedChevron_$title"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(
                role = Role.Button,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsFrostedIconOrb(
            icon = icon,
            accent = iconAccent,
            size = 38.dp,
            iconSize = 19.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!trailingSummary.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = trailingSummary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (trailingBadgeColor != null) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 12.5.sp
                ),
                color = trailingBadgeColor ?: MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(6.dp))
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                contentDescription = null,
                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                iconSize = 17.dp,
                modifier = Modifier
                    .size(17.dp)
                    .rotate(chevronRotation)
            )
        }
    }
}

@Composable
internal fun SettingsInlineDrawer(
    visible: Boolean,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = expandVertically(
            MotionTokens.emphasisSpring(effectivePriority, 0.85f, Spring.StiffnessMediumLow, reducedMotion)
        ) + fadeIn(MotionTokens.cleanTween(180, effectivePriority, reducedMotion)),
        exit = shrinkVertically(
            MotionTokens.emphasisSpring(effectivePriority, 0.90f, Spring.StiffnessMedium, reducedMotion)
        ) + fadeOut(MotionTokens.cleanTween(150, effectivePriority, reducedMotion)),
        modifier = modifier
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(20.dp),
            surfaceLevel = QuantumPrismSurfaceLevel.PANEL,
            enableBackdropBlur = true,
            borderAccent = accent.copy(alpha = 0.30f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}
