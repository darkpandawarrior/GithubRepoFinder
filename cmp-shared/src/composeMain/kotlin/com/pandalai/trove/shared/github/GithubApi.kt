package com.pandalai.trove.shared.github

import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import com.siddharth.kmp.result.asEmpty
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.put
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException

private const val MillisPerSecond = 1000L
private const val MillisPerMinute = 60_000L

/** Commits shown under "Recent activity". */
const val ActivityCount = 5

/** A failed call. [retryAfterMillis] is set when the limiter, not GitHub, refused it. */
data class ApiFailure(
    val error: DataError.Network,
    val retryAfterMillis: Long = 0,
    val message: String = error.name,
)

/**
 * The only two things the app asks of GitHub: repository search (anonymous, spends the 10-a-minute search
 * budget) and starring (only with a token the user typed in settings, never sent to search).
 */
class GithubApi(
    private val client: HttpClient,
    private val limiter: RateLimiter,
    private val baseUrl: String = "https://api.github.com",
    /** The 60-an-hour core budget that repository, README, language and commit requests spend. */
    val coreLimiter: RateLimiter = CoreLimits.newLimiter(),
) {
    suspend fun search(
        query: String,
        sort: SearchSort,
        order: SortOrder,
        page: Int,
    ): Result<SearchPage, ApiFailure> {
        val wait = limiter.tryAcquire()
        if (wait > 0) {
            val seconds = (wait + MillisPerSecond - 1) / MillisPerSecond
            return Result.Failure(ApiFailure(DataError.Network.TOO_MANY_REQUESTS, wait, "Search budget used; next slot in ${seconds}s"))
        }
        return guarded {
            val response =
                client
                    .get("$baseUrl/search/repositories") {
                        header(HttpHeaders.Accept, "application/vnd.github+json")
                        parameter("q", query)
                        sort.param?.let {
                            parameter("sort", it)
                            parameter("order", order.param)
                        }
                        parameter("per_page", SearchLimits.PER_PAGE)
                        parameter("page", page)
                    }.body<SearchResponse>()
            SearchPage(response.items, page, response.totalCount, response.incompleteResults)
        }
    }

    /** One repository by name, for a deep link to a repo the search has not shown. Core API, not the search budget. */
    suspend fun repo(fullName: String): Result<Repo, ApiFailure> =
        core {
            client
                .get("$baseUrl/repos/$fullName") {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                }.body<Repo>()
        }

    /** The README as raw Markdown, whatever file name or format it has on GitHub. */
    suspend fun readme(fullName: String): Result<String, ApiFailure> =
        core {
            client
                .get("$baseUrl/repos/$fullName/readme") {
                    header(HttpHeaders.Accept, "application/vnd.github.raw+json")
                }.bodyAsText()
        }

    /** Bytes of code per language, in GitHub's own order (largest first). */
    suspend fun languages(fullName: String): Result<Map<String, Long>, ApiFailure> =
        core {
            client
                .get("$baseUrl/repos/$fullName/languages") {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                }.body<Map<String, Long>>()
        }

    /** The latest [count] commits on the default branch. */
    suspend fun commits(
        fullName: String,
        count: Int = ActivityCount,
    ): Result<List<CommitItem>, ApiFailure> =
        core {
            client
                .get("$baseUrl/repos/$fullName/commits") {
                    header(HttpHeaders.Accept, "application/vnd.github+json")
                    parameter("per_page", count)
                }.body<List<CommitItem>>()
        }

    /** Spends one slot of the core budget, or says when the next one opens. */
    private suspend fun <T> core(block: suspend () -> T): Result<T, ApiFailure> {
        val wait = coreLimiter.tryAcquire()
        if (wait > 0) {
            val minutes = (wait + MillisPerMinute - 1) / MillisPerMinute
            return Result.Failure(ApiFailure(DataError.Network.TOO_MANY_REQUESTS, wait, "Hourly limit reached; next slot in $minutes min"))
        }
        return guarded(block)
    }

    /** GitHub's own count of the search budget left. `/rate_limit` is free: it does not spend a search. */
    suspend fun searchBudget(): Result<SearchBudget, ApiFailure> =
        guarded {
            val body =
                client
                    .get("$baseUrl/rate_limit") {
                        header(HttpHeaders.Accept, "application/vnd.github+json")
                    }.body<RateLimitResponse>()
            body.resources.search
        }

    /** `PUT /user/starred/{owner}/{repo}`: 204 on success. Idempotent, so a replayed op is harmless. */
    suspend fun star(
        fullName: String,
        token: String,
    ): Result<Unit, ApiFailure> =
        guarded {
            client.put("$baseUrl/user/starred/$fullName") {
                bearerAuth(token)
                header(HttpHeaders.Accept, "application/vnd.github+json")
                header(HttpHeaders.ContentLength, "0")
            }
        }.asEmpty()

    suspend fun unstar(
        fullName: String,
        token: String,
    ): Result<Unit, ApiFailure> =
        guarded {
            client.delete("$baseUrl/user/starred/$fullName") {
                bearerAuth(token)
                header(HttpHeaders.Accept, "application/vnd.github+json")
            }
        }.asEmpty()

    @Suppress("TooGenericExceptionCaught") // every transport failure maps to a DataError; cancellation is rethrown
    private suspend fun <T> guarded(block: suspend () -> T): Result<T, ApiFailure> =
        try {
            Result.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: ResponseException) {
            Result.Failure(ApiFailure(statusToError(e.response.status), message = e.response.status.description))
        } catch (e: SerializationException) {
            Result.Failure(ApiFailure(DataError.Network.SERIALIZATION, message = e.message ?: "bad payload"))
        } catch (e: Exception) {
            Result.Failure(ApiFailure(DataError.Network.NO_INTERNET, message = e.message ?: "no connection"))
        }
}

internal fun statusToError(status: HttpStatusCode): DataError.Network =
    when (status) {
        HttpStatusCode.Unauthorized -> DataError.Network.UNAUTHORIZED
        HttpStatusCode.Forbidden -> DataError.Network.FORBIDDEN
        HttpStatusCode.NotFound -> DataError.Network.NOT_FOUND
        HttpStatusCode.RequestTimeout -> DataError.Network.REQUEST_TIMEOUT
        HttpStatusCode.Conflict -> DataError.Network.CONFLICT
        HttpStatusCode.TooManyRequests -> DataError.Network.TOO_MANY_REQUESTS
        else -> if (status.value >= HttpStatusCode.InternalServerError.value) DataError.Network.SERVER_ERROR else DataError.Network.UNKNOWN
    }
