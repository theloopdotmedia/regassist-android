package com.theloop.regassist.core.data

import android.app.Application
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.theloop.regassist.feature.documents.data.DocumentRepository
import com.theloop.regassist.feature.documents.data.DocumentFileStore
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Runs the auto-migration on a version 4 database and checks Room accepts the result. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, so the app's own start-up doesn't run.
@Config(application = Application::class)
class Migration4To5Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun createVersion4() = helper.createDatabase(DB, 4).use {
        it.execSQL("INSERT INTO applications (id, form, step, status, updatedAt) VALUES (1, '{}', 'owner', 'DocumentsPending', 0)")
        it.execSQL(
            "INSERT INTO documents (id, applicationId, filePath, mimeType, pageCount, detectedType, ocrText, " +
                "maskedIdNumber, addedAt) VALUES (5, 1, 'a.pdf', 'application/pdf', 2, 'Invoice', 'TAX INVOICE', NULL, 9)",
        )
    }

    @Test
    fun `existing documents keep their data, not set by hand and with no confidence`() {
        createVersion4()

        helper.runMigrationsAndValidate(DB, 5, true).query("SELECT * FROM documents").use { row ->
            assertTrue(row.moveToFirst())
            assertEquals(5, row.getLong(row.getColumnIndexOrThrow("id")))
            assertEquals("Invoice", row.getString(row.getColumnIndexOrThrow("detectedType")))
            assertEquals("TAX INVOICE", row.getString(row.getColumnIndexOrThrow("ocrText")))
            assertEquals(9, row.getLong(row.getColumnIndexOrThrow("addedAt")))
            assertTrue(row.isNull(row.getColumnIndexOrThrow("detectionConfidence")))
            assertEquals(0, row.getInt(row.getColumnIndexOrThrow("typeSetManually")))
        }
    }

    @Test
    fun `the app reads migrated documents`() = runTest {
        createVersion4()
        helper.runMigrationsAndValidate(DB, 5, true).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java, DB)
            .addMigrations(*ManualMigrations)
            .allowMainThreadQueries()
            .build()
        try {
            val files = DocumentFileStore(
                Files.createTempDirectory("files").toFile(),
                Files.createTempDirectory("cache").toFile(),
                { error("No picker") },
            )
            val document = DocumentRepository(db.documentDao(), files).get(5)!!
            assertEquals("Invoice", document.detectedType)
            assertTrue(document.isRead)
            assertFalse(document.typeSetManually)
            assertNull(document.detectionConfidence)
        } finally {
            db.close()
        }
    }

    private companion object {
        const val DB = "migration-4-5-test.db"
    }
}
