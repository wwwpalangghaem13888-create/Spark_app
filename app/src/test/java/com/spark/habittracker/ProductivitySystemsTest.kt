package com.spark.habittracker

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProductivitySystemsTest {
    @Test
    fun recurrenceRulesAdvanceCalendarDatesCorrectly() {
        assertEquals(LocalDate.parse("2026-11-07"), nextRecurringDate("DAILY", LocalDate.parse("2026-11-06")))
        assertEquals(LocalDate.parse("2026-11-13"), nextRecurringDate("WEEKLY", LocalDate.parse("2026-11-06")))
        assertEquals(LocalDate.parse("2026-11-09"), nextRecurringDate("WEEKDAYS", LocalDate.parse("2026-11-06")))
        assertEquals(LocalDate.parse("2027-02-28"), nextRecurringDate("MONTHLY", LocalDate.parse("2027-01-31")))
        assertEquals(
            LocalDate.parse("2027-03-31"),
            nextRecurringDate("MONTHLY", LocalDate.parse("2027-02-28"), preferredDayOfMonth = 31)
        )
        assertEquals(
            LocalDate.parse("2027-04-30"),
            nextRecurringDate("MONTHLY", LocalDate.parse("2027-03-31"), preferredDayOfMonth = 31)
        )
        assertEquals(null, nextRecurringDate("UNKNOWN", LocalDate.parse("2026-11-06")))
        assertEquals(null, nextRecurringDate(null, LocalDate.parse("2026-11-06")))
    }

    @Test
    fun habitReminderFindsNextSelectedLocalDay() {
        val habit = HabitEntity(
            id = 4,
            title = "Read",
            note = "",
            category = "Learning",
            scheduledDays = "SATURDAY,MONDAY",
            reminderTime = "08:00"
        )
        val fridayEvening = java.time.LocalDate.parse("2026-11-06")
            .atTime(20, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        val saturdayMorning = java.time.LocalDate.parse("2026-11-07")
            .atTime(9, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertEquals(
            java.time.LocalDate.parse("2026-11-07").atTime(8, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli(),
            nextHabitReminder(habit, fridayEvening, java.time.ZoneId.of("UTC"))
        )
        assertEquals(
            java.time.LocalDate.parse("2026-11-09").atTime(8, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli(),
            nextHabitReminder(habit, saturdayMorning, java.time.ZoneId.of("UTC"))
        )
    }

    @Test
    fun exactAlarmRequiresSpecialAccessOnAndroidTwelveAndNewer() {
        assertTrue(shouldUseExactAlarm(apiLevel = 30, canScheduleExactAlarms = false))
        assertFalse(shouldUseExactAlarm(apiLevel = 31, canScheduleExactAlarms = false))
        assertTrue(shouldUseExactAlarm(apiLevel = 31, canScheduleExactAlarms = true))
    }

    @Test
    fun blockedOrMissingReminderNotificationChannelIsDetected() {
        assertTrue(notificationChannelAllowsDisplay(apiLevel = 25, channelImportance = null))
        assertTrue(notificationChannelAllowsDisplay(apiLevel = 26, channelImportance = NotificationManager.IMPORTANCE_DEFAULT))
        assertFalse(notificationChannelAllowsDisplay(apiLevel = 26, channelImportance = NotificationManager.IMPORTANCE_NONE))
        assertFalse(notificationChannelAllowsDisplay(apiLevel = 26, channelImportance = null))
    }

    @Test
    fun exactAlarmSchedulerUsesExactPathWhenAccessIsGranted() {
        var exactCalls = 0
        var inexactCalls = 0

        val precision = scheduleAlarmWithFallback(
            useExactAlarm = true,
            scheduleExact = { exactCalls++ },
            scheduleInexact = { inexactCalls++ }
        )

        assertEquals(ReminderSchedulePrecision.EXACT, precision)
        assertEquals(1, exactCalls)
        assertEquals(0, inexactCalls)
    }

    @Test
    fun exactAlarmSchedulerUsesInexactPathWhenAccessIsUnavailable() {
        var exactCalls = 0
        var inexactCalls = 0

        val precision = scheduleAlarmWithFallback(
            useExactAlarm = false,
            scheduleExact = { exactCalls++ },
            scheduleInexact = { inexactCalls++ }
        )

        assertEquals(ReminderSchedulePrecision.INEXACT_FALLBACK, precision)
        assertEquals(0, exactCalls)
        assertEquals(1, inexactCalls)
    }

    @Test
    fun exactAlarmSchedulerFallsBackIfAccessIsRevokedAfterPermissionCheck() {
        var inexactCalls = 0

        val precision = scheduleAlarmWithFallback(
            useExactAlarm = true,
            scheduleExact = { throw SecurityException("Exact alarm access was revoked") },
            scheduleInexact = { inexactCalls++ }
        )

        assertEquals(ReminderSchedulePrecision.INEXACT_FALLBACK, precision)
        assertEquals(1, inexactCalls)
    }

    @Test
    fun disabledOrInvalidHabitReminderIsNotScheduled() {
        val habit = HabitEntity(
            id = 12,
            title = "Read",
            note = "",
            category = "Learning",
            scheduledDays = "MONDAY",
            reminderTime = "08:00"
        )
        val after = LocalDate.parse("2026-11-06").atStartOfDay(java.time.ZoneId.of("UTC"))
            .toInstant().toEpochMilli()
        assertNull(nextHabitReminder(habit.copy(isEnabled = false), after, java.time.ZoneId.of("UTC")))
        assertNull(nextHabitReminder(habit.copy(reminderTime = "25:61"), after, java.time.ZoneId.of("UTC")))
    }

    @Test
    fun focusTimerRecoversAcrossBackgroundAndPause() {
        val running = FocusSessionEntity(
            startedAt = 1_000_000L,
            plannedDurationSeconds = 1_500L
        )
        assertEquals(1_000L, focusRemainingSeconds(running, 1_500_000L))

        val paused = running.copy(pausedAt = 1_200_000L, accumulatedPausedSeconds = 60L)
        assertEquals(1_360L, focusRemainingSeconds(paused, 1_900_000L))
    }

    @Test
    fun stopwatchElapsedTimeRecoversWhileRunningAndPaused() {
        val running = FocusSessionEntity(
            mode = "STOPWATCH",
            startedAt = 1_000_000L,
            plannedDurationSeconds = 31_536_000L
        )
        assertEquals(120L, focusElapsedSeconds(running, 1_120_000L))
        val paused = running.copy(pausedAt = 1_180_000L, accumulatedPausedSeconds = 30L)
        assertEquals(150L, focusElapsedSeconds(paused, 1_300_000L))
    }

    @Test
    fun taskXpRewardsAreUniquePerTaskAndCalendarDay() {
        val history = listOf(
            TaskCompletionEntity(taskId = 1, completed = true, activityDate = "2026-11-05", completedAt = 1),
            TaskCompletionEntity(taskId = 1, completed = true, activityDate = "2026-11-05", completedAt = 2),
            TaskCompletionEntity(taskId = 1, completed = true, activityDate = "2026-11-06", completedAt = 3),
            TaskCompletionEntity(taskId = 2, completed = false, activityDate = "2026-11-06", completedAt = 4),
            TaskCompletionEntity(taskId = 3, completed = true, activityDate = "2026-11-07", completedAt = 5)
        )
        assertEquals(2, countUniqueTaskRewards(history, LocalDate.parse("2026-11-06")))
        assertEquals(3, countUniqueTaskRewards(history, LocalDate.parse("2026-11-07")))
    }

    @Test
    fun goalProgressIsBoundedAndRejectsInvalidTargets() {
        assertEquals(0.5f, goalProgressRatio(5, 10.0), 0.0001f)
        assertEquals(1f, goalProgressRatio(15, 10.0), 0.0001f)
        assertEquals(0f, goalProgressRatio(-5, 10.0), 0.0001f)
        assertEquals(0f, goalProgressRatio(5, 0.0), 0.0001f)
        assertEquals(0f, goalProgressRatio(5, Double.NaN), 0.0001f)
    }


    @Test
    fun analyticsUsesSavedRecordsAndScheduledHabitOpportunities() {
        val start = LocalDate.parse("2026-11-02")
        val end = LocalDate.parse("2026-11-03")
        val habit = HabitEntity(
            id = 1,
            title = "Read",
            note = "",
            category = "Learning",
            createdAt = start.atStartOfDay(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli(),
            scheduledDays = "MONDAY,TUESDAY"
        )
        val logs = listOf(
            HabitLogEntity(habitId = 1, date = "2026-11-02", isCompleted = true),
            HabitLogEntity(habitId = 1, date = "2026-11-03", isCompleted = false),
            HabitLogEntity(habitId = 1, date = "2026-11-04", isCompleted = true)
        )
        val taskTime = start.atTime(10, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        val tasks = listOf(
            TaskEntity(id = 2, title = "Study", category = "School", completed = true, completedAt = taskTime),
            TaskEntity(id = 3, title = "Later", category = "School", completed = false)
        )
        val sessions = listOf(FocusSessionEntity(startedAt = taskTime, plannedDurationSeconds = 1500, actualDurationSeconds = 900, completed = true))
        val report = buildAnalyticsReport(listOf(habit), logs, tasks, emptyList(), sessions, start, end, java.time.ZoneId.of("UTC"))

        assertEquals(1, report.completedHabits)
        assertEquals(2, report.scheduledHabitOpportunities)
        assertEquals(1, report.completedTasks)
        assertEquals(900L, report.focusSeconds)
        assertEquals(start, report.bestDay)
        assertEquals(0.5f, report.habitCompletionRate, 0.0001f)
        assertEquals(1, report.categoryTaskCounts["School"])
    }


    @Test
    fun analyticsUsesCompletionHistoryAfterTaskIsReopenedOrArchived() {
        val date = LocalDate.parse("2026-11-06")
        val completedAt = date.atTime(12, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        val reopenedTask = TaskEntity(id = 42, title = "Write report", category = "Work", completed = false, archived = true)
        val history = listOf(TaskCompletionEntity(
            id = 8, taskId = 42, completed = true, activityDate = date.toString(), completedAt = completedAt
        ))
        val report = buildAnalyticsReport(
            habits = emptyList(), logs = emptyList(), tasks = listOf(reopenedTask),
            taskHistory = history, sessions = emptyList(), startDate = date, endDate = date,
            zoneId = java.time.ZoneId.of("UTC")
        )
        assertEquals(1, report.completedTasks)
        assertEquals(1, report.days.single().completedTasks)
        assertEquals(1, report.categoryTaskCounts["Work"])
    }

    @Test
    fun analyticsKeepsLegacyCurrentlyCompletedTaskWithoutHistory() {
        val date = LocalDate.parse("2026-11-06")
        val completedAt = date.atTime(12, 0).atZone(java.time.ZoneId.of("UTC")).toInstant().toEpochMilli()
        val report = buildAnalyticsReport(
            habits = emptyList(), logs = emptyList(),
            tasks = listOf(TaskEntity(id = 43, title = "Legacy", completed = true, completedAt = completedAt)),
            taskHistory = emptyList(), sessions = emptyList(), startDate = date, endDate = date,
            zoneId = java.time.ZoneId.of("UTC")
        )
        assertEquals(1, report.completedTasks)
    }

    @Test(expected = IllegalArgumentException::class)
    fun analyticsRejectsInvertedDateRange() {
        buildAnalyticsReport(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
            LocalDate.parse("2026-11-07"), LocalDate.parse("2026-11-06"))
    }

    @Test
    fun csvExportNeutralizesSpreadsheetFormulaPrefixes() {
        val csv = exportTasksCsv(listOf(TaskEntity(id = 9, title = "=IMPORTDATA(\"https://example.invalid\")")))
        assertTrue(csv.contains("\"'=IMPORTDATA(\"\"https://example.invalid\"\")\""))
    }

    @Test
    fun csvExportEscapesQuotesAndCommas() {
        val csv = exportTasksCsv(
            listOf(
                TaskEntity(
                    id = 7,
                    title = "Read, learn",
                    description = "Say \"hello\"",
                    category = "Study",
                    tags = "one,two"
                )
            )
        )
        assertTrue(csv.contains("\"Read, learn\""))
        assertTrue(csv.contains("\"Say \"\"hello\"\"\""))
        assertTrue(csv.contains("\"one,two\""))
        assertFalse(csv.contains("Read, learn,"))
    }

    @Test
    fun habitReminderResolvesLocalTimeAcrossDaylightSavingGap() {
        val zone = java.time.ZoneId.of("Europe/Berlin")
        val habit = HabitEntity(
            id = 9L,
            title = "DST reminder",
            note = "",
            category = "test",
            scheduledDays = "SUNDAY",
            reminderTime = "02:30"
        )
        val afterTransitionStart = java.time.LocalDate.of(2026, 3, 29)
            .atTime(1, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val next = nextHabitReminder(habit, afterTransitionStart, zone)

        org.junit.Assert.assertNotNull(next)
        val localReminder = java.time.Instant.ofEpochMilli(requireNotNull(next))
            .atZone(zone)
        assertEquals(java.time.LocalDate.of(2026, 3, 29), localReminder.toLocalDate())
        assertEquals(java.time.LocalTime.of(3, 30), localReminder.toLocalTime())
    }
    @Test
    fun analyticsTrendSupportsDailyWeeklyAndMonthlyBuckets() {
        val start = LocalDate.parse("2026-12-19") // Saturday
        val days = listOf(
            AnalyticsDay(start, 1, 1, 0, 0),
            AnalyticsDay(start.plusDays(1), 0, 1, 2, 0),
            AnalyticsDay(start.plusDays(2), 1, 1, 1, 0),
            AnalyticsDay(LocalDate.parse("2027-01-02"), 2, 2, 0, 0)
        )
        val daily = aggregateAnalyticsTrend(days, 7)
        assertEquals(4, daily.size)
        val weekly = aggregateAnalyticsTrend(days, 30)
        assertEquals(2, weekly.size)
        assertEquals(start, weekly.first().bucketStart)
        assertEquals(5, weekly.first().completedActivities)
        val monthly = aggregateAnalyticsTrend(days, 90)
        assertEquals(2, monthly.size)
        assertEquals(LocalDate.parse("2026-12-01"), monthly.first().bucketStart)
        assertEquals(5, monthly.first().completedActivities)
    }

    @Test(expected = IllegalArgumentException::class)
    fun analyticsTrendRejectsUnsupportedPeriod() {
        aggregateAnalyticsTrend(emptyList(), 14)
    }

}
