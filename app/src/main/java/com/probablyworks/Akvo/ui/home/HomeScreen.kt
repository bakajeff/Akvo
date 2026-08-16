package com.probablyworks.Akvo.ui.home

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.data.reminder.AndroidNotificationPermissionChecker
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import com.probablyworks.Akvo.ui.design.WaterTheme
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun HomeRoute(
    addHydrationEntry: AddHydrationEntry,
    clock: Clock,
    hydrationRepository: HydrationRepository,
    hydrationPlanningEngine: HydrationPlanningEngine,
    settingsRepository: SettingsRepository,
    timeZoneProvider: TimeZoneProvider,
    notificationPermissionChecker: AndroidNotificationPermissionChecker,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeViewModel: HomeViewModel = viewModel {
        HomeViewModel(
            settingsRepository = settingsRepository,
            hydrationRepository = hydrationRepository,
            hydrationPlanningEngine = hydrationPlanningEngine,
            addHydrationEntry = addHydrationEntry,
            clock = clock,
            timeZoneProvider = timeZoneProvider,
        )
    }
    val state by homeViewModel.uiState.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        homeViewModel::onNotificationPermissionResult,
    )
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        homeViewModel.refreshCurrentDay()
        homeViewModel.onNotificationPermissionChecked(notificationPermissionChecker.isGranted())
    }
    HomeScreen(
        state = state,
        onAddWater = homeViewModel::addWater,
        onDismissError = homeViewModel::dismissAddError,
        onSetRemindersEnabled = homeViewModel::setRemindersEnabled,
        onRequestNotificationPermission = {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        onDismissReminderError = homeViewModel::dismissReminderError,
        onOpenHistory = onOpenHistory,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    onAddWater: (Int) -> Unit = {},
    onDismissError: () -> Unit = {},
    onSetRemindersEnabled: (Boolean) -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onDismissReminderError: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        when (state) {
            HomeUiState.Loading -> Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { CircularProgressIndicator() }

            is HomeUiState.Ready -> HomeContent(
                state = state,
                contentPadding = innerPadding,
                onAddWater = onAddWater,
                onDismissError = onDismissError,
                onSetRemindersEnabled = onSetRemindersEnabled,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onDismissReminderError = onDismissReminderError,
                onOpenHistory = onOpenHistory,
                onOpenSettings = onOpenSettings,
            )
        }
    }
}

@Composable
private fun HomeContent(
    state: HomeUiState.Ready,
    contentPadding: PaddingValues,
    onAddWater: (Int) -> Unit,
    onDismissError: () -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onDismissReminderError: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.open_settings))
            }
            TextButton(onClick = onOpenHistory) {
                Text(stringResource(R.string.view_history))
            }
        }
        ProgressCard(state)
        if (state.addError) ErrorCard(onDismissError)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.quick_add_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.isAdding) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(22.dp),
                        strokeWidth = 2.dp,
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                state.quickAmountsMl.forEach { amount ->
                    Button(onClick = { onAddWater(amount) }) {
                        Text(stringResource(R.string.add_water_amount, amount))
                    }
                }
            }
        }
        EntriesCard(state)
        ReminderCard(
            state = state,
            onSetEnabled = onSetRemindersEnabled,
            onRequestPermission = onRequestNotificationPermission,
            onDismissError = onDismissReminderError,
        )
    }
}

@Composable
private fun ReminderCard(
    state: HomeUiState.Ready,
    onSetEnabled: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onDismissError: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.reminders_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.reminders_description),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.settings.notificationsEnabled) {
                Text(
                    text = stringResource(R.string.reminders_enabled),
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                )
            } else if (!state.notificationPermissionGranted) {
                Text(
                    text = stringResource(R.string.reminders_permission_needed),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.reminderError?.let { error ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            when (error) {
                                ReminderUiError.PermissionRequired -> R.string.reminders_permission_needed
                                ReminderUiError.UpdateFailed -> R.string.reminders_update_failed
                            },
                        ),
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onDismissError) {
                        Text(stringResource(R.string.dismiss))
                    }
                }
            }
            Button(
                onClick = {
                    when {
                        state.settings.notificationsEnabled -> onSetEnabled(false)
                        state.notificationPermissionGranted -> onSetEnabled(true)
                        else -> onRequestPermission()
                    }
                },
                enabled = !state.isUpdatingReminders,
            ) {
                if (state.isUpdatingReminders) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        stringResource(
                            if (state.settings.notificationsEnabled) {
                                R.string.reminders_disable
                            } else {
                                R.string.reminders_enable
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressCard(state: HomeUiState.Ready) {
    val percent = (state.progress * 100).roundToInt()
    val progressDescription = stringResource(
        R.string.progress_accessibility,
        state.consumedTodayMl,
        state.settings.dailyGoalMl,
    )
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.today_progress), style = MaterialTheme.typography.titleMedium)
            Text(
                text = stringResource(
                    R.string.progress_amount,
                    state.consumedTodayMl,
                    state.settings.dailyGoalMl,
                ),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.progress_percent, percent),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            LinearProgressIndicator(
                progress = { state.visualProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics {
                        contentDescription = progressDescription
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = state.visualProgress,
                            range = 0f..1f,
                        )
                    },
            )
            Text(
                text = if (state.remainingMl > 0) {
                    stringResource(R.string.progress_remaining, state.remainingMl)
                } else {
                    stringResource(R.string.progress_goal_reached, percent)
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorCard(onDismissError: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.add_water_failed),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = onDismissError) { Text(stringResource(R.string.dismiss)) }
        }
    }
}

@Composable
private fun EntriesCard(state: HomeUiState.Ready) {
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.today_entries),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (state.entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_entries_today),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.entries.asReversed().forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(stringResource(R.string.entry_amount, entry.amountMl))
                        Text(
                            text = entry.consumedAt
                                .atZone(state.zoneId)
                                .format(DateTimeFormatter.ofPattern("HH:mm")),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

private fun previewState(
    consumedMl: Long,
    remindersEnabled: Boolean = false,
    permissionGranted: Boolean = false,
): HomeUiState.Ready {
    val settings = HydrationSettings(
        2400,
        LocalTime.of(7, 0),
        LocalTime.of(23, 0),
        notificationsEnabled = remindersEnabled,
    )
    val entries = if (consumedMl == 0L) emptyList() else listOf(
        HydrationEntry(UUID(0, consumedMl), consumedMl.toInt(), Instant.parse("2026-08-15T12:00:00Z")),
    )
    val progress = consumedMl / 2400f
    return HomeUiState.Ready(
        settings = settings,
        plan = HydrationPlan(
            dailyGoalMl = 2400,
            suggestedDoseMl = 300,
            interval = Duration.ofHours(2),
            reminders = (7..21 step 2).map { HydrationReminder(LocalTime.of(it, 0), 300) },
        ),
        date = LocalDate.of(2026, 8, 15),
        zoneId = ZoneId.of("America/Fortaleza"),
        entries = entries,
        consumedTodayMl = consumedMl,
        remainingMl = (2400L - consumedMl).coerceAtLeast(0),
        progress = progress,
        visualProgress = progress.coerceIn(0f, 1f),
        quickAmountsMl = listOf(150, 300, 500),
        isAdding = false,
        addError = false,
        notificationPermissionGranted = permissionGranted,
        isUpdatingReminders = false,
        reminderError = null,
    )
}

@Preview(name = "Zero progress", showBackground = true)
@Composable private fun ZeroPreview() = WaterTheme { HomeScreen(previewState(0)) }

@Preview(name = "Partial progress", showBackground = true)
@Composable private fun PartialPreview() = WaterTheme { HomeScreen(previewState(900)) }

@Preview(name = "Goal reached", showBackground = true)
@Composable private fun ReachedPreview() = WaterTheme { HomeScreen(previewState(2400)) }

@Preview(name = "Goal exceeded", showBackground = true)
@Composable private fun ExceededPreview() = WaterTheme { HomeScreen(previewState(2800)) }

@Preview(name = "Reminders disabled", showBackground = true)
@Composable private fun RemindersDisabledPreview() = WaterTheme {
    HomeScreen(previewState(900, permissionGranted = true))
}

@Preview(name = "Reminders enabled", showBackground = true)
@Composable private fun RemindersEnabledPreview() = WaterTheme {
    HomeScreen(previewState(900, remindersEnabled = true, permissionGranted = true))
}

@Preview(name = "Reminder permission needed", showBackground = true)
@Composable private fun ReminderPermissionPreview() = WaterTheme {
    HomeScreen(previewState(900, permissionGranted = false))
}
