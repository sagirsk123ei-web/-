package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.DanzzyApp
import com.example.ui.theme.DanzzyTheme
import com.example.ui.viewmodel.MainTrackerViewModel

class MainActivity : ComponentActivity() {

    private val danzzyApp: DanzzyApplication
        get() = application as DanzzyApplication

    private val mainViewModel: MainTrackerViewModel by viewModels {
        MainTrackerViewModel.factory(danzzyApp.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            DanzzyTheme {
                DanzzyApp(
                    repository = danzzyApp.repository,
                    mainViewModel = mainViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Automatically re-checks PACKAGE_USAGE_STATS grant state and captures fresh telemetry.
        mainViewModel.refreshPermissionAndSync(showFeedback = false, runDailyBackfill = true)
    }
}
