package com.aistudio.netgate.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom vector emblems tailored to each of the 25 game titles in NetGate's Game Latency catalog.
 * Every game gets its own authentic silhouette and palette so no two franchises share a generic icon.
 */
@Composable
fun GameLogoBadge(
    gameId: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val cornerRadius = size * 0.24f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .border(0.85.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(cornerRadius))
            .semantics { contentDescription = gameLogoAccessibilityLabel(gameId) }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val r = w * 0.24f
            val corner = CornerRadius(r, r)

            when (gameId) {
                "valorant" -> drawValorantEmblem(w, h, corner)
                "league" -> drawLeagueEmblem(w, h, corner)
                "cod" -> drawCodEmblem(w, h, corner, isMobile = false)
                "codm" -> drawCodEmblem(w, h, corner, isMobile = true)
                "fortnite", "fortnite_c" -> drawFortniteEmblem(w, h, corner, isConsole = gameId == "fortnite_c")
                "cs2" -> drawCs2Emblem(w, h, corner)
                "dota2" -> drawDota2Emblem(w, h, corner)
                "apex" -> drawApexEmblem(w, h, corner)
                "overwatch" -> drawOverwatchEmblem(w, h, corner)
                "rocket" -> drawRocketLeagueEmblem(w, h, corner)
                "minecraft" -> drawMinecraftCreeperEmblem(w, h)
                "pubgm" -> drawPubgHelmetEmblem(w, h, corner)
                "freefire" -> drawFreeFireEmblem(w, h, corner)
                "mlbb" -> drawMlbbEmblem(w, h, corner)
                "genshin" -> drawGenshinEmblem(w, h, corner)
                "clash" -> drawClashRoyaleEmblem(w, h, corner)
                "brawl" -> drawBrawlStarsEmblem(w, h, corner)
                "wildrift" -> drawWildRiftEmblem(w, h, corner)
                "fc" -> drawEaFcEmblem(w, h, corner)
                "gta" -> drawGtaOnlineEmblem(w, h, corner)
                "warzone", "warzone_c" -> drawWarzoneEmblem(w, h, corner)
                "r6" -> drawRainbowSixEmblem(w, h, corner)
                "nba2k" -> drawNba2kEmblem(w, h, corner)
                "destiny" -> drawDestinyEmblem(w, h, corner)
                else -> drawFallbackEmblem(w, h, corner)
            }
        }
    }
}

private fun gameLogoAccessibilityLabel(gameId: String): String = when (gameId) {
    "valorant" -> "Valorant logo"
    "league" -> "League of Legends logo"
    "cod" -> "Call of Duty logo"
    "codm" -> "Call of Duty Mobile logo"
    "fortnite", "fortnite_c" -> "Fortnite logo"
    "cs2" -> "Counter-Strike 2 logo"
    "dota2" -> "Dota 2 logo"
    "apex" -> "Apex Legends logo"
    "overwatch" -> "Overwatch 2 logo"
    "rocket" -> "Rocket League logo"
    "minecraft" -> "Minecraft logo"
    "pubgm" -> "PUBG Mobile logo"
    "freefire" -> "Free Fire logo"
    "mlbb" -> "Mobile Legends logo"
    "genshin" -> "Genshin Impact logo"
    "clash" -> "Clash Royale logo"
    "brawl" -> "Brawl Stars logo"
    "wildrift" -> "Wild Rift logo"
    "fc" -> "EA Sports FC logo"
    "gta" -> "GTA Online logo"
    "warzone", "warzone_c" -> "Warzone logo"
    "r6" -> "Rainbow Six Siege logo"
    "nba2k" -> "NBA 2K logo"
    "destiny" -> "Destiny 2 logo"
    else -> "Game logo"
}

private fun DrawScope.drawValorantEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFF4655), Color(0xFF9E1929))),
        size = size,
        cornerRadius = corner
    )
    val leftWing = Path().apply {
        moveTo(w * 0.20f, h * 0.26f)
        lineTo(w * 0.56f, h * 0.72f)
        lineTo(w * 0.40f, h * 0.72f)
        lineTo(w * 0.20f, h * 0.46f)
        close()
    }
    val rightWing = Path().apply {
        moveTo(w * 0.80f, h * 0.26f)
        lineTo(w * 0.80f, h * 0.46f)
        lineTo(w * 0.67f, h * 0.62f)
        lineTo(w * 0.53f, h * 0.62f)
        close()
    }
    drawPath(leftWing, Color.White, style = Fill)
    drawPath(rightWing, Color.White, style = Fill)
}

private fun DrawScope.drawLeagueEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF0A323C), Color(0xFF091428))),
        size = size,
        cornerRadius = corner
    )
    drawRoundRect(
        color = Color(0xFFC89B3C),
        size = size,
        cornerRadius = corner,
        style = Stroke(width = w * 0.065f)
    )
    val lCrest = Path().apply {
        moveTo(w * 0.30f, h * 0.22f)
        lineTo(w * 0.49f, h * 0.22f)
        lineTo(w * 0.46f, h * 0.29f)
        lineTo(w * 0.46f, h * 0.65f)
        lineTo(w * 0.72f, h * 0.65f)
        lineTo(w * 0.68f, h * 0.78f)
        lineTo(w * 0.28f, h * 0.78f)
        lineTo(w * 0.32f, h * 0.70f)
        lineTo(w * 0.32f, h * 0.29f)
        close()
    }
    drawPath(
        path = lCrest,
        brush = Brush.verticalGradient(listOf(Color(0xFFF0E6D2), Color(0xFFC89B3C))),
        style = Fill
    )
}

private fun DrawScope.drawCodEmblem(w: Float, h: Float, corner: CornerRadius, isMobile: Boolean) {
    drawRoundRect(
        brush = Brush.linearGradient(
            if (isMobile) listOf(Color(0xFF1F2937), Color(0xFF0F172A))
            else listOf(Color(0xFF283226), Color(0xFF111612))
        ),
        size = size,
        cornerRadius = corner
    )
    val accent = if (isMobile) Color(0xFFFACC15) else Color(0xFF84CC16)
    // Top & bottom tactical chevron brackets framing Ghost mask silhouette
    val mask = Path().apply {
        moveTo(w * 0.50f, h * 0.18f)
        lineTo(w * 0.72f, h * 0.32f)
        lineTo(w * 0.70f, h * 0.58f)
        lineTo(w * 0.58f, h * 0.78f)
        lineTo(w * 0.42f, h * 0.78f)
        lineTo(w * 0.30f, h * 0.58f)
        lineTo(w * 0.28f, h * 0.32f)
        close()
    }
    drawPath(mask, Color(0xFFE2E8F0), style = Fill)
    // Sharp angular tactical goggles / brow eyes
    val leftEye = Path().apply {
        moveTo(w * 0.34f, h * 0.40f)
        lineTo(w * 0.46f, h * 0.44f)
        lineTo(w * 0.44f, h * 0.52f)
        lineTo(w * 0.34f, h * 0.49f)
        close()
    }
    val rightEye = Path().apply {
        moveTo(w * 0.66f, h * 0.40f)
        lineTo(w * 0.54f, h * 0.44f)
        lineTo(w * 0.56f, h * 0.52f)
        lineTo(w * 0.66f, h * 0.49f)
        close()
    }
    drawPath(leftEye, Color(0xFF0F172A), style = Fill)
    drawPath(rightEye, Color(0xFF0F172A), style = Fill)
    // Nose bridge & jaw teeth vertical ribs
    val nose = Path().apply {
        moveTo(w * 0.50f, h * 0.53f)
        lineTo(w * 0.54f, h * 0.62f)
        lineTo(w * 0.46f, h * 0.62f)
        close()
    }
    drawPath(nose, Color(0xFF0F172A), style = Fill)
    drawLine(Color(0xFF0F172A), Offset(w * 0.45f, h * 0.68f), Offset(w * 0.45f, h * 0.77f), strokeWidth = w * 0.035f)
    drawLine(Color(0xFF0F172A), Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.77f), strokeWidth = w * 0.035f)
    drawLine(Color(0xFF0F172A), Offset(w * 0.55f, h * 0.68f), Offset(w * 0.55f, h * 0.77f), strokeWidth = w * 0.035f)
    // Accent corner stripe
    drawLine(accent, Offset(w * 0.16f, h * 0.84f), Offset(w * 0.84f, h * 0.84f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
}

private fun DrawScope.drawFortniteEmblem(w: Float, h: Float, corner: CornerRadius, isConsole: Boolean) {
    drawRoundRect(
        brush = Brush.linearGradient(
            if (isConsole) listOf(Color(0xFF0EA5E9), Color(0xFF4338CA))
            else listOf(Color(0xFF0094FF), Color(0xFF7C3AED))
        ),
        size = size,
        cornerRadius = corner
    )
    // Battle-bus cyan slash behind bold notched Fortnite F
    val fPath = Path().apply {
        moveTo(w * 0.30f, h * 0.20f)
        lineTo(w * 0.72f, h * 0.20f)
        lineTo(w * 0.68f, h * 0.35f)
        lineTo(w * 0.49f, h * 0.35f)
        lineTo(w * 0.49f, h * 0.45f)
        lineTo(w * 0.65f, h * 0.45f)
        lineTo(w * 0.62f, h * 0.58f)
        lineTo(w * 0.49f, h * 0.58f)
        lineTo(w * 0.49f, h * 0.80f)
        lineTo(w * 0.32f, h * 0.80f)
        close()
    }
    drawPath(fPath, Color.White, style = Fill)
}

private fun DrawScope.drawCs2Emblem(w: Float, h: Float, corner: CornerRadius) {
    // Signature CS2 Amber-Orange top-left + Deep Navy bottom-right diagonal split
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
        size = size,
        cornerRadius = corner
    )
    val orangeSplash = Path().apply {
        moveTo(0f, 0f)
        lineTo(w * 0.72f, 0f)
        lineTo(w * 0.36f, h)
        lineTo(0f, h)
        close()
    }
    drawPath(
        path = orangeSplash,
        brush = Brush.verticalGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C))),
        style = Fill
    )
    // Precision crosshair reticle + crisp CS2 center ring
    val cx = w * 0.52f
    val cy = h * 0.50f
    drawCircle(Color.White, radius = w * 0.23f, center = Offset(cx, cy), style = Stroke(width = w * 0.06f))
    drawCircle(Color(0xFFFACC15), radius = w * 0.07f, center = Offset(cx, cy))
    drawLine(Color.White, Offset(cx, cy - h * 0.31f), Offset(cx, cy - h * 0.14f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(cx, cy + h * 0.14f), Offset(cx, cy + h * 0.31f), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(cx - w * 0.31f, cy), Offset(cx - w * 0.14f, cy), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
    drawLine(Color.White, Offset(cx + w * 0.14f, cy), Offset(cx + w * 0.31f, cy), strokeWidth = w * 0.055f, cap = StrokeCap.Round)
}

private fun DrawScope.drawDota2Emblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFDC2626), Color(0xFF7F1D1D))),
        size = size,
        cornerRadius = corner
    )
    // Beveled inner frame
    drawRoundRect(
        color = Color(0xFF450A0A),
        topLeft = Offset(w * 0.16f, h * 0.16f),
        size = Size(w * 0.68f, h * 0.68f),
        cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
    )
    // Iconic Dota 2 River diagonal slash from bottom-left to top-right
    val river = Path().apply {
        moveTo(w * 0.22f, h * 0.66f)
        lineTo(w * 0.66f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.34f)
        lineTo(w * 0.34f, h * 0.78f)
        close()
    }
    drawPath(river, Color(0xFFEF4444), style = Fill)
    // Radiant top-left angular stone + Dire bottom-right angular stone
    val radiantStone = Path().apply {
        moveTo(w * 0.24f, h * 0.24f)
        lineTo(w * 0.42f, h * 0.24f)
        lineTo(w * 0.24f, h * 0.42f)
        close()
    }
    val direStone = Path().apply {
        moveTo(w * 0.76f, h * 0.76f)
        lineTo(w * 0.58f, h * 0.76f)
        lineTo(w * 0.76f, h * 0.58f)
        close()
    }
    drawPath(radiantStone, Color(0xFFFCA5A5), style = Fill)
    drawPath(direStone, Color(0xFFFCA5A5), style = Fill)
}

private fun DrawScope.drawApexEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFEF4444), Color(0xFF991B1B))),
        size = size,
        cornerRadius = corner
    )
    // Signature Apex Predator hollow tripod A crest
    val apexLeft = Path().apply {
        moveTo(w * 0.50f, h * 0.18f)
        lineTo(w * 0.50f, h * 0.38f)
        lineTo(w * 0.35f, h * 0.66f)
        lineTo(w * 0.45f, h * 0.76f)
        lineTo(w * 0.32f, h * 0.80f)
        lineTo(w * 0.20f, h * 0.70f)
        close()
    }
    val apexRight = Path().apply {
        moveTo(w * 0.50f, h * 0.18f)
        lineTo(w * 0.80f, h * 0.70f)
        lineTo(w * 0.68f, h * 0.80f)
        lineTo(w * 0.55f, h * 0.76f)
        lineTo(w * 0.65f, h * 0.66f)
        lineTo(w * 0.50f, h * 0.38f)
        close()
    }
    drawPath(apexLeft, Color.White, style = Fill)
    drawPath(apexRight, Color.White, style = Fill)
}

private fun DrawScope.drawOverwatchEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF27272A), Color(0xFF18181B))),
        size = size,
        cornerRadius = corner
    )
    val cx = w * 0.50f
    val cy = h * 0.50f
    val radius = w * 0.31f
    val ringTopLeft = Offset(cx - radius, cy - radius)
    val ringSize = Size(radius * 2f, radius * 2f)
    // Top orange arc + lower white/silver side arcs matching Overwatch emblem
    drawArc(
        color = Color(0xFFFF7A00),
        startAngle = 212f,
        sweepAngle = 116f,
        useCenter = false,
        topLeft = ringTopLeft,
        size = ringSize,
        style = Stroke(width = w * 0.085f, cap = StrokeCap.Butt)
    )
    drawArc(
        color = Color.White,
        startAngle = 340f,
        sweepAngle = 220f,
        useCenter = false,
        topLeft = ringTopLeft,
        size = ringSize,
        style = Stroke(width = w * 0.085f, cap = StrokeCap.Butt)
    )
    // Twin angled center chevron wings reaching up from the lower ring
    val leftWing = Path().apply {
        moveTo(w * 0.34f, h * 0.66f)
        lineTo(w * 0.48f, h * 0.36f)
        lineTo(w * 0.48f, h * 0.54f)
        lineTo(w * 0.40f, h * 0.70f)
        close()
    }
    val rightWing = Path().apply {
        moveTo(w * 0.66f, h * 0.66f)
        lineTo(w * 0.52f, h * 0.36f)
        lineTo(w * 0.52f, h * 0.54f)
        lineTo(w * 0.60f, h * 0.70f)
        close()
    }
    drawPath(leftWing, Color.White, style = Fill)
    drawPath(rightWing, Color.White, style = Fill)
}

private fun DrawScope.drawRocketLeagueEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF1E3A8A))),
        size = size,
        cornerRadius = corner
    )
    // Supersonic Shield crest with turbo orange streak and battle-car silhouette
    val shield = Path().apply {
        moveTo(w * 0.22f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.22f)
        lineTo(w * 0.78f, h * 0.52f)
        cubicTo(w * 0.78f, h * 0.70f, w * 0.62f, h * 0.80f, w * 0.50f, h * 0.84f)
        cubicTo(w * 0.38f, h * 0.80f, w * 0.22f, h * 0.70f, w * 0.22f, h * 0.52f)
        close()
    }
    drawPath(shield, Color(0xFF0F172A).copy(alpha = 0.72f), style = Fill)
    drawPath(shield, Color(0xFF38BDF8), style = Stroke(width = w * 0.045f, join = StrokeJoin.Round))
    // Side-view Octane wing + turbo boost flame
    val car = Path().apply {
        moveTo(w * 0.32f, h * 0.56f)
        lineTo(w * 0.44f, h * 0.40f)
        lineTo(w * 0.62f, h * 0.42f)
        lineTo(w * 0.72f, h * 0.56f)
        close()
    }
    drawPath(car, Color.White, style = Fill)
    drawCircle(Color(0xFFFF6D00), radius = w * 0.075f, center = Offset(w * 0.38f, h * 0.62f))
    drawCircle(Color(0xFFFF6D00), radius = w * 0.075f, center = Offset(w * 0.62f, h * 0.62f))
}

private fun DrawScope.drawMinecraftCreeperEmblem(w: Float, h: Float) {
    // Classic 8x8 pixelated Minecraft Creeper face
    drawRect(Color(0xFF22C55E), size = size)
    val cellW = w / 8f
    val cellH = h / 8f
    // Subtle mottled pixel grass tiles for authentic Minecraft texture
    val darkGreen = Color(0xFF15803D)
    val lightGreen = Color(0xFF4ADE80)
    listOf(0 to 0, 3 to 0, 6 to 1, 0 to 4, 7 to 3, 1 to 7, 6 to 7).forEach { (gx, gy) ->
        drawRect(darkGreen, Offset(gx * cellW, gy * cellH), Size(cellW, cellH))
    }
    listOf(1 to 0, 5 to 0, 7 to 5, 0 to 6, 4 to 7).forEach { (gx, gy) ->
        drawRect(lightGreen, Offset(gx * cellW, gy * cellH), Size(cellW, cellH))
    }
    // Creeper black eyes, nose & frown
    val creeperBlack = Color(0xFF090D16)
    // Left eye (cols 1..2, rows 2..3)
    drawRect(creeperBlack, Offset(1f * cellW, 2f * cellH), Size(2f * cellW, 2f * cellH))
    // Right eye (cols 5..6, rows 2..3)
    drawRect(creeperBlack, Offset(5f * cellW, 2f * cellH), Size(2f * cellW, 2f * cellH))
    // Center mouth bridge (cols 3..4, rows 4..6)
    drawRect(creeperBlack, Offset(3f * cellW, 4f * cellH), Size(2f * cellW, 2.2f * cellH))
    // Outer mouth legs (col 2 & col 5, rows 5..7)
    drawRect(creeperBlack, Offset(2f * cellW, 5f * cellH), Size(1f * cellW, 2.2f * cellH))
    drawRect(creeperBlack, Offset(5f * cellW, 5f * cellH), Size(1f * cellW, 2.2f * cellH))
}

private fun DrawScope.drawPubgHelmetEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFD97706), Color(0xFF292524))),
        size = size,
        cornerRadius = corner
    )
    // Iconic PUBG Level 3 Spetsnaz Helmet silhouette
    val dome = Path().apply {
        moveTo(w * 0.22f, h * 0.50f)
        cubicTo(w * 0.22f, h * 0.20f, w * 0.78f, h * 0.20f, w * 0.78f, h * 0.50f)
        lineTo(w * 0.80f, h * 0.74f)
        lineTo(w * 0.68f, h * 0.78f)
        lineTo(w * 0.32f, h * 0.78f)
        lineTo(w * 0.20f, h * 0.74f)
        close()
    }
    drawPath(
        path = dome,
        brush = Brush.verticalGradient(listOf(Color(0xFFE7E5E4), Color(0xFF78716C))),
        style = Fill
    )
    // Armored faceplate + dark rectangular eye slit
    drawRoundRect(
        color = Color(0xFF44403C),
        topLeft = Offset(w * 0.28f, h * 0.48f),
        size = Size(w * 0.44f, h * 0.26f),
        cornerRadius = CornerRadius(w * 0.06f, w * 0.06f)
    )
    drawRect(
        color = Color(0xFF090D16),
        topLeft = Offset(w * 0.34f, h * 0.54f),
        size = Size(w * 0.32f, h * 0.08f)
    )
    // Helmet weld seam
    drawLine(Color(0xFF292524), Offset(w * 0.50f, h * 0.25f), Offset(w * 0.50f, h * 0.46f), strokeWidth = w * 0.03f)
}

private fun DrawScope.drawFreeFireEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFF7A00), Color(0xFFDC2626))),
        size = size,
        cornerRadius = corner
    )
    // Stylized FF letterforms with signature combat knife cutting diagonally upward
    val leftF = Path().apply {
        moveTo(w * 0.24f, h * 0.28f)
        lineTo(w * 0.52f, h * 0.28f)
        lineTo(w * 0.49f, h * 0.40f)
        lineTo(w * 0.36f, h * 0.40f)
        lineTo(w * 0.34f, h * 0.48f)
        lineTo(w * 0.46f, h * 0.48f)
        lineTo(w * 0.44f, h * 0.58f)
        lineTo(w * 0.32f, h * 0.58f)
        lineTo(w * 0.28f, h * 0.76f)
        lineTo(w * 0.18f, h * 0.76f)
        close()
    }
    drawPath(leftF, Color.White, style = Fill)
    // Combat knife silhouette on right
    val knife = Path().apply {
        moveTo(w * 0.68f, h * 0.20f)
        lineTo(w * 0.76f, h * 0.36f)
        lineTo(w * 0.66f, h * 0.64f)
        lineTo(w * 0.72f, h * 0.66f)
        lineTo(w * 0.70f, h * 0.72f)
        lineTo(w * 0.63f, h * 0.70f)
        lineTo(w * 0.60f, h * 0.80f)
        lineTo(w * 0.54f, h * 0.78f)
        lineTo(w * 0.58f, h * 0.60f)
        close()
    }
    drawPath(knife, Color(0xFFFFFBEB), style = Fill)
}

private fun DrawScope.drawMlbbEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF312E81))),
        size = size,
        cornerRadius = corner
    )
    // Mythic winged greatsword + cyan starlight gem crest (distinct from Clash Royale crown)
    val leftWing = Path().apply {
        moveTo(w * 0.18f, h * 0.34f)
        lineTo(w * 0.44f, h * 0.46f)
        lineTo(w * 0.44f, h * 0.62f)
        lineTo(w * 0.22f, h * 0.52f)
        close()
    }
    val rightWing = Path().apply {
        moveTo(w * 0.82f, h * 0.34f)
        lineTo(w * 0.56f, h * 0.46f)
        lineTo(w * 0.56f, h * 0.62f)
        lineTo(w * 0.78f, h * 0.52f)
        close()
    }
    drawPath(leftWing, Color(0xFFFBBF24), style = Fill)
    drawPath(rightWing, Color(0xFFFBBF24), style = Fill)

    val blade = Path().apply {
        moveTo(w * 0.50f, h * 0.16f)
        lineTo(w * 0.58f, h * 0.36f)
        lineTo(w * 0.55f, h * 0.76f)
        lineTo(w * 0.45f, h * 0.76f)
        lineTo(w * 0.42f, h * 0.36f)
        close()
    }
    drawPath(blade, Color(0xFFFDE68A), style = Fill)
    drawCircle(Color(0xFF22D3EE), radius = w * 0.075f, center = Offset(w * 0.50f, h * 0.48f))
}

private fun DrawScope.drawGenshinEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFF1E1B4B))),
        size = size,
        cornerRadius = corner
    )
    // Shimmering 4-point Primogem with luminous faceted core
    val primogem = Path().apply {
        moveTo(w * 0.50f, h * 0.14f)
        lineTo(w * 0.60f, h * 0.40f)
        lineTo(w * 0.86f, h * 0.50f)
        lineTo(w * 0.60f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.86f)
        lineTo(w * 0.40f, h * 0.60f)
        lineTo(w * 0.14f, h * 0.50f)
        lineTo(w * 0.40f, h * 0.40f)
        close()
    }
    drawPath(
        path = primogem,
        brush = Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFA5F3FC), Color(0xFFFDE68A))),
        style = Fill
    )
    drawLine(Color(0xFF6D28D9).copy(alpha = 0.45f), Offset(w * 0.50f, h * 0.24f), Offset(w * 0.50f, h * 0.76f), strokeWidth = w * 0.025f)
    drawLine(Color(0xFF6D28D9).copy(alpha = 0.45f), Offset(w * 0.24f, h * 0.50f), Offset(w * 0.76f, h * 0.50f), strokeWidth = w * 0.025f)
}

private fun DrawScope.drawClashRoyaleEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF1E40AF))),
        size = size,
        cornerRadius = corner
    )
    // Iconic King's Gold Crown with rounded orbs and ruby front gem
    val crown = Path().apply {
        moveTo(w * 0.20f, h * 0.38f)
        lineTo(w * 0.36f, h * 0.52f)
        lineTo(w * 0.50f, h * 0.28f)
        lineTo(w * 0.64f, h * 0.52f)
        lineTo(w * 0.80f, h * 0.38f)
        lineTo(w * 0.74f, h * 0.72f)
        lineTo(w * 0.26f, h * 0.72f)
        close()
    }
    drawPath(
        path = crown,
        brush = Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFD97706))),
        style = Fill
    )
    drawCircle(Color(0xFFFDE047), radius = w * 0.055f, center = Offset(w * 0.20f, h * 0.34f))
    drawCircle(Color(0xFFFDE047), radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.24f))
    drawCircle(Color(0xFFFDE047), radius = w * 0.055f, center = Offset(w * 0.80f, h * 0.34f))
    // Center ruby jewel + gold band
    drawRoundRect(Color(0xFFB45309), Offset(w * 0.26f, h * 0.67f), Size(w * 0.48f, h * 0.09f), CornerRadius(w * 0.04f, w * 0.04f))
    drawCircle(Color(0xFFEF4444), radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.58f))
}

private fun DrawScope.drawBrawlStarsEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFFACC15), Color(0xFFEA580C))),
        size = size,
        cornerRadius = corner
    )
    // Iconic Brawl Stars cartoon pirate skull with fierce angled brows & grin
    drawCircle(Color(0xFF18181B), radius = w * 0.31f, center = Offset(w * 0.50f, h * 0.48f))
    drawCircle(Color.White, radius = w * 0.25f, center = Offset(w * 0.50f, h * 0.46f))
    drawRoundRect(Color(0xFF18181B), Offset(w * 0.30f, h * 0.59f), Size(w * 0.40f, h * 0.20f), CornerRadius(w * 0.08f, w * 0.08f))
    drawRoundRect(Color.White, Offset(w * 0.35f, h * 0.61f), Size(w * 0.30f, h * 0.13f), CornerRadius(w * 0.05f, w * 0.05f))
    // Fierce angled eyes (X/slash brow style)
    val leftEye = Path().apply {
        moveTo(w * 0.33f, h * 0.42f)
        lineTo(w * 0.45f, h * 0.48f)
        lineTo(w * 0.36f, h * 0.54f)
        close()
    }
    val rightEye = Path().apply {
        moveTo(w * 0.67f, h * 0.42f)
        lineTo(w * 0.55f, h * 0.48f)
        lineTo(w * 0.64f, h * 0.54f)
        close()
    }
    drawPath(leftEye, Color(0xFF18181B), style = Fill)
    drawPath(rightEye, Color(0xFF18181B), style = Fill)
    // Teeth dividers
    drawLine(Color(0xFF18181B), Offset(w * 0.44f, h * 0.62f), Offset(w * 0.44f, h * 0.74f), strokeWidth = w * 0.03f)
    drawLine(Color(0xFF18181B), Offset(w * 0.50f, h * 0.62f), Offset(w * 0.50f, h * 0.74f), strokeWidth = w * 0.03f)
    drawLine(Color(0xFF18181B), Offset(w * 0.56f, h * 0.62f), Offset(w * 0.56f, h * 0.74f), strokeWidth = w * 0.03f)
}

private fun DrawScope.drawWildRiftEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFF1D4ED8))),
        size = size,
        cornerRadius = corner
    )
    // Wild Rift twin winged W crest + top gold accent diamond
    val wShape = Path().apply {
        moveTo(w * 0.16f, h * 0.28f)
        lineTo(w * 0.32f, h * 0.28f)
        lineTo(w * 0.42f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.40f)
        lineTo(w * 0.58f, h * 0.60f)
        lineTo(w * 0.68f, h * 0.28f)
        lineTo(w * 0.84f, h * 0.28f)
        lineTo(w * 0.64f, h * 0.76f)
        lineTo(w * 0.54f, h * 0.76f)
        lineTo(w * 0.50f, h * 0.62f)
        lineTo(w * 0.46f, h * 0.76f)
        lineTo(w * 0.36f, h * 0.76f)
        close()
    }
    drawPath(wShape, Color.White, style = Fill)
    val diamond = Path().apply {
        moveTo(w * 0.50f, h * 0.18f)
        lineTo(w * 0.56f, h * 0.26f)
        lineTo(w * 0.50f, h * 0.34f)
        lineTo(w * 0.44f, h * 0.26f)
        close()
    }
    drawPath(diamond, Color(0xFFFDE047), style = Fill)
}

private fun DrawScope.drawEaFcEmblem(w: Float, h: Float, corner: CornerRadius) {
    // Official EA SPORTS FC pitch-black & neon-green triangular prism crest
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF052E16))),
        size = size,
        cornerRadius = corner
    )
    val outerTriangle = Path().apply {
        moveTo(w * 0.20f, h * 0.26f)
        lineTo(w * 0.80f, h * 0.26f)
        lineTo(w * 0.50f, h * 0.80f)
        close()
    }
    drawPath(outerTriangle, Color(0xFF22C55E), style = Stroke(width = w * 0.065f, join = StrokeJoin.Round))
    // Stylized geometric F + C bars inside the triangle
    val fcF = Path().apply {
        moveTo(w * 0.36f, h * 0.35f)
        lineTo(w * 0.52f, h * 0.35f)
        lineTo(w * 0.49f, h * 0.43f)
        lineTo(w * 0.42f, h * 0.43f)
        lineTo(w * 0.45f, h * 0.50f)
        lineTo(w * 0.52f, h * 0.50f)
        lineTo(w * 0.50f, h * 0.58f)
        lineTo(w * 0.45f, h * 0.58f)
        lineTo(w * 0.49f, h * 0.66f)
        lineTo(w * 0.42f, h * 0.66f)
        close()
    }
    drawPath(fcF, Color.White, style = Fill)
    drawArc(
        color = Color(0xFF4ADE80),
        startAngle = -55f,
        sweepAngle = -250f,
        useCenter = false,
        topLeft = Offset(w * 0.49f, h * 0.35f),
        size = Size(w * 0.17f, h * 0.19f),
        style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawGtaOnlineEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF06B6D4), Color(0xFFDB2777))),
        size = size,
        cornerRadius = corner
    )
    // Iconic Roman V with thick dark outline & green dollar sash
    val vPath = Path().apply {
        moveTo(w * 0.24f, h * 0.22f)
        lineTo(w * 0.42f, h * 0.22f)
        lineTo(w * 0.50f, h * 0.56f)
        lineTo(w * 0.58f, h * 0.22f)
        lineTo(w * 0.76f, h * 0.22f)
        lineTo(w * 0.58f, h * 0.78f)
        lineTo(w * 0.42f, h * 0.78f)
        close()
    }
    drawPath(vPath, Color(0xFF090D16), style = Stroke(width = w * 0.08f, join = StrokeJoin.Round))
    drawPath(vPath, Color.White, style = Fill)
    // Signature GTA V cash-green ribbon bar across lower V
    drawRoundRect(
        color = Color(0xFF22C55E),
        topLeft = Offset(w * 0.28f, h * 0.56f),
        size = Size(w * 0.44f, h * 0.14f),
        cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
    )
}

private fun DrawScope.drawWarzoneEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFF1E293B))),
        size = size,
        cornerRadius = corner
    )
    // Segmented Warzone tactical circle + sharp stencil W wing crest
    val cx = w * 0.50f
    val cy = h * 0.50f
    val radius = w * 0.34f
    val topLeft = Offset(cx - radius, cy - radius)
    val arcSize = Size(radius * 2f, radius * 2f)
    for (angle in listOf(-65f, 25f, 115f, 205f)) {
        drawArc(
            color = Color(0xFFFDE047),
            startAngle = angle,
            sweepAngle = 50f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = w * 0.055f, cap = StrokeCap.Round)
        )
    }
    val wStencil = Path().apply {
        moveTo(w * 0.25f, h * 0.34f)
        lineTo(w * 0.36f, h * 0.34f)
        lineTo(w * 0.42f, h * 0.56f)
        lineTo(w * 0.50f, h * 0.40f)
        lineTo(w * 0.58f, h * 0.56f)
        lineTo(w * 0.64f, h * 0.34f)
        lineTo(w * 0.75f, h * 0.34f)
        lineTo(w * 0.62f, h * 0.70f)
        lineTo(w * 0.50f, h * 0.54f)
        lineTo(w * 0.38f, h * 0.70f)
        close()
    }
    drawPath(wStencil, Color.White, style = Fill)
}

private fun DrawScope.drawRainbowSixEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A))),
        size = size,
        cornerRadius = corner
    )
    // Iconic Canary Gold stencil 6 with integrated pistol silhouette inside lower loop
    val sixOuter = Path().apply {
        moveTo(w * 0.66f, h * 0.18f)
        lineTo(w * 0.42f, h * 0.18f)
        lineTo(w * 0.28f, h * 0.46f)
        lineTo(w * 0.28f, h * 0.80f)
        lineTo(w * 0.72f, h * 0.80f)
        lineTo(w * 0.72f, h * 0.44f)
        lineTo(w * 0.43f, h * 0.44f)
        lineTo(w * 0.49f, h * 0.32f)
        lineTo(w * 0.66f, h * 0.32f)
        close()
    }
    drawPath(sixOuter, Color(0xFFFACC15), style = Fill)
    // Negative-space tactical pistol grip + barrel inside the 6's lower loop
    val pistolCutout = Path().apply {
        moveTo(w * 0.39f, h * 0.53f)
        lineTo(w * 0.62f, h * 0.53f)
        lineTo(w * 0.62f, h * 0.60f)
        lineTo(w * 0.50f, h * 0.60f)
        lineTo(w * 0.46f, h * 0.72f)
        lineTo(w * 0.38f, h * 0.72f)
        close()
    }
    drawPath(pistolCutout, Color(0xFF0F172A), style = Fill)
}

private fun DrawScope.drawNba2kEmblem(w: Float, h: Float, corner: CornerRadius) {
    // Classic Royal Blue & Scarlet NBA hardwood background with textured orange basketball
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(Color(0xFF1D4ED8), Color(0xFFDC2626))),
        size = size,
        cornerRadius = corner
    )
    val cx = w * 0.50f
    val cy = h * 0.50f
    val r = w * 0.33f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFFFB923C), Color(0xFFEA580C), Color(0xFF9A3412)),
            center = Offset(cx - r * 0.25f, cy - r * 0.25f),
            radius = r * 1.3f
        ),
        radius = r,
        center = Offset(cx, cy)
    )
    drawCircle(Color(0xFF1E293B), radius = r, center = Offset(cx, cy), style = Stroke(width = w * 0.04f))
    // Basketball seam lines (equator, meridian, and curved side arcs)
    drawLine(Color(0xFF1E293B), Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = w * 0.032f)
    drawLine(Color(0xFF1E293B), Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = w * 0.032f)
    drawArc(
        color = Color(0xFF1E293B),
        startAngle = -55f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx - r * 1.05f, cy - r * 0.72f),
        size = Size(r * 0.78f, r * 1.44f),
        style = Stroke(width = w * 0.03f, cap = StrokeCap.Round)
    )
    drawArc(
        color = Color(0xFF1E293B),
        startAngle = 125f,
        sweepAngle = 110f,
        useCenter = false,
        topLeft = Offset(cx + r * 0.27f, cy - r * 0.72f),
        size = Size(r * 0.78f, r * 1.44f),
        style = Stroke(width = w * 0.03f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawDestinyEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF0F172A))),
        size = size,
        cornerRadius = corner
    )
    // Iconic Destiny 2 three-pronged Tricorn emblem with curved waist
    val tricorn = Path().apply {
        moveTo(w * 0.50f, h * 0.16f)
        cubicTo(w * 0.56f, h * 0.34f, w * 0.62f, h * 0.44f, w * 0.80f, h * 0.74f)
        lineTo(w * 0.64f, h * 0.74f)
        lineTo(w * 0.50f, h * 0.56f)
        lineTo(w * 0.36f, h * 0.74f)
        lineTo(w * 0.20f, h * 0.74f)
        cubicTo(w * 0.38f, h * 0.44f, w * 0.44f, h * 0.34f, w * 0.50f, h * 0.16f)
        close()
    }
    drawPath(tricorn, Color.White, style = Fill)
    drawCircle(Color(0xFF0F172A), radius = w * 0.075f, center = Offset(w * 0.50f, h * 0.72f))
}

private fun DrawScope.drawFallbackEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF00E676))),
        size = size,
        cornerRadius = corner
    )
    drawCircle(Color(0xFF0E1526), radius = w * 0.12f, center = Offset(w * 0.38f, h * 0.50f))
    drawCircle(Color(0xFF0E1526), radius = w * 0.12f, center = Offset(w * 0.62f, h * 0.50f))
}
