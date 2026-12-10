package com.notnamedfrank.iptv.ui

import android.text.format.DateFormat
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import java.util.Date

val Accent = Color(0xFFFFD54F)
val Muted = Color(0xFFA0A6B0)

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF1A1400),
    secondary = Accent,
    onSecondary = Color(0xFF1A1400),
    secondaryContainer = Color(0xFF3A3420),
    onSecondaryContainer = Accent,
    background = Color(0xFF121418),
    onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF121418),
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF262A32),
    onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFF1B1E24),
    surfaceContainerLow = Color(0xFF1B1E24),
    surfaceContainerHigh = Color(0xFF22262D),
    outlineVariant = Color(0xFF2E333B),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}

/** Formats times using the phone's 12/24-hour setting. */
@Composable
fun rememberTimeFormatter(): (Long) -> String {
    val context = LocalContext.current
    return remember(context) {
        val f = DateFormat.getTimeFormat(context)
        val fn: (Long) -> String = { ms -> f.format(Date(ms)) }
        fn
    }
}
