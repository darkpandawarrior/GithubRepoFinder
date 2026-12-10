package com.pandalai.trove.shared.data

import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.offlinesync.Clock
import com.siddharth.kmp.offlinesync.Op
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Every user action on a saved repository: write the row and queue the op, in one store call. */
@OptIn(ExperimentalUuidApi::class)
class SavedActions(
    private val store: SavedStore,
    private val clock: Clock,
) {
    /** Keeps [repo]. [snapshot] is what the page had loaded (README, languages, commits), so the copy is complete at once. */
    suspend fun save(
        repo: Repo,
        snapshot: Snapshot? = null,
    ) {
        val now = clock.nowMillis()
        val existing = store.get(repo.fullName)
        val fresh = SavedRepo.of(repo, now)
        val row =
            if (existing == null) {
                fresh.copy(snapshot = snapshot)
            } else {
                existing
                    .copy(
                        saved = true,
                        keptAt = if (existing.saved) existing.keptAt else now,
                        updatedAt = now,
                        snapshot = snapshot ?: existing.snapshot,
                    ).withNumbersOf(fresh)
            }
        store.applyLocalChange(row, op(row, SavedOps.SAVE))
    }

    suspend fun unsave(fullName: String) {
        val existing = store.get(fullName) ?: return
        val row = existing.copy(saved = false, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, SavedOps.UNSAVE))
    }

    /** Puts [fullName] on [shelf], or takes it off every shelf when [shelf] is null or blank. */
    suspend fun shelve(
        fullName: String,
        shelf: String?,
    ) {
        val existing = store.get(fullName)?.takeIf { it.saved } ?: return
        val name = normalizeShelf(shelf)
        if (existing.shelf == name) return
        val row = existing.copy(shelf = name, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, SavedOps.SHELVE))
    }

    suspend fun setNote(
        fullName: String,
        note: String,
    ) {
        val existing = store.get(fullName)?.takeIf { it.saved } ?: return
        val text = note.trim().take(MAX_NOTE)
        if (existing.note == text) return
        val row = existing.copy(note = text, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, SavedOps.NOTE))
    }

    /**
     * Refreshes the stored copy of a kept repository: new numbers and a new [snapshot]. Skipped when the copy is younger
     * than [SNAPSHOT_MAX_AGE_MILLIS], so opening the same page ten times writes once.
     */
    suspend fun refreshSnapshot(
        repo: Repo,
        snapshot: Snapshot,
    ) {
        val existing = store.get(repo.fullName)?.takeIf { it.saved } ?: return
        val taken = existing.snapshot?.takenAt
        if (taken != null && snapshot.takenAt - taken < SNAPSHOT_MAX_AGE_MILLIS) return
        // A page loaded under a spent budget has no README; never overwrite a good copy with an empty one.
        val merged =
            snapshot.copy(
                readme = snapshot.readme ?: existing.snapshot?.readme,
                languages = snapshot.languages.ifEmpty { existing.snapshot?.languages.orEmpty() },
                commits = snapshot.commits.ifEmpty { existing.snapshot?.commits.orEmpty() },
            )
        val row = existing.copy(snapshot = merged, updatedAt = clock.nowMillis()).withNumbersOf(SavedRepo.of(repo, clock.nowMillis()))
        store.applyLocalChange(row, op(row, SavedOps.SNAPSHOT))
    }

    /** Records that the user wants [fullName] starred (or not). It reaches GitHub when the engine next drains. */
    suspend fun setStarred(
        fullName: String,
        starred: Boolean,
    ) {
        val existing = store.get(fullName) ?: return
        if (existing.starred == starred) return
        val row = existing.copy(starred = starred, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, if (starred) SavedOps.STAR else SavedOps.UNSTAR))
    }

    private fun op(
        row: SavedRepo,
        kind: String,
    ) = Op(
        opId = Uuid.random().toString(),
        entityId = row.fullName,
        kind = kind,
        baseVersion = row.version,
        payload = "",
        createdAt = clock.nowMillis(),
    )

    companion object {
        const val MAX_NOTE = 2_000
        const val MAX_SHELF = 32
        const val SNAPSHOT_MAX_AGE_MILLIS = 24L * 60 * 60 * 1000
    }
}

/** A shelf name as stored: trimmed, single-spaced, at most [SavedActions.MAX_SHELF] characters; blank means no shelf. */
fun normalizeShelf(raw: String?): String? =
    raw
        ?.trim()
        ?.replace(Regex("\\s+"), " ")
        ?.take(SavedActions.MAX_SHELF)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

/** The numbers GitHub reports, taken from [fresh], keeping everything the user wrote. */
private fun SavedRepo.withNumbersOf(fresh: SavedRepo) =
    copy(
        description = fresh.description,
        language = fresh.language,
        stars = fresh.stars,
        forks = fresh.forks,
        openIssues = fresh.openIssues,
        license = fresh.license ?: license,
        createdAt = fresh.createdAt ?: createdAt,
        pushedAt = fresh.pushedAt ?: pushedAt,
        topics = fresh.topics.ifEmpty { topics },
    )
