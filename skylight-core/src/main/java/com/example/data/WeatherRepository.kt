package com.example.data

import com.example.model.AirQualitySnapshot
import com.example.model.CityWeatherBundle
import com.example.model.DailyForecast
import com.example.model.EnsembleModelSource
import com.example.model.HourlyForecastPoint
import com.example.model.MoonPhaseInfo
import com.example.model.SavedCity
import com.example.model.SkyMood
import com.example.model.windCompassLabel
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.roundToInt

class WeatherRepository {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val forecastService: OpenMeteoForecastService = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoForecastService::class.java)

    private val airQualityService: OpenMeteoAirQualityService = Retrofit.Builder()
        .baseUrl("https://air-quality-api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoAirQualityService::class.java)

    private val geocodingService: OpenMeteoGeocodingService = Retrofit.Builder()
        .baseUrl("https://geocoding-api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoGeocodingService::class.java)

    suspend fun fetchCityWeather(
        city: SavedCity,
        modelSource: EnsembleModelSource = EnsembleModelSource.GFS,
    ): CityWeatherBundle = withContext(Dispatchers.IO) {
        coroutineScope {
            val forecastDeferred = async {
                forecastService.getForecast(latitude = city.latitude, longitude = city.longitude)
            }
            val airDeferred = async {
                runCatching {
                    airQualityService.getAirQuality(latitude = city.latitude, longitude = city.longitude)
                }.getOrNull()
            }
            val ensembleDeferred = async {
                ForecastCertaintyAnalyzer.fetchEnsembleSpread(
                    okHttp = okHttp,
                    latitude = city.latitude,
                    longitude = city.longitude,
                    forecastDays = 10,
                    modelSource = modelSource,
                )
            }

            val forecast = forecastDeferred.await()
            val air = airDeferred.await()
            val ensemble = ensembleDeferred.await()
            mapResponseToBundle(city, forecast, air, ensemble, modelSource)
        }
    }

    suspend fun fetchEnsembleSpread(
        city: SavedCity,
        modelSource: EnsembleModelSource,
    ): ForecastCertaintyAnalyzer.EnsembleDailySpread? = withContext(Dispatchers.IO) {
        ForecastCertaintyAnalyzer.fetchEnsembleSpread(
            okHttp = okHttp,
            latitude = city.latitude,
            longitude = city.longitude,
            forecastDays = 10,
            modelSource = modelSource,
        )
    }

    suspend fun searchCities(query: String): List<SavedCity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val parsed = LocationQueryParser.parse(trimmed)
        if (parsed.town.length < 2) return@withContext emptyList()

        val wantsStateFilter = parsed.stateFullName != null || parsed.statePartialInput != null || parsed.hasComma
        val requestCount = if (wantsStateFilter) 100 else 20

        val townResults = runCatching {
            geocodingService.searchCities(name = parsed.town, count = requestCount).results.orEmpty()
        }.getOrDefault(emptyList())

        val filtered = when {
            parsed.stateFullName != null -> {
                val targetState = parsed.stateFullName
                townResults.filter { r ->
                    LocationQueryParser.isUnitedStates(r.country, r.countryCode) &&
                        r.admin1.equals(targetState, ignoreCase = true)
                }.sortedBy { r ->
                    when {
                        r.name.equals(parsed.town, ignoreCase = true) -> 0
                        r.name.startsWith(parsed.town, ignoreCase = true) -> 1
                        else -> 2
                    }
                }
            }
            parsed.statePartialInput != null -> {
                townResults.filter { r ->
                    LocationQueryParser.isUnitedStates(r.country, r.countryCode) &&
                        LocationQueryParser.matchesStatePartial(r.admin1.orEmpty(), parsed.statePartialInput)
                }.sortedBy { r ->
                    when {
                        r.name.equals(parsed.town, ignoreCase = true) -> 0
                        r.name.startsWith(parsed.town, ignoreCase = true) -> 1
                        else -> 2
                    }
                }
            }
            else -> townResults
        }

        val finalResults = if (filtered.isEmpty() && !parsed.hasComma && parsed.stateFullName != null) {
            // If no comma was used and a trailing 2-letter word didn't match a US state town,
            // fall back to the raw query so non-US names keep working.
            runCatching {
                geocodingService.searchCities(name = trimmed, count = 20).results.orEmpty()
            }.getOrDefault(emptyList()).ifEmpty { townResults }
        } else {
            filtered
        }

        finalResults.map { r ->
            SavedCity(
                id = "geo_${r.id}",
                name = r.name,
                adminRegion = r.admin1.orEmpty(),
                country = r.country.orEmpty(),
                latitude = r.latitude,
                longitude = r.longitude,
                isCurrentLocation = false,
            )
        }.distinctBy { "${it.name.lowercase()}_${it.country.lowercase()}_${it.adminRegion.lowercase()}" }
    }

    private fun mapResponseToBundle(
        city: SavedCity,
        forecast: OpenMeteoForecastResponse,
        air: AirQualityResponse?,
        ensemble: ForecastCertaintyAnalyzer.EnsembleDailySpread?,
        modelSource: EnsembleModelSource = EnsembleModelSource.GFS,
    ): CityWeatherBundle {
        val current = forecast.current ?: CurrentWeatherDto()
        val hourly = forecast.hourly ?: HourlyWeatherDto()
        val daily = forecast.daily ?: DailyWeatherDto()

        val aqiHourlyMap = buildMap<String, Int> {
            val times = air?.hourly?.time.orEmpty()
            val values = air?.hourly?.usAqi.orEmpty()
            times.forEachIndexed { idx, t ->
                val v = values.getOrNull(idx)
                if (v != null) put(t, v)
            }
        }

        val allHours = hourly.time.mapIndexed { idx, iso ->
            val dateKey = iso.substringBefore("T", missingDelimiterValue = iso.take(10))
            val hour24 = iso.substringAfter("T", "00:00").substringBefore(":").toIntOrNull() ?: 0
            HourlyForecastPoint(
                isoTime = iso,
                dateKey = dateKey,
                hour24 = hour24,
                hourLabel = formatHourShort(hour24),
                tempC = hourly.temperature2m.getOrNull(idx) ?: current.temperature2m,
                feelsLikeC = hourly.apparentTemperature.getOrNull(idx) ?: current.apparentTemperature,
                precipProbability = hourly.precipitationProbability.getOrNull(idx) ?: 0,
                precipMm = hourly.precipitation.getOrNull(idx) ?: 0.0,
                weatherCode = hourly.weatherCode.getOrNull(idx) ?: current.weatherCode,
                isDay = (hourly.isDay.getOrNull(idx) ?: 1) == 1,
                humidityPercent = hourly.relativeHumidity2m.getOrNull(idx) ?: current.relativeHumidity2m,
                dewPointC = hourly.dewPoint2m.getOrNull(idx) ?: current.dewPoint2m,
                windKmh = hourly.windSpeed10m.getOrNull(idx) ?: current.windSpeed10m,
                windGustKmh = hourly.windGusts10m.getOrNull(idx) ?: current.windGusts10m,
                windDirectionDeg = hourly.windDirection10m.getOrNull(idx) ?: current.windDirection10m,
                uvIndex = hourly.uvIndex.getOrNull(idx) ?: 0.0,
                pressureHpa = hourly.pressureMsl.getOrNull(idx) ?: current.pressureMsl,
                visibilityMeters = hourly.visibility.getOrNull(idx) ?: current.visibility,
                cloudCoverPercent = hourly.cloudCover.getOrNull(idx) ?: current.cloudCover,
                usAqi = aqiHourlyMap[iso],
                rainMm = hourly.rain.getOrNull(idx) ?: 0.0,
                showersMm = hourly.showers.getOrNull(idx) ?: 0.0,
                snowfallCm = hourly.snowfall.getOrNull(idx) ?: 0.0,
            )
        }

        val currentHourPrefix = current.time.take(13) // YYYY-MM-DDTHH
        val startHourIdx = allHours.indexOfFirst { it.isoTime.startsWith(currentHourPrefix) }
            .takeIf { it >= 0 } ?: 0

        val next24 = allHours.drop(startHourIdx).take(24).mapIndexed { idx, pt ->
            if (idx == 0) pt.copy(hourLabel = "Now", tempC = current.temperature2m, weatherCode = current.weatherCode)
            else pt
        }

        val currentUv = allHours.getOrNull(startHourIdx)?.uvIndex ?: 0.0
        val pressureAhead = allHours.getOrNull((startHourIdx + 3).coerceAtMost(allHours.lastIndex))?.pressureHpa ?: current.pressureMsl
        val pressureDelta = pressureAhead - current.pressureMsl
        val pressureTrend = when {
            pressureDelta > 1.2 -> "Rising"
            pressureDelta < -1.2 -> "Falling"
            else -> "Steady"
        }

        val hoursByDate = allHours.groupBy { it.dateKey }
        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val fullDateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
        val parseDateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val tenDays = daily.time.mapIndexed { idx, dateKey ->
            val parsedDate = runCatching { parseDateFmt.parse(dateKey) }.getOrNull()
            val dayLabel = when (idx) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> parsedDate?.let { dayFmt.format(it) } ?: "Day ${idx + 1}"
            }
            val fullDateLabel = when (idx) {
                0 -> "Today · ${parsedDate?.let { fullDateFmt.format(it) } ?: dateKey}"
                1 -> "Tomorrow · ${parsedDate?.let { fullDateFmt.format(it) } ?: dateKey}"
                else -> parsedDate?.let { fullDateFmt.format(it) } ?: dateKey
            }

            val dayHours = hoursByDate[dateKey].orEmpty()
            val wCode = daily.weatherCode.getOrNull(idx) ?: 0
            val condLabel = weatherCodeToLabel(wCode, isDay = true)
            val tMin = daily.temperature2mMin.getOrNull(idx) ?: 10.0
            val tMax = daily.temperature2mMax.getOrNull(idx) ?: 18.0
            val precipProb = daily.precipitationProbabilityMax.getOrNull(idx) ?: 0
            val precipSum = daily.precipitationSum.getOrNull(idx) ?: 0.0
            val windMax = daily.windSpeed10mMax.getOrNull(idx) ?: 0.0
            val gustMax = daily.windGusts10mMax.getOrNull(idx) ?: windMax
            val windDir = daily.windDirection10mDominant.getOrNull(idx) ?: 0
            val uvMax = daily.uvIndexMax.getOrNull(idx) ?: 0.0
            val sunriseIso = daily.sunrise.getOrNull(idx).orEmpty()
            val sunsetIso = daily.sunset.getOrNull(idx).orEmpty()

            val avgHumidity = if (dayHours.isNotEmpty()) {
                dayHours.map { it.humidityPercent }.average().roundToInt()
            } else {
                current.relativeHumidity2m
            }
            val avgDew = if (dayHours.isNotEmpty()) dayHours.map { it.dewPointC }.average() else current.dewPoint2m
            val avgCloud = if (dayHours.isNotEmpty()) dayHours.map { it.cloudCoverPercent }.average().roundToInt() else current.cloudCover
            val pMin = dayHours.minOfOrNull { it.pressureHpa } ?: current.pressureMsl
            val pMax = dayHours.maxOfOrNull { it.pressureHpa } ?: current.pressureMsl

            DailyForecast(
                dayIndex = idx,
                dateKey = dateKey,
                dayLabel = dayLabel,
                fullDateLabel = fullDateLabel,
                weatherCode = wCode,
                conditionLabel = condLabel,
                summaryText = buildDailySummary(condLabel, precipProb, precipSum, windMax, windDir, uvMax, avgHumidity),
                tempMinC = tMin,
                tempMaxC = tMax,
                feelsMinC = daily.apparentTemperatureMin.getOrNull(idx) ?: tMin,
                feelsMaxC = daily.apparentTemperatureMax.getOrNull(idx) ?: tMax,
                precipProbabilityMax = precipProb,
                precipSumMm = precipSum,
                windMaxKmh = windMax,
                windGustMaxKmh = gustMax,
                windDirectionDeg = windDir,
                uvIndexMax = uvMax,
                sunriseIso = sunriseIso,
                sunsetIso = sunsetIso,
                sunriseFormatted = formatIsoTimeAmPm(sunriseIso),
                sunsetFormatted = formatIsoTimeAmPm(sunsetIso),
                daylightDurationSeconds = daily.daylightDuration.getOrNull(idx) ?: 43200.0,
                avgHumidityPercent = avgHumidity,
                avgDewPointC = avgDew,
                avgCloudCoverPercent = avgCloud,
                pressureMinHpa = pMin,
                pressureMaxHpa = pMax,
                hourlyBreakdown = dayHours,
                rainSumMm = daily.rainSum.getOrNull(idx) ?: 0.0,
                showersSumMm = daily.showersSum.getOrNull(idx) ?: 0.0,
                snowfallSumCm = daily.snowfallSum.getOrNull(idx) ?: 0.0,
                precipHours = daily.precipitationHours.getOrNull(idx) ?: 0.0,
            )
        }

        val (enrichedTenDays, outlook) = ForecastCertaintyAnalyzer.enrichDaysAndBuildOutlook(
            days = tenDays,
            ensemble = ensemble,
            modelSource = modelSource,
        )

        val weekMin = enrichedTenDays.minOfOrNull { it.tempMinC } ?: current.temperature2m
        val weekMax = enrichedTenDays.maxOfOrNull { it.tempMaxC } ?: current.temperature2m

        val aqiSnapshot = air?.current?.usAqi?.let { aqi ->
            val (cat, adv) = aqiCategoryAndAdvice(aqi)
            AirQualitySnapshot(
                usAqi = aqi,
                category = cat,
                advice = adv,
                pm25 = air.current.pm25 ?: 0.0,
                pm10 = air.current.pm10 ?: 0.0,
                ozone = air.current.ozone ?: 0.0,
                no2 = air.current.nitrogenDioxide ?: 0.0,
                so2 = air.current.sulphurDioxide ?: 0.0,
                co = air.current.carbonMonoxide ?: 0.0,
            )
        }

        val tz = runCatching { TimeZone.getTimeZone(forecast.timezone) }.getOrElse { TimeZone.getDefault() }
        val localFmt = SimpleDateFormat("h:mm a", Locale.getDefault()).apply { timeZone = tz }
        val localTime = localFmt.format(Date())

        val isDay = current.isDay == 1
        return CityWeatherBundle(
            city = city,
            timezone = forecast.timezone,
            localTimeFormatted = localTime,
            currentTempC = current.temperature2m,
            feelsLikeC = current.apparentTemperature,
            isDay = isDay,
            weatherCode = current.weatherCode,
            conditionLabel = weatherCodeToLabel(current.weatherCode, isDay),
            skyMood = weatherCodeToSkyMood(current.weatherCode, isDay),
            humidityPercent = current.relativeHumidity2m,
            dewPointC = current.dewPoint2m,
            windKmh = current.windSpeed10m,
            windGustKmh = current.windGusts10m,
            windDirectionDeg = current.windDirection10m,
            pressureHpa = current.pressureMsl,
            pressureTrend = pressureTrend,
            visibilityMeters = current.visibility,
            cloudCoverPercent = current.cloudCover,
            currentPrecipMm = current.precipitation,
            currentUvIndex = currentUv,
            weekMinTempC = weekMin,
            weekMaxTempC = weekMax,
            hourlyNext24 = next24,
            dailyTenDays = enrichedTenDays,
            airQuality = aqiSnapshot,
            moonPhase = computeMoonPhase(),
            fetchedAtMillis = System.currentTimeMillis(),
            outlook = outlook,
        )
    }

    private fun buildDailySummary(
        condition: String,
        precipProb: Int,
        precipMm: Double,
        windMaxKmh: Double,
        windDir: Int,
        uvMax: Double,
        avgHumidity: Int,
    ): String {
        val parts = mutableListOf<String>()
        parts += "$condition expected"
        if (precipProb >= 30 || precipMm >= 0.5) {
            parts += "with a $precipProb% chance of precipitation"
        } else {
            parts += "with mostly dry conditions"
        }
        val windDesc = if (windMaxKmh >= 32) "breezy ${windCompassLabel(windDir)} winds" else "gentle ${windCompassLabel(windDir)} winds"
        parts += "and $windDesc. Peak UV index around ${uvMax.roundToInt()} with $avgHumidity% average humidity."
        return parts.joinToString(" ")
    }

    private fun computeMoonPhase(): MoonPhaseInfo {
        val synodicMonthDays = 29.53058867
        // Known New Moon reference: 2000-01-06 18:14:00 UTC
        val refCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2000, Calendar.JANUARY, 6, 18, 14, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysSinceRef = (System.currentTimeMillis() - refCal.timeInMillis) / 86_400_000.0
        val cycles = daysSinceRef / synodicMonthDays
        val frac = (cycles - kotlin.math.floor(cycles)).toFloat().coerceIn(0f, 1f)
        val illumination = ((1.0 - cos(frac * 2.0 * Math.PI)) / 2.0).toFloat().coerceIn(0f, 1f)

        val name = when {
            frac < 0.03f || frac >= 0.97f -> "New Moon"
            frac < 0.22f -> "Waxing Crescent"
            frac < 0.28f -> "First Quarter"
            frac < 0.47f -> "Waxing Gibbous"
            frac < 0.53f -> "Full Moon"
            frac < 0.72f -> "Waning Gibbous"
            frac < 0.78f -> "Last Quarter"
            else -> "Waning Crescent"
        }

        val daysToFull = ((if (frac <= 0.5f) 0.5f - frac else 1.5f - frac) * synodicMonthDays).roundToInt()
        val daysToNew = ((1f - frac) * synodicMonthDays).roundToInt()

        return MoonPhaseInfo(
            phaseName = name,
            illuminationFraction = illumination,
            phaseFraction = frac,
            daysToFullMoon = daysToFull,
            daysToNewMoon = daysToNew,
        )
    }

    companion object {
        fun formatHourShort(hour24: Int): String = when {
            hour24 == 0 -> "12AM"
            hour24 < 12 -> "${hour24}AM"
            hour24 == 12 -> "12PM"
            else -> "${hour24 - 12}PM"
        }

        fun formatIsoTimeAmPm(iso: String): String {
            val timePart = iso.substringAfter("T", "")
            val parts = timePart.split(":")
            if (parts.size < 2) return "--:--"
            val h = parts[0].toIntOrNull() ?: return "--:--"
            val m = parts[1].toIntOrNull() ?: 0
            val suffix = if (h < 12) "AM" else "PM"
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            return "$h12:${"%02d".format(m)} $suffix"
        }

        fun weatherCodeToLabel(code: Int, isDay: Boolean): String = when (code) {
            0 -> if (isDay) "Sunny" else "Clear"
            1 -> if (isDay) "Mostly Sunny" else "Mostly Clear"
            2 -> "Partly Cloudy"
            3 -> "Cloudy"
            45, 48 -> "Foggy"
            51, 53, 55 -> "Drizzle"
            56, 57 -> "Freezing Drizzle"
            61, 63 -> "Rain"
            65 -> "Heavy Rain"
            66, 67 -> "Freezing Rain"
            71, 73 -> "Snow"
            75, 77 -> "Heavy Snow"
            80, 81, 82 -> "Rain Showers"
            85, 86 -> "Snow Showers"
            95 -> "Thunderstorm"
            96, 99 -> "Severe Storm"
            else -> "Partly Cloudy"
        }

        fun weatherCodeToSkyMood(code: Int, isDay: Boolean): SkyMood = when (code) {
            0, 1 -> if (isDay) SkyMood.CLEAR_DAY else SkyMood.CLEAR_NIGHT
            2 -> if (isDay) SkyMood.PARTLY_CLOUDY_DAY else SkyMood.PARTLY_CLOUDY_NIGHT
            3 -> SkyMood.OVERCAST
            45, 48 -> SkyMood.FOG
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> SkyMood.RAIN
            71, 73, 75, 77, 85, 86 -> SkyMood.SNOW
            95, 96, 99 -> SkyMood.THUNDERSTORM
            else -> if (isDay) SkyMood.PARTLY_CLOUDY_DAY else SkyMood.PARTLY_CLOUDY_NIGHT
        }

        fun aqiCategoryAndAdvice(aqi: Int): Pair<String, String> = when {
            aqi <= 50 -> "Good" to "Air quality is clean and poses little or no health risk."
            aqi <= 100 -> "Moderate" to "Acceptable air quality; unusually sensitive individuals may experience mild discomfort."
            aqi <= 150 -> "Unhealthy for Sensitive Groups" to "Limit prolonged outdoor exertion if you have asthma or respiratory sensitivity."
            aqi <= 200 -> "Unhealthy" to "Consider reducing prolonged or intense outdoor activities today."
            aqi <= 300 -> "Very Unhealthy" to "Health alert: avoid strenuous outdoor exertion."
            else -> "Hazardous" to "Emergency conditions: stay indoors with filtered air."
        }
    }
}
