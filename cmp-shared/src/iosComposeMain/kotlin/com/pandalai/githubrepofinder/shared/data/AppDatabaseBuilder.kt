package com.pandalai.githubrepofinder.shared.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSHomeDirectory

fun buildAppDatabase(): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(name = NSHomeDirectory() + "/Documents/github_repo_finder.db")
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
