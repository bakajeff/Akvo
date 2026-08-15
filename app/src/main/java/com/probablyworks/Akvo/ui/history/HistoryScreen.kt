package com.probablyworks.Akvo.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import com.probablyworks.Akvo.ui.design.WaterTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.UUID

@Composable
fun HistoryRoute(
    hydrationRepository: HydrationRepository,
    clock: Clock,
    timeZoneProvider: TimeZoneProvider,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val historyViewModel: HistoryViewModel = viewModel {
        HistoryViewModel(hydrationRepository, clock, timeZoneProvider)
    }
    val state by historyViewModel.uiState.collectAsStateWithLifecycle()
    HistoryScreen(
        state = state,
        onBack = onBack,
        onPreviousDay = historyViewModel::onPreviousDay,
        onNextDay = historyViewModel::onNextDay,
        onDelete = historyViewModel::requestDelete,
        onConfirmDelete = historyViewModel::confirmDelete,
        onDismissDelete = historyViewModel::dismissDelete,
        onDismissError = historyViewModel::dismissError,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onDelete: (UUID) -> Unit = {},
    onConfirmDelete: () -> Unit = {},
    onDismissDelete: () -> Unit = {},
    onDismissError: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.history_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        when (state) {
            HistoryUiState.Loading -> Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { CircularProgressIndicator() }

            is HistoryUiState.Ready -> HistoryContent(
                state = state,
                contentPadding = innerPadding,
                onPreviousDay = onPreviousDay,
                onNextDay = onNextDay,
                onDelete = onDelete,
                onDismissError = onDismissError,
            )
        }
    }

    val readyState = state as? HistoryUiState.Ready
    readyState?.pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = {
                Text(stringResource(R.string.history_delete_message, entry.amountMl))
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    enabled = !readyState.isDeleting,
                ) {
                    Text(stringResource(R.string.history_delete_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDelete,
                    enabled = !readyState.isDeleting,
                ) {
                    Text(stringResource(R.string.history_delete_cancel))
                }
            },
        )
    }
}

@Composable
private fun HistoryContent(
    state: HistoryUiState.Ready,
    contentPadding: PaddingValues,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onDelete: (UUID) -> Unit,
    onDismissError: () -> Unit,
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
            DateSelector(state, onPreviousDay, onNextDay)
        }
        item {
            TotalCard(state.totalConsumedMl)
        }
        if (state.error != null) {
            item { DeleteErrorCard(onDismissError) }
        }
        if (state.entries.isEmpty()) {
            item { EmptyHistory() }
        } else {
            item {
                Text(
                    text = stringResource(R.string.history_entries_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(state.entries, key = HydrationEntry::id) { entry ->
                HistoryEntryRow(entry, state.zoneId, onDelete)
            }
        }
    }
}

@Composable
private fun DateSelector(
    state: HistoryUiState.Ready,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val formatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        .withLocale(locale)
    val previousDayDescription = stringResource(R.string.history_previous_day_description)
    val nextDayDescription = stringResource(R.string.history_next_day_description)
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = onPreviousDay,
                modifier = Modifier.semantics {
                    contentDescription = previousDayDescription
                },
            ) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.selectedDate.format(formatter),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (state.isToday) {
                    Text(
                        text = stringResource(R.string.history_today),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            TextButton(
                onClick = onNextDay,
                enabled = !state.isToday,
                modifier = Modifier.semantics {
                    contentDescription = nextDayDescription
                },
            ) { Text("›", style = MaterialTheme.typography.headlineMedium) }
        }
    }
}

@Composable
private fun TotalCard(totalConsumedMl: Long) {
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = stringResource(R.string.history_total),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(R.string.history_total_amount, totalConsumedMl),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun HistoryEntryRow(
    entry: HydrationEntry,
    zoneId: ZoneId,
    onDelete: (UUID) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(locale)
    val deleteDescription = stringResource(R.string.history_delete_description, entry.amountMl)
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.history_entry_amount, entry.amountMl),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = entry.consumedAt.atZone(zoneId).format(timeFormatter),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(
                onClick = { onDelete(entry.id) },
                modifier = Modifier.semantics {
                    contentDescription = deleteDescription
                },
            ) {
                Text(stringResource(R.string.history_delete_action))
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun EmptyHistory() {
    Card(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.history_empty_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DeleteErrorCard(onDismissError: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.history_delete_failed),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = onDismissError) {
                Text(stringResource(R.string.dismiss))
            }
        }
    }
}

private fun previewState(
    entries: List<HydrationEntry>,
    selectedDate: LocalDate = LocalDate.of(2026, 8, 15),
    isToday: Boolean = true,
    error: HistoryUiError? = null,
) = HistoryUiState.Ready(
    selectedDate = selectedDate,
    zoneId = ZoneId.of("America/Fortaleza"),
    isToday = isToday,
    totalConsumedMl = entries.sumOf { it.amountMl.toLong() },
    entries = entries,
    pendingDelete = null,
    isDeleting = false,
    error = error,
)

private val PreviewEntries = listOf(
    HydrationEntry(UUID(0, 3), 250, Instant.parse("2026-08-15T17:32:00Z")),
    HydrationEntry(UUID(0, 2), 500, Instant.parse("2026-08-15T14:10:00Z")),
    HydrationEntry(UUID(0, 1), 300, Instant.parse("2026-08-15T10:35:00Z")),
)

@Preview(name = "History with entries", showBackground = true)
@Composable private fun HistoryEntriesPreview() = WaterTheme {
    HistoryScreen(previewState(PreviewEntries))
}

@Preview(name = "History with one entry", showBackground = true)
@Composable private fun SingleHistoryEntryPreview() = WaterTheme {
    HistoryScreen(previewState(PreviewEntries.take(1)))
}

@Preview(name = "Empty history", showBackground = true)
@Composable private fun EmptyHistoryPreview() = WaterTheme {
    HistoryScreen(previewState(emptyList()))
}

@Preview(name = "History error", showBackground = true)
@Composable private fun HistoryErrorPreview() = WaterTheme {
    HistoryScreen(previewState(PreviewEntries, error = HistoryUiError.DeleteFailed))
}

@Preview(name = "Past history", showBackground = true)
@Composable private fun PastHistoryPreview() = WaterTheme {
    HistoryScreen(
        previewState(
            PreviewEntries,
            selectedDate = LocalDate.of(2026, 8, 14),
            isToday = false,
        ),
    )
}
