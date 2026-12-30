package com.theloop.regassist.feature.extraction.domain

import com.theloop.regassist.feature.documents.domain.DocumentTypes
import com.theloop.regassist.feature.form.domain.Form20Field
import kotlinx.serialization.Serializable

/** How to read Form 20 values from documents: the config's optional "extraction" section. */
data class ExtractionRules(
    /**
     * Per document type or subtype, named as in the config's detection, where each field's value
     * is printed. A subtype's rules add to its type's, replacing any for the same field.
     */
    val documents: Map<String, Map<Form20Field, FieldRule>> = emptyMap(),
    /** Insurance companies, written as the form should show them. */
    val insurers: List<String> = emptyList(),
    /** States and union territories, to find the state in an address. */
    val states: List<String> = emptyList(),
    /** Per field, document types in the order their values are offered when documents disagree. */
    val priority: Map<Form20Field, List<String>> = emptyMap(),
) {
    /** The rules for a stored document type such as "AddressProof:Aadhaar". */
    fun rulesFor(type: String): Map<Form20Field, FieldRule> =
        documents[DocumentTypes.ruleType(type)].orEmpty() +
            DocumentTypes.subtypeOf(type)?.let { documents[it] }.orEmpty()
}

/**
 * Where a field's value is printed: after one of [labels], tried in order, as "label: value",
 * "label value" or with the value on the next line. [pattern], a regex, picks the value out of
 * what follows the label (its first group, if it has one); when no label is found it's searched
 * for in the whole text. The rule for an address's first line reads the whole address.
 */
@Serializable
data class FieldRule(val labels: List<String> = emptyList(), val pattern: String? = null)
