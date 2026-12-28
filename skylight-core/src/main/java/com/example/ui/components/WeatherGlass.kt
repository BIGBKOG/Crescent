package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GlassCardStroke
import com.example.ui.theme.GlassHeaderTint
import com.example.ui.theme.GlassSurfaceDark
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StormViolet
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.ThermalCyan
import com.example.ui.theme.ThermalGreen
import com.example.ui.theme.ThermalOrange
import com.example.ui.theme.ThermalYellow

@Composable
fun WeatherGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    containerColor: Color = GlassSurfaceDark,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        containerColor.copy(alpha = (containerColor.alpha + 0.08f).coerceAtMost(0.56f)),
                        containerColor,
                    )
                )
            )
            .border(0.8.dp, GlassCardStroke, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        content = content,
    )
}

@Composable
fun WeatherCardHeader(
    icon: ImageVector,
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = GlassHeaderTint,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    color = GlassHeaderTint,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = GlassHeaderTint.copy(alpha = 0.85f),
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun WeatherConditionIcon(
    weatherCode: Int,
    isDay: Boolean,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier,
) {
    when (weatherCode) {
        0, 1 -> Icon(
            imageVector = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
            contentDescription = if (isDay) "Sunny" else "Clear night",
            tint = if (isDay) SolarAmber else Color(0xFFD6E4FF),
            modifier = modifier.size(size),
        )
        2 -> Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                contentDescription = null,
                tint = if (isDay) SolarAmber else Color(0xFFBFD4FF),
                modifier = Modifier
                    .size(size * 0.62f)
                    .align(Alignment.TopEnd),
            )
            Icon(
                imageVector = Icons.Rounded.Cloud,
                contentDescription = "Partly cloudy",
                tint = OnSkyPrimary,
                modifier = Modifier
                    .size(size * 0.84f)
                    .align(Alignment.BottomStart),
            )
        }
        3 -> Icon(
            imageVector = Icons.Rounded.WbCloudy,
            contentDescription = "Cloudy",
            tint = Color(0xFFDCE7F7),
            modifier = modifier.size(size),
        )
        45, 48 -> Icon(
            imageVector = Icons.Rounded.Dehaze,
            contentDescription = "Foggy",
            tint = Color(0xFFC9D9EE),
            modifier = modifier.size(size),
        )
        51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Cloud,
                contentDescription = "Rain",
                tint = Color(0xFFE3EEFC),
                modifier = Modifier
                    .size(size * 0.84f)
                    .align(Alignment.TopCenter),
            )
            Icon(
                imageVector = Icons.Rounded.WaterDrop,
                contentDescription = null,
                tint = RainBlue,
                modifier = Modifier
                    .size(size * 0.44f)
                    .align(Alignment.BottomCenter),
            )
        }
        71, 73, 75, 77, 85, 86 -> Icon(
            imageVector = Icons.Rounded.AcUnit,
            contentDescription = "Snow",
            tint = Color(0xFFDDF3FF),
            modifier = modifier.size(size),
        )
        95, 96, 99 -> Icon(
            imageVector = Icons.Rounded.Thunderstorm,
            contentDescription = "Thunderstorm",
            tint = StormViolet,
            modifier = modifier.size(size),
        )
        else -> Icon(
            imageVector = Icons.Rounded.Grain,
            contentDescription = "Weather",
            tint = OnSkyPrimary,
            modifier = modifier.size(size),
        )
    }
}

/**
 * Apple-Weather-style multi-stop thermal range bar normalized across the 10-day temperature spectrum.
 */
@Composable
fun TemperatureRangeBar(
    dayMinC: Double,
    dayMaxC: Double,
    weekMinC: Double,
    weekMaxC: Double,
    currentTempC: Double? = null,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .height(6.dp)
            .clip(CircleShape)
    ) {
        val totalSpan = (weekMaxC - weekMinC).coerceAtLeast(1.0)
        val startFrac = ((dayMinC - weekMinC) / totalSpan).toFloat().coerceIn(0f, 1f)
        val endFrac = ((dayMaxC - weekMinC) / totalSpan).toFloat().coerceIn(startFrac + 0.04f, 1f)

        // Track
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )

        val barLeft = size.width * startFrac
        val barWidth = (size.width * (endFrac - startFrac)).coerceAtLeast(size.height)

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(ThermalCyan, ThermalGreen, ThermalYellow, ThermalOrange, ThermalCoral),
                startX = 0f,
                endX = size.width,
            ),
            topLeft = Offset(barLeft, 0f),
            size = Size(barWidth, size.height),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )

        if (currentTempC != null) {
            val curFrac = ((currentTempC - weekMinC) / totalSpan).toFloat().coerceIn(startFrac, endFrac)
            val dotX = (size.width * curFrac).coerceIn(size.height * 0.6f, size.width - size.height * 0.6f)
            drawCircle(
                color = Color(0xFF0A1426),
                radius = size.height * 0.85f,
                center = Offset(dotX, size.height / 2f),
            )
            drawCircle(
                color = Color.White,
                radius = size.height * 0.56f,
                center = Offset(dotX, size.height / 2f),
            )
        }
    }
}
