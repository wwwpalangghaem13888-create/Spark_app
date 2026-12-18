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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI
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
                container.database.productivityDao().getEnabledReminders()
                    .forEach { ReminderScheduler.schedule(this@MainActivity, it) }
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
        viewModel.errors.collect { error -> snackbarHostState.showSnackbar(error.userMessage()) }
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
                        Image(painterResource(R.drawable.spark_logo), contentDescription = "لوگوی Spark", modifier = Modifier.size(SparkDimensions.dp38))
                        Column {
                            Text("SPARK", color = VioletLight, fontWeight = FontWeight.Black, letterSpacing = SparkDimensions.sp2)
                            Text(
                                when {
                                    notificationDiagnosticsOpen -> stringResource(R.string.notification_diagnostics_title)
                                    section == SparkSection.GYM -> stringResource(R.string.gym_title)
                                    destination == SparkDestination.Backup -> "پشتیبان‌گیری"
                                    destination == SparkDestination.Achievements -> "تنظیمات و پروفایل"
                                    weeklyPlannerOpen -> "برنامه هفتگی"
                                    destination == SparkDestination.Tasks -> "وظایف"
                                    destination == SparkDestination.Calendar -> "تقویم"
                                    destination == SparkDestination.Analytics -> "آمار و تحلیل"
                                    destination == SparkDestination.Goals -> "اهداف"
                                    destination == SparkDestination.Focus -> "تمرکز"
                                    else -> "عادت‌های روزانه"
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
                            Icon(Icons.Default.MoreVert, contentDescription = "بخش‌های بیشتر", tint = Muted)
                        }
                        DropdownMenu(
                            expanded = quickNavigationExpanded,
                            onDismissRequest = { quickNavigationExpanded = false }
                        ) {
                            DropdownMenuItem(text = { Text("داشبورد عادت‌ها") }, onClick = { navigateTo(SparkDestination.Dashboard) })
                            DropdownMenuItem(text = { Text("وظایف") }, onClick = { navigateTo(SparkDestination.Tasks) })
                            DropdownMenuItem(text = { Text("تقویم") }, onClick = { navigateTo(SparkDestination.Calendar) })
                            DropdownMenuItem(text = { Text("آمار و تحلیل") }, onClick = { navigateTo(SparkDestination.Analytics) })
                            DropdownMenuItem(text = { Text("اهداف") }, onClick = { navigateTo(SparkDestination.Goals) })
                            DropdownMenuItem(text = { Text("تمرکز") }, onClick = { navigateTo(SparkDestination.Focus) })
                            DropdownMenuItem(text = { Text("تنظیمات و پروفایل") }, onClick = { navigateTo(SparkDestination.Achievements) })
                            DropdownMenuItem(text = { Text("پشتیبان‌گیری") }, onClick = { navigateTo(SparkDestination.Backup) })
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
                2 -> { editingTask = TaskEntity(title = "", dueDate = date.toString()); taskEditorOpen = true }
                else -> { editing = null; editorOpen = true }
            }
        }, containerColor = Violet, contentColor = Ink) { Icon(Icons.Default.Add, if (tab == 0) "افزودن عادت" else "افزودن کار") } }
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
                            (fadeIn(tween(SparkMotion.standardMillis, easing = FastOutSlowInEasing)) + slideInHorizontally { it / 14 }) togetherWith
                                (fadeOut(tween(SparkMotion.fastMillis)) + slideOutHorizontally { -it / 18 })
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
                                scheduledHabits, done, progress, streaksByHabit, !motionEnabled, tasks, taskHistory, focusSessions,
                                onNavigate = { navigateTo(it) },
                                onToggle = { h, wasDone -> scope.launch { habitRepository.record(HabitLogEntity(habitId = h.id, date = date.toString(), isCompleted = !wasDone)) } },
                                onEdit = { editing = it; editorOpen = true },
                                onDelete = { h -> scope.launch {
                                    habitRepository.delete(h.id)
                                    db.productivityDao().deleteRemindersForOwner("HABIT", h.id)
                                } }
                            )
                            1 -> if (weeklyPlannerOpen) WeeklyPlanningScreen(weeklyPlanningRepository, tasks) { weeklyPlannerOpen = false } else Column {
                                Button(onClick = { weeklyPlannerOpen = true }, modifier = Modifier.fillMaxWidth().padding(SparkDimensions.dp12)) {
                                    Text("برنامه هفتگی")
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
                                    onDuplicate = { task -> scope.launch { if (viewModel.duplicate(task)) SparkWidgetProvider.refreshAll(context) } },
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
                                scheduledHabits, done, progress, streaksByHabit, settings.reducedMotion, tasks, taskHistory, focusSessions,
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
                category = category.trim().ifBlank { "عمومی" },
                createdAt = editing?.createdAt ?: System.currentTimeMillis(),
                scheduledDays = scheduledDays,
                reminderTime = reminderTime,
                isEnabled = editing?.isEnabled ?: true
            )
            val habitId = habitRepository.save(habit)
            db.productivityDao().deleteRemindersForOwner("HABIT", habitId)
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
                val taskId = viewModel.saveTask(task)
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
private fun Dashboard(habits: List<HabitEntity>, done: Set<Long>, progress: Float, streaks: Map<Long, Int>, reducedMotion: Boolean, tasks: List<TaskEntity>, taskHistory: List<TaskCompletionEntity>, focusSessions: List<FocusSessionEntity>, onNavigate: (SparkDestination) -> Unit, onToggle: (HabitEntity, Boolean) -> Unit, onEdit: (HabitEntity) -> Unit, onDelete: (HabitEntity) -> Unit) {
    val today = LocalDate.now()
    val tasksDueToday = tasks.filter { it.dueDate == today.toString() }
    val completedTasksToday = countUniqueTaskRewards(taskHistory, today) -
        countUniqueTaskRewards(taskHistory, today.minusDays(1))
    val focusMinutesToday = focusSessions.filter { Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() == today }
        .sumOf { it.actualDurationSeconds.coerceAtLeast(0) } / 60
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else SparkMotion.progressMillis, easing = FastOutSlowInEasing),
        label = "daily-progress"
    )
    val percentage = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)
    val completedCount = done.intersect(habits.map { it.id }.toSet()).size
    LazyColumn(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Ink, Panel, Ink))), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Row(Modifier.fillMaxWidth().shadow(SparkElevation.card, SparkCorners.large).clip(RoundedCornerShape(SparkDimensions.dp24)).background(Brush.linearGradient(listOf(LocalSparkPalette.current.cardGradientStart, Panel, LocalSparkPalette.current.cardGradientEnd))).padding(SparkDimensions.dp18), verticalAlignment = Alignment.CenterVertically) {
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
                        Text("$percentage٪", color = White, fontSize = SparkDimensions.sp25, fontWeight = FontWeight.Black)
                        Text("امروز", color = Muted, fontSize = SparkDimensions.sp10)
                    }
                }
                Spacer(Modifier.width(SparkDimensions.dp18))
                Column(Modifier.weight(1f)) {
                    Text("پیشرفت امروز", color = White, fontSize = SparkDimensions.sp18, fontWeight = FontWeight.Bold)
                    Text(if (habits.isEmpty()) "اولین عادتت را اضافه کن." else "$completedCount از ${habits.size} عادت انجام شده", color = Muted, fontSize = SparkDimensions.sp13)
                    Spacer(Modifier.height(SparkDimensions.dp9))
                    Text(if (habits.isNotEmpty() && completedCount == habits.size) "همه کارها انجام شد!" else "قدم‌های کوچک، تغییرهای بزرگ.", color = VioletLight, fontSize = SparkDimensions.sp11)
                }
            }
        }
        item { Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
            Metric("کل عادت‌ها", habits.size.toString(), Modifier.weight(1f))
            Metric("انجام‌شده", completedCount.toString(), Modifier.weight(1f))
            Metric("باقی‌مانده", (habits.size - completedCount).coerceAtLeast(0).toString(), Modifier.weight(1f))
        } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                Metric("کارهای امروز", tasksDueToday.size.toString(), Modifier.weight(1f))
                Metric("تکمیل امروز", completedTasksToday.toString(), Modifier.weight(1f))
                Metric("تمرکز", focusMinutesToday.toString() + " دقیقه", Modifier.weight(1f))
            }
        }
        item { Text("دسترسی سریع", color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard("وظایف", Icons.Default.Checklist, Modifier.weight(1f)) { onNavigate(SparkDestination.Tasks) }
                QuickActionCard("تقویم", Icons.Default.CalendarMonth, Modifier.weight(1f)) { onNavigate(SparkDestination.Calendar) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard("آمار و تحلیل", Icons.Default.Insights, Modifier.weight(1f)) { onNavigate(SparkDestination.Analytics) }
                QuickActionCard("اهداف", Icons.Default.Flag, Modifier.weight(1f)) { onNavigate(SparkDestination.Goals) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                QuickActionCard("تمرکز", Icons.Default.Timer, Modifier.weight(1f)) { onNavigate(SparkDestination.Focus) }
                QuickActionCard("برنامه هفتگی", Icons.Default.CalendarViewWeek, Modifier.weight(1f)) { onNavigate(SparkDestination.Tasks) }
            }
        }
        item { Text("کارهای پیش رو", color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
        if (tasksDueToday.isEmpty()) item { Text("برای امروز کاری زمان‌بندی نشده است.", color = Muted, fontSize = SparkDimensions.sp12) }
        else items(tasksDueToday.take(3), key = { "task-" + it.id }) { task ->
            Row(Modifier.animateItem(
                fadeInSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null,
                placementSpec = if (!reducedMotion) tween(SparkMotion.standardMillis) else null,
                fadeOutSpec = if (!reducedMotion) tween(SparkMotion.fastMillis) else null
            ).fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp14)).background(Panel).padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (task.completed) Icons.Default.CheckCircle else Icons.Default.Circle, null, tint = if (task.completed) Cyan else Muted)
                Text(task.title, color = White, modifier = Modifier.weight(1f).padding(start = SparkDimensions.dp10))
                Text(if (task.completed) "انجام شد" else taskPriorityLabel(task.priority), color = Muted, fontSize = SparkDimensions.sp10)
            }
        }
        item { Text("فهرست امروز", color = White, fontSize = SparkDimensions.sp17, fontWeight = FontWeight.Bold) }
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
    AnimatedContent(
        targetState = value,
        transitionSpec = { if (motionEnabled) fadeIn(tween(SparkMotion.fastMillis)) togetherWith fadeOut(tween(SparkMotion.fastMillis)) else fadeIn(tween(0)) togetherWith fadeOut(tween(0)) },
        label = "metric-value"
    ) { animatedValue ->
    Column(modifier.shadow(SparkElevation.card, SparkCorners.medium).clip(RoundedCornerShape(SparkDimensions.dp16)).background(Panel).animateContentSize().padding(SparkDimensions.dp13), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(animatedValue, color = Cyan, fontSize = SparkDimensions.sp21, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, fontSize = SparkDimensions.sp11)
    }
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
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp26), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(painter = painterResource(R.drawable.spark_empty_state), contentDescription = stringResource(R.string.empty_state_illustration_description), modifier = Modifier.size(SparkDimensions.dp116))
        Text("هنوز عادتی ثبت نشده", color = White, fontWeight = FontWeight.Bold)
        Text("با دکمه + اولین عادتت را بساز.", color = Muted, fontSize = SparkDimensions.sp12)
    }
}

@Composable
private fun HabitCard(h: HabitEntity, completed: Boolean, streak: Int, reducedMotion: Boolean, toggle: () -> Unit, edit: () -> Unit, delete: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val palette = LocalSparkPalette.current
    var menu by remember { mutableStateOf(false) }
    val checkScale by animateFloatAsState(
        targetValue = if (completed && !reducedMotion) 1.12f else 1f,
        animationSpec = tween(if (reducedMotion) 0 else 180, easing = FastOutSlowInEasing),
        label = "habit-check-bounce"
    )
    Row(Modifier.fillMaxWidth().animateContentSize().clip(RoundedCornerShape(SparkDimensions.dp16)).background(Panel).padding(SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(SparkDimensions.dp28).scale(checkScale).clip(CircleShape).background(if (completed) Violet else Color.Transparent).clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); toggle() }, contentAlignment = Alignment.Center) {
            if (completed) Icon(Icons.Default.Check, null, tint = Ink) else Canvas(Modifier.fillMaxSize()) { drawCircle(palette.muted, style = Stroke(SparkDimensions.dp1_5.toPx())) }
        }
        Spacer(Modifier.width(SparkDimensions.dp12))
        Column(Modifier.weight(1f).clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); toggle() }) {
            Text(h.title, color = if (completed) Muted else White, fontWeight = FontWeight.SemiBold, textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None)
            Text(listOf(h.category, h.note, h.reminderTime).filter { it.isNotBlank() }.joinToString(" • "), color = Muted, fontSize = SparkDimensions.sp11, maxLines = 2)
            if (streak > 0) Text("🔥 $streak روز زنجیره", color = Cyan, fontSize = SparkDimensions.sp10)
        }
        Box {
            TextButton(onClick = { menu = true }) { Text("•••", color = Muted) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("ویرایش") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; edit() })
                DropdownMenuItem(text = { Text("حذف") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; delete() })
            }
        }
    }
}

@Composable
private fun History(date: LocalDate, changeDate: (LocalDate) -> Unit, habits: List<HabitEntity>, done: Set<Long>) {
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE، d MMMM", Locale("fa")) }
    Column(Modifier.fillMaxSize().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp8), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { changeDate(date.minusDays(1)) }) { Icon(Icons.Default.ChevronRight, "روز قبل", tint = White) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(date.format(formatter), color = White, fontWeight = FontWeight.Bold); Text(date.toString(), color = Muted, fontSize = SparkDimensions.sp11) }
            IconButton(onClick = { if (date.isBefore(LocalDate.now())) changeDate(date.plusDays(1)) }) { Icon(Icons.Default.ChevronLeft, "روز بعد", tint = if (date.isBefore(LocalDate.now())) White else Muted) }
        }
        Text("${done.size} از ${habits.size} عادت انجام شده", color = Violet, fontWeight = FontWeight.Bold)
        if (habits.isEmpty()) EmptyState() else LazyColumn(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
            items(habits, key = { it.id }) { h ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp14)).background(Panel).padding(SparkDimensions.dp15), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (h.id in done) Icons.Default.CheckCircle else Icons.Default.Circle, null, tint = if (h.id in done) Violet else Muted)
                    Spacer(Modifier.width(SparkDimensions.dp12)); Text(h.title, color = White, modifier = Modifier.weight(1f))
                    Text(if (h.id in done) "انجام شد" else "ثبت نشده", color = Muted, fontSize = SparkDimensions.sp11)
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Text("مرکز تحلیل Spark", color = White, fontSize = SparkDimensions.sp20, fontWeight = FontWeight.Bold)
            Text("گزارش‌ها از سوابق ذخیره‌شده ساخته می‌شوند.", color = Muted, fontSize = SparkDimensions.sp11)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                listOf(7 to "۷ روز", 30 to "۳۰ روز", 90 to "۹۰ روز", 365 to "یک سال").forEach { (days, label) ->
                    FilterChip(selected = periodDays == days, onClick = { periodDays = days }, label = { Text(label) })
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp20)).background(Panel).padding(SparkDimensions.dp18)) {
                Text("پایبندی به عادت‌ها", color = White, fontWeight = FontWeight.Bold)
                Text(if (report.scheduledHabitOpportunities == 0) "دادهٔ کافی وجود ندارد" else (report.habitCompletionRate * 100).roundToInt().toString() + "٪",
                    color = Violet, fontSize = SparkDimensions.sp32, fontWeight = FontWeight.Black)
                Text(report.completedHabits.toString() + " تکمیل از " + report.scheduledHabitOpportunities + " فرصت برنامه‌ریزی‌شده",
                    color = Muted, fontSize = SparkDimensions.sp11)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                MetricCard("کارهای تکمیل‌شده", report.completedTasks.toString(), Modifier.weight(1f))
                MetricCard("زمان تمرکز", (report.focusSeconds / 60).toString() + " دقیقه", Modifier.weight(1f))
                MetricCard("کارهای باز", tasks.count { !it.completed && !it.archived }.toString(), Modifier.weight(1f))
            }
        }
        item {
            Text("روند روزانه", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp16)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp14),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                report.days.takeLast(14).forEach { day ->
                    val total = day.completedHabits + day.completedTasks
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(day.date.dayOfMonth.toString() + "/" + day.date.monthValue, color = Muted, modifier = Modifier.width(SparkDimensions.dp42), fontSize = SparkDimensions.sp10)
                        Box(Modifier.weight(1f).height(SparkDimensions.dp9).clip(CircleShape).background(PanelAlt)) {
                            val ratio = (total / 10f).coerceIn(0f, 1f)
                            Box(Modifier.fillMaxWidth(ratio).fillMaxSize().clip(CircleShape).background(Violet))
                        }
                        Text(total.toString(), color = White, modifier = Modifier.width(SparkDimensions.dp24), fontSize = SparkDimensions.sp10)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16)) {
                Text("جمع‌بندی دوره", color = White, fontWeight = FontWeight.Bold)
                Text("روز پربازده: " + (report.bestDay?.toString() ?: "دادهٔ کافی نیست"), color = Muted, fontSize = SparkDimensions.sp12)
                val bestCategory = report.categoryTaskCounts.maxByOrNull { it.value }
                Text("دستهٔ پرتکرار: " + (bestCategory?.key ?: "دادهٔ کافی نیست"), color = Muted, fontSize = SparkDimensions.sp12)
                val periodSessions = focusSessions.count { session ->
                    session.completed && session.endedAt != null &&
                        Instant.ofEpochMilli(session.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                            .let { it >= report.startDate && it <= report.endDate }
                }
                Text("جلسات تمرکز در این دوره: " + periodSessions, color = Muted, fontSize = SparkDimensions.sp12)
                Text("کارهای فعال: " + tasks.count { !it.completed && !it.archived }, color = Muted, fontSize = SparkDimensions.sp12)
                Text("کارهای تکمیل‌شده در بازه: " + report.completedTasks, color = Muted, fontSize = SparkDimensions.sp12)
                if (report.days.all { it.completedHabits + it.completedTasks == 0 && it.focusSeconds == 0L }) {
                    Text("در این بازه هنوز فعالیتی ثبت نشده است؛ نبود داده با عملکرد صفر یکسان نیست.", color = Violet, fontSize = SparkDimensions.sp11)
                }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(SparkDimensions.dp16)).background(Panel).padding(SparkDimensions.dp14)) {
        Text(title, color = Muted, fontSize = SparkDimensions.sp11)
        Text(value, color = White, fontSize = SparkDimensions.sp19, fontWeight = FontWeight.Bold)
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
    val milestones = listOf(1 to "اولین جرقه", 10 to "ده قدم", 30 to "پیوستگی", 100 to "صد ثبت موفق")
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
        completedLogs.isEmpty() -> "هنوز داده‌ی کافی برای تحلیل وجود ندارد. چند عادت را ثبت کن تا الگوها قابل بررسی شوند."
        weekDone > previousWeek -> "ثبت‌های موفق این هفته نسبت به هفت روز قبل بیشتر بوده است. همین روند را حفظ کن."
        weekDone < previousWeek -> "ثبت‌های موفق این هفته کمتر از هفته‌ی قبل است. هدف روزانه را کوچک‌تر و قابل انجام‌تر کن."
        else -> "فعالیت این هفته تقریباً هم‌سطح هفته‌ی قبل است. تداوم را حفظ کن."
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp22)).background(Brush.linearGradient(listOf(LocalSparkPalette.current.cardGradientStart, Panel, LocalSparkPalette.current.cardGradientEnd))).padding(SparkDimensions.dp20)) {
                Text("SPARK LEVEL", color = VioletLight, fontWeight = FontWeight.Black, letterSpacing = SparkDimensions.sp2)
                Spacer(Modifier.height(SparkDimensions.dp6))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("سطح $level", color = White, fontSize = SparkDimensions.sp27, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(SparkDimensions.dp10))
                    Text("$xp XP", color = Cyan, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(SparkDimensions.dp12))
                Box(Modifier.fillMaxWidth().height(SparkDimensions.dp9).clip(CircleShape).background(PanelAlt)) {
                    Box(Modifier.fillMaxWidth(animatedXpProgress).fillMaxHeight().clip(CircleShape).background(Brush.horizontalGradient(listOf(Violet, Cyan))))
                }
                Text("$xpInLevel از ۱۰۰ XP تا سطح بعدی", color = Muted, fontSize = SparkDimensions.sp11, modifier = Modifier.padding(top = SparkDimensions.dp6))
                Text("هر تکمیل یکتای عادت یا کار در روز = ۱۰ XP. امتیازها از سوابق ذخیره‌شده محاسبه می‌شوند.", color = Muted, fontSize = SparkDimensions.sp10)
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16)) {
                Text("چالش امروز", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Spacer(Modifier.height(SparkDimensions.dp6))
                Text(if (challengeTarget == 0) "برای شروع، یک عادت یا کار ثبت کن." else "تکمیل $challengeTarget فعالیت امروز", color = Muted, fontSize = SparkDimensions.sp12)
                Spacer(Modifier.height(SparkDimensions.dp10))
                LinearProgressIndicator(progress = animatedChallengeProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp8).clip(CircleShape), color = Cyan, trackColor = PanelAlt)
                Text(if (challengeTarget == 0) "بدون فعالیت برنامه‌ریزی‌شده" else "$challengeDone از $challengeTarget", color = Cyan, fontSize = SparkDimensions.sp12, modifier = Modifier.padding(top = SparkDimensions.dp6))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16)) {
                Text("چالش هفتگی", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Text("هدف: ۱۰ تکمیل یکتای عادت یا کار در هفت روز اخیر", color = Muted, fontSize = SparkDimensions.sp11)
                Spacer(Modifier.height(SparkDimensions.dp9))
                LinearProgressIndicator(progress = animatedWeeklyProgress, modifier = Modifier.fillMaxWidth().height(SparkDimensions.dp8).clip(CircleShape), color = Violet, trackColor = PanelAlt)
                Text("$weeklyDone از $weeklyTarget فعالیت", color = Cyan, fontSize = SparkDimensions.sp12, modifier = Modifier.padding(top = SparkDimensions.dp6))
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16)) {
                Text("دستاوردها", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                milestones.forEach { (required, name) ->
                    val unlocked = totalActivities >= required
                    Row(Modifier.fillMaxWidth().padding(top = SparkDimensions.dp12), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock, null, tint = if (unlocked) Cyan else Muted)
                        Spacer(Modifier.width(SparkDimensions.dp10))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = if (unlocked) White else Muted, fontWeight = FontWeight.SemiBold)
                            Text("$required ثبت موفق موردنیاز", color = Muted, fontSize = SparkDimensions.sp10)
                        }
                        Text(if (unlocked) "باز شد" else "${totalActivities}/$required", color = if (unlocked) Cyan else Muted, fontSize = SparkDimensions.sp11)
                    }
                }
            }
        }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16)) {
                Text("بینش هوشمند", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Spacer(Modifier.height(SparkDimensions.dp7))
                Text(insight, color = Muted, fontSize = SparkDimensions.sp13)
                Text("مبنای تحلیل: $weekDone ثبت این هفته، $previousWeek ثبت در هفته‌ی قبل", color = Cyan, fontSize = SparkDimensions.sp10, modifier = Modifier.padding(top = SparkDimensions.dp8))
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16),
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
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(SparkDimensions.dp18)).background(Panel).padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)) {
                Text("ظاهر برنامه", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp17)
                Text("تم", color = Muted, fontSize = SparkDimensions.sp12)
                val themeOptions = listOf(
                    "neon" to "نئون بنفش",
                    "dark" to "مشکی عمیق",
                    "midnight" to "نیمه‌شب",
                    "neon-blue" to "نئون آبی",
                    "neon-green" to "نئون سبز",
                    "neon-pink" to "نئون صورتی",
                    "neon-red" to "نئون قرمز",
                    "minimal" to "مینیمال",
                    "light" to "روشن"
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
                Text("رنگ تأکیدی", color = Muted, fontSize = SparkDimensions.sp12)
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp7)) {
                    listOf("violet" to "بنفش", "cyan" to "فیروزه‌ای", "lime" to "سبز", "pink" to "صورتی").forEach { (key, label) ->
                        FilterChip(selected = settings.accent == key, onClick = { onSettingsChange(settings.copy(accent = key)) }, label = { Text(label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("کاهش انیمیشن‌ها", color = White)
                        Text("برای حرکت کمتر و مصرف پایین‌تر", color = Muted, fontSize = SparkDimensions.sp10)
                    }
                    Switch(checked = settings.reducedMotion, onCheckedChange = { onSettingsChange(settings.copy(reducedMotion = it)) })
                }
            }
        }
    }
    newlyUnlockedMilestone?.let { milestone ->
        SparkCelebrationOverlay(title = milestone, onDismiss = { newlyUnlockedMilestone = null })
    }
}

@Composable
private fun SparkCelebrationOverlay(title: String, onDismiss: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val palette = LocalSparkPalette.current
    val colors = listOf(palette.accent, palette.secondary, palette.success, palette.accentLight)
    LaunchedEffect(title) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(SparkMotion.celebrationMillis, easing = FastOutSlowInEasing))
        delay(700)
        onDismiss()
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            repeat(20) { index ->
                val angle = index * (2.0 * PI / 20.0)
                val distance = size.minDimension * (0.06f + progress.value * 0.38f)
                val point = Offset(center.x + cos(angle).toFloat() * distance, center.y + sin(angle).toFloat() * distance)
                drawCircle(colors[index % colors.size], radius = SparkDimensions.dp4.toPx() * (1f - progress.value * 0.25f), center = point, alpha = 1f - progress.value * 0.35f)
            }
        }
        Column(
            Modifier.padding(SparkDimensions.dp24).shadow(SparkElevation.overlay, SparkCorners.large)
                .clip(SparkCorners.large).background(Panel).padding(SparkDimensions.dp24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)
        ) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Cyan, modifier = Modifier.size(SparkDimensions.dp42))
            Text("دستاورد جدید", color = White, fontWeight = FontWeight.Bold, fontSize = SparkDimensions.sp18)
            Text(title, color = VioletLight, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = onDismiss) { Text("ادامه", color = Cyan) }
        }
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
    var category by remember(initial) { mutableStateOf(initial?.category ?: "عمومی") }
    val days = listOf(
        "MONDAY" to "دوشنبه", "TUESDAY" to "سه‌شنبه", "WEDNESDAY" to "چهارشنبه",
        "THURSDAY" to "پنجشنبه", "FRIDAY" to "جمعه", "SATURDAY" to "شنبه", "SUNDAY" to "یکشنبه"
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

    AlertDialog(
        onDismissRequest = dismiss,
        containerColor = Panel,
        title = { Text(if (initial == null) "عادت جدید" else "ویرایش عادت", color = White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)) {
                OutlinedTextField(title, { title = it; error = null }, label = { Text("نام عادت") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("دسته‌بندی") }, singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("توضیحات (اختیاری)") }, minLines = 2)

                Text("روزهای تکرار عادت", color = White, fontWeight = FontWeight.SemiBold)
                Text(
                    "عادت برای کارهایی است که مرتب انجام می‌دهی. برای خرید یا کار یک‌باره، از بخش «کارها» استفاده کن.",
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
                        Text("یادآوری ساعت‌دار", color = White)
                        Text("اختیاری است؛ اگر ساعت انتخاب نکنی، یادآوری تنظیم نمی‌شود.", color = Muted, fontSize = SparkDimensions.sp10)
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
                            selectedTime ?: "انتخاب ساعت",
                            color = if (selectedTime == null) Muted else White,
                            fontSize = SparkDimensions.sp18,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.weight(1f))
                        Text("تنظیم", color = LocalSparkPalette.current.secondary, fontSize = SparkDimensions.sp12)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, fontSize = SparkDimensions.sp12) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (title.isBlank()) error = "عنوان نمی‌تواند خالی باشد."
                else if (selectedDays.isEmpty()) error = "حداقل یک روز برای تکرار عادت انتخاب کن."
                else {
                    save(
                        title, note, category,
                        days.filter { it.first in selectedDays }.joinToString(",") { it.first },
                        if (reminderEnabled) selectedTime.orEmpty() else ""
                    )
                }
            }) { Text("ذخیره", color = Violet) }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("انصراف", color = Muted) } }
    )

    if (showTimePicker) {
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = Panel,
            title = { Text("انتخاب ساعت یادآوری", color = White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Text("ساعت", color = Muted)
                        Text("دقیقه", color = Muted)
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
                }) { Text("تأیید", color = LocalSparkPalette.current.secondary) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("انصراف", color = Muted) }
            }
        )
    }
}
