package com.bapanghosh.horizonplanner.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.bapanghosh.horizonplanner.domain.Horizon

private val Light = lightColorScheme(
    primary = Color(0xFF1B3D9C), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE3FF), onPrimaryContainer = Color(0xFF0A1B4F),
    secondary = Color(0xFF7A5D00), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE08A), onSecondaryContainer = Color(0xFF261A00),
    tertiary = Color(0xFF9C2F63), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E6), onTertiaryContainer = Color(0xFF3E0021),
    background = Color(0xFFF4F6FE), onBackground = Color(0xFF111B33),
    surface = Color(0xFFF4F6FE), onSurface = Color(0xFF111B33),
    surfaceVariant = Color(0xFFE1E6F5), onSurfaceVariant = Color(0xFF424A61),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF9FAFF),
    surfaceContainer = Color(0xFFEEF1FB), surfaceContainerHigh = Color(0xFFE8ECF8),
    surfaceContainerHighest = Color(0xFFE2E7F5),
    outline = Color(0xFF737A90), outlineVariant = Color(0xFFC3C8D8),
    error = Color(0xFFB3261E), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFADC7FF), onPrimary = Color(0xFF0F1E4D),
    primaryContainer = Color(0xFF233A80), onPrimaryContainer = Color(0xFFDCE3FF),
    secondary = Color(0xFFF3D350), onSecondary = Color(0xFF3D2F00),
    secondaryContainer = Color(0xFF594500), onSecondaryContainer = Color(0xFFFFE08A),
    tertiary = Color(0xFFFFB0CF), onTertiary = Color(0xFF5E1137),
    tertiaryContainer = Color(0xFF7D2750), onTertiaryContainer = Color(0xFFFFD8E6),
    background = Color(0xFF0E1530), onBackground = Color(0xFFE3E8FA),
    surface = Color(0xFF0E1530), onSurface = Color(0xFFE3E8FA),
    surfaceVariant = Color(0xFF2A3350), onSurfaceVariant = Color(0xFFC3C8D8),
    surfaceContainerLowest = Color(0xFF0A1026), surfaceContainerLow = Color(0xFF131B3A),
    surfaceContainer = Color(0xFF172042), surfaceContainerHigh = Color(0xFF1D274C),
    surfaceContainerHighest = Color(0xFF243058),
    outline = Color(0xFF8D93A8), outlineVariant = Color(0xFF3E4660),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A), onErrorContainer = Color(0xFFFFDAD6),
)

/** theme: 0 follows the phone, 1 light, 2 dark. */
@Composable
fun HorizonTheme(theme: Int = 0, content: @Composable () -> Unit) {
    val dark = when (theme) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}

data class HorizonColors(val container: Color, val content: Color)

@Composable
fun horizonColors(h: Horizon): HorizonColors {
    val c = MaterialTheme.colorScheme
    return when (h) {
        Horizon.TODAY -> HorizonColors(c.primary, c.onPrimary)
        Horizon.MONTH -> HorizonColors(c.secondaryContainer, c.onSecondaryContainer)
        Horizon.YEAR -> HorizonColors(c.tertiaryContainer, c.onTertiaryContainer)
    }
}
