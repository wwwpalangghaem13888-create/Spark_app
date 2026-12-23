package com.spark.habittracker

import androidx.room.ColumnInfo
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
import java.util.Locale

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
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "'NORMAL'") val setType: String = GYM_SET_TYPE_NORMAL,
    val groupLabel: String? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Double? = null
)

@Dao
interface GymDao {
    @Query("SELECT * FROM gym_workouts ORDER BY position, dayOfWeek")
    fun observeWorkouts(): Flow<List<GymWorkoutEntity>>

    @Query("SELECT * FROM gym_workouts ORDER BY position, dayOfWeek")
    suspend fun getAllWorkouts(): List<GymWorkoutEntity>

    @Insert
    suspend fun insertWorkout(workout: GymWorkoutEntity): Long

    @Transaction
    suspend fun insertStarterPlanIfEmpty(workouts: List<GymWorkoutEntity>) {
        if (getAllWorkouts().isNotEmpty()) return
        workouts.forEach { insertWorkout(it) }
    }

    @Update
    suspend fun updateWorkout(workout: GymWorkoutEntity)

    @Query("SELECT COUNT(*) FROM gym_sessions WHERE workoutId = :workoutId")
    suspend fun countSessionsForWorkout(workoutId: Long): Int

    @Transaction
    suspend fun deleteWorkoutIfNoSessions(workout: GymWorkoutEntity) {
        require(countSessionsForWorkout(workout.id) == 0) {
            "A workout with session history cannot be deleted."
        }
        deleteWorkout(workout)
    }

    @Delete
    suspend fun deleteWorkout(workout: GymWorkoutEntity)

    @Query("SELECT * FROM gym_exercises WHERE workoutId = :workoutId ORDER BY position, id")
    fun observeExercises(workoutId: Long): Flow<List<GymExerciseEntity>>

    @Query("SELECT * FROM gym_exercises ORDER BY workoutId, position, id")
    suspend fun getAllExercises(): List<GymExerciseEntity>

    @Insert
    suspend fun insertExercise(exercise: GymExerciseEntity): Long

    @Update
    suspend fun updateExercise(exercise: GymExerciseEntity)

    @Transaction
    suspend fun moveExercise(exerciseId: Long, direction: Int) {
        require(direction == -1 || direction == 1) { "Direction must be -1 or 1." }
        val exercise = requireNotNull(getAllExercises().firstOrNull { it.id == exerciseId }) {
            "Exercise no longer exists."
        }
        val ordered = getAllExercises().filter { it.workoutId == exercise.workoutId }.sortedBy { it.position }
        val index = ordered.indexOfFirst { it.id == exerciseId }
        val targetIndex = index + direction
        if (index < 0 || targetIndex !in ordered.indices) return
        val target = ordered[targetIndex]
        updateExercise(exercise.copy(position = target.position))
        updateExercise(target.copy(position = exercise.position))
    }

    @Query("SELECT COUNT(*) FROM gym_exercises WHERE workoutId = :workoutId AND lower(trim(name)) = lower(trim(:name)) AND id != :excludedId")
    suspend fun countExerciseNameExcept(workoutId: Long, name: String, excludedId: Long): Int

    @Query("""
        UPDATE gym_sets SET exerciseName = :newName
        WHERE lower(trim(exerciseName)) = lower(trim(:oldName))
          AND sessionId IN (SELECT id FROM gym_sessions WHERE workoutId = :workoutId)
    """)
    suspend fun renameExerciseHistory(workoutId: Long, oldName: String, newName: String)

    @Transaction
    suspend fun updateExerciseIfUnique(exercise: GymExerciseEntity) {
        val previous = requireNotNull(getAllExercises().firstOrNull { it.id == exercise.id }) { "Exercise no longer exists." }
        val oldNameWasUnique = countExerciseName(exercise.workoutId, previous.name) == 1
        require(countExerciseNameExcept(exercise.workoutId, exercise.name, exercise.id) == 0) {
            "This exercise already exists in the selected workout."
        }
        updateExercise(exercise)
        if (oldNameWasUnique && !previous.name.equals(exercise.name, ignoreCase = true)) {
            renameExerciseHistory(exercise.workoutId, previous.name, exercise.name)
        }
    }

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

    @Query("SELECT * FROM gym_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSession(sessionId: Long): GymSessionEntity?

    @Insert
    suspend fun insertSet(set: GymSetEntity): Long

    @Transaction
    suspend fun insertSetIfSessionActive(set: GymSetEntity): Long {
        val session = requireNotNull(getSession(set.sessionId)) { "Workout session no longer exists." }
        require(session.endedAt == null) { "Cannot add sets to a completed workout session." }
        return insertSet(set)
    }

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
        require(
            workouts.size == 4 &&
                workouts.all { it.first in GYM_WEEKDAYS && it.second.isNotBlank() } &&
                workouts.map { it.first }.distinct().size == 4
        )
        dao.insertStarterPlanIfEmpty(
            workouts.mapIndexed { index, (day, name) ->
                GymWorkoutEntity(name = name.trim(), dayOfWeek = day, position = index)
            }
        )
    }

    suspend fun updateWorkout(workout: GymWorkoutEntity, name: String, dayOfWeek: String) {
        require(workout.id > 0L && name.isNotBlank())
        require(dayOfWeek in GYM_WEEKDAYS)
        dao.updateWorkout(workout.copy(name = name.trim(), dayOfWeek = dayOfWeek, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteWorkout(workout: GymWorkoutEntity) {
        dao.deleteWorkoutIfNoSessions(workout)
    }

    suspend fun addExercise(workoutId: Long, name: String, muscleGroup: String): Long {
        require(workoutId > 0L && name.isNotBlank()) { "A workout and exercise name are required." }
        val position = dao.getAllExercises().count { it.workoutId == workoutId }
        return dao.insertExerciseIfUnique(
            GymExerciseEntity(
                workoutId = workoutId,
                name = name.trim(),
                muscleGroup = muscleGroup.trim(),
                position = position
            )
        )
    }

    suspend fun updateExercise(exercise: GymExerciseEntity, name: String, muscleGroup: String) {
        require(exercise.id > 0L && exercise.workoutId > 0L && name.isNotBlank())
        dao.updateExerciseIfUnique(exercise.copy(name = name.trim(), muscleGroup = muscleGroup.trim().ifBlank { "عمومی" }))
    }

    suspend fun deleteExercise(exercise: GymExerciseEntity) = dao.deleteExercise(exercise)
    suspend fun moveExercise(exerciseId: Long, direction: Int) = dao.moveExercise(exerciseId, direction)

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
        rir: Int?,
        isWarmup: Boolean = false,
        setType: String = GYM_SET_TYPE_NORMAL,
        groupLabel: String? = null,
        durationSeconds: Int? = null,
        distanceMeters: Double? = null
    ): Long {
        require(sessionId > 0L && exerciseName.isNotBlank() && setNumber > 0)
        require(weightKg.isFinite() && weightKg >= 0.0)
        require(reps in 1..100)
        require(rpe == null || (rpe.isFinite() && rpe in 1.0..10.0))
        require(rir == null || rir in 0..10)
        require(setType in GYM_SET_TYPES) { "Unsupported gym set type." }
        if (setType == GYM_SET_TYPE_CARDIO) {
            require(!isWarmup && weightKg == 0.0 && reps == 1)
            require((durationSeconds ?: 0) > 0 || (distanceMeters ?: 0.0) > 0.0)
            require(durationSeconds == null || durationSeconds in 1..86_400)
            require(distanceMeters == null || (distanceMeters.isFinite() && distanceMeters > 0.0))
            require(groupLabel.isNullOrBlank() && rpe == null && rir == null)
        } else {
            require(durationSeconds == null && distanceMeters == null)
            require(setType == GYM_SET_TYPE_NORMAL || !groupLabel.isNullOrBlank())
            require(groupLabel == null || groupLabel.length <= 60)
        }
        return dao.insertSetIfSessionActive(
            GymSetEntity(
                sessionId = sessionId,
                exerciseName = exerciseName.trim(),
                setNumber = setNumber,
                weightKg = weightKg,
                reps = reps,
                rpe = rpe,
                rir = rir,
                isWarmup = isWarmup,
                setType = setType,
                groupLabel = groupLabel?.trim()?.takeIf(String::isNotEmpty),
                durationSeconds = durationSeconds,
                distanceMeters = distanceMeters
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

const val GYM_SET_TYPE_NORMAL = "NORMAL"
const val GYM_SET_TYPE_SUPERSET = "SUPERSET"
const val GYM_SET_TYPE_DROPSET = "DROPSET"
const val GYM_SET_TYPE_CARDIO = "CARDIO"
val GYM_SET_TYPES = setOf(GYM_SET_TYPE_NORMAL, GYM_SET_TYPE_SUPERSET, GYM_SET_TYPE_DROPSET, GYM_SET_TYPE_CARDIO)

val GYM_WEEKDAYS = setOf("SATURDAY", "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")

fun barbellPlatesPerSide(totalWeightKg: Double, barWeightKg: Double = 20.0): List<Double>? {
    if (!totalWeightKg.isFinite() || !barWeightKg.isFinite() || totalWeightKg < barWeightKg || barWeightKg <= 0.0) return null
    var remaining = (totalWeightKg - barWeightKg) / 2.0
    val plates = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    val result = mutableListOf<Double>()
    for (plate in plates) {
        while (remaining + 0.0001 >= plate) {
            result += plate
            remaining -= plate
        }
    }
    return if (remaining <= 0.0001) result else null
}

fun remainingGymRestSeconds(restUntilEpochMillis: Long, nowEpochMillis: Long): Int =
    if (restUntilEpochMillis <= 0L) 0
    else (((restUntilEpochMillis - nowEpochMillis + 999L) / 1000L).coerceAtLeast(0L))
        .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

fun gymSetVolume(set: GymSetEntity): Double =
    if (set.isWarmup || set.setType == GYM_SET_TYPE_CARDIO) 0.0 else set.weightKg * set.reps

fun isGymPersonalRecordCandidate(
    weightKg: Double,
    reps: Int,
    isWarmup: Boolean,
    previousBestOneRepMaxKg: Double?
): Boolean {
    if (isWarmup) return false
    val current = estimateGymOneRepMax(weightKg, reps) ?: return false
    return previousBestOneRepMaxKg == null || current > previousBestOneRepMaxKg
}

fun estimateGymOneRepMax(weightKg: Double, reps: Int): Double? =
    if (!weightKg.isFinite() || weightKg <= 0.0 || reps !in 1..12) null
    else if (reps == 1) weightKg
    else weightKg * (1.0 + reps / 30.0)

fun shouldRestoreGymRestTimer(deadlineEpochMillis: Long, nowEpochMillis: Long): Boolean =
    deadlineEpochMillis > nowEpochMillis

fun shouldDeliverExpiredGymRestTimer(deadlineEpochMillis: Long, nowEpochMillis: Long): Boolean =
    deadlineEpochMillis > 0L && deadlineEpochMillis <= nowEpochMillis

fun previousCompletedExerciseSets(
    exerciseName: String,
    workoutId: Long?,
    currentSessionId: Long,
    sessions: List<GymSessionEntity>,
    sets: List<GymSetEntity>
): List<GymSetEntity> {
    if (exerciseName.isBlank() || workoutId == null || workoutId <= 0L || currentSessionId <= 0L) return emptyList()
    val normalizedName = exerciseName.trim()
    val previousSessionId = sessions.asSequence()
        .filter { it.id != currentSessionId && it.endedAt != null && it.workoutId == workoutId }
        .sortedByDescending { it.startedAt }
        .firstOrNull { session ->
            sets.any { it.sessionId == session.id && it.exerciseName.equals(normalizedName, ignoreCase = true) && it.setType != GYM_SET_TYPE_CARDIO }
        }?.id ?: return emptyList()
    return sets.filter {
        it.sessionId == previousSessionId && it.exerciseName.equals(normalizedName, ignoreCase = true) &&
            it.setType != GYM_SET_TYPE_CARDIO
    }
}

fun bestHistoricalExerciseOneRepMax(
    exerciseName: String,
    workoutId: Long?,
    currentSessionId: Long,
    sessions: List<GymSessionEntity>,
    sets: List<GymSetEntity>
): Double? {
    if (exerciseName.isBlank() || workoutId == null || workoutId <= 0L || currentSessionId <= 0L) return null
    val historicalSessionIds = sessions.asSequence()
        .filter { it.id != currentSessionId && it.endedAt != null && it.workoutId == workoutId }
        .map { it.id }
        .toSet()
    return sets.asSequence()
        .filter {
            it.sessionId in historicalSessionIds &&
                it.exerciseName.equals(exerciseName.trim(), ignoreCase = true) &&
                !it.isWarmup && it.setType != GYM_SET_TYPE_CARDIO
        }
        .mapNotNull { estimateGymOneRepMax(it.weightKg, it.reps) }
        .maxOrNull()
}

data class GymPersonalRecord(
    val workoutId: Long,
    val workoutName: String,
    val exerciseName: String,
    val estimatedOneRepMaxKg: Double,
    val bestWeightKg: Double
)

fun gymPersonalRecords(
    sessions: List<GymSessionEntity>,
    sets: List<GymSetEntity>,
    limit: Int = 3
): List<GymPersonalRecord> {
    if (limit <= 0) return emptyList()
    val completed = sessions.filter { it.endedAt != null }.associateBy { it.id }
    return sets.asSequence()
        .filter { !it.isWarmup && it.setType != GYM_SET_TYPE_CARDIO && it.sessionId in completed }
        .mapNotNull { set ->
            val session = completed[set.sessionId] ?: return@mapNotNull null
            val oneRepMax = estimateGymOneRepMax(set.weightKg, set.reps) ?: return@mapNotNull null
            Triple(session, set, oneRepMax)
        }
        .groupBy { (session, set, _) -> session.workoutId to set.exerciseName.trim().lowercase(Locale.ROOT) }
        .values.mapNotNull { group ->
            val best = group.maxByOrNull { it.third } ?: return@mapNotNull null
            GymPersonalRecord(
                workoutId = best.first.workoutId ?: return@mapNotNull null,
                workoutName = best.first.workoutName,
                exerciseName = best.second.exerciseName,
                estimatedOneRepMaxKg = best.third,
                bestWeightKg = best.second.weightKg
            )
        }
        .sortedByDescending { it.estimatedOneRepMaxKg }
        .take(limit)
}

data class GymExerciseTrendPoint(
    val sessionId: Long,
    val startedAt: Long,
    val maxWeightKg: Double,
    val totalVolumeKg: Double,
    val estimatedOneRepMaxKg: Double?
)

fun gymExerciseTrendPoints(
    exerciseName: String,
    workoutId: Long,
    sessions: List<GymSessionEntity>,
    sets: List<GymSetEntity>,
    limit: Int = 7
): List<GymExerciseTrendPoint> {
    if (exerciseName.isBlank() || workoutId <= 0L || limit <= 0) return emptyList()
    return sessions
        .filter { it.workoutId == workoutId }
        .sortedBy { it.startedAt }
        .takeLast(limit)
        .mapNotNull { session ->
            val movementSets = sets.filter {
                it.sessionId == session.id &&
                    it.exerciseName.equals(exerciseName.trim(), ignoreCase = true) &&
                    !it.isWarmup && it.setType != GYM_SET_TYPE_CARDIO
            }
            if (movementSets.isEmpty()) return@mapNotNull null
            GymExerciseTrendPoint(
                sessionId = session.id,
                startedAt = session.startedAt,
                maxWeightKg = movementSets.maxOf { it.weightKg },
                totalVolumeKg = movementSets.sumOf(::gymSetVolume),
                estimatedOneRepMaxKg = movementSets.mapNotNull {
                    estimateGymOneRepMax(it.weightKg, it.reps)
                }.maxOrNull()
            )
        }
}
