package com.spark.habittracker

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SparkBackupManagerValidationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, SparkDatabase::class.java).build()
    private val backupFile = File(context.cacheDir, "backup-validation-test.json")

    @After
    fun tearDown() {
        db.close()
        backupFile.delete()
    }

    @Test
    fun rejectsInvalidScheduledDayEvenWhenReminderTimeIsValidAndPreservesDatabase() = runBlocking {
        val existing = HabitEntity(
            id = 1L, title = "Existing", note = "", category = "General",
            createdAt = 1L, scheduledDays = "MONDAY", reminderTime = ""
        )
        db.habitDao().insertHabit(existing)
        writeBackup(scheduledDays = "NOT_A_DAY", reminderTime = "09:00")

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { SparkBackupManager.import(context, db, Uri.fromFile(backupFile)) }
        }
        assertEquals(listOf(existing), db.habitDao().getAllHabits())
    }

    @Test
    fun acceptsValidScheduledDaysWithEmptyReminderTime() = runBlocking {
        writeBackup(scheduledDays = "MONDAY,TUESDAY", reminderTime = "")

        assertEquals(1, SparkBackupManager.import(context, db, Uri.fromFile(backupFile)))
        assertEquals("MONDAY,TUESDAY", db.habitDao().getAllHabits().single().scheduledDays)
    }

    @Test
    fun acceptsValidScheduledDaysWithValidReminderTime() = runBlocking {
        writeBackup(scheduledDays = "MONDAY,TUESDAY", reminderTime = "09:00")

        assertEquals(1, SparkBackupManager.import(context, db, Uri.fromFile(backupFile)))
        assertEquals("09:00", db.habitDao().getAllHabits().single().reminderTime)
    }

    private fun writeBackup(scheduledDays: String, reminderTime: String) {
        val habit = JSONObject()
            .put("id", 2L)
            .put("title", "Imported")
            .put("note", "")
            .put("category", "General")
            .put("createdAt", 2L)
            .put("scheduledDays", scheduledDays)
            .put("reminderTime", reminderTime)
            .put("isEnabled", true)
        val root = JSONObject()
            .put("format", "spark-backup")
            .put("version", 1)
            .put("habits", JSONArray().put(habit))
        listOf(
            "habitLogs", "tasks", "subtasks", "taskHistory", "goals",
            "goalTaskLinks", "goalHabitLinks", "focusSessions", "reminders"
        ).forEach { root.put(it, JSONArray()) }
        backupFile.writeText(root.toString(), Charsets.UTF_8)
    }
}
