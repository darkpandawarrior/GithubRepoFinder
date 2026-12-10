package com.pandalai.githubrepofinder.shared.ui.modules

import androidx.compose.runtime.Composable
import com.pandalai.githubrepofinder.shared.AppContainer
import com.siddharth.kmp.designsystem.theme.ThemeVariant

/** One toolkit module and the screen that uses it for real. [needs] says what a platform must provide, if anything. */
class ModuleSpec(
    val id: String,
    val module: String,
    val title: String,
    val blurb: String,
    val content: @Composable (ModuleEnv) -> Unit,
)

/** What a module screen can reach: the object graph and the theme controls. */
class ModuleEnv(
    val app: AppContainer,
    val variant: ThemeVariant,
    val onVariant: (ThemeVariant) -> Unit,
    val dark: Boolean,
    val onDark: (Boolean) -> Unit,
)

/** Every module with a screen, in the order the hub lists them. The seven that had no consumer anywhere are marked in the hub. */
val ModuleSpecs: List<ModuleSpec> =
    listOf(
        ModuleSpec("designsystem", "designsystem", "Design system", "Palettes, status tones, skeletons, window type", {
            DesignScreen(it)
        }),
        ModuleSpec("result", "result", "Result and errors", "A typed Result with DataError, shown on a real 404", { ResultScreen(it) }),
        ModuleSpec("common", "common", "Formatters and log", "Grouping, decimals and AppLog, live", { CommonScreen() }),
        ModuleSpec(
            "mvi",
            "mvi-core",
            "MVI state",
            "The search screen's BaseViewModel, state and effects as they change",
            { MviScreen(it) },
        ),
        ModuleSpec(
            "network",
            "network",
            "Network",
            "The Ktor client, the 10-a-minute limiter and GitHub's own count",
            { NetworkScreen(it) },
        ),
        ModuleSpec(
            "netlog",
            "netlog",
            "Network log",
            "Every request this session, with a copyable curl and no credentials",
            { NetlogScreen(it) },
        ),
        ModuleSpec("store", "store", "Screen state", "DecisionEngine: what a screen should show for any mix of connectivity and data", {
            StoreScreen()
        }),
        ModuleSpec("charts", "charts", "Charts", "Stars by result rank for the last search", { ChartsScreen(it) }),
        ModuleSpec("auth", "auth", "Token store", "The GitHub token: this session only, or remembered", { AuthScreen(it) }),
        ModuleSpec(
            "settings",
            "settings",
            "Preferences",
            "The encrypted key/value store behind the starring switch",
            { SettingsModuleScreen(it) },
        ),
        ModuleSpec(
            "secure-store",
            "secure-store",
            "Secure store",
            "A value through Keystore or Keychain and back",
            { SecureStoreScreen(it) },
        ),
        ModuleSpec("biometric", "biometric", "Biometric prompt", "Gate the token behind a fingerprint or face", { BiometricScreen(it) }),
        ModuleSpec("device-integrity", "device-integrity", "Device integrity", "Root, emulator and debugger signals", {
            IntegrityScreen()
        }),
        ModuleSpec("feedback", "feedback", "Haptics and sound", "The same patterns the Save button fires", { FeedbackScreen() }),
        ModuleSpec(
            "offline-outbox",
            "offline-outbox",
            "Outbox",
            "The durable operation log, with entityId and baseVersion",
            { OutboxScreen(it) },
        ),
        ModuleSpec("offline-sync", "offline-sync", "Sync engine", "Health, events, dead letters and the backoff clock", { SyncScreen(it) }),
    )

/** The three the hub tells the user about before they open anything. */
val NoConsumerBefore: Set<String> = setOf("store", "netlog", "charts", "auth", "biometric", "secure-store", "device-integrity")

/** Toolkit modules deliberately without a screen, with the reason. Shown on the hub so the gap is a statement, not an omission. */
val ModulesWithoutScreen: List<Pair<String, String>> =
    listOf(
        "payments-api and 20 provider modules" to "no payments in a repository browser",
        "ai, ai-mlkit, ai-testing, llm-chat" to "no model or chat feature here",
        "location, app-shell, app-shell-location-gms" to "nothing here needs GPS or platform seams",
        "security" to "Android only, and the integrity screen covers the cross-platform check",
        "designsystem-wallet-gms" to "a Google Pay button",
        "bots-policy" to "a game-search shell",
    )
