package com.theloop.regassist.feature.settings.domain

import com.theloop.regassist.feature.form.domain.Address
import com.theloop.regassist.feature.form.domain.FieldError
import com.theloop.regassist.feature.form.domain.validAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DealerProfileTest {

    private val complete = DealerProfile(name = "Sai Motors", address = validAddress)

    @Test
    fun `a complete profile has no errors`() {
        assertTrue(complete.errors().isEmpty())
        assertTrue(complete.copy(address = validAddress.copy(line2 = "")).errors().isEmpty())
    }

    @Test
    fun `a blank profile needs a name and every address part but the second line`() {
        assertEquals(
            mapOf(
                DealerField.Name to FieldError.Required,
                DealerField.Line1 to FieldError.Required,
                DealerField.City to FieldError.Required,
                DealerField.District to FieldError.Required,
                DealerField.State to FieldError.Required,
                DealerField.PinCode to FieldError.Required,
            ),
            DealerProfile().errors(),
        )
    }

    @Test
    fun `blank-looking values count as missing`() {
        assertEquals(FieldError.Required, complete.copy(name = "  ").errors()[DealerField.Name])
        assertEquals(FieldError.Required, complete.copy(address = validAddress.copy(city = " ")).errors()[DealerField.City])
    }

    @Test
    fun `pin code must be 6 digits`() {
        assertEquals(
            mapOf(DealerField.PinCode to FieldError.InvalidFormat),
            complete.copy(address = validAddress.copy(pinCode = "41100")).errors(),
        )
    }

    @Test
    fun `trimming tidies the name and every address part`() {
        val messy = DealerProfile(" Sai Motors ", Address(" 12 MG Road ", "", " Pune", "Pune ", " Maharashtra ", " 411001 "))
        assertEquals(DealerProfile("Sai Motors", validAddress.copy(line2 = "")), messy.trimmed())
    }
}
