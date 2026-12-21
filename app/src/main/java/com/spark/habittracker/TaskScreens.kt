package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions
import com.spark.habittracker.ui.theme.LocalSparkMotionEnabled
import com.spark.habittracker.ui.theme.SparkMotion

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.scale
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlinx.coroutines.launch

@Composable
fun TaskListScreen(
    tasks: List<TaskEntity>,
    onToggle: (TaskEntity, Boolean) -> Unit,
    onEdit: (TaskEntity) -> Unit,
    onArchive: (TaskEntity) -> Unit,
    onDelete: (TaskEntity) -> Unit,
    onDuplicate: (TaskEntity) -> Unit,
    onRestore: (TaskEntity) -> Unit,
    archivedTasks: List<TaskEntity>,
    productivityDao: ProductivityDao
) {
    val motionEnabled = LocalSparkMotionEnabled.current
    var showArchived by remember { mutableStateOf(false) }
    var selectedSubtaskTaskId by remember { mutableStateOf<Long?>(null) }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableIntStateOf(0) }
    val today = LocalDate.now()
    val sourceTasks = if (showArchived) archivedTasks else tasks
    val visible = sourceTasks.filter { task ->
        val matchesText = search.isBlank() ||
            task.title.contains(search, ignoreCase = true) ||
            task.description.contains(search, ignoreCase = true) ||
            task.tags.contains(search, ignoreCase = true)
        val matchesFilter = when (filter) {
            1 -> !task.completed
            2 -> task.completed
            3 -> taskIsOverdue(task, today)
            else -> true
        }
        matchesText && matchesFilter
    }

    Column(
        Modifier.fillMaxSize().padding(SparkDimensions.dp16),
        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)
    ) {
        Text(stringResource(R.string.task_screen_title), style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.task_search_hint)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp6)) {
            listOf(stringResource(R.string.task_filter_all), stringResource(R.string.task_filter_open), stringResource(R.string.task_filter_completed), stringResource(R.string.task_filter_overdue)).forEachIndexed { index, label ->
                FilterChip(
                    selected = filter == index,
                    onClick = { filter = index },
                    label = { Text(label) }
                )
            }
            FilterChip(selected = showArchived, onClick = { showArchived = !showArchived }, label = { Text(if (showArchived) stringResource(R.string.task_show_active) else stringResource(R.string.task_archive)) })
        }
        if (visible.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = SparkDimensions.dp36),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(painterResource(R.drawable.spark_empty_state), contentDescription = stringResource(R.string.empty_state_illustration_description), modifier = Modifier.size(SparkDimensions.dp116))
                Text(if (sourceTasks.isEmpty()) if (showArchived) stringResource(R.string.task_archive_empty) else stringResource(R.string.task_list_empty) else stringResource(R.string.task_filter_empty))
                Text(stringResource(R.string.task_first_task_hint))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)
            ) {
                items(visible, key = { it.id }) { task ->
                    Box(Modifier.animateItem(
                        fadeInSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null,
                        placementSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else null,
                        fadeOutSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null
                    )) {
                    TaskCard(
                        task = task,
                        onToggle = { onToggle(task, !task.completed) },
                        onEdit = { onEdit(task) },
                        onArchive = { onArchive(task) },
                        onDelete = { onDelete(task) },
                        onDuplicate = { onDuplicate(task) },
                        onManageSubtasks = { selectedSubtaskTaskId = task.id },
                        onRestore = { onRestore(task) }
                    )
                    }
                }
            }
        }
    }
    selectedSubtaskTaskId?.let { taskId ->
        TaskSubtasksDialog(taskId, productivityDao, onDismiss = { selectedSubtaskTaskId = null })
    }
}

@Composable
private fun TaskCard(
    task: TaskEntity,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    onDuplicate: () -> Unit,
    onManageSubtasks: () -> Unit,
    onRestore: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val motionEnabled = LocalSparkMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val checkScale by animateFloatAsState(
        targetValue = if (task.completed && motionEnabled) 1.12f else 1f,
        animationSpec = tween(if (motionEnabled) SparkMotion.standardMillis else 0),
        label = "task-check-bounce"
    )
    val overdue = taskIsOverdue(task, LocalDate.now())
    Row(
        Modifier.fillMaxWidth().animateContentSize(tween(if (motionEnabled) SparkMotion.standardMillis else 0)).padding(SparkDimensions.dp2),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle() }, modifier = Modifier.scale(checkScale)) {
            Icon(
                if (task.completed) Icons.Default.CheckCircle else Icons.Default.Circle,
                contentDescription = if (task.completed) stringResource(R.string.task_restore) else stringResource(R.string.task_complete),
                tint = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Column(Modifier.weight(1f).clickable(onClick = onEdit).padding(vertical = SparkDimensions.dp10)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleMedium,
                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
            )
            val details = listOfNotNull(
                task.category,
                stringResource(taskPriorityStringRes(task.priority)),
                task.dueDate?.let { stringResource(R.string.task_due_prefix, it) },
                task.startAt?.let { stringResource(R.string.task_start_prefix, formatTaskTime(it)) },
                task.endAt?.let { stringResource(R.string.task_end_prefix, formatTaskTime(it)) }
            ).joinToString(" • ")
            Text(details, style = MaterialTheme.typography.bodySmall)
            if (task.description.isNotBlank()) {
                Text(task.description, style = MaterialTheme.typography.bodySmall, maxLines = 2)
            }
            if (overdue) Text(stringResource(R.string.task_filter_overdue), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            if (task.tags.isNotBlank()) Text(task.tags, style = MaterialTheme.typography.labelSmall)
        }
        Box {
            TextButton(onClick = { menuOpen = true }) { Text("•••") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.task_edit)) },
                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                    onClick = { menuOpen = false; onEdit() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.task_subtasks)) },
                    onClick = { menuOpen = false; onManageSubtasks() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.task_duplicate)) },
                    onClick = { menuOpen = false; onDuplicate() }
                )
                DropdownMenuItem(
                    text = { Text(if (task.archived) stringResource(R.string.task_restore_archive) else stringResource(R.string.task_archive)) },
                    leadingIcon = { Icon(Icons.Default.Archive, null) },
                    onClick = { menuOpen = false; if (task.archived) onRestore() else onArchive() }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.task_delete_permanently)) },
                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                    onClick = { menuOpen = false; confirmDelete = true }
                )
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.task_delete_title)) },
        text = { Text(stringResource(R.string.task_delete_warning)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } }
    )
}


@Composable
private fun TaskSubtasksDialog(taskId: Long, dao: ProductivityDao, onDismiss: () -> Unit) {
    val subtasks by dao.observeSubtasks(taskId).collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.task_subtasks_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                OutlinedTextField(title, { title = it }, label = { Text(stringResource(R.string.task_subtask_title)) }, singleLine = true)
                subtasks.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(
                            checked = item.isCompleted,
                            onCheckedChange = { checked -> scope.launch { dao.setSubtaskCompleted(item.id, checked) } }
                        )
                        Text(item.title, modifier = Modifier.weight(1f))
                        TextButton(onClick = { scope.launch { dao.deleteSubtask(item.id) } }) { Text(stringResource(R.string.action_delete)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isNotBlank()) scope.launch {
                    dao.saveSubtask(TaskSubtaskEntity(taskId = taskId, title = title.trim(), position = subtasks.size))
                    title = ""
                }
            }) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } }
    )
}

@Composable
fun TaskEditorDialog(
    initial: TaskEntity?,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    val defaultCategory = stringResource(R.string.task_category_default)
    var category by remember(initial, defaultCategory) { mutableStateOf(initial?.category ?: defaultCategory) }
    var dueDate by remember(initial) { mutableStateOf(initial?.dueDate.orEmpty()) }
    var startAt by remember(initial) { mutableStateOf(initial?.startAt?.let { formatTaskTime(it) }.orEmpty()) }
    var endAt by remember(initial) { mutableStateOf(initial?.endAt?.let { formatTaskTime(it) }.orEmpty()) }
    var reminderAt by remember(initial) { mutableStateOf(initial?.reminderAt?.let { formatTaskTime(it) }.orEmpty()) }
    var recurrence by remember(initial) { mutableStateOf(initial?.recurrenceRule?.substringBefore(":")) }
    var reminderEnabled by remember(initial) { mutableStateOf(initial?.reminderAt != null) }
    val weekdays = listOf(
        "MONDAY" to stringResource(R.string.weekday_monday), "TUESDAY" to stringResource(R.string.weekday_tuesday), "WEDNESDAY" to stringResource(R.string.weekday_wednesday),
        "THURSDAY" to stringResource(R.string.weekday_thursday), "FRIDAY" to stringResource(R.string.weekday_friday), "SATURDAY" to stringResource(R.string.weekday_saturday), "SUNDAY" to stringResource(R.string.weekday_sunday)
    )
    var weeklyDays by remember(initial) {
        mutableStateOf(
            initial?.recurrenceRule?.substringAfter("WEEKLY:", "")
                ?.takeIf { it.isNotBlank() }
                ?.split(",")?.map { it.trim().uppercase() }?.toSet()
                ?: if (initial?.recurrenceRule == "WEEKLY") {
                    runCatching { LocalDate.parse(initial.dueDate).dayOfWeek.name }.getOrNull()?.let { setOf(it) } ?: emptySet()
                } else emptySet()
        )
    }
    var tags by remember(initial) { mutableStateOf(initial?.tags.orEmpty()) }
    var priority by remember(initial) { mutableIntStateOf(initial?.priority ?: 1) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null || initial.id == 0L) stringResource(R.string.task_new) else stringResource(R.string.task_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                OutlinedTextField(title, { title = it; error = null }, label = { Text(stringResource(R.string.field_title)) }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.field_description)) }, minLines = 2)
                OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.field_category)) }, singleLine = true)
                OutlinedTextField(dueDate, { dueDate = it; error = null }, label = { Text(stringResource(R.string.task_due_format)) }, singleLine = true)
                OutlinedTextField(startAt, { startAt = it; error = null }, label = { Text(stringResource(R.string.task_start_format)) }, singleLine = true)
                OutlinedTextField(endAt, { endAt = it; error = null }, label = { Text(stringResource(R.string.task_end_format)) }, singleLine = true)
                Text(stringResource(R.string.task_repeats_question))
                Text(stringResource(R.string.task_one_time_hint), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    FilterChip(
                        selected = recurrence == null,
                        onClick = { recurrence = null },
                        label = { Text(stringResource(R.string.task_one_time)) }
                    )
                    FilterChip(
                        selected = recurrence != null,
                        onClick = { if (recurrence == null) recurrence = "WEEKLY" },
                        label = { Text(stringResource(R.string.task_recurring)) }
                    )
                }
                if (recurrence != null) {
                    Text(stringResource(R.string.task_recurrence_pattern))
                    Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)) {
                        listOf("WEEKLY" to stringResource(R.string.task_weekdays), "DAILY" to stringResource(R.string.task_every_day), "WEEKDAYS" to stringResource(R.string.task_workdays), "MONTHLY" to stringResource(R.string.task_monthly)).forEach { (rule, label) ->
                            FilterChip(selected = recurrence == rule, onClick = { recurrence = rule }, label = { Text(label) })
                        }
                    }
                    if (recurrence == "WEEKLY") {
                        Text(stringResource(R.string.task_choose_repeat_days))
                        weekdays.chunked(4).forEach { group ->
                            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp4)) {
                                group.forEach { (key, label) ->
                                    FilterChip(
                                        selected = key in weeklyDays,
                                        onClick = { weeklyDays = if (key in weeklyDays) weeklyDays - key else weeklyDays + key },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it; if (!it) reminderAt = "" })
                    Text(stringResource(R.string.task_reminder_toggle))
                }
                if (reminderEnabled) {
                    OutlinedTextField(
                        reminderAt,
                        { reminderAt = it; error = null },
                        label = { Text(stringResource(R.string.task_reminder_time)) },
                        placeholder = { Text(stringResource(R.string.task_reminder_empty_hint)) },
                        singleLine = true
                    )
                }
                OutlinedTextField(tags, { tags = it }, label = { Text(stringResource(R.string.task_tags_hint)) }, singleLine = true)
                Text(stringResource(R.string.task_priority))
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)) {
                    listOf(stringResource(R.string.priority_low), stringResource(R.string.priority_normal), stringResource(R.string.priority_high), stringResource(R.string.priority_urgent)).forEachIndexed { index, label ->
                        FilterChip(selected = priority == index, onClick = { priority = index }, label = { Text(label) })
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (title.isBlank()) {
                    error = context.getString(R.string.task_title_required)
                } else {
                    val normalizedDate = dueDate.trim().ifBlank { null }
                    try {
                        normalizedDate?.let(LocalDate::parse)
                        val normalizedStart = startAt.trim().ifBlank { null }?.let(::parseTaskTime)
                        val normalizedEnd = endAt.trim().ifBlank { null }?.let(::parseTaskTime)
                        val normalizedReminder = reminderAt.trim().ifBlank { null }?.let(::parseTaskTime)
                        require(
                            normalizedReminder == null ||
                                normalizedReminder > System.currentTimeMillis() ||
                                normalizedReminder == initial?.reminderAt
                        ) { context.getString(R.string.task_reminder_future) }
                        require(normalizedStart == null || normalizedEnd == null || normalizedEnd > normalizedStart) {
                            context.getString(R.string.task_end_after_start)
                        }
                        require(recurrence == null || normalizedDate != null) {
                            context.getString(R.string.task_recurring_start_required)
                        }
                        require(recurrence != "WEEKLY" || weeklyDays.isNotEmpty()) {
                            context.getString(R.string.task_weekly_day_required)
                        }
                        onSave(
                            TaskEntity(
                                id = initial?.id ?: 0,
                                title = title,
                                description = description,
                                category = category,
                                dueDate = normalizedDate,
                                startAt = normalizedStart,
                                endAt = normalizedEnd,
                                reminderAt = if (reminderEnabled) normalizedReminder else null,
                                recurrenceRule = when (recurrence) {
                                    "WEEKLY" -> "WEEKLY:" + weekdays.filter { it.first in weeklyDays }.joinToString(",") { it.first }
                                    else -> recurrence
                                },
                                recurrenceParentId = initial?.recurrenceParentId,
                                priority = priority,
                                tags = tags,
                                completed = initial?.completed ?: false,
                                completedAt = initial?.completedAt,
                                archived = initial?.archived ?: false,
                                createdAt = initial?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    } catch (_: Exception) {
                        error = context.getString(R.string.task_invalid_date_time)
                    }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}


private fun parseTaskTime(value: String): Long =
    LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private fun formatTaskTime(value: Long): String =
    java.time.Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault())
        .toLocalDateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"))
