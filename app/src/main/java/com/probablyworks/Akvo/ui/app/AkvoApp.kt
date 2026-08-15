package com.probablyworks.Akvo.ui.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.ui.home.HomeRoute
import com.probablyworks.Akvo.ui.onboarding.OnboardingRoute

@Composable
fun AkvoApp(
    settingsRepository: SettingsRepository,
    hydrationPlanningEngine: HydrationPlanningEngine,
    modifier: Modifier = Modifier,
) {
    val rootViewModel: RootViewModel = viewModel { RootViewModel(settingsRepository) }
    val state by rootViewModel.uiState.collectAsStateWithLifecycle()

    when (state) {
        AppStartUiState.Loading -> AppLoadingScreen(modifier = modifier)
        AppStartUiState.NeedsOnboarding -> OnboardingRoute(
            hydrationPlanningEngine = hydrationPlanningEngine,
            settingsRepository = settingsRepository,
            modifier = modifier,
        )
        is AppStartUiState.Ready -> HomeRoute(
            hydrationPlanningEngine = hydrationPlanningEngine,
            settingsRepository = settingsRepository,
            modifier = modifier,
        )
    }
}

@Composable
private fun AppLoadingScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Text(text = stringResource(R.string.loading_settings))
    }
}
