package com.bapanghosh.horizonplanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bapanghosh.horizonplanner.ui.HomeScreen
import com.bapanghosh.horizonplanner.ui.PlannerViewModel
import com.bapanghosh.horizonplanner.ui.SettingsScreen
import com.bapanghosh.horizonplanner.ui.theme.HorizonTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: PlannerViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            HorizonTheme(settings.theme) {
                var screen by rememberSaveable { mutableStateOf("home") }
                BackHandler(enabled = screen != "home") { screen = "home" }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (screen == "settings") {
                        SettingsScreen(vm) { screen = "home" }
                    } else {
                        HomeScreen(vm) { screen = "settings" }
                    }
                }
            }
        }
    }
}
