package com.pandalai.githubrepofinder.shared.ui

import androidx.lifecycle.viewModelScope
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.github.ApiFailure
import com.pandalai.githubrepofinder.shared.github.Repo
import com.pandalai.githubrepofinder.shared.github.SearchLimits
import com.pandalai.githubrepofinder.shared.github.SearchPage
import com.pandalai.githubrepofinder.shared.github.SearchSort
import com.pandalai.githubrepofinder.shared.github.SortOrder
import com.siddharth.kmp.common.AppLog
import com.siddharth.kmp.mvi.BaseViewModel
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import com.siddharth.kmp.store.Connectivity
import com.siddharth.kmp.store.DecisionEngine
import com.siddharth.kmp.store.ErrorKind
import com.siddharth.kmp.store.ScreenState
import com.siddharth.kmp.store.StoreData
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** What the search screen is showing. [screen] is the toolkit's `DecisionEngine` verdict on the raw facts below it. */
data class SearchState(
    val draft: String = "",
    val query: String = "",
    val sort: SearchSort = SearchSort.STARS,
    val order: SortOrder = SortOrder.DESC,
    val page: Int = 1,
    val result: SearchPage? = null,
    val loading: Boolean = false,
    val failure: ApiFailure? = null,
    val fetchedAt: Instant? = null,
    val screen: ScreenState<List<Repo>> = ScreenState.Empty,
) {
    val canGoBack: Boolean get() = page > 1 && !loading
    val canGoForward: Boolean get() = result != null && page < result.lastPage && !loading
}

sealed interface SearchAction {
    data class Draft(
        val text: String,
    ) : SearchAction

    data object Submit : SearchAction

    data class Sort(
        val sort: SearchSort,
    ) : SearchAction

    data class Order(
        val order: SortOrder,
    ) : SearchAction

    data class GoTo(
        val page: Int,
    ) : SearchAction

    data object Retry : SearchAction
}

sealed interface SearchEffect {
    /** The limiter refused the call; the search will be possible again in [waitMillis]. */
    data class BudgetSpent(
        val waitMillis: Long,
    ) : SearchEffect
}

private class ApiException(
    val failure: ApiFailure,
) : Exception(failure.message)

class SearchViewModel(
    private val container: AppContainer,
) : BaseViewModel<SearchState, SearchEffect, SearchAction>(SearchState()) {
    private var job: Job? = null

    override fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.Draft -> setState { copy(draft = action.text) }
            SearchAction.Submit -> startSearch(currentState.draft.trim())
            is SearchAction.Sort -> if (action.sort != currentState.sort) restart { copy(sort = action.sort) }
            is SearchAction.Order -> if (action.order != currentState.order) restart { copy(order = action.order) }
            is SearchAction.GoTo -> goTo(action.page)
            SearchAction.Retry -> load(currentState.page)
        }
    }

    private fun startSearch(text: String) {
        if (text.isEmpty()) return
        setState { copy(query = text, page = 1, result = null, failure = null) }
        load(1)
    }

    private fun restart(change: SearchState.() -> SearchState) {
        setState { change().copy(page = 1) }
        if (currentState.query.isNotEmpty()) load(1)
    }

    private fun goTo(page: Int) {
        val last = currentState.result?.lastPage ?: return
        if (page in 1..last && page != currentState.page) load(page)
    }

    private fun load(page: Int) {
        val s = currentState
        if (s.query.isEmpty()) return
        job?.cancel()
        setState { copy(loading = true, failure = null, page = page).withScreen() }
        job =
            viewModelScope.launch {
                when (val r = container.api.search(s.query, s.sort, s.order, page)) {
                    is Result.Success -> {
                        r.data.items.forEach { container.seen[it.fullName] = it }
                        setState { copy(loading = false, result = r.data, fetchedAt = Clock.System.now()).withScreen() }
                    }
                    is Result.Failure -> {
                        AppLog.w("page $page failed: ${r.error.error} ${r.error.message}", tag = "Search")
                        setState { copy(loading = false, failure = r.error).withScreen() }
                        if (r.error.retryAfterMillis > 0) emitEffect(SearchEffect.BudgetSpent(r.error.retryAfterMillis))
                    }
                }
            }
    }

    /** The one place raw facts become a [ScreenState]: loading, empty, no network, error or content. */
    private fun SearchState.withScreen(): SearchState =
        copy(
            screen =
                DecisionEngine.decide(
                    storeData =
                        StoreData(
                            data = result?.items,
                            error = failure?.let { ApiException(it) },
                            fetchedAt = fetchedAt,
                            isRefreshing = loading,
                        ),
                    connectivity = if (failure?.error == DataError.Network.NO_INTERNET) Connectivity.Offline else Connectivity.Online,
                    ttl = 5.minutes,
                    now = Clock.System.now(),
                    classify = {
                        if ((it as? ApiException)?.failure?.error ==
                            DataError.Network.NO_INTERNET
                        ) {
                            ErrorKind.Network
                        } else {
                            ErrorKind.Other
                        }
                    },
                ),
        )

    companion object {
        const val PAGE_SIZE = SearchLimits.PER_PAGE
    }
}
