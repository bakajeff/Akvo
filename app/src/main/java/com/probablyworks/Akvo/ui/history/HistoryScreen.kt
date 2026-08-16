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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Shapes
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.probablyworks.Akvo.R
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.TimeZoneProvider
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.design.formattedAmountMl
import com.probablyworks.Akvo.ui.design.formattedTime
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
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
        onDateSelected = historyViewModel::onDateSelected,
        onDelete = historyViewModel::requestDelete,
        onConfirmDelete = historyViewModel::confirmDelete,
        onDismissDelete = historyViewModel::dismissDelete,
        onDismissError = historyViewModel::dismissError,
        modifier = modifier,
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onPreviousDay: () -> Unit = {},
    onNextDay: () -> Unit = {},
    onDateSelected: (LocalDate) -> Unit = {},
    onDelete: (UUID) -> Unit = {},
    onConfirmDelete: () -> Unit = {},
    onDismissDelete: () -> Unit = {},
    onDismissError: () -> Unit = {},
) {
    val readyState = state as? HistoryUiState.Ready
    val colorScheme = MaterialTheme.colorScheme
    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = if (readyState?.error == HistoryUiError.DeleteFailed) {
        stringResource(R.string.history_delete_failed)
    } else {
        null
    }

    androidx.compose.runtime.LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            snackbarHostState.showSnackbar(errorMessage)
            onDismissError()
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
                    title = { Text(stringResource(R.string.history_title)) },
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
                    onDateSelected = onDateSelected,
                    onDelete = onDelete,
                )
            }
        }
    }

    readyState?.pendingDelete?.let { entry ->
        val haptics = LocalHapticFeedback.current
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text(stringResource(R.string.history_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.history_delete_message_formatted,
                        formattedAmountMl(entry.amountMl),
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onConfirmDelete()
                    },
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
    onDateSelected: (LocalDate) -> Unit,
    onDelete: (UUID) -> Unit,
) {
    if (state.entries.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
        ) {
            WeekCalendar(state, onPreviousDay, onNextDay, onDateSelected)
            Spacer(modifier = Modifier.weight(1f))
            EmptyHistoryState()
            Spacer(modifier = Modifier.weight(1f))
        }
        return
    }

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
            WeekCalendar(state, onPreviousDay, onNextDay, onDateSelected)
        }
        item {
            HistorySummary(state.totalConsumedMl)
        }
        item {
            Text(
                text = stringResource(R.string.history_entries_title),
                modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 4.dp),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleSmall,
            )
        }
        items(state.entries, key = HydrationEntry::id) { entry ->
            HistoryEntryRow(
                entry = entry,
                zoneId = state.zoneId,
                onDelete = onDelete,
                index = state.entries.indexOf(entry),
                count = state.entries.size,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun WeekCalendar(
    state: HistoryUiState.Ready,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val monthFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    }
    val weekdayFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEEEE", locale)
    }
    val previousDayDescription = stringResource(R.string.history_previous_day_description)
    val nextDayDescription = stringResource(R.string.history_next_day_description)
    val startOfWeek = state.selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekDays = List(7) { startOfWeek.plusDays(it.toLong()) }
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onPreviousDay,
                modifier = Modifier.semantics { contentDescription = previousDayDescription },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
            }
            Text(
                text = state.selectedDate.format(monthFormatter),
                style = MaterialTheme.typography.titleMedium,
            )
            IconButton(
                onClick = onNextDay,
                enabled = !state.isToday,
                modifier = Modifier.semantics { contentDescription = nextDayDescription },
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            weekDays.forEach { date ->
                val isSelected = date == state.selectedDate
                val isEnabled = !state.isToday || !date.isAfter(state.selectedDate)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = date.format(weekdayFormatter),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                        onClick = { onDateSelected(date) },
                        enabled = isEnabled,
                        modifier = Modifier.semantics {
                            contentDescription = date.format(
                                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale),
                            )
                        },
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                    ) {
                        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun HistorySummary(totalConsumedMl: Long) {
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        trailingContent = { Text(formattedAmountMl(totalConsumedMl)) },
    ) { Text(stringResource(R.string.history_total)) }
}

@Composable
private fun EmptyHistoryState() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.history_empty_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.history_empty_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun HistoryEntryRow(
    entry: HydrationEntry,
    zoneId: ZoneId,
    onDelete: (UUID) -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val deleteDescription = stringResource(
        R.string.history_delete_description_formatted,
        formattedAmountMl(entry.amountMl),
    )
    SegmentedListItem(
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        colors = ListItemDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = modifier,
        supportingContent = { Text(formattedTime(entry.consumedAt.atZone(zoneId).toLocalTime())) },
        trailingContent = {
            IconButton(onClick = { onDelete(entry.id) }) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = deleteDescription,
                )
            }
        },
    ) { Text(formattedAmountMl(entry.amountMl)) }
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

private val PreviousDayPreviewEntries = PreviewEntries.map {
    it.copy(consumedAt = it.consumedAt.minusSeconds(Duration.ofDays(1).seconds))
}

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
            PreviousDayPreviewEntries,
            selectedDate = LocalDate.of(2026, 8, 14),
            isToday = false,
        ),
    )
}


@Preview(name = "History dark", showBackground = true)
@Composable private fun DarkHistoryPreview() = WaterTheme(darkTheme = true) {
    HistoryScreen(previewState(PreviewEntries))
}
