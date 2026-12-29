package com.theloop.regassist.core.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RenameColumn
import androidx.room.RenameTable
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import com.theloop.regassist.feature.form.data.Form20Dao
import com.theloop.regassist.feature.form.data.Form20Entity

@Database(
    entities = [Form20Entity::class],
    version = 3,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3, spec = AppDatabase.DraftsToForms::class),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun form20Dao(): Form20Dao

    /** The table holds every form now, and "completed" became "submitted". */
    @RenameTable(fromTableName = "form20_drafts", toTableName = "forms")
    @RenameColumn(tableName = "form20_drafts", fromColumnName = "completed", toColumnName = "submitted")
    class DraftsToForms : AutoMigrationSpec
}
