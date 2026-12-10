package com.pandalai.githubrepofinder.shared.github

import kotlin.time.Clock

/**
 * The limits of GitHub's repository search, kept from the 2023 app because they are the knowledge worth keeping.
 * Sources: docs.github.com REST "search": up to 1,000 results per search, 10 requests per minute unauthenticated
 * (30 authenticated), and `per_page` the app fixes at 10.
 */
object SearchLimits {
    const val PER_PAGE = 10
    const val MAX_RESULTS = 1000
    const val UNAUTHENTICATED_PER_MINUTE = 10
    const val WINDOW_MILLIS = 60_000L

    /** Results GitHub will actually return for a search that matched [totalCount]. */
    fun reachable(totalCount: Int): Int = minOf(totalCount, MAX_RESULTS)

    /** The last page number worth asking for. Page 101 of a large search is a 422, not an empty page. */
    fun lastPage(totalCount: Int): Int = (reachable(totalCount) + PER_PAGE - 1) / PER_PAGE
}

/**
 * A sliding-window limiter so the app never spends GitHub's 10 searches a minute by accident: the UI shows
 * how many are left and how long until the next one, instead of letting a 403 teach the user.
 */
class RateLimiter(
    private val perMinute: Int = SearchLimits.UNAUTHENTICATED_PER_MINUTE,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {
    private val stamps = ArrayDeque<Long>()

    private fun prune() {
        val cutoff = now() - SearchLimits.WINDOW_MILLIS
        while (stamps.isNotEmpty() && stamps.first() <= cutoff) stamps.removeFirst()
    }

    fun used(): Int {
        prune()
        return stamps.size
    }

    fun remaining(): Int = perMinute - used()

    /** Milliseconds until a request may go: 0 means it may go now and the slot has been taken. */
    fun tryAcquire(): Long {
        prune()
        if (stamps.size < perMinute) {
            stamps.addLast(now())
            return 0
        }
        return stamps.first() + SearchLimits.WINDOW_MILLIS - now()
    }

    /** Milliseconds until the next request would be allowed, without taking a slot. */
    fun waitMillis(): Long {
        prune()
        return if (stamps.size < perMinute) 0 else stamps.first() + SearchLimits.WINDOW_MILLIS - now()
    }
}
