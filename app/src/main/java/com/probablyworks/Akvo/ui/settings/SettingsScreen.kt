package com.probablyworks.Akvo.ui.settings

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.data.reminder.AndroidNotificationPermissionChecker
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.design.WaterTimePickerDialog
import com.probablyworks.Akvo.ui.onboarding.DailyGoalCard
import com.probablyworks.Akvo.ui.onboarding.PlanPreview
import com.probablyworks.Akvo.ui.onboarding.RoutineCard
import java.time.Duration
import java.time.LocalTime

@Composable
fun SettingsRoute(
    settingsRepository: SettingsRepository,
    hydrationPlanningEngine: HydrationPlanningEngine,
    notificationPermissionChecker: AndroidNotificationPermissionChecker,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settingsViewModel: SettingsViewModel = viewModel {
        SettingsViewModel(settingsRepository, hydrationPlanningEngine)
    }
    val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
        settingsViewModel::onNotificationPermissionResult,
    )
    val requestBack = {
        if (settingsViewModel.requestBack()) onBack()
    }

    BackHandler(onBack = requestBack)
    LaunchedEffect((state as? SettingsUiState.Ready)?.requiresNotificationPermission) {
        if ((state as? SettingsUiState.Ready)?.requiresNotificationPermission == true) {
            settingsViewModel.onPermissionRequestStarted()
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    SettingsScreen(
        state = state,
        modifier = modifier,
        onBack = requestBack,
        onDailyGoalChanged = settingsViewModel::onDailyGoalChanged,
        onRoutineStartChanged = settingsViewModel::onRoutineStartChanged,
        onRoutineEndChanged = settingsViewModel::onRoutineEndChanged,
        onNotificationsEnabledChanged = settingsViewModel::onNotificationsEnabledChanged,
        onSave = {
            settingsViewModel.onSaveRequested(notificationPermissionChecker.isGranted())
        },
        onContinueEditing = settingsViewModel::continueEditing,
        onDiscard = {
            settingsViewModel.discardChanges()
            onBack()
        },
        onDismissFeedback = settingsViewModel::dismissFeedback,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onDailyGoalChanged: (String) -> Unit = {},
    onRoutineStartChanged: (LocalTime) -> Unit = {},
    onRoutineEndChanged: (LocalTime) -> Unit = {},
    onNotificationsEnabledChanged: (Boolean) -> Unit = {},
    onSave: () -> Unit = {},
    onContinueEditing: () -> Unit = {},
    onDiscard: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
) {
    var timeFieldBeingEdited by remember { mutableStateOf<TimeField?>(null) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.settings_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        when (state) {
            SettingsUiState.Loading -> CenteredMessage(
                text = stringResource(R.string.settings_loading),
                contentPadding = innerPadding,
                showProgress = true,
            )
            SettingsUiState.LoadFailed -> CenteredMessage(
                text = stringResource(R.string.settings_load_failed),
                contentPadding = innerPadding,
                showProgress = false,
            )
            is SettingsUiState.Ready -> SettingsContent(
                state = state,
                contentPadding = innerPadding,
                onDailyGoalChanged = onDailyGoalChanged,
                onEditStart = { timeFieldBeingEdited = TimeField.Start },
                onEditEnd = { timeFieldBeingEdited = TimeField.End },
                onNotificationsEnabledChanged = onNotificationsEnabledChanged,
                onSave = onSave,
                onDismissFeedback = onDismissFeedback,
            )
        }
    }

    val readyState = state as? SettingsUiState.Ready
    if (readyState?.showDiscardDialog == true) {
        AlertDialog(
            onDismissRequest = onContinueEditing,
            title = { Text(stringResource(R.string.settings_discard_title)) },
            text = { Text(stringResource(R.string.settings_discard_message)) },
            confirmButton = {
                Button(onClick = onDiscard) {
                    Text(stringResource(R.string.settings_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = onContinueEditing) {
                    Text(stringResource(R.string.settings_continue_editing))
                }
            },
        )
    }

    if (readyState != null) {
        timeFieldBeingEdited?.let { field ->
            val isStart = field == TimeField.Start
            WaterTimePickerDialog(
                title = stringResource(if (isStart) R.string.routine_start else R.string.routine_end),
                initialTime = if (isStart) readyState.routineStart else readyState.routineEnd,
                confirmLabel = stringResource(R.string.time_picker_confirm),
                dismissLabel = stringResource(R.string.time_picker_cancel),
                onConfirm = { selectedTime ->
                    if (isStart) {
                        onRoutineStartChanged(selectedTime)
                    } else {
                        onRoutineEndChanged(selectedTime)
                    }
                    timeFieldBeingEdited = null
                },
                onDismiss = { timeFieldBeingEdited = null },
            )
        }
    }
}

@Composable
private fun SettingsContent(
    state: SettingsUiState.Ready,
    contentPadding: PaddingValues,
    onDailyGoalChanged: (String) -> Unit,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    onNotificationsEnabledChanged: (Boolean) -> Unit,
    onSave: () -> Unit,
    onDismissFeedback: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 24.dp,
            top = contentPadding.calculateTopPadding() + 20.dp,
            end = 24.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            DailyGoalCard(
                value = state.dailyGoalInput,
                isError = state.validation == SettingsValidation.InvalidDailyGoal,
                enabled = !state.isSaving,
                onValueChanged = onDailyGoalChanged,
            )
        }
        item {
            RoutineCard(
                start = state.routineStart,
                end = state.routineEnd,
                enabled = !state.isSaving,
                onEditStart = onEditStart,
                onEditEnd = onEditEnd,
            )
        }
        item {
            ReminderPreferenceCard(
                enabled = state.notificationsEnabled,
                controlsEnabled = !state.isSaving,
                onEnabledChanged = onNotificationsEnabledChanged,
            )
        }
        state.validation?.let { validation ->
            item { SettingsValidationCard(validation) }
        }
        state.feedback?.let { feedback ->
            item { SettingsFeedbackCard(feedback, onDismissFeedback) }
        }
        state.plan?.let { plan ->
            item { PlanPreview(plan) }
        }
        if (state.hasUnsavedChanges) {
            item {
                Text(
                    text = stringResource(R.string.settings_unsaved_changes),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        item {
            Button(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 16.dp),
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(end = 12.dp),
                        strokeWidth = 2.dp,
                    )
                    Text(stringResource(R.string.saving_settings))
                } else {
                    Text(stringResource(R.string.settings_save))
                }
            }
        }
    }
}

@Composable
private fun ReminderPreferenceCard(
    enabled: Boolean,
    controlsEnabled: Boolean,
    onEnabledChanged: (Boolean) -> Unit,
) {
    val description = stringResource(R.string.settings_reminders_switch_description)
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.reminders_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = stringResource(R.string.settings_reminders_description),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onEnabledChanged,
                enabled = controlsEnabled,
                modifier = Modifier.semantics { contentDescription = description },
            )
        }
    }
}

@Composable
private fun SettingsValidationCard(validation: SettingsValidation) {
    val text = when (validation) {
        SettingsValidation.InvalidDailyGoal -> stringResource(R.string.validation_invalid_goal)
        SettingsValidation.InvalidRoutine -> stringResource(R.string.validation_invalid_routine)
    }
    MessageCard(text = text, isError = true)
}

@Composable
private fun SettingsFeedbackCard(
    feedback: SettingsFeedback,
    onDismiss: () -> Unit,
) {
    val text = when (feedback) {
        SettingsFeedback.Saved -> stringResource(R.string.settings_saved)
        SettingsFeedback.SaveFailed -> stringResource(R.string.settings_save_failed)
        SettingsFeedback.RemindersUpdateFailed -> stringResource(R.string.settings_reminders_update_failed)
        SettingsFeedback.NotificationPermissionRequired ->
            stringResource(R.string.settings_permission_required)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (feedback == SettingsFeedback.Saved) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = text, modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dismiss))
            }
        }
    }
}

@Composable
private fun MessageCard(text: String, isError: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
        ),
    ) {
        Text(text = text, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun CenteredMessage(
    text: String,
    contentPadding: PaddingValues,
    showProgress: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (showProgress) CircularProgressIndicator()
        Text(text = text)
    }
}

private enum class TimeField { Start, End }

private fun previewState(
    goal: String = "2400",
    start: LocalTime = LocalTime.of(7, 0),
    end: LocalTime = LocalTime.of(23, 0),
    reminders: Boolean = true,
    unsaved: Boolean = false,
    saving: Boolean = false,
    validation: SettingsValidation? = null,
    feedback: SettingsFeedback? = null,
) = SettingsUiState.Ready(
    dailyGoalInput = goal,
    routineStart = start,
    routineEnd = end,
    notificationsEnabled = reminders,
    plan = if (validation == null) PreviewPlan else null,
    hasUnsavedChanges = unsaved,
    isSaving = saving,
    validation = validation,
    feedback = feedback,
    requiresNotificationPermission = false,
    showDiscardDialog = false,
)

private val PreviewPlan = HydrationPlan(
    dailyGoalMl = 2400,
    suggestedDoseMl = 300,
    interval = Duration.ofHours(2),
    reminders = (7..21 step 2).map { HydrationReminder(LocalTime.of(it, 0), 300) },
)

@Preview(name = "Settings loaded", showBackground = true)
@Composable private fun LoadedSettingsPreview() = WaterTheme { SettingsScreen(previewState()) }

@Preview(name = "Settings modified", showBackground = true)
@Composable private fun ModifiedSettingsPreview() = WaterTheme {
    SettingsScreen(previewState(goal = "2600", unsaved = true))
}

@Preview(name = "Settings invalid", showBackground = true)
@Composable private fun InvalidSettingsPreview() = WaterTheme {
    SettingsScreen(previewState(goal = "", unsaved = true, validation = SettingsValidation.InvalidDailyGoal))
}

@Preview(name = "Settings saving", showBackground = true)
@Composable private fun SavingSettingsPreview() = WaterTheme {
    SettingsScreen(previewState(unsaved = true, saving = true))
}

@Preview(name = "Settings error", showBackground = true)
@Composable private fun ErrorSettingsPreview() = WaterTheme {
    SettingsScreen(previewState(unsaved = true, feedback = SettingsFeedback.SaveFailed))
}

@Preview(name = "Reminders disabled", showBackground = true)
@Composable private fun RemindersDisabledSettingsPreview() = WaterTheme {
    SettingsScreen(previewState(reminders = false))
}
