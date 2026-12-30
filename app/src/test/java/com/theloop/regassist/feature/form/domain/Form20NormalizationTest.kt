package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class Form20NormalizationTest {

    private fun String.padded() = "  $this "

    private fun Address.padded() = Address(line1.padded(), line2.padded(), city.padded(), district.padded(), state.padded(), pinCode.padded())

    @Test
    fun `trims every text field and uppercases codes`() {
        val v = validForm
        val messy = v.copy(
            owner = v.owner.copy(
                fullName = v.owner.fullName.padded(),
                relationName = v.owner.relationName.padded(),
                age = v.owner.age.padded(),
                permanentAddress = v.owner.permanentAddress.padded(),
                temporaryAddress = validAddress.padded(),
                durationOfStay = v.owner.durationOfStay.padded(),
                mobile = v.owner.mobile.padded(),
                pan = " abcde1234f ",
                placeOfBirth = v.owner.placeOfBirth.padded(),
                nomineeName = v.owner.nomineeName.padded(),
                nomineeRelationship = v.owner.nomineeRelationship.padded(),
            ),
            purchase = v.purchase.copy(invoiceNumber = v.purchase.invoiceNumber.padded()),
            vehicle = v.vehicle.copy(
                vehicleType = v.vehicle.vehicleType.padded(),
                maker = v.vehicle.maker.padded(),
                model = v.vehicle.model.padded(),
                variant = v.vehicle.variant.padded(),
                monthYearOfManufacture = v.vehicle.monthYearOfManufacture.padded(),
                cylinders = v.vehicle.cylinders.padded(),
                horsepower = v.vehicle.horsepower.padded(),
                cubicCapacity = v.vehicle.cubicCapacity.padded(),
                makersClassificationOrWheelbase = v.vehicle.makersClassificationOrWheelbase.padded(),
                chassisNumber = " ma1ta2b3c4d567890 ",
                engineOrMotorNumber = " jf50e1234567 ",
                seatingCapacity = v.vehicle.seatingCapacity.padded(),
                unladenWeight = v.vehicle.unladenWeight.padded(),
                previousRegistration = " mh12ab1234 ",
                colour = v.vehicle.colour.padded(),
            ),
            insurance = v.insurance.copy(
                certificateOrCoverNoteNumber = v.insurance.certificateOrCoverNoteNumber.padded(),
                companyName = v.insurance.companyName.padded(),
                exemptionOrderReference = "GO 12".padded(),
            ),
            fee = v.fee.copy(feePaid = v.fee.feePaid.padded()),
            finance = v.finance.copy(
                financierName = v.finance.financierName.padded(),
                financierAddress = v.finance.financierAddress.padded(),
            ),
        )

        val expected = v.copy(
            owner = v.owner.copy(temporaryAddress = validAddress),
            vehicle = v.vehicle.copy(previousRegistration = "MH12AB1234"),
            insurance = v.insurance.copy(exemptionOrderReference = "GO 12"),
        )
        assertEquals(expected, messy.normalized())
    }
}
