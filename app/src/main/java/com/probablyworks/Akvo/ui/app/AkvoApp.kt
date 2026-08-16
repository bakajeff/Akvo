package com.probablyworks.Akvo.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.data.reminder.AndroidNotificationPermissionChecker
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import com.probablyworks.Akvo.ui.home.HomeRoute
import com.probablyworks.Akvo.ui.history.HistoryRoute
import com.probablyworks.Akvo.ui.onboarding.OnboardingRoute
import com.probablyworks.Akvo.ui.settings.SettingsRoute

@Composable
fun AkvoApp(
    addHydrationEntry: AddHydrationEntry,
    clock: Clock,
    hydrationRepository: HydrationRepository,
    settingsRepository: SettingsRepository,
    hydrationPlanningEngine: HydrationPlanningEngine,
    timeZoneProvider: TimeZoneProvider,
    notificationPermissionChecker: AndroidNotificationPermissionChecker,
    modifier: Modifier = Modifier,
) {
    val rootViewModel: RootViewModel = viewModel { RootViewModel(settingsRepository) }
    val state by rootViewModel.uiState.collectAsStateWithLifecycle()
    var destination by rememberSaveable { mutableStateOf(AppDestination.Home) }

    BackHandler(enabled = destination == AppDestination.History) {
        destination = AppDestination.Home
    }

    when (state) {
        AppStartUiState.Loading -> AppLoadingScreen(modifier = modifier)
        AppStartUiState.NeedsOnboarding -> OnboardingRoute(
            hydrationPlanningEngine = hydrationPlanningEngine,
            settingsRepository = settingsRepository,
            modifier = modifier,
        )
        is AppStartUiState.Ready -> when (destination) {
            AppDestination.Home -> HomeRoute(
                addHydrationEntry = addHydrationEntry,
                clock = clock,
                hydrationRepository = hydrationRepository,
                hydrationPlanningEngine = hydrationPlanningEngine,
                settingsRepository = settingsRepository,
                timeZoneProvider = timeZoneProvider,
                notificationPermissionChecker = notificationPermissionChecker,
                onOpenHistory = { destination = AppDestination.History },
                onOpenSettings = { destination = AppDestination.Settings },
                modifier = modifier,
            )
            AppDestination.History -> HistoryRoute(
                hydrationRepository = hydrationRepository,
                clock = clock,
                timeZoneProvider = timeZoneProvider,
                onBack = { destination = AppDestination.Home },
                modifier = modifier,
            )
            AppDestination.Settings -> SettingsRoute(
                settingsRepository = settingsRepository,
                hydrationPlanningEngine = hydrationPlanningEngine,
                notificationPermissionChecker = notificationPermissionChecker,
                onBack = { destination = AppDestination.Home },
                modifier = modifier,
            )
        }
    }
}

private enum class AppDestination {
    Home,
    History,
    Settings,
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
