package com.probablyworks.Akvo.ui.home

import android.Manifest
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Shapes
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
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
import com.probablyworks.Akvo.ui.design.WaterCircularWavyProgressIndicator
import com.probablyworks.Akvo.ui.design.WaterSpacing
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.design.formattedAmountMl
import com.probablyworks.Akvo.ui.design.formattedPercent
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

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
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val colorScheme = MaterialTheme.colorScheme
    val addWaterWithFeedback: (Int) -> Unit = { amount ->
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onAddWater(amount)
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        shapes = Shapes(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.home_title),
                style = MaterialTheme.typography.titleLarge,
            )
            Row {
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = stringResource(R.string.home_history_description),
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.home_settings_description),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WaterSpacing.ExtraLarge),
            ) {
                HydrationProgress(state)
                if (state.addError) {
                    Snackbar(
                        action = {
                            TextButton(onClick = onDismissError) {
                                Text(stringResource(R.string.dismiss))
                            }
                        },
                    ) { Text(stringResource(R.string.add_water_failed)) }
                }
                val suggestedAmount = state.plan.suggestedDoseMl
                SuggestedServingButton(
                    amountMl = suggestedAmount,
                    isAdding = state.isAdding,
                    onClick = { addWaterWithFeedback(suggestedAmount) },
                )
            }
        }
    }
    }
}

@Composable
private fun SuggestedServingButton(
    amountMl: Int,
    isAdding: Boolean,
    onClick: () -> Unit,
) {
    val amount = formattedAmountMl(amountMl)
    val description = stringResource(R.string.home_add_suggested, amount)
    Button(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        if (isAdding) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                imageVector = Icons.Filled.WaterDrop,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(modifier = Modifier.width(WaterSpacing.Medium))
        Text(amount)
    }
}

@Composable
private fun HydrationProgress(state: HomeUiState.Ready) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.visualProgress,
        label = "daily hydration progress",
    )
    val consumed = formattedAmountMl(state.consumedTodayMl)
    val goal = formattedAmountMl(state.settings.dailyGoalMl)
    val percentText = formattedPercent(state.progress)
    val progressDescription = stringResource(
        R.string.progress_accessibility_complete,
        consumed,
        goal,
        percentText,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WaterSpacing.Medium),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 300.dp)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            WaterCircularWavyProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxSize()
                    .semantics {
                        contentDescription = progressDescription
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = state.visualProgress,
                            range = 0f..1f,
                        )
                    },
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WaterSpacing.ExtraSmall),
            ) {
                AnimatedContent(targetState = consumed, label = "consumed amount") { amount ->
                    Text(
                        text = amount,
                        style = MaterialTheme.typography.headlineLarge,
                    )
                }
                Text(
                    text = stringResource(R.string.progress_goal_formatted, goal),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = if (state.consumedTodayMl == 0L) {
                stringResource(R.string.home_first_dose)
            } else if (state.remainingMl > 0) {
                stringResource(
                    R.string.progress_remaining_formatted,
                    formattedAmountMl(state.remainingMl),
                )
            } else {
                stringResource(R.string.home_goal_reached)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
