package com.probablyworks.Akvo.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Shapes
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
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
fun OnboardingRoute(
    hydrationPlanningEngine: HydrationPlanningEngine,
    settingsRepository: SettingsRepository,
    modifier: Modifier = Modifier,
) {
    val viewModel: OnboardingViewModel = viewModel {
        OnboardingViewModel(hydrationPlanningEngine, settingsRepository)
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    OnboardingScreen(
        state = state,
        onDailyGoalChanged = viewModel::onDailyGoalChanged,
        onRoutineStartChanged = viewModel::onRoutineStartChanged,
        onRoutineEndChanged = viewModel::onRoutineEndChanged,
        onGeneratePlan = viewModel::onGeneratePlan,
        onConfirmPlan = viewModel::onConfirmPlan,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onDailyGoalChanged: (String) -> Unit,
    onRoutineStartChanged: (LocalTime) -> Unit,
    onRoutineEndChanged: (LocalTime) -> Unit,
    onGeneratePlan: () -> Unit,
    onConfirmPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    var currentStep by rememberSaveable {
        mutableIntStateOf(if (state.plan == null) OnboardingStep.Goal.index else OnboardingStep.Plan.index)
    }
    var timeFieldBeingEdited by remember { mutableStateOf<TimeField?>(null) }
    var isScheduleExpanded by remember(state.plan) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val validation = state.validationMessage
    val validationMessage = if (validation != null) validationText(validation) else null

    LaunchedEffect(state.plan) {
        if (state.plan != null) currentStep = OnboardingStep.Plan.index
    }
    LaunchedEffect(validation) {
        currentStep = when (validation) {
            OnboardingValidationMessage.InvalidDailyGoal -> OnboardingStep.Goal.index
            OnboardingValidationMessage.InvalidRoutine -> OnboardingStep.Routine.index
            OnboardingValidationMessage.SaveFailed -> OnboardingStep.Plan.index
            null -> currentStep
        }
    }
    LaunchedEffect(validationMessage) {
        if (validationMessage != null) snackbarHostState.showSnackbar(validationMessage)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        shapes = Shapes(),
    ) {
        AnimatedContent(
            targetState = state.isCompleted,
            modifier = modifier.fillMaxSize(),
            label = "onboarding completion",
        ) { completed ->
            if (completed) {
                CompletedContent()
            } else {
                OnboardingFlow(
                    state = state,
                    currentStep = OnboardingStep.from(currentStep),
                    snackbarHostState = snackbarHostState,
                    isScheduleExpanded = isScheduleExpanded,
                    onScheduleExpandedChange = { isScheduleExpanded = it },
                    onDailyGoalChanged = onDailyGoalChanged,
                    onEditStart = { timeFieldBeingEdited = TimeField.Start },
                    onEditEnd = { timeFieldBeingEdited = TimeField.End },
                    onBack = { currentStep = (currentStep - 1).coerceAtLeast(OnboardingStep.Goal.index) },
                    onContinue = {
                        when (OnboardingStep.from(currentStep)) {
                            OnboardingStep.Goal -> currentStep = OnboardingStep.Routine.index
                            OnboardingStep.Routine -> onGeneratePlan()
                            OnboardingStep.Plan -> onConfirmPlan()
                        }
                    },
                )
            }
        }

        timeFieldBeingEdited?.let { field ->
            val isStart = field == TimeField.Start
            WaterTimePickerDialog(
                title = stringResource(if (isStart) R.string.routine_start else R.string.routine_end),
                initialTime = if (isStart) state.routineStart else state.routineEnd,
                confirmLabel = stringResource(R.string.time_picker_confirm),
                dismissLabel = stringResource(R.string.time_picker_cancel),
                onConfirm = { selectedTime ->
                    if (isStart) onRoutineStartChanged(selectedTime) else onRoutineEndChanged(selectedTime)
                    timeFieldBeingEdited = null
                },
                onDismiss = { timeFieldBeingEdited = null },
            )
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun OnboardingFlow(
    state: OnboardingUiState,
    currentStep: OnboardingStep,
    snackbarHostState: SnackbarHostState,
    isScheduleExpanded: Boolean,
    onScheduleExpandedChange: (Boolean) -> Unit,
    onDailyGoalChanged: (String) -> Unit,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentStep != OnboardingStep.Goal) {
                    IconButton(onClick = onBack, enabled = !state.isSaving) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.onboarding_back),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.size(48.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(
                        R.string.onboarding_step_progress,
                        currentStep.index + 1,
                        OnboardingStep.entries.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LinearWavyProgressIndicator(
                progress = { (currentStep.index + 1f) / OnboardingStep.entries.size },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            )
            AnimatedContent(
                targetState = currentStep,
                modifier = Modifier.weight(1f),
                label = "onboarding step",
            ) { step ->
                when (step) {
                    OnboardingStep.Goal -> GoalStep(
                        value = state.dailyGoalInput,
                        isError = state.validationMessage == OnboardingValidationMessage.InvalidDailyGoal,
                        enabled = !state.isSaving,
                        onValueChanged = onDailyGoalChanged,
                    )
                    OnboardingStep.Routine -> RoutineStep(
                        start = state.routineStart,
                        end = state.routineEnd,
                        enabled = !state.isSaving,
                        onEditStart = onEditStart,
                        onEditEnd = onEditEnd,
                    )
                    OnboardingStep.Plan -> PlanStep(
                        plan = state.plan,
                        isScheduleExpanded = isScheduleExpanded,
                        onScheduleExpandedChange = onScheduleExpandedChange,
                    )
                }
            }
            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                enabled = when (currentStep) {
                    OnboardingStep.Goal -> state.dailyGoalInput.isNotBlank() && !state.isSaving
                    OnboardingStep.Routine -> !state.isSaving
                    OnboardingStep.Plan -> state.plan != null && !state.isSaving
                },
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text(
                        stringResource(
                            when (currentStep) {
                                OnboardingStep.Goal -> R.string.onboarding_continue
                                OnboardingStep.Routine -> R.string.generate_plan
                                OnboardingStep.Plan -> R.string.confirm_plan
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalStep(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChanged: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.WaterDrop,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(24.dp))
        StepHeader(
            title = stringResource(R.string.onboarding_goal_title),
            subtitle = stringResource(R.string.onboarding_goal_subtitle),
        )
        Spacer(modifier = Modifier.height(24.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.daily_goal_label)) },
            suffix = { Text(stringResource(R.string.daily_goal_suffix)) },
            supportingText = {
                Text(
                    stringResource(
                        if (isError) R.string.validation_invalid_goal else R.string.daily_goal_support,
                    ),
                )
            },
            enabled = enabled,
            isError = isError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun RoutineStep(
    start: LocalTime,
    end: LocalTime,
    enabled: Boolean,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
) {
    val colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val startTime = formattedTime(start)
    val endTime = formattedTime(end)
    val startDescription = stringResource(
        R.string.time_value_description,
        stringResource(R.string.routine_start),
        startTime,
    )
    val endDescription = stringResource(
        R.string.time_value_description,
        stringResource(R.string.routine_end),
        endTime,
    )
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
    ) {
        StepHeader(
            title = stringResource(R.string.onboarding_routine_title),
            subtitle = stringResource(R.string.onboarding_routine_subtitle),
        )
        Spacer(modifier = Modifier.height(32.dp))
        SegmentedListItem(
            onClick = onEditStart,
            enabled = enabled,
            shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
            colors = colors,
            modifier = Modifier.semantics { contentDescription = startDescription },
            leadingContent = { Icon(Icons.Filled.Schedule, contentDescription = null) },
            trailingContent = { Text(startTime) },
        ) { Text(stringResource(R.string.routine_start)) }
        Spacer(modifier = Modifier.height(ListItemDefaults.SegmentedGap))
        SegmentedListItem(
            onClick = onEditEnd,
            enabled = enabled,
            shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
            colors = colors,
            modifier = Modifier.semantics { contentDescription = endDescription },
            leadingContent = { Icon(Icons.Filled.Schedule, contentDescription = null) },
            trailingContent = { Text(endTime) },
        ) { Text(stringResource(R.string.routine_end)) }
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun PlanStep(
    plan: HydrationPlan?,
    isScheduleExpanded: Boolean,
    onScheduleExpandedChange: (Boolean) -> Unit,
) {
    if (plan == null) return
    val colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    val scheduleCount = 1 + if (isScheduleExpanded) plan.reminders.size else 0
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item {
            StepHeader(
                title = stringResource(R.string.onboarding_plan_title),
                subtitle = stringResource(R.string.onboarding_plan_subtitle),
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
        item {
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
                colors = colors,
                supportingContent = {
                    Column {
                        Text(formattedInterval(plan.interval))
                        Text(pluralStringResource(R.plurals.dose_count, plan.doseCount, plan.doseCount))
                    }
                },
                trailingContent = { Text(formattedAmountMl(plan.suggestedDoseMl)) },
            ) { Text(stringResource(R.string.suggested_plan_title)) }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
            SegmentedListItem(
                onClick = { onScheduleExpandedChange(!isScheduleExpanded) },
                shapes = ListItemDefaults.segmentedShapes(index = 0, count = scheduleCount),
                colors = colors,
                trailingContent = {
                    Text(stringResource(if (isScheduleExpanded) R.string.hide_schedule else R.string.show_schedule))
                },
            ) { Text(stringResource(R.string.onboarding_schedule_title)) }
        }
        if (isScheduleExpanded) {
            itemsIndexed(plan.reminders, key = { _, reminder -> reminder.time }) { index, reminder ->
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(index = index + 1, count = scheduleCount),
                    colors = colors,
                    trailingContent = { Text(formattedAmountMl(reminder.amountMl)) },
                ) { Text(formattedTime(reminder.time)) }
            }
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = title, style = MaterialTheme.typography.headlineMedium)
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompletedContent() {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(88.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.completed_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.completed_message),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.completed_support),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun validationText(message: OnboardingValidationMessage): String = when (message) {
    OnboardingValidationMessage.InvalidDailyGoal -> stringResource(R.string.validation_invalid_goal)
    OnboardingValidationMessage.InvalidRoutine -> stringResource(R.string.validation_invalid_routine)
    OnboardingValidationMessage.SaveFailed -> stringResource(R.string.validation_save_failed)
}

private enum class OnboardingStep(val index: Int) {
    Goal(0),
    Routine(1),
    Plan(2);

    companion object {
        fun from(index: Int): OnboardingStep = entries.first { it.index == index }
    }
}

private enum class TimeField { Start, End }

private fun previewPlan(): HydrationPlan {
    val times = (7..21 step 2).map { LocalTime.of(it, 0) }
    return HydrationPlan(
        dailyGoalMl = 2400,
        suggestedDoseMl = 300,
        interval = Duration.ofHours(2),
        reminders = times.map { HydrationReminder(time = it, amountMl = 300) },
    )
}

@Preview(name = "Goal step", showBackground = true)
@Composable
private fun GoalOnboardingPreview() = WaterTheme {
    OnboardingScreen(OnboardingUiState(), {}, {}, {}, {}, {})
}

@Preview(name = "Plan step", showBackground = true)
@Composable
private fun PlanOnboardingPreview() = WaterTheme {
    OnboardingScreen(OnboardingUiState(dailyGoalInput = "2400", plan = previewPlan()), {}, {}, {}, {}, {})
}

@Preview(name = "Completed", showBackground = true)
@Composable
private fun CompletedOnboardingPreview() = WaterTheme {
    OnboardingScreen(OnboardingUiState(isCompleted = true), {}, {}, {}, {}, {})
}

@Preview(name = "Onboarding dark", showBackground = true)
@Composable
private fun DarkOnboardingPreview() = WaterTheme(darkTheme = true) {
    OnboardingScreen(OnboardingUiState(dailyGoalInput = "2400", plan = previewPlan()), {}, {}, {}, {}, {})
}
