package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Form20LayoutTest {

    @Test
    fun `steps are the config's sections, then review`() {
        assertEquals(listOf(OwnerStep, AddressStep, VehicleStep, FinanceInsuranceStep, FormStep.Review), layout.steps)
        assertEquals(VehicleStep, layout.stepOf(Form20Field.ChassisNumber))
        assertEquals(emptyList<Form20Field>(), layout.fields(FormStep.Review))
    }

    @Test
    fun `stored steps match by key, including the old step names`() {
        assertEquals(FinanceInsuranceStep, layout.stepFor("FinanceInsurance"))
        assertEquals(VehicleStep, layout.stepFor("vehicle"))
        assertEquals(FormStep.Review, layout.stepFor("Review"))
    }

    @Test
    fun `a stored step the config no longer has opens the first step`() {
        assertEquals(OwnerStep, layout.stepFor("Removed"))
    }

    @Test
    fun `item order follows the printed form`() {
        val items = listOf("10", "5(A)", "4A", "9B", "1", "5", "4", "9A", "38")
        assertEquals(listOf("1", "4", "4A", "5", "5(A)", "9A", "9B", "10", "38"), items.sortedWith(ItemOrder))
    }

    @Test
    fun `a switch comes before the first field it shows or hides`() {
        val fields = listOf(Form20Field.DurationOfStay, Form20Field.TemporaryLine1, Form20Field.TemporaryLine2)
        assertEquals(FormSwitch.TemporarySameAsPermanent, FormSwitch.before(Form20Field.TemporaryLine1, fields))
        assertNull(FormSwitch.before(Form20Field.TemporaryLine2, fields))
        assertNull(FormSwitch.before(Form20Field.DurationOfStay, fields))
        val insurance = listOf(Form20Field.ExemptionOrderReference, Form20Field.InsuranceNumber)
        assertEquals(FormSwitch.InsuranceExempted, FormSwitch.before(Form20Field.ExemptionOrderReference, insurance))
    }
}
