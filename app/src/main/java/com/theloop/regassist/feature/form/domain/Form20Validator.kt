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
     * Validates the normalized form as of [today], skipping fields that don't apply.
     * An empty map means the form is valid.
     */
    fun validate(form: Form20, today: LocalDate = LocalDate.now()): Map<Form20Field, FieldError> {
        val f = form.normalized()
        val owner = f.owner
        val vehicle = f.vehicle
        val insurance = f.insurance
        return buildMap {
            fun add(field: Form20Field, error: FieldError?) {
                if (error != null && f.applies(field)) put(field, error)
            }
            fun addAddress(kind: AddressKind) =
                addressErrors(f.address(kind)).forEach { (part, error) -> add(kind.fields.getValue(part), error) }

            // Owner, items 1 to 9B
            add(Form20Field.FullName, nameError(owner.fullName))
            add(Form20Field.RelationType, FieldError.Required.takeIf { owner.relationType == null })
            add(Form20Field.RelationName, nameError(owner.relationName))
            add(Form20Field.DateOfBirth, owner.dateOfBirth?.let { pastDateError(it, today) })
            // With a date of birth the age is worked out, so there's nothing typed to check.
            add(Form20Field.Age, if (owner.dateOfBirth == null) ageError(owner.age) else null)
            addAddress(AddressKind.Permanent)
            // A separate temporary address is optional, but once started it must be complete.
            if (!owner.temporaryAddress.isBlank()) addAddress(AddressKind.Temporary)
            add(Form20Field.DurationOfStay, owner.durationOfStay.requiredError())
            add(Form20Field.Mobile, owner.mobile.patternError(mobilePattern, FieldError.InvalidFormat))
            add(Form20Field.Pan, panError(owner.pan))
            add(Form20Field.PlaceOfBirth, owner.placeOfBirth.requiredError())
            add(Form20Field.MigratedOn, requiredPastDateError(owner.migratedOn, today))
            // The nominee is optional, but a name needs a relationship and the other way round.
            if (owner.nomineeName.isNotEmpty() || owner.nomineeRelationship.isNotEmpty()) {
                add(Form20Field.NomineeName, nameError(owner.nomineeName))
                add(Form20Field.NomineeRelationship, nameError(owner.nomineeRelationship))
            }

            // Purchase
            add(Form20Field.InvoiceNumber, f.purchase.invoiceNumber.requiredError())
            add(Form20Field.InvoiceDate, requiredPastDateError(f.purchase.invoiceDate, today))

            // Vehicle, items 12 to 28
            add(Form20Field.VehicleClass, FieldError.Required.takeIf { vehicle.vehicleClass == null })
            add(Form20Field.BodyType, FieldError.Required.takeIf { vehicle.bodyType == null })
            add(Form20Field.VehicleType, vehicle.vehicleType.requiredError())
            add(Form20Field.Maker, vehicle.maker.requiredError())
            add(Form20Field.Model, vehicle.model.requiredError())
            add(Form20Field.Variant, vehicle.variant.requiredError())
            add(Form20Field.MonthYearOfManufacture, monthYearError(vehicle.monthYearOfManufacture, today))
            add(Form20Field.Cylinders, positiveWholeNumberError(vehicle.cylinders))
            add(Form20Field.Horsepower, positiveDecimalError(vehicle.horsepower))
            add(Form20Field.CubicCapacity, positiveDecimalError(vehicle.cubicCapacity))
            add(Form20Field.MakersClassificationOrWheelbase, vehicle.makersClassificationOrWheelbase.requiredError())
            add(Form20Field.ChassisNumber, chassisError(vehicle.chassisNumber))
            add(Form20Field.EngineOrMotorNumber, engineError(vehicle.engineOrMotorNumber))
            add(Form20Field.SeatingCapacity, positiveWholeNumberError(vehicle.seatingCapacity))
            add(Form20Field.FuelType, FieldError.Required.takeIf { vehicle.fuelType == null })
            add(Form20Field.UnladenWeight, positiveWholeNumberError(vehicle.unladenWeight))
            add(Form20Field.PreviousRegistration, registrationError(vehicle.previousRegistration))
            add(Form20Field.Colour, vehicle.colour.requiredError())

            // Insurance and fee, items 37 to 39
            add(Form20Field.InsuranceNumber, insurance.certificateOrCoverNoteNumber.requiredError())
            add(Form20Field.InsuranceDate, requiredPastDateError(insurance.date, today))
            add(Form20Field.InsuranceCompany, insurance.companyName.requiredError())
            add(Form20Field.InsuranceValidFrom, FieldError.Required.takeIf { insurance.validFrom == null })
            add(Form20Field.InsuranceValidTo, validToError(insurance.validFrom, insurance.validTo))
            add(Form20Field.ExemptionOrderReference, insurance.exemptionOrderReference.requiredError())
            // The fee is optional, but an amount needs its date and the other way round.
            if (f.fee.feePaid.isNotEmpty() || f.fee.feeDate != null) {
                add(Form20Field.FeePaid, positiveDecimalError(f.fee.feePaid))
                add(Form20Field.FeeDate, requiredPastDateError(f.fee.feeDate, today))
            }

            // Finance note
            add(Form20Field.FinancierName, f.finance.financierName.requiredError())
            addAddress(AddressKind.Financier)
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

    // Optional, but checked when given.
    private fun panError(value: String): FieldError? = when {
        value.isEmpty() -> null
        value.length != PAN_LENGTH -> FieldError.WrongLength
        !panPattern.matches(value) -> FieldError.InvalidFormat
        else -> null
    }

    private fun registrationError(value: String): FieldError? =
        if (value.isEmpty()) null else FieldError.InvalidCharacters.takeUnless { registrationPattern.matches(value) }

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

    private fun requiredPastDateError(date: LocalDate?, today: LocalDate): FieldError? =
        if (date == null) FieldError.Required else pastDateError(date, today)

    private fun validToError(from: LocalDate?, to: LocalDate?): FieldError? = when {
        to == null -> FieldError.Required
        from != null && to <= from -> FieldError.NotAfterStart
        else -> null
    }

    /** Required, then must match [pattern], else [error]. */
    private fun String.patternError(pattern: Regex, error: FieldError): FieldError? =
        requiredError() ?: error.takeUnless { pattern.matches(this) }
}
