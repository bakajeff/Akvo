package com.probablyworks.Akvo.ui.onboarding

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import java.time.Duration
import java.time.LocalTime
import java.time.format.DateTimeFormatter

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
    if (state.isCompleted) {
        CompletedContent(modifier = modifier)
        return
    }

    var timeFieldBeingEdited by remember { mutableStateOf<TimeField?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Header()
            }
            item {
                DailyGoalCard(
                    value = state.dailyGoalInput,
                    isError = state.validationMessage == OnboardingValidationMessage.InvalidDailyGoal,
                    enabled = !state.isSaving,
                    onValueChanged = onDailyGoalChanged,
                )
            }
            item {
                RoutineCard(
                    start = state.routineStart,
                    end = state.routineEnd,
                    enabled = !state.isSaving,
                    onEditStart = { timeFieldBeingEdited = TimeField.Start },
                    onEditEnd = { timeFieldBeingEdited = TimeField.End },
                )
            }
            state.validationMessage?.let { validation ->
                item {
                    ValidationCard(message = validation)
                }
            }
            item {
                Button(
                    onClick = onGeneratePlan,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) {
                    Text(text = stringResource(R.string.generate_plan))
                }
            }
            state.plan?.let { plan ->
                item {
                    PlanPreview(plan = plan)
                }
                item {
                    Button(
                        onClick = onConfirmPlan,
                        enabled = !state.isSaving,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 16.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (state.isSaving) R.string.saving_settings else R.string.confirm_plan,
                            ),
                        )
                    }
                }
            }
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

@Composable
private fun Header() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.onboarding_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun DailyGoalCard(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChanged: (String) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.daily_goal_section_title),
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedTextField(
                value = value,
                onValueChange = onValueChanged,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.daily_goal_label)) },
                suffix = { Text(text = stringResource(R.string.daily_goal_suffix)) },
                enabled = enabled,
                isError = isError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
            )
            Text(
                text = stringResource(R.string.daily_goal_support),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun RoutineCard(
    start: LocalTime,
    end: LocalTime,
    enabled: Boolean,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.routine_section_title),
                style = MaterialTheme.typography.titleLarge,
            )
            TimeButton(
                label = stringResource(R.string.routine_start),
                time = start,
                enabled = enabled,
                onClick = onEditStart,
            )
            TimeButton(
                label = stringResource(R.string.routine_end),
                time = end,
                enabled = enabled,
                onClick = onEditEnd,
            )
        }
    }
}

@Composable
private fun TimeButton(
    label: String,
    time: LocalTime,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val formattedTime = time.format(TimeFormatter)
    val timeDescription = stringResource(R.string.time_value_description, label, formattedTime)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = timeDescription },
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ValidationCard(message: OnboardingValidationMessage) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Text(
            text = validationText(message),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
internal fun PlanPreview(plan: HydrationPlan) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.suggested_plan_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.suggested_dose, plan.suggestedDoseMl),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = pluralStringResource(R.plurals.dose_count, plan.doseCount, plan.doseCount),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = intervalText(plan.interval),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(16.dp))
            plan.reminders.forEachIndexed { index, reminder ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = reminder.time.format(TimeFormatter),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.reminder_amount, reminder.amountMl),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompletedContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 48.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.completed_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.completed_message),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.completed_support),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun validationText(message: OnboardingValidationMessage): String = when (message) {
    OnboardingValidationMessage.InvalidDailyGoal -> stringResource(R.string.validation_invalid_goal)
    OnboardingValidationMessage.InvalidRoutine -> stringResource(R.string.validation_invalid_routine)
    OnboardingValidationMessage.SaveFailed -> stringResource(R.string.validation_save_failed)
}

@Composable
private fun intervalText(interval: Duration): String {
    val totalMinutes = interval.toMinutes()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> stringResource(R.string.interval_hours_minutes, hours, minutes)
        hours > 0 -> stringResource(R.string.interval_hours, hours)
        totalMinutes == 0L -> stringResource(R.string.interval_less_than_minute)
        else -> stringResource(R.string.interval_minutes, totalMinutes)
    }
}

private enum class TimeField { Start, End }

private val TimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Preview(name = "Initial form", showBackground = true)
@Composable
private fun InitialOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Plan generated", showBackground = true)
@Composable
private fun PlanOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(dailyGoalInput = "2400", plan = previewPlan()),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Validation error", showBackground = true)
@Composable
private fun ErrorOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(validationMessage = OnboardingValidationMessage.InvalidDailyGoal),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Saving settings", showBackground = true)
@Composable
private fun SavingOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                dailyGoalInput = "2400",
                plan = previewPlan(),
                isSaving = true,
            ),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Save error", showBackground = true)
@Composable
private fun SaveErrorOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(
                dailyGoalInput = "2400",
                plan = previewPlan(),
                validationMessage = OnboardingValidationMessage.SaveFailed,
            ),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

@Preview(name = "Completed", showBackground = true)
@Composable
private fun CompletedOnboardingPreview() {
    WaterTheme {
        OnboardingScreen(
            state = OnboardingUiState(isCompleted = true),
            onDailyGoalChanged = {},
            onRoutineStartChanged = {},
            onRoutineEndChanged = {},
            onGeneratePlan = {},
            onConfirmPlan = {},
        )
    }
}

private fun previewPlan(): HydrationPlan {
    val times = (7..21 step 2).map { LocalTime.of(it, 0) }
    return HydrationPlan(
        dailyGoalMl = 2400,
        suggestedDoseMl = 300,
        interval = Duration.ofHours(2),
        reminders = times.map { HydrationReminder(time = it, amountMl = 300) },
    )
}
