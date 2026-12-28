package com.example.alerts

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.model.SevereAlertSeverity
import com.example.model.SevereWeatherAlert
import com.skylight.core.R

object SevereWeatherNotifier {

    const val CHANNEL_ID = "skylight_severe_weather"
    const val EXTRA_ALERT_CITY_ID = "extra_skylight_alert_city_id"

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.alert_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.alert_channel_description)
                enableVibration(true)
                enableLights(true)
                lightColor = Color.rgb(255, 110, 74)
            }
            manager.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    fun postAlert(context: Context, alert: SevereWeatherAlert): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val accentColor = when (alert.severity) {
            SevereAlertSeverity.EXTREME -> Color.rgb(255, 76, 82)
            SevereAlertSeverity.WARNING -> Color.rgb(255, 146, 72)
            SevereAlertSeverity.ADVISORY -> Color.rgb(255, 202, 69)
        }

        val tapIntent = buildOpenCityIntent(context, alert.cityId)
        val notificationId = alert.signature.hashCode() and 0x7FFFFFFF
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_weather_alert)
            .setColor(accentColor)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setSubText(alert.severity.label)
            .setPriority(
                if (alert.severity == SevereAlertSeverity.ADVISORY) {
                    NotificationCompat.PRIORITY_DEFAULT
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * Resolves the Skylight Activity inside whichever host app is running:
     * standalone Skylight (`com.skylight.MainActivity`) or bundled Crescent (`com.example.SkylightActivity`).
     */
    private fun buildOpenCityIntent(context: Context, cityId: String): Intent {
        val standalone = ComponentName(context.packageName, "com.skylight.MainActivity")
        val bundled = ComponentName(context.packageName, "com.example.SkylightActivity")
        val pm = context.packageManager

        val target = when {
            runCatching { pm.getActivityInfo(standalone, 0) }.isSuccess -> standalone
            runCatching { pm.getActivityInfo(bundled, 0) }.isSuccess -> bundled
            else -> null
        }

        val intent = if (target != null) {
            Intent().setComponent(target)
        } else {
            pm.getLaunchIntentForPackage(context.packageName) ?: Intent()
        }

        return intent.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ALERT_CITY_ID, cityId)
        }
    }
}
