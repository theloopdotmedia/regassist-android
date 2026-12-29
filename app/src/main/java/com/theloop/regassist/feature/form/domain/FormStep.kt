package com.theloop.regassist.feature.form.domain

/** Wizard steps in order, each with the fields it collects. */
enum class FormStep(val fields: List<Form20Field>) {
    Owner(listOf(Form20Field.OwnerName, Form20Field.Mobile, Form20Field.PinCode)),
    Vehicle(listOf(Form20Field.ChassisNumber, Form20Field.EngineNumber)),
    FinanceInsurance(
        listOf(
            Form20Field.FinancierName,
            Form20Field.InsurancePolicyNumber,
            Form20Field.InsuranceValidity,
        ),
    ),
    Review(emptyList()),
}
