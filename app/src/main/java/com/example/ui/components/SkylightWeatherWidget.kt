package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WeatherPreferencesRepository
import com.example.data.WeatherRepository
import com.example.model.CityWeatherBundle
import com.example.model.HourlyForecastPoint
import com.example.model.SkyMood
import com.example.model.TempUnit
import com.example.model.formatTemp
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import kotlinx.coroutines.delay

/**
 * Lightweight in-process cache so swiping home pages or reopening widgets
 * shows the last live Skylight reading immediately while refreshing.
 */
private object SkylightWidgetCache {
    private val map = HashMap<String, CityWeatherBundle>()

    fun get(cityId: String): CityWeatherBundle? = synchronized(map) { map[cityId] }

    fun put(bundle: CityWeatherBundle) {
        synchronized(map) {
            map[bundle.city.id] = bundle
        }
    }
}

private const val AUTO_REFRESH_INTERVAL_MS = 15L * 60L * 1000L
private const val RESUME_STALE_THRESHOLD_MS = 5L * 60L * 1000L

@Composable
fun SkylightWeatherWidgetCard(
    isEditMode: Boolean,
    onOpenSkylight: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefsRepo = remember(context) { WeatherPreferencesRepository(context.applicationContext) }
    val weatherRepo = remember { WeatherRepository() }

    val prefs by prefsRepo.prefsFlow.collectAsStateWithLifecycle(initialValue = null)
    val tempUnit = prefs?.tempUnit ?: TempUnit.FAHRENHEIT
    val activeCity = remember(prefs) {
        val snapshot = prefs ?: return@remember null
        snapshot.savedCities.getOrNull(
            snapshot.activeCityIndex.coerceIn(0, (snapshot.savedCities.size - 1).coerceAtLeast(0)),
        )
    }

    var bundle by remember(activeCity?.id) {
        mutableStateOf(activeCity?.let { SkylightWidgetCache.get(it.id) })
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var hasError by remember { mutableStateOf(false) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    // Silently refresh when returning to the home screen if cached weather is stale.
    DisposableEffect(lifecycleOwner, activeCity?.id) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val lastFetched = bundle?.fetchedAtMillis ?: 0L
                if (activeCity != null && System.currentTimeMillis() - lastFetched > RESUME_STALE_THRESHOLD_MS) {
                    refreshTrigger++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(activeCity?.id, refreshTrigger) {
        val city = activeCity ?: return@LaunchedEffect
        while (true) {
            isRefreshing = true
            hasError = false
            val fetched = runCatching { weatherRepo.fetchCityWeather(city) }.getOrNull()
            if (fetched != null) {
                SkylightWidgetCache.put(fetched)
                bundle = fetched
                hasError = false
            } else {
                hasError = bundle == null
            }
            isRefreshing = false
            delay(AUTO_REFRESH_INTERVAL_MS)
        }
    }

    val currentBundle = bundle
    val (targetTop, targetMid, targetBottom) = remember(currentBundle?.skyMood, currentBundle?.currentPrecipMm) {
        skyGradientColors(
            skyMood = currentBundle?.skyMood ?: SkyMood.PARTLY_CLOUDY_DAY,
            precipMm = currentBundle?.currentPrecipMm ?: 0.0,
        )
    }
    val topColor by animateColorAsState(targetTop, animationSpec = tween(550), label = "wx_top")
    val midColor by animateColorAsState(targetMid, animationSpec = tween(550), label = "wx_mid")
    val bottomColor by animateColorAsState(targetBottom, animationSpec = tween(550), label = "wx_bot")

    val shape = RoundedCornerShape(20.dp)
    val glowColor = when (currentBundle?.skyMood) {
        SkyMood.CLEAR_DAY -> Color(0xFFFFE59E).copy(alpha = 0.24f)
        SkyMood.PARTLY_CLOUDY_DAY -> Color.White.copy(alpha = 0.16f)
        SkyMood.CLEAR_NIGHT, SkyMood.PARTLY_CLOUDY_NIGHT -> Color(0xFFBBD4FF).copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.10f)
    }

    val cardModifier = modifier
        .fillMaxSize()
        .clip(shape)
        .background(
            Brush.verticalGradient(
                colors = listOf(
                    topColor.copy(alpha = 0.90f),
                    midColor.copy(alpha = 0.88f),
                    bottomColor.copy(alpha = 0.86f),
                ),
            ),
        )
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.36f),
                    Color.White.copy(alpha = 0.12f),
                ),
            ),
            shape = shape,
        )
        .then(
            if (!isEditMode) {
                Modifier.clickable(onClick = onOpenSkylight)
            } else {
                Modifier
            },
        )
        .testTag("skylight_weather_widget")

    Box(modifier = cardModifier) {
        // Subtle atmospheric corner glow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glowColor, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.14f),
                    radius = size.maxDimension * 0.58f,
                ),
                center = Offset(size.width * 0.85f, size.height * 0.14f),
                radius = size.maxDimension * 0.58f,
            )
        }

        val cityName = currentBundle?.city?.name ?: activeCity?.name ?: "Skylight"
        val isCurrentLocation = currentBundle?.city?.isCurrentLocation ?: activeCity?.isCurrentLocation ?: false

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            val isSingleRow = maxHeight < 108.dp
            val isNarrow = maxWidth < 180.dp
            val showMetricsFooter = !isSingleRow && !isNarrow && maxHeight >= 136.dp && currentBundle != null
            val showHourlyStrip = !isSingleRow && maxWidth >= 230.dp && maxHeight >= 198.dp &&
                (currentBundle?.hourlyNext24?.isNotEmpty() == true)

            if (isSingleRow) {
                CompactWeatherRow(
                    cityName = cityName,
                    isCurrentLocation = isCurrentLocation,
                    bundle = currentBundle,
                    tempUnit = tempUnit,
                    isRefreshing = isRefreshing,
                    hasError = hasError,
                    showRefresh = !isEditMode && maxWidth >= 220.dp,
                    onRefresh = { refreshTrigger++ },
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Header: City name + condition icon / refresh button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = cityName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = OnSkyPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (isNarrow) 13.sp else 15.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isCurrentLocation) {
                                    Icon(
                                        imageVector = Icons.Rounded.NearMe,
                                        contentDescription = "Current location",
                                        tint = OnSkySecondary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                }
                            }
                            if (currentBundle != null) {
                                Text(
                                    text = currentBundle.conditionLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = OnSkySecondary,
                                        fontSize = if (isNarrow) 10.sp else 11.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else if (hasError) {
                                Text(
                                    text = "Offline · Tap refresh",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = OnSkySecondary,
                                        fontSize = 11.sp,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = "Updating…",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = OnSkyMuted,
                                        fontSize = 11.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                        }

                        if (currentBundle != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                WeatherConditionIcon(
                                    weatherCode = currentBundle.weatherCode,
                                    isDay = currentBundle.isDay,
                                    size = if (isNarrow) 24.dp else 28.dp,
                                )
                                if (!isEditMode && !isNarrow) {
                                    WidgetRefreshButton(
                                        isRefreshing = isRefreshing,
                                        onClick = { refreshTrigger++ },
                                    )
                                }
                            }
                        } else if (!isEditMode) {
                            WidgetRefreshButton(
                                isRefreshing = isRefreshing,
                                onClick = { refreshTrigger++ },
                            )
                        }
                    }

                    // Primary temperature + High/Low
                    if (currentBundle != null) {
                        val today = currentBundle.dailyTenDays.firstOrNull()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${formatTemp(currentBundle.currentTempC, tempUnit)}°",
                                style = MaterialTheme.typography.displaySmall.copy(
                                    color = OnSkyPrimary,
                                    fontWeight = FontWeight.Light,
                                    fontSize = if (isNarrow) 34.sp else 42.sp,
                                    lineHeight = if (isNarrow) 36.sp else 44.sp,
                                ),
                                maxLines = 1,
                            )

                            if (today != null) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = if (isNarrow) {
                                            "H:${formatTemp(today.tempMaxC, tempUnit)}°"
                                        } else {
                                            "H:${formatTemp(today.tempMaxC, tempUnit)}°  L:${formatTemp(today.tempMinC, tempUnit)}°"
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = OnSkyPrimary.copy(alpha = 0.92f),
                                            fontWeight = FontWeight.Medium,
                                            fontSize = if (isNarrow) 11.sp else 12.sp,
                                        ),
                                        maxLines = 1,
                                    )
                                    if (isNarrow) {
                                        Text(
                                            text = "L:${formatTemp(today.tempMinC, tempUnit)}°",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = OnSkySecondary,
                                                fontSize = 11.sp,
                                            ),
                                            maxLines = 1,
                                        )
                                    } else {
                                        Text(
                                            text = "Feels ${formatTemp(currentBundle.feelsLikeC, tempUnit)}°",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = OnSkySecondary,
                                                fontSize = 11.sp,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        if (showHourlyStrip) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.18f),
                                thickness = 0.75.dp,
                            )
                            MiniHourlyStrip(
                                points = currentBundle.hourlyNext24.take(4),
                                tempUnit = tempUnit,
                            )
                        } else if (showMetricsFooter) {
                            val rainChance = currentBundle.hourlyNext24.firstOrNull()?.precipProbability ?: 0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiniMetricChip(
                                    icon = Icons.Rounded.WaterDrop,
                                    text = "$rainChance% rain",
                                )
                                MiniMetricChip(
                                    icon = Icons.Rounded.Air,
                                    text = "${currentBundle.humidityPercent}% RH",
                                )
                            }
                        }
                    } else if (hasError) {
                        Text(
                            text = "Tap to open Skylight",
                            style = MaterialTheme.typography.bodySmall.copy(color = OnSkyPrimary),
                            maxLines = 1,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 4.dp),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            CircularProgressIndicator(
                                color = OnSkyPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactWeatherRow(
    cityName: String,
    isCurrentLocation: Boolean,
    bundle: CityWeatherBundle?,
    tempUnit: TempUnit,
    isRefreshing: Boolean,
    hasError: Boolean,
    showRefresh: Boolean,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            if (bundle != null) {
                WeatherConditionIcon(
                    weatherCode = bundle.weatherCode,
                    isDay = bundle.isDay,
                    size = 26.dp,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = cityName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isCurrentLocation) {
                        Icon(
                            imageVector = Icons.Rounded.NearMe,
                            contentDescription = "Current location",
                            tint = OnSkySecondary,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                }
                Text(
                    text = bundle?.conditionLabel ?: if (hasError) "Tap to retry" else "Updating…",
                    style = MaterialTheme.typography.labelSmall.copy(color = OnSkySecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (bundle != null) {
                val today = bundle.dailyTenDays.firstOrNull()
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatTemp(bundle.currentTempC, tempUnit)}°",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = OnSkyPrimary,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                    if (today != null) {
                        Text(
                            text = "H:${formatTemp(today.tempMaxC, tempUnit)}° L:${formatTemp(today.tempMinC, tempUnit)}°",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = OnSkySecondary,
                                fontSize = 10.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                }
            } else if (isRefreshing) {
                CircularProgressIndicator(
                    color = OnSkyPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
            if (showRefresh) {
                WidgetRefreshButton(isRefreshing = isRefreshing, onClick = onRefresh)
            }
        }
    }
}

@Composable
private fun MiniHourlyStrip(
    points: List<HourlyForecastPoint>,
    tempUnit: TempUnit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        points.forEach { point ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = point.hourLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = OnSkySecondary,
                        fontSize = 10.sp,
                    ),
                    maxLines = 1,
                )
                WeatherConditionIcon(
                    weatherCode = point.weatherCode,
                    isDay = point.isDay,
                    size = 18.dp,
                )
                Text(
                    text = "${formatTemp(point.tempC, tempUnit)}°",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = OnSkyPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun MiniMetricChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = OnSkySecondary,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = OnSkyPrimary.copy(alpha = 0.88f),
                fontSize = 11.sp,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun WidgetRefreshButton(
    isRefreshing: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(enabled = !isRefreshing, onClick = onClick)
            .testTag("skylight_widget_refresh_button"),
        contentAlignment = Alignment.Center,
    ) {
        if (isRefreshing) {
            CircularProgressIndicator(
                color = OnSkyPrimary,
                strokeWidth = 1.6.dp,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = "Refresh weather",
                tint = OnSkyPrimary,
                modifier = Modifier.size(15.dp),
            )
        }
    }
}
