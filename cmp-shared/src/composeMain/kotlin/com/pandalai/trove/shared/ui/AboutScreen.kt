package com.pandalai.trove.shared.ui

import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.pandalai.trove.brand.TroveWordmark
import com.pandalai.trove.shared.AppContainer
import com.siddharth.kmp.designsystem.SectionCard

object TroveInfo {
    const val VERSION = "1.0.0"
    const val SOURCE_URL = "https://github.com/darkpandawarrior/Trove"
}

/** Version, licence, the privacy facts in plain words, and the door to the toolkit proofs. */
@Composable
fun AboutScreen(
    app: AppContainer,
    onUnderTheHood: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uri = LocalUriHandler.current
    ScreenColumn(title = "About", eyebrow = "Trove", modifier = modifier) {
        TroveWordmark(height = 36.dp)
        Text(
            "A box for the GitHub repositories you want to come back to.",
            style = MaterialTheme.typography.bodyLarge,
        )
        SectionCard(title = "This build") {
            KeyValue("Version", TroveInfo.VERSION)
            KeyValue("Platform", app.services.platformName)
            KeyValue("Licence", "GPL-3.0")
            OutlinedButton(onClick = { uri.openUri(TroveInfo.SOURCE_URL) }) { Text("Source code on GitHub") }
        }
        SectionCard(title = "Privacy") {
            Text("There is no account and no analytics, and Trove has no server of its own.", style = MaterialTheme.typography.bodyMedium)
            Text("The only host it talks to is api.github.com. No images are fetched.", style = MaterialTheme.typography.bodyMedium)
            Text(
                "What you keep is stored on this device. Starring is off until you turn it on and give a token.",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        SectionCard(title = "Under the hood", subtitle = "Sixteen kmp-toolkit modules, each running live") {
            Text(
                "Trove is the showcase for a shared Kotlin Multiplatform toolkit. Every module it uses has a screen that proves it works, not a description.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = onUnderTheHood) { Text("Open Under the hood") }
        }
    }
}
