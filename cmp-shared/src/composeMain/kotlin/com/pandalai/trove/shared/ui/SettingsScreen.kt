package com.pandalai.trove.shared.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.pandalai.trove.brand.figures
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.github.CoreLimits
import com.pandalai.trove.shared.github.SearchLimits
import com.pandalai.trove.shared.platform.PrefKeys
import com.pandalai.trove.shared.theme.ThemeMode
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.TagChip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The few choices there are: appearance, the two GitHub budgets, starring and its token, and the way to About. */
@Composable
fun SettingsScreen(
    app: AppContainer,
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    onAbout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs = app.services.prefs
    val tokens = app.services.tokens
    val scope = rememberCoroutineScope()
    var starring by remember { mutableStateOf(prefs.getBoolean(PrefKeys.STARRING, false)) }
    var hasToken by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var persist by remember { mutableStateOf(tokens.persistent) }
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        hasToken = tokens.read() != null
        while (true) {
            delay(1_000)
            tick++
        }
    }
    val searchesLeft = remember(tick) { app.limiter.remaining() }
    val coreLeft = remember(tick) { app.api.coreLimiter.remaining() }

    ScreenColumn(title = "Settings", eyebrow = "Trove", modifier = modifier) {
        SectionCard(title = "Appearance") {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                ThemeMode.entries.forEach { m -> TagChip(m.label, selected = m == mode, onClick = { onMode(m) }) }
            }
        }
        SectionCard(title = "GitHub budgets", subtitle = "Trove counts your requests so GitHub never has to refuse one.") {
            KeyValue("Searches left this minute", "$searchesLeft of ${SearchLimits.UNAUTHENTICATED_PER_MINUTE}")
            KeyValue("Repository pages left this hour", "$coreLeft of ${CoreLimits.UNAUTHENTICATED_PER_HOUR} requests")
            Text(
                "A repository page spends up to three requests. A repository you kept costs none to reopen.",
                style = MaterialTheme.typography.bodySmall.figures(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionCard(title = "Starring on GitHub", subtitle = "Off by default. Search and reading never use your token.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Let me star kept repositories", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = starring, onCheckedChange = {
                    starring = it
                    prefs.putBoolean(PrefKeys.STARRING, it)
                })
            }
        }
        SectionCard(
            title = "GitHub token",
            subtitle = "A personal access token you create yourself, with permission to star. Stored by: ${tokens.backend}",
        ) {
            Text(if (hasToken) "A token is set." else "No token set.", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                label = { Text("Token") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (tokens.persistent) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = persist, onCheckedChange = { persist = it })
                    Text("Remember on this device")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                Button(enabled = draft.isNotBlank(), onClick = {
                    scope.launch {
                        tokens.write(draft.trim(), persist)
                        draft = ""
                        hasToken = true
                    }
                }) { Text("Save token") }
                OutlinedButton(enabled = hasToken, onClick = {
                    scope.launch {
                        tokens.clear()
                        hasToken = false
                    }
                }) { Text("Remove token") }
            }
        }
        SectionCard(title = "About") {
            TextButton(onClick = onAbout) { Text("About Trove and how it is built") }
        }
    }
}
