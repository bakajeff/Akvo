package com.probablyworks.Akvo.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.ui.design.WaterTheme
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun HomeRoute(
    hydrationPlanningEngine: HydrationPlanningEngine,
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
) {
    val homeViewModel: HomeViewModel = viewModel {
        HomeViewModel(settingsRepository, hydrationPlanningEngine)
    }
    val state by homeViewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(state = state, modifier = modifier)
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        when (state) {
            HomeUiState.Loading -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator()
            }
            is HomeUiState.Ready -> HomeContent(
                state = state,
                contentPadding = innerPadding,
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Ready,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HomeValue(
                    label = stringResource(R.string.daily_goal_section_title),
                    value = stringResource(R.string.daily_goal_value, state.settings.dailyGoalMl),
                )
                HomeValue(
                    label = stringResource(R.string.routine_section_title),
                    value = stringResource(
                        R.string.routine_value,
                        state.settings.routineStart.format(TimeFormatter),
                        state.settings.routineEnd.format(TimeFormatter),
                    ),
                )
                HomeValue(
                    label = stringResource(R.string.suggested_plan_title),
                    value = stringResource(R.string.suggested_dose, state.plan.suggestedDoseMl),
                )
                Text(
                    text = pluralStringResource(
                        R.plurals.dose_count,
                        state.plan.doseCount,
                        state.plan.doseCount,
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Text(
            text = stringResource(R.string.home_placeholder_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HomeValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.titleLarge)
    }
}

private val TimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Preview(name = "Configured home", showBackground = true)
@Composable
private fun ConfiguredHomePreview() {
    WaterTheme {
        HomeScreen(state = previewHomeState())
    }
}

@Preview(name = "Home loading", showBackground = true)
@Composable
private fun LoadingHomePreview() {
    WaterTheme {
        HomeScreen(state = HomeUiState.Loading)
    }
}

private fun previewHomeState(): HomeUiState.Ready {
    val settings = HydrationSettings(2400, LocalTime.of(7, 0), LocalTime.of(23, 0))
    return HomeUiState.Ready(
        settings = settings,
        plan = HydrationPlan(
            dailyGoalMl = 2400,
            suggestedDoseMl = 300,
            interval = Duration.ofHours(2),
            reminders = (7..21 step 2).map {
                HydrationReminder(LocalTime.of(it, 0), 300)
            },
        ),
    )
}
