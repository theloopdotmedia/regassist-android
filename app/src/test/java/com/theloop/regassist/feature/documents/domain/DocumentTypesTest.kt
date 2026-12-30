package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DocumentRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentTypesTest {

    private val rules = listOf(
        DocumentRule("Invoice", "Tax invoice", required = true),
        DocumentRule(
            "AddressProof", "Proof of address", required = true,
            subtypes = listOf("Aadhaar", "VoterId"), subtypeLabels = mapOf("VoterId" to "Voter ID"),
        ),
    )

    @Test
    fun `options list each type, and each subtype in place of its type`() {
        assertEquals(
            listOf(
                TypeOption("Invoice", "Tax invoice"),
                TypeOption("AddressProof:Aadhaar", "Proof of address · Aadhaar"),
                TypeOption("AddressProof:VoterId", "Proof of address · Voter ID"),
            ),
            typeOptions(rules),
        )
    }

    @Test
    fun `labels come from the config`() {
        assertEquals("Tax invoice", typeLabel(rules, "Invoice"))
        assertEquals("Proof of address · Voter ID", typeLabel(rules, "AddressProof:VoterId"))
    }

    @Test
    fun `nothing detected or Other has no label`() {
        assertNull(typeLabel(rules, null))
        assertNull(typeLabel(rules, DocumentTypes.OTHER))
    }

    @Test
    fun `a type the config no longer has is shown as stored`() {
        assertEquals("Photo", typeLabel(rules, "Photo"))
    }

    @Test
    fun `a subtype counts towards its type`() {
        assertEquals("AddressProof", DocumentTypes.ruleType("AddressProof:Aadhaar"))
        assertEquals("Invoice", DocumentTypes.ruleType("Invoice"))
    }
}
