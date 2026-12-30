package com.theloop.regassist.feature.documents.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AadhaarMaskingTest {

    @Test
    fun `an Aadhaar number is masked to its last four digits`() {
        val masked = AadhaarMasking.mask("Aadhaar No: 2345 6789 0127")

        assertEquals("Aadhaar No: XXXX XXXX 0127", masked.text)
        assertEquals("XXXX XXXX 0127", masked.maskedIdNumber)
    }

    @Test
    fun `an Aadhaar number without spaces is masked`() {
        assertEquals("No. XXXX XXXX 0127.", AadhaarMasking.mask("No. 234567890127.").text)
    }

    @Test
    fun `a VID is masked to its last four digits`() {
        val masked = AadhaarMasking.mask("VID : 9176 5432 1098 7660")

        assertEquals("VID : XXXX XXXX XXXX 7660", masked.text)
        assertEquals("XXXX XXXX XXXX 7660", masked.maskedIdNumber)
    }

    @Test
    fun `every number is masked, and the Aadhaar number is the one kept`() {
        val masked = AadhaarMasking.mask("VID 9176543210987660\n2345 6789 0127\nagain 234567890127")

        assertEquals("VID XXXX XXXX XXXX 7660\nXXXX XXXX 0127\nagain XXXX XXXX 0127", masked.text)
        assertEquals("XXXX XXXX 0127", masked.maskedIdNumber)
    }

    @Test
    fun `numbers failing the checksum are left alone`() {
        val text = "Invoice 2345 6789 0128, account 987654321098"

        assertEquals(MaskedText(text, null), AadhaarMasking.mask(text))
    }

    @Test
    fun `a valid number starting with 0 or 1 isn't an Aadhaar number`() {
        assertTrue(Verhoeff.isValid("123456789017"))

        assertEquals("Ref 1234 5678 9017", AadhaarMasking.mask("Ref 1234 5678 9017").text)
    }

    @Test
    fun `digits inside a longer number are left alone`() {
        val text = "Order 92345678901270"

        assertEquals(text, AadhaarMasking.mask(text).text)
    }

    @Test
    fun `phone numbers and short numbers are left alone`() {
        val text = "Mobile +91 98765 43210, PIN 411005"

        assertEquals(MaskedText(text, null), AadhaarMasking.mask(text))
    }

    @Test
    fun `no number, nothing masked`() {
        assertNull(AadhaarMasking.mask("").maskedIdNumber)
    }

    @Test
    fun `the Verhoeff check accepts valid numbers and rejects any single changed digit`() {
        assertTrue(Verhoeff.isValid("2363"))
        assertTrue(Verhoeff.isValid("234567890127"))
        assertTrue(Verhoeff.isValid("9176543210987660"))
        "234567890127".indices.forEach { i ->
            val changed = StringBuilder("234567890127").apply { set(i, if (get(i) == '9') '0' else get(i) + 1) }
            assertFalse(changed.toString(), Verhoeff.isValid(changed.toString()))
        }
    }

    @Test
    fun `the Verhoeff check rejects what isn't digits`() {
        assertFalse(Verhoeff.isValid(""))
        assertFalse(Verhoeff.isValid("2345 6789 0127"))
    }
}
