package com.pandalai.githubrepofinder.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.pandalai.githubrepofinder.shared.App
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.data.RoomSavedStore
import com.pandalai.githubrepofinder.shared.data.buildAppDatabase
import com.pandalai.githubrepofinder.shared.nav.parseDeepLink
import com.pandalai.githubrepofinder.shared.platform.PersistentServices
import com.siddharth.kmp.settings.SecureSettingsFactory

fun main(args: Array<String>) =
    application {
        val app =
            AppContainer(
                PersistentServices(
                    platformName = "Desktop (JVM)",
                    savedStore = RoomSavedStore(buildAppDatabase(), "Room 3 on SQLite (~/.github-repo-finder)"),
                    settings = SecureSettingsFactory().create(),
                    settingsBackend = "AES-GCM file, key beside it (desktop)",
                ),
            )
        // A link as the first argument opens that repository: `run --args="githubrepofinder://repo/JetBrains/compose-multiplatform"`.
        Window(onCloseRequest = ::exitApplication, title = "GithubRepoFinder") {
            App(app, initialRoutes = args.firstOrNull()?.let(::parseDeepLink))
        }
    }
