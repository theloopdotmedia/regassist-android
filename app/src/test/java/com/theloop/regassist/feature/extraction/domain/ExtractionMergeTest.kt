package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.High
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.Low
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.Medium
import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.OwnerDetails
import com.theloop.regassist.feature.form.domain.OwnershipType
import com.theloop.regassist.feature.form.domain.VehicleDetails
import com.theloop.regassist.feature.form.domain.VehicleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtractionMergeTest {

    private val types = mapOf(
        INVOICE to "Invoice",
        SALE_CERTIFICATE to "SaleCertificate",
        ROADWORTHINESS to "Roadworthiness",
        AADHAAR to "AddressProof:Aadhaar",
    )

    private val priority = mapOf(
        Form20Field.ChassisNumber to listOf("SaleCertificate", "Invoice", "Roadworthiness"),
        Form20Field.FullName to listOf("Aadhaar", "SaleCertificate", "Invoice"),
    )

    private fun merge(vararg values: ExtractedValue) = ExtractionMerge.merge(values.toList(), types, priority)

    private fun value(field: Form20Field, value: String, document: Long, confidence: ExtractionConfidence = High) =
        ExtractedValue(field, value, document, confidence)

    @Test
    fun `agreeing values are one value, with the best confidence and every source`() {
        val result = merge(
            value(Form20Field.EngineOrMotorNumber, "JF50ET1234567", ROADWORTHINESS, Medium),
            value(Form20Field.EngineOrMotorNumber, "jf50 et1234567", INVOICE),
        )

        val engine = result.values.getValue(Form20Field.EngineOrMotorNumber)
        assertEquals(High, engine.confidence)
        assertEquals("jf50 et1234567", engine.value)
        assertEquals(setOf(ROADWORTHINESS, INVOICE), engine.sources.toSet())
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun `chassis numbers are compared ignoring case and spaces`() {
        val result = merge(
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", INVOICE),
            value(Form20Field.ChassisNumber, "me4 jf50e kpt123456", ROADWORTHINESS),
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", SALE_CERTIFICATE),
        )

        // The sale certificate's comes first, as the config says.
        assertEquals(Candidate("ME4JF50EKPT123456", High, listOf(SALE_CERTIFICATE, INVOICE, ROADWORTHINESS)), result.values[Form20Field.ChassisNumber])
    }

    @Test
    fun `names agree despite case, spacing and an OCR slip`() {
        val result = merge(
            value(Form20Field.FullName, "RAVI KUMAR SHARMA", INVOICE),
            value(Form20Field.FullName, "Ravi  Kumar Sbarma", SALE_CERTIFICATE, Medium),
            value(Form20Field.FullName, "Ravi Kumar Sharma.", AADHAAR, Medium),
        )

        val name = result.values.getValue(Form20Field.FullName)
        assertEquals("RAVI KUMAR SHARMA", name.value)
        assertEquals(listOf(AADHAAR, SALE_CERTIFICATE, INVOICE), name.sources)
    }

    @Test
    fun `addresses agree when nearly alike, but PIN codes only when the same`() {
        val result = merge(
            value(Form20Field.PermanentLine2, "Shivaji Nagar", INVOICE),
            value(Form20Field.PermanentLine2, "Shivaji Nagar.", AADHAAR),
            value(Form20Field.PermanentPinCode, "411005", INVOICE),
            value(Form20Field.PermanentPinCode, "411006", AADHAAR),
        )

        assertEquals(listOf(INVOICE, AADHAAR), result.values.getValue(Form20Field.PermanentLine2).sources)
        assertEquals(listOf(Form20Field.PermanentPinCode), result.conflicts.map { it.field })
    }

    @Test
    fun `dates agree only on the same day`() {
        val result = merge(
            value(Form20Field.DateOfBirth, "1990-08-15", AADHAAR),
            value(Form20Field.DateOfBirth, "1990-08-15", INVOICE),
            value(Form20Field.InvoiceDate, "2026-12-28", INVOICE),
            value(Form20Field.InvoiceDate, "2026-12-29", SALE_CERTIFICATE),
        )

        assertEquals("1990-08-15", result.values.getValue(Form20Field.DateOfBirth).value)
        assertEquals(listOf(Form20Field.InvoiceDate), result.conflicts.map { it.field })
    }

    @Test
    fun `disagreeing values are a conflict, not a value, with the priority's first`() {
        val result = merge(
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", ROADWORTHINESS),
            value(Form20Field.ChassisNumber, "ME4JF50EKPT654321", INVOICE, Medium),
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", SALE_CERTIFICATE, Medium),
        )

        assertTrue(Form20Field.ChassisNumber !in result.values)
        val conflict = result.conflicts.single()
        assertEquals(Form20Field.ChassisNumber, conflict.field)
        assertEquals(
            listOf(
                Candidate("ME4JF50EKPT123456", High, listOf(SALE_CERTIFICATE, ROADWORTHINESS)),
                Candidate("ME4JF50EKPT654321", Medium, listOf(INVOICE)),
            ),
            conflict.candidates,
        )
    }

    @Test
    fun `without a priority, candidates come by confidence`() {
        val result = merge(
            value(Form20Field.Colour, "Pearl Precious White", SALE_CERTIFICATE, Medium),
            value(Form20Field.Colour, "Black", INVOICE, High),
        )

        assertEquals(listOf("Black", "Pearl Precious White"), result.conflicts.single().candidates.map { it.value })
    }

    @Test
    fun `values that fail validation are neither filled in nor a conflict`() {
        val result = merge(
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", INVOICE),
            value(Form20Field.ChassisNumber, "ME4JF5OEKPT12345", ROADWORTHINESS, Low),
            value(Form20Field.Mobile, "98220", INVOICE, Low),
        )

        assertEquals(listOf(INVOICE), result.values.getValue(Form20Field.ChassisNumber).sources)
        assertTrue(Form20Field.Mobile !in result.values)
        assertTrue(result.conflicts.isEmpty())
    }

    @Test
    fun `merged values are written into the fields the person hasn't edited`() {
        val result = merge(
            value(Form20Field.FullName, "RAVI KUMAR", INVOICE),
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", INVOICE),
            value(Form20Field.InvoiceDate, "2026-12-28", INVOICE),
            value(Form20Field.VehicleClass, "MotorcycleWithoutGear", INVOICE),
        )
        val typed = Form20(owner = OwnerDetails(fullName = "Ravi K. Sharma"))

        val form = typed.withExtracted(result, edited = setOf(Form20Field.FullName))

        assertEquals("Ravi K. Sharma", form.owner.fullName)
        assertEquals("ME4JF50EKPT123456", form.vehicle.chassisNumber)
        assertEquals("2026-12-28", form.purchase.invoiceDate.toString())
        assertEquals("MotorcycleWithoutGear", form.vehicle.vehicleClass?.name)
    }

    @Test
    fun `a field with a conflict, or no value any more, is left blank unless the person edited it`() {
        val result = merge(
            value(Form20Field.ChassisNumber, "ME4JF50EKPT123456", INVOICE),
            value(Form20Field.ChassisNumber, "ME4JF50EKPT654321", SALE_CERTIFICATE),
        )
        val before = Form20(
            owner = OwnerDetails(mobile = "9822012345", permanentAddress = Address(city = "Pune")),
            vehicle = VehicleDetails(chassisNumber = "ME4JF50EKPT123456", engineOrMotorNumber = "JF50ET1234567"),
        )

        val form = before.withExtracted(result, edited = setOf(Form20Field.Mobile))

        assertEquals("", form.vehicle.chassisNumber)
        assertEquals("", form.vehicle.engineOrMotorNumber)
        assertEquals("", form.owner.permanentAddress.city)
        assertEquals("9822012345", form.owner.mobile)
    }

    @Test
    fun `fields documents never fill keep their defaults`() {
        val form = Form20().withExtracted(merge(), edited = emptySet())

        assertEquals(Form20(), form)
        assertEquals(OwnershipType.Individual, form.owner.ownershipType)
        assertEquals(VehicleStatus.New, form.vehicle.vehicleStatus)
    }

    private companion object {
        const val INVOICE = 1L
        const val SALE_CERTIFICATE = 2L
        const val ROADWORTHINESS = 3L
        const val AADHAAR = 4L
    }
}
