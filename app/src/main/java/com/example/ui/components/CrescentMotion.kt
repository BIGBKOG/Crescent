package com.example.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Shared spring & easing specs so every animation in Crescent shares one cohesive liquid-glass feel.
 */
object CrescentMotion {
    val SilkEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    fun <T> snappySpring() = spring<T>(
        dampingRatio = 0.74f,
        stiffness = 520f,
    )

    fun <T> fluidSpring() = spring<T>(
        dampingRatio = 0.80f,
        stiffness = 380f,
    )

    fun <T> gentleSpring() = spring<T>(
        dampingRatio = 0.86f,
        stiffness = 280f,
    )

    fun dpSpring() = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = 400f,
    )

    fun offsetSpring() = spring<IntOffset>(
        dampingRatio = 0.80f,
        stiffness = 420f,
    )

    fun <T> fadeSpec(durationMs: Int = 220) = tween<T>(
        durationMillis = durationMs,
        easing = SilkEasing,
    )

    const val OVERLAY_ENTER_MS = 300
    const val OVERLAY_EXIT_MS = 220
    const val STANDARD_MS = 240
}

/**
 * Pure GPU-accelerated press-scale bounce without shifting layout bounds.
 */
fun Modifier.crescentPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.93f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = CrescentMotion.snappySpring(),
        label = "press_scale",
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
