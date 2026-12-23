package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkCorners

import com.spark.habittracker.ui.theme.SparkDimensions
import com.spark.habittracker.ui.theme.LocalSparkMotionEnabled
import com.spark.habittracker.ui.theme.SparkMotion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import java.util.Calendar
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// Gym uses the teal secondary palette and local muscle maps for its Liftora-inspired visual language.
@Composable
fun GymScreen(repository: GymRepository, modifier: Modifier = Modifier) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val context = LocalContext.current
    val workouts by repository.observeWorkouts().collectAsState(initial = emptyList())
    val sessions by repository.observeSessions().collectAsState(initial = emptyList())
    val allSets by repository.observeAllSets().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addWorkoutOpen by remember { mutableStateOf(false) }
    var editingWorkout by remember { mutableStateOf<GymWorkoutEntity?>(null) }
    var exerciseWorkout by remember { mutableStateOf<GymWorkoutEntity?>(null) }
    var editingExercise by remember { mutableStateOf<GymExerciseEntity?>(null) }
    var deletingExercise by remember { mutableStateOf<GymExerciseEntity?>(null) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var expandedHistoryIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    val genericSaveError = stringResource(R.string.gym_set_save_error)
    val activeSession = sessions.firstOrNull { it.endedAt == null }
    val totalVolume = allSets.sumOf(::gymSetVolume)
    val bestEstimatedMax = allSets.filterNot { it.isWarmup }
        .mapNotNull { estimateGymOneRepMax(it.weightKg, it.reps) }.maxOrNull()

    if (activeSession != null) {
        Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            GymActiveSession(repository, activeSession, allSets, sessions) {
            GymRestTimerScheduler.cancel(context, activeSession.id)
            scope.launch { repository.finishSession(activeSession) }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = SparkDimensions.dp18, vertical = SparkDimensions.dp16),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        )), SparkCorners.oversized
                    ).padding(SparkDimensions.dp20),
                    verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = SparkCorners.smallCard, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)) {
                            Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(SparkDimensions.dp12).size(SparkDimensions.dp27))
                        }
                        Spacer(Modifier.size(SparkDimensions.dp12))
                        Column {
                            Text(stringResource(R.string.gym_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                            Text(stringResource(R.string.gym_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                        GymSummaryMetric(stringResource(R.string.gym_sessions_total), sessions.count { it.endedAt != null }.toString(), Modifier.weight(1f))
                        GymSummaryMetric(stringResource(R.string.gym_total_volume), formatGymNumber(totalVolume) + " kg", Modifier.weight(1f))
                        GymSummaryMetric(stringResource(R.string.gym_estimated_max), bestEstimatedMax?.let(::formatGymNumber) ?: "—", Modifier.weight(1f))
                    }
                }
            }
            item {
                GymVolumeChart(allSets = allSets, sessions = sessions)
            }
            item { GymWeeklyCalendar(workouts = workouts) }
            item { GymPersonalRecordsCard(allSets, sessions) }
            actionError?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.gym_weekly_plan), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.gym_plan_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { addWorkoutOpen = true }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.gym_add_workout))
                    }
                }
            }
            if (workouts.isEmpty()) {
                item {
                    Card(shape = SparkCorners.hero, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            Modifier.fillMaxWidth().padding(SparkDimensions.dp20),
                            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(painterResource(R.drawable.spark_empty_state), contentDescription = stringResource(R.string.empty_state_illustration_description), modifier = Modifier.size(SparkDimensions.dp116))
                            Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(SparkDimensions.dp38))
                            Text(stringResource(R.string.gym_empty_title), fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.gym_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { addWorkoutOpen = true }) {
                                Text(stringResource(R.string.gym_add_workout))
                            }
                        }
                    }
                }
            } else {
                items(workouts, key = { it.id }) { workout ->
                    Box(Modifier.animateItem(
                        fadeInSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null,
                        placementSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else null,
                        fadeOutSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null
                    )) {
                    GymWorkoutCard(
                        workout = workout,
                        repository = repository,
                        allSets = allSets,
                        allSessions = sessions,
                        onAddExercise = { exerciseWorkout = workout },
                        onEditWorkout = { editingWorkout = workout },
                        onEditExercise = { editingExercise = it },
                        onDeleteExercise = { deletingExercise = it },
                        onMoveExercise = { exercise, direction -> scope.launch { repository.moveExercise(exercise.id, direction) } },
                        onStart = { scope.launch { repository.startSession(workout) } }
                    )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.size(SparkDimensions.dp8))
                    Text(stringResource(R.string.gym_history), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            val completedSessions = sessions.filter { it.endedAt != null }
            if (completedSessions.isEmpty()) {
                item { Text(stringResource(R.string.gym_history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            } else {
                items(completedSessions, key = { "session-" + it.id }) { session ->
                    val sessionSets = allSets.filter { it.sessionId == session.id }
                    val volume = sessionSets.sumOf(::gymSetVolume)
                    Card(modifier = Modifier.animateItem(
                        fadeInSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null,
                        placementSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else null,
                        fadeOutSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null
                    ), shape = SparkCorners.card, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp15),
                            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp3)) {
                                    Text(session.workoutName, fontWeight = FontWeight.SemiBold)
                                    Text(formatGymDate(session.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                    Text(sessionSets.size.toString() + " " + stringResource(R.string.gym_sets) + " • " + formatGymNumber(volume) + " kg",
                                        color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                                }
                                Text(formatGymDuration(session.startedAt, session.endedAt ?: session.startedAt),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                                IconButton(onClick = {
                                    expandedHistoryIds = if (session.id in expandedHistoryIds) {
                                        expandedHistoryIds - session.id
                                    } else {
                                        expandedHistoryIds + session.id
                                    }
                                }) {
                                    Icon(
                                        if (session.id in expandedHistoryIds) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = stringResource(
                                            if (session.id in expandedHistoryIds) R.string.gym_collapse_history else R.string.gym_expand_history
                                        )
                                    )
                                }
                            }
                            if (session.id in expandedHistoryIds) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                sessionSets.groupBy { it.exerciseName }.forEach { (exerciseName, movementSets) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp3)) {
                                        Text(exerciseName, fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodySmall)
                                        movementSets.sortedBy { it.setNumber }.forEach { set ->
                                            val effort = listOfNotNull(
                                                set.rpe?.let { "RPE ${formatGymNumber(it)}" },
                                                set.rir?.let { "RIR $it" }
                                            ).joinToString(" · ")
                                            Text(
                                                "#${set.setNumber}  ${formatGymNumber(set.weightKg)} kg × ${set.reps}" +
                                                    if (effort.isBlank()) "" else " · $effort",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addWorkoutOpen) {
        GymWorkoutDialog(
            initial = null,
            onDismiss = { addWorkoutOpen = false },
            onSave = { name, day ->
                scope.launch {
                    runCatching { repository.createWorkout(name, day, workouts.size) }
                        .onFailure { actionError = it.localizedMessage ?: genericSaveError }
                }
                addWorkoutOpen = false
            }
        )
    }
    editingWorkout?.let { workout ->
        GymWorkoutDialog(
            initial = workout,
            onDismiss = { editingWorkout = null },
            onSave = { name, day ->
                scope.launch {
                    runCatching { repository.updateWorkout(workout, name, day) }
                        .onFailure { actionError = it.localizedMessage ?: genericSaveError }
                }
                editingWorkout = null
            }
        )
    }
    exerciseWorkout?.let { workout ->
        GymExerciseDialog(
            initial = null,
            onDismiss = { exerciseWorkout = null },
            onSave = { name, muscle ->
                scope.launch {
                    runCatching { repository.addExercise(workout.id, name, muscle) }
                        .onFailure { actionError = it.localizedMessage ?: genericSaveError }
                }
                exerciseWorkout = null
            }
        )
    }
    editingExercise?.let { exercise ->
        GymExerciseDialog(
            initial = exercise,
            onDismiss = { editingExercise = null },
            onSave = { name, muscle ->
                scope.launch {
                    runCatching { repository.updateExercise(exercise, name, muscle) }
                        .onFailure { actionError = it.localizedMessage ?: genericSaveError }
                }
                editingExercise = null
            }
        )
    }
    deletingExercise?.let { exercise ->
        AlertDialog(
            onDismissRequest = { deletingExercise = null },
            title = { Text(stringResource(R.string.gym_delete_exercise_title)) },
            text = { Text(stringResource(R.string.gym_delete_exercise_body, exercise.name)) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        runCatching { repository.deleteExercise(exercise) }
                            .onFailure { actionError = it.localizedMessage ?: genericSaveError }
                    }
                    deletingExercise = null
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text(stringResource(R.string.gym_delete))
                }
            },
            dismissButton = { TextButton(onClick = { deletingExercise = null }) { Text(stringResource(R.string.gym_cancel)) } }
        )
    }
}

@Composable
private fun GymVolumeChart(allSets: List<GymSetEntity>, sessions: List<GymSessionEntity>) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val primary = MaterialTheme.colorScheme.secondary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val days = remember(allSets) {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        (6 downTo 0).map { daysAgo ->
            val day = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val from = day.timeInMillis
            day.add(Calendar.DAY_OF_YEAR, 1)
            allSets.filter { it.createdAt in from until day.timeInMillis }.sumOf(::gymSetVolume)
        }
    }
    val maxVolume = (days.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val heights = days.map { value ->
        animateFloatAsState(
            targetValue = (value / maxVolume).toFloat(),
            animationSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else snap(),
            label = "gymVolumeBar"
        )
    }
    val total = days.sum()
    val completed = sessions.count {
        it.endedAt != null && it.startedAt >= System.currentTimeMillis() - 7L * 86_400_000L
    }
    Card(Modifier.fillMaxWidth().animateContentSize(tween(SparkMotion.standardMillis)),
        shape = SparkCorners.hero,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.gym_week_volume_title),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.gym_week_completed_sessions, completed),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatGymNumber(total) + " kg", style = MaterialTheme.typography.titleLarge,
                    color = primary, fontWeight = FontWeight.Black)
            }
            Canvas(Modifier.fillMaxWidth().height(SparkDimensions.dp116)) {
                val gap = SparkDimensions.dp9.toPx()
                val width = (size.width - gap * 6f) / 7f
                val chartHeight = size.height - SparkDimensions.dp4.toPx()
                heights.forEachIndexed { index, animated ->
                    val barHeight = animated.value * chartHeight
                    drawRoundRect(
                        color = primary.copy(alpha = if (days[index] > 0.0) if (index == 6) 1f else 0.78f else 0.14f),
                        topLeft = Offset(index * (width + gap), chartHeight - barHeight),
                        size = androidx.compose.ui.geometry.Size(width, barHeight.coerceAtLeast(SparkDimensions.dp5.toPx())),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(SparkDimensions.dp7.toPx())
                    )
                }
                drawLine(onSurface.copy(alpha = 0.12f), Offset(0f, chartHeight),
                    Offset(size.width, chartHeight), strokeWidth = SparkDimensions.dp1.toPx())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(R.string.gym_days_ago_6, R.string.gym_days_ago_5, R.string.gym_days_ago_4,
                    R.string.gym_days_ago_3, R.string.gym_days_ago_2, R.string.gym_days_ago_1,
                    R.string.gym_today).forEach {
                    Text(stringResource(it), style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GymPersonalRecordsCard(allSets: List<GymSetEntity>, sessions: List<GymSessionEntity>) {
    val records = remember(allSets, sessions) { gymPersonalRecords(sessions, allSets) }
    if (records.isEmpty()) return
    Card(shape = SparkCorners.card, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp15), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
            Text(stringResource(R.string.gym_personal_records), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            records.forEachIndexed { index, record ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp2)) {
                        Text("${index + 1}. ${record.exerciseName}", style = MaterialTheme.typography.bodyMedium)
                        Text(record.workoutName, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${formatGymNumber(record.estimatedOneRepMaxKg)} kg", color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.gym_max_weight) + ": ${formatGymNumber(record.bestWeightKg)} kg",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GymSummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), SparkCorners.smallCard).padding(horizontal = SparkDimensions.dp10, vertical = SparkDimensions.dp11),
        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp3)) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun GymWorkoutCard(
    workout: GymWorkoutEntity,
    repository: GymRepository,
    allSets: List<GymSetEntity>,
    allSessions: List<GymSessionEntity>,
    onAddExercise: () -> Unit,
    onEditWorkout: () -> Unit,
    onEditExercise: (GymExerciseEntity) -> Unit,
    onDeleteExercise: (GymExerciseEntity) -> Unit,
    onMoveExercise: (GymExerciseEntity, Int) -> Unit,
    onStart: () -> Unit
) {
    val exercises by repository.observeExercises(workout.id).collectAsState(initial = emptyList())
    Card(modifier = Modifier.fillMaxWidth().animateContentSize(tween(SparkMotion.standardMillis)), shape = SparkCorners.hero,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp11)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp3)) {
                    Text(workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(gymDayLabel(workout.dayOfWeek), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
                IconButton(onClick = onEditWorkout, modifier = Modifier.size(SparkDimensions.dp34)) {
                    Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.gym_edit_workout), tint = MaterialTheme.colorScheme.secondary)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)) {
                    Text(exercises.size.toString(), modifier = Modifier.padding(horizontal = SparkDimensions.dp12, vertical = SparkDimensions.dp7),
                        color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
            }
            if (exercises.isEmpty()) {
                Text(stringResource(R.string.gym_no_exercises), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                exercises.forEach { exercise ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(SparkDimensions.dp17))
                        Spacer(Modifier.size(SparkDimensions.dp8))
                        Column(Modifier.weight(1f)) {
                            Text(exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                            exercise.muscleGroup.ifBlank { stringResource(R.string.gym_general) },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        }
                        TextButton(onClick = { onMoveExercise(exercise, -1) }, contentPadding = PaddingValues(horizontal = 2.dp)) { Text("↑") }
                        TextButton(onClick = { onMoveExercise(exercise, 1) }, contentPadding = PaddingValues(horizontal = 2.dp)) { Text("↓") }
                        IconButton(onClick = { onEditExercise(exercise) }, modifier = Modifier.size(SparkDimensions.dp34)) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.gym_edit_exercise), tint = MaterialTheme.colorScheme.secondary)
                        }
                        IconButton(onClick = { onDeleteExercise(exercise) }, modifier = Modifier.size(SparkDimensions.dp34)) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.gym_delete_exercise_title), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    val nameCount = exercises.count { it.name.trim().equals(exercise.name.trim(), ignoreCase = true) }
                    val trendPoints = if (nameCount == 1) {
                        gymExerciseTrendPoints(exercise.name, workout.id, allSessions, allSets)
                    } else emptyList()
                    if (trendPoints.isNotEmpty()) GymExerciseTrendCard(trendPoints)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                OutlinedButton(onClick = onAddExercise, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.size(SparkDimensions.dp5))
                    Text(stringResource(R.string.gym_add_exercise))
                }
                Button(onClick = onStart, enabled = exercises.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.size(SparkDimensions.dp5))
                    Text(stringResource(R.string.gym_start_workout))
                }
            }
        }
    }
}

@Composable
private fun GymActiveSession(
    repository: GymRepository,
    session: GymSessionEntity,
    allSets: List<GymSetEntity>,
    allSessions: List<GymSessionEntity>,
    onFinish: () -> Unit
) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val hostView = LocalView.current
    DisposableEffect(hostView) {
        val wasKeepingScreenOn = hostView.keepScreenOn
        hostView.keepScreenOn = true
        onDispose { hostView.keepScreenOn = wasKeepingScreenOn }
    }
    val exercises by (session.workoutId?.let(repository::observeExercises) ?: flowOf(emptyList<GymExerciseEntity>()))
        .collectAsState(initial = emptyList())
    val sets by repository.observeSets(session.id).collectAsState(initial = emptyList())
    var now by remember(session.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var restSeconds by rememberSaveable(session.id) { mutableIntStateOf(90) }
    var restUntilEpochMillis by rememberSaveable(session.id) {
        mutableLongStateOf(GymRestTimerScheduler.restoredDeadline(context, session.id))
    }
    LaunchedEffect(session.id) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    LaunchedEffect(restUntilEpochMillis, session.id) {
        if (restUntilEpochMillis > System.currentTimeMillis()) {
            GymRestTimerScheduler.schedule(context, session.id, restUntilEpochMillis)
            delay(restUntilEpochMillis - System.currentTimeMillis())
            if (restUntilEpochMillis > 0L && System.currentTimeMillis() >= restUntilEpochMillis) {
                GymRestTimerScheduler.deliver(context, session.id)
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                restUntilEpochMillis = 0L
                now = System.currentTimeMillis()
            }
        } else if (shouldDeliverExpiredGymRestTimer(restUntilEpochMillis, System.currentTimeMillis())) {
            GymRestTimerScheduler.deliver(context, session.id)
            restUntilEpochMillis = 0L
            now = System.currentTimeMillis()
        } else {
            GymRestTimerScheduler.cancel(context, session.id)
        }
    }
    val remainingRest = remainingGymRestSeconds(restUntilEpochMillis, now)
    val elapsed = ((now - session.startedAt) / 1000).coerceAtLeast(0)
    val volume = sets.sumOf(::gymSetVolume)
    val duplicateNames = remember(exercises) {
        exercises.groupingBy { it.name.trim().lowercase(Locale.ROOT) }.eachCount().filterValues { it > 1 }.keys
    }
    val trendSets = remember(allSets, sets, session.id) {
        (allSets.filterNot { it.sessionId == session.id } + sets).distinctBy { it.id }
    }
    val exerciseTrends = remember(exercises, trendSets, allSessions, session.workoutId) {
        exercises.associate { exercise ->
            exercise.id to gymExerciseTrendPoints(exercise.name, session.workoutId ?: -1L, allSessions, trendSets)
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(SparkDimensions.dp18),
        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)) {
        item {
            Column(Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                    MaterialTheme.colorScheme.surface)), SparkCorners.extraLarge
            ).padding(SparkDimensions.dp18), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                Text(stringResource(R.string.gym_session_active), color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.labelLarge)
                Text(session.workoutName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(formatGymDuration(session.startedAt, session.startedAt + elapsed * 1000),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    GymSummaryMetric(stringResource(R.string.gym_sets), sets.size.toString(), Modifier.weight(1f))
                    GymSummaryMetric(stringResource(R.string.gym_total_volume), formatGymNumber(volume) + " kg", Modifier.weight(1f))
                }
                Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onFinish() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Default.Stop, null); Spacer(Modifier.size(SparkDimensions.dp6))
                    Text(stringResource(R.string.gym_finish_session))
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp4)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gym_rest_timer), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                listOf(60, 90, 120).forEach { seconds ->
                    FilterChip(selected = restSeconds == seconds, onClick = { restSeconds = seconds },
                        label = { Text(stringResource(R.string.gym_seconds_short, seconds)) })
                    }
                }
                Text(stringResource(R.string.gym_rest_background_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AnimatedVisibility(remainingRest > 0,
                enter = if (motionEnabled) fadeIn(tween(SparkMotion.fastMillis)) else EnterTransition.None,
                exit = if (motionEnabled) fadeOut(tween(SparkMotion.fastMillis)) else ExitTransition.None) {
                Column(Modifier.fillMaxWidth().padding(top = SparkDimensions.dp8),
                    verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d:%02d".format(remainingRest / 60, remainingRest % 60),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            restUntilEpochMillis = 0L; now = System.currentTimeMillis()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }) { Text(stringResource(R.string.gym_cancel_timer)) }
                    }
                    LinearProgressIndicator(
                        progress = { (remainingRest.toFloat() / restSeconds.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        if (exercises.isEmpty()) {
            item { Text(stringResource(R.string.gym_session_no_exercises), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(exercises, key = { it.id }) { exercise ->
                Box(Modifier.animateItem(
                    fadeInSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null,
                    placementSpec = if (motionEnabled) tween(SparkMotion.standardMillis) else null,
                    fadeOutSpec = if (motionEnabled) tween(SparkMotion.fastMillis) else null
                )) {
                    val ambiguous = exercise.name.trim().lowercase(Locale.ROOT) in duplicateNames
                    GymExerciseLogger(
                        exercise = exercise, sessionId = session.id,
                        currentSets = sets.filter { it.exerciseName.equals(exercise.name, ignoreCase = true) },
                        trendPoints = exerciseTrends[exercise.id].orEmpty(),
                        previousSets = if (ambiguous) emptyList() else previousCompletedExerciseSets(
                            exercise.name, session.workoutId, session.id, allSessions, allSets
                        ),
                        historicalBestOneRepMax = if (ambiguous) null else bestHistoricalExerciseOneRepMax(
                            exercise.name, session.workoutId, session.id, allSessions, allSets
                        ),
                        historyIsAmbiguous = ambiguous,
                        onAddSet = { weight, reps, rpe, rir, isWarmup, setType, groupLabel, durationSeconds, distanceMeters ->
                            repository.recordSet(
                                session.id, exercise.name,
                                sets.count { it.exerciseName.equals(exercise.name, ignoreCase = true) } + 1,
                                weight, reps, rpe, rir, isWarmup,
                                setType, groupLabel, durationSeconds, distanceMeters
                            )
                            restUntilEpochMillis = System.currentTimeMillis() + restSeconds * 1000L
                            now = System.currentTimeMillis()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GymExerciseLogger(
    exercise: GymExerciseEntity, sessionId: Long,
    currentSets: List<GymSetEntity>, previousSets: List<GymSetEntity>,
    trendPoints: List<GymExerciseTrendPoint>,
    historicalBestOneRepMax: Double?,
    historyIsAmbiguous: Boolean,
    onAddSet: suspend (Double, Int, Double?, Int?, Boolean, String, String?, Int?, Double?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val saveErrorText = stringResource(R.string.gym_set_save_error)
    var weight by rememberSaveable(exercise.id, sessionId) { mutableStateOf(previousSets.lastOrNull { !it.isWarmup }?.weightKg?.let(::formatGymNumber) ?: "") }
    var reps by rememberSaveable(exercise.id, sessionId) { mutableStateOf(previousSets.lastOrNull { !it.isWarmup }?.reps?.toString() ?: "") }
    var rpe by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var rir by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var isWarmup by rememberSaveable(exercise.id, sessionId) { mutableStateOf(false) }
    var setType by rememberSaveable(exercise.id, sessionId) { mutableStateOf(GYM_SET_TYPE_NORMAL) }
    var groupLabel by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var durationMinutes by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var distanceKm by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var showRecordCelebration by rememberSaveable(exercise.id, sessionId) { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val previousBest = previousSets.filterNot { it.isWarmup }.maxOfOrNull { it.weightKg }
    val currentBest = currentSets.filterNot { it.isWarmup }.maxOfOrNull { it.weightKg }
    val delta = if (currentBest != null && previousBest != null) currentBest - previousBest else null
    Card(Modifier.fillMaxWidth().animateContentSize(tween(SparkMotion.standardMillis)),
        shape = SparkCorners.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp15),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(exercise.name, fontWeight = FontWeight.Bold)
                    Text(
                        exercise.muscleGroup.ifBlank { stringResource(R.string.gym_general) },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp3)) {
                    Text(stringResource(R.string.gym_set_count, currentSets.size),
                        color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold)
                    Text(formatGymNumber(currentSets.sumOf(::gymSetVolume)) + " kg",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            if (historyIsAmbiguous) {
                Text(stringResource(R.string.gym_history_ambiguous), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall)
            } else {
                previousBest?.let { best ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.gym_previous_best) + ": " + formatGymNumber(best) + " kg",
                            color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.weight(1f))
                        delta?.let {
                            val label = when {
                                it > 0 -> stringResource(R.string.gym_progress_up, formatGymNumber(it))
                                it < 0 -> stringResource(R.string.gym_progress_down, formatGymNumber(-it))
                                else -> stringResource(R.string.gym_progress_no_change)
                            }
                            val tint = when {
                                it > 0 -> MaterialTheme.colorScheme.secondary
                                it < 0 -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(label, color = tint, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            if (!historyIsAmbiguous && previousSets.isNotEmpty()) {
                GymLoadRecommendationCard(recommendation = gymLoadRecommendation(previousSets))
            }
            if (!historyIsAmbiguous && trendPoints.isNotEmpty()) {
                GymExerciseTrendCard(trendPoints)
            }
            currentSets.forEach { set ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("#${set.setNumber}", modifier = Modifier.width(SparkDimensions.dp34),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold)
                    val detail = if (set.setType == GYM_SET_TYPE_CARDIO) {
                        listOfNotNull(
                            set.durationSeconds?.let { stringResource(R.string.gym_cardio_duration_value, it / 60) },
                            set.distanceMeters?.let { stringResource(R.string.gym_cardio_distance_value, formatGymNumber(it / 1000.0)) }
                        ).joinToString(" · ")
                    } else "${formatGymNumber(set.weightKg)} kg × ${set.reps}"
                    Text(detail, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    if (set.setType != GYM_SET_TYPE_NORMAL) {
                        Text(
                            when (set.setType) {
                                GYM_SET_TYPE_SUPERSET -> stringResource(R.string.gym_set_superset)
                                GYM_SET_TYPE_DROPSET -> stringResource(R.string.gym_set_dropset)
                                else -> stringResource(R.string.gym_set_cardio)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Text(listOfNotNull(set.rpe?.let { "RPE ${formatGymNumber(it)}" },
                        set.rir?.let { "RIR $it" }).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(stringResource(R.string.gym_set_kind), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)
            ) {
                listOf(
                    GYM_SET_TYPE_NORMAL to R.string.gym_set_normal,
                    GYM_SET_TYPE_SUPERSET to R.string.gym_set_superset,
                    GYM_SET_TYPE_DROPSET to R.string.gym_set_dropset,
                    GYM_SET_TYPE_CARDIO to R.string.gym_set_cardio
                ).forEach { (type, label) ->
                    FilterChip(
                        selected = setType == type,
                        onClick = {
                            setType = type
                            if (type == GYM_SET_TYPE_NORMAL || type == GYM_SET_TYPE_CARDIO) groupLabel = ""
                            if (type == GYM_SET_TYPE_CARDIO) isWarmup = false
                        },
                        label = { Text(stringResource(label)) }
                    )
                }
            }
            if (setType == GYM_SET_TYPE_SUPERSET || setType == GYM_SET_TYPE_DROPSET) {
                OutlinedTextField(
                    groupLabel, { groupLabel = it.take(60) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.gym_set_group_label)) },
                    supportingText = { Text(stringResource(if (setType == GYM_SET_TYPE_SUPERSET) R.string.gym_superset_hint else R.string.gym_dropset_hint)) },
                    singleLine = true
                )
            }
            if (setType == GYM_SET_TYPE_CARDIO) {
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    OutlinedTextField(
                        durationMinutes, { durationMinutes = it.filter(Char::isDigit).take(4) },
                        modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_cardio_minutes)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        distanceKm, { distanceKm = it.filter { ch -> ch.isDigit() || ch == '.' }.take(7) },
                        modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_cardio_distance_km)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
                Text(stringResource(R.string.gym_cardio_hint), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    OutlinedTextField(weight, { weight = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_weight_kg)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                    OutlinedTextField(reps, { reps = it.filter(Char::isDigit) },
                        modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_reps)) },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
            }
            if (setType != GYM_SET_TYPE_CARDIO && (exercise.name.contains("هالتر") || exercise.name.contains("barbell", ignoreCase = true))) {
                val plates = weight.toDoubleOrNull()?.let { barbellPlatesPerSide(it) }
                Text(
                    plates?.let { plateList -> stringResource(R.string.gym_barbell_plates, plateList.joinToString(" + ") { plate -> formatGymNumber(plate) }) }
                        ?: stringResource(R.string.gym_barbell_plates_invalid),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (setType != GYM_SET_TYPE_CARDIO) Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                OutlinedTextField(rpe, { rpe = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_rpe)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(rir, { rir = it.filter(Char::isDigit) },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_rir)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            if (setType != GYM_SET_TYPE_CARDIO) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = isWarmup, onCheckedChange = { isWarmup = it })
                Text(stringResource(R.string.gym_warmup_set), style = MaterialTheme.typography.bodySmall)
            }
            SnackbarHost(hostState = snackbarHostState)
            Button(
                onClick = {
                    val w = weight.toDoubleOrNull()
                    val r = reps.toIntOrNull()
                    val rp = rpe.toDoubleOrNull()
                    val ri = rir.toIntOrNull()
                    val cardioMinutes = durationMinutes.toIntOrNull()
                    val cardioDistanceMeters = distanceKm.toDoubleOrNull()?.times(1000.0)
                    val isCardio = setType == GYM_SET_TYPE_CARDIO
                    val validStrength = w != null && w.isFinite() && w >= 0.0 && r != null && r in 1..100 &&
                        (setType == GYM_SET_TYPE_NORMAL || groupLabel.isNotBlank()) &&
                        (rpe.isBlank() || rp?.let { it.isFinite() && it in 1.0..10.0 } == true) &&
                        (rir.isBlank() || ri?.let { it in 0..10 } == true)
                    val validCardio = isCardio &&
                        ((cardioMinutes ?: 0) in 1..1440 || (cardioDistanceMeters ?: 0.0) > 0.0) &&
                        (durationMinutes.isBlank() || (cardioMinutes ?: 0) in 1..1440) &&
                        (cardioDistanceMeters == null || (cardioDistanceMeters.isFinite() && cardioDistanceMeters > 0.0))
                    val valid = if (isCardio) validCardio else validStrength
                    if (!saving && valid) {
                        val previousEstimate = (listOfNotNull(historicalBestOneRepMax) +
                            currentSets.filterNot { it.isWarmup }.mapNotNull { estimateGymOneRepMax(it.weightKg, it.reps) })
                            .maxOrNull()
                        saving = true
                        scope.launch {
                            try {
                                val safeWeight = if (isCardio) 0.0 else requireNotNull(w)
                                val safeReps = if (isCardio) 1 else requireNotNull(r)
                                onAddSet(
                                    safeWeight, safeReps,
                                    if (isCardio) null else rp,
                                    if (isCardio) null else ri,
                                    if (isCardio) false else isWarmup,
                                    setType,
                                    groupLabel.takeIf { setType == GYM_SET_TYPE_SUPERSET || setType == GYM_SET_TYPE_DROPSET },
                                    cardioMinutes?.takeIf { isCardio && it > 0 }?.times(60),
                                    cardioDistanceMeters.takeIf { isCardio && it != null }
                                )
                                if (isGymPersonalRecordCandidate(safeWeight, safeReps, isWarmup, previousEstimate)) {
                                    showRecordCelebration = true
                                }
                                weight = ""; reps = ""; rpe = ""; rir = ""; isWarmup = false
                                durationMinutes = ""; distanceKm = ""; groupLabel = ""; setType = GYM_SET_TYPE_NORMAL
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                snackbarHostState.showSnackbar(error.localizedMessage ?: saveErrorText)
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving && if (setType == GYM_SET_TYPE_CARDIO) {
                    ((durationMinutes.toIntOrNull() ?: 0) in 1..1440 || (distanceKm.toDoubleOrNull() ?: 0.0) > 0.0) &&
                        (durationMinutes.isBlank() || (durationMinutes.toIntOrNull() ?: 0) in 1..1440) &&
                        (distanceKm.isBlank() || distanceKm.toDoubleOrNull()?.let { it.isFinite() && it > 0.0 } == true)
                } else {
                    weight.toDoubleOrNull()?.let { it.isFinite() && it >= 0.0 } == true &&
                        reps.toIntOrNull()?.let { it in 1..100 } == true &&
                        (setType == GYM_SET_TYPE_NORMAL || groupLabel.isNotBlank()) &&
                        (rpe.isBlank() || rpe.toDoubleOrNull()?.let { it.isFinite() && it in 1.0..10.0 } == true) &&
                        (rir.isBlank() || rir.toIntOrNull()?.let { it in 0..10 } == true)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null); Spacer(Modifier.size(SparkDimensions.dp5))
                Text(if (saving) stringResource(R.string.gym_set_saving) else stringResource(R.string.gym_add_set))
            }
        }
    }
    if (showRecordCelebration) {
        SparkCelebrationOverlay(heading = stringResource(R.string.gym_personal_record_title),
            title = exercise.name, onDismiss = { showRecordCelebration = false })
    }
}



private fun String.hasMuscleKeyword(vararg keywords: String): Boolean =
    keywords.any { contains(it, ignoreCase = true) }

@Composable
private fun MuscleGroupIllustration(muscleGroup: String, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.24f)
    val highlight = MaterialTheme.colorScheme.secondary
    val panel = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
    Canvas(modifier) {
        val sx = size.width / 100f
        val sy = size.height / 150f
        fun muscleRect(x: Float, y: Float, width: Float, height: Float, color: androidx.compose.ui.graphics.Color) {
            drawRoundRect(
                color = color,
                topLeft = Offset(x * sx, y * sy),
                size = androidx.compose.ui.geometry.Size(width * sx, height * sy),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(5f * sx, 5f * sy)
            )
        }
        drawRoundRect(panel, topLeft = Offset.Zero, size = size,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(12f * sx, 12f * sy))
        drawCircle(base, 7.5f * sx, Offset(50f * sx, 13f * sy))
        muscleRect(44f, 21f, 12f, 8f, base)
        muscleRect(34f, 28f, 32f, 42f, base)
        muscleRect(38f, 67f, 24f, 16f, base)
        muscleRect(23f, 30f, 10f, 29f, base)
        muscleRect(67f, 30f, 10f, 29f, base)
        muscleRect(18f, 57f, 8f, 31f, base)
        muscleRect(74f, 57f, 8f, 31f, base)
        muscleRect(37f, 79f, 11f, 35f, base)
        muscleRect(52f, 79f, 11f, 35f, base)
        muscleRect(36f, 111f, 10f, 34f, base)
        muscleRect(54f, 111f, 10f, 34f, base)

        val group = muscleGroup.trim().lowercase(Locale.ROOT)
        when {
            group.hasMuscleKeyword("chest", "pectoral", "سینه") -> {
                muscleRect(37f, 32f, 13f, 15f, highlight)
                muscleRect(50f, 32f, 13f, 15f, highlight)
            }
            group.hasMuscleKeyword("shoulder", "deltoid", "سرشانه", "دلتوئید") -> {
                drawCircle(highlight, 7f * sx, Offset(31f * sx, 33f * sy))
                drawCircle(highlight, 7f * sx, Offset(69f * sx, 33f * sy))
            }
            group.hasMuscleKeyword("biceps", "triceps", "forearm", "arm", "بازو", "ساعد") -> {
                muscleRect(23f, 33f, 10f, 25f, highlight)
                muscleRect(67f, 33f, 10f, 25f, highlight)
                if (group.hasMuscleKeyword("forearm", "ساعد")) {
                    muscleRect(18f, 59f, 8f, 27f, highlight)
                    muscleRect(74f, 59f, 8f, 27f, highlight)
                }
            }
            group.hasMuscleKeyword("back", "lat", "trap", "پشت", "زیربغل", "زیر بغل", "کول") &&
                !group.hasMuscleKeyword("پشت پا") -> {
                muscleRect(34f, 31f, 11f, 32f, highlight)
                muscleRect(55f, 31f, 11f, 32f, highlight)
                muscleRect(45f, 28f, 10f, 18f, highlight)
            }
            group.hasMuscleKeyword("abs", "core", "abdominal", "شکم", "میان‌تنه", "میان تنه") -> {
                muscleRect(43f, 48f, 14f, 5f, highlight)
                muscleRect(43f, 55f, 14f, 5f, highlight)
                muscleRect(43f, 62f, 14f, 5f, highlight)
            }
            group.hasMuscleKeyword("quad", "hamstring", "leg", "glute", "calf", "پا", "ران", "ساق", "باسن") -> {
                if (group.hasMuscleKeyword("calf", "ساق")) {
                    muscleRect(36f, 113f, 10f, 30f, highlight)
                    muscleRect(54f, 113f, 10f, 30f, highlight)
                } else if (group.hasMuscleKeyword("glute", "باسن")) {
                    muscleRect(38f, 69f, 11f, 13f, highlight)
                    muscleRect(51f, 69f, 11f, 13f, highlight)
                } else {
                    muscleRect(37f, 82f, 11f, 31f, highlight)
                    muscleRect(52f, 82f, 11f, 31f, highlight)
                }
            }
            else -> {
                muscleRect(34f, 28f, 32f, 42f, highlight.copy(alpha = 0.30f))
                muscleRect(23f, 30f, 10f, 29f, highlight.copy(alpha = 0.30f))
                muscleRect(67f, 30f, 10f, 29f, highlight.copy(alpha = 0.30f))
                muscleRect(37f, 79f, 11f, 35f, highlight.copy(alpha = 0.30f))
                muscleRect(52f, 79f, 11f, 35f, highlight.copy(alpha = 0.30f))
            }
        }
    }
}

@Composable
private fun GymExerciseTrendCard(points: List<GymExerciseTrendPoint>) {
    if (points.isEmpty()) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = SparkCorners.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
    ) {
        Column(
            Modifier.fillMaxWidth().padding(SparkDimensions.dp12),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)
        ) {
            Text(stringResource(R.string.gym_exercise_progress), fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge)
            GymMetricTrend(
                title = stringResource(R.string.gym_max_weight),
                values = points.map { it.maxWeightKg }
            )
            GymMetricTrend(
                title = stringResource(R.string.gym_total_volume),
                values = points.map { it.totalVolumeKg }
            )
            GymMetricTrend(
                title = stringResource(R.string.gym_estimated_1rm),
                values = points.map { it.estimatedOneRepMaxKg }
            )
        }
    }
}

@Composable
private fun GymMetricTrend(title: String, values: List<Double?>) {
    val validValues = values.filterNotNull()
    val latest = validValues.lastOrNull() ?: return
    val maximum = (validValues.maxOrNull() ?: 0.0).coerceAtLeast(0.001)
    val latestIndex = values.indexOfLast { it != null }
    val primary = MaterialTheme.colorScheme.secondary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp2)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatGymNumber(latest) + " kg", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.weight(1.5f).height(SparkDimensions.dp34)) {
            val gap = SparkDimensions.dp5.toPx()
            val barWidth = ((size.width - gap * (values.size - 1).coerceAtLeast(0)) / values.size).coerceAtLeast(1f)
            values.forEachIndexed { index, value ->
                if (value != null) {
                    val height = (value / maximum).toFloat().coerceIn(0f, 1f) * size.height
                    drawRoundRect(
                        color = primary.copy(alpha = if (index == latestIndex) 1f else 0.48f),
                        topLeft = Offset(index * (barWidth + gap), size.height - height),
                        size = androidx.compose.ui.geometry.Size(barWidth, height.coerceAtLeast(SparkDimensions.dp3.toPx())),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(SparkDimensions.dp4.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun GymWorkoutDialog(
    initial: GymWorkoutEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var day by remember(initial) { mutableStateOf(initial?.dayOfWeek ?: "SATURDAY") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.gym_add_workout else R.string.gym_edit_workout)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.gym_workout_name)) }, singleLine = true)
                Text(stringResource(R.string.gym_day))
                listOf("SATURDAY", "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY").forEach { value ->
                    FilterChip(selected = day == value, onClick = { day = value }, label = { Text(gymDayLabel(value)) })
                }
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onSave(name.trim(), day) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.gym_save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.gym_cancel)) } }
    )
}

@Composable
private fun GymExerciseDialog(
    initial: GymExerciseEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var muscle by remember(initial) { mutableStateOf(initial?.muscleGroup.orEmpty()) }
    var search by remember(initial) { mutableStateOf("") }
    var equipmentFilter by rememberSaveable(initial?.id) { mutableStateOf("ALL") }
    val context = LocalContext.current
    val contextString: (Int) -> String = { context.getString(it) }
    val catalog = GYM_MOVEMENT_CATALOG
    val equipmentFilters = listOf(
        "ALL" to R.string.gym_equipment_all,
        "BARBELL" to R.string.gym_equipment_barbell,
        "DUMBBELL" to R.string.gym_equipment_dumbbell,
        "CABLE" to R.string.gym_equipment_cable,
        "MACHINE" to R.string.gym_equipment_machine,
        "BODYWEIGHT" to R.string.gym_equipment_bodyweight
    )
    val equipmentMovements = filterGymMovements(catalog, equipmentFilter)
    val visibleMovements = equipmentMovements.filter { movement ->
        val movementName = contextString(movement.nameRes)
        val muscleName = contextString(movement.muscleRes)
        val equipmentName = contextString(movement.equipmentRes)
        search.isBlank() || movementName.contains(search, ignoreCase = true) ||
            muscleName.contains(search, ignoreCase = true) ||
            equipmentName.contains(search, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.gym_add_exercise else R.string.gym_edit_exercise)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)
            ) {
                if (initial == null) {
                    OutlinedTextField(
                        search, { search = it },
                        label = { Text(stringResource(R.string.gym_catalog_search)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)
                    ) {
                        equipmentFilters.forEach { (key, labelRes) ->
                            FilterChip(
                                selected = equipmentFilter == key,
                                onClick = { equipmentFilter = key },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.gym_catalog_results, visibleMovements.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp4)
                    ) {
                        items(visibleMovements, key = { it.nameRes }) { movement ->
                            TextButton(
                                onClick = {
                                    name = contextString(movement.nameRes)
                                    muscle = contextString(movement.muscleRes)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = SparkDimensions.dp4, vertical = SparkDimensions.dp3)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)
                                ) {
                                    MuscleGroupIllustration(contextString(movement.muscleRes), Modifier.size(42.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp2)) {
                                        Text(contextString(movement.nameRes), fontWeight = FontWeight.SemiBold)
                                        Text(
                                            contextString(movement.muscleRes) + " · " + contextString(movement.equipmentRes),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    name, { name = it },
                    label = { Text(stringResource(R.string.gym_exercise_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    muscle, { muscle = it },
                    label = { Text(stringResource(R.string.gym_muscle_group)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onSave(name.trim(), muscle.trim()) }, enabled = name.isNotBlank()) {
                Text(stringResource(R.string.gym_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.gym_cancel)) } }
    )
}

@Composable
private fun gymDayLabel(day: String): String = stringResource(
    when (day) {
        "SATURDAY" -> R.string.gym_day_saturday
        "SUNDAY" -> R.string.gym_day_sunday
        "MONDAY" -> R.string.gym_day_monday
        "TUESDAY" -> R.string.gym_day_tuesday
        "WEDNESDAY" -> R.string.gym_day_wednesday
        "THURSDAY" -> R.string.gym_day_thursday
        else -> R.string.gym_day_friday
    }
)

private fun formatGymNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.ROOT, "%.1f", value)

private fun formatGymDate(timestamp: Long): String =
    Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("yyyy/MM/dd", Locale.ROOT))

@Composable
private fun formatGymDuration(startedAt: Long, endedAt: Long): String {
    val minutes = ((endedAt - startedAt) / 60_000L).coerceAtLeast(0)
    return if (minutes < 60) {
        stringResource(R.string.gym_duration_minutes, minutes.toInt())
    } else {
        stringResource(R.string.gym_duration_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt())
    }
}
