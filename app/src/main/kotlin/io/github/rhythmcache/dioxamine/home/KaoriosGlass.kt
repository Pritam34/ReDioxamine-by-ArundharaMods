package io.github.rhythmcache.dioxamine.home

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import io.github.rhythmcache.dioxamine.core.LocalDarkTheme
import io.github.rhythmcache.dioxamine.core.UiLayoutMode

val LocalDockHazeState = compositionLocalOf<HazeState?> { null }
val LocalFrostedGlassEnabled = compositionLocalOf { true }

/**
 * Drifting radial ambient gradient orbs shown behind translucent Kaorios glass cards and the
 * Haze-blurred floating bottom dock when Frosted Glass is enabled.
 */
@Composable
fun KaoriosAmbientBackdrop(
    enabled: Boolean,
    isAmoled: Boolean,
) {
    if (!enabled) return
    val isDark = LocalDarkTheme.current
    val ac1 = MaterialTheme.colorScheme.primary
    val ac2 = MaterialTheme.colorScheme.tertiary

    val transition = rememberInfiniteTransition(label = "kaoriosOrbs")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbDrift",
    )

    val a1 = when {
        !isDark -> 0.28f
        isAmoled -> 0.34f
        else -> 0.42f
    }
    val a2 = when {
        !isDark -> 0.24f
        isAmoled -> 0.28f
        else -> 0.36f
    }
    val a3 = if (isDark) 0.18f else 0.13f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        val c1 = Offset(x = w * (0.14f + 0.14f * drift), y = h * (0.09f + 0.08f * drift))
        val r1 = w * 0.78f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ac1.copy(alpha = a1), ac1.copy(alpha = a1 * 0.35f), Color.Transparent),
                center = c1,
                radius = r1,
            ),
            radius = r1,
            center = c1,
        )

        val c2 = Offset(x = w * (0.90f - 0.16f * drift), y = h * (0.82f - 0.12f * drift))
        val r2 = w * 0.74f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ac2.copy(alpha = a2), ac2.copy(alpha = a2 * 0.3f), Color.Transparent),
                center = c2,
                radius = r2,
            ),
            radius = r2,
            center = c2,
        )

        val c3 = Offset(x = w * (0.28f + 0.18f * drift), y = h * (0.48f - 0.06f * drift))
        val r3 = w * 0.56f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ac1.copy(alpha = a3), Color.Transparent),
                center = c3,
                radius = r3,
            ),
            radius = r3,
            center = c3,
        )
    }
}

@Composable
fun kaoriosGlassCardColor(frosted: Boolean): Color {
    val isDark = LocalDarkTheme.current
    return when {
        !frosted -> MaterialTheme.colorScheme.surfaceContainer
        isDark -> Color(0xFF1C1C24).copy(alpha = 0.54f)
        else -> Color.White.copy(alpha = 0.60f)
    }
}

@Composable
fun kaoriosGlassCardBorder(
    layoutMode: UiLayoutMode,
    frosted: Boolean,
): BorderStroke? {
    val isDark = LocalDarkTheme.current
    return when {
        frosted && isDark ->
            BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.06f),
                    ),
                ),
            )
        frosted ->
            BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        Color.Black.copy(alpha = 0.07f),
                    ),
                ),
            )
        layoutMode == UiLayoutMode.KAORIOS_STANDARD ->
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        else -> null
    }
}
