package com.spark.habittracker

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "gym_workouts",
    indices = [Index(value = ["dayOfWeek", "position"])]
)
data class GymWorkoutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dayOfWeek: String,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "gym_exercises",
    foreignKeys = [ForeignKey(
        entity = GymWorkoutEntity::class,
        parentColumns = ["id"],
        childColumns = ["workoutId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["workoutId", "position"])]
)
data class GymExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val name: String,
    val muscleGroup: String,
    val position: Int = 0,
    val notes: String = ""
)

@Entity(
    tableName = "gym_sessions",
    foreignKeys = [ForeignKey(
        entity = GymWorkoutEntity::class,
        parentColumns = ["id"],
        childColumns = ["workoutId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index("startedAt"), Index("workoutId")]
)
data class GymSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long?,
    val workoutName: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val notes: String = ""
)

@Entity(
    tableName = "gym_sets",
    foreignKeys = [ForeignKey(
        entity = GymSessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["sessionId", "exerciseName", "setNumber"]), Index("exerciseName")]
)
data class GymSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rpe: Double? = null,
    val rir: Int? = null,
    val isWarmup: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface GymDao {
    @Query("SELECT * FROM gym_workouts ORDER BY position, dayOfWeek")
    fun observeWorkouts(): Flow<List<GymWorkoutEntity>>

    @Query("SELECT * FROM gym_workouts ORDER BY position, dayOfWeek")
    suspend fun getAllWorkouts(): List<GymWorkoutEntity>

    @Insert
    suspend fun insertWorkout(workout: GymWorkoutEntity): Long

    @Update
    suspend fun updateWorkout(workout: GymWorkoutEntity)

    @Delete
    suspend fun deleteWorkout(workout: GymWorkoutEntity)

    @Query("SELECT * FROM gym_exercises WHERE workoutId = :workoutId ORDER BY position, id")
    fun observeExercises(workoutId: Long): Flow<List<GymExerciseEntity>>

    @Query("SELECT * FROM gym_exercises ORDER BY workoutId, position, id")
    suspend fun getAllExercises(): List<GymExerciseEntity>

    @Insert
    suspend fun insertExercise(exercise: GymExerciseEntity): Long

    @Delete
    suspend fun deleteExercise(exercise: GymExerciseEntity)

    @Query("SELECT * FROM gym_sessions ORDER BY startedAt DESC")
    fun observeSessions(): Flow<List<GymSessionEntity>>

    @Query("SELECT * FROM gym_sessions WHERE endedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActiveSession(): GymSessionEntity?

    @Transaction
    suspend fun getOrCreateActiveSession(workout: GymWorkoutEntity): Long {
        getActiveSession()?.let { return it.id }
        return insertSession(GymSessionEntity(
            workoutId = workout.id,
            workoutName = workout.name,
            startedAt = System.currentTimeMillis()
        ))
    }

    @Query("SELECT COUNT(*) FROM gym_exercises WHERE workoutId = :workoutId AND lower(trim(name)) = lower(trim(:name))")
    suspend fun countExerciseName(workoutId: Long, name: String): Int

    @Transaction
    suspend fun insertExerciseIfUnique(exercise: GymExerciseEntity): Long {
        require(countExerciseName(exercise.workoutId, exercise.name) == 0) {
            "This exercise already exists in the selected workout."
        }
        return insertExercise(exercise)
    }

    @Query("SELECT * FROM gym_sessions ORDER BY startedAt DESC")
    suspend fun getAllSessions(): List<GymSessionEntity>

    @Insert
    suspend fun insertSession(session: GymSessionEntity): Long

    @Update
    suspend fun updateSession(session: GymSessionEntity)

    @Query("SELECT * FROM gym_sets WHERE sessionId = :sessionId ORDER BY exerciseName, setNumber")
    fun observeSets(sessionId: Long): Flow<List<GymSetEntity>>

    @Query("SELECT * FROM gym_sets ORDER BY createdAt DESC")
    fun observeAllSets(): Flow<List<GymSetEntity>>

    @Query("SELECT * FROM gym_sets ORDER BY createdAt DESC")
    suspend fun getAllSets(): List<GymSetEntity>

    @Insert
    suspend fun insertSet(set: GymSetEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreWorkouts(items: List<GymWorkoutEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreExercises(items: List<GymExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreSessions(items: List<GymSessionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreSets(items: List<GymSetEntity>)
}

class GymRepository internal constructor(private val dao: GymDao) {
    fun observeWorkouts(): Flow<List<GymWorkoutEntity>> = dao.observeWorkouts()
    fun observeExercises(workoutId: Long): Flow<List<GymExerciseEntity>> = dao.observeExercises(workoutId)
    fun observeSessions(): Flow<List<GymSessionEntity>> = dao.observeSessions()
    fun observeSets(sessionId: Long): Flow<List<GymSetEntity>> = dao.observeSets(sessionId)
    fun observeAllSets(): Flow<List<GymSetEntity>> = dao.observeAllSets()

    suspend fun createWorkout(name: String, dayOfWeek: String, position: Int = 0): Long {
        require(name.isNotBlank()) { "Workout name must not be blank." }
        require(dayOfWeek in GYM_WEEKDAYS) { "Invalid workout day." }
        return dao.insertWorkout(GymWorkoutEntity(name = name.trim(), dayOfWeek = dayOfWeek, position = position))
    }

    suspend fun createStarterPlan(workouts: List<Pair<String, String>>) {
        if (dao.getAllWorkouts().isNotEmpty()) return
        require(workouts.size == 4 && workouts.all { it.first in GYM_WEEKDAYS && it.second.isNotBlank() })
        workouts.forEachIndexed { index, (day, name) ->
            dao.insertWorkout(GymWorkoutEntity(name = name.trim(), dayOfWeek = day, position = index))
        }
    }

    suspend fun addExercise(workoutId: Long, name: String, muscleGroup: String): Long {
        require(workoutId > 0L && name.isNotBlank()) { "A workout and exercise name are required." }
        val position = dao.getAllExercises().count { it.workoutId == workoutId }
        return dao.insertExerciseIfUnique(
            GymExerciseEntity(
                workoutId = workoutId,
                name = name.trim(),
                muscleGroup = muscleGroup.trim().ifBlank { "عمومی" },
                position = position
            )
        )
    }

    suspend fun deleteExercise(exercise: GymExerciseEntity) = dao.deleteExercise(exercise)

    suspend fun startSession(workout: GymWorkoutEntity): Long {
        require(workout.id > 0L && workout.name.isNotBlank()) { "A valid workout is required." }
        return dao.getOrCreateActiveSession(workout)
    }

    suspend fun recordSet(
        sessionId: Long,
        exerciseName: String,
        setNumber: Int,
        weightKg: Double,
        reps: Int,
        rpe: Double?,
        rir: Int?
    ): Long {
        require(sessionId > 0L && exerciseName.isNotBlank() && setNumber > 0)
        require(weightKg.isFinite() && weightKg >= 0.0)
        require(reps in 1..100)
        require(rpe == null || (rpe.isFinite() && rpe in 1.0..10.0))
        require(rir == null || rir in 0..10)
        return dao.insertSet(
            GymSetEntity(
                sessionId = sessionId,
                exerciseName = exerciseName.trim(),
                setNumber = setNumber,
                weightKg = weightKg,
                reps = reps,
                rpe = rpe,
                rir = rir
            )
        )
    }

    suspend fun finishSession(session: GymSessionEntity) {
        if (session.endedAt == null) dao.updateSession(session.copy(endedAt = System.currentTimeMillis()))
    }

    suspend fun getAllWorkouts(): List<GymWorkoutEntity> = dao.getAllWorkouts()
    suspend fun getAllExercises(): List<GymExerciseEntity> = dao.getAllExercises()
    suspend fun getAllSessions(): List<GymSessionEntity> = dao.getAllSessions()
    suspend fun getAllSets(): List<GymSetEntity> = dao.getAllSets()
}

val GYM_WEEKDAYS = setOf("SATURDAY", "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")

fun remainingGymRestSeconds(restUntilEpochMillis: Long, nowEpochMillis: Long): Int =
    if (restUntilEpochMillis <= 0L) 0
    else (((restUntilEpochMillis - nowEpochMillis + 999L) / 1000L).coerceAtLeast(0L))
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

fun gymSetVolume(set: GymSetEntity): Double = if (set.isWarmup) 0.0 else set.weightKg * set.reps

fun estimateGymOneRepMax(weightKg: Double, reps: Int): Double? =
    if (!weightKg.isFinite() || weightKg <= 0.0 || reps !in 1..12) null
    else if (reps == 1) weightKg
    else weightKg * (1.0 + reps / 30.0)
