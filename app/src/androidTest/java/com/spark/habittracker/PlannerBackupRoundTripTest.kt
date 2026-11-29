package com.spark.habittracker

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class PlannerBackupRoundTripTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun roundTripKeepsOneTaskTwoSessionsDeadlineCapacitiesAndActualFocus() = runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val target = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val file = File(context.cacheDir, "planner-round-trip.json")
        try {
            val dueDate = "2026-12-04"
            val taskId = source.taskDao().insert(TaskEntity(title = "Language exam", dueDate = dueDate))
            val planning = WeeklyPlanningRepository(source.weeklyPlanningDao())
            val tuesday = LocalDate.parse("2026-12-01")
            val thursday = LocalDate.parse("2026-12-03")
            val tuesdayPlanId = planning.schedule(taskId, tuesday, 25)
            planning.schedule(taskId, thursday, 25)
            planning.setCapacity(tuesday, 30)
            planning.setCapacity(thursday, 45)

            val productivity = ProductivityRepository(source.productivityDao())
            val active = productivity.startPlannedFocusSession(tuesdayPlanId, taskId, 25, 1_000_000L)
            val repeatedStart = productivity.startPlannedFocusSession(tuesdayPlanId, taskId, 25, 1_100_000L)
            assertEquals(active.id, repeatedStart.id)
            assertEquals(900L, productivity.finishPlannedFocusSession(active.id, 1_900_000L))
            assertEquals(null, productivity.finishPlannedFocusSession(active.id, 1_950_000L))
            assertEquals(1, source.productivityDao().getAllFocusSessions().size)

            SparkBackupManager.export(context, source, Uri.fromFile(file))
            SparkBackupManager.import(context, target, Uri.fromFile(file))

            val restoredTasks = target.taskDao().getAllTasks()
            val restoredPlans = target.weeklyPlanningDao().getAllPlans()
            val restoredCapacities = target.weeklyPlanningDao().getAllCapacities().associateBy { it.date }
            val restoredFocus = target.productivityDao().getAllFocusSessions().single()

            assertEquals(1, restoredTasks.size)
            assertEquals(dueDate, restoredTasks.single().dueDate)
            assertEquals(2, restoredPlans.size)
            assertEquals(2, target.weeklyPlanningDao().getAllPlanHistory().size)
            assertEquals(listOf(tuesday.toString(), thursday.toString()), restoredPlans.map { it.plannedDate }.sorted())
            assertEquals(25, restoredPlans.first { it.plannedDate == tuesday.toString() }.estimatedMinutes)
            assertEquals(25, restoredPlans.first { it.plannedDate == thursday.toString() }.estimatedMinutes)
            assertEquals(30, restoredCapacities[tuesday.toString()]?.capacityMinutes)
            assertEquals(45, restoredCapacities[thursday.toString()]?.capacityMinutes)
            assertEquals(taskId, restoredFocus.linkedTaskId)
            val restoredPlanId = plannedFocusPlanId(restoredFocus.mode)
            assertEquals(tuesdayPlanId, restoredPlanId)
            val linkedPlan = restoredPlans.single { it.id == restoredPlanId }
            assertEquals(taskId, linkedPlan.taskId)
            assertEquals(tuesday.toString(), linkedPlan.plannedDate)
            assertEquals(900L, restoredFocus.actualDurationSeconds)
        } finally {
            source.close()
            target.close()
            file.delete()
        }
    }

    @Test
    fun plannedTimerPauseResumeSurvivesReopenExcludesPausedTimeAndFinishesOnce() = runBlocking {
        val name = "planned-timer-reopen-test.db"
        context.deleteDatabase(name)
        val start = 1_000_000L
        try {
            var db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
                .addMigrations(*SparkDatabaseFactory.migrations).allowMainThreadQueries().build()
            val taskId = db.taskDao().insert(TaskEntity(title = "Read", dueDate = "2026-12-04"))
            val planId = WeeklyPlanningRepository(db.weeklyPlanningDao())
                .schedule(taskId, LocalDate.parse("2026-12-01"), 25)
            val repository = ProductivityRepository(db.productivityDao())
            val active = repository.startPlannedFocusSession(planId, taskId, 25, start)
            assertEquals(1, repository.updateFocusPause(active.id, start + 600_000L, 0L))
            db.close()

            db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
                .addMigrations(*SparkDatabaseFactory.migrations).allowMainThreadQueries().build()
            var restored = db.productivityDao().findActiveFocusSession()!!
            assertEquals(active.id, restored.id)
            assertEquals(600L, focusElapsedSeconds(restored, start + 1_200_000L))
            val resumedRepository = ProductivityRepository(db.productivityDao())
            assertEquals(1, resumedRepository.updateFocusPause(active.id, null, 300L))
            db.close()

            db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
                .addMigrations(*SparkDatabaseFactory.migrations).allowMainThreadQueries().build()
            restored = db.productivityDao().findActiveFocusSession()!!
            assertEquals(plannedFocusMode(planId), restored.mode)
            assertEquals(900L, focusElapsedSeconds(restored, start + 1_200_000L))
            val finishRepository = ProductivityRepository(db.productivityDao())
            assertEquals(900L, finishRepository.finishPlannedFocusSession(active.id, start + 1_200_000L))
            assertEquals(null, finishRepository.finishPlannedFocusSession(active.id, start + 1_260_000L))
            assertEquals(1, db.productivityDao().getAllFocusSessions().size)
            assertEquals(900L, db.productivityDao().getAllFocusSessions().single().actualDurationSeconds)
            assertEquals(false, db.taskDao().findById(taskId)?.completed)
            assertEquals(0, db.productivityDao().getAllTaskHistory().size)
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun oldVersionOneBackupWithoutPlanningCollectionsStillImports() = runBlocking {
        val source = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val target = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java)
            .allowMainThreadQueries().build()
        val file = File(context.cacheDir, "planner-legacy-backup.json")
        try {
            source.taskDao().insert(TaskEntity(title = "Legacy task", dueDate = "2026-12-04"))
            SparkBackupManager.export(context, source, Uri.fromFile(file))
            val oldRoot = JSONObject(file.readText(Charsets.UTF_8))
            oldRoot.remove("taskPlans")
            oldRoot.remove("dayCapacities")
            oldRoot.remove("taskPlanHistory")
            file.writeText(oldRoot.toString(), Charsets.UTF_8)

            SparkBackupManager.import(context, target, Uri.fromFile(file))

            assertEquals(1, target.taskDao().getAllTasks().size)
            assertEquals(emptyList<TaskPlanEntity>(), target.weeklyPlanningDao().getAllPlans())
            assertEquals(emptyList<DayCapacityEntity>(), target.weeklyPlanningDao().getAllCapacities())
        } finally {
            source.close()
            target.close()
            file.delete()
        }
    }
}
