package com.pandalai.trove.shared.data

import com.pandalai.trove.shared.github.License
import com.pandalai.trove.shared.github.Owner
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.offlinesync.Clock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal val SAMPLE =
    Repo(
        id = 7,
        fullName = "JetBrains/compose",
        name = "compose",
        owner = Owner("JetBrains"),
        description = "UI",
        stars = 15_000,
        forks = 1_100,
        language = "Kotlin",
        htmlUrl = "https://github.com/JetBrains/compose",
        pushedAt = "2026-12-09T00:00:00Z",
        createdAt = "2020-01-01T00:00:00Z",
        openIssues = 42,
        topics = listOf("compose", "kotlin"),
        license = License(spdxId = "Apache-2.0", name = "Apache License 2.0"),
    )

/** Shelves, notes and the offline snapshot: what a kept repository carries beyond the bookmark. */
class SavedActionsTest {
    private var now = 1_000L
    private val store = MemorySavedStore()
    private val actions = SavedActions(store, Clock { now })
    private val name = SAMPLE.fullName

    private suspend fun row() = assertNotNull(store.get(name))

    @Test
    fun `keeping a repository stores its numbers, topics and licence`() =
        runTest {
            actions.save(SAMPLE)
            val r = row()
            assertTrue(r.saved)
            assertEquals(1_000L, r.keptAt)
            assertEquals(1_100, r.forks)
            assertEquals(42, r.openIssues)
            assertEquals("Apache-2.0", r.license)
            assertEquals(listOf("compose", "kotlin"), r.topics)
            assertNull(r.snapshot)
        }

    @Test
    fun `keeping with a loaded page stores the snapshot in the same write`() =
        runTest {
            val snap =
                Snapshot(
                    takenAt = 900,
                    readme = "# Compose",
                    languages = mapOf("Kotlin" to 10L),
                    commits = listOf(CommitLine("abc1234", "Fix", "a", null)),
                )
            actions.save(SAMPLE, snap)
            assertEquals(snap, row().snapshot)
        }

    @Test
    fun `shelving normalises the name and a blank name takes it off the shelf`() =
        runTest {
            actions.save(SAMPLE)
            actions.shelve(name, "  to   read  ")
            assertEquals("to read", row().shelf)
            actions.shelve(name, "   ")
            assertNull(row().shelf)
        }

    @Test
    fun `a shelf name is capped`() =
        runTest {
            actions.save(SAMPLE)
            actions.shelve(name, "x".repeat(100))
            assertEquals(SavedActions.MAX_SHELF, row().shelf?.length)
        }

    @Test
    fun `shelving or noting a repository that is not kept does nothing`() =
        runTest {
            actions.shelve(name, "To read")
            actions.setNote(name, "hello")
            assertNull(store.get(name))
            actions.save(SAMPLE)
            actions.unsave(name)
            actions.shelve(name, "To read")
            assertNull(row().shelf)
        }

    @Test
    fun `a note is trimmed, capped and saved`() =
        runTest {
            actions.save(SAMPLE)
            actions.setNote(name, "  read the sync engine  ")
            assertEquals("read the sync engine", row().note)
            actions.setNote(name, "n".repeat(SavedActions.MAX_NOTE + 50))
            assertEquals(SavedActions.MAX_NOTE, row().note.length)
        }

    @Test
    fun `an unchanged shelf or note queues no operation`() =
        runTest {
            actions.save(SAMPLE)
            actions.shelve(name, "To read")
            actions.setNote(name, "note")
            val before = store.pendingOps(100).size
            actions.shelve(name, "To read")
            actions.setNote(name, "note ")
            assertEquals(before, store.pendingOps(100).size)
        }

    @Test
    fun `shelving and noting are device only operations that never touch the star`() =
        runTest {
            actions.save(SAMPLE)
            actions.shelve(name, "To read")
            actions.setNote(name, "note")
            assertEquals(setOf(SavedOps.SAVE, SavedOps.SHELVE, SavedOps.NOTE), store.pendingOps(100).map { it.kind }.toSet())
            assertEquals(false, row().starred)
        }

    @Test
    fun `editing a note does not reorder Recently kept`() =
        runTest {
            actions.save(SAMPLE)
            now = 5_000
            actions.setNote(name, "later")
            assertEquals(1_000L, row().keptAt)
            assertEquals(5_000L, row().updatedAt)
        }

    @Test
    fun `keeping again after a removal moves it to the front, and keeps the shelf and note`() =
        runTest {
            actions.save(SAMPLE)
            actions.shelve(name, "To read")
            actions.setNote(name, "note")
            actions.unsave(name)
            now = 9_000
            actions.save(SAMPLE)
            val r = row()
            assertEquals(9_000L, r.keptAt)
            assertEquals("To read", r.shelf)
            assertEquals("note", r.note)
        }

    @Test
    fun `keeping an already kept repository does not move it`() =
        runTest {
            actions.save(SAMPLE)
            now = 7_000
            actions.save(SAMPLE.copy(stars = 99))
            assertEquals(1_000L, row().keptAt)
            assertEquals(99, row().stars)
        }

    @Test
    fun `a snapshot younger than a day is not rewritten`() =
        runTest {
            actions.save(SAMPLE, Snapshot(takenAt = 1_000, readme = "old"))
            actions.refreshSnapshot(SAMPLE, Snapshot(takenAt = 1_000 + 60_000, readme = "new"))
            assertEquals("old", row().snapshot?.readme)
        }

    @Test
    fun `an old snapshot is refreshed, and numbers move with it`() =
        runTest {
            actions.save(SAMPLE, Snapshot(takenAt = 1_000, readme = "old"))
            val later = 1_000 + SavedActions.SNAPSHOT_MAX_AGE_MILLIS + 1
            now = later
            actions.refreshSnapshot(SAMPLE.copy(stars = 20_000), Snapshot(takenAt = later, readme = "new"))
            assertEquals("new", row().snapshot?.readme)
            assertEquals(20_000, row().stars)
        }

    @Test
    fun `a refresh that found no readme never erases the good copy`() =
        runTest {
            val first = Snapshot(takenAt = 1_000, readme = "# Compose", languages = mapOf("Kotlin" to 5L))
            actions.save(SAMPLE, first)
            val later = 1_000 + SavedActions.SNAPSHOT_MAX_AGE_MILLIS + 1
            actions.refreshSnapshot(SAMPLE, Snapshot(takenAt = later))
            val kept = assertNotNull(row().snapshot)
            assertEquals("# Compose", kept.readme)
            assertEquals(mapOf("Kotlin" to 5L), kept.languages)
            assertEquals(later, kept.takenAt)
        }

    @Test
    fun `refreshing the snapshot of a repository that is not kept does nothing`() =
        runTest {
            actions.refreshSnapshot(SAMPLE, Snapshot(takenAt = 1))
            assertNull(store.get(name))
        }

    @Test
    fun `starring keeps working beside shelves`() =
        runTest {
            actions.save(SAMPLE)
            actions.setStarred(name, true)
            actions.shelve(name, "To try")
            assertEquals(true, row().starred)
            assertEquals("To try", row().shelf)
        }

    @Test
    fun `normalizeShelf is the one rule`() {
        assertEquals("To read", normalizeShelf(" To  read "))
        assertNull(normalizeShelf(null))
        assertNull(normalizeShelf(" \n "))
    }
}
