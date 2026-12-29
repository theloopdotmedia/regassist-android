package com.theloop.regassist.feature.home.ui

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeFormattingTest {

    @Test
    fun `chassis shows only its last six characters, uppercased`() {
        assertEquals("567890", chassisTail("ma1ta2b3c4d567890"))
    }

    @Test
    fun `a short chassis is shown whole`() {
        assertEquals("AB12", chassisTail(" ab12 "))
    }

    @Test
    fun `a blank chassis has nothing to show`() {
        assertNull(chassisTail("  "))
    }

    private val today = LocalDate.of(2026, 12, 29)

    private fun label(at: LocalDateTime) =
        updatedLabel(at.toInstant(ZoneOffset.UTC).toEpochMilli(), today, ZoneOffset.UTC, Locale.UK)

    @Test
    fun `today shows the time`() {
        assertEquals("15:42", label(LocalDateTime.of(2026, 12, 29, 15, 42)))
    }

    @Test
    fun `earlier this year shows day and month`() {
        assertEquals("3 Mar", label(LocalDateTime.of(2026, 3, 3, 9, 0)))
    }

    @Test
    fun `a previous year shows the full date`() {
        assertEquals("28 Dec 2025", label(LocalDateTime.of(2025, 12, 28, 9, 0)))
    }
}
