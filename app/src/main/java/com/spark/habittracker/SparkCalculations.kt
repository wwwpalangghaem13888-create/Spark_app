package com.spark.habittracker

/**
 * Pure domain calculations shared by the UI and unit tests.
 * Completion rates are bounded so corrupt or stale counts cannot render invalid percentages.
 */
internal fun calculateCompletionRate(completedCount: Int, totalCount: Int): Float {
    if (totalCount <= 0) return 0f
    return completedCount.coerceIn(0, totalCount).toFloat() / totalCount.toFloat()
}

/** Ten experience points are awarded for each currently completed habit-day record. */
internal fun calculateExperience(completedLogCount: Int): Int =
    completedLogCount.coerceAtLeast(0) * 10

/** The first level starts at one and advances once per 100 XP. */
internal fun calculateLevel(experience: Int): Int =
    experience.coerceAtLeast(0) / 100 + 1

/** Only completed habit logs through the current local date earn XP. */
internal fun completedHabitLogsThroughDate(
    logs: List<HabitLogEntity>,
    throughDate: java.time.LocalDate
): List<HabitLogEntity> = logs.filter { log ->
    log.isCompleted && runCatching {
        !java.time.LocalDate.parse(log.date).isAfter(throughDate)
    }.getOrDefault(false)
}


/**
 * Returns whether a habit is scheduled for a given local date.
 * Day names are normalized defensively because backups and older records may contain spaces.
 */
internal fun HabitEntity.isScheduledOn(
    date: java.time.LocalDate,
    zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
): Boolean {
    if (!isEnabled) return false
    val createdOn = java.time.Instant.ofEpochMilli(createdAt).atZone(zoneId).toLocalDate()
    if (date.isBefore(createdOn)) return false
    val normalizedDays = scheduledDays.split(",")
        .map { it.trim().uppercase(java.util.Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    return date.dayOfWeek.name in normalizedDays
}

/**
 * Counts consecutive scheduled days completed by a habit.
 * Unscheduled days do not break a streak; a missed scheduled day does.
 * Dates are compared as local calendar dates, never as elapsed 24-hour blocks.
 */
internal fun calculateHabitStreak(
    habit: HabitEntity,
    completedDates: Set<java.time.LocalDate>,
    today: java.time.LocalDate,
    zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
): Int {
    val createdOn = java.time.Instant.ofEpochMilli(habit.createdAt).atZone(zoneId).toLocalDate()
    val scheduledDays = habit.scheduledDays.split(",")
        .map { it.trim().uppercase(java.util.Locale.ROOT) }
        .filter { it.isNotEmpty() }
        .toSet()
    var cursor = today
    if (cursor.dayOfWeek.name in scheduledDays && cursor !in completedDates) {
        cursor = cursor.minusDays(1)
    }
    var streak = 0
    while (!cursor.isBefore(createdOn)) {
        if (cursor.dayOfWeek.name in scheduledDays) {
            if (cursor !in completedDates) break
            streak++
        }
        cursor = cursor.minusDays(1)
    }
    return streak
}

/**
 * Finds the most common local completion hour over the trailing 14 calendar days.
 * Returns null until enough timestamped completions exist; this is a descriptive
 * pattern, not a causal or guaranteed productivity recommendation.
 */
internal fun bestProductivityHour(
    habitLogs: List<HabitLogEntity>,
    taskHistory: List<TaskCompletionEntity>,
    nowMillis: Long,
    zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    minimumSamples: Int = 5
): Int? {
    require(minimumSamples > 0)
    val today = java.time.Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
    val start = today.minusDays(13)
    val timestamps = buildList {
        habitLogs.asSequence().filter { it.isCompleted }.forEach { log ->
            val day = runCatching { java.time.LocalDate.parse(log.date) }.getOrNull()
            if (day != null && day in start..today && log.completionTimestamp in 1L..nowMillis) {
                add(log.completionTimestamp)
            }
        }
        taskHistory.asSequence().filter { it.completed }.forEach { event ->
            val day = runCatching { java.time.LocalDate.parse(event.activityDate) }.getOrNull()
            if (day != null && day in start..today && event.completedAt in 1L..nowMillis) {
                add(event.completedAt)
            }
        }
    }
    if (timestamps.size < minimumSamples) return null
    val counts = timestamps.groupingBy { java.time.Instant.ofEpochMilli(it).atZone(zoneId).hour }.eachCount()
    val maximum = counts.values.maxOrNull() ?: return null
    return counts.filterValues { it == maximum }.keys.minOrNull()
}

internal fun isHabitStreakAtRisk(
    habit: HabitEntity,
    completedToday: Boolean,
    currentStreak: Int,
    today: java.time.LocalDate,
    zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault()
): Boolean = habit.isScheduledOn(today, zoneId) && !completedToday && currentStreak > 0
