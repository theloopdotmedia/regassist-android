package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScanMatchTest {

    private fun chassis(vararg lines: String) = bestScanMatch(Form20Field.ChassisNumber, lines.toList())
    private fun engine(vararg lines: String) = bestScanMatch(Form20Field.EngineOrMotorNumber, lines.toList())

    // Chassis

    @Test
    fun `finds a VIN next to its label`() {
        assertEquals("MA1TA2B3C4D567890", chassis("VIN: MA1TA2B3C4D567890"))
    }

    @Test
    fun `joins a VIN printed in groups`() {
        assertEquals("MA1TA2B3C4D567890", chassis("MA1 TA2B3C 4D567890"))
    }

    @Test
    fun `uppercases lowercase reads`() {
        assertEquals("MA1TA2B3C4D567890", chassis("ma1ta2b3c4d567890"))
    }

    @Test
    fun `reads I, O and Q as the digits they're mistaken for`() {
        assertEquals("MA1TA2B3C4D567890", chassis("MAITA2B3C4D56789O"))
    }

    @Test
    fun `prefers the read needing the fewest corrections`() {
        assertEquals("ME4JF50A1KT123456", chassis("MAITA2B3C4D56789O", "ME4JF50A1KT123456"))
    }

    @Test
    fun `ignores text that is not 17 characters`() {
        assertNull(chassis("MA1TA2B3C4D56789", "HONDA ACTIVA 6G"))
    }

    @Test
    fun `does not join a VIN split across two lines`() {
        // Joining lines would invent VINs out of unrelated text.
        assertNull(chassis("MA1TA2B3C", "4D567890"))
    }

    // Engine

    @Test
    fun `finds an engine number next to its label`() {
        assertEquals("JF50E1234567", engine("ENGINE NO. JF50E1234567"))
    }

    @Test
    fun `ignores words, plain numbers and short model codes`() {
        assertNull(engine("HONDA BS6 125CC", "2026 12345678"))
    }

    @Test
    fun `prefers the longest candidate`() {
        assertEquals("JF50E1234567", engine("JF50E1", "JF50E1234567"))
    }

    @Test
    fun `does not take the chassis number as the engine number`() {
        assertEquals("JF50E1234567", engine("MA1TA2B3C4D567890", "JF50E1234567"))
    }

    @Test(expected = IllegalStateException::class)
    fun `only chassis and engine numbers can be scanned`() {
        bestScanMatch(Form20Field.FullName, listOf("Ravi"))
    }
}
