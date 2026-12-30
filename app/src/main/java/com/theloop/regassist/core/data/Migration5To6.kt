package com.theloop.regassist.core.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.theloop.regassist.feature.form.data.Form20Json
import com.theloop.regassist.feature.form.data.toKeys
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.changedFields

/**
 * Adds the values read from documents, and which fields of each application a person edited.
 * Everything filled in before this was typed by a person, so every field that isn't blank is
 * marked edited: documents never replace it.
 *
 * The CREATE statements match Room's export in schemas/6.json, which Room checks on open.
 */
internal object Migration5To6 : Migration(5, 6) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `applications` ADD COLUMN `editedFields` TEXT NOT NULL DEFAULT ''")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `extracted_values` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`applicationId` INTEGER NOT NULL, `field` TEXT NOT NULL, `value` TEXT NOT NULL, " +
                "`documentId` INTEGER NOT NULL, `confidence` TEXT NOT NULL, `extractedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`applicationId`) REFERENCES `applications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , " +
                "FOREIGN KEY(`documentId`) REFERENCES `documents`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_extracted_values_applicationId` ON `extracted_values` (`applicationId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_extracted_values_documentId` ON `extracted_values` (`documentId`)")

        val blank = Form20()
        db.query("SELECT id, form FROM applications").use { rows ->
            while (rows.moveToNext()) {
                val form = Form20Json.decode(rows.getString(1))
                db.execSQL(
                    "UPDATE applications SET editedFields = ? WHERE id = ?",
                    arrayOf<Any>(blank.changedFields(form).toKeys(), rows.getLong(0)),
                )
            }
        }
    }
}
