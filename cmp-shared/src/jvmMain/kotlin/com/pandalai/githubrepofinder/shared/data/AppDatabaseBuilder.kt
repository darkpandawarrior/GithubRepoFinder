package com.pandalai.githubrepofinder.shared.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import java.io.File

/** [path] defaults to the user's home so a desktop run keeps its saves; tests pass a temp file. */
fun buildAppDatabase(
    path: String =
        File(System.getProperty("user.home"), ".github-repo-finder/github_repo_finder.db")
            .also { it.parentFile.mkdirs() }
            .path,
): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(name = path)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
