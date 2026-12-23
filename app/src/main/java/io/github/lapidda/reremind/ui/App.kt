package io.github.lapidda.reremind.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.lapidda.reremind.ReRemindApp

private enum class Screen { List, Add, Settings }

@Composable
fun App(app: ReRemindApp) {
    val state by app.store.state.collectAsState()
    // The first start asks for awake and work times, because everything else depends on them.
    var screen by rememberSaveable { mutableStateOf(if (state.onboarded) Screen.List else Screen.Settings) }

    BackHandler(enabled = screen != Screen.List && state.onboarded) { screen = Screen.List }

    when (screen) {
        Screen.List -> ListScreen(
            todos = state.todos,
            onAdd = { screen = Screen.Add },
            onSettings = { screen = Screen.Settings },
            onCheck = { todo, done -> app.nag { if (done) complete(todo.id) else reopen(todo.id) } },
            onDelete = { todo -> app.nag { delete(todo.id) } },
        )
        Screen.Add -> AddScreen(
            settings = state.settings,
            onBack = { screen = Screen.List },
            onSave = { title, deadline ->
                app.nag { add(title, deadline) }
                screen = Screen.List
            },
        )
        Screen.Settings -> SettingsScreen(
            initial = state.settings,
            onBack = if (state.onboarded) ({ screen = Screen.List }) else null,
            onSave = { settings ->
                app.nag { saveSettings(settings) }
                screen = Screen.List
            },
            onTry = { alert -> app.nag { tryOut(alert) } },
        )
    }
}
