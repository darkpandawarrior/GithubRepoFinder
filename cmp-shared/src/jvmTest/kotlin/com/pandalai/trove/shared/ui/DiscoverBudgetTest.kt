package com.pandalai.trove.shared.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.github.RateLimiter
import com.pandalai.trove.shared.github.TrendWindow
import com.pandalai.trove.shared.platform.MemoryServices
import com.pandalai.trove.shared.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Discover budget line reads the shared rate limiter, which is a plain object Compose cannot observe. A fast answer takes
 * `loading` false -> true -> false between two frames, so a line keyed only on `loading` and the one-second tick stays one
 * search behind. Results had that bug; this pins the same case on Discover. Frames are advanced by hand and never by a second,
 * so the tick cannot hide a stale line.
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class DiscoverBudgetTest {
    private val github = FakeGithub()
    private val limiter = RateLimiter()
    private lateinit var app: AppContainer

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        github.on("/search/repositories", Reply.Json(searchPage(total = 2, "square/okhttp", "JetBrains/compose")))
        app = AppContainer(MemoryServices("Test"), github.client, limiter = limiter)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a search that finishes between two frames still updates the budget line`() =
        runDesktopComposeUiTest(width = 540, height = 1110) {
            // Six left: the line is hidden until Trending's own first search takes it to five.
            repeat(4) { limiter.tryAcquire() }
            val owner =
                object : ViewModelStoreOwner {
                    override val viewModelStore = ViewModelStore()
                }
            setContent {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    AppTheme(variant = null, dark = false, reducedMotion = true) {
                        DiscoverScreen(app, onSearch = {}, onOpen = {}, onOpenTrove = {})
                    }
                }
            }
            awaitIdleSearch()
            assertEquals(5, limiter.remaining())
            assertTrue(shows("5 of 10 searches left"), "the first load should leave five on screen")

            // A second search, started and finished with no frame drawn in between.
            mainClock.autoAdvance = false
            app.discover.onAction(DiscoverAction.Window(TrendWindow.MONTH))
            val deadline = System.currentTimeMillis() + TimeoutMillis
            while (!settled(TrendWindow.MONTH)) {
                check(System.currentTimeMillis() < deadline) { "the second search never finished" }
                Thread.sleep(PollMillis)
            }
            assertEquals(4, limiter.remaining())

            // Two frames, nowhere near the one-second tick.
            repeat(2) { mainClock.advanceTimeByFrame() }
            assertTrue(shows("4 of 10 searches left"), "the line is still one search behind after the answer landed")
        }

    /** True once [window] is the one on show and its answer has landed. */
    private fun settled(window: TrendWindow) =
        app.discover.state.value
            .let { !it.loading && it.window == window && it.fetchedAt != null }

    private fun ComposeUiTest.shows(text: String) = onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty()

    /** The fake HTTP engine answers on its own thread, so wait in real time for Trending's first page. */
    private fun ComposeUiTest.awaitIdleSearch() {
        val deadline = System.currentTimeMillis() + TimeoutMillis
        while (!settled(TrendWindow.WEEK)) {
            check(System.currentTimeMillis() < deadline) { "Trending never loaded" }
            Thread.sleep(PollMillis)
            waitForIdle()
        }
        waitForIdle()
    }

    private companion object {
        const val TimeoutMillis = 15_000L
        const val PollMillis = 50L
    }
}
