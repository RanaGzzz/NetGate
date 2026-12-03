package com.aistudio.netgate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.nativeBackdropSourceModifier
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop
import org.junit.Rule
import org.junit.Test

class NativeBackdropSmokeInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun smokeRendersWithoutCrashAndCaptures() {
        composeRule.setContent {
            NetGateTheme(blurEngineStyle = BlurEngineStyle.FROSTED_GLASS) {
                val nativeLayer = rememberNativeBackdrop(true)
                var origin by remember { mutableStateOf(Offset.Zero) }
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
                        FrostedSurface(
                            modifier = Modifier.size(80.dp, 60.dp)
                        ) { }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val image = composeRule.onRoot().captureToImage()
        assert(image.width > 0 && image.height > 0)
    }
}
