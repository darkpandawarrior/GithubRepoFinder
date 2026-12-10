package com.pandalai.trove.brand

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pandalai.trove.brand.resources.Res
import com.pandalai.trove.brand.resources.jetbrains_mono_regular
import com.pandalai.trove.brand.resources.space_grotesk_bold
import com.pandalai.trove.brand.resources.space_grotesk_medium
import com.pandalai.trove.brand.resources.space_grotesk_regular
import com.siddharth.kmp.designsystem.theme.LocalRoleColors
import com.siddharth.kmp.designsystem.theme.LocalSemanticColors
import com.siddharth.kmp.designsystem.theme.paperTypography
import com.siddharth.kmp.designsystem.theme.roleColors
import org.jetbrains.compose.resources.Font

/** The monospace family for figures, supplied by [TroveTheme]. */
val LocalTroveFigures = staticCompositionLocalOf<FontFamily> { FontFamily.Monospace }

/** [this] set in the figure face with tabular numbers, for counts, percentages and the budget meter. */
@Composable
fun TextStyle.figures(): TextStyle = copy(fontFamily = LocalTroveFigures.current, fontFeatureSettings = "tnum")

private val TroveShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(24.dp),
    )

/**
 * The Trove theme root: the toolkit's palette layer fed with [TroveDaySpec] and [TroveNightSpec], the Paper type scale on
 * Space Grotesk, and the app's own [TroveColors]. Reduced motion is the caller's to provide (the toolkit owns that local).
 */
@Composable
fun TroveTheme(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val spec = if (dark) TroveNightSpec else TroveDaySpec
    val sans = troveSans()
    val figures = troveFigures()
    val typography: Typography = remember(sans) { paperTypography(display = sans, body = sans) }
    val semantic = remember(spec) { spec.semanticColors() }
    val roles = remember(spec) { spec.roleColors() }
    CompositionLocalProvider(
        LocalSemanticColors provides semantic,
        LocalRoleColors provides roles,
        LocalTroveColors provides (if (dark) TroveNightColors else TroveDayColors),
        LocalTroveFigures provides figures,
    ) {
        MaterialTheme(
            colorScheme = spec.toColorScheme(isLight = !dark),
            typography = typography,
            shapes = TroveShapes,
            content = content,
        )
    }
}

@Composable
private fun troveSans(): FontFamily =
    FontFamily(
        Font(Res.font.space_grotesk_regular, FontWeight.Normal),
        Font(Res.font.space_grotesk_medium, FontWeight.Medium),
        Font(Res.font.space_grotesk_medium, FontWeight.SemiBold),
        Font(Res.font.space_grotesk_bold, FontWeight.Bold),
    )

@Composable
private fun troveFigures(): FontFamily = FontFamily(Font(Res.font.jetbrains_mono_regular, FontWeight.Normal))
