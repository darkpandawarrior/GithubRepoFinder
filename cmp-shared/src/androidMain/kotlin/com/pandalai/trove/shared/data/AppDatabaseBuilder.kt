package com.pandalai.trove.shared.data

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers

fun buildAppDatabase(context: Context): AppDatabase =
    Room
        .databaseBuilder<AppDatabase>(
            context = context.applicationContext,
            name = context.applicationContext.getDatabasePath("trove.db").absolutePath,
        ).setDriver(BundledSQLiteDriver())
        .addMigrations(*AppMigrations)
        .setQueryCoroutineContext(Dispatchers.Default)
        .build()
