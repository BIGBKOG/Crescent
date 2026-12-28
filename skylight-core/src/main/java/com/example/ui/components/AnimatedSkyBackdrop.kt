package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import com.example.model.SkyMood
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared atmospheric color palettes used by both the live sky backdrop
 * and saved-city weather cards so colors stay consistent across Skylight.
 */
fun skyGradientColors(
    skyMood: SkyMood,
    precipMm: Double = 0.0,
): Triple<Color, Color, Color> {
    val heavyFactor = ((precipMm - 0.5) / 6.0).toFloat().coerceIn(0f, 1f)
    return when (skyMood) {
        SkyMood.CLEAR_DAY -> Triple(
            Color(0xFF0E4EB5),
            Color(0xFF2B7CE6),
            Color(0xFF72C0FF),
        )
        SkyMood.CLEAR_NIGHT -> Triple(
            Color(0xFF020612),
            Color(0xFF081634),
            Color(0xFF172F5E),
        )
        SkyMood.PARTLY_CLOUDY_DAY -> Triple(
            Color(0xFF1E569C),
            Color(0xFF4A82C4),
            Color(0xFF8FB5DD),
        )
        SkyMood.PARTLY_CLOUDY_NIGHT -> Triple(
            Color(0xFF060E21),
            Color(0xFF132446),
            Color(0xFF29416B),
        )
        SkyMood.OVERCAST -> Triple(
            Color(0xFF2A394E),
            Color(0xFF45576F),
            Color(0xFF6C8096),
        )
        SkyMood.FOG -> Triple(
            Color(0xFF334759),
            Color(0xFF556C7E),
            Color(0xFF8B9FAB),
        )
        SkyMood.RAIN -> Triple(
            lerp(Color(0xFF162B45), Color(0xFF0B1829), heavyFactor),
            lerp(Color(0xFF254161), Color(0xFF182C45), heavyFactor),
            lerp(Color(0xFF406185), Color(0xFF2B4666), heavyFactor),
        )
        SkyMood.THUNDERSTORM -> Triple(
            Color(0xFF090E1C),
            Color(0xFF1A223E),
            Color(0xFF313C63),
        )
        SkyMood.SNOW -> Triple(
            Color(0xFF2C4D73),
            Color(0xFF5478A0),
            Color(0xFF9EBBD6),
        )
    }
}

private data class WeatherParticle(
    val xSeed: Float,
    val ySeed: Float,
    val radius: Float,
    val speed: Float,
    val alpha: Float,
    val phase: Float,
    val layer: Int, // 0 = far, 1 = mid, 2 = near
    val tintIndex: Int,
)

private data class CloudLobe(
    val offsetX: Float, // relative to cloud half-width (-1..1)
    val offsetY: Float, // relative to cloud height (-0.6..0.4)
    val radiusX: Float, // relative to cloud half-width
    val radiusY: Float, // relative to cloud height
)

private data class CloudFormation(
    val xSeed: Float,
    val yFrac: Float,
    val widthFrac: Float,
    val heightFrac: Float,
    val speed: Float,
    val alpha: Float,
    val depthLayer: Int, // 0 = far/soft, 1 = mid, 2 = near/sculpted
    val lobes: List<CloudLobe>,
)

private data class SplashRipple(
    val xSeed: Float,
    val yFrac: Float,
    val speed: Float,
    val phase: Float,
)

private fun buildCloudLobes(seed: Int, lobeCount: Int): List<CloudLobe> {
    val lobes = mutableListOf<CloudLobe>()
    // Wide flat-bottomed cumulus base puffs
    lobes.add(CloudLobe(-0.56f, 0.22f, 0.44f, 0.34f))
    lobes.add(CloudLobe(-0.18f, 0.24f, 0.50f, 0.36f))
    lobes.add(CloudLobe(0.24f, 0.23f, 0.48f, 0.35f))
    lobes.add(CloudLobe(0.60f, 0.25f, 0.38f, 0.30f))
    // Sculpted upper billowing domes (varied asymmetrically per cloud)
    val extra = (lobeCount - 4).coerceAtLeast(3)
    for (i in 0 until extra) {
        val t = if (extra == 1) 0.5f else i.toFloat() / (extra - 1)
        val jitterX = (hash01(seed + i * 19) - 0.5f) * 0.22f
        val x = -0.52f + t * 1.04f + jitterX
        val domeProfile = 1f - abs(x) * 1.1f
        val y = 0.04f - domeProfile * 0.44f - hash01(seed + i * 31) * 0.14f
        val rx = 0.24f + domeProfile * 0.18f + hash01(seed + i * 47) * 0.10f
        val ry = 0.28f + domeProfile * 0.22f + hash01(seed + i * 53) * 0.08f
        lobes.add(CloudLobe(x, y, rx, ry))
    }
    return lobes
}

@Composable
fun AnimatedSkyBackdrop(
    skyMood: SkyMood,
    modifier: Modifier = Modifier,
    secondaryMood: SkyMood? = null,
    blendFraction: Float = 0f,
    windKmh: Double = 8.0,
    precipMm: Double = 0.0,
    weatherCode: Int = 0,
    cloudCoverPercent: Int = 0,
) {
    val primaryPalette = remember(skyMood, precipMm) { skyGradientColors(skyMood, precipMm) }
    val blendedPalette = remember(primaryPalette, secondaryMood, blendFraction) {
        if (secondaryMood != null && blendFraction > 0.001f) {
            val sec = skyGradientColors(secondaryMood)
            val f = blendFraction.coerceIn(0f, 1f)
            Triple(
                lerp(primaryPalette.first, sec.first, f),
                lerp(primaryPalette.second, sec.second, f),
                lerp(primaryPalette.third, sec.third, f),
            )
        } else {
            primaryPalette
        }
    }

    val topColor by animateColorAsState(blendedPalette.first, tween(700), label = "sky_top")
    val midColor by animateColorAsState(blendedPalette.second, tween(700), label = "sky_mid")
    val botColor by animateColorAsState(blendedPalette.third, tween(700), label = "sky_bot")

    // Monotonic elapsed-time clock so rain, snow, clouds, and stars NEVER snap or jump on loop reset.
    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                }
                lastNanos = frameNanos
            }
        }
    }

    val rainParticles = remember {
        List(110) { idx ->
            val layer = when {
                idx < 45 -> 0
                idx < 85 -> 1
                else -> 2
            }
            val s1 = hash01(idx * 17 + 3)
            val s2 = hash01(idx * 41 + 19)
            val s3 = hash01(idx * 73 + 11)
            WeatherParticle(
                xSeed = s1,
                ySeed = s2,
                radius = when (layer) {
                    0 -> 0.9f + s3 * 0.5f
                    1 -> 1.4f + s3 * 0.8f
                    else -> 2.1f + s3 * 1.1f
                },
                speed = when (layer) {
                    0 -> 0.72f + s3 * 0.25f
                    1 -> 1.05f + s3 * 0.35f
                    else -> 1.48f + s3 * 0.42f
                },
                alpha = when (layer) {
                    0 -> 0.22f + s3 * 0.16f
                    1 -> 0.40f + s3 * 0.22f
                    else -> 0.58f + s3 * 0.24f
                },
                phase = s2 * 6.28318f,
                layer = layer,
                tintIndex = idx % 3,
            )
        }
    }

    val snowParticles = remember {
        List(86) { idx ->
            val layer = when {
                idx < 36 -> 0
                idx < 70 -> 1
                else -> 2
            }
            val s1 = hash01(idx * 23 + 7)
            val s2 = hash01(idx * 53 + 29)
            val s3 = hash01(idx * 89 + 5)
            WeatherParticle(
                xSeed = s1,
                ySeed = s2,
                radius = when (layer) {
                    0 -> 1.6f + s3 * 1.4f
                    1 -> 3.0f + s3 * 2.4f
                    else -> 5.8f + s3 * 3.8f
                },
                speed = when (layer) {
                    0 -> 0.045f + s3 * 0.025f
                    1 -> 0.085f + s3 * 0.045f
                    else -> 0.135f + s3 * 0.055f
                },
                alpha = when (layer) {
                    0 -> 0.30f + s3 * 0.22f
                    1 -> 0.58f + s3 * 0.28f
                    else -> 0.26f + s3 * 0.18f // soft bokeh foreground glow
                },
                phase = s1 * 6.28318f + s2 * 3.14f,
                layer = layer,
                tintIndex = idx % 2,
            )
        }
    }

    val stars = remember {
        List(88) { idx ->
            val s1 = hash01(idx * 31 + 17)
            val s2 = hash01(idx * 67 + 43)
            val s3 = hash01(idx * 97 + 13)
            WeatherParticle(
                xSeed = s1,
                ySeed = s2 * 0.72f,
                radius = 1.0f + s3 * 2.3f,
                speed = 0.8f + s3 * 2.2f,
                alpha = 0.32f + s3 * 0.65f,
                phase = s1 * 6.28318f,
                layer = if (idx % 6 == 0) 2 else 0,
                tintIndex = idx % 3,
            )
        }
    }

    val clouds = remember {
        List(9) { idx ->
            val depth = when {
                idx < 3 -> 0
                idx < 6 -> 1
                else -> 2
            }
            val s1 = hash01(idx * 37 + 11)
            val s2 = hash01(idx * 59 + 23)
            CloudFormation(
                xSeed = (idx * 0.29f + s1 * 0.18f) % 1.4f,
                yFrac = when (depth) {
                    0 -> 0.09f + s2 * 0.18f
                    1 -> 0.17f + s1 * 0.28f
                    else -> 0.12f + s2 * 0.34f
                },
                widthFrac = when (depth) {
                    0 -> 0.38f + s2 * 0.18f
                    1 -> 0.50f + s1 * 0.24f
                    else -> 0.62f + s2 * 0.28f
                },
                heightFrac = when (depth) {
                    0 -> 0.085f + s1 * 0.03f
                    1 -> 0.115f + s2 * 0.04f
                    else -> 0.145f + s1 * 0.045f
                },
                speed = when (depth) {
                    0 -> 0.008f + s1 * 0.005f
                    1 -> 0.014f + s2 * 0.007f
                    else -> 0.022f + s1 * 0.009f
                },
                alpha = when (depth) {
                    0 -> 0.42f + s2 * 0.14f
                    1 -> 0.60f + s1 * 0.16f
                    else -> 0.78f + s2 * 0.14f
                },
                depthLayer = depth,
                lobes = buildCloudLobes(seed = idx * 101 + 17, lobeCount = 7 + (idx % 3)),
            )
        }
    }

    val ripples = remember {
        List(12) { idx ->
            SplashRipple(
                xSeed = hash01(idx * 47 + 5),
                yFrac = 0.84f + hash01(idx * 19 + 13) * 0.13f,
                speed = 0.55f + hash01(idx * 29 + 3) * 0.45f,
                phase = hash01(idx * 61 + 9),
            )
        }
    }

    val intensityFactor = remember(skyMood, weatherCode, precipMm) {
        when (weatherCode) {
            51, 53, 56, 71, 77 -> 0.68f
            61, 80, 73, 85 -> 0.88f
            55, 57, 63, 65, 66, 67, 75, 81, 82, 86, 95, 96, 99 -> 1.18f
            else -> (0.75f + (precipMm.toFloat() / 6f).coerceIn(0f, 0.45f))
        }
    }
    val windSlant = remember(windKmh) {
        (0.09f + (windKmh.toFloat() / 55f).coerceIn(0f, 0.28f))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(topColor, midColor, botColor)))
    ) {
        // Crossfade between weather effect layers when switching cities for silky transitions.
        Crossfade(
            targetState = skyMood,
            animationSpec = tween(800),
            label = "sky_effect_crossfade",
        ) { mood ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (mood) {
                    SkyMood.CLEAR_DAY -> drawClearDay(timeSec)
                    SkyMood.PARTLY_CLOUDY_DAY -> drawPartlyCloudyDay(timeSec, clouds, cloudCoverPercent)
                    SkyMood.CLEAR_NIGHT -> drawClearNight(timeSec, stars)
                    SkyMood.PARTLY_CLOUDY_NIGHT -> drawPartlyCloudyNight(timeSec, stars, clouds)
                    SkyMood.OVERCAST -> drawCloudDeck(
                        timeSec = timeSec,
                        clouds = clouds,
                        highlightColor = Color(0xFFD5E1EE),
                        bodyColor = Color(0xFF8EA3B8),
                        shadowColor = Color(0xFF475B73),
                        density = 1.0f,
                        highlightBiasX = 0.05f,
                    )
                    SkyMood.FOG -> drawFogBanks(timeSec)
                    SkyMood.RAIN -> drawRainScene(
                        timeSec = timeSec,
                        particles = rainParticles,
                        clouds = clouds,
                        ripples = ripples,
                        intensity = intensityFactor,
                        windSlant = windSlant,
                        isThunderstorm = false,
                    )
                    SkyMood.THUNDERSTORM -> drawRainScene(
                        timeSec = timeSec,
                        particles = rainParticles,
                        clouds = clouds,
                        ripples = ripples,
                        intensity = intensityFactor.coerceAtLeast(1.1f),
                        windSlant = windSlant.coerceAtLeast(0.16f),
                        isThunderstorm = true,
                    )
                    SkyMood.SNOW -> drawSnowScene(
                        timeSec = timeSec,
                        particles = snowParticles,
                        clouds = clouds,
                        intensity = intensityFactor,
                        windKmh = windKmh.toFloat(),
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawClearDay(timeSec: Float) {
    val sunCenter = Offset(size.width * 0.80f, size.height * 0.13f)
    val pulse = 0.94f + 0.06f * sin(timeSec * 0.9f)

    // Subtle slowly rotating sunbeams
    rotate(degrees = timeSec * 4.5f, pivot = sunCenter) {
        val rayCount = 8
        val rayRadius = size.width * 1.15f
        for (i in 0 until rayCount) {
            val angleDeg = i * (360f / rayCount)
            val a1 = (angleDeg - 8f) * (PI / 180.0)
            val a2 = (angleDeg + 8f) * (PI / 180.0)
            val path = Path().apply {
                moveTo(sunCenter.x, sunCenter.y)
                lineTo(sunCenter.x + (cos(a1) * rayRadius).toFloat(), sunCenter.y + (sin(a1) * rayRadius).toFloat())
                lineTo(sunCenter.x + (cos(a2) * rayRadius).toFloat(), sunCenter.y + (sin(a2) * rayRadius).toFloat())
                close()
            }
            drawPath(
                path = path,
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF2B8).copy(alpha = 0.13f),
                        Color.Transparent,
                    ),
                    center = sunCenter,
                    radius = rayRadius * 0.78f,
                ),
            )
        }
    }

    // Outer radiant solar corona
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFF4C8).copy(alpha = 0.45f),
                Color(0xFFFFC95E).copy(alpha = 0.22f),
                Color(0xFFFFB238).copy(alpha = 0.06f),
                Color.Transparent,
            ),
            center = sunCenter,
            radius = size.width * 0.72f * pulse,
        ),
        center = sunCenter,
        radius = size.width * 0.72f * pulse,
    )

    // Bright solar core
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFFBE6).copy(alpha = 0.82f),
                Color(0xFFFFE28A).copy(alpha = 0.26f),
                Color.Transparent,
            ),
            center = sunCenter,
            radius = size.width * 0.17f * pulse,
        ),
        center = sunCenter,
        radius = size.width * 0.17f * pulse,
    )

    // Feathered high-altitude cirrus wisps instead of rounded blobs
    drawCirrusWisps(timeSec)
}

private fun DrawScope.drawPartlyCloudyDay(
    timeSec: Float,
    clouds: List<CloudFormation>,
    cloudCoverPercent: Int,
) {
    val sunCenter = Offset(size.width * 0.78f, size.height * 0.13f)
    val pulse = 0.94f + 0.06f * sin(timeSec * 0.8f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFFFECC0).copy(alpha = 0.40f),
                Color(0xFFFFC55C).copy(alpha = 0.16f),
                Color.Transparent,
            ),
            center = sunCenter,
            radius = size.width * 0.62f * pulse,
        ),
        center = sunCenter,
        radius = size.width * 0.62f * pulse,
    )
    drawCirrusWisps(timeSec * 0.75f, alphaScale = 0.75f)

    val coverScale = (0.65f + (cloudCoverPercent / 100f) * 0.35f).coerceIn(0.65f, 1.0f)
    drawCloudDeck(
        timeSec = timeSec,
        clouds = clouds.take(6),
        highlightColor = Color(0xFFFFFBF2),
        bodyColor = Color(0xFFD6E4F5),
        shadowColor = Color(0xFF6B8FB8),
        density = coverScale,
        highlightBiasX = 0.14f,
    )
}

private fun DrawScope.drawClearNight(timeSec: Float, stars: List<WeatherParticle>) {
    // Twinkling multi-tint starfield
    stars.forEach { star ->
        val twinkle = 0.32f + 0.68f * ((sin(timeSec * star.speed + star.phase) + 1f) * 0.5f)
        val starColor = when (star.tintIndex) {
            0 -> Color.White
            1 -> Color(0xFFCAE5FF)
            else -> Color(0xFFFFF1CE)
        }
        val center = Offset(size.width * star.xSeed, size.height * star.ySeed)
        drawCircle(
            color = starColor.copy(alpha = (star.alpha * twinkle).coerceIn(0f, 1f)),
            radius = star.radius,
            center = center,
        )
        if (star.layer == 2 && twinkle > 0.72f) {
            drawCircle(
                color = starColor.copy(alpha = (twinkle - 0.65f) * 0.45f),
                radius = star.radius * 3.0f,
                center = center,
            )
        }
    }

    // Soft moonlit bloom + subtle halo
    val moonCenter = Offset(size.width * 0.79f, size.height * 0.14f)
    val pulse = 0.95f + 0.05f * sin(timeSec * 0.55f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0xFFE3F0FF).copy(alpha = 0.28f),
                Color(0xFF9AC0F5).copy(alpha = 0.10f),
                Color.Transparent,
            ),
            center = moonCenter,
            radius = size.width * 0.48f * pulse,
        ),
        center = moonCenter,
        radius = size.width * 0.48f * pulse,
    )
    drawCircle(
        color = Color(0xFFF0F6FF).copy(alpha = 0.72f),
        radius = size.width * 0.055f,
        center = moonCenter,
    )
    // Crescent shadow cutout for crisp night aesthetic
    drawCircle(
        color = Color(0xFF061129).copy(alpha = 0.88f),
        radius = size.width * 0.048f,
        center = Offset(moonCenter.x - size.width * 0.022f, moonCenter.y - size.width * 0.012f),
    )

    // Occasional diagonal shooting star every ~9 seconds
    val cycle = timeSec % 9f
    if (cycle < 1.1f) {
        val p = cycle / 1.1f
        val startX = size.width * (0.15f + p * 0.68f)
        val startY = size.height * (0.06f + p * 0.28f)
        val fade = sin(p * PI.toFloat()).coerceIn(0f, 1f)
        val tailLen = size.width * 0.22f
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f * fade), Color.Transparent),
                start = Offset(startX, startY),
                end = Offset(startX - tailLen, startY - tailLen * 0.42f),
            ),
            start = Offset(startX, startY),
            end = Offset(startX - tailLen, startY - tailLen * 0.42f),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.92f * fade),
            radius = 3.2f,
            center = Offset(startX, startY),
        )
    }
}

private fun DrawScope.drawPartlyCloudyNight(
    timeSec: Float,
    stars: List<WeatherParticle>,
    clouds: List<CloudFormation>,
) {
    drawClearNight(timeSec, stars.take(58))
    drawCloudDeck(
        timeSec = timeSec * 0.85f,
        clouds = clouds.take(5),
        highlightColor = Color(0xFFA8C6EC),
        bodyColor = Color(0xFF3E5980),
        shadowColor = Color(0xFF14223D),
        density = 0.78f,
        highlightBiasX = 0.12f,
    )
}

private fun DrawScope.drawCirrusWisps(timeSec: Float, alphaScale: Float = 1f) {
    for (i in 0..3) {
        val travel = (i * 0.33f + timeSec * (0.007f + i * 0.002f)) % 1.8f - 0.4f
        val startX = travel * size.width
        val w = size.width * (0.34f + (i % 2) * 0.18f)
        val y = size.height * (0.14f + i * 0.095f)
        val curl = (12f + (i % 2) * 9f) * sin(timeSec * 0.25f + i)
        val path = Path().apply {
            moveTo(startX, y + 6f)
            cubicTo(
                startX + w * 0.32f, y - 10f + curl,
                startX + w * 0.68f, y + 12f - curl * 0.5f,
                startX + w, y - 4f,
            )
            cubicTo(
                startX + w * 0.68f, y + 22f - curl * 0.3f,
                startX + w * 0.30f, y + 14f + curl * 0.6f,
                startX, y + 8f,
            )
            close()
        }
        drawPath(
            path = path,
            color = Color.White.copy(alpha = 0.22f * alphaScale),
        )
    }
}

private fun DrawScope.drawCloudDeck(
    timeSec: Float,
    clouds: List<CloudFormation>,
    highlightColor: Color,
    bodyColor: Color,
    shadowColor: Color,
    density: Float,
    highlightBiasX: Float = 0.1f,
) {
    // Draw far clouds first, then mid, then nearest sculpted clouds
    clouds.sortedBy { it.depthLayer }.forEachIndexed { idx, cloud ->
        val raw = (cloud.xSeed + timeSec * cloud.speed) % 1.85f
        val cx = (raw - 0.42f) * size.width
        val bob = sin(timeSec * 0.20f + idx * 1.3f) * (3f + cloud.depthLayer * 2f)
        val cy = size.height * cloud.yFrac + bob
        val halfW = size.width * cloud.widthFrac * 0.5f
        val h = size.height * cloud.heightFrac
        val layerAlpha = (cloud.alpha * density).coerceIn(0f, 0.88f)

        drawVolumetricCloud(
            cx = cx,
            cy = cy,
            halfW = halfW,
            height = h,
            lobes = cloud.lobes,
            highlightColor = highlightColor.copy(alpha = (layerAlpha * 0.68f).coerceIn(0f, 0.72f)),
            bodyColor = bodyColor.copy(alpha = (layerAlpha * 0.58f).coerceIn(0f, 0.62f)),
            shadowColor = shadowColor.copy(alpha = (layerAlpha * 0.56f).coerceIn(0f, 0.62f)),
            highlightBiasX = highlightBiasX,
        )
    }
}

private fun DrawScope.drawVolumetricCloud(
    cx: Float,
    cy: Float,
    halfW: Float,
    height: Float,
    lobes: List<CloudLobe>,
    highlightColor: Color,
    bodyColor: Color,
    shadowColor: Color,
    highlightBiasX: Float,
) {
    // Merge all cumulus lobes + flat base shelf into ONE razor-sharp, seam-free vector silhouette.
    val cloudPath = Path()
    val tempLobe = Path()
    var topY = Float.MAX_VALUE
    var bottomY = Float.MIN_VALUE

    lobes.forEachIndexed { idx, lobe ->
        val lx = cx + lobe.offsetX * halfW
        val ly = cy + lobe.offsetY * height
        val rx = lobe.radiusX * halfW
        val ry = lobe.radiusY * height
        topY = minOf(topY, ly - ry)
        bottomY = maxOf(bottomY, ly + ry)

        tempLobe.reset()
        tempLobe.addOval(Rect(lx - rx, ly - ry, lx + rx, ly + ry))
        if (idx == 0) {
            cloudPath.addPath(tempLobe)
        } else {
            cloudPath.op(cloudPath, tempLobe, PathOperation.Union)
        }
    }

    // Crisp flat-bottomed cumulus shelf uniting the underside
    val shelfBottom = cy + height * 0.56f
    val shelfTop = cy + height * 0.12f
    val shelfLeft = cx - halfW * 0.90f
    val shelfRight = cx + halfW * 0.90f
    tempLobe.reset()
    tempLobe.addRoundRect(
        RoundRect(
            rect = Rect(shelfLeft, shelfTop, shelfRight, shelfBottom),
            cornerRadius = CornerRadius(height * 0.22f, height * 0.22f),
        )
    )
    cloudPath.op(cloudPath, tempLobe, PathOperation.Union)
    bottomY = maxOf(bottomY, shelfBottom)

    // 1. Crisp underside drop silhouette for grounded 3D weight
    val shadowPath = Path().apply {
        addPath(cloudPath, Offset(0f, height * 0.055f))
    }
    drawPath(
        path = shadowPath,
        color = shadowColor.copy(alpha = (shadowColor.alpha * 0.72f).coerceIn(0f, 0.55f)),
    )

    // 2. Main sharp-edged cumulus body with smooth vertical 3-stop shading
    drawPath(
        path = cloudPath,
        brush = Brush.verticalGradient(
            colors = listOf(highlightColor, bodyColor, shadowColor),
            startY = topY,
            endY = bottomY,
        ),
    )

    // 3. Crisp sculpted inner sunlit/moonlit crest highlight along the upper domes
    val offsetBody = Path().apply {
        addPath(
            cloudPath,
            Offset(-halfW * 0.035f * highlightBiasX.coerceAtLeast(0.4f), height * 0.11f),
        )
    }
    val rimHighlight = Path()
    rimHighlight.op(cloudPath, offsetBody, PathOperation.Difference)
    clipPath(cloudPath) {
        drawPath(
            path = rimHighlight,
            color = highlightColor.copy(alpha = (highlightColor.alpha * 0.92f).coerceIn(0f, 0.85f)),
        )
    }

    // 4. Delicate crisp outer contour line to keep edges clean against any sky
    drawPath(
        path = cloudPath,
        color = highlightColor.copy(alpha = (highlightColor.alpha * 0.35f).coerceIn(0f, 0.32f)),
        style = Stroke(width = 1.2f),
    )
}

private fun DrawScope.drawFogBanks(timeSec: Float) {
    // Crisp layered undulating mist wave bands (clean top crest, gentle fade toward bottom)
    for (i in 0..5) {
        val baseY = size.height * (0.18f + i * 0.14f)
        val amp = 18f + (i % 3) * 8f
        val freq = 0.0044f + (i % 2) * 0.0014f
        val phase = timeSec * (0.28f + i * 0.06f) * (if (i % 2 == 0) 1f else -1f) + i * 1.8f
        val height = size.height * (0.14f + (i % 2) * 0.05f)

        val path = Path().apply {
            moveTo(0f, baseY + height)
            val steps = 16
            for (s in 0..steps) {
                val x = (s.toFloat() / steps) * size.width
                val y = baseY + sin(x * freq + phase) * amp + cos(x * freq * 0.55f - phase * 0.6f) * amp * 0.42f
                lineTo(x, y)
            }
            lineTo(size.width, baseY + height)
            close()
        }

        val alpha = 0.15f + (i % 3) * 0.05f
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFEBF3FA).copy(alpha = alpha),
                    Color(0xFFC2D2E0).copy(alpha = alpha * 0.55f),
                    Color.Transparent,
                ),
                startY = baseY - amp,
                endY = baseY + height,
            ),
        )
    }
}

private fun DrawScope.drawRainScene(
    timeSec: Float,
    particles: List<WeatherParticle>,
    clouds: List<CloudFormation>,
    ripples: List<SplashRipple>,
    intensity: Float,
    windSlant: Float,
    isThunderstorm: Boolean,
) {
    // Brooding multi-lobe storm canopy across upper sky
    val canopyClouds = rememberCanopy(clouds)
    drawCloudDeck(
        timeSec = timeSec * 1.35f,
        clouds = canopyClouds,
        highlightColor = if (isThunderstorm) Color(0xFF47577D) else Color(0xFF5D7A9E),
        bodyColor = if (isThunderstorm) Color(0xFF1F2A47) else Color(0xFF2B4463),
        shadowColor = if (isThunderstorm) Color(0xFF0A0F1F) else Color(0xFF0F2036),
        density = if (isThunderstorm) 1.08f else 0.96f,
        highlightBiasX = 0f,
    )

    // Thunderstorm ambient sky glow & branched lightning bolts
    var lightningFlash = 0f
    if (isThunderstorm) {
        val cycle = timeSec % 6.8f
        lightningFlash = when {
            cycle in 0.0f..0.09f -> 0.42f * (1f - cycle / 0.09f)
            cycle in 0.16f..0.28f -> 0.28f * (1f - (cycle - 0.16f) / 0.12f)
            cycle in 3.60f..3.68f -> 0.30f * (1f - (cycle - 3.60f) / 0.08f)
            else -> 0f
        }
        if (lightningFlash > 0.01f) {
            val boltOriginX = if (cycle < 1f) size.width * 0.28f else size.width * 0.72f
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFDCEBFF).copy(alpha = lightningFlash * 0.65f),
                        Color(0xFF9EBDF7).copy(alpha = lightningFlash * 0.22f),
                        Color.Transparent,
                    )
                )
            )
            drawLightningBolt(
                originX = boltOriginX,
                intensity = (lightningFlash / 0.42f).coerceIn(0f, 1f),
                seed = if (cycle < 1f) 1 else 2,
            )
        }
    }

    // Gentle wind gust modulation
    val gust = 1f + 0.16f * sin(timeSec * 0.45f)
    val slant = windSlant * gust
    val dropCount = (particles.size * intensity.coerceIn(0.6f, 1.0f)).toInt().coerceAtLeast(52)

    for (i in 0 until dropCount) {
        val p = particles[i]
        val travel = (p.ySeed + timeSec * p.speed * (0.85f + intensity * 0.28f)) % 1.18f
        val y = (travel - 0.09f) * size.height
        val xDrift = (p.xSeed - timeSec * p.speed * slant * 0.7f)
        val wrappedX = ((xDrift % 1.25f) + 1.25f) % 1.25f - 0.125f
        val x = wrappedX * size.width

        val streakLen = when (p.layer) {
            0 -> 26f + p.radius * 8f
            1 -> 44f + p.radius * 12f
            else -> 68f + p.radius * 15f
        }
        val dx = -streakLen * slant * 1.15f
        val boost = if (lightningFlash > 0.05f) 0.20f else 0f
        val color = when (p.tintIndex) {
            0 -> Color(0xFFD6EEFF)
            1 -> Color(0xFFB3DAFF)
            else -> Color(0xFFEDF6FF)
        }.copy(alpha = (p.alpha + boost).coerceIn(0f, 0.92f))

        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(x + dx, y + streakLen),
            strokeWidth = p.radius,
            cap = StrokeCap.Round,
        )
    }

    // Subtle rain mist glow near bottom + expanding impact ripples
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                Color(0xFFA9D0F5).copy(alpha = 0.08f + intensity * 0.04f),
            ),
            startY = size.height * 0.76f,
            endY = size.height,
        )
    )
    ripples.forEach { r ->
        val progress = (r.phase + timeSec * r.speed) % 1f
        val alpha = (1f - progress) * 0.28f
        val rx = 6f + progress * 28f
        val ry = 2f + progress * 7f
        val cx = r.xSeed * size.width
        val cy = r.yFrac * size.height
        drawOval(
            color = Color(0xFFD6ECFF).copy(alpha = alpha),
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 1.3f),
        )
    }
}

private fun DrawScope.drawLightningBolt(
    originX: Float,
    intensity: Float,
    seed: Int,
) {
    val segs = 7
    val stepY = (size.height * 0.56f) / segs
    val path = Path()
    var cx = originX
    var cy = 0f
    path.moveTo(cx, cy)

    var branchStart = Offset.Zero
    for (s in 1..segs) {
        val dir = if ((s + seed) % 2 == 0) 1f else -1f
        val jitter = (18f + hash01(s * 31 + seed * 17) * 44f) * dir
        cx += jitter
        cy += stepY
        path.lineTo(cx, cy)
        if (s == 3) {
            branchStart = Offset(cx, cy)
        }
    }

    // Secondary fork
    val branch = Path().apply {
        moveTo(branchStart.x, branchStart.y)
        val bDir = if (seed == 1) 1f else -1f
        lineTo(branchStart.x + 36f * bDir, branchStart.y + stepY * 0.9f)
        lineTo(branchStart.x + 18f * bDir, branchStart.y + stepY * 1.8f)
        lineTo(branchStart.x + 48f * bDir, branchStart.y + stepY * 2.5f)
    }

    // Soft electric glow stroke
    drawPath(
        path = path,
        color = Color(0xFF9AC5FF).copy(alpha = 0.55f * intensity),
        style = Stroke(width = 12f, cap = StrokeCap.Round),
    )
    drawPath(
        path = branch,
        color = Color(0xFF9AC5FF).copy(alpha = 0.40f * intensity),
        style = Stroke(width = 7f, cap = StrokeCap.Round),
    )
    // Bright white core bolt
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.92f * intensity),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
    )
    drawPath(
        path = branch,
        color = Color.White.copy(alpha = 0.72f * intensity),
        style = Stroke(width = 2.0f, cap = StrokeCap.Round),
    )
}

private fun DrawScope.drawSnowScene(
    timeSec: Float,
    particles: List<WeatherParticle>,
    clouds: List<CloudFormation>,
    intensity: Float,
    windKmh: Float,
) {
    // Soft winter sculpted cloud deck near top & snowy glow near bottom
    drawCloudDeck(
        timeSec = timeSec * 0.55f,
        clouds = rememberCanopy(clouds).take(5),
        highlightColor = Color(0xFFEFF6FF),
        bodyColor = Color(0xFFB3CAE3),
        shadowColor = Color(0xFF5C7FA6),
        density = 0.72f,
        highlightBiasX = 0.06f,
    )
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0xFFEBF5FF).copy(alpha = 0.18f)),
            startY = size.height * 0.72f,
            endY = size.height,
        )
    )

    val windDrift = (windKmh / 42f).coerceIn(0f, 0.35f) * 0.14f
    val flakeCount = (particles.size * intensity.coerceIn(0.65f, 1.0f)).toInt().coerceAtLeast(48)

    for (i in 0 until flakeCount) {
        val p = particles[i]
        val yProgress = (p.ySeed + timeSec * p.speed * (0.8f + intensity * 0.35f)) % 1.12f
        val y = (yProgress - 0.06f) * size.height
        val swayAmp = when (p.layer) {
            0 -> 14f
            1 -> 28f
            else -> 42f
        }
        val sway = sin(timeSec * (0.55f + p.layer * 0.25f) + p.phase) * swayAmp
        val baseX = (((p.xSeed + timeSec * windDrift * (0.6f + p.layer * 0.35f)) % 1.12f) - 0.06f) * size.width
        val x = baseX + sway

        if (p.layer == 2) {
            // Soft bokeh foreground snowflake glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = p.alpha * 1.15f),
                        Color(0xFFDDF0FF).copy(alpha = p.alpha * 0.4f),
                        Color.Transparent,
                    ),
                    center = Offset(x, y),
                    radius = p.radius * 1.8f,
                ),
                center = Offset(x, y),
                radius = p.radius * 1.8f,
            )
        } else {
            val flakeColor = if (p.tintIndex == 0) Color.White else Color(0xFFE3F2FF)
            drawCircle(
                color = flakeColor.copy(alpha = p.alpha),
                radius = p.radius,
                center = Offset(x, y),
            )
        }
    }
}

private fun rememberCanopy(clouds: List<CloudFormation>): List<CloudFormation> =
    clouds.take(6).mapIndexed { idx, c ->
        c.copy(
            yFrac = (0.04f + (idx % 3) * 0.065f).coerceAtMost(0.22f),
            widthFrac = (c.widthFrac * 1.18f).coerceAtMost(0.96f),
            heightFrac = (c.heightFrac * 1.12f).coerceAtMost(0.20f),
        )
    }

private fun hash01(seed: Int): Float {
    var x = seed * 374761393 + 668265263
    x = (x xor (x shr 13)) * 1274126177
    x = x xor (x shr 16)
    return (abs(x) % 10000) / 10000f
}
