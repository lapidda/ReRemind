package io.github.lapidda.reremind.ui

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.lapidda.reremind.R
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DEADLINE = DateTimeFormatter.ofPattern("EEE, d. MMM, HH:mm", Locale.GERMAN)

fun LocalDateTime.formatDeadline(): String = format(DEADLINE)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(title: String, onBack: (() -> Unit)?) = TopAppBar(
    title = { Text(title) },
    navigationIcon = {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
        }
    },
)
