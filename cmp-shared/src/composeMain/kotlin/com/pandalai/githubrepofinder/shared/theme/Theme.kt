package com.pandalai.githubrepofinder.shared.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.siddharth.kmp.designsystem.ProvideReducedMotion
import com.siddharth.kmp.designsystem.systemReducedMotion
import com.siddharth.kmp.designsystem.theme.PaletteTheme
import com.siddharth.kmp.designsystem.theme.ThemeVariant

/**
 * The one theme every screen and preview goes through: the toolkit's palette theme, with reduced motion
 * read from the platform. [variant] is the user's pick from the Design screen.
 */
@Composable
fun AppTheme(
    variant: ThemeVariant = ThemeVariant.DEFAULT,
    dark: Boolean = isSystemInDarkTheme(),
    reducedMotion: Boolean = systemReducedMotion(),
    content: @Composable () -> Unit,
) {
    ProvideReducedMotion(reduced = reducedMotion) {
        PaletteTheme(darkTheme = dark, variant = variant, content = content)
    }
}
