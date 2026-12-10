package com.pandalai.githubrepofinder.shared.data

import androidx.room3.ConstructedBy
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import com.siddharth.kmp.offlineoutbox.OpOutboxDao
import com.siddharth.kmp.offlineoutbox.OpOutboxEntity
import com.siddharth.kmp.offlinesync.Op
import com.siddharth.kmp.offlinesync.OutboxEntry
import com.siddharth.kmp.offlinesync.OutboxLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Entity(tableName = "saved_repos")
data class SavedRow(
    @PrimaryKey val fullName: String,
    val repoId: Long,
    val htmlUrl: String,
    val description: String?,
    val language: String?,
    val stars: Int,
    val saved: Boolean,
    val starred: Boolean,
    val version: Long,
    val updatedAt: Long,
)

@Dao
interface SavedDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(row: SavedRow)

    @Query("SELECT * FROM saved_repos WHERE saved = 1 ORDER BY updatedAt DESC")
    fun observeSaved(): Flow<List<SavedRow>>

    @Query("SELECT * FROM saved_repos WHERE fullName = :fullName")
    suspend fun get(fullName: String): SavedRow?
}

/**
 * The outbox DAO under this app's own name. Room writes `<Dao>_Impl` into the DAO's package, so listing the toolkit's
 * `OpOutboxDao` here would generate `OpOutboxDao_Impl` a second time (the toolkit's own build already made one) and the
 * Android dex merge fails with "defined multiple times". A sub-interface inherits every query and gets its own Impl.
 */
@Dao
interface AppOutboxDao : OpOutboxDao

/**
 * The app's own database. It lists `:offline-outbox`'s entity and DAO next to its own table, which is what
 * lets one transaction cover the repository row and its outbox row.
 */
@Database(entities = [SavedRow::class, OpOutboxEntity::class], version = 1, exportSchema = false)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun saved(): SavedDao

    abstract fun outbox(): AppOutboxDao
}

@Suppress("NO_ACTUAL_FOR_EXPECT")
expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** [SavedStore] on Room 3: the same code on Android, desktop, iOS and (through a worker) the browser. */
class RoomSavedStore(
    private val db: AppDatabase,
    override val backend: String,
) : SavedStore {
    private val dao = db.saved()
    private val log = OutboxLog(db.outbox(), SavedPolicy)
    private var cursor: String? = null

    private suspend fun <R> inTransaction(block: suspend () -> R): R = db.useWriterConnection { it.immediateTransaction { block() } }

    override fun observeSaved(): Flow<List<SavedRepo>> = dao.observeSaved().map { rows -> rows.map { it.toRepo() } }

    override suspend fun get(fullName: String): SavedRepo? = dao.get(fullName)?.toRepo()

    override suspend fun applyLocalChange(
        repo: SavedRepo,
        op: Op,
    ) = inTransaction {
        dao.upsert(repo.toRow())
        log.append(op)
    }

    override fun observeOutbox(): Flow<List<OutboxEntry>> = log.observe()

    override suspend fun pendingOps(limit: Int): List<Op> = log.pending(limit)

    override suspend fun markApplied(
        op: Op,
        newVersion: Long,
    ) = inTransaction {
        log.markApplied(op, newVersion)
        val row = dao.get(op.entityId)
        if (SavedPolicy.needsVersionCheck(op.kind) && row != null && row.version == op.baseVersion) {
            dao.upsert(row.copy(version = newVersion))
        }
    }

    override suspend fun resolveConflict(
        op: Op,
        serverEntity: SavedRepo,
    ): Int =
        inTransaction {
            val dropped = log.dropAfterConflict(op, serverEntity.version)
            dao.upsert(serverEntity.toRow())
            dropped
        }

    override suspend fun recordTransientFailure(
        opId: String,
        error: String,
    ) = log.recordTransientFailure(opId, error)

    override suspend fun deadLetter(
        opId: String,
        reason: String,
    ) = log.deadLetter(opId, reason)

    override suspend fun requeueDeadLetter(opId: String) = log.requeue(opId)

    override suspend fun cursor(): String? = cursor

    override suspend fun resetCursor() {
        cursor = null
    }

    // GitHub is write-only here (stars go out, nothing comes back), so a pull page is always empty.
    override suspend fun applyServerChanges(
        upserts: List<SavedRepo>,
        tombstones: List<String>,
        attachments: List<NoAttachment>,
        nextCursor: String,
    ) {
        cursor = nextCursor
    }
}

private fun SavedRow.toRepo() = SavedRepo(fullName, repoId, htmlUrl, description, language, stars, saved, starred, version, updatedAt)

private fun SavedRepo.toRow() = SavedRow(fullName, repoId, htmlUrl, description, language, stars, saved, starred, version, updatedAt)
