package com.pandalai.trove.shared.github

import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * How far back "trending" looks. GitHub's search has no "stars gained" sort, so Trove's Trending is the honest nearest
 * thing: repositories created inside the window, ranked by total stars. The caption on screen says exactly that.
 */
enum class TrendWindow(
    val label: String,
    val days: Int,
) {
    DAY("Today", 1),
    WEEK("This week", 7),
    MONTH("This month", 30),
    ;

    val caption: String get() = "Created ${if (days == 1) "in the last day" else "in the last $days days"}, most stars first"
}

/** `created:>2026-12-03 language:Kotlin`: the search that backs a Trending list. [now] is a parameter so it can be tested. */
fun trendingQuery(
    window: TrendWindow,
    language: String?,
    now: Instant,
): String =
    buildString {
        append("created:>").append((now - window.days.days).toString().substringBefore('T'))
        if (!language.isNullOrBlank()) append(" language:").append(quoted(language))
    }

/** `topic:android`, for a topic tile or a tapped topic chip. */
fun topicQuery(topic: String): String = "topic:${topic.trim().lowercase()}"

private fun quoted(value: String): String = if (value.any { it.isWhitespace() }) "\"$value\"" else value

/** Languages offered as chips on Discover. A search for any other is one tap away in the search field. */
val TrendingLanguages: List<String> = listOf("Kotlin", "Swift", "Rust", "Go", "TypeScript", "Python", "Java", "C++")

/** The topic grid: sixteen topics that are broad enough to always have results. */
val CuratedTopics: List<String> =
    listOf(
        "android",
        "kotlin-multiplatform",
        "jetpack-compose",
        "ios",
        "cli",
        "self-hosted",
        "llm",
        "rust",
        "game-development",
        "devtools",
        "webassembly",
        "database",
        "security",
        "machine-learning",
        "design-system",
        "open-source",
    )
