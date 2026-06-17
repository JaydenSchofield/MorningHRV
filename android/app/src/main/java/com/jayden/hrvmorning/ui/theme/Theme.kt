package com.jayden.hrvmorning.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.jayden.hrvmorning.data.preferences.DarkMode

// Readiness Colors - These are fixed and don't change with dynamic theming
val ReadinessGreen = Color(0xFF4CAF50)
val ReadinessAmber = Color(0xFFFF9800)
val ReadinessRed = Color(0xFFF44336)

// Dark theme readiness colors (slightly adjusted for dark backgrounds)
val ReadinessGreenDark = Color(0xFF66BB6A)
val ReadinessAmberDark = Color(0xFFFFB74D)
val ReadinessRedDark = Color(0xFFEF5350)

// Chart colors
val ChartLine = Color(0xFF2196F3)
val ChartFill = Color(0x332196F3)
val BaselineBand = Color(0x1A4CAF50)

// Gap visualization colors
val GapLine = Color(0x60808080)           // Semi-transparent gray for dashed gap lines
val MissedDayMarker = Color(0xFFFF9800)   // Amber for missed day indicators

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF90CAF9),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF00497A),
    onPrimaryContainer = Color(0xFFD0E4FF),
    secondary = Color(0xFFBBC7DB),
    onSecondary = Color(0xFF263141),
    secondaryContainer = Color(0xFF3C4858),
    onSecondaryContainer = Color(0xFFD7E3F8),
    tertiary = Color(0xFFD6BEE4),
    onTertiary = Color(0xFF3B2948),
    tertiaryContainer = Color(0xFF53405F),
    onTertiaryContainer = Color(0xFFF2DAFF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1A1C1E),
    onBackground = Color(0xFFE3E2E6),
    surface = Color(0xFF1A1C1E),
    onSurface = Color(0xFFE3E2E6),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = Color(0xFF8E9099)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF006399),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCDE5FF),
    onPrimaryContainer = Color(0xFF001D32),
    secondary = Color(0xFF526070),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6E4F7),
    onSecondaryContainer = Color(0xFF0F1D2A),
    tertiary = Color(0xFF6A5778),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF2DAFF),
    onTertiaryContainer = Color(0xFF251431),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFCFCFF),
    onBackground = Color(0xFF1A1C1E),
    surface = Color(0xFFFCFCFF),
    onSurface = Color(0xFF1A1C1E),
    surfaceVariant = Color(0xFFDFE2EB),
    onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF73777F)
)

@Composable
fun MorningHRVTheme(
    darkMode: DarkMode = DarkMode.FOLLOW_SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (darkMode) {
        DarkMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
        DarkMode.ALWAYS_DARK -> true
        DarkMode.ALWAYS_LIGHT -> false
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun readinessColor(readiness: com.jayden.hrvmorning.data.db.Readiness): Color {
    val isDark = isSystemInDarkTheme()
    return when (readiness) {
        com.jayden.hrvmorning.data.db.Readiness.GREEN -> if (isDark) ReadinessGreenDark else ReadinessGreen
        com.jayden.hrvmorning.data.db.Readiness.AMBER -> if (isDark) ReadinessAmberDark else ReadinessAmber
        com.jayden.hrvmorning.data.db.Readiness.RED -> if (isDark) ReadinessRedDark else ReadinessRed
    }
}
