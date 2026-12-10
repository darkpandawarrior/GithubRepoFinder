package com.pandalai.trove.shared.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.pandalai.trove.brand.TroveTheme
import com.siddharth.kmp.designsystem.ProvideReducedMotion
import com.siddharth.kmp.designsystem.systemReducedMotion
import com.siddharth.kmp.designsystem.theme.PaletteTheme
import com.siddharth.kmp.designsystem.theme.ThemeVariant

/**
 * The one theme every screen and preview goes through, with reduced motion read from the platform. A null [variant] is
 * Trove's own palette; a toolkit variant is only ever chosen on the Under the hood Design screen, as a proof that the
 * palette layer swaps under the whole app.
 */
@Composable
fun AppTheme(
    variant: ThemeVariant? = null,
    dark: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = systemReducedMotion(),
    content: @Composable () -> Unit,
) {
    ProvideReducedMotion(reduced = reducedMotion) {
        if (variant == null) {
            TroveTheme(dark = dark, content = content)
        } else {
            PaletteTheme(darkTheme = dark, variant = variant, content = content)
        }
    }
}
