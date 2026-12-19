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
    fun estimatedOneRepMaxUsesEpleyFormulaWithinSupportedRepRange() {
        assertEquals(80.0, estimateGymOneRepMax(60.0, 10)!!, 0.0001)
        assertEquals(100.0, estimateGymOneRepMax(100.0, 1)!!, 0.0001)
        assertNull(estimateGymOneRepMax(60.0, 0))
        assertNull(estimateGymOneRepMax(60.0, 13))
        assertNull(estimateGymOneRepMax(-1.0, 5))
    }
}
