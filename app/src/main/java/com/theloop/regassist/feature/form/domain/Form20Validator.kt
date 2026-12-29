package com.theloop.regassist.feature.form.domain

enum class Form20Field {
    OwnerName,
    Mobile,
    PinCode,
    Maker,
    Model,
    Variant,
    FuelType,
    BodyType,
    CubicCapacity,
    SeatingCapacity,
    UnladenWeight,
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
    private val positiveIntPattern = Regex("[1-9][0-9]*")
    private val decimalPattern = Regex("[0-9]+(\\.[0-9]{1,2})?")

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
            add(Form20Field.Maker, f.vehicle.maker.requiredError())
            add(Form20Field.Model, f.vehicle.model.requiredError())
            add(Form20Field.Variant, f.vehicle.variant.requiredError())
            add(Form20Field.FuelType, FieldError.Required.takeIf { f.vehicle.fuelType == null })
            add(Form20Field.BodyType, FieldError.Required.takeIf { f.vehicle.bodyType == null })
            // Electric vehicles have no engine displacement.
            if (f.vehicle.fuelType != FuelType.Electric) {
                add(Form20Field.CubicCapacity, cubicCapacityError(f.vehicle.cubicCapacity))
            }
            add(
                Form20Field.SeatingCapacity,
                f.vehicle.seatingCapacity.patternError(positiveIntPattern, FieldError.InvalidFormat),
            )
            add(
                Form20Field.UnladenWeight,
                f.vehicle.unladenWeight.patternError(positiveIntPattern, FieldError.InvalidFormat),
            )
            add(Form20Field.ChassisNumber, chassisError(f.vehicle.chassisNumber))
            add(Form20Field.EngineNumber, engineError(f.vehicle.engineNumber))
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

    /** Error for a normalized chassis number; the scanner checks candidates with it too. */
    fun chassisError(value: String): FieldError? = when {
        value.isEmpty() -> FieldError.Required
        value.length != CHASSIS_LENGTH -> FieldError.WrongLength
        !chassisPattern.matches(value) -> FieldError.InvalidCharacters
        else -> null
    }

    /** Error for a normalized engine number; the scanner checks candidates with it too. */
    fun engineError(value: String): FieldError? =
        value.patternError(alphanumericPattern, FieldError.InvalidCharacters)

    /** A positive number with up to two decimals, as printed on Form 22, e.g. 109.51. */
    private fun cubicCapacityError(value: String): FieldError? =
        value.patternError(decimalPattern, FieldError.InvalidFormat)
            ?: FieldError.InvalidFormat.takeIf { value.toDouble() == 0.0 }

    private fun String.requiredError(): FieldError? = FieldError.Required.takeIf { isEmpty() }

    /** Required, then must match [pattern], else [error]. */
    private fun String.patternError(pattern: Regex, error: FieldError): FieldError? =
        requiredError() ?: error.takeUnless { pattern.matches(this) }
}
