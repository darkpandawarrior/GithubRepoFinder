package com.pandalai.githubrepofinder.shared.github

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SearchLimitsTest {
    @Test
    fun `a search with more than 1000 matches is capped at 100 pages`() {
        assertEquals(1000, SearchLimits.reachable(3_400_000))
        assertEquals(100, SearchLimits.lastPage(3_400_000))
    }

    @Test
    fun `a partial last page still counts as a page`() {
        assertEquals(1, SearchLimits.lastPage(7))
        assertEquals(2, SearchLimits.lastPage(11))
        assertEquals(0, SearchLimits.lastPage(0))
    }

    @Test
    fun `the page flags the cap so the screen can say so`() {
        assertTrue(SearchPage(emptyList(), 1, 1001, false).capped)
        assertEquals(false, SearchPage(emptyList(), 1, 1000, false).capped)
    }
}

class RateLimiterTest {
    private var now = 1_000_000L
    private val limiter = RateLimiter(perMinute = 10, now = { now })

    @Test
    fun `ten searches go through and the eleventh waits`() {
        repeat(10) { assertEquals(0, limiter.tryAcquire()) }
        assertEquals(0, limiter.remaining())
        assertEquals(60_000, limiter.tryAcquire())
    }

    @Test
    fun `the oldest slot frees after a minute`() {
        repeat(10) {
            assertEquals(0, limiter.tryAcquire())
            now += 1_000
        }
        // The first search was 10 s ago, so the next slot is 50 s away.
        assertEquals(50_000, limiter.waitMillis())
        now += 50_000
        assertEquals(0, limiter.waitMillis())
        assertEquals(1, limiter.remaining())
    }

    @Test
    fun `waiting does not take a slot`() {
        repeat(3) { limiter.tryAcquire() }
        repeat(5) { limiter.waitMillis() }
        assertEquals(7, limiter.remaining())
    }
}
