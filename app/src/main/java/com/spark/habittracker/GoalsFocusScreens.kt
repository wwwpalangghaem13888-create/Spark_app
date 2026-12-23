package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions
import com.spark.habittracker.ui.theme.LocalSparkMotionEnabled
import com.spark.habittracker.ui.theme.SparkMotion

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

@Composable
fun GoalsScreen(repository: ProductivityRepository, tasks: List<TaskEntity>, habits: List<HabitEntity>, modifier: Modifier = Modifier) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val goals by repository.observeGoals().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var editorOpen by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("5") }
    var targetDate by remember { mutableStateOf("") }
    var selectedTaskIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedHabitIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    LazyColumn(modifier = modifier.fillMaxSize().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.goals_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.goals_progress_note), style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { title = ""; description = ""; target = "5"; targetDate = ""; selectedTaskIds = emptySet(); selectedHabitIds = emptySet(); error = null; editorOpen = true }) { Text(stringResource(R.string.goal_new)) }
            }
        }
        if (goals.isEmpty()) item {
            Card {
                Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp20), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(painterResource(R.drawable.spark_empty_state), contentDescription = stringResource(R.string.empty_state_illustration_description), modifier = Modifier.size(SparkDimensions.dp116))
                    Text(stringResource(R.string.goals_empty))
                    Text(stringResource(R.string.goals_empty_hint), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        items(goals, key = { it.id }) { goal ->
            val linkedIds by produceState(initialValue = emptyList<Long>(), goal.id) { value = repository.linkedTaskIds(goal.id) }
            val linkedHabitIds by produceState(initialValue = emptyList<Long>(), goal.id) { value = repository.linkedHabitIds(goal.id) }
            val linkedTasks = tasks.filter { it.id in linkedIds }
            val endDate = goal.targetDate?.let { LocalDate.parse(it) } ?: LocalDate.now()
            val startDate = LocalDate.parse(goal.startDate)
            val zoneId = java.time.ZoneId.systemDefault()
            val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val endMillis = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1
            val completed by produceState(initialValue = 0, goal.id, tasks, linkedHabitIds, startDate, endDate) {
                value = repository.completedLinkedTasks(
                    goal.id, startDate.toString(), endDate.toString(), startMillis, endMillis
                ) + repository.completedLinkedHabits(goal.id, startDate.toString(), endDate.toString())
            }
            val progress = goalProgressRatio(completed, goal.targetValue)
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = tween(if (motionEnabled) SparkMotion.progressMillis else 0),
                label = "goal-progress"
            )
            Card(modifier = Modifier.animateContentSize(tween(if (motionEnabled) SparkMotion.standardMillis else 0)).animateItem(
                fadeInSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null,
                placementSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else null,
                fadeOutSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null
            )) {
                Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                    Text(goal.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (goal.description.isNotBlank()) Text(goal.description, style = MaterialTheme.typography.bodySmall)
                    goal.targetDate?.let { Text(stringResource(R.string.goal_due_prefix, it), style = MaterialTheme.typography.labelSmall) }
                    Text(stringResource(R.string.goal_linked_progress, completed, goal.targetValue.toInt()), style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(progress = animatedProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp8))
                    Text(stringResource(R.string.goal_linked_summary, (progress * 100).toInt(), linkedTasks.size, linkedHabitIds.size), style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = { scope.launch { repository.archiveGoal(goal.id, System.currentTimeMillis()) } }) { Text(stringResource(R.string.goal_archive)) }
                }
            }
        }
    }

    if (editorOpen) AlertDialog(
        onDismissRequest = { editorOpen = false },
        title = { Text(stringResource(R.string.goal_create_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                OutlinedTextField(title, { title = it; error = null }, label = { Text(stringResource(R.string.goal_title_label)) }, singleLine = true)
                OutlinedTextField(description, { description = it }, label = { Text(stringResource(R.string.goal_description_label)) })
                OutlinedTextField(target, { target = it; error = null }, label = { Text(stringResource(R.string.goal_target_count)) }, singleLine = true)
                OutlinedTextField(
                    targetDate,
                    { targetDate = it; error = null },
                    label = { Text(stringResource(R.string.goal_date_format)) },
                    singleLine = true
                )
                Text(stringResource(R.string.goal_linked_tasks))
                tasks.filter { !it.archived }.forEach { task ->
                    FilterChip(selected = task.id in selectedTaskIds,
                        onClick = { selectedTaskIds = if (task.id in selectedTaskIds) selectedTaskIds - task.id else selectedTaskIds + task.id },
                        label = { Text(task.title) })
                }
                Text(stringResource(R.string.goal_linked_habits))
                habits.filter { it.isEnabled }.forEach { habit ->
                    FilterChip(selected = habit.id in selectedHabitIds,
                        onClick = { selectedHabitIds = if (habit.id in selectedHabitIds) selectedHabitIds - habit.id else selectedHabitIds + habit.id },
                        label = { Text(habit.title) })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedTarget = target.toDoubleOrNull()
                if (title.isBlank()) error = context.getString(R.string.goal_title_required)
                else if (parsedTarget == null || !parsedTarget.isFinite() || parsedTarget <= 0.0) error = context.getString(R.string.goal_target_invalid)
                else scope.launch {
                    val parsedDate = targetDate.trim().ifBlank { null }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    if (targetDate.isNotBlank() && parsedDate == null) {
                        error = context.getString(R.string.goal_date_invalid)
                        return@launch
                    }
                    if (parsedDate != null && parsedDate.isBefore(LocalDate.now())) {
                        error = context.getString(R.string.goal_date_past)
                        return@launch
                    }
                    repository.createGoal(
                        GoalEntity(title = title.trim(), description = description.trim(),
                            targetValue = parsedTarget, startDate = LocalDate.now().toString(), targetDate = parsedDate?.toString()),
                        selectedTaskIds,
                        selectedHabitIds
                    )
                    editorOpen = false
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = { editorOpen = false }) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
fun FocusScreen(repository: ProductivityRepository, modifier: Modifier = Modifier) {
    val session by repository.observeActiveFocusSession().collectAsState(initial = null)
    val activeSession = session
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var lastSessionCompleted by remember { mutableStateOf(false) }
    var selectedMinutes by remember { mutableLongStateOf(25L) }
    var selectedMode by remember { mutableStateOf("FOCUS") }
    var customMinutes by remember { mutableStateOf("25") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeSession?.id, activeSession?.pausedAt) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val remaining = activeSession?.let { focusRemainingSeconds(it, now) }
    val elapsed = activeSession?.let { focusElapsedSeconds(it, now) } ?: 0L
    val displaySeconds = if (activeSession?.mode == "STOPWATCH") elapsed else (remaining ?: 0L)
    val minutes = displaySeconds / 60
    val seconds = displaySeconds % 60
    val progress = activeSession?.let {
        if (it.mode == "STOPWATCH" || it.plannedDurationSeconds <= 0) 0f
        else (1f - (remaining ?: 0L).toFloat() / it.plannedDurationSeconds).coerceIn(0f, 1f)
    } ?: 0f
    val motionEnabled = LocalSparkMotionEnabled.current
    val animatedFocusProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(if (motionEnabled) SparkMotion.progressMillis else 0),
        label = "focus-progress"
    )

    LaunchedEffect(activeSession?.id, remaining, activeSession?.pausedAt) {
        val current = activeSession
        if (current != null && current.mode != "STOPWATCH" &&
            current.pausedAt == null && remaining == 0L
        ) {
            val changed = repository.finishFocusSession(
                current.id,
                current.plannedDurationSeconds,
                true,
                System.currentTimeMillis()
            )
            if (changed > 0) {
                repository.disableRemindersForOwner("FOCUS", current.id)
                FocusTimerService.stop(context)
                lastSessionCompleted = true
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(SparkDimensions.dp20), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp18)) {
        Text("Spark Focus", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.focus_session_saved_note), style = MaterialTheme.typography.bodySmall)
        if (activeSession == null) {
            if (lastSessionCompleted) {
                Text(stringResource(R.string.focus_session_saved), color = MaterialTheme.colorScheme.primary)
            }
            Text(stringResource(R.string.focus_session_type))
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)) {
                listOf("FOCUS" to stringResource(R.string.focus_mode_focus), "SHORT_BREAK" to stringResource(R.string.focus_mode_short_break), "LONG_BREAK" to stringResource(R.string.focus_mode_long_break), "STOPWATCH" to stringResource(R.string.focus_mode_stopwatch)).forEach { (key, label) ->
                    FilterChip(selected = selectedMode == key, onClick = { selectedMode = key }, label = { Text(label) })
                }
            }
            if (selectedMode != "STOPWATCH") {
                Text(stringResource(R.string.focus_session_duration))
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    (if (selectedMode == "FOCUS") listOf(25L, 50L, 90L) else listOf(5L, 15L)).forEach { value ->
                        FilterChip(selected = selectedMinutes == value, onClick = { selectedMinutes = value; customMinutes = value.toString() },
                            label = { Text(stringResource(R.string.gym_duration_minutes, value)) })
                    }
                }
                OutlinedTextField(customMinutes, {
                    customMinutes = it.filter(Char::isDigit)
                    customMinutes.toLongOrNull()?.takeIf { n -> n in 1L..180L }?.let { n -> selectedMinutes = n }
                }, label = { Text(stringResource(R.string.focus_duration_custom)) }, singleLine = true)
            }
            Button(onClick = { lastSessionCompleted = false; scope.launch {
                val start = System.currentTimeMillis()
                val planned = if (selectedMode == "STOPWATCH") 31_536_000L else selectedMinutes * 60
                val id = repository.insertFocusSession(FocusSessionEntity(mode = selectedMode, startedAt = start, plannedDurationSeconds = planned))
                if (selectedMode != "STOPWATCH") {
                    FocusTimerService.start(context, id, start + planned * 1000)
                    val reminder = ReminderEntity(ownerType = "FOCUS", ownerId = id, triggerAt = start + planned * 1000)
                    val reminderId = repository.insertReminder(reminder)
                    ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                    context.requestReminderAccessIfPossible()
                }
            } }) { Text(if (selectedMode == "STOPWATCH") stringResource(R.string.focus_start_stopwatch) else stringResource(R.string.focus_start_session)) }
        } else {
            Spacer(Modifier.height(SparkDimensions.dp20))
            Box(Modifier.fillMaxWidth().height(SparkDimensions.dp220), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(String.format(Locale.ROOT, "%02d:%02d", minutes, seconds), fontSize = SparkDimensions.sp52, fontWeight = FontWeight.Black)
                    Text(when {
                        activeSession.mode == "STOPWATCH" -> stringResource(R.string.focus_mode_stopwatch)
                        activeSession.mode == "SHORT_BREAK" -> stringResource(R.string.focus_mode_short_break)
                        activeSession.mode == "LONG_BREAK" -> stringResource(R.string.focus_mode_long_break)
                        activeSession.pausedAt != null -> stringResource(R.string.focus_status_paused)
                        else -> stringResource(R.string.focus_status_active)
                    }, style = MaterialTheme.typography.titleMedium)
                }
            }
            if (activeSession.mode != "STOPWATCH") LinearProgressIndicator(progress = animatedFocusProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp10))
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                if (activeSession.pausedAt == null) Button(onClick = { scope.launch {
                    repository.updateFocusPause(activeSession.id, now, activeSession.accumulatedPausedSeconds)
                    repository.disableRemindersForOwner("FOCUS", activeSession.id)
                    FocusTimerService.stop(context)
                } }) { Text(stringResource(R.string.focus_pause)) }
                else Button(onClick = { scope.launch {
                    val pausedSeconds = ((now - (activeSession.pausedAt ?: now)) / 1000).coerceAtLeast(0)
                    repository.updateFocusPause(activeSession.id, null, activeSession.accumulatedPausedSeconds + pausedSeconds)
                    val left = if (activeSession.mode == "STOPWATCH") 0L else remaining ?: 0L
                    if (left > 0) {
                        FocusTimerService.start(context, activeSession.id, now + left * 1000)
                        repository.deleteRemindersForOwner("FOCUS", activeSession.id)
                        val reminder = ReminderEntity(ownerType = "FOCUS", ownerId = activeSession.id, triggerAt = now + left * 1000)
                        val reminderId = repository.insertReminder(reminder)
                        ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                    context.requestReminderAccessIfPossible()
                    }
                } }) { Text(stringResource(R.string.focus_resume)) }
                TextButton(onClick = { scope.launch {
                    val actual = if (activeSession.mode == "STOPWATCH") elapsed else (activeSession.plannedDurationSeconds - (remaining ?: 0L)).coerceAtLeast(0)
                    repository.finishFocusSession(activeSession.id, actual, activeSession.mode == "STOPWATCH" || remaining == 0L, now)
                    repository.disableRemindersForOwner("FOCUS", activeSession.id)
                    FocusTimerService.stop(context)
                } }) { Text(stringResource(R.string.focus_end_session)) }
            }
            if (activeSession.mode != "STOPWATCH" && remaining == 0L) Text(stringResource(R.string.focus_session_finished), color = MaterialTheme.colorScheme.primary)
        }
    }
}
