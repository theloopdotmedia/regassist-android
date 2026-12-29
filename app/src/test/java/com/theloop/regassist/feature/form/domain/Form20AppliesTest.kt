package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Form20AppliesTest {

    @Test
    fun `cubic capacity applies to petrol vehicles`() {
        assertTrue(validForm.applies(Form20Field.CubicCapacity))
    }

    @Test
    fun `cubic capacity does not apply to electric vehicles`() {
        val form = validForm.copy(vehicle = validForm.vehicle.copy(fuelType = FuelType.Electric))
        assertFalse(form.applies(Form20Field.CubicCapacity))
    }

    @Test
    fun `financier applies only when hypothecated`() {
        assertTrue(validForm.applies(Form20Field.FinancierName))
        val form = validForm.copy(finance = validForm.finance.copy(isHypothecated = false))
        assertFalse(form.applies(Form20Field.FinancierName))
    }

    @Test
    fun `every other field always applies`() {
        val form = Form20(
            vehicle = VehicleDetails(fuelType = FuelType.Electric),
            finance = FinanceDetails(isHypothecated = false),
        )
        val conditional = setOf(Form20Field.CubicCapacity, Form20Field.FinancierName)
        (Form20Field.entries - conditional).forEach { assertTrue(it.name, form.applies(it)) }
    }
}
