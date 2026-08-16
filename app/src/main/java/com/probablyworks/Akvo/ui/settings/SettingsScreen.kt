package com.probablyworks.Akvo.ui.settings

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Shapes
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Typography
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import com.probablyworks.Akvo.ui.design.formattedAmountMl
import com.probablyworks.Akvo.ui.design.formattedInterval
import com.probablyworks.Akvo.ui.design.formattedTime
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
    var isDailyGoalEditorOpen by remember { mutableStateOf(false) }
    var dailyGoalDraft by remember { mutableStateOf("") }
    val colorScheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val readyState = state as? SettingsUiState.Ready
    val loadFailedMessage = if (state is SettingsUiState.LoadFailed) {
        stringResource(R.string.settings_load_failed)
    } else {
        null
    }
    val validation = readyState?.validation
    val feedback = readyState?.feedback
    val validationSnackbarMessage = if (validation != null) validationMessageFor(validation) else null
    val feedbackSnackbarMessage = if (feedback != null) feedbackMessageFor(feedback) else null

    LaunchedEffect(loadFailedMessage) {
        if (loadFailedMessage != null) {
            snackbarHostState.showSnackbar(loadFailedMessage)
        }
    }
    LaunchedEffect(validationSnackbarMessage) {
        if (validationSnackbarMessage != null) {
            snackbarHostState.showSnackbar(validationSnackbarMessage)
        }
    }
    LaunchedEffect(feedbackSnackbarMessage) {
        if (feedbackSnackbarMessage != null) {
            snackbarHostState.showSnackbar(feedbackSnackbarMessage)
            onDismissFeedback()
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        shapes = Shapes(),
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.settings_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back_description),
                            )
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            when (state) {
                SettingsUiState.Loading -> CenteredMessage(
                    text = stringResource(R.string.settings_loading),
                    contentPadding = innerPadding,
                )
                SettingsUiState.LoadFailed -> Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                )
                is SettingsUiState.Ready -> SettingsContent(
                    state = state,
                    contentPadding = innerPadding,
                    onEditDailyGoal = {
                        dailyGoalDraft = state.dailyGoalInput
                        isDailyGoalEditorOpen = true
                    },
                    onEditStart = { timeFieldBeingEdited = TimeField.Start },
                    onEditEnd = { timeFieldBeingEdited = TimeField.End },
                    onNotificationsEnabledChanged = onNotificationsEnabledChanged,
                    onSave = onSave,
                )
            }
        }
    }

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
        if (isDailyGoalEditorOpen) {
            AlertDialog(
                onDismissRequest = { isDailyGoalEditorOpen = false },
                title = { Text(stringResource(R.string.daily_goal_section_title)) },
                text = {
                    OutlinedTextField(
                        value = dailyGoalDraft,
                        onValueChange = { dailyGoalDraft = it },
                        label = { Text(stringResource(R.string.daily_goal_label)) },
                        suffix = { Text(stringResource(R.string.daily_goal_suffix)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDailyGoalChanged(dailyGoalDraft)
                            isDailyGoalEditorOpen = false
                        },
                    ) { Text(stringResource(R.string.time_picker_confirm)) }
                },
                dismissButton = {
                    TextButton(onClick = { isDailyGoalEditorOpen = false }) {
                        Text(stringResource(R.string.time_picker_cancel))
                    }
                },
            )
        }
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
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SettingsContent(
    state: SettingsUiState.Ready,
    contentPadding: PaddingValues,
    onEditDailyGoal: () -> Unit,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    onNotificationsEnabledChanged: (Boolean) -> Unit,
    onSave: () -> Unit,
) {
    var isScheduleExpanded by remember(state.plan) { mutableStateOf(false) }
    val hydrationItemCount = 3
    val settingsColors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
    val dailyGoal = state.dailyGoalInput.toIntOrNull()
    val dailyGoalDisplay = if (dailyGoal != null) formattedAmountMl(dailyGoal) else state.dailyGoalInput
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = contentPadding.calculateTopPadding() + 8.dp,
            end = 16.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_hydration_section),
                modifier = Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        item {
            SegmentedListItem(
                onClick = onEditDailyGoal,
                enabled = !state.isSaving,
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = hydrationItemCount),
                colors = settingsColors,
                supportingContent = {
                    Text(
                        stringResource(
                            if (state.validation == SettingsValidation.InvalidDailyGoal) {
                                R.string.validation_invalid_goal
                            } else {
                                R.string.daily_goal_support
                            },
                        ),
                    )
                },
                trailingContent = { Text(dailyGoalDisplay) },
            ) { Text(stringResource(R.string.daily_goal_section_title)) }
        }
        item {
            val startTime = formattedTime(state.routineStart)
            val startDescription = stringResource(
                R.string.time_value_description,
                stringResource(R.string.routine_start),
                startTime,
            )
            SegmentedListItem(
                onClick = onEditStart,
                enabled = !state.isSaving,
                shapes = ListItemDefaults.segmentedShapes(index = 1, count = hydrationItemCount),
                colors = settingsColors,
                modifier = Modifier.semantics { contentDescription = startDescription },
                supportingContent = { Text(stringResource(R.string.routine_section_title)) },
                trailingContent = { Text(startTime) },
            ) { Text(stringResource(R.string.routine_start)) }
        }
        item {
            val endTime = formattedTime(state.routineEnd)
            val endDescription = stringResource(
                R.string.time_value_description,
                stringResource(R.string.routine_end),
                endTime,
            )
            SegmentedListItem(
                onClick = onEditEnd,
                enabled = !state.isSaving,
                shapes = ListItemDefaults.segmentedShapes(index = 2, count = hydrationItemCount),
                colors = settingsColors,
                modifier = Modifier.semantics { contentDescription = endDescription },
                supportingContent = { Text(stringResource(R.string.routine_section_title)) },
                trailingContent = { Text(endTime) },
            ) { Text(stringResource(R.string.routine_end)) }
        }
        item {
            Text(
                text = stringResource(R.string.reminders_title),
                modifier = Modifier.padding(start = 8.dp, top = 24.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        item {
            val description = stringResource(R.string.settings_reminders_switch_description)
            SegmentedListItem(
                checked = state.notificationsEnabled,
                onCheckedChange = onNotificationsEnabledChanged,
                enabled = !state.isSaving,
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = settingsColors,
                supportingContent = { Text(stringResource(R.string.settings_reminders_description)) },
                trailingContent = {
                    Switch(
                        checked = state.notificationsEnabled,
                        onCheckedChange = null,
                        modifier = Modifier.semantics { contentDescription = description },
                    )
                },
            ) { Text(stringResource(R.string.reminders_title)) }
        }
        state.plan?.let { plan ->
            val planItemCount = 1 + if (isScheduleExpanded) plan.reminders.size else 0
            item {
                Text(
                    text = stringResource(R.string.settings_schedule_section),
                    modifier = Modifier.padding(start = 8.dp, top = 24.dp, bottom = 4.dp),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            item {
                SegmentedListItem(
                    onClick = { isScheduleExpanded = !isScheduleExpanded },
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = planItemCount),
                    colors = settingsColors,
                    supportingContent = {
                        Column {
                            Text(stringResource(R.string.suggested_dose, plan.suggestedDoseMl))
                            Text(formattedInterval(plan.interval))
                        }
                    },
                    trailingContent = {
                        Text(stringResource(if (isScheduleExpanded) R.string.hide_schedule else R.string.show_schedule))
                    },
                ) { Text(stringResource(R.string.suggested_plan_title)) }
            }
            if (isScheduleExpanded) {
                items(plan.reminders.size) { index ->
                    val reminder = plan.reminders[index]
                    SegmentedListItem(
                        shapes = ListItemDefaults.segmentedShapes(
                            index = index + 1,
                            count = planItemCount,
                        ),
                        colors = settingsColors,
                        trailingContent = { Text(formattedAmountMl(reminder.amountMl)) },
                    ) { Text(formattedTime(reminder.time)) }
                }
            }
        }
        if (state.hasUnsavedChanges) {
            item {
                Text(
                    text = stringResource(R.string.settings_unsaved_changes),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            Button(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                enabled = state.hasUnsavedChanges && !state.isSaving,
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(stringResource(R.string.settings_save))
                }
            }
        }
    }
}

@Composable
private fun CenteredMessage(
    text: String,
    contentPadding: PaddingValues,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(contentPadding).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(text = text)
    }
}

@Composable
private fun validationMessageFor(validation: SettingsValidation): String = when (validation) {
    SettingsValidation.InvalidDailyGoal -> stringResource(R.string.validation_invalid_goal)
    SettingsValidation.InvalidRoutine -> stringResource(R.string.validation_invalid_routine)
}

@Composable
private fun feedbackMessageFor(feedback: SettingsFeedback): String = when (feedback) {
    SettingsFeedback.Saved -> stringResource(R.string.settings_saved)
    SettingsFeedback.SaveFailed -> stringResource(R.string.settings_save_failed)
    SettingsFeedback.RemindersUpdateFailed -> stringResource(R.string.settings_reminders_update_failed)
    SettingsFeedback.NotificationPermissionRequired -> stringResource(R.string.settings_permission_required)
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

@Preview(name = "Settings dark", showBackground = true)
@Composable private fun DarkSettingsPreview() = WaterTheme(darkTheme = true) {
    SettingsScreen(previewState(goal = "2600", unsaved = true))
}
