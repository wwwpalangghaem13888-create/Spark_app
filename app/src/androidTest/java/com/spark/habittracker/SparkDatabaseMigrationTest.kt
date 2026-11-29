package com.spark.habittracker

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a populated on-disk v7 schema, then opens it through the production
 * migration registry. This directly exercises the full 7 -> 9 migration chain
 * without relying on an empty/current-schema database.
 */
@RunWith(AndroidJUnit4::class)
class SparkDatabaseMigrationTest {

    /**
     * Independent 8 -> 9 migration test.
     *
     * The v8 fixture is synthesized from the v7 fixture plus the exact
     * MIGRATION_7_8 DDL and v8 planner entities from the PR #8 base commit:
     * 1571a26e1fcd645afcd3b2bae46d126cccc6cc1b.
     *
     * No v9 database is created here and user_version is never downgraded.
     */
    @Test
    fun migratesRealVersionEightPlannerDataAndPreservesPlannedFocusRelation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "room-migration-8-to-9.db"
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        context.deleteDatabase(name)

        createVersionEightDatabase(file.absolutePath)

        // Prove the fixture is genuinely v8 before handing it to Room v9.
        val beforeUpgrade = SQLiteDatabase.openDatabase(
            file.absolutePath, null, SQLiteDatabase.OPEN_READONLY
        )
        try {
            assertEquals(8, beforeUpgrade.version)
            assertEquals(2L, scalarLong(beforeUpgrade, "SELECT COUNT(*) FROM task_plans"))
            assertEquals(1L, scalarLong(beforeUpgrade, "SELECT COUNT(*) FROM day_capacities"))
            assertEquals(1L, scalarLong(beforeUpgrade, "SELECT COUNT(*) FROM focus_sessions"))
        } finally {
            beforeUpgrade.close()
        }

        val db = Room.databaseBuilder(context, SparkDatabase::class.java, name)
            .addMigrations(*SparkDatabaseFactory.migrations)
            .allowMainThreadQueries()
            .build()

        try {
            assertEquals(9, db.openHelper.writableDatabase.version.toInt())

            val task = db.taskDao().findById(20L)
            assertEquals("2026-11-07", task?.dueDate)

            val plans = db.weeklyPlanningDao().getAllPlans().sortedBy { it.id }
            assertEquals(2, plans.size)
            assertEquals(81L, plans[0].id)
            assertEquals(20L, plans[0].taskId)
            assertEquals("2026-11-03", plans[0].plannedDate)
            assertEquals(25, plans[0].estimatedMinutes)
            assertEquals(82L, plans[1].id)
            assertEquals(20L, plans[1].taskId)
            assertEquals("2026-11-05", plans[1].plannedDate)
            assertEquals(40, plans[1].estimatedMinutes)

            val capacities = db.weeklyPlanningDao().getAllCapacities()
            assertEquals(1, capacities.size)
            assertEquals("2026-11-03", capacities.single().date)
            assertEquals(60, capacities.single().capacityMinutes)

            val focus = db.productivityDao().getAllFocusSessions().single()
            assertEquals(60L, focus.id)
            assertEquals(900L, focus.actualDurationSeconds)
            assertEquals(20L, focus.linkedTaskId)
            assertEquals(plannedFocusMode(81L), focus.mode)
            assertEquals(81L, plannedFocusPlanId(focus.mode))

            // v9 backfills one immutable snapshot for each pre-existing v8 plan.
            val history = db.weeklyPlanningDao().getAllPlanHistory()
            assertEquals(2, history.size)
            assertEquals(setOf(81L, 82L), history.mapNotNull { it.sourcePlanId }.toSet())
            assertEquals(
                "2026-11-03",
                history.single { it.sourcePlanId == 81L }.plannedDate
            )
            assertEquals(
                25,
                history.single { it.sourcePlanId == 81L }.estimatedMinutes
            )
            assertEquals(
                "2026-11-05",
                history.single { it.sourcePlanId == 82L }.plannedDate
            )
            assertEquals(
                40,
                history.single { it.sourcePlanId == 82L }.estimatedMinutes
            )
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    private fun scalarLong(database: SQLiteDatabase, query: String): Long {
        database.rawQuery(query, null).use { cursor ->
            check(cursor.moveToFirst())
            return cursor.getLong(0)
        }
    }

    /**
     * Rebuilds v8 by running the existing v7 fixture, then applying the exact
     * v7 -> v8 SQL from SparkDatabase.MIGRATION_7_8 at base SHA
     * 1571a26e1fcd645afcd3b2bae46d126cccc6cc1b (WeeklyPlanning.kt /
     * SparkDatabase.kt). The inserted values are synthetic and contain no
     * personal data.
     */
    private fun createVersionEightDatabase(path: String) {
        createVersionSevenDatabase(path)
        val legacy = SQLiteDatabase.openDatabase(
            path, null, SQLiteDatabase.OPEN_READWRITE
        )
        try {
            // Exact DDL from the PR #8 base branch's v8 migration.
            legacy.execSQL("""
                CREATE TABLE task_plans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    taskId INTEGER NOT NULL,
                    plannedDate TEXT NOT NULL,
                    estimatedMinutes INTEGER,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    FOREIGN KEY(taskId) REFERENCES tasks(id)
                        ON UPDATE NO ACTION ON DELETE CASCADE
                )
            """.trimIndent())
            legacy.execSQL(
                "CREATE UNIQUE INDEX index_task_plans_taskId_plannedDate " +
                    "ON task_plans(taskId, plannedDate)"
            )
            legacy.execSQL(
                "CREATE INDEX index_task_plans_plannedDate ON task_plans(plannedDate)"
            )
            legacy.execSQL("""
                CREATE TABLE day_capacities (
                    date TEXT NOT NULL PRIMARY KEY,
                    capacityMinutes INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
            """.trimIndent())

            legacy.execSQL("""
                INSERT INTO task_plans
                    (id, taskId, plannedDate, estimatedMinutes, createdAt, updatedAt)
                VALUES
                    (81, 20, '2026-11-03', 25, 1000, 1000),
                    (82, 20, '2026-11-05', 40, 1000, 1000)
            """.trimIndent())
            legacy.execSQL("""
                INSERT INTO day_capacities (date, capacityMinutes, updatedAt)
                VALUES ('2026-11-03', 60, 1000)
            """.trimIndent())
            // The focus session is attached to planned session 81 by the
            // production plannedFocusMode(planId) encoding and linked to task 20.
            legacy.execSQL("""
                UPDATE focus_sessions
                SET mode = 'PLANNED:81',
                    actualDurationSeconds = 900,
                    completed = 1,
                    endedAt = 1900
                WHERE id = 60 AND linkedTaskId = 20
            """.trimIndent())
            legacy.execSQL("PRAGMA user_version = 8")
        } finally {
            legacy.close()
        }
    }

    @Test
    fun migratesVersionSevenWithoutLosingTasksDeadlinesHistoryOrFocusAndEnforcesRelations() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("spark_tracker.db")
        file.parentFile?.mkdirs()
        file.delete()
        createVersionSevenDatabase(file.absolutePath)

        val db = Room.databaseBuilder(context, SparkDatabase::class.java, "spark_tracker.db")
            .addMigrations(*SparkDatabaseFactory.migrations)
            .build()

        try {
            val sql = db.openHelper.writableDatabase
            assertEquals(9, sql.version.toInt())

            assertEquals(1, db.habitDao().getAllHabits().size)
            assertEquals(1, db.habitDao().getAllLogs().size)
            assertEquals(1, db.taskDao().getAllTasks().size)
            assertEquals("2026-11-07", db.taskDao().getAllTasks().single().dueDate)
            assertTrue(db.weeklyPlanningDao().getAllPlans().isEmpty())
            assertTrue(db.weeklyPlanningDao().getAllCapacities().isEmpty())
            assertEquals(1, db.productivityDao().getAllSubtasks().size)
            assertEquals(1, db.productivityDao().getAllTaskHistory().size)
            assertEquals(1, db.productivityDao().getAllTaskHistory().count { it.taskId == 20L && it.completed })
            assertEquals(1, db.productivityDao().getAllGoals().size)
            assertEquals(1, db.productivityDao().getAllGoalTaskLinks().size)
            assertEquals(1, db.productivityDao().getAllGoalHabitLinks().size)
            assertEquals(1, db.productivityDao().getAllFocusSessions().size)
            assertEquals(4, db.productivityDao().getAllReminders().size)
            assertFalse(db.productivityDao().getAllReminders().single { it.id == 73L }.enabled)

            val migratedSession = db.productivityDao().getAllFocusSessions().single()
            assertEquals(20L, migratedSession.linkedTaskId)

            val foreignKeyViolations = sql.query("PRAGMA foreign_key_check")
            try {
                assertFalse("Migrated database must have no foreign-key violations", foreignKeyViolations.moveToFirst())
            } finally {
                foreignKeyViolations.close()
            }

            // Permanent task deletion cascades dependent task data and goal links,
            // nulls the focus-session link, and removes task-owned reminders.
            assertEquals(1, db.taskDao().deletePermanently(20L))
            assertTrue(db.productivityDao().getAllSubtasks().isEmpty())
            assertTrue(db.productivityDao().getAllTaskHistory().isEmpty())
            assertTrue(db.productivityDao().getAllGoalTaskLinks().isEmpty())
            assertNull(db.productivityDao().getAllFocusSessions().single().linkedTaskId)
            assertTrue(db.productivityDao().getAllReminders().none { it.ownerType == "TASK" && it.ownerId == 20L })
            assertTrue(db.productivityDao().getAllReminders().any { it.id == 73L && !it.enabled })

            // Habit deletion is one transaction and cascades logs, goal links and reminders.
            assertEquals(1, db.habitDao().deleteHabitAndDependents(10L))
            assertTrue(db.habitDao().getAllLogs().isEmpty())
            assertTrue(db.productivityDao().getAllGoalHabitLinks().isEmpty())
            assertTrue(db.productivityDao().getAllReminders().none { it.ownerType == "HABIT" })

            var invalidReminderRejected = false
            try {
                db.productivityDao().insertReminder(
                    ReminderEntity(ownerType = "TASK", ownerId = 999L, triggerAt = 2_000L)
                )
            } catch (_: SQLiteConstraintException) {
                invalidReminderRejected = true
            }
            assertTrue("A reminder must not reference a missing owner", invalidReminderRejected)
        } finally {
            db.close()
            file.delete()
        }
    }

    internal fun createVersionSevenDatabase(path: String) {
        val legacy = SQLiteDatabase.openOrCreateDatabase(path, null)
        try {
            legacy.execSQL("PRAGMA foreign_keys = ON")
            legacy.execSQL("""CREATE TABLE habits (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL, note TEXT NOT NULL, category TEXT NOT NULL,
                createdAt INTEGER NOT NULL, scheduledDays TEXT NOT NULL,
                reminderTime TEXT NOT NULL, isEnabled INTEGER NOT NULL
            )""")
            legacy.execSQL("""CREATE TABLE habit_logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                habitId INTEGER NOT NULL, date TEXT NOT NULL, isCompleted INTEGER NOT NULL,
                completionTimestamp INTEGER NOT NULL,
                FOREIGN KEY(habitId) REFERENCES habits(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE UNIQUE INDEX index_habit_logs_habitId_date ON habit_logs(habitId, date)")
            legacy.execSQL("""CREATE TABLE user_settings (
                id INTEGER NOT NULL PRIMARY KEY, theme TEXT NOT NULL,
                accent TEXT NOT NULL, reducedMotion INTEGER NOT NULL
            )""")
            legacy.execSQL("""CREATE TABLE tasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                title TEXT NOT NULL, description TEXT NOT NULL, category TEXT NOT NULL,
                dueDate TEXT, startAt INTEGER, endAt INTEGER, recurrenceRule TEXT,
                recurrenceParentId INTEGER, priority INTEGER NOT NULL, tags TEXT NOT NULL,
                completed INTEGER NOT NULL, completedAt INTEGER, archived INTEGER NOT NULL,
                createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL, reminderAt INTEGER
            )""")
            legacy.execSQL("CREATE INDEX index_tasks_dueDate ON tasks(dueDate)")
            legacy.execSQL("CREATE INDEX index_tasks_archived_completed ON tasks(archived, completed)")
            legacy.execSQL("CREATE INDEX index_tasks_priority ON tasks(priority)")
            legacy.execSQL("""CREATE TABLE task_subtasks (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, taskId INTEGER NOT NULL,
                title TEXT NOT NULL, isCompleted INTEGER NOT NULL, position INTEGER NOT NULL,
                createdAt INTEGER NOT NULL,
                FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE INDEX index_task_subtasks_taskId ON task_subtasks(taskId)")
            legacy.execSQL("""CREATE TABLE task_completion_history (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, taskId INTEGER NOT NULL,
                completed INTEGER NOT NULL, activityDate TEXT NOT NULL, completedAt INTEGER NOT NULL,
                FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE INDEX index_task_completion_history_taskId ON task_completion_history(taskId)")
            legacy.execSQL("CREATE INDEX index_task_completion_history_completedAt ON task_completion_history(completedAt)")
            legacy.execSQL("""CREATE TABLE goals (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL,
                description TEXT NOT NULL, category TEXT NOT NULL, targetValue REAL NOT NULL,
                unit TEXT NOT NULL, period TEXT NOT NULL, startDate TEXT NOT NULL,
                targetDate TEXT, archived INTEGER NOT NULL, createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )""")
            legacy.execSQL("CREATE INDEX index_goals_targetDate ON goals(targetDate)")
            legacy.execSQL("CREATE INDEX index_goals_archived ON goals(archived)")
            legacy.execSQL("""CREATE TABLE goal_task_links (
                goalId INTEGER NOT NULL, taskId INTEGER NOT NULL, PRIMARY KEY(goalId, taskId),
                FOREIGN KEY(goalId) REFERENCES goals(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(taskId) REFERENCES tasks(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE INDEX index_goal_task_links_taskId ON goal_task_links(taskId)")
            legacy.execSQL("""CREATE TABLE goal_habit_links (
                goalId INTEGER NOT NULL, habitId INTEGER NOT NULL, PRIMARY KEY(goalId, habitId),
                FOREIGN KEY(goalId) REFERENCES goals(id) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(habitId) REFERENCES habits(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )""")
            legacy.execSQL("CREATE INDEX index_goal_habit_links_habitId ON goal_habit_links(habitId)")
            legacy.execSQL("""CREATE TABLE focus_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, mode TEXT NOT NULL,
                startedAt INTEGER NOT NULL, plannedDurationSeconds INTEGER NOT NULL,
                actualDurationSeconds INTEGER NOT NULL, pausedAt INTEGER,
                accumulatedPausedSeconds INTEGER NOT NULL, completed INTEGER NOT NULL,
                endedAt INTEGER, linkedTaskId INTEGER
            )""")
            legacy.execSQL("CREATE INDEX index_focus_sessions_startedAt ON focus_sessions(startedAt)")
            legacy.execSQL("CREATE INDEX index_focus_sessions_completed ON focus_sessions(completed)")
            legacy.execSQL("""CREATE TABLE reminders (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, ownerType TEXT NOT NULL,
                ownerId INTEGER NOT NULL, triggerAt INTEGER NOT NULL, enabled INTEGER NOT NULL,
                snoozedUntil INTEGER, createdAt INTEGER NOT NULL
            )""")
            legacy.execSQL("CREATE INDEX index_reminders_ownerType_ownerId ON reminders(ownerType, ownerId)")
            legacy.execSQL("CREATE INDEX index_reminders_triggerAt ON reminders(triggerAt)")

            legacy.execSQL("INSERT INTO habits VALUES (10, 'Read', '', 'Study', 1000, 'MONDAY', '08:00', 1)")
            legacy.execSQL("INSERT INTO habit_logs VALUES (100, 10, '2026-11-06', 1, 1000)")
            legacy.execSQL("INSERT INTO user_settings VALUES (1, 'neon', 'violet', 0)")
            legacy.execSQL("""INSERT INTO tasks VALUES (
                20, 'Legacy task', '', 'General', '2026-11-07', NULL, NULL, NULL,
                NULL, 1, '', 0, NULL, 0, 1000, 1000, NULL
            )""")
            legacy.execSQL("INSERT INTO task_subtasks VALUES (30, 20, 'Subtask', 0, 0, 1000)")
            legacy.execSQL("INSERT INTO task_completion_history VALUES (40, 20, 1, '2026-11-06', 1000)")
            legacy.execSQL("""INSERT INTO goals VALUES (
                50, 'Goal', '', 'General', 5.0, 'tasks', 'CUSTOM',
                '2026-11-01', '2026-11-30', 0, 1000, 1000
            )""")
            legacy.execSQL("INSERT INTO goal_task_links VALUES (50, 20)")
            legacy.execSQL("INSERT INTO goal_habit_links VALUES (50, 10)")
            legacy.execSQL("""INSERT INTO focus_sessions VALUES (
                60, 'POMODORO', 1000, 1500, 0, NULL, 0, 0, NULL, 20
            )""")
            legacy.execSQL("INSERT INTO reminders VALUES (70, 'TASK', 20, 2000, 1, NULL, 1000)")
            legacy.execSQL("INSERT INTO reminders VALUES (71, 'HABIT', 10, 2000, 1, NULL, 1000)")
            legacy.execSQL("INSERT INTO reminders VALUES (72, 'FOCUS', 60, 2000, 1, NULL, 1000)")
            legacy.execSQL("INSERT INTO reminders VALUES (73, 'TASK', 999, 2000, 1, NULL, 1000)")
            // Materialize the exact populated v7 shape produced by MIGRATION_6_7.
            legacy.execSQL("""CREATE TABLE focus_sessions_new (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                mode TEXT NOT NULL, startedAt INTEGER NOT NULL,
                plannedDurationSeconds INTEGER NOT NULL, actualDurationSeconds INTEGER NOT NULL,
                pausedAt INTEGER, accumulatedPausedSeconds INTEGER NOT NULL,
                completed INTEGER NOT NULL, endedAt INTEGER, linkedTaskId INTEGER,
                FOREIGN KEY(linkedTaskId) REFERENCES tasks(id)
                    ON UPDATE NO ACTION ON DELETE SET NULL
            )""")
            legacy.execSQL("""INSERT INTO focus_sessions_new
                (id, mode, startedAt, plannedDurationSeconds, actualDurationSeconds,
                 pausedAt, accumulatedPausedSeconds, completed, endedAt, linkedTaskId)
                SELECT id, mode, startedAt, plannedDurationSeconds, actualDurationSeconds,
                       pausedAt, accumulatedPausedSeconds, completed, endedAt,
                       CASE WHEN linkedTaskId IS NOT NULL AND EXISTS
                           (SELECT 1 FROM tasks WHERE tasks.id = focus_sessions.linkedTaskId)
                       THEN linkedTaskId ELSE NULL END
                FROM focus_sessions""")
            legacy.execSQL("DROP TABLE focus_sessions")
            legacy.execSQL("ALTER TABLE focus_sessions_new RENAME TO focus_sessions")

            legacy.execSQL("CREATE INDEX index_habits_createdAt ON habits(createdAt)")
            legacy.execSQL("CREATE INDEX index_tasks_recurrenceParentId_dueDate ON tasks(recurrenceParentId, dueDate)")
            legacy.execSQL("CREATE INDEX index_habit_logs_date ON habit_logs(date)")
            legacy.execSQL("DROP INDEX index_task_completion_history_taskId")
            legacy.execSQL("CREATE INDEX index_task_completion_history_taskId_completed_activityDate ON task_completion_history(taskId, completed, activityDate)")
            legacy.execSQL("DROP INDEX index_goals_targetDate")
            legacy.execSQL("DROP INDEX index_goals_archived")
            legacy.execSQL("CREATE INDEX index_goals_archived_targetDate ON goals(archived, targetDate)")
            legacy.execSQL("CREATE INDEX index_focus_sessions_startedAt ON focus_sessions(startedAt)")
            legacy.execSQL("CREATE INDEX index_focus_sessions_completed ON focus_sessions(completed)")
            legacy.execSQL("CREATE INDEX index_focus_sessions_linkedTaskId ON focus_sessions(linkedTaskId)")
            legacy.execSQL("DROP INDEX index_reminders_triggerAt")
            legacy.execSQL("CREATE INDEX index_reminders_enabled_triggerAt ON reminders(enabled, triggerAt)")
            legacy.execSQL("""UPDATE reminders SET enabled = 0 WHERE NOT (
                (ownerType = 'TASK' AND EXISTS (SELECT 1 FROM tasks WHERE id = ownerId)) OR
                (ownerType = 'HABIT' AND EXISTS (SELECT 1 FROM habits WHERE id = ownerId)) OR
                (ownerType = 'FOCUS' AND EXISTS (SELECT 1 FROM focus_sessions WHERE id = ownerId))
            )""")
            legacy.execSQL("""CREATE TRIGGER reminders_validate_insert
                BEFORE INSERT ON reminders
                WHEN NEW.enabled = 1 AND NOT (
                    (NEW.ownerType = 'TASK' AND EXISTS (SELECT 1 FROM tasks WHERE id = NEW.ownerId)) OR
                    (NEW.ownerType = 'HABIT' AND EXISTS (SELECT 1 FROM habits WHERE id = NEW.ownerId)) OR
                    (NEW.ownerType = 'FOCUS' AND EXISTS (SELECT 1 FROM focus_sessions WHERE id = NEW.ownerId))
                )
                BEGIN SELECT RAISE(ABORT, 'Reminder owner does not exist'); END""")
            legacy.execSQL("""CREATE TRIGGER reminders_validate_update
                BEFORE UPDATE OF ownerType, ownerId, enabled ON reminders
                WHEN NEW.enabled = 1 AND NOT (
                    (NEW.ownerType = 'TASK' AND EXISTS (SELECT 1 FROM tasks WHERE id = NEW.ownerId)) OR
                    (NEW.ownerType = 'HABIT' AND EXISTS (SELECT 1 FROM habits WHERE id = NEW.ownerId)) OR
                    (NEW.ownerType = 'FOCUS' AND EXISTS (SELECT 1 FROM focus_sessions WHERE id = NEW.ownerId))
                )
                BEGIN SELECT RAISE(ABORT, 'Reminder owner does not exist'); END""")
            legacy.execSQL("""CREATE TRIGGER reminders_delete_task AFTER DELETE ON tasks
                BEGIN DELETE FROM reminders WHERE ownerType = 'TASK' AND ownerId = OLD.id; END""")
            legacy.execSQL("""CREATE TRIGGER reminders_delete_habit AFTER DELETE ON habits
                BEGIN DELETE FROM reminders WHERE ownerType = 'HABIT' AND ownerId = OLD.id; END""")
            legacy.execSQL("""CREATE TRIGGER reminders_delete_focus_session AFTER DELETE ON focus_sessions
                BEGIN DELETE FROM reminders WHERE ownerType = 'FOCUS' AND ownerId = OLD.id; END""")
            legacy.execSQL("PRAGMA user_version = 7")
        } finally {
            legacy.close()
        }
    }
}
