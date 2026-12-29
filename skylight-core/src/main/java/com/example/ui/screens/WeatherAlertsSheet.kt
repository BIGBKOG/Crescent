package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.update.GitHubUpdateCard
import com.example.update.UpdateChannel
import com.example.model.SevereAlertCategory
import com.example.model.SevereAlertSeverity
import com.example.model.SevereWeatherAlert
import com.example.model.WeatherUiState
import com.example.ui.components.WeatherGlassCard
import com.example.ui.theme.OnSkyMuted
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.OnSkySecondary
import com.example.ui.theme.RainBlue
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.ThermalCoral
import com.example.ui.theme.ThermalGreen
import com.example.ui.theme.ThermalOrange
import com.skylight.core.R
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeatherAlertsSheet(
    state: WeatherUiState,
    onToggleAlertsEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleCityAlert: (String) -> Unit,
    onToggleCategory: (SevereAlertCategory) -> Unit,
    onSelectAlertCity: (String) -> Unit,
    onCheckNow: () -> Unit,
    onSendTestAlert: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler { onClose() }
    val settings = state.alertSettings
    val allActiveAlerts = state.activeCityAlerts.values
        .flatten()
        .sortedByDescending { it.severity.rank }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF071124).copy(alpha = 0.56f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        WeatherGlassCard(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("weather_alerts_sheet"),
            cornerRadius = 32.dp,
            containerColor = Color(0xFF10203C).copy(alpha = 0.84f),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (allActiveAlerts.isNotEmpty()) ThermalOrange else RainBlue,
                        )
                        Text(
                            text = stringResource(R.string.severe_weather_alerts),
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("alerts_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close alerts",
                            tint = OnSkyPrimary,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Notification Permission Prompt (Android 13+ or disabled)
                    if (!state.hasNotificationPermission) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .background(ThermalOrange.copy(alpha = 0.16f))
                                .border(0.8.dp, ThermalOrange.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = ThermalOrange,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notifications are off",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = OnSkyPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                Text(
                                    text = stringResource(R.string.notifications_permission_needed),
                                    style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                                )
                            }
                            Button(
                                onClick = onRequestNotificationPermission,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("alerts_request_permission_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = ThermalOrange),
                            ) {
                                Text("Allow", color = Color(0xFF1A0D00), fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Master Background Alerts Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Background Alerts",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = OnSkyPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            val statusText = if (settings.lastCheckedMillis > 0L) {
                                val timeStr = DateFormat.getTimeInstance(DateFormat.SHORT)
                                    .format(Date(settings.lastCheckedMillis))
                                "Checks every 30 min · Last checked $timeStr"
                            } else {
                                "Checks saved cities every 30 minutes"
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
                            )
                        }
                        Switch(
                            checked = settings.enabled && state.hasNotificationPermission,
                            onCheckedChange = { checked ->
                                if (checked && !state.hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                }
                                onToggleAlertsEnabled(checked)
                            },
                            modifier = Modifier.testTag("alerts_master_switch"),
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = RainBlue,
                                checkedThumbColor = Color.White,
                            ),
                        )
                    }

                    // Quick Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onCheckNow,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("alerts_check_now_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = RainBlue),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = Color(0xFF06162E),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.check_alerts_now),
                                color = Color(0xFF06162E),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (!state.hasNotificationPermission) {
                                    onRequestNotificationPermission()
                                } else {
                                    onSendTestAlert()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("alerts_send_test_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.send_test_alert),
                                color = OnSkyPrimary,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Active Alerts
                    SectionLabel("Active Warnings (${allActiveAlerts.size})")
                    if (allActiveAlerts.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(ThermalGreen.copy(alpha = 0.12f))
                                .border(0.8.dp, ThermalGreen.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ThermalGreen,
                            )
                            Text(
                                text = "All clear across your saved cities right now.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = OnSkyPrimary),
                            )
                        }
                    } else {
                        allActiveAlerts.forEach { alert ->
                            ActiveAlertCard(
                                alert = alert,
                                onClick = { onSelectAlertCity(alert.cityId) },
                            )
                        }
                    }

                    // Alert Categories
                    SectionLabel("Alert Types")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SevereAlertCategory.entries.forEach { category ->
                            val selected = category in settings.enabledCategories
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) RainBlue.copy(alpha = 0.28f)
                                        else Color.White.copy(alpha = 0.06f)
                                    )
                                    .border(
                                        width = 0.8.dp,
                                        color = if (selected) RainBlue.copy(alpha = 0.72f)
                                        else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onToggleCategory(category) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("alerts_category_${category.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected) OnSkyPrimary else OnSkyMuted,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                )
                            }
                        }
                    }

                    // Per-city monitoring switches
                    SectionLabel("Location Cities")
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.savedCities.forEach { city ->
                            val enabledForCity = city.id !in settings.mutedCityIds
                            val cityAlertCount = state.activeCityAlerts[city.id]?.size ?: 0
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.07f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                ) {
                                    if (city.isCurrentLocation) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = "Current location",
                                            tint = RainBlue,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = OnSkyPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val sub = if (cityAlertCount > 0) {
                                            "$cityAlertCount active ${if (cityAlertCount == 1) "alert" else "alerts"}"
                                        } else {
                                            city.subtitle.ifBlank { "Saved city" }
                                        }
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = if (cityAlertCount > 0) ThermalOrange else OnSkyMuted,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Switch(
                                    checked = enabledForCity,
                                    onCheckedChange = { onToggleCityAlert(city.id) },
                                    modifier = Modifier.testTag("alerts_city_switch_${city.id}"),
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = RainBlue,
                                        checkedThumbColor = Color.White,
                                    ),
                                )
                            }
                        }
                    }

                    // GitHub App Updates
                    SectionLabel("App Updates")
                    val context = LocalContext.current
                    val updateChannel = if (context.packageName == "com.aistudio.skylight.wxapp") {
                        UpdateChannel.SKYLIGHT
                    } else {
                        UpdateChannel.CRESCENT
                    }
                    GitHubUpdateCard(channel = updateChannel)

                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(
            color = OnSkyMuted,
            fontWeight = FontWeight.Bold,
        ),
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ActiveAlertCard(
    alert: SevereWeatherAlert,
    onClick: () -> Unit,
) {
    val accent = when (alert.severity) {
        SevereAlertSeverity.EXTREME -> ThermalCoral
        SevereAlertSeverity.WARNING -> ThermalOrange
        SevereAlertSeverity.ADVISORY -> SolarAmber
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(0.9.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("active_alert_card_${alert.signature}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = alert.severity.label,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = alert.severity.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = "· ${alert.category.label}",
                    style = MaterialTheme.typography.labelSmall.copy(color = OnSkyMuted),
                )
            }
            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = OnSkyPrimary,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall.copy(color = OnSkySecondary),
            )
        }
    }
}
