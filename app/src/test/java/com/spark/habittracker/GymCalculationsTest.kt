package com.spark.habittracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GymCalculationsTest {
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
    fun estimatedOneRepMaxUsesEpleyFormulaWithinSupportedRepRange() {
        assertEquals(80.0, estimateGymOneRepMax(60.0, 10)!!, 0.0001)
        assertEquals(100.0, estimateGymOneRepMax(100.0, 1)!!, 0.0001)
        assertNull(estimateGymOneRepMax(60.0, 0))
        assertNull(estimateGymOneRepMax(60.0, 13))
        assertNull(estimateGymOneRepMax(-1.0, 5))
    }
}
