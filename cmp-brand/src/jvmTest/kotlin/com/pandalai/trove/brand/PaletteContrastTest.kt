package com.pandalai.trove.brand

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.siddharth.kmp.designsystem.theme.ThemeSchemeSpec
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private fun Color.luminance(): Double {
    fun channel(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    val argb = toArgb()
    return 0.2126 * channel((argb shr 16) and 0xFF) + 0.7152 * channel((argb shr 8) and 0xFF) + 0.0722 * channel(argb and 0xFF)
}

private fun contrast(
    a: Color,
    b: Color,
): Double {
    val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (hi + 0.05) / (lo + 0.05)
}

/** docs/DESIGN.md promises these ratios; this fails the build if a hex changes and the promise stops being true. */
class PaletteContrastTest {
    private fun ThemeSchemeSpec.textGrounds() = listOf(canvas, surface, surfaceRaised)

    private fun check(
        name: String,
        spec: ThemeSchemeSpec,
        colors: TroveColors,
    ) {
        spec.textGrounds().forEach { ground ->
            listOf(
                "text" to spec.text,
                "textMuted" to spec.textMuted,
                "accent" to spec.accent,
                "warning" to spec.warning,
                "danger" to spec.danger,
                "info" to spec.info,
                "success" to spec.success,
                "keep" to colors.keep,
            ).forEach { (role, fg) ->
                assertTrue(contrast(fg, ground) >= 4.5, "$name $role on ${ground.toArgb().toString(16)} is ${contrast(fg, ground)}")
            }
        }
        assertTrue(contrast(spec.onAccent, spec.accent) >= 4.5, "$name onAccent on accent")
        assertTrue(contrast(spec.onAccentContainer, spec.accentContainer) >= 4.5, "$name onAccentContainer")
        assertTrue(contrast(colors.onKeepContainer, colors.keepContainer) >= 4.5, "$name onKeepContainer")
    }

    @Test
    fun `day clears AA for every text pair`() = check("day", TroveDaySpec, TroveDayColors)

    @Test
    fun `night clears AA for every text pair`() = check("night", TroveNightSpec, TroveNightColors)

    @Test
    fun `the stated headline ratios hold`() {
        assertEquals(17.4, contrast(TroveDaySpec.text, TroveDaySpec.surface), 0.1)
        assertEquals(6.4, contrast(TroveDaySpec.accent, TroveDaySpec.surface), 0.1)
        assertEquals(14.4, contrast(TroveNightSpec.text, TroveNightSpec.surface), 0.1)
        assertEquals(9.2, contrast(TroveNightSpec.accent, TroveNightSpec.surface), 0.1)
    }

    @Test
    fun `every language colour is visible against its surface`() {
        TroveDayColors.language.forEach { assertTrue(contrast(it, TroveDaySpec.surface) >= 3.0, "day $it") }
        TroveNightColors.language.forEach { assertTrue(contrast(it, TroveNightSpec.surface) >= 3.0, "night $it") }
    }

    @Test
    fun `day and night are different faces`() {
        assertNotEquals(TroveDaySpec.canvas, TroveNightSpec.canvas)
        assertTrue(TroveDaySpec.canvas.luminance() > 0.5 && TroveNightSpec.canvas.luminance() < 0.05)
    }

    @Test
    fun `a language colour is stable and in the ramp`() {
        val a = TroveDayColors.languageColor("Kotlin")
        assertEquals(a, TroveDayColors.languageColor("Kotlin"))
        assertTrue(a in TroveDayColors.language)
        assertEquals(TroveDayColors.language.indexOf(a), TroveNightColors.language.indexOf(TroveNightColors.languageColor("Kotlin")))
        // FNV-1a of "Kotlin" mod 8, computed by hand; String.hashCode is not used because it may differ by platform
        assertEquals(4, stableIndex("Kotlin", 8))
    }
}
