package com.theloop.regassist.feature.form.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FormStatusTest {

    @Test
    fun `a form with errors is a draft`() {
        assertEquals(FormStatus.Draft, Form20().status(submitted = false))
    }

    @Test
    fun `a valid form is ready`() {
        assertEquals(FormStatus.Ready, validForm.status(submitted = false))
    }

    @Test
    fun `a submitted form stays submitted`() {
        assertEquals(FormStatus.Submitted, validForm.status(submitted = true))
    }
}
