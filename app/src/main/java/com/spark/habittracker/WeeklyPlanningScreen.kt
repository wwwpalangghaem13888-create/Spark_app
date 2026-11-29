package com.spark.habittracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

private fun plannerEnglish() = Locale.getDefault().language == "en"
private fun plannerDays(english: Boolean) =
    if (english) listOf("Sat", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri")
    else listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

@Composable
fun WeeklyPlanningScreen(repository: WeeklyPlanningRepository, tasks: List<TaskEntity>, onBack: () -> Unit) {
    val english = plannerEnglish()
    val dayNames = plannerDays(english)
    val scope = rememberCoroutineScope()
    var weekStart by remember { mutableStateOf(saturdayWeekStart(LocalDate.now())) }
    val weekEnd = weekStart.plusDays(7)
    val plans by repository.observePlans(weekStart, weekEnd).collectAsState(initial = emptyList())
    val capacities by repository.observeCapacities(weekStart, weekEnd).collectAsState(initial = emptyList())
    val activeTasks = tasks.filter { !it.completed && !it.archived }
    val plansByTask = plans.groupBy { it.taskId }
    val taskById = activeTasks.associateBy { it.id }
    var selectedTask by remember { mutableStateOf<TaskEntity?>(null) }
    var showReview by remember { mutableStateOf(false) }
    var recoveryPlan by remember { mutableStateOf<TaskPlanEntity?>(null) }
    var removePlan by remember { mutableStateOf<TaskPlanEntity?>(null) }
    var capacityProposal by remember { mutableStateOf<CapacityMoveProposal?>(null) }
    var capacityInputs by remember(weekStart, capacities) {
        mutableStateOf(capacities.associate { it.date to it.capacityMinutes.toString() })
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = if (english) "Back to tasks" else "بازگشت به کارها") }
                Text(if (english) "Weekly plan" else "برنامه هفتگی", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showReview = true }) {
                        Text(if (english) "Review" else "مرور هفته")
                    }
                    IconButton(onClick = { weekStart = weekStart.minusWeeks(1) }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = if (english) "Previous week" else "هفته قبل")
                    }
                    IconButton(onClick = { weekStart = weekStart.plusWeeks(1) }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = if (english) "Next week" else "هفته بعد")
                    }
                }
            }
            Text("${weekStart} – ${weekEnd.minusDays(1)}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                item {
                    Text(if (english) "Open tasks" else "کارهای باز", style = MaterialTheme.typography.titleMedium)
                    if (activeTasks.isEmpty()) Text(if (english) "No open tasks to plan." else "کار بازی برای برنامه‌ریزی وجود ندارد.")
                }
                items(activeTasks, key = { "planner-task-${it.id}" }) { task ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(task.title, style = MaterialTheme.typography.bodyLarge)
                                Text(task.dueDate?.let { (if (english) "Due: " else "موعد: ") + it }
                                    ?: if (english) "No deadline" else "بدون موعد تحویل",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                val taskDates = plansByTask[task.id].orEmpty().map { it.plannedDate }.distinct().sorted()
                                if (taskDates.isNotEmpty()) Text(
                                    (if (english) "Sessions this week: " else "جلسه‌های این هفته: ") + taskDates.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Button(onClick = { selectedTask = task }) {
                                Text(if (plansByTask[task.id].isNullOrEmpty()) {
                                    if (english) "Choose day" else "تعیین روز"
                                } else if (english) "Add session" else "افزودن جلسه")
                            }
                        }
                    }
                }
                items((0L..6L).toList(), key = { "day-${weekStart.plusDays(it)}" }) { offset ->
                    val day = weekStart.plusDays(offset)
                    val dayPlans = plans.filter { it.plannedDate == day.toString() }
                    val capacity = capacities.firstOrNull { it.date == day.toString() }?.capacityMinutes
                    val load = plannedDayLoad(dayPlans, capacity)
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${dayNames[offset.toInt()]} · $day", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = capacityInputs[day.toString()].orEmpty(),
                                    onValueChange = { input -> capacityInputs = capacityInputs + (day.toString() to input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("")) },
                                    modifier = Modifier.weight(1f),
                                    label = { Text(if (english) "Daily capacity (min)" else "ظرفیت روز (دقیقه)") },
                                    singleLine = true
                                )
                                Button(onClick = {
                                    capacityInputs[day.toString()]?.toIntOrNull()?.takeIf { it > 0 }?.let { minutes ->
                                        scope.launch { repository.setCapacity(day, minutes) }
                                    }
                                }) { Text(if (english) "Save" else "ذخیره") }
                            }
                            Text(
                                if (capacity == null) {
                                    if (english) "${load.estimatedMinutes} estimated min · capacity not set"
                                    else "${load.estimatedMinutes} دقیقه تخمینی · ظرفیت تعیین نشده"
                                } else if (english) "${load.estimatedMinutes} of $capacity min planned"
                                else "${load.estimatedMinutes} از $capacity دقیقه برنامه‌ریزی شده",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (load.unestimatedTasks > 0) Text(
                                if (english) "${load.unestimatedTasks} without estimate" else "${load.unestimatedTasks} کار بدون تخمین"
                            )
                            if (load.overloadMinutes > 0) {
                                Text(
                                    if (english) "Over capacity by ${load.overloadMinutes} min."
                                    else "اضافه‌بار: ${load.overloadMinutes} دقیقه.",
                                    color = MaterialTheme.colorScheme.error
                                )
                                val proposal = remember(plans, capacities, day) {
                                    proposeCapacityMove(plans, capacities, day)
                                }
                                if (proposal != null) {
                                    TextButton(onClick = { capacityProposal = proposal }) {
                                        Text(if (english) "Suggest one safe move" else "پیشنهاد یک انتقال با ظرفیت مشخص")
                                    }
                                } else {
                                    Text(
                                        if (english) "No destination with a known free capacity."
                                        else "روز مقصد با ظرفیت ثبت‌شده و فضای کافی پیدا نشد.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (dayPlans.isEmpty()) Text(
                                if (english) "Nothing planned for this day." else "هنوز کاری برای این روز برنامه‌ریزی نشده.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            dayPlans.forEach { plan ->
                                val task = taskById[plan.taskId]
                                if (task != null) PlannedTaskRow(
                                    task = task, plan = plan, weekStart = weekStart,
                                    onRecover = { recoveryPlan = plan },
                                    onRemove = { removePlan = plan }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        selectedTask?.let { task ->
            ScheduleTaskDialog(task, weekStart, onDismiss = { selectedTask = null }) { date, estimate ->
                selectedTask = null
                scope.launch { repository.schedule(task.id, date, estimate) }
            }
        }
        if (showReview) WeeklyReviewDialog(repository, tasks, weekStart) { showReview = false }
        recoveryPlan?.let { plan ->
            RecoveryDialog(
                repository = repository,
                task = tasks.firstOrNull { it.id == plan.taskId },
                plan = plan,
                onDismiss = { recoveryPlan = null },
                onConfirm = { preview ->
                    scope.launch {
                        if (repository.confirmRecovery(preview)) recoveryPlan = null
                    }
                }
            )
        }
        removePlan?.let { plan ->
            RemovePlanDialog(
                task = tasks.firstOrNull { it.id == plan.taskId },
                plan = plan,
                onDismiss = { removePlan = null },
                onConfirm = {
                    scope.launch {
                        repository.remove(plan.id)
                        removePlan = null
                    }
                }
            )
        }
        capacityProposal?.let { proposal ->
            CapacityMoveDialog(
                proposal = proposal,
                task = tasks.firstOrNull { it.id == proposal.plan.taskId },
                onDismiss = { capacityProposal = null },
                onConfirm = {
                    scope.launch {
                        repository.move(proposal.plan.id, proposal.toDate)
                        capacityProposal = null
                    }
                }
            )
        }
    }
}

@Composable
private fun PlannedTaskRow(task: TaskEntity, plan: TaskPlanEntity,
    onRecover: () -> Unit, onRemove: () -> Unit) {
    val english = plannerEnglish()
    val dayNames = plannerDays(english)
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(task.title)
            Text(plan.estimatedMinutes?.let { if (english) "$it min estimated" else "$it دقیقه تخمینی" }
                ?: if (english) "No estimate" else "بدون تخمین",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            task.dueDate?.let { Text((if (english) "Deadline: " else "موعد تحویل: ") + it, style = MaterialTheme.typography.labelSmall) }
        }
        TextButton(onClick = { expanded = true }) { Text(if (english) "Move" else "انتقال") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(if (english) "Recover / move with preview" else "جبران / انتقال با پیش‌نمایش") },
                onClick = { expanded = false; onRecover() }
            )
            DropdownMenuItem(text = { Text(if (english) "Remove from plan" else "حذف از برنامه") },
                onClick = { expanded = false; onRemove() })
        }
    }
}

@Composable
private fun ScheduleTaskDialog(task: TaskEntity, weekStart: LocalDate, onDismiss: () -> Unit,
    onConfirm: (LocalDate, Int?) -> Unit) {
    val english = plannerEnglish()
    val dayNames = plannerDays(english)
    var selectedDate by remember(task.id, weekStart) { mutableStateOf(weekStart) }
    var estimate by remember(task.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text((if (english) "Plan: " else "برنامه‌ریزی: ") + task.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (english) "Choose an execution day. The deadline stays unchanged." else "روز انجام را انتخاب کن. موعد تحویل تغییر نمی‌کند.")
                plannerDays(english).forEachIndexed { index, name ->
                    val date = weekStart.plusDays(index.toLong())
                    FilterChip(selected = selectedDate == date, onClick = { selectedDate = date },
                        label = { Text("$name · $date") })
                }
                OutlinedTextField(estimate, { input -> estimate = input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("") },
                    label = { Text(if (english) "Estimate (minutes, optional)" else "تخمین زمان (دقیقه، اختیاری)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val minutes = estimate.toIntOrNull()
                if (minutes == null || minutes > 0) onConfirm(selectedDate, minutes)
            }) { Text(if (english) "Add to week" else "ثبت در هفته") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (english) "Cancel" else "انصراف") } }
    )
}
