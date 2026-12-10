package com.pandalai.trove.shared.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import platform.Foundation.NSHomeDirectory

fun buildAppDatabase(): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(name = NSHomeDirectory() + "/Documents/trove.db")
        .setDriver(BundledSQLiteDriver())
        .addMigrations(*AppMigrations)
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
