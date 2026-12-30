package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecast
import com.example.model.DayChartMetric
import com.example.model.HourlyForecastPoint
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.formatPrecip
import com.example.model.formatPressure
import com.example.model.formatSnow
import com.example.model.formatSpeed
import com.example.model.formatTemp
import com.example.model.windCompassLabel
import com.example.ui.components.DailyCertaintyBanner
import com.example.ui.components.WeatherCardHeader
import com.example.ui.components.WeatherConditionIcon
import com.example.ui.components.WeatherGlassCard
import com.example.ui.theme.OnSkyMuted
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
import kotlin.math.roundToInt

@Composable
fun WeatherDayDetailSheet(
    bundle: CityWeatherBundle,
    selectedDayIndex: Int,
    selectedMetric: DayChartMetric,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    onSelectDay: (Int) -> Unit,
    onSelectMetric: (DayChartMetric) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClose() }
    val day = bundle.dailyTenDays.getOrNull(selectedDayIndex) ?: return
    val hours = day.hourlyBreakdown
    var inspectedHourIdx by remember(selectedDayIndex, hours.size) {
        mutableIntStateOf(
            if (hours.isNotEmpty()) (hours.size / 2).coerceIn(0, hours.lastIndex) else 0
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF071124).copy(alpha = 0.54f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        WeatherGlassCard(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("weather_day_detail_sheet"),
            cornerRadius = 32.dp,
            containerColor = Color(0xFF10203C).copy(alpha = 0.80f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bundle.city.name,
                            style = MaterialTheme.typography.labelLarge.copy(color = OnSkyMuted),
                            maxLines = 1,
                        )
                        Text(
                            text = day.fullDateLabel,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("day_detail_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close forecast detail",
                            tint = OnSkyPrimary,
                        )
                    }
                }

                // 10-Day Quick Day Switcher Pills (Apple Weather style calendar strip)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    bundle.dailyTenDays.forEach { d ->
                        val active = d.dayIndex == selectedDayIndex
                        val dateNum = d.dateKey.takeLast(2)
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (active) RainBlue.copy(alpha = 0.34f)
                                    else Color.White.copy(alpha = 0.08f)
                                )
                                .border(
                                    width = if (active) 1.2.dp else 0.6.dp,
                                    color = if (active) RainBlue else Color.White.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { onSelectDay(d.dayIndex) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("day_picker_pill_${d.dayIndex}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = when (d.dayIndex) {
                                    0 -> "Today"
                                    1 -> "Tmrw"
                                    else -> d.dayLabel
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (active) OnSkyPrimary else OnSkySecondary,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                ),
                            )
                            Text(
                                text = dateNum,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (active) RainBlue else OnSkyPrimary,
                                ),
                            )
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                // Scrollable Complete In-App Breakdown
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Day Hero Headline Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "${formatTemp(day.tempMaxC, tempUnit)}°",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        color = OnSkyPrimary,
                                        fontWeight = FontWeight.Light,
                                    ),
                                )
                                Text(
                                    text = "/ ${formatTemp(day.tempMinC, tempUnit)}°",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        color = OnSkySecondary,
                                        fontWeight = FontWeight.Normal,
                                    ),
                                    modifier = Modifier.padding(bottom = 5.dp),
                                )
                            }
                            Text(
                                text = day.conditionLabel,
                                style = MaterialTheme.typography.titleLarge.copy(color = OnSkyPrimary),
                            )
                            Text(
                                text = "Feels like ${formatTemp(day.feelsMinC, tempUnit)}° to ${formatTemp(day.feelsMaxC, tempUnit)}°",
                                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyMuted),
                            )
                        }
                        WeatherConditionIcon(
                            weatherCode = day.weatherCode,
                            isDay = true,
                            size = 56.dp,
                        )
                    }

                    // Metric Switcher Tabs (Temperature, Precipitation, UV, Wind, Humidity, Pressure)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DayChartMetric.entries.forEach { metric ->
                            val selected = metric == selectedMetric
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) Color.White.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = 0.08f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) Color.White.copy(alpha = 0.5f) else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .clickable { onSelectMetric(metric) }
                                    .padding(horizontal = 16.dp)
                                    .testTag("day_metric_tab_${metric.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = metric.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected) OnSkyPrimary else OnSkySecondary,
                                    ),
                                )
                            }
                        }
                    }

                    // Interactive 24-Hour Touch-Scrubbable Chart Card
                    if (hours.isNotEmpty()) {
                        val activeHour = hours.getOrNull(inspectedHourIdx.coerceIn(0, hours.lastIndex)) ?: hours.first()
                        WeatherGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color(0xFF0A162B).copy(alpha = 0.65f),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                // Live readout of the selected/dragged hour
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(
                                            text = "${activeHour.hourLabel} · ${day.dayLabel}",
                                            style = MaterialTheme.typography.labelLarge.copy(color = RainBlue),
                                        )
                                        Text(
                                            text = formatHourMetricHeadline(activeHour, selectedMetric, tempUnit, speedUnit),
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                color = OnSkyPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                        )
                                    }
                                    Text(
                                        text = "Drag chart to inspect",
                                        style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                                    )
                                }

                                InteractiveHourlyMetricChart(
                                    hours = hours,
                                    metric = selectedMetric,
                                    inspectedIndex = inspectedHourIdx.coerceIn(0, hours.lastIndex),
                                    tempUnit = tempUnit,
                                    speedUnit = speedUnit,
                                    onInspectIndex = { inspectedHourIdx = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(165.dp),
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("12 AM", style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted))
                                    Text("6 AM", style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted))
                                    Text("12 PM", style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted))
                                    Text("6 PM", style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted))
                                    Text("11 PM", style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted))
                                }
                            }
                        }

                        // Horizontal Hour-by-Hour Cards for this specific day
                        WeatherGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = Color(0xFF0A162B).copy(alpha = 0.55f),
                        ) {
                            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                WeatherCardHeader(
                                    icon = Icons.Rounded.CalendarToday,
                                    title = "${day.dayLabel} Hour-by-Hour",
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    hours.forEachIndexed { idx, pt ->
                                        val isInspected = idx == inspectedHourIdx
                                        Column(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(
                                                    if (isInspected) RainBlue.copy(alpha = 0.28f)
                                                    else Color.Transparent
                                                )
                                                .clickable { inspectedHourIdx = idx }
                                                .padding(vertical = 8.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = pt.hourLabel,
                                                style = MaterialTheme.typography.labelMedium.copy(color = OnSkyPrimary),
                                            )
                                            WeatherConditionIcon(
                                                weatherCode = pt.weatherCode,
                                                isDay = pt.isDay,
                                                size = 22.dp,
                                            )
                                            Text(
                                                text = if (pt.precipProbability >= 10) "${pt.precipProbability}%" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(color = ThermalCyan),
                                            )
                                            Text(
                                                text = "${formatTemp(pt.tempC, tempUnit)}°",
                                                style = MaterialTheme.typography.titleSmall.copy(color = OnSkyPrimary),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Per-day Forecast Certainty & Storm/Snow/Rain Window
                    DailyCertaintyBanner(
                        day = day,
                        tempUnit = tempUnit,
                        speedUnit = speedUnit,
                    )

                    // Daily Summary Outlook Card (Pure in-app commentary)
                    WeatherGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = Color(0xFF0A162B).copy(alpha = 0.55f),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WeatherCardHeader(icon = Icons.Rounded.Cloud, title = "Daily Summary")
                            Text(
                                text = day.summaryText,
                                style = MaterialTheme.typography.bodyLarge.copy(color = OnSkyPrimary),
                            )
                        }
                    }

                    // Full In-App Condition Breakdown Cards for that Day
                    DayBreakdownGrid(day = day, tempUnit = tempUnit, speedUnit = speedUnit)

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun DayBreakdownGrid(
    day: DailyForecast,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
) {
    val daylightHours = (day.daylightDurationSeconds / 3600.0).toInt()
    val daylightMins = ((day.daylightDurationSeconds % 3600.0) / 60.0).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DayBreakdownCell(
                icon = Icons.Rounded.WaterDrop,
                title = if (day.snowfallSumCm >= 0.2) "Snow & Precip" else "Precipitation",
                value = if (day.snowfallSumCm >= 0.2) formatSnow(day.snowfallSumCm, speedUnit) else formatPrecip(day.precipSumMm, speedUnit),
                detail = if (day.snowfallSumCm >= 0.2) {
                    "${day.precipProbabilityMax}% chance · Liquid ${formatPrecip(day.precipSumMm, speedUnit)}"
                } else {
                    "${day.precipProbabilityMax}% max chance"
                },
                modifier = Modifier.weight(1f),
            )
            DayBreakdownCell(
                icon = Icons.Rounded.Air,
                title = "Wind & Gusts",
                value = formatSpeed(day.windMaxKmh, speedUnit),
                detail = "Gusts ${formatSpeed(day.windGustMaxKmh, speedUnit)} · ${windCompassLabel(day.windDirectionDeg)}",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DayBreakdownCell(
                icon = Icons.Rounded.WbSunny,
                title = "Peak UV Index",
                value = "${day.uvIndexMax.roundToInt()}",
                detail = when {
                    day.uvIndexMax < 3 -> "Low sun exposure"
                    day.uvIndexMax < 6 -> "Moderate — SPF 30+"
                    day.uvIndexMax < 8 -> "High — seek midday shade"
                    else -> "Very high sun protection needed"
                },
                modifier = Modifier.weight(1f),
            )
            DayBreakdownCell(
                icon = Icons.Rounded.WbTwilight,
                title = "Daylight",
                value = "${daylightHours}h ${daylightMins}m",
                detail = "Rise ${day.sunriseFormatted} · Set ${day.sunsetFormatted}",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DayBreakdownCell(
                icon = Icons.Rounded.DeviceThermostat,
                title = "Humidity & Dew",
                value = "${day.avgHumidityPercent}%",
                detail = "Avg dew point ${formatTemp(day.avgDewPointC, tempUnit)}° · Clouds ${day.avgCloudCoverPercent}%",
                modifier = Modifier.weight(1f),
            )
            DayBreakdownCell(
                icon = Icons.Rounded.Compress,
                title = "Pressure Range",
                value = formatPressure(day.pressureMaxHpa, speedUnit),
                detail = "Low ${formatPressure(day.pressureMinHpa, speedUnit)}",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun DayBreakdownCell(
    icon: ImageVector,
    title: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    WeatherGlassCard(
        modifier = modifier.height(126.dp),
        containerColor = Color(0xFF0A162B).copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            WeatherCardHeader(icon = icon, title = title)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.SemiBold,
                ),
                maxLines = 1,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkySecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun InteractiveHourlyMetricChart(
    hours: List<HourlyForecastPoint>,
    metric: DayChartMetric,
    inspectedIndex: Int,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    onInspectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (hours.isEmpty()) return

    val values = remember(hours, metric, tempUnit, speedUnit) {
        hours.map { pt -> metricNumericValue(pt, metric, tempUnit, speedUnit) }
    }
    val rawMin = values.minOrNull() ?: 0f
    val rawMax = values.maxOrNull() ?: 10f
    val minVal = when (metric) {
        DayChartMetric.PRECIPITATION, DayChartMetric.UV, DayChartMetric.WIND, DayChartMetric.HUMIDITY -> 0f
        else -> rawMin - 2f
    }
    val maxVal = when (metric) {
        DayChartMetric.PRECIPITATION, DayChartMetric.HUMIDITY -> 100f
        DayChartMetric.UV -> maxOf(11f, rawMax + 1f)
        else -> (rawMax + 2f).coerceAtLeast(minVal + 2f)
    }

    val lineColors = when (metric) {
        DayChartMetric.TEMPERATURE -> listOf(ThermalCyan, ThermalGreen, ThermalYellow, ThermalOrange)
        DayChartMetric.PRECIPITATION -> listOf(RainBlue, ThermalCyan)
        DayChartMetric.UV -> listOf(ThermalGreen, SolarAmber, ThermalCoral)
        DayChartMetric.WIND -> listOf(ThermalCyan, RainBlue)
        DayChartMetric.HUMIDITY -> listOf(ThermalCyan, StormViolet)
        DayChartMetric.PRESSURE -> listOf(SolarAmber, ThermalGreen)
    }

    Canvas(
        modifier = modifier
            .pointerInput(hours.size) {
                detectTapGestures { offset ->
                    val idx = ((offset.x / size.width.coerceAtLeast(1)) * (hours.size - 1))
                        .roundToInt()
                        .coerceIn(0, hours.lastIndex)
                    onInspectIndex(idx)
                }
            }
            .pointerInput(hours.size) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val idx = ((change.position.x / size.width.coerceAtLeast(1)) * (hours.size - 1))
                        .roundToInt()
                        .coerceIn(0, hours.lastIndex)
                    onInspectIndex(idx)
                }
            }
    ) {
        val padTop = 14f
        val padBottom = 14f
        val usableH = (size.height - padTop - padBottom).coerceAtLeast(10f)
        val span = (maxVal - minVal).coerceAtLeast(1f)

        // Subtle dashed horizontal gridlines
        for (step in 0..3) {
            val y = padTop + usableH * (step / 3f)
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
            )
        }

        if (metric == DayChartMetric.PRECIPITATION) {
            val barSlot = size.width / hours.size.coerceAtLeast(1)
            val barWidth = (barSlot * 0.56f).coerceAtLeast(6f)
            values.forEachIndexed { idx, v ->
                val norm = ((v - minVal) / span).coerceIn(0.03f, 1f)
                val barH = usableH * norm
                val x = idx * barSlot + (barSlot - barWidth) / 2f
                val y = padTop + usableH - barH
                val active = idx == inspectedIndex
                drawRoundRect(
                    color = if (active) Color.White else RainBlue.copy(alpha = if (v >= 10f) 0.88f else 0.28f),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        } else {
            val pts = values.mapIndexed { idx, v ->
                val x = if (hours.size == 1) size.width / 2f else (idx.toFloat() / (hours.size - 1)) * size.width
                val norm = ((v - minVal) / span).coerceIn(0f, 1f)
                val y = padTop + usableH * (1f - norm)
                Offset(x, y)
            }

            val linePath = Path()
            val fillPath = Path()
            pts.forEachIndexed { idx, pt ->
                if (idx == 0) {
                    linePath.moveTo(pt.x, pt.y)
                    fillPath.moveTo(pt.x, size.height)
                    fillPath.lineTo(pt.x, pt.y)
                } else {
                    val prev = pts[idx - 1]
                    val midX = (prev.x + pt.x) / 2f
                    linePath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                    fillPath.cubicTo(midX, prev.y, midX, pt.y, pt.x, pt.y)
                }
            }
            pts.lastOrNull()?.let { last ->
                fillPath.lineTo(last.x, size.height)
                fillPath.close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColors.first().copy(alpha = 0.34f),
                        Color.Transparent,
                    )
                ),
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(lineColors),
                style = Stroke(width = 5f, cap = StrokeCap.Round),
            )

            // Active scrubber crosshair + glowing point
            val safeIdx = inspectedIndex.coerceIn(0, pts.lastIndex)
            val activePt = pts[safeIdx]
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(activePt.x, padTop),
                end = Offset(activePt.x, size.height - padBottom),
                strokeWidth = 2f,
            )
            drawCircle(
                color = lineColors.first().copy(alpha = 0.35f),
                radius = 16f,
                center = activePt,
            )
            drawCircle(
                color = Color.White,
                radius = 7.5f,
                center = activePt,
            )
        }
    }
}

private fun metricNumericValue(
    pt: HourlyForecastPoint,
    metric: DayChartMetric,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
): Float = when (metric) {
    DayChartMetric.TEMPERATURE -> formatTemp(pt.tempC, tempUnit).toFloat()
    DayChartMetric.PRECIPITATION -> pt.precipProbability.toFloat()
    DayChartMetric.UV -> pt.uvIndex.toFloat()
    DayChartMetric.WIND -> if (speedUnit == SpeedUnit.MPH) (pt.windKmh * 0.621371).toFloat() else pt.windKmh.toFloat()
    DayChartMetric.HUMIDITY -> pt.humidityPercent.toFloat()
    DayChartMetric.PRESSURE -> pt.pressureHpa.toFloat()
}

private fun formatHourMetricHeadline(
    pt: HourlyForecastPoint,
    metric: DayChartMetric,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
): String = when (metric) {
    DayChartMetric.TEMPERATURE -> "${formatTemp(pt.tempC, tempUnit)}°  (Feels ${formatTemp(pt.feelsLikeC, tempUnit)}°)"
    DayChartMetric.PRECIPITATION -> "${pt.precipProbability}% chance · ${formatPrecip(pt.precipMm, speedUnit)}"
    DayChartMetric.UV -> "UV ${pt.uvIndex.roundToInt()}"
    DayChartMetric.WIND -> "${formatSpeed(pt.windKmh, speedUnit)} ${windCompassLabel(pt.windDirectionDeg)} · Gusts ${formatSpeed(pt.windGustKmh, speedUnit)}"
    DayChartMetric.HUMIDITY -> "${pt.humidityPercent}% · Dew ${formatTemp(pt.dewPointC, tempUnit)}°"
    DayChartMetric.PRESSURE -> formatPressure(pt.pressureHpa, speedUnit)
}
