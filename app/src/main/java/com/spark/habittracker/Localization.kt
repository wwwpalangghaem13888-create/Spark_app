package com.spark.habittracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ReminderModeSelector(
    mode: String,
    hasReminderTime: Boolean,
    onModeChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            "روش یادآوری",
            color = if (hasReminderTime) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == "NOTIFICATION",
                enabled = hasReminderTime,
                onClick = { onModeChange("NOTIFICATION") },
                label = { Text("اعلان") }
            )
            FilterChip(
                selected = mode == "ALARM",
                enabled = hasReminderTime,
                onClick = { onModeChange("ALARM") },
                label = { Text("هشدار") }
            )
        }
        if (!hasReminderTime) {
            Text(
                "برای انتخاب روش یادآوری، ابتدا ساعت را وارد کن.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}
