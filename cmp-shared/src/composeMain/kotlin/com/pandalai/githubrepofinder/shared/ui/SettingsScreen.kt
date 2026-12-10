package com.pandalai.githubrepofinder.shared.ui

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.platform.PrefKeys
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.SectionCard
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    app: AppContainer,
    modifier: Modifier = Modifier,
) {
    val prefs = app.services.prefs
    val tokens = app.services.tokens
    val scope = rememberCoroutineScope()
    var starring by remember { mutableStateOf(prefs.getBoolean(PrefKeys.STARRING, false)) }
    var hasToken by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var persist by remember { mutableStateOf(tokens.persistent) }
    LaunchedEffect(Unit) { hasToken = tokens.read() != null }

    ScreenColumn(title = "Settings", eyebrow = "GithubRepoFinder", modifier = modifier) {
        SectionCard(title = "Starring on GitHub", subtitle = "Off by default. Search never uses your token.") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Let me star saved repositories", style = MaterialTheme.typography.bodyLarge)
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
    }
}
