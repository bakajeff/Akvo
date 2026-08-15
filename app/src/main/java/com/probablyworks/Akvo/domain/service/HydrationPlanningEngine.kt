package com.probablyworks.Akvo.domain.service

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationSettings

interface HydrationPlanningEngine {
    fun createPlan(settings: HydrationSettings): HydrationPlan
}
