package com.theloop.regassist.feature.form.domain

import java.time.LocalDate

/** A form that passes every validation rule. */
internal val validForm = Form20(
    owner = OwnerDetails(name = "R. K. Sharma", mobile = "9876543210", pinCode = "411001"),
    vehicle = VehicleDetails(
        maker = "Honda",
        model = "Activa 6G",
        variant = "Standard",
        fuelType = FuelType.Petrol,
        bodyType = BodyType.Scooter,
        cubicCapacity = "109.51",
        seatingCapacity = "2",
        unladenWeight = "106",
        chassisNumber = "MA1TA2B3C4D567890",
        engineNumber = "JF50E1234567",
    ),
    finance = FinanceDetails(isHypothecated = true, financierName = "HDFC Bank"),
    insurance = InsuranceDetails(policyNumber = "POL/2026/1234", validUntil = LocalDate.of(2027, 12, 31)),
)
