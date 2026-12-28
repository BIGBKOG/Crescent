package com.example.model

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt

enum class TempUnit(val symbol: String) {
    FAHRENHEIT("°F"),
    CELSIUS("°C"),
}

enum class SpeedUnit(val label: String) {
    MPH("mph"),
    KMH("km/h"),
}

enum class SkyMood {
    CLEAR_DAY,
    CLEAR_NIGHT,
    PARTLY_CLOUDY_DAY,
    PARTLY_CLOUDY_NIGHT,
    OVERCAST,
    FOG,
    RAIN,
    THUNDERSTORM,
    SNOW,
}

enum class WeatherMetricType(val title: String) {
    AIR_QUALITY("Air Quality"),
    UV_INDEX("UV Index"),
    SUNRISE_SUNSET("Sunrise & Sunset"),
    WIND("Wind"),
    PRECIPITATION("Precipitation"),
    FEELS_LIKE("Feels Like"),
    HUMIDITY("Humidity"),
    VISIBILITY("Visibility"),
    PRESSURE("Pressure"),
    MOON_PHASE("Moon Phase"),
}

enum class DayChartMetric(val label: String) {
    TEMPERATURE("Temperature"),
    PRECIPITATION("Precipitation"),
    UV("UV Index"),
    WIND("Wind"),
    HUMIDITY("Humidity"),
    PRESSURE("Pressure"),
}

enum class SevereAlertCategory(val label: String) {
    STORMS("Storms"),
    HEAVY_PRECIP("Heavy Rain / Snow"),
    HIGH_WIND("High Wind"),
    EXTREME_TEMP("Extreme Temp"),
    AIR_QUALITY("Air Quality"),
    HIGH_UV("High UV"),
}

enum class SevereAlertSeverity(val rank: Int, val label: String) {
    ADVISORY(1, "Advisory"),
    WARNING(2, "Warning"),
    EXTREME(3, "Extreme"),
}

@Immutable
data class SevereWeatherAlert(
    val cityId: String,
    val cityName: String,
    val category: SevereAlertCategory,
    val severity: SevereAlertSeverity,
    val title: String,
    val message: String,
    val signature: String,
    val detectedAtMillis: Long,
)

@Immutable
data class WeatherAlertSettings(
    val enabled: Boolean = true,
    val mutedCityIds: Set<String> = emptySet(),
    val enabledCategories: Set<SevereAlertCategory> = SevereAlertCategory.entries.toSet(),
    val lastCheckedMillis: Long = 0L,
    val lastAlertCount: Int = 0,
)

@Immutable
data class SavedCity(
    val id: String,
    val name: String,
    val adminRegion: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val isCurrentLocation: Boolean = false,
) {
    val subtitle: String
        get() = listOf(adminRegion, country).filter { it.isNotBlank() }.joinToString(", ")
}

@Immutable
data class HourlyForecastPoint(
    val isoTime: String,
    val dateKey: String,
    val hour24: Int,
    val hourLabel: String,
    val tempC: Double,
    val feelsLikeC: Double,
    val precipProbability: Int,
    val precipMm: Double,
    val weatherCode: Int,
    val isDay: Boolean,
    val humidityPercent: Int,
    val dewPointC: Double,
    val windKmh: Double,
    val windGustKmh: Double,
    val windDirectionDeg: Int,
    val uvIndex: Double,
    val pressureHpa: Double,
    val visibilityMeters: Double,
    val cloudCoverPercent: Int,
    val usAqi: Int? = null,
)

@Immutable
data class DailyForecast(
    val dayIndex: Int,
    val dateKey: String,
    val dayLabel: String,
    val fullDateLabel: String,
    val weatherCode: Int,
    val conditionLabel: String,
    val summaryText: String,
    val tempMinC: Double,
    val tempMaxC: Double,
    val feelsMinC: Double,
    val feelsMaxC: Double,
    val precipProbabilityMax: Int,
    val precipSumMm: Double,
    val windMaxKmh: Double,
    val windGustMaxKmh: Double,
    val windDirectionDeg: Int,
    val uvIndexMax: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val sunriseFormatted: String,
    val sunsetFormatted: String,
    val daylightDurationSeconds: Double,
    val avgHumidityPercent: Int,
    val avgDewPointC: Double,
    val avgCloudCoverPercent: Int,
    val pressureMinHpa: Double,
    val pressureMaxHpa: Double,
    val hourlyBreakdown: List<HourlyForecastPoint>,
)

@Immutable
data class AirQualitySnapshot(
    val usAqi: Int,
    val category: String,
    val advice: String,
    val pm25: Double,
    val pm10: Double,
    val ozone: Double,
    val no2: Double,
    val so2: Double,
    val co: Double,
)

@Immutable
data class MoonPhaseInfo(
    val phaseName: String,
    val illuminationFraction: Float, // 0f..1f
    val phaseFraction: Float,        // 0f..1f (0=New, 0.5=Full)
    val daysToFullMoon: Int,
    val daysToNewMoon: Int,
)

@Immutable
data class CityWeatherBundle(
    val city: SavedCity,
    val timezone: String,
    val localTimeFormatted: String,
    val currentTempC: Double,
    val feelsLikeC: Double,
    val isDay: Boolean,
    val weatherCode: Int,
    val conditionLabel: String,
    val skyMood: SkyMood,
    val humidityPercent: Int,
    val dewPointC: Double,
    val windKmh: Double,
    val windGustKmh: Double,
    val windDirectionDeg: Int,
    val pressureHpa: Double,
    val pressureTrend: String,
    val visibilityMeters: Double,
    val cloudCoverPercent: Int,
    val currentPrecipMm: Double,
    val currentUvIndex: Double,
    val weekMinTempC: Double,
    val weekMaxTempC: Double,
    val hourlyNext24: List<HourlyForecastPoint>,
    val dailyTenDays: List<DailyForecast>,
    val airQuality: AirQualitySnapshot?,
    val moonPhase: MoonPhaseInfo,
    val fetchedAtMillis: Long,
)

@Immutable
data class WeatherUiState(
    val savedCities: List<SavedCity> = emptyList(),
    val cityWeatherMap: Map<String, CityWeatherBundle> = emptyMap(),
    val activeCityIndex: Int = 0,
    val tempUnit: TempUnit = TempUnit.FAHRENHEIT,
    val speedUnit: SpeedUnit = SpeedUnit.MPH,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val hasLocationPermission: Boolean = false,
    val isCityListOpen: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<SavedCity> = emptyList(),
    val isSearching: Boolean = false,
    val selectedDayIndex: Int? = null,
    val selectedDayMetric: DayChartMetric = DayChartMetric.TEMPERATURE,
    val selectedMetricDetail: WeatherMetricType? = null,
    val alertSettings: WeatherAlertSettings = WeatherAlertSettings(),
    val isAlertsSheetOpen: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val activeCityAlerts: Map<String, List<SevereWeatherAlert>> = emptyMap(),
    val toastMessage: String? = null,
) {
    val activeCity: SavedCity?
        get() = savedCities.getOrNull(activeCityIndex.coerceIn(0, (savedCities.size - 1).coerceAtLeast(0)))

    val activeBundle: CityWeatherBundle?
        get() = activeCity?.let { cityWeatherMap[it.id] }
}

fun formatTemp(tempC: Double, unit: TempUnit): Int = when (unit) {
    TempUnit.CELSIUS -> tempC.roundToInt()
    TempUnit.FAHRENHEIT -> ((tempC * 9.0 / 5.0) + 32.0).roundToInt()
}

fun formatTempWithUnit(tempC: Double, unit: TempUnit): String = "${formatTemp(tempC, unit)}°"

fun formatSpeed(kmh: Double, unit: SpeedUnit): String = when (unit) {
    SpeedUnit.MPH -> "${(kmh * 0.621371).roundToInt()} mph"
    SpeedUnit.KMH -> "${kmh.roundToInt()} km/h"
}

fun formatVisibility(meters: Double, speedUnit: SpeedUnit): String = if (speedUnit == SpeedUnit.MPH) {
    val miles = meters / 1609.34
    if (miles >= 10.0) "${miles.roundToInt()} mi" else "${"%.1f".format(miles)} mi"
} else {
    val km = meters / 1000.0
    if (km >= 10.0) "${km.roundToInt()} km" else "${"%.1f".format(km)} km"
}

fun formatPrecip(mm: Double, speedUnit: SpeedUnit): String = if (speedUnit == SpeedUnit.MPH) {
    val inches = mm / 25.4
    "${"%.2f".format(inches)} in"
} else {
    "${"%.1f".format(mm)} mm"
}

fun formatPressure(hpa: Double, speedUnit: SpeedUnit): String = if (speedUnit == SpeedUnit.MPH) {
    val inHg = hpa * 0.02953
    "${"%.2f".format(inHg)} inHg"
} else {
    "${hpa.roundToInt()} hPa"
}

fun windCompassLabel(degrees: Int): String {
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val idx = (((degrees % 360) + 360) % 360 / 45.0).roundToInt() % 8
    return dirs[idx]
}
