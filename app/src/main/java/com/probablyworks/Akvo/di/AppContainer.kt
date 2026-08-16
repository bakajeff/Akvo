package com.probablyworks.Akvo.di

import android.content.Context
import androidx.room.Room
import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.application.RandomIdGenerator
import com.probablyworks.Akvo.application.SystemClock
import com.probablyworks.Akvo.application.SystemTimeZoneProvider
import com.probablyworks.Akvo.application.ReminderCoordinator
import com.probablyworks.Akvo.application.ReminderScheduleCalculator
import com.probablyworks.Akvo.application.ReminderCoordinatingSettingsRepository
import com.probablyworks.Akvo.application.RecordReminderConsumption
import com.probablyworks.Akvo.application.SnoozeHydrationReminder
import com.probablyworks.Akvo.data.hydration.AkvoDatabase
import com.probablyworks.Akvo.data.hydration.RoomHydrationRepository
import com.probablyworks.Akvo.data.hydration.Migration1To2
import com.probablyworks.Akvo.data.settings.DataStoreSettingsRepository
import com.probablyworks.Akvo.data.settings.createSettingsDataStore
import com.probablyworks.Akvo.data.reminder.AndroidNotificationPermissionChecker
import com.probablyworks.Akvo.data.reminder.AndroidReminderScheduler
import com.probablyworks.Akvo.data.reminder.HydrationNotificationPublisher
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.IdGenerator
import com.probablyworks.Akvo.domain.service.NotificationPermissionChecker
import com.probablyworks.Akvo.domain.service.TimeZoneProvider

class AppContainer(context: Context) {
    val clock: Clock = SystemClock()
    val idGenerator: IdGenerator = RandomIdGenerator()
    val timeZoneProvider: TimeZoneProvider = SystemTimeZoneProvider()
    val hydrationPlanningEngine: HydrationPlanningEngine = BalancedHydrationPlanningEngine()
    val notificationPermissionChecker: NotificationPermissionChecker =
        AndroidNotificationPermissionChecker(context)
    private val reminderScheduler = AndroidReminderScheduler(
        context = context,
        scheduleCalculator = ReminderScheduleCalculator(clock, timeZoneProvider),
    )
    val reminderCoordinator = ReminderCoordinator(
        hydrationPlanningEngine = hydrationPlanningEngine,
        reminderScheduler = reminderScheduler,
    )
    val hydrationNotificationPublisher = HydrationNotificationPublisher(
        context = context,
        permissionChecker = notificationPermissionChecker,
    )
    private val database = Room.databaseBuilder(
        context = context,
        klass = AkvoDatabase::class.java,
        name = "akvo.db",
    ).addMigrations(Migration1To2).build()
    val hydrationRepository: HydrationRepository = RoomHydrationRepository(
        hydrationEntryDao = database.hydrationEntryDao(),
    )
    val addHydrationEntry = AddHydrationEntry(
        hydrationRepository = hydrationRepository,
        clock = clock,
        idGenerator = idGenerator,
    )
    val recordReminderConsumption = RecordReminderConsumption(addHydrationEntry)
    private val dataStoreSettingsRepository: SettingsRepository = DataStoreSettingsRepository(
        dataStore = createSettingsDataStore(context),
        hydrationPlanningEngine = hydrationPlanningEngine,
    )
    val settingsRepository: SettingsRepository = ReminderCoordinatingSettingsRepository(
        delegate = dataStoreSettingsRepository,
        reminderCoordinator = reminderCoordinator,
    )
    val snoozeHydrationReminder = SnoozeHydrationReminder(
        reminderScheduler,
        clock,
        settingsRepository,
    )
}
