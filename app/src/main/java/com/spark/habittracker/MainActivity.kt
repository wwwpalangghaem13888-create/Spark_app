package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import android.os.Bundle
import android.os.Build
import android.content.pm.PackageManager
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.NumberPicker
import androidx.activity.ComponentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.spark.habittracker.ui.theme.LocalSparkPalette
import com.spark.habittracker.ui.theme.LocalSparkMotionEnabled
import com.spark.habittracker.ui.theme.SparkTheme
import com.spark.habittracker.ui.theme.SparkSpacing
import com.spark.habittracker.ui.theme.SparkCorners
import com.spark.habittracker.ui.theme.SparkMotion
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import com.spark.habittracker.ui.theme.SparkElevation
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.*
import androidx.room.migration.Migration
import kotlinx.coroutines.delay
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Ink: Color @Composable get() = LocalSparkPalette.current.background
private val Panel: Color @Composable get() = LocalSparkPalette.current.surface
private val PanelAlt: Color @Composable get() = LocalSparkPalette.current.surfaceAlt
private val Violet: Color @Composable get() = LocalSparkPalette.current.accent
private val VioletLight: Color @Composable get() = LocalSparkPalette.current.accentLight
private val Cyan: Color @Composable get() = LocalSparkPalette.current.secondary
private val Muted: Color @Composable get() = LocalSparkPalette.current.muted
private val White: Color @Composable get() = LocalSparkPalette.current.foreground

class MainActivity : ComponentActivity() {
    private val container by lazy { (application as SparkApplication).container }
    private val db by lazy { container.database }
    private val sparkViewModel by lazy {
        ViewModelProvider(this, SparkViewModel.Factory(container))[SparkViewModel::class.java]
    }
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) requestExactAlarmAccessIfNeeded() else showNotificationSettingsDialog()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ReminderScheduler.ensureChannel(this)
        setContent {
            val settings by container.habitRepository.observeSettings().collectAsState(initial = null)
            SparkTheme(settings ?: UserSettingsEntity()) { SparkApp(container, sparkViewModel) }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val dao = container.database.productivityDao()
                dao.getEnabledReminders().forEach { ReminderScheduler.schedule(this@MainActivity, it) }
                val now = System.currentTimeMillis()
                val activeFocus = dao.getAllFocusSessions().firstOrNull {
                    it.endedAt == null && it.pausedAt == null && it.mode != "STOPWATCH"
                }
                if (activeFocus != null) {
                    val endAt = activeFocus.startedAt +
                        (activeFocus.plannedDurationSeconds + activeFocus.accumulatedPausedSeconds) * 1000L
                    if (endAt > now) FocusTimerService.start(this@MainActivity, activeFocus.id, endAt)
                    else FocusTimerService.stop(this@MainActivity)
                } else {
                    FocusTimerService.stop(this@MainActivity)
                }
            }
        }
    }

    fun requestReminderAccess() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            if (shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) {
                AlertDialog.Builder(this)
                    .setTitle(getString(R.string.notification_permission_title))
                    .setMessage(getString(R.string.notification_permission_rationale))
                    .setPositiveButton(getString(R.string.action_continue)) { _, _ ->
                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                    .setNegativeButton(getString(R.string.action_later), null)
                    .show()
            } else {
                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            return
        }
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            showNotificationSettingsDialog()
            return
        }
        requestExactAlarmAccessIfNeeded()
    }

    private fun showNotificationSettingsDialog() {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.notification_permission_title))
            .setMessage(getString(R.string.notification_permission_denied_message))
            .setPositiveButton(getString(R.string.open_settings)) { _, _ ->
                startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                )
            }
            .setNegativeButton(getString(R.string.action_later), null)
            .show()
    }

    private fun requestExactAlarmAccessIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || ReminderScheduler.canScheduleExactAlarms(this)) return
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.exact_alarm_permission_title))
            .setMessage(getString(R.string.exact_alarm_permission_message))
            .setPositiveButton(getString(R.string.open_settings)) { _, _ ->
                runCatching {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                    )
                }
            }
            .setNegativeButton(getString(R.string.action_later), null)
            .show()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SparkApp(container: SparkAppContainer, viewModel: SparkViewModel) {
    val context = LocalContext.current
    val motionEnabled = LocalSparkMotionEnabled.current
    val db = container.database
    val habitRepository = container.habitRepository
    val productivityRepository = container.productivityRepository
    val weeklyPlanningRepository = container.weeklyPlanningRepository
    var destination by remember { mutableStateOf(SparkDestination.Dashboard) }
    val tab = destination.tabIndex
    val section = destination.section
    var quickNavigationExpanded by remember { mutableStateOf(false) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var currentDay by remember { mutableStateOf(LocalDate.now()) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<HabitEntity?>(null) }
    var taskEditorOpen by remember { mutableStateOf(false) }
    var weeklyPlannerOpen by remember { mutableStateOf(false) }
    fun navigateTo(target: SparkDestination) {
        destination = target
        quickNavigationExpanded = false
        weeklyPlannerOpen = false
        if (target == SparkDestination.Dashboard) date = LocalDate.now()
    }
    var editingTask by remember { mutableStateOf<TaskEntity?>(null) }
    var notificationDiagnosticsOpen by remember { mutableStateOf(false) }
    val taskState by viewModel.tasks.collectAsState()
    val tasks = (taskState as? SparkLoadState.Data)?.value.orEmpty()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.errors.collect { error -> snackbarHostState.showSnackbar(context.getString(error.messageResourceId())) }
    }
    val archivedTasks by db.taskDao().observeArchivedTasks().collectAsState(initial = emptyList())
    val focusSessions by productivityRepository.observeFocusSessions().collectAsState(initial = emptyList())
    val taskHistory by productivityRepository.observeTaskHistory().collectAsState(initial = emptyList())
    val habits by habitRepository.observeHabits().collectAsState(initial = emptyList())
    val logs by remember(date) { habitRepository.observeLogs(date) }.collectAsState(initial = emptyList())
    val todayLogs by remember(currentDay) { habitRepository.observeLogs(currentDay) }.collectAsState(initial = emptyList())
    val allLogs by habitRepository.observeAllLogs().collectAsState(initial = emptyList())
    val savedSettings by habitRepository.observeSettings().collectAsState(initial = null)
    val settings = savedSettings ?: UserSettingsEntity()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) {
            val zone = ZoneId.systemDefault()
            val nextMidnight = currentDay.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay((nextMidnight - System.currentTimeMillis()).coerceAtLeast(1_000L))
            currentDay = LocalDate.now(zone)
        }
    }
    LaunchedEffect(currentDay, tab) {
        if (tab == 0) date = currentDay
    }
    LaunchedEffect(savedSettings) { if (savedSettings == null) habitRepository.saveSettings(UserSettingsEntity()) }
    val done = logs.filter { it.isCompleted }.map { it.habitId }.toSet()
    val streaksByHabit = remember(habits, allLogs, currentDay) {
        habits.associate { habit ->
            val completedDates = allLogs.asSequence()
                .filter { it.habitId == habit.id && it.isCompleted }
                .mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }
                .toSet()
            habit.id to calculateHabitStreak(habit, completedDates, currentDay)
        }
    }
    val scheduledHabits = habits.filter { it.isScheduledOn(date) }
    val todayHabits = habits.filter { it.isScheduledOn(currentDay) }
    val completedCount = done.intersect(scheduledHabits.map { it.id }.toSet()).size
    val progress = calculateCompletionRate(completedCount, scheduledHabits.size)
    Scaffold(containerColor = Ink, snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                        Image(painterResource(R.drawable.spark_logo), contentDescription = stringResource(R.string.main_logo_description), modifier = Modifier.size(SparkDimensions.dp38))
                        Column {
                            Text("SPARK", color = VioletLight, fontWeight = FontWeight.Black, letterSpacing = SparkDimensions.sp2)
                            Text(
                                when {
                                    notificationDiagnosticsOpen -> stringResource(R.string.notification_diagnostics_title)
                                    section == SparkSection.GYM -> stringResource(R.string.gym_title)
                                    destination == SparkDestination.Backup -> stringResource(R.string.nav_backup)
                                    destination == SparkDestination.Achievements -> stringResource(R.string.nav_settings_profile)
                                    weeklyPlannerOpen -> stringResource(R.string.weekly_title)
                                    destination == SparkDestination.Tasks -> stringResource(R.string.nav_tasks)
                                    destination == SparkDestination.Calendar -> stringResource(R.string.nav_calendar)
                                    destination == SparkDestination.Analytics -> stringResource(R.string.nav_analytics)
                                    destination == SparkDestination.Goals -> stringResource(R.string.nav_goals)
                                    destination == SparkDestination.Focus -> stringResource(R.string.focus_mode_focus)
                                    else -> stringResource(R.string.nav_daily_habits)
                                },
                                color = Muted,
                                fontSize = SparkDimensions.sp12
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { quickNavigationExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.nav_more_sections), tint = Muted)
                        }
                        DropdownMenu(
                            expanded = quickNavigationExpanded,
                            onDismissRequest = { quickNavigationExpanded = false }
                        ) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_habits_dashboard)) }, onClick = { navigateTo(SparkDestination.Dashboard) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_tasks)) }, onClick = { navigateTo(SparkDestination.Tasks) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_calendar)) }, onClick = { navigateTo(SparkDestination.Calendar) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_analytics)) }, onClick = { navigateTo(SparkDestination.Analytics) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_goals)) }, onClick = { navigateTo(SparkDestination.Goals) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.focus_mode_focus)) }, onClick = { navigateTo(SparkDestination.Focus) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_settings_profile)) }, onClick = { navigateTo(SparkDestination.Achievements) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.nav_backup)) }, onClick = { navigateTo(SparkDestination.Backup) })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Ink)
            )
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.height(SparkSpacing.navBarHeight),
                containerColor = Panel,
                tonalElevation = SparkDimensions.dp0
            ) {
                listOf(
                    Triple(stringResource(R.string.nav_habits), Icons.Default.Home, SparkSection.HABITS),
                    Triple(stringResource(R.string.nav_gym), Icons.Default.FitnessCenter, SparkSection.GYM),
                    Triple(stringResource(R.string.nav_settings_profile), Icons.Default.Settings, SparkSection.SETTINGS)
                ).forEach { item ->
                    val selected = section == item.third
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.06f else 1f,
                        animationSpec = tween(if (motionEnabled) SparkMotion.fastMillis else 0, easing = FastOutSlowInEasing),
                        label = "bottom-nav-icon-scale"
                    )
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTo(SparkDestination.primary(item.third)) },
                        icon = {
                            Icon(
                                item.second,
                                contentDescription = item.first,
                                modifier = Modifier.scale(iconScale)
                            )
                        },
                        label = {
                            Text(
                                item.first,
                                maxLines = 1,
                                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        },
                        alwaysShowLabel = true,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = VioletLight,
                            indicatorColor = PanelAlt,
                            unselectedIconColor = Muted,
                            selectedTextColor = VioletLight,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        },
        floatingActionButton = { if (!notificationDiagnosticsOpen && section == SparkSection.HABITS && (tab == 0 || tab == 1 || tab == 2)) FloatingActionButton(onClick = {
            when (tab) {
                1 -> { editingTask = null; taskEditorOpen = true }
                2 -> { editingTask = TaskEntity(title = "", category = context.getString(R.string.task_category_default), dueDate = date.toString()); taskEditorOpen = true }
                else -> { editing = null; editorOpen = true }
            }
        }, containerColor = Violet, contentColor = Ink) { Icon(Icons.Default.Add, if (tab == 0) stringResource(R.string.action_add_habit) else stringResource(R.string.action_add_task)) } }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (notificationDiagnosticsOpen) {
                NotificationTroubleshootingScreen(onBack = { notificationDiagnosticsOpen = false })
            } else {
                AnimatedContent(
                    targetState = destination,
                    transitionSpec = {
                        if (!motionEnabled) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            (fadeIn(tween(SparkMotion.standardMillis, easing = FastOutSlowInEasing)) + slideInHorizontally(animationSpec = tween(SparkMotion.standardMillis)) { it / 14 }) togetherWith
                                (fadeOut(tween(SparkMotion.fastMillis)) + slideOutHorizontally(animationSpec = tween(SparkMotion.fastMillis)) { -it / 18 })
                        }
                    },
                    label = "spark-page-transition"
                ) { target ->
                    when {
                        target.section == SparkSection.GYM -> GymScreen(container.gymRepository)
                        target == SparkDestination.Achievements -> ProgressHub(
                            todayHabits, allLogs, todayLogs, tasks, taskHistory, settings,
                            onSettingsChange = { updated -> scope.launch { habitRepository.saveSettings(updated) } },
                            onOpenNotificationDiagnostics = { notificationDiagnosticsOpen = true }
                        )
                        target == SparkDestination.Backup -> BackupScreen(db)
                        else -> when (target.tabIndex) {
                            0 -> Dashboard(
                                scheduledHabits, done, progress, streaksByHabit, !motionEnabled, tasks, allLogs, taskHistory, focusSessions,
                                onNavigate = { navigateTo(it) },
                                onToggle = { h, wasDone -> scope.launch {
                                    habitRepository.record(HabitLogEntity(habitId = h.id, date = date.toString(), isCompleted = !wasDone))
                                    SparkWidgetProvider.refreshAll(context)
                                } },
                                onEdit = { editing = it; editorOpen = true },
                                onDelete = { h -> scope.launch {
                                    habitRepository.delete(h.id)
                                    db.productivityDao().deleteRemindersForOwner("HABIT", h.id)
                                    SparkWidgetProvider.refreshAll(context)
                                } }
                            )
                            1 -> if (weeklyPlannerOpen) WeeklyPlanningScreen(weeklyPlanningRepository, tasks) { weeklyPlannerOpen = false } else Column {
                                Button(onClick = { weeklyPlannerOpen = true }, modifier = Modifier.fillMaxWidth().padding(SparkDimensions.dp12)) {
                                    Text(stringResource(R.string.weekly_title))
                                }
                                TaskListScreen(
                                    tasks = tasks,
                                    onToggle = { task, completed -> scope.launch {
                                        recordTaskCompletionAndSyncReminder(context, container.taskRepository, productivityRepository, task.id, completed)
                                    } },
                                    onEdit = { editingTask = it; taskEditorOpen = true },
                                    onArchive = { task -> scope.launch {
                                        if (viewModel.archive(task.id)) {
                                            db.productivityDao().disableRemindersForOwner("TASK", task.id)
                                            SparkWidgetProvider.refreshAll(context)
                                        }
                                    } },
                                    onDelete = { task -> scope.launch {
                                        if (viewModel.deletePermanently(task.id)) {
                                            db.productivityDao().deleteRemindersForOwner("TASK", task.id)
                                            SparkWidgetProvider.refreshAll(context)
                                        }
                                    } },
                                    onDuplicate = { task -> scope.launch { if (viewModel.duplicate(task, context.getString(R.string.task_copy_suffix))) SparkWidgetProvider.refreshAll(context) } },
                                    onRestore = { task -> scope.launch {
                                        if (viewModel.restore(task.id)) {
                                            taskReminderTriggerAt(task, System.currentTimeMillis())?.let { triggerAt ->
                                                db.productivityDao().deleteRemindersForOwner("TASK", task.id)
                                                val reminder = ReminderEntity(ownerType = "TASK", ownerId = task.id, triggerAt = triggerAt)
                                                val reminderId = db.productivityDao().insertReminder(reminder)
                                                ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                                                context.requestReminderAccessIfPossible()
                                            }
                                            SparkWidgetProvider.refreshAll(context)
                                        }
                                    } },
                                    archivedTasks = archivedTasks,
                                    productivityDao = db.productivityDao()
                                )
                            }
                            2 -> SparkCalendarScreen(
                                selectedDate = date,
                                onDateChange = { date = it },
                                habits = habits,
                                tasks = tasks,
                                logs = allLogs,
                                onToggleHabit = { habit, completed ->
                                    scope.launch {
                                        habitRepository.record(HabitLogEntity(habitId = habit.id, date = date.toString(), isCompleted = completed))
                                    }
                                },
                                onToggleTask = { task, completed ->
                                    scope.launch {
                                        recordTaskCompletionAndSyncReminder(context, container.taskRepository, productivityRepository, task.id, completed)
                                    }
                                }
                            )
                            3 -> Statistics(habits, allLogs, tasks + archivedTasks, taskHistory, focusSessions)
                            5 -> GoalsScreen(productivityRepository, tasks, habits)
                            6 -> FocusScreen(productivityRepository)
                            else -> Dashboard(
                                scheduledHabits, done, progress, streaksByHabit, !motionEnabled, tasks, taskHistory, focusSessions,
                                onNavigate = { navigateTo(it) },
                                onToggle = { h, wasDone -> scope.launch { habitRepository.record(HabitLogEntity(habitId = h.id, date = date.toString(), isCompleted = !wasDone)) } },
                                onEdit = { editing = it; editorOpen = true },
                                onDelete = { h -> scope.launch {
                                    habitRepository.delete(h.id)
                                    db.productivityDao().deleteRemindersForOwner("HABIT", h.id)
                                } }
                            )
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) HabitEditor(editing, { editorOpen = false }) { title, note, category, scheduledDays, reminderTime ->
        scope.launch {
            val habit = HabitEntity(
                id = editing?.id ?: 0, title = title.trim(), note = note.trim(),
                category = category.trim().ifBlank { context.getString(R.string.task_category_default) },
                createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                scheduledDays = scheduledDays,
                reminderTime = reminderTime,
                isEnabled = editing?.isEnabled ?: true
            )
            val habitId = habitRepository.save(habit)
            db.productivityDao().deleteRemindersForOwner("HABIT", habitId)
            SparkWidgetProvider.refreshAll(context)
            nextHabitReminder(habit, System.currentTimeMillis())?.let { triggerAt ->
                val reminder = ReminderEntity(ownerType = "HABIT", ownerId = habitId, triggerAt = triggerAt)
                val reminderId = db.productivityDao().insertReminder(reminder)
                ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                context.requestReminderAccessIfPossible()
            }
        }
        editorOpen = false
    }
    if (taskEditorOpen) TaskEditorDialog(
        initial = editingTask,
        onDismiss = { taskEditorOpen = false; editingTask = null },
        onSave = { task ->
            scope.launch {
                val taskId = viewModel.saveTask(task, context.getString(R.string.task_category_default))
                if (taskId != null) {
                    db.productivityDao().deleteRemindersForOwner("TASK", taskId)
                    taskReminderTriggerAt(task, System.currentTimeMillis())?.let { triggerAt ->
                        val reminder = ReminderEntity(ownerType = "TASK", ownerId = taskId, triggerAt = triggerAt)
                        val reminderId = db.productivityDao().insertReminder(reminder)
                        ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                context.requestReminderAccessIfPossible()
                    }
                    SparkWidgetProvider.refreshAll(context)
                    taskEditorOpen = false
                    editingTask = null
                }
            }
        }
    )
}


private suspend fun recordTaskCompletionAndSyncReminder(
    context: android.content.Context,
    taskRepository: TaskRepository,
    productivityRepository: ProductivityRepository,
    taskId: Long,
    completed: Boolean
) {
    val now = System.currentTimeMillis()
    val changed = productivityRepository.recordTaskCompletion(taskId, completed, now, LocalDate.now())
    if (changed && !completed) {
        // Reopening a task recreates its one-shot reminder only if its time is still in the future.
        productivityRepository.deleteRemindersForOwner("TASK", taskId)
        taskRepository.findById(taskId)?.let { taskReminderTriggerAt(it, now) }?.let { triggerAt ->
            val reminder = ReminderEntity(ownerType = "TASK", ownerId = taskId, triggerAt = triggerAt)
            val reminderId = productivityRepository.insertReminder(reminder)
            ReminderScheduler.schedule(context, reminder.copy(id = reminderId))
                context.requestReminderAccessIfPossible()
        }
    }
    SparkWidgetProvider.refreshAll(context)
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun Dashboard(habits: List<HabitEntity>, done: Set<Long>, progress: Float, streaks: Map<Long, Int>, reducedMotion: Boolean, tasks: List<TaskEntity>, logs: List<HabitLogEntity>, taskHistory: List<TaskCompletionEntity>, focusSessions: List<FocusSessionEntity>, onNavigate: (SparkDestination) -> Unit, onToggle: (HabitEntity, Boolean) -> Unit, onEdit: (HabitEntity) -> Unit, onDelete: (HabitEntity) -> Unit) {
    val today = LocalDate.now()
    val tasksDueToday = tasks.filter { it.dueDate == today.toString() }
    val nextTask = tasksDueToday.firstOrNull { !it.completed && !it.archived }
    val nextHabit = if (nextTask == null) habits.firstOrNull { it.id !in done } else null
    val completedTasksToday = countUniqueTaskRewards(taskHistory, today) -
        countUniqueTaskRewards(taskHistory, today.minusDays(1))
    val focusMinutesToday = focusSessions.filter { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() == today }
        .sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60
    val suggestedHour = bestProductivityHour(logs, taskHistory, System.currentTimeMillis())
    val streakAtRisk = habits.firstOrNull { habit ->
        isHabitStreakAtRisk(habit, habit.id in done, streaks[habit.id] ?: 0, today)
    }
    val suggestedHourLabel = suggestedHour?.let {
        java.time.LocalTime.of(it, 0).format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else SparkMotion.progressMillis, easing = FastOutSlowInEasing),
        label = "daily-progress"
    )
    val percentage = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)
    val completedCount = done.intersect(habits.map { it.id }.toSet()).size
    LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink, Panel, Ink))), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Row(Modifier.fillMaxWidth().shadow(SparkElevation.card, SparkCorners.large).clip(SparkCorners.extraLarge).background(Brush.linearGradient(listOf(LocalSparkPalette.current.cardGradientStart, Panel, LocalSparkPalette.current.cardGradientEnd))).padding(SparkDimensions.dp18), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(SparkDimensions.dp116), contentAlignment = Alignment.Center) {
                    val palette = LocalSparkPalette.current
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(palette.surfaceAlt, style = Stroke(SparkDimensions.dp10.toPx()))
                        drawArc(
                            brush = Brush.sweepGradient(listOf(palette.accentLight, palette.accent, palette.secondary, palette.accentLight)),
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(SparkDimensions.dp10.toPx(), cap = StrokeCap.Round)
                        )
                        drawCircle(palette.accent.copy(alpha = 0.16f), radius = size.minDimension * 0.34f)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.main_percent_value, percentage), color = White, fontSize = SparkDimensions.sp25, fontWeight = FontWeight.Black)
                        Text(stringResource(R.string.calendar_today), color = Muted, fontSize = SparkDimensions.sp10)
                    }
                }
                Spacer(Modifier.width(SparkDimensions.dp18))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.main_progress_today), color = White, fontSize = SparkDimensions.sp18, fontWeight = FontWeight.Bold)
                    Text(if (habits.isEmpty()) stringResource(R.string.main_add_first_habit) else stringResource(R.string.main_habits_completed, completedCount, habits.size), color = Muted, fontSize = SparkDimensions.sp13)
                    Spacer(Modifier.height(SparkDimensions.dp9))
                    Text(if (habits.isNotEmpty() && completedCount == habits.size) stringResource(R.string.main_all_done) else stringResource(R.string.main_small_steps), color = VioletLight, fontSize = SparkDimensions.sp11)
                }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
            Metric(stringResource(R.string.main_total_habits), habits.size.toString(), Modifier.weight(1f))
            Metric(stringResource(R.string.task_filter_completed), completedCount.toString(), Modifier.weight(1f))
            Metric(stringResource(R.string.main_remaining), (habits.size - completedCount).coerceAtLeast(0).toString(), Modifier.weight(1f))
        } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                Metric(stringResource(R.string.main_tasks_today), tasksDueToday.size.toString(), Modifier.weight(1f))
                Metric(stringResource(R.string.main_tasks_completed_today), completedTasksToday.toString(), Modifier.weight(1f))
                Metric(stringResource(R.string.focus_mode_focus), stringResource(R.string.main_minutes, focusMinutesToday), Modifier.weight(1f))
            }
        }
        if (nextTask != null || nextHabit != null) item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp14), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)) {
                Text(stringResource(R.string.main_next_action_title), color = VioletLight, fontWeight = FontWeight.Bold)
                Text(if (nextTask != null) stringResource(R.string.main_next_action_task, nextTask.title) else stringResource(R.string.main_next_action_habit, nextHabit!!.title), color = White, fontSize = SparkDimensions.sp12)
            }
        }
        item { Text(stringResource(R.string.main_quick_access), color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard(stringResource(R.string.nav_tasks), Icons.Default.Checklist, Modifier.weight(1f)) { onNavigate(SparkDestination.Tasks) }
                QuickActionCard(stringResource(R.string.nav_calendar), Icons.Default.CalendarMonth, Modifier.weight(1f)) { onNavigate(SparkDestination.Calendar) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard(stringResource(R.string.nav_analytics), Icons.Default.Insights, Modifier.weight(1f)) { onNavigate(SparkDestination.Analytics) }
                QuickActionCard(stringResource(R.string.nav_goals), Icons.Default.Flag, Modifier.weight(1f)) { onNavigate(SparkDestination.Goals) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard(stringResource(R.string.focus_mode_focus), Icons.Default.Timer, Modifier.weight(1f)) { onNavigate(SparkDestination.Focus) }
                QuickActionCard(stringResource(R.string.weekly_title), Icons.Default.CalendarViewWeek, Modifier.weight(1f)) { onNavigate(SparkDestination.Tasks) }
            }
        }
        if (suggestedHourLabel != null) item {
            Column(
                Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp14),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)
            ) {
                Text(stringResource(R.string.main_smart_suggestion_title), color = White, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.main_smart_best_hour, suggestedHourLabel), color = Muted, fontSize = SparkDimensions.sp12)
            }
        }
        if (streakAtRisk != null) item {
            Column(
                Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp14),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)
            ) {
                Text(stringResource(R.string.main_streak_at_risk_title), color = VioletLight, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.main_streak_at_risk, streakAtRisk.title), color = Muted, fontSize = SparkDimensions.sp12)
            }
        }
        item { Text(stringResource(R.string.main_upcoming_tasks), color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
        if (tasksDueToday.isEmpty()) item { Text(stringResource(R.string.main_no_tasks_today), color = Muted, fontSize = SparkDimensions.sp12) }
        else items(tasksDueToday.take(3), key = { "task-" + it.id }) { task ->
            Row(Modifier.animateItem(
                fadeInSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null,
                placementSpec = if (!reducedMotion) tween(SparkMotion.standardMillis) else null,
                fadeOutSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null
            ).fillMaxWidth().clip(SparkCorners.compact).background(Panel).padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (task.completed) Icons.Default.CheckCircle else Icons.Default.Circle, null, tint = if (task.completed) Cyan else Muted)
                Text(task.title, color = White, modifier = Modifier.weight(1f).padding(start = SparkDimensions.dp10))
                Text(if (task.completed) stringResource(R.string.main_done) else stringResource(taskPriorityStringRes(task.priority)), color = Muted, fontSize = SparkDimensions.sp10)
            }
        }
        item { Text(stringResource(R.string.main_today_list), color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
        if (habits.isEmpty()) item { EmptyState() } else items(habits, key = { it.id }) { h ->
            Box(Modifier.animateItem(
                    fadeInSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null,
                    placementSpec = if (!reducedMotion) tween(SparkMotion.standardMillis) else null,
                    fadeOutSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null
                )) {
                HabitCard(h, h.id in done, streaks[h.id] ?: 0, reducedMotion, { onToggle(h, h.id in done) }, { onEdit(h) }, { onDelete(h) })
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val numericValue = value.toIntOrNull()
    val animatedNumber by animateIntAsState(
        targetValue = numericValue ?: 0,
        animationSpec = tween(if (motionEnabled && numericValue != null) SparkMotion.standardMillis else 0),
        label = "metric-number"
    )
    Column(
        modifier.shadow(SparkElevation.card, SparkCorners.medium)
            .clip(SparkCorners.medium)
            .background(Panel)
            .animateContentSize(tween(if (motionEnabled) SparkMotion.standardMillis else 0))
            .padding(SparkDimensions.dp13),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (numericValue != null) {
            Text(animatedNumber.toString(), color = Cyan, fontSize = SparkDimensions.sp21, fontWeight = FontWeight.Bold)
        } else {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    if (motionEnabled) {
                        (fadeIn(tween(SparkMotion.fastMillis)) + slideInHorizontally(tween(SparkMotion.fastMillis)) { it / 3 }) togetherWith
                            (fadeOut(tween(SparkMotion.fastMillis)) + slideOutHorizontally(tween(SparkMotion.fastMillis)) { -it / 3 })
                    } else fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                },
                label = "metric-text"
            ) { animatedValue ->
                Text(animatedValue, color = Cyan, fontSize = SparkDimensions.sp21, fontWeight = FontWeight.Bold)
            }
        }
        Text(label, color = Muted, fontSize = SparkDimensions.sp11)
    }
}

@Composable
private fun QuickActionCard(label: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (motionEnabled && pressed) 0.97f else 1f, animationSpec = tween(if (motionEnabled) SparkMotion.pressMillis else 0), label = "quick-action-press")
    Row(
        modifier.fillMaxWidth().graphicsLayer(scaleX = pressScale, scaleY = pressScale).clip(SparkCorners.medium).background(Panel)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick).padding(horizontal = SparkDimensions.dp13, vertical = SparkDimensions.dp14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)
    ) {
        Icon(icon, contentDescription = null, tint = VioletLight, modifier = Modifier.size(SparkDimensions.dp20))
        Text(label, color = White, fontWeight = FontWeight.SemiBold, fontSize = SparkDimensions.sp12)
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp26), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painter = painterResource(R.drawable.spark_empty_state), contentDescription = stringResource(R.string.empty_state_illustration_description), modifier = Modifier.size(SparkDimensions.dp116))
        Text(stringResource(R.string.main_no_habits), color = White, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.main_first_habit_hint), color = Muted, fontSize = SparkDimensions.sp12)
    }
}

@Composable
private fun HabitCard(h: HabitEntity, completed: Boolean, streak: Int, reducedMotion: Boolean, toggle: () -> Unit, edit: () -> Unit, delete: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalSparkPalette.current
    val motionEnabled = LocalSparkMotionEnabled.current && !reducedMotion
    var menu by remember { mutableStateOf(false) }
    val checkScale by animateFloatAsState(
        targetValue = if (completed && motionEnabled) 1.12f else 1f,
        animationSpec = tween(if (motionEnabled) 180 else 0, easing = FastOutSlowInEasing),
        label = "habit-check-bounce"
    )
    Row(Modifier.fillMaxWidth().animateContentSize(tween(if (motionEnabled) SparkMotion.standardMillis else 0)).clip(SparkCorners.medium).background(Panel).padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(SparkDimensions.dp28).scale(checkScale).clip(CircleShape).background(if (completed) Violet else Color.Transparent).clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); toggle() }, contentAlignment = Alignment.Center) {
            if (completed) Icon(Icons.Default.Check, null, tint = Ink) else Canvas(Modifier.fillMaxSize()) { drawCircle(palette.muted, style = Stroke(SparkDimensions.dp1_5.toPx())) }
        }
        Spacer(Modifier.width(SparkDimensions.dp12))
        Column(Modifier.weight(1f).clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); toggle() }) {
            Text(h.title, color = if (completed) Muted else White, fontWeight = FontWeight.SemiBold, textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None)
            Text(listOf(h.category, h.note, h.reminderTime).filter { it.isNotBlank() }.joinToString(" • "), color = Muted, fontSize = SparkDimensions.sp11, maxLines = 2)
            if (streak > 0) Text(stringResource(R.string.main_streak_days, streak), color = Cyan, fontSize = SparkDimensions.sp10)
        }
        Box {
            TextButton(onClick = { menu = true }) { Text("•••", color = Muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.task_edit)) }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; edit() })
                DropdownMenuItem(text = { Text(stringResource(R.string.action_delete)) }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; delete() })
            }
        }
    }
}

@Composable
private fun History(date: LocalDate, changeDate: (LocalDate) -> Unit, habits: List<HabitEntity>, done: Set<Long>) {
    val appLocale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val datePattern = if (appLocale.language == "fa") "EEEE، d MMMM" else "EEEE, MMMM d"
    val formatter = remember(appLocale, datePattern) { DateTimeFormatter.ofPattern(datePattern, appLocale) }
    Column(Modifier.fillMaxSize().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        Row(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp8), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { changeDate(date.minusDays(1)) }) { Icon(Icons.Default.ChevronRight, stringResource(R.string.main_previous_day), tint = White) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(date.format(formatter), color = White, fontWeight = FontWeight.Bold); Text(date.toString(), color = Muted, fontSize = SparkDimensions.sp11) }
            IconButton(onClick = { if (date.isBefore(LocalDate.now())) changeDate(date.plusDays(1)) }) { Icon(Icons.Default.ChevronLeft, stringResource(R.string.main_next_day), tint = if (date.isBefore(LocalDate.now())) White else Muted) }
        }
        Text(stringResource(R.string.main_habits_completed, done.size, habits.size), color = Violet, fontWeight = FontWeight.Bold)
        if (habits.isEmpty()) EmptyState() else LazyColumn(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
            items(habits, key = { it.id }) { h ->
                Row(Modifier.fillMaxWidth().clip(SparkCorners.compact).background(Panel).padding(SparkDimensions.dp15), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (h.id in done) Icons.Default.CheckCircle else Icons.Default.Circle, null, tint = if (h.id in done) Violet else Muted)
                    Spacer(Modifier.width(SparkDimensions.dp12)); Text(h.title, color = White, modifier = Modifier.weight(1f))
                    Text(if (h.id in done) stringResource(R.string.main_done) else stringResource(R.string.main_not_recorded), color = Muted, fontSize = SparkDimensions.sp11)
                }
            }
        }
    }
}

@Composable
private fun Statistics(
    habits: List<HabitEntity>,
    logs: List<HabitLogEntity>,
    tasks: List<TaskEntity>,
    taskHistory: List<TaskCompletionEntity>,
    focusSessions: List<FocusSessionEntity>
) {
    val today = LocalDate.now()
    var periodDays by remember { mutableIntStateOf(7) }
    val report = remember(habits, logs, tasks, taskHistory, focusSessions, periodDays, today) {
        buildAnalyticsReport(habits, logs, tasks, taskHistory, focusSessions, today.minusDays(periodDays.toLong() - 1), today)
    }
    val trendPoints = remember(report.days, periodDays) { aggregateAnalyticsTrend(report.days, periodDays) }
    val trendMax = trendPoints.maxOfOrNull { it.completedActivities }?.coerceAtLeast(1) ?: 1
    val trendLabel = when (periodDays) {
        7 -> stringResource(R.string.main_daily_trend)
        30 -> stringResource(R.string.main_weekly_trend)
        else -> stringResource(R.string.main_monthly_trend)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Text(stringResource(R.string.main_analytics_center), color = White, fontSize = SparkDimensions.sp20, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.main_reports_saved_history), color = Muted, fontSize = SparkDimensions.sp11)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                listOf(7 to stringResource(R.string.main_period_7_days), 30 to stringResource(R.string.main_period_30_days), 90 to stringResource(R.string.main_period_90_days), 365 to stringResource(R.string.main_period_year)).forEach { (days, label) ->
                    FilterChip(selected = periodDays == days, onClick = { periodDays = days }, label = { Text(label) })
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.large).background(Panel).padding(SparkDimensions.dp18)) {
                Text(stringResource(R.string.main_habit_adherence), color = White, fontWeight = FontWeight.Bold)
                Text(if (report.scheduledHabitOpportunities == 0) stringResource(R.string.main_insufficient_data) else stringResource(R.string.main_percent_value, (report.habitCompletionRate * 100).roundToInt()),
                    color = Violet, fontSize = SparkDimensions.sp32, fontWeight = FontWeight.Black)
                Text(stringResource(R.string.main_report_habit_completions, report.completedHabits, report.scheduledHabitOpportunities),
                    color = Muted, fontSize = SparkDimensions.sp11)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                MetricCard(stringResource(R.string.main_completed_tasks), report.completedTasks.toString(), Modifier.weight(1f))
                MetricCard(stringResource(R.string.main_focus_time), stringResource(R.string.main_minutes, report.focusSeconds / 60), Modifier.weight(1f))
                MetricCard(stringResource(R.string.weekly_open_tasks), tasks.count { !it.completed && !it.archived }.toString(), Modifier.weight(1f))
            }
        }
        item {
            Text(trendLabel, color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp16)
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp14), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                trendPoints.forEach { point ->
                    val pattern = if (periodDays == 7) "EEE d" else if (periodDays == 30) "d MMM" else "MMM yy"
                    val label = point.bucketStart.format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
                    val ratio = point.completedActivities.toFloat() / trendMax
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Muted, modifier = Modifier.width(SparkDimensions.dp54), fontSize = SparkDimensions.sp10)
                        Box(Modifier.weight(1f).height(SparkDimensions.dp9).clip(CircleShape).background(PanelAlt)) {
                            Box(Modifier.fillMaxWidth(ratio).fillMaxSize().clip(CircleShape).background(Violet))
                        }
                        Text(point.completedActivities.toString(), color = White, modifier = Modifier.width(SparkDimensions.dp24), fontSize = SparkDimensions.sp10)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16)) {
                Text(stringResource(R.string.main_period_summary), color = White, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.main_best_day, report.bestDay?.toString() ?: stringResource(R.string.main_insufficient_data_short)), color = Muted, fontSize = SparkDimensions.sp12)
                val bestCategory = report.categoryTaskCounts.maxByOrNull { it.value }
                Text(stringResource(R.string.main_top_category, bestCategory?.key ?: stringResource(R.string.main_insufficient_data_short)), color = Muted, fontSize = SparkDimensions.sp12)
                val periodSessions = focusSessions.count { session ->
                    session.completed && session.endedAt != null &&
                        Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                            .let { it >= report.startDate && it <= report.endDate }
                }
                Text(stringResource(R.string.main_focus_sessions_period, periodSessions), color = Muted, fontSize = SparkDimensions.sp12)
                Text(stringResource(R.string.main_active_tasks, tasks.count { !it.completed && !it.archived }), color = Muted, fontSize = SparkDimensions.sp12)
                Text(stringResource(R.string.main_completed_tasks_period, report.completedTasks), color = Muted, fontSize = SparkDimensions.sp12)
                if (report.days.all { it.completedHabits + it.completedTasks == 0 && it.focusSeconds == 0L }) {
                    Text(stringResource(R.string.main_no_activity_period), color = Violet, fontSize = SparkDimensions.sp11)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val numericValue = value.toIntOrNull()
    val animatedNumber by animateIntAsState(
        targetValue = numericValue ?: 0,
        animationSpec = tween(if (motionEnabled && numericValue != null) SparkMotion.standardMillis else 0),
        label = "report-metric-number"
    )
    Column(
        modifier.clip(SparkCorners.medium).background(Panel)
            .animateContentSize(tween(if (motionEnabled) SparkMotion.standardMillis else 0))
            .padding(SparkDimensions.dp14)
    ) {
        Text(title, color = Muted, fontSize = SparkDimensions.sp11)
        Text(
            if (numericValue != null) animatedNumber.toString() else value,
            color = White, fontSize = SparkDimensions.sp19, fontWeight = FontWeight.Bold
        )
    }
}


@Composable
private fun ProgressHub(
    habits: List<HabitEntity>,
    allLogs: List<HabitLogEntity>,
    todayLogs: List<HabitLogEntity>,
    tasks: List<TaskEntity>,
    taskHistory: List<TaskCompletionEntity>,
    settings: UserSettingsEntity,
    onSettingsChange: (UserSettingsEntity) -> Unit,
    onOpenNotificationDiagnostics: () -> Unit
) {
    val motionEnabled = LocalSparkMotionEnabled.current
    val today = LocalDate.now()
    val completedLogs = completedHabitLogsThroughDate(allLogs, today)
    val taskRewards = countUniqueTaskRewards(taskHistory, today)
    val totalActivities = completedLogs.size + taskRewards
    val xp = calculateExperience(totalActivities)
    val level = calculateLevel(xp)
    val xpInLevel = xp % 100
    val activeCount = habits.count { it.isEnabled }
    val todayDone = todayLogs.count { it.isCompleted && habits.any { h -> h.id == it.habitId && h.isEnabled } }
    val todayTaskIds = tasks.asSequence()
        .filter { it.dueDate == today.toString() }
        .map { it.id }
        .toSet()
    val todayTaskDone = taskHistory.asSequence()
        .filter { it.completed && it.activityDate == today.toString() && it.taskId in todayTaskIds }
        .map { it.taskId }
        .distinct()
        .count()
    val todayTaskTarget = todayTaskIds.size
    val challengeTarget = minOf(3, activeCount + todayTaskTarget)
    val challengeDone = todayDone + todayTaskDone
    val challengeProgress = if (challengeTarget == 0) 0f else (challengeDone.toFloat() / challengeTarget).coerceIn(0f, 1f)
    val weekStart = today.minusDays(6)
    val weeklyHabitDone = completedLogs.count { runCatching { val d = LocalDate.parse(it.date); d >= weekStart && d <= today }.getOrDefault(false) }
    val weeklyTaskDone = countUniqueTaskRewards(taskHistory, today) - countUniqueTaskRewards(taskHistory, weekStart.minusDays(1))
    val weeklyDone = weeklyHabitDone + weeklyTaskDone
    val weeklyTarget = 10
    val weeklyProgress = (weeklyDone.toFloat() / weeklyTarget).coerceIn(0f, 1f)
    val animatedXpProgress by animateFloatAsState(xpInLevel / 100f, animationSpec = tween(if (motionEnabled) SparkMotion.progressMillis else 0), label = "xp-progress")
    val animatedChallengeProgress by animateFloatAsState(challengeProgress, animationSpec = tween(if (motionEnabled) SparkMotion.progressMillis else 0), label = "challenge-progress")
    val animatedWeeklyProgress by animateFloatAsState(weeklyProgress, animationSpec = tween(if (motionEnabled) SparkMotion.progressMillis else 0), label = "weekly-progress")
    val milestones = listOf(1 to stringResource(R.string.main_milestone_first), 10 to stringResource(R.string.main_milestone_ten), 30 to stringResource(R.string.main_milestone_consistency), 100 to stringResource(R.string.main_milestone_hundred))
    var newlyUnlockedMilestone by remember { mutableStateOf<String?>(null) }
    var previousActivityCount by remember { mutableIntStateOf(totalActivities) }
    LaunchedEffect(totalActivities) {
        val unlockedNow = milestones.lastOrNull { (required, _) ->
            previousActivityCount < required && totalActivities >= required
        }
        if (unlockedNow != null && motionEnabled) newlyUnlockedMilestone = unlockedNow.second
        previousActivityCount = totalActivities
    }
    val recentStart = today.minusDays(6)
    val previousStart = today.minusDays(13)
    val weekDone = completedLogs.count { runCatching { val d = LocalDate.parse(it.date); d >= recentStart && d <= today }.getOrDefault(false) }
    val previousWeek = completedLogs.count { runCatching { val d = LocalDate.parse(it.date); d >= previousStart && d < recentStart }.getOrDefault(false) }
    val insight = when {
        completedLogs.isEmpty() -> stringResource(R.string.main_insight_no_data)
        weekDone > previousWeek -> stringResource(R.string.main_insight_week_up)
        weekDone < previousWeek -> stringResource(R.string.main_insight_week_down)
        else -> stringResource(R.string.main_insight_week_same)
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.hero).background(Brush.linearGradient(listOf(LocalSparkPalette.current.cardGradientStart, Panel, LocalSparkPalette.current.cardGradientEnd))).padding(SparkDimensions.dp20)) {
                Text("SPARK LEVEL", color = VioletLight, fontWeight = FontWeight.Black, letterSpacing = SparkDimensions.sp2)
                Spacer(Modifier.height(SparkDimensions.dp6))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(stringResource(R.string.main_level, level), color = White, fontSize = SparkDimensions.sp27, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(SparkDimensions.dp10))
                    Text("$xp XP", color = Cyan, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(SparkDimensions.dp12))
                Box(Modifier.fillMaxWidth().height(SparkDimensions.dp9).clip(CircleShape).background(PanelAlt)) {
                    Box(Modifier.fillMaxWidth(animatedXpProgress).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Violet, Cyan))))
                }
                Text(stringResource(R.string.main_xp_to_next, xpInLevel), color = Muted, fontSize = SparkDimensions.sp11, modifier = Modifier.padding(top = SparkDimensions.dp6))
                Text(stringResource(R.string.main_xp_rule), color = Muted, fontSize = SparkDimensions.sp10)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16)) {
                Text(stringResource(R.string.main_challenge_today), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Spacer(Modifier.height(SparkDimensions.dp6))
                Text(if (challengeTarget == 0) stringResource(R.string.main_challenge_start) else stringResource(R.string.main_challenge_target, challengeTarget), color = Muted, fontSize = SparkDimensions.sp12)
                Spacer(Modifier.height(SparkDimensions.dp10))
                LinearProgressIndicator(progress = animatedChallengeProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp8).clip(CircleShape), color = Cyan, trackColor = PanelAlt)
                Text(if (challengeTarget == 0) stringResource(R.string.main_no_scheduled_activity) else stringResource(R.string.main_challenge_progress, challengeDone, challengeTarget), color = Cyan, fontSize = SparkDimensions.sp12, modifier = Modifier.padding(top = SparkDimensions.dp6))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16)) {
                Text(stringResource(R.string.main_weekly_challenge), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Text(stringResource(R.string.main_weekly_target), color = Muted, fontSize = SparkDimensions.sp11)
                Spacer(Modifier.height(SparkDimensions.dp9))
                LinearProgressIndicator(progress = animatedWeeklyProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp8).clip(CircleShape), color = Violet, trackColor = PanelAlt)
                Text(stringResource(R.string.main_weekly_progress, weeklyDone, weeklyTarget), color = Cyan, fontSize = SparkDimensions.sp12, modifier = Modifier.padding(top = SparkDimensions.dp6))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16)) {
                Text(stringResource(R.string.main_achievements), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                milestones.forEach { (required, name) ->
                    val unlocked = totalActivities >= required
                    Row(Modifier.fillMaxWidth().padding(top = SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock, null, tint = if (unlocked) Cyan else Muted)
                        Spacer(Modifier.width(SparkDimensions.dp10))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = if (unlocked) White else Muted, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(R.string.main_required_entries, required), color = Muted, fontSize = SparkDimensions.sp10)
                        }
                        Text(if (unlocked) stringResource(R.string.main_unlocked) else "${totalActivities}/$required", color = if (unlocked) Cyan else Muted, fontSize = SparkDimensions.sp11)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16)) {
                Text(stringResource(R.string.main_smart_insight), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Spacer(Modifier.height(SparkDimensions.dp7))
                Text(insight, color = Muted, fontSize = SparkDimensions.sp13)
                Text(stringResource(R.string.main_insight_basis, weekDone, previousWeek), color = Cyan, fontSize = SparkDimensions.sp10, modifier = Modifier.padding(top = SparkDimensions.dp8))
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)
            ) {
                Text(stringResource(R.string.notification_diagnostics_title), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Text(stringResource(R.string.notification_diagnostics_intro), color = Muted, fontSize = SparkDimensions.sp12)
                Button(onClick = onOpenNotificationDiagnostics, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.open_notification_diagnostics))
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(SparkCorners.card).background(Panel).padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)) {
                Text(stringResource(R.string.main_appearance), color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Text(stringResource(R.string.main_theme), color = Muted, fontSize = SparkDimensions.sp12)
                val themeOptions = listOf(
                    "neon" to stringResource(R.string.theme_neon_purple),
                    "dark" to stringResource(R.string.theme_deep_black),
                    "midnight" to stringResource(R.string.theme_midnight),
                    "neon-blue" to stringResource(R.string.theme_neon_blue),
                    "neon-green" to stringResource(R.string.theme_neon_green),
                    "neon-pink" to stringResource(R.string.theme_neon_pink),
                    "neon-red" to stringResource(R.string.theme_neon_red),
                    "minimal" to stringResource(R.string.theme_minimal),
                    "light" to stringResource(R.string.theme_light)
                )
                themeOptions.chunked(3).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                        group.forEach { (key, label) ->
                            FilterChip(
                                selected = settings.theme == key,
                                onClick = {
                                    val themeAccent = when (key) {
                                        "neon-blue" -> "cyan"
                                        "neon-green" -> "lime"
                                        "neon-pink", "neon-red" -> "pink"
                                        else -> settings.accent
                                    }
                                    onSettingsChange(settings.copy(theme = key, accent = themeAccent))
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                Text(stringResource(R.string.main_accent_color), color = Muted, fontSize = SparkDimensions.sp12)
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                    listOf("violet" to stringResource(R.string.accent_purple), "cyan" to stringResource(R.string.accent_turquoise), "lime" to stringResource(R.string.accent_green), "pink" to stringResource(R.string.accent_pink)).forEach { (key, label) ->
                        FilterChip(selected = settings.accent == key, onClick = { onSettingsChange(settings.copy(accent = key)) }, label = { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.main_reduce_motion), color = White)
                        Text(stringResource(R.string.main_reduce_motion_hint), color = Muted, fontSize = SparkDimensions.sp10)
                    }
                    Switch(checked = settings.reducedMotion, onCheckedChange = { onSettingsChange(settings.copy(reducedMotion = it)) })
                }
            }
        }
    }
    newlyUnlockedMilestone?.let { milestone ->
        SparkCelebrationOverlay(heading = stringResource(R.string.main_new_achievement), title = milestone, onDismiss = { newlyUnlockedMilestone = null })
    }
}

@Composable
private fun HabitEditor(
    initial: HabitEntity?,
    dismiss: () -> Unit,
    save: (String, String, String, String, String) -> Unit
) {
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var note by remember(initial) { mutableStateOf(initial?.note.orEmpty()) }
    val defaultCategory = stringResource(R.string.task_category_default)
    var category by remember(initial, defaultCategory) { mutableStateOf(initial?.category ?: defaultCategory) }
    val days = listOf(
        "MONDAY" to stringResource(R.string.weekday_mon_full), "TUESDAY" to stringResource(R.string.weekday_tue_full), "WEDNESDAY" to stringResource(R.string.weekday_wed_full),
        "THURSDAY" to stringResource(R.string.weekday_thu_full), "FRIDAY" to stringResource(R.string.weekday_fri_full), "SATURDAY" to stringResource(R.string.weekday_sat_full), "SUNDAY" to stringResource(R.string.weekday_sun_full)
    )
    var selectedDays by remember(initial) {
        mutableStateOf(
            initial?.scheduledDays?.split(",")?.map { it.trim().uppercase(Locale.ROOT) }
                ?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        )
    }
    var reminderEnabled by remember(initial) {
        mutableStateOf(initial?.reminderTime?.isNotBlank() == true)
    }
    var selectedTime by remember(initial) {
        mutableStateOf(initial?.reminderTime?.takeIf { it.isNotBlank() })
    }
    val initialTime = remember(initial) {
        runCatching { java.time.LocalTime.parse(initial?.reminderTime.orEmpty()) }
            .getOrNull()
    }
    var draftHour by remember(initial) { mutableIntStateOf(initialTime?.hour ?: 0) }
    var draftMinute by remember(initial) { mutableIntStateOf(initialTime?.minute ?: 0) }
    var showTimePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = dismiss,
        containerColor = Panel,
        title = { Text(if (initial == null) stringResource(R.string.habit_new) else stringResource(R.string.habit_edit), color = White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                OutlinedTextField(title, { title = it; error = null }, label = { Text(stringResource(R.string.habit_name)) }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text(stringResource(R.string.field_category)) }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.habit_description_optional)) }, minLines = 2)

                Text(stringResource(R.string.habit_repeat_days), color = White, fontWeight = FontWeight.SemiBold)
                Text(
                    stringResource(R.string.habit_description_hint),
                    color = Muted, fontSize = SparkDimensions.sp11
                )
                days.chunked(4).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp4)) {
                        group.forEach { (key, label) ->
                            val selected = key in selectedDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedDays = if (selected) selectedDays - key else selectedDays + key
                                    error = null
                                },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.Transparent,
                                    labelColor = Muted,
                                    selectedContainerColor = LocalSparkPalette.current.accent,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                border = BorderStroke(
                                    SparkDimensions.dp1,
                                    if (selected) LocalSparkPalette.current.accent else Muted.copy(alpha = 0.65f)
                                )
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.habit_timed_reminder), color = White)
                        Text(stringResource(R.string.habit_reminder_optional_hint), color = Muted, fontSize = SparkDimensions.sp10)
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = {
                            reminderEnabled = it
                            if (!it) selectedTime = null
                        }
                    )
                }
                if (reminderEnabled) {
                    OutlinedButton(
                        onClick = {
                            val parts = selectedTime?.split(":")
                            draftHour = parts?.getOrNull(0)?.toIntOrNull() ?: 0
                            draftMinute = parts?.getOrNull(1)?.toIntOrNull() ?: 0
                            showTimePicker = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(SparkDimensions.dp1, Muted.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = White)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = LocalSparkPalette.current.secondary)
                        Spacer(Modifier.width(SparkDimensions.dp8))
                        Text(
                            selectedTime ?: stringResource(R.string.habit_choose_time),
                            color = if (selectedTime == null) Muted else White,
                            fontSize = SparkDimensions.sp18,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        Text(stringResource(R.string.action_set), color = LocalSparkPalette.current.secondary, fontSize = SparkDimensions.sp12)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = SparkDimensions.sp12) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) error = context.getString(R.string.habit_title_required)
                else if (selectedDays.isEmpty()) error = context.getString(R.string.habit_repeat_day_required)
                else {
                    save(
                        title, note, category,
                        days.filter { it.first in selectedDays }.joinToString(",") { it.first },
                        if (reminderEnabled) selectedTime.orEmpty() else ""
                    )
                }
            }) { Text(stringResource(R.string.weekly_save), color = Violet) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.weekly_cancel), color = Muted) } }
    )

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = Panel,
            title = { Text(stringResource(R.string.habit_choose_reminder_time), color = White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text(stringResource(R.string.time_hour), color = Muted)
                        Text(stringResource(R.string.time_minute), color = Muted)
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp150),
                        factory = { context ->
                            LinearLayout(context).apply {
                                orientation = LinearLayout.HORIZONTAL
                                gravity = Gravity.CENTER
                                addView(
                                    NumberPicker(context).apply {
                                        minValue = 0
                                        maxValue = 23
                                        wrapSelectorWheel = true
                                        setFormatter { value -> String.format(Locale.ROOT, "%02d", value) }
                                        setOnValueChangedListener { _, _, newValue -> draftHour = newValue }
                                    },
                                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                                )
                                addView(
                                    NumberPicker(context).apply {
                                        minValue = 0
                                        maxValue = 59
                                        wrapSelectorWheel = true
                                        setFormatter { value -> String.format(Locale.ROOT, "%02d", value) }
                                        setOnValueChangedListener { _, _, newValue -> draftMinute = newValue }
                                    },
                                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
                                )
                            }
                        },
                        update = { wheels ->
                            val hourWheel = wheels.getChildAt(0) as NumberPicker
                            val minuteWheel = wheels.getChildAt(1) as NumberPicker
                            if (hourWheel.value != draftHour) hourWheel.value = draftHour
                            if (minuteWheel.value != draftMinute) minuteWheel.value = draftMinute
                        }
                    )
                    Text(
                        String.format(Locale.ROOT, "%02d:%02d", draftHour, draftMinute),
                        modifier = Modifier.fillMaxWidth(),
                        color = LocalSparkPalette.current.secondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        fontSize = SparkDimensions.sp22,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedTime = String.format(Locale.ROOT, "%02d:%02d", draftHour, draftMinute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.action_confirm), color = LocalSparkPalette.current.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.weekly_cancel), color = Muted) }
            }
        )
    }
}
