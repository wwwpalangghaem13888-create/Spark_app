package com.spark.habittracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayExecutionScreen(
    today: LocalDate,
    tasks: List<TaskEntity>,
    planning: WeeklyPlanningRepository,
    productivity: ProductivityRepository,
    onCompleteTask: (Long) -> Unit
) {
    val scope = rememberCoroutineScope()
    val plans by planning.observePlans(today, today.plusDays(1)).collectAsState(initial = emptyList())
    val sessions by productivity.observeFocusSessions().collectAsState(initial = emptyList())
    val active by productivity.observeActiveFocusSession().collectAsState(initial = null)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var actionError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(today) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1_000L)
        }
    }
    val taskById = tasks.associateBy { it.id }
    val activePlanId = active?.let { plannedFocusPlanId(it.mode) }
    val english = Locale.getDefault().language == "en"
    val formatter = DateTimeFormatter.ofPattern(if (english) "EEEE, MMM d" else "EEEE d MMMM", if (english) Locale.ENGLISH else Locale("fa"))
    CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text((if (english) "Today · " else "امروز · ") + today.format(formatter), style = MaterialTheme.typography.headlineSmall)
        Text(if (english) "Planned sessions, actual focus time and task completion are recorded separately."
            else "جلسهٔ برنامه‌ریزی‌شده، زمان تمرکز واقعی و تکمیل وظیفه جداگانه ثبت می‌شوند.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        actionError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
        if (plans.isEmpty()) {
            Text(if (english) "No sessions planned for today." else "برای امروز جلسه‌ای برنامه‌ریزی نشده است.", style = MaterialTheme.typography.bodyLarge)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            items(plans, key = { it.id }) { plan ->
                val task = taskById[plan.taskId]
                if (task != null) {
                    val mode = plannedFocusMode(plan.id)
                    val savedSession = sessions.firstOrNull { it.mode == mode }
                    val running = active?.mode == mode
                    val elapsed = when {
                        running && active != null -> focusElapsedSeconds(active!!, now)
                        savedSession != null -> savedSession.actualDurationSeconds
                        else -> 0L
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(task.title, style = MaterialTheme.typography.titleLarge)
                            Text(
                                plan.estimatedMinutes?.let { if (english) "Planned session: $it min" else "جلسهٔ برنامه‌ریزی‌شده: $it دقیقه" }
                                    ?: if (english) "Planned session: no estimate" else "جلسهٔ برنامه‌ریزی‌شده: بدون تخمین",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (running) {
                                val paused = active?.pausedAt != null
                                Text((if (english) { if (paused) "Focus paused · " else "Focus running · " } else { if (paused) "تمرکز متوقف · " else "تمرکز در حال اجرا · " }) + formatElapsed(elapsed), style = MaterialTheme.typography.headlineSmall)
                            } else if (savedSession?.endedAt != null) {
                                Text((if (english) "Recorded focus: " else "زمان تمرکز ثبت‌شده: ") + formatElapsed(elapsed), style = MaterialTheme.typography.bodyLarge)
                            } else {
                                Text(if (english) "No focus time recorded yet." else "هنوز زمان تمرکزی ثبت نشده است.", style = MaterialTheme.typography.bodyMedium)
                            }
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                when {
                                    running && active != null -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (active!!.pausedAt == null) {
                                            Button(
                                                onClick = { scope.launch {
                                                    val pauseAt = System.currentTimeMillis()
                                                    productivity.updateFocusPause(active!!.id, pauseAt, active!!.accumulatedPausedSeconds)
                                                    productivity.disableRemindersForOwner("FOCUS", active!!.id)
                                                } },
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text(if (english) "Pause" else "مکث") }
                                        } else {
                                            Button(
                                                onClick = { scope.launch {
                                                    val pausedSeconds = ((System.currentTimeMillis() - (active!!.pausedAt ?: System.currentTimeMillis())) / 1000).coerceAtLeast(0)
                                                    productivity.updateFocusPause(active!!.id, null, active!!.accumulatedPausedSeconds + pausedSeconds)
                                                } },
                                                modifier = Modifier.fillMaxWidth()
                                            ) { Text(if (english) "Resume" else "ادامه") }
                                        }
                                        Button(
                                            onClick = { scope.launch { productivity.finishPlannedFocusSession(active!!.id, System.currentTimeMillis()) } },
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(if (english) "Finish and save time" else "پایان و ثبت زمان") }
                                    }
                                    savedSession != null -> Text(if (english) "This session already has a focus record." else "زمان این جلسه قبلاً ثبت شده است.")
                                    active != null -> Text(if (english) "Another timer is active." else "یک تایمر دیگر فعال است.")
                                    else -> Button(
                                        onClick = {
                                            scope.launch {
                                                actionError = null
                                                try {
                                                    productivity.startPlannedFocusSession(
                                                        plan.id, task.id, plan.estimatedMinutes, System.currentTimeMillis()
                                                    )
                                                } catch (error: IllegalStateException) {
                                                    actionError = error.message ?: if (english) "Could not start focus." else "شروع تمرکز ممکن نشد."
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (english) "Start focus" else "شروع تمرکز") }
                                }
                                if (task.completed) {
                                    Text(if (english) "Task completed" else "وظیفه تکمیل شده", color = MaterialTheme.colorScheme.primary)
                                } else {
                                    TextButton(onClick = { onCompleteTask(task.id) }) { Text(if (english) "Complete task" else "تکمیل وظیفه") }
                                }
                            }
                            task.dueDate?.let {
                                Text((if (english) "Deadline: " else "موعد تحویل: ") + it, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (activePlanId != null && activePlanId != plan.id) {
                                Text(if (english) "The active timer belongs to another session." else "تایمر فعال متعلق به جلسهٔ دیگری است.", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
    }
}

private fun formatElapsed(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0)
    return String.format(Locale.ROOT, "%02d:%02d:%02d", safe / 3600, (safe % 3600) / 60, safe % 60)
}
