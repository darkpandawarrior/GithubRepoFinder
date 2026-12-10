package com.pandalai.trove.shared.data

import com.pandalai.trove.shared.github.ApiFailure
import com.pandalai.trove.shared.github.GithubApi
import com.siddharth.kmp.offlinesync.ChangePage
import com.siddharth.kmp.offlinesync.Op
import com.siddharth.kmp.offlinesync.OpResult
import com.siddharth.kmp.offlinesync.RemoteApi
import com.siddharth.kmp.result.DataError
import com.siddharth.kmp.result.Result

/**
 * GitHub as the sync engine's "server". Saves and unsaves are device-only bookmarks, so the remote just
 * acknowledges them. Stars go to GitHub, and only when starring is on and the user supplied a token; with
 * either missing the star op is refused as transient, so it waits (and shows as pending) instead of being lost.
 */
class GithubRemote(
    private val api: GithubApi,
    private val token: suspend () -> String?,
    private val starringEnabled: () -> Boolean,
) : RemoteApi<SavedRepo, NoAttachment> {
    override suspend fun push(batch: List<Op>): List<OpResult<SavedRepo>> = batch.map { op -> apply(op) }

    private suspend fun apply(op: Op): OpResult<SavedRepo> =
        when (op.kind) {
            SavedOps.SAVE, SavedOps.UNSAVE, SavedOps.SHELVE, SavedOps.NOTE, SavedOps.SNAPSHOT -> OpResult.Applied(op.baseVersion)
            SavedOps.STAR, SavedOps.UNSTAR -> star(op)
            else -> OpResult.Rejected("unknown operation ${op.kind}", permanent = true)
        }

    private suspend fun star(op: Op): OpResult<SavedRepo> {
        if (!starringEnabled()) return OpResult.Rejected("Starring is off in settings", permanent = false)
        val t = token() ?: return OpResult.Rejected("No GitHub token in settings", permanent = false)
        val result = if (op.kind == SavedOps.STAR) api.star(op.entityId, t) else api.unstar(op.entityId, t)
        return when (result) {
            is Result.Success -> OpResult.Applied(op.baseVersion + 1)
            is Result.Failure -> result.error.toOpResult()
        }
    }

    // GitHub has no change feed for this app: stars go out and nothing comes back.
    override suspend fun pull(
        cursor: String?,
        limit: Int,
    ): ChangePage<SavedRepo, NoAttachment> = ChangePage(emptyList(), emptyList(), emptyList(), nextCursor = "0", hasMore = false)
}

/** Retrying cannot fix a refused token or a missing repository; a rate limit, outage or lost connection it can. */
internal fun ApiFailure.toOpResult(): OpResult<Nothing> =
    when (error) {
        DataError.Network.UNAUTHORIZED -> OpResult.Rejected("GitHub refused the token", permanent = true)
        DataError.Network.FORBIDDEN -> OpResult.Rejected("The token may not star repositories", permanent = true)
        DataError.Network.NOT_FOUND -> OpResult.Rejected("The repository no longer exists", permanent = true)
        else -> OpResult.Rejected("GitHub unreachable or limiting requests ($message)", permanent = false)
    }
