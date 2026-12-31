package io.github.rhythmcache.dioxamine.core

import androidx.annotation.StringRes
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.rhythmcache.dioxamine.R

/**
 * Switchable top-level UI layout modes. [CLASSIC] remains the default until the user picks a
 * testing layout to promote.
 */
enum class UiLayoutMode(@StringRes val labelRes: Int) {
    CLASSIC(R.string.ui_layout_classic),
    KAORIOS_STANDARD(R.string.ui_layout_kaorios_standard),
    KAORIOS_MIUIX(R.string.ui_layout_kaorios_miuix),
}

val LocalUiLayoutMode = staticCompositionLocalOf { UiLayoutMode.CLASSIC }
