package com.pandalai.trove.shared.data

import com.pandalai.trove.shared.github.CommitItem
import com.pandalai.trove.shared.github.Repo
import com.siddharth.kmp.offlinesync.ConflictPolicy
import com.siddharth.kmp.offlinesync.ConflictRule
import kotlinx.serialization.Serializable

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
    /** When it was first kept (or last re-kept after a removal). "Recently kept" sorts on this, so editing a note does not reorder the list. */
    val keptAt: Long = updatedAt,
    /** The shelf the user put it on, or null for none. One shelf at most. */
    val shelf: String? = null,
    /** The user's own words about it. */
    val note: String = "",
    val forks: Int = 0,
    val openIssues: Int = 0,
    val license: String? = null,
    val createdAt: String? = null,
    val pushedAt: String? = null,
    /** GitHub topics, so "your topics" and "topics in common" work offline. */
    val topics: List<String> = emptyList(),
    /** What was readable the last time the repository page was open while online. Null until then. */
    val snapshot: Snapshot? = null,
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
            keptAt = now,
            forks = repo.forks,
            openIssues = repo.openIssues,
            license = repo.license?.short,
            createdAt = repo.createdAt,
            pushedAt = repo.pushedAt,
            topics = repo.topics,
        )
    }
}

/**
 * The README, language breakdown and latest commits as they were when last seen online, stored with the repository so
 * a kept page opens with no connection and costs no request.
 */
@Serializable
data class Snapshot(
    val takenAt: Long,
    val readme: String? = null,
    val languages: Map<String, Long> = emptyMap(),
    val commits: List<CommitLine> = emptyList(),
)

@Serializable
data class CommitLine(
    val sha: String,
    val title: String,
    val author: String?,
    val date: String?,
)

private const val ShortShaLength = 7
private const val CommitTitleLength = 120
private const val TitleMaxLength = 120

/** [CommitItem] cut down to the line the activity list shows: the first line of the message. */
fun CommitItem.toLine() =
    CommitLine(
        sha = sha.take(ShortShaLength),
        title =
            commit.message
                .lineSequence()
                .first()
                .take(CommitTitleLength),
        author = commit.author?.name,
        date = commit.author?.date,
    )

/** The app has no append-only side records; the sync contract still wants a type for them. */
data object NoAttachment

/** What can happen to a saved repository. The first four are the user's; SNAPSHOT is the app refreshing its saved copy. */
object SavedOps {
    const val SAVE = "save"
    const val UNSAVE = "unsave"
    const val STAR = "star"
    const val UNSTAR = "unstar"
    const val SHELVE = "shelve"
    const val NOTE = "note"
    const val SNAPSHOT = "snapshot"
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
            SavedOps.SHELVE to ConflictRule.APPEND_ONLY,
            SavedOps.NOTE to ConflictRule.APPEND_ONLY,
            SavedOps.SNAPSHOT to ConflictRule.APPEND_ONLY,
            SavedOps.STAR to ConflictRule.SERVER_OWNED_VERSION_CHECK,
            SavedOps.UNSTAR to ConflictRule.SERVER_OWNED_VERSION_CHECK,
        ),
    )
