package com.pandalai.trove.shared.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandalai.trove.brand.TroveWordmark
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.topTopics
import com.pandalai.trove.shared.github.CuratedTopics
import com.pandalai.trove.shared.github.Repo
import com.pandalai.trove.shared.github.SearchLimits
import com.pandalai.trove.shared.github.TrendWindow
import com.pandalai.trove.shared.github.TrendingLanguages
import com.pandalai.trove.shared.github.topicQuery
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.SectionLabel
import com.siddharth.kmp.designsystem.SkeletonRow
import com.siddharth.kmp.designsystem.StatusBanner
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.designsystem.TagChip
import com.siddharth.kmp.designsystem.TagChipRow
import kotlinx.coroutines.delay

/**
 * Discover: a search field, Trending with window and language chips, and the topic grid. One trending search is spent
 * when the tab is first shown, and none after that while the chips are flipped inside the five-minute cache.
 */
@Composable
fun DiscoverScreen(
    app: AppContainer,
    onSearch: (query: String) -> Unit,
    onOpen: (Repo) -> Unit,
    onOpenTrove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vm = app.discover
    val state by vm.state.collectAsStateWithLifecycle()
    val saved by remember { app.store.observeSaved() }.collectAsState(initial = emptyList())
    val keptNames = remember(saved) { saved.mapTo(mutableSetOf()) { it.fullName } }
    var draft by remember { mutableStateOf("") }
    // The limiter is a plain object; a one-second tick lets the budget line count down while the screen is open.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        vm.start()
        while (true) {
            delay(1_000)
            tick++
        }
    }
    // `state` is a key because a fast answer takes `loading` false -> true -> false between two frames, which leaves a
    // `loading` key unchanged and the line one search behind until the next tick.
    val remaining = remember(tick, state) { app.limiter.remaining() }
    val waitSeconds = remember(tick, state) { (app.limiter.waitMillis() + 999) / 1000 }
    val yourTopics = remember(saved) { saved.topTopics() }

    LazyColumn(
        modifier.padding(horizontal = DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
    ) {
        item(key = "brand") {
            Column(Modifier.padding(top = DesignTokens.Spacing.l), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                TroveWordmark(height = 28.dp)
                Text(
                    "Find a repository, keep it, read it anywhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "search") {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Search repositories") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (draft.isNotBlank()) onSearch(draft.trim()) }),
                modifier = Modifier.fillMaxWidth().padding(top = DesignTokens.Spacing.s),
            )
        }
        if (remaining <= BudgetNoticeAt) {
            item(key = "budget") {
                Text(
                    if (remaining == 0) {
                        "Search budget used. Next slot in ${waitSeconds}s."
                    } else {
                        "$remaining of ${SearchLimits.UNAUTHENTICATED_PER_MINUTE} searches left this minute."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item(key = "trending-head") {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                SectionLabel("Trending")
                Text(state.window.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                    TrendWindow.entries.forEach { w ->
                        TagChip(w.label, selected = w == state.window, onClick = { vm.onAction(DiscoverAction.Window(w)) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                    item {
                        TagChip(
                            "Any language",
                            selected = state.language == null,
                            onClick = { vm.onAction(DiscoverAction.Language(null)) },
                        )
                    }
                    items(TrendingLanguages) { lang ->
                        TagChip(lang, selected = state.language == lang, onClick = { vm.onAction(DiscoverAction.Language(lang)) })
                    }
                }
            }
        }
        when (state.view) {
            DiscoverView.LOADING -> items(SKELETONS, key = { "sk$it" }) { SkeletonRow() }
            DiscoverView.CONTENT -> {
                items(state.items, key = { it.id }) { repo ->
                    RepoRow(repo.toRowModel(kept = repo.fullName in keptNames), onClick = { onOpen(repo) })
                }
                item(key = "more") {
                    if (state.loading) {
                        SkeletonRow()
                    } else if (state.canLoadMore) {
                        OutlinedButton(onClick = { vm.onAction(DiscoverAction.LoadMore) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Show more")
                        }
                    }
                }
            }
            DiscoverView.EMPTY ->
                item(key = "empty") { Notice("Nothing new matches.", "Try another window or language.") }
            DiscoverView.OFFLINE ->
                item(key = "offline") {
                    Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                        StatusBanner(
                            message = "Trending needs the network; everything you kept does not.",
                            tone = StatusTone.Neutral,
                            title = "No connection. Your Trove still works.",
                            actionLabel = "Retry",
                            onAction = { vm.onAction(DiscoverAction.Refresh) },
                        )
                        Button(onClick = onOpenTrove) { Text("Open your Trove") }
                    }
                }
            DiscoverView.BUDGET ->
                item(key = "budget-spent") {
                    StatusBanner(
                        message =
                            "GitHub allows ${SearchLimits.UNAUTHENTICATED_PER_MINUTE} searches a minute. Next slot in ${waitSeconds}s.",
                        tone = StatusTone.Warning,
                        title = "Search budget used.",
                    )
                }
            DiscoverView.ERROR ->
                item(key = "error") {
                    StatusBanner(
                        message = state.failure?.message ?: "Something went wrong.",
                        tone = StatusTone.Danger,
                        title = "Trending could not load.",
                        actionLabel = "Retry",
                        onAction = { vm.onAction(DiscoverAction.Refresh) },
                    )
                }
        }
        if (yourTopics.isNotEmpty()) {
            item(key = "your-topics") {
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                    SectionLabel("Your topics")
                    TagChipRow(yourTopics, onTagClick = { onSearch(topicQuery(it)) })
                }
            }
        }
        item(key = "topics") {
            Column(
                Modifier.padding(bottom = DesignTokens.Spacing.huge),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            ) {
                SectionLabel("Browse topics")
                TagChipRow(CuratedTopics, onTagClick = { onSearch(topicQuery(it)) })
            }
        }
    }
}

/** A short state message with optional actions, in the card language of the rest of the page. */
@Composable
fun Notice(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(DesignTokens.Shape.card)
            .background(MaterialTheme.colorScheme.surface)
            .padding(DesignTokens.Spacing.l),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                actions()
            }
        }
    }
}

private const val BudgetNoticeAt = 5
private val SKELETONS = listOf(0, 1, 2, 3)
