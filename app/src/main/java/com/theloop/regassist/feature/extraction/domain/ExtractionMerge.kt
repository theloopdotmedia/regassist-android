package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.documents.domain.DocumentTypes
import com.theloop.regassist.feature.form.domain.AddressPart
import com.theloop.regassist.feature.form.domain.Form20
import com.theloop.regassist.feature.form.domain.Form20Field
import com.theloop.regassist.feature.form.domain.addressPart
import com.theloop.regassist.feature.form.domain.withValue

/** A value documents agree on, with its best confidence and every document it was read from, best first. */
data class Candidate(val value: String, val confidence: ExtractionConfidence, val sources: List<Long>)

/** Documents that disagree on [field]: [candidates] in the order to offer them. */
data class Conflict(val field: Form20Field, val candidates: List<Candidate>)

data class MergeResult(val values: Map<Form20Field, Candidate>, val conflicts: List<Conflict>)

/** Combines the values read from an application's documents, field by field. */
object ExtractionMerge {

    private const val FUZZY_MATCH = 0.9

    private val Names = setOf(Form20Field.FullName, Form20Field.RelationName, Form20Field.NomineeName, Form20Field.FinancierName)
    private val Codes = setOf(Form20Field.ChassisNumber, Form20Field.EngineOrMotorNumber)

    /**
     * Groups [values] by field, values that mean the same together, then: one group is a value,
     * more are a [Conflict]. [documentTypes] gives each document's stored type, and [priority]
     * the document types to offer first for a field, which only orders the candidates. Low
     * confidence values fail validation, so they're left out.
     */
    fun merge(
        values: List<ExtractedValue>,
        documentTypes: Map<Long, String>,
        priority: Map<Form20Field, List<String>>,
    ): MergeResult {
        val merged = mutableMapOf<Form20Field, Candidate>()
        val conflicts = mutableListOf<Conflict>()
        values.filter { it.confidence != ExtractionConfidence.Low }.groupBy { it.field }.forEach { (field, found) ->
            val ranked = found.sortedWith(
                compareBy<ExtractedValue>({ rank(priority[field], documentTypes[it.documentId]) }, { it.confidence }, { it.documentId }),
            )
            val groups = mutableListOf<MutableList<ExtractedValue>>()
            ranked.forEach { value ->
                groups.firstOrNull { same(field, it.first().value, value.value) }?.add(value) ?: groups.add(mutableListOf(value))
            }
            val candidates = groups.map { group ->
                Candidate(group.minBy { it.confidence }.value, group.minOf { it.confidence }, group.map { it.documentId }.distinct())
            }
            if (candidates.size == 1) merged[field] = candidates.single() else conflicts += Conflict(field, candidates)
        }
        return MergeResult(merged, conflicts)
    }

    /** Where [type] comes in [order], which names document types or subtypes; unlisted ones last. */
    private fun rank(order: List<String>?, type: String?): Int {
        if (order == null || type == null) return Int.MAX_VALUE
        val names = setOf(type, DocumentTypes.ruleType(type), DocumentTypes.subtypeOf(type))
        return order.indexOfFirst { it in names }.takeIf { it >= 0 } ?: Int.MAX_VALUE
    }

    /**
     * Chassis and engine numbers match ignoring case and spaces, names and addresses when nearly
     * alike (an OCR slip), PIN codes and everything else exactly, ignoring case and punctuation.
     */
    private fun same(field: Form20Field, a: String, b: String): Boolean {
        val part = field.addressPart()?.second
        return when {
            field in Codes -> code(a) == code(b)
            field in Names || (part != null && part != AddressPart.PinCode) -> similarity(fuzzyKey(a), fuzzyKey(b)) >= FUZZY_MATCH
            else -> fuzzyKey(a) == fuzzyKey(b)
        }
    }

    private fun code(value: String) = value.uppercase().filter(Char::isLetterOrDigit)
}

/**
 * [this] with [merge]'s values in every field the person hasn't [edited]. Those fields only ever
 * hold values from documents, so one without an agreed value (none read, or a [Conflict]) goes
 * back to blank: a value from a deleted document doesn't linger.
 */
fun Form20.withExtracted(merge: MergeResult, edited: Set<Form20Field>): Form20 =
    (Form20Field.entries - edited).fold(this) { form, field ->
        form.withValue(field, merge.values[field]?.value) ?: checkNotNull(form.withValue(field, null))
    }
