package com.pandalai.trove.shared.ui.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandalai.trove.shared.ui.KeyValue
import com.pandalai.trove.shared.ui.ScreenColumn
import com.pandalai.trove.shared.ui.grouped
import com.siddharth.kmp.common.AppLog
import com.siddharth.kmp.common.formatDecimal
import com.siddharth.kmp.common.formatGrouped
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.LocalWindowType
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.SkeletonRow
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.designsystem.TagChip
import com.siddharth.kmp.designsystem.theme.ThemeVariant
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import com.siddharth.kmp.result.fold
import kotlinx.coroutines.launch

@Composable
fun DesignScreen(env: ModuleEnv) {
    ScreenColumn("Design system", eyebrow = "designsystem", subtitle = "Pick a palette; every screen in this app follows it") {
        SectionCard(title = "Palette") {
            TagChip("Trove", selected = env.variant == null, onClick = { env.onVariant(null) })
            ThemeVariant.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                    row.forEach { v -> TagChip(v.label, selected = v == env.variant, onClick = { env.onVariant(v) }) }
                }
            }
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
            ) {
                Text("Dark")
                Switch(checked = env.dark, onCheckedChange = env.onDark)
            }
        }
        SectionCard(title = "Status tones") {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                StatusTone.entries.forEach { StatusPill(it.name, it) }
            }
        }
        SectionCard(title = "Loading skeleton") { SkeletonRow() }
        SectionCard(title = "Window") { KeyValue("Window type", LocalWindowType.current.name) }
    }
}

@Composable
fun ResultScreen(env: ModuleEnv) {
    val scope = rememberCoroutineScope()
    var outcome by remember { mutableStateOf<String?>(null) }
    ScreenColumn("Result and errors", eyebrow = "result", subtitle = "Failures are values, not exceptions") {
        SectionCard(title = "Provoke a real failure") {
            Text("Asks GitHub for a repository that does not exist.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = {
                scope.launch {
                    val r = env.app.api.repo("darkpandawarrior/this-repository-does-not-exist-0")
                    outcome =
                        r.fold(onSuccess = { "Success ${it.fullName}" }, onFailure = { "Failure(${it.error}) -> ${describe(it.error)}" })
                }
            }) { Text("Fetch a missing repository") }
            outcome?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
        SectionCard(title = "Every network error and what the user is told") {
            DataError.Network.entries.forEach { KeyValue(it.name, describe(it)) }
        }
    }
}

private fun describe(error: DataError.Network): String =
    when (error) {
        DataError.Network.REQUEST_TIMEOUT -> "GitHub took too long. Retry."
        DataError.Network.TOO_MANY_REQUESTS -> "Search budget spent. Wait for the next slot."
        DataError.Network.NO_INTERNET -> "No connection."
        DataError.Network.SERVER_ERROR -> "GitHub is having trouble."
        DataError.Network.SERIALIZATION -> "GitHub sent something unexpected."
        DataError.Network.UNAUTHORIZED -> "The token was refused."
        DataError.Network.FORBIDDEN -> "The token may not do that."
        DataError.Network.NOT_FOUND -> "No such repository."
        DataError.Network.CONFLICT -> "Out of date."
        DataError.Network.UNKNOWN -> "Something went wrong."
    }

@Composable
fun CommonScreen() {
    var text by remember { mutableStateOf("1234567.891") }
    val number = text.toDoubleOrNull()
    ScreenColumn("Formatters and log", eyebrow = "common", subtitle = "The helpers behind every star count in this app") {
        OutlinedTextField(value = text, onValueChange = {
            text = it
        }, label = { Text("A number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        SectionCard(title = "formatGrouped, formatDecimal") {
            KeyValue("Grouped", number?.formatGrouped() ?: "not a number")
            KeyValue("Two places", number?.formatDecimal(2) ?: "not a number")
            KeyValue("As an Int count", (number?.toInt() ?: 0).grouped())
        }
        Button(onClick = { AppLog.i("A line from the Common screen", tag = "Showcase") }) { Text("Write an AppLog line") }
    }
}

@Composable
fun MviScreen(env: ModuleEnv) {
    val vm = env.app.search
    val state by vm.state.collectAsStateWithLifecycle()
    var effects by remember { mutableStateOf(listOf<String>()) }
    LaunchedEffect(vm) { vm.effect.collect { effects = (listOf(it.toString()) + effects).take(5) } }
    ScreenColumn("MVI state", eyebrow = "mvi-core", subtitle = "Search a repository on the first tab, then come back") {
        SectionCard(title = "SearchState") {
            KeyValue("query", state.query.ifEmpty { "(none)" })
            KeyValue("sort / order", "${state.sort.label} / ${state.order.label}")
            KeyValue("page", state.page.toString())
            KeyValue("loading", state.loading.toString())
            KeyValue("results on page", (state.result?.items?.size ?: 0).toString())
            KeyValue("screen", state.screen::class.simpleName ?: "?")
        }
        SectionCard(title = "Effects (newest first)") {
            if (effects.isEmpty()) Text("None yet. Spend all ten searches to see BudgetSpent.", style = MaterialTheme.typography.bodyMedium)
            effects.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun NetworkScreen(env: ModuleEnv) {
    val scope = rememberCoroutineScope()
    var budget by remember { mutableStateOf("not asked yet") }
    ScreenColumn("Network", eyebrow = "network", subtitle = "A Ktor client from createHttpClient, retry off to protect the budget") {
        SectionCard(title = "This app's own count") {
            KeyValue("Used", "${env.app.limiter.used()} of 10 in the last minute")
            KeyValue("Wait for next", "${(env.app.limiter.waitMillis() + 999) / 1000}s")
        }
        SectionCard(title = "GitHub's count", subtitle = "GET /rate_limit does not spend a search") {
            Text(budget, style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = {
                scope.launch {
                    budget =
                        when (val r = env.app.api.searchBudget()) {
                            is Result.Success -> "${r.data.remaining} of ${r.data.limit} searches left, refills at epoch ${r.data.reset}"
                            is Result.Failure -> "Failed: ${r.error.error}"
                        }
                }
            }) { Text("Ask GitHub") }
        }
    }
}
