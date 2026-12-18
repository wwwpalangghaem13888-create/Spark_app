package com.spark.habittracker

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import java.util.Calendar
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
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun GymScreen(repository: GymRepository, modifier: Modifier = Modifier) {
    val workouts by repository.observeWorkouts().collectAsState(initial = emptyList())
    val sessions by repository.observeSessions().collectAsState(initial = emptyList())
    val allSets by repository.observeAllSets().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var addWorkoutOpen by remember { mutableStateOf(false) }
    var exerciseWorkout by remember { mutableStateOf<GymWorkoutEntity?>(null) }
    val activeSession = sessions.firstOrNull { it.endedAt == null }
    val totalVolume = allSets.sumOf(::gymSetVolume)
    val bestEstimatedMax = allSets.filterNot { it.isWarmup }
        .mapNotNull { estimateGymOneRepMax(it.weightKg, it.reps) }.maxOrNull()

    if (activeSession != null) {
        GymActiveSession(repository, activeSession, allSets) {
            scope.launch { repository.finishSession(activeSession) }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f)
                        )), RoundedCornerShape(26.dp)
                    ).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)) {
                            Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(12.dp).size(27.dp))
                        }
                        Spacer(Modifier.size(12.dp))
                        Column {
                            Text(stringResource(R.string.gym_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                            Text(stringResource(R.string.gym_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        GymSummaryMetric(stringResource(R.string.gym_sessions_total), sessions.count { it.endedAt != null }.toString(), Modifier.weight(1f))
                        GymSummaryMetric(stringResource(R.string.gym_total_volume), formatGymNumber(totalVolume) + " kg", Modifier.weight(1f))
                        GymSummaryMetric(stringResource(R.string.gym_estimated_max), bestEstimatedMax?.let(::formatGymNumber) ?: "—", Modifier.weight(1f))
                    }
                }
            }
            item {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { it / 7 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 10 })
                ) {
                    GymVolumeChart(allSets = allSets, sessions = sessions)
                }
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
                    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(
                            Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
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
                    GymWorkoutCard(workout, repository,
                        onAddExercise = { exerciseWorkout = workout },
                        onStart = { scope.launch { repository.startSession(workout) } })
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.gym_history), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
            val completedSessions = sessions.filter { it.endedAt != null }.take(8)
            if (completedSessions.isEmpty()) {
                item { Text(stringResource(R.string.gym_history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            } else {
                items(completedSessions, key = { "session-" + it.id }) { session ->
                    val sessionSets = allSets.filter { it.sessionId == session.id }
                    val volume = sessionSets.sumOf(::gymSetVolume)
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(session.workoutName, fontWeight = FontWeight.SemiBold)
                                Text(formatGymDate(session.startedAt), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                Text(sessionSets.size.toString() + " " + stringResource(R.string.gym_sets) + " • " + formatGymNumber(volume) + " kg",
                                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(formatGymDuration(session.startedAt, session.endedAt ?: session.startedAt),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }

    if (addWorkoutOpen) {
        GymWorkoutDialog(
            onDismiss = { addWorkoutOpen = false },
            onSave = { name, day ->
                scope.launch { repository.createWorkout(name, day, workouts.size) }
                addWorkoutOpen = false
            }
        )
    }
    exerciseWorkout?.let { workout ->
        GymExerciseDialog(
            onDismiss = { exerciseWorkout = null },
            onSave = { name, muscle ->
                scope.launch { repository.addExercise(workout.id, name, muscle) }
                exerciseWorkout = null
            }
        )
    }
}

@Composable
private fun GymVolumeChart(allSets: List<GymSetEntity>, sessions: List<GymSessionEntity>) {
    val primary = Color(0xFF19BDB2)
    val secondary = Color(0xFF7BE0D4)
    val days = remember(allSets, sessions) {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        (6 downTo 0).map { daysAgo ->
            val day = (calendar.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val from = day.timeInMillis
            day.add(Calendar.DAY_OF_YEAR, 1)
            val to = day.timeInMillis
            allSets.filter { it.createdAt in from until to }.sumOf(::gymSetVolume)
        }
    }
    val maxVolume = (days.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    val animatedHeights = days.map { value ->
        animateFloatAsState(targetValue = (value / maxVolume).toFloat(), label = "gymVolumeBar")
    }
    val total = days.sum()
    val completed = sessions.count { it.endedAt != null && it.startedAt >= System.currentTimeMillis() - 7L * 86_400_000L }
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("حجم تمرین این هفته", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("$completed جلسه تکمیل‌شده", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatGymNumber(total) + " kg", style = MaterialTheme.typography.titleLarge,
                    color = primary, fontWeight = FontWeight.Black)
            }
            Canvas(Modifier.fillMaxWidth().height(104.dp)) {
                val gap = 9.dp.toPx()
                val barWidth = (size.width - gap * 6f) / 7f
                val chartHeight = size.height - 4.dp.toPx()
                animatedHeights.forEachIndexed { index, animatedHeight ->
                    val height = animatedHeight.value * chartHeight
                    val left = index * (barWidth + gap)
                    drawRoundRect(
                        color = if (index == 6) secondary.copy(alpha = 0.9f) else primary.copy(alpha = if (days[index] > 0.0) 0.78f else 0.14f),
                        topLeft = Offset(left, chartHeight - height),
                        size = androidx.compose.ui.geometry.Size(barWidth, height.coerceAtLeast(5.dp.toPx())),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx())
                    )
                }
                drawLine(primary.copy(alpha = 0.14f), Offset(0f, chartHeight), Offset(size.width, chartHeight), strokeWidth = 1.dp.toPx())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("۶ روز پیش", "۵", "۴", "۳", "۲", "۱", "امروز").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun GymSummaryMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f), RoundedCornerShape(15.dp)).padding(horizontal = 10.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun GymWorkoutCard(workout: GymWorkoutEntity, repository: GymRepository, onAddExercise: () -> Unit, onStart: () -> Unit) {
    val exercises by repository.observeExercises(workout.id).collectAsState(initial = emptyList())
    val haptic = LocalHapticFeedback.current
    Card(modifier = Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(workout.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(gymDayLabel(workout.dayOfWeek), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)) {
                    Text(exercises.size.toString(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
            if (exercises.isEmpty()) {
                Text(stringResource(R.string.gym_no_exercises), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                exercises.forEach { exercise ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.FitnessCenter, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(exercise.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(exercise.muscleGroup, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onAddExercise() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.size(5.dp))
                    Text(stringResource(R.string.gym_add_exercise))
                }
                Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onStart() }, enabled = exercises.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(Modifier.size(5.dp))
                    Text(stringResource(R.string.gym_start_workout))
                }
            }
        }
    }
}

@Composable
private fun GymActiveSession(repository: GymRepository, session: GymSessionEntity, allSets: List<GymSetEntity>, onFinish: () -> Unit) {
    val exercises by (session.workoutId?.let(repository::observeExercises) ?: flowOf(emptyList<GymExerciseEntity>()))
        .collectAsState(initial = emptyList())
    val haptic = LocalHapticFeedback.current
    val sets by repository.observeSets(session.id).collectAsState(initial = emptyList())
    var now by remember(session.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var restSeconds by rememberSaveable(session.id) { mutableIntStateOf(90) }
    var restUntilEpochMillis by rememberSaveable(session.id) { mutableLongStateOf(0L) }
    LaunchedEffect(session.id) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    LaunchedEffect(restUntilEpochMillis) {
        if (restUntilEpochMillis > 0L) {
            val waitMillis = (restUntilEpochMillis - System.currentTimeMillis()).coerceAtLeast(0L)
            if (waitMillis > 0L) {
                delay(waitMillis)
                if (restUntilEpochMillis > 0L && System.currentTimeMillis() >= restUntilEpochMillis) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    restUntilEpochMillis = 0L
                    now = System.currentTimeMillis()
                }
            } else {
                // A restored, already-expired timer is cleared silently.
                restUntilEpochMillis = 0L
                now = System.currentTimeMillis()
            }
        }
    }
    val remainingRest = ((restUntilEpochMillis - now + 999L) / 1000L).coerceAtLeast(0L).toInt()
    val elapsed = ((now - session.startedAt) / 1000).coerceAtLeast(0)
    val volume = sets.sumOf(::gymSetVolume)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(
                Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), MaterialTheme.colorScheme.surface)),
                RoundedCornerShape(24.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.gym_session_active), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                Text(session.workoutName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(formatGymDuration(session.startedAt, session.startedAt + elapsed * 1000), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GymSummaryMetric(stringResource(R.string.gym_sets), sets.size.toString(), Modifier.weight(1f))
                    GymSummaryMetric(stringResource(R.string.gym_total_volume), formatGymNumber(volume) + " kg", Modifier.weight(1f))
                }
                Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onFinish() }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Icon(Icons.Default.Stop, null)
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.gym_finish_session))
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.gym_rest_timer), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                listOf(60, 90, 120).forEach { seconds ->
                    FilterChip(selected = restSeconds == seconds, onClick = { restSeconds = seconds },
                        label = { Text(seconds.toString() + "s") })
                }
            }
            AnimatedVisibility(remainingRest > 0, enter = fadeIn() + slideInVertically { -it / 3 },
                exit = fadeOut() + slideOutVertically { -it / 3 }) {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d:%02d".format(remainingRest / 60, remainingRest % 60),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            restUntilEpochMillis = 0L
                            now = System.currentTimeMillis()
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }) {
                            Icon(Icons.Default.Close, null)
                            Spacer(Modifier.size(4.dp))
                            Text("لغو تایمر")
                        }
                    }
                    LinearProgressIndicator(
                        progress = (remainingRest.toFloat() / restSeconds.coerceAtLeast(1)).coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(), strokeCap = StrokeCap.Round)
                }
            }
        }
        if (exercises.isEmpty()) {
            item { Text(stringResource(R.string.gym_session_no_exercises), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            items(exercises, key = { it.id }) { exercise ->
                GymExerciseLogger(
                    exercise = exercise,
                    sessionId = session.id,
                    currentSets = sets.filter { it.exerciseName == exercise.name },
                    previousSets = allSets.filter { it.exerciseName == exercise.name && it.sessionId != session.id },
                    onAddSet = { weight, reps, rpe, rir ->
                        repository.recordSet(session.id, exercise.name,
                            sets.count { it.exerciseName == exercise.name } + 1, weight, reps, rpe, rir)
                        restUntilEpochMillis = System.currentTimeMillis() + restSeconds * 1000L
                        now = System.currentTimeMillis()
                    }
                )
            }
        }
    }
}

@Composable
private fun GymExerciseLogger(
    exercise: GymExerciseEntity,
    sessionId: Long,
    currentSets: List<GymSetEntity>,
    previousSets: List<GymSetEntity>,
    onAddSet: suspend (Double, Int, Double?, Int?) -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var weight by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var reps by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var rpe by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var rir by rememberSaveable(exercise.id, sessionId) { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val previousBest = previousSets.filterNot { it.isWarmup }.maxOfOrNull { it.weightKg }
    val currentBest = currentSets.filterNot { it.isWarmup }.maxOfOrNull { it.weightKg }
    val bestDelta = if (currentBest != null && previousBest != null) currentBest - previousBest else null
    Card(modifier = Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(exercise.name, fontWeight = FontWeight.Bold)
                    Text(exercise.muscleGroup, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(currentSets.size.toString() + " " + stringResource(R.string.gym_sets),
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold)
                    Text(formatGymNumber(currentSets.sumOf(::gymSetVolume)) + " kg",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            previousBest?.let {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.gym_previous_best) + ": " + formatGymNumber(it) + " kg",
                        color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f))
                    bestDelta?.let { delta ->
                        val deltaColor = when {
                            delta > 0.0 -> MaterialTheme.colorScheme.primary
                            delta < 0.0 -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val deltaLabel = when {
                            delta > 0.0 -> "↑ +" + formatGymNumber(delta) + " kg"
                            delta < 0.0 -> "↓ " + formatGymNumber(delta) + " kg"
                            else -> "بدون تغییر"
                        }
                        Text(deltaLabel, color = deltaColor, style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (currentSets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    currentSets.forEach { set ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("#${set.setNumber}", modifier = Modifier.width(34.dp),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold)
                            Text("${formatGymNumber(set.weightKg)} kg × ${set.reps}",
                                modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            Text(listOfNotNull(set.rpe?.let { "RPE ${formatGymNumber(it)}" },
                                set.rir?.let { "RIR $it" }).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(weight, { weight = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_weight_kg)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(reps, { reps = it.filter(Char::isDigit) },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_reps)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rpe, { rpe = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_rpe)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                OutlinedTextField(rir, { rir = it.filter(Char::isDigit) },
                    modifier = Modifier.weight(1f), label = { Text(stringResource(R.string.gym_rir)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            SnackbarHost(hostState = snackbarHostState)
            Button(
                onClick = {
                    val parsedWeight = weight.toDoubleOrNull()
                    val parsedReps = reps.toIntOrNull()
                    val parsedRpe = rpe.toDoubleOrNull()
                    val parsedRir = rir.toIntOrNull()
                    if (!saving && parsedWeight != null && parsedWeight.isFinite() && parsedWeight >= 0.0 &&
                        parsedReps != null && parsedReps in 1..100 &&
                        (rpe.isBlank() || parsedRpe?.let { it.isFinite() && it in 1.0..10.0 } == true) &&
                        (rir.isBlank() || parsedRir?.let { it in 0..10 } == true)) {
                        saving = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        scope.launch {
                            try {
                                onAddSet(parsedWeight, parsedReps, parsedRpe, parsedRir)
                                weight = ""; reps = ""; rpe = ""; rir = ""
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                snackbarHostState.showSnackbar(
                                    error.localizedMessage ?: "ثبت ست انجام نشد؛ اطلاعات واردشده حفظ شد."
                                )
                            } finally {
                                saving = false
                            }
                        }
                    }
                },
                enabled = !saving &&
                    weight.toDoubleOrNull()?.let { it.isFinite() && it >= 0.0 } == true &&
                    reps.toIntOrNull()?.let { it in 1..100 } == true &&
                    (rpe.isBlank() || rpe.toDoubleOrNull()?.let { it.isFinite() && it in 1.0..10.0 } == true) &&
                    (rir.isBlank() || rir.toIntOrNull()?.let { it in 0..10 } == true),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.size(5.dp))
                Text(if (saving) "در حال ثبت..." else stringResource(R.string.gym_add_set))
            }
        }
    }
}

@Composable
private fun GymWorkoutDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("SATURDAY") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gym_add_workout)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
private fun GymExerciseDialog(onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var muscle by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.gym_add_exercise)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.gym_exercise_name)) }, singleLine = true)
                OutlinedTextField(muscle, { muscle = it }, label = { Text(stringResource(R.string.gym_muscle_group)) }, singleLine = true)
            }
        },
        confirmButton = { Button(onClick = { if (name.isNotBlank()) onSave(name.trim(), muscle.trim()) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.gym_save)) } },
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
