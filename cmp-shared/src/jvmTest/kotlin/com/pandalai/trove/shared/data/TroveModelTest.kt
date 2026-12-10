package com.pandalai.trove.shared.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal fun saved(
    fullName: String,
    stars: Int = 100,
    forks: Int = 10,
    issues: Int = 5,
    shelf: String? = null,
    note: String = "",
    keptAt: Long = 0,
    topics: List<String> = emptyList(),
    language: String? = "Kotlin",
    license: String? = "MIT",
    pushedAt: String? = "2026-12-01T00:00:00Z",
    createdAt: String? = "2025-01-01T00:00:00Z",
    description: String? = null,
) = SavedRepo(
    fullName = fullName,
    repoId = fullName.hashCode().toLong(),
    htmlUrl = "https://github.com/$fullName",
    description = description,
    language = language,
    stars = stars,
    saved = true,
    starred = false,
    version = 1,
    updatedAt = keptAt,
    keptAt = keptAt,
    shelf = shelf,
    note = note,
    forks = forks,
    openIssues = issues,
    license = license,
    createdAt = createdAt,
    pushedAt = pushedAt,
    topics = topics,
)

class TroveModelTest {
    private val repos =
        listOf(
            saved("a/alpha", stars = 500, shelf = "To read", keptAt = 10, topics = listOf("android", "kotlin"), description = "A launcher"),
            saved("b/beta", stars = 900, shelf = "to read", keptAt = 30, topics = listOf("kotlin")),
            saved("c/gamma", stars = 100, shelf = "Reference", keptAt = 20, note = "check the sync engine"),
            saved("d/delta", stars = 700, shelf = null, keptAt = 40, topics = listOf("android", "kotlin", "compose")),
        )

    @Test
    fun `shelf names are unique ignoring case and sorted`() {
        assertEquals(listOf("Reference", "To read"), repos.shelfNames())
    }

    @Test
    fun `shelf counts match the filter, case blind`() {
        assertEquals(4, repos.countOn(ShelfFilter.All))
        assertEquals(2, repos.countOn(ShelfFilter.Named("TO READ")))
        assertEquals(1, repos.countOn(ShelfFilter.Unshelved))
    }

    @Test
    fun `the default order is recently kept, newest first`() {
        assertEquals(listOf("d/delta", "b/beta", "c/gamma", "a/alpha"), repos.applyFilter(TroveFilter()).map { it.fullName })
    }

    @Test
    fun `sort by stars and by name`() {
        assertEquals(listOf(900, 700, 500, 100), repos.applyFilter(TroveFilter(sort = TroveSort.STARS)).map { it.stars })
        assertEquals(
            listOf("a/alpha", "b/beta", "c/gamma", "d/delta"),
            repos.applyFilter(TroveFilter(sort = TroveSort.NAME)).map { it.fullName },
        )
    }

    @Test
    fun `a shelf filter keeps only that shelf`() {
        val onShelf = repos.applyFilter(TroveFilter(shelf = ShelfFilter.Named("To read")))
        assertEquals(setOf("a/alpha", "b/beta"), onShelf.map { it.fullName }.toSet())
        assertEquals(listOf("d/delta"), repos.applyFilter(TroveFilter(shelf = ShelfFilter.Unshelved)).map { it.fullName })
    }

    @Test
    fun `the text filter looks in name, description, note, shelf and topics`() {
        fun hits(text: String) = repos.applyFilter(TroveFilter(text = text)).map { it.fullName }.toSet()
        assertEquals(setOf("a/alpha"), hits("launcher"))
        assertEquals(setOf("c/gamma"), hits("SYNC ENGINE"))
        assertEquals(setOf("d/delta"), hits("compose"))
        assertEquals(setOf("c/gamma"), hits("reference"))
        assertEquals(emptySet(), hits("nothing like this"))
    }

    @Test
    fun `a removed repository never shows`() {
        val withRemoved = repos + saved("e/gone").copy(saved = false)
        assertEquals(4, withRemoved.applyFilter(TroveFilter()).size)
    }

    @Test
    fun `your topics are the most common among kept repositories`() {
        assertEquals(listOf("kotlin", "android", "compose"), repos.topTopics())
        assertEquals(listOf("kotlin"), repos.topTopics(limit = 1))
    }

    @Test
    fun `compare is offered for two or three and a fourth is refused`() {
        assertFalse(canCompare(1))
        assertTrue(canCompare(2))
        assertTrue(canCompare(3))
        assertFalse(canCompare(4))
        assertTrue(canSelectMore(2))
        assertFalse(canSelectMore(3))
    }

    @Test
    fun `compare marks the leader of each row and ties lead together`() {
        val a = saved("a/a", stars = 900, forks = 10, issues = 40, pushedAt = "2026-12-09T00:00:00Z")
        val b = saved("b/b", stars = 500, forks = 10, issues = 3, pushedAt = "2026-11-01T00:00:00Z")
        val rows = compare(listOf(a, b)).rows.associateBy { it.label }
        assertEquals(setOf(0), rows.getValue("Stars").leaders)
        assertEquals("most", rows.getValue("Stars").leaderWord)
        // equal forks: nobody leads, and the row says no word
        assertEquals(emptySet(), rows.getValue("Forks").leaders)
        assertEquals(null, rows.getValue("Forks").leaderWord)
        // fewer open issues is better
        assertEquals(setOf(1), rows.getValue("Open issues").leaders)
        assertEquals("fewest", rows.getValue("Open issues").leaderWord)
        assertEquals(setOf(0), rows.getValue("Last push").leaders)
        assertEquals("latest", rows.getValue("Last push").leaderWord)
    }

    @Test
    fun `a tie for the lead marks every tied column`() {
        val rows =
            compare(
                listOf(saved("a/a", stars = 900), saved("b/b", stars = 900), saved("c/c", stars = 100)),
            ).rows.associateBy { it.label }
        assertEquals(setOf(0, 1), rows.getValue("Stars").leaders)
    }

    @Test
    fun `compare reports the topics every repository shares`() {
        val table = compare(listOf(repos[0], repos[1], repos[3]))
        assertEquals(listOf("kotlin"), table.commonTopics)
        assertEquals(
            listOf("kotlin"),
            table.rows
                .first { it.label == "Topics in common" }
                .cells
                .distinct()
                .single()
                .split(", "),
        )
        assertEquals(listOf("none", "none"), compare(listOf(repos[1].copy(topics = emptyList()), repos[0])).rows.last().cells)
    }

    @Test
    fun `compare needs two or three`() {
        assertFailsWith<IllegalArgumentException> { compare(listOf(repos[0])) }
        assertFailsWith<IllegalArgumentException> { compare(repos) }
    }

    @Test
    fun `missing facts read as unknown or none, never as a crash`() {
        val a = saved("a/a", language = null, license = null, pushedAt = null, createdAt = null)
        val b = saved("b/b")
        val rows = compare(listOf(a, b)).rows.associateBy { it.label }
        assertEquals(listOf("none", "Kotlin"), rows.getValue("Language").cells)
        assertEquals(listOf("none", "MIT"), rows.getValue("Licence").cells)
        assertEquals(listOf("unknown", "2025-01-01"), rows.getValue("Created").cells)
        assertEquals(listOf("unknown", "2026-12-01"), rows.getValue("Last push").cells)
    }
}
