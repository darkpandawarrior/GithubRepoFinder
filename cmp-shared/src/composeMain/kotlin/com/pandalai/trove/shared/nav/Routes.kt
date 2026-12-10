package com.pandalai.trove.shared.nav

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/** Every destination. A sealed type, so one polymorphic registration covers the browser and iOS (no reflection there). */
@Serializable
sealed interface Route : NavKey

/** Tab 1: trending, topics and search. */
@Serializable
data object DiscoverRoute : Route

/** One search: a typed query or a topic such as `topic:android`. */
@Serializable
data class ResultsRoute(
    val query: String,
) : Route

@Serializable
data class RepoRoute(
    val owner: String,
    val name: String,
) : Route {
    val fullName: String get() = "$owner/$name"
}

/** Tab 2: what you kept. */
@Serializable
data object TroveRoute : Route

/** Two or three kept repositories side by side, by full name. */
@Serializable
data class CompareRoute(
    val names: List<String>,
) : Route

/** Tab 3. */
@Serializable
data object SettingsRoute : Route

@Serializable
data object AboutRoute : Route

/** The 16 toolkit module screens' index, reached from About. */
@Serializable
data object UnderTheHoodRoute : Route

@Serializable
data class ModuleRoute(
    val id: String,
) : Route

internal val RouteSavedStateConfig =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(DiscoverRoute::class)
                    subclass(ResultsRoute::class)
                    subclass(RepoRoute::class)
                    subclass(TroveRoute::class)
                    subclass(CompareRoute::class)
                    subclass(SettingsRoute::class)
                    subclass(AboutRoute::class)
                    subclass(UnderTheHoodRoute::class)
                    subclass(ModuleRoute::class)
                }
            }
    }

/** The three tabs. Anything else is pushed on top of one of them. */
val TopLevelRoutes: List<Route> = listOf(DiscoverRoute, TroveRoute, SettingsRoute)
