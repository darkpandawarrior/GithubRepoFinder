package com.pandalai.githubrepofinder.shared.data

import androidx.room3.Room
import androidx.sqlite.driver.web.WebWorkerSQLiteDriver
import kotlinx.coroutines.Dispatchers

/** The browser build. [driver] talks to the worker the shell starts (see cmp-web's worker.js); the file lives in OPFS. */
fun buildAppDatabase(
    driver: WebWorkerSQLiteDriver,
    name: String = "github_repo_finder.db",
): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(name = name)
        .setDriver(driver)
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
