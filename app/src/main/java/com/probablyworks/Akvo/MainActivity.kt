package com.probablyworks.Akvo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.onboarding.OnboardingRoute
import com.probablyworks.Akvo.ui.onboarding.OnboardingViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as AkvoApplication).appContainer
        val onboardingViewModelFactory = OnboardingViewModelFactory(
            hydrationPlanningEngine = appContainer.hydrationPlanningEngine,
        )
        setContent {
            WaterTheme {
                OnboardingRoute(viewModelFactory = onboardingViewModelFactory)
            }
        }
    }
}
