package com.spark.habittracker

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val WidgetBackground = ColorProvider(Color(0xFF171127))
private val WidgetForeground = ColorProvider(Color(0xFFF8F5FF))
private val WidgetAccent = ColorProvider(Color(0xFFD6B8FF))
private val WidgetMuted = ColorProvider(Color(0xFFB7AFC8))

class SparkTasksGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val tasks = withContext(Dispatchers.IO) {
            val db = SparkDatabaseFactory.create(context)
            try { db.taskDao().getWidgetTasks().take(4) } finally { db.close() }
        }
        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize().background(WidgetBackground)
                    .padding(12.dp).clickable(actionStartActivity<MainActivity>())
            ) {
                Text(context.getString(R.string.widget_title), style = TextStyle(
                    color = WidgetAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold
                ))
                Spacer(GlanceModifier.height(8.dp))
                if (tasks.isEmpty()) {
                    Text(context.getString(R.string.widget_empty_tasks), style = TextStyle(color = WidgetMuted, fontSize = 13.sp))
                } else {
                    tasks.forEach { task ->
                        Text("• " + task.title, style = TextStyle(color = WidgetForeground, fontSize = 13.sp))
                        Spacer(GlanceModifier.height(5.dp))
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(context.getString(R.string.widget_open_app), style = TextStyle(color = WidgetAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

class SparkHabitsGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now()
        val snapshot = withContext(Dispatchers.IO) {
            val db = SparkDatabaseFactory.create(context)
            try {
                val habits = db.habitDao().getAllHabits().filter { it.isScheduledOn(today) }.take(5)
                val completed = db.habitDao().getAllLogs()
                    .filter { it.date == today.toString() && it.isCompleted }
                    .map { it.habitId }.toSet()
                habits.map { it.title to (it.id in completed) }
            } finally { db.close() }
        }
        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize().background(WidgetBackground)
                    .padding(12.dp).clickable(actionStartActivity<MainActivity>())
            ) {
                Text(context.getString(R.string.widget_habits_title), style = TextStyle(
                    color = WidgetAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold
                ))
                Spacer(GlanceModifier.height(8.dp))
                if (snapshot.isEmpty()) {
                    Text(context.getString(R.string.widget_empty_habits), style = TextStyle(color = WidgetMuted, fontSize = 13.sp))
                } else {
                    snapshot.forEach { (title, completed) ->
                        Text((if (completed) "✓ " else "○ ") + title, style = TextStyle(
                            color = if (completed) WidgetAccent else WidgetForeground, fontSize = 13.sp
                        ))
                        Spacer(GlanceModifier.height(5.dp))
                    }
                }
                Spacer(GlanceModifier.height(4.dp))
                Text(context.getString(R.string.widget_open_app), style = TextStyle(color = WidgetAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            }
        }
    }
}

class SparkTasksGlanceReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SparkTasksGlanceWidget()
}

class SparkHabitsGlanceReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SparkHabitsGlanceWidget()
}

internal suspend fun refreshSparkGlanceWidgets(context: Context) {
    SparkTasksGlanceWidget().updateAll(context)
    SparkHabitsGlanceWidget().updateAll(context)
}
