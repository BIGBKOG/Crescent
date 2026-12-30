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
    FORECAST_OUTLOOK("Forecast Certainty"),
}

enum class ForecastCertaintyLevel(val label: String, val shortLabel: String) {
    HIGH("High Certainty", "Certain"),
    MODERATE("Moderate Confidence", "Moderate"),
    LOW("Uncertain", "Uncertain"),
    UNPREDICTABLE("Unpredictable", "Unpredictable"),
}

enum class EnsembleModelSource(
    val apiModelId: String,
    val shortLabel: String,
    val fullName: String,
) {
    GFS("gfs_seamless", "GFS", "NOAA GFS"),
    ECMWF("ecmwf_ifs025", "ECMWF", "European ECMWF"),
    ICON("icon_seamless", "ICON", "DWD ICON"),
}

enum class CertaintyFilter(val label: String) {
    ALL("All"),
    HIGH_CERTAINTY("Certain"),
    UNCERTAIN("Uncertain"),
}

enum class PrecipitationHazard(val label: String) {
    NONE("Dry"),
    RAIN("Rain"),
    HEAVY_RAIN("Heavy Rain"),
    SNOW("Snow"),
    HEAVY_SNOW("Heavy Snow"),
    MIX("Rain & Snow Mix"),
    THUNDERSTORM("Thunderstorm"),
    SEVERE_STORM("Severe Storm"),
}

@Immutable
data class DailyCertaintyOutlook(
    val level: ForecastCertaintyLevel,
    val score: Int,                  // 0..100
    val isEnsembleBacked: Boolean,
    val modelCount: Int,             // 0 when derived from forecast signals
    val tempMaxLowC: Double,
    val tempMaxHighC: Double,
    val tempSpreadC: Double,         // 10th-90th percentile spread (or estimated +/-)
    val precipLowMm: Double,
    val precipHighMm: Double,
    val precipModelAgreePct: Int,    // % of members predicting measurable precip (>=0.5mm)
    val snowLowCm: Double,
    val snowHighCm: Double,
    val snowModelAgreePct: Int,      // % of members predicting measurable snow (>=0.2cm)
    val gustHighKmh: Double,
    val hazard: PrecipitationHazard,
    val timingWindow: String? = null,
    val headline: String,
    val reason: String,
)

@Immutable
data class HazardEventOutlook(
    val dayIndex: Int,
    val dayLabel: String,
    val hazard: PrecipitationHazard,
    val title: String,
    val timingWindow: String?,
    val probabilityPct: Int,
    val amountLabel: String,
    val rangeLabel: String?,
    val gustLabel: String?,
    val certainty: ForecastCertaintyLevel,
    val modelAgreeNote: String?,
)

@Immutable
data class CityForecastOutlook(
    val nearTermLevel: ForecastCertaintyLevel,
    val nearTermScore: Int,
    val modelSourceLabel: String,
    val isEnsembleBacked: Boolean,
    val modelCount: Int,
    val summaryHeadline: String,
    val summaryReason: String,
    val stormSummary: HazardEventOutlook?,
    val snowSummary: HazardEventOutlook?,
    val rainSummary: HazardEventOutlook?,
    val notableEvents: List<HazardEventOutlook>,
    val modelSource: EnsembleModelSource = EnsembleModelSource.GFS,
)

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
    val rainMm: Double = 0.0,
    val showersMm: Double = 0.0,
    val snowfallCm: Double = 0.0,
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
    val rainSumMm: Double = 0.0,
    val showersSumMm: Double = 0.0,
    val snowfallSumCm: Double = 0.0,
    val precipHours: Double = 0.0,
    val certainty: DailyCertaintyOutlook? = null,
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
    val outlook: CityForecastOutlook? = null,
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
    val selectedEnsembleModel: EnsembleModelSource = EnsembleModelSource.GFS,
    val isLoadingEnsembleModel: Boolean = false,
    val selectedCertaintyFilter: CertaintyFilter = CertaintyFilter.ALL,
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

fun formatSnow(cm: Double, speedUnit: SpeedUnit): String = if (speedUnit == SpeedUnit.MPH) {
    val inches = cm / 2.54
    if (inches >= 10.0) "${"%.0f".format(inches)} in" else "${"%.1f".format(inches)} in"
} else {
    if (cm >= 10.0) "${"%.0f".format(cm)} cm" else "${"%.1f".format(cm)} cm"
}

fun formatTempSpread(spreadC: Double, unit: TempUnit): Int = when (unit) {
    TempUnit.CELSIUS -> spreadC.roundToInt()
    TempUnit.FAHRENHEIT -> (spreadC * 9.0 / 5.0).roundToInt()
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
