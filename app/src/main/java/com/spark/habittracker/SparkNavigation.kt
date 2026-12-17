package com.spark.habittracker

enum class SparkSection {
    HABITS,
    GYM,
    SETTINGS
}

/**
 * Primary sections keep the bottom navigation deliberately small.
 * Existing productivity screens remain internal destinations inside Habits.
 */
enum class SparkDestination(
    val route: String,
    val tabIndex: Int,
    val section: SparkSection
) {
    Dashboard("dashboard", 0, SparkSection.HABITS),
    Tasks("tasks", 1, SparkSection.HABITS),
    Calendar("calendar", 2, SparkSection.HABITS),
    Analytics("analytics", 3, SparkSection.HABITS),
    Achievements("achievements", 4, SparkSection.SETTINGS),
    Goals("goals", 5, SparkSection.HABITS),
    Focus("focus", 6, SparkSection.HABITS),
    Backup("backup", 7, SparkSection.SETTINGS),
    Gym("gym", 8, SparkSection.GYM);

    companion object {
        fun fromTab(index: Int): SparkDestination =
            entries.firstOrNull { it.tabIndex == index } ?: Dashboard

        fun fromRoute(route: String): SparkDestination? =
            entries.firstOrNull { it.route == route }

        fun primary(section: SparkSection): SparkDestination = when (section) {
            SparkSection.HABITS -> Dashboard
            SparkSection.GYM -> Gym
            SparkSection.SETTINGS -> Achievements
        }
    }
}
