package io.github.lapidda.reremind.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.lapidda.reremind.R
import io.github.lapidda.reremind.core.DeadlineSuggester
import io.github.lapidda.reremind.core.Settings
import java.time.LocalDateTime

/** There is no way to save without picking one of the suggested deadlines. */
@Composable
fun AddScreen(settings: Settings, onBack: () -> Unit, onSave: (String, LocalDateTime) -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    val suggestions = remember(title, settings) { DeadlineSuggester(settings).suggest(title, LocalDateTime.now()) }
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }

    Scaffold(topBar = { BackBar(stringResource(R.string.add), onBack) }) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text(stringResource(R.string.title_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions { focusManager.clearFocus() },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            if (title.isNotBlank()) {
                Text(stringResource(R.string.pick_deadline), style = MaterialTheme.typography.titleMedium)
                for (suggestion in suggestions) {
                    Card(onClick = { onSave(title.trim(), suggestion.at) }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(suggestion.label, style = MaterialTheme.typography.titleMedium)
                            Text(suggestion.at.formatDeadline(), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
