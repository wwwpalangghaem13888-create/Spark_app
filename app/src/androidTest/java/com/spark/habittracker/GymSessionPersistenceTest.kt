package com.spark.habittracker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GymSessionPersistenceTest {

    @Test
    fun concurrentStartRequestsReuseOneActiveSession() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Strength", dayOfWeek = "SATURDAY")
            )
            val workout = dao.getAllWorkouts().single { it.id == workoutId }

            val sessionIds = coroutineScope {
                (1..8).map {
                    async(Dispatchers.IO) { dao.getOrCreateActiveSession(workout) }
                }.awaitAll()
            }

            assertEquals(1, sessionIds.distinct().size)
            assertEquals(1, dao.getAllSessions().count { it.endedAt == null })
        } finally {
            db.close()
        }
    }

    @Test
    fun unfinishedSessionIsRecoveredAfterDatabaseReopen() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "gym-session-recovery-test.db"
        context.deleteDatabase(databaseName)

        val firstDb = Room.databaseBuilder(context, SparkDatabase::class.java, databaseName).build()
        val sessionId: Long
        try {
            val dao = firstDb.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Recovery", dayOfWeek = "MONDAY")
            )
            val workout = dao.getAllWorkouts().single { it.id == workoutId }
            sessionId = dao.getOrCreateActiveSession(workout)
        } finally {
            firstDb.close()
        }

        val reopenedDb = Room.databaseBuilder(context, SparkDatabase::class.java, databaseName).build()
        try {
            val recovered = reopenedDb.gymDao().getActiveSession()
            assertNotNull(recovered)
            assertEquals(sessionId, recovered?.id)
            assertNull(recovered?.endedAt)
        } finally {
            reopenedDb.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun duplicateExerciseNamesAreRejectedIgnoringCaseAndWhitespace() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Strength", dayOfWeek = "SATURDAY")
            )
            dao.insertExerciseIfUnique(
                GymExerciseEntity(workoutId = workoutId, name = "Bench Press", muscleGroup = "Chest")
            )

            var duplicateRejected = false
            try {
                dao.insertExerciseIfUnique(
                    GymExerciseEntity(workoutId = workoutId, name = " bench press ", muscleGroup = "Chest")
                )
            } catch (expected: IllegalArgumentException) {
                duplicateRejected = true
            }

            assertEquals(true, duplicateRejected)
            assertEquals(1, dao.getAllExercises().count { it.workoutId == workoutId })
        } finally {
            db.close()
        }
    }

    
    @Test
    fun recordSetRejectsInvalidSetNumberAndMetricsWithoutPersistingData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Validation", dayOfWeek = "TUESDAY")
            )
            val workout = dao.getAllWorkouts().single { it.id == workoutId }
            val sessionId = dao.getOrCreateActiveSession(workout)
            val repository = GymRepository(dao)

            val invalidOperations: List<suspend () -> Unit> = listOf(
                { repository.recordSet(sessionId, "Squat", 0, 60.0, 8, null, null) },
                { repository.recordSet(sessionId, "Squat", 1, Double.NaN, 8, null, null) },
                { repository.recordSet(sessionId, "Squat", 1, -1.0, 8, null, null) },
                { repository.recordSet(sessionId, "Squat", 1, 60.0, 0, null, null) },
                { repository.recordSet(sessionId, "Squat", 1, 60.0, 8, 11.0, null) },
                { repository.recordSet(sessionId, "Squat", 1, 60.0, 8, null, 11) }
            )

            invalidOperations.forEach { operation ->
                var rejected = false
                try {
                    operation()
                } catch (_: IllegalArgumentException) {
                    rejected = true
                }
                assertEquals(true, rejected)
            }
            assertEquals(0, dao.getAllSets().size)
        } finally {
            db.close()
        }
    }
}
