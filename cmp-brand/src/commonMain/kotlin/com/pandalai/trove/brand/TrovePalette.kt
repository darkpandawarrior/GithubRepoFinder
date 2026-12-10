package com.pandalai.trove.brand

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.siddharth.kmp.designsystem.theme.ThemeSchemeSpec

/**
 * Trove's two faces, declared as the toolkit's own [ThemeSchemeSpec] so every Material role, the semantic layer and the
 * role layer derive from them exactly as they do for a toolkit variant. Values and contrast ratios are in docs/DESIGN.md.
 *
 * Verdigris accent, warm stone neutrals. Night is hand-tuned, not an inversion of day.
 */
val TroveDaySpec =
    ThemeSchemeSpec(
        canvas = Color(0xFFF6F4EF),
        surface = Color(0xFFFFFFFF),
        surfaceCard = Color(0xFFFFFFFF),
        surfaceRaised = Color(0xFFEFECE4),
        surfaceHighest = Color(0xFFE5E1D6),
        border = Color(0xFFD8D3C5),
        text = Color(0xFF1B1A17),
        textMuted = Color(0xFF66615A),
        accent = Color(0xFF0B6B63),
        accentDim = Color(0xFF08504A),
        accentGlow = Color(0xFF14877D),
        onAccent = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFD5EBE7),
        onAccentContainer = Color(0xFF06322E),
        warning = Color(0xFF8A5A0A),
        danger = Color(0xFFA3291E),
        info = Color(0xFF1D5FA8),
        success = Color(0xFF1B7A43),
        useGlow = false,
    )

val TroveNightSpec =
    ThemeSchemeSpec(
        canvas = Color(0xFF121311),
        surface = Color(0xFF1A1B18),
        surfaceCard = Color(0xFF1A1B18),
        surfaceRaised = Color(0xFF22231F),
        surfaceHighest = Color(0xFF2C2D28),
        border = Color(0xFF34352F),
        text = Color(0xFFECEAE3),
        textMuted = Color(0xFFA5A199),
        accent = Color(0xFF4FD1C0),
        accentDim = Color(0xFF2FA899),
        accentGlow = Color(0xFF7FE3D5),
        onAccent = Color(0xFF04201C),
        accentContainer = Color(0xFF0F3A35),
        onAccentContainer = Color(0xFFBDF2EA),
        warning = Color(0xFFE0A64B),
        danger = Color(0xFFE2685C),
        info = Color(0xFF6FA6DD),
        success = Color(0xFF5FBE84),
        useGlow = false,
    )

/**
 * The one colour the toolkit palette has no role for: keepsake gold, which means "kept" and nothing else.
 * [language] is the ramp the language bar draws from; every segment is also named in text.
 */
@Immutable
data class TroveColors(
    val keep: Color,
    val keepContainer: Color,
    val onKeepContainer: Color,
    val language: List<Color>,
)

internal val TroveDayColors =
    TroveColors(
        keep = Color(0xFF8F5F00),
        keepContainer = Color(0xFFF7E6BE),
        onKeepContainer = Color(0xFF3D2A00),
        language =
            listOf(
                Color(0xFF0B6B63),
                Color(0xFF1D5FA8),
                Color(0xFF6A4C93),
                Color(0xFF7A4B2A),
                Color(0xFF3E6B2B),
                Color(0xFFA0476B),
                Color(0xFF4D5B6A),
                Color(0xFF8C8678),
            ),
    )

internal val TroveNightColors =
    TroveColors(
        keep = Color(0xFFF2B84B),
        keepContainer = Color(0xFF3F2F0C),
        onKeepContainer = Color(0xFFF7DFA8),
        language =
            listOf(
                Color(0xFF4FD1C0),
                Color(0xFF6FA6DD),
                Color(0xFFB59AD9),
                Color(0xFFD29A6A),
                Color(0xFF8BC56B),
                Color(0xFFE08AAE),
                Color(0xFF9DB0C2),
                Color(0xFFA5A199),
            ),
    )

val LocalTroveColors = staticCompositionLocalOf { TroveDayColors }

/** `Trove.keep` and friends, read inside [TroveTheme]. */
object Trove {
    val colors: TroveColors
        @Composable @ReadOnlyComposable
        get() = LocalTroveColors.current
}

/** A stable colour for a language name, so Kotlin is the same colour on every screen and every launch. */
fun TroveColors.languageColor(name: String): Color = language[stableIndex(name, language.size)]

/** FNV-1a, because `String.hashCode` is allowed to differ between platforms and a colour must not. */
internal fun stableIndex(
    text: String,
    size: Int,
): Int {
    var h = FnvOffsetBasis
    for (c in text) {
        h = (h xor c.code.toLong()) * FnvPrime and Mask32
    }
    return (h % size).toInt()
}

// FNV-1a, 32-bit: the same input always picks the same colour, on every platform and every run.
private const val FnvOffsetBasis = 2166136261L
private const val FnvPrime = 16777619L
private const val Mask32 = 0xFFFFFFFFL
