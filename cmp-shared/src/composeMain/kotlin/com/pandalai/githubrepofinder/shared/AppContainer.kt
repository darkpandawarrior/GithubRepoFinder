package com.pandalai.githubrepofinder.shared

import com.pandalai.githubrepofinder.shared.data.GithubRemote
import com.pandalai.githubrepofinder.shared.data.SavedActions
import com.pandalai.githubrepofinder.shared.data.SavedPolicy
import com.pandalai.githubrepofinder.shared.github.GithubApi
import com.pandalai.githubrepofinder.shared.github.RateLimiter
import com.pandalai.githubrepofinder.shared.github.Repo
import com.pandalai.githubrepofinder.shared.platform.PlatformServices
import com.pandalai.githubrepofinder.shared.platform.PrefKeys
import com.pandalai.githubrepofinder.shared.ui.SearchViewModel
import com.siddharth.kmp.netlog.NetworkLogPlugin
import com.siddharth.kmp.netlog.NetworkLogStore
import com.siddharth.kmp.network.createHttpClient
import com.siddharth.kmp.offlinesync.Clock
import com.siddharth.kmp.offlinesync.SyncEngine
import io.ktor.client.HttpClient
import kotlin.time.Clock as KotlinClock

/** The app's object graph, built once per process from what the platform shell supplies. No DI framework: it is twelve lines. */
class AppContainer(
    val services: PlatformServices,
    client: HttpClient? = null,
    val limiter: RateLimiter = RateLimiter(),
    val clock: Clock = Clock { KotlinClock.System.now().toEpochMilliseconds() },
) {
    val netlog = NetworkLogStore()

    // retry = false: the search budget is 10 a minute, and a silent retry spends it without telling the user.
    private val http: HttpClient =
        client ?: createHttpClient(retry = false).config { install(NetworkLogPlugin(netlog)) }

    val api = GithubApi(http, limiter)

    /** Repositories seen this session, so a detail screen opens without another request. */
    val seen = mutableMapOf<String, Repo>()
    val store = services.savedStore
    val actions = SavedActions(store, clock)

    /** One search state for the whole process: the tabs and the MVI and chart screens all read the same one. */
    val search by lazy { SearchViewModel(this) }

    val engine =
        SyncEngine(
            store = store,
            api =
                GithubRemote(
                    api = api,
                    token = { services.tokens.read() },
                    starringEnabled = { services.prefs.getBoolean(PrefKeys.STARRING, false) },
                ),
            clock = clock,
            policy = SavedPolicy,
        )
}
