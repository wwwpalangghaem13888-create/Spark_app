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
    fun exerciseReorderingSwapsPositionsWithoutChangingExerciseIdentity() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), SparkDatabase::class.java
        ).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(GymWorkoutEntity(name = "Order", dayOfWeek = "SATURDAY"))
            val first = dao.insertExercise(GymExerciseEntity(workoutId = workoutId, name = "Bench", muscleGroup = "Chest", position = 0))
            val second = dao.insertExercise(GymExerciseEntity(workoutId = workoutId, name = "Row", muscleGroup = "Back", position = 1))
            GymRepository(dao).moveExercise(second, -1)
            val ordered = dao.getAllExercises().filter { it.workoutId == workoutId }.sortedBy { it.position }
            assertEquals(listOf(second, first), ordered.map { it.id })
            assertEquals(setOf("Bench", "Row"), ordered.map { it.name }.toSet())
        } finally {
            db.close()
        }
    }

    @Test
    fun warmupSetIsPersistedAndExcludedFromTrainingVolume() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(), SparkDatabase::class.java
        ).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(GymWorkoutEntity(name = "Warmup", dayOfWeek = "MONDAY"))
            val sessionId = dao.getOrCreateActiveSession(dao.getAllWorkouts().single { it.id == workoutId })
            GymRepository(dao).recordSet(sessionId, "Squat", 1, 40.0, 10, null, null, isWarmup = true)
            val stored = dao.getAllSets().single()
            assertEquals(true, stored.isWarmup)
            assertEquals(0.0, gymSetVolume(stored), 0.0)
        } finally {
            db.close()
        }
    }

    @Test
    fun repositoryPersistsSupersetDropsetAndCardioMetrics() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(GymWorkoutEntity(name = "Mixed", dayOfWeek = "SATURDAY"))
            val sessionId = dao.getOrCreateActiveSession(dao.getAllWorkouts().single { it.id == workoutId })
            val repository = GymRepository(dao)
            repository.recordSet(
                sessionId, "Bench", 1, 50.0, 10, 8.0, 2,
                setType = GYM_SET_TYPE_SUPERSET, groupLabel = "Pair A"
            )
            repository.recordSet(
                sessionId, "Bench", 2, 35.0, 12, null, null,
                setType = GYM_SET_TYPE_DROPSET, groupLabel = "Finisher"
            )
            repository.recordSet(
                sessionId, "Bike", 1, 0.0, 1, null, null,
                setType = GYM_SET_TYPE_CARDIO, durationSeconds = 900, distanceMeters = 4_000.0
            )
            val allSets = dao.getAllSets()
            val sets = allSets.associateBy { it.setType }
            assertEquals("Pair A", sets.getValue(GYM_SET_TYPE_SUPERSET).groupLabel)
            assertEquals("Finisher", sets.getValue(GYM_SET_TYPE_DROPSET).groupLabel)
            val cardio = sets.getValue(GYM_SET_TYPE_CARDIO)
            assertEquals(900, cardio.durationSeconds)
            assertEquals(4_000.0, cardio.distanceMeters!!, 0.0)
            assertEquals(3, sets.size)
            assertEquals(920.0, allSets.sumOf(::gymSetVolume), 0.0)
        } finally {
            db.close()
        }
    }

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
    fun starterPlanCreatesFourDistinctDaysAtomicallyAndOnlyOnce() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val repository = GymRepository(db.gymDao())
            val starter = listOf(
                "SATURDAY" to "Upper A",
                "MONDAY" to "Lower A",
                "TUESDAY" to "Upper B",
                "THURSDAY" to "Lower B"
            )
            repository.createStarterPlan(starter)
            repository.createStarterPlan(listOf(
                "SUNDAY" to "Replacement A",
                "WEDNESDAY" to "Replacement B",
                "FRIDAY" to "Replacement C",
                "MONDAY" to "Replacement D"
            ))

            val stored = db.gymDao().getAllWorkouts()
            assertEquals(4, stored.size)
            assertEquals(4, stored.map { it.dayOfWeek }.distinct().size)
            assertEquals(setOf("Upper A", "Lower A", "Upper B", "Lower B"), stored.map { it.name }.toSet())
        } finally {
            db.close()
        }
    }

    @Test
    fun workoutsAndExercisesCanBeEditedWithoutCreatingDuplicateNames() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Upper A", dayOfWeek = "SATURDAY")
            )
            val repository = GymRepository(dao)
            val exercises = listOf(
                GymExerciseEntity(workoutId = workoutId, name = "Bench Press", muscleGroup = "Chest"),
                GymExerciseEntity(workoutId = workoutId, name = "Row", muscleGroup = "Back")
            )
            exercises.forEach { dao.insertExercise(it) }
            val stored = dao.getAllExercises().first { it.name == "Bench Press" }
            val historySessionId = dao.insertSession(
                GymSessionEntity(
                    workoutId = workoutId,
                    workoutName = "Upper A",
                    startedAt = 1_000L,
                    endedAt = 2_000L
                )
            )
            dao.insertSet(
                GymSetEntity(
                    sessionId = historySessionId,
                    exerciseName = "Bench Press",
                    setNumber = 1,
                    weightKg = 40.0,
                    reps = 10
                )
            )

            repository.updateWorkout(
                dao.getAllWorkouts().single(),
                name = "Upper Body",
                dayOfWeek = "THURSDAY"
            )
            repository.updateExercise(stored, name = "Incline Press", muscleGroup = "Upper Chest")

            var duplicateRejected = false
            try {
                repository.updateExercise(stored.copy(name = "Incline Press"), name = " row ", muscleGroup = "Back")
            } catch (_: IllegalArgumentException) {
                duplicateRejected = true
            }

            assertEquals("Upper Body", dao.getAllWorkouts().single().name)
            assertEquals("THURSDAY", dao.getAllWorkouts().single().dayOfWeek)
            assertEquals("Incline Press", dao.getAllExercises().first { it.id == stored.id }.name)
            assertEquals("Incline Press", dao.getAllSets().single().exerciseName)
            assertEquals(true, duplicateRejected)
            assertEquals(2, dao.getAllExercises().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun workoutWithSessionHistoryCannotBeDeleted() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(
                GymWorkoutEntity(name = "Preserve History", dayOfWeek = "MONDAY")
            )
            val workout = dao.getAllWorkouts().single()
            dao.insertSession(
                GymSessionEntity(
                    workoutId = workoutId,
                    workoutName = workout.name,
                    startedAt = 1_000L,
                    endedAt = 2_000L
                )
            )
            var deletionRejected = false
            try {
                GymRepository(dao).deleteWorkout(workout)
            } catch (_: IllegalArgumentException) {
                deletionRejected = true
            }
            assertEquals(true, deletionRejected)
            assertEquals(1, dao.getAllWorkouts().size)
            assertEquals(1, dao.getAllSessions().size)
        } finally {
            db.close()
        }
    }

    @Test
    fun completedSessionRejectsAdditionalSets() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val dao = db.gymDao()
            val workoutId = dao.insertWorkout(GymWorkoutEntity(name = "Finished", dayOfWeek = "FRIDAY"))
            val workout = dao.getAllWorkouts().single { it.id == workoutId }
            val sessionId = dao.getOrCreateActiveSession(workout)
            val session = requireNotNull(dao.getActiveSession())
            GymRepository(dao).finishSession(session)

            var rejected = false
            try {
                GymRepository(dao).recordSet(sessionId, "Deadlift", 1, 80.0, 5, null, null)
            } catch (_: IllegalArgumentException) {
                rejected = true
            }
            assertEquals(true, rejected)
            assertEquals(0, dao.getAllSets().size)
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
