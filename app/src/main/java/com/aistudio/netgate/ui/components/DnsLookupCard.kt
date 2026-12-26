package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.data.network.DnsLookupResult
import com.aistudio.netgate.data.network.DnsLookupType
import com.aistudio.netgate.ui.DnsLookupViewModel
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.auroraConicRim

/**
 * DNS lookup tool: resolve a domain through the configured resolver and show the records.
 *
 * Polished with the NetGate Liquid Glass design language, matching the DNS screen hero cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DnsLookupCard(
    preferences: FirewallPreferencesState,
    viewModel: DnsLookupViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else MaterialTheme.colorScheme.primary
    var isInputFocused by remember { mutableStateOf(false) }

    val cardShape = RoundedCornerShape(22.dp)
    FrostedSurface(
        shape = cardShape,
        tintColor = null,
        borderAccent = accent.copy(alpha = if (state.isRunning) 0.65f else 0.45f),
        glowAccent = if (state.isRunning) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = cardShape,
                        variant = AuroraRimVariant.FEATURED_CARD,
                        primaryOverride = accent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("dns_lookup_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAurora) {
                    AuroraBubbleOrb(
                        diameter = 42.dp,
                        isActive = state.isRunning,
                        accentGlow = accent
                    ) {
                        AuroraAnimatedIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                            contentDescription = null,
                            tint = accent,
                            animate = state.isRunning,
                            pulseHalo = state.isRunning,
                            size = 20.dp
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val lookupPolicy = LocalAnimationPolicy.current
                            val lookupProgress = rememberLifecycleMotionProgress(
                                active = lookupPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (state.isRunning) 1000 else 3000,
                                label = "dns_lookup_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.72f
                                if (state.isRunning) {
                                    // query travelling toward server
                                    val travel = lookupProgress
                                    val x = size.width * (0.15f + 0.7f * travel)
                                    drawCircle(
                                        color = accent.copy(alpha = 0.9f),
                                        radius = 2.5.dp.toPx(),
                                        center = Offset(x, center.y)
                                    )
                                    // response pulse returning
                                    val pulseX = size.width * (0.85f - 0.7f * travel)
                                    drawCircle(
                                        color = accent.copy(alpha = 0.45f),
                                        radius = 2.dp.toPx(),
                                        center = Offset(pulseX, center.y)
                                    )
                                } else if (state.result != null) {
                                    val pulse = 0.25f + 0.15f * kotlin.math.sin(lookupProgress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = accent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius * 0.6f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                    )
                                } else {
                                    val pulse = 0.18f + 0.10f * kotlin.math.sin(lookupProgress * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = accent.copy(alpha = pulse.coerceIn(0f, 1f)),
                                        radius = radius * 0.55f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DNS Lookup",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Resolve a domain through ${preferences.selectedUpstreamDns.title}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Sleek frosted input pill
            val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
            val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
            val inputBg = if (isQuantumPrism) {
                if (isDark) QuantumPrismMidnightInk.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.90f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.52f else 0.72f)
            }
            val inputBorder = when {
                state.inputError != null -> BlockedRed.copy(alpha = 0.85f)
                isInputFocused -> (if (isQuantumPrism) qpCyan else accent).copy(alpha = 0.88f)
                isQuantumPrism -> qpCyan.copy(alpha = if (isDark) 0.34f else 0.42f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            }
            Surface(
                shape = CircleShape,
                color = inputBg,
                border = BorderStroke(if (isQuantumPrism && isInputFocused) 1.5.dp else 1.dp, inputBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                        contentDescription = null,
                iconSize = 17.dp,
                        primaryColor = if (isInputFocused) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f), secondaryColor = if (isInputFocused) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f).copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.hostInput.isEmpty()) {
                            Text(
                                text = "Enter domain (e.g. example.com)",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = state.hostInput,
                            onValueChange = viewModel::onHostChanged,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { viewModel.lookup(preferences) }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isInputFocused = it.isFocused }
                                .testTag("dns_lookup_input")
                        )
                    }
                    if (state.hostInput.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.onHostChanged("") },
                            modifier = Modifier
                                .size(48.dp)
                                .minimumInteractiveComponentSize()
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                                contentDescription = "Clear",
                iconSize = 16.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            state.inputError?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = BlockedRed,
                    modifier = Modifier.padding(start = 4.dp)
                )
            }

            // Record type chips styled as clean frosted pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DnsLookupType.entries.forEach { type ->
                    val isSelected = state.type == type
                    val chipBg = if (isSelected) {
                        accent.copy(alpha = if (isDark) 0.22f else 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.40f else 0.55f)
                    }
                    val chipBorder = if (isSelected) {
                        accent.copy(alpha = 0.75f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    }
                    val chipFg = if (isSelected) {
                        if (isDark) Color(0xFFF4F6FC) else MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = CircleShape,
                        color = chipBg,
                        border = BorderStroke(1.dp, chipBorder),
                        modifier = Modifier
                            .height(32.dp)
                            .clip(CircleShape)
                            .clickable { viewModel.onTypeSelected(type) }
                            .testTag("dns_lookup_type_${type.label}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = chipFg
                            )
                        }
                    }
                }
            }

            // Action Row: Themed CTA button + status info
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val buttonFg = if (accent.luminance() > 0.5f) Color(0xFF04131B) else Color.White
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.lookup(preferences) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = buttonFg
                    ),
                    modifier = Modifier
                        .height(38.dp)
                        .testTag("dns_lookup_action")
                ) {
                    Text(
                        text = if (state.isRunning) "Cancel" else "Look up",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                if (state.isRunning) {
                    NetGateCircularProgressIndicator(
                        size = 18.dp,
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = "Querying...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.result?.let { result ->
                        Text(
                            text = "${result.elapsedMs} ms",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = EmeraldPrimary
                        )
                    }
                }
            }

            state.result?.let { result ->
                DnsLookupResultBody(result, onRetry = { viewModel.lookup(preferences) })
            }
        }
    }
}

@Composable
private fun DnsLookupResultBody(result: DnsLookupResult, onRetry: () -> Unit) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.44f else 0.60f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dns_lookup_result")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${result.resolver} • ${result.transport}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val error = result.error
            when {
                error != null -> {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockedRed
                    )
                    TextButton(onClick = onRetry) { Text("Retry") }
                }

                result.records.isEmpty() -> {
                    Text(
                        text = "No ${result.type.label} records returned for ${result.host}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    result.records.forEach { record ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "${record.typeLabel} • TTL ${record.ttlSeconds}s",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = EmeraldPrimary
                            )
                            Text(
                                text = record.value,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
