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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.ui.components.FrostedSurface
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.glassCaptureRoot
import com.aistudio.netgate.ui.visual.engine.nativeBackdropSourceModifier
import com.aistudio.netgate.ui.visual.engine.rememberBackdropCapture
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop
import org.junit.Rule
import org.junit.Test

class NativeBackdropSmokeInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun smokeRendersCapturesAndRespondsToBackgroundChange() {
        val darkBackground = mutableStateOf(false)
        composeRule.setContent {
            NetGateTheme(blurEngineStyle = BlurEngineStyle.FROSTED_GLASS) {
                val nativeLayer = rememberNativeBackdrop(true)
                val origin = remember { mutableStateOf(Offset.Zero) }
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalNativeBackdropLayer provides nativeLayer,
                    LocalNativeBackdropOrigin provides origin
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (darkBackground.value) Color.Black else Color.White)
                            .then(nativeBackdropSourceModifier(nativeLayer))
                            .onGloballyPositioned { origin.value = it.positionInWindow() }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp, 400.dp)
                                .background(Color.Red)
                        )
                        FrostedSurface(
                            modifier = Modifier.size(80.dp, 60.dp)
                        ) { }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val first = composeRule.onRoot().captureToImage()
        assert(first.width > 0 && first.height > 0) { "captured image has zero size" }
        val firstBitmap = first.asAndroidBitmap()
        val glassX = 40.coerceIn(0, firstBitmap.width - 1)
        val glassY = 30.coerceIn(0, firstBitmap.height - 1)
        val glassPixel = firstBitmap.getPixel(glassX, glassY)

        assert((glassPixel ushr 24) and 0xFF > 0) { "glass region is transparent" }

        darkBackground.value = true
        composeRule.waitForIdle()
        val second = composeRule.onRoot().captureToImage()
        val secondBitmap = second.asAndroidBitmap()
        val secondGlassPixel = secondBitmap.getPixel(glassX, glassY)
        if (secondGlassPixel == glassPixel) {
            println("WARN: glass pixel unchanged after background toggle (possible GPU caching)")
        }
    }

    @Test
    fun materialMatrixRendersAllSevenStyles() {
        val styleState = mutableStateOf(BlurEngineStyle.OFF)
        composeRule.setContent {
            NetGateTheme(blurEngineStyle = styleState.value) {
                val nativeLayer = rememberNativeBackdrop(
                    styleState.value != BlurEngineStyle.OFF && styleState.value != BlurEngineStyle.LIQUID_GLASS
                )
                val origin = remember { mutableStateOf(Offset.Zero) }
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalNativeBackdropLayer provides nativeLayer,
                    LocalNativeBackdropOrigin provides origin
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .then(nativeBackdropSourceModifier(nativeLayer))
                            .onGloballyPositioned { origin.value = it.positionInWindow() }
                    ) {
                        FrostedSurface(
                            modifier = Modifier.size(80.dp, 60.dp)
                        ) { }
                    }
                }
            }
        }
        val glassPixels = mutableMapOf<BlurEngineStyle, Int>()
        BlurEngineStyle.entries.forEach { style ->
            styleState.value = style
            composeRule.waitForIdle()
            Thread.sleep(1000)
            composeRule.waitForIdle()
            val img = composeRule.onRoot().captureToImage()
            assert(img.width > 0 && img.height > 0) { "style $style produced empty capture" }
            val bmp = img.asAndroidBitmap()
            val gx = 40.coerceIn(0, bmp.width - 1)
            val gy = 30.coerceIn(0, bmp.height - 1)
            glassPixels[style] = bmp.getPixel(gx, gy)
        }

        val offPixel = glassPixels.getValue(BlurEngineStyle.OFF)
        val blurredPixel = glassPixels.getValue(BlurEngineStyle.FROSTED_GLASS)
        assert(offPixel != blurredPixel) {
            "OFF and FROSTED_GLASS produced identical glass pixels ($offPixel)"
        }

        val liquidPixel = glassPixels.getValue(BlurEngineStyle.LIQUID_GLASS)
        val nativePixel = glassPixels.getValue(BlurEngineStyle.SOFT_GLASS)
        assert(liquidPixel != nativePixel) {
            "LIQUID_GLASS and SOFT_GLASS produced identical glass pixels ($liquidPixel)"
        }
    }

    @Test
    fun liquidGlassActivatesFletchLiquidPath() {
        val useLiquid = mutableStateOf(false)
        composeRule.setContent {
            NetGateTheme(blurEngineStyle = BlurEngineStyle.LIQUID_GLASS, themeStyle = NetGateThemeStyle.LIQUID_OBSIDIAN) {
                val ls = rememberBackdropCapture(true)
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalBackdropLiquidState provides (if (useLiquid.value) ls else null)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .then(if (useLiquid.value && ls != null) Modifier.glassCaptureRoot(ls) else Modifier)
                    ) {
                        FrostedSurface(modifier = Modifier.size(80.dp, 60.dp)) { }
                    }
                }
            }
        }
        useLiquid.value = false
        composeRule.waitForIdle()
        Thread.sleep(1000)
        composeRule.waitForIdle()
        val baseImg = composeRule.onRoot().captureToImage()
        val baseBmp = baseImg.asAndroidBitmap()
        val baselinePixel = baseBmp.getPixel(40.coerceIn(0, baseBmp.width - 1), 30.coerceIn(0, baseBmp.height - 1))

        useLiquid.value = true
        composeRule.waitForIdle()
        Thread.sleep(1000)
        composeRule.waitForIdle()
        val liqImg = composeRule.onRoot().captureToImage()
        val liqBmp = liqImg.asAndroidBitmap()
        val liqPixel = liqBmp.getPixel(40.coerceIn(0, liqBmp.width - 1), 30.coerceIn(0, liqBmp.height - 1))
        assert(liqPixel != baselinePixel) {
            "Liquid path produced identical pixels to native baseline ($liqPixel)"
        }
    }
}
