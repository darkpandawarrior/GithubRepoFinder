package com.pandalai.trove.shared.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/** [path] defaults to the user's home so a desktop run keeps its saves; tests pass a temp file. */
fun buildAppDatabase(path: String = defaultDatabasePath()): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
        .addMigrations(*AppMigrations)
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()

/**
 * `~/.trove/trove.db`. The app was called GithubRepoFinder for its first day, and a developer who ran that build has
 * saves in `~/.github-repo-finder`: move them across once rather than start empty.
 */
private fun defaultDatabasePath(): String {
    val home = System.getProperty("user.home")
    val target = File(home, ".trove/trove.db").also { it.parentFile.mkdirs() }
    val legacy = File(home, ".github-repo-finder/github_repo_finder.db")
    if (!target.exists() && legacy.exists()) legacy.renameTo(target)
    return target.path
}
