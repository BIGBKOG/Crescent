package com.example.data

import com.example.model.CityForecastOutlook
import com.example.model.DailyCertaintyOutlook
import com.example.model.DailyForecast
import com.example.model.EnsembleModelSource
import com.example.model.ForecastCertaintyLevel
import com.example.model.HazardEventOutlook
import com.example.model.HourlyForecastPoint
import com.example.model.PrecipitationHazard
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Fetches real multi-member ensemble forecasts from Open-Meteo's Ensemble API
 * (GFS Seamless, 31 members) and computes forecast certainty scores, spreads,
 * and storm / snow / rain timing outlooks.
 */
object ForecastCertaintyAnalyzer {

    data class EnsembleDailySpread(
        val modelCount: Int,
        val dates: List<String>,
        val tempMaxMembersByDay: List<List<Double>>,
        val precipMembersByDay: List<List<Double>>,
        val snowMembersByDay: List<List<Double>>,
        val gustMembersByDay: List<List<Double>>,
    )

    fun fetchEnsembleSpread(
        okHttp: OkHttpClient,
        latitude: Double,
        longitude: Double,
        forecastDays: Int = 10,
        modelSource: EnsembleModelSource = EnsembleModelSource.GFS,
    ): EnsembleDailySpread? {
        val url = "https://ensemble-api.open-meteo.com/v1/ensemble" +
            "?latitude=$latitude&longitude=$longitude" +
            "&daily=temperature_2m_max,precipitation_sum,snowfall_sum,wind_gusts_10m_max" +
            "&models=${modelSource.apiModelId}&forecast_days=$forecastDays&timezone=auto"
        val request = Request.Builder().url(url).get().build()
        return runCatching {
            okHttp.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body?.string() ?: return@use null
                parseEnsembleJson(body)
            }
        }.getOrNull()
    }

    internal fun parseEnsembleJson(rawJson: String): EnsembleDailySpread? {
        val root = JSONObject(rawJson)
        val daily = root.optJSONObject("daily") ?: return null
        val timeArr = daily.optJSONArray("time") ?: return null
        val dayCount = timeArr.length()
        if (dayCount == 0) return null

        val dates = List(dayCount) { i -> timeArr.optString(i) }
        val tempArrays = collectMemberArrays(daily, "temperature_2m_max")
        val precipArrays = collectMemberArrays(daily, "precipitation_sum")
        val snowArrays = collectMemberArrays(daily, "snowfall_sum")
        val gustArrays = collectMemberArrays(daily, "wind_gusts_10m_max")

        val memberCount = listOf(tempArrays.size, precipArrays.size, snowArrays.size, gustArrays.size)
            .maxOrNull() ?: 0
        if (memberCount < 2) return null

        fun transpose(arrays: List<JSONArray>): List<List<Double>> = List(dayCount) { dayIdx ->
            buildList {
                arrays.forEach { arr ->
                    if (dayIdx < arr.length() && !arr.isNull(dayIdx)) {
                        val v = arr.optDouble(dayIdx, Double.NaN)
                        if (!v.isNaN()) add(v)
                    }
                }
            }
        }

        return EnsembleDailySpread(
            modelCount = memberCount,
            dates = dates,
            tempMaxMembersByDay = transpose(tempArrays),
            precipMembersByDay = transpose(precipArrays),
            snowMembersByDay = transpose(snowArrays),
            gustMembersByDay = transpose(gustArrays),
        )
    }

    private fun collectMemberArrays(daily: JSONObject, baseKey: String): List<JSONArray> {
        val result = mutableListOf<JSONArray>()
        val keys = daily.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == baseKey || k.startsWith("${baseKey}_member")) {
                daily.optJSONArray(k)?.let { result.add(it) }
            }
        }
        return result
    }

    fun enrichDaysAndBuildOutlook(
        days: List<DailyForecast>,
        ensemble: EnsembleDailySpread?,
        modelSource: EnsembleModelSource = EnsembleModelSource.GFS,
    ): Pair<List<DailyForecast>, CityForecastOutlook> {
        val ensembleIndexByDate = ensemble?.dates
            ?.withIndex()
            ?.associate { (idx, date) -> date to idx }
            .orEmpty()

        val enrichedDays = days.map { day ->
            val ensIdx = ensembleIndexByDate[day.dateKey]
            val certainty = computeDailyCertainty(day, ensemble, ensIdx)
            day.copy(certainty = certainty)
        }

        val nearTermDays = enrichedDays.take(2)
        val nearTermScore = if (nearTermDays.isNotEmpty()) {
            val scores = nearTermDays.mapNotNull { it.certainty?.score }
            if (scores.isNotEmpty()) scores.average().roundToInt() else 75
        } else {
            75
        }
        val nearTermLevel = scoreToLevel(nearTermScore)

        val isEnsemble = ensemble != null && ensemble.modelCount >= 2
        val modelCount = ensemble?.modelCount ?: 0
        val sourceLabel = if (isEnsemble) {
            "${modelSource.shortLabel} Ensemble · $modelCount runs"
        } else {
            "${modelSource.shortLabel} · Signals"
        }

        val stormSummary = findNextHazardEvent(
            days = enrichedDays,
            matcher = { it == PrecipitationHazard.SEVERE_STORM || it == PrecipitationHazard.THUNDERSTORM },
        )
        val snowSummary = findNextHazardEvent(
            days = enrichedDays,
            matcher = {
                it == PrecipitationHazard.HEAVY_SNOW ||
                    it == PrecipitationHazard.SNOW ||
                    it == PrecipitationHazard.MIX
            },
        )
        val rainSummary = findNextHazardEvent(
            days = enrichedDays,
            matcher = {
                it == PrecipitationHazard.HEAVY_RAIN ||
                    it == PrecipitationHazard.RAIN ||
                    it == PrecipitationHazard.MIX
            },
        )

        val notableEvents = enrichedDays.mapNotNull { day ->
            val c = day.certainty ?: return@mapNotNull null
            if (c.hazard == PrecipitationHazard.NONE && day.precipProbabilityMax < 35 && c.precipModelAgreePct < 30) {
                return@mapNotNull null
            }
            buildHazardEvent(day, c)
        }.take(6)

        val (headline, reason) = buildOverallSummary(
            nearTermDays = nearTermDays,
            nearTermLevel = nearTermLevel,
            isEnsemble = isEnsemble,
            modelCount = modelCount,
            stormSummary = stormSummary,
            snowSummary = snowSummary,
        )

        val outlook = CityForecastOutlook(
            nearTermLevel = nearTermLevel,
            nearTermScore = nearTermScore,
            modelSourceLabel = sourceLabel,
            isEnsembleBacked = isEnsemble,
            modelCount = modelCount,
            summaryHeadline = headline,
            summaryReason = reason,
            stormSummary = stormSummary,
            snowSummary = snowSummary,
            rainSummary = rainSummary,
            notableEvents = notableEvents,
            modelSource = modelSource,
        )
        return enrichedDays to outlook
    }

    private fun computeDailyCertainty(
        day: DailyForecast,
        ensemble: EnsembleDailySpread?,
        ensIdx: Int?,
    ): DailyCertaintyOutlook {
        val hazard = classifyHazard(day)
        val timing = extractTimingWindow(day.hourlyBreakdown, hazard)
        val pressureSwing = abs(day.pressureMaxHpa - day.pressureMinHpa)

        if (ensemble != null && ensIdx != null) {
            val temps = ensemble.tempMaxMembersByDay.getOrNull(ensIdx).orEmpty().sorted()
            val precips = ensemble.precipMembersByDay.getOrNull(ensIdx).orEmpty().sorted()
            val snows = ensemble.snowMembersByDay.getOrNull(ensIdx).orEmpty().sorted()
            val gusts = ensemble.gustMembersByDay.getOrNull(ensIdx).orEmpty().sorted()

            if (temps.size >= 4) {
                val tLow = percentile(temps, 0.10)
                val tHigh = percentile(temps, 0.90)
                val tSpread = (tHigh - tLow).coerceAtLeast(0.0)

                val pLow = if (precips.isNotEmpty()) percentile(precips, 0.10) else day.precipSumMm
                val pHigh = if (precips.isNotEmpty()) percentile(precips, 0.90) else day.precipSumMm
                val pAgreePct = if (precips.isNotEmpty()) {
                    ((precips.count { it >= 0.5 }.toDouble() / precips.size) * 100.0).roundToInt()
                } else {
                    day.precipProbabilityMax
                }

                val sLow = if (snows.isNotEmpty()) percentile(snows, 0.10) else day.snowfallSumCm
                val sHigh = if (snows.isNotEmpty()) percentile(snows, 0.90) else day.snowfallSumCm
                val sAgreePct = if (snows.isNotEmpty()) {
                    ((snows.count { it >= 0.2 }.toDouble() / snows.size) * 100.0).roundToInt()
                } else {
                    if (day.snowfallSumCm >= 0.2) day.precipProbabilityMax else 0
                }

                val gustHigh = if (gusts.isNotEmpty()) percentile(gusts, 0.90) else day.windGustMaxKmh
                val gustSpread = if (gusts.isNotEmpty()) (gustHigh - percentile(gusts, 0.10)).coerceAtLeast(0.0) else 0.0

                // Compute 0..100 score from real ensemble disagreement across temperature, rain/snow, and wind
                val tempPenalty = ((tSpread - 1.5) * 6.0).coerceIn(0.0, 34.0)
                val precipAmbiguity = (50 - abs(pAgreePct - 50)).toDouble() / 50.0 // peaks at 1.0 when models split 50/50
                val precipVolumePenalty = ((pHigh - pLow) * 1.4).coerceIn(0.0, 16.0)
                val snowAmbiguity = if (sHigh >= 0.5) {
                    ((50 - abs(sAgreePct - 50)).toDouble() / 50.0) * 14.0
                } else {
                    0.0
                }
                val gustPenalty = ((gustSpread - 12.0) * 0.45).coerceIn(0.0, 14.0)
                val stormBonusPenalty = when (hazard) {
                    PrecipitationHazard.SEVERE_STORM -> 10.0
                    PrecipitationHazard.THUNDERSTORM -> 6.0
                    else -> 0.0
                }
                val pressurePenalty = ((pressureSwing - 7.0) * 1.1).coerceIn(0.0, 10.0)

                val score = (98.0 - tempPenalty - precipAmbiguity * 20.0 - precipVolumePenalty -
                    snowAmbiguity - gustPenalty - stormBonusPenalty - pressurePenalty)
                    .roundToInt()
                    .coerceIn(18, 96)

                val level = scoreToLevel(score)
                val (headline, reason) = buildDailyNarrative(
                    day = day,
                    level = level,
                    hazard = hazard,
                    isEnsemble = true,
                    modelCount = temps.size,
                    tSpreadC = tSpread,
                    pAgreePct = pAgreePct,
                    pHighMm = pHigh,
                    sAgreePct = sAgreePct,
                    sHighCm = sHigh,
                    pressureSwing = pressureSwing,
                )

                return DailyCertaintyOutlook(
                    level = level,
                    score = score,
                    isEnsembleBacked = true,
                    modelCount = temps.size,
                    tempMaxLowC = tLow,
                    tempMaxHighC = tHigh,
                    tempSpreadC = tSpread,
                    precipLowMm = pLow,
                    precipHighMm = pHigh,
                    precipModelAgreePct = pAgreePct,
                    snowLowCm = sLow,
                    snowHighCm = sHigh,
                    snowModelAgreePct = sAgreePct,
                    gustHighKmh = gustHigh,
                    hazard = hazard,
                    timingWindow = timing,
                    headline = headline,
                    reason = reason,
                )
            }
        }

        // Honest signal-based fallback when ensemble endpoint isn't reachable
        val leadPenalty = (day.dayIndex * 5.2).coerceAtMost(38.0)
        val probAmbiguity = (50 - abs(day.precipProbabilityMax - 50)).toDouble() / 50.0
        val precipPenalty = if (day.precipProbabilityMax in 20..80) probAmbiguity * 18.0 else 0.0
        val stormPenalty = when (hazard) {
            PrecipitationHazard.SEVERE_STORM -> 14.0
            PrecipitationHazard.THUNDERSTORM -> 10.0
            PrecipitationHazard.MIX -> 10.0
            PrecipitationHazard.HEAVY_SNOW -> 7.0
            else -> 0.0
        }
        val pressurePenalty = ((pressureSwing - 6.0) * 1.4).coerceIn(0.0, 14.0)
        val score = (93.0 - leadPenalty - precipPenalty - stormPenalty - pressurePenalty)
            .roundToInt()
            .coerceIn(24, 92)
        val level = scoreToLevel(score)
        val estHalfSpreadC = (1.0 + day.dayIndex * 0.45 + if (hazard != PrecipitationHazard.NONE) 0.9 else 0.0)
        val estPrecipLow = (day.precipSumMm * 0.55).coerceAtLeast(0.0)
        val estPrecipHigh = if (day.precipSumMm > 0.2) day.precipSumMm * 1.6 else if (day.precipProbabilityMax >= 30) 2.5 else 0.0
        val estSnowLow = (day.snowfallSumCm * 0.5).coerceAtLeast(0.0)
        val estSnowHigh = if (day.snowfallSumCm > 0.1) day.snowfallSumCm * 1.65 else 0.0

        val (headline, reason) = buildDailyNarrative(
            day = day,
            level = level,
            hazard = hazard,
            isEnsemble = false,
            modelCount = 0,
            tSpreadC = estHalfSpreadC * 2.0,
            pAgreePct = day.precipProbabilityMax,
            pHighMm = estPrecipHigh,
            sAgreePct = if (day.snowfallSumCm >= 0.2) day.precipProbabilityMax else 0,
            sHighCm = estSnowHigh,
            pressureSwing = pressureSwing,
        )

        return DailyCertaintyOutlook(
            level = level,
            score = score,
            isEnsembleBacked = false,
            modelCount = 0,
            tempMaxLowC = day.tempMaxC - estHalfSpreadC,
            tempMaxHighC = day.tempMaxC + estHalfSpreadC,
            tempSpreadC = estHalfSpreadC * 2.0,
            precipLowMm = estPrecipLow,
            precipHighMm = estPrecipHigh,
            precipModelAgreePct = day.precipProbabilityMax,
            snowLowCm = estSnowLow,
            snowHighCm = estSnowHigh,
            snowModelAgreePct = if (day.snowfallSumCm >= 0.2) day.precipProbabilityMax else 0,
            gustHighKmh = day.windGustMaxKmh,
            hazard = hazard,
            timingWindow = timing,
            headline = headline,
            reason = reason,
        )
    }

    private fun classifyHazard(day: DailyForecast): PrecipitationHazard {
        val code = day.weatherCode
        val hasThunder = code in setOf(95, 96, 99) || day.hourlyBreakdown.any { it.weatherCode in setOf(95, 96, 99) }
        val hasSevereStorm = code in setOf(96, 99) ||
            day.hourlyBreakdown.any { it.weatherCode in setOf(96, 99) } ||
            (hasThunder && day.windGustMaxKmh >= 65.0)
        val hasSnow = day.snowfallSumCm >= 0.2 ||
            code in setOf(71, 73, 75, 77, 85, 86) ||
            day.hourlyBreakdown.any { it.snowfallCm >= 0.1 || it.weatherCode in setOf(71, 73, 75, 77, 85, 86) }
        val hasFreezing = code in setOf(56, 57, 66, 67)
        val hasRain = (day.rainSumMm + day.showersSumMm) >= 0.5 ||
            day.precipSumMm >= 0.8 ||
            code in setOf(51, 53, 55, 61, 63, 65, 80, 81, 82)

        return when {
            hasSevereStorm -> PrecipitationHazard.SEVERE_STORM
            hasThunder -> PrecipitationHazard.THUNDERSTORM
            (hasSnow && hasRain && day.rainSumMm >= 1.0 && day.snowfallSumCm >= 0.5) || hasFreezing -> PrecipitationHazard.MIX
            day.snowfallSumCm >= 7.5 || code in setOf(75) -> PrecipitationHazard.HEAVY_SNOW
            hasSnow -> PrecipitationHazard.SNOW
            day.precipSumMm >= 15.0 || code in setOf(65, 82) -> PrecipitationHazard.HEAVY_RAIN
            hasRain || day.precipProbabilityMax >= 40 -> PrecipitationHazard.RAIN
            else -> PrecipitationHazard.NONE
        }
    }

    private fun extractTimingWindow(
        hours: List<HourlyForecastPoint>,
        hazard: PrecipitationHazard,
    ): String? {
        if (hazard == PrecipitationHazard.NONE || hours.isEmpty()) return null
        val matching = hours.filter { pt ->
            when (hazard) {
                PrecipitationHazard.SEVERE_STORM, PrecipitationHazard.THUNDERSTORM ->
                    pt.weatherCode in setOf(95, 96, 99) || pt.precipProbability >= 45
                PrecipitationHazard.SNOW, PrecipitationHazard.HEAVY_SNOW ->
                    pt.snowfallCm >= 0.05 || pt.weatherCode in setOf(71, 73, 75, 77, 85, 86)
                PrecipitationHazard.MIX ->
                    pt.snowfallCm >= 0.05 || pt.precipMm >= 0.2 || pt.weatherCode in setOf(56, 57, 66, 67, 71, 73, 75, 85, 86)
                PrecipitationHazard.RAIN, PrecipitationHazard.HEAVY_RAIN ->
                    pt.precipMm >= 0.2 || pt.rainMm >= 0.2 || pt.showersMm >= 0.2 || pt.precipProbability >= 40
                PrecipitationHazard.NONE -> false
            }
        }
        if (matching.isEmpty()) return null
        val first = matching.first()
        val last = matching.last()
        return if (first.hour24 == last.hour24) {
            "Around ${first.hourLabel}"
        } else if (matching.size >= 16) {
            "Off & on all day"
        } else {
            "${first.hourLabel} – ${last.hourLabel}"
        }
    }

    private fun findNextHazardEvent(
        days: List<DailyForecast>,
        matcher: (PrecipitationHazard) -> Boolean,
    ): HazardEventOutlook? {
        val hit = days.firstOrNull { d ->
            val c = d.certainty
            c != null && matcher(c.hazard)
        } ?: return null
        val certainty = hit.certainty ?: return null
        return buildHazardEvent(hit, certainty)
    }

    private fun buildHazardEvent(
        day: DailyForecast,
        c: DailyCertaintyOutlook,
    ): HazardEventOutlook {
        val isSnow = c.hazard in setOf(PrecipitationHazard.SNOW, PrecipitationHazard.HEAVY_SNOW)
        val amountLabel = when {
            isSnow -> "${"%.1f".format(day.snowfallSumCm)} cm snow"
            c.hazard == PrecipitationHazard.MIX -> "Rain/snow mix"
            else -> "${"%.1f".format(day.precipSumMm)} mm"
        }
        val rangeLabel = if (c.isEnsembleBacked) {
            when {
                isSnow && c.snowHighCm >= 0.2 ->
                    "${"%.1f".format(c.snowLowCm)}–${"%.1f".format(c.snowHighCm)} cm"
                !isSnow && c.precipHighMm >= 0.5 ->
                    "${"%.1f".format(c.precipLowMm)}–${"%.1f".format(c.precipHighMm)} mm"
                else -> null
            }
        } else {
            null
        }
        val gustLabel = if (day.windGustMaxKmh >= 38.0) {
            "Gusts ${(day.windGustMaxKmh).roundToInt()} km/h"
        } else {
            null
        }
        val agreeNote = if (c.isEnsembleBacked) {
            when {
                isSnow -> "${c.snowModelAgreePct}% of ${c.modelCount} runs show snow"
                else -> "${c.precipModelAgreePct}% of ${c.modelCount} runs show precip"
            }
        } else {
            null
        }
        val title = when (c.hazard) {
            PrecipitationHazard.SEVERE_STORM -> "Severe Storm Risk"
            PrecipitationHazard.THUNDERSTORM -> "Thunderstorms"
            PrecipitationHazard.HEAVY_SNOW -> "Heavy Snow"
            PrecipitationHazard.SNOW -> "Snow"
            PrecipitationHazard.MIX -> "Rain & Snow Mix"
            PrecipitationHazard.HEAVY_RAIN -> "Heavy Rain"
            PrecipitationHazard.RAIN -> "Rain Likely"
            PrecipitationHazard.NONE -> "Precipitation Possible"
        }
        return HazardEventOutlook(
            dayIndex = day.dayIndex,
            dayLabel = day.dayLabel,
            hazard = c.hazard,
            title = title,
            timingWindow = c.timingWindow,
            probabilityPct = maxOf(day.precipProbabilityMax, c.precipModelAgreePct.takeIf { c.isEnsembleBacked } ?: 0),
            amountLabel = amountLabel,
            rangeLabel = rangeLabel,
            gustLabel = gustLabel,
            certainty = c.level,
            modelAgreeNote = agreeNote,
        )
    }

    private fun buildOverallSummary(
        nearTermDays: List<DailyForecast>,
        nearTermLevel: ForecastCertaintyLevel,
        isEnsemble: Boolean,
        modelCount: Int,
        stormSummary: HazardEventOutlook?,
        snowSummary: HazardEventOutlook?,
    ): Pair<String, String> {
        val primaryDay = nearTermDays.firstOrNull()
        val primaryCertainty = primaryDay?.certainty

        val headline = when (nearTermLevel) {
            ForecastCertaintyLevel.HIGH ->
                if (stormSummary != null && stormSummary.dayIndex <= 2) "High confidence on upcoming storm"
                else if (isEnsemble) "Forecasters strongly agree"
                else "Steady, high-confidence setup"
            ForecastCertaintyLevel.MODERATE -> "Mostly steady with some uncertainty"
            ForecastCertaintyLevel.LOW -> "Forecast is tricky to pin down"
            ForecastCertaintyLevel.UNPREDICTABLE -> "Weather pattern looks unpredictable"
        }

        val reason = when {
            primaryCertainty != null -> primaryCertainty.reason
            stormSummary != null -> "Watching ${stormSummary.title.lowercase()} around ${stormSummary.dayLabel}."
            snowSummary != null -> "Snow potential starting ${snowSummary.dayLabel}."
            isEnsemble -> "Spread measured across $modelCount GFS ensemble model runs."
            else -> "Derived from lead time, pressure trend, and precipitation chances."
        }
        return headline to reason
    }

    private fun buildDailyNarrative(
        day: DailyForecast,
        level: ForecastCertaintyLevel,
        hazard: PrecipitationHazard,
        isEnsemble: Boolean,
        modelCount: Int,
        tSpreadC: Double,
        pAgreePct: Int,
        pHighMm: Double,
        sAgreePct: Int,
        sHighCm: Double,
        pressureSwing: Double,
    ): Pair<String, String> {
        val headline = when {
            hazard == PrecipitationHazard.SEVERE_STORM -> "Severe storm threat"
            hazard == PrecipitationHazard.THUNDERSTORM -> "Thunderstorm potential"
            hazard == PrecipitationHazard.HEAVY_SNOW -> "Heavy snow possible"
            hazard == PrecipitationHazard.MIX -> "Tricky rain/snow line"
            level == ForecastCertaintyLevel.HIGH -> "Models tightly aligned"
            level == ForecastCertaintyLevel.MODERATE -> "Slight spread between runs"
            level == ForecastCertaintyLevel.LOW -> "Models disagree on details"
            else -> "Wide forecast spread"
        }

        val reasonParts = mutableListOf<String>()
        if (isEnsemble) {
            when {
                hazard == PrecipitationHazard.MIX ->
                    reasonParts += "Rain/snow boundary is sensitive — small temperature shifts flip totals ($sAgreePct% of $modelCount runs show snow)."
                sHighCm >= 0.5 && sAgreePct in 20..80 ->
                    reasonParts += "Only $sAgreePct% of $modelCount model runs agree on snow accumulation."
                pAgreePct in 25..75 && pHighMm >= 0.5 ->
                    reasonParts += "Models are split ($pAgreePct% of $modelCount runs predict rain or precip)."
                pAgreePct > 75 && pHighMm >= 1.0 ->
                    reasonParts += "$pAgreePct% of $modelCount runs bring measurable precipitation; amounts still vary."
                tSpreadC >= 5.0 ->
                    reasonParts += "Temperature guidance spans widely across $modelCount model runs."
                else ->
                    reasonParts += "Tight agreement across $modelCount ensemble runs on temperatures and skies."
            }
        } else {
            when {
                hazard == PrecipitationHazard.SEVERE_STORM || hazard == PrecipitationHazard.THUNDERSTORM ->
                    reasonParts += "Convective storm cells can shift quickly in timing and intensity."
                hazard == PrecipitationHazard.MIX ->
                    reasonParts += "Borderline freezing temperatures make rain vs. snow hard to call."
                day.precipProbabilityMax in 25..75 ->
                    reasonParts += "${day.precipProbabilityMax}% precipitation chance signals uncertainty in shower track."
                pressureSwing >= 8.0 ->
                    reasonParts += "Sharp barometric swing suggests an active moving front."
                day.dayIndex >= 5 ->
                    reasonParts += "Longer-range outlook naturally carries wider uncertainty."
                else ->
                    reasonParts += "Calm pressure pattern supports a dependable forecast."
            }
        }
        return headline to reasonParts.joinToString(" ")
    }

    private fun scoreToLevel(score: Int): ForecastCertaintyLevel = when {
        score >= 76 -> ForecastCertaintyLevel.HIGH
        score >= 58 -> ForecastCertaintyLevel.MODERATE
        score >= 42 -> ForecastCertaintyLevel.LOW
        else -> ForecastCertaintyLevel.UNPREDICTABLE
    }

    private fun percentile(sorted: List<Double>, p: Double): Double {
        if (sorted.isEmpty()) return 0.0
        if (sorted.size == 1) return sorted.first()
        val idx = (p.coerceIn(0.0, 1.0) * (sorted.size - 1))
        val lo = idx.toInt().coerceIn(0, sorted.lastIndex)
        val hi = (lo + 1).coerceIn(0, sorted.lastIndex)
        val frac = idx - lo
        return sorted[lo] + (sorted[hi] - sorted[lo]) * frac
    }
}
