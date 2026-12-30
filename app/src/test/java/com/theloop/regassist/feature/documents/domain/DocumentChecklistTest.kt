package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DocumentRule
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentChecklistTest {

    private val rules = listOf(
        DocumentRule("Invoice", "Tax invoice", required = true),
        DocumentRule("Photo", "Owner photo", required = false),
        DocumentRule("AddressProof", "Proof of address", required = true, subtypes = listOf("Aadhaar", "Passport")),
    )

    @Test
    fun `lists only required documents, in config order, none ticked before detection`() {
        assertEquals(
            listOf(
                ChecklistItem("Invoice", "Tax invoice", isPresent = false),
                ChecklistItem("AddressProof", "Proof of address", isPresent = false),
            ),
            documentChecklist(rules, listOf(null, null)),
        )
    }

    @Test
    fun `a document of the type ticks it`() {
        val checklist = documentChecklist(rules, listOf("Invoice"))

        assertEquals(listOf(true, false), checklist.map { it.isPresent })
    }

    @Test
    fun `a subtype ticks its document`() {
        val checklist = documentChecklist(rules, listOf("AddressProof:Passport"))

        assertEquals(listOf(false, true), checklist.map { it.isPresent })
    }

    @Test
    fun `an unrecognised document ticks nothing`() {
        val checklist = documentChecklist(rules, listOf(DocumentTypes.OTHER))

        assertEquals(listOf(false, false), checklist.map { it.isPresent })
    }
}
