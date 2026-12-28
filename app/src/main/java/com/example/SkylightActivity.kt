package com.example

import android.Manifest
import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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
import com.example.ui.screens.WeatherDayDetailSheet
import com.example.ui.screens.WeatherHomeScreen
import com.example.ui.screens.WeatherMetricDetailSheet
import com.example.ui.theme.OnSkyPrimary
import com.example.ui.theme.SkylightTheme
import com.example.viewmodel.WeatherViewModel

/**
 * Private embedded Skylight weather activity.
 * Declared with android:exported="false" so it is ONLY reachable from inside Crescent Launcher.
 */
class SkylightActivity : ComponentActivity() {

    private val viewModel: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SkylightRoot(viewModel = viewModel)
        }
    }
}

@Composable
private fun SkylightRoot(viewModel: WeatherViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onLocationPermissionResult(granted)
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
                onToggleUnit = viewModel::toggleTemperatureUnit,
                onDayClick = viewModel::openDayDetail,
                onMetricClick = viewModel::openMetricDetail,
            )

            // Pure In-App 10-Day Detailed Forecast Sheet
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

            // Pure In-App Condition Metric Breakdown Sheet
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
                        onClose = viewModel::closeMetricDetail,
                    )
                }
            }

            // Saved Cities & Live City Search Sheet (supports "Town, ST" and "Town ST")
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

            // Subtle Status Toast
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
