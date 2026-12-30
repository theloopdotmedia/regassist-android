package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FormOutputTest {

    private fun value(form: Form20, field: Form20Field) = form.outputValue(field, TODAY)

    @Test
    fun `Vahan order lists every field exactly once, chassis and engine first`() {
        assertEquals(Form20Field.entries.toSet(), VahanEntryOrder.toSet())
        assertEquals(Form20Field.entries.size, VahanEntryOrder.size)
        assertEquals(listOf(Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber), VahanEntryOrder.take(2))
    }

    @Test
    fun `fields carry the official item numbers`() {
        assertEquals("1", Form20Field.FullName.item)
        assertEquals("4A", Form20Field.OwnershipType.item)
        assertEquals("5(A)", Form20Field.Mobile.item)
        assertEquals("9B", Form20Field.NomineeRelationship.item)
        assertEquals("22", Form20Field.ChassisNumber.item)
        assertEquals("38", Form20Field.ExemptionOrderReference.item)
        assertNull(Form20Field.InvoiceNumber.item)
        assertNull(Form20Field.FinancierName.item)
    }

    @Test
    fun `item numbers follow the printed order and skip the ones the app doesn't collect`() {
        val items = Form20Field.entries.mapNotNull { it.item }.distinct()
        assertEquals(
            listOf(
                "1", "2", "3", "4", "4A", "5", "5(A)", "6", "7", "8", "9A", "9B", "12", "13", "14", "15",
                "16", "17", "18", "19", "20", "21", "22", "23", "24", "25", "26", "27", "28", "37", "38", "39",
            ),
            items,
        )
    }

    @Test
    fun `every field of a valid form that applies has a value`() {
        // The valid form gives an age, so its optional date of birth is the one empty field.
        Form20Field.entries.filter { validForm.applies(it) && it != Form20Field.DateOfBirth }
            .forEach { assertNotNull(it.name, value(validForm, it)) }
    }

    @Test
    fun `values are normalized as saved`() {
        val form = validForm.copy(
            owner = validForm.owner.copy(fullName = "  Ravi Kumar ", pan = "abcde1234f"),
            vehicle = validForm.vehicle.copy(chassisNumber = "ma1ta2b3c4d567890"),
        )
        assertEquals("Ravi Kumar", value(form, Form20Field.FullName))
        assertEquals("ABCDE1234F", value(form, Form20Field.Pan))
        assertEquals("MA1TA2B3C4D567890", value(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `dates are day first`() {
        assertEquals("20/12/2026", value(validForm, Form20Field.InvoiceDate))
        assertEquals("20/12/2031", value(validForm, Form20Field.InsuranceValidTo))
    }

    @Test
    fun `age is worked out from the date of birth when there is one`() {
        assertEquals("34", value(validForm, Form20Field.Age))
        val born = validForm.copy(owner = validForm.owner.copy(dateOfBirth = TODAY.minusYears(40).plusDays(1)))
        assertEquals("39", value(born, Form20Field.Age))
        assertEquals("31/12/1986", value(born, Form20Field.DateOfBirth))
    }

    @Test
    fun `options use the form's wording`() {
        assertEquals("Son of", value(validForm, Form20Field.RelationType))
        assertEquals("9. Individual", value(validForm, Form20Field.OwnershipType))
        assertEquals("Motor cycle without gear", value(validForm, Form20Field.VehicleClass))
        assertEquals("New vehicle", value(validForm, Form20Field.VehicleStatus))
        assertEquals("Subject to hypothecation", value(validForm, Form20Field.FinanceType))
        assertEquals("Petrol", value(validForm, Form20Field.FuelType))
        assertEquals("Scooter", value(validForm, Form20Field.BodyType))
    }

    @Test
    fun `both Divyangjan options print code 5 with their sub-option`() {
        val gst = validForm.copy(owner = validForm.owner.copy(ownershipType = OwnershipType.DivyangjanWithGstConcession))
        val noGst = validForm.copy(owner = validForm.owner.copy(ownershipType = OwnershipType.DivyangjanWithoutGstConcession))
        assertEquals("5. Divyangjan (availing GST concession)", value(gst, Form20Field.OwnershipType))
        assertEquals("5. Divyangjan (without availing GST concession)", value(noGst, Form20Field.OwnershipType))
    }

    @Test
    fun `there are 15 official ownership codes`() {
        assertEquals((1..15).toList(), OwnershipType.entries.map { it.code }.distinct())
    }

    @Test
    fun `address parts are output one by one`() {
        assertEquals("411001", value(validForm, Form20Field.PermanentPinCode))
        assertEquals("Bank House, FC Road", value(validForm, Form20Field.FinancierLine1))
    }

    @Test
    fun `an address formats on one line, skipping blank parts`() {
        assertEquals("12 MG Road, Shivaji Nagar, Pune, Pune, Maharashtra 411001", validAddress.formatted())
        assertEquals("Pune 411001", Address(city = " Pune ", pinCode = "411001").formatted())
        assertEquals("", Address().formatted())
    }

    @Test
    fun `fields that don't apply have no output`() {
        val electric = validForm.copy(vehicle = validForm.vehicle.copy(fuelType = FuelType.Electric))
        assertNull(value(electric, Form20Field.CubicCapacity))
        assertNull(value(validForm, Form20Field.TemporaryLine1))
        assertNull(value(validForm.copy(finance = FinanceDetails()), Form20Field.FinancierName))
    }

    @Test
    fun `blank values have no output`() {
        assertNull(value(validForm.copy(owner = validForm.owner.copy(pan = " ")), Form20Field.Pan))
    }
}
