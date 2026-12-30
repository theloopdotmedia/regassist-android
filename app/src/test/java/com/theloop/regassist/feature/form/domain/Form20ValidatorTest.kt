package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Form20ValidatorTest {

    private val valid = validForm

    private fun errorFor(form: Form20, field: Form20Field) = Form20Validator.validate(form, REQUIRED, TODAY)[field]

    private fun assertError(expected: FieldError?, form: Form20, field: Form20Field) =
        assertEquals(field.name, expected, errorFor(form, field))

    private fun owner(f: OwnerDetails.() -> OwnerDetails) = valid.copy(owner = valid.owner.f())
    private fun vehicle(f: VehicleDetails.() -> VehicleDetails) = valid.copy(vehicle = valid.vehicle.f())
    private fun insurance(f: InsuranceDetails.() -> InsuranceDetails) = valid.copy(insurance = valid.insurance.f())
    private fun fee(f: FeeDetails.() -> FeeDetails) = valid.copy(fee = valid.fee.f())
    private fun finance(f: FinanceDetails.() -> FinanceDetails) = valid.copy(finance = valid.finance.f())
    private fun purchase(f: PurchaseDetails.() -> PurchaseDetails) = valid.copy(purchase = valid.purchase.f())

    private val tomorrow = TODAY.plusDays(1)

    @Test
    fun `valid form has no errors`() {
        assertTrue(Form20Validator.validate(valid, REQUIRED, TODAY).isEmpty())
    }

    @Test
    fun `empty form reports every required field`() {
        val errors = Form20Validator.validate(Form20(), REQUIRED, TODAY)
        val expected = setOf(
            Form20Field.FullName, Form20Field.RelationType, Form20Field.RelationName, Form20Field.Age,
            Form20Field.PermanentLine1, Form20Field.PermanentCity, Form20Field.PermanentDistrict,
            Form20Field.PermanentState, Form20Field.PermanentPinCode, Form20Field.DurationOfStay,
            Form20Field.Mobile, Form20Field.PlaceOfBirth, Form20Field.InvoiceNumber, Form20Field.InvoiceDate,
            Form20Field.VehicleClass, Form20Field.BodyType, Form20Field.Maker, Form20Field.Model,
            Form20Field.Variant, Form20Field.MonthYearOfManufacture, Form20Field.Cylinders,
            Form20Field.Horsepower, Form20Field.CubicCapacity, Form20Field.MakersClassificationOrWheelbase,
            Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber, Form20Field.SeatingCapacity,
            Form20Field.FuelType, Form20Field.UnladenWeight, Form20Field.Colour, Form20Field.InsuranceNumber,
            Form20Field.InsuranceDate, Form20Field.InsuranceCompany, Form20Field.InsuranceValidFrom,
            Form20Field.InsuranceValidTo,
        )
        assertEquals(expected, errors.keys)
        assertTrue(errors.values.all { it == FieldError.Required })
    }

    // 1. Name and relation

    @Test
    fun `full name accepts letters, spaces and dots`() {
        assertError(null, owner { copy(fullName = "R. K. Sharma") }, Form20Field.FullName)
    }

    @Test
    fun `full name is required`() {
        assertError(FieldError.Required, owner { copy(fullName = "  ") }, Form20Field.FullName)
    }

    @Test
    fun `full name with digits or symbols, or not starting with a letter, is rejected`() {
        listOf("Ravi2", "Ravi@Kumar", ".Ravi").forEach {
            assertError(FieldError.InvalidCharacters, owner { copy(fullName = it) }, Form20Field.FullName)
        }
    }

    @Test
    fun `relation type is required`() {
        assertError(FieldError.Required, owner { copy(relationType = null) }, Form20Field.RelationType)
        RelationType.entries.forEach {
            assertError(null, owner { copy(relationType = it) }, Form20Field.RelationType)
        }
    }

    @Test
    fun `relation name is required and must be a name`() {
        assertError(FieldError.Required, owner { copy(relationName = "") }, Form20Field.RelationName)
        assertError(FieldError.InvalidCharacters, owner { copy(relationName = "Mohan 2") }, Form20Field.RelationName)
    }

    // 2. Age or date of birth

    @Test
    fun `age accepts whole years from 1 to 120`() {
        listOf("1", "34", "120").forEach { assertError(null, owner { copy(age = it) }, Form20Field.Age) }
    }

    @Test
    fun `age is required without a date of birth`() {
        assertError(FieldError.Required, owner { copy(age = "") }, Form20Field.Age)
    }

    @Test
    fun `age outside 1 to 120 or not a whole number is rejected`() {
        listOf("0", "121", "34.5", "abc", "034").forEach {
            assertError(FieldError.InvalidFormat, owner { copy(age = it) }, Form20Field.Age)
        }
    }

    @Test
    fun `a date of birth replaces the age`() {
        val form = owner { copy(age = "", dateOfBirth = TODAY.minusYears(30)) }
        assertError(null, form, Form20Field.Age)
        assertError(null, form, Form20Field.DateOfBirth)
    }

    @Test
    fun `date of birth is optional but can't be in the future`() {
        assertError(null, owner { copy(dateOfBirth = null) }, Form20Field.DateOfBirth)
        assertError(null, owner { copy(dateOfBirth = TODAY) }, Form20Field.DateOfBirth)
        assertError(FieldError.InFuture, owner { copy(dateOfBirth = tomorrow) }, Form20Field.DateOfBirth)
    }

    // 3 and 4. Addresses

    @Test
    fun `permanent address needs every part but the second line`() {
        val blank = owner { copy(permanentAddress = Address()) }
        AddressKind.Permanent.fields.forEach { (part, field) ->
            assertError(if (part == AddressPart.Line2) null else FieldError.Required, blank, field)
        }
    }

    @Test
    fun `pin code accepts exactly 6 digits`() {
        fun pin(value: String) = owner { copy(permanentAddress = validAddress.copy(pinCode = value)) }
        assertError(null, pin("411001"), Form20Field.PermanentPinCode)
        listOf("41100", "4110011", "41100a", "411 01").forEach {
            assertError(FieldError.InvalidFormat, pin(it), Form20Field.PermanentPinCode)
        }
    }

    @Test
    fun `temporary address is not asked for when it's the same as permanent`() {
        val form = owner { copy(temporarySameAsPermanent = true, temporaryAddress = Address(pinCode = "1")) }
        AddressKind.Temporary.fields.values.forEach { assertError(null, form, it) }
    }

    @Test
    fun `a separate temporary address is optional`() {
        val form = owner { copy(temporarySameAsPermanent = false, temporaryAddress = Address()) }
        AddressKind.Temporary.fields.values.forEach { assertError(null, form, it) }
    }

    @Test
    fun `a started temporary address must be complete`() {
        val form = owner { copy(temporarySameAsPermanent = false, temporaryAddress = Address(city = "Mumbai", pinCode = "4000")) }
        assertError(FieldError.Required, form, Form20Field.TemporaryLine1)
        assertError(null, form, Form20Field.TemporaryLine2)
        assertError(null, form, Form20Field.TemporaryCity)
        assertError(FieldError.Required, form, Form20Field.TemporaryDistrict)
        assertError(FieldError.Required, form, Form20Field.TemporaryState)
        assertError(FieldError.InvalidFormat, form, Form20Field.TemporaryPinCode)
    }

    // 4A to 9B

    @Test
    fun `every ownership type is accepted`() {
        OwnershipType.entries.forEach {
            assertError(null, owner { copy(ownershipType = it) }, Form20Field.OwnershipType)
        }
    }

    @Test
    fun `duration of stay is required`() {
        assertError(FieldError.Required, owner { copy(durationOfStay = " ") }, Form20Field.DurationOfStay)
    }

    @Test
    fun `mobile accepts 10 digits starting with 6 to 9`() {
        listOf("6000000000", "7123456789", "8123456789", "9876543210").forEach {
            assertError(null, owner { copy(mobile = it) }, Form20Field.Mobile)
        }
    }

    @Test
    fun `mobile is required`() {
        assertError(FieldError.Required, owner { copy(mobile = "") }, Form20Field.Mobile)
    }

    @Test
    fun `mobile starting with 0 to 5, of the wrong length or with non-digits is rejected`() {
        listOf("0123456789", "5123456789", "987654321", "98765432101", "98765 4321", "+919876543").forEach {
            assertError(FieldError.InvalidFormat, owner { copy(mobile = it) }, Form20Field.Mobile)
        }
    }

    @Test
    fun `pan is optional`() {
        assertError(null, owner { copy(pan = "") }, Form20Field.Pan)
    }

    @Test
    fun `pan accepts five letters, four digits and a letter, in any case`() {
        assertError(null, owner { copy(pan = "ABCDE1234F") }, Form20Field.Pan)
        assertError(null, owner { copy(pan = " abcde1234f ") }, Form20Field.Pan)
    }

    @Test
    fun `pan of the wrong length or shape is rejected`() {
        assertError(FieldError.WrongLength, owner { copy(pan = "ABCDE1234") }, Form20Field.Pan)
        listOf("ABCD12345F", "ABCDE12345", "1BCDE1234F", "ABCDE1234-").forEach {
            assertError(FieldError.InvalidFormat, owner { copy(pan = it) }, Form20Field.Pan)
        }
    }

    @Test
    fun `place of birth is required`() {
        assertError(FieldError.Required, owner { copy(placeOfBirth = "") }, Form20Field.PlaceOfBirth)
    }

    @Test
    fun `migration date is only asked for when born outside India`() {
        assertError(null, owner { copy(bornOutsideIndia = false, migratedOn = null) }, Form20Field.MigratedOn)
        assertError(FieldError.Required, owner { copy(bornOutsideIndia = true, migratedOn = null) }, Form20Field.MigratedOn)
        assertError(null, owner { copy(bornOutsideIndia = true, migratedOn = TODAY) }, Form20Field.MigratedOn)
    }

    @Test
    fun `migration date can't be in the future`() {
        assertError(FieldError.InFuture, owner { copy(bornOutsideIndia = true, migratedOn = tomorrow) }, Form20Field.MigratedOn)
    }

    @Test
    fun `nominee is optional`() {
        val form = owner { copy(nomineeName = "", nomineeRelationship = "") }
        assertError(null, form, Form20Field.NomineeName)
        assertError(null, form, Form20Field.NomineeRelationship)
    }

    @Test
    fun `a nominee name needs a relationship and the other way round`() {
        assertError(FieldError.Required, owner { copy(nomineeRelationship = "") }, Form20Field.NomineeRelationship)
        assertError(FieldError.Required, owner { copy(nomineeName = "") }, Form20Field.NomineeName)
    }

    @Test
    fun `nominee name and relationship must be words`() {
        assertError(FieldError.InvalidCharacters, owner { copy(nomineeName = "Sunita1") }, Form20Field.NomineeName)
        assertError(FieldError.InvalidCharacters, owner { copy(nomineeRelationship = "#1") }, Form20Field.NomineeRelationship)
    }

    // Purchase

    @Test
    fun `invoice number is required`() {
        assertError(FieldError.Required, purchase { copy(invoiceNumber = "") }, Form20Field.InvoiceNumber)
    }

    @Test
    fun `invoice date is required and can't be in the future`() {
        assertError(FieldError.Required, purchase { copy(invoiceDate = null) }, Form20Field.InvoiceDate)
        assertError(null, purchase { copy(invoiceDate = TODAY) }, Form20Field.InvoiceDate)
        assertError(FieldError.InFuture, purchase { copy(invoiceDate = tomorrow) }, Form20Field.InvoiceDate)
    }

    // 12 to 16

    @Test
    fun `vehicle class, body type and fuel type are required`() {
        assertError(FieldError.Required, vehicle { copy(vehicleClass = null) }, Form20Field.VehicleClass)
        assertError(FieldError.Required, vehicle { copy(bodyType = null) }, Form20Field.BodyType)
        assertError(FieldError.Required, vehicle { copy(fuelType = null) }, Form20Field.FuelType)
    }

    @Test
    fun `every vehicle status is accepted`() {
        VehicleStatus.entries.forEach {
            assertError(null, vehicle { copy(vehicleStatus = it) }, Form20Field.VehicleStatus)
        }
    }

    @Test
    fun `vehicle type is required`() {
        assertError(null, vehicle { copy(vehicleType = NON_TRANSPORT) }, Form20Field.VehicleType)
        assertError(FieldError.Required, vehicle { copy(vehicleType = " ") }, Form20Field.VehicleType)
    }

    @Test
    fun `maker, model and variant are required`() {
        assertError(FieldError.Required, vehicle { copy(maker = " ") }, Form20Field.Maker)
        assertError(FieldError.Required, vehicle { copy(model = "") }, Form20Field.Model)
        assertError(FieldError.Required, vehicle { copy(variant = "") }, Form20Field.Variant)
    }

    // 17. Month and year of manufacture

    @Test
    fun `month and year of manufacture accepts MM-YYYY up to this month`() {
        listOf("01/2020", "12/2026").forEach {
            assertError(null, vehicle { copy(monthYearOfManufacture = it) }, Form20Field.MonthYearOfManufacture)
        }
    }

    @Test
    fun `month and year of manufacture is required`() {
        assertError(FieldError.Required, vehicle { copy(monthYearOfManufacture = "") }, Form20Field.MonthYearOfManufacture)
    }

    @Test
    fun `malformed month and year or impossible month is rejected`() {
        listOf("1/2026", "2026/11", "11-2026", "00/2026", "13/2026", "11/26").forEach {
            assertError(FieldError.InvalidFormat, vehicle { copy(monthYearOfManufacture = it) }, Form20Field.MonthYearOfManufacture)
        }
    }

    @Test
    fun `month of manufacture can't be in the future`() {
        assertError(FieldError.InFuture, vehicle { copy(monthYearOfManufacture = "01/2027") }, Form20Field.MonthYearOfManufacture)
    }

    // 18 to 21

    @Test
    fun `cylinders accepts a whole number above 0`() {
        assertError(null, vehicle { copy(cylinders = "2") }, Form20Field.Cylinders)
        listOf("0", "1.5", "one").forEach {
            assertError(FieldError.InvalidFormat, vehicle { copy(cylinders = it) }, Form20Field.Cylinders)
        }
    }

    @Test
    fun `cylinders and cubic capacity are not asked for electric vehicles`() {
        val form = vehicle { copy(fuelType = FuelType.Electric, cylinders = "", cubicCapacity = "") }
        assertError(null, form, Form20Field.Cylinders)
        assertError(null, form, Form20Field.CubicCapacity)
    }

    @Test
    fun `horsepower accepts a number above 0 with up to 2 decimals`() {
        listOf("8", "7.9", "7.79").forEach { assertError(null, vehicle { copy(horsepower = it) }, Form20Field.Horsepower) }
        assertError(FieldError.Required, vehicle { copy(horsepower = "") }, Form20Field.Horsepower)
        listOf("0", "7.791", "7.", "abc").forEach {
            assertError(FieldError.InvalidFormat, vehicle { copy(horsepower = it) }, Form20Field.Horsepower)
        }
    }

    @Test
    fun `cubic capacity accepts a number above 0 with up to 2 decimals`() {
        listOf("110", "109.5", "109.51").forEach {
            assertError(null, vehicle { copy(cubicCapacity = it) }, Form20Field.CubicCapacity)
        }
        assertError(FieldError.Required, vehicle { copy(cubicCapacity = "") }, Form20Field.CubicCapacity)
        listOf("0", "0.00", "109.512", ".5", "1,09").forEach {
            assertError(FieldError.InvalidFormat, vehicle { copy(cubicCapacity = it) }, Form20Field.CubicCapacity)
        }
    }

    @Test
    fun `maker's classification or wheelbase is required`() {
        assertError(FieldError.Required, vehicle { copy(makersClassificationOrWheelbase = "") }, Form20Field.MakersClassificationOrWheelbase)
    }

    // 22 and 23. Chassis and engine

    @Test
    fun `chassis accepts 17 valid characters, in any case`() {
        assertError(null, vehicle { copy(chassisNumber = "MA1TA2B3C4D567890") }, Form20Field.ChassisNumber)
        assertError(null, vehicle { copy(chassisNumber = " ma1ta2b3c4d567890 ") }, Form20Field.ChassisNumber)
    }

    @Test
    fun `chassis is required`() {
        assertError(FieldError.Required, vehicle { copy(chassisNumber = "") }, Form20Field.ChassisNumber)
    }

    @Test
    fun `chassis that is not 17 characters is rejected`() {
        listOf("MA1TA2B3C4D56789", "MA1TA2B3C4D5678901").forEach {
            assertError(FieldError.WrongLength, vehicle { copy(chassisNumber = it) }, Form20Field.ChassisNumber)
        }
    }

    @Test
    fun `chassis with I, O or Q, in any case, or symbols is rejected`() {
        listOf("MA1TA2B3C4D56789I", "MA1TA2B3C4D56789o", "MA1TA2B3C4D56789Q", "MA1TA2B3C4D5678-0").forEach {
            assertError(FieldError.InvalidCharacters, vehicle { copy(chassisNumber = it) }, Form20Field.ChassisNumber)
        }
    }

    @Test
    fun `engine or motor number accepts letters and digits, in any case`() {
        assertError(null, vehicle { copy(engineOrMotorNumber = " jf50e1234567 ") }, Form20Field.EngineOrMotorNumber)
    }

    @Test
    fun `engine or motor number is required and has no symbols or spaces`() {
        assertError(FieldError.Required, vehicle { copy(engineOrMotorNumber = "") }, Form20Field.EngineOrMotorNumber)
        listOf("JF50E-1234", "JF50E 1234").forEach {
            assertError(FieldError.InvalidCharacters, vehicle { copy(engineOrMotorNumber = it) }, Form20Field.EngineOrMotorNumber)
        }
    }

    // 24 to 28

    @Test
    fun `seating capacity and unladen weight accept a whole number above 0`() {
        assertError(null, vehicle { copy(seatingCapacity = "2") }, Form20Field.SeatingCapacity)
        assertError(null, vehicle { copy(unladenWeight = "106") }, Form20Field.UnladenWeight)
        listOf("0", "2.5", "two").forEach {
            assertError(FieldError.InvalidFormat, vehicle { copy(seatingCapacity = it) }, Form20Field.SeatingCapacity)
            assertError(FieldError.InvalidFormat, vehicle { copy(unladenWeight = it) }, Form20Field.UnladenWeight)
        }
    }

    @Test
    fun `seating capacity and unladen weight are required`() {
        assertError(FieldError.Required, vehicle { copy(seatingCapacity = "") }, Form20Field.SeatingCapacity)
        assertError(FieldError.Required, vehicle { copy(unladenWeight = "") }, Form20Field.UnladenWeight)
    }

    @Test
    fun `previous registration is not asked for a new vehicle`() {
        assertError(null, vehicle { copy(vehicleStatus = VehicleStatus.New, previousRegistration = "!!") }, Form20Field.PreviousRegistration)
    }

    @Test
    fun `previous registration is optional for a used vehicle but checked when given`() {
        fun used(value: String) = vehicle { copy(vehicleStatus = VehicleStatus.Imported, previousRegistration = value) }
        assertError(null, used(""), Form20Field.PreviousRegistration)
        assertError(null, used("mh 12-ab 1234"), Form20Field.PreviousRegistration)
        assertError(FieldError.InvalidCharacters, used("MH12/AB1234"), Form20Field.PreviousRegistration)
    }

    @Test
    fun `colour is required`() {
        assertError(FieldError.Required, vehicle { copy(colour = "") }, Form20Field.Colour)
    }

    // 37 and 38. Insurance

    @Test
    fun `insurance certificate number and company are required`() {
        assertError(FieldError.Required, insurance { copy(certificateOrCoverNoteNumber = "") }, Form20Field.InsuranceNumber)
        assertError(FieldError.Required, insurance { copy(companyName = "") }, Form20Field.InsuranceCompany)
    }

    @Test
    fun `insurance date is required and can't be in the future`() {
        assertError(FieldError.Required, insurance { copy(date = null) }, Form20Field.InsuranceDate)
        assertError(FieldError.InFuture, insurance { copy(date = tomorrow) }, Form20Field.InsuranceDate)
    }

    @Test
    fun `insurance can start in the future but needs both ends`() {
        assertError(null, insurance { copy(validFrom = tomorrow, validTo = tomorrow.plusYears(1)) }, Form20Field.InsuranceValidFrom)
        assertError(FieldError.Required, insurance { copy(validFrom = null) }, Form20Field.InsuranceValidFrom)
        assertError(FieldError.Required, insurance { copy(validTo = null) }, Form20Field.InsuranceValidTo)
    }

    @Test
    fun `insurance valid to must be after valid from`() {
        val from = TODAY
        assertError(null, insurance { copy(validFrom = from, validTo = from.plusDays(1)) }, Form20Field.InsuranceValidTo)
        assertError(FieldError.NotAfterStart, insurance { copy(validFrom = from, validTo = from) }, Form20Field.InsuranceValidTo)
        assertError(FieldError.NotAfterStart, insurance { copy(validFrom = from, validTo = from.minusDays(1)) }, Form20Field.InsuranceValidTo)
    }

    @Test
    fun `an exempted vehicle needs the exemption order instead of insurance`() {
        val exempted = insurance { InsuranceDetails(exempted = true) }
        InsuranceCoverFields.forEach { assertError(null, exempted, it) }
        assertError(FieldError.Required, exempted, Form20Field.ExemptionOrderReference)
        assertError(null, insurance { InsuranceDetails(exempted = true, exemptionOrderReference = "GO 12/2026") }, Form20Field.ExemptionOrderReference)
    }

    @Test
    fun `exemption order is not asked for an insured vehicle`() {
        assertError(null, insurance { copy(exempted = false, exemptionOrderReference = "") }, Form20Field.ExemptionOrderReference)
    }

    // 39. Fee

    @Test
    fun `fee is optional`() {
        val form = fee { FeeDetails() }
        assertError(null, form, Form20Field.FeePaid)
        assertError(null, form, Form20Field.FeeDate)
    }

    @Test
    fun `a fee amount needs its date and the other way round`() {
        assertError(FieldError.Required, fee { copy(feeDate = null) }, Form20Field.FeeDate)
        assertError(FieldError.Required, fee { copy(feePaid = "") }, Form20Field.FeePaid)
    }

    @Test
    fun `fee must be a positive amount paid by today`() {
        assertError(null, fee { copy(feePaid = "1500.50") }, Form20Field.FeePaid)
        listOf("0", "15.005", "Rs 1500").forEach {
            assertError(FieldError.InvalidFormat, fee { copy(feePaid = it) }, Form20Field.FeePaid)
        }
        assertError(FieldError.InFuture, fee { copy(feeDate = tomorrow) }, Form20Field.FeeDate)
    }

    // Finance note

    @Test
    fun `financier is not asked for without a finance agreement`() {
        val form = finance { FinanceDetails(type = FinanceType.None) }
        FinancierFields.forEach { assertError(null, form, it) }
    }

    @Test
    fun `financier name and address are required with any finance agreement`() {
        listOf(FinanceType.HirePurchaseOrLease, FinanceType.Hypothecation).forEach { type ->
            val form = finance { FinanceDetails(type = type) }
            assertError(FieldError.Required, form, Form20Field.FinancierName)
            assertError(FieldError.Required, form, Form20Field.FinancierLine1)
            assertError(null, form, Form20Field.FinancierLine2)
            assertError(FieldError.Required, form, Form20Field.FinancierPinCode)
        }
    }

    @Test
    fun `financier pin code must be 6 digits`() {
        val form = finance { copy(financierAddress = financierAddress.copy(pinCode = "4110")) }
        assertError(FieldError.InvalidFormat, form, Form20Field.FinancierPinCode)
    }

    // Required flags from the config

    @Test
    fun `a field the config makes optional may be left empty`() {
        val errors = Form20Validator.validate(Form20(), REQUIRED - Form20Field.Mobile, TODAY)
        assertNull(errors[Form20Field.Mobile])
    }

    @Test
    fun `an optional field is still checked when filled in`() {
        val form = owner { copy(mobile = "12345") }
        val errors = Form20Validator.validate(form, REQUIRED - Form20Field.Mobile, TODAY)
        assertEquals(FieldError.InvalidFormat, errors[Form20Field.Mobile])
    }

    @Test
    fun `a field the config makes required must be filled in`() {
        val form = owner { copy(pan = "") }
        assertEquals(FieldError.Required, Form20Validator.validate(form, REQUIRED + Form20Field.Pan, TODAY)[Form20Field.Pan])
    }

    @Test
    fun `a required field that doesn't apply isn't asked for`() {
        val form = owner { copy(bornOutsideIndia = false, migratedOn = null) }
        assertNull(Form20Validator.validate(form, REQUIRED + Form20Field.MigratedOn, TODAY)[Form20Field.MigratedOn])
    }

    @Test
    fun `a started temporary address needs the parts the permanent address requires`() {
        val form = owner { copy(temporarySameAsPermanent = false, temporaryAddress = Address(line1 = "Flat 4")) }
        val required = REQUIRED + Form20Field.PermanentLine2 - Form20Field.PermanentDistrict
        val errors = Form20Validator.validate(form, required, TODAY)
        assertEquals(FieldError.Required, errors[Form20Field.TemporaryLine2])
        assertNull(errors[Form20Field.TemporaryDistrict])
    }

    // Shared rules

    @Test
    fun `address errors skip the second line and check the pin code`() {
        assertEquals(
            mapOf(
                AddressPart.Line1 to FieldError.Required,
                AddressPart.City to FieldError.Required,
                AddressPart.District to FieldError.Required,
                AddressPart.State to FieldError.Required,
                AddressPart.PinCode to FieldError.InvalidFormat,
            ),
            Form20Validator.addressErrors(Address(pinCode = "12")),
        )
        assertTrue(Form20Validator.addressErrors(validAddress.copy(line2 = "")).isEmpty())
    }

    @Test
    fun `the scanner's chassis and engine checks match the form's`() {
        assertNull(Form20Validator.chassisError("MA1TA2B3C4D567890"))
        assertEquals(FieldError.WrongLength, Form20Validator.chassisError("MA1"))
        assertNull(Form20Validator.engineError("JF50E1234567"))
        assertEquals(FieldError.InvalidCharacters, Form20Validator.engineError("JF50-E"))
    }

    // One field at a time, as values read from documents are checked

    @Test
    fun `a single field is checked whether or not it applies`() {
        val electric = Form20(vehicle = VehicleDetails(fuelType = FuelType.Electric, cubicCapacity = "0"))
        assertEquals(FieldError.InvalidFormat, Form20Validator.fieldError(electric, Form20Field.CubicCapacity))
        assertNull(Form20Validator.fieldError(Form20(vehicle = VehicleDetails(chassisNumber = "me4jf50ekpt123456")), Form20Field.ChassisNumber))
        assertEquals(FieldError.InvalidCharacters, Form20Validator.fieldError(Form20(vehicle = VehicleDetails(chassisNumber = "ME4JF50EKPT12345O")), Form20Field.ChassisNumber))
        assertEquals(FieldError.Required, Form20Validator.fieldError(Form20(), Form20Field.FinancierName))
    }
}
