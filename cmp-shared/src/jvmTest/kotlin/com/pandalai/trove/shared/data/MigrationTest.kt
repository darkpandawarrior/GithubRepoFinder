package com.pandalai.trove.shared.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a user who kept repositories on the showcase build (database version 1) finds after updating to Trove. */
class MigrationTest {
    private fun SQLiteConnection.exec(sql: String) = prepare(sql).use { it.step() }

    private fun <T> SQLiteConnection.row(
        sql: String,
        read: (androidx.sqlite.SQLiteStatement) -> T,
    ): T =
        prepare(sql).use {
            check(it.step())
            read(it)
        }

    @Test
    fun `a version 1 row survives with its place in time and empty new fields`() {
        val connection = BundledSQLiteDriver().open(":memory:")
        try {
            connection.exec(
                "CREATE TABLE saved_repos (fullName TEXT NOT NULL, repoId INTEGER NOT NULL, htmlUrl TEXT NOT NULL, " +
                    "description TEXT, language TEXT, stars INTEGER NOT NULL, saved INTEGER NOT NULL, starred INTEGER NOT NULL, " +
                    "version INTEGER NOT NULL, updatedAt INTEGER NOT NULL, PRIMARY KEY(fullName))",
            )
            connection.exec(
                "INSERT INTO saved_repos VALUES ('JetBrains/compose', 7, 'https://github.com/JetBrains/compose', 'UI', 'Kotlin', " +
                    "15000, 1, 0, 3, 1700000000000)",
            )

            runBlocking { Migration1To2.migrate(connection) }

            connection.row("SELECT stars, saved, keptAt, note, forks, shelf, snapshot, topics FROM saved_repos") {
                assertEquals(15_000, it.getInt(0), "the numbers it had are kept")
                assertEquals(1L, it.getLong(1), "it is still kept")
                assertEquals(1_700_000_000_000L, it.getLong(2), "keptAt falls back to the last change")
                assertEquals("", it.getText(3), "no note yet")
                assertEquals(0, it.getInt(4))
                assertEquals(true, it.isNull(5), "no shelf yet")
                assertEquals(true, it.isNull(6), "no snapshot until it is next seen online")
                assertEquals("", it.getText(7))
            }
        } finally {
            connection.close()
        }
    }
}
