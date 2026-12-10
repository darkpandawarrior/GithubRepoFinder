package com.pandalai.githubrepofinder.shared.github

import com.siddharth.kmp.network.createHttpClient
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val JSON = headersOf(HttpHeaders.ContentType, "application/json")

private const val PAGE =
    """{"total_count":3400000,"incomplete_results":false,"items":[{"id":1,"name":"compose","full_name":"JetBrains/compose",
"owner":{"login":"JetBrains","avatar_url":"u"},"description":"UI","stargazers_count":15000,"forks_count":1100,"language":"Kotlin",
"html_url":"https://github.com/JetBrains/compose","updated_at":"2026-01-01T00:00:00Z","ignored_field":true}]}"""

class GithubApiTest {
    private fun api(
        limiter: RateLimiter = RateLimiter(),
        handler: io.ktor.client.engine.mock.MockRequestHandleScope.(
            io.ktor.client.request.HttpRequestData,
        ) -> io.ktor.client.request.HttpResponseData,
    ): Pair<GithubApi, MutableList<io.ktor.client.request.HttpRequestData>> {
        val seen = mutableListOf<io.ktor.client.request.HttpRequestData>()
        val engine =
            MockEngine { request ->
                seen += request
                handler(request)
            }
        return GithubApi(createHttpClient(engine = engine, retry = false), limiter) to seen
    }

    @Test
    fun `search sends the documented parameters and parses a page`() =
        runTest {
            val (api, seen) = api { respond(PAGE, HttpStatusCode.OK, JSON) }
            val r = api.search("compose", SearchSort.STARS, SortOrder.DESC, page = 3)
            val page = assertIs<Result.Success<SearchPage>>(r).data
            assertEquals("JetBrains/compose", page.items.single().fullName)
            assertEquals(100, page.lastPage)
            assertTrue(page.capped)
            val url = seen.single().url
            assertEquals("compose", url.parameters["q"])
            assertEquals("stars", url.parameters["sort"])
            assertEquals("desc", url.parameters["order"])
            assertEquals("10", url.parameters["per_page"])
            assertEquals("3", url.parameters["page"])
        }

    @Test
    fun `best match sends no sort or order`() =
        runTest {
            val (api, seen) = api { respond(PAGE, HttpStatusCode.OK, JSON) }
            api.search("compose", SearchSort.BEST_MATCH, SortOrder.DESC, page = 1)
            assertNull(seen.single().url.parameters["sort"])
            assertNull(seen.single().url.parameters["order"])
        }

    @Test
    fun `the eleventh search in a minute is refused locally without a request`() =
        runTest {
            val (api, seen) = api(RateLimiter(perMinute = 2, now = { 5_000L })) { respond(PAGE, HttpStatusCode.OK, JSON) }
            repeat(2) { api.search("a", SearchSort.STARS, SortOrder.DESC, 1) }
            val r = api.search("a", SearchSort.STARS, SortOrder.DESC, 1)
            val failure = assertIs<Result.Failure<ApiFailure>>(r).error
            assertEquals(DataError.Network.TOO_MANY_REQUESTS, failure.error)
            assertEquals(60_000, failure.retryAfterMillis)
            assertEquals(2, seen.size)
        }

    @Test
    fun `a 403 from GitHub maps to FORBIDDEN and a 422 to UNKNOWN`() =
        runTest {
            val (api, _) = api { respondError(HttpStatusCode.Forbidden) }
            assertEquals(
                DataError.Network.FORBIDDEN,
                assertIs<Result.Failure<ApiFailure>>(api.search("x", SearchSort.STARS, SortOrder.DESC, 1)).error.error,
            )
            assertEquals(DataError.Network.UNKNOWN, statusToError(HttpStatusCode.UnprocessableEntity))
        }

    @Test
    fun `star sends the token as a bearer header and succeeds on 204`() =
        runTest {
            val (api, seen) = api { respond("", HttpStatusCode.NoContent) }
            assertIs<Result.Success<Unit>>(api.star("JetBrains/compose", "tok"))
            val req = seen.single()
            assertEquals(HttpMethod.Put, req.method)
            assertEquals("Bearer tok", req.headers[HttpHeaders.Authorization])
            assertTrue(req.url.encodedPath.endsWith("/user/starred/JetBrains/compose"))
        }

    @Test
    fun `search never sends the token`() =
        runTest {
            val (api, seen) = api { respond(PAGE, HttpStatusCode.OK, JSON) }
            api.search("x", SearchSort.STARS, SortOrder.DESC, 1)
            assertNull(seen.single().headers[HttpHeaders.Authorization])
        }
}
