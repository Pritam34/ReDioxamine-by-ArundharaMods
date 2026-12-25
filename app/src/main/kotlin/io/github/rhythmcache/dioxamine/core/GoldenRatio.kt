package io.github.rhythmcache.dioxamine.core

import androidx.compose.ui.unit.dp

/**
 * Design tokens grounded in the golden ratio (phi = 1.618) and its Fibonacci integer rhythm
 * (5, 8, 13, 21, 34) so phones, tall displays, and tablets share harmonious proportions.
 */
object GoldenRatio {
    const val PHI = 1.618034f
    const val PHI_MINOR = 1f
    const val PHI_MAJOR = PHI

    // Fibonacci spacing scale (~1.618x step ratio)
    val SpaceXs = 5.dp
    val SpaceSm = 8.dp
    val SpaceMd = 13.dp
    val SpaceLg = 21.dp
    val SpaceXl = 34.dp

    // Harmonious rounded corner scale
    val RadiusSm = 8.dp
    val RadiusMd = 13.dp
    val RadiusLg = 21.dp
    val RadiusXl = 34.dp

    // Adaptive viewport breakpoints for phones, tall displays, and tablets
    val TabletBreakpoint = 600.dp
    val MaxContentWidth = 960.dp
    val MaxSinglePaneWidth = 760.dp
}
