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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale



@Composable
fun WeeklyPlanningScreen(repository: WeeklyPlanningRepository, tasks: List<TaskEntity>, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val dateFormatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    val operationError = stringResource(R.string.weekly_operation_error)
    val moveConflictError = stringResource(R.string.weekly_move_conflict)
    var operationMessage by remember { mutableStateOf<String?>(null) }
    val plannerDayNames = listOf(stringResource(R.string.weekday_sat_full), stringResource(R.string.weekday_sun_full), stringResource(R.string.weekday_mon_full), stringResource(R.string.weekday_tue_full), stringResource(R.string.weekday_wed_full), stringResource(R.string.weekday_thu_full), stringResource(R.string.weekday_fri_full))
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
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.weekly_back_to_tasks)) }
            Text(stringResource(R.string.weekly_title), style = MaterialTheme.typography.titleLarge)
            Row {
                IconButton(onClick = { weekStart = weekStart.minusWeeks(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.weekly_previous))
                }
                IconButton(onClick = { weekStart = weekStart.plusWeeks(1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.weekly_next))
                }
            }
        }
        Text(stringResource(R.string.weekly_date_range, localizedDateLabel(weekStart, "d MMMM yyyy", locale), localizedDateLabel(weekEnd.minusDays(1), "d MMMM yyyy", locale)), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        operationMessage?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10), modifier = Modifier.fillMaxSize()) {
            item {
                Text(stringResource(R.string.weekly_open_tasks), style = MaterialTheme.typography.titleMedium)
                if (activeTasks.isEmpty()) Text(stringResource(R.string.weekly_no_open_tasks))
            }
            items(activeTasks, key = { "planner-task-${it.id}" }) { task ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(task.title, style = MaterialTheme.typography.bodyLarge)
                            Text(task.dueDate?.let { stringResource(R.string.weekly_due_prefix, it) } ?: stringResource(R.string.weekly_no_due),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val taskDates = plansByTask[task.id].orEmpty().map { it.plannedDate }.distinct().sorted()
                            if (taskDates.isNotEmpty()) Text(stringResource(R.string.weekly_sessions, taskDates.joinToString(", ")),
                                style = MaterialTheme.typography.labelSmall)
                        }
                        Button(onClick = { selectedTask = task }) { Text(if (plansByTask[task.id].isNullOrEmpty()) stringResource(R.string.weekly_set_day) else stringResource(R.string.weekly_add_session)) }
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
                        Text("${plannerDayNames[offset.toInt()]} · ${localizedDateLabel(day, "d MMMM yyyy", locale)}", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = capacityInputs[day.toString()].orEmpty(),
                                onValueChange = { input -> capacityInputs = capacityInputs + (day.toString() to input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("")) },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.weekly_capacity)) },
                                singleLine = true
                            )
                            Button(onClick = {
                                capacityInputs[day.toString()]?.toIntOrNull()?.takeIf { it > 0 }?.let { minutes ->
                                    scope.launch { try { repository.setCapacity(day, minutes); operationMessage = null } catch (error: Exception) { if (error is CancellationException) throw error; operationMessage = operationError } }
                                }
                            }) { Text(stringResource(R.string.weekly_save)) }
                        }
                        Text(
                            if (capacity == null) stringResource(R.string.weekly_capacity_unset, load.estimatedMinutes)
                            else stringResource(R.string.weekly_planned_capacity, load.estimatedMinutes, capacity),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (load.unestimatedTasks > 0) Text(stringResource(R.string.weekly_unestimated_tasks, load.unestimatedTasks))
                        if (load.overloadMinutes > 0) {
                            Text(stringResource(R.string.weekly_overload, load.overloadMinutes),
                                color = MaterialTheme.colorScheme.error)
                        }
                        if (dayPlans.isEmpty()) Text(stringResource(R.string.weekly_day_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        dayPlans.forEach { plan ->
                            val task = taskById[plan.taskId]
                            if (task != null) PlannedTaskRow(
                                task = task, plan = plan, weekStart = weekStart, dayNames = plannerDayNames,
                                occupiedDates = plansByTask[plan.taskId].orEmpty().map { it.plannedDate }.toSet(),
                                onMove = { date -> scope.launch { try { operationMessage = if (repository.move(plan.id, date)) null else moveConflictError } catch (error: Exception) { if (error is CancellationException) throw error; operationMessage = operationError } } },
                                onRemove = { scope.launch { try { repository.remove(plan.id); operationMessage = null } catch (error: Exception) { if (error is CancellationException) throw error; operationMessage = operationError } } }
                            )
                        }
                    }
                }
            }
        }
    }

    selectedTask?.let { task ->
        ScheduleTaskDialog(task, weekStart, plannerDayNames, onDismiss = { selectedTask = null }) { date, estimate ->
            selectedTask = null
            scope.launch { try { repository.schedule(task.id, date, estimate); operationMessage = null } catch (error: Exception) { if (error is CancellationException) throw error; operationMessage = operationError } }
        }
    }
}

@Composable
private fun PlannedTaskRow(
    task: TaskEntity,
    plan: TaskPlanEntity,
    weekStart: LocalDate,
    dayNames: List<String>,
    occupiedDates: Set<String>,
    onMove: (LocalDate) -> Unit,
    onRemove: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(task.title)
            Text(plan.estimatedMinutes?.let { stringResource(R.string.weekly_estimated_minutes, it) } ?: stringResource(R.string.weekly_no_estimate),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            task.dueDate?.let { Text(stringResource(R.string.weekly_due_date, it), style = MaterialTheme.typography.labelSmall) }
        }
        TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.weekly_move)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (0L..6L).forEach { offset ->
                val date = weekStart.plusDays(offset)
                val alreadyScheduled = date.toString() in occupiedDates && date.toString() != plan.plannedDate
                DropdownMenuItem(
                    text = { Text(dayNames[offset.toInt()] + " · " + date) },
                    enabled = !alreadyScheduled,
                    onClick = { expanded = false; if (date.toString() != plan.plannedDate) onMove(date) }
                )
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.weekly_remove)) }, onClick = { expanded = false; onRemove() })
        }
    }
}

@Composable
private fun ScheduleTaskDialog(task: TaskEntity, weekStart: LocalDate, dayNames: List<String>, onDismiss: () -> Unit,
    onConfirm: (LocalDate, Int?) -> Unit) {
    var selectedDate by remember(task.id, weekStart) { mutableStateOf(weekStart) }
    var estimate by remember(task.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.weekly_schedule_task, task.title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                Text(stringResource(R.string.weekly_choose_day_hint))
                dayNames.forEachIndexed { index, name ->
                    val date = weekStart.plusDays(index.toLong())
                    FilterChip(selected = selectedDate == date, onClick = { selectedDate = date },
                        label = { Text("$name · $date") })
                }
                OutlinedTextField(estimate, { input -> estimate = input.mapNotNull { char -> char.digitToIntOrNull()?.toString() }.joinToString("") },
                    label = { Text(stringResource(R.string.weekly_time_estimate)) }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                val minutes = estimate.toIntOrNull()
                if (minutes == null || minutes > 0) onConfirm(selectedDate, minutes)
            }) { Text(stringResource(R.string.weekly_add_to_week)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.weekly_cancel)) } }
    )
}
