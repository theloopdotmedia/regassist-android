package com.theloop.regassist.core.config

import com.theloop.regassist.feature.extraction.domain.ExtractionRules
import com.theloop.regassist.feature.form.domain.FieldSpec
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.FormStep
import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the bundled config, so a bad edit to it fails the build, and what the parser accepts. */
class ConfigParserTest {

    private val json = bundledConfigJson()

    @Test
    fun `bundled config parses with nothing ignored`() {
        val parsed = ConfigParser.parse(json)
        assertTrue(parsed.ignoredKeys.isEmpty())
        with(parsed.config) {
            assertEquals("2027.01.3", version)
            assertEquals(LocalDate.of(2027, 1, 5), publishedAt)
            assertTrue(form20.title.isNotBlank())
            assertEquals(listOf("owner", "address", "vehicle", "financeInsurance"), form20.sections.map { it.key })
            assertTrue(catalog.makers.isNotEmpty())
        }
    }

    @Test
    fun `every Form20Field is in the bundled config exactly once`() {
        val fields = bundledConfig.form20.fields.map { it.field }
        assertEquals(Form20Field.entries.size, fields.size)
        assertEquals(Form20Field.entries.toSet(), fields.toSet())
    }

    @Test
    fun `bundled config carries the official item numbers`() {
        fun item(field: Form20Field) = bundledConfig.form20.spec(field).item
        assertEquals("1", item(Form20Field.FullName))
        assertEquals("4A", item(Form20Field.OwnershipType))
        assertEquals("5(A)", item(Form20Field.Mobile))
        assertEquals("9B", item(Form20Field.NomineeRelationship))
        assertEquals("22", item(Form20Field.ChassisNumber))
        assertEquals("38", item(Form20Field.ExemptionOrderReference))
        assertEquals(null, item(Form20Field.InvoiceNumber))
        assertEquals(null, item(Form20Field.FinancierName))
    }

    @Test
    fun `bundled config marks the optional fields optional`() {
        val optional = Form20Field.entries.toSet() - bundledConfig.form20.requiredFields
        val expected = setOf(
            Form20Field.DateOfBirth, Form20Field.Pan, Form20Field.NomineeName, Form20Field.NomineeRelationship,
            Form20Field.PermanentLine2, Form20Field.TemporaryLine1, Form20Field.TemporaryLine2,
            Form20Field.TemporaryCity, Form20Field.TemporaryDistrict, Form20Field.TemporaryState,
            Form20Field.TemporaryPinCode, Form20Field.PreviousRegistration, Form20Field.FinancierLine2,
            Form20Field.FeePaid, Form20Field.FeeDate,
        )
        assertEquals(expected, optional)
    }

    @Test
    fun `bundled config has detection rules for every document type and address-proof subtype`() {
        val documents = bundledConfig.documents
        assertEquals(
            listOf("Invoice", "SaleCertificate", "Roadworthiness", "Insurance", "AddressProof"),
            documents.map { it.type },
        )
        val detectable = documents.flatMap { it.subtypes.ifEmpty { listOf(it.type) } }
        assertEquals(detectable.toSet(), bundledConfig.detection.keys)
    }

    @Test
    fun `bundled detection patterns match what they're meant to`() {
        fun matches(type: String, text: String) = bundledConfig.detection.getValue(type).patterns.any { Regex(it).containsMatchIn(text) }
        assertTrue(matches("Aadhaar", "Aadhaar no. 2345 6789 0123"))
        assertTrue(matches("VoterId", "EPIC No ABC1234567"))
        assertTrue(matches("Invoice", "GSTIN 27AAPFU0939F1ZV"))
        assertFalse(matches("Aadhaar", "Phone 1234 5678"))
    }

    @Test
    fun `unknown field keys are ignored and reported, never fatal`() {
        val withExtra = json.editedFields(0) { it + field("favouriteColour", "Favourite colour") }

        val parsed = ConfigParser.parse(withExtra)

        assertEquals(listOf("favouriteColour"), parsed.ignoredKeys)
        assertEquals(Form20Field.entries.size, parsed.config.form20.fields.size)
    }

    @Test
    fun `a section of only unknown fields is left out`() {
        val withSection = json.editedSections { it + section("future", field("newThing", "New thing")) }

        val parsed = ConfigParser.parse(withSection)

        assertEquals(listOf("newThing"), parsed.ignoredKeys)
        assertFalse(parsed.config.form20.sections.any { it.key == "future" })
    }

    @Test
    fun `unknown properties are skipped, so a later config of the same schema still parses`() {
        val withExtra = json.edited { put("support", JsonPrimitive("help@example.com")) }
        assertEquals(bundledConfig, ConfigParser.parse(withExtra).config)
    }

    @Test
    fun `unsupported schema versions are rejected`() {
        listOf(0, 2).forEach { version ->
            val other = json.edited { put("schemaVersion", JsonPrimitive(version)) }
            assertThrows(UnsupportedSchemaException::class.java) { ConfigParser.parse(other) }
        }
        assertThrows(UnsupportedSchemaException::class.java) { ConfigParser.parse(json.edited { remove("schemaVersion") }) }
    }

    @Test
    fun `corrupt or incomplete configs are rejected`() {
        val broken = listOf(
            "",
            "{ not json",
            "[]",
            json.edited { remove("catalog") },
            json.withVersion("2027.x"),
            json.edited { put("publishedAt", JsonPrimitive("5 Jan 2027")) },
            // A field the app collects is missing.
            json.editedFields(0) { it.drop(1) },
            // A field is listed twice.
            json.editedFields(1) { it + it.first() },
            json.editedSections { it + it.first() },
            json.editedSections { it + section(FormStep.Review.key, field("fullName", "Full name")) },
            json.editedDetection("Invoice", buildJsonObject { put("patterns", JsonArray(listOf(JsonPrimitive("[unclosed")))) }),
            json.editedDetection("Invoice", buildJsonObject { put("keywords", JsonArray(listOf(JsonPrimitive("gstin")))); put("minMatches", 2) }),
        )
        broken.forEachIndexed { index, text ->
            assertThrows("case $index", InvalidConfigException::class.java) { ConfigParser.parse(text) }
        }
    }

    @Test
    fun `bundled extraction rules cover every document type, and name only known ones`() {
        val extraction = bundledConfig.extraction
        val known = bundledConfig.documents.map { it.type }.toSet() + bundledConfig.detection.keys
        assertEquals(bundledConfig.documents.map { it.type }.toSet(), extraction.documents.keys)
        assertTrue(extraction.priority.values.flatten().all { it in known })
        assertTrue("Maharashtra" in extraction.states)
        assertTrue(extraction.insurers.isNotEmpty())
        assertEquals(
            listOf("SaleCertificate", "Invoice", "Roadworthiness", "Insurance"),
            extraction.priority[Form20Field.ChassisNumber],
        )
    }

    @Test
    fun `the extraction section is optional`() {
        assertEquals(ExtractionRules(), ConfigParser.parse(json.edited { remove("extraction") }).config.extraction)
    }

    @Test
    fun `extraction of unknown fields, or ones documents don't have, is ignored and reported`() {
        val rule = buildJsonObject { put("labels", JsonArray(listOf(JsonPrimitive("colour")))) }
        val withExtra = json.editedExtractionRules("Invoice") { put("favouriteColour", rule); put("ownershipType", rule) }

        val parsed = ConfigParser.parse(withExtra)

        assertEquals(listOf("favouriteColour", "ownershipType"), parsed.ignoredKeys)
        assertEquals(bundledConfig.extraction, parsed.config.extraction)
    }

    @Test
    fun `an extraction rule with a bad pattern, or nothing to find, is rejected`() {
        val broken = listOf(
            buildJsonObject { put("labels", JsonArray(listOf(JsonPrimitive("chassis no")))); put("pattern", "[unclosed") },
            buildJsonObject { put("labels", JsonArray(emptyList())) },
            buildJsonObject { put("labels", JsonArray(listOf(JsonPrimitive(" ")))) },
        )
        broken.forEachIndexed { index, rule ->
            val text = json.editedExtractionRules("Invoice") { put("chassisNumber", rule) }
            assertThrows("case $index", InvalidConfigException::class.java) { ConfigParser.parse(text) }
        }
    }

    @Test
    fun `versions compare number by number`() {
        assertTrue(compareVersions("2027.01.2", "2027.01.1") > 0)
        assertTrue(compareVersions("2027.10.1", "2027.9.1") > 0)
        assertTrue(compareVersions("2026.12.9", "2027.01.1") < 0)
        assertEquals(0, compareVersions("2027.01.1", "2027.1.1"))
        assertEquals(0, compareVersions("2027.1", "2027.1.0"))
    }

    @Test
    fun `parsed fields keep the config's labels and required flags`() {
        assertEquals(
            FieldSpec(Form20Field.FullName, "1", "Full name of the registered owner", required = true),
            bundledConfig.form20.spec(Form20Field.FullName),
        )
    }

    private fun field(key: String, label: String) = buildJsonObject {
        put("key", key)
        put("label", label)
        put("required", false)
    }

    private fun section(key: String, vararg fields: JsonObject) = buildJsonObject {
        put("key", key)
        put("label", key)
        put("fields", JsonArray(fields.toList()))
    }

    private fun String.editedSections(change: (List<JsonObject>) -> List<JsonObject>): String = edited {
        val form = getValue("form20").jsonObject
        val sections = form.getValue("sections").jsonArray.map { it.jsonObject }
        put("form20", JsonObject(form + ("sections" to JsonArray(change(sections)))))
    }

    private fun String.editedFields(section: Int, change: (List<JsonObject>) -> List<JsonObject>): String =
        editedSections { sections ->
            sections.mapIndexed { index, s ->
                if (index != section) s
                else JsonObject(s + ("fields" to JsonArray(change(s.getValue("fields").jsonArray.map { it.jsonObject }))))
            }
        }

    private fun String.editedDetection(type: String, rule: JsonObject): String = edited {
        put("detection", JsonObject(getValue("detection").jsonObject + (type to rule)))
    }
}

/** This config JSON with [change] applied to the extraction rules for [type]. */
private fun String.editedExtractionRules(type: String, change: MutableMap<String, JsonElement>.() -> Unit): String = edited {
    val extraction = getValue("extraction").jsonObject
    val documents = extraction.getValue("documents").jsonObject
    val rules = JsonObject(documents.getValue(type).jsonObject.toMutableMap().apply(change))
    put("extraction", JsonObject(extraction + ("documents" to JsonObject(documents + (type to rules)))))
}
