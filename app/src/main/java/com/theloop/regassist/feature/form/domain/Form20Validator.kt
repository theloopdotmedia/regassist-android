package com.theloop.regassist.feature.form.domain

enum class Form20Field {
    OwnerName,
    Mobile,
    PinCode,
    ChassisNumber,
    EngineNumber,
    FinancierName,
    InsurancePolicyNumber,
    InsuranceValidity,
}

enum class FieldError { Required, WrongLength, InvalidCharacters, InvalidFormat }

object Form20Validator {

    const val CHASSIS_LENGTH = 17
    const val MOBILE_LENGTH = 10
    const val PIN_CODE_LENGTH = 6

    // VINs never use I, O or Q, to avoid confusion with 1 and 0.
    private val chassisPattern = Regex("[A-HJ-NPR-Z0-9]+")
    private val alphanumericPattern = Regex("[A-Z0-9]+")
    private val namePattern = Regex("[A-Za-z][A-Za-z .]*")
    private val mobilePattern = Regex("[6-9][0-9]{${MOBILE_LENGTH - 1}}")
    private val pinCodePattern = Regex("[0-9]{$PIN_CODE_LENGTH}")

    /** Validates the normalized form. An empty map means the form is valid. */
    fun validate(form: Form20): Map<Form20Field, FieldError> {
        val f = form.normalized()
        return buildMap {
            fun add(field: Form20Field, error: FieldError?) {
                if (error != null) put(field, error)
            }
            add(Form20Field.OwnerName, f.owner.name.patternError(namePattern, FieldError.InvalidCharacters))
            add(Form20Field.Mobile, f.owner.mobile.patternError(mobilePattern, FieldError.InvalidFormat))
            add(Form20Field.PinCode, f.owner.pinCode.patternError(pinCodePattern, FieldError.InvalidFormat))
            add(Form20Field.ChassisNumber, chassisError(f.vehicle.chassisNumber))
            add(
                Form20Field.EngineNumber,
                f.vehicle.engineNumber.patternError(alphanumericPattern, FieldError.InvalidCharacters),
            )
            if (f.finance.isHypothecated) {
                add(Form20Field.FinancierName, f.finance.financierName.requiredError())
            }
            add(Form20Field.InsurancePolicyNumber, f.insurance.policyNumber.requiredError())
            add(
                Form20Field.InsuranceValidity,
                FieldError.Required.takeIf { f.insurance.validUntil == null },
            )
        }
    }

    private fun chassisError(value: String): FieldError? = when {
        value.isEmpty() -> FieldError.Required
        value.length != CHASSIS_LENGTH -> FieldError.WrongLength
        !chassisPattern.matches(value) -> FieldError.InvalidCharacters
        else -> null
    }

    private fun String.requiredError(): FieldError? = FieldError.Required.takeIf { isEmpty() }

    /** Required, then must match [pattern], else [error]. */
    private fun String.patternError(pattern: Regex, error: FieldError): FieldError? =
        requiredError() ?: error.takeUnless { pattern.matches(this) }
}
