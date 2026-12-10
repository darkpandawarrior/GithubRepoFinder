package com.pandalai.trove.shared.ui

import androidx.lifecycle.viewModelScope
import com.pandalai.trove.shared.data.CommitLine
import com.pandalai.trove.shared.data.SavedActions
import com.pandalai.trove.shared.data.SavedRepo
import com.pandalai.trove.shared.data.SavedStore
import com.pandalai.trove.shared.data.Snapshot
import com.pandalai.trove.shared.data.toLine
import com.pandalai.trove.shared.github.ApiFailure
import com.pandalai.trove.shared.github.CoreLimits
import com.pandalai.trove.shared.github.GithubApi
import com.pandalai.trove.shared.github.License
import com.pandalai.trove.shared.github.Owner
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.mvi.BaseViewModel
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result
import com.siddharth.kmp.result.map
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/** One part of the repository page that loads on its own, so a failure in one never blocks the rest. */
sealed interface Section<out T> {
    data object Idle : Section<Nothing>

    data object Loading : Section<Nothing>

    data class Loaded<T>(
        val value: T,
    ) : Section<T>

    /** The request failed; [message] says why in words. [offline] is true when the device had no connection. */
    data class Failed(
        val message: String,
        val offline: Boolean = false,
    ) : Section<Nothing>

    /** Deliberately not requested, with the reason: the hourly budget is nearly spent. */
    data class Skipped(
        val reason: String,
    ) : Section<Nothing>
}

data class RepoState(
    val fullName: String,
    val repo: Repo? = null,
    val headerFailure: String? = null,
    val readme: Section<String> = Section.Idle,
    val languages: Section<Map<String, Long>> = Section.Idle,
    val commits: Section<List<CommitLine>> = Section.Idle,
    /** True while the page is showing what was stored with the kept repository rather than what GitHub just said. */
    val fromSavedCopy: Boolean = false,
    val savedCopyAt: Long? = null,
    /** True once the load has finished, successfully or not; false while the header or any section is still on its way. */
    val settled: Boolean = false,
)

sealed interface RepoAction {
    data object Keep : RepoAction

    data object Remove : RepoAction

    data object Retry : RepoAction

    data class Shelve(
        val shelf: String?,
    ) : RepoAction

    data class Note(
        val text: String,
    ) : RepoAction
}

/**
 * One repository page. A kept repository opens from its stored copy and costs nothing; anything else spends up to three
 * requests of the hourly core budget (README, languages, commits), the last two only while at least
 * [CoreLimits.LOW_WATER] remain.
 */
class RepoViewModel(
    private val fullName: String,
    private val api: GithubApi,
    private val store: SavedStore,
    private val actions: SavedActions,
    private val seen: MutableMap<String, Repo>,
    private val now: () -> Long,
) : BaseViewModel<RepoState, Unit, RepoAction>(RepoState(fullName)) {
    private var load: Job? = null

    init {
        load()
    }

    override fun onAction(action: RepoAction) {
        when (action) {
            RepoAction.Keep -> keep()
            RepoAction.Remove -> viewModelScope.launch { actions.unsave(fullName) }
            RepoAction.Retry -> load()
            is RepoAction.Shelve -> viewModelScope.launch { actions.shelve(fullName, action.shelf) }
            is RepoAction.Note -> viewModelScope.launch { actions.setNote(fullName, action.text) }
        }
    }

    private fun keep() {
        val s = currentState
        val repo = s.repo ?: return
        val snapshot = snapshotOf(s)
        viewModelScope.launch { actions.save(repo, snapshot) }
    }

    private fun snapshotOf(s: RepoState): Snapshot? {
        val readme = (s.readme as? Section.Loaded)?.value
        val languages = (s.languages as? Section.Loaded)?.value.orEmpty()
        val commits = (s.commits as? Section.Loaded)?.value.orEmpty()
        if (readme == null && languages.isEmpty() && commits.isEmpty()) return null
        return Snapshot(takenAt = now(), readme = readme, languages = languages, commits = commits)
    }

    private fun load() {
        load?.cancel()
        setState { copy(settled = false, headerFailure = null) }
        load =
            viewModelScope.launch {
                try {
                    loadOnce()
                } finally {
                    setState { copy(settled = true) }
                }
            }
    }

    private suspend fun loadOnce() {
        val kept = store.get(fullName)?.takeIf { it.saved }
        var repo = seen[fullName] ?: kept?.toRepo()
        if (repo != null) {
            setState { copy(repo = repo, headerFailure = null) }
        } else {
            when (val r = api.repo(fullName)) {
                is Result.Success -> {
                    repo = r.data
                    seen[fullName] = r.data
                    setState { copy(repo = r.data, headerFailure = null) }
                }
                is Result.Failure -> {
                    setState { copy(headerFailure = failureWords(r.error.error, r.error.message)) }
                    return
                }
            }
        }
        val stored = kept?.snapshot
        if (stored != null) showSavedCopy(stored)
        val stale = stored == null || now() - stored.takenAt >= SavedActions.SNAPSHOT_MAX_AGE_MILLIS
        if (stale) fetchSections(checkNotNull(repo), hasCopy = stored != null)
    }

    private fun showSavedCopy(saved: Snapshot) =
        setState {
            copy(
                readme = saved.readme?.let { Section.Loaded(it) } ?: Section.Idle,
                languages = if (saved.languages.isEmpty()) Section.Idle else Section.Loaded(saved.languages),
                commits = if (saved.commits.isEmpty()) Section.Idle else Section.Loaded(saved.commits),
                fromSavedCopy = true,
                savedCopyAt = saved.takenAt,
            )
        }

    private suspend fun fetchSections(
        repo: Repo,
        hasCopy: Boolean,
    ) {
        val roomy = api.coreLimiter.remaining() > CoreLimits.LOW_WATER
        // With a stored copy on screen, a failed refresh must not replace it with an error: keep the copy, say nothing.
        if (!hasCopy) {
            val extra = if (roomy) Section.Loading else Section.Skipped(LOW_BUDGET)
            setState { copy(readme = Section.Loading, languages = extra, commits = extra) }
        }
        val readme = viewModelScope.async { api.readme(fullName) }
        val languages = if (roomy) viewModelScope.async { api.languages(fullName) } else null
        val commits = if (roomy) viewModelScope.async { api.commits(fullName) } else null
        val readmeResult = readme.await()
        val languagesResult = languages?.await()
        val commitsResult = commits?.await()

        setState {
            copy(
                readme = readmeResult.asSection(hasCopy, this.readme),
                languages = languagesResult?.asSection(hasCopy, this.languages) ?: this.languages,
                commits = commitsResult?.map { items -> items.map { it.toLine() } }?.asSection(hasCopy, this.commits) ?: this.commits,
                fromSavedCopy = hasCopy && (readmeResult is Result.Failure),
            )
        }
        val s = currentState
        val snapshot = snapshotOf(s)
        if (snapshot != null && readmeResult is Result.Success) actions.refreshSnapshot(repo, snapshot)
    }

    private fun <T> Result<T, ApiFailure>.asSection(
        hasCopy: Boolean,
        previous: Section<T>,
    ): Section<T> =
        when (this) {
            is Result.Success -> Section.Loaded(data)
            is Result.Failure ->
                if (hasCopy && previous is Section.Loaded) {
                    previous
                } else {
                    Section.Failed(failureWords(error.error, error.message), offline = error.error == DataError.Network.NO_INTERNET)
                }
        }

    companion object {
        const val LOW_BUDGET = "Hourly limit nearly reached, so this part is skipped"
    }
}

/** Plain words for a failure; never a bare status code. */
fun failureWords(
    error: DataError.Network,
    message: String,
): String =
    when (error) {
        DataError.Network.NO_INTERNET -> "Needs a connection"
        DataError.Network.NOT_FOUND -> "This repository no longer exists, or was renamed"
        DataError.Network.TOO_MANY_REQUESTS -> message
        DataError.Network.FORBIDDEN -> "GitHub is limiting requests right now. Try again later"
        else -> "GitHub could not answer ($message)"
    }

/** A [Repo] rebuilt from what was kept, so a kept repository can show its header with no connection. */
fun SavedRepo.toRepo(): Repo =
    Repo(
        id = repoId,
        fullName = fullName,
        name = fullName.substringAfter('/'),
        owner = Owner(fullName.substringBefore('/')),
        description = description,
        stars = stars,
        forks = forks,
        language = language,
        htmlUrl = htmlUrl,
        pushedAt = pushedAt,
        createdAt = createdAt,
        openIssues = openIssues,
        topics = topics,
        license = license?.let { License(spdxId = it) },
    )
