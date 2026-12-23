package com.spark.habittracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class ReminderServicesTest {
    private val utc = ZoneId.of("UTC")

    private fun epoch(value: String): Long = Instant.parse(value).toEpochMilli()

    private fun habit(
        enabled: Boolean = true,
        reminderTime: String = "08:30",
        scheduledDays: String = "MONDAY"
    ) = HabitEntity(
        id = 1,
        title = "Test habit",
        note = "",
        category = "Test",
        scheduledDays = scheduledDays,
        reminderTime = reminderTime,
        isEnabled = enabled
    )

    @Test
    fun nextHabitReminderUsesTodayWhenScheduledTimeIsStillAhead() {
        val after = epoch("2026-12-14T07:30:00Z")

        val actual = nextHabitReminder(habit(), after, utc)

        assertEquals(epoch("2026-12-14T08:30:00Z"), actual)
    }

    @Test
    fun nextHabitReminderMovesToNextScheduledWeekdayAfterTimePassed() {
        val after = epoch("2026-12-14T08:31:00Z")

        val actual = nextHabitReminder(habit(), after, utc)

        assertEquals(epoch("2026-12-21T08:30:00Z"), actual)
    }

    @Test
    fun nextHabitReminderSkipsDaysNotInSchedule() {
        val after = epoch("2026-12-14T23:00:00Z")

        val actual = nextHabitReminder(
            habit(scheduledDays = "TUESDAY"),
            after,
            utc
        )

        assertEquals(epoch("2026-12-15T08:30:00Z"), actual)
    }

    @Test
    fun nextHabitReminderReturnsNullForDisabledOrInvalidReminder() {
        val after = epoch("2026-12-14T07:30:00Z")

        assertEquals(null, nextHabitReminder(habit(enabled = false), after, utc))
        assertEquals(null, nextHabitReminder(habit(reminderTime = "not-a-time"), after, utc))
    }

    @Test
    fun reminderSchedulesAreRestoredAfterExactAlarmPermissionIsGranted() {
        assertTrue(shouldRescheduleRemindersForAction(ACTION_EXACT_ALARM_PERMISSION_STATE_CHANGED))
    }

    @Test
    fun reminderRescheduleReceiverIgnoresUnrelatedActions() {
        assertFalse(shouldRescheduleRemindersForAction("com.spark.habittracker.UNRELATED"))
        assertFalse(shouldRescheduleRemindersForAction(null))
    }

    @Test
    fun reminderRescheduleReceiverHandlesSystemLifecycleAndClockActions() {
        assertTrue(shouldRescheduleRemindersForAction(android.content.Intent.ACTION_BOOT_COMPLETED))
        assertTrue(shouldRescheduleRemindersForAction(android.content.Intent.ACTION_MY_PACKAGE_REPLACED))
        assertTrue(shouldRescheduleRemindersForAction(android.content.Intent.ACTION_TIME_CHANGED))
        assertTrue(shouldRescheduleRemindersForAction(android.content.Intent.ACTION_TIMEZONE_CHANGED))
        assertTrue(shouldRescheduleRemindersForAction(android.content.Intent.ACTION_DATE_CHANGED))
    }

    @Test
    fun scheduledTestReminderUsesPositiveDelayAndKeepsRequestedInterval() {
        assertEquals(70_000L, reminderTestTriggerAt(10_000L, 60_000L))
        assertEquals(10_001L, reminderTestTriggerAt(10_000L, 0L))
        assertEquals(10_001L, reminderTestTriggerAt(10_000L, -5L))
    }

    @Test
    fun reminderDeliveryDelayIsMeasuredAgainstScheduledTime() {
        assertEquals(2_500L, reminderDeliveryDelayMillis(10_000L, 12_500L))
        assertEquals(-500L, reminderDeliveryDelayMillis(10_000L, 9_500L))
        assertEquals(null, reminderDeliveryDelayMillis(null, 12_500L))
    }

    @Test
    fun exactAlarmIsUsedOnlyWhenPlatformAllowsIt() {
        assertTrue(shouldUseExactAlarm(30, false))
        assertFalse(shouldUseExactAlarm(31, false))
        assertTrue(shouldUseExactAlarm(31, true))
    }

    @Test
    fun exactAlarmSecurityExceptionFallsBackToInexactAlarm() {
        var exactAttempted = false
        var fallbackAttempted = false

        val precision = scheduleAlarmWithFallback(
            useExactAlarm = true,
            scheduleExact = {
                exactAttempted = true
                throw SecurityException("Exact alarm access was revoked")
            },
            scheduleInexact = { fallbackAttempted = true }
        )

        assertTrue(exactAttempted)
        assertTrue(fallbackAttempted)
        assertEquals(ReminderSchedulePrecision.INEXACT_FALLBACK, precision)
    }

    @Test
    fun exactAlarmSuccessDoesNotInvokeFallback() {
        var fallbackAttempted = false

        val precision = scheduleAlarmWithFallback(
            useExactAlarm = true,
            scheduleExact = {},
            scheduleInexact = { fallbackAttempted = true }
        )

        assertFalse(fallbackAttempted)
        assertEquals(ReminderSchedulePrecision.EXACT, precision)
    }

    @Test
    fun reminderDeliveryModeDefaultsSafelyAndParsesBothExplicitModes() {
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode(null))
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode("UNKNOWN"))
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode("NOTIFICATION"))
        assertEquals(ReminderDeliveryMode.ALERT, parseReminderDeliveryMode("ALERT"))
    }

    @Test
    fun reminderDeliveryModeDefaultsSafelyAndParsesBothExplicitModes() {
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode(null))
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode("UNKNOWN"))
        assertEquals(ReminderDeliveryMode.NOTIFICATION, parseReminderDeliveryMode("NOTIFICATION"))
        assertEquals(ReminderDeliveryMode.ALERT, parseReminderDeliveryMode("ALERT"))
    }

    @Test
    fun disabledNotificationChannelIsReportedAsUnavailable() {
        assertTrue(notificationChannelAllowsDisplay(25, null))
        assertFalse(notificationChannelAllowsDisplay(26, 0))
        assertTrue(notificationChannelAllowsDisplay(26, 3))
    }
}
