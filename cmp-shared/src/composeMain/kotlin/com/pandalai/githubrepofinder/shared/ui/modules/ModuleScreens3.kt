package com.pandalai.githubrepofinder.shared.ui.modules

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.pandalai.githubrepofinder.shared.ui.KeyValue
import com.pandalai.githubrepofinder.shared.ui.ScreenColumn
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.offlinesync.OutboxStatus
import com.siddharth.kmp.offlinesync.SyncHealth
import kotlinx.coroutines.launch

@Composable
fun OutboxScreen(env: ModuleEnv) {
    val entries by remember { env.app.store.observeOutbox() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    ScreenColumn(
        "Outbox",
        eyebrow = "offline-outbox",
        subtitle = "Backed by ${env.app.store.backend}. Every save and star is a row here until GitHub answers.",
    ) {
        if (entries.isEmpty()) Text("Empty. Save a repository from its detail screen.", style = MaterialTheme.typography.bodyMedium)
        entries.forEach { e ->
            SectionCard(
                title = "${e.op.kind}  ${e.op.entityId}",
                subtitle = "op ${e.op.opId.take(8)}  baseVersion ${e.op.baseVersion}  attempts ${e.op.attempts}",
            ) {
                StatusPill(e.status.name, if (e.status == OutboxStatus.DEAD) StatusTone.Danger else StatusTone.Warning)
                e.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (e.status == OutboxStatus.DEAD) {
                    OutlinedButton(onClick = { scope.launch { env.app.store.requeueDeadLetter(e.op.opId) } }) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
fun SyncScreen(env: ModuleEnv) {
    val health by env.app.engine.health
        .collectAsState(initial = SyncHealth(0, null, null, 0, null))
    var log by remember { mutableStateOf(listOf<String>()) }
    LaunchedEffect(Unit) {
        env.app.engine.events
            .collect { log = (listOf(it.message) + log).take(30) }
    }
    val scope = rememberCoroutineScope()
    ScreenColumn(
        "Sync engine",
        eyebrow = "offline-sync",
        subtitle = "Saves are local first. Stars go to GitHub when starring is on and a token is set.",
    ) {
        SectionCard(title = "Health") {
            KeyValue("Waiting", health.outboxDepth.toString())
            KeyValue("Oldest waiting", health.oldestPendingAgeMillis?.let { "${it / 1000}s" } ?: "none")
            KeyValue("Set aside", health.deadLetters.toString())
            KeyValue("Last success", health.lastSuccessfulSyncAt?.toString() ?: "never")
            KeyValue("Last error", health.lastError ?: "none")
        }
        Button(onClick = { scope.launch { env.app.engine.syncNow(force = true) } }) { Text("Sync now") }
        SectionCard(title = "Backoff after N failures (equal jitter)") {
            listOf(1, 2, 3, 5, 8).forEach { KeyValue("$it failure(s)", "${env.app.engine.backoffMillis(it) / 1000}s") }
        }
        SectionCard(title = "Events (newest first)") {
            if (log.isEmpty()) Text("None yet.", style = MaterialTheme.typography.bodyMedium)
            log.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
