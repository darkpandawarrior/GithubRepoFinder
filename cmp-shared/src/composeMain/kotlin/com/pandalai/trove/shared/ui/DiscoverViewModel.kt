package com.pandalai.trove.shared.ui

import androidx.lifecycle.viewModelScope
import com.pandalai.trove.shared.github.ApiFailure
import com.pandalai.trove.shared.github.GithubApi
import com.pandalai.trove.shared.github.Repo
import com.pandalai.trove.shared.github.SearchLimits
import com.pandalai.trove.shared.github.SearchSort
import com.pandalai.trove.shared.github.SortOrder
import com.pandalai.trove.shared.github.TrendWindow
import com.pandalai.trove.shared.github.trendingQuery
import com.siddharth.kmp.mvi.BaseViewModel
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** What the Trending list on Discover is showing. */
enum class DiscoverView { LOADING, CONTENT, EMPTY, OFFLINE, BUDGET, ERROR }

data class DiscoverState(
    val window: TrendWindow = TrendWindow.WEEK,
    val language: String? = null,
    val items: List<Repo> = emptyList(),
    /** The next page to ask GitHub for; 1 until the first page has arrived. */
    val nextPage: Int = 1,
    val totalCount: Int = 0,
    val loading: Boolean = false,
    val failure: ApiFailure? = null,
    val fetchedAt: Instant? = null,
) {
    val canLoadMore: Boolean get() = items.isNotEmpty() && !loading && nextPage <= SearchLimits.lastPage(totalCount)

    val view: DiscoverView
        get() =
            when {
                items.isNotEmpty() -> DiscoverView.CONTENT
                loading || (failure == null && fetchedAt == null) -> DiscoverView.LOADING
                failure?.error == DataError.Network.NO_INTERNET -> DiscoverView.OFFLINE
                failure?.error == DataError.Network.TOO_MANY_REQUESTS -> DiscoverView.BUDGET
                failure != null -> DiscoverView.ERROR
                else -> DiscoverView.EMPTY
            }
}

sealed interface DiscoverAction {
    data class Window(
        val window: TrendWindow,
    ) : DiscoverAction

    data class Language(
        val language: String?,
    ) : DiscoverAction

    data object LoadMore : DiscoverAction

    /** Ask again, ignoring the cache. */
    data object Refresh : DiscoverAction
}

/** One window and language, as last fetched. Held in memory for [ttl], so flipping chips back and forth spends nothing. */
class TrendingCache(
    private val ttl: Duration = 5.minutes,
    private val now: () -> Instant = { Clock.System.now() },
) {
    private data class Key(
        val window: TrendWindow,
        val language: String?,
    )

    private val entries = mutableMapOf<Key, DiscoverState>()

    fun get(
        window: TrendWindow,
        language: String?,
    ): DiscoverState? = entries[Key(window, language)]?.takeIf { it.fetchedAt != null && now() - it.fetchedAt < ttl }

    fun put(state: DiscoverState) {
        entries[Key(state.window, state.language)] = state
    }
}

/**
 * Trending on Discover: one search per window and language, ten repositories a page, never more than the budget allows.
 * It asks for nothing until [start] is called by the screen, so the app never spends a search before the user sees it.
 */
class DiscoverViewModel(
    private val api: GithubApi,
    private val cache: TrendingCache = TrendingCache(),
    private val now: () -> Instant = { Clock.System.now() },
    private val onSeen: (Repo) -> Unit = {},
) : BaseViewModel<DiscoverState, Unit, DiscoverAction>(DiscoverState()) {
    private var job: Job? = null
    private var started = false

    /** Loads the first page the first time the Discover tab is shown. Later calls do nothing. */
    fun start() {
        if (started) return
        started = true
        select(currentState.window, currentState.language, force = false)
    }

    override fun onAction(action: DiscoverAction) {
        when (action) {
            is DiscoverAction.Window ->
                if (action.window !=
                    currentState.window
                ) {
                    select(action.window, currentState.language, force = false)
                }
            is DiscoverAction.Language ->
                if (action.language !=
                    currentState.language
                ) {
                    select(currentState.window, action.language, force = false)
                }
            DiscoverAction.LoadMore -> if (currentState.canLoadMore) fetch(currentState.nextPage)
            DiscoverAction.Refresh -> select(currentState.window, currentState.language, force = true)
        }
    }

    private fun select(
        window: TrendWindow,
        language: String?,
        force: Boolean,
    ) {
        job?.cancel()
        val cached = if (force) null else cache.get(window, language)
        if (cached != null) {
            setState { cached }
            return
        }
        setState { DiscoverState(window = window, language = language, loading = true) }
        fetch(1)
    }

    private fun fetch(page: Int) {
        val s = currentState
        job?.cancel()
        setState { copy(loading = true, failure = null) }
        job =
            viewModelScope.launch {
                val query = trendingQuery(s.window, s.language, now())
                when (val r = api.search(query, SearchSort.STARS, SortOrder.DESC, page)) {
                    is Result.Success -> {
                        r.data.items.forEach(onSeen)
                        setState {
                            copy(
                                items = if (page == 1) r.data.items else items + r.data.items,
                                nextPage = page + 1,
                                totalCount = r.data.totalCount,
                                loading = false,
                                fetchedAt = now(),
                            )
                        }
                        cache.put(currentState)
                    }
                    is Result.Failure -> setState { copy(loading = false, failure = r.error, fetchedAt = fetchedAt ?: now()) }
                }
            }
    }
}
