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

    @Query("SELECT * FROM task_plans")
    suspend fun getAllPlans(): List<TaskPlanEntity>

    @Query("SELECT * FROM task_plans WHERE plannedDate >= :startDate AND plannedDate < :endDate ORDER BY plannedDate, id")
    suspend fun getPlansBetween(startDate: String, endDate: String): List<TaskPlanEntity>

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

    @Query("SELECT * FROM task_plans WHERE id = :planId LIMIT 1")
    suspend fun findPlanById(planId: Long): TaskPlanEntity?

    @Query("SELECT * FROM task_plan_history WHERE plannedDate >= :startDate AND plannedDate < :endDate AND eventType IN ('SCHEDULED', 'RESCHEDULED') ORDER BY plannedDate, id")
    suspend fun getPlanHistory(startDate: String, endDate: String): List<TaskPlanHistoryEntity>

    @Query("SELECT * FROM task_plan_history")
    suspend fun getAllPlanHistory(): List<TaskPlanHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun restorePlanHistory(items: List<TaskPlanHistoryEntity>)

    @Insert
    suspend fun insertPlanHistory(item: TaskPlanHistoryEntity): Long

    @Transaction
    suspend fun insertPlanWithHistory(plan: TaskPlanEntity): Long {
        val inserted = insertPlan(plan)
        if (inserted > 0L) {
            insertPlanHistory(TaskPlanHistoryEntity(
                taskId = plan.taskId,
                plannedDate = plan.plannedDate,
                estimatedMinutes = plan.estimatedMinutes,
                recordedAt = plan.createdAt,
                sourcePlanId = inserted,
                eventType = "SCHEDULED"
            ))
            return inserted
        }
        return findPlan(plan.taskId, plan.plannedDate)?.id
            ?: error("Could not save the task plan.")
    }

    @Transaction
    suspend fun reschedulePlan(
        planId: Long,
        expectedDate: String,
        destinationDate: String,
        estimateMinutes: Int?,
        recordedAt: Long
    ): Boolean {
        val current = findPlanById(planId) ?: return false
        if (current.plannedDate != expectedDate) return false
        if (findPlan(current.taskId, destinationDate) != null) return false
        if (movePlanIfDateMatches(planId, expectedDate, destinationDate, estimateMinutes, recordedAt) != 1) return false
        insertPlanHistory(TaskPlanHistoryEntity(
            taskId = current.taskId,
            plannedDate = destinationDate,
            estimatedMinutes = estimateMinutes,
            recordedAt = recordedAt,
            sourcePlanId = planId,
            eventType = "RESCHEDULED"
        ))
        return true
    }

    @Query("UPDATE task_plans SET plannedDate = :destinationDate, estimatedMinutes = :estimateMinutes, updatedAt = :updatedAt WHERE id = :planId AND plannedDate = :expectedDate")
    suspend fun movePlanIfDateMatches(
        planId: Long, expectedDate: String, destinationDate: String, estimateMinutes: Int?, updatedAt: Long
    ): Int

    @Transaction
    suspend fun removePlanWithHistory(planId: Long, recordedAt: Long): Boolean {
        val current = findPlanById(planId) ?: return false
        insertPlanHistory(TaskPlanHistoryEntity(
            taskId = current.taskId,
            plannedDate = current.plannedDate,
            estimatedMinutes = null,
            recordedAt = recordedAt,
            sourcePlanId = planId,
            eventType = "REMOVED"
        ))
        return deletePlan(planId) == 1
    }
}

class WeeklyPlanningRepository internal constructor(
    private val dao: WeeklyPlanningDao,
    private val productivityDao: ProductivityDao? = null
) {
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
        return dao.insertPlanWithHistory(TaskPlanEntity(
            taskId = taskId, plannedDate = date.toString(), estimatedMinutes = estimateMinutes,
            createdAt = now, updatedAt = now
        ))
    }

    suspend fun move(planId: Long, date: LocalDate) {
        require(planId > 0)
        val current = dao.findPlanById(planId) ?: error("The planned task no longer exists.")
        if (current.plannedDate == date.toString()) return
        require(dao.reschedulePlan(
            planId, current.plannedDate, date.toString(), current.estimatedMinutes, System.currentTimeMillis()
        )) { "The plan changed or the destination already contains this task." }
    }

    suspend fun previewRecovery(planId: Long, destination: LocalDate): RecoveryPreview {
        val current = dao.findPlanById(planId) ?: error("The planned task no longer exists.")
        require(destination.toString() != current.plannedDate)
        val productivity = requireNotNull(productivityDao) { "Productivity data is unavailable." }
        val mode = plannedFocusMode(planId)
        val now = System.currentTimeMillis()
        val actualSeconds = productivity.getAllFocusSessions()
            .filter { it.mode == mode }
            .sumOf { session ->
                if (session.endedAt == null) focusElapsedSeconds(session, now)
                else session.actualDurationSeconds
            }
        val actualMinutes = kotlin.math.ceil(actualSeconds / 60.0).toInt()
        val remaining = current.estimatedMinutes?.let { (it - actualMinutes).coerceAtLeast(0) }
        val activeTaskReminders = productivity.getAllReminders()
            .count { it.ownerType == "TASK" && it.ownerId == current.taskId && it.enabled }
        return RecoveryPreview(
            planId = planId,
            taskId = current.taskId,
            fromDate = LocalDate.parse(current.plannedDate),
            toDate = destination,
            actualFocusSeconds = actualSeconds,
            remainingMinutes = remaining,
            nextEstimateMinutes = remaining?.takeIf { it > 0 },
            activeTaskReminders = activeTaskReminders
        )
    }

    suspend fun confirmRecovery(preview: RecoveryPreview): Boolean =
        dao.reschedulePlan(
            planId = preview.planId,
            expectedDate = preview.fromDate.toString(),
            destinationDate = preview.toDate.toString(),
            estimateMinutes = preview.nextEstimateMinutes,
            recordedAt = System.currentTimeMillis()
        )

    suspend fun remove(planId: Long) {
        require(planId > 0)
        dao.removePlanWithHistory(planId, System.currentTimeMillis())
    }

    suspend fun weeklyReview(start: LocalDate, endExclusive: LocalDate): WeeklyReviewSummary {
        require(endExclusive.isAfter(start))
        val productivity = requireNotNull(productivityDao) { "Productivity data is unavailable." }
        val zone = java.time.ZoneId.systemDefault()
        val startMillis = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val endMillis = endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()
        val planHistory = dao.getPlanHistory(start.toString(), endExclusive.toString())
        val allFocusSessions = productivity.getAllFocusSessions()
        val focus = allFocusSessions.filter { it.startedAt >= startMillis && it.startedAt < endMillis }
        val latestSnapshots = planHistory.groupBy { it.sourcePlanId ?: -it.id }
            .values.mapNotNull { snapshots -> snapshots.maxByOrNull { it.recordedAt } }
        val remainingWork = latestSnapshots.mapNotNull { snapshot ->
            val planId = snapshot.sourcePlanId ?: return@mapNotNull null
            val estimate = snapshot.estimatedMinutes ?: return@mapNotNull null
            val actualSeconds = allFocusSessions.filter { it.mode == plannedFocusMode(planId) }
                .sumOf { session ->
                    if (session.endedAt == null) focusElapsedSeconds(session, System.currentTimeMillis())
                    else session.actualDurationSeconds
                }
            val remaining = (estimate - kotlin.math.ceil(actualSeconds / 60.0).toInt()).coerceAtLeast(0)
            if (remaining > 0) TaskRemainingWork(snapshot.taskId, remaining) else null
        }.groupBy { it.taskId }.map { (taskId, items) ->
            TaskRemainingWork(taskId, items.sumOf { it.remainingMinutes })
        }
        val nextWeekPlans = dao.getPlansBetween(endExclusive.toString(), endExclusive.plusDays(7).toString())
        val completions = productivity.getAllTaskHistory().filter {
            it.completed && it.activityDate >= start.toString() && it.activityDate < endExclusive.toString()
        }.distinctBy { it.taskId to it.activityDate }
        return WeeklyReviewSummary(
            startDate = start,
            endDateExclusive = endExclusive,
            plannedMinutes = planHistory.sumOf { it.estimatedMinutes ?: 0 },
            actualFocusSeconds = focus.sumOf { it.actualDurationSeconds },
            completedTaskCount = completions.size,
            plannedSessions = planHistory,
            completedTasks = completions,
            remainingWork = remainingWork,
            nextWeekPlans = nextWeekPlans
        )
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
