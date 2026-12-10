package com.nammagamingtamil.droidlab.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.nammagamingtamil.droidlab.core.model.ThemeMode

private val dark = darkColorScheme(
    primary = Color(0xFF34D399), onPrimary = Color(0xFF06291E),
    secondaryContainer = Color(0xFF19483C), onSecondaryContainer = Color(0xFFBAF7DC),
    background = Color(0xFF101418), surface = Color(0xFF1B222B),
    surfaceVariant = Color(0xFF26313A), onSurfaceVariant = Color(0xFFBBC9CC),
)
private val light = lightColorScheme(
    primary = Color(0xFF006B50), onPrimary = Color.White,
    secondaryContainer = Color(0xFFC6F3DE), onSecondaryContainer = Color(0xFF123C2D),
    background = Color(0xFFF4F7F6), surface = Color.White,
    surfaceVariant = Color(0xFFE2EBE8), onSurfaceVariant = Color(0xFF41544D),
)

@Composable
fun useDarkTheme(mode: ThemeMode) = when (mode) {
    ThemeMode.Dark -> true
    ThemeMode.Light -> false
    ThemeMode.System -> isSystemInDarkTheme()
}

@Composable
fun LabTheme(isDark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isDark) dark else light, content = content)
}
