package com.pandalai.githubrepofinder.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.github.Repo
import com.pandalai.githubrepofinder.shared.nav.DetailRoute
import com.pandalai.githubrepofinder.shared.platform.PrefKeys
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.ErrorState
import com.siddharth.kmp.designsystem.LoadingState
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.feedback.HapticManager
import com.siddharth.kmp.feedback.HapticNotificationType
import com.siddharth.kmp.result.Result
import kotlinx.coroutines.launch

@Composable
fun DetailScreen(
    app: AppContainer,
    route: DetailRoute,
    modifier: Modifier = Modifier,
) {
    var repo by remember(route) { mutableStateOf(app.seen[route.fullName]) }
    var failure by remember(route) { mutableStateOf<String?>(null) }
    // A deep link can name a repository the search never showed: fetch it (core API, not the search budget).
    LaunchedEffect(route) {
        if (repo == null) {
            when (val r = app.api.repo(route.fullName)) {
                is Result.Success -> repo = r.data.also { app.seen[it.fullName] = it }
                is Result.Failure -> failure = r.error.message
            }
        }
    }
    val current = repo
    when {
        current != null -> DetailBody(app, current, modifier)
        failure != null -> ErrorState("Could not load ${route.fullName}: $failure")
        else -> LoadingState(label = "Loading ${route.fullName}")
    }
}

@Composable
private fun DetailBody(
    app: AppContainer,
    repo: Repo,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    val uri = LocalUriHandler.current
    val saved by remember(repo.fullName) { app.store.observeSaved() }.collectAsState(initial = null)
    val row = saved?.firstOrNull { it.fullName == repo.fullName }
    val starringOn = app.services.prefs.getBoolean(PrefKeys.STARRING, false)
    var hasToken by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { hasToken = app.services.tokens.read() != null }

    ScreenColumn(title = repo.name, eyebrow = repo.owner.login, subtitle = repo.description, modifier = modifier) {
        SectionCard(title = "Numbers") {
            KeyValue("Stars", repo.stars.grouped())
            KeyValue("Forks", repo.forks.grouped())
            KeyValue("Language", repo.language ?: "none")
            KeyValue("Updated", repo.updatedAt ?: "unknown")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
            if (row != null) {
                OutlinedButton(onClick = { scope.launch { app.actions.unsave(repo.fullName) } }) { Text("Remove from saved") }
            } else {
                Button(onClick = {
                    scope.launch {
                        app.actions.save(repo)
                        HapticManager.hapticNotification(HapticNotificationType.Success)
                    }
                }) { Text("Save on this device") }
            }
            OutlinedButton(onClick = { uri.openUri(repo.htmlUrl) }) { Text("Open on GitHub") }
        }
        SectionCard(title = "Star on GitHub", subtitle = "Off unless you turn it on and add a token in Settings") {
            val ready = starringOn && hasToken
            if (!ready) {
                StatusPill(if (!starringOn) "Starring is off" else "No token", StatusTone.Neutral)
            } else if (row == null) {
                Text("Save the repository first; the star is queued with it.", style = MaterialTheme.typography.bodyMedium)
            } else {
                val on = row.starred
                Button(onClick = {
                    scope.launch {
                        app.actions.setStarred(repo.fullName, !on)
                        app.engine.syncNow(force = true)
                    }
                }) { Text(if (on) "Unstar" else "Star") }
            }
        }
    }
}
