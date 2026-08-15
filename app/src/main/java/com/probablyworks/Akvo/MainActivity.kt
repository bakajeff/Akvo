package com.probablyworks.Akvo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.probablyworks.Akvo.ui.app.AkvoApp
import com.probablyworks.Akvo.ui.design.WaterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as AkvoApplication).appContainer
        setContent {
            WaterTheme {
                AkvoApp(
                    addHydrationEntry = appContainer.addHydrationEntry,
                    clock = appContainer.clock,
                    hydrationRepository = appContainer.hydrationRepository,
                    settingsRepository = appContainer.settingsRepository,
                    hydrationPlanningEngine = appContainer.hydrationPlanningEngine,
                    timeZoneProvider = appContainer.timeZoneProvider,
                    notificationPermissionChecker = appContainer.notificationPermissionChecker,
                )
            }
        }
    }
}
