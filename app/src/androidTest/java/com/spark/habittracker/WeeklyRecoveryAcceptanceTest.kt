package com.spark.habittracker

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class WeeklyRecoveryAcceptanceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun partialTuesdayFocusMovesRemainderToSaturdayAndBackupKeepsPreviousWeekTruth() = runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val target = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val file = File(context.cacheDir, "weekly-recovery-round-trip.json")
        try {
            val dueFriday = LocalDate.parse("2026-12-04")
            val tuesday = LocalDate.parse("2026-12-01")
            val saturday = LocalDate.parse("2026-12-05")
            val taskId = source.taskDao().insert(TaskEntity(title = "Exam preparation", dueDate = dueFriday.toString()))
            val planning = WeeklyPlanningRepository(source.weeklyPlanningDao(), source.productivityDao())
            val planId = planning.schedule(taskId, tuesday, 25)
            source.productivityDao().insertReminder(
                ReminderEntity(ownerType = "TASK", ownerId = taskId, triggerAt = 1_900_000_000_000L)
            )

            val startAt = tuesday.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val productivity = ProductivityRepository(source.productivityDao())
            val focus = productivity.startPlannedFocusSession(planId, taskId, 25, startAt)
            assertEquals(900L, productivity.finishPlannedFocusSession(focus.id, startAt + 15 * 60_000L))

            val preview = planning.previewRecovery(planId, saturday)
            assertEquals(tuesday, preview.fromDate)
            assertEquals(saturday, preview.toDate)
            assertEquals(900L, preview.actualFocusSeconds)
            assertEquals(10, preview.remainingMinutes)
            assertEquals(10, preview.nextEstimateMinutes)
            assertEquals(1, preview.activeTaskReminders)

            assertTrue(planning.confirmRecovery(preview))
            assertFalse("A repeated confirmation must not create another session.", planning.confirmRecovery(preview))

            val weekStart = saturdayWeekStart(tuesday)
            val previousWeek = planning.weeklyReview(weekStart, weekStart.plusDays(7))
            assertEquals(25, previousWeek.plannedMinutes)
            assertEquals(900L, previousWeek.actualFocusSeconds)
            assertEquals(0, previousWeek.completedTaskCount)
            assertEquals(10, previousWeek.remainingWork.single().remainingMinutes)
            assertEquals(tuesday.toString(), previousWeek.plannedSessions.single().plannedDate)

            val saturdayReview = planning.weeklyReview(saturday, saturday.plusDays(1))
            assertEquals(10, saturdayReview.plannedMinutes)
            assertEquals(0L, saturdayReview.actualFocusSeconds)
            assertEquals(10, saturdayReview.remainingWork.single().remainingMinutes)

            val activePlan = source.weeklyPlanningDao().getAllPlans().single()
            assertEquals(saturday.toString(), activePlan.plannedDate)
            assertEquals(10, activePlan.estimatedMinutes)
            assertEquals(dueFriday.toString(), source.taskDao().findById(taskId)?.dueDate)
            assertEquals(false, source.taskDao().findById(taskId)?.completed)
            assertEquals(1, source.productivityDao().getAllFocusSessions().size)
            assertEquals(true, source.productivityDao().getAllReminders().single().enabled)

            SparkBackupManager.export(context, source, Uri.fromFile(file))
            SparkBackupManager.import(context, target, Uri.fromFile(file))

            val restoredPlanning = WeeklyPlanningRepository(target.weeklyPlanningDao(), target.productivityDao())
            val restoredPreviousWeek = restoredPlanning.weeklyReview(weekStart, weekStart.plusDays(7))
            val restoredSaturday = restoredPlanning.weeklyReview(saturday, saturday.plusDays(1))
            assertEquals(25, restoredPreviousWeek.plannedMinutes)
            assertEquals(900L, restoredPreviousWeek.actualFocusSeconds)
            assertEquals(0, restoredPreviousWeek.completedTaskCount)
            assertEquals(10, restoredPreviousWeek.remainingWork.single().remainingMinutes)
            assertEquals(saturday.toString(), restoredPreviousWeek.nextWeekPlans.single().plannedDate)
            assertEquals(10, restoredSaturday.plannedMinutes)
            assertEquals(dueFriday.toString(), target.taskDao().findById(taskId)?.dueDate)
            assertEquals(saturday.toString(), target.weeklyPlanningDao().getAllPlans().single().plannedDate)
            assertEquals(2, target.weeklyPlanningDao().getAllPlanHistory().size)
            val restoredFocus = target.productivityDao().getAllFocusSessions().single()
            val linkedPlanId = plannedFocusPlanId(restoredFocus.mode)
            assertNotNull(linkedPlanId)
            assertEquals(planId, linkedPlanId)
            assertEquals(1, target.productivityDao().getAllReminders().count { it.enabled })
        } finally {
            source.close()
            target.close()
            file.delete()
        }
    }
    @Test
    fun migrationEightToNineBackfillsExistingPlanSnapshots() = runBlocking {
        val name = "weekly-history-v8-migration.db"
        context.deleteDatabase(name)
        try {
            var db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
                .addMigrations(*SparkDatabaseFactory.migrations)
                .allowMainThreadQueries().build()
            val taskId = db.taskDao().insert(TaskEntity(title = "Legacy planned task", dueDate = "2026-12-04"))
            val legacyPlan = TaskPlanEntity(
                taskId = taskId,
                plannedDate = "2026-12-01",
                estimatedMinutes = 25,
                createdAt = 1_000L,
                updatedAt = 1_000L
            )
            db.weeklyPlanningDao().insertPlan(legacyPlan)
            db.close()

            val raw = android.database.sqlite.SQLiteDatabase.openDatabase(
                context.getDatabasePath(name).absolutePath,
                null,
                android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
            )
            raw.execSQL("DROP TABLE task_plan_history")
            raw.execSQL("PRAGMA user_version = 8")
            raw.close()

            db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
                .addMigrations(*SparkDatabaseFactory.migrations)
                .allowMainThreadQueries().build()
            assertEquals(9, db.openHelper.writableDatabase.version.toInt())
            val snapshot = db.weeklyPlanningDao().getAllPlanHistory().single()
            assertEquals(taskId, snapshot.taskId)
            assertEquals("2026-12-01", snapshot.plannedDate)
            assertEquals(25, snapshot.estimatedMinutes)
            assertEquals("SCHEDULED", snapshot.eventType)
            db.close()
        } finally {
            context.deleteDatabase(name)
        }
    }

}
