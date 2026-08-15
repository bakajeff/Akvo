package com.probablyworks.Akvo.di

import android.content.Context
import com.probablyworks.Akvo.application.RandomIdGenerator
import com.probablyworks.Akvo.application.SystemClock
import com.probablyworks.Akvo.data.settings.DataStoreSettingsRepository
import com.probablyworks.Akvo.data.settings.createSettingsDataStore
import com.probablyworks.Akvo.domain.repository.SettingsRepository
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.IdGenerator

class AppContainer(context: Context) {
    val clock: Clock = SystemClock()
    val idGenerator: IdGenerator = RandomIdGenerator()
    val hydrationPlanningEngine: HydrationPlanningEngine = BalancedHydrationPlanningEngine()
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(
        dataStore = createSettingsDataStore(context),
        hydrationPlanningEngine = hydrationPlanningEngine,
    )
}
