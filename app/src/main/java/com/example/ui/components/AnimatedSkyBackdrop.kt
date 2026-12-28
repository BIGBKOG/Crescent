package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.example.model.SkyMood
import kotlin.math.PI
import kotlin.math.sin

private data class SkyParticle(
    val xFrac: Float,
    val yFrac: Float,
    val size: Float,
    val speed: Float,
    val alpha: Float,
    val phase: Float,
)

@Composable
fun AnimatedSkyBackdrop(
    skyMood: SkyMood,
    modifier: Modifier = Modifier,
) {
    val (targetTop, targetMid, targetBot) = remember(skyMood) {
        when (skyMood) {
            SkyMood.CLEAR_DAY -> Triple(Color(0xFF1557B8), Color(0xFF337CE0), Color(0xFF6BB2F5))
            SkyMood.CLEAR_NIGHT -> Triple(Color(0xFF040917), Color(0xFF0B1833), Color(0xFF162C54))
            SkyMood.PARTLY_CLOUDY_DAY -> Triple(Color(0xFF285B9E), Color(0xFF4F82BC), Color(0xFF7CA4CF))
            SkyMood.PARTLY_CLOUDY_NIGHT -> Triple(Color(0xFF0A1326), Color(0xFF182848), Color(0xFF293F68))
            SkyMood.OVERCAST -> Triple(Color(0xFF364860), Color(0xFF536880), Color(0xFF6C8199))
            SkyMood.FOG -> Triple(Color(0xFF44586E), Color(0xFF65798E), Color(0xFF8396A8))
            SkyMood.RAIN -> Triple(Color(0xFF1D2C42), Color(0xFF2D4361), Color(0xFF3F5B7D))
            SkyMood.THUNDERSTORM -> Triple(Color(0xFF111829), Color(0xFF222D4A), Color(0xFF333F63))
            SkyMood.SNOW -> Triple(Color(0xFF385373), Color(0xFF5A799C), Color(0xFF86A6C4))
        }
    }

    val topColor by animateColorAsState(targetTop, tween(900), label = "sky_top")
    val midColor by animateColorAsState(targetMid, tween(900), label = "sky_mid")
    val botColor by animateColorAsState(targetBot, tween(900), label = "sky_bot")

    val infinite = rememberInfiniteTransition(label = "sky_motion")
    val tick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart),
        label = "sky_tick",
    )
    val glowPulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Reverse),
        label = "sky_pulse",
    )

    val particles = remember {
        List(44) { idx ->
            val seed1 = ((idx * 37 + 13) % 100) / 100f
            val seed2 = ((idx * 61 + 29) % 100) / 100f
            val seed3 = ((idx * 17 + 7) % 10) / 10f
            SkyParticle(
                xFrac = seed1,
                yFrac = seed2,
                size = 1.6f + seed3 * 2.8f,
                speed = 0.6f + seed3 * 1.4f,
                alpha = 0.25f + seed3 * 0.55f,
                phase = seed1 * 6.28f,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, midColor, botColor)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (skyMood) {
                SkyMood.CLEAR_DAY, SkyMood.PARTLY_CLOUDY_DAY -> {
                    val sunCenter = Offset(size.width * 0.82f, size.height * 0.12f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFE58F).copy(alpha = 0.34f),
                                Color(0xFFFFC145).copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                            center = sunCenter,
                            radius = size.width * 0.72f * glowPulse,
                        ),
                        center = sunCenter,
                        radius = size.width * 0.72f * glowPulse,
                    )
                }

                SkyMood.CLEAR_NIGHT, SkyMood.PARTLY_CLOUDY_NIGHT -> {
                    // Twinkling stars
                    particles.forEach { p ->
                        val twinkle = 0.35f + 0.65f * ((sin((tick * 2 * PI * 2f + p.phase).toDouble()) + 1.0) / 2.0).toFloat()
                        drawCircle(
                            color = Color.White.copy(alpha = p.alpha * twinkle),
                            radius = p.size * 0.7f,
                            center = Offset(size.width * p.xFrac, size.height * p.yFrac * 0.68f),
                        )
                    }
                    // Soft moonlight bloom
                    val moonCenter = Offset(size.width * 0.80f, size.height * 0.13f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFFDCEBFF).copy(alpha = 0.22f), Color.Transparent),
                            center = moonCenter,
                            radius = size.width * 0.45f * glowPulse,
                        ),
                        center = moonCenter,
                        radius = size.width * 0.45f * glowPulse,
                    )
                }

                SkyMood.RAIN, SkyMood.THUNDERSTORM -> {
                    // Diagonal falling rain streaks
                    particles.forEach { p ->
                        val y = ((p.yFrac + tick * p.speed * 3.5f) % 1.1f) * size.height
                        val x = ((p.xFrac - tick * p.speed * 0.4f + 2f) % 1f) * size.width
                        drawLine(
                            color = Color(0xFFBCE0FF).copy(alpha = p.alpha * 0.42f),
                            start = Offset(x, y),
                            end = Offset(x - 8f, y + 26f + p.size * 4f),
                            strokeWidth = 1.6f,
                            cap = StrokeCap.Round,
                        )
                    }
                    if (skyMood == SkyMood.THUNDERSTORM) {
                        val flashPhase = (tick * 5f) % 1f
                        if (flashPhase < 0.04f) {
                            drawRect(Color(0xFFD6E4FF).copy(alpha = 0.16f))
                        }
                    }
                }

                SkyMood.SNOW -> {
                    particles.forEach { p ->
                        val y = ((p.yFrac + tick * p.speed * 1.1f) % 1.05f) * size.height
                        val drift = sin((tick * 2 * PI + p.phase).toDouble()).toFloat() * 18f
                        val x = (p.xFrac * size.width + drift).coerceIn(0f, size.width)
                        drawCircle(
                            color = Color.White.copy(alpha = p.alpha * 0.72f),
                            radius = p.size * 1.15f,
                            center = Offset(x, y),
                        )
                    }
                }

                SkyMood.OVERCAST, SkyMood.FOG -> {
                    // Soft drifting cloud/fog bands
                    for (i in 0..3) {
                        val cx = size.width * (((0.2f + i * 0.25f) + tick * 0.35f) % 1.2f - 0.1f)
                        val cy = size.height * (0.14f + i * 0.18f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.12f), Color.Transparent),
                                center = Offset(cx, cy),
                                radius = size.width * 0.55f,
                            ),
                            center = Offset(cx, cy),
                            radius = size.width * 0.55f,
                        )
                    }
                }
            }
        }
    }
}
