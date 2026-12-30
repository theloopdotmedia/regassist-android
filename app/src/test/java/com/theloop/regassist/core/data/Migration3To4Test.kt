package com.theloop.regassist.core.data

import android.app.Application
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import com.theloop.regassist.feature.form.data.ApplicationRepository

/** Runs the real migration on a version 3 database and checks Room accepts the result. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, so the app's own start-up (scheduling config checks) doesn't run.
@Config(application = Application::class)
class Migration3To4Test {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    private fun SupportSQLiteDatabase.insertForm(
        id: Long,
        ownerName: String = "",
        fuelType: String? = null,
        hypothecated: Boolean = false,
        financier: String = "",
        validUntil: Long? = null,
        step: String = "Owner",
        submitted: Boolean = false,
        updatedAt: Long = 0,
    ) = execSQL(
        "INSERT INTO forms (id, ownerName, mobile, pinCode, maker, model, variant, fuelType, bodyType, " +
            "cubicCapacity, seatingCapacity, unladenWeight, chassisNumber, engineNumber, isHypothecated, " +
            "financierName, insurancePolicyNumber, insuranceValidUntil, step, submitted, updatedAt) " +
            "VALUES (?, ?, '9876543210', '411001', 'Honda', 'Activa 6G', 'DLX', ?, 'Scooter', '109.51', '2', '106', " +
            "'MA1TA2B3C4D567890', 'JF50E1234567', ?, ?, 'POL1', ?, ?, ?, ?)",
        arrayOf<Any?>(
            id, ownerName, fuelType, if (hypothecated) 1 else 0, financier, validUntil, step,
            if (submitted) 1 else 0, updatedAt,
        ),
    )

    private fun migrate(): SupportSQLiteDatabase = helper.runMigrationsAndValidate(DB, 4, true, Migration3To4)

    @Test
    fun `every field of a form carries over to its application`() {
        helper.createDatabase(DB, 3).use {
            it.insertForm(
                id = 7, ownerName = "Ravi Kumar", fuelType = "Petrol", hypothecated = true, financier = "HDFC Bank",
                validUntil = LocalDate.of(2027, 12, 31).toEpochDay(), step = "Vehicle", updatedAt = 42,
            )
        }

        migrate().query("SELECT * FROM applications").use { row ->
            assertTrue(row.moveToFirst())
            assertEquals(7, row.getLong(row.getColumnIndexOrThrow("id")))
            assertEquals("Vehicle", row.getString(row.getColumnIndexOrThrow("step")))
            assertEquals(42, row.getLong(row.getColumnIndexOrThrow("updatedAt")))
            assertEquals(
                Form20(
                    owner = OwnerDetails(
                        fullName = "Ravi Kumar",
                        mobile = "9876543210",
                        permanentAddress = Address(pinCode = "411001"),
                    ),
                    vehicle = VehicleDetails(
                        maker = "Honda",
                        model = "Activa 6G",
                        variant = "DLX",
                        fuelType = FuelType.Petrol,
                        bodyType = BodyType.Scooter,
                        cubicCapacity = "109.51",
                        seatingCapacity = "2",
                        unladenWeight = "106",
                        chassisNumber = "MA1TA2B3C4D567890",
                        engineOrMotorNumber = "JF50E1234567",
                    ),
                    insurance = InsuranceDetails(
                        certificateOrCoverNoteNumber = "POL1",
                        validTo = LocalDate.of(2027, 12, 31),
                    ),
                    finance = FinanceDetails(type = FinanceType.Hypothecation, financierName = "HDFC Bank"),
                ),
                Form20Json.decode(row.getString(row.getColumnIndexOrThrow("form"))),
            )
        }
    }

    @Test
    fun `every form, drafts and submitted ones alike, becomes an application in review`() {
        helper.createDatabase(DB, 3).use {
            it.insertForm(id = 1)
            it.insertForm(id = 2, submitted = true)
        }

        migrate().query("SELECT id, status FROM applications ORDER BY id").use { rows ->
            val statuses = generateSequence { if (rows.moveToNext()) rows.getString(1) else null }.toList()
            assertEquals(List(2) { ApplicationStatus.InReview.name }, statuses)
        }
    }

    @Test
    fun `each application starts its history in review`() {
        helper.createDatabase(DB, 3).use {
            it.insertForm(id = 1)
            it.insertForm(id = 2)
        }
        val before = System.currentTimeMillis()

        migrate().query("SELECT applicationId, status, changedAt FROM application_status_history ORDER BY applicationId")
            .use { rows ->
                listOf(1L, 2L).forEach { id ->
                    assertTrue(rows.moveToNext())
                    assertEquals(id, rows.getLong(0))
                    assertEquals(ApplicationStatus.InReview.name, rows.getString(1))
                    assertTrue(rows.getLong(2) >= before)
                }
                assertTrue(rows.isLast)
            }
    }

    @Test
    fun `unset or unknown options and the no-finance case carry over as empty`() {
        helper.createDatabase(DB, 3).use { it.insertForm(id = 1, fuelType = "Diesel") }

        migrate().query("SELECT form FROM applications").use { row ->
            row.moveToFirst()
            val form = Form20Json.decode(row.getString(0))
            assertEquals(null, form.vehicle.fuelType)
            assertEquals(FinanceType.None, form.finance.type)
            assertEquals(null, form.insurance.validTo)
        }
    }

    @Test
    fun `the old table is gone and the new ones are empty`() {
        helper.createDatabase(DB, 3).use { it.insertForm(id = 1) }

        val db = migrate()

        db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'forms'").use { assertEquals(0, it.count) }
        db.query("SELECT * FROM documents").use { assertEquals(0, it.count) }
        db.query("SELECT * FROM dealer_profile").use { assertEquals(0, it.count) }
    }

    @Test
    fun `deleting a migrated application deletes its history and documents`() {
        helper.createDatabase(DB, 3).use { it.insertForm(id = 1) }
        val db = migrate()
        db.execSQL("PRAGMA foreign_keys = ON")
        db.execSQL(
            "INSERT INTO documents (applicationId, filePath, mimeType, pageCount, addedAt) VALUES (1, 'a.pdf', 'application/pdf', 2, 0)",
        )

        db.execSQL("DELETE FROM applications WHERE id = 1")

        db.query("SELECT * FROM application_status_history").use { assertEquals(0, it.count) }
        db.query("SELECT * FROM documents").use { assertEquals(0, it.count) }
    }

    @Test
    fun `the app reads migrated applications`() = runTest {
        helper.createDatabase(DB, 3).use { it.insertForm(id = 3, ownerName = "Ravi Kumar", submitted = true) }
        helper.runMigrationsAndValidate(DB, 4, true, Migration3To4).close()

        val db = Room.databaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java, DB)
            .addMigrations(*ManualMigrations)
            .allowMainThreadQueries()
            .build()
        try {
            val saved = ApplicationRepository(db.applicationDao()).observeAll().first().single()
            assertEquals(3, saved.id)
            assertEquals("Ravi Kumar", saved.form.owner.fullName)
            assertEquals(ApplicationStatus.InReview, saved.status)
            assertEquals(listOf(ApplicationStatus.InReview), saved.history.map { it.status })
        } finally {
            db.close()
        }
    }

    private companion object {
        const val DB = "migration-test.db"
    }
}
