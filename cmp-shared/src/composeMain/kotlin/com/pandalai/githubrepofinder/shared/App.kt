package com.pandalai.githubrepofinder.shared

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.pandalai.githubrepofinder.shared.nav.DetailRoute
import com.pandalai.githubrepofinder.shared.nav.ModuleRoute
import com.pandalai.githubrepofinder.shared.nav.ModulesRoute
import com.pandalai.githubrepofinder.shared.nav.Route
import com.pandalai.githubrepofinder.shared.nav.RouteSavedStateConfig
import com.pandalai.githubrepofinder.shared.nav.SavedRoute
import com.pandalai.githubrepofinder.shared.nav.SearchRoute
import com.pandalai.githubrepofinder.shared.nav.SettingsRoute
import com.pandalai.githubrepofinder.shared.nav.TopLevelRoutes
import com.pandalai.githubrepofinder.shared.theme.AppTheme
import com.pandalai.githubrepofinder.shared.ui.DetailScreen
import com.pandalai.githubrepofinder.shared.ui.ModulesHub
import com.pandalai.githubrepofinder.shared.ui.SavedScreen
import com.pandalai.githubrepofinder.shared.ui.SearchScreen
import com.pandalai.githubrepofinder.shared.ui.SettingsScreen
import com.pandalai.githubrepofinder.shared.ui.modules.ModuleEnv
import com.pandalai.githubrepofinder.shared.ui.modules.ModuleSpecs
import com.siddharth.kmp.designsystem.theme.ThemeVariant
import kotlinx.coroutines.delay

private const val SyncIntervalMillis = 5_000L

/**
 * The single Compose entry point every platform renders. [initialRoutes] is the back stack a deep link asked
 * for (null opens the search tab). The shell builds [app] once, because it owns the platform pieces.
 */
@Composable
fun App(
    app: AppContainer,
    initialRoutes: List<Route>? = null,
    systemDark: Boolean = isSystemInDarkTheme(),
) {
    var variant by remember { mutableStateOf(ThemeVariant.DEFAULT) }
    var dark by remember(systemDark) { mutableStateOf(systemDark) }
    AppTheme(variant = variant, dark = dark) {
        Surface(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            val env = remember(app, variant, dark) { ModuleEnv(app, variant, { variant = it }, dark, { dark = it }) }
            Shell(app, env, initialRoutes ?: listOf(SearchRoute))
        }
    }
}

@Composable
private fun Shell(
    app: AppContainer,
    env: ModuleEnv,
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
    val tab = backStack.firstOrNull() ?: SearchRoute

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            // NavDisplay installs the platform back handler itself; onBack pops one entry and the last one is left to the system.
            NavDisplay(
                backStack = backStack,
                onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
                entryProvider =
                    entryProvider<NavKey> {
                        entry<SearchRoute> { SearchScreen(app, onOpen = { backStack.add(DetailRoute(it.owner.login, it.name)) }) }
                        entry<DetailRoute> { DetailScreen(app, it) }
                        entry<SavedRoute> {
                            SavedScreen(app, onOpen = { r ->
                                backStack.add(DetailRoute(r.fullName.substringBefore('/'), r.fullName.substringAfter('/')))
                            })
                        }
                        entry<ModulesRoute> { ModulesHub(onOpen = { backStack.add(ModuleRoute(it)) }) }
                        entry<ModuleRoute> { key ->
                            ModuleSpecs.firstOrNull { it.id == key.id }?.content?.invoke(env)
                                ?: Text("Unknown module ${key.id}")
                        }
                        entry<SettingsRoute> { SettingsScreen(app) }
                    },
            )
        }
        NavigationBar {
            TopLevelRoutes.forEach { route ->
                NavigationBarItem(
                    selected = route == tab,
                    onClick = {
                        if (route != tab || backStack.size > 1) {
                            backStack.clear()
                            backStack.add(route)
                        }
                    },
                    icon = { Text(labelOf(route).take(1)) },
                    label = { Text(labelOf(route)) },
                )
            }
        }
    }
}

private fun labelOf(route: Route): String =
    when (route) {
        SearchRoute -> "Search"
        SavedRoute -> "Saved"
        ModulesRoute -> "Modules"
        SettingsRoute -> "Settings"
        else -> ""
    }
