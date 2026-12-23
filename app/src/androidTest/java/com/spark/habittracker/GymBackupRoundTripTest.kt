package com.spark.habittracker

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ProviderInfo
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.test.mock.MockContentResolver
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class GymBackupRoundTripTest {
    @Test
    fun exportAndImportPreserveWorkoutExerciseSessionAndSetData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val backupFile = File(context.cacheDir, "spark-gym-backup-roundtrip.json")
        backupFile.delete()

        val provider = BackupRoundTripProvider(backupFile)
        provider.attachInfo(context, ProviderInfo().apply { authority = BACKUP_AUTHORITY })
        val resolver = MockContentResolver().apply { addProvider(BACKUP_AUTHORITY, provider) }
        val backupContext = object : ContextWrapper(context) {
            override fun getContentResolver(): ContentResolver = resolver
        }
        val backupUri = Uri.parse("content://$BACKUP_AUTHORITY/backup.json")

        val source = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        val restored = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
        try {
            val gym = source.gymDao()
            val workoutId = gym.insertWorkout(
                GymWorkoutEntity(name = "Push", dayOfWeek = "SATURDAY", position = 0)
            )
            val exerciseId = gym.insertExercise(
                GymExerciseEntity(workoutId = workoutId, name = "Bench Press", muscleGroup = "Chest", position = 0)
            )
            val sessionId = gym.insertSession(
                GymSessionEntity(
                    workoutId = workoutId,
                    workoutName = "Push",
                    startedAt = 1_800_000_000_000L,
                    endedAt = 1_800_000_360_000L,
                    notes = "Round-trip test"
                )
            )
            val setId = gym.insertSet(
                GymSetEntity(
                    sessionId = sessionId,
                    exerciseName = "Bench Press",
                    setNumber = 1,
                    weightKg = 60.0,
                    reps = 8,
                    rpe = 8.0,
                    rir = 2,
                    isWarmup = false,
                    createdAt = 1_800_000_100_000L
                )
            )
            val supersetId = gym.insertSet(
                GymSetEntity(
                    sessionId = sessionId, exerciseName = "Bench Press", setNumber = 2,
                    weightKg = 55.0, reps = 10, setType = GYM_SET_TYPE_SUPERSET, groupLabel = "A"
                )
            )
            val dropsetId = gym.insertSet(
                GymSetEntity(
                    sessionId = sessionId, exerciseName = "Bench Press", setNumber = 3,
                    weightKg = 40.0, reps = 12, setType = GYM_SET_TYPE_DROPSET, groupLabel = "Finisher"
                )
            )
            val cardioId = gym.insertSet(
                GymSetEntity(
                    sessionId = sessionId, exerciseName = "Treadmill", setNumber = 1,
                    weightKg = 0.0, reps = 1, setType = GYM_SET_TYPE_CARDIO,
                    durationSeconds = 1_200, distanceMeters = 3_000.0
                )
            )

            SparkBackupManager.export(backupContext, source, backupUri)
            val restoredCount = SparkBackupManager.import(backupContext, restored, backupUri)

            assertEquals(7, restoredCount)
            assertEquals(gym.getAllWorkouts(), restored.gymDao().getAllWorkouts())
            assertEquals(gym.getAllExercises(), restored.gymDao().getAllExercises())
            assertEquals(gym.getAllSessions(), restored.gymDao().getAllSessions())
            assertEquals(gym.getAllSets(), restored.gymDao().getAllSets())
            assertEquals(workoutId, restored.gymDao().getAllWorkouts().single().id)
            assertEquals(exerciseId, restored.gymDao().getAllExercises().single().id)
            assertEquals(sessionId, restored.gymDao().getAllSessions().single().id)
            assertEquals(setId, restored.gymDao().getAllSets().first { it.id == setId }.id)
            assertEquals(supersetId, restored.gymDao().getAllSets().first { it.id == supersetId }.id)
            assertEquals(dropsetId, restored.gymDao().getAllSets().first { it.id == dropsetId }.id)
            val restoredCardio = restored.gymDao().getAllSets().first { it.id == cardioId }
            assertEquals(GYM_SET_TYPE_CARDIO, restoredCardio.setType)
            assertEquals(1_200, restoredCardio.durationSeconds)
            assertEquals(3_000.0, restoredCardio.distanceMeters!!, 0.0)
        } finally {
            source.close()
            restored.close()
            backupFile.delete()
        }
    }

    private class BackupRoundTripProvider(private val file: File) : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun getType(uri: Uri): String = "application/json"

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?
        ): Cursor? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? = null

        override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?
        ): Int = 0

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
            val flags = if (mode.contains("w")) {
                ParcelFileDescriptor.MODE_CREATE or
                    ParcelFileDescriptor.MODE_TRUNCATE or
                    ParcelFileDescriptor.MODE_READ_WRITE
            } else {
                ParcelFileDescriptor.MODE_READ_ONLY
            }
            return ParcelFileDescriptor.open(file, flags)
        }
    }

    private companion object {
        const val BACKUP_AUTHORITY = "com.spark.habittracker.test.backup"
    }
}
