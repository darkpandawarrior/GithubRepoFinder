package com.pandalai.githubrepofinder.shared.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The few fields of GitHub's repository object the app shows. Everything else in the payload is ignored. */
@Serializable
data class Repo(
    val id: Long,
    @SerialName("full_name") val fullName: String,
    val name: String,
    val owner: Owner,
    val description: String? = null,
    @SerialName("stargazers_count") val stars: Int = 0,
    @SerialName("forks_count") val forks: Int = 0,
    val language: String? = null,
    @SerialName("html_url") val htmlUrl: String,
    @SerialName("updated_at") val updatedAt: String? = null,
)

@Serializable
data class Owner(
    val login: String,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class SearchResponse(
    @SerialName("total_count") val totalCount: Int,
    @SerialName("incomplete_results") val incompleteResults: Boolean = false,
    val items: List<Repo> = emptyList(),
)

/** One page the UI can show: the 10 items, the real total, and how much of it GitHub will actually serve. */
data class SearchPage(
    val items: List<Repo>,
    val page: Int,
    val totalCount: Int,
    val incomplete: Boolean,
) {
    val reachableResults: Int get() = SearchLimits.reachable(totalCount)
    val lastPage: Int get() = SearchLimits.lastPage(totalCount)
    val capped: Boolean get() = totalCount > SearchLimits.MAX_RESULTS
}

/** What GitHub's search endpoint accepts for `sort`. Only these sort on the server; the rest is the page's own order. */
enum class SearchSort(
    val param: String?,
    val label: String,
) {
    BEST_MATCH(null, "Best match"),
    STARS("stars", "Stars"),
    FORKS("forks", "Forks"),
    UPDATED("updated", "Recently updated"),
}

enum class SortOrder(
    val param: String,
    val label: String,
) {
    DESC("desc", "High to low"),
    ASC("asc", "Low to high"),
}

@Serializable
data class RateLimitResponse(
    val resources: RateLimitResources,
)

@Serializable
data class RateLimitResources(
    val search: SearchBudget,
)

/** GitHub's view of the search budget: [remaining] of [limit], refilling at epoch second [reset]. */
@Serializable
data class SearchBudget(
    val limit: Int,
    val remaining: Int,
    val reset: Long,
)
