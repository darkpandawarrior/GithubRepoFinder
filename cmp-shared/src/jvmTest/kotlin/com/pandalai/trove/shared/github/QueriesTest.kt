package com.pandalai.trove.shared.github

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class QueriesTest {
    private val now = Instant.parse("2026-12-10T05:30:00Z")

    @Test
    fun `trending looks back by the window and nothing else`() {
        assertEquals("created:>2026-12-09", trendingQuery(TrendWindow.DAY, null, now))
        assertEquals("created:>2026-12-03", trendingQuery(TrendWindow.WEEK, null, now))
        assertEquals("created:>2026-11-10", trendingQuery(TrendWindow.MONTH, null, now))
    }

    @Test
    fun `the window crosses a month and a year boundary`() {
        assertEquals("created:>2025-12-27", trendingQuery(TrendWindow.WEEK, null, Instant.parse("2026-01-03T00:00:00Z")))
    }

    @Test
    fun `a language narrows the search and a name with a space is quoted`() {
        assertEquals("created:>2026-12-03 language:Kotlin", trendingQuery(TrendWindow.WEEK, "Kotlin", now))
        assertEquals("created:>2026-12-03 language:\"Jupyter Notebook\"", trendingQuery(TrendWindow.WEEK, "Jupyter Notebook", now))
        assertEquals("created:>2026-12-03", trendingQuery(TrendWindow.WEEK, "  ", now))
    }

    @Test
    fun `a topic query is lower case and trimmed`() {
        assertEquals("topic:kotlin-multiplatform", topicQuery(" Kotlin-Multiplatform "))
    }

    @Test
    fun `the caption says what trending means`() {
        assertEquals("Created in the last day, most stars first", TrendWindow.DAY.caption)
        assertEquals("Created in the last 7 days, most stars first", TrendWindow.WEEK.caption)
    }

    @Test
    fun `the curated lists have no duplicates and every topic is a valid GitHub topic`() {
        assertEquals(CuratedTopics.size, CuratedTopics.toSet().size)
        assertEquals(16, CuratedTopics.size)
        CuratedTopics.forEach { assertEquals(true, Regex("[a-z0-9][a-z0-9-]*").matches(it), it) }
        assertEquals(TrendingLanguages.size, TrendingLanguages.toSet().size)
    }
}
