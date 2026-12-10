package com.pandalai.trove.shared.data

import androidx.sqlite.SQLiteConnection

// androidx.sqlite spells "run one statement" differently on web (suspend) and elsewhere (blocking), and neither spelling
// is visible from the shared source set. Migrations are suspend in Room 3, so the expect is too; each actual calls the
// platform's own execSQL. Same arrangement as kmp-toolkit's :offline-outbox.
internal expect suspend fun SQLiteConnection.runSql(sql: String)
