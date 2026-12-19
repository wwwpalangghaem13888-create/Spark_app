package com.spark.habittracker

import com.spark.habittracker.ui.theme.SparkDimensions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun BackupScreen(db: SparkDatabase, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(context.getString(R.string.backup_intro_status)) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) scope.launch {
            status = try {
                SparkBackupManager.export(context, db, uri)
                context.getString(R.string.backup_export_success)
            } catch (error: Exception) {
                context.getString(R.string.backup_export_failed, error.message ?: context.getString(R.string.backup_unknown_error))
            }
        }
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) scope.launch {
            status = try {
                val csv = exportTasksCsv(db.taskDao().getAllTasks())
                val output = context.contentResolver.openOutputStream(uri) ?: error("Cannot open CSV destination.")
                output.bufferedWriter(Charsets.UTF_8).use { it.write(csv) }
                context.getString(R.string.backup_csv_export_success)
            } catch (error: Exception) {
                context.getString(R.string.backup_csv_export_failed, error.message ?: context.getString(R.string.backup_unknown_error))
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            status = try {
                val count = SparkBackupManager.import(context, db, uri)
                db.productivityDao().getEnabledReminders()
                    .forEach { ReminderScheduler.schedule(context, it) }
                context.requestReminderAccessIfPossible()
                SparkWidgetProvider.refreshAll(context)
                context.getString(R.string.backup_import_success, count)
            } catch (error: Exception) {
                context.getString(R.string.backup_import_failed, error.message ?: context.getString(R.string.backup_invalid_file))
            }
        }
    }

    Column(modifier = modifier.fillMaxSize().padding(SparkDimensions.dp18), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp14)) {
        Text(stringResource(R.string.backup_screen_title), style = MaterialTheme.typography.headlineSmall)
        Card {
            Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                Text(stringResource(R.string.backup_local_json_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_local_json_description))
                Button(onClick = { exportLauncher.launch("spark-backup.json") }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.backup_create_button))
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                Text(stringResource(R.string.backup_csv_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_csv_description))
                Button(onClick = { csvLauncher.launch("spark-tasks.csv") }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.backup_csv_button))
                }
            }
        }
        Card {
            Column(Modifier.fillMaxWidth().padding(SparkDimensions.dp16), verticalArrangement = Arrangement.spacedBy(SparkDimensions.dp10)) {
                Text(stringResource(R.string.backup_restore_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_restore_description))
                Button(onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.backup_select_file_button))
                }
            }
        }
        Spacer(Modifier.height(SparkDimensions.dp4))
        Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
