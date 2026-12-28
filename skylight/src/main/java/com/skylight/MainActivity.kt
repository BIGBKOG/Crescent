package com.skylight

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.alerts.SevereWeatherNotifier
import com.example.viewmodel.WeatherViewModel
import com.skylight.core.SkylightRoot

/**
 * Standalone entry point for Skylight Weather.
 * Runs independently on any Android device with no dependency on Crescent Launcher.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: WeatherViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleAlertIntent(intent)
        setContent {
            SkylightRoot(viewModel = viewModel)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAlertIntent(intent)
    }

    private fun handleAlertIntent(intent: Intent?) {
        val cityId = intent?.getStringExtra(SevereWeatherNotifier.EXTRA_ALERT_CITY_ID) ?: return
        viewModel.selectCityById(cityId)
    }
}
