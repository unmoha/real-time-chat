package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val ConnectlyDarkColors = darkColorScheme(
    primary = SignalTeal60,
    onPrimary = ObsidianBg,
    primaryContainer = SignalTealContainerDark,
    onPrimaryContainer = SignalTeal80,
    secondary = SignalIndigo60,
    onSecondary = Color.White,
    secondaryContainer = SignalIndigoContainerDark,
    onSecondaryContainer = SignalIndigo80,
    tertiary = SignalAmber80,
    onTertiary = ObsidianBg,
    tertiaryContainer = SignalAmberContainerDark,
    onTertiaryContainer = SignalAmber80,
    error = SignalRoseDark,
    onError = Color(0xFF4C0519),
    errorContainer = SignalRoseContainerDark,
    onErrorContainer = Color(0xFFFECDD3),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = Color(0xFF070C16),
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF243554),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
)

private val ConnectlyLightColors = lightColorScheme(
    primary = SignalTeal40,
    onPrimary = Color.White,
    primaryContainer = SignalTealContainerLight,
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = SignalIndigo40,
    onSecondary = Color.White,
    secondaryContainer = SignalIndigoContainerLight,
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = SignalAmber40,
    onTertiary = Color.White,
    tertiaryContainer = SignalAmberContainerLight,
    onTertiaryContainer = Color(0xFF451A03),
    error = SignalRose,
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337),
    background = PorcelainBg,
    onBackground = PorcelainTextPrimary,
    surface = PorcelainSurface,
    onSurface = PorcelainTextPrimary,
    surfaceVariant = PorcelainSurfaceHigh,
    onSurfaceVariant = PorcelainTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAFBFD),
    surfaceContainer = PorcelainSurfaceHigh,
    surfaceContainerHigh = PorcelainSurfaceHighest,
    surfaceContainerHighest = Color(0xFFD6DEE8),
    outline = PorcelainOutline,
    outlineVariant = PorcelainOutlineVariant,
)

val ConnectlyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Composable
fun ConnectlyTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> ConnectlyDarkColors
        else -> ConnectlyLightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ConnectlyTypography,
        shapes = ConnectlyShapes,
        content = content,
    )
}
