package io.github.lapidda.reremind.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.Alert
import io.github.lapidda.reremind.core.Sound
import io.github.lapidda.reremind.core.Vibration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val DEFAULT_TONE: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

private val Vibration.label
    get() = when (this) {
        Vibration.OFF -> R.string.vibration_off
        Vibration.NORMAL -> R.string.vibration_normal
        Vibration.STRONG -> R.string.vibration_strong
    }

@Composable
fun AlertSettings(alert: Alert, onChange: (Alert) -> Unit, onTry: (Alert) -> Unit) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(StartActivityForResult()) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uri = IntentCompat.getParcelableExtra(data, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        onChange(alert.copy(sound = Sound.TONE, tone = uri?.takeIf { it != DEFAULT_TONE }?.toString()))
    }
    val defaultName = stringResource(R.string.sound_default)
    val toneName by produceState(defaultName, alert.tone) {
        value = alert.tone?.let { tone -> withContext(Dispatchers.IO) { context.toneName(tone) } } ?: defaultName
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.alert), style = MaterialTheme.typography.titleLarge)

        Text(stringResource(R.string.vibration), style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Vibration.entries.forEachIndexed { index, vibration ->
                SegmentedButton(
                    selected = alert.vibration == vibration,
                    onClick = { onChange(alert.copy(vibration = vibration)) },
                    shape = SegmentedButtonDefaults.itemShape(index, Vibration.entries.size),
                ) { Text(stringResource(vibration.label)) }
            }
        }

        Text(stringResource(R.string.sound), style = MaterialTheme.typography.titleMedium)
        Column(Modifier.selectableGroup()) {
            Choice(R.string.sound_none, null, alert.sound == Sound.NONE) { onChange(alert.copy(sound = Sound.NONE)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Choice(R.string.sound_tone, toneName, alert.sound == Sound.TONE, Modifier.weight(1f)) {
                    onChange(alert.copy(sound = Sound.TONE))
                }
                TextButton(onClick = {
                    try {
                        picker.launch(pickerIntent(alert.tone))
                    } catch (_: ActivityNotFoundException) {
                        // This phone has no ringtone picker, so the current tone stays.
                    }
                }) { Text(stringResource(R.string.change)) }
            }
            Choice(R.string.sound_speech, stringResource(R.string.sound_speech_text), alert.sound == Sound.SPEECH) {
                onChange(alert.copy(sound = Sound.SPEECH))
            }
        }

        Row(
            Modifier.fillMaxWidth().toggleable(alert.insistent, role = Role.Switch) {
                onChange(alert.copy(insistent = it))
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.insistent), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.insistent_text), style = MaterialTheme.typography.bodySmall)
            }
            Switch(alert.insistent, onCheckedChange = null)
        }

        OutlinedButton(onClick = { onTry(alert) }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.try_out))
        }
    }
}

@Composable
private fun Choice(title: Int, detail: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun pickerIntent(tone: String?) = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
    .putExtra(RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI, DEFAULT_TONE)
    .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, tone?.toUri() ?: DEFAULT_TONE)

private fun Context.toneName(tone: String): String? = RingtoneManager.getRingtone(this, tone.toUri())?.getTitle(this)
