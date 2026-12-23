package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun NotificationTroubleshootingScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val notificationPermissionGranted = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    val notificationsEnabled = notificationPermissionGranted &&
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    var selectedDeliveryMode by remember { mutableStateOf(ReminderScheduler.deliveryMode(context)) }
    val reminderChannelEnabled = ReminderScheduler.isReminderChannelEnabled(context, selectedDeliveryMode)
    val exactAlarmsEnabled = ReminderScheduler.canScheduleExactAlarms(context)
    val powerManager = context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager
    val batteryUnrestricted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
        powerManager.isIgnoringBatteryOptimizations(context.packageName)
    val batteryGuide = when (Build.MANUFACTURER.lowercase(Locale.ROOT)) {
        "xiaomi", "redmi", "poco" -> R.string.battery_guide_xiaomi
        "samsung" -> R.string.battery_guide_samsung
        "huawei", "honor" -> R.string.battery_guide_huawei
        else -> R.string.battery_guide_generic
    }
    var testResult by remember { mutableStateOf<Int?>(null) }
    var refreshed by remember { mutableStateOf(false) }
    val diagnosticSnapshot = remember(refreshed) { ReminderDiagnosticsStore.snapshot(context) }
    fun formattedTime(value: Long): String = DateFormat.getDateTimeInstance().format(Date(value))

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(SparkDimensions.dp16),
        verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp12)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.diagnostics_back))
            }
            Text(
                stringResource(R.string.notification_diagnostics_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        Text(stringResource(R.string.notification_diagnostics_intro), style = MaterialTheme.typography.bodyMedium)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                Modifier.fillMaxWidth().padding(SparkDimensions.dp16),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)
            ) {
                Text(stringResource(R.string.reminder_delivery_mode_title), fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.reminder_delivery_mode_description), style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                    FilterChip(
                        selected = selectedDeliveryMode == ReminderDeliveryMode.NOTIFICATION,
                        onClick = {
                            selectedDeliveryMode = ReminderDeliveryMode.NOTIFICATION
                            ReminderScheduler.setDeliveryMode(context, selectedDeliveryMode)
                        },
                        label = { Text(stringResource(R.string.reminder_mode_notification)) }
                    )
                    FilterChip(
                        selected = selectedDeliveryMode == ReminderDeliveryMode.ALERT,
                        onClick = {
                            selectedDeliveryMode = ReminderDeliveryMode.ALERT
                            ReminderScheduler.setDeliveryMode(context, selectedDeliveryMode)
                        },
                        label = { Text(stringResource(R.string.reminder_mode_alert)) }
                    )
                }
            }
        }
        NotificationStatusCard(
            stringResource(R.string.notification_status_label),
            stringResource(if (notificationsEnabled) R.string.status_enabled else R.string.status_disabled),
            notificationsEnabled
        )
        NotificationStatusCard(
            stringResource(R.string.reminder_channel_status_label),
            stringResource(if (reminderChannelEnabled) R.string.status_enabled else R.string.status_disabled),
            reminderChannelEnabled
        )
        NotificationStatusCard(
            stringResource(R.string.exact_alarm_status_label),
            stringResource(
                when {
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> R.string.exact_alarm_not_required
                    exactAlarmsEnabled -> R.string.status_enabled
                    else -> R.string.status_disabled
                }
            ),
            exactAlarmsEnabled
        )
        NotificationStatusCard(
            stringResource(R.string.battery_status_label),
            stringResource(if (batteryUnrestricted) R.string.battery_status_unrestricted else R.string.battery_status_optimized),
            batteryUnrestricted
        )
        Button(onClick = { context.requestReminderAccessIfPossible() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.request_reminder_access))
        }
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.open_notification_settings)) }
        OutlinedButton(
            onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .putExtra(
                            Settings.EXTRA_CHANNEL_ID,
                            if (selectedDeliveryMode == ReminderDeliveryMode.ALERT) ReminderScheduler.ALERT_CHANNEL_ID
                            else ReminderScheduler.CHANNEL_ID
                        )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.open_reminder_channel_settings)) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAlarmsEnabled) {
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            android.net.Uri.parse("package:" + context.packageName)
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.open_exact_alarm_settings)) }
        }
        OutlinedButton(
            onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.open_battery_settings)) }
        Button(
            onClick = {
                testResult = if (ReminderScheduler.showTestNotification(context, selectedDeliveryMode)) {
                    R.string.test_notification_sent
                } else {
                    R.string.test_notification_blocked
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.send_test_notification)) }
        testResult?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.primary) }
        OutlinedButton(
            onClick = {
                ReminderScheduler.scheduleTestNotification(context, mode = selectedDeliveryMode)
                testResult = R.string.test_notification_scheduled
                refreshed = !refreshed
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.schedule_test_notification)) }
        OutlinedButton(onClick = { refreshed = !refreshed }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.refresh_status))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
                Modifier.fillMaxWidth().padding(SparkDimensions.dp16),
                verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)
            ) {
                Text(stringResource(R.string.reminder_diagnostic_history_title), fontWeight = FontWeight.Bold)
                Text(
                    stringResource(
                        R.string.reminder_diagnostic_scheduled,
                        if (diagnosticSnapshot.scheduledAt > 0L) formattedTime(diagnosticSnapshot.scheduledAt)
                        else stringResource(R.string.reminder_diagnostic_no_schedule)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(
                        R.string.reminder_diagnostic_trigger,
                        if (diagnosticSnapshot.scheduledTriggerAt > 0L) formattedTime(diagnosticSnapshot.scheduledTriggerAt)
                        else stringResource(R.string.reminder_diagnostic_unknown)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(
                        R.string.reminder_diagnostic_precision,
                        when (diagnosticSnapshot.precision) {
                            "EXACT" -> stringResource(R.string.reminder_diagnostic_exact)
                            "INEXACT_FALLBACK" -> stringResource(R.string.reminder_diagnostic_inexact)
                            else -> stringResource(R.string.reminder_diagnostic_unknown)
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    stringResource(
                        R.string.reminder_diagnostic_delivered,
                        if (diagnosticSnapshot.deliveredAt > 0L) formattedTime(diagnosticSnapshot.deliveredAt)
                        else stringResource(R.string.reminder_diagnostic_no_delivery)
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
                diagnosticSnapshot.deliveryExpectedTriggerAt?.let { expected ->
                    Text(
                        stringResource(R.string.reminder_diagnostic_delivery_expected, formattedTime(expected)),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                diagnosticSnapshot.deliveryDelayMillis?.let { delay ->
                    Text(
                        stringResource(R.string.reminder_diagnostic_delay, delay / 1000L),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                diagnosticSnapshot.notificationPosted?.let { posted ->
                    Text(
                        stringResource(
                            if (posted) R.string.reminder_diagnostic_notification_posted
                            else R.string.reminder_diagnostic_notification_blocked
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp8)) {
                Text(stringResource(R.string.battery_guide_title), fontWeight = FontWeight.Bold)
                Text(stringResource(batteryGuide), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(Modifier.height(SparkDimensions.dp8))
    }
}

@Composable
private fun NotificationStatusCard(label: String, status: String, enabled: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(
            Modifier.fillMaxWidth().padding(SparkDimensions.dp14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                status,
                color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
