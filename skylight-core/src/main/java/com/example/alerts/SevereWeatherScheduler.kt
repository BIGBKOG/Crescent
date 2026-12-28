package com.example.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object SevereWeatherScheduler {

    private const val PERIODIC_WORK_NAME = "skylight_severe_weather_periodic"
    private const val IMMEDIATE_WORK_NAME = "skylight_severe_weather_immediate"

    private val networkConstraints: Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun syncSchedule(context: Context, enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (enabled && SevereWeatherNotifier.hasNotificationPermission(context)) {
            SevereWeatherNotifier.ensureChannel(context)
            val request = PeriodicWorkRequestBuilder<SevereWeatherWorker>(
                repeatInterval = 30,
                repeatIntervalTimeUnit = TimeUnit.MINUTES,
            )
                .setConstraints(networkConstraints)
                .build()

            workManager.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
        } else {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
        }
    }

    fun triggerImmediateCheck(context: Context) {
        if (!SevereWeatherNotifier.hasNotificationPermission(context)) return
        SevereWeatherNotifier.ensureChannel(context)
        val request = OneTimeWorkRequestBuilder<SevereWeatherWorker>()
            .setConstraints(networkConstraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
