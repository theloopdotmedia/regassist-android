package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.extraction.data.ExtractionDay
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FuelType
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.VehicleClass
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueParsersTest {

    private val parsers = ValueParsers(
        insurers = listOf("ICICI Lombard General Insurance Co. Ltd.", "The New India Assurance Co. Ltd."),
        today = ExtractionDay,
    )

    private fun parse(field: Form20Field, text: String) = parsers.parse(field, text)

    @Test
    fun `a VIN is read as printed, in groups or not`() {
        assertEquals("ME4JF50EKPT123456", parse(Form20Field.ChassisNumber, "ME4JF50EKPT123456"))
        assertEquals("ME4JF50EKPT123456", parse(Form20Field.ChassisNumber, "ME4 JF50E KPT123456"))
        assertEquals("ME4JF50EKPT123456", parse(Form20Field.ChassisNumber, "me4jf50ekpt123456."))
    }

    @Test
    fun `O and I in a VIN are read as 0 and 1, since a VIN can't have them`() {
        assertEquals("MD626AG10P2K12345", parse(Form20Field.ChassisNumber, "MD626AG1OP2K12345"))
        assertEquals("ME4JF50EKPT123456", parse(Form20Field.ChassisNumber, "ME4JF5OEKPTI23456"))
    }

    @Test
    fun `a VIN of the wrong length isn't fixed into one`() {
        assertNull(parse(Form20Field.ChassisNumber, "ME4JF5OEKPT12345"))
        assertNull(parse(Form20Field.ChassisNumber, "ME4JF50EKPT1234567"))
    }

    @Test
    fun `an engine number is the longest token with letters and digits, never the VIN`() {
        assertEquals("JF50ET1234567", parse(Form20Field.EngineOrMotorNumber, "JF50ET1234567 BS6"))
        assertNull(parse(Form20Field.EngineOrMotorNumber, "ME4JF50EKPT123456"))
        assertNull(parse(Form20Field.EngineOrMotorNumber, "Petrol"))
    }

    @Test
    fun `a PIN code is six digits, spaced or not, never part of a longer number`() {
        assertEquals("411005", parse(Form20Field.PermanentPinCode, "Pune - 411005"))
        assertEquals("411005", parse(Form20Field.PermanentPinCode, "PIN 411 005"))
        assertNull(parse(Form20Field.PermanentPinCode, "Consumer No 170012345678"))
    }

    @Test
    fun `a mobile number is ten digits starting 6 to 9, with or without +91`() {
        assertEquals("9822012345", parse(Form20Field.Mobile, "+91 98220 12345"))
        assertEquals("9822012345", parse(Form20Field.Mobile, "09822012345"))
        assertEquals("6123456789", parse(Form20Field.Mobile, "6123456789"))
        assertNull(parse(Form20Field.Mobile, "5822012345"))
        assertNull(parse(Form20Field.Mobile, "98220 1234"))
    }

    @Test
    fun `a PAN is five letters, four digits and a letter`() {
        assertEquals("ABCDE1234F", parse(Form20Field.Pan, "PAN: abcde1234f"))
        assertNull(parse(Form20Field.Pan, "ABCD1234F"))
    }

    @Test
    fun `dates are read day first, with numbers or a month name`() {
        val date = LocalDate.of(2026, 12, 28).toString()
        assertEquals(date, parse(Form20Field.InvoiceDate, "28/12/2026"))
        assertEquals(date, parse(Form20Field.InvoiceDate, "28-12-2026"))
        assertEquals(date, parse(Form20Field.InvoiceDate, "28 Dec 2026"))
        assertEquals(date, parse(Form20Field.InvoiceDate, "28-DEC-2026"))
        assertEquals(date, parse(Form20Field.InvoiceDate, "28 December, 2026"))
        assertNull(parse(Form20Field.InvoiceDate, "31/02/2026"))
        assertNull(parse(Form20Field.InvoiceDate, "Sold"))
    }

    @Test
    fun `an insurance period starts on its first date and ends on its second`() {
        val period = "From 00:00 hrs of 28/12/2026 to Midnight of 27/12/2027, 28/12/2026 to 27/12/2031 (TP)"
        assertEquals("2026-12-28", parse(Form20Field.InsuranceValidFrom, period))
        assertEquals("2027-12-27", parse(Form20Field.InsuranceValidTo, period))
        assertEquals("2027-12-27", parse(Form20Field.InsuranceValidTo, "27/12/2027"))
    }

    @Test
    fun `the month of manufacture is MM slash YYYY however it's printed`() {
        assertEquals("11/2026", parse(Form20Field.MonthYearOfManufacture, "11/2026"))
        assertEquals("01/2027", parse(Form20Field.MonthYearOfManufacture, "1-2027"))
        assertEquals("11/2026", parse(Form20Field.MonthYearOfManufacture, "NOV-2026"))
        assertEquals("11/2026", parse(Form20Field.MonthYearOfManufacture, "November 26"))
        assertNull(parse(Form20Field.MonthYearOfManufacture, "13/2026"))
    }

    @Test
    fun `amounts drop the currency and Indian digit grouping`() {
        assertEquals("105000.50", parse(Form20Field.FeePaid, "Rs. 1,05,000.50"))
        assertEquals("109.51", parse(Form20Field.CubicCapacity, "109.51 cc"))
        assertEquals("106", parse(Form20Field.UnladenWeight, "106 kg"))
        assertEquals("2", parse(Form20Field.SeatingCapacity, "2 (including driver)"))
    }

    @Test
    fun `a name stops at a comma or a relation and drops a title`() {
        assertEquals("RAVI KUMAR", parse(Form20Field.FullName, "RAVI KUMAR, Flat 12, Shivaji Nagar"))
        assertEquals("Anil Deshmukh", parse(Form20Field.FullName, "Mr. Anil  Deshmukh"))
        assertEquals("Sunita Patil", parse(Form20Field.FullName, "Smt Sunita Patil W/O Rajesh Patil"))
    }

    @Test
    fun `a year of birth gives the age it makes this year`() {
        assertEquals("37", parse(Form20Field.Age, "Year of Birth: 1990"))
        assertEquals("34", parse(Form20Field.Age, "34 years"))
    }

    @Test
    fun `a relation is read only when one is named`() {
        assertEquals(RelationType.SonOf.name, parse(Form20Field.RelationType, "S/O"))
        assertEquals(RelationType.WifeOf.name, parse(Form20Field.RelationType, "w / o"))
        assertEquals(RelationType.WifeOf.name, parse(Form20Field.RelationType, "husband's name"))
        assertEquals(RelationType.DaughterOf.name, parse(Form20Field.RelationType, "daughter of"))
        assertNull(parse(Form20Field.RelationType, "son/wife/daughter of"))
        assertNull(parse(Form20Field.RelationType, "father's name"))
    }

    @Test
    fun `options are read from their wording, and not when it names several`() {
        assertEquals(VehicleClass.MotorcycleWithGear.name, parse(Form20Field.VehicleClass, "MCWG"))
        assertEquals(VehicleClass.MotorcycleWithoutGear.name, parse(Form20Field.VehicleClass, "Motor cycle without gear"))
        assertNull(parse(Form20Field.VehicleClass, "Motor Cycle / Scooter"))
        assertEquals(FuelType.Electric.name, parse(Form20Field.FuelType, "Battery operated"))
        assertEquals(FinanceType.Hypothecation.name, parse(Form20Field.FinanceType, "hypothecated to"))
        assertNull(parse(Form20Field.FinanceType, "hire purchase/lease/hypothecation with"))
    }

    @Test
    fun `an insurer is matched against the list, whatever its suffix or case`() {
        assertEquals(
            "ICICI Lombard General Insurance Co. Ltd.",
            parse(Form20Field.InsuranceCompany, "ICICI LOMBARD GENERAL INSURANCE COMPANY LIMITED"),
        )
        assertEquals("The New India Assurance Co. Ltd.", parsers.find(Form20Field.InsuranceCompany, "New India Assurance"))
        assertNull(parsers.find(Form20Field.InsuranceCompany, "Suraksha General Insurance Co. Ltd."))
    }

    @Test
    fun `values are checked with the form's validator`() {
        assertTrue(parsers.isValid(Form20Field.DateOfBirth, "1990-08-15"))
        assertFalse(parsers.isValid(Form20Field.DateOfBirth, "2027-08-15"))
        assertTrue(parsers.isValid(Form20Field.InsuranceValidTo, "2031-12-27"))
        assertFalse(parsers.isValid(Form20Field.FullName, "R4VI"))
        assertFalse(parsers.isValid(Form20Field.MonthYearOfManufacture, "02/2027"))
        assertFalse(parsers.isValid(Form20Field.VehicleClass, "Scooter"))
    }
}
