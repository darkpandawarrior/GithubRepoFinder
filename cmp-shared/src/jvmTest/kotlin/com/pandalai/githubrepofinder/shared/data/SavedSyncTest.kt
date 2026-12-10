package com.pandalai.githubrepofinder.shared.data

import com.pandalai.githubrepofinder.shared.github.GithubApi
import com.pandalai.githubrepofinder.shared.github.Owner
import com.pandalai.githubrepofinder.shared.github.RateLimiter
import com.pandalai.githubrepofinder.shared.github.Repo
import com.siddharth.kmp.network.createHttpClient
import com.siddharth.kmp.offlinesync.Clock
import com.siddharth.kmp.offlinesync.OutboxStatus
import com.siddharth.kmp.offlinesync.SyncEngine
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private val REPO =
    Repo(7, "JetBrains/compose", "compose", Owner("JetBrains"), "UI", 15000, 1100, "Kotlin", "https://github.com/JetBrains/compose")

/**
 * The saved-repository path against real SQLite (Room 3 on the bundled driver): the row and its outbox op are written
 * together, and the sync engine drains the op to a mocked GitHub.
 */
class SavedSyncTest {
    private var now = 1_000L
    private val clock = Clock { now }
    private val file = File.createTempFile("saved", ".db")
    private val db = buildAppDatabase(file.path)
    private val store = RoomSavedStore(db, "test")
    private val actions = SavedActions(store, clock)
    private val calls = mutableListOf<Pair<HttpMethod, String>>()
    private var starring = true
    private var token: String? = "tok"
    private var status = HttpStatusCode.NoContent

    private fun engine(): SyncEngine<SavedRepo, NoAttachment> {
        val mock =
            MockEngine { request ->
                calls += request.method to request.url.encodedPath
                if (status.value >= 400) respondError(status) else respond("", status)
            }
        val api = GithubApi(createHttpClient(engine = mock, retry = false), RateLimiter())
        return SyncEngine(store, GithubRemote(api, { token }, { starring }), clock, SavedPolicy, random = { 0.0 })
    }

    @AfterTest
    fun close() {
        db.close()
        file.delete()
    }

    @Test
    fun `saving writes the row and a save op together`() =
        runTest {
            actions.save(REPO)
            assertEquals(listOf("JetBrains/compose"), store.observeSaved().first().map { it.fullName })
            val ops = store.observeOutbox().first()
            assertEquals(listOf(SavedOps.SAVE), ops.map { it.op.kind })
            assertEquals("JetBrains/compose", ops.single().op.entityId)
        }

    @Test
    fun `a save drains without any network call`() =
        runTest {
            actions.save(REPO)
            engine().syncNow(force = true)
            assertTrue(store.observeOutbox().first().isEmpty())
            assertTrue(calls.isEmpty())
        }

    @Test
    fun `unsaving hides the row but keeps it for a pending star`() =
        runTest {
            actions.save(REPO)
            actions.unsave(REPO.fullName)
            assertTrue(store.observeSaved().first().isEmpty())
            assertNotNull(store.get(REPO.fullName))
        }

    @Test
    fun `a star reaches GitHub when starring is on and a token is set`() =
        runTest {
            actions.save(REPO)
            actions.setStarred(REPO.fullName, true)
            engine().syncNow(force = true)
            assertEquals(listOf(HttpMethod.Put to "/user/starred/JetBrains/compose"), calls)
            assertTrue(store.observeOutbox().first().isEmpty())
            assertEquals(true, store.get(REPO.fullName)?.starred)
        }

    @Test
    fun `with starring off the star stays queued and nothing is sent`() =
        runTest {
            starring = false
            actions.save(REPO)
            actions.setStarred(REPO.fullName, true)
            engine().syncNow(force = true)
            assertTrue(calls.isEmpty())
            val left = store.observeOutbox().first()
            assertEquals(listOf(SavedOps.STAR), left.map { it.op.kind })
            assertEquals(OutboxStatus.PENDING, left.single().status)
        }

    @Test
    fun `with no token the star stays queued and nothing is sent`() =
        runTest {
            token = null
            actions.save(REPO)
            actions.setStarred(REPO.fullName, true)
            engine().syncNow(force = true)
            assertTrue(calls.isEmpty())
            assertEquals(1, store.observeOutbox().first().size)
        }

    @Test
    fun `a refused token sets the star aside instead of retrying forever`() =
        runTest {
            status = HttpStatusCode.Unauthorized
            actions.save(REPO)
            actions.setStarred(REPO.fullName, true)
            engine().syncNow(force = true)
            val entry = store.observeOutbox().first().single()
            assertEquals(OutboxStatus.DEAD, entry.status)
        }

    @Test
    fun `star then unstar go out in order`() =
        runTest {
            actions.save(REPO)
            actions.setStarred(REPO.fullName, true)
            actions.setStarred(REPO.fullName, false)
            engine().syncNow(force = true)
            engine().syncNow(force = true)
            assertEquals(listOf(HttpMethod.Put, HttpMethod.Delete), calls.map { it.first })
        }

    @Test
    fun `saves survive closing and reopening the database`() =
        runTest {
            actions.save(REPO)
            db.close()
            val reopened = buildAppDatabase(file.path)
            try {
                assertEquals(1, RoomSavedStore(reopened, "again").observeSaved().first().size)
            } finally {
                reopened.close()
            }
        }
}
