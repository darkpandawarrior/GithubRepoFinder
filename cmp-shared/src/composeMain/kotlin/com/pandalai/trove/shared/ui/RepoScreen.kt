package com.pandalai.trove.shared.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pandalai.trove.brand.Trove
import com.pandalai.trove.brand.TroveGem
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.SavedActions
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.data.SuggestedShelves
import com.pandalai.trove.shared.data.shelfNames
import com.pandalai.trove.shared.format.compactCount
import com.pandalai.trove.shared.format.languageShares
import com.pandalai.trove.shared.format.readmePreview
import com.pandalai.trove.shared.format.relativeAge
import com.pandalai.trove.shared.format.shortDate
import com.pandalai.trove.shared.github.Repo
import com.pandalai.trove.shared.nav.RepoRoute
import com.pandalai.trove.shared.platform.PrefKeys
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.ErrorState
import com.siddharth.kmp.designsystem.LoadingState
import com.siddharth.kmp.designsystem.MarkdownText
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.SkeletonRow
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.designsystem.TagChipRow
import com.siddharth.kmp.feedback.HapticManager
import com.siddharth.kmp.feedback.HapticNotificationType
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** "Now" for relative times such as "3 days ago". A composition local so baselines can pin it. */
val LocalClock = staticCompositionLocalOf<() -> Instant> { { Clock.System.now() } }

/** The repository page: read it, decide, keep it. The same screen from Discover, Results, the Trove and a deep link. */
@Composable
fun RepoScreen(
    app: AppContainer,
    route: RepoRoute,
    onOpenTopic: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val clock = LocalClock.current
    val vm =
        viewModel(key = "repo:${route.fullName}") {
            RepoViewModel(route.fullName, app.api, app.store, app.actions, app.seen) { clock().toEpochMilliseconds() }
        }
    val state by vm.state.collectAsStateWithLifecycle()
    val repo = state.repo
    when {
        repo != null -> RepoBody(app, vm, state, repo, onOpenTopic, modifier)
        state.headerFailure != null ->
            ErrorState(state.headerFailure.orEmpty(), onRetry = { vm.onAction(RepoAction.Retry) })
        else -> LoadingState(label = "Loading ${route.fullName}")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepoBody(
    app: AppContainer,
    vm: RepoViewModel,
    state: RepoState,
    repo: Repo,
    onOpenTopic: (String) -> Unit,
    modifier: Modifier,
) {
    val scope = rememberScope()
    val uri = LocalUriHandler.current
    val all by remember { app.store.observeSaved() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val kept = all.firstOrNull { it.fullName == repo.fullName }
    val clock = LocalClock.current
    val now = remember { clock() }

    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(DesignTokens.Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
    ) {
        Header(repo)
        Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            KeepButton(kept = kept != null, onKeep = {
                vm.onAction(RepoAction.Keep)
                scope.launch { HapticManager.hapticNotification(HapticNotificationType.Success) }
            }, onRemove = { vm.onAction(RepoAction.Remove) })
            OutlinedButton(onClick = { uri.openUri(repo.htmlUrl) }) { Text("Open on GitHub") }
        }
        if (state.fromSavedCopy && state.savedCopyAt != null) {
            StatusPill("Saved copy, ${shortDate(Instant.fromEpochMilliseconds(state.savedCopyAt))}", StatusTone.Neutral)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m),
        ) {
            Stat("stars", compactCount(repo.stars))
            Stat("forks", compactCount(repo.forks))
            Stat("open issues", compactCount(repo.openIssues))
            relativeAge(repo.pushedAt ?: repo.updatedAt, now)?.let { Stat("last push", it.removeSuffix(" ago")) }
        }
        if (repo.topics.isNotEmpty()) TagChipRow(repo.topics, onTagClick = onOpenTopic)

        if (kept != null) KeepEditor(vm, kept, app)

        LanguagesSection(state, repo)
        ActivitySection(state, now)
        ReadmeSection(state)
        StarSection(app, kept)
    }
}

@Composable
private fun rememberScope() = androidx.compose.runtime.rememberCoroutineScope()

@Composable
private fun Header(repo: Repo) {
    Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.m), verticalAlignment = Alignment.CenterVertically) {
        Monogram(repo.owner.login, size = 56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
            Text(repo.owner.login, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(repo.name, style = MaterialTheme.typography.headlineSmall)
        }
    }
    repo.description?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
}

@Composable
private fun KeepButton(
    kept: Boolean,
    onKeep: () -> Unit,
    onRemove: () -> Unit,
) {
    val keep = Trove.colors.keep
    val container by animateColorAsState(
        if (kept) Trove.colors.keepContainer else MaterialTheme.colorScheme.primary,
        com.siddharth.kmp.designsystem
            .motionTween(duration = DesignTokens.Motion.MEDIUM_MS),
    )
    Button(
        onClick = if (kept) onRemove else onKeep,
        colors =
            ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = if (kept) Trove.colors.onKeepContainer else MaterialTheme.colorScheme.onPrimary,
            ),
    ) {
        TroveGem(Modifier.size(20.dp, 16.dp), filled = kept, outlineColor = MaterialTheme.colorScheme.onPrimary)
        Text(if (kept) "Kept" else "Keep", Modifier.padding(start = DesignTokens.Spacing.s))
    }
    if (kept) Text("Tap to remove", style = MaterialTheme.typography.labelSmall, color = keep)
}

/** Shelf chips and the note, shown only for a kept repository. The note saves on the button, never on a keystroke. */
@Composable
private fun KeepEditor(
    vm: RepoViewModel,
    kept: SavedRepo,
    app: AppContainer,
) {
    val all by remember { app.store.observeSaved() }.collectAsStateWithLifecycle(initialValue = emptyList())
    val shelves = remember(all) { (all.shelfNames() + SuggestedShelves).distinctBy { it.lowercase() } }
    var newShelf by remember { mutableStateOf("") }
    var note by remember(kept.fullName, kept.note) { mutableStateOf(kept.note) }
    SectionCard(title = "Your copy") {
        Text("Shelf", style = MaterialTheme.typography.labelLarge)
        TagChipRow(
            shelves,
            selected = setOfNotNull(kept.shelf?.let { current -> shelves.firstOrNull { it.equals(current, ignoreCase = true) } }),
            onTagClick = { picked -> vm.onAction(RepoAction.Shelve(if (picked.equals(kept.shelf, ignoreCase = true)) null else picked)) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newShelf,
                onValueChange = { newShelf = it.take(SavedActions.MAX_SHELF) },
                label = { Text("New shelf") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(enabled = newShelf.isNotBlank(), onClick = {
                vm.onAction(RepoAction.Shelve(newShelf))
                newShelf = ""
            }) { Text("Add") }
        }
        OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(SavedActions.MAX_NOTE) },
            label = { Text("Note") },
            minLines = 2,
            maxLines = 6,
            modifier = Modifier.fillMaxWidth(),
        )
        if (note.trim() != kept.note) {
            Button(onClick = { vm.onAction(RepoAction.Note(note)) }) { Text("Save note") }
        }
    }
}

@Composable
private fun LanguagesSection(
    state: RepoState,
    repo: Repo,
) {
    SectionCard(title = "Languages") {
        when (val s = state.languages) {
            is Section.Loaded -> LanguageBar(languageShares(s.value))
            Section.Idle ->
                repo.language?.let { LanguageDot(it) }
                    ?: Text("No language reported.", style = MaterialTheme.typography.bodyMedium)
            Section.Loading -> SkeletonRow(lines = 1)
            is Section.Skipped -> {
                repo.language?.let { LanguageDot(it) }
                Text(s.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            is Section.Failed -> {
                repo.language?.let { LanguageDot(it) }
                Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ActivitySection(
    state: RepoState,
    now: Instant,
) {
    SectionCard(title = "Recent activity") {
        when (val s = state.commits) {
            is Section.Loaded ->
                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                    s.value.forEach { c ->
                        Column {
                            Text(c.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Text(
                                listOfNotNull(c.author, relativeAge(c.date, now)).joinToString("  ·  "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            Section.Loading -> SkeletonRow()
            is Section.Skipped -> Muted(s.reason)
            is Section.Failed -> Muted(s.message)
            Section.Idle -> Muted("Needs a connection")
        }
    }
}

@Composable
private fun ReadmeSection(state: RepoState) {
    SectionCard(title = "README") {
        when (val s = state.readme) {
            is Section.Loaded -> {
                var full by remember(s.value) { mutableStateOf(false) }
                val (preview, cut) = remember(s.value) { readmePreview(s.value) }
                MarkdownText(if (full) s.value else preview)
                if (cut && !full) TextButton(onClick = { full = true }) { Text("Read the full README") }
            }
            Section.Loading -> {
                SkeletonRow(lines = 3)
            }
            is Section.Failed -> Muted(s.message)
            is Section.Skipped -> Muted(s.reason)
            Section.Idle -> Muted("This repository has no README, or it needs a connection.")
        }
    }
}

@Composable
private fun Muted(text: String) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun StarSection(
    app: AppContainer,
    kept: SavedRepo?,
) {
    val scope = rememberScope()
    val starringOn = app.services.prefs.getBoolean(PrefKeys.STARRING, false)
    var hasToken by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasToken = app.services.tokens.read() != null }
    SectionCard(title = "Star on GitHub", subtitle = "Off unless you turn it on and add a token in Settings") {
        val ready = starringOn && hasToken
        when {
            !ready -> StatusPill(if (!starringOn) "Starring is off" else "No token", StatusTone.Neutral)
            kept == null -> Text("Keep the repository first; the star is queued with it.", style = MaterialTheme.typography.bodyMedium)
            else ->
                Button(onClick = {
                    scope.launch {
                        app.actions.setStarred(kept.fullName, !kept.starred)
                        app.engine.syncNow(force = true)
                    }
                }) { Text(if (kept.starred) "Unstar" else "Star") }
        }
    }
}
