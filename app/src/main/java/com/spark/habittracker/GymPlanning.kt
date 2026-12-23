package com.spark.habittracker

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.spark.habittracker.ui.theme.SparkCorners
import com.spark.habittracker.ui.theme.SparkDimensions

enum class GymLoadRecommendation {
    INCREASE, DELOAD, HOLD
}

/**
 * Conservative, advisory-only progression rule based on the most recent completed session.
 * No recommendation is made from warm-up sets, fewer than two working sets, or missing RPE data.
 */
fun gymLoadRecommendation(previousSessionSets: List<GymSetEntity>): GymLoadRecommendation {
    val working = previousSessionSets.filterNot { it.isWarmup || it.setType == GYM_SET_TYPE_CARDIO }
    if (working.size < 2) return GymLoadRecommendation.HOLD
    val effort = working.mapNotNull { it.rpe }
    if (effort.size != working.size) return GymLoadRecommendation.HOLD
    val averageRpe = effort.average()
    return when {
        averageRpe >= 9.0 -> GymLoadRecommendation.DELOAD
        averageRpe <= 8.0 && working.all { it.reps >= 10 } -> GymLoadRecommendation.INCREASE
        else -> GymLoadRecommendation.HOLD
    }
}

@Composable
fun GymWeeklyCalendar(workouts: List<GymWorkoutEntity>) {
    val days = listOf("SATURDAY", "SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY")
    val today = remember {
        when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
            java.util.Calendar.SATURDAY -> "SATURDAY"
            java.util.Calendar.SUNDAY -> "SUNDAY"
            java.util.Calendar.MONDAY -> "MONDAY"
            java.util.Calendar.TUESDAY -> "TUESDAY"
            java.util.Calendar.WEDNESDAY -> "WEDNESDAY"
            java.util.Calendar.THURSDAY -> "THURSDAY"
            else -> "FRIDAY"
        }
    }
    var selectedDay by rememberSaveable { mutableStateOf(today) }
    val selectedWorkouts = remember(workouts, selectedDay) {
        workouts.filter { it.dayOfWeek == selectedDay }.sortedBy { it.position }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = SparkCorners.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(SparkDimensions.dp14),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp9)
        ) {
            Text(
                stringResource(R.string.gym_calendar_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp5)
            ) {
                days.forEach { day ->
                    val label = when (day) {
                        "SATURDAY" -> stringResource(R.string.gym_day_saturday)
                        "SUNDAY" -> stringResource(R.string.gym_day_sunday)
                        "MONDAY" -> stringResource(R.string.gym_day_monday)
                        "TUESDAY" -> stringResource(R.string.gym_day_tuesday)
                        "WEDNESDAY" -> stringResource(R.string.gym_day_wednesday)
                        "THURSDAY" -> stringResource(R.string.gym_day_thursday)
                        else -> stringResource(R.string.gym_day_friday)
                    }
                    FilterChip(
                        selected = selectedDay == day,
                        onClick = { selectedDay = day },
                        label = { Text(label) }
                    )
                }
            }
            if (selectedWorkouts.isEmpty()) {
                Text(
                    stringResource(R.string.gym_calendar_rest_day),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                selectedWorkouts.forEach { workout ->
                    Text(
                        workout.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
fun GymLoadRecommendationCard(recommendation: GymLoadRecommendation) {
    val (title, body) = when (recommendation) {
        GymLoadRecommendation.INCREASE -> stringResource(R.string.gym_recommend_increase_title) to
            stringResource(R.string.gym_recommend_increase_body)
        GymLoadRecommendation.DELOAD -> stringResource(R.string.gym_recommend_deload_title) to
            stringResource(R.string.gym_recommend_deload_body)
        GymLoadRecommendation.HOLD -> stringResource(R.string.gym_recommend_hold_title) to
            stringResource(R.string.gym_recommend_hold_body)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = SparkCorners.card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(SparkDimensions.dp12),
            verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp4)
        ) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
