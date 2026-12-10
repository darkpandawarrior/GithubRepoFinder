package com.pandalai.githubrepofinder.shared.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.data.SavedRepo
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.EmptyState
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.offlinesync.OutboxEntry
import com.siddharth.kmp.offlinesync.OutboxStatus
import kotlinx.coroutines.launch

@Composable
fun SavedScreen(
    app: AppContainer,
    onOpen: (SavedRepo) -> Unit,
    modifier: Modifier = Modifier,
) {
    val saved by remember { app.store.observeSaved() }.collectAsState(initial = emptyList())
    val outbox by remember { app.store.observeOutbox() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ScreenColumn(
        title = "Saved",
        eyebrow = "On this device",
        subtitle = "Kept locally first. ${outbox.count { it.status == OutboxStatus.PENDING }} change(s) waiting for GitHub",
        modifier = modifier,
    ) {
        Button(onClick = { scope.launch { app.engine.syncNow(force = true) } }) { Text("Sync now") }
        if (saved.isEmpty()) {
            EmptyState("Nothing saved yet", body = "Open a repository and choose Save on this device.")
        }
        saved.forEach { repo ->
            SectionCard(
                modifier = Modifier.fillMaxWidth().clickable { onOpen(repo) },
                title = repo.fullName,
                subtitle = listOfNotNull(repo.language, "${repo.stars.grouped()} stars").joinToString("  ·  "),
            ) {
                repo.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2) }
                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                    StateBadges(
                        repo,
                        outbox.filter {
                            it.op.entityId ==
                                repo.fullName
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StateBadges(
    repo: SavedRepo,
    pending: List<OutboxEntry>,
) {
    when {
        pending.any { it.status == OutboxStatus.DEAD } -> StatusPill("Set aside", StatusTone.Danger)
        pending.isNotEmpty() -> StatusPill("${pending.size} waiting", StatusTone.Warning)
        else -> StatusPill("In sync", StatusTone.Success)
    }
    if (repo.starred) StatusPill("Starred", StatusTone.Info)
}
