package com.theloop.regassist.core.data

import android.app.Application
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.theloop.regassist.feature.form.data.ApplicationRepository
import com.theloop.regassist.feature.form.data.Form20Json
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.VehicleDetails
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs [Migration5To6] on a version 5 database and checks Room accepts the result. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, so the app's own start-up doesn't run.
@Config(application = Application::class)
class Migration5To6Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private val typed = Form20(
        owner = OwnerDetails(fullName = "Ravi Kumar", mobile = "9876543210"),
        vehicle = VehicleDetails(chassisNumber = "ME4JF50EKPT123456"),
    )

    private fun createVersion5() = helper.createDatabase(DB, 5).use {
        it.insertApplication(1, Form20Json.encode(typed))
        it.insertApplication(2, Form20Json.encode(Form20()))
        it.execSQL(
            "INSERT INTO documents (id, applicationId, filePath, mimeType, pageCount, detectedType, detectionConfidence, " +
                "typeSetManually, ocrText, maskedIdNumber, addedAt) VALUES (5, 1, 'a.pdf', 'application/pdf', 1, 'Invoice', " +
                "'High', 0, 'TAX INVOICE', NULL, 9)",
        )
    }

    private fun SupportSQLiteDatabase.insertApplication(id: Long, form: String) = execSQL(
        "INSERT INTO applications (id, form, step, status, updatedAt) VALUES (?, ?, 'owner', 'InReview', 0)",
        arrayOf<Any>(id, form),
    )

    @Test
    fun `every field already filled in counts as edited, so documents never replace it`() {
        createVersion5()

        val db = helper.runMigrationsAndValidate(DB, 6, true, Migration5To6)
        db.query("SELECT id, editedFields FROM applications ORDER BY id").use { rows ->
            assertTrue(rows.moveToNext())
            assertEquals("fullName,mobile,chassisNumber", rows.getString(1))
            assertTrue(rows.moveToNext())
            assertEquals("", rows.getString(1))
        }
    }

    @Test
    fun `extracted values go with their document and their application`() {
        createVersion5()
        val db = helper.runMigrationsAndValidate(DB, 6, true, Migration5To6)
        db.execSQL("PRAGMA foreign_keys = ON")
        val insert = "INSERT INTO extracted_values (applicationId, field, value, documentId, confidence, extractedAt) " +
            "VALUES (1, 'chassisNumber', 'ME4JF50EKPT123456', 5, 'High', 0)"

        db.execSQL(insert)
        db.execSQL("DELETE FROM documents WHERE id = 5")
        db.query("SELECT * FROM extracted_values").use { assertEquals(0, it.count) }
    }

    @Test
    fun `the app reads migrated applications with their edited fields`() = runTest {
        createVersion5()
        helper.runMigrationsAndValidate(DB, 6, true, Migration5To6).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java, DB)
            .addMigrations(*ManualMigrations)
            .allowMainThreadQueries()
            .build()
        try {
            val saved = ApplicationRepository(db.applicationDao()).get(1)!!
            assertEquals(typed, saved.form)
            assertEquals(setOf(Form20Field.FullName, Form20Field.Mobile, Form20Field.ChassisNumber), saved.editedFields)
            assertTrue(db.extractionDao().getAll(1).isEmpty())
        } finally {
            db.close()
        }
    }

    private companion object {
        const val DB = "migration-5-6-test.db"
    }
}
