package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ApplicationStatusTest {

    @Test
    fun `an application counts as submitted once it reaches the RTO`() {
        val submitted = ApplicationStatus.entries.filter { it.isSubmitted }
        assertEquals(
            listOf(ApplicationStatus.SubmittedToRto, ApplicationStatus.Registered, ApplicationStatus.Rejected),
            submitted,
        )
    }
}
