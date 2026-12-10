package com.pandalai.trove.shared.format

import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

private const val DaysPerMonth = 30
private const val DaysPerYear = 365
private const val Thousand = 1_000
private const val TenThousand = 10_000
private const val Million = 1_000_000
private const val Tenth = 10.0

private val Months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** "3 Dec" for an instant, in UTC so the same value reads the same on every device and in every test. */
fun shortDate(at: Instant): String {
    val (_, month, day) =
        at
            .toString()
            .substringBefore('T')
            .split('-')
            .map { it.toInt() }
    return "$day ${Months[month - 1]}"
}

/** "3 days ago" for an ISO-8601 timestamp such as GitHub sends, or null when it cannot be read. */
fun relativeAge(
    iso: String?,
    now: Instant,
): String? {
    val then = iso?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val age = now - then
    return when {
        age < 1.minutes -> "just now"
        age < 1.hours -> "${age.inWholeMinutes} min ago"
        age < 1.days -> "${age.inWholeHours} h ago"
        age < DaysPerMonth.days -> plural(age.inWholeDays.toInt(), "day")
        age < DaysPerYear.days -> plural((age.inWholeDays / DaysPerMonth).toInt(), "month")
        else -> plural((age.inWholeDays / DaysPerYear).toInt(), "year")
    }
}

private fun plural(
    n: Int,
    unit: String,
) = "$n $unit${if (n == 1) "" else "s"} ago"

/** "12.4k" style counts for tiles and rows; exact figures below a thousand. */
fun compactCount(n: Int): String =
    when {
        n < Thousand -> n.toString()
        n < TenThousand -> "${((n / (Thousand / Tenth)).roundToInt() / Tenth)}k".replace(".0k", "k")
        n < Million -> "${(n / Thousand.toDouble()).roundToInt()}k"
        else -> "${((n / (Million / Tenth)).roundToInt() / Tenth)}M".replace(".0M", "M")
    }

/** One slice of the language bar. */
data class LanguageShare(
    val name: String,
    val percent: Float,
)

/**
 * The language bar's segments: the biggest [maxSegments] languages by bytes, the rest merged into "Other", each with its
 * share of the total. Empty input, or a total of zero, gives no segments.
 */
fun languageShares(
    bytes: Map<String, Long>,
    maxSegments: Int = 6,
): List<LanguageShare> {
    val total = bytes.values.sum()
    if (total <= 0) return emptyList()
    val sorted = bytes.entries.filter { it.value > 0 }.sortedByDescending { it.value }
    val head = sorted.take(maxSegments)
    val tail = sorted.drop(maxSegments).sumOf { it.value }
    val shares = head.map { LanguageShare(it.key, it.value * 100f / total) }
    return if (tail > 0) shares + LanguageShare("Other", tail * 100f / total) else shares
}

/**
 * The first part of a README worth showing before "Read the full README": up to [max] characters, cut at a line break,
 * and never inside a code fence (a fence left open would swallow the rest of the screen). The flag says whether anything
 * was cut.
 */
fun readmePreview(
    markdown: String,
    max: Int = 1_200,
): Pair<String, Boolean> {
    val text = markdown.replace("\r\n", "\n").trim()
    if (text.length <= max) return text to false
    val window = text.take(max)
    var cut = window.lastIndexOf('\n').let { if (it < max / 2) max else it }
    var preview = window.take(cut)
    val fences = Regex("(?m)^\\s*```").findAll(preview).count()
    if (fences % 2 == 1) {
        cut = preview.lastIndexOf("```").let { index -> preview.lastIndexOf('\n', index).coerceAtLeast(0) }
        preview = preview.take(cut)
    }
    return preview.trimEnd() to true
}
