package com.aistudio.netgate.ui.theme

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap

/** Dominant, vivid colour of an app icon, used as that app's accent (null when the icon is grey/white). */
@Composable
fun rememberIconAccent(icon: ImageBitmap?): Color? = remember(icon) { icon?.let(::dominantIconColor) }

fun dominantIconColor(image: ImageBitmap): Color? {
    return try {
        val source = image.asAndroidBitmap()
        val soft = source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
        val size = 24
        val small = Bitmap.createScaledBitmap(soft, size, size, true)
        val pixels = IntArray(size * size)
        small.getPixels(pixels, 0, size, 0, 0, size, size)

        val buckets = 12
        val weight = FloatArray(buckets)
        val rSum = FloatArray(buckets)
        val gSum = FloatArray(buckets)
        val bSum = FloatArray(buckets)
        val hsv = FloatArray(3)
        for (p in pixels) {
            val a = (p ushr 24) and 0xFF
            if (a < 200) continue
            android.graphics.Color.colorToHSV(p, hsv)
            if (hsv[1] < 0.28f || hsv[2] < 0.28f) continue
            val w = hsv[1] * hsv[2]
            val bucket = ((hsv[0] / 360f) * buckets).toInt().coerceIn(0, buckets - 1)
            weight[bucket] += w
            rSum[bucket] += ((p shr 16) and 0xFF) * w
            gSum[bucket] += ((p shr 8) and 0xFF) * w
            bSum[bucket] += (p and 0xFF) * w
        }
        var best = -1
        for (i in 0 until buckets) {
            if (weight[i] > 0f && (best == -1 || weight[i] > weight[best])) best = i
        }
        if (best == -1 || weight[best] < 1.5f) return null
        val r = (rSum[best] / weight[best]).toInt()
        val g = (gSum[best] / weight[best]).toInt()
        val b = (bSum[best] / weight[best]).toInt()
        // Make sure the accent is vivid and bright enough to read on dark and light surfaces.
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        hsv[1] = hsv[1].coerceIn(0.55f, 1f)
        hsv[2] = hsv[2].coerceIn(0.78f, 1f)
        Color(android.graphics.Color.HSVToColor(hsv))
    } catch (_: Exception) {
        null
    }
}
