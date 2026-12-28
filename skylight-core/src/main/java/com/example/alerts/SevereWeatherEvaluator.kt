package com.example.alerts

import com.example.model.CityWeatherBundle
import com.example.model.SevereAlertCategory
import com.example.model.SevereAlertSeverity
import com.example.model.SevereWeatherAlert
import com.example.model.SpeedUnit
import com.example.model.TempUnit
import com.example.model.formatPrecip
import com.example.model.formatSpeed
import com.example.model.formatTemp
import kotlin.math.roundToInt

/**
 * Evaluates live conditions and the next 12 hours of Open-Meteo forecast data
 * to generate actionable severe weather alerts for a saved location city.
 */
object SevereWeatherEvaluator {

    fun evaluate(
        bundle: CityWeatherBundle,
        enabledCategories: Set<SevereAlertCategory>,
        tempUnit: TempUnit,
        speedUnit: SpeedUnit,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<SevereWeatherAlert> {
        val alerts = mutableListOf<SevereWeatherAlert>()
        val city = bundle.city
        val upcoming = bundle.hourlyNext24.take(12)

        // 1. Thunderstorms / Hail
        if (SevereAlertCategory.STORMS in enabledCategories) {
            val currentCode = bundle.weatherCode
            val severeUpcoming = upcoming.firstOrNull { it.weatherCode in listOf(95, 96, 99) }
            val stormCode = when {
                currentCode in listOf(95, 96, 99) -> currentCode
                severeUpcoming != null -> severeUpcoming.weatherCode
                else -> null
            }
            if (stormCode != null) {
                val isHail = stormCode == 96 || stormCode == 99
                val isNow = currentCode in listOf(95, 96, 99)
                val timing = if (isNow) "active now" else "expected around ${severeUpcoming?.hourLabel ?: "soon"}"
                alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.STORMS,
                        severity = if (isHail) SevereAlertSeverity.EXTREME else SevereAlertSeverity.WARNING,
                        title = if (isHail) "Severe Thunderstorm & Hail — ${city.name}" else "Thunderstorm Warning — ${city.name}",
                        message = if (isHail) {
                            "Thunderstorm with hail is $timing. Stay indoors and away from windows."
                        } else {
                            "Thunderstorms are $timing with gusty winds possible. Plan travel carefully."
                        },
                        signature = "${city.id}:STORMS:${if (isHail) "HAIL" else "TS"}",
                        detectedAtMillis = nowMillis,
                    )
                )
            }
        }

        // 2. Heavy Rain / Freezing Rain / Heavy Snow
        if (SevereAlertCategory.HEAVY_PRECIP in enabledCategories) {
            val currentCode = bundle.weatherCode
            val maxHourPrecip = upcoming.maxOfOrNull { it.precipMm } ?: 0.0
            val peakPrecipHour = upcoming.maxByOrNull { it.precipMm }
            val freezingCode = listOf(currentCode).plus(upcoming.map { it.weatherCode }).firstOrNull { it == 66 || it == 67 }
            val heavySnowCode = listOf(currentCode).plus(upcoming.map { it.weatherCode }).firstOrNull { it == 75 || it == 86 }
            val heavyRainCode = listOf(currentCode).plus(upcoming.map { it.weatherCode }).firstOrNull { it == 65 || it == 82 }

            when {
                freezingCode != null -> {
                    alerts.add(
                        SevereWeatherAlert(
                            cityId = city.id,
                            cityName = city.name,
                            category = SevereAlertCategory.HEAVY_PRECIP,
                            severity = SevereAlertSeverity.WARNING,
                            title = "Freezing Rain Warning — ${city.name}",
                            message = "Ice accumulation risk from freezing rain. Roads and sidewalks may become slick.",
                            signature = "${city.id}:PRECIP:FREEZING",
                            detectedAtMillis = nowMillis,
                        )
                    )
                }
                heavySnowCode != null -> {
                    alerts.add(
                        SevereWeatherAlert(
                            cityId = city.id,
                            cityName = city.name,
                            category = SevereAlertCategory.HEAVY_PRECIP,
                            severity = SevereAlertSeverity.WARNING,
                            title = "Heavy Snow Warning — ${city.name}",
                            message = "Heavy snowfall expected within the next 12 hours. Visibility may drop sharply.",
                            signature = "${city.id}:PRECIP:HEAVY_SNOW",
                            detectedAtMillis = nowMillis,
                        )
                    )
                }
                heavyRainCode != null || bundle.currentPrecipMm >= 8.0 || maxHourPrecip >= 10.0 -> {
                    val amount = maxOf(bundle.currentPrecipMm, maxHourPrecip)
                    val whenLabel = if (bundle.currentPrecipMm >= 8.0) "now" else "near ${peakPrecipHour?.hourLabel ?: "soon"}"
                    alerts.add(
                        SevereWeatherAlert(
                            cityId = city.id,
                            cityName = city.name,
                            category = SevereAlertCategory.HEAVY_PRECIP,
                            severity = SevereAlertSeverity.WARNING,
                            title = "Heavy Rain Alert — ${city.name}",
                            message = "Intense rainfall (${formatPrecip(amount, speedUnit)}/hr) $whenLabel. Watch for localized flooding.",
                            signature = "${city.id}:PRECIP:HEAVY_RAIN",
                            detectedAtMillis = nowMillis,
                        )
                    )
                }
            }
        }

        // 3. High Wind / Damaging Gusts
        if (SevereAlertCategory.HIGH_WIND in enabledCategories) {
            val peakWind = maxOf(bundle.windKmh, upcoming.maxOfOrNull { it.windKmh } ?: 0.0)
            val peakGust = maxOf(bundle.windGustKmh, upcoming.maxOfOrNull { it.windGustKmh } ?: 0.0)
            when {
                peakGust >= 95.0 -> alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.HIGH_WIND,
                        severity = SevereAlertSeverity.EXTREME,
                        title = "Damaging Wind Warning — ${city.name}",
                        message = "Dangerous wind gusts up to ${formatSpeed(peakGust, speedUnit)} expected. Secure loose outdoor items.",
                        signature = "${city.id}:WIND:EXTREME",
                        detectedAtMillis = nowMillis,
                    )
                )
                peakGust >= 75.0 || peakWind >= 55.0 -> alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.HIGH_WIND,
                        severity = if (peakGust >= 75.0) SevereAlertSeverity.WARNING else SevereAlertSeverity.ADVISORY,
                        title = "High Wind Advisory — ${city.name}",
                        message = "Sustained winds ${formatSpeed(peakWind, speedUnit)} with gusts up to ${formatSpeed(peakGust, speedUnit)}.",
                        signature = "${city.id}:WIND:HIGH",
                        detectedAtMillis = nowMillis,
                    )
                )
            }
        }

        // 4. Extreme Heat / Cold
        if (SevereAlertCategory.EXTREME_TEMP in enabledCategories) {
            val peakTemp = maxOf(bundle.currentTempC, upcoming.maxOfOrNull { it.tempC } ?: bundle.currentTempC)
            val peakFeels = maxOf(bundle.feelsLikeC, upcoming.maxOfOrNull { it.feelsLikeC } ?: bundle.feelsLikeC)
            val minTemp = minOf(bundle.currentTempC, upcoming.minOfOrNull { it.tempC } ?: bundle.currentTempC)
            val minFeels = minOf(bundle.feelsLikeC, upcoming.minOfOrNull { it.feelsLikeC } ?: bundle.feelsLikeC)

            when {
                peakTemp >= 38.0 || peakFeels >= 41.0 -> alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.EXTREME_TEMP,
                        severity = SevereAlertSeverity.WARNING,
                        title = "Extreme Heat Warning — ${city.name}",
                        message = "Temperatures reaching ${formatTemp(peakTemp, tempUnit)}° (feels like ${formatTemp(peakFeels, tempUnit)}°). Hydrate and limit sun exposure.",
                        signature = "${city.id}:TEMP:HEAT",
                        detectedAtMillis = nowMillis,
                    )
                )
                minTemp <= -12.0 || minFeels <= -18.0 -> alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.EXTREME_TEMP,
                        severity = SevereAlertSeverity.WARNING,
                        title = "Extreme Cold Warning — ${city.name}",
                        message = "Temperatures dropping to ${formatTemp(minTemp, tempUnit)}° (feels like ${formatTemp(minFeels, tempUnit)}°). Dress in warm layers.",
                        signature = "${city.id}:TEMP:COLD",
                        detectedAtMillis = nowMillis,
                    )
                )
            }
        }

        // 5. Air Quality
        if (SevereAlertCategory.AIR_QUALITY in enabledCategories) {
            val aqi = bundle.airQuality?.usAqi ?: 0
            if (aqi >= 151) {
                val severity = if (aqi >= 201) SevereAlertSeverity.EXTREME else SevereAlertSeverity.WARNING
                alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.AIR_QUALITY,
                        severity = severity,
                        title = "Air Quality Alert — ${city.name}",
                        message = "US AQI is $aqi (${bundle.airQuality?.category ?: "Unhealthy"}). Reduce prolonged outdoor exertion.",
                        signature = "${city.id}:AQI:${if (aqi >= 201) "VERY_UNHEALTHY" else "UNHEALTHY"}",
                        detectedAtMillis = nowMillis,
                    )
                )
            }
        }

        // 6. Extreme UV
        if (SevereAlertCategory.HIGH_UV in enabledCategories) {
            val peakUv = maxOf(bundle.currentUvIndex, upcoming.maxOfOrNull { it.uvIndex } ?: 0.0)
            if (peakUv >= 8.0) {
                alerts.add(
                    SevereWeatherAlert(
                        cityId = city.id,
                        cityName = city.name,
                        category = SevereAlertCategory.HIGH_UV,
                        severity = if (peakUv >= 11.0) SevereAlertSeverity.WARNING else SevereAlertSeverity.ADVISORY,
                        title = "High UV Advisory — ${city.name}",
                        message = "UV Index peaking around ${peakUv.roundToInt()}. Use sunscreen, sunglasses, and shade midday.",
                        signature = "${city.id}:UV:${if (peakUv >= 11.0) "EXTREME" else "VERY_HIGH"}",
                        detectedAtMillis = nowMillis,
                    )
                )
            }
        }

        return alerts.sortedByDescending { it.severity.rank }
    }

    fun buildTestAlert(cityId: String, cityName: String): SevereWeatherAlert = SevereWeatherAlert(
        cityId = cityId,
        cityName = cityName,
        category = SevereAlertCategory.STORMS,
        severity = SevereAlertSeverity.WARNING,
        title = "Test Alert — $cityName",
        message = "Severe weather alerts are working. You'll be notified when storms, heavy rain, snow, high wind, extreme temps, or poor air quality hit your saved cities.",
        signature = "$cityId:TEST:${System.currentTimeMillis()}",
        detectedAtMillis = System.currentTimeMillis(),
    )
}
