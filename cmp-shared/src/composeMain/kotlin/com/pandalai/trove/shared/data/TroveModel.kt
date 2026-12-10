package com.pandalai.trove.shared.data

/** How the Trove list is ordered. */
enum class TroveSort(
    val label: String,
) {
    RECENT("Recently kept"),
    STARS("Most stars"),
    NAME("Name"),
}

/** Which repositories the shelf chips show. */
sealed interface ShelfFilter {
    data object All : ShelfFilter

    data object Unshelved : ShelfFilter

    data class Named(
        val name: String,
    ) : ShelfFilter
}

data class TroveFilter(
    val shelf: ShelfFilter = ShelfFilter.All,
    val text: String = "",
    val sort: TroveSort = TroveSort.RECENT,
)

/** Shelves offered before the user has made any. They are suggestions, not stored. */
val SuggestedShelves: List<String> = listOf("To read", "To try", "Reference")

/** The shelves in use, alphabetical, one entry per name even if the case differs. */
fun List<SavedRepo>.shelfNames(): List<String> =
    mapNotNull { it.shelf }
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }

fun List<SavedRepo>.countOn(filter: ShelfFilter): Int = count { it.matchesShelf(filter) }

private fun SavedRepo.matchesShelf(filter: ShelfFilter): Boolean =
    when (filter) {
        ShelfFilter.All -> true
        ShelfFilter.Unshelved -> shelf == null
        is ShelfFilter.Named -> shelf.equals(filter.name, ignoreCase = true)
    }

/** The list the Trove screen shows: shelf, then the local text filter (name, description, note, topics), then the sort. */
fun List<SavedRepo>.applyFilter(filter: TroveFilter): List<SavedRepo> {
    val needle = filter.text.trim().lowercase()
    val kept =
        filter { it.saved && it.matchesShelf(filter.shelf) }
            .filter { needle.isEmpty() || it.searchable().contains(needle) }
    return when (filter.sort) {
        TroveSort.RECENT -> kept.sortedByDescending { it.keptAt }
        TroveSort.STARS -> kept.sortedByDescending { it.stars }
        TroveSort.NAME -> kept.sortedBy { it.fullName.lowercase() }
    }
}

private fun SavedRepo.searchable(): String =
    listOfNotNull(fullName, description, note, shelf, language, topics.joinToString(" ")).joinToString(" ").lowercase()

/** The topics that recur most among kept repositories, for the "Your topics" row. Works offline. */
fun List<SavedRepo>.topTopics(limit: Int = 8): List<String> =
    filter { it.saved }
        .flatMap { it.topics }
        .groupingBy { it }
        .eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .take(limit)
        .map { it.key }

// ---- Compare ----

const val MinCompare = 2
const val MaxCompare = 3

/** Whether the compare action is on offer for [count] selected repositories. */
fun canCompare(count: Int): Boolean = count in MinCompare..MaxCompare

/** Whether one more repository may join a selection of [count]. */
fun canSelectMore(count: Int): Boolean = count < MaxCompare

/** One row of the comparison. [leaders] are the column indexes that win it, with [leaderWord] saying how ("most", "fewest"). */
data class CompareRow(
    val label: String,
    val cells: List<String>,
    val leaders: Set<Int> = emptySet(),
    val leaderWord: String? = null,
)

data class CompareTable(
    val repos: List<SavedRepo>,
    val rows: List<CompareRow>,
    val commonTopics: List<String>,
)

/**
 * Builds the table for two or three repositories. A row's leader is the best value, marked only when the values differ,
 * and every column that ties for it is marked. Dates are ISO-8601, which sort as text.
 */
fun compare(repos: List<SavedRepo>): CompareTable {
    require(repos.size in MinCompare..MaxCompare) { "compare takes $MinCompare to $MaxCompare repositories, got ${repos.size}" }
    val common = repos.map { it.topics.toSet() }.reduce { a, b -> a intersect b }.sorted()
    val rows =
        listOf(
            numberRow("Stars", repos.map { it.stars }, higherIsBetter = true, word = "most"),
            numberRow("Forks", repos.map { it.forks }, higherIsBetter = true, word = "most"),
            numberRow("Open issues", repos.map { it.openIssues }, higherIsBetter = false, word = "fewest"),
            CompareRow("Language", repos.map { it.language ?: "none" }),
            CompareRow("Licence", repos.map { it.license ?: "none" }),
            CompareRow("Created", repos.map { it.createdAt?.substringBefore('T') ?: "unknown" }),
            dateRow("Last push", repos.map { it.pushedAt }),
            CompareRow("Topics in common", repos.map { if (common.isEmpty()) "none" else common.joinToString(", ") }),
        )
    return CompareTable(repos, rows, common)
}

private fun numberRow(
    label: String,
    values: List<Int>,
    higherIsBetter: Boolean,
    word: String,
): CompareRow {
    val best = if (higherIsBetter) values.max() else values.min()
    val leaders = if (values.distinct().size == 1) emptySet() else values.indices.filter { values[it] == best }.toSet()
    return CompareRow(label, values.map { it.toString() }, leaders, word.takeIf { leaders.isNotEmpty() })
}

private fun dateRow(
    label: String,
    values: List<String?>,
): CompareRow {
    val known = values.filterNotNull()
    val latest = known.maxOrNull()
    val leaders = if (known.distinct().size <= 1) emptySet() else values.indices.filter { values[it] == latest }.toSet()
    return CompareRow(label, values.map { it?.substringBefore('T') ?: "unknown" }, leaders, "latest".takeIf { leaders.isNotEmpty() })
}
