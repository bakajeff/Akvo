package com.probablyworks.Akvo.ui

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.probablyworks.Akvo.domain.model.HydrationEntry
import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.model.HydrationSettings
import com.probablyworks.Akvo.ui.design.WaterTheme
import com.probablyworks.Akvo.ui.history.HistoryScreen
import com.probablyworks.Akvo.ui.history.HistoryUiState
import com.probablyworks.Akvo.ui.home.HomeScreen
import com.probablyworks.Akvo.ui.home.HomeUiState
import com.probablyworks.Akvo.ui.settings.SettingsScreen
import com.probablyworks.Akvo.ui.settings.SettingsUiState
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.text.NumberFormat
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PolishedScreensTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun homeShowsConsumptionAndGoalAndPrimaryActionAddsSuggestedAmount() {
        var addedAmount: Int? = null
        compose.setContent {
            WaterTheme(dynamicColor = false) {
                HomeScreen(homeState(consumed = 900), onAddWater = { addedAmount = it })
            }
        }

        val formatter = NumberFormat.getIntegerInstance(
            InstrumentationRegistry.getInstrumentation()
                .targetContext.resources.configuration.locales[0],
        )
        compose.onNodeWithText("${formatter.format(900)} ml").assertIsDisplayed()
        compose.onNodeWithText("of ${formatter.format(2_400)} ml").assertIsDisplayed()
        compose.onNodeWithContentDescription(
            "Add suggested serving: ${formatter.format(300)} ml",
        ).performClick()

        assertEquals(300, addedAmount)
    }

    @Test
    fun homeShowsReachedStateAndAccessibleNavigation() {
        compose.setContent {
            WaterTheme(dynamicColor = false) { HomeScreen(homeState(consumed = 2_400)) }
        }

        compose.onNodeWithText("Daily goal reached").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open hydration history").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open settings").assertIsDisplayed()
    }

    @Test
    fun historyShowsEmptyStateAndAccessibleDayNavigation() {
        compose.setContent {
            WaterTheme(dynamicColor = false) { HistoryScreen(emptyHistoryState()) }
        }

        compose.onNodeWithText("No entries").assertIsDisplayed()
        compose.onNodeWithContentDescription("Previous day").assertIsEnabled()
        compose.onNodeWithContentDescription("Next day").assertIsNotEnabled()
    }

    @Test
    fun settingsHighlightsSaveOnlyWithUnsavedChanges() {
        compose.setContent {
            WaterTheme(dynamicColor = false) { SettingsScreen(settingsState(unsaved = true)) }
        }
        compose.onNodeWithText("You have unsaved changes.").assertIsDisplayed()
        compose.onNodeWithText("Save changes").assertIsEnabled()
    }

    @Test
    fun settingsDisablesSaveWithoutChanges() {
        compose.setContent {
            WaterTheme(dynamicColor = false) { SettingsScreen(settingsState(unsaved = false)) }
        }
        compose.onNodeWithText("Save changes").assertIsNotEnabled()
    }

    private fun homeState(consumed: Long): HomeUiState.Ready {
        val plan = hydrationPlan()
        val settings = HydrationSettings(
            dailyGoalMl = 2_400,
            routineStart = LocalTime.of(7, 0),
            routineEnd = LocalTime.of(23, 0),
            notificationsEnabled = false,
        )
        val progress = consumed / settings.dailyGoalMl.toFloat()
        return HomeUiState.Ready(
            settings = settings,
            plan = plan,
            date = LocalDate.of(2026, 8, 15),
            zoneId = ZoneId.of("America/Fortaleza"),
            entries = if (consumed == 0L) emptyList() else listOf(
                HydrationEntry(
                    id = java.util.UUID(0, 1),
                    amountMl = consumed.toInt(),
                    consumedAt = java.time.Instant.parse("2026-08-15T12:00:00Z"),
                ),
            ),
            consumedTodayMl = consumed,
            remainingMl = (2_400L - consumed).coerceAtLeast(0),
            progress = progress,
            visualProgress = progress.coerceIn(0f, 1f),
            quickAmountsMl = listOf(150, 300, 500),
            isAdding = false,
            addError = false,
            notificationPermissionGranted = false,
            isUpdatingReminders = false,
            reminderError = null,
        )
    }

    private fun emptyHistoryState() = HistoryUiState.Ready(
        selectedDate = LocalDate.of(2026, 8, 15),
        zoneId = ZoneId.of("America/Fortaleza"),
        isToday = true,
        totalConsumedMl = 0,
        entries = emptyList(),
        pendingDelete = null,
        isDeleting = false,
        error = null,
    )

    private fun settingsState(unsaved: Boolean) = SettingsUiState.Ready(
        dailyGoalInput = "2400",
        routineStart = LocalTime.of(7, 0),
        routineEnd = LocalTime.of(23, 0),
        notificationsEnabled = false,
        plan = hydrationPlan(),
        hasUnsavedChanges = unsaved,
        isSaving = false,
        validation = null,
        feedback = null,
        requiresNotificationPermission = false,
        showDiscardDialog = false,
    )

    private fun hydrationPlan() = HydrationPlan(
        dailyGoalMl = 2_400,
        suggestedDoseMl = 300,
        interval = Duration.ofHours(2),
        reminders = (7..21 step 2).map { HydrationReminder(LocalTime.of(it, 0), 300) },
    )
}
