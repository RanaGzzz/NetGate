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
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom vector emblems for all 25 game titles in NetGate's Game Latency catalog.
 * Rendered using vibrant official brand gradients and sharp vector paths on translucent frosted badges.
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
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = this.size.width
            val h = this.size.height
            val r = w * 0.24f
            val corner = CornerRadius(r, r)

            when (gameId) {
                "valorant" -> {
                    // Valorant Radiant Crimson-Coral gradient
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFF4655), Color(0xFFBD1E2D))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val p1 = Path().apply {
                        moveTo(w * 0.25f, h * 0.26f)
                        lineTo(w * 0.44f, h * 0.26f)
                        lineTo(w * 0.52f, h * 0.76f)
                        lineTo(w * 0.38f, h * 0.76f)
                        close()
                    }
                    val p2 = Path().apply {
                        moveTo(w * 0.60f, h * 0.26f)
                        lineTo(w * 0.76f, h * 0.26f)
                        lineTo(w * 0.63f, h * 0.52f)
                        lineTo(w * 0.52f, h * 0.52f)
                        close()
                    }
                    drawPath(p1, Color.White, style = Fill)
                    drawPath(p2, Color.White, style = Fill)
                }

                "league" -> {
                    // Hextech Royal Blue & Cyan gradient with Gold L crest
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF0052CC), Color(0xFF091A38))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = Color(0xFFFFD700).copy(alpha = 0.75f),
                        size = this.size,
                        cornerRadius = corner,
                        style = Stroke(width = w * 0.045f)
                    )
                    val lPath = Path().apply {
                        moveTo(w * 0.32f, h * 0.24f)
                        lineTo(w * 0.46f, h * 0.24f)
                        lineTo(w * 0.46f, h * 0.64f)
                        lineTo(w * 0.72f, h * 0.64f)
                        lineTo(w * 0.72f, h * 0.76f)
                        lineTo(w * 0.32f, h * 0.76f)
                        close()
                    }
                    drawPath(lPath, Color(0xFFFFD700), style = Fill)
                    drawCircle(Color(0xFF00E5FF), radius = w * 0.08f, center = Offset(w * 0.66f, h * 0.35f))
                }

                "cod", "codm" -> {
                    // Military tactical olive & bronze gradient with gold skull/insignia
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF556B2F), Color(0xFF283618))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = Color(0xFFFFD54F),
                        size = this.size,
                        cornerRadius = corner,
                        style = Stroke(width = w * 0.04f)
                    )
                    drawCircle(Color(0xFFFFD54F), radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.42f))
                    drawCircle(Color(0xFF283618), radius = w * 0.045f, center = Offset(w * 0.44f, h * 0.40f))
                    drawCircle(Color(0xFF283618), radius = w * 0.045f, center = Offset(w * 0.56f, h * 0.40f))
                    val jaw = Path().apply {
                        moveTo(w * 0.42f, h * 0.58f)
                        lineTo(w * 0.58f, h * 0.58f)
                        lineTo(w * 0.55f, h * 0.70f)
                        lineTo(w * 0.45f, h * 0.70f)
                        close()
                    }
                    drawPath(jaw, Color(0xFFFFD54F), style = Fill)
                }

                "fortnite", "fortnite_c" -> {
                    // Electric Blue & Violet Battle Royale gradient with bold white F
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF0094FF), Color(0xFF6B21A8))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val fPath = Path().apply {
                        moveTo(w * 0.30f, h * 0.22f)
                        lineTo(w * 0.70f, h * 0.22f)
                        lineTo(w * 0.70f, h * 0.36f)
                        lineTo(w * 0.48f, h * 0.36f)
                        lineTo(w * 0.48f, h * 0.46f)
                        lineTo(w * 0.65f, h * 0.46f)
                        lineTo(w * 0.65f, h * 0.58f)
                        lineTo(w * 0.48f, h * 0.58f)
                        lineTo(w * 0.48f, h * 0.78f)
                        lineTo(w * 0.30f, h * 0.78f)
                        close()
                    }
                    drawPath(fPath, Color.White, style = Fill)
                }

                "cs2" -> {
                    // Iconic CS2 Tactical Amber & Flame Orange gradient
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFD97706))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    // Tactical CT silhouette cut in dark slate
                    val sniper = Path().apply {
                        moveTo(w * 0.30f, h * 0.30f)
                        lineTo(w * 0.42f, h * 0.24f)
                        lineTo(w * 0.46f, h * 0.38f)
                        lineTo(w * 0.72f, h * 0.44f)
                        lineTo(w * 0.72f, h * 0.52f)
                        lineTo(w * 0.46f, h * 0.52f)
                        lineTo(w * 0.48f, h * 0.76f)
                        lineTo(w * 0.34f, h * 0.76f)
                        lineTo(w * 0.36f, h * 0.48f)
                        close()
                    }
                    drawPath(sniper, Color(0xFF1E293B), style = Fill)
                    drawCircle(Color.White, radius = w * 0.05f, center = Offset(w * 0.40f, h * 0.22f))
                }

                "dota2" -> {
                    // Volcanic Radiant Red & Ruby gradient with magma rift
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFEF4444), Color(0xFF991B1B))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val rift = Path().apply {
                        moveTo(w * 0.22f, h * 0.74f)
                        lineTo(w * 0.74f, h * 0.22f)
                        lineTo(w * 0.80f, h * 0.28f)
                        lineTo(w * 0.28f, h * 0.80f)
                        close()
                    }
                    drawPath(rift, Color(0xFFFFD54F), style = Fill)
                    drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.32f, h * 0.36f))
                    drawCircle(Color.White, radius = w * 0.07f, center = Offset(w * 0.68f, h * 0.66f))
                }

                "apex" -> {
                    // Fiery Apex Vermilion & Ruby gradient with sharp predatory A
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFF3B30), Color(0xFFB91C1C))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val aPath = Path().apply {
                        moveTo(w * 0.50f, h * 0.20f)
                        lineTo(w * 0.76f, h * 0.76f)
                        lineTo(w * 0.60f, h * 0.76f)
                        lineTo(w * 0.50f, h * 0.52f)
                        lineTo(w * 0.40f, h * 0.76f)
                        lineTo(w * 0.24f, h * 0.76f)
                        close()
                    }
                    drawPath(aPath, Color.White, style = Fill)
                    drawCircle(Color(0xFFB91C1C), radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.38f))
                }

                "overwatch" -> {
                    // Solar Overwatch Orange & Chrome gradient
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFF7A00), Color(0xFFD9480F))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawCircle(
                        color = Color.White,
                        radius = w * 0.30f,
                        center = Offset(w * 0.5f, h * 0.5f),
                        style = Stroke(width = w * 0.08f)
                    )
                    val split1 = Path().apply {
                        moveTo(w * 0.44f, h * 0.24f)
                        lineTo(w * 0.56f, h * 0.24f)
                        lineTo(w * 0.50f, h * 0.55f)
                        close()
                    }
                    drawPath(split1, Color.White, style = Fill)
                }

                "rocket" -> {
                    // Octane Dual Boost Turbo Blue & Flame Orange
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF0091FF), Color(0xFFFF6D00))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val rocket = Path().apply {
                        moveTo(w * 0.50f, h * 0.20f)
                        lineTo(w * 0.68f, h * 0.52f)
                        lineTo(w * 0.58f, h * 0.76f)
                        lineTo(w * 0.50f, h * 0.64f)
                        lineTo(w * 0.42f, h * 0.76f)
                        lineTo(w * 0.32f, h * 0.52f)
                        close()
                    }
                    drawPath(rocket, Color.White, style = Fill)
                }

                "minecraft" -> {
                    // Minecraft Grass Block with bright top and warm earth base
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color(0xFF22C55E), Color(0xFF15803D))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    // Pixelated earth bottom
                    drawRect(Color(0xFF78350F), topLeft = Offset(0f, h * 0.60f), size = Size(w, h * 0.40f))
                    // Creeper eyes & mouth in clean slate
                    drawRect(Color(0xFF0F172A), topLeft = Offset(w * 0.26f, h * 0.26f), size = Size(w * 0.16f, h * 0.16f))
                    drawRect(Color(0xFF0F172A), topLeft = Offset(w * 0.58f, h * 0.26f), size = Size(w * 0.16f, h * 0.16f))
                    drawRect(Color(0xFF0F172A), topLeft = Offset(w * 0.42f, h * 0.42f), size = Size(w * 0.16f, h * 0.18f))
                }

                "pubgm" -> {
                    // Battlegrounds Golden Amber & Bronze gradient with Level 3 Helmet
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFB45309))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        size = this.size,
                        cornerRadius = corner,
                        style = Stroke(width = w * 0.04f)
                    )
                    drawArc(
                        color = Color.White,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = true,
                        topLeft = Offset(w * 0.22f, h * 0.26f),
                        size = Size(w * 0.56f, h * 0.48f)
                    )
                    drawRect(Color(0xFF1E293B), topLeft = Offset(w * 0.30f, h * 0.48f), size = Size(w * 0.40f, h * 0.10f))
                }

                "freefire" -> {
                    // Garena Flame Orange & Crimson gradient
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFF7A00), Color(0xFFDC2626))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val flame = Path().apply {
                        moveTo(w * 0.50f, h * 0.20f)
                        cubicTo(w * 0.65f, h * 0.35f, w * 0.74f, h * 0.52f, w * 0.64f, h * 0.74f)
                        cubicTo(w * 0.56f, h * 0.64f, w * 0.50f, h * 0.58f, w * 0.46f, h * 0.64f)
                        cubicTo(w * 0.36f, h * 0.74f, w * 0.26f, h * 0.54f, w * 0.36f, h * 0.38f)
                        close()
                    }
                    drawPath(flame, Color.White, style = Fill)
                }

                "mlbb" -> {
                    // Mythic Sapphire & Indigo gradient with golden winged crown
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF3B82F6), Color(0xFF1D4ED8))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val crown = Path().apply {
                        moveTo(w * 0.22f, h * 0.40f)
                        lineTo(w * 0.36f, h * 0.56f)
                        lineTo(w * 0.50f, h * 0.30f)
                        lineTo(w * 0.64f, h * 0.56f)
                        lineTo(w * 0.78f, h * 0.40f)
                        lineTo(w * 0.74f, h * 0.72f)
                        lineTo(w * 0.26f, h * 0.72f)
                        close()
                    }
                    drawPath(crown, Color(0xFFFFD54F), style = Fill)
                }

                "genshin" -> {
                    // Celestial Astral Violet & Orchid gradient with shimmering primogem star
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF8B5CF6), Color(0xFF6D28D9))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val primogem = Path().apply {
                        moveTo(w * 0.50f, h * 0.18f)
                        lineTo(w * 0.58f, h * 0.42f)
                        lineTo(w * 0.82f, h * 0.50f)
                        lineTo(w * 0.58f, h * 0.58f)
                        lineTo(w * 0.50f, h * 0.82f)
                        lineTo(w * 0.42f, h * 0.58f)
                        lineTo(w * 0.18f, h * 0.50f)
                        lineTo(w * 0.42f, h * 0.42f)
                        close()
                    }
                    drawPath(primogem, Color(0xFFFFE082), style = Fill)
                }

                "clash" -> {
                    // Clash Royale Imperial Blue & Gold
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val crown = Path().apply {
                        moveTo(w * 0.24f, h * 0.36f)
                        lineTo(w * 0.38f, h * 0.50f)
                        lineTo(w * 0.50f, h * 0.32f)
                        lineTo(w * 0.62f, h * 0.50f)
                        lineTo(w * 0.76f, h * 0.36f)
                        lineTo(w * 0.72f, h * 0.70f)
                        lineTo(w * 0.28f, h * 0.70f)
                        close()
                    }
                    drawPath(crown, Color(0xFFFFD54F), style = Fill)
                    drawCircle(Color(0xFFEF4444), radius = w * 0.05f, center = Offset(w * 0.50f, h * 0.60f))
                }

                "brawl" -> {
                    // Brawl Stars Golden Amber & Coral Red gradient
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFBBF24), Color(0xFFEF4444))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawCircle(Color.White, radius = w * 0.28f, center = Offset(w * 0.5f, h * 0.5f))
                    drawCircle(Color(0xFF1E293B), radius = w * 0.05f, center = Offset(w * 0.42f, h * 0.46f))
                    drawCircle(Color(0xFF1E293B), radius = w * 0.05f, center = Offset(w * 0.58f, h * 0.46f))
                    drawRect(Color(0xFF1E293B), topLeft = Offset(w * 0.44f, h * 0.58f), size = Size(w * 0.12f, h * 0.08f))
                }

                "wildrift" -> {
                    // Wild Rift Cyan & Luminous Emerald-Teal gradient with dual wings
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF06B6D4), Color(0xFF0D9488))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.85f),
                        size = this.size,
                        cornerRadius = corner,
                        style = Stroke(width = w * 0.045f)
                    )
                    val wing = Path().apply {
                        moveTo(w * 0.30f, h * 0.30f)
                        lineTo(w * 0.70f, h * 0.30f)
                        lineTo(w * 0.50f, h * 0.74f)
                        close()
                    }
                    drawPath(wing, Color.White, style = Fill)
                }

                "fc" -> {
                    // EA SPORTS FC Dynamic Stadium Green & Teal
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF10B981), Color(0xFF059669))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val fc = Path().apply {
                        moveTo(w * 0.50f, h * 0.22f)
                        lineTo(w * 0.78f, h * 0.72f)
                        lineTo(w * 0.62f, h * 0.72f)
                        lineTo(w * 0.50f, h * 0.48f)
                        lineTo(w * 0.38f, h * 0.72f)
                        lineTo(w * 0.22f, h * 0.72f)
                        close()
                    }
                    drawPath(fc, Color.White, style = Fill)
                }

                "gta" -> {
                    // Los Santos Neon Cyan & Miami Magenta gradient with Roman V
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF06B6D4), Color(0xFFEC4899))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val vPath = Path().apply {
                        moveTo(w * 0.28f, h * 0.26f)
                        lineTo(w * 0.42f, h * 0.26f)
                        lineTo(w * 0.50f, h * 0.64f)
                        lineTo(w * 0.58f, h * 0.26f)
                        lineTo(w * 0.72f, h * 0.26f)
                        lineTo(w * 0.58f, h * 0.76f)
                        lineTo(w * 0.42f, h * 0.76f)
                        close()
                    }
                    drawPath(vPath, Color.White, style = Fill)
                }

                "warzone", "warzone_c" -> {
                    // Tactical Warzone Amber & Gunmetal Slate gradient with skull
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFF475569))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawCircle(Color.White, radius = w * 0.24f, center = Offset(w * 0.50f, h * 0.44f))
                    drawCircle(Color(0xFF1E293B), radius = w * 0.05f, center = Offset(w * 0.42f, h * 0.42f))
                    drawCircle(Color(0xFF1E293B), radius = w * 0.05f, center = Offset(w * 0.58f, h * 0.42f))
                    drawRect(Color(0xFF1E293B), topLeft = Offset(w * 0.42f, h * 0.60f), size = Size(w * 0.16f, h * 0.14f))
                }

                "r6" -> {
                    // Rainbow Six Tactical Golden Canary gradient with bold 6
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFFACC15), Color(0xFFCA8A04))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val six = Path().apply {
                        moveTo(w * 0.64f, h * 0.24f)
                        lineTo(w * 0.46f, h * 0.24f)
                        lineTo(w * 0.34f, h * 0.50f)
                        lineTo(w * 0.34f, h * 0.72f)
                        lineTo(w * 0.66f, h * 0.72f)
                        lineTo(w * 0.66f, h * 0.46f)
                        lineTo(w * 0.44f, h * 0.46f)
                        lineTo(w * 0.48f, h * 0.36f)
                        lineTo(w * 0.64f, h * 0.36f)
                        close()
                    }
                    drawPath(six, Color(0xFF1E293B), style = Fill)
                }

                "nba2k" -> {
                    // NBA Official Royal Blue & Scarlet split gradient
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(Color(0xFF1D4ED8), Color(0xFFDC2626))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawCircle(Color.White, radius = w * 0.22f, center = Offset(w * 0.5f, h * 0.5f))
                    drawCircle(Color(0xFF1D4ED8), radius = w * 0.18f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.04f))
                }

                "destiny" -> {
                    // Vanguard Celestial Cobalt & Indigo gradient with silver Tricorn
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF3B82F6), Color(0xFF1E3A8A))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    val tricorn = Path().apply {
                        moveTo(w * 0.50f, h * 0.20f)
                        lineTo(w * 0.58f, h * 0.44f)
                        lineTo(w * 0.78f, h * 0.72f)
                        lineTo(w * 0.64f, h * 0.72f)
                        lineTo(w * 0.50f, h * 0.54f)
                        lineTo(w * 0.36f, h * 0.72f)
                        lineTo(w * 0.22f, h * 0.72f)
                        lineTo(w * 0.42f, h * 0.44f)
                        close()
                    }
                    drawPath(tricorn, Color.White, style = Fill)
                }

                else -> {
                    // Cyber Neon Cyan & Emerald fallback badge
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFF00E5FF), Color(0xFF00E676))
                        ),
                        size = this.size,
                        cornerRadius = corner
                    )
                    drawCircle(Color(0xFF0E1526), radius = w * 0.12f, center = Offset(w * 0.38f, h * 0.5f))
                    drawCircle(Color(0xFF0E1526), radius = w * 0.12f, center = Offset(w * 0.62f, h * 0.5f))
                }
            }
        }
    }
}
