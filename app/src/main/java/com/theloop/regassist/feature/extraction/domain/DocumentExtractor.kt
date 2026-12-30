package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.form.data.VehicleCatalog
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.FinanceType
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.addressPart
import java.time.LocalDate

/**
 * Reads Form 20 values from one document's text, by the config's [rules] for its type. Each field
 * gets one value at most: the first valid one after a label, else a valid one found without a
 * label, else the first found at all, as [ExtractionConfidence.Low]. Validity is checked as of
 * [today].
 */
class DocumentExtractor(private val rules: ExtractionRules, catalog: VehicleCatalog, today: LocalDate) {

    private val parsers = ValueParsers(rules.insurers, today)
    private val addresses = AddressParser(rules.states, parsers)
    private val catalogMatcher = CatalogMatcher(catalog)

    fun extract(documentId: Long, type: String, text: String): List<ExtractedValue> {
        val fieldRules = rules.rulesFor(type)
        if (fieldRules.isEmpty()) return emptyList()
        val lines = text.lines().map(String::trim).filter { it.isNotEmpty() && !pageMarker.matches(it) }
        val finder = LabelFinder(lines, fieldRules.values.flatMap { it.labels })
        val found = mutableMapOf<Form20Field, Reading>()
        // Addresses first: the parts of a whole address beat a rule for a single part.
        fieldRules.filterKeys { it.addressPart()?.second == AddressPart.Line1 }
            .forEach { (field, rule) -> found += readAddress(field, rule, finder) }
        fieldRules.filterKeys { it !in found && it !in CatalogFields && it.addressPart()?.second != AddressPart.Line1 }
            .forEach { (field, rule) -> read(field, rule, finder, text)?.let { found[field] = it } }
        derive(found, fieldRules, lines)
        if (fieldRules.keys.any { it in CatalogFields }) {
            readCatalog(fieldRules, finder, text).forEach { (field, reading) -> found.replaceIfBetter(field, reading) }
        }
        return found.map { (field, reading) -> ExtractedValue(field, reading.value, documentId, reading.confidence) }
    }

    private fun read(field: Form20Field, rule: FieldRule, finder: LabelFinder, text: String): Reading? {
        val pattern = rule.pattern?.let { Regex(it, RegexOption.IGNORE_CASE) }
        val labelled = finder.find(rule.labels).filter { it.value.isNotBlank() }.map { hit ->
            val picked = pattern?.find(hit.value)?.groupOrValue()
            reading(field, picked ?: hit.value, hit, typed = picked != null || parsers.isTyped(field))
        }
        labelled.firstOrNull { it.confidence == ExtractionConfidence.High }?.let { return it }
        val unlabelled = (pattern?.find(text)?.groupOrValue()?.let { parsers.parse(field, it) } ?: parsers.find(field, text))
            ?.takeIf { parsers.isValid(field, it) }
        return unlabelled?.let { Reading(it, ExtractionConfidence.Medium, null) }
            ?: labelled.firstOrNull { it.confidence == ExtractionConfidence.Medium }
            ?: labelled.firstOrNull()
    }

    private fun reading(field: Form20Field, raw: String, hit: LabelHit, typed: Boolean): Reading {
        val value = parsers.parse(field, raw)
        return when {
            value == null || !parsers.isValid(field, value) -> Reading(value ?: raw.trim(), ExtractionConfidence.Low, hit)
            typed -> Reading(value, ExtractionConfidence.High, hit)
            else -> Reading(value, ExtractionConfidence.Medium, hit)
        }
    }

    /** Every part of the address that starts after one of [rule]'s labels, preferring one ended by a PIN code. */
    private fun readAddress(line1: Form20Field, rule: FieldRule, finder: LabelFinder): Map<Form20Field, Reading> {
        val kind = checkNotNull(line1.addressPart()).first
        val parsed = finder.find(rule.labels)
            .mapNotNull { hit -> addresses.parse(finder.block(hit, MAX_ADDRESS_LINES) { parsers.pinCode(it) != null }) }
            .let { all -> all.firstOrNull { it.hasPinCode } ?: all.firstOrNull() }
            ?: return emptyMap()
        return kind.fields.mapNotNull { (part, field) ->
            parsed.address[part].ifEmpty { null }?.let { value ->
                val confidence = when {
                    !parsers.isValid(field, value) -> ExtractionConfidence.Low
                    parsed.hasPinCode -> ExtractionConfidence.High
                    else -> ExtractionConfidence.Medium
                }
                field to Reading(value, confidence, null)
            }
        }.toMap()
    }

    /** Values a document implies without printing them as such. */
    private fun derive(found: MutableMap<Form20Field, Reading>, fieldRules: Map<Form20Field, FieldRule>, lines: List<String>) {
        // "S/O", "W/O" or "D/O" before the relation's name says how they're related.
        found[Form20Field.RelationName]?.let { relation ->
            val type = relation.hit?.let { parsers.parse(Form20Field.RelationType, it.label) } ?: return@let
            found.replaceIfBetter(Form20Field.RelationType, Reading(type, relation.confidence, relation.hit))
        }
        // A financier means a finance agreement: hypothecation, as two-wheeler loans are, unless the
        // label says hire purchase or lease.
        found[Form20Field.FinancierName]?.takeIf { it.confidence != ExtractionConfidence.Low }?.let { financier ->
            val type = financier.hit?.let { parsers.parse(Form20Field.FinanceType, it.label) } ?: FinanceType.Hypothecation.name
            found.replaceIfBetter(Form20Field.FinanceType, Reading(type, ExtractionConfidence.Medium, financier.hit))
        }
        // Aadhaar prints the name with no label, on the line above the date of birth.
        val dateOfBirth = found[Form20Field.DateOfBirth]?.hit
        if (Form20Field.FullName in fieldRules && dateOfBirth != null) {
            lines.getOrNull(dateOfBirth.line - 1)
                ?.takeIf { line -> words(line).none { it in notNames } }
                ?.let { parsers.parse(Form20Field.FullName, it) }
                ?.takeIf { parsers.isValid(Form20Field.FullName, it) }
                ?.let { found.replaceIfBetter(Form20Field.FullName, Reading(it, ExtractionConfidence.Medium, null)) }
        }
    }

    /**
     * The catalog entry the maker, model and variant labels name, or failing that the whole text,
     * with its specs; a model named anywhere beats a maker alone. Values the document prints
     * itself, such as its class of vehicle, come first.
     */
    private fun readCatalog(fieldRules: Map<Form20Field, FieldRule>, finder: LabelFinder, text: String): Map<Form20Field, Reading> {
        val labelled = finder.find(CatalogFields.flatMap { fieldRules[it]?.labels.orEmpty() }).joinToString(" ") { it.value }
        val fromLabels = catalogMatcher.match(labelled)
        val fromText = catalogMatcher.match(text)
        val match = listOfNotNull(fromLabels, fromText).firstOrNull { it.model != null } ?: fromLabels ?: fromText
            ?: return emptyMap()
        val confidence = if (match === fromLabels) ExtractionConfidence.High else ExtractionConfidence.Medium
        val specConfidence = if (match.variant != null) confidence else ExtractionConfidence.Medium
        return buildMap {
            put(Form20Field.Maker, Reading(match.maker.name, confidence, null))
            match.model?.let { put(Form20Field.Model, Reading(it.name, confidence, null)) }
            match.variant?.let { put(Form20Field.Variant, Reading(it.name, confidence, null)) }
            match.specs().forEach { (field, value) -> put(field, Reading(value, specConfidence, null)) }
        }
    }

    /** Puts [reading] in unless a better one, or as good, is there. */
    private fun MutableMap<Form20Field, Reading>.replaceIfBetter(field: Form20Field, reading: Reading) {
        val current = get(field)
        if (current == null || reading.confidence < current.confidence) put(field, reading)
    }

    private data class Reading(val value: String, val confidence: ExtractionConfidence, val hit: LabelHit?)

    private companion object {
        const val MAX_ADDRESS_LINES = 5
        val CatalogFields = setOf(Form20Field.Maker, Form20Field.Model, Form20Field.Variant)
        val pageMarker = Regex("-+ ?Page \\d+ ?-+")

        // Card headings that sit where a name might.
        val notNames = setOf("government", "india", "republic", "authority", "commission", "election", "card")

        fun MatchResult.groupOrValue(): String = groupValues.getOrNull(1)?.takeIf(String::isNotEmpty) ?: value
    }
}
