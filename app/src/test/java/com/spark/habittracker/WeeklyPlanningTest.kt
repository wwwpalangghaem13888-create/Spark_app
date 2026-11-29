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
    @Test
    fun overloadProposalNeverTreatsUnknownCapacityAsFree() {
        val overloaded = LocalDate.parse("2026-12-01")
        val plans = listOf(
            TaskPlanEntity(id = 1, taskId = 10, plannedDate = overloaded.toString(), estimatedMinutes = 25),
            TaskPlanEntity(id = 2, taskId = 11, plannedDate = overloaded.toString(), estimatedMinutes = 25)
        )
        val onlySourceCapacity = listOf(DayCapacityEntity(overloaded.toString(), 30))
        assertEquals(null, proposeCapacityMove(plans, onlySourceCapacity, overloaded))
    }

    @Test
    fun overloadProposalShowsBothDaysBeforeAndAfterOnlyForKnownCapacity() {
        val overloaded = LocalDate.parse("2026-12-01")
        val destination = LocalDate.parse("2026-12-02")
        val plans = listOf(
            TaskPlanEntity(id = 1, taskId = 10, plannedDate = overloaded.toString(), estimatedMinutes = 25),
            TaskPlanEntity(id = 2, taskId = 11, plannedDate = overloaded.toString(), estimatedMinutes = 25)
        )
        val capacities = listOf(
            DayCapacityEntity(overloaded.toString(), 30),
            DayCapacityEntity(destination.toString(), 40)
        )
        val proposal = proposeCapacityMove(plans, capacities, overloaded)!!
        assertEquals(50, proposal.sourceBefore)
        assertEquals(25, proposal.sourceAfter)
        assertEquals(0, proposal.destinationBefore)
        assertEquals(25, proposal.destinationAfter)
        assertEquals(30, proposal.sourceCapacity)
        assertEquals(40, proposal.destinationCapacity)
        assertEquals(destination, proposal.toDate)
    }

    @Test
    fun overloadProposalDoesNotAssumeUnestimatedDestinationWorkIsFree() {
        val overloaded = LocalDate.parse("2026-12-01")
        val destination = LocalDate.parse("2026-12-02")
        val plans = listOf(
            TaskPlanEntity(id = 1, taskId = 10, plannedDate = overloaded.toString(), estimatedMinutes = 50),
            TaskPlanEntity(id = 2, taskId = 11, plannedDate = destination.toString(), estimatedMinutes = null)
        )
        val capacities = listOf(
            DayCapacityEntity(overloaded.toString(), 30),
            DayCapacityEntity(destination.toString(), 60)
        )
        assertEquals(null, proposeCapacityMove(plans, capacities, overloaded))
    }

}
