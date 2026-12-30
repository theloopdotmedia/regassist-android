package com.theloop.regassist.feature.extraction.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelFinderTest {

    private fun values(text: String, labels: List<String>, all: List<String> = labels) =
        LabelFinder(text.lines(), all).find(labels).map { it.value }

    @Test
    fun `a value follows its label after a colon, a dash, or nothing`() {
        assertEquals(listOf("ME4JF50EKPT123456"), values("Chassis No: ME4JF50EKPT123456", listOf("chassis no")))
        assertEquals(listOf("ME4JF50EKPT123456"), values("CHASSIS NO.- ME4JF50EKPT123456", listOf("chassis no")))
        assertEquals(listOf("ME4JF50EKPT123456"), values("Chassis No ME4JF50EKPT123456", listOf("chassis no")))
        assertEquals(listOf("ME4JF50EKPT123456"), values("ChassisNo:ME4JF50EKPT123456", listOf("chassis no")))
    }

    @Test
    fun `with nothing after the label, the value is on the next line`() {
        assertEquals(listOf("SKA-1187"), values("Invoice No.\nSKA-1187", listOf("invoice no")))
    }

    @Test
    fun `the next line isn't a value when it's another label`() {
        assertEquals(listOf(""), values("Invoice No.\nInvoice Date: 02/01/2027", listOf("invoice no"), listOf("invoice no", "invoice date")))
    }

    @Test
    fun `a value ends where the next label starts`() {
        val line = "Chassis No: ME4JF50EKPT123456   Engine No: JF50ET1234567"
        val all = listOf("chassis no", "engine no")
        assertEquals(listOf("ME4JF50EKPT123456"), values(line, listOf("chassis no"), all))
        assertEquals(listOf("JF50ET1234567"), values(line, listOf("engine no"), all))
    }

    @Test
    fun `a label inside a longer one isn't found`() {
        val text = "Elector's Name: RAVI KUMAR\nFather's Name: SURESH KUMAR\nCustomer Name: ANIL"
        assertTrue(values(text, listOf("name")).isEmpty())
        assertEquals(listOf("SURESH KUMAR"), values(text, listOf("father's name")))
    }

    @Test
    fun `a label after a number or a value is found`() {
        assertEquals(listOf("JF50ET1234567"), values("4. Engine number: JF50ET1234567", listOf("engine number")))
        assertEquals(listOf("28/12/2026"), values("Invoice No: SGM/2026/04512    Invoice Date: 28/12/2026", listOf("invoice date")))
    }

    @Test
    fun `labels are found in their order, then the lines'`() {
        val text = "Name: RAVI KUMAR\nBuyer: ANIL"
        assertEquals(listOf("ANIL", "RAVI KUMAR"), values(text, listOf("buyer", "name")))
    }

    @Test
    fun `a block runs on over lines until it has its end`() {
        val lines = listOf("Address:", "S/O Suresh Kumar, Flat 12", "Shivaji Nagar, Pune", "Maharashtra 411005", "DOB: 15/08/1990")
        val finder = LabelFinder(lines, listOf("address", "s/o", "dob"))
        val hit = finder.find(listOf("address")).single()

        val block = finder.block(hit, maxLines = 5) { Regex("\\d{6}").containsMatchIn(it) }

        assertEquals(listOf("S/O Suresh Kumar, Flat 12", "Shivaji Nagar, Pune", "Maharashtra 411005"), block)
    }
}
