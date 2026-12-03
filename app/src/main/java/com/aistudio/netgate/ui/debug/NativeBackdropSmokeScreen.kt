package com.aistudio.netgate.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.nativeBackdropSourceModifier
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop

/**
 * Isolated visual smoke screen for the native backdrop capture pipeline.
 * Render with a native material (e.g. FROSTED_GLASS) to verify real backdrop sampling.
 * Not wired into production navigation.
 */
@Composable
fun NativeBackdropSmokeScreen() {
    NetGateTheme(blurEngineStyle = BlurEngineStyle.FROSTED_GLASS) {
        val nativeLayer = rememberNativeBackdrop(true)
        var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        androidx.compose.runtime.CompositionLocalProvider(
            LocalNativeBackdropLayer provides nativeLayer,
            LocalNativeBackdropOrigin provides origin
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White)
                    .then(nativeBackdropSourceModifier(nativeLayer))
                    .onGloballyPositioned { origin = it.positionInWindow() }
            ) {
                // High-contrast alternating vertical regions.
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.size(120.dp, 800.dp).background(Color.Black))
                    Box(Modifier.size(120.dp, 800.dp).background(Color.White))
                    Box(Modifier.size(120.dp, 800.dp).background(Color.Black))
                    Box(Modifier.size(120.dp, 800.dp).background(Color.White))
                }
                // Colored rectangular region.
                Box(
                    modifier = Modifier
                        .offset(40.dp, 40.dp)
                        .size(100.dp, 60.dp)
                        .background(Color.Red)
                )
                // Large readable text.
                Text(
                    text = "SMOKE",
                    fontSize = 48.sp,
                    color = Color.Blue,
                    modifier = Modifier.offset(20.dp, 200.dp)
                )
                // Simple geometric shape.
                androidx.compose.foundation.Canvas(
                    modifier = Modifier.offset(20.dp, 300.dp).size(80.dp)
                ) {
                    drawCircle(Color.Green)
                }
                // Two glass surfaces over different regions.
                FrostedSurface(
                    modifier = Modifier.offset(10.dp, 10.dp).size(100.dp, 80.dp)
                ) {
                    Text("A", color = Color.Black)
                }
                FrostedSurface(
                    modifier = Modifier.offset(250.dp, 10.dp).size(100.dp, 80.dp)
                ) {
                    Text("B", color = Color.Black)
                }
            }
        }
    }
}
