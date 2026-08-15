package com.probablyworks.Akvo.domain.service

import com.probablyworks.Akvo.domain.model.HydrationPlan
import com.probablyworks.Akvo.domain.model.HydrationReminder
import com.probablyworks.Akvo.domain.model.HydrationSettings
import java.time.Duration
import kotlin.math.abs
import kotlin.math.min

class BalancedHydrationPlanningEngine : HydrationPlanningEngine {
    override fun createPlan(settings: HydrationSettings): HydrationPlan {
        val window = validateAndGetWindow(settings)
        val candidate = chooseCandidate(settings.dailyGoalMl, window)
        val distribution = distributeGoal(settings.dailyGoalMl, candidate.doseCount)
        val reminders = distribution.amounts.mapIndexed { index, amountMl ->
            HydrationReminder(
                time = settings.routineStart.plus(candidate.interval.multipliedBy(index.toLong())),
                amountMl = amountMl,
            )
        }

        return HydrationPlan(
            dailyGoalMl = settings.dailyGoalMl,
            suggestedDoseMl = distribution.suggestedDoseMl,
            interval = candidate.interval,
            reminders = reminders,
        )
    }

    private fun validateAndGetWindow(settings: HydrationSettings): Duration {
        if (settings.dailyGoalMl <= 0) {
            throw InvalidHydrationSettingsException("Daily goal must be positive")
        }
        if (settings.dailyGoalMl < MIN_DOSES) {
            throw InvalidHydrationSettingsException(
                "Daily goal must allow at least $MIN_DOSES positive whole-milliliter doses",
            )
        }
        if (settings.routineStart >= settings.routineEnd) {
            throw InvalidHydrationSettingsException("Routine start must be before routine end")
        }

        val window = Duration.between(settings.routineStart, settings.routineEnd)
        if (window.toNanos() < MIN_DOSES) {
            throw InvalidHydrationSettingsException(
                "Routine must be long enough for $MIN_DOSES distinct reminders",
            )
        }
        return window
    }

    private fun chooseCandidate(dailyGoalMl: Int, window: Duration): Candidate {
        val maximumDoseCount = minOf(
            MAX_DOSES.toLong(),
            dailyGoalMl.toLong(),
            window.toNanos(),
        ).toInt()

        return (MIN_DOSES..maximumDoseCount)
            .map { doseCount -> createCandidate(dailyGoalMl, window, doseCount) }
            .minWith(compareBy<Candidate> { it.score }.thenBy { it.doseCount })
    }

    private fun createCandidate(
        dailyGoalMl: Int,
        window: Duration,
        doseCount: Int,
    ): Candidate {
        val interval = window.dividedBy(doseCount.toLong())
        val averageDoseMl = dailyGoalMl.toDouble() / doseCount
        val doseRoundingPenalty = distanceToNearestMultiple(
            value = averageDoseMl,
            multiple = CONVENIENT_DOSE_STEP_ML.toDouble(),
        ) * DOSE_PENALTY_WEIGHT
        val intervalPenalty = abs(interval.toSeconds() - PREFERRED_INTERVAL_SECONDS).toDouble() / 60

        return Candidate(
            doseCount = doseCount,
            interval = interval,
            score = doseRoundingPenalty + intervalPenalty,
        )
    }

    private fun distributeGoal(dailyGoalMl: Int, doseCount: Int): DoseDistribution {
        val averageDoseFloor = dailyGoalMl / doseCount
        val convenientBase = (averageDoseFloor / CONVENIENT_DOSE_STEP_ML) * CONVENIENT_DOSE_STEP_ML
        val baseDoseMl = convenientBase.takeIf { it > 0 } ?: averageDoseFloor
        val amounts = MutableList(doseCount) { baseDoseMl }
        var remainingMl = dailyGoalMl - baseDoseMl * doseCount

        val fullSteps = remainingMl / CONVENIENT_DOSE_STEP_ML
        evenlySpacedIndices(itemCount = doseCount, selectedCount = fullSteps).forEach { index ->
            amounts[index] += CONVENIENT_DOSE_STEP_ML
        }
        remainingMl -= fullSteps * CONVENIENT_DOSE_STEP_ML

        val evenlySharedRemainder = remainingMl / doseCount
        if (evenlySharedRemainder > 0) {
            amounts.indices.forEach { index -> amounts[index] += evenlySharedRemainder }
            remainingMl -= evenlySharedRemainder * doseCount
        }
        evenlySpacedIndices(itemCount = doseCount, selectedCount = remainingMl).forEach { index ->
            amounts[index] += 1
        }

        return DoseDistribution(
            suggestedDoseMl = nearestConvenientDose(averageDoseFloor),
            amounts = amounts,
        )
    }

    private fun nearestConvenientDose(averageDoseFloor: Int): Int {
        val roundedDoseMl =
            ((averageDoseFloor + CONVENIENT_DOSE_STEP_ML / 2) / CONVENIENT_DOSE_STEP_ML) *
                CONVENIENT_DOSE_STEP_ML
        return roundedDoseMl.takeIf { it > 0 } ?: averageDoseFloor
    }

    private fun evenlySpacedIndices(itemCount: Int, selectedCount: Int): List<Int> {
        if (selectedCount == 0) return emptyList()
        return List(selectedCount) { selectionIndex ->
            ((selectionIndex + 1) * itemCount) / (selectedCount + 1)
        }
    }

    private fun distanceToNearestMultiple(value: Double, multiple: Double): Double {
        val remainder = value % multiple
        return min(remainder, multiple - remainder)
    }

    private data class Candidate(
        val doseCount: Int,
        val interval: Duration,
        val score: Double,
    )

    private data class DoseDistribution(
        val suggestedDoseMl: Int,
        val amounts: List<Int>,
    )

    private companion object {
        const val MIN_DOSES = 4
        const val MAX_DOSES = 12
        const val CONVENIENT_DOSE_STEP_ML = 50
        const val PREFERRED_INTERVAL_SECONDS = 2 * 60 * 60L
        const val DOSE_PENALTY_WEIGHT = 4
    }
}
