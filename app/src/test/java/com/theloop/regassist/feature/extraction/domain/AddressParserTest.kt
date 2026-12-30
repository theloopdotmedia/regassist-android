package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.feature.extraction.data.ExtractionDay
import com.theloop.regassist.feature.form.domain.Address
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressParserTest {

    private val parser = AddressParser(bundledConfig.extraction.states, ValueParsers(emptyList(), ExtractionDay))

    private fun parse(vararg lines: String) = parser.parse(lines.toList())

    @Test
    fun `a comma separated address fills the parts from the end, the PIN code last`() {
        val parsed = parse("Flat 12, Shivaji Nagar, Pune, Pune, Maharashtra - 411005")!!

        assertEquals(Address("Flat 12", "Shivaji Nagar", "Pune", "Pune", "Maharashtra", "411005"), parsed.address)
        assertTrue(parsed.hasPinCode)
    }

    @Test
    fun `the district is only taken when enough parts are left to tell it from the city`() {
        assertEquals(Address("Flat 12", "Shivaji Nagar", "Pune", "", "", "411005"), parse("Flat 12, Shivaji Nagar, Pune 411005")!!.address)
    }

    @Test
    fun `lines broken mid-phrase are joined when the address has commas`() {
        val parsed = parse("S/O: Suresh Kumar, Flat 12, Shivaji", "Nagar, Near Ganesh Temple, Pune City,", "Pune, Maharastra - 411 005")!!

        // The relation is left out, the state's OCR slip is put right and the PIN's space dropped.
        assertEquals(
            Address("Flat 12", "Shivaji Nagar, Near Ganesh Temple", "Pune City", "Pune", "Maharashtra", "411005"),
            parsed.address,
        )
    }

    @Test
    fun `without commas each line is a part`() {
        assertEquals(
            Address("Flat 12", "Shivaji Nagar", "Pune", "", "Maharashtra", "411005"),
            parse("Flat 12", "Shivaji Nagar", "Pune Maharashtra", "411005")!!.address,
        )
    }

    @Test
    fun `labelled Aadhaar parts go where they say`() {
        val parsed = parse(
            "C/O Suresh Kumar, Flat 12, Shivaji Nagar, VTC: Pune City, PO: Shivajinagar, Sub District: Pune City,",
            "District: Pune, State: Maharashtra, PIN Code: 411005",
        )!!

        assertEquals(
            Address("Flat 12", "Shivaji Nagar, Shivajinagar", "Pune City", "Pune", "Maharashtra", "411005"),
            parsed.address,
        )
    }

    @Test
    fun `text after the PIN code isn't part of the address`() {
        val parsed = parse("12 MG Road, Indiranagar, Bengaluru, Karnataka 560038 Date of Issue: 05/06/2019")!!

        assertEquals("560038", parsed.address.pinCode)
        assertEquals("Karnataka", parsed.address.state)
        assertEquals("Bengaluru", parsed.address.city)
    }

    @Test
    fun `an address with no PIN code has no certain end`() {
        val parsed = parse("Flat 12, Shivaji Nagar, Pune")!!

        assertFalse(parsed.hasPinCode)
        assertEquals("", parsed.address.pinCode)
    }

    @Test
    fun `nothing that reads as an address is null`() {
        assertNull(parse(" , - "))
    }
}
