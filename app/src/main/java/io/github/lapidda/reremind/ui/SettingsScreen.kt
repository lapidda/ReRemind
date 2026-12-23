package io.github.lapidda.reremind.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.Alert
import io.github.lapidda.reremind.core.FreeTime
import io.github.lapidda.reremind.core.Settings
import kotlinx.serialization.json.Json
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private val SettingsSaver = Saver<Settings, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString(it) },
)

@Composable
fun SettingsScreen(initial: Settings, onBack: (() -> Unit)?, onSave: (Settings) -> Unit, onTry: (Alert) -> Unit) {
    var settings by rememberSaveable(stateSaver = SettingsSaver) { mutableStateOf(initial) }
    val today = remember { LocalDate.now() }
    val freeDays = (0L..6L).count { FreeTime(settings).freeMinutes(today.plusDays(it)) > 0 }

    Scaffold(topBar = { BackBar(stringResource(R.string.settings), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.settings_intro))

            Text(stringResource(R.string.awake_time), style = MaterialTheme.typography.titleMedium)
            TimeRange(settings.awakeStart, settings.awakeEnd) { start, end ->
                settings = settings.copy(awakeStart = start, awakeEnd = end)
            }

            Row(
                Modifier.fillMaxWidth().toggleable(settings.workEnabled, role = Role.Switch) {
                    settings = settings.copy(workEnabled = it)
                },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.work_time), style = MaterialTheme.typography.titleMedium)
                Switch(settings.workEnabled, onCheckedChange = null)
            }
            if (settings.workEnabled) {
                TimeRange(settings.workStart, settings.workEnd) { start, end ->
                    settings = settings.copy(workStart = start, workEnd = end)
                }
                Text(stringResource(R.string.work_days), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (day in DayOfWeek.entries) {
                        val selected = day.value in settings.workDays
                        FilterChip(
                            selected = selected,
                            onClick = {
                                settings = settings.copy(
                                    workDays = if (selected) settings.workDays - day.value else settings.workDays + day.value,
                                )
                            },
                            label = { Text(day.getDisplayName(TextStyle.SHORT_STANDALONE, Locale.GERMAN)) },
                        )
                    }
                }
            }

            if (freeDays < 7) {
                Text(
                    stringResource(if (freeDays == 0) R.string.never_free_time else R.string.no_free_time),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            AlertSettings(settings.alert, onChange = { settings = settings.copy(alert = it) }, onTry = onTry)

            Button(onClick = { onSave(settings) }, enabled = freeDays > 0, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.save))
            }
        }
    }
}

@Composable
private fun TimeRange(start: Int, end: Int, onChange: (Int, Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TimeButton(stringResource(R.string.from), start, Modifier.weight(1f)) { onChange(it, end) }
        val endLabel = stringResource(if (end <= start) R.string.to_next_day else R.string.to)
        TimeButton(endLabel, end, Modifier.weight(1f)) { onChange(start, it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(label: String, minutes: Int, modifier: Modifier, onChange: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = modifier) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("%02d:%02d".format(Locale.GERMAN, minutes / 60, minutes % 60), style = MaterialTheme.typography.titleLarge)
        }
    }
    if (open) {
        val picker = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = { TimePicker(picker) },
            confirmButton = {
                TextButton(onClick = { onChange(picker.hour * 60 + picker.minute); open = false }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
