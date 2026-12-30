package com.theloop.regassist.feature.home.ui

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
}
