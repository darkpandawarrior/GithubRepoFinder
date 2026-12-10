package com.pandalai.githubrepofinder.shared.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.github.Repo
import com.pandalai.githubrepofinder.shared.github.SearchLimits
import com.pandalai.githubrepofinder.shared.github.SearchSort
import com.pandalai.githubrepofinder.shared.github.SortOrder
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.EmptyState
import com.siddharth.kmp.designsystem.ErrorState
import com.siddharth.kmp.designsystem.LoadingState
import com.siddharth.kmp.designsystem.PageHeader
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.TagChip
import com.siddharth.kmp.store.ScreenState
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    app: AppContainer,
    onOpen: (Repo) -> Unit,
    modifier: Modifier = Modifier,
    vm: SearchViewModel = app.search,
) {
    val state by vm.state.collectAsStateWithLifecycle()
    // The limiter is a plain object; a one-second tick makes the budget line recompose as slots free up.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            tick++
        }
    }
    val remaining = remember(tick, state.loading, state.page) { app.limiter.remaining() }
    val waitSeconds = remember(tick, state.loading) { (app.limiter.waitMillis() + 999) / 1000 }

    Column(
        modifier.fillMaxSize().padding(horizontal = DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
    ) {
        PageHeader(
            title = "Search GitHub",
            eyebrow = "GithubRepoFinder",
            subtitle =
                "$remaining of ${SearchLimits.UNAUTHENTICATED_PER_MINUTE} searches left this minute" +
                    if (remaining == 0) " (next in ${waitSeconds}s)" else "",
        )
        OutlinedTextField(
            value = state.draft,
            onValueChange = { vm.onAction(SearchAction.Draft(it)) },
            label = { Text("Repositories") },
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
        Button(onClick = { vm.onAction(SearchAction.Submit) }, enabled = state.draft.isNotBlank() && !state.loading) { Text("Search") }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())

        Column(Modifier.weight(1f)) {
            when (val screen = state.screen) {
                ScreenState.Loading -> LoadingState(label = "Searching")
                ScreenState.Empty ->
                    if (state.query.isEmpty()) {
                        EmptyState("Search for a repository", body = "Ten results a page, up to ${SearchLimits.MAX_RESULTS} per search.")
                    } else {
                        EmptyState("No repositories match \"${state.query}\"")
                    }
                is ScreenState.NoNetwork -> ErrorState("No connection to GitHub", onRetry = { vm.onAction(SearchAction.Retry) })
                ScreenState.Unauthenticated -> ErrorState("GitHub asked for a sign-in")
                is ScreenState.Error ->
                    ErrorState(
                        state.failure?.message ?: "Something went wrong",
                        onRetry = { vm.onAction(SearchAction.Retry) },
                    )
                is ScreenState.Content -> ResultList(state, screen.data, onOpen) { vm.onAction(SearchAction.GoTo(it)) }
            }
        }
    }
}

@Composable
private fun ResultList(
    state: SearchState,
    repos: List<Repo>,
    onOpen: (Repo) -> Unit,
    goTo: (Int) -> Unit,
) {
    val result = state.result ?: return
    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
        Text(
            "${result.totalCount.grouped()} matches" + if (result.capped) ", showing the first ${SearchLimits.MAX_RESULTS}" else "",
            style = MaterialTheme.typography.labelLarge,
        )
        LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            items(repos, key = { it.id }) { repo -> RepoRow(repo) { onOpen(repo) } }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { goTo(state.page - 1) }, enabled = state.canGoBack) { Text("Previous") }
            Text("Page ${state.page} of ${result.lastPage}", modifier = Modifier.padding(top = 10.dp))
            OutlinedButton(onClick = { goTo(state.page + 1) }, enabled = state.canGoForward) { Text("Next") }
        }
    }
}

@Composable
private fun RepoRow(
    repo: Repo,
    onClick: () -> Unit,
) {
    SectionCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), title = repo.fullName, subtitle = repo.summary()) {
        repo.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 3) }
    }
}
