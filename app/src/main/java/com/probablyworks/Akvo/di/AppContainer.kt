package com.probablyworks.Akvo.di

import android.content.Context
import androidx.room.Room
import com.probablyworks.Akvo.application.AddHydrationEntry
import com.probablyworks.Akvo.application.RandomIdGenerator
import com.probablyworks.Akvo.application.SystemClock
import com.probablyworks.Akvo.application.SystemTimeZoneProvider
import com.probablyworks.Akvo.data.hydration.AkvoDatabase
import com.probablyworks.Akvo.data.hydration.RoomHydrationRepository
import com.probablyworks.Akvo.data.settings.DataStoreSettingsRepository
import com.probablyworks.Akvo.data.settings.createSettingsDataStore
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.repository.HydrationRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.IdGenerator
import com.probablyworks.Akvo.domain.service.TimeZoneProvider

class AppContainer(context: Context) {
    val clock: Clock = SystemClock()
    val idGenerator: IdGenerator = RandomIdGenerator()
    val timeZoneProvider: TimeZoneProvider = SystemTimeZoneProvider()
    val hydrationPlanningEngine: HydrationPlanningEngine = BalancedHydrationPlanningEngine()
    private val database = Room.databaseBuilder(
        context = context,
        klass = AkvoDatabase::class.java,
        name = "akvo.db",
    ).build()
    val hydrationRepository: HydrationRepository = RoomHydrationRepository(
        hydrationEntryDao = database.hydrationEntryDao(),
    )
    val addHydrationEntry = AddHydrationEntry(
        hydrationRepository = hydrationRepository,
        clock = clock,
        idGenerator = idGenerator,
    )
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(
        dataStore = createSettingsDataStore(context),
        hydrationPlanningEngine = hydrationPlanningEngine,
    )
}
