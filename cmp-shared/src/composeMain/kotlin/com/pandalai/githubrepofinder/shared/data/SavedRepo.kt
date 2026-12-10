package com.pandalai.githubrepofinder.shared.data

import com.pandalai.githubrepofinder.shared.github.Repo
import com.siddharth.kmp.offlinesync.ConflictPolicy
import com.siddharth.kmp.offlinesync.ConflictRule

/**
 * A repository the user kept on this device. The row is the source of truth for the UI; every change to it
 * also appends an [com.siddharth.kmp.offlinesync.Op] in the same transaction, so what the user did and what
 * still has to reach GitHub cannot disagree after a crash.
 *
 * [saved] is the bookmark (device only). [starred] is the star the user asked for, which becomes true on
 * GitHub only after a `star` op drains. [version] counts acknowledged star changes.
 */
data class SavedRepo(
    val fullName: String,
    val repoId: Long,
    val htmlUrl: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val saved: Boolean,
    val starred: Boolean,
    val version: Long,
    val updatedAt: Long,
) {
    companion object {
        fun of(
            repo: Repo,
            now: Long,
        ) = SavedRepo(
            fullName = repo.fullName,
            repoId = repo.id,
            htmlUrl = repo.htmlUrl,
            description = repo.description,
            language = repo.language,
            stars = repo.stars,
            saved = true,
            starred = false,
            version = 1,
            updatedAt = now,
        )
    }
}

/** The app has no append-only side records; the sync contract still wants a type for them. */
data object NoAttachment

/** The four things a user can do to a saved repository. */
object SavedOps {
    const val SAVE = "save"
    const val UNSAVE = "unsave"
    const val STAR = "star"
    const val UNSTAR = "unstar"
}

/**
 * Saving and unsaving are device-only bookmarks and never conflict. A star is the one change another party
 * (GitHub) answers for, so star and unstar are version-checked: the engine holds a repository's later ops
 * back until the earlier star has been acknowledged, which keeps star then unstar in order.
 */
val SavedPolicy =
    ConflictPolicy(
        mapOf(
            SavedOps.SAVE to ConflictRule.APPEND_ONLY,
            SavedOps.UNSAVE to ConflictRule.APPEND_ONLY,
            SavedOps.STAR to ConflictRule.SERVER_OWNED_VERSION_CHECK,
            SavedOps.UNSTAR to ConflictRule.SERVER_OWNED_VERSION_CHECK,
        ),
    )
