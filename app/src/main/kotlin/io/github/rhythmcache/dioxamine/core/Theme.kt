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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rhythmcache.dioxamine.R

enum class AppTheme(@StringRes val labelRes: Int) {
    SYSTEM(R.string.theme_system),
    LIGHT(R.string.theme_light),
    DARK(R.string.theme_dark),
    AMOLED(R.string.theme_amoled)
}

val DioxamineDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD41463),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF451027),
    onPrimaryContainer = Color(0xFFFFD6E6),
    inversePrimary = Color(0xFFFF6B9D),
    secondary = Color(0xFFC999AA),
    onSecondary = Color(0xFF280B16),
    secondaryContainer = Color(0xFF331422),
    onSecondaryContainer = Color(0xFFF7DBE6),
    tertiary = Color(0xFFFF6B9D),
    onTertiary = Color(0xFF3B0519),
    tertiaryContainer = Color(0xFF59112B),
    onTertiaryContainer = Color(0xFFFFD9E6),
    background = Color(0xFF12060B),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF12060B),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2E1620),
    onSurfaceVariant = Color(0xFFC9ADB8),
    surfaceContainerLowest = Color(0xFF0C0408),
    surfaceContainerLow = Color(0xFF180A10),
    surfaceContainer = Color(0xFF1E0D15),
    surfaceContainerHigh = Color(0xFF26121B),
    surfaceContainerHighest = Color(0xFF301723),
    outline = Color(0xFF6B4354),
    outlineVariant = Color(0xFF3A1E2A),
    error = Color(0xFFFF5C5C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF3F1214),
    onErrorContainer = Color(0xFFFFD8D8),
)

val DioxamineLightColorScheme = lightColorScheme(
    primary = Color(0xFFD41463),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFD8E6),
    onPrimaryContainer = Color(0xFF4A0420),
    inversePrimary = Color(0xFFFF6B9D),
    secondary = Color(0xFF8C4A62),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFBE4EC),
    onSecondaryContainer = Color(0xFF3A1424),
    tertiary = Color(0xFFF5567C),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0E8),
    onTertiaryContainer = Color(0xFF52081F),
    background = Color(0xFFFFF5F8),
    onBackground = Color(0xFF1F0D15),
    surface = Color(0xFFFFF5F8),
    onSurface = Color(0xFF1F0D15),
    surfaceVariant = Color(0xFFF6E3EA),
    onSurfaceVariant = Color(0xFF6B4B57),
    surfaceContainerLowest = Color(0xFFF6E9EE),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFFBEBF0),
    outline = Color(0xFFD9B2C1),
    outlineVariant = Color(0xFFEED2DC),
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
    surfaceVariant = Color(0xFF24111A),
    surfaceContainerLowest = Color(0xFF090306),
    surfaceContainerLow = Color(0xFF12080D),
    surfaceContainer = Color(0xFF180B11),
    surfaceContainerHigh = Color(0xFF221018),
    surfaceContainerHighest = Color(0xFF2B151F),
)

val DioxamineShapes = Shapes(
    extraSmall = RoundedCornerShape(GoldenRatio.RadiusSm),
    small = RoundedCornerShape(GoldenRatio.RadiusMd),
    medium = RoundedCornerShape(GoldenRatio.RadiusLg),
    large = RoundedCornerShape(GoldenRatio.RadiusLg),
    extraLarge = RoundedCornerShape(GoldenRatio.RadiusXl),
)

// Typography scaled closely along the Fibonacci / golden-ratio progression (11 -> 13 -> 16 -> 21 -> 26 -> 34 sp)
val DioxamineTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 34.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
    ),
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
            typography = DioxamineTypography,
            content = content
        )
    }
}
