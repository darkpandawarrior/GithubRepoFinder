package com.pandalai.githubrepofinder.shared.data

import com.pandalai.githubrepofinder.shared.github.Repo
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
    suspend fun save(repo: Repo) {
        val existing = store.get(repo.fullName)
        val row = (existing ?: SavedRepo.of(repo, clock.nowMillis())).copy(saved = true, stars = repo.stars, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, SavedOps.SAVE))
    }

    suspend fun unsave(fullName: String) {
        val existing = store.get(fullName) ?: return
        val row = existing.copy(saved = false, updatedAt = clock.nowMillis())
        store.applyLocalChange(row, op(row, SavedOps.UNSAVE))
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
}
