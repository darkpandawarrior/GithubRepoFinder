package com.pandalai.trove.shared.format

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class FormatsTest {
    private val now = Instant.parse("2026-12-10T12:00:00Z")

    @Test
    fun `relative age picks the right unit`() {
        assertEquals("just now", relativeAge("2026-12-10T11:59:40Z", now))
        assertEquals("5 min ago", relativeAge("2026-12-10T11:55:00Z", now))
        assertEquals("3 h ago", relativeAge("2026-12-10T09:00:00Z", now))
        assertEquals("1 day ago", relativeAge("2026-12-09T12:00:00Z", now))
        assertEquals("9 days ago", relativeAge("2026-12-01T12:00:00Z", now))
        assertEquals("2 months ago", relativeAge("2026-10-01T12:00:00Z", now))
        assertEquals("1 year ago", relativeAge("2025-11-01T12:00:00Z", now))
    }

    @Test
    fun `relative age of nothing or nonsense is null`() {
        assertNull(relativeAge(null, now))
        assertNull(relativeAge("yesterday", now))
    }

    @Test
    fun `a short date is day and month in UTC`() {
        assertEquals("3 Dec", shortDate(Instant.parse("2026-12-03T23:59:00Z")))
        assertEquals("1 Jan", shortDate(Instant.parse("2027-01-01T00:00:00Z")))
    }

    @Test
    fun `counts stay exact below a thousand and shorten above`() {
        assertEquals("999", compactCount(999))
        assertEquals("1.2k", compactCount(1_234))
        assertEquals("1k", compactCount(1_000))
        assertEquals("15k", compactCount(15_000))
        assertEquals("1.1M", compactCount(1_100_000))
    }

    @Test
    fun `language shares sum to a hundred and merge the tail into Other`() {
        val shares =
            languageShares(
                mapOf(
                    "Kotlin" to 800L,
                    "Swift" to 100L,
                    "Java" to 50L,
                    "C" to 30L,
                    "Shell" to 10L,
                    "Make" to 5L,
                    "Nix" to 3L,
                    "Lua" to 2L,
                ),
            )
        assertEquals(listOf("Kotlin", "Swift", "Java", "C", "Shell", "Make", "Other"), shares.map { it.name })
        assertEquals(100f, shares.sumOf { it.percent.toDouble() }.toFloat(), 0.01f)
        assertEquals(80f, shares.first().percent, 0.01f)
        assertEquals(0.5f, shares.last().percent, 0.01f)
    }

    @Test
    fun `language shares of nothing are nothing`() {
        assertTrue(languageShares(emptyMap()).isEmpty())
        assertTrue(languageShares(mapOf("Kotlin" to 0L)).isEmpty())
    }

    @Test
    fun `a short readme is shown whole`() {
        val (text, cut) = readmePreview("# Title\n\nHello", max = 100)
        assertEquals("# Title\n\nHello", text)
        assertFalse(cut)
    }

    @Test
    fun `a long readme is cut at a line break`() {
        val long = (1..200).joinToString("\n") { "line $it of the readme" }
        val (text, cut) = readmePreview(long, max = 120)
        assertTrue(cut)
        assertTrue(text.length <= 120)
        assertTrue(text.lines().last().startsWith("line "), text.lines().last())
        assertTrue(long.startsWith(text))
    }

    @Test
    fun `a cut never leaves a code fence open`() {
        val md = "Intro paragraph.\n\n```kotlin\n" + (1..80).joinToString("\n") { "val x$it = $it" } + "\n```\n\nAfter."
        val (text, cut) = readmePreview(md, max = 200)
        assertTrue(cut)
        assertEquals(0, Regex("(?m)^\\s*```").findAll(text).count() % 2, text)
        assertTrue(text.startsWith("Intro paragraph."))
    }
}
