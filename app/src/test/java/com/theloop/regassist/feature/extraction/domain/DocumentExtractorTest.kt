package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.core.config.bundledConfig
import com.theloop.regassist.feature.documents.domain.OcrSamples
import com.theloop.regassist.feature.extraction.data.ExtractionDay
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.High
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.Low
import com.theloop.regassist.feature.extraction.domain.ExtractionConfidence.Medium
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.RelationType
import com.theloop.regassist.feature.form.domain.VehicleClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Extraction with the bundled config's rules, from text as ML Kit reads it. */
class DocumentExtractorTest {

    private val extractor = DocumentExtractor(bundledConfig.extraction, bundledConfig.catalog, ExtractionDay)

    private fun extract(type: String, text: String, using: DocumentExtractor = extractor): Map<Form20Field, Pair<String, ExtractionConfidence>> {
        val values = using.extract(DOCUMENT_ID, type, text)
        assertTrue(values.all { it.documentId == DOCUMENT_ID })
        assertEquals("One value per field", values.size, values.map { it.field }.toSet().size)
        return values.associate { it.field to (it.value to it.confidence) }
    }

    @Test
    fun `an invoice gives the buyer, invoice, vehicle and its catalog specs`() {
        val found = extract("Invoice", OcrSamples.INVOICE)

        assertEquals("RAVI KUMAR" to High, found[Form20Field.FullName])
        assertEquals("SGM/2026/04512" to Medium, found[Form20Field.InvoiceNumber])
        assertEquals("2026-12-28" to High, found[Form20Field.InvoiceDate])
        assertEquals("ME4JF50EKPT123456" to High, found[Form20Field.ChassisNumber])
        assertEquals("JF50ET1234567" to High, found[Form20Field.EngineOrMotorNumber])
        // The model is only in the item lines, so it's found without a label.
        assertEquals("Honda" to Medium, found[Form20Field.Maker])
        assertEquals("Activa 6G" to Medium, found[Form20Field.Model])
        assertEquals("DLX" to Medium, found[Form20Field.Variant])
        assertEquals("109.51" to Medium, found[Form20Field.CubicCapacity])
        assertEquals(VehicleClass.MotorcycleWithoutGear.name to Medium, found[Form20Field.VehicleClass])
        assertFalse(Form20Field.Mobile in found)
        assertFalse(Form20Field.FinanceType in found)
    }

    @Test
    fun `a messy invoice, with values on the next line, an OCR swap in the VIN and a financier`() {
        val found = extract("Invoice", MESSY_INVOICE)

        assertEquals("SKA-1187" to Medium, found[Form20Field.InvoiceNumber])
        assertEquals("2027-01-02" to High, found[Form20Field.InvoiceDate])
        assertEquals("Anil Deshmukh" to High, found[Form20Field.FullName])
        assertEquals("9822012345" to High, found[Form20Field.Mobile])
        assertEquals("Titanium Grey" to Medium, found[Form20Field.Colour])
        assertEquals("MD626AG10P2K12345" to High, found[Form20Field.ChassisNumber])
        assertEquals("BG4KN1012345" to High, found[Form20Field.EngineOrMotorNumber])
        // The model label names TVS, though the financier's name has Bajaj in it.
        assertEquals("TVS" to High, found[Form20Field.Maker])
        assertEquals("Jupiter" to High, found[Form20Field.Model])
        assertEquals("Drum" to High, found[Form20Field.Variant])
        assertEquals("113.3" to High, found[Form20Field.CubicCapacity])
        assertEquals("Bajaj Finance Ltd" to High, found[Form20Field.FinancierName])
        assertEquals(FinanceType.Hypothecation.name to Medium, found[Form20Field.FinanceType])
    }

    @Test
    fun `a VIN that isn't valid even with OCR swaps fixed is kept as low confidence`() {
        val found = extract("Invoice", "TAX INVOICE\nChassis No: ME4JF5OEKPT12345\nEngine No: JF50ET1234567")

        assertEquals("ME4JF5OEKPT12345" to Low, found[Form20Field.ChassisNumber])
    }

    @Test
    fun `a VIN printed without a label is found with medium confidence`() {
        val found = extract("Roadworthiness", "FORM 22\nME4JF50EKPT123456 / JF50ET1234567")

        assertEquals("ME4JF50EKPT123456" to Medium, found[Form20Field.ChassisNumber])
        assertFalse(Form20Field.EngineOrMotorNumber in found)
    }

    @Test
    fun `a sale certificate gives the buyer, relation, address and vehicle`() {
        val found = extract("SaleCertificate", OcrSamples.FORM_21)

        assertEquals("RAVI KUMAR" to High, found[Form20Field.FullName])
        assertEquals("SURESH KUMAR" to High, found[Form20Field.RelationName])
        // "Son/wife/daughter of" doesn't say which.
        assertFalse(Form20Field.RelationType in found)
        assertEquals("Flat 12" to High, found[Form20Field.PermanentLine1])
        assertEquals("Shivaji Nagar" to High, found[Form20Field.PermanentLine2])
        assertEquals("Pune" to High, found[Form20Field.PermanentCity])
        assertEquals("411005" to High, found[Form20Field.PermanentPinCode])
        assertEquals("ME4JF50EKPT123456" to High, found[Form20Field.ChassisNumber])
        assertEquals("JF50ET1234567" to High, found[Form20Field.EngineOrMotorNumber])
        assertEquals("11/2026" to High, found[Form20Field.MonthYearOfManufacture])
        assertEquals("Pearl Precious White" to Medium, found[Form20Field.Colour])
        // "Motor Cycle / Scooter" names no class, so the catalog's is used.
        assertEquals(VehicleClass.MotorcycleWithoutGear.name to Medium, found[Form20Field.VehicleClass])
        assertEquals("Honda" to Medium, found[Form20Field.Maker])
        assertEquals("Activa 6G" to Medium, found[Form20Field.Model])
    }

    @Test
    fun `a messy sale certificate, with S slash O, an address over two lines and a month name`() {
        val found = extract("SaleCertificate", MESSY_FORM_21)

        assertEquals("ANIL DESHMUKH" to High, found[Form20Field.FullName])
        assertEquals("VIJAY DESHMUKH" to High, found[Form20Field.RelationName])
        assertEquals(RelationType.SonOf.name to High, found[Form20Field.RelationType])
        assertEquals("Plot 7" to High, found[Form20Field.PermanentLine1])
        assertEquals("Gangapur Road" to High, found[Form20Field.PermanentLine2])
        assertEquals("Nashik" to High, found[Form20Field.PermanentCity])
        assertEquals("Maharashtra" to High, found[Form20Field.PermanentState])
        assertEquals("422013" to High, found[Form20Field.PermanentPinCode])
        assertEquals(VehicleClass.MotorcycleWithoutGear.name to High, found[Form20Field.VehicleClass])
        assertEquals("MD626AG10P2K12345" to High, found[Form20Field.ChassisNumber])
        assertEquals("12/2026" to High, found[Form20Field.MonthYearOfManufacture])
        assertEquals("TVS" to High, found[Form20Field.Maker])
        assertFalse(Form20Field.Model in found)
    }

    @Test
    fun `a roadworthiness certificate gives the chassis, engine, maker and model`() {
        val found = extract("Roadworthiness", OcrSamples.FORM_22)

        assertEquals("ME4JF50EKPT123456" to High, found[Form20Field.ChassisNumber])
        assertEquals("JF50ET1234567" to High, found[Form20Field.EngineOrMotorNumber])
        assertEquals("Honda" to High, found[Form20Field.Maker])
        assertEquals("Activa 6G" to High, found[Form20Field.Model])
        assertFalse(Form20Field.Variant in found)
    }

    @Test
    fun `an insurance certificate gives the policy and its period`() {
        val found = extract("Insurance", OcrSamples.INSURANCE)

        assertEquals("3005/2026/123456789" to Medium, found[Form20Field.InsuranceNumber])
        assertEquals("2026-12-28" to High, found[Form20Field.InsuranceValidFrom])
        assertEquals("2027-12-27" to High, found[Form20Field.InsuranceValidTo])
        // Not an insurer on the config's list.
        assertFalse(Form20Field.InsuranceCompany in found)
    }

    @Test
    fun `an insurer on the list is found in the heading, the period on the line after its label`() {
        val found = extract("Insurance", MESSY_INSURANCE)

        assertEquals("ICICI Lombard General Insurance Co. Ltd." to Medium, found[Form20Field.InsuranceCompany])
        assertEquals("3005/A/123456789/00/000" to Medium, found[Form20Field.InsuranceNumber])
        assertEquals("2026-12-28" to High, found[Form20Field.InsuranceDate])
        assertEquals("2026-12-28" to High, found[Form20Field.InsuranceValidFrom])
        assertEquals("2027-12-27" to High, found[Form20Field.InsuranceValidTo])
    }

    @Test
    fun `the front of an Aadhaar gives the name above the date of birth`() {
        val found = extract("AddressProof:Aadhaar", OcrSamples.AADHAAR)

        assertEquals("RAVI KUMAR" to Medium, found[Form20Field.FullName])
        assertEquals("1990-08-15" to High, found[Form20Field.DateOfBirth])
    }

    @Test
    fun `the back of an Aadhaar gives the relation and the whole address`() {
        val found = extract("AddressProof:Aadhaar", AADHAAR_BACK)

        assertEquals("Suresh Kumar" to High, found[Form20Field.RelationName])
        assertEquals(RelationType.SonOf.name to High, found[Form20Field.RelationType])
        assertEquals("Flat 12" to High, found[Form20Field.PermanentLine1])
        assertEquals("Shivaji Nagar, Near Ganesh Temple" to High, found[Form20Field.PermanentLine2])
        assertEquals("Pune City" to High, found[Form20Field.PermanentCity])
        assertEquals("Pune" to High, found[Form20Field.PermanentDistrict])
        assertEquals("Maharashtra" to High, found[Form20Field.PermanentState])
        assertEquals("411005" to High, found[Form20Field.PermanentPinCode])
    }

    @Test
    fun `a voter ID gives the elector, not the father, as the name`() {
        val found = extract("AddressProof:VoterId", OcrSamples.VOTER_ID)

        assertEquals("RAVI KUMAR" to High, found[Form20Field.FullName])
        assertEquals("SURESH KUMAR" to High, found[Form20Field.RelationName])
        assertFalse(Form20Field.RelationType in found)
        assertEquals("1990-08-15" to High, found[Form20Field.DateOfBirth])
    }

    @Test
    fun `a driving licence gives the name, relation and address`() {
        val found = extract("AddressProof:DrivingLicence", OcrSamples.DRIVING_LICENCE)

        assertEquals("RAVI KUMAR" to High, found[Form20Field.FullName])
        assertEquals("SURESH KUMAR" to High, found[Form20Field.RelationName])
        assertEquals("Flat 12" to High, found[Form20Field.PermanentLine1])
        assertEquals("411005" to High, found[Form20Field.PermanentPinCode])
    }

    @Test
    fun `a utility bill's address without commas is split at its lines`() {
        val found = extract("AddressProof:UtilityBill", UTILITY_BILL)

        assertEquals("RAVI KUMAR" to High, found[Form20Field.FullName])
        assertEquals("Flat 12" to High, found[Form20Field.PermanentLine1])
        assertEquals("Shivaji Nagar" to High, found[Form20Field.PermanentLine2])
        assertEquals("Pune" to High, found[Form20Field.PermanentCity])
        assertEquals("Maharashtra" to High, found[Form20Field.PermanentState])
        assertEquals("411005" to High, found[Form20Field.PermanentPinCode])
    }

    @Test
    fun `a year of birth gives the age`() {
        val found = extract("AddressProof:Aadhaar", "Government of India\nRAVI KUMAR\nYear of Birth: 1990\nMale")

        assertEquals("37" to High, found[Form20Field.Age])
    }

    @Test
    fun `a document with no rules gives nothing`() {
        assertTrue(extractor.extract(DOCUMENT_ID, "Other", OcrSamples.INVOICE).isEmpty())
        assertTrue(DocumentExtractor(ExtractionRules(), bundledConfig.catalog, ExtractionDay).extract(DOCUMENT_ID, "Invoice", OcrSamples.INVOICE).isEmpty())
    }

    @Test
    fun `a config pattern picks the value after the label, or finds it without one`() {
        val rules = ExtractionRules(
            documents = mapOf("Invoice" to mapOf(Form20Field.InvoiceNumber to FieldRule(listOf("invoice no"), "([A-Z]{3}/\\d{4}/\\d+)"))),
        )
        val custom = DocumentExtractor(rules, bundledConfig.catalog, ExtractionDay)

        assertEquals("SGM/2026/04512" to High, extract("Invoice", "Invoice No: SGM/2026/04512 (Original)", custom)[Form20Field.InvoiceNumber])
        assertEquals("SGM/2026/04512" to Medium, extract("Invoice", "Ref SGM/2026/04512", custom)[Form20Field.InvoiceNumber])
    }

    @Test
    fun `a subtype's rules add to its type's and replace the same field's`() {
        val general = FieldRule(listOf("name"))
        val aadhaar = FieldRule(listOf("naam"))
        val birth = FieldRule(listOf("dob"))
        val rules = ExtractionRules(
            documents = mapOf(
                "AddressProof" to mapOf(Form20Field.FullName to general, Form20Field.DateOfBirth to birth),
                "Aadhaar" to mapOf(Form20Field.FullName to aadhaar),
            ),
        )

        assertEquals(mapOf(Form20Field.FullName to aadhaar, Form20Field.DateOfBirth to birth), rules.rulesFor("AddressProof:Aadhaar"))
        assertEquals(mapOf(Form20Field.FullName to general, Form20Field.DateOfBirth to birth), rules.rulesFor("AddressProof:VoterId"))
        assertTrue(rules.rulesFor("Other").isEmpty())
    }

    private companion object {
        const val DOCUMENT_ID = 7L

        val MESSY_INVOICE = """
            SAI KRUPA AUTOMOBILES
            Authorised Dealer - TVS Motor Company
            TAX INVOICE
            Invoice No.
            SKA-1187
            Invoice Date
            02 Jan 2027
            Billed To
            Mr. Anil Deshmukh
            Mobile No: +91 98220 12345
            Vehicle Model: TVS JUPITER DRUM
            Colour : Titanium Grey
            Frame No : MD626AG1OP2K12345
            Motor No.: BG4KN1012345
            Hypothecated to : Bajaj Finance Ltd, Pune
            Grand Total Rs. 87,450.00
        """.trimIndent()

        val MESSY_FORM_21 = """
            FORM 21
            SALE CERTIFICATE
            Name of the buyer: ANIL DESHMUKH
            S/O: VIJAY DESHMUKH
            Address (Permanent): Plot 7, Gangapur Road,
            Nashik, Maharashtra 422013
            Class of vehicle: Motor cycle without gear
            Chassis No.: MD626AG1OP2K12345
            Engine number: BG4KN1012345
            Month and year of manufacture: DEC-2026
            Colour of the body: Titanium Grey
            Maker's name: TVS Motor Company Ltd.
        """.trimIndent()

        val MESSY_INSURANCE = """
            ICICI LOMBARD GENERAL INSURANCE COMPANY LIMITED
            Two Wheeler Package Policy - Certificate of Insurance cum Policy Schedule
            Policy No.: 3005/A/123456789/00/000
            Date of Issue: 28-Dec-2026
            Insured: ANIL DESHMUKH
            Period of Insurance
            From 00:00 hrs of 28/12/2026 to Midnight of 27/12/2027
        """.trimIndent()

        val AADHAAR_BACK = """
            --- Page 2 ---
            Unique Identification Authority of India
            Address:
            S/O: Suresh Kumar, Flat 12, Shivaji
            Nagar, Near Ganesh Temple, Pune City,
            Pune, Maharashtra - 411005
            XXXX XXXX 0127
        """.trimIndent()

        val UTILITY_BILL = """
            STATE ELECTRICITY DISTRIBUTION CO. LTD.
            Consumer No: 170012345678
            Name: RAVI KUMAR
            Address:
            Flat 12
            Shivaji Nagar
            Pune Maharashtra
            411005
            Bill Date: 05/12/2026
        """.trimIndent()
    }
}
