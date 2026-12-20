package com.spark.habittracker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class WeeklyPlanningPersistenceTest {
    @Test
    fun movingIntoAnAlreadyScheduledDateIsRejectedWithoutLosingEitherPlan() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "weekly-plan-collision-test.db"
        context.deleteDatabase(databaseName)
        try {
            val db = Room.databaseBuilder(context, SparkDatabase::class.java, databaseName)
                .addMigrations(*SparkDatabaseFactory.migrations)
                .allowMainThreadQueries()
                .build()
            val taskId = db.taskDao().insert(TaskEntity(title = "Math practice"))
            val repository = WeeklyPlanningRepository(db.weeklyPlanningDao())
            val monday = LocalDate.parse("2026-12-07")
            val tuesday = monday.plusDays(1)
            val firstPlan = repository.schedule(taskId, monday, 30)
            val secondPlan = repository.schedule(taskId, tuesday, 45)

            assertEquals(false, repository.move(firstPlan, tuesday))
            val plans = db.weeklyPlanningDao().getAllPlans().sortedBy { it.plannedDate }
            assertEquals(2, plans.size)
            assertEquals(monday.toString(), plans[0].plannedDate)
            assertEquals(30, plans[0].estimatedMinutes)
            assertEquals(tuesday.toString(), plans[1].plannedDate)
            assertEquals(45, plans[1].estimatedMinutes)
            db.close()
        } finally {
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun assigningAndMovingExistingTaskPersistsAfterReopenWithoutChangingDeadline() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "weekly-plan-persistence-test.db"
        context.deleteDatabase(databaseName)
        try {
            var db = Room.databaseBuilder(context, SparkDatabase::class.java, databaseName)
                .addMigrations(*SparkDatabaseFactory.migrations)
                .allowMainThreadQueries()
                .build()
            val dueDate = "2026-12-10"
            val taskId = db.taskDao().insert(TaskEntity(title = "Language study", dueDate = dueDate))
            val repository = WeeklyPlanningRepository(db.weeklyPlanningDao())
            val tuesday = LocalDate.parse("2026-12-01")
            val wednesday = tuesday.plusDays(1)
            val planId = repository.schedule(taskId, tuesday, 25)
            assertEquals(planId, repository.schedule(taskId, tuesday, 25))
            repository.setCapacity(tuesday, 30)
            assertEquals(true, repository.move(planId, wednesday))
            db.close()

            db = Room.databaseBuilder(context, SparkDatabase::class.java, databaseName)
                .addMigrations(*SparkDatabaseFactory.migrations)
                .allowMainThreadQueries()
                .build()
            val savedPlan = db.weeklyPlanningDao().getAllPlans().single()
            assertEquals(wednesday.toString(), savedPlan.plannedDate)
            assertEquals(25, savedPlan.estimatedMinutes)
            assertEquals(30, db.weeklyPlanningDao().getAllCapacities().single().capacityMinutes)
            assertEquals(dueDate, db.taskDao().findById(taskId)?.dueDate)
        } finally {
            context.deleteDatabase(databaseName)
        }
    }
}
