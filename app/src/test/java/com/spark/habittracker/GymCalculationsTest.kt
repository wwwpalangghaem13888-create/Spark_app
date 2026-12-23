package com.spark.habittracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GymCalculationsTest {
    @Test
    fun barbellPlateCalculatorReturnsSymmetricPerSideLoadout() {
        assertEquals(listOf(25.0, 5.0), barbellPlatesPerSide(80.0))
        assertEquals(emptyList<Double>(), barbellPlatesPerSide(20.0))
        assertNull(barbellPlatesPerSide(19.0))
        assertNull(barbellPlatesPerSide(41.0))
        assertNull(barbellPlatesPerSide(Double.NaN))
    }

    @Test
    fun setVolumeUsesWeightTimesRepetitionsAndIgnoresWarmups() {
        val working = GymSetEntity(sessionId = 1, exerciseName = "Squat", setNumber = 1, weightKg = 60.0, reps = 8)
        val warmup = working.copy(isWarmup = true)
        assertEquals(480.0, gymSetVolume(working), 0.0)
        assertEquals(0.0, gymSetVolume(warmup), 0.0)
    }

    @Test
    fun restTimerUsesEpochDeadlineAndRoundsUpRemainingSeconds() {
        assertEquals(90, remainingGymRestSeconds(91_000L, 1_000L))
        assertEquals(1, remainingGymRestSeconds(1_001L, 1_000L))
        assertEquals(0, remainingGymRestSeconds(999L, 1_000L))
        assertEquals(0, remainingGymRestSeconds(0L, 1_000L))
    }

    @Test
    fun expiredRestTimerIsNotRestoredAfterProcessOrDeviceRestart() {
        assertEquals(true, shouldRestoreGymRestTimer(2_000L, 1_000L))
        assertEquals(false, shouldRestoreGymRestTimer(1_000L, 1_000L))
        assertEquals(false, shouldRestoreGymRestTimer(999L, 1_000L))
    }

    @Test
    fun expiredPersistedRestTimerIsDeliveredOnRestoreInsteadOfSilentlyDiscarded() {
        assertTrue(shouldDeliverExpiredGymRestTimer(1_000L, 1_000L))
        assertTrue(shouldDeliverExpiredGymRestTimer(999L, 1_000L))
        assertFalse(shouldDeliverExpiredGymRestTimer(1_001L, 1_000L))
        assertFalse(shouldDeliverExpiredGymRestTimer(0L, 1_000L))
    }

    @Test
    fun previousComparisonFindsLatestCompletedSessionThatContainsTheMovement() {
        val sessions = listOf(
            GymSessionEntity(id = 4, workoutId = 10, workoutName = "Upper", startedAt = 4_000L, endedAt = 5_000L),
            GymSessionEntity(id = 3, workoutId = 10, workoutName = "Upper", startedAt = 3_000L, endedAt = 3_500L),
            GymSessionEntity(id = 2, workoutId = 10, workoutName = "Upper", startedAt = 2_000L, endedAt = 2_500L),
            GymSessionEntity(id = 1, workoutId = 20, workoutName = "Other", startedAt = 1_000L, endedAt = 1_500L)
        )
        val sets = listOf(
            GymSetEntity(sessionId = 4, exerciseName = "Squat", setNumber = 1, weightKg = 80.0, reps = 5),
            GymSetEntity(sessionId = 3, exerciseName = "Bench Press", setNumber = 1, weightKg = 55.0, reps = 8),
            GymSetEntity(sessionId = 2, exerciseName = "Bench Press", setNumber = 1, weightKg = 50.0, reps = 8),
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 1, weightKg = 100.0, reps = 8)
        )

        val previous = previousCompletedExerciseSets("bench press", 10L, 99L, sessions, sets)

        assertEquals(1, previous.size)
        assertEquals(55.0, previous.single().weightKg, 0.0)
    }

    @Test
    fun personalRecordUsesAllHistoricalSessionsAndExcludesOtherWorkouts() {
        val sessions = listOf(
            GymSessionEntity(id = 1, workoutId = 10, workoutName = "Upper", startedAt = 1_000L, endedAt = 2_000L),
            GymSessionEntity(id = 2, workoutId = 10, workoutName = "Upper", startedAt = 3_000L, endedAt = 4_000L),
            GymSessionEntity(id = 3, workoutId = 20, workoutName = "Other", startedAt = 5_000L, endedAt = 6_000L),
            GymSessionEntity(id = 4, workoutId = 10, workoutName = "Upper", startedAt = 7_000L, endedAt = null)
        )
        val sets = listOf(
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 1, weightKg = 100.0, reps = 5),
            GymSetEntity(sessionId = 2, exerciseName = "Bench Press", setNumber = 1, weightKg = 80.0, reps = 8),
            GymSetEntity(sessionId = 3, exerciseName = "Bench Press", setNumber = 1, weightKg = 200.0, reps = 8),
            GymSetEntity(sessionId = 4, exerciseName = "Bench Press", setNumber = 1, weightKg = 120.0, reps = 1)
        )

        val best = bestHistoricalExerciseOneRepMax("Bench Press", 10L, 4L, sessions, sets)

        assertEquals(100.0 * (1.0 + 5.0 / 30.0), best!!, 0.0001)
    }

    @Test
    fun exerciseTrendUsesOnlyMatchingWorkoutAndIgnoresWarmupSets() {
        val sessions = listOf(
            GymSessionEntity(id = 1, workoutId = 10, workoutName = "Upper", startedAt = 1_000L, endedAt = 2_000L),
            GymSessionEntity(id = 2, workoutId = 10, workoutName = "Upper", startedAt = 3_000L, endedAt = 4_000L),
            GymSessionEntity(id = 3, workoutId = 20, workoutName = "Other", startedAt = 5_000L, endedAt = 6_000L)
        )
        val sets = listOf(
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 1, weightKg = 40.0, reps = 10),
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 2, weightKg = 20.0, reps = 8, isWarmup = true),
            GymSetEntity(sessionId = 2, exerciseName = "bench press", setNumber = 1, weightKg = 50.0, reps = 8),
            GymSetEntity(sessionId = 3, exerciseName = "Bench Press", setNumber = 1, weightKg = 90.0, reps = 5)
        )

        val points = gymExerciseTrendPoints("Bench Press", 10, sessions, sets)

        assertEquals(2, points.size)
        assertEquals(40.0, points[0].maxWeightKg, 0.0)
        assertEquals(400.0, points[0].totalVolumeKg, 0.0)
        assertEquals(40.0 * (1.0 + 10.0 / 30.0), points[0].estimatedOneRepMaxKg!!, 0.0001)
        assertEquals(50.0, points[1].maxWeightKg, 0.0)
        assertEquals(400.0, points[1].totalVolumeKg, 0.0)
    }

    @Test
    fun personalRecordsKeepSameNamedExercisesSeparateAcrossWorkouts() {
        val sessions = listOf(
            GymSessionEntity(id = 1, workoutId = 10, workoutName = "Upper A", startedAt = 1_000L, endedAt = 2_000L),
            GymSessionEntity(id = 2, workoutId = 20, workoutName = "Upper B", startedAt = 3_000L, endedAt = 4_000L),
            GymSessionEntity(id = 3, workoutId = 10, workoutName = "Upper A", startedAt = 5_000L, endedAt = null)
        )
        val sets = listOf(
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 1, weightKg = 80.0, reps = 8),
            GymSetEntity(sessionId = 2, exerciseName = "Bench Press", setNumber = 1, weightKg = 100.0, reps = 5),
            GymSetEntity(sessionId = 3, exerciseName = "Bench Press", setNumber = 1, weightKg = 150.0, reps = 5),
            GymSetEntity(sessionId = 1, exerciseName = "Bench Press", setNumber = 2, weightKg = 60.0, reps = 10, isWarmup = true)
        )

        val records = gymPersonalRecords(sessions, sets)

        assertEquals(2, records.size)
        assertEquals(setOf(10L, 20L), records.map { it.workoutId }.toSet())
        assertEquals(100.0, records.first { it.workoutId == 20L }.bestWeightKg, 0.0)
        assertEquals(80.0, records.first { it.workoutId == 10L }.bestWeightKg, 0.0)
    }

    @Test
    fun firstWorkingSetCanBePersonalRecordButWarmupsAndNonImprovementsCannot() {
        assertTrue(isGymPersonalRecordCandidate(40.0, 10, false, null))
        assertFalse(isGymPersonalRecordCandidate(40.0, 10, true, null))
        assertFalse(isGymPersonalRecordCandidate(40.0, 10, false, 60.0))
        assertTrue(isGymPersonalRecordCandidate(60.0, 10, false, 59.0))
        assertFalse(isGymPersonalRecordCandidate(60.0, 13, false, null))
    }

    @Test
    fun estimatedOneRepMaxUsesEpleyFormulaWithinSupportedRepRange() {
        assertEquals(80.0, estimateGymOneRepMax(60.0, 10)!!, 0.0001)
        assertEquals(100.0, estimateGymOneRepMax(100.0, 1)!!, 0.0001)
        assertNull(estimateGymOneRepMax(60.0, 0))
        assertNull(estimateGymOneRepMax(60.0, 13))
        assertNull(estimateGymOneRepMax(-1.0, 5))
    }
    @Test
    fun progressionAdviceIgnoresWarmupsAndRequiresEnoughEffortData() {
        val working = listOf(
            GymSetEntity(sessionId = 1, exerciseName = "Bench", setNumber = 1, weightKg = 40.0, reps = 10, rpe = 7.0),
            GymSetEntity(sessionId = 1, exerciseName = "Bench", setNumber = 2, weightKg = 40.0, reps = 10, rpe = 8.0)
        )
        assertEquals(GymLoadRecommendation.INCREASE, gymLoadRecommendation(working))
        assertEquals(GymLoadRecommendation.HOLD, gymLoadRecommendation(working.take(1)))
        assertEquals(GymLoadRecommendation.HOLD, gymLoadRecommendation(working.map { it.copy(rpe = null) }))
        assertEquals(GymLoadRecommendation.DELOAD, gymLoadRecommendation(working.map { it.copy(rpe = 9.5) }))
        assertEquals(GymLoadRecommendation.HOLD, gymLoadRecommendation(working.map { it.copy(isWarmup = true) }))
    }

    @Test
    fun movementCatalogFiltersByEquipmentWithoutDroppingCustomEntrySupport() {
        assertEquals(GYM_MOVEMENT_CATALOG.size, filterGymMovements(GYM_MOVEMENT_CATALOG, "ALL").size)
        assertTrue(filterGymMovements(GYM_MOVEMENT_CATALOG, "BARBELL").isNotEmpty())
        assertTrue(filterGymMovements(GYM_MOVEMENT_CATALOG, "BARBELL").all { it.equipmentKey == "BARBELL" })
        assertTrue(filterGymMovements(GYM_MOVEMENT_CATALOG, "UNKNOWN").isEmpty())
    }

    @Test
    fun cardioIsExcludedFromStrengthVolumeAndPersonalRecords() {
        val cardio = GymSetEntity(
            sessionId = 1, exerciseName = "Treadmill", setNumber = 1,
            weightKg = 0.0, reps = 1, setType = GYM_SET_TYPE_CARDIO,
            durationSeconds = 1_200, distanceMeters = 3_000.0
        )
        assertEquals(0.0, gymSetVolume(cardio), 0.0)
        assertFalse(isGymPersonalRecordCandidate(cardio.weightKg, cardio.reps, false, null))
        assertEquals(
            GymLoadRecommendation.HOLD,
            gymLoadRecommendation(listOf(cardio, cardio.copy(setNumber = 2)))
        )
    }

    @Test
    fun supersetAndDropsetGroupsAreStoredAsExplicitTypes() {
        val superset = GymSetEntity(
            sessionId = 1, exerciseName = "Bench", setNumber = 1,
            weightKg = 50.0, reps = 10, setType = GYM_SET_TYPE_SUPERSET, groupLabel = "A"
        )
        val dropset = superset.copy(
            exerciseName = "Fly", setType = GYM_SET_TYPE_DROPSET, groupLabel = "Chest finisher"
        )
        assertEquals(GYM_SET_TYPE_SUPERSET, superset.setType)
        assertEquals("A", superset.groupLabel)
        assertEquals(GYM_SET_TYPE_DROPSET, dropset.setType)
        assertEquals("Chest finisher", dropset.groupLabel)
    }

}
