package io.github.rhythmcache.dioxamine.core

import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.rhythmcache.dioxamine.R

enum class AppTheme(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
    AMOLED(R.string.theme_amoled)
}

val DioxamineDarkColorScheme = darkColorScheme(
    primary = Color(0xFF0A6CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0D2B52),
    onPrimaryContainer = Color(0xFFD6E9FF),
    inversePrimary = Color(0xFF0A6CFF),
    secondary = Color(0xFF8E99A8),
    onSecondary = Color(0xFF0E141B),
    secondaryContainer = Color(0xFF252B33),
    onSecondaryContainer = Color(0xFFE6EDF5),
    tertiary = Color(0xFF56C2FF),
    onTertiary = Color(0xFF001F30),
    tertiaryContainer = Color(0xFF0C344A),
    onTertiaryContainer = Color(0xFFCDEEFF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF242426),
    onSurfaceVariant = Color(0xFFB5B5BA),
    surfaceContainerLowest = Color(0xFF0A0A0C),
    surfaceContainerLow = Color(0xFF141416),
    surfaceContainer = Color(0xFF1A1A1D),
    surfaceContainerHigh = Color(0xFF1E1E22),
    surfaceContainerHighest = Color(0xFF2A2A2F),
    outline = Color(0xFF525258),
    outlineVariant = Color(0xFF2E2E33),
    error = Color(0xFFFF5C5C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF3F1214),
    onErrorContainer = Color(0xFFFFD8D8),
)

val DioxamineLightColorScheme = lightColorScheme(
    primary = Color(0xFF0A6CFF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3F0FF),
    onPrimaryContainer = Color(0xFF00316E),
    inversePrimary = Color(0xFF66A8FF),
    secondary = Color(0xFF4B5563),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEAECEF),
    onSecondaryContainer = Color(0xFF111827),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF082F49),
    background = Color(0xFFF5F5F7),
    onBackground = Color(0xFF111113),
    surface = Color(0xFFF5F5F7),
    onSurface = Color(0xFF111113),
    surfaceVariant = Color(0xFFE8E8ED),
    onSurfaceVariant = Color(0xFF5E5E66),
    surfaceContainerLowest = Color(0xFFF0F2F5),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFECECF0),
    outline = Color(0xFFC4C4CC),
    outlineVariant = Color(0xFFE2E2E8),
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
)

private fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1C1C1E),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0F),
    surfaceContainer = Color(0xFF141416),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF262629),
)

val DioxamineShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun DioxamineTheme(
    appTheme: AppTheme = AppTheme.SYSTEM,
    useMonet: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (appTheme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK, AppTheme.AMOLED -> true
    }

    val context = LocalContext.current
    val baseColorScheme = when {
        useMonet && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DioxamineDarkColorScheme
        else -> DioxamineLightColorScheme
    }

    val colorScheme = if (appTheme == AppTheme.AMOLED) {
        baseColorScheme.toAmoledScheme()
    } else {
        baseColorScheme
    }

    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = DioxamineShapes,
            content = content
        )
    }
}
