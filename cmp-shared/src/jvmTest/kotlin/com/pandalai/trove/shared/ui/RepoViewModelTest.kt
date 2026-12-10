package com.pandalai.trove.shared.ui

import com.pandalai.trove.shared.data.CommitLine
import com.pandalai.trove.shared.data.MemorySavedStore
import com.pandalai.trove.shared.data.SAMPLE
import com.pandalai.trove.shared.data.SavedActions
import com.pandalai.trove.shared.data.Snapshot
import com.pandalai.trove.shared.github.RateLimiter
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.offlinesync.Clock
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val NAME = "JetBrains/compose"
private const val DAY = SavedActions.SNAPSHOT_MAX_AGE_MILLIS

@OptIn(ExperimentalCoroutinesApi::class)
class RepoViewModelTest {
    private var now = 10 * DAY
    private val core = RateLimiter(perMinute = 60, windowMillis = 3_600_000L, now = { now })
    private val github = FakeGithub(coreLimiter = core)
    private val store = MemorySavedStore()
    private val actions = SavedActions(store, Clock { now })
    private val seen = mutableMapOf<String, Repo>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        github.on("/repos/$NAME", Reply.Json(REPO_JSON))
        github.on("/repos/$NAME/readme", Reply.Text("# Compose\n\nA UI toolkit."))
        github.on("/repos/$NAME/languages", Reply.Json(LANGUAGES_JSON))
        github.on("/repos/$NAME/commits", Reply.Json(COMMITS_JSON))
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** The page, once its load has finished. The HTTP engine answers on its own thread, so the test waits for `settled`. */
    private suspend fun vm(): RepoViewModel {
        val vm = RepoViewModel(NAME, github.api, store, actions, seen) { now }
        withContext(Dispatchers.Default) { withTimeout(5_000) { vm.state.first { it.settled } } }
        return vm
    }

    private fun coreRequests() = github.requests.size

    @Test
    fun `a repository that is not kept loads the header and three sections for four requests`() =
        runTest {
            val s = vm().state.value
            assertEquals("compose", s.repo?.name)
            assertEquals(listOf("compose", "kotlin"), s.repo?.topics)
            assertEquals("# Compose\n\nA UI toolkit.", assertIs<Section.Loaded<String>>(s.readme).value)
            assertEquals(
                mapOf("Kotlin" to 8000L, "Swift" to 1500L, "Shell" to 500L),
                assertIs<Section.Loaded<Map<String, Long>>>(s.languages).value,
            )
            val commits = assertIs<Section.Loaded<List<CommitLine>>>(s.commits).value
            assertEquals(listOf("Fix the thing", "Add a test"), commits.map { it.title })
            assertEquals("abcdef1", commits.first().sha)
            assertEquals(false, s.fromSavedCopy)
            assertEquals(4, coreRequests())
            assertEquals(56, core.remaining())
        }

    @Test
    fun `a repository the list already showed needs no header request`() =
        runTest {
            seen[NAME] = SAMPLE
            vm()
            assertEquals(3, coreRequests())
            assertEquals(0, github.count("/repos/$NAME"))
        }

    @Test
    fun `with the hourly budget nearly spent only the readme is requested, and the page says why`() =
        runTest {
            seen[NAME] = SAMPLE
            repeat(52) { core.tryAcquire() }
            val s = vm().state.value
            assertIs<Section.Loaded<String>>(s.readme)
            assertIs<Section.Skipped>(s.languages)
            assertIs<Section.Skipped>(s.commits)
            assertEquals(1, github.requests.size)
        }

    @Test
    fun `a spent budget fails the header in words, not a code`() =
        runTest {
            repeat(60) { core.tryAcquire() }
            val s = vm().state.value
            assertNull(s.repo)
            assertTrue(s.headerFailure!!.startsWith("Hourly limit reached"), s.headerFailure)
            assertEquals(0, github.requests.size)
        }

    @Test
    fun `a repository that does not exist says so`() =
        runTest {
            github.on("/repos/$NAME", Reply.Status(HttpStatusCode.NotFound))
            val s = vm().state.value
            assertEquals("This repository no longer exists, or was renamed", s.headerFailure)
        }

    @Test
    fun `offline and not kept, the sections say they need a connection`() =
        runTest {
            seen[NAME] = SAMPLE
            github.on("/repos/$NAME/readme", Reply.Offline)
            github.on("/repos/$NAME/languages", Reply.Offline)
            github.on("/repos/$NAME/commits", Reply.Offline)
            val s = vm().state.value
            assertEquals(Section.Failed("Needs a connection", offline = true), s.readme)
            assertEquals(Section.Failed("Needs a connection", offline = true), s.languages)
        }

    @Test
    fun `a kept repository with a fresh copy opens with no requests at all`() =
        runTest {
            val copy =
                Snapshot(
                    takenAt = now - 1_000,
                    readme = "# Saved",
                    languages = mapOf("Kotlin" to 1L),
                    commits = listOf(CommitLine("a", "Saved commit", null, null)),
                )
            actions.save(SAMPLE, copy)
            val s = vm().state.value
            assertEquals(0, coreRequests())
            assertEquals("# Saved", assertIs<Section.Loaded<String>>(s.readme).value)
            assertTrue(s.fromSavedCopy)
            assertEquals(copy.takenAt, s.savedCopyAt)
            assertEquals("compose", s.repo?.name)
        }

    @Test
    fun `a kept repository opens its header from the kept row when the app has never seen it this session`() =
        runTest {
            actions.save(SAMPLE, Snapshot(takenAt = now, readme = "x"))
            assertEquals(
                listOf("compose", "kotlin"),
                vm()
                    .state.value.repo
                    ?.topics,
            )
            assertEquals(
                "Apache-2.0",
                vm()
                    .state.value.repo
                    ?.license
                    ?.short,
            )
        }

    @Test
    fun `offline with a stale copy keeps the copy and shows no error`() =
        runTest {
            actions.save(SAMPLE, Snapshot(takenAt = now - 3 * DAY, readme = "# Saved", languages = mapOf("Kotlin" to 1L)))
            github.on("/repos/$NAME/readme", Reply.Offline)
            github.on("/repos/$NAME/languages", Reply.Offline)
            github.on("/repos/$NAME/commits", Reply.Offline)
            val s = vm().state.value
            assertEquals("# Saved", assertIs<Section.Loaded<String>>(s.readme).value)
            assertIs<Section.Loaded<Map<String, Long>>>(s.languages)
            assertTrue(s.fromSavedCopy)
        }

    @Test
    fun `online with a stale copy refreshes it and stores the new one`() =
        runTest {
            actions.save(SAMPLE, Snapshot(takenAt = now - 3 * DAY, readme = "# Old"))
            val s = vm().state.value
            assertEquals("# Compose\n\nA UI toolkit.", assertIs<Section.Loaded<String>>(s.readme).value)
            assertEquals(false, s.fromSavedCopy)
            val stored = assertNotNull(store.get(NAME)?.snapshot)
            assertEquals("# Compose\n\nA UI toolkit.", stored.readme)
            assertEquals(now, stored.takenAt)
            assertEquals(listOf("Fix the thing", "Add a test"), stored.commits.map { it.title })
        }

    @Test
    fun `keeping stores what the page had loaded, so the copy is complete at once`() =
        runTest {
            val vm = vm()
            vm.onAction(RepoAction.Keep)
            val row = assertNotNull(store.get(NAME))
            assertTrue(row.saved)
            assertEquals("# Compose\n\nA UI toolkit.", row.snapshot?.readme)
            assertEquals(3, row.snapshot?.languages?.size)
            assertEquals(2, row.snapshot?.commits?.size)
            assertEquals(1_100, row.forks)
        }

    @Test
    fun `shelving and noting go through the actions`() =
        runTest {
            val vm = vm()
            vm.onAction(RepoAction.Keep)
            vm.onAction(RepoAction.Shelve("To read"))
            vm.onAction(RepoAction.Note("start with the runtime"))
            val row = assertNotNull(store.get(NAME))
            assertEquals("To read", row.shelf)
            assertEquals("start with the runtime", row.note)
            vm.onAction(RepoAction.Remove)
            assertEquals(false, store.get(NAME)?.saved)
        }

    @Test
    fun `failure words never show a bare status code`() {
        val all =
            com.siddharth.kmp.result.DataError.Network.entries
                .map { failureWords(it, "boom") }
        all.forEach { assertTrue(it.isNotBlank()) }
        assertEquals("Needs a connection", failureWords(com.siddharth.kmp.result.DataError.Network.NO_INTERNET, "x"))
    }
}
