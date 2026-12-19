package com.aistudio.netgate.ui.debug
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.components.GlassTabItem
import com.aistudio.netgate.ui.components.GlassTabVariant
import com.aistudio.netgate.ui.components.GlassTabs
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.nativeBackdropSourceModifier
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop

/**
 * Comprehensive debug-only material preview. Uses the production resolver and components.
 * Not wired into production navigation.
 */
@Composable
fun NativeBackdropSmokeScreen() {
    var selected by remember { mutableStateOf(BlurEngineStyle.FROSTED_GLASS) }
    NetGateTheme(blurEngineStyle = selected) {
        val nativeLayer = rememberNativeBackdrop(
            selected != BlurEngineStyle.OFF && selected != BlurEngineStyle.LIQUID_GLASS
        )
        val origin = remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        androidx.compose.runtime.CompositionLocalProvider(
            LocalNativeBackdropLayer provides nativeLayer,
            LocalNativeBackdropOrigin provides origin
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF101827))
                    .then(nativeBackdropSourceModifier(nativeLayer))
                    .onGloballyPositioned { origin.value = it.positionInWindow() }
            ) {
                // High-contrast background regions.
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.size(120.dp, 2000.dp).background(Color.Black))
                    Box(Modifier.size(120.dp, 2000.dp).background(Color.White))
                    Box(Modifier.size(120.dp, 2000.dp).background(Color(0xFF1E3A8A)))
                    Box(Modifier.size(120.dp, 2000.dp).background(Color(0xFFF59E0B)))
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Material: ${selected.name}",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    // Material selector covering all seven states.
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        BlurEngineStyle.entries.forEach { style ->
                            Button(onClick = { selected = style }) {
                                Text(style.name.take(6), fontSize = 10.sp)
                            }
                        }
                    }
                    // Multiple glass cards.
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FrostedSurface(modifier = Modifier.size(140.dp, 90.dp)) {
                            Text("Card A", color = Color.White)
                        }
                        FrostedSurface(modifier = Modifier.size(140.dp, 90.dp)) {
                            Text("Card B", color = Color.White)
                        }
                    }
                    // Performance-style card.
                    FrostedSurface(modifier = Modifier.fillMaxWidth().size(320.dp, 70.dp)) {
                        Text("Performance card", color = Color.White)
                    }
                    // Settings-style surface.
                    FrostedSurface(modifier = Modifier.fillMaxWidth().size(320.dp, 60.dp)) {
                        Text("Settings surface", color = Color.White)
                    }
                    // Bottom navigation preview.
                    GlassTabs(
                        items = listOf(
                            GlassTabItem(activeIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_home), label = "Home", contentDescription = "Home", testTag = "home"),
                            GlassTabItem(activeIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting), label = "Tools", contentDescription = "Tools", testTag = "tools"),
                        ),
                        selectedIndex = 0,
                        onSelect = {},
                        variant = GlassTabVariant.BOTTOM_NAV,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
