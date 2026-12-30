package com.theloop.regassist.feature.form.domain

import com.theloop.regassist.core.config.bundledConfig
import java.time.LocalDate

/** The bundled config's form layout, and the fields it marks required. */
internal val layout: Form20Layout get() = bundledConfig.form20
internal val REQUIRED: Set<Form20Field> get() = layout.requiredFields

// The bundled config's steps.
internal val OwnerStep = FormStep("owner")
internal val AddressStep = FormStep("address")
internal val VehicleStep = FormStep("vehicle")
internal val FinanceInsuranceStep = FormStep("financeInsurance")

/** The day validation runs on in tests, so "not in the future" rules are deterministic. */
internal val TODAY: LocalDate = LocalDate.of(2026, 12, 30)

internal val validAddress = Address(
    line1 = "12 MG Road",
    line2 = "Shivaji Nagar",
    city = "Pune",
    district = "Pune",
    state = "Maharashtra",
    pinCode = "411001",
)

/** A form that passes every validation rule on [TODAY], with every optional item filled in. */
internal val validForm = Form20(
    owner = OwnerDetails(
        fullName = "R. K. Sharma",
        relationType = RelationType.SonOf,
        relationName = "Mohan Sharma",
        age = "34",
        permanentAddress = validAddress,
        durationOfStay = "5 years",
        mobile = "9876543210",
        pan = "ABCDE1234F",
        placeOfBirth = "Pune",
        nomineeName = "Sunita Sharma",
        nomineeRelationship = "Wife",
    ),
    purchase = PurchaseDetails(invoiceNumber = "INV-2026-0042", invoiceDate = LocalDate.of(2026, 12, 20)),
    vehicle = VehicleDetails(
        vehicleClass = VehicleClass.MotorcycleWithoutGear,
        bodyType = BodyType.Scooter,
        maker = "Honda",
        model = "Activa 6G",
        variant = "Standard",
        monthYearOfManufacture = "11/2026",
        cylinders = "1",
        horsepower = "7.79",
        cubicCapacity = "109.51",
        makersClassificationOrWheelbase = "1260 mm",
        chassisNumber = "MA1TA2B3C4D567890",
        engineOrMotorNumber = "JF50E1234567",
        seatingCapacity = "2",
        fuelType = FuelType.Petrol,
        unladenWeight = "106",
        colour = "Pearl Precious White",
    ),
    insurance = InsuranceDetails(
        certificateOrCoverNoteNumber = "POL/2026/1234",
        date = LocalDate.of(2026, 12, 20),
        companyName = "New India Assurance",
        validFrom = LocalDate.of(2026, 12, 21),
        validTo = LocalDate.of(2031, 12, 20),
    ),
    fee = FeeDetails(feePaid = "1500", feeDate = LocalDate.of(2026, 12, 22)),
    finance = FinanceDetails(
        type = FinanceType.Hypothecation,
        financierName = "HDFC Bank",
        financierAddress = validAddress.copy(line1 = "Bank House, FC Road"),
    ),
)
