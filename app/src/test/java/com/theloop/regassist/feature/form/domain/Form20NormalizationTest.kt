package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class Form20NormalizationTest {

    @Test
    fun `trims every text field, including vehicle specs, and uppercases chassis and engine numbers`() {
        val form = Form20(
            owner = OwnerDetails(name = "  Ravi Kumar ", mobile = " 9876543210 ", pinCode = " 411001 "),
            vehicle = VehicleDetails(
                maker = " Honda ",
                model = " Activa 6G ",
                variant = " DLX ",
                cubicCapacity = " 109.51 ",
                seatingCapacity = " 2 ",
                unladenWeight = " 106 ",
                chassisNumber = " ma1ta2b3c4d567890 ",
                engineNumber = " jf50e1234567 ",
            ),
            finance = FinanceDetails(isHypothecated = true, financierName = " HDFC Bank "),
            insurance = InsuranceDetails(policyNumber = " pol/2026/1234 "),
        )

        val expected = Form20(
            owner = OwnerDetails(name = "Ravi Kumar", mobile = "9876543210", pinCode = "411001"),
            vehicle = VehicleDetails(
                maker = "Honda",
                model = "Activa 6G",
                variant = "DLX",
                cubicCapacity = "109.51",
                seatingCapacity = "2",
                unladenWeight = "106",
                chassisNumber = "MA1TA2B3C4D567890",
                engineNumber = "JF50E1234567",
            ),
            finance = FinanceDetails(isHypothecated = true, financierName = "HDFC Bank"),
            insurance = InsuranceDetails(policyNumber = "pol/2026/1234"),
        )
        assertEquals(expected, form.normalized())
    }
}
