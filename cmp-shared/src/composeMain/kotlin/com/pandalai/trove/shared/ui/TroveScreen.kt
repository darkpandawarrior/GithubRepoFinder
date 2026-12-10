package com.pandalai.trove.shared.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.data.ShelfFilter
import com.pandalai.trove.shared.data.SuggestedShelves
import com.pandalai.trove.shared.data.TroveFilter
import com.pandalai.trove.shared.data.TroveSort
import com.pandalai.trove.shared.data.applyFilter
import com.pandalai.trove.shared.data.canCompare
import com.pandalai.trove.shared.data.canSelectMore
import com.pandalai.trove.shared.data.countOn
import com.pandalai.trove.shared.data.shelfNames
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.PageHeader
import com.siddharth.kmp.designsystem.TagChip
import kotlinx.coroutines.launch

/**
 * The Trove: what you kept, readable with no connection. Shelf chips, a local filter, a sort, sync chips on every row,
 * and select mode (long-press or the checkbox) to put two or three side by side.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TroveScreen(
    app: AppContainer,
    onOpen: (SavedRepo) -> Unit,
    onCompare: (List<String>) -> Unit,
    onDiscover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved by remember { app.store.observeSaved() }.collectAsState(initial = emptyList())
    val outbox by remember { app.store.observeOutbox() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var filter by remember { mutableStateOf(TroveFilter()) }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    var sortMenu by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }

    val shown = remember(saved, filter) { saved.applyFilter(filter) }
    val shelves = remember(saved) { saved.shelfNames() }

    Column(modifier.padding(horizontal = DesignTokens.Spacing.screen), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
        PageHeader(
            title = "Your Trove",
            eyebrow = "On this device",
            subtitle = if (saved.isEmpty()) "Nothing kept yet" else "${saved.size} kept. Readable with no connection.",
            modifier = Modifier.padding(top = DesignTokens.Spacing.l),
            actions = {
                if (saved.size >= 2) {
                    TextButton(onClick = {
                        selecting = !selecting
                        selected = emptyList()
                    }) { Text(if (selecting) "Done" else "Compare") }
                }
            },
        )
        SyncStrip(outbox, onSync = { scope.launch { app.engine.syncNow(force = true) } })

        if (saved.isEmpty()) {
            Notice("Nothing kept yet.", "Find something in Discover and press Keep. It lands here, with its README.") {
                Button(onClick = onDiscover) { Text("Go to Discover") }
            }
            return@Column
        }

        OutlinedTextField(
            value = filter.text,
            onValueChange = { filter = filter.copy(text = it) },
            label = { Text("Filter your Trove") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                item {
                    ShelfChip("All ${saved.countOn(ShelfFilter.All)}", filter.shelf == ShelfFilter.All) {
                        filter =
                            filter.copy(shelf = ShelfFilter.All)
                    }
                }
                items(shelves) { name ->
                    val f = ShelfFilter.Named(name)
                    ShelfChip("$name ${saved.countOn(f)}", filter.shelf == f) { filter = filter.copy(shelf = f) }
                }
                val unshelved = saved.countOn(ShelfFilter.Unshelved)
                if (shelves.isNotEmpty() && unshelved > 0) {
                    item {
                        ShelfChip("Unshelved $unshelved", filter.shelf == ShelfFilter.Unshelved) {
                            filter =
                                filter.copy(shelf = ShelfFilter.Unshelved)
                        }
                    }
                }
            }
            Box {
                TextButton(onClick = { sortMenu = true }) { Text(filter.sort.label) }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    TroveSort.entries.forEach { sort ->
                        DropdownMenuItem(text = { Text(sort.label) }, onClick = {
                            filter = filter.copy(sort = sort)
                            sortMenu = false
                        })
                    }
                }
            }
        }
        if (shelves.isEmpty()) {
            Text(
                "Shelves: ${SuggestedShelves.joinToString(", ")}, or your own. Open a kept repository to shelve it.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (refused) {
            Text(
                "Compare takes up to three. Untick one first.",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }

        if (shown.isEmpty()) {
            Notice("Nothing matches.", "No kept repository fits this shelf and filter.") {
                OutlinedButton(onClick = { filter = TroveFilter() }) { Text("Show all") }
            }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            items(shown, key = { it.fullName }) { repo ->
                val isSelected = repo.fullName in selected
                val toggle = {
                    refused = false
                    selected =
                        when {
                            isSelected -> selected - repo.fullName
                            canSelectMore(selected.size) -> selected + repo.fullName
                            else -> {
                                refused = true
                                selected
                            }
                        }
                }
                Column(
                    Modifier
                        .animateItem()
                        .combinedClickable(
                            role = Role.Button,
                            onClick = { if (selecting) toggle() else onOpen(repo) },
                            onLongClick = {
                                selecting = true
                                toggle()
                            },
                        ),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selecting) {
                            Checkbox(checked = isSelected, onCheckedChange = { toggle() })
                        }
                        Box(Modifier.weight(1f)) {
                            RepoRow(
                                repo.toRowModel(),
                                onClick = { if (selecting) toggle() else onOpen(repo) },
                                footer = { SyncChips(repo, outbox, Modifier.padding(top = DesignTokens.Spacing.xs)) },
                            )
                        }
                    }
                }
            }
        }
        if (selecting) {
            Row(
                Modifier.fillMaxWidth().padding(bottom = DesignTokens.Spacing.s),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${selected.size} selected. Pick two or three.", style = MaterialTheme.typography.labelLarge)
                Button(enabled = canCompare(selected.size), onClick = {
                    onCompare(selected)
                    selecting = false
                    selected = emptyList()
                }) { Text("Compare") }
            }
        }
    }
}

@Composable
private fun ShelfChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) = TagChip(label, selected = selected, onClick = onClick)
