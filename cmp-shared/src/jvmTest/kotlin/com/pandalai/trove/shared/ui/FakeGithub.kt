package com.pandalai.trove.shared.ui

import com.pandalai.trove.shared.github.GithubApi
import com.pandalai.trove.shared.github.RateLimiter
import com.siddharth.kmp.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException

internal val JSON_HEADERS = headersOf(HttpHeaders.ContentType, "application/json")
private val TEXT_HEADERS = headersOf(HttpHeaders.ContentType, "text/plain")

/** What a [FakeGithub] answers for one path, or how it fails. */
internal sealed interface Reply {
    data class Json(
        val body: String,
    ) : Reply

    data class Text(
        val body: String,
    ) : Reply

    data class Status(
        val code: HttpStatusCode,
    ) : Reply

    /** No network at all. */
    data object Offline : Reply
}

internal fun searchPage(
    total: Int = 3_400_000,
    vararg names: String = arrayOf("JetBrains/compose"),
): String {
    val items =
        names.mapIndexed { i, full ->
            val (owner, name) = full.split('/')
            """{"id":${i + 1},"name":"$name","full_name":"$full","owner":{"login":"$owner"},"description":"d","stargazers_count":${1000 - i},
"forks_count":10,"language":"Kotlin","html_url":"https://github.com/$full","topics":["kotlin"],"open_issues_count":3,
"pushed_at":"2026-12-09T00:00:00Z","created_at":"2026-12-05T00:00:00Z","license":{"spdx_id":"MIT","name":"MIT License"}}"""
        }
    return """{"total_count":$total,"incomplete_results":false,"items":[${items.joinToString(",")}]}"""
}

internal const val REPO_JSON =
    """{"id":7,"name":"compose","full_name":"JetBrains/compose","owner":{"login":"JetBrains"},"description":"UI","stargazers_count":15000,
"forks_count":1100,"language":"Kotlin","html_url":"https://github.com/JetBrains/compose","topics":["compose","kotlin"],"open_issues_count":42,
"pushed_at":"2026-12-09T00:00:00Z","created_at":"2020-01-01T00:00:00Z","license":{"spdx_id":"Apache-2.0","name":"Apache License 2.0"}}"""

internal const val LANGUAGES_JSON = """{"Kotlin":8000,"Swift":1500,"Shell":500}"""

internal const val COMMITS_JSON =
    """[{"sha":"abcdef123456","commit":{"message":"Fix the thing\n\nlong body","author":{"name":"Ada","date":"2026-12-09T10:00:00Z"}}},
{"sha":"1234567abcdef","commit":{"message":"Add a test","author":{"name":"Bob","date":"2026-12-08T10:00:00Z"}}}]"""

/** A GitHub that answers from a table and remembers every request, so a test can count what the app spent. */
internal class FakeGithub(
    private val routes: MutableMap<String, Reply> = mutableMapOf(),
    searchLimiter: RateLimiter = RateLimiter(),
    coreLimiter: RateLimiter = RateLimiter(perMinute = 60, windowMillis = 3_600_000L),
) {
    val requests = mutableListOf<HttpRequestData>()

    fun on(
        path: String,
        reply: Reply,
    ) {
        routes[path] = reply
    }

    fun count(path: String) = requests.count { it.url.encodedPath == path }

    val client: HttpClient =
        createHttpClient(
            engine =
                MockEngine { request ->
                    requests += request
                    when (val reply = routes[request.url.encodedPath] ?: Reply.Status(HttpStatusCode.NotFound)) {
                        is Reply.Json -> respond(reply.body, HttpStatusCode.OK, JSON_HEADERS)
                        is Reply.Text -> respond(reply.body, HttpStatusCode.OK, TEXT_HEADERS)
                        is Reply.Status -> respondError(reply.code)
                        Reply.Offline -> throw IOException("no route to host")
                    }
                },
            retry = false,
        )

    val api = GithubApi(client = client, limiter = searchLimiter, coreLimiter = coreLimiter)
}
