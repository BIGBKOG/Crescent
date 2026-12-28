package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Frosted liquid-glass container supporting smoothly animated blur intensity,
 * frosted toggle transitions, and optional gyroscope-driven refraction highlight / tilt physics.
 */
@Composable
fun LiquidGlassSurface(
    frostedEnabled: Boolean,
    blurDp: Float,
    tiltX: Float = 0f,
    tiltY: Float = 0f,
    gyroEnabled: Boolean = false,
    cornerRadius: Dp = 28.dp,
    modifier: Modifier = Modifier,
    baseAlpha: Float = 0.28f,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveTiltX by animateFloatAsState(
        targetValue = if (gyroEnabled) tiltX.coerceIn(-1f, 1f) else 0f,
        animationSpec = CrescentMotion.gentleSpring(),
        label = "glass_tilt_x",
    )
    val effectiveTiltY by animateFloatAsState(
        targetValue = if (gyroEnabled) tiltY.coerceIn(-1f, 1f) else 0f,
        animationSpec = CrescentMotion.gentleSpring(),
        label = "glass_tilt_y",
    )
    val animatedBlurDp by animateFloatAsState(
        targetValue = if (frostedEnabled) blurDp.coerceIn(0f, 40f) else 0f,
        animationSpec = CrescentMotion.fluidSpring(),
        label = "glass_blur",
    )
    val blurFraction = (animatedBlurDp / 40f).coerceIn(0f, 1f)
    val tintAlpha = if (frostedEnabled) (baseAlpha + blurFraction * 0.28f).coerceIn(0.14f, 0.72f) else 0.90f
    val topColor by animateColorAsState(
        targetValue = if (frostedEnabled) {
            Color(0xFF1A2D52).copy(alpha = (tintAlpha + 0.08f).coerceAtMost(0.84f))
        } else {
            Color(0xE60B1528)
        },
        animationSpec = CrescentMotion.fadeSpec(260),
        label = "glass_top_color",
    )
    val bottomColor by animateColorAsState(
        targetValue = if (frostedEnabled) {
            Color(0xFF0A1428).copy(alpha = tintAlpha)
        } else {
            Color(0xE60B1528)
        },
        animationSpec = CrescentMotion.fadeSpec(260),
        label = "glass_bottom_color",
    )
    val sheenAlpha by animateFloatAsState(
        targetValue = if (frostedEnabled) (0.14f + blurFraction * 0.06f) else 0f,
        animationSpec = CrescentMotion.fadeSpec(260),
        label = "glass_sheen",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                if (gyroEnabled || kotlin.math.abs(effectiveTiltX) > 0.002f || kotlin.math.abs(effectiveTiltY) > 0.002f) {
                    rotationY = effectiveTiltX * 3.5f
                    rotationX = -effectiveTiltY * 2.8f
                    cameraDistance = 12f * density
                }
            }
            .clip(shape)
    ) {
        val sheenCenter = Offset(
            x = 180f + effectiveTiltX * 260f,
            y = 140f + effectiveTiltY * 220f,
        )

        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && animatedBlurDp > 0.5f) {
                        Modifier.blur((animatedBlurDp * 0.65f).dp)
                    } else {
                        Modifier
                    }
                )
                .background(Brush.verticalGradient(colors = listOf(topColor, bottomColor)))
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF7ECBFF).copy(alpha = sheenAlpha),
                            Color.Transparent,
                        ),
                        center = sheenCenter,
                        radius = 520f,
                    )
                )
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(
                    width = 0.9.dp,
                    brush = Brush.linearGradient(
                        colors = if (frostedEnabled) {
                            listOf(
                                Color.White.copy(alpha = (0.36f + effectiveTiltX * 0.12f).coerceIn(0.1f, 0.7f)),
                                Color.White.copy(alpha = 0.10f),
                                Color(0xFF6BC4FF).copy(alpha = (0.24f - effectiveTiltY * 0.10f).coerceIn(0.08f, 0.5f)),
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.10f),
                            )
                        }
                    ),
                    shape = shape,
                )
        )

        content()
    }
}
