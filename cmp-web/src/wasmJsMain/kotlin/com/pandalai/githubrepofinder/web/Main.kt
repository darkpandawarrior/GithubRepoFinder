package com.pandalai.githubrepofinder.web

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import com.pandalai.githubrepofinder.shared.App
import com.pandalai.githubrepofinder.shared.AppContainer
import com.pandalai.githubrepofinder.shared.data.MemorySavedStore
import com.pandalai.githubrepofinder.shared.data.RoomSavedStore
import com.pandalai.githubrepofinder.shared.data.SavedStore
import com.pandalai.githubrepofinder.shared.data.buildAppDatabase
import com.pandalai.githubrepofinder.shared.nav.parseDeepLink
import com.pandalai.githubrepofinder.shared.platform.WebServices
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.Worker

private fun sqliteWorker(): Worker = js("""new Worker(new URL("sqlite-wasm-worker/worker.js", import.meta.url))""")

/**
 * Room 3 on SQLite in a Web Worker, storing to OPFS. The worker can refuse (a second tab already holds the OPFS
 * pool, or the browser has no OPFS), in which case saves fall back to memory and the Sync screen says so.
 */
private fun savedStore(): SavedStore =
    runCatching { RoomSavedStore(buildAppDatabase(WebWorkerSQLiteDriver(sqliteWorker())), "Room 3 on SQLite (OPFS, Web Worker)") }
        .getOrElse { MemorySavedStore() }

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val app = AppContainer(WebServices(savedStore()))
    // The path after the host is the deep link: /owner/name opens that repository.
    val link = parseDeepLink("https://github.com" + window.location.pathname)
    ComposeViewport(document.body!!) { App(app, initialRoutes = link) }
}
