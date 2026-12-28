package com.skylight

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
        setContent {
            SkylightRoot(viewModel = viewModel)
        }
    }
}
