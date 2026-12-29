package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormOutputTest {

    @Test
    fun `Vahan order lists every field exactly once`() {
        assertEquals(Form20Field.entries.toSet(), VahanEntryOrder.toSet())
        assertEquals(Form20Field.entries.size, VahanEntryOrder.size)
    }

    @Test
    fun `Vahan order starts with chassis and engine numbers`() {
        assertEquals(listOf(Form20Field.ChassisNumber, Form20Field.EngineNumber), VahanEntryOrder.take(2))
    }

    @Test
    fun `every field of a valid form has a value`() {
        Form20Field.entries.forEach { field ->
            assertEquals(field.name, true, validForm.outputValue(field) != null)
        }
    }

    @Test
    fun `values are normalized as saved`() {
        val form = validForm.copy(
            owner = validForm.owner.copy(name = "  R. K. Sharma "),
            vehicle = validForm.vehicle.copy(chassisNumber = "ma1ta2b3c4d567890"),
        )
        assertEquals("R. K. Sharma", form.outputValue(Form20Field.OwnerName))
        assertEquals("MA1TA2B3C4D567890", form.outputValue(Form20Field.ChassisNumber))
    }

    @Test
    fun `dates are day first`() {
        val form = validForm.copy(insurance = validForm.insurance.copy(validUntil = LocalDate.of(2027, 3, 9)))
        assertEquals("09/03/2027", form.outputValue(Form20Field.InsuranceValidity))
    }

    @Test
    fun `fuel and body types use their names`() {
        assertEquals("Petrol", validForm.outputValue(Form20Field.FuelType))
        assertEquals("Scooter", validForm.outputValue(Form20Field.BodyType))
    }

    @Test
    fun `cubic capacity does not apply to electric vehicles`() {
        val form = validForm.copy(vehicle = validForm.vehicle.copy(fuelType = FuelType.Electric))
        assertNull(form.outputValue(Form20Field.CubicCapacity))
    }

    @Test
    fun `financier does not apply when not hypothecated`() {
        val form = validForm.copy(finance = validForm.finance.copy(isHypothecated = false))
        assertNull(form.outputValue(Form20Field.FinancierName))
    }

    @Test
    fun `blank values have no output`() {
        assertNull(Form20().outputValue(Form20Field.OwnerName))
        assertNull(Form20().outputValue(Form20Field.InsuranceValidity))
    }
}
