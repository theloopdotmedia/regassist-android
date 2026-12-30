package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FieldValuesTest {

    @Test
    fun `every field's value can be written into another form and reads back the same`() {
        Form20Field.entries.forEach { field ->
            val value = validForm.value(field)
            assertEquals(field.name, value, Form20().withValue(field, value)!!.value(field))
        }
        assertEquals(emptySet<Form20Field>(), validForm.changedFields(Form20().withValuesFrom(validForm, Form20Field.entries)))
    }

    @Test
    fun `values are written as text, ISO dates and option names`() {
        assertEquals("R. K. Sharma", validForm.value(Form20Field.FullName))
        assertEquals(LocalDate.of(2026, 12, 28).toString(), Form20().withDate(Form20Field.InvoiceDate, LocalDate.of(2026, 12, 28)).value(Form20Field.InvoiceDate))
        assertEquals("SonOf", validForm.value(Form20Field.RelationType))
        assertNull(Form20().value(Form20Field.FullName))
        assertNull(Form20().value(Form20Field.InvoiceDate))
    }

    @Test
    fun `no value puts back the blank form's, defaults included`() {
        assertEquals(emptySet<Form20Field>(), Form20().changedFields(validForm.withValuesFrom(Form20(), Form20Field.entries)))
        assertEquals(NON_TRANSPORT, Form20(vehicle = VehicleDetails(vehicleType = "Transport")).withValue(Form20Field.VehicleType, null)!!.vehicle.vehicleType)
        assertEquals(FinanceType.None, validForm.withValue(Form20Field.FinanceType, null)!!.finance.type)
    }

    @Test
    fun `a value that isn't a date or option of the field doesn't fit`() {
        assertNull(Form20().withValue(Form20Field.InvoiceDate, "28/12/2026"))
        assertNull(Form20().withValue(Form20Field.VehicleClass, "Scooter"))
    }

    @Test
    fun `changed fields are those whose values differ`() {
        val changed = Form20().withText(Form20Field.Mobile, "9876543210").withDate(Form20Field.DateOfBirth, LocalDate.of(1990, 8, 15))

        assertEquals(setOf(Form20Field.Mobile, Form20Field.DateOfBirth), Form20().changedFields(changed))
        assertEquals(emptySet<Form20Field>(), changed.changedFields(changed))
    }
}
