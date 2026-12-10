package com.pandalai.githubrepofinder.shared.ui.modules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandalai.githubrepofinder.shared.platform.PrefKeys
import com.pandalai.githubrepofinder.shared.ui.KeyValue
import com.pandalai.githubrepofinder.shared.ui.ScreenColumn
import com.siddharth.kmp.charts.Point
import com.siddharth.kmp.charts.TimeSeriesChart
import com.siddharth.kmp.designsystem.DesignTokens
import com.siddharth.kmp.designsystem.SectionCard
import com.siddharth.kmp.designsystem.StatusPill
import com.siddharth.kmp.designsystem.StatusTone
import com.siddharth.kmp.designsystem.TagChip
import com.siddharth.kmp.deviceintegrity.deviceIntegrity
import com.siddharth.kmp.feedback.HapticPattern
import com.siddharth.kmp.feedback.SoundKey
import com.siddharth.kmp.feedback.defaultSoundPlayer
import com.siddharth.kmp.netlog.toCurl
import com.siddharth.kmp.store.Connectivity
import com.siddharth.kmp.store.DecisionEngine
import com.siddharth.kmp.store.ErrorKind
import com.siddharth.kmp.store.FetchPolicy
import com.siddharth.kmp.store.StoreData
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

@Composable
fun NetlogScreen(env: ModuleEnv) {
    val entries by env.app.netlog.entries
        .collectAsState()
    var selected by remember { mutableStateOf<Int?>(null) }
    ScreenColumn(
        "Network log",
        eyebrow = "netlog",
        subtitle = "${entries.size} request(s) this session. Search or open a repository to add some.",
    ) {
        entries.reversed().forEachIndexed { i, e ->
            SectionCard(title = "${e.method} ${e.status ?: "..."}", subtitle = "${e.url}  (${e.durationMs ?: 0} ms)") {
                OutlinedButton(onClick = {
                    selected =
                        if (selected ==
                            i
                        ) {
                            null
                        } else {
                            i
                        }
                }) { Text(if (selected == i) "Hide curl" else "Show curl") }
                if (selected == i) Text(e.toCurl(), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

private class ProbeError(
    val kind: ErrorKind,
) : Exception(kind.name)

@Composable
fun StoreScreen() {
    var connectivity by remember { mutableStateOf(Connectivity.Online) }
    var hasData by remember { mutableStateOf(true) }
    var fetched by remember { mutableStateOf(true) }
    var ageMinutes by remember { mutableStateOf(1) }
    var error by remember { mutableStateOf<ErrorKind?>(null) }
    val now = remember { Clock.System.now() }
    val decided =
        DecisionEngine.decide(
            storeData =
                StoreData(
                    data = if (hasData) listOf("row") else emptyList(),
                    error = error?.let { ProbeError(it) },
                    fetchedAt = if (fetched) now - ageMinutes.minutes else null,
                ),
            connectivity = connectivity,
            ttl = 5.minutes,
            now = now,
            classify = { (it as? ProbeError)?.kind ?: ErrorKind.Other },
        )
    ScreenColumn(
        "Screen state",
        eyebrow = "store",
        subtitle = "The search screen asks this engine what to show; here you can feed it anything",
    ) {
        SectionCard(title = "Inputs") {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                Connectivity.entries.forEach { TagChip(it.name, selected = it == connectivity, onClick = { connectivity = it }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                TagChip("No error", selected = error == null, onClick = { error = null })
                ErrorKind.entries.forEach { k -> TagChip(k.name, selected = error == k, onClick = { error = k }) }
            }
            Row(
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s),
            ) {
                Text("Has rows")
                Switch(checked = hasData, onCheckedChange = { hasData = it })
                Text("Fetched before")
                Switch(checked = fetched, onCheckedChange = { fetched = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                listOf(1, 6, 20).forEach { TagChip("$it min old", selected = ageMinutes == it, onClick = { ageMinutes = it }) }
            }
        }
        SectionCard(title = "Decision") {
            Text(decided::class.simpleName ?: "?", style = MaterialTheme.typography.titleMedium)
            (decided as? com.siddharth.kmp.store.ScreenState.Content<*>)?.let { KeyValue("freshness", it.freshness.name) }
        }
        SectionCard(title = "Fetch policies") {
            listOf(FetchPolicy.NetworkWithCache, FetchPolicy.NetworkOnly, FetchPolicy.CacheOnly, FetchPolicy.Periodic(60_000)).forEach {
                Text(it.toString(), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun ChartsScreen(env: ModuleEnv) {
    val vm = env.app.search
    val state by vm.state.collectAsState()
    val items = state.result?.items.orEmpty()
    ScreenColumn("Charts", eyebrow = "charts", subtitle = "Stars by result rank for the last search page") {
        if (items.size < 2) {
            Text("Run a search on the first tab; this plots its ten results.", style = MaterialTheme.typography.bodyMedium)
        } else {
            TimeSeriesChart(
                data = items.mapIndexed { i, r -> Point((i + 1).toDouble(), r.stars.toDouble()) }.toImmutableList(),
                modifier = Modifier.fillMaxWidth().height(260.dp),
            )
            items.forEachIndexed { i, r -> KeyValue("#${i + 1} ${r.fullName}", r.stars.toString()) }
        }
    }
}

@Composable
fun AuthScreen(env: ModuleEnv) {
    val tokens = env.app.services.tokens
    var token by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { token = tokens.read() }
    ScreenColumn("Token store", eyebrow = "auth", subtitle = "Where the GitHub token you enter in Settings lives") {
        SectionCard(title = "State") {
            KeyValue("Backed by", tokens.backend)
            KeyValue("Can be remembered", tokens.persistent.toString())
            KeyValue("Token", token?.let { "set (${it.length} characters)" } ?: "not set")
        }
        Text("Enter or remove the token in Settings; this screen reads the same store.", style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun SettingsModuleScreen(env: ModuleEnv) {
    val prefs = env.app.services.prefs
    var starring by remember { mutableStateOf(prefs.getBoolean(PrefKeys.STARRING, false)) }
    ScreenColumn("Preferences", eyebrow = "settings", subtitle = "The key/value store behind the starring switch") {
        SectionCard(title = "Store") {
            KeyValue("Backed by", prefs.backend)
            KeyValue(PrefKeys.STARRING, starring.toString())
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                Text("Flip it")
                Switch(checked = starring, onCheckedChange = {
                    starring = it
                    prefs.putBoolean(PrefKeys.STARRING, it)
                })
            }
        }
    }
}

@Composable
fun SecureStoreScreen(env: ModuleEnv) {
    val probe = env.app.services.secure
    var result by remember { mutableStateOf("not run") }
    ScreenColumn("Secure store", eyebrow = "secure-store", subtitle = "Encrypted storage in the platform's own keystore") {
        if (probe == null) {
            Unavailable("secure-store publishes Android and iOS only; ${env.app.services.platformName} has no keystore to bind.")
        } else {
            SectionCard(title = "Store") {
                KeyValue("Backed by", probe.backend)
                KeyValue("Status", probe.status())
                Button(enabled = probe.isAvailable(), onClick = { result = probe.roundTrip() }) { Text("Write, read back, remove") }
                Text(result, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun BiometricScreen(env: ModuleEnv) {
    val gate = env.app.services.biometric
    val scope = rememberCoroutineScope()
    var outcome by remember { mutableStateOf("not asked") }
    var token by remember { mutableStateOf<String?>(null) }
    ScreenColumn("Biometric prompt", eyebrow = "biometric", subtitle = "Reveal the token only after a fingerprint or face check") {
        if (gate == null) {
            Unavailable("biometric publishes Android and iOS only; ${env.app.services.platformName} has no prompt to bind.")
        } else {
            SectionCard(title = "Prompt") {
                KeyValue("Availability", gate.availability())
                Button(enabled = gate.isAvailable(), onClick = {
                    scope.launch {
                        val r = gate.confirm("Show my GitHub token")
                        outcome = r.message
                        token =
                            if (r.ok) {
                                env.app.services.tokens
                                    .read() ?: "(no token set)"
                            } else {
                                null
                            }
                    }
                }) { Text("Authenticate") }
                Text(outcome, style = MaterialTheme.typography.bodyMedium)
                token?.let { KeyValue("Token", it) }
            }
        }
    }
}

@Composable
private fun Unavailable(reason: String) {
    SectionCard(title = "Not on this platform") {
        StatusPill("Unavailable", StatusTone.Neutral)
        Text(reason, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun IntegrityScreen() {
    val report = remember { deviceIntegrity().inspect() }
    ScreenColumn("Device integrity", eyebrow = "device-integrity", subtitle = "A heuristic read, not a guarantee") {
        SectionCard(title = "Report") {
            KeyValue("Inspected", report.inspected.toString())
            KeyValue("Rooted or jailbroken", report.rooted.toString())
            KeyValue("Emulator", report.emulator.toString())
            KeyValue("Debugger attached", report.debuggerAttached.toString())
            StatusPill(
                if (report.isCompromised) "Compromised" else "Looks normal",
                if (report.isCompromised) StatusTone.Danger else StatusTone.Success,
            )
        }
        SectionCard(title = "Signals") {
            if (report.signals.isEmpty()) Text("None.", style = MaterialTheme.typography.bodyMedium)
            report.signals.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun FeedbackScreen() {
    val player = remember { defaultSoundPlayer() }
    DisposableEffect(player) { onDispose { player.release() } }
    ScreenColumn("Haptics and sound", eyebrow = "feedback", subtitle = "Silent where the platform has neither") {
        SectionCard(title = "Haptics") {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                HapticPattern.entries.filter { it != HapticPattern.None }.forEach { p ->
                    OutlinedButton(onClick = { player.haptic(p) }) { Text(p.name) }
                }
            }
        }
        SectionCard(title = "Sounds") {
            Row(horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.s)) {
                SoundKey.entries.forEach { k -> OutlinedButton(onClick = { player.playSound(k) }) { Text(k.name) } }
            }
        }
    }
}
