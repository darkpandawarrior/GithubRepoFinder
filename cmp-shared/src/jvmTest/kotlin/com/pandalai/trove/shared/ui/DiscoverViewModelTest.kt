package com.pandalai.trove.shared.ui

import com.pandalai.trove.shared.github.RateLimiter
import com.pandalai.trove.shared.github.TrendWindow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoverViewModelTest {
    private var clock = Instant.parse("2026-12-10T05:30:00Z")
    private val github = FakeGithub()
    private val seen = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        github.on("/search/repositories", Reply.Json(searchPage()))
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun vm(api: com.pandalai.trove.shared.github.GithubApi = github.api) =
        DiscoverViewModel(api, TrendingCache(5.minutes) { clock }, { clock }, { seen += it.fullName })

    /** Waits for the request in flight. The HTTP engine answers on its own thread, so the test cannot assert straight after an action. */
    private suspend fun DiscoverViewModel.idle() {
        withContext(
            Dispatchers.Default,
        ) { withTimeout(5_000) { state.first { !it.loading && (it.fetchedAt != null || it.failure != null) } } }
    }

    @Test
    fun `nothing is requested until the screen asks`() =
        runTest {
            val vm = vm()
            assertEquals(0, github.requests.size)
            assertEquals(DiscoverView.LOADING, vm.state.value.view)
        }

    @Test
    fun `the first page is one search for this week, most stars first`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            vm.start()
            vm.idle()
            val s = vm.state.value
            assertEquals(DiscoverView.CONTENT, s.view)
            assertEquals(1, github.requests.size)
            val q =
                github.requests
                    .single()
                    .url.parameters
            assertEquals("created:>2026-12-03", q["q"])
            assertEquals("stars", q["sort"])
            assertEquals("desc", q["order"])
            assertEquals("1", q["page"])
            assertEquals(listOf("JetBrains/compose"), seen)
        }

    @Test
    fun `flipping chips back inside five minutes spends nothing`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            vm.onAction(DiscoverAction.Window(TrendWindow.MONTH))
            vm.idle()
            assertEquals(2, github.requests.size)
            vm.onAction(DiscoverAction.Window(TrendWindow.WEEK))
            vm.idle()
            vm.onAction(DiscoverAction.Window(TrendWindow.MONTH))
            vm.idle()
            assertEquals(2, github.requests.size)
            assertEquals(TrendWindow.MONTH, vm.state.value.window)
            assertEquals(DiscoverView.CONTENT, vm.state.value.view)
        }

    @Test
    fun `a stale entry is asked for again`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            vm.onAction(DiscoverAction.Window(TrendWindow.MONTH))
            vm.idle()
            clock += 6.minutes
            vm.onAction(DiscoverAction.Window(TrendWindow.WEEK))
            vm.idle()
            assertEquals(3, github.requests.size)
        }

    @Test
    fun `a language chip changes the query`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            vm.onAction(DiscoverAction.Language("Kotlin"))
            vm.idle()
            assertEquals(
                "created:>2026-12-03 language:Kotlin",
                github.requests
                    .last()
                    .url.parameters["q"],
            )
        }

    @Test
    fun `refresh ignores the cache`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            vm.onAction(DiscoverAction.Refresh)
            vm.idle()
            assertEquals(2, github.requests.size)
        }

    @Test
    fun `show more appends the next page and stops at GitHubs cap`() =
        runTest {
            val vm = vm()
            vm.start()
            vm.idle()
            assertTrue(vm.state.value.canLoadMore)
            github.on("/search/repositories", Reply.Json(searchPage(3_400_000, "a/one", "b/two")))
            vm.onAction(DiscoverAction.LoadMore)
            vm.idle()
            assertEquals(
                "2",
                github.requests
                    .last()
                    .url.parameters["page"],
            )
            assertEquals(3, vm.state.value.items.size)
            assertEquals(3, vm.state.value.nextPage)
        }

    @Test
    fun `a short result has no show more`() =
        runTest {
            github.on("/search/repositories", Reply.Json(searchPage(1)))
            val vm = vm()
            vm.start()
            vm.idle()
            assertEquals(false, vm.state.value.canLoadMore)
        }

    @Test
    fun `no results is its own state, not an error`() =
        runTest {
            github.on("/search/repositories", Reply.Json("""{"total_count":0,"incomplete_results":false,"items":[]}"""))
            val vm = vm()
            vm.start()
            vm.idle()
            assertEquals(DiscoverView.EMPTY, vm.state.value.view)
        }

    @Test
    fun `no network reads as offline`() =
        runTest {
            github.on("/search/repositories", Reply.Offline)
            val vm = vm()
            vm.start()
            vm.idle()
            assertEquals(DiscoverView.OFFLINE, vm.state.value.view)
        }

    @Test
    fun `a refusal from GitHub is an error with words`() =
        runTest {
            github.on("/search/repositories", Reply.Status(io.ktor.http.HttpStatusCode.InternalServerError))
            val vm = vm()
            vm.start()
            vm.idle()
            assertEquals(DiscoverView.ERROR, vm.state.value.view)
        }

    @Test
    fun `a spent budget is shown as a budget, and the request is never sent`() =
        runTest {
            val spent = FakeGithub(searchLimiter = RateLimiter(perMinute = 1, now = { 5_000L }))
            spent.on("/search/repositories", Reply.Json(searchPage()))
            val vm = vm(spent.api)
            vm.start()
            vm.idle()
            vm.onAction(DiscoverAction.Window(TrendWindow.MONTH))
            vm.idle()
            assertEquals(1, spent.requests.size)
            assertEquals(DiscoverView.BUDGET, vm.state.value.view)
            assertTrue(
                vm.state.value.failure!!
                    .retryAfterMillis > 0,
            )
        }
}
