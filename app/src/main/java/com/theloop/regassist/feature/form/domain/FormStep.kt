package com.theloop.regassist.feature.form.domain

/** Wizard steps in order, each with the fields it collects. */
enum class FormStep(val fields: List<Form20Field>) {
    Owner(listOf(Form20Field.OwnerName, Form20Field.Mobile, Form20Field.PinCode)),
    Vehicle(
        listOf(
            Form20Field.Maker,
            Form20Field.Model,
            Form20Field.Variant,
            Form20Field.FuelType,
            Form20Field.BodyType,
            Form20Field.CubicCapacity,
            Form20Field.SeatingCapacity,
            Form20Field.UnladenWeight,
            Form20Field.ChassisNumber,
            Form20Field.EngineNumber,
        ),
    ),
    FinanceInsurance(
        listOf(
            Form20Field.FinancierName,
            Form20Field.InsurancePolicyNumber,
            Form20Field.InsuranceValidity,
        ),
    ),
    Review(emptyList()),
}

/** The vehicle's specs, which picking a catalog variant fills in. */
val SpecFields: List<Form20Field> = listOf(
    Form20Field.FuelType,
    Form20Field.BodyType,
    Form20Field.CubicCapacity,
    Form20Field.SeatingCapacity,
    Form20Field.UnladenWeight,
)
