package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions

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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate

private val plannerDayNames = listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه")

@Composable
fun WeeklyPlanningScreen(repository: WeeklyPlanningRepository, tasks: List<TaskEntity>, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var weekStart by remember { mutableStateOf(saturdayWeekStart(LocalDate.now())) }
    val weekEnd = weekStart.plusDays(7)
    val plans by repository.observePlans(weekStart, weekEnd).collectAsState(initial = emptyList())
    val capacities by repository.observeCapacities(weekStart, weekEnd).collectAsState(initial = emptyList())
    val activeTasks = tasks.filter { !it.completed && !it.archived }
    val plansByTask = plans.groupBy { it.taskId }
    val taskById = activeTasks.associateBy { it.id }
    var selectedTask by remember { mutableStateOf<TaskEntity?>(null) }
    var capacityInputs by remember(weekStart, capacities) {
        mutableStateOf(capacities.associate { it.date to it.capacityMinutes.toString() })
    }

    Column(Modifier.fillMaxSize().padding(horizontal = SparkDimensions.dp16, vertical = SparkDimensions.dp10)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "بازگشت به کارها") }
            Text("برنامه هفتگی", style = MaterialTheme.typography.titleLarge)
            Row {
                IconButton(onClick = { weekStart = weekStart.minusWeeks(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "هفته قبل")
                }
                IconButton(onClick = { weekStart = weekStart.plusWeeks(1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "هفته بعد")
                }
            }
        }
        Text("${weekStart} تا ${weekEnd.minusDays(1)}", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10), modifier = Modifier.fillMaxSize()) {
            item {
                Text("کارهای باز", style = MaterialTheme.typography.titleMedium)
                if (activeTasks.isEmpty()) Text("کار بازی برای برنامه‌ریزی وجود ندارد.")
            }
            items(activeTasks, key = { "planner-task-${it.id}" }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.bodyLarge)
                            Text(task.dueDate?.let { "موعد: $it" } ?: "بدون موعد تحویل",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val taskDates = plansByTask[task.id].orEmpty().map { it.plannedDate }.distinct().sorted()
                            if (taskDates.isNotEmpty()) Text("جلسه‌های این هفته: " + taskDates.joinToString("، "),
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Button(onClick = { selectedTask = task }) { Text(if (plansByTask[task.id].isNullOrEmpty()) "تعیین روز" else "افزودن جلسه") }
                    }
                }
            }
            items((0L..6L).toList(), key = { "day-${weekStart.plusDays(it)}" }) { offset ->
                val day = weekStart.plusDays(offset)
                val dayPlans = plans.filter { it.plannedDate == day.toString() }
                val capacity = capacities.firstOrNull { it.date == day.toString() }?.capacityMinutes
                val load = plannedDayLoad(dayPlans, capacity)
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp12), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                        Text("${plannerDayNames[offset.toInt()]} · $day", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = capacityInputs[day.toString()].orEmpty(),
                                onValueChange = { input -> capacityInputs = capacityInputs + (day.toString() to input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("")) },
                                modifier = Modifier.weight(1f),
                                label = { Text("ظرفیت روز (دقیقه)") },
                                singleLine = true
                            )
                            Button(onClick = {
                                capacityInputs[day.toString()]?.toIntOrNull()?.takeIf { it > 0 }?.let { minutes ->
                                    scope.launch { repository.setCapacity(day, minutes) }
                                }
                            }) { Text("ذخیره") }
                        }
                        Text(
                            if (capacity == null) "${load.estimatedMinutes} دقیقه تخمینی · ظرفیت تعیین نشده"
                            else "${load.estimatedMinutes} از $capacity دقیقه برنامه‌ریزی شده",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (load.unestimatedTasks > 0) Text("${load.unestimatedTasks} کار بدون تخمین")
                        if (load.overloadMinutes > 0) {
                            Text("اضافه‌بار: ${load.overloadMinutes} دقیقه. انتقال یک کار به روز خلوت‌تر را بررسی کن.",
                                color = MaterialTheme.colorScheme.error)
                        }
                        if (dayPlans.isEmpty()) Text("هنوز کاری برای این روز برنامه‌ریزی نشده.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        dayPlans.forEach { plan ->
                            val task = taskById[plan.taskId]
                            if (task != null) PlannedTaskRow(
                                task = task, plan = plan, weekStart = weekStart,
                                onMove = { date -> scope.launch { repository.move(plan.id, date) } },
                                onRemove = { scope.launch { repository.remove(plan.id) } }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedTask?.let { task ->
        ScheduleTaskDialog(task, weekStart, onDismiss = { selectedTask = null }) { date, estimate ->
            selectedTask = null
            scope.launch { repository.schedule(task.id, date, estimate) }
        }
    }
}

@Composable
private fun PlannedTaskRow(task: TaskEntity, plan: TaskPlanEntity, weekStart: LocalDate,
    onMove: (LocalDate) -> Unit, onRemove: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(task.title)
            Text(plan.estimatedMinutes?.let { "$it دقیقه تخمینی" } ?: "بدون تخمین",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            task.dueDate?.let { Text("موعد تحویل: $it", style = MaterialTheme.typography.labelSmall) }
        }
        TextButton(onClick = { expanded = true }) { Text("انتقال") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (0L..6L).forEach { offset ->
                val date = weekStart.plusDays(offset)
                DropdownMenuItem(text = { Text(plannerDayNames[offset.toInt()] + " · " + date) },
                    onClick = { expanded = false; if (date.toString() != plan.plannedDate) onMove(date) })
            }
            DropdownMenuItem(text = { Text("حذف از برنامه") }, onClick = { expanded = false; onRemove() })
        }
    }
}

@Composable
private fun ScheduleTaskDialog(task: TaskEntity, weekStart: LocalDate, onDismiss: () -> Unit,
    onConfirm: (LocalDate, Int?) -> Unit) {
    var selectedDate by remember(task.id, weekStart) { mutableStateOf(weekStart) }
    var estimate by remember(task.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("برنامه‌ریزی: ${task.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                Text("روز انجام را انتخاب کن. موعد تحویل تغییر نمی‌کند.")
                plannerDayNames.forEachIndexed { index, name ->
                    val date = weekStart.plusDays(index.toLong())
                    FilterChip(selected = selectedDate == date, onClick = { selectedDate = date },
                        label = { Text("$name · $date") })
                }
                OutlinedTextField(estimate, { input -> estimate = input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("") },
                    label = { Text("تخمین زمان (دقیقه، اختیاری)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val minutes = estimate.toIntOrNull()
                if (minutes == null || minutes > 0) onConfirm(selectedDate, minutes)
            }) { Text("ثبت در هفته") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف") } }
    )
}
