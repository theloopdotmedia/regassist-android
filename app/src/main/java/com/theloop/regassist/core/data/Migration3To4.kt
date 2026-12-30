package com.theloop.regassist.core.data

import android.database.Cursor
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.theloop.regassist.feature.form.data.Form20Json
import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.form.domain.BodyType
import com.theloop.regassist.feature.form.domain.FinanceDetails
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.InsuranceDetails
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.VehicleDetails
import java.time.LocalDate

/**
 * Forms become applications: each `forms` row moves to `applications` with the same id, step and
 * edit time, its fields carried into the new Form 20 model, in review, with that as its first
 * status change. Adds the documents and dealer profile tables, then drops `forms`.
 *
 * The CREATE statements match Room's export in schemas/4.json, which Room checks on open.
 */
internal object Migration3To4 : Migration(3, 4) {

    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `applications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`form` TEXT NOT NULL, `step` TEXT NOT NULL, `status` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `application_status_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`applicationId` INTEGER NOT NULL, `status` TEXT NOT NULL, `changedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`applicationId`) REFERENCES `applications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_application_status_history_applicationId` " +
                "ON `application_status_history` (`applicationId`)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `documents` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`applicationId` INTEGER NOT NULL, `filePath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, " +
                "`pageCount` INTEGER NOT NULL, `detectedType` TEXT, `ocrText` TEXT, `maskedIdNumber` TEXT, " +
                "`addedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`applicationId`) REFERENCES `applications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_documents_applicationId` ON `documents` (`applicationId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dealer_profile` (`id` INTEGER NOT NULL, `name` TEXT NOT NULL, " +
                "`address_line1` TEXT NOT NULL, `address_line2` TEXT NOT NULL, `address_city` TEXT NOT NULL, " +
                "`address_district` TEXT NOT NULL, `address_state` TEXT NOT NULL, " +
                "`address_pinCode` TEXT NOT NULL, PRIMARY KEY(`id`))",
        )

        val status = ApplicationStatus.InReview.name
        val now = System.currentTimeMillis()
        db.query("SELECT * FROM forms").use { rows ->
            while (rows.moveToNext()) {
                val id = rows.long("id")
                db.execSQL(
                    "INSERT INTO applications (id, form, step, status, updatedAt) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(id, Form20Json.encode(rows.toForm20()), rows.string("step"), status, rows.long("updatedAt")),
                )
                db.execSQL(
                    "INSERT INTO application_status_history (applicationId, status, changedAt) VALUES (?, ?, ?)",
                    arrayOf<Any>(id, status, now),
                )
            }
        }
        db.execSQL("DROP TABLE forms")
    }

    /** The version 3 columns, mapped to where the same value lives now. */
    private fun Cursor.toForm20(): Form20 {
        val hypothecated = long("isHypothecated") != 0L
        return Form20(
            owner = OwnerDetails(
                fullName = string("ownerName"),
                mobile = string("mobile"),
                permanentAddress = Address(pinCode = string("pinCode")),
            ),
            vehicle = VehicleDetails(
                maker = string("maker"),
                model = string("model"),
                variant = string("variant"),
                fuelType = FuelType.entries.firstOrNull { it.name == nullableString("fuelType") },
                bodyType = BodyType.entries.firstOrNull { it.name == nullableString("bodyType") },
                cubicCapacity = string("cubicCapacity"),
                seatingCapacity = string("seatingCapacity"),
                unladenWeight = string("unladenWeight"),
                chassisNumber = string("chassisNumber"),
                engineOrMotorNumber = string("engineNumber"),
            ),
            insurance = InsuranceDetails(
                certificateOrCoverNoteNumber = string("insurancePolicyNumber"),
                validTo = nullableLong("insuranceValidUntil")?.let(LocalDate::ofEpochDay),
            ),
            finance = FinanceDetails(
                type = if (hypothecated) FinanceType.Hypothecation else FinanceType.None,
                financierName = string("financierName"),
            ),
        )
    }

    private fun Cursor.string(column: String): String = getString(getColumnIndexOrThrow(column))

    private fun Cursor.nullableString(column: String): String? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getString(it) }

    private fun Cursor.long(column: String): Long = getLong(getColumnIndexOrThrow(column))

    private fun Cursor.nullableLong(column: String): Long? =
        getColumnIndexOrThrow(column).let { if (isNull(it)) null else getLong(it) }
}
