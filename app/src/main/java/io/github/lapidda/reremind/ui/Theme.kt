package io.github.lapidda.reremind.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFFB3261E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDAD4),
    onPrimaryContainer = Color(0xFF410001),
    secondaryContainer = Color(0xFFFFDAD4),
    onSecondaryContainer = Color(0xFF410001),
    background = Color(0xFFFFF8F6),
    surface = Color(0xFFFFF8F6),
    surfaceContainer = Color(0xFFFCEAE6),
    surfaceContainerLow = Color(0xFFFFF0ED),
    surfaceContainerHigh = Color(0xFFF7E4E0),
    surfaceContainerHighest = Color(0xFFF1DFDA),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB4A5),
    onPrimary = Color(0xFF690003),
    primaryContainer = Color(0xFF8F1510),
    onPrimaryContainer = Color(0xFFFFDAD4),
    secondaryContainer = Color(0xFF5D3F3A),
    onSecondaryContainer = Color(0xFFFFDAD4),
    background = Color(0xFF1A110F),
    surface = Color(0xFF1A110F),
    surfaceContainer = Color(0xFF271D1B),
    surfaceContainerLow = Color(0xFF231917),
    surfaceContainerHigh = Color(0xFF322825),
    surfaceContainerHighest = Color(0xFF3D3230),
)

@Composable
fun ReRemindTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
