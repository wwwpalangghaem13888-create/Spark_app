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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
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
        .filter { capacity ->
            plans.none { it.plannedDate == capacity.date && it.estimatedMinutes == null }
        }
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
    val english = java.util.Locale.getDefault().language == "en"
    val scope = rememberCoroutineScope()
    var summary by remember(weekStart) { mutableStateOf<WeeklyReviewSummary?>(null) }
    var error by remember(weekStart) { mutableStateOf<String?>(null) }
    var refreshKey by remember(weekStart) { mutableIntStateOf(0) }
    var schedulingTask by remember(weekStart) { mutableStateOf<TaskEntity?>(null) }
    LaunchedEffect(weekStart, refreshKey) {
        runCatching { repository.weeklyReview(weekStart, weekStart.plusDays(7)) }
            .onSuccess { summary = it; error = null }
            .onFailure { error = it.message ?: if (english) "Could not load the weekly review." else "مرور هفته بارگذاری نشد." }
    }
    val taskNames = tasks.associate { it.id to it.title }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (english) "Weekly review · $weekStart" else "مرور هفته · $weekStart") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    error != null -> Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    summary == null -> Text(if (english) "Loading review..." else "در حال بارگذاری گزارش...")
                    else -> {
                        val report = summary!!
                        Text(if (english) "Planned: ${report.plannedMinutes} min" else "برنامه‌ریزی‌شده: ${report.plannedMinutes} دقیقه", style = MaterialTheme.typography.titleMedium)
                        Text(if (english) "Actual focus recorded: ${report.actualFocusSeconds / 60} min" else "تمرکز واقعی ثبت‌شده: ${report.actualFocusSeconds / 60} دقیقه", style = MaterialTheme.typography.titleMedium)
                        Text(if (english) "Completed tasks: ${report.completedTaskCount}" else "کارهای تکمیل‌شده: ${report.completedTaskCount}", style = MaterialTheme.typography.titleMedium)
                        Text(if (english) "Planned sessions" else "جلسه‌های ثبت‌شده", style = MaterialTheme.typography.titleSmall)
                        if (report.plannedSessions.isEmpty()) Text(if (english) "No planning history was recorded for this week." else "برای این هفته سابقهٔ برنامه‌ریزی ثبت نشده است.")
                        report.plannedSessions.forEach { item ->
                            Text("${item.plannedDate} · ${taskNames[item.taskId] ?: "Task #${item.taskId}"} · ${item.estimatedMinutes?.let { if (english) "$it min" else "$it دقیقه" } ?: if (english) "No estimate" else "بدون تخمین"}")
                        }
                        Text(if (english) "Next week" else "ادامهٔ کار در هفتهٔ بعد", style = MaterialTheme.typography.titleSmall)
                        if (report.nextWeekPlans.isEmpty()) Text(if (english) "No next-week sessions are scheduled yet." else "هنوز جلسه‌ای برای هفتهٔ بعد ثبت نشده است.")
                        report.nextWeekPlans.forEach { item ->
                            Text("${item.plannedDate} · ${taskNames[item.taskId] ?: "Task #${item.taskId}"} · ${item.estimatedMinutes?.let { if (english) "$it min" else "$it دقیقه" } ?: if (english) "No estimate" else "بدون تخمین"}")
                        }
                        if (report.remainingWork.isNotEmpty()) {
                            Text(if (english) "Remaining work" else "کار باقی‌مانده", style = MaterialTheme.typography.titleSmall)
                            report.remainingWork.forEach { remaining ->
                                val task = tasks.firstOrNull { it.id == remaining.taskId && !it.completed && !it.archived }
                                val nextPlan = report.nextWeekPlans.firstOrNull { it.taskId == remaining.taskId }
                                Row(horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(Modifier.weight(1f)) {
                                        Text(taskNames[remaining.taskId] ?: "Task #${remaining.taskId}")
                                        Text(if (english) "${remaining.remainingMinutes} min estimated remaining" else "${remaining.remainingMinutes} دقیقه زمان تخمینی باقی‌مانده",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (nextPlan != null) {
                                        Text(if (english) "Scheduled ${nextPlan.plannedDate}" else "ثبت‌شده برای ${nextPlan.plannedDate}",
                                            style = MaterialTheme.typography.labelSmall)
                                    } else if (task != null) {
                                        TextButton(onClick = { schedulingTask = task }) {
                                            Text(if (english) "Plan next week" else "برنامه‌ریزی ادامه کار")
                                        }
                                    }
                                }
                            }
                        }
                        Text(if (english) "Completed tasks" else "تکمیل‌ها", style = MaterialTheme.typography.titleSmall)
                        if (report.completedTasks.isEmpty()) Text(if (english) "No task completions were recorded this week." else "هیچ تکمیل ثبت‌شده‌ای در این هفته وجود ندارد.")
                        report.completedTasks.forEach { item ->
                            Text("${item.activityDate} · ${taskNames[item.taskId] ?: "Task #${item.taskId}"}")
                        }
                        Text(
                            if (english) "Only saved records are used. Missing history from older weeks is never guessed."
                            else "گزارش فقط از سابقهٔ ثبت‌شده استفاده می‌کند؛ برای هفته‌های قدیمی، تکمیل یا تمرکز حدس زده نمی‌شود.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (english) "Close" else "بستن") } }
    )
    schedulingTask?.let { task ->
        ScheduleRemainingDialog(
            repository = repository,
            task = task,
            weekStart = weekStart.plusDays(7),
            initialMinutes = summary?.remainingWork?.firstOrNull { it.taskId == task.id }?.remainingMinutes,
            onDismiss = { schedulingTask = null },
            onSaved = {
                schedulingTask = null
                refreshKey += 1
            }
        )
    }
}

@Composable
private fun ScheduleRemainingDialog(
    repository: WeeklyPlanningRepository,
    task: TaskEntity,
    weekStart: LocalDate,
    initialMinutes: Int?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val english = java.util.Locale.getDefault().language == "en"
    val scope = rememberCoroutineScope()
    val days = if (english) listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
        else listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")
    var selectedDate by remember(task.id, weekStart) { mutableStateOf(weekStart) }
    var estimate by remember(task.id, initialMinutes) { mutableStateOf(initialMinutes?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (english) "Plan remaining work" else "برنامه‌ریزی کار باقی‌مانده") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(task.title)
                Text(task.dueDate?.let { if (english) "Deadline remains $it" else "موعد تحویل $it بدون تغییر" }
                    ?: if (english) "No deadline" else "بدون موعد")
                days.forEachIndexed { index, label ->
                    val date = weekStart.plusDays(index.toLong())
                    OutlinedButton(onClick = { selectedDate = date }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (date == selectedDate) "✓ $label · $date" else "$label · $date")
                    }
                }
                OutlinedTextField(
                    value = estimate,
                    onValueChange = { estimate = it.filter(Char::isDigit) },
                    label = { Text(if (english) "Remaining estimate (minutes)" else "تخمین زمان باقی‌مانده (دقیقه)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minutes = estimate.toIntOrNull()?.takeIf { it > 0 } ?: return@Button
                    scope.launch {
                        repository.schedule(task.id, selectedDate, minutes)
                        onSaved()
                    }
                },
                enabled = estimate.toIntOrNull()?.let { it > 0 } == true
            ) { Text(if (english) "Add to next week" else "ثبت در هفتهٔ بعد") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (english) "Cancel" else "انصراف") } }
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
