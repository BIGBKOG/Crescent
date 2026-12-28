package com.example.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.WeatherPreferencesRepository
import com.example.data.WeatherRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first

/**
 * Periodic background worker that polls Open-Meteo for unmuted saved cities,
 * evaluates severe weather thresholds, enforces a per-alert cooldown, and posts notifications.
 */
class SevereWeatherWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = coroutineScope {
        val prefsRepo = WeatherPreferencesRepository(applicationContext)
        val snapshot = prefsRepo.prefsFlow.first()
        val settings = snapshot.alertSettings

        if (!settings.enabled || !SevereWeatherNotifier.hasNotificationPermission(applicationContext)) {
            return@coroutineScope Result.success()
        }

        val watchedCities = snapshot.savedCities.filterNot { it.id in settings.mutedCityIds }
        if (watchedCities.isEmpty()) {
            prefsRepo.saveLastAlertCheck(System.currentTimeMillis(), 0)
            return@coroutineScope Result.success()
        }

        val weatherRepo = WeatherRepository()
        val now = System.currentTimeMillis()
        val cooldowns = prefsRepo.readCooldownMap().toMutableMap()

        val bundles = watchedCities.map { city ->
            async { runCatching { weatherRepo.fetchCityWeather(city) }.getOrNull() }
        }.awaitAll().filterNotNull()

        if (bundles.isEmpty()) {
            return@coroutineScope Result.retry()
        }

        var totalActive = 0
        bundles.forEach { bundle ->
            val cityAlerts = SevereWeatherEvaluator.evaluate(
                bundle = bundle,
                enabledCategories = settings.enabledCategories,
                tempUnit = snapshot.tempUnit,
                speedUnit = snapshot.speedUnit,
                nowMillis = now,
            )
            totalActive += cityAlerts.size

            cityAlerts.forEach { alert ->
                val lastSent = cooldowns[alert.signature] ?: 0L
                if (now - lastSent >= WeatherPreferencesRepository.ALERT_COOLDOWN_MS) {
                    if (SevereWeatherNotifier.postAlert(applicationContext, alert)) {
                        cooldowns[alert.signature] = now
                    }
                }
            }
        }

        prefsRepo.writeCooldownMap(cooldowns)
        prefsRepo.saveLastAlertCheck(now, totalActive)
        Result.success()
    }
}
