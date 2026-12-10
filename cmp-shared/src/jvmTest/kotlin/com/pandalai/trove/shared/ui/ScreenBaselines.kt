package com.pandalai.trove.shared.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.pandalai.trove.shared.App
import com.pandalai.trove.shared.AppContainer
import com.pandalai.trove.shared.data.CommitLine
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.data.Snapshot
import com.pandalai.trove.shared.github.Owner
import com.pandalai.trove.shared.github.Repo
import com.pandalai.trove.shared.nav.DiscoverRoute
import com.pandalai.trove.shared.nav.RepoRoute
import com.pandalai.trove.shared.nav.TroveRoute
import com.pandalai.trove.shared.platform.MemoryServices
import com.pandalai.trove.shared.theme.AppTheme
import com.pandalai.trove.shared.theme.ThemeMode
import com.siddharth.kmp.offlinesync.Clock
import com.github.takahirom.roborazzi.RoborazziOptions
import io.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.time.Instant

/**
 * One baseline per screen, in day and night, on the desktop Compose renderer. They are written with
 * `recordRoborazziJvm` and checked by `verifyRoborazziJvm`, which `check` runs. Time is pinned so "3 days ago" stays put.
 * Record them on the CI runner (Actions, Screenshots, Run workflow), not on a laptop: see [LocalDrift].
 */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class ScreenBaselines {
    private val pinned = Instant.parse("2026-12-10T12:00:00Z")
    private val github = FakeGithub()
    private lateinit var app: AppContainer

    private val kept =
        listOf(
            sample(
                "JetBrains/compose-multiplatform",
                "Compose Multiplatform: declarative UI for Android, iOS, desktop and web.",
                18_400,
                1_400,
                "Kotlin",
            ),
            sample("square/okhttp", "Square's meticulous HTTP client for the JVM, Android and GraalVM.", 46_300, 9_200, "Kotlin"),
            sample("rust-lang/rust-analyzer", "A Rust compiler front-end for IDEs.", 15_900, 1_700, "Rust"),
            sample("tailscale/tailscale", "The easiest, most secure way to use WireGuard and 2FA.", 21_800, 1_700, "Go"),
        )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        github.on("/search/repositories", Reply.Json(searchJson()))
        github.on("/repos/JetBrains/compose-multiplatform", Reply.Json(repoJson(kept[0])))
        github.on("/repos/JetBrains/compose-multiplatform/readme", Reply.Text(README))
        github.on(
            "/repos/JetBrains/compose-multiplatform/languages",
            Reply.Json("""{"Kotlin":9210000,"Swift":310000,"JavaScript":52000,"Shell":31000,"Java":12000}"""),
        )
        github.on("/repos/JetBrains/compose-multiplatform/commits", Reply.Json(COMMITS_JSON))
        app = AppContainer(MemoryServices("Test"), github.client, clock = Clock { pinned.toEpochMilliseconds() })
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun sample(
        fullName: String,
        description: String,
        stars: Int,
        forks: Int,
        language: String,
    ) = Repo(
        id = fullName.hashCode().toLong(),
        fullName = fullName,
        name = fullName.substringAfter('/'),
        owner = Owner(fullName.substringBefore('/')),
        description = description,
        stars = stars,
        forks = forks,
        language = language,
        htmlUrl = "https://github.com/$fullName",
        pushedAt = "2026-12-09T08:00:00Z",
        createdAt = "2019-05-01T00:00:00Z",
        openIssues = 120 + stars % 90,
        topics = listOf("kotlin", "android", "multiplatform").take(1 + stars % 3),
    )

    private fun repoJson(r: Repo) =
        """{"id":${r.id},"name":"${r.name}","full_name":"${r.fullName}","owner":{"login":"${r.owner.login}"},"description":"${r.description}",
"stargazers_count":${r.stars},"forks_count":${r.forks},"language":"${r.language}","html_url":"${r.htmlUrl}","topics":["compose","kotlin-multiplatform","android","ios"],
"open_issues_count":${r.openIssues},"pushed_at":"${r.pushedAt}","created_at":"${r.createdAt}","license":{"spdx_id":"Apache-2.0","name":"Apache License 2.0"}}"""

    /** A search page of the same four repositories, with their real descriptions and numbers. */
    private fun searchJson() = """{"total_count":48213,"incomplete_results":false,"items":[${kept.joinToString(",") { repoJson(it) }}]}"""

    private fun keepAll(withSnapshot: Boolean = true) =
        runBlocking {
            val snapshot =
                Snapshot(
                    takenAt = pinned.toEpochMilliseconds() - 3_600_000L,
                    readme = README,
                    languages = mapOf("Kotlin" to 9_210_000L, "Swift" to 310_000L, "JavaScript" to 52_000L, "Shell" to 31_000L),
                    commits =
                        listOf(
                            CommitLine("a1b2c3d", "Fix the iOS back gesture on iPad", "Ada", "2026-12-09T10:00:00Z"),
                            CommitLine("9f8e7d6", "Update Kotlin to 2.5.0", "Bob", "2026-12-08T10:00:00Z"),
                        ),
                )
            kept.forEachIndexed { i, repo ->
                app.seen[repo.fullName] = repo
                app.actions.save(repo, if (withSnapshot && i == 0) snapshot else null)
            }
            app.actions.shelve(kept[0].fullName, "To read")
            app.actions.shelve(kept[1].fullName, "To read")
            app.actions.shelve(kept[2].fullName, "Reference")
            app.actions.setNote(kept[0].fullName, "Read the resources chapter before the iOS port.")
        }

    /** Fetches Trending before the screen is drawn, so the picture never races the HTTP engine's own thread. */
    private fun preloadDiscover() =
        runBlocking {
            app.discover.start()
            withContext(Dispatchers.Default) {
                withTimeout(
                    PreloadTimeoutMillis,
                ) { app.discover.state.first { !it.loading && (it.fetchedAt != null || it.failure != null) } }
            }
        }

    private fun seedStarWaiting() = runBlocking { app.actions.setStarred(kept[1].fullName, true) }

    private fun saved(): List<SavedRepo> = runBlocking { kept.mapNotNull { app.store.get(it.fullName) } }

    /** Renders [content] at phone size and compares it with `screenshots/<name>-<mode>.png`, once [ready] is on screen. */
    private fun shoot(
        name: String,
        dark: Boolean,
        fontScale: Float = 1f,
        ready: List<String> = emptyList(),
        size: IntSize = Phone,
        density: Float = PhoneDensity,
        content: @Composable () -> Unit,
    ) = runDesktopComposeUiTest(width = size.width, height = size.height) {
        darkNow = dark
        val owner =
            object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            }
        setContent {
            CompositionLocalProvider(
                LocalViewModelStoreOwner provides owner,
                LocalClock provides { pinned },
                LocalDensity provides Density(density, fontScale),
            ) {
                AppTheme(variant = null, dark = dark, reducedMotion = true) {
                    Surface(Modifier.fillMaxSize()) { content() }
                }
            }
        }
        // The fake HTTP engine answers on real threads, so poll in real time rather than only advancing the test clock.
        // Every marker must be on screen: the first one alone can be a loading state that is about to change.
        val deadline = System.currentTimeMillis() + ReadyTimeoutMillis
        while (ready.any { onAllNodesWithText(it, substring = true).fetchSemanticsNodes().isEmpty() }) {
            if (System.currentTimeMillis() > deadline) {
                println("STATE-DUMP ${app.discover.state.value} requests=${github.requests.size}")
                println("TREE-DUMP " + onRoot().printToString(60))
                error("$ready never appeared")
            }
            Thread.sleep(PollMillis)
            waitForIdle()
        }
        // Typefaces load asynchronously from resources; let them land before the picture is taken.
        Thread.sleep(FontSettleMillis)
        waitForIdle()
        onRoot().captureRoboImage(
            "screenshots/$name-${if (dark) "dark" else "light"}${if (fontScale != 1f) "-x${fontScale.toInt()}" else ""}.png",
            roborazziOptions = RoborazziOptions(compareOptions = RoborazziOptions.CompareOptions(changeThreshold = changeThreshold)),
        )
    }

    /** Day then night, each on a fresh app so neither sees the other's state. [seed] fills the app before the screen is drawn. */
    private fun both(
        name: String,
        ready: List<String> = emptyList(),
        fontScale: Float = 1f,
        size: IntSize = Phone,
        density: Float = PhoneDensity,
        seed: () -> Unit = {},
        content: @Composable () -> Unit,
    ) {
        listOf(false, true).forEach { dark ->
            setUp()
            seed()
            shoot(name, dark = dark, fontScale = fontScale, ready = ready, size = size, density = density, content = content)
        }
    }

    @Test
    fun discover() {
        both("discover", ready = listOf("okhttp"), seed = {
            keepAll()
            preloadDiscover()
        }) { DiscoverScreen(app, onSearch = {}, onOpen = {}, onOpenTrove = {}) }
    }

    @Test
    fun discoverOffline() {
        both("discover-offline", ready = listOf("Your Trove still works"), seed = {
            github.on("/search/repositories", Reply.Offline)
            preloadDiscover()
        }) { DiscoverScreen(app, onSearch = {}, onOpen = {}, onOpenTrove = {}) }
    }

    // Desktop-sized renders of the whole shell, for the README: the same code the desktop window runs, at window size.
    @Test
    fun desktopTrove() {
        both("desktop-trove", ready = listOf("Your Trove"), size = Wide, density = 1f, seed = { keepAll() }) {
            App(app, listOf(TroveRoute), systemDark = darkNow)
        }
    }

    @Test
    fun desktopDiscover() {
        both("desktop-discover", ready = listOf("okhttp"), size = Wide, density = 1f, seed = {
            keepAll()
            preloadDiscover()
        }) {
            App(app, listOf(DiscoverRoute), systemDark = darkNow)
        }
    }

    @Test
    fun desktopRepo() {
        both("desktop-repo", ready = listOf("Saved copy"), size = Wide, density = 1f, seed = { keepAll() }) {
            App(app, listOf(RepoRoute("JetBrains", "compose-multiplatform")), systemDark = darkNow)
        }
    }

    @Test
    fun results() {
        both("results", ready = listOf("matches", "9 of 10 searches")) { ResultsScreen(app, "topic:android", onOpen = {}) }
    }

    @Test
    fun repo() {
        both("repo", ready = listOf("A UI toolkit"), seed = {
            app.seen[kept[0].fullName] = kept[0]
        }) { RepoScreen(app, RepoRoute("JetBrains", "compose-multiplatform"), onOpenTopic = {}) }
    }

    @Test
    fun repoKept() {
        both("repo-kept", ready = listOf("Saved copy"), seed = {
            keepAll()
        }) { RepoScreen(app, RepoRoute("JetBrains", "compose-multiplatform"), onOpenTopic = {}) }
    }

    @Test
    fun repoKeptLargeText() {
        both("repo-kept", ready = listOf("Saved copy"), fontScale = 2f, seed = {
            keepAll()
        }) { RepoScreen(app, RepoRoute("JetBrains", "compose-multiplatform"), onOpenTopic = {}) }
    }

    @Test
    fun repoOffline() {
        val offline = {
            listOf("/readme", "/languages", "/commits").forEach { github.on("/repos/JetBrains/compose-multiplatform$it", Reply.Offline) }
            app.seen[kept[0].fullName] = kept[0]
        }
        both("repo-offline", ready = listOf("Needs a connection"), seed = offline) {
            RepoScreen(app, RepoRoute("JetBrains", "compose-multiplatform"), onOpenTopic = {})
        }
    }

    @Test
    fun trove() {
        both("trove", ready = listOf("Your Trove"), seed = {
            keepAll()
            seedStarWaiting()
        }) { TroveScreen(app, onOpen = {}, onCompare = {}, onDiscover = {}) }
    }

    @Test
    fun troveLargeText() {
        both(
            "trove",
            ready = listOf("Your Trove"),
            fontScale = 2f,
            seed = { keepAll() },
        ) { TroveScreen(app, onOpen = {}, onCompare = {}, onDiscover = {}) }
    }

    @Test
    fun troveEmpty() {
        both("trove-empty", ready = listOf("Nothing kept yet")) { TroveScreen(app, onOpen = {}, onCompare = {}, onDiscover = {}) }
    }

    @Test
    fun compare() {
        both("compare", ready = listOf("Compare"), seed = { keepAll() }) { CompareScreen(app, saved().take(3).map { it.fullName }) }
    }

    @Test
    fun settings() {
        both("settings", ready = listOf("Appearance")) { SettingsScreen(app, ThemeMode.SYSTEM, onMode = {}, onAbout = {}) }
    }

    @Test
    fun about() {
        both("about", ready = listOf("Privacy")) { AboutScreen(app, onUnderTheHood = {}) }
    }

    @Test
    fun underTheHood() {
        both("under-the-hood", ready = listOf("Under the hood")) { UnderTheHood(onOpen = {}) }
    }

    private var darkNow = false

    /** Exact on CI, where the baselines were drawn. Off CI, see [LocalDrift]. */
    private val changeThreshold = if (System.getProperty("trove.exactBaselines") == "true") 0f else LocalDrift

    private companion object {
        val Phone = IntSize(540, 1110)
        val Wide = IntSize(1280, 800)
        const val PhoneDensity = 1.5f

        /**
         * Share of pixels that may differ when the baselines are checked off CI. Measured 2026-12-10, the CI runner (macOS 26.7,
         * arm64) against the Mac the first baselines came from (macOS 27): 34 images, 0.05% to 0.21% of pixels differ, by at
         * most 62 of 255 on a channel, and no image changes size. 0.25% passes that. CI itself allows nothing.
         */
        const val LocalDrift = 0.0025f
        const val FontSettleMillis = 1_200L
        const val ReadyTimeoutMillis = 15_000L
        const val PollMillis = 100L
        const val PreloadTimeoutMillis = 15_000L
        val README =
            """
            # Compose Multiplatform

            A UI toolkit for **Android, iOS, desktop and web**, sharing one declarative codebase. A UI toolkit built on Kotlin.

            ## Getting started

            - Add the Gradle plugin
            - Write a `@Composable` function
            - Run it on every target

            > Stable on all five targets.
            """.trimIndent()
    }
}
