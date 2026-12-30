package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RemoveRedEye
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CertaintyFilter
import com.example.model.CityWeatherBundle
import com.example.model.DayChartMetric
import com.example.model.EnsembleModelSource
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.WeatherMetricType
import com.example.model.formatPrecip
import com.example.model.formatPressure
import com.example.model.formatSpeed
import com.example.model.formatTemp
import com.example.model.formatVisibility
import com.example.model.windCompassLabel
import com.example.ui.components.ForecastOutlookDetailContent
import com.example.ui.components.MoonDiscCanvas
import com.example.ui.components.SpectrumProgressBar
import com.example.ui.components.WeatherCardHeader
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
fun WeatherMetricDetailSheet(
    bundle: CityWeatherBundle,
    metricType: WeatherMetricType,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    selectedEnsembleModel: EnsembleModelSource = EnsembleModelSource.GFS,
    isLoadingEnsembleModel: Boolean = false,
    selectedCertaintyFilter: CertaintyFilter = CertaintyFilter.ALL,
    onSelectEnsembleModel: (EnsembleModelSource) -> Unit = {},
    onSelectCertaintyFilter: (CertaintyFilter) -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClose() }

    val hours = bundle.hourlyNext24
    var inspectedHour by remember(metricType, hours.size) { mutableIntStateOf(0) }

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
                .testTag("weather_metric_detail_sheet"),
            cornerRadius = 32.dp,
            containerColor = Color(0xFF10203C).copy(alpha = 0.80f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = bundle.city.name,
                            style = MaterialTheme.typography.labelLarge.copy(color = OnSkyMuted),
                        )
                        Text(
                            text = metricType.title,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("metric_detail_close_button"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close metric detail", tint = OnSkyPrimary)
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    when (metricType) {
                        WeatherMetricType.FORECAST_OUTLOOK -> {
                            ForecastOutlookDetailContent(
                                bundle = bundle,
                                tempUnit = tempUnit,
                                speedUnit = speedUnit,
                                selectedModel = selectedEnsembleModel,
                                isLoadingModel = isLoadingEnsembleModel,
                                selectedFilter = selectedCertaintyFilter,
                                onSelectModel = onSelectEnsembleModel,
                                onSelectFilter = onSelectCertaintyFilter,
                            )
                        }

                        WeatherMetricType.AIR_QUALITY -> {
                            val aqi = bundle.airQuality
                            if (aqi != null) {
                                WeatherGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = Color(0xFF0A162B).copy(alpha = 0.6f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        WeatherCardHeader(icon = Icons.Rounded.BlurOn, title = "US Air Quality Index")
                                        Text(
                                            text = "${aqi.usAqi} · ${aqi.category}",
                                            style = MaterialTheme.typography.headlineLarge.copy(color = OnSkyPrimary),
                                        )
                                        SpectrumProgressBar(
                                            progress = (aqi.usAqi / 300f).coerceIn(0.02f, 1f),
                                            colors = listOf(ThermalGreen, ThermalYellow, ThermalOrange, ThermalCoral, StormViolet),
                                        )
                                        Text(
                                            text = aqi.advice,
                                            style = MaterialTheme.typography.bodyLarge.copy(color = OnSkySecondary),
                                        )
                                    }
                                }
                                WeatherGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = Color(0xFF0A162B).copy(alpha = 0.55f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        WeatherCardHeader(icon = Icons.Rounded.BlurOn, title = "Pollutant Concentrations (μg/m³)")
                                        PollutantRow("PM2.5 (Fine Particles)", "${"%.1f".format(aqi.pm25)} μg/m³")
                                        PollutantRow("PM10 (Coarse Dust)", "${"%.1f".format(aqi.pm10)} μg/m³")
                                        PollutantRow("Ozone (O₃)", "${"%.1f".format(aqi.ozone)} μg/m³")
                                        PollutantRow("Nitrogen Dioxide (NO₂)", "${"%.1f".format(aqi.no2)} μg/m³")
                                        PollutantRow("Sulfur Dioxide (SO₂)", "${"%.1f".format(aqi.so2)} μg/m³")
                                        PollutantRow("Carbon Monoxide (CO)", "${"%.1f".format(aqi.co)} μg/m³")
                                    }
                                }
                            }
                        }

                        WeatherMetricType.SUNRISE_SUNSET -> {
                            val today = bundle.dailyTenDays.firstOrNull()
                            val tomorrow = bundle.dailyTenDays.getOrNull(1)
                            val hrs = ((today?.daylightDurationSeconds ?: 43200.0) / 3600.0).toInt()
                            val mins = (((today?.daylightDurationSeconds ?: 43200.0) % 3600.0) / 60.0).roundToInt()
                            WeatherGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color(0xFF0A162B).copy(alpha = 0.6f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    WeatherCardHeader(icon = Icons.Rounded.WbTwilight, title = "Solar Almanac")
                                    PollutantRow("Today Sunrise", today?.sunriseFormatted ?: "--")
                                    PollutantRow("Today Sunset", today?.sunsetFormatted ?: "--")
                                    PollutantRow("Total Daylight", "${hrs}h ${mins}m")
                                    PollutantRow("Tomorrow Sunrise", tomorrow?.sunriseFormatted ?: "--")
                                    PollutantRow("Tomorrow Sunset", tomorrow?.sunsetFormatted ?: "--")
                                }
                            }
                        }

                        WeatherMetricType.MOON_PHASE -> {
                            WeatherGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color(0xFF0A162B).copy(alpha = 0.6f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    MoonDiscCanvas(
                                        moon = bundle.moonPhase,
                                        modifier = Modifier.size(110.dp),
                                    )
                                    Text(
                                        text = bundle.moonPhase.phaseName,
                                        style = MaterialTheme.typography.headlineLarge.copy(color = OnSkyPrimary),
                                    )
                                    PollutantRow("Illumination", "${(bundle.moonPhase.illuminationFraction * 100).roundToInt()}%")
                                    PollutantRow("Next Full Moon", "In ${bundle.moonPhase.daysToFullMoon} days")
                                    PollutantRow("Next New Moon", "In ${bundle.moonPhase.daysToNewMoon} days")
                                }
                            }
                        }

                        else -> {
                            val chartMetric = when (metricType) {
                                WeatherMetricType.UV_INDEX -> DayChartMetric.UV
                                WeatherMetricType.WIND -> DayChartMetric.WIND
                                WeatherMetricType.PRECIPITATION -> DayChartMetric.PRECIPITATION
                                WeatherMetricType.FEELS_LIKE -> DayChartMetric.TEMPERATURE
                                WeatherMetricType.HUMIDITY, WeatherMetricType.VISIBILITY -> DayChartMetric.HUMIDITY
                                WeatherMetricType.PRESSURE -> DayChartMetric.PRESSURE
                                else -> DayChartMetric.TEMPERATURE
                            }

                            val (headline, explanation) = when (metricType) {
                                WeatherMetricType.UV_INDEX -> {
                                    val uv = bundle.currentUvIndex.roundToInt()
                                    "Current UV: $uv" to "UV radiation peaks around solar noon. Wear broad-spectrum SPF 30+ sunscreen and sunglasses when UV reaches 3 or higher."
                                }
                                WeatherMetricType.WIND -> {
                                    "${formatSpeed(bundle.windKmh, speedUnit)} ${windCompassLabel(bundle.windDirectionDeg)}" to
                                        "Sustained wind speed with gusts up to ${formatSpeed(bundle.windGustKmh, speedUnit)}. Below shows the next 24-hour wind trend."
                                }
                                WeatherMetricType.PRECIPITATION -> {
                                    val todayTotal = bundle.dailyTenDays.firstOrNull()?.precipSumMm ?: bundle.currentPrecipMm
                                    "Today Total: ${formatPrecip(todayTotal, speedUnit)}" to
                                        "Hourly precipitation likelihood across the next 24 hours. Drag across the bars to inspect exact rainfall amounts."
                                }
                                WeatherMetricType.FEELS_LIKE -> {
                                    "Feels Like ${formatTemp(bundle.feelsLikeC, tempUnit)}°" to
                                        "Apparent temperature combines actual air temperature (${formatTemp(bundle.currentTempC, tempUnit)}°), wind speed, and relative humidity (${bundle.humidityPercent}%)."
                                }
                                WeatherMetricType.HUMIDITY -> {
                                    "Humidity ${bundle.humidityPercent}%" to
                                        "Dew point is currently ${formatTemp(bundle.dewPointC, tempUnit)}°. Higher dew points make the air feel muggier and increase morning fog risk."
                                }
                                WeatherMetricType.VISIBILITY -> {
                                    "Visibility ${formatVisibility(bundle.visibilityMeters, speedUnit)}" to
                                        "Atmospheric sight distance depends on humidity, cloud base, fog, and active precipitation."
                                }
                                WeatherMetricType.PRESSURE -> {
                                    "${formatPressure(bundle.pressureHpa, speedUnit)} · ${bundle.pressureTrend}" to
                                        "Rising barometric pressure generally brings clearer, calmer weather; falling pressure often signals approaching clouds or rain."
                                }
                                else -> "" to ""
                            }

                            WeatherGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                containerColor = Color(0xFF0A162B).copy(alpha = 0.6f),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    val headerIcon = when (metricType) {
                                        WeatherMetricType.UV_INDEX -> Icons.Rounded.WbSunny
                                        WeatherMetricType.WIND -> Icons.Rounded.Air
                                        WeatherMetricType.PRECIPITATION -> Icons.Rounded.WaterDrop
                                        WeatherMetricType.FEELS_LIKE -> Icons.Rounded.DeviceThermostat
                                        WeatherMetricType.HUMIDITY -> Icons.Rounded.WaterDrop
                                        WeatherMetricType.VISIBILITY -> Icons.Rounded.RemoveRedEye
                                        WeatherMetricType.PRESSURE -> Icons.Rounded.Compress
                                        else -> Icons.Rounded.NightsStay
                                    }
                                    WeatherCardHeader(icon = headerIcon, title = metricType.title)
                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.headlineLarge.copy(color = OnSkyPrimary),
                                    )
                                    Text(
                                        text = explanation,
                                        style = MaterialTheme.typography.bodyLarge.copy(color = OnSkySecondary),
                                    )
                                }
                            }

                            if (hours.isNotEmpty()) {
                                val pt = hours[inspectedHour.coerceIn(0, hours.lastIndex)]
                                val activeValue = when (metricType) {
                                    WeatherMetricType.UV_INDEX -> "${pt.hourLabel}: UV ${pt.uvIndex.roundToInt()}"
                                    WeatherMetricType.WIND -> "${pt.hourLabel}: ${formatSpeed(pt.windKmh, speedUnit)} ${windCompassLabel(pt.windDirectionDeg)}"
                                    WeatherMetricType.PRECIPITATION -> "${pt.hourLabel}: ${pt.precipProbability}% (${formatPrecip(pt.precipMm, speedUnit)})"
                                    WeatherMetricType.FEELS_LIKE -> "${pt.hourLabel}: Feels ${formatTemp(pt.feelsLikeC, tempUnit)}°"
                                    WeatherMetricType.HUMIDITY -> "${pt.hourLabel}: ${pt.humidityPercent}% (Dew ${formatTemp(pt.dewPointC, tempUnit)}°)"
                                    WeatherMetricType.VISIBILITY -> "${pt.hourLabel}: ${formatVisibility(pt.visibilityMeters, speedUnit)}"
                                    WeatherMetricType.PRESSURE -> "${pt.hourLabel}: ${formatPressure(pt.pressureHpa, speedUnit)}"
                                    else -> pt.hourLabel
                                }
                                WeatherGlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = Color(0xFF0A162B).copy(alpha = 0.6f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = activeValue,
                                                style = MaterialTheme.typography.titleMedium.copy(color = RainBlue),
                                            )
                                            Text(
                                                text = "24-Hour Trend · Drag",
                                                style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                                            )
                                        }
                                        InteractiveHourlyMetricChart(
                                            hours = hours,
                                            metric = chartMetric,
                                            inspectedIndex = inspectedHour.coerceIn(0, hours.lastIndex),
                                            tempUnit = tempUnit,
                                            speedUnit = speedUnit,
                                            onInspectIndex = { inspectedHour = it },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(170.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun PollutantRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(color = OnSkySecondary),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = OnSkyPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
        )
    }
}
