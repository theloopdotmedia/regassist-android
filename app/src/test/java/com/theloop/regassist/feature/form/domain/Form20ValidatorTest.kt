package com.theloop.regassist.feature.form.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Form20ValidatorTest {

    private val valid = Form20(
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

    private fun errorFor(form: Form20, field: Form20Field) = Form20Validator.validate(form)[field]

    private fun owner(f: OwnerDetails.() -> OwnerDetails) = valid.copy(owner = valid.owner.f())
    private fun vehicle(f: VehicleDetails.() -> VehicleDetails) = valid.copy(vehicle = valid.vehicle.f())
    private fun finance(f: FinanceDetails.() -> FinanceDetails) = valid.copy(finance = valid.finance.f())
    private fun insurance(f: InsuranceDetails.() -> InsuranceDetails) =
        valid.copy(insurance = valid.insurance.f())

    @Test
    fun `valid form has no errors`() {
        assertTrue(Form20Validator.validate(valid).isEmpty())
    }

    @Test
    fun `empty form reports every required field`() {
        val errors = Form20Validator.validate(Form20())
        val expected = Form20Field.entries.toSet() - Form20Field.FinancierName
        assertEquals(expected, errors.keys)
        assertTrue(errors.values.all { it == FieldError.Required })
    }

    // Maker, model, variant

    @Test
    fun `maker, model and variant are accepted when picked`() {
        listOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant).forEach {
            assertNull(it.name, errorFor(valid, it))
        }
    }

    @Test
    fun `maker is required`() {
        assertEquals(FieldError.Required, errorFor(vehicle { copy(maker = " ") }, Form20Field.Maker))
    }

    @Test
    fun `model is required`() {
        assertEquals(FieldError.Required, errorFor(vehicle { copy(model = "") }, Form20Field.Model))
    }

    @Test
    fun `variant is required`() {
        assertEquals(FieldError.Required, errorFor(vehicle { copy(variant = "") }, Form20Field.Variant))
    }

    // Fuel and body type

    @Test
    fun `fuel and body type are accepted when set`() {
        assertNull(errorFor(valid, Form20Field.FuelType))
        assertNull(errorFor(valid, Form20Field.BodyType))
    }

    @Test
    fun `fuel type is required`() {
        assertEquals(FieldError.Required, errorFor(vehicle { copy(fuelType = null) }, Form20Field.FuelType))
    }

    @Test
    fun `body type is required`() {
        assertEquals(FieldError.Required, errorFor(vehicle { copy(bodyType = null) }, Form20Field.BodyType))
    }

    // Cubic capacity

    @Test
    fun `cubic capacity accepts whole numbers and up to 2 decimals`() {
        listOf("97.2", "109.51", "349", " 125 ").forEach { value ->
            assertNull(value, errorFor(vehicle { copy(cubicCapacity = value) }, Form20Field.CubicCapacity))
        }
    }

    @Test
    fun `cubic capacity is required for petrol vehicles`() {
        val form = vehicle { copy(cubicCapacity = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.CubicCapacity))
    }

    @Test
    fun `cubic capacity is not required for electric vehicles`() {
        val form = vehicle { copy(fuelType = FuelType.Electric, cubicCapacity = "") }
        assertNull(errorFor(form, Form20Field.CubicCapacity))
    }

    @Test
    fun `cubic capacity that is zero, malformed or too precise is rejected`() {
        listOf("0", "0.0", "1.234", "1.", ".5", "abc", "-100").forEach { value ->
            val form = vehicle { copy(cubicCapacity = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.CubicCapacity))
        }
    }

    // Seating capacity and unladen weight

    @Test
    fun `seating capacity accepts a whole number above 0`() {
        assertNull(errorFor(vehicle { copy(seatingCapacity = "1") }, Form20Field.SeatingCapacity))
    }

    @Test
    fun `seating capacity is required`() {
        val form = vehicle { copy(seatingCapacity = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.SeatingCapacity))
    }

    @Test
    fun `seating capacity that is zero, decimal or not a number is rejected`() {
        listOf("0", "02", "1.5", "two").forEach { value ->
            val form = vehicle { copy(seatingCapacity = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.SeatingCapacity))
        }
    }

    @Test
    fun `unladen weight accepts a whole number above 0`() {
        assertNull(errorFor(vehicle { copy(unladenWeight = "195") }, Form20Field.UnladenWeight))
    }

    @Test
    fun `unladen weight is required`() {
        val form = vehicle { copy(unladenWeight = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.UnladenWeight))
    }

    @Test
    fun `unladen weight that is zero, decimal or not a number is rejected`() {
        listOf("0", "106.5", "106kg").forEach { value ->
            val form = vehicle { copy(unladenWeight = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.UnladenWeight))
        }
    }

    // Chassis / VIN

    @Test
    fun `chassis accepts 17 valid characters`() {
        assertNull(errorFor(valid, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis is normalized before validation`() {
        val form = vehicle { copy(chassisNumber = "  ma1ta2b3c4d567890 ") }
        assertNull(errorFor(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis is required`() {
        val form = vehicle { copy(chassisNumber = "   ") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis shorter than 17 is rejected`() {
        val form = vehicle { copy(chassisNumber = "MA1TA2B3C4D56789") }
        assertEquals(FieldError.WrongLength, errorFor(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis longer than 17 is rejected`() {
        val form = vehicle { copy(chassisNumber = "MA1TA2B3C4D5678901") }
        assertEquals(FieldError.WrongLength, errorFor(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis with I, O or Q is rejected`() {
        listOf("I", "O", "Q").forEach { letter ->
            val form = vehicle { copy(chassisNumber = "MA1TA2B3C4D56789$letter") }
            assertEquals(letter, FieldError.InvalidCharacters, errorFor(form, Form20Field.ChassisNumber))
        }
    }

    @Test
    fun `chassis with lowercase i, o or q is rejected after uppercasing`() {
        val form = vehicle { copy(chassisNumber = "ma1ta2b3c4d56789o") }
        assertEquals(FieldError.InvalidCharacters, errorFor(form, Form20Field.ChassisNumber))
    }

    @Test
    fun `chassis with symbols is rejected`() {
        val form = vehicle { copy(chassisNumber = "MA1TA2B3C4D5678-0") }
        assertEquals(FieldError.InvalidCharacters, errorFor(form, Form20Field.ChassisNumber))
    }

    // Engine number

    @Test
    fun `engine number accepts letters and digits`() {
        assertNull(errorFor(valid, Form20Field.EngineNumber))
    }

    @Test
    fun `engine number is normalized before validation`() {
        val form = vehicle { copy(engineNumber = " jf50e1234567 ") }
        assertNull(errorFor(form, Form20Field.EngineNumber))
    }

    @Test
    fun `engine number is required`() {
        val form = vehicle { copy(engineNumber = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.EngineNumber))
    }

    @Test
    fun `engine number with symbols or spaces is rejected`() {
        listOf("JF50-E1234", "JF50 E1234", "JF50/E1234").forEach { value ->
            val form = vehicle { copy(engineNumber = value) }
            assertEquals(value, FieldError.InvalidCharacters, errorFor(form, Form20Field.EngineNumber))
        }
    }

    // Owner name

    @Test
    fun `owner name accepts letters, spaces and dots`() {
        listOf("Ravi Kumar", "R. K. Sharma", "Anita").forEach { value ->
            assertNull(value, errorFor(owner { copy(name = value) }, Form20Field.OwnerName))
        }
    }

    @Test
    fun `owner name is required`() {
        val form = owner { copy(name = "  ") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.OwnerName))
    }

    @Test
    fun `owner name with digits or symbols is rejected`() {
        listOf("Ravi2", "Ravi-Kumar", "Ravi@Kumar").forEach { value ->
            val form = owner { copy(name = value) }
            assertEquals(value, FieldError.InvalidCharacters, errorFor(form, Form20Field.OwnerName))
        }
    }

    @Test
    fun `owner name must start with a letter`() {
        listOf("...", ". Ravi").forEach { value ->
            val form = owner { copy(name = value) }
            assertEquals(value, FieldError.InvalidCharacters, errorFor(form, Form20Field.OwnerName))
        }
    }

    // Mobile

    @Test
    fun `mobile accepts 10 digits starting with 6 to 9`() {
        listOf("6000000000", "7123456789", "8123456789", "9876543210").forEach { value ->
            assertNull(value, errorFor(owner { copy(mobile = value) }, Form20Field.Mobile))
        }
    }

    @Test
    fun `mobile is required`() {
        val form = owner { copy(mobile = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.Mobile))
    }

    @Test
    fun `mobile starting with 0 to 5 is rejected`() {
        listOf("0123456789", "5123456789").forEach { value ->
            val form = owner { copy(mobile = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.Mobile))
        }
    }

    @Test
    fun `mobile with wrong length or non-digits is rejected`() {
        listOf("987654321", "98765432100", "98765 43210", "+919876543210").forEach { value ->
            val form = owner { copy(mobile = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.Mobile))
        }
    }

    // PIN code

    @Test
    fun `pin code accepts 6 digits`() {
        assertNull(errorFor(valid, Form20Field.PinCode))
    }

    @Test
    fun `pin code is required`() {
        val form = owner { copy(pinCode = "") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.PinCode))
    }

    @Test
    fun `pin code with wrong length or non-digits is rejected`() {
        listOf("41100", "4110012", "4110A1", "411 001").forEach { value ->
            val form = owner { copy(pinCode = value) }
            assertEquals(value, FieldError.InvalidFormat, errorFor(form, Form20Field.PinCode))
        }
    }

    // Financier

    @Test
    fun `financier is required when hypothecated`() {
        val form = finance { copy(isHypothecated = true, financierName = " ") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.FinancierName))
    }

    @Test
    fun `financier is accepted when hypothecated and named`() {
        assertNull(errorFor(valid, Form20Field.FinancierName))
    }

    @Test
    fun `financier is not required when not hypothecated`() {
        val form = finance { copy(isHypothecated = false, financierName = "") }
        assertNull(errorFor(form, Form20Field.FinancierName))
    }

    // Insurance

    @Test
    fun `insurance policy number and validity are accepted when present`() {
        assertNull(errorFor(valid, Form20Field.InsurancePolicyNumber))
        assertNull(errorFor(valid, Form20Field.InsuranceValidity))
    }

    @Test
    fun `insurance policy number is required`() {
        val form = insurance { copy(policyNumber = "  ") }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.InsurancePolicyNumber))
    }

    @Test
    fun `insurance validity is required`() {
        val form = insurance { copy(validUntil = null) }
        assertEquals(FieldError.Required, errorFor(form, Form20Field.InsuranceValidity))
    }
}
