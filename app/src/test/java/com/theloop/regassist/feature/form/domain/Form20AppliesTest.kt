package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Form20AppliesTest {

    @Test
    fun `cylinders and cubic capacity apply only to fuel-powered vehicles`() {
        val electric = validForm.copy(vehicle = validForm.vehicle.copy(fuelType = FuelType.Electric))
        listOf(Form20Field.Cylinders, Form20Field.CubicCapacity).forEach {
            assertTrue(validForm.applies(it))
            assertFalse(electric.applies(it))
        }
    }

    @Test
    fun `age always applies, worked out from the date of birth when there is one`() {
        assertTrue(validForm.copy(owner = validForm.owner.copy(dateOfBirth = TODAY)).applies(Form20Field.Age))
    }

    @Test
    fun `temporary address applies only when it differs from the permanent one`() {
        val separate = validForm.copy(owner = validForm.owner.copy(temporarySameAsPermanent = false))
        AddressKind.Temporary.fields.values.forEach {
            assertFalse(validForm.applies(it))
            assertTrue(separate.applies(it))
        }
    }

    @Test
    fun `migration date applies only when born outside India`() {
        assertFalse(validForm.applies(Form20Field.MigratedOn))
        assertTrue(validForm.copy(owner = validForm.owner.copy(bornOutsideIndia = true)).applies(Form20Field.MigratedOn))
    }

    @Test
    fun `previous registration applies to every vehicle but a new one`() {
        VehicleStatus.entries.forEach { status ->
            val form = validForm.copy(vehicle = validForm.vehicle.copy(vehicleStatus = status))
            assertEquals(status.name, status != VehicleStatus.New, form.applies(Form20Field.PreviousRegistration))
        }
    }

    @Test
    fun `an insurance exemption replaces the insurance details`() {
        val exempted = validForm.copy(insurance = validForm.insurance.copy(exempted = true))
        InsuranceCoverFields.forEach {
            assertTrue(validForm.applies(it))
            assertFalse(exempted.applies(it))
        }
        assertFalse(validForm.applies(Form20Field.ExemptionOrderReference))
        assertTrue(exempted.applies(Form20Field.ExemptionOrderReference))
    }

    @Test
    fun `financier applies with any finance agreement`() {
        FinanceType.entries.forEach { type ->
            val form = validForm.copy(finance = validForm.finance.copy(type = type))
            FinancierFields.forEach { assertEquals(type.name, type != FinanceType.None, form.applies(it)) }
        }
    }

    @Test
    fun `every other field always applies`() {
        val conditional = setOf(
            Form20Field.MigratedOn, Form20Field.Cylinders, Form20Field.CubicCapacity,
            Form20Field.PreviousRegistration, Form20Field.ExemptionOrderReference,
        ) + AddressKind.Temporary.fields.values + InsuranceCoverFields + FinancierFields
        (Form20Field.entries - conditional).forEach { assertTrue(it.name, Form20().applies(it)) }
    }
}
