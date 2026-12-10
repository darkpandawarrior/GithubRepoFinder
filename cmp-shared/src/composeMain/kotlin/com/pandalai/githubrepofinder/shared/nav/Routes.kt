package com.pandalai.githubrepofinder.shared.nav

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/** Every destination. A sealed type, so one polymorphic registration covers the browser and iOS (no reflection there). */
@Serializable
sealed interface Route : NavKey

@Serializable
data object SearchRoute : Route

@Serializable
data class DetailRoute(
    val owner: String,
    val name: String,
) : Route {
    val fullName: String get() = "$owner/$name"
}

@Serializable
data object SavedRoute : Route

@Serializable
data object ModulesRoute : Route

@Serializable
data class ModuleRoute(
    val id: String,
) : Route

@Serializable
data object SettingsRoute : Route

internal val RouteSavedStateConfig =
    SavedStateConfiguration {
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(SearchRoute::class)
                    subclass(DetailRoute::class)
                    subclass(SavedRoute::class)
                    subclass(ModulesRoute::class)
                    subclass(ModuleRoute::class)
                    subclass(SettingsRoute::class)
                }
            }
    }

/** The four top-level tabs. Anything else is pushed on top of one of them. */
val TopLevelRoutes: List<Route> = listOf(SearchRoute, SavedRoute, ModulesRoute, SettingsRoute)
