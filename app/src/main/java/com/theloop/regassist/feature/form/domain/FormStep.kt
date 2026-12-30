package com.theloop.regassist.feature.form.domain

/** Wizard steps in order, each with the fields it collects in the order they're shown. */
enum class FormStep(val fields: List<Form20Field>) {
    Owner(
        listOf(
            Form20Field.FullName,
            Form20Field.RelationType,
            Form20Field.RelationName,
            Form20Field.DateOfBirth,
            Form20Field.Age,
            Form20Field.OwnershipType,
            Form20Field.Mobile,
            Form20Field.Pan,
            Form20Field.PlaceOfBirth,
            Form20Field.MigratedOn,
            Form20Field.NomineeName,
            Form20Field.NomineeRelationship,
        ),
    ),
    Address(
        AddressKind.Permanent.fields.values + AddressKind.Temporary.fields.values + Form20Field.DurationOfStay,
    ),
    Vehicle(
        listOf(
            Form20Field.Maker,
            Form20Field.Model,
            Form20Field.Variant,
        ) + SpecFields + listOf(
            Form20Field.ChassisNumber,
            Form20Field.EngineOrMotorNumber,
            Form20Field.MonthYearOfManufacture,
            Form20Field.Colour,
            Form20Field.VehicleStatus,
            Form20Field.PreviousRegistration,
            Form20Field.InvoiceNumber,
            Form20Field.InvoiceDate,
        ),
    ),
    FinanceInsurance(
        listOf(Form20Field.FinanceType, Form20Field.FinancierName) +
            AddressKind.Financier.fields.values +
            InsuranceCoverFields +
            listOf(Form20Field.ExemptionOrderReference, Form20Field.FeePaid, Form20Field.FeeDate),
    ),
    Review(emptyList()),
}

/** The vehicle's specs, which picking a catalog variant fills in. */
val SpecFields: List<Form20Field> = listOf(
    Form20Field.VehicleClass,
    Form20Field.BodyType,
    Form20Field.VehicleType,
    Form20Field.FuelType,
    Form20Field.Cylinders,
    Form20Field.Horsepower,
    Form20Field.CubicCapacity,
    Form20Field.MakersClassificationOrWheelbase,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
)
