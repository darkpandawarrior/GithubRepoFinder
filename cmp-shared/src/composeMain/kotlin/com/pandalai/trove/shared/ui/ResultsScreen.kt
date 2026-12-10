package com.pandalai.trove.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.github.ApiFailure
import com.pandalai.trove.shared.github.Repo
import com.pandalai.trove.shared.github.SearchLimits
import com.pandalai.trove.shared.github.SearchSort
import com.pandalai.trove.shared.github.SortOrder
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.LoadingState
import com.siddharth.kmp.designsystem.PageHeader
import com.siddharth.kmp.designsystem.StatusBanner
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.designsystem.TagChip
import com.siddharth.kmp.store.ScreenState
import kotlinx.coroutines.delay

/**
 * One search, honestly: the real total, what GitHub will serve (a cap of 1,000), the sort, the page, and the budget left.
 * [query] arrives from Discover (a typed search or a topic); the shared [SearchViewModel] runs it once.
 */
@Composable
fun ResultsScreen(
    app: AppContainer,
    query: String,
    onOpen: (Repo) -> Unit,
    modifier: Modifier = Modifier,
    vm: SearchViewModel = app.search,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val saved by remember { app.store.observeSaved() }.collectAsState(initial = emptyList())
    val keptNames = remember(saved) { saved.mapTo(mutableSetOf()) { it.fullName } }
    LaunchedEffect(query) {
        if (state.query != query) {
            vm.onAction(SearchAction.Draft(query))
            vm.onAction(SearchAction.Submit)
        }
    }
    // The limiter is a plain object; a one-second tick makes the budget line recompose as slots free up.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            tick++
        }
    }
    // `state.result` is a key because a fast answer takes `loading` false -> true -> false between two frames, which leaves
    // the other keys unchanged and the line one search behind until the next tick.
    val remaining = remember(tick, state.loading, state.page, state.result) { app.limiter.remaining() }
    val waitSeconds = remember(tick, state.loading) { (app.limiter.waitMillis() + 999) / 1000 }

    Column(
        modifier.fillMaxSize().padding(horizontal = DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
    ) {
        PageHeader(
            title = query,
            eyebrow = "Results",
            subtitle =
                "$remaining of ${SearchLimits.UNAUTHENTICATED_PER_MINUTE} searches left this minute" +
                    if (remaining == 0) " (next in ${waitSeconds}s)" else "",
            modifier = Modifier.padding(top = DesignTokens.Spacing.l),
        )
        OutlinedTextField(
            value = state.draft,
            onValueChange = { vm.onAction(SearchAction.Draft(it)) },
            label = { Text("Refine the search") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { vm.onAction(SearchAction.Submit) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            SearchSort.entries.forEach { sort ->
                TagChip(sort.label, selected = state.sort == sort, onClick = { vm.onAction(SearchAction.Sort(sort)) })
            }
        }
        if (state.sort != SearchSort.BEST_MATCH) {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                SortOrder.entries.forEach { order ->
                    TagChip(order.label, selected = state.order == order, onClick = { vm.onAction(SearchAction.Order(order)) })
                }
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())

        Column(Modifier.weight(1f)) {
            when (val screen = state.screen) {
                ScreenState.Loading -> LoadingState(label = "Searching")
                ScreenState.Empty ->
                    Notice("No repositories match \"${state.query}\".", "Check the spelling or loosen the search.")
                is ScreenState.NoNetwork ->
                    StatusBanner(
                        message = "Search needs the network. Your Trove does not.",
                        tone = StatusTone.Neutral,
                        title = "No connection.",
                        actionLabel = "Retry",
                        onAction = { vm.onAction(SearchAction.Retry) },
                    )
                ScreenState.Unauthenticated -> Notice("GitHub asked for a sign-in.", "Search here never uses a token.")
                is ScreenState.Error ->
                    SearchFailure(state.failure) { vm.onAction(SearchAction.Retry) }
                is ScreenState.Content -> ResultList(state, screen.data, keptNames, onOpen) { vm.onAction(SearchAction.GoTo(it)) }
            }
        }
    }
}

@Composable
private fun ResultList(
    state: SearchState,
    repos: List<Repo>,
    kept: Set<String>,
    onOpen: (Repo) -> Unit,
    goTo: (Int) -> Unit,
) {
    val result = state.result ?: return
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
        Text(
            "${result.totalCount.grouped()} matches" +
                if (result.capped) ". GitHub serves the first ${SearchLimits.MAX_RESULTS.grouped()}." else "",
            style = MaterialTheme.typography.labelLarge,
        )
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            items(repos, key = { it.id }) { repo -> RepoRow(repo.toRowModel(repo.fullName in kept), onClick = { onOpen(repo) }) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { goTo(state.page - 1) }, enabled = state.canGoBack) { Text("Previous") }
            Text("Page ${state.page} of ${result.lastPage}", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(onClick = { goTo(state.page + 1) }, enabled = state.canGoForward) { Text("Next") }
        }
    }
}

/** A refusal is a budget note when the limiter, not GitHub, said wait; anything else is a failure with its words. */
@Composable
private fun SearchFailure(
    failure: ApiFailure?,
    onRetry: () -> Unit,
) {
    val budget = failure?.retryAfterMillis?.let { it > 0 } == true
    StatusBanner(
        message = failure?.message ?: "Something went wrong.",
        tone = if (budget) StatusTone.Warning else StatusTone.Danger,
        title = if (budget) "Search budget used." else "Search failed.",
        actionLabel = "Retry",
        onAction = onRetry,
    )
}
