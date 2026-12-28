package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CityWeatherBundle
import com.example.model.MoonPhaseInfo
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.WeatherMetricType
import com.example.model.formatPrecip
import com.example.model.formatPressure
import com.example.model.formatSpeed
import com.example.model.formatTemp
import com.example.model.formatVisibility
import com.example.model.windCompassLabel
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.StormViolet
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.ThermalCyan
import com.example.ui.theme.ThermalGreen
import com.example.ui.theme.ThermalOrange
import com.example.ui.theme.ThermalYellow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun BentoConditionSection(
    bundle: CityWeatherBundle,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    onMetricClick: (WeatherMetricType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = bundle.dailyTenDays.firstOrNull()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Full-width Air Quality card (Apple Weather style)
        bundle.airQuality?.let { aqi ->
            WeatherGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_air_quality"),
                onClick = { onMetricClick(WeatherMetricType.AIR_QUALITY) },
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WeatherCardHeader(
                        icon = Icons.Rounded.BlurOn,
                        title = "Air Quality",
                        trailing = "See More >",
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "${aqi.usAqi}",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Text(
                            text = aqi.category,
                            style = MaterialTheme.typography.titleLarge.copy(color = OnSkyPrimary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 3.dp),
                        )
                    }
                    SpectrumProgressBar(
                        progress = (aqi.usAqi / 300f).coerceIn(0.02f, 1f),
                        colors = listOf(ThermalGreen, ThermalYellow, ThermalOrange, ThermalCoral, StormViolet),
                    )
                    Text(
                        text = aqi.advice,
                        style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Row 1: UV Index + Sunrise & Sunset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val uvVal = bundle.currentUvIndex.roundToInt()
            val uvLabel = when {
                uvVal <= 2 -> "Low"
                uvVal <= 5 -> "Moderate"
                uvVal <= 7 -> "High"
                uvVal <= 10 -> "Very High"
                else -> "Extreme"
            }
            BentoMetricTile(
                icon = Icons.Rounded.WbSunny,
                title = "UV Index",
                primaryValue = "$uvVal",
                primarySubtitle = uvLabel,
                footer = "Peak today: ${today?.uvIndexMax?.roundToInt() ?: uvVal}. Tap for hourly UV.",
                tag = "card_uv_index",
                onClick = { onMetricClick(WeatherMetricType.UV_INDEX) },
                modifier = Modifier.weight(1f),
                centerContent = {
                    SpectrumProgressBar(
                        progress = (bundle.currentUvIndex.toFloat() / 11f).coerceIn(0.03f, 1f),
                        colors = listOf(ThermalGreen, ThermalYellow, ThermalOrange, ThermalCoral, StormViolet),
                    )
                },
            )

            BentoMetricTile(
                icon = Icons.Rounded.WbTwilight,
                title = if (bundle.isDay) "Sunset" else "Sunrise",
                primaryValue = if (bundle.isDay) today?.sunsetFormatted ?: "--" else today?.sunriseFormatted ?: "--",
                primarySubtitle = "",
                footer = if (bundle.isDay) "Sunrise: ${today?.sunriseFormatted ?: "--"}" else "Sunset: ${today?.sunsetFormatted ?: "--"}",
                tag = "card_sunrise_sunset",
                onClick = { onMetricClick(WeatherMetricType.SUNRISE_SUNSET) },
                modifier = Modifier.weight(1f),
                centerContent = {
                    SolarArcPreview(
                        isDay = bundle.isDay,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp),
                    )
                },
            )
        }

        // Row 2: Wind + Precipitation
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BentoMetricTile(
                icon = Icons.Rounded.Air,
                title = "Wind",
                primaryValue = formatSpeed(bundle.windKmh, speedUnit),
                primarySubtitle = windCompassLabel(bundle.windDirectionDeg),
                footer = "Gusts up to ${formatSpeed(bundle.windGustKmh, speedUnit)}",
                tag = "card_wind",
                onClick = { onMetricClick(WeatherMetricType.WIND) },
                modifier = Modifier.weight(1f),
                centerContent = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        WindCompassMini(
                            directionDeg = bundle.windDirectionDeg,
                            modifier = Modifier.size(56.dp),
                        )
                    }
                },
            )

            BentoMetricTile(
                icon = Icons.Rounded.WaterDrop,
                title = "Precipitation",
                primaryValue = formatPrecip(today?.precipSumMm ?: bundle.currentPrecipMm, speedUnit),
                primarySubtitle = "Today total",
                footer = "${today?.precipProbabilityMax ?: 0}% max chance today",
                tag = "card_precipitation",
                onClick = { onMetricClick(WeatherMetricType.PRECIPITATION) },
                modifier = Modifier.weight(1f),
                centerContent = {
                    val bars = bundle.hourlyNext24.take(8)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        bars.forEach { pt ->
                            val frac = (pt.precipProbability / 100f).coerceIn(0.10f, 1f)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height((34f * frac).dp)
                                    .clip(CircleShape)
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawRect(
                                        color = if (pt.precipProbability >= 20) RainBlue else Color.White.copy(alpha = 0.22f)
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }

        // Row 3: Feels Like + Humidity
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val feelsDelta = formatTemp(bundle.feelsLikeC, tempUnit) - formatTemp(bundle.currentTempC, tempUnit)
            val feelsNote = when {
                feelsDelta <= -2 -> "Wind makes it feel cooler."
                feelsDelta >= 2 -> "Humidity makes it feel warmer."
                else -> "Similar to the actual temperature."
            }
            BentoMetricTile(
                icon = Icons.Rounded.DeviceThermostat,
                title = "Feels Like",
                primaryValue = "${formatTemp(bundle.feelsLikeC, tempUnit)}°",
                primarySubtitle = "",
                footer = feelsNote,
                tag = "card_feels_like",
                onClick = { onMetricClick(WeatherMetricType.FEELS_LIKE) },
                modifier = Modifier.weight(1f),
            )

            BentoMetricTile(
                icon = Icons.Rounded.WaterDrop,
                title = "Humidity",
                primaryValue = "${bundle.humidityPercent}%",
                primarySubtitle = "",
                footer = "The dew point is ${formatTemp(bundle.dewPointC, tempUnit)}° right now.",
                tag = "card_humidity",
                onClick = { onMetricClick(WeatherMetricType.HUMIDITY) },
                modifier = Modifier.weight(1f),
            )
        }

        // Row 4: Visibility + Pressure
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val visLabel = when {
                bundle.visibilityMeters >= 14000 -> "Perfectly clear view."
                bundle.visibilityMeters >= 6000 -> "Good atmospheric clarity."
                else -> "Haze or mist reducing sight."
            }
            BentoMetricTile(
                icon = Icons.Rounded.RemoveRedEye,
                title = "Visibility",
                primaryValue = formatVisibility(bundle.visibilityMeters, speedUnit),
                primarySubtitle = "",
                footer = visLabel,
                tag = "card_visibility",
                onClick = { onMetricClick(WeatherMetricType.VISIBILITY) },
                modifier = Modifier.weight(1f),
            )

            BentoMetricTile(
                icon = Icons.Rounded.Compress,
                title = "Pressure",
                primaryValue = formatPressure(bundle.pressureHpa, speedUnit),
                primarySubtitle = bundle.pressureTrend,
                footer = "Tap for 24h barometric trend",
                tag = "card_pressure",
                onClick = { onMetricClick(WeatherMetricType.PRESSURE) },
                modifier = Modifier.weight(1f),
                centerContent = {
                    PressureArcMini(
                        pressureHpa = bundle.pressureHpa,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp),
                    )
                },
            )
        }

        // Full-width Moon Phase card
        WeatherGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("card_moon_phase"),
            onClick = { onMetricClick(WeatherMetricType.MOON_PHASE) },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeatherCardHeader(icon = Icons.Rounded.NightsStay, title = "Moon Phase")
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = bundle.moonPhase.phaseName,
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = "${(bundle.moonPhase.illuminationFraction * 100).roundToInt()}% illuminated · Full Moon in ${bundle.moonPhase.daysToFullMoon}d",
                        style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                    )
                }
                MoonDiscCanvas(
                    moon = bundle.moonPhase,
                    modifier = Modifier.size(58.dp),
                )
            }
        }
    }
}

@Composable
private fun BentoMetricTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    primaryValue: String,
    primarySubtitle: String,
    footer: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    centerContent: (@Composable () -> Unit)? = null,
) {
    WeatherGlassCard(
        modifier = modifier
            .height(176.dp)
            .testTag(tag),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            WeatherCardHeader(icon = icon, title = title)
            Column {
                Text(
                    text = primaryValue,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                )
                if (primarySubtitle.isNotEmpty()) {
                    Text(
                        text = primarySubtitle,
                        style = MaterialTheme.typography.titleSmall.copy(color = OnSkySecondary),
                        maxLines = 1,
                    )
                }
            }
            if (centerContent != null) {
                centerContent()
            }
            Text(
                text = footer,
                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SpectrumProgressBar(
    progress: Float,
    colors: List<Color>,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(7.dp)
            .clip(CircleShape)
    ) {
        drawRoundRect(
            brush = Brush.horizontalGradient(colors),
            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
        )
        val x = (size.width * progress.coerceIn(0f, 1f)).coerceIn(size.height, size.width - size.height)
        drawCircle(
            color = Color(0xFF0A1426),
            radius = size.height * 0.9f,
            center = Offset(x, size.height / 2f),
        )
        drawCircle(
            color = Color.White,
            radius = size.height * 0.6f,
            center = Offset(x, size.height / 2f),
        )
    }
}

@Composable
private fun SolarArcPreview(
    isDay: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val midY = size.height * 0.58f
        drawLine(
            color = Color.White.copy(alpha = 0.28f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 2f,
        )
        val path = Path()
        val steps = 40
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = size.width * t
            val wave = sin(t * PI * 1.4 - 0.6).toFloat()
            val y = midY - wave * (size.height * 0.36f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(listOf(Color(0xFF6B85B8), SolarAmber, Color(0xFF6B85B8))),
            style = Stroke(width = 4f, cap = StrokeCap.Round),
        )
        val sunFrac = if (isDay) 0.54f else 0.85f
        val sunX = size.width * sunFrac
        val sunY = midY - sin(sunFrac * PI * 1.4 - 0.6).toFloat() * (size.height * 0.36f)
        drawCircle(
            color = if (isDay) SolarAmber else Color(0xFF9EB9E8),
            radius = 7f,
            center = Offset(sunX, sunY),
        )
    }
}

@Composable
private fun WindCompassMini(
    directionDeg: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f - 4f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = Color.White.copy(alpha = 0.24f),
            radius = r,
            center = center,
            style = Stroke(width = 2.5f),
        )
        val rad = Math.toRadians((directionDeg - 90).toDouble())
        val tip = Offset(
            x = center.x + (cos(rad) * (r * 0.78f)).toFloat(),
            y = center.y + (sin(rad) * (r * 0.78f)).toFloat(),
        )
        val tail = Offset(
            x = center.x - (cos(rad) * (r * 0.55f)).toFloat(),
            y = center.y - (sin(rad) * (r * 0.55f)).toFloat(),
        )
        drawLine(
            color = ThermalCyan,
            start = tail,
            end = tip,
            strokeWidth = 4f,
            cap = StrokeCap.Round,
        )
        drawCircle(color = Color.White, radius = 4f, center = tip)
    }
}

@Composable
private fun PressureArcMini(
    pressureHpa: Double,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val norm = ((pressureHpa - 980.0) / 60.0).toFloat().coerceIn(0f, 1f)
        val stroke = 7f
        val arcSize = Size(size.width * 0.68f, size.height * 1.4f)
        val topLeft = Offset((size.width - arcSize.width) / 2f, 4f)
        drawArc(
            color = Color.White.copy(alpha = 0.20f),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        drawArc(
            brush = Brush.horizontalGradient(listOf(ThermalCyan, SolarAmber)),
            startAngle = 195f,
            sweepAngle = 150f * norm,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun MoonDiscCanvas(
    moon: MoonPhaseInfo,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val r = size.minDimension / 2f - 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
            color = Color(0xFF14213D),
            radius = r,
            center = c,
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.25f),
            radius = r,
            center = c,
            style = Stroke(width = 2f),
        )
        // Lit side overlay proportional to illumination
        val sweep = (moon.illuminationFraction * 360f).coerceIn(24f, 360f)
        val startAngle = if (moon.phaseFraction <= 0.5f) -90f else 90f
        drawArc(
            color = Color(0xFFEAF2FF),
            startAngle = startAngle,
            sweepAngle = sweep.coerceAtMost(180f),
            useCenter = true,
            topLeft = Offset(c.x - r, c.y - r),
            size = Size(r * 2f, r * 2f),
        )
        if (moon.illuminationFraction > 0.5f) {
            drawOval(
                color = Color(0xFFEAF2FF),
                topLeft = Offset(c.x - r * (moon.illuminationFraction - 0.5f) * 2f, c.y - r),
                size = Size((r * (moon.illuminationFraction - 0.5f) * 4f).coerceAtLeast(1f), r * 2f),
            )
        }
    }
}
