package com.skylight.core

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.CitiesSearchSheet
import com.example.ui.screens.WeatherAlertsSheet
import com.example.ui.screens.WeatherDayDetailSheet
import com.example.ui.screens.WeatherHomeScreen
import com.example.ui.screens.WeatherMetricDetailSheet
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.SkylightTheme
import com.example.viewmodel.WeatherViewModel

/**
 * Shared root composable for Skylight Weather.
 * Used directly by the standalone :skylight app and optionally by Crescent's embedded fallback.
 */
@Composable
fun SkylightRoot(viewModel: WeatherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onLocationPermissionResult(granted)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onNotificationPermissionResult(granted)
    }

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }

    SkylightTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            WeatherHomeScreen(
                state = state,
                onSelectCityIndex = viewModel::selectCityIndex,
                onRefresh = viewModel::refreshAllCities,
                onOpenCities = { viewModel.openCityList(true) },
                onOpenAlerts = { viewModel.openAlertsSheet(true) },
                onToggleUnit = viewModel::toggleTemperatureUnit,
                onDayClick = viewModel::openDayDetail,
                onMetricClick = viewModel::openMetricDetail,
                onSelectEnsembleModel = viewModel::selectEnsembleModel,
            )

            AnimatedVisibility(
                visible = state.selectedDayIndex != null && state.activeBundle != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
            ) {
                val bundle = state.activeBundle
                val dayIdx = state.selectedDayIndex
                if (bundle != null && dayIdx != null) {
                    WeatherDayDetailSheet(
                        bundle = bundle,
                        selectedDayIndex = dayIdx,
                        selectedMetric = state.selectedDayMetric,
                        tempUnit = state.tempUnit,
                        speedUnit = state.speedUnit,
                        onSelectDay = viewModel::selectDayInSheet,
                        onSelectMetric = viewModel::selectDayChartMetric,
                        onClose = viewModel::closeDayDetail,
                    )
                }
            }

            AnimatedVisibility(
                visible = state.selectedMetricDetail != null && state.activeBundle != null,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
            ) {
                val bundle = state.activeBundle
                val metric = state.selectedMetricDetail
                if (bundle != null && metric != null) {
                    WeatherMetricDetailSheet(
                        bundle = bundle,
                        metricType = metric,
                        tempUnit = state.tempUnit,
                        speedUnit = state.speedUnit,
                        selectedEnsembleModel = state.selectedEnsembleModel,
                        isLoadingEnsembleModel = state.isLoadingEnsembleModel,
                        selectedCertaintyFilter = state.selectedCertaintyFilter,
                        onSelectEnsembleModel = viewModel::selectEnsembleModel,
                        onSelectCertaintyFilter = viewModel::selectCertaintyFilter,
                        onClose = viewModel::closeMetricDetail,
                    )
                }
            }

            AnimatedVisibility(
                visible = state.isCityListOpen,
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut() + slideOutVertically { it / 4 },
            ) {
                CitiesSearchSheet(
                    state = state,
                    onSearchQueryChange = viewModel::updateCitySearchQuery,
                    onSelectCityIndex = viewModel::selectCityIndex,
                    onAddOrSelectCity = viewModel::addOrSelectCity,
                    onRemoveCity = viewModel::removeCity,
                    onUseCurrentLocation = {
                        if (viewModel.checkCoarseLocationPermission()) {
                            viewModel.refreshCurrentDeviceLocationCity(silent = false)
                            viewModel.openCityList(false)
                        } else {
                            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                        }
                    },
                    onToggleUnit = viewModel::toggleTemperatureUnit,
                    onClose = { viewModel.openCityList(false) },
                )
            }

            AnimatedVisibility(
                visible = state.isAlertsSheetOpen,
                enter = fadeIn() + slideInVertically { it / 4 },
                exit = fadeOut() + slideOutVertically { it / 4 },
            ) {
                WeatherAlertsSheet(
                    state = state,
                    onToggleAlertsEnabled = viewModel::setAlertsEnabled,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.refreshNotificationPermission()
                            viewModel.showToast("Enable notifications for Skylight in system settings")
                        }
                    },
                    onToggleCityAlert = viewModel::toggleCityAlertMuted,
                    onToggleCategory = viewModel::toggleAlertCategory,
                    onSelectAlertCity = viewModel::selectCityById,
                    onCheckNow = viewModel::checkAlertsNow,
                    onSendTestAlert = viewModel::sendTestAlertNotification,
                    onClose = { viewModel.openAlertsSheet(false) },
                )
            }

            AnimatedVisibility(
                visible = state.toastMessage != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp),
            ) {
                state.toastMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF10203C).copy(alpha = 0.92f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge.copy(color = OnSkyPrimary),
                        )
                    }
                }
            }
        }
    }
}
