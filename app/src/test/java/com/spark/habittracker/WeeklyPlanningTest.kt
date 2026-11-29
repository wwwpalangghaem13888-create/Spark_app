package com.spark.habittracker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class WeeklyPlanningTest {
    @Test
    fun weekStartsOnSaturdayForAllWeekdays() {
        assertEquals(LocalDate.parse("2026-11-28"), saturdayWeekStart(LocalDate.parse("2026-11-29")))
        assertEquals(LocalDate.parse("2026-11-28"), saturdayWeekStart(LocalDate.parse("2026-12-01")))
        assertEquals(LocalDate.parse("2026-11-28"), saturdayWeekStart(LocalDate.parse("2026-11-28")))
    }

    @Test
    fun capacityCountsOnlyKnownEstimatesAndReportsOverload() {
        val plans = listOf(
            TaskPlanEntity(id = 1, taskId = 10, plannedDate = "2026-11-29", estimatedMinutes = 25),
            TaskPlanEntity(id = 2, taskId = 11, plannedDate = "2026-11-29", estimatedMinutes = 25),
            TaskPlanEntity(id = 3, taskId = 12, plannedDate = "2026-11-29", estimatedMinutes = null)
        )
        val load = plannedDayLoad(plans, 30)
        assertEquals(50, load.estimatedMinutes)
        assertEquals(1, load.unestimatedTasks)
        assertEquals(20, load.overloadMinutes)
    }

    @Test
    fun missingCapacityDoesNotInventAnOverload() {
        val load = plannedDayLoad(
            listOf(TaskPlanEntity(taskId = 10, plannedDate = "2026-11-29", estimatedMinutes = 25)),
            null
        )
        assertEquals(0, load.overloadMinutes)
        assertEquals(25, load.estimatedMinutes)
    }
}
