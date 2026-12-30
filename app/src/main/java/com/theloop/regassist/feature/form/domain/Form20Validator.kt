package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

enum class FieldError {
    Required,
    WrongLength,
    InvalidCharacters,
    InvalidFormat,
    InFuture,
    /** An end date that isn't after its start date. */
    NotAfterStart,
}

object Form20Validator {

    private val InsurancePeriod = setOf(Form20Field.InsuranceValidFrom, Form20Field.InsuranceValidTo)

    const val CHASSIS_LENGTH = 17
    const val MOBILE_LENGTH = 10
    const val PIN_CODE_LENGTH = 6
    const val PAN_LENGTH = 10
    const val MAX_AGE = 120

    // VINs never use I, O or Q, to avoid confusion with 1 and 0.
    private val chassisPattern = Regex("[A-HJ-NPR-Z0-9]+")
    private val alphanumericPattern = Regex("[A-Z0-9]+")
    private val namePattern = Regex("[A-Za-z][A-Za-z .]*")
    private val mobilePattern = Regex("[6-9][0-9]{${MOBILE_LENGTH - 1}}")
    private val pinCodePattern = Regex("[0-9]{$PIN_CODE_LENGTH}")
    // Five letters, four digits, a check letter, e.g. ABCDE1234F.
    private val panPattern = Regex("[A-Z]{5}[0-9]{4}[A-Z]")
    private val wholeNumberPattern = Regex("0|[1-9][0-9]*")
    private val decimalPattern = Regex("[0-9]+(\\.[0-9]{1,2})?")
    private val registrationPattern = Regex("[A-Z0-9][A-Z0-9 -]*")
    private val monthYearPattern = Regex("[0-9]{2}/[0-9]{4}")
    private val monthYearFormat = DateTimeFormatter.ofPattern("MM/uuuu")

    /**
     * Validates the normalized form as of [today], skipping fields that don't apply. An empty
     * field is an error when the config marks it [required], or when a rule below asks for it
     * because a related field was filled in. A filled field must have the right format.
     * An empty map means the form is valid.
     */
    fun validate(
        form: Form20,
        required: Set<Form20Field>,
        today: LocalDate = LocalDate.now(),
    ): Map<Form20Field, FieldError> {
        val f = form.normalized()
        val alsoRequired = f.requiredByOtherFields(required)
        return Form20Field.entries.filter { f.applies(it) }.mapNotNull { field ->
            val error = if (f.isEmpty(field, today)) {
                FieldError.Required.takeIf { field in required || field in alsoRequired }
            } else {
                f.formatError(field, today)
            }
            error?.let { field to it }
        }.toMap()
    }

    /**
     * What's wrong with [field]'s value in [form], whether or not the field applies, or null if
     * it's valid. Values read from documents are checked with this.
     */
    fun fieldError(form: Form20, field: Form20Field, today: LocalDate = LocalDate.now()): FieldError? {
        val f = form.normalized()
        return if (f.isEmpty(field, today)) FieldError.Required else f.formatError(field, today)
    }

    // The age is worked out from a date of birth, but a typed one that isn't a number still counts as filled in.
    private fun Form20.isEmpty(field: Form20Field, today: LocalDate): Boolean =
        if (field == Form20Field.Age) owner.dateOfBirth == null && owner.age.isEmpty()
        else printedValue(field, today) == null

    /** Optional fields that become required once something related is filled in. */
    private fun Form20.requiredByOtherFields(required: Set<Form20Field>): Set<Form20Field> = buildSet {
        // A separate temporary address is optional, but once started it needs what the permanent one does.
        if (!owner.temporaryAddress.isBlank()) {
            AddressPart.entries.forEach { part ->
                if (AddressKind.Permanent.fields.getValue(part) in required) add(AddressKind.Temporary.fields.getValue(part))
            }
        }
        // The nominee is optional, but a name needs a relationship and the other way round.
        if (owner.nomineeName.isNotEmpty() || owner.nomineeRelationship.isNotEmpty()) {
            add(Form20Field.NomineeName)
            add(Form20Field.NomineeRelationship)
        }
        // The fee is optional, but an amount needs its date and the other way round.
        if (fee.feePaid.isNotEmpty() || fee.feeDate != null) {
            add(Form20Field.FeePaid)
            add(Form20Field.FeeDate)
        }
    }

    /** What's wrong with [field]'s value, which isn't empty, or null if nothing. */
    private fun Form20.formatError(field: Form20Field, today: LocalDate): FieldError? {
        if (field.addressPart()?.second == AddressPart.PinCode) {
            return text(field).patternError(pinCodePattern, FieldError.InvalidFormat)
        }
        // Insurance can start in the future; every other date has already happened.
        if (field in DateFields && field !in InsurancePeriod) return pastDateError(date(field)!!, today)
        return when (field) {
            Form20Field.FullName, Form20Field.RelationName,
            Form20Field.NomineeName, Form20Field.NomineeRelationship,
            -> nameError(text(field))
            // With a date of birth the age is worked out, so there's nothing typed to check.
            Form20Field.Age -> if (owner.dateOfBirth == null) ageError(owner.age) else null
            Form20Field.Mobile -> owner.mobile.patternError(mobilePattern, FieldError.InvalidFormat)
            Form20Field.Pan -> panError(owner.pan)
            Form20Field.MonthYearOfManufacture -> monthYearError(vehicle.monthYearOfManufacture, today)
            Form20Field.Cylinders, Form20Field.SeatingCapacity, Form20Field.UnladenWeight,
            -> positiveWholeNumberError(text(field))
            Form20Field.Horsepower, Form20Field.CubicCapacity, Form20Field.FeePaid,
            -> positiveDecimalError(text(field))
            Form20Field.ChassisNumber -> chassisError(vehicle.chassisNumber)
            Form20Field.EngineOrMotorNumber -> engineError(vehicle.engineOrMotorNumber)
            Form20Field.PreviousRegistration -> registrationError(vehicle.previousRegistration)
            Form20Field.InsuranceValidTo -> validToError(insurance.validFrom, insurance.validTo!!)
            else -> null
        }
    }

    /** Errors for a trimmed address. Only the second line is optional. */
    fun addressErrors(address: Address): Map<AddressPart, FieldError> = buildMap {
        AddressPart.entries.forEach { part ->
            val value = address[part]
            val error = when (part) {
                AddressPart.Line2 -> null
                AddressPart.PinCode -> value.patternError(pinCodePattern, FieldError.InvalidFormat)
                else -> value.requiredError()
            }
            if (error != null) put(part, error)
        }
    }

    /** Error for a trimmed person's name: letters, spaces and dots, starting with a letter. */
    fun nameError(value: String): FieldError? = value.patternError(namePattern, FieldError.InvalidCharacters)

    /** Error for a normalized chassis number; the scanner checks candidates with it too. */
    fun chassisError(value: String): FieldError? = when {
        value.isEmpty() -> FieldError.Required
        value.length != CHASSIS_LENGTH -> FieldError.WrongLength
        !chassisPattern.matches(value) -> FieldError.InvalidCharacters
        else -> null
    }

    /** Error for a normalized engine or motor number; the scanner checks candidates with it too. */
    fun engineError(value: String): FieldError? =
        value.patternError(alphanumericPattern, FieldError.InvalidCharacters)

    private fun String.requiredError(): FieldError? = FieldError.Required.takeIf { isEmpty() }

    private fun ageError(value: String): FieldError? =
        value.patternError(wholeNumberPattern, FieldError.InvalidFormat)
            ?: FieldError.InvalidFormat.takeUnless { value.toInt() in 1..MAX_AGE }

    private fun panError(value: String): FieldError? = when {
        value.length != PAN_LENGTH -> FieldError.WrongLength
        !panPattern.matches(value) -> FieldError.InvalidFormat
        else -> null
    }

    private fun registrationError(value: String): FieldError? =
        FieldError.InvalidCharacters.takeUnless { registrationPattern.matches(value) }

    private fun positiveWholeNumberError(value: String): FieldError? =
        value.patternError(wholeNumberPattern, FieldError.InvalidFormat)
            ?: FieldError.InvalidFormat.takeIf { value.toLong() == 0L }

    /** A positive number with up to two decimals, as printed on Form 22, e.g. 109.51. */
    private fun positiveDecimalError(value: String): FieldError? =
        value.patternError(decimalPattern, FieldError.InvalidFormat)
            ?: FieldError.InvalidFormat.takeIf { value.toDouble() == 0.0 }

    /** MM/YYYY for a month that has started. */
    private fun monthYearError(value: String, today: LocalDate): FieldError? {
        value.patternError(monthYearPattern, FieldError.InvalidFormat)?.let { return it }
        val month = try {
            YearMonth.parse(value, monthYearFormat)
        } catch (_: DateTimeParseException) {
            return FieldError.InvalidFormat
        }
        return FieldError.InFuture.takeIf { month > YearMonth.from(today) }
    }

    private fun pastDateError(date: LocalDate, today: LocalDate): FieldError? =
        FieldError.InFuture.takeIf { date > today }

    private fun validToError(from: LocalDate?, to: LocalDate): FieldError? =
        FieldError.NotAfterStart.takeIf { from != null && to <= from }

    /** Required, then must match [pattern], else [error]. */
    private fun String.patternError(pattern: Regex, error: FieldError): FieldError? =
        requiredError() ?: error.takeUnless { pattern.matches(this) }
}
