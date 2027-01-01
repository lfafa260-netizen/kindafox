package com.kindafox.app.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.kindafox.app.data.ThemeMode

// KindaFox fallback palette: fox-orange primary on warm neutrals (Material 3 roles).
private val FoxLightScheme = lightColorScheme(
    primary = Color(0xFF9A3B00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDBCB),
    onPrimaryContainer = Color(0xFF571F00),
    secondary = Color(0xFF775743),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFDCC7),
    onSecondaryContainer = Color(0xFF2A1A0E),
    tertiary = Color(0xFF5E6123),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE3E6A5),
    onTertiaryContainer = Color(0xFF1B1E00),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFFF8F2),
    onBackground = Color(0xFF201A16),
    surface = Color(0xFFFFF8F2),
    onSurface = Color(0xFF201A16),
    surfaceVariant = Color(0xFFF3DED2),
    onSurfaceVariant = Color(0xFF53443B),
    outline = Color(0xFF84746A),
    outlineVariant = Color(0xFFD6C3B7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFF2E9),
    surfaceContainer = Color(0xFFFCEEE3),
    surfaceContainerHigh = Color(0xFFF7E8DB),
    surfaceContainerHighest = Color(0xFFF0DFD2)
)

private val FoxDarkScheme = darkColorScheme(
    primary = Color(0xFFFFB68F),
    onPrimary = Color(0xFF5E1E00),
    primaryContainer = Color(0xFF7D2E00),
    onPrimaryContainer = Color(0xFFFFDBCB),
    secondary = Color(0xFFDFC2AB),
    onSecondary = Color(0xFF402C1B),
    secondaryContainer = Color(0xFF59412D),
    onSecondaryContainer = Color(0xFFFFDCC7),
    tertiary = Color(0xFFC7CA8C),
    onTertiary = Color(0xFF303300),
    tertiaryContainer = Color(0xFF464A0D),
    onTertiaryContainer = Color(0xFFE3E6A5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF1B1713),
    onBackground = Color(0xFFF0E1D8),
    surface = Color(0xFF1B1713),
    onSurface = Color(0xFFF0E1D8),
    surfaceVariant = Color(0xFF53443B),
    onSurfaceVariant = Color(0xFFD6C3B7),
    outline = Color(0xFFA08C7F),
    outlineVariant = Color(0xFF53443B),
    surfaceContainerLowest = Color(0xFF120E0B),
    surfaceContainerLow = Color(0xFF201A16),
    surfaceContainer = Color(0xFF251E19),
    surfaceContainerHigh = Color(0xFF302720),
    surfaceContainerHighest = Color(0xFF3B322B)
)

@Composable
fun KindaFoxTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val colorScheme = if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (darkTheme) FoxDarkScheme else FoxLightScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
