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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom vector emblems for each of the 12 monitored services in NetGate's Down Sites monitor.
 * Every service has its own recognizable silhouette and palette plus an accessible contentDescription.
 */
@Composable
fun ServiceLogoBadge(
    serviceId: String,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    val cornerRadius = size * 0.28f
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .border(0.85.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(cornerRadius))
            .semantics { contentDescription = serviceLogoAccessibilityLabel(serviceId) }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val corner = CornerRadius(w * 0.28f, w * 0.28f)

            when (serviceId) {
                "youtube" -> drawYouTubeEmblem(w, h, corner)
                "cloudflare" -> drawCloudflareEmblem(w, h, corner)
                "whatsapp" -> drawWhatsAppEmblem(w, h, corner)
                "github" -> drawGitHubEmblem(w, h, corner)
                "netflix" -> drawNetflixEmblem(w, h, corner)
                "playstation" -> drawPlayStationEmblem(w, h, corner)
                "discord" -> drawDiscordEmblem(w, h, corner)
                "steam" -> drawSteamEmblem(w, h, corner)
                "google" -> drawGoogleEmblem(w, h, corner)
                "spotify" -> drawSpotifyEmblem(w, h, corner)
                "xbox" -> drawXboxEmblem(w, h, corner)
                "x" -> drawXEmblem(w, h, corner)
                else -> drawGenericServiceEmblem(w, h, corner)
            }
        }
    }
}

fun serviceLogoAccessibilityLabel(serviceId: String): String = when (serviceId) {
    "youtube" -> "YouTube logo"
    "cloudflare" -> "Cloudflare logo"
    "whatsapp" -> "WhatsApp logo"
    "github" -> "GitHub logo"
    "netflix" -> "Netflix logo"
    "playstation" -> "PlayStation logo"
    "discord" -> "Discord logo"
    "steam" -> "Steam logo"
    "google" -> "Google logo"
    "spotify" -> "Spotify logo"
    "xbox" -> "Xbox Live logo"
    "x" -> "X logo"
    else -> "Service logo"
}

private fun DrawScope.drawYouTubeEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFFF1F1F), Color(0xFFCC0000))),
        size = Size(w, h),
        cornerRadius = corner
    )
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(w * 0.17f, h * 0.27f),
        size = Size(w * 0.66f, h * 0.46f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
    val play = Path().apply {
        moveTo(w * 0.43f, h * 0.38f)
        lineTo(w * 0.63f, h * 0.50f)
        lineTo(w * 0.43f, h * 0.62f)
        close()
    }
    drawPath(play, color = Color(0xFFE10000))
}

private fun DrawScope.drawCloudflareEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFFF38020), Color(0xFFFAAD3F))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Stylized cloud silhouette
    drawCircle(Color.White, radius = w * 0.17f, center = Offset(w * 0.43f, h * 0.51f))
    drawCircle(Color.White, radius = w * 0.13f, center = Offset(w * 0.61f, h * 0.55f))
    drawCircle(Color.White, radius = w * 0.11f, center = Offset(w * 0.28f, h * 0.57f))
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(w * 0.22f, h * 0.56f),
        size = Size(w * 0.56f, h * 0.15f),
        cornerRadius = CornerRadius(w * 0.07f, w * 0.07f)
    )
}

private fun DrawScope.drawWhatsAppEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF2EDB6E), Color(0xFF16A34A))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Speech bubble outline
    drawCircle(
        color = Color.White,
        radius = w * 0.29f,
        center = Offset(w * 0.50f, h * 0.48f),
        style = Stroke(width = w * 0.07f)
    )
    val tail = Path().apply {
        moveTo(w * 0.27f, h * 0.67f)
        lineTo(w * 0.21f, h * 0.80f)
        lineTo(w * 0.38f, h * 0.74f)
        close()
    }
    drawPath(tail, color = Color.White)
    // Handset arc
    val phone = Path().apply {
        moveTo(w * 0.39f, h * 0.38f)
        quadraticTo(w * 0.44f, h * 0.55f, w * 0.60f, h * 0.59f)
    }
    drawPath(
        path = phone,
        color = Color.White,
        style = Stroke(width = w * 0.085f, cap = StrokeCap.Round)
    )
}

private fun DrawScope.drawGitHubEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF24292F), Color(0xFF111418))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Minimal cat-head silhouette
    drawCircle(Color.White, radius = w * 0.25f, center = Offset(w * 0.50f, h * 0.54f))
    val leftEar = Path().apply {
        moveTo(w * 0.28f, h * 0.45f)
        lineTo(w * 0.30f, h * 0.24f)
        lineTo(w * 0.44f, h * 0.34f)
        close()
    }
    val rightEar = Path().apply {
        moveTo(w * 0.72f, h * 0.45f)
        lineTo(w * 0.70f, h * 0.24f)
        lineTo(w * 0.56f, h * 0.34f)
        close()
    }
    drawPath(leftEar, color = Color.White)
    drawPath(rightEar, color = Color.White)
    // Visor cutout
    drawCircle(Color(0xFF181C21), radius = w * 0.055f, center = Offset(w * 0.41f, h * 0.54f))
    drawCircle(Color(0xFF181C21), radius = w * 0.055f, center = Offset(w * 0.59f, h * 0.54f))
}

private fun DrawScope.drawNetflixEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF18181B), Color(0xFF09090B))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Stylized ribbon "N"
    val darkRed = Color(0xFFB20710)
    val brightRed = Color(0xFFE50914)
    drawRect(color = darkRed, topLeft = Offset(w * 0.29f, h * 0.22f), size = Size(w * 0.12f, h * 0.56f))
    drawRect(color = darkRed, topLeft = Offset(w * 0.59f, h * 0.22f), size = Size(w * 0.12f, h * 0.56f))
    val diag = Path().apply {
        moveTo(w * 0.29f, h * 0.22f)
        lineTo(w * 0.41f, h * 0.22f)
        lineTo(w * 0.71f, h * 0.78f)
        lineTo(w * 0.59f, h * 0.78f)
        close()
    }
    drawPath(diag, color = brightRed)
}

private fun DrawScope.drawPlayStationEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF00439C), Color(0xFF002766))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // PlayStation geometric "P" stem + "S" sweep
    drawRect(color = Color.White, topLeft = Offset(w * 0.40f, h * 0.22f), size = Size(w * 0.10f, h * 0.54f))
    drawArc(
        color = Color.White,
        startAngle = -90f,
        sweepAngle = 195f,
        useCenter = false,
        topLeft = Offset(w * 0.42f, h * 0.24f),
        size = Size(w * 0.26f, h * 0.24f),
        style = Stroke(width = w * 0.08f, cap = StrokeCap.Round)
    )
    val base = Path().apply {
        moveTo(w * 0.22f, h * 0.68f)
        quadraticTo(w * 0.48f, h * 0.58f, w * 0.78f, h * 0.66f)
    }
    drawPath(base, color = Color(0xFF60A5FA), style = Stroke(width = w * 0.07f, cap = StrokeCap.Round))
}

private fun DrawScope.drawDiscordEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF6975FF), Color(0xFF4752C4))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Controller-mask silhouette
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(w * 0.22f, h * 0.30f),
        size = Size(w * 0.56f, h * 0.40f),
        cornerRadius = CornerRadius(w * 0.18f, w * 0.18f)
    )
    val leftFoot = Path().apply {
        moveTo(w * 0.26f, h * 0.65f)
        lineTo(w * 0.36f, h * 0.75f)
        lineTo(w * 0.43f, h * 0.66f)
        close()
    }
    val rightFoot = Path().apply {
        moveTo(w * 0.74f, h * 0.65f)
        lineTo(w * 0.64f, h * 0.75f)
        lineTo(w * 0.57f, h * 0.66f)
        close()
    }
    drawPath(leftFoot, color = Color.White)
    drawPath(rightFoot, color = Color.White)
    drawCircle(Color(0xFF5865F2), radius = w * 0.075f, center = Offset(w * 0.39f, h * 0.50f))
    drawCircle(Color(0xFF5865F2), radius = w * 0.075f, center = Offset(w * 0.61f, h * 0.50f))
}

private fun DrawScope.drawSteamEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF1B2838), Color(0xFF114B73))),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Crank-arm piston icon
    drawLine(
        color = Color.White,
        start = Offset(w * 0.24f, h * 0.62f),
        end = Offset(w * 0.60f, h * 0.39f),
        strokeWidth = w * 0.11f,
        cap = StrokeCap.Round
    )
    drawCircle(Color.White, radius = w * 0.16f, center = Offset(w * 0.62f, h * 0.38f))
    drawCircle(Color(0xFF163853), radius = w * 0.08f, center = Offset(w * 0.62f, h * 0.38f))
    drawCircle(Color.White, radius = w * 0.11f, center = Offset(w * 0.32f, h * 0.64f))
    drawCircle(Color(0xFF163853), radius = w * 0.05f, center = Offset(w * 0.32f, h * 0.64f))
}

private fun DrawScope.drawGoogleEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        color = Color(0xFFF8FAFC),
        size = Size(w, h),
        cornerRadius = corner
    )
    val stroke = Stroke(width = w * 0.14f, cap = StrokeCap.Butt)
    val inset = w * 0.24f
    val arcSize = Size(w - inset * 2f, h - inset * 2f)
    val tl = Offset(inset, inset)
    drawArc(Color(0xFFEA4335), startAngle = 210f, sweepAngle = 110f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
    drawArc(Color(0xFFFBBC05), startAngle = 140f, sweepAngle = 70f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
    drawArc(Color(0xFF34A853), startAngle = 40f, sweepAngle = 100f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
    drawArc(Color(0xFF4285F4), startAngle = -10f, sweepAngle = 55f, useCenter = false, topLeft = tl, size = arcSize, style = stroke)
    drawLine(
        color = Color(0xFF4285F4),
        start = Offset(w * 0.50f, h * 0.50f),
        end = Offset(w * 0.78f, h * 0.50f),
        strokeWidth = w * 0.13f,
        cap = StrokeCap.Butt
    )
}

private fun DrawScope.drawSpotifyEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF22E06B), Color(0xFF1DB954))),
        size = Size(w, h),
        cornerRadius = corner
    )
    val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val wave1 = Path().apply {
        moveTo(w * 0.24f, h * 0.40f)
        quadraticTo(w * 0.50f, h * 0.28f, w * 0.78f, h * 0.42f)
    }
    val wave2 = Path().apply {
        moveTo(w * 0.28f, h * 0.55f)
        quadraticTo(w * 0.50f, h * 0.45f, w * 0.73f, h * 0.56f)
    }
    val wave3 = Path().apply {
        moveTo(w * 0.32f, h * 0.69f)
        quadraticTo(w * 0.50f, h * 0.61f, w * 0.68f, h * 0.70f)
    }
    drawPath(wave1, color = Color(0xFF0A0F0D), style = stroke)
    drawPath(wave2, color = Color(0xFF0A0F0D), style = stroke)
    drawPath(wave3, color = Color(0xFF0A0F0D), style = stroke)
}

private fun DrawScope.drawXboxEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF26A637), Color(0xFF107C10))),
        size = Size(w, h),
        cornerRadius = corner
    )
    drawCircle(
        color = Color.White,
        radius = w * 0.29f,
        center = Offset(w * 0.50f, h * 0.50f),
        style = Stroke(width = w * 0.06f)
    )
    val slash1 = Path().apply {
        moveTo(w * 0.30f, h * 0.30f)
        quadraticTo(w * 0.50f, h * 0.45f, w * 0.70f, h * 0.70f)
    }
    val slash2 = Path().apply {
        moveTo(w * 0.70f, h * 0.30f)
        quadraticTo(w * 0.50f, h * 0.45f, w * 0.30f, h * 0.70f)
    }
    drawPath(slash1, color = Color.White, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round))
    drawPath(slash2, color = Color.White, style = Stroke(width = w * 0.085f, cap = StrokeCap.Round))
}

private fun DrawScope.drawXEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF1E2025), Color(0xFF050608))),
        size = Size(w, h),
        cornerRadius = corner
    )
    drawLine(
        color = Color.White,
        start = Offset(w * 0.28f, h * 0.26f),
        end = Offset(w * 0.72f, h * 0.74f),
        strokeWidth = w * 0.11f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White,
        start = Offset(w * 0.72f, h * 0.26f),
        end = Offset(w * 0.28f, h * 0.74f),
        strokeWidth = w * 0.09f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawGenericServiceEmblem(w: Float, h: Float, corner: CornerRadius) {
    drawRoundRect(
        brush = Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))),
        size = Size(w, h),
        cornerRadius = corner
    )
    drawCircle(
        color = Color(0xFF94A3B8),
        radius = w * 0.24f,
        center = Offset(w * 0.5f, h * 0.5f),
        style = Stroke(width = w * 0.08f)
    )
}
