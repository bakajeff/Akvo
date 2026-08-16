package com.probablyworks.Akvo.ui.history

import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.testutil.FakeHydrationRepository
import com.probablyworks.Akvo.testutil.FixedClock
import com.probablyworks.Akvo.testutil.FixedTimeZoneProvider
import com.probablyworks.Akvo.testutil.MainDispatcherRule
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val zone = ZoneId.of("America/Fortaleza")
    private val now = Instant.parse("2026-08-15T15:00:00Z")

    @Test
    fun `state starts loading and selects today`() = runTest {
        val viewModel = createViewModel(FakeHydrationRepository())

        assertEquals(HistoryUiState.Loading, viewModel.uiState.value)
        runCurrent()

        val state = viewModel.readyState()
        assertEquals(LocalDate.of(2026, 8, 15), state.selectedDate)
        assertTrue(state.isToday)
        assertEquals(zone, state.zoneId)
    }

    @Test
    fun `entries are limited to selected local day summed and ordered newest first`() = runTest {
        val repository = FakeHydrationRepository(
            listOf(
                entry(900, "2026-08-15T02:59:59Z", 1),
                entry(300, "2026-08-15T10:00:00Z", 2),
                entry(500, "2026-08-15T14:00:00Z", 3),
                entry(250, "2026-08-16T02:59:59Z", 4),
                entry(700, "2026-08-16T03:00:00Z", 5),
            ),
        )
        val viewModel = createViewModel(repository)
        runCurrent()

        val state = viewModel.readyState()
        assertEquals(1050L, state.totalConsumedMl)
        assertEquals(listOf(250, 500, 300), state.entries.map(HydrationEntry::amountMl))
        assertEquals(
            Instant.parse("2026-08-15T03:00:00Z") to Instant.parse("2026-08-16T03:00:00Z"),
            repository.observedRange,
        )
    }

    @Test
    fun `previous day changes the observed range`() = runTest {
        val repository = FakeHydrationRepository(
            listOf(entry(400, "2026-08-14T12:00:00Z", 1)),
        )
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.onPreviousDay()
        runCurrent()

        val state = viewModel.readyState()
        assertEquals(LocalDate.of(2026, 8, 14), state.selectedDate)
        assertFalse(state.isToday)
        assertEquals(400L, state.totalConsumedMl)
        assertEquals(
            Instant.parse("2026-08-14T03:00:00Z") to Instant.parse("2026-08-15T03:00:00Z"),
            repository.observedRange,
        )
    }

    @Test
    fun `next day returns from the past but never advances beyond today`() = runTest {
        val viewModel = createViewModel(FakeHydrationRepository())
        runCurrent()

        viewModel.onPreviousDay()
        viewModel.onNextDay()
        viewModel.onNextDay()
        runCurrent()

        val state = viewModel.readyState()
        assertEquals(LocalDate.of(2026, 8, 15), state.selectedDate)
        assertTrue(state.isToday)
    }

    @Test
    fun `repository emissions update entries and total reactively`() = runTest {
        val repository = FakeHydrationRepository()
        val viewModel = createViewModel(repository)
        runCurrent()

        repository.emit(
            listOf(
                entry(150, "2026-08-15T10:00:00Z", 1),
                entry(500, "2026-08-15T12:00:00Z", 2),
            ),
        )
        runCurrent()

        assertEquals(650L, viewModel.readyState().totalConsumedMl)
        assertEquals(2, viewModel.readyState().entries.size)
    }

    @Test
    fun `requesting deletion waits for confirmation`() = runTest {
        val target = entry(300, "2026-08-15T10:00:00Z", 1)
        val repository = FakeHydrationRepository(listOf(target))
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.requestDelete(target.id)
        runCurrent()

        assertEquals(target, viewModel.readyState().pendingDelete)
        assertTrue(repository.deletedIds.isEmpty())
        assertEquals(300L, viewModel.readyState().totalConsumedMl)
    }

    @Test
    fun `confirmed deletion removes entry and updates total`() = runTest {
        val target = entry(300, "2026-08-15T10:00:00Z", 1)
        val repository = FakeHydrationRepository(
            listOf(target, entry(500, "2026-08-15T12:00:00Z", 2)),
        )
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.requestDelete(target.id)
        runCurrent()
        viewModel.confirmDelete()
        runCurrent()

        val state = viewModel.readyState()
        assertEquals(listOf(target.id), repository.deletedIds)
        assertEquals(500L, state.totalConsumedMl)
        assertNull(state.pendingDelete)
        assertFalse(state.isDeleting)
    }

    @Test
    fun `dismissed deletion keeps entry`() = runTest {
        val target = entry(300, "2026-08-15T10:00:00Z", 1)
        val repository = FakeHydrationRepository(listOf(target))
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.requestDelete(target.id)
        runCurrent()
        viewModel.dismissDelete()
        runCurrent()

        assertNull(viewModel.readyState().pendingDelete)
        assertTrue(repository.deletedIds.isEmpty())
        assertEquals(300L, viewModel.readyState().totalConsumedMl)
    }

    @Test
    fun `deletion failure keeps entry and exposes dismissible error`() = runTest {
        val target = entry(300, "2026-08-15T10:00:00Z", 1)
        val repository = FakeHydrationRepository(listOf(target)).apply {
            deleteError = IllegalStateException("disk")
        }
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.requestDelete(target.id)
        runCurrent()
        viewModel.confirmDelete()
        runCurrent()

        assertEquals(HistoryUiError.DeleteFailed, viewModel.readyState().error)
        assertEquals(300L, viewModel.readyState().totalConsumedMl)

        viewModel.dismissError()
        runCurrent()
        assertNull(viewModel.readyState().error)
    }

    @Test
    fun `cancelled deletion is not presented as a repository failure`() = runTest {
        val target = entry(300, "2026-08-15T10:00:00Z", 1)
        val repository = FakeHydrationRepository(listOf(target)).apply {
            deleteError = CancellationException("cancelled")
        }
        val viewModel = createViewModel(repository)
        runCurrent()

        viewModel.requestDelete(target.id)
        viewModel.confirmDelete()
        runCurrent()

        val state = viewModel.readyState()
        assertNull(state.error)
        assertEquals(target, state.pendingDelete)
        assertFalse(state.isDeleting)
    }

    private fun createViewModel(repository: FakeHydrationRepository) = HistoryViewModel(
        hydrationRepository = repository,
        clock = FixedClock(now),
        timeZoneProvider = FixedTimeZoneProvider(zone),
    )

    private fun HistoryViewModel.readyState() = uiState.value as HistoryUiState.Ready

    private fun entry(amountMl: Int, consumedAt: String, id: Long) = HydrationEntry(
        id = UUID(0, id),
        amountMl = amountMl,
        consumedAt = Instant.parse(consumedAt),
    )
}
