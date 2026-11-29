package com.spark.habittracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.ceil

@androidx.room.Entity(
    tableName = "task_plan_history",
    indices = [androidx.room.Index("plannedDate"), androidx.room.Index("taskId")],
    foreignKeys = [androidx.room.ForeignKey(
        entity = TaskEntity::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = androidx.room.ForeignKey.CASCADE
    )]
)
data class TaskPlanHistoryEntity(
    @androidx.room.PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskId: Long,
    val plannedDate: String,
    val estimatedMinutes: Int?,
    val recordedAt: Long,
    val sourcePlanId: Long?,
    val eventType: String
)

data class RecoveryPreview(
    val planId: Long,
    val taskId: Long,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val actualFocusSeconds: Long,
    val remainingMinutes: Int?,
    val nextEstimateMinutes: Int?,
    val activeTaskReminders: Int
)

data class TaskRemainingWork(val taskId: Long, val remainingMinutes: Int)

data class WeeklyReviewSummary(
    val startDate: LocalDate,
    val endDateExclusive: LocalDate,
    val plannedMinutes: Int,
    val actualFocusSeconds: Long,
    val completedTaskCount: Int,
    val plannedSessions: List<TaskPlanHistoryEntity>,
    val completedTasks: List<TaskCompletionEntity>,
    val remainingWork: List<TaskRemainingWork>,
    val nextWeekPlans: List<TaskPlanEntity>
)

data class CapacityMoveProposal(
    val plan: TaskPlanEntity,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val sourceCapacity: Int,
    val sourceBefore: Int,
    val sourceAfter: Int,
    val destinationCapacity: Int,
    val destinationBefore: Int,
    val destinationAfter: Int
)

internal fun proposeCapacityMove(
    plans: List<TaskPlanEntity>,
    capacities: List<DayCapacityEntity>,
    overloadedDate: LocalDate
): CapacityMoveProposal? {
    val sourceCapacity = capacities.firstOrNull { it.date == overloadedDate.toString() }?.capacityMinutes
        ?: return null
    val sourcePlans = plans.filter { it.plannedDate == overloadedDate.toString() }
    val sourceBefore = sourcePlans.sumOf { it.estimatedMinutes ?: 0 }
    if (sourceBefore <= sourceCapacity) return null

    val destinationCandidates = capacities
        .filter { it.date != overloadedDate.toString() }
        .mapNotNull { capacity ->
            val date = runCatching { LocalDate.parse(capacity.date) }.getOrNull() ?: return@mapNotNull null
            val before = plans.filter { it.plannedDate == capacity.date }.sumOf { it.estimatedMinutes ?: 0 }
            Triple(date, capacity.capacityMinutes, before)
        }
        .filter { (_, capacity, before) -> capacity > before }
        .sortedBy { it.first }

    val movablePlans = sourcePlans.filter { (it.estimatedMinutes ?: 0) > 0 }
        .sortedByDescending { it.estimatedMinutes ?: 0 }
    for (plan in movablePlans) {
        val minutes = plan.estimatedMinutes ?: continue
        for ((date, capacity, before) in destinationCandidates) {
            if (before + minutes > capacity) continue
            return CapacityMoveProposal(
                plan = plan,
                fromDate = overloadedDate,
                toDate = date,
                sourceCapacity = sourceCapacity,
                sourceBefore = sourceBefore,
                sourceAfter = sourceBefore - minutes,
                destinationCapacity = capacity,
                destinationBefore = before,
                destinationAfter = before + minutes
            )
        }
    }
    return null
}

@Composable
fun WeeklyReviewDialog(
    repository: WeeklyPlanningRepository,
    tasks: List<TaskEntity>,
    weekStart: LocalDate,
    onDismiss: () -> Unit
) {
    var summary by remember(weekStart) { mutableStateOf<WeeklyReviewSummary?>(null) }
    var error by remember(weekStart) { mutableStateOf<String?>(null) }
    LaunchedEffect(weekStart) {
        runCatching { repository.weeklyReview(weekStart, weekStart.plusDays(7)) }
            .onSuccess { summary = it }
            .onFailure { error = it.message ?: "مرور هفته بارگذاری نشد." }
    }
    val taskNames = tasks.associate { it.id to it.title }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مرور هفته · $weekStart") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    summary == null -> Text("در حال بارگذاری گزارش...")
                    else -> {
                        val report = summary!!
                        Text("برنامه‌ریزی‌شده: ${report.plannedMinutes} دقیقه", style = MaterialTheme.typography.titleMedium)
                        Text("تمرکز واقعی ثبت‌شده: ${report.actualFocusSeconds / 60} دقیقه", style = MaterialTheme.typography.titleMedium)
                        Text("کارهای تکمیل‌شده: ${report.completedTaskCount}", style = MaterialTheme.typography.titleMedium)
                        Text("جلسه‌های ثبت‌شده", style = MaterialTheme.typography.titleSmall)
                        if (report.plannedSessions.isEmpty()) Text("برای این هفته سابقهٔ برنامه‌ریزی ثبت نشده است.")
                        report.plannedSessions.forEach { item ->
                            Text("${item.plannedDate} · ${taskNames[item.taskId] ?: "کار #${item.taskId}"} · ${item.estimatedMinutes?.let { "$it دقیقه" } ?: "بدون تخمین"}")
                        }
                        Text("تکمیل‌ها", style = MaterialTheme.typography.titleSmall)
                        if (report.completedTasks.isEmpty()) Text("هیچ تکمیل ثبت‌شده‌ای در این هفته وجود ندارد.")
                        report.completedTasks.forEach { item ->
                            Text("${item.activityDate} · ${taskNames[item.taskId] ?: "کار #${item.taskId}"}")
                        }
                        Text(
                            "گزارش فقط از سابقهٔ ثبت‌شده استفاده می‌کند؛ برای هفته‌های قدیمی، تکمیل یا تمرکز حدس زده نمی‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("بستن") } }
    )
}

@Composable
fun RecoveryDialog(
    repository: WeeklyPlanningRepository,
    task: TaskEntity?,
    plan: TaskPlanEntity,
    onDismiss: () -> Unit,
    onConfirm: (RecoveryPreview) -> Unit
) {
    val from = remember(plan.id) { LocalDate.parse(plan.plannedDate) }
    val destinations = remember(from) { (1L..7L).map(from::plusDays) }
    var destination by remember(plan.id) { mutableStateOf(destinations.first()) }
    var preview by remember(plan.id, destination) { mutableStateOf<RecoveryPreview?>(null) }
    var error by remember(plan.id, destination) { mutableStateOf<String?>(null) }
    LaunchedEffect(plan.id, destination) {
        preview = null
        error = null
        runCatching { repository.previewRecovery(plan.id, destination) }
            .onSuccess { preview = it }
            .onFailure { error = it.message ?: "پیش‌نمایش جبران در دسترس نیست." }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("جبران جلسهٔ ازدست‌رفته") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("روز قبلی: $from")
                Text("روز مقصد")
                destinations.forEach { date ->
                    OutlinedButton(
                        onClick = { destination = date },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (date == destination) "✓ $date" else date.toString()) }
                }
                when {
                    error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    preview == null -> Text("در حال محاسبهٔ سابقه...")
                    else -> {
                        val value = preview!!
                        Text("تمرکز واقعی این جلسه: ${ceil(value.actualFocusSeconds / 60.0).toInt()} دقیقه")
                        Text("زمان باقی‌ماندهٔ تخمینی: ${value.remainingMinutes?.let { "$it دقیقه" } ?: "تخمین نامشخص"}")
                        Text("تخمین جلسهٔ جدید: ${value.nextEstimateMinutes?.let { "$it دقیقه" } ?: "بدون تخمین"}")
                        Text("موعد تحویل کار: ${task?.dueDate ?: "بدون موعد"}، بدون تغییر")
                        Text("اثر یادآوری: ${value.activeTaskReminders} یادآوری فعال کار؛ موعد و یادآوری آن تغییر نمی‌کند.")
                        Text("سوابق تمرکز قبلی حفظ می‌شوند. انصراف هیچ تغییری ایجاد نمی‌کند.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { preview?.let(onConfirm) }, enabled = preview != null) { Text("تأیید انتقال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun RemovePlanDialog(
    task: TaskEntity?,
    plan: TaskPlanEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("حذف جلسه از برنامه") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("روز برنامه‌ریزی‌شده: ${plan.plannedDate}")
                Text("کار: ${task?.title ?: "کار #${plan.taskId}"}")
                Text("موعد تحویل: ${task?.dueDate ?: "بدون موعد"}، بدون تغییر")
                Text("سوابق تمرکز و خودِ کار حذف نمی‌شوند. یادآوری کار هم تغییر نمی‌کند.")
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("حذف از برنامه") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}

@Composable
fun CapacityMoveDialog(
    proposal: CapacityMoveProposal,
    task: TaskEntity?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("پیشنهاد رفع اضافه‌بار") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("انتقال «${task?.title ?: "کار #${proposal.plan.taskId}"}» از ${proposal.fromDate} به ${proposal.toDate}")
                Text("روز مبدأ: ${proposal.sourceBefore}/${proposal.sourceCapacity} دقیقه ← ${proposal.sourceAfter}/${proposal.sourceCapacity}")
                Text("روز مقصد: ${proposal.destinationBefore}/${proposal.destinationCapacity} دقیقه ← ${proposal.destinationAfter}/${proposal.destinationCapacity}")
                Text("ظرفیت مقصد مشخص است و بعد از انتقال از آن عبور نمی‌کند. بدون تأیید، برنامه تغییر نمی‌کند.")
            }
        },
        confirmButton = { Button(onClick = onConfirm) { Text("تأیید انتقال") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
