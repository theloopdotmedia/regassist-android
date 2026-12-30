package com.theloop.regassist.feature.documents.domain

import com.theloop.regassist.core.config.DetectionRule
import com.theloop.regassist.core.config.DocumentRule
import com.theloop.regassist.core.config.bundledConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentClassifierTest {

    private val classifier = DocumentClassifier(bundledConfig.detection, bundledConfig.documents)

    private fun assertDetected(type: String, text: String) {
        assertEquals(Classification(type, DetectionConfidence.High), classifier.classify(text))
    }

    @Test
    fun `a dealer's tax invoice`() = assertDetected("Invoice", OcrSamples.INVOICE)

    @Test
    fun `a Form 21 sale certificate`() = assertDetected("SaleCertificate", OcrSamples.FORM_21)

    @Test
    fun `a Form 22 roadworthiness certificate`() = assertDetected("Roadworthiness", OcrSamples.FORM_22)

    @Test
    fun `an insurance certificate`() = assertDetected("Insurance", OcrSamples.INSURANCE)

    @Test
    fun `an Aadhaar card is proof of address`() = assertDetected("AddressProof:Aadhaar", OcrSamples.AADHAAR)

    @Test
    fun `a voter ID is proof of address`() = assertDetected("AddressProof:VoterId", OcrSamples.VOTER_ID)

    @Test
    fun `a passport is proof of address`() = assertDetected("AddressProof:Passport", OcrSamples.PASSPORT)

    @Test
    fun `a driving licence is proof of address`() = assertDetected("AddressProof:DrivingLicence", OcrSamples.DRIVING_LICENCE)

    @Test
    fun `an electricity bill is proof of address`() = assertDetected("AddressProof:UtilityBill", OcrSamples.ELECTRICITY_BILL)

    @Test
    fun `an unrelated document isn't recognised`() {
        assertEquals(Classification(DocumentTypes.OTHER, null), classifier.classify(OcrSamples.RESTAURANT_BILL))
    }

    @Test
    fun `no text isn't recognised`() {
        assertEquals(Classification(DocumentTypes.OTHER, null), classifier.classify(""))
    }

    private val rules = mapOf(
        "Alpha" to DetectionRule(keywords = listOf("alpha one", "alpha two", "shared"), minMatches = 2),
        "Beta" to DetectionRule(keywords = listOf("beta", "shared"), patterns = listOf("\\bB\\d{3}\\b"), minMatches = 2),
    )
    private val synthetic = DocumentClassifier(rules, listOf(DocumentRule("Alpha", "Alpha", required = true)))

    @Test
    fun `exactly minMatches clues is medium confidence, one more is high`() {
        assertEquals(Classification("Alpha", DetectionConfidence.Medium), synthetic.classify("alpha one, alpha two"))
        assertEquals(Classification("Alpha", DetectionConfidence.High), synthetic.classify("alpha one, alpha two, shared"))
    }

    @Test
    fun `fewer clues than minMatches isn't recognised`() {
        assertEquals(DocumentTypes.OTHER, synthetic.classify("alpha one").type)
    }

    @Test
    fun `the type with the most clues wins`() {
        assertEquals("Beta", synthetic.classify("alpha one, shared, beta B123").type)
    }

    @Test
    fun `a tie isn't recognised`() {
        assertEquals(Classification(DocumentTypes.OTHER, null), synthetic.classify("alpha one, shared, beta"))
    }

    @Test
    fun `case and line breaks don't matter`() {
        assertEquals("Alpha", synthetic.classify("ALPHA\n  ONE\tAlpha Two").type)
    }

    @Test
    fun `patterns written in upper case match any case, each counting once`() {
        assertEquals(Classification("Beta", DetectionConfidence.Medium), synthetic.classify("BETA b123 B456"))
    }
}
