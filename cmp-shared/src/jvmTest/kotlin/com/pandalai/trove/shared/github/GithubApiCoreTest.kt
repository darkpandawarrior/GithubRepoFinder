package com.pandalai.trove.shared.github

import com.pandalai.trove.shared.ui.COMMITS_JSON
import com.pandalai.trove.shared.ui.FakeGithub
import com.pandalai.trove.shared.ui.LANGUAGES_JSON
import com.pandalai.trove.shared.ui.REPO_JSON
import com.pandalai.trove.shared.ui.Reply
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GithubApiCoreTest {
    private var now = 0L
    private val core = RateLimiter(perMinute = 3, now = { now }, windowMillis = 3_600_000L)
    private val github = FakeGithub(coreLimiter = core)

    @Test
    fun `the repository carries topics, licence, issues and push time`() =
        runTest {
            github.on("/repos/JetBrains/compose", Reply.Json(REPO_JSON))
            val repo = assertIs<Result.Success<Repo>>(github.api.repo("JetBrains/compose")).data
            assertEquals(listOf("compose", "kotlin"), repo.topics)
            assertEquals("Apache-2.0", repo.license?.short)
            assertEquals(42, repo.openIssues)
            assertEquals("2026-12-09T00:00:00Z", repo.pushedAt)
        }

    @Test
    fun `an unclassified licence falls back to its name`() {
        assertEquals("Other licence", License(spdxId = "NOASSERTION", name = "Other licence").short)
        assertEquals(null, License().short)
    }

    @Test
    fun `the readme is asked for raw and returned as text`() =
        runTest {
            github.on("/repos/a/b/readme", Reply.Text("# Hello\n"))
            val md = assertIs<Result.Success<String>>(github.api.readme("a/b")).data
            assertEquals("# Hello\n", md)
            assertEquals("application/vnd.github.raw+json", github.requests.single().headers["Accept"])
        }

    @Test
    fun `languages come back as bytes per language`() =
        runTest {
            github.on("/repos/a/b/languages", Reply.Json(LANGUAGES_JSON))
            val langs = assertIs<Result.Success<Map<String, Long>>>(github.api.languages("a/b")).data
            assertEquals(8000L, langs["Kotlin"])
        }

    @Test
    fun `commits ask for five by default`() =
        runTest {
            github.on("/repos/a/b/commits", Reply.Json(COMMITS_JSON))
            val commits = assertIs<Result.Success<List<CommitItem>>>(github.api.commits("a/b")).data
            assertEquals(2, commits.size)
            assertEquals(
                "5",
                github.requests
                    .single()
                    .url.parameters["per_page"],
            )
        }

    @Test
    fun `every repository request spends the hourly budget and the fourth is refused before it is sent`() =
        runTest {
            github.on("/repos/a/b", Reply.Json(REPO_JSON))
            github.on("/repos/a/b/readme", Reply.Text("x"))
            github.on("/repos/a/b/languages", Reply.Json(LANGUAGES_JSON))
            github.api.repo("a/b")
            github.api.readme("a/b")
            github.api.languages("a/b")
            val refused = github.api.commits("a/b")
            val failure = assertIs<Result.Failure<ApiFailure>>(refused).error
            assertEquals(DataError.Network.TOO_MANY_REQUESTS, failure.error)
            assertTrue(failure.retryAfterMillis > 0)
            assertTrue(failure.message.startsWith("Hourly limit reached"), failure.message)
            assertEquals(3, github.requests.size)
        }

    @Test
    fun `a slot opens when the hour has passed`() =
        runTest {
            github.on("/repos/a/b/readme", Reply.Text("x"))
            repeat(3) { github.api.readme("a/b") }
            now = 3_600_000L + 1
            assertIs<Result.Success<String>>(github.api.readme("a/b"))
        }

    @Test
    fun `a missing repository is a not found, not a crash`() =
        runTest {
            val r = github.api.repo("no/such")
            assertEquals(DataError.Network.NOT_FOUND, assertIs<Result.Failure<ApiFailure>>(r).error.error)
        }
}
