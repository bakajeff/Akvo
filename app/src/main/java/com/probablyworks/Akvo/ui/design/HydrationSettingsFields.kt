package com.probablyworks.Akvo.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.probablyworks.Akvo.R
import java.time.LocalTime

@Composable
fun DailyGoalField(
    value: String,
    isError: Boolean,
    enabled: Boolean,
    onValueChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WaterSpacing.Medium),
    ) {
        Text(
            text = stringResource(R.string.daily_goal_section_title),
            style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChanged,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.daily_goal_label)) },
            suffix = { Text(stringResource(R.string.daily_goal_suffix)) },
            supportingText = {
                Text(
                    if (isError) {
                        stringResource(R.string.validation_invalid_goal)
                    } else {
                        stringResource(R.string.daily_goal_support)
                    },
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
fun RoutineFields(
    start: LocalTime,
    end: LocalTime,
    enabled: Boolean,
    onEditStart: () -> Unit,
    onEditEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WaterSpacing.Medium),
    ) {
        Text(
            text = stringResource(R.string.routine_section_title),
            style = MaterialTheme.typography.titleLarge,
        )
        RoutineTimeButton(
            label = stringResource(R.string.routine_start),
            time = start,
            enabled = enabled,
            onClick = onEditStart,
        )
        RoutineTimeButton(
            label = stringResource(R.string.routine_end),
            time = end,
            enabled = enabled,
            onClick = onEditEnd,
        )
    }
}

@Composable
private fun RoutineTimeButton(
    label: String,
    time: LocalTime,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val formattedTime = formattedTime(time)
    val timeDescription = stringResource(R.string.time_value_description, label, formattedTime)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = timeDescription },
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = WaterSpacing.Large, vertical = WaterSpacing.Medium),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(formattedTime, style = MaterialTheme.typography.titleMedium)
        }
    }
}
