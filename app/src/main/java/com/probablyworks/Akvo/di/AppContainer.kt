package com.probablyworks.Akvo.di

import com.probablyworks.Akvo.application.RandomIdGenerator
import com.probablyworks.Akvo.application.SystemClock
import com.probablyworks.Akvo.domain.service.Clock
import com.probablyworks.Akvo.domain.service.BalancedHydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.HydrationPlanningEngine
import com.probablyworks.Akvo.domain.service.IdGenerator

class AppContainer {
    val clock: Clock = SystemClock()
    val idGenerator: IdGenerator = RandomIdGenerator()
    val hydrationPlanningEngine: HydrationPlanningEngine = BalancedHydrationPlanningEngine()
}
