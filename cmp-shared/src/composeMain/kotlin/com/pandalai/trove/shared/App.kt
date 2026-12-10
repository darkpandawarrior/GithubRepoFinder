package com.pandalai.trove.shared

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.pandalai.trove.shared.github.topicQuery
import com.pandalai.trove.shared.nav.AboutRoute
import com.pandalai.trove.shared.nav.CompareRoute
import com.pandalai.trove.shared.nav.DiscoverRoute
import com.pandalai.trove.shared.nav.ModuleRoute
import com.pandalai.trove.shared.nav.RepoRoute
import com.pandalai.trove.shared.nav.ResultsRoute
import com.pandalai.trove.shared.nav.Route
import com.pandalai.trove.shared.nav.RouteSavedStateConfig
import com.pandalai.trove.shared.nav.SettingsRoute
import com.pandalai.trove.shared.nav.TroveRoute
import com.pandalai.trove.shared.nav.UnderTheHoodRoute
import com.pandalai.trove.shared.platform.PrefKeys
import com.pandalai.trove.shared.theme.AppTheme
import com.pandalai.trove.shared.theme.ThemeMode
import com.pandalai.trove.shared.ui.AboutScreen
import com.pandalai.trove.shared.ui.CompareScreen
import com.pandalai.trove.shared.ui.ContentMaxWidth
import com.pandalai.trove.shared.ui.DiscoverScreen
import com.pandalai.trove.shared.ui.RepoScreen
import com.pandalai.trove.shared.ui.ResultsScreen
import com.pandalai.trove.shared.ui.SettingsScreen
import com.pandalai.trove.shared.ui.TroveIcons
import com.pandalai.trove.shared.ui.TroveScreen
import com.pandalai.trove.shared.ui.UnderTheHood
import com.pandalai.trove.shared.ui.modules.ModuleEnv
import com.pandalai.trove.shared.ui.modules.ModuleSpecs
import com.siddharth.kmp.designsystem.AdaptiveNavigationShell
import com.siddharth.kmp.designsystem.NavDestination
import com.siddharth.kmp.designsystem.screenEnter
import com.siddharth.kmp.designsystem.screenExit
import com.siddharth.kmp.designsystem.theme.ThemeVariant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay

private const val SyncIntervalMillis = 5_000L

/**
 * The single Compose entry point every platform renders. [initialRoutes] is the back stack a deep link asked
 * for (null opens Discover). The shell builds [app] once, because it owns the platform pieces.
 */
@Composable
fun App(
    app: AppContainer,
    initialRoutes: List<Route>? = null,
    systemDark: Boolean = isSystemInDarkTheme(),
) {
    // null is Trove's own palette; a toolkit variant is only ever picked on the Under the hood Design screen.
    var variant by remember { mutableStateOf<ThemeVariant?>(null) }
    var mode by remember { mutableStateOf(ThemeMode.of(app.services.prefs.getString(PrefKeys.APPEARANCE, ThemeMode.SYSTEM.id))) }
    val dark = mode.isDark(systemDark)
    val setMode = { next: ThemeMode ->
        mode = next
        app.services.prefs.putString(PrefKeys.APPEARANCE, next.id)
    }
    AppTheme(variant = variant, dark = dark) {
        Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            val env =
                remember(app, variant, dark) {
                    ModuleEnv(app, variant, { variant = it }, dark, { setMode(if (it) ThemeMode.NIGHT else ThemeMode.LIGHT) })
                }
            Shell(app, env, mode, setMode, initialRoutes ?: listOf(DiscoverRoute))
        }
    }
}

@Composable
private fun Shell(
    app: AppContainer,
    env: ModuleEnv,
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    start: List<Route>,
) {
    val backStack = rememberNavBackStack(RouteSavedStateConfig, *start.toTypedArray())
    // The engine honours its own backoff, so asking often is cheap: a save drains at once, a refused star waits its turn.
    LaunchedEffect(app) {
        while (true) {
            app.engine.syncNow()
            delay(SyncIntervalMillis)
        }
    }
    val tab = backStack.firstOrNull() ?: DiscoverRoute
    val select = { route: Route ->
        if (route != tab || backStack.size > 1) {
            backStack.clear()
            backStack.add(route)
        }
    }
    val destinations =
        remember(tab) {
            persistentListOf(
                NavDestination("discover", "Discover", TroveIcons.Discover, tab == DiscoverRoute) { select(DiscoverRoute) },
                NavDestination("trove", "Trove", TroveIcons.Trove, tab == TroveRoute) { select(TroveRoute) },
                NavDestination("settings", "Settings", TroveIcons.Settings, tab == SettingsRoute) { select(SettingsRoute) },
            )
        }
    val enter = screenEnter()
    val exit = screenExit()
    val openRepo = { owner: String, name: String -> backStack.add(RepoRoute(owner, name)) }

    AdaptiveNavigationShell(destinations) {
        // Wide windows (desktop, tablets, the web) keep one centred column: a list row that runs 1,200 dp has nowhere for the eye
        // to return to. The cap is the Material "expanded" breakpoint, so compact and medium windows are untouched.
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize()) {
                // NavDisplay installs the platform back handler itself; onBack pops one entry and the last one is left to the system.
                NavDisplay(
                    backStack = backStack,
                    onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                    transitionSpec = { enter togetherWith exit },
                    popTransitionSpec = { enter togetherWith exit },
                    entryProvider =
                        entryProvider<NavKey> {
                            entry<DiscoverRoute> {
                                DiscoverScreen(
                                    app,
                                    onSearch = { backStack.add(ResultsRoute(it)) },
                                    onOpen = { openRepo(it.owner.login, it.name) },
                                    onOpenTrove = { select(TroveRoute) },
                                )
                            }
                            entry<ResultsRoute> { key -> ResultsScreen(app, key.query, onOpen = { openRepo(it.owner.login, it.name) }) }
                            entry<RepoRoute> { key -> RepoScreen(app, key, onOpenTopic = { backStack.add(ResultsRoute(topicQuery(it))) }) }
                            entry<TroveRoute> {
                                TroveScreen(
                                    app,
                                    onOpen = { openRepo(it.fullName.substringBefore('/'), it.fullName.substringAfter('/')) },
                                    onCompare = { backStack.add(CompareRoute(it)) },
                                    onDiscover = { select(DiscoverRoute) },
                                )
                            }
                            entry<CompareRoute> { key -> CompareScreen(app, key.names) }
                            entry<SettingsRoute> { SettingsScreen(app, mode, onMode, onAbout = { backStack.add(AboutRoute) }) }
                            entry<AboutRoute> { AboutScreen(app, onUnderTheHood = { backStack.add(UnderTheHoodRoute) }) }
                            entry<UnderTheHoodRoute> { UnderTheHood(onOpen = { backStack.add(ModuleRoute(it)) }) }
                            entry<ModuleRoute> { key ->
                                ModuleSpecs.firstOrNull { it.id == key.id }?.content?.invoke(env)
                                    ?: Text("Unknown module ${key.id}")
                            }
                        },
                )
            }
        }
    }
}
