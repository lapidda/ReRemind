package io.github.lapidda.reremind.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.Todo
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private const val DONE_SHOWN = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    todos: List<Todo>,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
    onCheck: (Todo, Boolean) -> Unit,
    onDelete: (Todo) -> Unit,
) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(10_000)
            value = LocalDateTime.now()
        }
    }
    val (done, notDone) = todos.partition { it.doneAt != null }
    val (overdue, open) = notDone.sortedBy { it.deadline }.partition { it.isOverdue(now) }
    var deleting by remember { mutableStateOf<Todo?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(painterResource(R.drawable.ic_settings), stringResource(R.string.settings))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                // The button hides its text from screen readers, so the icon carries the label.
                icon = { Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add)) },
                text = { Text(stringResource(R.string.add)) },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            PermissionHints()
            if (todos.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.empty_text))
                }
            } else {
                // Extra space at the bottom keeps the last row clear of the add button.
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    section(R.string.overdue, overdue, true, onCheck) { deleting = it }
                    section(R.string.open, open, false, onCheck) { deleting = it }
                    section(R.string.done, done.sortedByDescending { it.doneAt }.take(DONE_SHOWN), false, onCheck) { deleting = it }
                }
            }
        }
    }

    deleting?.let { todo ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_question, todo.title)) },
            text = { Text(stringResource(R.string.delete_text)) },
            confirmButton = {
                TextButton(onClick = { onDelete(todo); deleting = null }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun LazyListScope.section(
    title: Int,
    todos: List<Todo>,
    overdue: Boolean,
    onCheck: (Todo, Boolean) -> Unit,
    onDelete: (Todo) -> Unit,
) {
    if (todos.isEmpty()) return
    item(key = title) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            color = if (overdue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )
    }
    items(todos, key = { it.id }) { TodoRow(it, overdue, onCheck, onDelete) }
}

@Composable
private fun TodoRow(todo: Todo, overdue: Boolean, onCheck: (Todo, Boolean) -> Unit, onDelete: (Todo) -> Unit) {
    val done = todo.doneAt != null
    val colors = if (overdue) {
        CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
    } else {
        CardDefaults.cardColors()
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = done, onCheckedChange = { onCheck(todo, it) })
            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                Text(
                    todo.title,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                Text(
                    stringResource(if (overdue || done) R.string.was_due else R.string.due, todo.deadline.formatDeadline()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            IconButton(onClick = { onDelete(todo) }) {
                Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
            }
        }
    }
}

@Composable
private fun PermissionHints() {
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(true) }
    var canBeExact by remember { mutableStateOf(true) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(RequestPermission()) { canNotify = it }

    LifecycleResumeEffect(Unit) {
        canNotify = NotificationManagerCompat.from(context).areNotificationsEnabled()
        canBeExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        onPauseOrDispose {}
    }
    LaunchedEffect(canNotify) {
        if (!canNotify && !asked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            asked = true
            request.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    if (!canNotify) {
        // Android stops showing its dialog after two refusals, but the settings page always works.
        Hint(R.string.permission_text) { context.openNotificationSettings() }
    }
    if (!canBeExact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Hint(R.string.exact_text) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, "package:${context.packageName}".toUri()),
            )
        }
    }
}

@Composable
private fun Hint(text: Int, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(text), Modifier.weight(1f).padding(vertical = 12.dp))
            TextButton(onClick = onClick) { Text(stringResource(R.string.permission_allow)) }
        }
    }
}

private fun Context.openNotificationSettings() = startActivity(
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
)
