package com.spark.habittracker

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(
    tableName = "task_plans",
    indices = [Index(value = ["taskId", "plannedDate"], unique = true), Index("plannedDate")],
    foreignKeys = [ForeignKey(entity = TaskEntity::class, parentColumns = ["id"], childColumns = ["taskId"], onDelete = ForeignKey.CASCADE)]
)
data class TaskPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val plannedDate: String,
    val estimatedMinutes: Int? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "day_capacities")
data class DayCapacityEntity(
    @PrimaryKey val date: String,
    val capacityMinutes: Int,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface WeeklyPlanningDao {
    @Query("SELECT * FROM task_plans WHERE plannedDate >= :startDate AND plannedDate < :endDate ORDER BY plannedDate, id")
    fun observePlans(startDate: String, endDate: String): Flow<List<TaskPlanEntity>>

    @Query("SELECT * FROM day_capacities WHERE date >= :startDate AND date < :endDate ORDER BY date")
    fun observeCapacities(startDate: String, endDate: String): Flow<List<DayCapacityEntity>>

    @Query("SELECT * FROM task_plans WHERE taskId = :taskId AND plannedDate = :date LIMIT 1")
    suspend fun findPlan(taskId: Long, date: String): TaskPlanEntity?

    @Query("SELECT * FROM task_plans WHERE id = :planId LIMIT 1")
    suspend fun findPlanById(planId: Long): TaskPlanEntity?

    @Query("SELECT * FROM task_plans")
    suspend fun getAllPlans(): List<TaskPlanEntity>

    @Query("SELECT * FROM day_capacities")
    suspend fun getAllCapacities(): List<DayCapacityEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlan(plan: TaskPlanEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restorePlans(plans: List<TaskPlanEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restoreCapacities(capacities: List<DayCapacityEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCapacity(capacity: DayCapacityEntity)

    @Query("UPDATE task_plans SET plannedDate = :date, updatedAt = :updatedAt WHERE id = :planId")
    suspend fun movePlan(planId: Long, date: String, updatedAt: Long): Int

    @Query("DELETE FROM task_plans WHERE id = :planId")
    suspend fun deletePlan(planId: Long): Int

    /**
     * Moves a planned session atomically. A task may only have one session per date;
     * a collision is reported as false instead of leaking a SQLite constraint exception
     * into the UI coroutine.
     */
    @Transaction
    suspend fun movePlanIfAvailable(planId: Long, date: String, updatedAt: Long): Boolean {
        val current = findPlanById(planId) ?: return false
        val destination = findPlan(current.taskId, date)
        if (destination != null && destination.id != planId) return false
        return movePlan(planId, date, updatedAt) == 1
    }
}

class WeeklyPlanningRepository internal constructor(private val dao: WeeklyPlanningDao) {
    fun observePlans(start: LocalDate, endExclusive: LocalDate): Flow<List<TaskPlanEntity>> {
        require(endExclusive.isAfter(start))
        return dao.observePlans(start.toString(), endExclusive.toString())
    }

    fun observeCapacities(start: LocalDate, endExclusive: LocalDate): Flow<List<DayCapacityEntity>> {
        require(endExclusive.isAfter(start))
        return dao.observeCapacities(start.toString(), endExclusive.toString())
    }

    suspend fun schedule(taskId: Long, date: LocalDate, estimateMinutes: Int?): Long {
        require(taskId > 0)
        require(estimateMinutes == null || estimateMinutes > 0) { "Estimate must be positive or absent." }
        val existing = dao.findPlan(taskId, date.toString())
        if (existing != null) return existing.id
        val now = System.currentTimeMillis()
        val inserted = dao.insertPlan(TaskPlanEntity(
            taskId = taskId, plannedDate = date.toString(), estimatedMinutes = estimateMinutes,
            createdAt = now, updatedAt = now
        ))
        return if (inserted > 0) inserted else dao.findPlan(taskId, date.toString())?.id
            ?: error("Could not save the task plan.")
    }

    /**
     * @return true when moved; false when the plan disappeared or that task is
     * already scheduled on the destination date.
     */
    suspend fun move(planId: Long, date: LocalDate): Boolean {
        require(planId > 0)
        return dao.movePlanIfAvailable(planId, date.toString(), System.currentTimeMillis())
    }

    suspend fun remove(planId: Long) {
        require(planId > 0)
        dao.deletePlan(planId)
    }

    suspend fun setCapacity(date: LocalDate, minutes: Int) {
        require(minutes > 0) { "Daily capacity must be positive." }
        dao.saveCapacity(DayCapacityEntity(date.toString(), minutes))
    }
}

data class PlannedDayLoad(val estimatedMinutes: Int, val unestimatedTasks: Int, val overloadMinutes: Int)

internal fun saturdayWeekStart(date: LocalDate): LocalDate =
    date.minusDays(((date.dayOfWeek.value + 1) % 7).toLong())

internal fun plannedDayLoad(plans: List<TaskPlanEntity>, capacityMinutes: Int?): PlannedDayLoad {
    val estimated = plans.mapNotNull { it.estimatedMinutes }
    val total = estimated.sum()
    return PlannedDayLoad(
        estimatedMinutes = total,
        unestimatedTasks = plans.count { it.estimatedMinutes == null },
        overloadMinutes = if (capacityMinutes == null) 0 else (total - capacityMinutes).coerceAtLeast(0)
    )
}
