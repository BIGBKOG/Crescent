package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecast
import com.example.model.DayChartMetric
import com.example.model.SkyMood
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.WeatherMetricType
import com.example.model.WeatherUiState
import com.example.model.formatTemp
import com.example.ui.components.AnimatedSkyBackdrop
import com.example.ui.components.BentoConditionSection
import com.example.ui.components.TemperatureRangeBar
import com.example.ui.components.WeatherCardHeader
import com.example.ui.components.WeatherConditionIcon
import com.example.ui.components.WeatherGlassCard
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.ThermalCyan

@Composable
fun WeatherHomeScreen(
    state: WeatherUiState,
    onSelectCityIndex: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenCities: () -> Unit,
    onToggleUnit: () -> Unit,
    onDayClick: (Int, DayChartMetric) -> Unit,
    onMetricClick: (WeatherMetricType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeMood = state.activeBundle?.skyMood ?: SkyMood.CLEAR_DAY
    val pageCount = state.savedCities.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(
        initialPage = state.activeCityIndex.coerceIn(0, pageCount - 1),
        pageCount = { pageCount },
    )

    LaunchedEffect(state.activeCityIndex, pageCount) {
        val target = state.activeCityIndex.coerceIn(0, pageCount - 1)
        if (pagerState.currentPage != target) {
            pagerState.animateScrollToPage(target)
        }
    }

    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != state.activeCityIndex) {
            onSelectCityIndex(pagerState.currentPage)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Dynamic animated sky background driven by active city's real conditions
        AnimatedSkyBackdrop(skyMood = activeMood)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                val city = state.savedCities.getOrNull(page)
                val bundle = city?.let { state.cityWeatherMap[it.id] }
                CityWeatherPage(
                    cityName = city?.name ?: "Weather",
                    isCurrentLocation = city?.isCurrentLocation == true,
                    bundle = bundle,
                    isLoading = state.isLoading || (bundle == null && state.isRefreshing),
                    errorMessage = state.errorMessage,
                    tempUnit = state.tempUnit,
                    speedUnit = state.speedUnit,
                    onRetry = onRefresh,
                    onDayClick = onDayClick,
                    onMetricClick = onMetricClick,
                )
            }

            // Apple-Weather-style frosted bottom navigation dock
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF071124).copy(alpha = 0.42f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleUnit,
                        modifier = Modifier.testTag("home_unit_toggle_button"),
                    ) {
                        Text(
                            text = state.tempUnit.symbol,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("home_refresh_button"),
                    ) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = OnSkyPrimary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh weather",
                                tint = OnSkyPrimary,
                            )
                        }
                    }
                }

                // Page Indicator Dots (GPS pin for current location)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.savedCities.forEachIndexed { idx, city ->
                        val active = idx == pagerState.currentPage
                        if (city.isCurrentLocation) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "Current location page",
                                tint = if (active) OnSkyPrimary else OnSkyMuted,
                                modifier = Modifier.size(12.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(if (active) 7.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (active) OnSkyPrimary else OnSkyMuted.copy(alpha = 0.55f))
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenCities,
                    modifier = Modifier.testTag("open_cities_list_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                        contentDescription = "Manage cities",
                        tint = OnSkyPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun CityWeatherPage(
    cityName: String,
    isCurrentLocation: Boolean,
    bundle: CityWeatherBundle?,
    isLoading: Boolean,
    errorMessage: String?,
    tempUnit: TempUnit,
    speedUnit: SpeedUnit,
    onRetry: () -> Unit,
    onDayClick: (Int, DayChartMetric) -> Unit,
    onMetricClick: (WeatherMetricType) -> Unit,
) {
    if (bundle == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(color = OnSkyPrimary)
                    Text(
                        text = "Loading forecast for $cityName…",
                        style = MaterialTheme.typography.titleMedium.copy(color = OnSkySecondary),
                    )
                } else {
                    Text(
                        text = errorMessage ?: "Unable to load weather for $cityName",
                        style = MaterialTheme.typography.bodyLarge.copy(color = OnSkyPrimary),
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RainBlue),
                    ) {
                        Text("Retry")
                    }
                }
            }
        }
        return
    }

    val today = bundle.dailyTenDays.firstOrNull()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(22.dp))

            // Hero City & Current Temperature (Apple Weather proportions)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (isCurrentLocation) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = OnSkyPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = bundle.city.name,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = "${formatTemp(bundle.currentTempC, tempUnit)}°",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 88.sp,
                    lineHeight = 92.sp,
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.Thin,
                ),
                modifier = Modifier.testTag("hero_current_temp"),
            )

            Text(
                text = bundle.conditionLabel,
                style = MaterialTheme.typography.titleLarge.copy(
                    color = OnSkySecondary,
                    fontWeight = FontWeight.Medium,
                ),
            )

            if (today != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "H:${formatTemp(today.tempMaxC, tempUnit)}°   L:${formatTemp(today.tempMinC, tempUnit)}°",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.Medium,
                    ),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 1. Hourly Forecast Card (tapping opens Today's interactive hourly graph)
            WeatherGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hourly_forecast_card"),
                onClick = { onDayClick(0, DayChartMetric.TEMPERATURE) },
            ) {
                Column(modifier = Modifier.padding(vertical = 14.dp)) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        WeatherCardHeader(
                            icon = Icons.Rounded.Schedule,
                            title = "Hourly Forecast",
                            trailing = "Details >",
                        )
                        if (today != null) {
                            Text(
                                text = today.summaryText,
                                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyPrimary),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(
                        color = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        bundle.hourlyNext24.forEach { pt ->
                            Column(
                                modifier = Modifier
                                    .width(56.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onDayClick(0, DayChartMetric.TEMPERATURE) }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = pt.hourLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary),
                                )
                                WeatherConditionIcon(
                                    weatherCode = pt.weatherCode,
                                    isDay = pt.isDay,
                                    size = 24.dp,
                                )
                                Text(
                                    text = if (pt.precipProbability >= 15) "${pt.precipProbability}%" else "",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = ThermalCyan,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Text(
                                    text = "${formatTemp(pt.tempC, tempUnit)}°",
                                    style = MaterialTheme.typography.titleMedium.copy(color = OnSkyPrimary),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. 10-Day Forecast Card — tap ANY day (like "Tomorrow") to see full details INSIDE the app!
            WeatherGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ten_day_forecast_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    WeatherCardHeader(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "10-Day Forecast",
                        trailing = "Tap day",
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    bundle.dailyTenDays.forEachIndexed { idx, day ->
                        HorizontalDivider(color = Color.White.copy(alpha = 0.14f))
                        DailyForecastRow(
                            day = day,
                            weekMinC = bundle.weekMinTempC,
                            weekMaxC = bundle.weekMaxTempC,
                            currentTempC = if (idx == 0) bundle.currentTempC else null,
                            tempUnit = tempUnit,
                            onClick = { onDayClick(idx, DayChartMetric.TEMPERATURE) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3. Apple Weather 2-Column Bento Conditions Grid (all tap into pure in-app sheets)
            BentoConditionSection(
                bundle = bundle,
                tempUnit = tempUnit,
                speedUnit = speedUnit,
                onMetricClick = onMetricClick,
            )

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "Weather for ${bundle.city.name} · All details open inside Skylight",
                style = MaterialTheme.typography.labelMedium.copy(color = OnSkyMuted),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(22.dp))
        }
    }
}

@Composable
private fun DailyForecastRow(
    day: DailyForecast,
    weekMinC: Double,
    weekMaxC: Double,
    currentTempC: Double?,
    tempUnit: TempUnit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag("daily_row_${day.dayIndex}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = day.dayLabel,
            style = MaterialTheme.typography.titleMedium.copy(
                color = OnSkyPrimary,
                fontWeight = if (day.dayIndex <= 1) FontWeight.SemiBold else FontWeight.Medium,
            ),
            maxLines = 1,
            modifier = Modifier.width(84.dp),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(42.dp),
        ) {
            WeatherConditionIcon(
                weatherCode = day.weatherCode,
                isDay = true,
                size = 22.dp,
            )
            if (day.precipProbabilityMax >= 20) {
                Text(
                    text = "${day.precipProbabilityMax}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = ThermalCyan,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Text(
            text = "${formatTemp(day.tempMinC, tempUnit)}°",
            style = MaterialTheme.typography.titleMedium.copy(color = OnSkyMuted),
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )

        Spacer(modifier = Modifier.width(8.dp))

        TemperatureRangeBar(
            dayMinC = day.tempMinC,
            dayMaxC = day.tempMaxC,
            weekMinC = weekMinC,
            weekMaxC = weekMaxC,
            currentTempC = currentTempC,
            modifier = Modifier.weight(1f),
        )

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = "${formatTemp(day.tempMaxC, tempUnit)}°",
            style = MaterialTheme.typography.titleMedium.copy(
                color = OnSkyPrimary,
                fontWeight = FontWeight.SemiBold,
            ),
            textAlign = TextAlign.End,
            modifier = Modifier.width(36.dp),
        )

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "View ${day.dayLabel} details in app",
            tint = OnSkyMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
