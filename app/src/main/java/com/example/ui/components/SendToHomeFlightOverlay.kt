package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.model.CrescentUiState
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Silky liquid-glass arc animation flying an app or folder from the App Drawer release spot
 * straight down onto its exact destination cell on the Home Screen grid.
 */
@Composable
fun SendToHomeFlightOverlay(
    flight: SendToHomeFlight,
    state: CrescentUiState,
    crossDrag: CrescentCrossLayerDragState,
    onFlightLanded: (SendToHomeFlight) -> Unit,
) {
    val density = LocalDensity.current
    val progress = remember(flight.id) { Animatable(0f) }

    LaunchedEffect(flight.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 520,
                easing = CubicBezierEasing(0.18f, 0.88f, 0.24f, 1.0f),
            ),
        )
        onFlightLanded(flight)
    }

    val p = progress.value.coerceIn(0f, 1f)
    val cols = state.settings.gridColumns.coerceAtLeast(1)
    val rows = state.settings.gridRows.coerceAtLeast(1)
    val grid = crossDrag.homeGridBounds

    val targetOffset = if (grid != Rect.Zero) {
        val cellW = grid.width / cols
        val cellH = grid.height / rows
        Offset(
            x = grid.left + cellW * (flight.targetCol + 0.5f),
            y = grid.top + cellH * (flight.targetRow + 0.5f),
        )
    } else {
        Offset(
            x = (crossDrag.rootSize.width / 2f).coerceAtLeast(120f),
            y = (crossDrag.rootSize.height * 0.42f).coerceAtLeast(240f),
        )
    }

    val start = flight.startRootOffset
    val control = Offset(
        x = (start.x + targetOffset.x) / 2f + (if (targetOffset.x > start.x) -40f else 40f),
        y = min(start.y, targetOffset.y) - 110f,
    )

    // Quadratic Bezier interpolation
    val inv = 1f - p
    val currentX = inv * inv * start.x + 2f * inv * p * control.x + p * p * targetOffset.x
    val currentY = inv * inv * start.y + 2f * inv * p * control.y + p * p * targetOffset.y

    val iconDp = 56.dp
    val iconHalfPx = with(density) { (iconDp / 2).toPx() }
    val arcLift = sin(p * Math.PI).toFloat()
    val scale = 1.08f + 0.22f * arcLift - 0.14f * p
    val glowAlpha = (0.55f * (1f - p * 0.6f)).coerceIn(0f, 0.55f)
    val accentColor = if (flight.folderSnapshot != null) SolarAmber else RainBlue

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(60f),
    ) {
        // Subtle luminous comet trail along the arc path
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trailStart = (p - 0.28f).coerceAtLeast(0f)
            if (p > 0.04f) {
                val trailPath = Path()
                val steps = 14
                for (i in 0..steps) {
                    val t = trailStart + (p - trailStart) * (i / steps.toFloat())
                    val ti = 1f - t
                    val px = ti * ti * start.x + 2f * ti * t * control.x + t * t * targetOffset.x
                    val py = ti * ti * start.y + 2f * ti * t * control.y + t * t * targetOffset.y
                    if (i == 0) trailPath.moveTo(px, py) else trailPath.lineTo(px, py)
                }
                drawPath(
                    path = trailPath,
                    color = accentColor.copy(alpha = 0.36f * (1f - p * 0.7f)),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }

        // Flying icon inside a glowing liquid-glass halo
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (currentX - iconHalfPx).roundToInt(),
                        y = (currentY - iconHalfPx).roundToInt(),
                    )
                }
                .size(iconDp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = (1f - ((p - 0.86f) / 0.14f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
                    shadowElevation = 22f * (1f - p * 0.4f)
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(iconDp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = glowAlpha * 0.45f))
                    .border(1.4.dp, accentColor.copy(alpha = glowAlpha), RoundedCornerShape(18.dp)),
            )
            if (flight.folderSnapshot != null) {
                CrescentFolderIcon(
                    folder = flight.folderSnapshot,
                    installedApps = state.installedApps,
                    size = 52.dp,
                    cornerRadius = 15.dp,
                )
            } else {
                val item = remember(flight.itemKey, state.installedApps) {
                    resolveCrescentItem(flight.itemKey, state.installedApps)
                }
                if (item != null) {
                    CrescentItemIcon(
                        item = item,
                        size = 52.dp,
                        cornerRadius = 14.dp,
                    )
                }
            }
        }
    }
}
