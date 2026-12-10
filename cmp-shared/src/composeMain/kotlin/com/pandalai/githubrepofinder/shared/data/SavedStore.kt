package com.pandalai.githubrepofinder.shared.data

import com.siddharth.kmp.offlinesync.InMemorySyncStore
import com.siddharth.kmp.offlinesync.Op
import com.siddharth.kmp.offlinesync.SyncStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Where saved repositories live. Every implementation is also the [SyncStore] the engine drives, so the
 * entity table and the outbox are one object with one set of transactions.
 */
interface SavedStore : SyncStore<SavedRepo, NoAttachment> {
    /** Human-readable backing, shown on the sync screen: "Room 3 on SQLite", "memory (not durable)". */
    val backend: String

    fun observeSaved(): Flow<List<SavedRepo>>

    suspend fun get(fullName: String): SavedRepo?

    /** The app's one write path: the new row and the op that carries it to GitHub, together. */
    suspend fun applyLocalChange(
        repo: SavedRepo,
        op: Op,
    )
}

/** For the browser build (no database worker wired) and for tests. Not durable. */
class MemorySavedStore(
    private val inner: InMemorySyncStore<SavedRepo, NoAttachment> =
        InMemorySyncStore(
            policy = SavedPolicy,
            idOf = { it.fullName },
            versionOf = { it.version },
            withVersion = { repo, version -> repo.copy(version = version) },
            attachmentIdOf = { "" },
            attachmentOwnerOf = { "" },
        ),
) : SavedStore,
    SyncStore<SavedRepo, NoAttachment> by inner {
    override val backend: String = "memory (lost on reload)"

    override fun observeSaved(): Flow<List<SavedRepo>> =
        inner.observeEntities().map { rows -> rows.filter { it.saved }.sortedByDescending { it.updatedAt } }

    override suspend fun get(fullName: String): SavedRepo? = inner.entity(fullName)

    override suspend fun applyLocalChange(
        repo: SavedRepo,
        op: Op,
    ) = inner.applyLocalChange(repo, op)
}
