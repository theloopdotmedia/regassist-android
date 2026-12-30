package com.theloop.regassist.core.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RenameColumn
import androidx.room.RenameTable
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import com.theloop.regassist.feature.documents.data.DocumentDao
import com.theloop.regassist.feature.documents.data.DocumentEntity
import com.theloop.regassist.feature.extraction.data.ExtractedValueEntity
import com.theloop.regassist.feature.extraction.data.ExtractionDao
import com.theloop.regassist.feature.form.data.ApplicationDao
import com.theloop.regassist.feature.form.data.ApplicationEntity
import com.theloop.regassist.feature.form.data.StatusChangeEntity
import com.theloop.regassist.feature.settings.data.DealerProfileDao
import com.theloop.regassist.feature.settings.data.DealerProfileEntity

/** The migrations Room can't write itself, for every way the database is opened. */
internal val ManualMigrations = arrayOf(Migration3To4, Migration5To6)

@Database(
    entities = [
        ApplicationEntity::class,
        StatusChangeEntity::class,
        DocumentEntity::class,
        DealerProfileEntity::class,
        ExtractedValueEntity::class,
    ],
    version = 6,
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3, spec = AppDatabase.DraftsToForms::class),
        // Documents gain a detection confidence and whether their type was set by hand.
        AutoMigration(from = 4, to = 5),
    ],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun applicationDao(): ApplicationDao

    abstract fun documentDao(): DocumentDao

    abstract fun dealerProfileDao(): DealerProfileDao

    abstract fun extractionDao(): ExtractionDao

    /** The table holds every form now, and "completed" became "submitted". */
    @RenameTable(fromTableName = "form20_drafts", toTableName = "forms")
    @RenameColumn(tableName = "form20_drafts", fromColumnName = "completed", toColumnName = "submitted")
    class DraftsToForms : AutoMigrationSpec
}
